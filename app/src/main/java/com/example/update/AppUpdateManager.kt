package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionCodeEstimate: Int,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val htmlUrl: String,
    val apkSizeBytes: Long
)

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val availableUpdate: AppReleaseInfo? = null,
    val showDialog: Boolean = false,
    val downloadedApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE
)

object AppUpdateManager {
    const val GITHUB_OWNER = "IOI-AO"
    const val GITHUB_REPO = "Say"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Parses a version tag like "v2.0.5" or "2.0.5" into comparable integer segments.
     */
    fun parseVersionSegments(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return cleaned.split(".", "-", "_")
            .mapNotNull { it.toIntOrNull() }
            .ifEmpty { listOf(0) }
    }

    /**
     * Maps CI tags like "v2.0.<runNumber>" to the same versionCode formula used in build.gradle.kts
     * (`runNumber + 1`), or returns 0 if it doesn't follow the 3-segment CI scheme.
     */
    fun estimateVersionCodeFromTag(tag: String): Int {
        val segments = parseVersionSegments(tag)
        return if (segments.size >= 3) segments[2] + 1 else 0
    }

    /**
     * Returns true when [remoteTag] represents a newer build than the installed app.
     */
    fun isRemoteNewer(
        remoteTag: String,
        installedVersionName: String = BuildConfig.VERSION_NAME,
        installedVersionCode: Int = BuildConfig.VERSION_CODE
    ): Boolean {
        val remoteCode = estimateVersionCodeFromTag(remoteTag)
        if (remoteCode > 0 && installedVersionCode > 0 && remoteCode != installedVersionCode) {
            return remoteCode > installedVersionCode
        }
        val remoteParts = parseVersionSegments(remoteTag)
        val localParts = parseVersionSegments(installedVersionName)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    suspend fun checkLatestRelease(): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Say-Android-Updater")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext Result.success(null)
                }
                if (response.code == 401 || response.code == 403) {
                    return@withContext Result.failure(
                        IllegalStateException("تعذر الوصول للتحديثات — تأكد أن مستودع GitHub عام (Public) أو حاول لاحقاً.")
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل فحص التحديثات (رمز ${response.code}).")
                    )
                }
                val bodyStr = response.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                val tag = json.optString("tag_name", "").trim()
                if (tag.isBlank()) return@withContext Result.success(null)

                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)
                val notes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
                if (apkUrl.isBlank()) return@withContext Result.success(null)

                val info = AppReleaseInfo(
                    tagName = tag,
                    versionCodeEstimate = estimateVersionCodeFromTag(tag),
                    releaseNotes = notes,
                    apkDownloadUrl = apkUrl,
                    htmlUrl = htmlUrl,
                    apkSizeBytes = apkSize
                )
                if (isRemoteNewer(info.tagName)) {
                    Result.success(info)
                } else {
                    Result.success(null)
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("مفيش اتصال بالإنترنت حالياً لفحص التحديثات."))
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, "say-update.apk")
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "Say-Android-Updater")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل تحميل التحديث (رمز ${response.code}).")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("ملف التحديث فارغ."))
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            }
            onProgress(1f)
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("حدث خطأ أثناء تحميل التحديث. جرّب مرة أخرى."))
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openReleasesInBrowser(context: Context, url: String = RELEASES_PAGE_URL) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}

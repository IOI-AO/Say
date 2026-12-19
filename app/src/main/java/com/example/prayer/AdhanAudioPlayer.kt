package com.example.prayer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class AdhanAudioPlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var chimeJob: Job? = null

    fun playAdhan(customAudioUri: String?) {
        stop()
        if (!customAudioUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(customAudioUri)
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(context, uri)
                    setOnCompletionListener { stop() }
                    prepare()
                    start()
                }
                return
            } catch (e: Exception) {
                Log.w("AdhanAudioPlayer", "Custom Adhan URI failed, falling back to chime", e)
            }
        }
        playSereneChime()
    }

    private fun playSereneChime() {
        chimeJob = CoroutineScope(Dispatchers.IO).launch {
            try {
                val sampleRate = 22050
                val notes = doubleArrayOf(293.66, 329.63, 392.00, 440.00) // D4, E4, G4, A4 serene progression
                val noteDurationSec = 0.65
                val samplesPerNote = (sampleRate * noteDurationSec).toInt()
                val totalSamples = samplesPerNote * notes.size
                val buffer = ShortArray(totalSamples)

                for (nIdx in notes.indices) {
                    val freq = notes[nIdx]
                    val start = nIdx * samplesPerNote
                    for (i in 0 until samplesPerNote) {
                        val t = i.toDouble() / sampleRate
                        val envelope = exp(-3.2 * t) * (1.0 - exp(-40.0 * t))
                        val sample = (sin(2.0 * PI * freq * t) + 0.3 * sin(2.0 * PI * (freq * 2.0) * t)) * envelope
                        buffer[start + i] = (sample * 11000).toInt().coerceIn(-32767, 32767).toShort()
                    }
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                kotlinx.coroutines.delay((notes.size * noteDurationSec * 1000).toLong() + 200L)
                track.release()
            } catch (e: Exception) {
                Log.w("AdhanAudioPlayer", "Chime playback failed", e)
            }
        }
    }

    fun stop() {
        chimeJob?.cancel()
        chimeJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null
    }
}

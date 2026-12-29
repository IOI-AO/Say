package com.example.ai

import com.example.data.local.DailyReflectionEntity
import com.example.data.local.DailyTaskEntity
import com.example.data.local.FailureReason
import com.example.data.local.GymLogEntity
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier
import com.example.data.local.WalkMode
import com.example.data.local.WalkSessionEntity
import com.example.domain.ExerciseNormalizer
import com.example.domain.PlanDayDraft
import com.example.domain.StudyPlanParser
import com.example.domain.WalkMetricsCalculator
import com.example.prayer.DailyPrayerSchedule
import com.example.util.DateUtils
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

sealed interface AiAction {
    data class AddDailyTask(
        val title: String,
        val tier: TaskTier,
        val dateIso: String,
        val targetMinutes: Int = 0,
        val subtitle: String = ""
    ) : AiAction

    data class AddMultiDayPlan(
        val title: String,
        val startDateIso: String,
        val days: List<PlanDayDraft>
    ) : AiAction
}

data class AiInsightResponse(
    val text: String,
    val isPlaceholder: Boolean = true,
    val notice: String = "مساعد سَعْي الذكي — تحليل محلي فوري على بياناتك الفعلية بدون إنترنت",
    val action: AiAction? = null
)

data class UserAnalyticsSnapshot(
    val todayWeightedPercent: Int,
    val criticalCompleted: Int,
    val criticalTotal: Int,
    val exemptCountToday: Int,
    val weeklyProductivityPercent: Int,
    val previousWeekProductivityPercent: Int,
    val totalFocusMinutesThisWeek: Int,
    val gymLogs: List<GymLogEntity>,
    val recentReflections: List<DailyReflectionEntity>,
    val sleepDurationLabel: String,
    val hydrationLabel: String,
    val stepsLabel: String,
    val todayTasks: List<DailyTaskEntity> = emptyList(),
    val walkSessions: List<WalkSessionEntity> = emptyList(),
    val prayerSchedule: DailyPrayerSchedule? = null,
    val sleepDurationMinutes: Int = 0,
    val hydrationMl: Int = 0,
    val hydrationTargetMl: Int = 2500,
    val steps: Int = 0,
    val stepsTarget: Int = 8000,
    val bestDaySummary: String? = null,
    val weakestDaySummary: String? = null
)

interface AiRepository {
    suspend fun analyzeGymProgress(
        selectedCanonicalIdOrName: String?,
        logs: List<GymLogEntity>
    ): Result<AiInsightResponse>

    suspend fun askCompanion(
        userPrompt: String,
        snapshot: UserAnalyticsSnapshot
    ): Result<AiInsightResponse>
}

/**
 * Smart Arabic local coaching & analytics engine operating strictly on real user data
 * (tasks, focus sessions, walk/run sessions, canonical gym logs, Asyut prayer times,
 * reflections, sleep, hydration, and steps).
 */
class PlaceholderAiRepository : AiRepository {

    private var lastTopic: String = ""

    override suspend fun analyzeGymProgress(
        selectedCanonicalIdOrName: String?,
        logs: List<GymLogEntity>
    ): Result<AiInsightResponse> {
        if (logs.isEmpty()) {
            return Result.success(
                AiInsightResponse(
                    text = "تحليل التمارين الذكي:\nلسه مسجلتش أي مجموعة تمرين. أول ما تسجل وزن وتكرار، هحسبلك:\n• تطور القوة والوزن المتوقع لأقصى تكرار (e1RM)\n• رصد الثبات في الأوزان واقتراح الزيادة المناسبة\n• تنبيهات السلامة لو ظهر إرهاق أو دوخة."
                )
            )
        }

        val targetMatch = ExerciseNormalizer.normalize(selectedCanonicalIdOrName ?: logs.first().exerciseName)
        val series = logs.filter {
            it.exerciseCanonicalId == targetMatch.canonicalId ||
                it.exerciseName.equals(targetMatch.canonicalName, ignoreCase = true) ||
                it.exerciseName.equals(selectedCanonicalIdOrName, ignoreCase = true)
        }.sortedBy { it.timestampMs }

        if (series.isEmpty()) {
            return Result.success(
                AiInsightResponse(
                    text = "مفيش جلسات مسجلة لـ ${targetMatch.canonicalName} لحد دلوقتي.\nابدأ بتسجيل أول مجموعة، وبناءً عليها هقارنلك التطور في كل تمرين."
                )
            )
        }

        val firstLog = series.first()
        val latestLog = series.last()
        val delta = latestLog.weightKg - firstLog.weightKg
        val pct = if (firstLog.weightKg > 0f) (delta / firstLog.weightKg) * 100f else 0f
        val bestSet = series.maxByOrNull { estimate1Rm(it.weightKg, it.reps) } ?: latestLog
        val latest1Rm = estimate1Rm(latestLog.weightKg, latestLog.reps)
        val best1Rm = estimate1Rm(bestSet.weightKg, bestSet.reps)
        val totalVolume = latestLog.sets * latestLog.reps * latestLog.weightKg

        val isPlateau = series.size >= 3 &&
            series.takeLast(3).map { it.weightKg }.distinct().size == 1

        val relatedGroup = latestLog.muscleGroup
        val partner = logs.firstOrNull {
            it.muscleGroup.equals(relatedGroup, ignoreCase = true) &&
                it.exerciseCanonicalId != targetMatch.canonicalId
        }
        val recommendation = when {
            logs.any { it.feltDizzy || it.symptomFlag == "DIZZINESS" } ->
                "تنبيه سلامة مهم: فيه دوخة متسجلة مؤخراً — وقف زيادة الأوزان دلوقتي، ركّز على النوم والمياه والراحة."
            isPlateau ->
                "ملاحظة ثبات: وزنك ثابت آخر 3 جلسات (${formatKg(latestLog.weightKg)} كجم). جرّب تزوّد تكرار واحد في كل مجموعة أو ارفع الوزن +1.25 إلى +2.5 كجم الجلسة الجاية."
            delta > 0f ->
                "تقدم ممتاز! استمر على نفس النظام وزوّد الوزن تدريجياً لما تكمل ${latestLog.sets}×${latestLog.reps} بتكنيك نضيف."
            delta < 0f ->
                "في هبوط بسيط (${formatKg(delta)} كجم). ده طبيعي لو النوم أو الأكل قليل — راجع نومك واشرب مياه كويس قبل التمرين الجاي."
            else ->
                "بداية ثابتة. سجّل جلسة تانية علشان أقدر أقيسلك سرعة التطور."
        }

        val arrow = when {
            delta > 0f -> "صعود +${formatKg(delta)} كجم (+${"%.1f".format(Locale.US, pct)}%)"
            delta < 0f -> "هبوط ${formatKg(delta)} كجم"
            else -> "ثابت عند ${formatKg(latestLog.weightKg)} كجم"
        }

        val partnerLine = if (partner != null) {
            "\n• ترابط العضلة: فيه تمرين مساعد متسجل لنفس العضلة (${partner.exerciseName})."
        } else ""

        return Result.success(
            AiInsightResponse(
                text = "تحليل تمرين ${targetMatch.canonicalName} (${targetMatch.canonicalId}):\n" +
                    "• الاتجاه العام: $arrow عبر ${series.size} جلسات\n" +
                    "• أقصى وزن تقديري (1RM): ${formatKg(latest1Rm)} كجم (الأعلى: ${formatKg(best1Rm)} كجم)\n" +
                    "• حجم آخر جلسة: ${totalVolume.roundToInt()} كجم$partnerLine\n" +
                    "• التوصية الذكية: $recommendation"
            )
        )
    }

    override suspend fun askCompanion(
        userPrompt: String,
        snapshot: UserAnalyticsSnapshot
    ): Result<AiInsightResponse> {
        val q = normalizeArabic(userPrompt)
        val parsedAction = parseActionCommand(userPrompt)
        if (parsedAction != null) {
            return Result.success(
                when (parsedAction) {
                    is AiAction.AddDailyTask -> {
                        lastTopic = "task_added"
                        val dayText = if (parsedAction.dateIso == DateUtils.todayIso()) "اليوم" else parsedAction.dateIso
                        val minsText = if (parsedAction.targetMinutes > 0) " • ${parsedAction.targetMinutes} دقيقة" else ""
                        AiInsightResponse(
                            text = "تمت إضافة المهمة بنجاح:\n• ${parsedAction.title}\n• المستوى: ${parsedAction.tier.arabicTitle}$minsText\n• اليوم: $dayText",
                            action = parsedAction
                        )
                    }
                    is AiAction.AddMultiDayPlan -> {
                        lastTopic = "plan_added"
                        val previewLines = parsedAction.days.take(3).joinToString("\n") {
                            "  - اليوم ${it.dayNumber}: ${it.title}"
                        }
                        val more = if (parsedAction.days.size > 3) "\n  ... (+${parsedAction.days.size - 3} أيام أخرى)" else ""
                        AiInsightResponse(
                            text = "تم إنشاء خطة المراجعة وإضافتها بنجاح:\n• العنوان: ${parsedAction.title}\n• عدد الأيام: ${parsedAction.days.size} يوم (تبدأ ${parsedAction.startDateIso})\n$previewLines$more\n\nهتلاقي مهمة كل يوم ظاهرة لوحدها تلقائياً في صفحة اليوم وفي تبويب «الخطط».",
                            action = parsedAction
                        )
                    }
                }
            )
        }

        val prodDelta = snapshot.weeklyProductivityPercent - snapshot.previousWeekProductivityPercent
        val trendText = when {
            prodDelta > 0 -> "تحسن بنسبة +$prodDelta%"
            prodDelta < 0 -> "انخفاض بنسبة $prodDelta%"
            else -> "مستقر مقارنة بالأسبوع اللي فات"
        }

        val nextPrayer = computeNextPrayer(snapshot.prayerSchedule)
        val remainingCritical = snapshot.todayTasks.filter {
            it.tier == TaskTier.CRITICAL.name && it.effectiveState != TaskCompletionState.COMPLETED
        }
        val remainingImportant = snapshot.todayTasks.filter {
            it.tier == TaskTier.IMPORTANT.name && it.effectiveState == TaskCompletionState.PENDING
        }

        val reply = when {
            matchesAny(q, "سلام", "اهلا", "مرحبا", "ازيك", "عامل ايه", "صباح", "مساء", "هلا") -> {
                lastTopic = "greeting"
                buildGreetingBriefing(snapshot, remainingCritical, nextPrayer)
            }

            matchesAny(q, "صلاه", "صلاة", "اذان", "أذان", "فجر", "ظهر", "عصر", "مغرب", "عشاء", "مواقيت", "اسيوط", "أسيوط") -> {
                lastTopic = "prayer"
                buildPrayerFocusAdvice(snapshot, nextPrayer)
            }

            matchesAny(q, "اعمل ايه", "ابدا بايه", "اولوية", "اولويات", "خطه", "خطة", "رتب", "مهام", "النهارده", "دلوقتي", "نصيحه", "نصيحة") -> {
                lastTopic = "plan"
                buildActionPlan(snapshot, remainingCritical, remainingImportant, nextPrayer)
            }

            matchesAny(q, "مشي", "جري", "تراك", "لفه", "لفة", "كارديو", "سعرات", "سرعه", "سرعة", "pace") -> {
                lastTopic = "walk"
                buildWalkRunAnalysis(snapshot)
            }

            matchesAny(q, "تركيز", "بومودورو", "مذاكر", "تشتت", "موبايل", "سوشيال", "فوكس") -> {
                lastTopic = "focus"
                buildFocusStrategy(snapshot, remainingCritical, nextPrayer)
            }

            matchesAny(q, "نوم", "مياه", "ميه", "ماء", "شرب", "خطوات", "صحه", "صحة", "تعب", "ارهاق", "إرهاق", "استشفاء") -> {
                lastTopic = "health"
                buildHealthDiagnostic(snapshot)
            }

            matchesAny(q, "جيم", "تمرين", "وزن", "اوزان", "بنش", "عضل", "قوه", "قوة", "حديد") -> {
                lastTopic = "gym"
                buildGymCoachReply(snapshot)
            }

            matchesAny(q, "تعديل", "دليل", "مشكله", "مشكلة", "فوت", "كسل", "تسويف", "مش بخلص", "ليه", "سبب", "اسباب", "أسباب") -> {
                lastTopic = "playbook"
                buildRootCauseCoach(snapshot)
            }

            matchesAny(q, "جدول", "تنظيم", "بناء", "ابني", "اسبوع", "فراغ", "مضغوط", "وقت") -> {
                lastTopic = "schedule"
                buildScheduleAdvice(snapshot, trendText)
            }

            matchesAny(q, "انتاج", "أداء", "اداء", "تحليل", "ملخص", "تقييم", "نسبه", "نسبة", "معدل", "تطور") -> {
                lastTopic = "analytics"
                buildFullAnalyticsReport(snapshot, trendText, nextPrayer)
            }

            matchesAny(q, "اكتر", "أكثر", "تفاصيل", "وضح", "كمل") && lastTopic.isNotEmpty() -> {
                when (lastTopic) {
                    "walk" -> buildWalkRunAnalysis(snapshot)
                    "health" -> buildHealthDiagnostic(snapshot)
                    "gym" -> buildGymCoachReply(snapshot)
                    "prayer", "focus" -> buildFocusStrategy(snapshot, remainingCritical, nextPrayer)
                    else -> buildActionPlan(snapshot, remainingCritical, remainingImportant, nextPrayer)
                }
            }

            else -> buildFullAnalyticsReport(snapshot, trendText, nextPrayer)
        }

        return Result.success(AiInsightResponse(text = reply))
    }

    private fun buildGreetingBriefing(
        s: UserAnalyticsSnapshot,
        remainingCritical: List<DailyTaskEntity>,
        nextPrayer: NextPrayerInfo?
    ): String {
        val sb = StringBuilder()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greet = if (hour < 12) "صباح الخير!" else if (hour < 18) "مساء الخير!" else "مساء النور!"
        sb.append("$greet ده ملخصك السريع دلوقتي:\n")
        if (s.todayTasks.isEmpty()) {
            sb.append("• جدول النهارده فاضي وجاهز — ابدأ بإضافة 3 مهام ضرورية بس عشان يكون يومك مركز.\n")
        } else {
            sb.append("• إنجازك الموزون: ${s.todayWeightedPercent}% (باقي ${remainingCritical.size} من المهام الضرورية).\n")
        }
        val waterLeft = (s.hydrationTargetMl - s.hydrationMl).coerceAtLeast(0)
        sb.append("• المياه: ${s.hydrationMl}/${s.hydrationTargetMl} مل")
        sb.append(if (waterLeft > 0) " (فاضل ${waterLeft} مل ≈ ${(waterLeft + 249) / 250} كوبايات).\n" else " — ممتاز، حققت هدفك!\n")
        if (nextPrayer != null) {
            sb.append("• الأذان الجاي في ${nextPrayer.cityName}: ${nextPrayer.nameAr} الساعة ${nextPrayer.time12} (بعد ${nextPrayer.minutesRemaining} دقيقة).\n")
        }
        sb.append("تقدر تقولي: \"ضيف مهمة ... في الضروري\" أو تبعتلي خطة متعددة الأيام وأنا أضيفها فوراً.")
        return sb.toString()
    }

    private fun buildActionPlan(
        s: UserAnalyticsSnapshot,
        remainingCritical: List<DailyTaskEntity>,
        remainingImportant: List<DailyTaskEntity>,
        nextPrayer: NextPrayerInfo?
    ): String {
        if (s.todayTasks.isEmpty()) {
            return "جدولك لسه فاضي، وده أحلى وقت تبنيه بهدوء:\n" +
                "1. اكتب أهم 3 مهام ضرورية ليومك (مثلاً: صلاة، مذاكرة 60 دقيقة، مشي/تمرين).\n" +
                "2. ضيف مهمتين مهمين بس من غير ما تضغط نفسك.\n" +
                "3. سيّب الباقي اختياري، وابدأ بأصغر مهمة لمدة 10 دقايق علشان تكسر الكسل."
        }
        val sb = StringBuilder("خطتك العملية للوقت الجاي:\n")
        val step1 = remainingCritical.minByOrNull { if (it.targetMinutes > 0) it.targetMinutes else 30 }
        if (step1 != null) {
            val mins = if (step1.targetMinutes > 0) "${step1.targetMinutes} دقيقة" else "25–30 دقيقة"
            sb.append("1. ابدأ فوراً بـ \"${step1.title}\" ($mins) — لأنها من المهام الضرورية اللي بتفتح المكافأة.\n")
        } else {
            sb.append("1. ممتاز! خلّصت كل المهام الضرورية وفتحت مكافأتك النهارده!\n")
        }
        if (nextPrayer != null && nextPrayer.minutesRemaining in 15..95) {
            sb.append("2. عندك ${nextPrayer.minutesRemaining} دقيقة قبل أذان ${nextPrayer.nameAr} (${nextPrayer.time12}) — اقفل التركيز على ${(nextPrayer.minutesRemaining - 10).coerceIn(15, 60)} دقيقة عشان توقف مرتاح.\n")
        } else if (remainingImportant.isNotEmpty()) {
            sb.append("2. بعدها خد المهمة المهمة: \"${remainingImportant.first().title}\".\n")
        }
        val waterLeft = (s.hydrationTargetMl - s.hydrationMl).coerceAtLeast(0)
        val stepsLeft = (s.stepsTarget - s.steps).coerceAtLeast(0)
        if (waterLeft > 500 || stepsLeft > 2000) {
            sb.append("3. لصحتك: اشرب كوب مياه دلوقتي")
            if (stepsLeft > 1000) {
                val laps = (stepsLeft / 520).coerceAtLeast(1)
                sb.append(" ولسه قدامك $stepsLeft خطوة (حوالي $laps لفة على تراك 400م).")
            } else sb.append(".")
        } else {
            sb.append("3. في آخر اليوم اعمل المراجعة المسائية واكتب تعديل واحد بس لبكرة.")
        }
        return sb.toString()
    }

    private fun buildWalkRunAnalysis(s: UserAnalyticsSnapshot): String {
        val sessions = s.walkSessions
        if (sessions.isEmpty()) {
            return "تحليل المشي والجري:\nلسه مفيش تمارين مسجلة على صفحة التراك.\n" +
                "• نصيحة بداية: افتح صفحة المشي والجري واعمل 4 لفات (1.6 كم) مشي سريع — وبعد أول تمرين هحسبلك متوسط السرعة (Pace) وأقترحلك هدف أقوى للتمرين اللي بعده."
        }
        val totalKm = sessions.sumOf { it.distanceKm.toDouble() }.toFloat()
        val totalMins = sessions.sumOf { it.durationSeconds } / 60
        val totalKcal = sessions.sumOf { it.caloriesKcal }
        val runs = sessions.count { it.walkMode == WalkMode.RUN }
        val walks = sessions.size - runs
        val best = sessions.maxByOrNull { it.distanceKm }!!
        val paced = sessions.filter { it.avgPaceSecPerKm > 0 }
        val avgPace = if (paced.isNotEmpty()) paced.map { it.avgPaceSecPerKm }.average().roundToInt() else 0
        val latest = sessions.first()
        val nextGoalKm = WalkMetricsCalculator.formatDistanceKm((best.distanceKm + 0.4f).coerceAtLeast(1.6f))
        return "تحليل المشي والجري (من بياناتك الفعلية):\n" +
            "• عدد التمارين: ${sessions.size} ($walks مشي • $runs جري)\n" +
            "• إجمالي المسافة: ${WalkMetricsCalculator.formatDistanceKm(totalKm)} كم في $totalMins دقيقة (~$totalKcal سعرة)\n" +
            "• متوسط السرعة: ${WalkMetricsCalculator.formatPace(avgPace)} دقيقة/كم\n" +
            "• أطول تمرين: ${WalkMetricsCalculator.formatDistanceKm(best.distanceKm)} كم (${best.laps} لفة)\n" +
            "• آخر تمرين: ${WalkMetricsCalculator.formatDistanceKm(latest.distanceKm)} كم (${latest.steps} خطوة)\n" +
            "• التحدي الجاي المقترح: جرّب توصل لـ $nextGoalKm كم (+لفة تراك زيادة) وحافظ على نفس الوتيرة."
    }

    private fun buildHealthDiagnostic(s: UserAnalyticsSnapshot): String {
        val waterLeft = (s.hydrationTargetMl - s.hydrationMl).coerceAtLeast(0)
        val cupsLeft = (waterLeft + 249) / 250
        val stepsLeft = (s.stepsTarget - s.steps).coerceAtLeast(0)
        val lapsLeft = (stepsLeft / 520.0).roundToInt()
        val sleepNote = when {
            s.sleepDurationMinutes <= 0 -> "لسه مسجلتش ساعات النوم النهارده — سجّلها عشان أعرف تأثيرها على تركيزك."
            s.sleepDurationMinutes < 360 -> "نومك قليل جداً (${s.sleepDurationLabel}) — متضغطش نفسك النهارده ونام بدري ساعتين."
            s.sleepDurationMinutes < 420 -> "نومك متوسط (${s.sleepDurationLabel}) — حاول تزوّده 45–60 دقيقة."
            else -> "نومك ممتاز (${s.sleepDurationLabel})!"
        }
        val waterNote = if (waterLeft > 0) {
            "المياه: ${s.hydrationMl}/${s.hydrationTargetMl} مل — فاضل $waterLeft مل (حوالي $cupsLeft كوبايات)."
        } else {
            "المياه: ممتاز! حققت هدفك (${s.hydrationMl} مل)."
        }
        val stepsNote = if (stepsLeft > 0) {
            "الخطوات: ${s.steps}/${s.stepsTarget} — فاضل $stepsLeft خطوة (≈ $lapsLeft لفة على تراك 400م)."
        } else {
            "الخطوات: بطل! حققت هدفك (${s.steps} خطوة)."
        }
        return "تشخيص الصحة والاستشفاء:\n• النوم: $sleepNote\n• $waterNote\n• $stepsNote"
    }

    private fun buildPrayerFocusAdvice(s: UserAnalyticsSnapshot, nextPrayer: NextPrayerInfo?): String {
        val p = s.prayerSchedule
        if (p == null) return "مواقيت الصلاة بتتحدث تلقائياً لأسيوط أول ما تفتح التطبيق."
        val allFiveLine = p.prayers
            .filter { it.nameEn != "Sunrise" }
            .joinToString(" • ") { "${it.nameAr}: ${it.time12}" }
        val nextLine = if (nextPrayer != null) {
            "• الصلاة الجاية في ${nextPrayer.cityName}: ${nextPrayer.nameAr} الساعة ${nextPrayer.time12} (باقي ${nextPrayer.minutesRemaining} دقيقة)."
        } else {
            "• خلّصت مواقيت النهارده — استعد لصلاة الفجر بكرة."
        }
        val focusSuggestion = when {
            nextPrayer == null -> "ابدأ جلسة تركيز 45 دقيقة وبعدها راحة ونوم."
            nextPrayer.minutesRemaining < 20 -> "باقي وقت قصير على الأذان — استعد للصلاة الأول وبعدها افتح جلسة تركيز صافية."
            nextPrayer.minutesRemaining in 20..55 -> "أفضل مدة تركيز دلوقتي: ${nextPrayer.minutesRemaining - 10} دقيقة تخلص قبل الأذان مباشرة."
            else -> "أفضل مدة تركيز دلوقتي: جلسة 45–60 دقيقة مع درع حجب المشتتات قبل أذان ${nextPrayer.nameAr}."
        }
        return "مواقيت الصلاة ووقت التركيز:\n• $allFiveLine\n$nextLine\n• التوقيت الحالي: ${p.sourceLabel}\n• اقتراح التركيز: $focusSuggestion"
    }

    private fun buildFocusStrategy(
        s: UserAnalyticsSnapshot,
        remainingCritical: List<DailyTaskEntity>,
        nextPrayer: NextPrayerInfo?
    ): String {
        val topTask = remainingCritical.firstOrNull()?.title ?: "أهم مهمة قدامك"
        val blockMins = when {
            nextPrayer != null && nextPrayer.minutesRemaining in 25..70 -> nextPrayer.minutesRemaining - 10
            else -> 45
        }
        return "خطة تركيز مضادة للتشتت:\n" +
            "• إجمالي تركيزك الأسبوع ده: ${s.totalFocusMinutesThisWeek} دقيقة.\n" +
            "• ابدأ دلوقتي جلسة $blockMins دقيقة على: \"$topTask\".\n" +
            "• القاعدة الذهبية: اول 5 دقايق بس هم الأصعب — سيب الموبايل بعيد وفعّل درع التركيز من صفحة التركيز."
    }

    private fun buildGymCoachReply(s: UserAnalyticsSnapshot): String {
        val logs = s.gymLogs
        if (logs.isEmpty()) {
            return "لسه مسجلتش أي تمارين حديد.\nافتح صفحة التمارين وسجّل أول مجموعة، وأنا هتابعلك تطور الأوزان وأقصى وزن متوقع (1RM) وتنبيهات السلامة."
        }
        val latest = logs.first()
        val dizzyCount = logs.count { it.feltDizzy || it.symptomFlag == "DIZZINESS" }
        val distinctExercises = logs.map { it.exerciseCanonicalId.ifBlank { it.exerciseName } }.distinct().size
        val e1rm = estimate1Rm(latest.weightKg, latest.reps)
        return "ملخص تمارين القوة:\n" +
            "• إجمالي المجموعات المسجلة: ${logs.size} عبر $distinctExercises تمارين مختلفة.\n" +
            "• آخر تمرين: ${latest.exerciseName} — ${formatKg(latest.weightKg)} كجم (${latest.sets}×${latest.reps}) • e1RM: ${formatKg(e1rm)} كجم.\n" +
            if (dizzyCount > 0) "• تنبيه أمان: سجّلت دوخة $dizzyCount مرة — خفّف الحمل وتأكد من المياه والنوم."
            else "• حالتك ممتازة: حافظ على زيادة بسيطة في الوزن أو التكرار كل أسبوعين."
    }

    private fun buildRootCauseCoach(s: UserAnalyticsSnapshot): String {
        val missedReasons = s.todayTasks
            .filter { it.effectiveState == TaskCompletionState.MISSED && it.reasonCode.isNotBlank() }
            .groupingBy { it.reasonCode }
            .eachCount()
        val reflectionReasons = s.recentReflections
            .filter { it.failureReason.isNotBlank() && it.failureReason != FailureReason.NONE.name }
            .groupingBy { it.failureReason }
            .eachCount()
        val merged = (missedReasons.keys + reflectionReasons.keys).associateWith {
            (missedReasons[it] ?: 0) + (reflectionReasons[it] ?: 0)
        }
        val topCode = merged.maxByOrNull { it.value }?.key
        val topReason = FailureReason.entries.firstOrNull { it.name == topCode }
        val latestAdj = s.recentReflections.firstOrNull { it.singleAdjustment.isNotBlank() }?.singleAdjustment

        val sb = StringBuilder("تحليل العقبات والتعديلات:\n")
        if (topReason != null) {
            val fix = when (topReason) {
                FailureReason.TIME_PRESSURE -> "الحل: قلّل عدد المهام الضرورية بمهمة واحدة أو اربط كل مهمة بمدة محددة قبل صلاة."
                FailureReason.FATIGUE -> "الحل: راجع ساعات النوم والمياه، وسيّب المهام الصعبة لأول اليوم."
                FailureReason.DISTRACTION -> "الحل: فعّل درع التركيز قبل البدء وابعد الموبايل عن متناول إيدك."
                FailureReason.OVERSIZED_TASK -> "الحل: قسّم المهمة الكبيرة لنصّين كل نص 25 دقيقة."
                FailureReason.SCHEDULE_CONFLICT -> "الحل: ثبّت المواعيد المتغيرة في التقويم كأحداث مستقلة."
                else -> "الحل: اختار خطوة واحدة صغيرة تبدأ بيها بكرة بدون تأجيل."
            }
            sb.append("• أكتر سبب متكرر: ${topReason.arabicLabel}.\n• $fix\n")
        } else {
            sb.append("• مفيش أسباب فائتة متكررة لحد دلوقتي — ده مؤشر ممتاز!\n")
        }
        if (!latestAdj.isNullOrBlank()) {
            sb.append("• آخر تعديل في دليلك: \"$latestAdj\"")
        } else {
            sb.append("• سجّل مراجعة المساء (4 نقاط) عشان أبني معاك دليل تعديلات شخصي.")
        }
        return sb.toString()
    }

    private fun buildScheduleAdvice(s: UserAnalyticsSnapshot, trendText: String): String {
        val total = s.todayTasks.size
        val crit = s.todayTasks.count { it.tier == TaskTier.CRITICAL.name }
        val focusMins = s.todayTasks.sumOf { it.targetMinutes }
        return "تحليل جدولك وتنظيم الوقت:\n" +
            "• مهام اليوم: $total مهمة (منها $crit ضرورية • إجمالي تركيز مخطط: $focusMins دقيقة).\n" +
            "• اتجاه الأسبوع: ${s.weeklyProductivityPercent}% ($trendText).\n" +
            when {
                total == 0 -> "• جدولك فاضي حالياً! روح على \"جدولي الأسبوعي\" أو اضغط \"+ مهمة\" في صفحة اليوم وابنيه على مزاجك."
                crit > 7 -> "• تحذير: عندك $crit مهام ضرورية وده كتير. خلّي الضروري 3–6 مهام فقط علشان تقدر تلتزم يومياً."
                focusMins > 360 -> "• تحذير: جلسات التركيز فوق 6 ساعات — أضف راحات أو وزّعها على الأسبوع."
                else -> "• توازن جدولك ممتاز! حافظ على قاعدة \"3 ضروري + 2 مهم + اختياري\"."
            }
    }

    private fun buildFullAnalyticsReport(
        s: UserAnalyticsSnapshot,
        trendText: String,
        nextPrayer: NextPrayerInfo?
    ): String {
        val sb = StringBuilder("تقريرك التحليلي الشامل:\n")
        sb.append("• الإنتاجية الموزونة النهارده: ${s.todayWeightedPercent}% (الضروري: ${s.criticalCompleted}/${s.criticalTotal})\n")
        sb.append("• معدل الأسبوع: ${s.weeklyProductivityPercent}% ($trendText)\n")
        if (s.bestDaySummary != null) sb.append("• أفضل يوم: ${s.bestDaySummary}\n")
        if (s.weakestDaySummary != null) sb.append("• أضعف يوم: ${s.weakestDaySummary}\n")
        sb.append("• تركيز الأسبوع: ${s.totalFocusMinutesThisWeek} دقيقة\n")
        sb.append("• الصحة: النوم ${s.sleepDurationLabel} • المياه ${s.hydrationLabel} • الخطوات ${s.stepsLabel}\n")
        if (s.walkSessions.isNotEmpty()) {
            val km = s.walkSessions.sumOf { it.distanceKm.toDouble() }.toFloat()
            sb.append("• المشي والجري: ${s.walkSessions.size} تمرين (${WalkMetricsCalculator.formatDistanceKm(km)} كم)\n")
        }
        if (nextPrayer != null) {
            sb.append("• الأذان القادم (${nextPrayer.cityName}): ${nextPrayer.nameAr} ${nextPrayer.time12} (بعد ${nextPrayer.minutesRemaining} د)")
        }
        return sb.toString()
    }

    private data class NextPrayerInfo(
        val nameAr: String,
        val time12: String,
        val minutesRemaining: Int,
        val cityName: String
    )

    private fun computeNextPrayer(schedule: DailyPrayerSchedule?): NextPrayerInfo? {
        if (schedule == null) return null
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"))
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val next = schedule.prayers.firstOrNull {
            it.nameEn != "Sunrise" && it.minutesFromMidnight > nowMins
        } ?: return null
        val cityShort = schedule.cityLabel.substringBefore("،")
        return NextPrayerInfo(next.nameAr, next.time12, next.minutesFromMidnight - nowMins, cityShort)
    }

    private fun parseActionCommand(rawPrompt: String): AiAction? {
        val trimmed = rawPrompt.trim()
        if (trimmed.isBlank()) return null
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
        val firstNorm = normalizeArabic(lines.first())
        val today = DateUtils.todayIso()
        val startsTomorrow = matchesAny(firstNorm, "بكره", "غدا")
        val targetDate = if (startsTomorrow) DateUtils.shiftDate(today, 1) else today

        // 1. Multi-day plan: 2+ lines where user mentions plan/revision/schedule OR starts with "اليوم 1"
        val bodyLines = if (lines.size >= 2) lines.drop(1) else emptyList()
        val looksLikePlanHeader = lines.size >= 2 && (
            matchesAny(firstNorm, "خطه", "مراجعه", "جدول", "حفظ", "كورس", "ضيف خطه", "اضف خطه", "اعمل خطه", "انشئ خطه")
        )
        val firstLooksLikeDayList = lines.size >= 2 && (
            firstNorm.startsWith("اليوم 1") || firstNorm.startsWith("يوم 1") || firstNorm.startsWith("1-") || firstNorm.startsWith("1:") || firstNorm.startsWith("1)")
        )
        if (looksLikePlanHeader || firstLooksLikeDayList) {
            val planTitle = if (looksLikePlanHeader) {
                lines.first()
                    .replace(Regex("^(اعمل|انشئ|اضف|أضف|ضيف|زود|سجل|عايز)\\s+(لي\\s+)?(خطه|خطة|جدول)\\s*"), "")
                    .replace(Regex("[:：]+$"), "")
                    .replace(Regex("\\s*(تبدا|تبدأ)\\s*(بكره|بكرة|غدا|غداً|اليوم|النهارده)\\s*$"), "")
                    .trim()
                    .ifBlank { "خطة مراجعة" }
            } else {
                "خطة مراجعة"
            }
            val parseInput = if (looksLikePlanHeader) bodyLines.joinToString("\n") else lines.joinToString("\n")
            val days = StudyPlanParser.parseLinesToDays(parseInput)
            if (days.isNotEmpty()) {
                return AiAction.AddMultiDayPlan(
                    title = planTitle.take(60),
                    startDateIso = targetDate,
                    days = days
                )
            }
        }

        // 2. Single-line task add command
        if (lines.size == 1) {
            val addPrefix = Regex(
                """^(?:اضف|أضف|ضيف|زود|زوّد|سجل|سجّل|حط|حطلي|اعمل)\s+(?:لي\s+)?(?:مهمة|مهمه|تاسك)?\s*(.+)$"""
            )
            val match = addPrefix.find(trimmed) ?: return null
            var content = match.groupValues[1].trim()
            if (content.length < 2) return null

            val normContent = normalizeArabic(content)
            val tier = when {
                matchesAny(normContent, "ضروري", "اساسي", "مستوى 1", "المستوى الاول", "اولويه قصوى") -> TaskTier.CRITICAL
                matchesAny(normContent, "اضافي", "اختياري", "مستوى 3", "المستوى الثالث") -> TaskTier.OPTIONAL
                matchesAny(normContent, "مهم", "مستوى 2", "المستوى الثاني") -> TaskTier.IMPORTANT
                else -> TaskTier.IMPORTANT
            }
            val duration = Regex("""(\d{1,3})\s*(?:دقيقة|دقايق|دقيقه|د|min|m)(?=\s|$)""", RegexOption.IGNORE_CASE)
                .find(content)?.groupValues?.get(1)?.toIntOrNull() ?: 0

            content = content
                .replace(Regex("""(?:^|\s)(?:في|ف|ب|ك)?\s*(?:ال)?(?:ضروري|ضرورية|ضروريه|اساسي|أساسي|مهم|مهمة|مهمه|اضافي|إضافي|اختياري|اختياريه|مستوى\s*[123])(?=\s|$)"""), " ")
                .replace(Regex("""(?:^|\s)(?:بكره|بكرة|غدا|غداً|اليوم|النهارده)(?=\s|$)"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()

            if (content.length < 2) return null
            return AiAction.AddDailyTask(
                title = content.take(80),
                tier = tier,
                dateIso = targetDate,
                targetMinutes = duration,
                subtitle = "أضافها المساعد الذكي"
            )
        }

        return null
    }

    private fun estimate1Rm(weight: Float, reps: Int): Float {
        if (weight <= 0f || reps <= 0) return 0f
        return if (reps == 1) weight else weight * (1f + reps / 30f)
    }

    private fun normalizeArabic(text: String): String =
        text.lowercase(Locale.getDefault())
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")

    private fun matchesAny(text: String, vararg keywords: String): Boolean =
        keywords.any { normalizeArabic(it) in text }

    private fun formatKg(v: Float): String =
        if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
}

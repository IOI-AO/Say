package com.example.domain

/**
 * Parses a multi-line Arabic or English revision/study schedule into ordered day items.
 * Supports formats like:
 * - "اليوم 1: مراجعة الدرس الأول"
 * - "يوم 2 - حل تمارين"
 * - "1) الفصل الأول"
 * - "1. مقدمة"
 * - "- صفحة 1 إلى 5"
 * - Plain lines (each line becomes a sequential day)
 */
data class PlanDayDraft(
    val dayNumber: Int,
    val title: String,
    val details: String = ""
)

object StudyPlanParser {

    private val dayPrefixRegex = Regex(
        """^(?:اليوم|يوم|day)\s*(\d+)\s*[:\-–—.)،]?\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val numericPrefixRegex = Regex("""^(\d+)\s*[:\-–—.)]\s*(.+)$""")
    private val bulletPrefixRegex = Regex("""^[-•*]\s*(.+)$""")

    fun parseLinesToDays(rawText: String): List<PlanDayDraft> {
        val rawLines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val drafts = mutableListOf<PlanDayDraft>()
        rawLines.forEach { line ->
            val dayMatch = dayPrefixRegex.find(line)
            val numMatch = numericPrefixRegex.find(line)
            val bulletMatch = bulletPrefixRegex.find(line)

            val explicitDay: Int?
            val body: String
            when {
                dayMatch != null -> {
                    explicitDay = dayMatch.groupValues[1].toIntOrNull()
                    body = dayMatch.groupValues[2].trim()
                }
                numMatch != null -> {
                    explicitDay = numMatch.groupValues[1].toIntOrNull()
                    body = numMatch.groupValues[2].trim()
                }
                bulletMatch != null -> {
                    explicitDay = null
                    body = bulletMatch.groupValues[1].trim()
                }
                else -> {
                    explicitDay = null
                    body = line
                }
            }

            if (body.isNotBlank()) {
                val (titlePart, detailsPart) = if (" | " in body) {
                    val split = body.split(" | ", limit = 2)
                    split[0].trim() to split.getOrElse(1) { "" }.trim()
                } else {
                    body to ""
                }
                drafts += PlanDayDraft(
                    dayNumber = explicitDay ?: (drafts.size + 1),
                    title = titlePart.take(120),
                    details = detailsPart.take(200)
                )
            }
        }
        return drafts
    }
}

package com.example.domain

import java.util.Locale

data class CanonicalExerciseMatch(
    val canonicalId: String,
    val canonicalName: String,
    val muscleGroup: String,
    val confidence: Float // 0..1; low-confidence (< 0.7) prompts user confirmation
)

object ExerciseNormalizer {
    private data class CanonicalRule(
        val id: String,
        val name: String,
        val muscleGroup: String,
        val aliases: List<String>
    )

    private val rules = listOf(
        CanonicalRule(
            id = "bench_press_db",
            name = "Dumbbell Bench Press",
            muscleGroup = "Chest",
            aliases = listOf("db bench", "dumbbell bench", "flat db press", "flat dumbbell", "بنش دمبل", "صدر دمبل", "chest press")
        ),
        CanonicalRule(
            id = "bench_press_incline",
            name = "Incline Dumbbell Press",
            muscleGroup = "Chest",
            aliases = listOf("incline db", "incline press", "incline bench", "انكلاين", "علوي دمبل", "upper chest")
        ),
        CanonicalRule(
            id = "lat_pulldown",
            name = "Lat Pulldown",
            muscleGroup = "Back",
            aliases = listOf("lat pull", "pulldown", "سحب عالي", "لات بول", "pull down")
        ),
        CanonicalRule(
            id = "seated_row",
            name = "Seated Cable Row",
            muscleGroup = "Back",
            aliases = listOf("cable row", "seated row", "row", "سحب أرضي", "سحب ارضي", "ظهر كيبل")
        ),
        CanonicalRule(
            id = "shoulder_press_db",
            name = "Dumbbell Shoulder Press",
            muscleGroup = "Shoulders",
            aliases = listOf("shoulder press", "ohp", "overhead press", "كتف دمبل", "ضغط كتف")
        ),
        CanonicalRule(
            id = "squat",
            name = "Goblet / Barbell Squat",
            muscleGroup = "Legs",
            aliases = listOf("squat", "goblet squat", "back squat", "سكوات", "رجل")
        ),
        CanonicalRule(
            id = "bicep_curl",
            name = "Dumbbell Bicep Curl",
            muscleGroup = "Arms",
            aliases = listOf("bicep curl", "db curl", "curl", "باي", "بايسبس")
        ),
        CanonicalRule(
            id = "tricep_pushdown",
            name = "Tricep Cable Pushdown",
            muscleGroup = "Arms",
            aliases = listOf("tricep", "pushdown", "تراي", "ترايسبس")
        )
    )

    fun normalize(rawName: String, fallbackGroup: String = "Full Body"): CanonicalExerciseMatch {
        val clean = rawName.trim().lowercase(Locale.US)
        if (clean.isEmpty()) {
            return CanonicalExerciseMatch("custom_unknown", rawName.trim(), fallbackGroup, 0.0f)
        }

        for (rule in rules) {
            if (clean == rule.name.lowercase(Locale.US)) {
                return CanonicalExerciseMatch(rule.id, rule.name, rule.muscleGroup, 1.0f)
            }
        }
        for (rule in rules) {
            if (rule.aliases.any { clean.contains(it) }) {
                return CanonicalExerciseMatch(rule.id, rule.name, rule.muscleGroup, 0.85f)
            }
        }
        val slug = clean.replace(Regex("[^a-z0-9\\u0600-\\u06FF]+"), "_").trim('_')
        return CanonicalExerciseMatch(
            canonicalId = "custom_${slug.ifEmpty { "lift" }}",
            canonicalName = rawName.trim(),
            muscleGroup = fallbackGroup,
            confidence = 0.45f
        )
    }
}

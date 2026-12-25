package dev.aums.blink.data.grades

import java.util.Locale

/**
 * Locally computed credit-weighted SGPA from grade letters, with no extra
 * portal fetch. O=10, A+=9, A=8, B+=7, B=6, C+=5, C=4, P=3, and F/RA count as
 * backlogs worth 0 points while keeping their credits in the denominator.
 * Catalog P/F and bracketed Live-in-Labs rows are excluded, unknown graded
 * course codes assume 3 credits, and the credits page can override any editable
 * course (0 excludes it).
 */
data class WeightedSgpa(
    val value: Double,
    val letter: String,
    val gradedCount: Int,
    val passedCount: Int,
    val backlogCount: Int,
    val totalCredits: Int = 0,
    val assumedCodes: List<String> = emptyList(),
) {
    val formatted: String get() = String.format(Locale.US, "%.2f", value)
    val hasAssumedCredits: Boolean get() = assumedCodes.isNotEmpty()
}

/** Resolved credits and editability for one course code on the credits page. */
data class CourseCredit(
    val code: String,
    val catalogCredits: Int?,
    val category: String?,
    val excludedReason: String?,
    val overrideCredits: Int?,
    val resolvedCredits: Int,
    val assumed: Boolean,
    val gradeRecognized: Boolean,
) {
    val editable: Boolean get() = excludedReason == null && gradeRecognized
    val locked: Boolean get() = !editable
    val counted: Boolean get() = editable && resolvedCredits > 0
}

object GradeCalculator {

    const val DEFAULT_UNKNOWN_CREDITS = 3
    const val MIN_OVERRIDE_CREDITS = 0
    const val MAX_OVERRIDE_CREDITS = 20

    private val pointsByGrade: Map<String, Double> = mapOf(
        "O" to 10.0,
        "A+" to 9.0,
        "A" to 8.0,
        "B+" to 7.0,
        "B" to 6.0,
        "C+" to 5.0,
        "C" to 4.0,
        "P" to 3.0,
        "F" to 0.0,
        "RA" to 0.0,
    )

    private val bands: List<Pair<String, Double>> = listOf(
        "O" to 10.0,
        "A+" to 9.0,
        "A" to 8.0,
        "B+" to 7.0,
        "B" to 6.0,
        "C+" to 5.0,
        "C" to 4.0,
        "P" to 3.0,
    )

    private val backlogGrades = setOf("F", "RA")

    fun normalize(grade: String): String = grade.trim().uppercase(Locale.US)

    fun isBacklog(grade: String): Boolean = normalize(grade) in backlogGrades

    fun pointsFor(grade: String): Double? = pointsByGrade[normalize(grade)]

    fun letterFor(sgpa: Double): String =
        bands.firstOrNull { (_, min) -> sgpa >= min }?.first ?: "F"

    /** Resolves catalog credits, exclusions, overrides, and the 3-credit assumption. */
    fun creditFor(
        rawCode: String,
        overrides: Map<String, Int> = emptyMap(),
    ): CourseCredit {
        val code = CurriculumCredits.normalizeCode(rawCode)
        val excludedReason = CurriculumCredits.excludedReasonFor(code)
        val catalogCredits = CurriculumCredits.creditFor(code)
        val category = CurriculumCredits.categoryFor(code)
        val overrideCredits = if (excludedReason == null) {
            overrides[code]?.coerceIn(MIN_OVERRIDE_CREDITS, MAX_OVERRIDE_CREDITS)
        } else {
            null
        }
        val resolvedCredits = when {
            excludedReason != null -> 0
            overrideCredits != null -> overrideCredits
            catalogCredits != null -> catalogCredits
            else -> DEFAULT_UNKNOWN_CREDITS
        }
        val assumed = excludedReason == null &&
            catalogCredits == null &&
            overrideCredits == null
        return CourseCredit(
            code = code,
            catalogCredits = catalogCredits,
            category = category,
            excludedReason = excludedReason,
            overrideCredits = overrideCredits,
            resolvedCredits = resolvedCredits,
            assumed = assumed,
            gradeRecognized = true,
        )
    }

    /**
     * Credits and editability for one grade entry. Excluded P/F and
     * Live-in-Labs rows plus entries whose grade is not in the scale are locked.
     */
    fun creditFor(
        entry: GradeEntry,
        overrides: Map<String, Int> = emptyMap(),
    ): CourseCredit {
        val recognized = pointsFor(entry.grade) != null
        return creditFor(entry.courseCode, overrides).copy(gradeRecognized = recognized)
    }

    fun weightedSgpa(
        entries: List<GradeEntry>,
        overrides: Map<String, Int> = emptyMap(),
    ): WeightedSgpa? {
        var weightedPoints = 0.0
        var totalCredits = 0
        var gradedCount = 0
        var passedCount = 0
        var backlogCount = 0
        val assumedCodes = mutableListOf<String>()

        for (entry in entries) {
            val resolution = creditFor(entry, overrides)
            if (!resolution.counted) continue
            val points = pointsFor(entry.grade) ?: continue
            val credits = resolution.resolvedCredits
            weightedPoints += points * credits
            totalCredits += credits
            gradedCount += 1
            if (isBacklog(entry.grade)) {
                backlogCount += 1
            } else {
                passedCount += 1
            }
            if (resolution.assumed) {
                val code = resolution.code.ifEmpty { entry.courseCode.trim() }
                if (code.isNotEmpty() && code !in assumedCodes) assumedCodes += code
            }
        }

        if (gradedCount == 0 || totalCredits <= 0) return null
        val average = weightedPoints / totalCredits
        return WeightedSgpa(
            value = average,
            letter = letterFor(average),
            gradedCount = gradedCount,
            passedCount = passedCount,
            backlogCount = backlogCount,
            totalCredits = totalCredits,
            assumedCodes = assumedCodes,
        )
    }

    /** Backlog papers first, then course code ascending. */
    fun sortForDisplay(entries: List<GradeEntry>): List<GradeEntry> =
        entries.sortedWith(
            compareBy<GradeEntry> { entry -> if (isBacklog(entry.grade)) 0 else 1 }
                .thenBy { entry -> entry.courseCode.uppercase(Locale.US) },
        )
}

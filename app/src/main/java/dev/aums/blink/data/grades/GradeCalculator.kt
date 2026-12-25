package dev.aums.blink.data.grades

import java.util.Locale

/**
 * Locally computed credit-weighted SGPA from grade letters, with no extra
 * portal fetch. The grade-point scale follows Amrita School of Computing
 * B.Tech Regulations 2023 (R.16.2): O=10, A+=9.5, A=9, B+=8, B=7, C=6, P=5,
 * and F/FA/I worth 0. `RA` remains a portal alias for a failed backlog (0),
 * and `W` is withheld (excluded, result provisional). Catalog P/F and bracketed
 * Live-in-Labs rows are excluded, unknown course codes assume 3 credits, and
 * the credits page can override any editable course (0 excludes it).
 */
data class WeightedSgpa(
    val value: Double,
    val letter: String,
    val gradedCount: Int,
    val passedCount: Int,
    val backlogCount: Int,
    val totalCredits: Int = 0,
    val assumedCodes: List<String> = emptyList(),
    val withheldCodes: List<String> = emptyList(),
    val unsupportedCodes: List<String> = emptyList(),
    val incompleteCodes: List<String> = emptyList(),
) {
    val formatted: String get() = String.format(Locale.US, "%.2f", value)
    val hasAssumedCredits: Boolean get() = assumedCodes.isNotEmpty()
    val isProvisional: Boolean
        get() = withheldCodes.isNotEmpty() || unsupportedCodes.isNotEmpty()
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
    val withheld: Boolean = false,
    val incomplete: Boolean = false,
    val gradePoint: Double? = null,
) {
    val editable: Boolean get() = excludedReason == null && gradeRecognized && !withheld
    val locked: Boolean get() = !editable
    val counted: Boolean get() = editable && resolvedCredits > 0
}

object GradeCalculator {

    const val DEFAULT_UNKNOWN_CREDITS = 3
    const val MIN_OVERRIDE_CREDITS = 0
    const val MAX_OVERRIDE_CREDITS = 20

    // Amrita School of Computing B.Tech Regulations 2023, R.16.2.
    // `RA` is retained as AUMS's portal label for a failed backlog.
    private val pointsByGrade: Map<String, Double> = mapOf(
        "O" to 10.0,
        "A+" to 9.5,
        "A" to 9.0,
        "B+" to 8.0,
        "B" to 7.0,
        "C" to 6.0,
        "P" to 5.0,
        "F" to 0.0,
        "FA" to 0.0,
        "I" to 0.0,
        "RA" to 0.0,
    )

    private val bands: List<Pair<String, Double>> = listOf(
        "O" to 10.0,
        "A+" to 9.5,
        "A" to 9.0,
        "B+" to 8.0,
        "B" to 7.0,
        "C" to 6.0,
        "P" to 5.0,
    )

    private val backlogGrades = setOf("F", "FA", "RA")
    private val incompleteGrades = setOf("I")
    private val withheldGrades = setOf("W")

    fun normalize(grade: String): String = grade.trim().uppercase(Locale.US)

    fun isBacklog(grade: String): Boolean = normalize(grade) in backlogGrades

    fun isIncomplete(grade: String): Boolean = normalize(grade) in incompleteGrades

    fun isWithheld(grade: String): Boolean = normalize(grade) in withheldGrades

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
     * Live-in-Labs rows, withheld `W` grades, and grades outside the scale are
     * locked and excluded from the numeric SGPA.
     */
    fun creditFor(
        entry: GradeEntry,
        overrides: Map<String, Int> = emptyMap(),
    ): CourseCredit {
        val base = creditFor(entry.courseCode, overrides)
        val grade = normalize(entry.grade)
        val excluded = base.excludedReason != null
        val points = pointsFor(grade)
        return base.copy(
            gradeRecognized = points != null,
            withheld = !excluded && grade in withheldGrades,
            incomplete = !excluded && grade in incompleteGrades,
            gradePoint = points,
        )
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
        val withheldCodes = mutableListOf<String>()
        val unsupportedCodes = mutableListOf<String>()
        val incompleteCodes = mutableListOf<String>()

        for (entry in entries) {
            val resolution = creditFor(entry, overrides)
            if (resolution.excludedReason != null) continue
            val code = resolution.code.ifEmpty { entry.courseCode.trim() }

            if (resolution.withheld) {
                if (code.isNotEmpty() && code !in withheldCodes) withheldCodes += code
                continue
            }
            if (!resolution.gradeRecognized) {
                if (code.isNotEmpty() && code !in unsupportedCodes) unsupportedCodes += code
                continue
            }
            if (!resolution.counted) continue

            val points = resolution.gradePoint ?: continue
            val credits = resolution.resolvedCredits
            weightedPoints += points * credits
            totalCredits += credits
            gradedCount += 1
            when {
                isBacklog(entry.grade) -> backlogCount += 1
                isIncomplete(entry.grade) -> {
                    if (code.isNotEmpty() && code !in incompleteCodes) incompleteCodes += code
                }
                else -> passedCount += 1
            }
            if (resolution.assumed) {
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
            withheldCodes = withheldCodes,
            unsupportedCodes = unsupportedCodes,
            incompleteCodes = incompleteCodes,
        )
    }

    /** Backlog papers first, then course code ascending. */
    fun sortForDisplay(entries: List<GradeEntry>): List<GradeEntry> =
        entries.sortedWith(
            compareBy<GradeEntry> { entry -> if (isBacklog(entry.grade)) 0 else 1 }
                .thenBy { entry -> entry.courseCode.uppercase(Locale.US) },
        )
}

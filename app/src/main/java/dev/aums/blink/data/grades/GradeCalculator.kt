package dev.aums.blink.data.grades

import java.util.Locale

/**
 * Expected SGPA computed locally from grade letters, with no extra portal
 * fetch. Equal weight per graded course; O=10, A+=9, A=8, B+=7, B=6, C+=5,
 * C=4, P=3, and F/RA count as backlogs worth 0.
 */
data class ExpectedSgpa(
    val value: Double,
    val letter: String,
    val gradedCount: Int,
    val passedCount: Int,
    val backlogCount: Int,
) {
    val formatted: String get() = String.format(Locale.US, "%.2f", value)
}

object GradeCalculator {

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

    fun expectedSgpa(entries: List<GradeEntry>): ExpectedSgpa? {
        val recognized = entries.mapNotNull { entry ->
            pointsFor(entry.grade)?.let { points -> entry to points }
        }
        if (recognized.isEmpty()) return null
        val average = recognized.sumOf { it.second } / recognized.size
        val backlogs = recognized.count { isBacklog(it.first.grade) }
        return ExpectedSgpa(
            value = average,
            letter = letterFor(average),
            gradedCount = recognized.size,
            passedCount = recognized.size - backlogs,
            backlogCount = backlogs,
        )
    }

    /** Backlog papers first, then course code ascending. */
    fun sortForDisplay(entries: List<GradeEntry>): List<GradeEntry> =
        entries.sortedWith(
            compareBy<GradeEntry> { entry -> if (isBacklog(entry.grade)) 0 else 1 }
                .thenBy { entry -> entry.courseCode.uppercase(Locale.US) },
        )
}

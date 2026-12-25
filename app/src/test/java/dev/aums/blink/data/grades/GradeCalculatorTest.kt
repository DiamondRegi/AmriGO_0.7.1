package dev.aums.blink.data.grades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeCalculatorTest {

    private fun entry(code: String, grade: String): GradeEntry =
        GradeEntry(
            semester = "5",
            courseCode = code,
            courseName = "Course $code",
            academicTermPeriod = "2026-2027 Odd Semester",
            type = "Regular",
            grade = grade,
        )

    @Test
    fun weightedSgpa_usesEqualWeightLetterMapping() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("A", "O"),
                entry("B", "A+"),
                entry("C", "A"),
                entry("D", "B+"),
                entry("E", "B"),
                entry("F", "C+"),
                entry("G", "C"),
                entry("H", "P"),
            ),
        )!!
        // (10+9+8+7+6+5+4+3) / 8 = 6.5
        assertEquals(6.5, result.value, 0.0001)
        assertEquals("B", result.letter)
        assertEquals(8, result.gradedCount)
        assertEquals(8, result.passedCount)
        assertEquals(0, result.backlogCount)
        assertEquals("6.50", result.formatted)
    }

    @Test
    fun weightedSgpa_countsBacklogsAsZeroAndPasses() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("A", "A+"),
                entry("B", "A"),
                entry("C", "B+"),
                entry("D", "F"),
            ),
        )!!
        // (9+8+7+0)/4 = 6.0
        assertEquals(6.0, result.value, 0.0001)
        assertEquals("B", result.letter)
        assertEquals(1, result.backlogCount)
        assertEquals(3, result.passedCount)
    }

    @Test
    fun weightedSgpa_treatsRaAsBacklogAndNormalizesCase() {
        assertTrue(GradeCalculator.isBacklog(" ra "))
        assertTrue(GradeCalculator.isBacklog("F"))
        assertFalse(GradeCalculator.isBacklog("A+"))
        assertEquals(10.0, GradeCalculator.pointsFor(" o ")!!, 0.0)
        val result = GradeCalculator.weightedSgpa(listOf(entry("A", "O"), entry("B", "ra")))!!
        assertEquals(5.0, result.value, 0.0001)
        assertEquals(1, result.backlogCount)
    }


    @Test
    fun weightedSgpa_weightsCatalogCreditsAndAssumesThreeForUnknownCodes() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE101", "O"),
                entry("26AIE102", "A"),
                entry("99XYZ999", "B"),
            ),
        )!!
        // (10*4 + 8*3 + 6*3) / (4+3+3) = 82 / 10 = 8.20
        assertEquals(8.2, result.value, 0.0001)
        assertEquals("8.20", result.formatted)
        assertEquals("A", result.letter)
        assertEquals(10, result.totalCredits)
        assertEquals(3, result.gradedCount)
        assertEquals(listOf("99XYZ999"), result.assumedCodes)
        assertTrue(result.hasAssumedCredits)
    }

    @Test
    fun weightedSgpa_excludesCatalogPfAndLiveInLabsFromWeightedTotal() {
        val pf = GradeCalculator.creditFor(entry("23LSE201", "O"))
        assertTrue(pf.locked)
        assertTrue(pf.excludedReason != null)
        assertFalse(pf.counted)
        val lab = GradeCalculator.creditFor(entry("23LIV390", "P"))
        assertTrue(lab.locked)
        assertEquals("Live-in-Labs", lab.excludedReason)

        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("23LSE201", "O"),
                entry("23LIV390", "P"),
                entry("26AIE101", "A"),
            ),
        )!!
        assertEquals(8.0, result.value, 0.0001)
        assertEquals(4, result.totalCredits)
        assertEquals(1, result.gradedCount)
        assertEquals(0, result.backlogCount)
    }

    @Test
    fun weightedSgpa_appliesCreditOverrides() {
        val entries = listOf(
            entry("26AIE101", "O"),
            entry("26AIE102", "A"),
        )
        val zeroed = GradeCalculator.weightedSgpa(entries, mapOf("26AIE101" to 0))!!
        assertEquals(8.0, zeroed.value, 0.0001)
        assertEquals(3, zeroed.totalCredits)
        assertEquals(1, zeroed.gradedCount)

        val custom = GradeCalculator.weightedSgpa(entries, mapOf("26AIE101" to 2))!!
        // (10*2 + 8*3) / 5 = 44 / 5 = 8.80
        assertEquals(8.8, custom.value, 0.0001)
        assertEquals(5, custom.totalCredits)

        val unknown = GradeCalculator.weightedSgpa(
            listOf(entry("99XYZ999", "B")),
            mapOf("99XYZ999" to 4),
        )!!
        assertEquals(6.0, unknown.value, 0.0001)
        assertEquals(4, unknown.totalCredits)
        assertFalse(unknown.hasAssumedCredits)
    }

    @Test
    fun weightedSgpa_backlogCreditsStayInTheDenominator() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE101", "O"),
                entry("26AIE102", "F"),
            ),
        )!!
        // (10*4 + 0*3) / 7 = 5.714...
        assertEquals(40.0 / 7.0, result.value, 0.0001)
        assertEquals(7, result.totalCredits)
        assertEquals(1, result.backlogCount)
        assertEquals(1, result.passedCount)
    }

    @Test
    fun weightedSgpa_returnsNullWithoutRecognizedGrades() {
        assertNull(GradeCalculator.weightedSgpa(emptyList()))
        assertNull(GradeCalculator.weightedSgpa(listOf(entry("A", "W"))))
    }

    @Test
    fun letterFor_floorsToHighestGradeBand() {
        assertEquals("O", GradeCalculator.letterFor(10.0))
        assertEquals("A+", GradeCalculator.letterFor(9.5))
        assertEquals("A+", GradeCalculator.letterFor(9.0))
        assertEquals("A", GradeCalculator.letterFor(8.75))
        assertEquals("B+", GradeCalculator.letterFor(7.63))
        assertEquals("P", GradeCalculator.letterFor(3.0))
        assertEquals("F", GradeCalculator.letterFor(2.9))
    }

    @Test
    fun sortForDisplay_putsBacklogsFirstThenCodeOrder() {
        val sorted = GradeCalculator.sortForDisplay(
            listOf(
                entry("24PHY105", "A"),
                entry("24CYS102", "O"),
                entry("24MAT109", "F"),
                entry("23ENG101", "A+"),
                entry("24CYS101", "RA"),
            ),
        )
        assertEquals(
            listOf("24CYS101", "24MAT109", "23ENG101", "24CYS102", "24PHY105"),
            sorted.map { it.courseCode },
        )
    }
}

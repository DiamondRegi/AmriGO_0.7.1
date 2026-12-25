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
    fun pointsFor_matchesRegulations2023Scale() {
        assertEquals(10.0, GradeCalculator.pointsFor("O")!!, 0.0)
        assertEquals(9.5, GradeCalculator.pointsFor("A+")!!, 0.0)
        assertEquals(9.0, GradeCalculator.pointsFor("A")!!, 0.0)
        assertEquals(8.0, GradeCalculator.pointsFor("B+")!!, 0.0)
        assertEquals(7.0, GradeCalculator.pointsFor("B")!!, 0.0)
        assertEquals(6.0, GradeCalculator.pointsFor("C")!!, 0.0)
        assertEquals(5.0, GradeCalculator.pointsFor("P")!!, 0.0)
        assertEquals(0.0, GradeCalculator.pointsFor("F")!!, 0.0)
        assertEquals(0.0, GradeCalculator.pointsFor("FA")!!, 0.0)
        assertEquals(0.0, GradeCalculator.pointsFor("I")!!, 0.0)
        assertEquals(0.0, GradeCalculator.pointsFor("RA")!!, 0.0)
        assertNull(GradeCalculator.pointsFor("W"))
        assertNull(GradeCalculator.pointsFor("C+"))
    }

    @Test
    fun weightedSgpa_normalCreditsAndGrades() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE101", "A"),
                entry("26AIE102", "B+"),
                entry("TEST1", "O"),
            ),
            mapOf("TEST1" to 1),
        )!!
        // (4*9 + 3*8 + 1*10) / 8 = 70 / 8 = 8.75
        assertEquals(8.75, result.value, 0.0001)
        assertEquals("8.75", result.formatted)
        assertEquals("B+", result.letter)
        assertEquals(8, result.totalCredits)
        assertEquals(3, result.gradedCount)
        assertFalse(result.isProvisional)
    }

    @Test
    fun weightedSgpa_countsFailedCourseInDenominator() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("A", "A"),
                entry("B", "F"),
            ),
        )!!
        // (3*9 + 3*0) / 6 = 27 / 6 = 4.50
        assertEquals(4.5, result.value, 0.0001)
        assertEquals(6, result.totalCredits)
        assertEquals(1, result.passedCount)
        assertEquals(1, result.backlogCount)
    }

    @Test
    fun weightedSgpa_countsFaAsFailedCourse() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("22ADM101", "B"),
                entry("FA1", "FA"),
            ),
            mapOf("FA1" to 1),
        )!!
        // (2*7 + 1*0) / 3 = 14 / 3 = 4.67
        assertEquals(14.0 / 3.0, result.value, 0.0001)
        assertEquals("4.67", result.formatted)
        assertEquals(3, result.totalCredits)
        assertEquals(1, result.backlogCount)
        assertTrue(GradeCalculator.isBacklog("FA"))
    }

    @Test
    fun weightedSgpa_keepsRaAsPortalBacklogAlias() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE101", "O"),
                entry("26AIE102", "ra"),
            ),
        )!!
        // (4*10 + 3*0) / 7 = 40 / 7 = 5.71
        assertEquals(40.0 / 7.0, result.value, 0.0001)
        assertEquals(7, result.totalCredits)
        assertEquals(1, result.backlogCount)
        assertTrue(GradeCalculator.isBacklog(" ra "))
    }

    @Test
    fun weightedSgpa_handlesRomanIncompleteGradeAtZeroPoints() {
        val incomplete = GradeCalculator.creditFor(entry("B", "I"))
        assertTrue(incomplete.editable)
        assertTrue(incomplete.counted)
        assertTrue(incomplete.incomplete)
        assertEquals(0.0, incomplete.gradePoint!!, 0.0)

        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE102", "A+"),
                entry("22ADM101", "I"),
            ),
        )!!
        // (3*9.5 + 2*0) / 5 = 28.5 / 5 = 5.70
        assertEquals(5.7, result.value, 0.0001)
        assertEquals(5, result.totalCredits)
        assertEquals(2, result.gradedCount)
        assertEquals(1, result.passedCount)
        assertEquals(0, result.backlogCount)
        assertEquals(listOf("22ADM101"), result.incompleteCodes)
    }

    @Test
    fun weightedSgpa_excludesWithheldGradeAndMarksProvisional() {
        val withheld = GradeCalculator.creditFor(entry("B", "W"))
        assertTrue(withheld.locked)
        assertTrue(withheld.withheld)
        assertFalse(withheld.counted)

        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("A", "A"),
                entry("B", "W"),
            ),
        )!!
        assertEquals(9.0, result.value, 0.0001)
        assertEquals(3, result.totalCredits)
        assertEquals(1, result.gradedCount)
        assertEquals(listOf("B"), result.withheldCodes)
        assertTrue(result.isProvisional)
    }

    @Test
    fun weightedSgpa_flagsUnsupportedGradeInsteadOfSilentlySkipping() {
        val unsupported = GradeCalculator.creditFor(entry("B", "C+"))
        assertTrue(unsupported.locked)
        assertFalse(unsupported.gradeRecognized)

        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("A", "A"),
                entry("B", "C+"),
            ),
        )!!
        assertEquals(9.0, result.value, 0.0001)
        assertEquals(3, result.totalCredits)
        assertEquals(listOf("B"), result.unsupportedCodes)
        assertTrue(result.isProvisional)
    }

    @Test
    fun weightedSgpa_returnsNullWithoutNumericGrades() {
        assertNull(GradeCalculator.weightedSgpa(emptyList()))
        assertNull(GradeCalculator.weightedSgpa(listOf(entry("A", "W"))))
        assertNull(GradeCalculator.weightedSgpa(listOf(entry("A", "C+"))))
        assertNull(GradeCalculator.weightedSgpa(listOf(entry("23LSE201", "O"))))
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
        // (10*4 + 9*3 + 7*3) / 10 = 88 / 10 = 8.80
        assertEquals(8.8, result.value, 0.0001)
        assertEquals("8.80", result.formatted)
        assertEquals("B+", result.letter)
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
        assertEquals(9.0, result.value, 0.0001)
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
        assertEquals(9.0, zeroed.value, 0.0001)
        assertEquals(3, zeroed.totalCredits)
        assertEquals(1, zeroed.gradedCount)

        val custom = GradeCalculator.weightedSgpa(entries, mapOf("26AIE101" to 2))!!
        // (10*2 + 9*3) / 5 = 47 / 5 = 9.40
        assertEquals(9.4, custom.value, 0.0001)
        assertEquals(5, custom.totalCredits)

        val unknown = GradeCalculator.weightedSgpa(
            listOf(entry("99XYZ999", "B")),
            mapOf("99XYZ999" to 4),
        )!!
        assertEquals(7.0, unknown.value, 0.0001)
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
    fun weightedSgpa_roundsDisplayedValueToTwoDecimals() {
        val result = GradeCalculator.weightedSgpa(
            listOf(
                entry("26AIE101", "A"),
                entry("26AIE102", "B"),
            ),
        )!!
        // (4*9 + 3*7) / 7 = 57 / 7 = 8.142857...
        assertEquals(57.0 / 7.0, result.value, 0.0001)
        assertEquals("8.14", result.formatted)
        assertEquals("B+", result.letter)
    }

    @Test
    fun letterFor_matchesUpdatedGradeBands() {
        assertEquals("O", GradeCalculator.letterFor(10.0))
        assertEquals("A+", GradeCalculator.letterFor(9.5))
        assertEquals("A", GradeCalculator.letterFor(9.4))
        assertEquals("A", GradeCalculator.letterFor(9.0))
        assertEquals("B+", GradeCalculator.letterFor(8.75))
        assertEquals("B", GradeCalculator.letterFor(7.63))
        assertEquals("C", GradeCalculator.letterFor(6.0))
        assertEquals("P", GradeCalculator.letterFor(5.0))
        assertEquals("F", GradeCalculator.letterFor(4.99))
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
                entry("24CYS103", "FA"),
            ),
        )
        assertEquals(
            listOf("24CYS101", "24CYS103", "24MAT109", "23ENG101", "24CYS102", "24PHY105"),
            sorted.map { it.courseCode },
        )
    }
}

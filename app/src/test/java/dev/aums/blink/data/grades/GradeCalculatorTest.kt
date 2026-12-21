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
    fun expectedSgpa_usesEqualWeightLetterMapping() {
        val result = GradeCalculator.expectedSgpa(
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
    fun expectedSgpa_countsBacklogsAsZeroAndPasses() {
        val result = GradeCalculator.expectedSgpa(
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
    fun expectedSgpa_treatsRaAsBacklogAndNormalizesCase() {
        assertTrue(GradeCalculator.isBacklog(" ra "))
        assertTrue(GradeCalculator.isBacklog("F"))
        assertFalse(GradeCalculator.isBacklog("A+"))
        assertEquals(10.0, GradeCalculator.pointsFor(" o ")!!, 0.0)
        val result = GradeCalculator.expectedSgpa(listOf(entry("A", "O"), entry("B", "ra")))!!
        assertEquals(5.0, result.value, 0.0001)
        assertEquals(1, result.backlogCount)
    }

    @Test
    fun expectedSgpa_returnsNullWithoutRecognizedGrades() {
        assertNull(GradeCalculator.expectedSgpa(emptyList()))
        assertNull(GradeCalculator.expectedSgpa(listOf(entry("A", "W"))))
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

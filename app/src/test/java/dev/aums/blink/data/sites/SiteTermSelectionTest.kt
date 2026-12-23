package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteTermSelectionTest {

    private fun term(title: String, vararg siteIds: String) = SiteTerm(
        title = title,
        sites = siteIds.map { id ->
            CourseSite(id = id, title = "Site $id", courseCode = null, termTitle = title)
        },
    )

    @Test
    fun resolve_defaultsToNewestTerm() {
        val terms = listOf(term("2026-2027 Even Semester", "a"), term("2025-2026 Odd Semester", "b"))
        assertEquals("2026-2027 Even Semester", SiteTermSelection.resolve(terms, null))
        assertEquals("2026-2027 Even Semester", SiteTermSelection.resolve(terms, ""))
    }

    @Test
    fun resolve_keepsValidSelection() {
        val terms = listOf(term("2026-2027 Even Semester", "a"), term("2025-2026 Odd Semester", "b"))
        assertEquals("2025-2026 Odd Semester", SiteTermSelection.resolve(terms, "2025-2026 Odd Semester"))
    }

    @Test
    fun resolve_fallsBackWhenSelectionDisappears() {
        val terms = listOf(term("2026-2027 Even Semester", "a"))
        assertEquals("2026-2027 Even Semester", SiteTermSelection.resolve(terms, "Old Term"))
        assertNull(SiteTermSelection.resolve(emptyList(), "Old Term"))
    }

    @Test
    fun termContaining_findsTermForSite() {
        val terms = listOf(term("2026-2027 Even Semester", "a"), term("2025-2026 Odd Semester", "b"))
        assertEquals("2025-2026 Odd Semester", SiteTermSelection.termContaining(terms, "b")?.title)
        assertNull(SiteTermSelection.termContaining(terms, "missing"))
    }

    @Test
    fun parseSemesterNumber_readsAttendanceLabel() {
        assertEquals(2, SiteTermSelection.parseSemesterNumber("Semester 2"))
        assertEquals(6, SiteTermSelection.parseSemesterNumber("6"))
        assertNull(SiteTermSelection.parseSemesterNumber(null))
        assertNull(SiteTermSelection.parseSemesterNumber("Even"))
    }

    @Test
    fun chipLabels_numbersCurrentAndOlderTermsRelativeToCurrentSemester() {
        val terms = listOf(
            term("2026-2027 Even Semester", "a"),
            term("2026-2027 Odd Semester", "b"),
        )
        assertEquals(
            mapOf(
                "2026-2027 Even Semester" to "Semester 2",
                "2026-2027 Odd Semester" to "Semester 1",
            ),
            SiteTermSelection.chipLabels(terms, "Semester 2"),
        )

        val sixSemesterTerms = listOf(
            term("2026-2027 Even Semester", "a"),
            term("2026-2027 Odd Semester", "b"),
            term("2025-2026 Even Semester", "c"),
            term("2025-2026 Odd Semester", "d"),
            term("2024-2025 Even Semester", "e"),
            term("2024-2025 Odd Semester", "f"),
        )
        assertEquals(
            mapOf(
                "2026-2027 Even Semester" to "Semester 6",
                "2026-2027 Odd Semester" to "Semester 5",
                "2025-2026 Even Semester" to "Semester 4",
                "2025-2026 Odd Semester" to "Semester 3",
                "2024-2025 Even Semester" to "Semester 2",
                "2024-2025 Odd Semester" to "Semester 1",
            ),
            SiteTermSelection.chipLabels(sixSemesterTerms, "Semester 6"),
        )
    }

    @Test
    fun chipLabels_anchorsOddCurrentSemesterAndFallsBackForInvalidTerms() {
        val terms = listOf(
            term("2026-2027 Even Semester", "a"),
            term("2026-2027 Odd Semester", "b"),
            term("2025-2026 Even Semester", "c"),
        )
        val labels = SiteTermSelection.chipLabels(terms, "Semester 5")
        assertEquals("Semester 6", labels["2026-2027 Even Semester"])
        assertEquals("Semester 5", labels["2026-2027 Odd Semester"])
        assertEquals("Semester 4", labels["2025-2026 Even Semester"])

        val semesterTwoLabels = SiteTermSelection.chipLabels(
            listOf(
                term("2026-2027 Even Semester", "a"),
                term("2026-2027 Odd Semester", "b"),
                term("2025-2026 Even Semester", "c"),
            ),
            "Semester 2",
        )
        assertEquals("Semester 2", semesterTwoLabels["2026-2027 Even Semester"])
        assertEquals("Semester 1", semesterTwoLabels["2026-2027 Odd Semester"])
        assertEquals("2025-26 Even", semesterTwoLabels["2025-2026 Even Semester"])
    }

    @Test
    fun chipLabels_withoutCurrentSemesterUsesShortYearLabels() {
        val terms = listOf(
            term("2026-2027 Even Semester", "a"),
            term("2026-2027 Odd Semester", "b"),
            term("Summer Term", "c"),
        )
        assertEquals(
            mapOf(
                "2026-2027 Even Semester" to "2026-27 Even",
                "2026-2027 Odd Semester" to "2026-27 Odd",
                "Summer Term" to "Summer Term",
            ),
            SiteTermSelection.chipLabels(terms, null),
        )
    }
}

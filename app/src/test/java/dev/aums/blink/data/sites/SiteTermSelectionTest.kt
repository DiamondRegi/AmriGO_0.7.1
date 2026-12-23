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
}

package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteListInfoTest {

    @Test
    fun `draft and not started assignments are incomplete while submitted ones are not`() {
        assertTrue(SiteListInfo.isIncomplete("Draft - In progress"))
        assertTrue(SiteListInfo.isIncomplete("Not Started"))
        assertTrue(SiteListInfo.isIncomplete("Returned"))
        assertFalse(SiteListInfo.isIncomplete("Submitted"))
        assertFalse(SiteListInfo.isIncomplete("submitted"))
        assertFalse(SiteListInfo.isIncomplete("Submitted for grading"))
        assertFalse(SiteListInfo.isIncomplete(""))
        assertFalse(SiteListInfo.isIncomplete("   "))
    }

    @Test
    fun `only sites with at least one unsubmitted assignment are marked`() {
        val siteIds = SiteListInfo.incompleteSiteIds(
            listOf(
                "site-draft" to "Draft - In progress",
                "site-draft" to "Submitted",
                "site-open" to "Not Started",
                "site-done" to "Submitted",
                "site-done" to "Submitted for grading",
                "site-unknown" to "",
                "site-blank" to "   ",
                "" to "Draft",
            ),
        )
        assertEquals(setOf("site-draft", "site-open"), siteIds)
    }

    @Test
    fun `no assignments means no incomplete sites`() {
        assertEquals(emptySet<String>(), SiteListInfo.incompleteSiteIds(emptyList()))
    }

    @Test
    fun `attendance names take precedence over grades names`() {
        val names = SiteListInfo.mergeCourseNames(
            attendance = listOf("26AIE113" to "Introduction to Artificial Intelligence"),
            grades = listOf(
                "26AIE113" to "Old Grades Name",
                "26AIE111" to "Programming Fundamentals",
            ),
        )
        assertEquals(
            mapOf(
                "26AIE111" to "Programming Fundamentals",
                "26AIE113" to "Introduction to Artificial Intelligence",
            ),
            names,
        )
    }

    @Test
    fun `course codes are matched case-insensitively and trimmed`() {
        val names = SiteListInfo.mergeCourseNames(
            attendance = listOf(" 26aie113 " to "  Introduction to Artificial Intelligence  "),
            grades = listOf("26AIE111" to "Programming Fundamentals", "26AIE112" to "   "),
        )
        assertEquals(
            "Introduction to Artificial Intelligence",
            SiteListInfo.courseNameFor("26AIE113", names),
        )
        assertEquals(
            "Programming Fundamentals",
            SiteListInfo.courseNameFor(" 26aie111 ", names),
        )
        assertNull(SiteListInfo.courseNameFor("26AIE112", names))
        assertNull(SiteListInfo.courseNameFor("26AIE999", names))
    }

    @Test
    fun `no name is shown when the code is blank or the name equals the code`() {
        val names = mapOf("26AIE113" to "26AIE113")
        assertNull(SiteListInfo.courseNameFor(null, names))
        assertNull(SiteListInfo.courseNameFor("  ", names))
        assertNull(SiteListInfo.courseNameFor("26AIE113", names))
    }
}

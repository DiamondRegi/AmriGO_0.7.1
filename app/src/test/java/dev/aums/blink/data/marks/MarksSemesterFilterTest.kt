package dev.aums.blink.data.marks

import dev.aums.blink.data.cache.CachedMarksReportHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarksSemesterFilterTest {

    @Test
    fun publishedMarksSemesterIds_keepsOnlyReportsWithComponents() {
        val headers = listOf(
            CachedMarksReportHeader(
                semesterId = "590",
                courseCount = 8,
                componentCount = 12,
                fetchedAt = 1L,
            ),
            CachedMarksReportHeader(
                semesterId = "591",
                courseCount = 0,
                componentCount = 0,
                fetchedAt = 2L,
            ),
        )

        assertEquals(setOf("590"), publishedMarksSemesterIds(headers))
    }

    @Test
    fun publishedMarksSemesterIds_isEmptyWhenNothingIsPublished() {
        val headers = listOf(
            CachedMarksReportHeader(
                semesterId = "591",
                courseCount = 0,
                componentCount = 0,
                fetchedAt = 1L,
            ),
        )

        assertTrue(publishedMarksSemesterIds(headers).isEmpty())
    }
}

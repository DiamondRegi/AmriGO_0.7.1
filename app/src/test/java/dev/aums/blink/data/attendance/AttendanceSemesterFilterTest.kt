package dev.aums.blink.data.attendance

import dev.aums.blink.data.cache.CachedReportHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceSemesterFilterTest {

    @Test
    fun publishedSemesterIds_keepsOnlyReportsWithCourses() {
        val headers = listOf(
            CachedReportHeader(semesterId = "590", courseCount = 4, fetchedAt = 1L),
            CachedReportHeader(semesterId = "591", courseCount = 2, fetchedAt = 2L),
            CachedReportHeader(semesterId = "592", courseCount = 0, fetchedAt = 3L),
            CachedReportHeader(semesterId = "857", courseCount = 0, fetchedAt = 4L),
        )

        assertEquals(setOf("590", "591"), publishedSemesterIds(headers))
    }

    @Test
    fun publishedSemesterIds_isEmptyWhenNothingIsPublished() {
        val headers = listOf(
            CachedReportHeader(semesterId = "592", courseCount = 0, fetchedAt = 1L),
        )

        assertTrue(publishedSemesterIds(headers).isEmpty())
    }
}

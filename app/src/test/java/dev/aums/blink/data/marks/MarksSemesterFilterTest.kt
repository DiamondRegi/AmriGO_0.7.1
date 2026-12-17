package dev.aums.blink.data.marks

import dev.aums.blink.data.cache.CachedMarksReportHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarksSemesterFilterTest {

    private val options = (1..9).map { number ->
        MarksSemesterOption(id = (589 + number).toString(), label = "Semester $number")
    }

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

    @Test
    fun visibleMarksSemesters_showsNextSemesterAfterLatestPublishedAndHidesLaterOnes() {
        val visible = visibleMarksSemesters(
            allOptions = options,
            publishedIds = setOf("590"),
        )

        assertEquals(listOf("590", "591"), visible.map { it.id })
    }

    @Test
    fun visibleMarksSemesters_keepsPublishedHolesAndStopsAfterNextSemester() {
        val visible = visibleMarksSemesters(
            allOptions = options,
            publishedIds = setOf("590", "592"),
        )

        assertEquals(listOf("590", "591", "592", "593"), visible.map { it.id })
    }

    @Test
    fun visibleMarksSemesters_showsAllSemestersWhenLatestIsPublished() {
        val visible = visibleMarksSemesters(
            allOptions = options,
            publishedIds = setOf("590", "591", "592"),
        )

        assertEquals(listOf("590", "591", "592", "593"), visible.map { it.id })
    }

    @Test
    fun visibleMarksSemesters_showsOnlyFirstSemesterWhenNothingIsPublished() {
        val visible = visibleMarksSemesters(
            allOptions = options,
            publishedIds = emptySet(),
        )

        assertEquals(listOf("590"), visible.map { it.id })
    }
}

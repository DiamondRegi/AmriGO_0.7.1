package dev.aums.blink.ui.sites

import dev.aums.blink.data.sites.SiteSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SitesBackMotionTest {

    @Test
    fun backTargetFollowsTheSitesNavigationStack() {
        assertEquals(
            SitesBackTarget.Assignment,
            SitesBackMotion.resolveTarget(
                hasAssignment = true,
                hasSite = true,
                section = SiteSection.RESOURCES,
                resourcePath = "week1",
            ),
        )
        assertEquals(
            SitesBackTarget.FolderUp,
            SitesBackMotion.resolveTarget(
                hasAssignment = false,
                hasSite = true,
                section = SiteSection.RESOURCES,
                resourcePath = "week1",
            ),
        )
        assertEquals(
            SitesBackTarget.Site,
            SitesBackMotion.resolveTarget(
                hasAssignment = false,
                hasSite = true,
                section = SiteSection.RESOURCES,
                resourcePath = "",
            ),
        )
        assertEquals(
            SitesBackTarget.Site,
            SitesBackMotion.resolveTarget(
                hasAssignment = false,
                hasSite = true,
                section = SiteSection.ASSIGNMENTS,
                resourcePath = "week1",
            ),
        )
        assertNull(
            SitesBackMotion.resolveTarget(
                hasAssignment = false,
                hasSite = false,
                section = SiteSection.ASSIGNMENTS,
                resourcePath = "",
            ),
        )
    }

    @Test
    fun previewMatchesTheUnderlyingDestination() {
        assertEquals(
            SitesBackPreview.CourseDetail,
            SitesBackMotion.previewFor(SitesBackTarget.Assignment, hasSite = true),
        )
        assertEquals(
            SitesBackPreview.SitesList,
            SitesBackMotion.previewFor(SitesBackTarget.Assignment, hasSite = false),
        )
        assertEquals(
            SitesBackPreview.SitesList,
            SitesBackMotion.previewFor(SitesBackTarget.Site, hasSite = true),
        )
        assertEquals(
            SitesBackPreview.Background,
            SitesBackMotion.previewFor(SitesBackTarget.FolderUp, hasSite = true),
        )
    }

    @Test
    fun scaleStaysSlightAndClampsOutOfRangeProgress() {
        assertEquals(1f, SitesBackMotion.scale(0f), 0.0001f)
        assertEquals(0.94f, SitesBackMotion.scale(1f), 0.0001f)
        assertTrue(SitesBackMotion.scale(0.5f) < 1f)
        assertTrue(SitesBackMotion.scale(0.5f) > SitesBackMotion.scale(0.8f))
        assertEquals(SitesBackMotion.scale(0f), SitesBackMotion.scale(-1f), 0.0001f)
        assertEquals(SitesBackMotion.scale(1f), SitesBackMotion.scale(4f), 0.0001f)
    }

    @Test
    fun translationFollowsTheSwipeEdge() {
        val left = SitesBackMotion.translationFraction(1f, SitesBackEdge.Left)
        val right = SitesBackMotion.translationFraction(1f, SitesBackEdge.Right)
        val none = SitesBackMotion.translationFraction(1f, SitesBackEdge.None)

        assertEquals(0.24f, left, 0.0001f)
        assertEquals(-0.24f, right, 0.0001f)
        assertEquals(0.24f, none, 0.0001f)
        assertEquals(0f, SitesBackMotion.translationFraction(0f, SitesBackEdge.Left), 0.0001f)
        assertEquals(
            right / 2f,
            SitesBackMotion.translationFraction(0.5f, SitesBackEdge.Right),
            0.0001f,
        )
        assertEquals(left, SitesBackMotion.translationFraction(2f, SitesBackEdge.Left), 0.0001f)
    }

    @Test
    fun fadeStaysGentleUntilCommitAndClearsAtOne() {
        assertEquals(1f, SitesBackMotion.alpha(0f), 0.0001f)
        assertEquals(0.875f, SitesBackMotion.alpha(0.5f), 0.0001f)
        assertEquals(0f, SitesBackMotion.alpha(1f), 0.0001f)
        assertTrue(SitesBackMotion.alpha(0.4f) > SitesBackMotion.alpha(0.7f))
        assertEquals(1f, SitesBackMotion.alpha(-1f), 0.0001f)
        assertEquals(0f, SitesBackMotion.alpha(3f), 0.0001f)
    }

    @Test
    fun scrimPeaksMidGestureAndVanishesAtBothEnds() {
        assertEquals(0f, SitesBackMotion.scrimAlpha(0f), 0.0001f)
        assertEquals(0f, SitesBackMotion.scrimAlpha(1f), 0.0001f)
        assertEquals(0.20f, SitesBackMotion.scrimAlpha(0.5f), 0.0001f)
        assertTrue(SitesBackMotion.scrimAlpha(0.25f) > 0f)
        assertEquals(SitesBackMotion.scrimAlpha(0.25f), SitesBackMotion.scrimAlpha(0.75f), 0.0001f)
        assertEquals(0f, SitesBackMotion.scrimAlpha(-2f), 0.0001f)
        assertEquals(0f, SitesBackMotion.scrimAlpha(4f), 0.0001f)
    }

    @Test
    fun commitDurationShrinksWithProgressAndKeepsAMinimum() {
        assertEquals(220, SitesBackMotion.commitDurationMs(0f))
        assertEquals(110, SitesBackMotion.commitDurationMs(0.5f))
        assertEquals(60, SitesBackMotion.commitDurationMs(1f))
        assertTrue(SitesBackMotion.commitDurationMs(0.8f) < SitesBackMotion.commitDurationMs(0.2f))
    }
}

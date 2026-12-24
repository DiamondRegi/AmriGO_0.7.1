package dev.aums.blink.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SlidingPillMotionTest {

    @Test
    fun stretchScalesWithVelocityAndCapsAtMax() {
        assertEquals(0f, SlidingPillMotion.stretchFor(0f), 0.0001f)
        assertEquals(0.1f, SlidingPillMotion.stretchFor(5f), 0.0001f)
        assertEquals(0.1f, SlidingPillMotion.stretchFor(-5f), 0.0001f)
        assertEquals(SlidingPillMotion.MAX_STRETCH, SlidingPillMotion.stretchFor(100f), 0.0001f)
    }

    @Test
    fun pillWidthExpandsWithStretchButNeverExceedsTrack() {
        assertEquals(100f, SlidingPillMotion.pillWidth(100f, 400f, 0f), 0.0001f)
        assertEquals(120f, SlidingPillMotion.pillWidth(100f, 400f, 0.2f), 0.0001f)
        assertEquals(400f, SlidingPillMotion.pillWidth(380f, 400f, 0.2f), 0.0001f)
    }

    @Test
    fun pillHeightSquashesWithStretch() {
        assertEquals(56f, SlidingPillMotion.pillHeight(56f, 0f), 0.0001f)
        assertEquals(56f / 1.2f, SlidingPillMotion.pillHeight(56f, 0.2f), 0.0001f)
    }
}

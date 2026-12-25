package dev.aums.blink.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailBackMotionTest {

    @Test
    fun forwardOpenFollowsTheSharedAxisTimingSpec() {
        assertEquals(300, DetailBackMotion.OPEN_DURATION_MS)
        assertEquals(30f, DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP, 0.0001f)
        assertEquals(0.35f, DetailBackMotion.FADE_THROUGH_THRESHOLD, 0.0001f)
    }

    @Test
    fun fadeThroughClearsTheOutgoingPageBeforeTheIncomingAppears() {
        assertEquals(1f, DetailBackMotion.outgoingAlpha(0f), 0.0001f)
        assertEquals(0.5f, DetailBackMotion.outgoingAlpha(0.175f), 0.0001f)
        assertEquals(0f, DetailBackMotion.outgoingAlpha(0.35f), 0.0001f)
        assertEquals(0f, DetailBackMotion.outgoingAlpha(1f), 0.0001f)

        assertEquals(0f, DetailBackMotion.incomingAlpha(0f), 0.0001f)
        assertEquals(0f, DetailBackMotion.incomingAlpha(0.35f), 0.0001f)
        assertEquals(0.5f, DetailBackMotion.incomingAlpha(0.675f), 0.0001f)
        assertEquals(1f, DetailBackMotion.incomingAlpha(1f), 0.0001f)

        assertEquals(1f, DetailBackMotion.outgoingAlpha(-1f), 0.0001f)
        assertEquals(0f, DetailBackMotion.outgoingAlpha(3f), 0.0001f)
        assertEquals(1f, DetailBackMotion.incomingAlpha(3f), 0.0001f)
    }

    @Test
    fun sharedAxisSlideMovesTheOutgoingPageOutAndTheIncomingPageIn() {
        assertEquals(0f, DetailBackMotion.outgoingSlideFraction(0f), 0.0001f)
        assertEquals(1f, DetailBackMotion.outgoingSlideFraction(1f), 0.0001f)
        assertEquals(1f, DetailBackMotion.incomingSlideFraction(0f), 0.0001f)
        assertEquals(0f, DetailBackMotion.incomingSlideFraction(1f), 0.0001f)
        assertEquals(0f, DetailBackMotion.incomingSlideFraction(3f), 0.0001f)

        assertTrue(
            DetailBackMotion.outgoingSlideFraction(0.5f) <
                DetailBackMotion.outgoingSlideFraction(0.8f),
        )
    }

    @Test
    fun forwardDirectionSlidesLeftInLtrAndMirrorsInRtl() {
        assertEquals(-1f, DetailBackMotion.forwardSlideSign(isRtl = false), 0.0001f)
        assertEquals(1f, DetailBackMotion.forwardSlideSign(isRtl = true), 0.0001f)
    }
}

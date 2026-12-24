package dev.aums.blink.ui.marks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidSegmentedMotionTest {

    @Test
    fun targetsSpanTheSelectedSegment() {
        assertEquals(0f, LiquidSegmentedMotion.leftTarget(0), 0.0001f)
        assertEquals(1f, LiquidSegmentedMotion.rightTarget(0), 0.0001f)
        assertEquals(0.5f, LiquidSegmentedMotion.highlightTarget(0), 0.0001f)

        assertEquals(1f, LiquidSegmentedMotion.leftTarget(1), 0.0001f)
        assertEquals(2f, LiquidSegmentedMotion.rightTarget(1), 0.0001f)
        assertEquals(1.5f, LiquidSegmentedMotion.highlightTarget(1), 0.0001f)
    }

    @Test
    fun travelDirectionFollowsTheSelectedIndex() {
        assertEquals(LiquidTravel.Right, LiquidSegmentedMotion.travel(0, 1))
        assertEquals(LiquidTravel.Left, LiquidSegmentedMotion.travel(1, 0))
        assertEquals(LiquidTravel.None, LiquidSegmentedMotion.travel(1, 1))
    }

    @Test
    fun leadingEdgeLeadsInEitherDirection() {
        for (travel in listOf(LiquidTravel.Right, LiquidTravel.Left)) {
            val leading = LiquidSegmentedMotion.springFor(travel, leading = true)
            val trailing = LiquidSegmentedMotion.springFor(travel, leading = false)
            assertTrue("leading should be stiffer", leading.stiffness > trailing.stiffness)
            assertTrue("leading should be livelier", leading.dampingRatio < trailing.dampingRatio)
        }
        assertEquals(
            LiquidSegmentedMotion.springFor(LiquidTravel.Right, true),
            LiquidSegmentedMotion.springFor(LiquidTravel.Right, true),
        )
    }

    @Test
    fun verticalSquashPreservesAreaAndStaysWithinBounds() {
        assertEquals(1f, LiquidSegmentedMotion.verticalScale(1f), 0.0001f)
        assertTrue(LiquidSegmentedMotion.verticalScale(1.25f) < 1f)
        assertEquals(
            1f / kotlin.math.sqrt(1.25f),
            LiquidSegmentedMotion.verticalScale(1.25f),
            0.0001f,
        )
        assertEquals(1f / kotlin.math.sqrt(1.35f), LiquidSegmentedMotion.verticalScale(5f), 0.0001f)
        assertEquals(1.04f, LiquidSegmentedMotion.verticalScale(-2f), 0.0001f)
    }

    @Test
    fun widthNeverCollapses() {
        assertEquals(0.5f, LiquidSegmentedMotion.widthInSegments(2f, 1f), 0.0001f)
        assertEquals(1f, LiquidSegmentedMotion.widthInSegments(0f, 1f), 0.0001f)
    }
}

package dev.aums.blink.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabBarShrinkStateTest {

    @Test
    fun expandsAfterDownwardThreshold() {
        val state = TabBarShrinkState(thresholdPx = 24f)
        assertFalse(state.onVerticalScroll(12f))
        assertFalse(state.compact)
        assertFalse(state.onVerticalScroll(12f))
        assertFalse(state.compact)
    }

    @Test
    fun shrinksAfterUpwardThreshold() {
        val state = TabBarShrinkState(thresholdPx = 24f)
        state.onVerticalScroll(-30f)
        assertTrue(state.compact)
        assertTrue(state.onVerticalScroll(10f))
        assertTrue(state.compact)
        assertFalse(state.onVerticalScroll(14f))
        assertFalse(state.compact)
    }

    @Test
    fun directionReversalDiscardsPartialAccumulation() {
        val state = TabBarShrinkState(thresholdPx = 24f)
        state.onVerticalScroll(-20f)
        // Reversing direction should start counting down-scroll from the reversal.
        assertFalse(state.onVerticalScroll(10f))
        assertFalse(state.onVerticalScroll(14f))
        assertFalse(state.compact)
    }

    @Test
    fun resetRestoresExpandedState() {
        val state = TabBarShrinkState(thresholdPx = 24f)
        state.onVerticalScroll(-40f)
        assertTrue(state.compact)
        state.reset()
        assertFalse(state.compact)
        assertFalse(state.onVerticalScroll(10f))
    }
}

package dev.aums.blink.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTitleLatchTest {

    @Test
    fun expandsAtTop() {
        assertFalse(nextHomeTitleCollapsed(current = true, progress = 0f))
    }

    @Test
    fun collapsesOnceProgressCrossesHalfway() {
        assertTrue(nextHomeTitleCollapsed(current = false, progress = 0.5f))
        assertTrue(nextHomeTitleCollapsed(current = false, progress = 1f))
    }

    @Test
    fun holdsCollapsedStateAcrossDeadBand() {
        assertTrue(nextHomeTitleCollapsed(current = true, progress = 0.45f))
        assertTrue(nextHomeTitleCollapsed(current = true, progress = 0.31f))
        assertFalse(nextHomeTitleCollapsed(current = false, progress = 0.45f))
        assertFalse(nextHomeTitleCollapsed(current = false, progress = 0.31f))
    }

    @Test
    fun expandsOnceProgressLeavesDeadBand() {
        assertFalse(nextHomeTitleCollapsed(current = true, progress = 0.3f))
        assertFalse(nextHomeTitleCollapsed(current = true, progress = 0.2f))
    }

    @Test
    fun slowWobbleAroundBoundaryDoesNotFlipFlop() {
        var collapsed = false
        val wobble = listOf(0.2f, 0.49f, 0.44f, 0.48f, 0.46f, 0.51f, 0.4f, 0.48f, 0.52f, 0.29f)
        val transitions = mutableListOf<Boolean>()
        for (progress in wobble) {
            val next = nextHomeTitleCollapsed(collapsed, progress)
            if (next != collapsed) transitions += next
            collapsed = next
        }
        // Enters collapse once at 0.51, holds through the dead band, and only
        // expands again after progress drops to 0.29.
        assertEquals(listOf(true, false), transitions)
        assertFalse(collapsed)
    }
}

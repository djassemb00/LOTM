package com.lotm.spaceodyssey.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePacingTest {
    @Test fun firstLateAndInvalidIntervalsDoNotWait() {
        assertEquals(0L, FramePolicy.pacingDelayNs(10L, 0L, 20L))
        assertEquals(0L, FramePolicy.pacingDelayNs(40L, 10L, 20L))
        assertEquals(0L, FramePolicy.pacingDelayNs(30L, 10L, 20L))
        assertEquals(0L, FramePolicy.pacingDelayNs(10L, 20L, 20L))
        assertEquals(0L, FramePolicy.pacingDelayNs(20L, 10L, 0L))
    }
    @Test fun earlyFramesWaitOnlyRemainingBudget() {
        assertEquals(15L, FramePolicy.pacingDelayNs(15L, 10L, 20L))
        for (fps in 24..120) {
            val budget = 1_000_000_000L / fps
            val remaining = FramePolicy.pacingDelayNs(101L, 100L, budget)
            assertTrue(remaining in 1L..budget)
            assertEquals(budget - 1L, remaining)
        }
    }
}

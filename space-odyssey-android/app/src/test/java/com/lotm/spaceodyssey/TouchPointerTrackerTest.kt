package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.ui.TouchPointerTracker
import com.lotm.spaceodyssey.game.GameEngine
import org.junit.Assert.*
import org.junit.Test

class TouchPointerTrackerTest {
    @Test fun nonSequentialIdsSurviveOtherPointerReleaseAndIndexReordering() {
        val t = TouchPointerTracker()
        assertTrue(t.down(42))
        assertTrue(t.down(7))
        assertTrue(t.up(42))
        assertTrue(t.contains(7))
        assertEquals(1, t.count)
        assertFalse(t.contains(42))
    }

    @Test fun duplicateOrRejectedPointersCannotInventReleaseOrMovement() {
        val t = TouchPointerTracker()
        assertFalse(t.down(-1))
        assertTrue(t.down(5))
        assertFalse(t.down(5))
        assertFalse(t.contains(99)) // A ghost/rejected down was not registered.
        assertFalse(t.up(99))
        assertEquals(1, t.count)
    }

    @Test fun cancelClearsEveryPointerAndIdsCanBeReused() {
        val t = TouchPointerTracker()
        listOf(1, 8, 25).forEach { assertTrue(t.down(it)) }
        t.cancel()
        assertEquals(0, t.count)
        listOf(1, 8, 25).forEach { assertFalse(t.up(it)) }
        t.cancel() // Repeated focus-loss/cancel is safe.
        assertTrue(t.down(8))
    }

    @Test fun engineHeldInputResetClearsSimultaneousActions() {
        val e = GameEngine(soundEngine = null)
        e.fireLaserHeld = true
        e.mineScanHeld = true
        e.boostHeld = true
        e.stickX = 0.6f
        e.stickY = -0.7f
        e.strafeY = 1f
        e.clearHeldInputs()
        assertFalse(e.fireLaserHeld)
        assertFalse(e.mineScanHeld)
        assertFalse(e.boostHeld)
        assertEquals(0f, e.stickX, 0f)
        assertEquals(0f, e.stickY, 0f)
        assertEquals(0f, e.strafeY, 0f)
    }
}

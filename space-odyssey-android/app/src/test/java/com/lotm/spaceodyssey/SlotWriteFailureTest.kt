package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class SlotWriteFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN; ensureSaveSlots() }

    @Test fun failedFirstWriteDoesNotMarkSlotUsedOrClaimSuccess() {
        val e = engine()
        val slot = e.player.saveSlots.first { !it.used }
        val checksum = slot.checksum
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("simulated storage failure") }
        val result = e.saveToSlot(slot.index)
        assertTrue(result.contains("Slot save failed"))
        assertFalse(slot.used)
        assertEquals(checksum, slot.checksum)
        assertTrue(e.loadFromSlot(slot.index).contains("empty"))
    }

    @Test fun failedOverwriteKeepsDescriptorAndOldCachedPayload() {
        val e = engine()
        val index = e.player.saveSlots.first().index
        e.player.credits = 1234
        assertTrue(e.saveToSlot(index).contains("Saved to"))
        val slot = e.player.saveSlots.first()
        val checksum = slot.checksum
        val day = slot.day
        val size = slot.sizeKb
        e.player.credits = 9876
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("simulated storage failure") }
        assertTrue(e.saveToSlot(index).contains("Slot save failed"))
        assertEquals(1234, slot.credits)
        assertEquals(checksum, slot.checksum)
        assertEquals(day, slot.day)
        assertEquals(size, slot.sizeKb)
        assertEquals(9876, e.player.credits) // Failure does not roll back live gameplay.
        assertTrue(e.loadFromSlot(index).contains("Loaded"))
        assertEquals(1234, e.player.credits)
    }

    @Test fun retryAfterFailureCanPersistAndLoadNewSnapshot() {
        val e = engine()
        val index = e.player.saveSlots.first().index
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("simulated failure") }
        e.saveToSlot(index)
        val store = mutableMapOf<String, String>()
        e.slotPayloadSink = { key, value -> store[key] = value }
        e.slotPayloadSource = { key -> store[key] }
        e.player.credits = 2468
        assertTrue(e.saveToSlot(index).contains("Saved to"))
        assertTrue(store.containsKey("slot_$index"))
        e.player.credits = 0
        e.loadFromSlot(index)
        assertEquals(2468, e.player.credits)
    }
}

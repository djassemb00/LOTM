package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class StorageReadFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }
    private fun state(e: GameEngine): List<Any> = listOf(e.player.credits, e.player.campaignDay,
        e.player.hull, e.player.lastCloudSyncDay, e.player.cloudConflictCount)

    @Test fun slotReadExceptionDoesNotLoadCachedCopySilentlyAndCanBeRetried() {
        val e = engine()
        e.player.credits = 1234
        e.ensureSaveSlots()
        val slot = e.player.saveSlots.first()
        e.saveToSlot(slot.index)
        val checksum = slot.checksum
        e.player.credits = 77
        val before = state(e)
        e.slotPayloadSource = { throw IllegalStateException("injected read failure") }
        assertTrue(e.loadFromSlot(slot.index).contains("Slot read failed"))
        assertEquals(before, state(e))
        assertEquals(checksum, slot.checksum)
        e.slotPayloadSource = null
        assertTrue(e.loadFromSlot(slot.index).contains("Loaded"))
        assertEquals(1234, e.player.credits)
    }

    @Test fun prototypeReadExceptionDoesNotMutateCopyMetadataOrMergeCounters() {
        val e = engine()
        e.pushCloudSave()
        val slot = e.player.cloudSaves.first { !it.remoteOnly }
        val metadata = listOf(slot.version, slot.lastSyncDay, slot.sizeKb, slot.conflict)
        val before = state(e)
        e.slotPayloadSource = { throw IllegalStateException("injected read failure") }
        val result = e.pullCloudSave(slot.id)
        assertTrue(result.contains("Local prototype read failed"))
        assertTrue(result.contains("no download"))
        assertEquals(before, state(e))
        assertEquals(metadata, listOf(slot.version, slot.lastSyncDay, slot.sizeKb, slot.conflict))
    }

    @Test fun sourceNullRetainsHistoricalCacheFallbackBehavior() {
        val e = engine()
        e.ensureSaveSlots()
        val index = e.player.saveSlots.first().index
        e.player.credits = 2468
        e.saveToSlot(index)
        e.player.credits = 1
        e.slotPayloadSource = { null }
        e.loadFromSlot(index)
        assertEquals(2468, e.player.credits)
    }
}

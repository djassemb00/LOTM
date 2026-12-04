package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class RecoveryWriteFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    @Test fun failedFirstWritesDoNotAddRecoveryEntriesOrChangeGameplay() {
        val e = engine()
        val credits = e.player.credits
        val day = e.player.campaignDay
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected storage failure") }
        assertTrue(e.pushAutoSaveHistory("قبل", "Before").contains("Auto-save write failed"))
        assertTrue(e.createRestorePoint("قبل", "Before").contains("Restore-point write failed"))
        assertTrue(e.player.autoSaveHistory.isEmpty())
        assertTrue(e.player.restorePoints.isEmpty())
        assertEquals(credits, e.player.credits)
        assertEquals(day, e.player.campaignDay)
    }

    @Test fun failureAtCapacityDoesNotEvictPreviousRecoveryEntries() {
        val e = engine()
        repeat(10) { e.pushAutoSaveHistory("قبل", "Before") }
        repeat(6) { e.createRestorePoint("قبل", "Before") }
        val history = e.player.autoSaveHistory.toList()
        val points = e.player.restorePoints.toList()
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected storage failure") }
        e.pushAutoSaveHistory("فشل", "Failure")
        e.createRestorePoint("فشل", "Failure")
        assertEquals(history, e.player.autoSaveHistory)
        assertEquals(points, e.player.restorePoints)
        assertTrue(e.player.autoSaveHistory.none { it.restored })
        assertTrue(e.player.restorePoints.none { it.used })
    }

    @Test fun retriesProduceLoadableRecoverySnapshots() {
        val e = engine()
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected storage failure") }
        e.pushAutoSaveHistory("قبل", "Before")
        e.createRestorePoint("قبل", "Before")
        val storage = mutableMapOf<String, String>()
        e.slotPayloadSink = { key, value -> storage[key] = value }
        e.slotPayloadSource = { storage[it] }
        e.player.credits = 4321
        assertTrue(e.pushAutoSaveHistory("قبل", "Before").contains("Auto-save 0"))
        assertTrue(e.createRestorePoint("قبل", "Before").contains("Restore point saved"))
        assertEquals(setOf("autosave_0", "restore_0"), storage.keys)
        e.player.credits = 1
        e.rollbackToAutoSave()
        assertEquals(4321, e.player.credits)
        e.player.credits = 2
        e.restoreFromPoint()
        assertEquals(4321, e.player.credits)
    }
}

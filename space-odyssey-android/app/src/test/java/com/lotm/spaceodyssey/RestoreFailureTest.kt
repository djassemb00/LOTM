package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class RestoreFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }
    private fun state(e: GameEngine) = listOf(e.player.credits, e.player.campaignDay, e.player.hull)
    private fun corruptEnvelope(): String {
        val good = SaveIntegrity.sign("""{"credits":999}""")
        return org.json.JSONObject(good).put("sha256", "wrong").toString()
    }

    @Test fun missingAutosavePayloadDoesNotChangeDayOrConsumeHistory() {
        val original = engine()
        original.pushAutoSaveHistory("قبل", "Before")
        val e = engine()
        e.player.autoSaveHistory.addAll(original.player.autoSaveHistory)
        e.player.campaignDay = 77
        val before = state(e)
        assertTrue(e.rollbackToAutoSave().contains("Restore failed"))
        assertEquals(before, state(e))
        assertFalse(e.player.autoSaveHistory.last().restored)
    }

    @Test fun missingRestorePayloadDoesNotApplySummaryOrConsumePoint() {
        val original = engine()
        original.player.credits = 999
        original.createRestorePoint("قبل", "Before")
        val e = engine()
        e.player.restorePoints.addAll(original.player.restorePoints)
        e.player.credits = 12
        val before = state(e)
        assertTrue(e.restoreFromPoint().contains("Restore failed"))
        assertEquals(before, state(e))
        assertFalse(e.player.restorePoints.last().used)
    }

    @Test fun corruptOrUnreadablePayloadsLeaveBothRestorationPathsUntouched() {
        for (payload in listOf("not JSON", corruptEnvelope())) {
            val e = engine()
            e.pushAutoSaveHistory("قبل", "Before")
            e.createRestorePoint("قبل", "Before")
            e.player.credits = 321
            val before = state(e)
            e.slotPayloadSource = { payload }
            assertTrue(e.rollbackToAutoSave().contains("Restore failed"))
            assertTrue(e.restoreFromPoint().contains("Restore failed"))
            assertEquals(before, state(e))
            assertFalse(e.player.autoSaveHistory.last().restored)
            assertFalse(e.player.restorePoints.last().used)
            e.slotPayloadSource = { throw IllegalStateException("injected read failure") }
            assertTrue(e.rollbackToAutoSave().contains("Restore failed"))
            assertTrue(e.restoreFromPoint().contains("Restore failed"))
            assertEquals(before, state(e))
        }
    }

    @Test fun failedReadCanBeRetriedAgainstOriginalCachedSnapshot() {
        val e = engine()
        e.player.credits = 456
        e.pushAutoSaveHistory("قبل", "Before")
        e.player.credits = 1
        e.slotPayloadSource = { "not JSON" }
        e.rollbackToAutoSave()
        assertFalse(e.player.autoSaveHistory.last().restored)
        e.slotPayloadSource = null
        assertTrue(e.rollbackToAutoSave().contains("Rolled back"))
        assertEquals(456, e.player.credits)
        assertTrue(e.player.autoSaveHistory.last().restored)
    }
}

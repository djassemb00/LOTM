package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class FutureSaveRejectionTest {
    private val payload = """{"perfSchemaVersion":99,"credits":999999,"level":90,"sciCampaignDay":100,"lang":"AR"}"""
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }
    private fun state(e: GameEngine): List<Any> = e.player.saveSchema.let {
        listOf(e.player.credits, e.player.level, e.player.campaignDay, e.language,
            it.schemaVersion, it.migrationsRun, it.validatorPassed, it.unknownKeysDropped,
            e.player.cloudConflictCount, e.player.lastCloudSyncDay)
    }

    @Test fun directLoaderRejectsFutureSchemaBeforeAnyGameplayOrAuditMutation() {
        val e = engine()
        val before = state(e)
        try {
            SaveManager.deserializeState(payload, e)
            fail("Future schema must be rejected")
        } catch (_: UnsupportedSaveSchemaException) { }
        assertEquals(before, state(e))
    }

    @Test fun slotAndRecoveryPathsRejectWithoutConsumingDescriptors() {
        val e = engine()
        e.ensureSaveSlots()
        val slot = e.player.saveSlots.first()
        e.saveToSlot(slot.index)
        e.pushAutoSaveHistory("قبل", "Before")
        e.createRestorePoint("قبل", "Before")
        val before = state(e)
        e.slotPayloadSource = { SaveIntegrity.sign(payload) }
        assertTrue(e.loadFromSlot(slot.index).contains("newer schema"))
        assertTrue(e.rollbackToAutoSave().contains("newer schema"))
        assertTrue(e.restoreFromPoint().contains("newer schema"))
        assertFalse(e.player.autoSaveHistory.last().restored)
        assertFalse(e.player.restorePoints.last().used)
        assertEquals(before, state(e))
    }

    @Test fun importDoesNotClaimSuccessOrAdvanceCount() {
        val e = engine()
        val before = state(e)
        val count = e.player.jsonBackup.importedCount
        assertTrue(e.importJsonBackup(SaveIntegrity.sign(payload)).contains("newer schema"))
        assertEquals(count, e.player.jsonBackup.importedCount)
        assertEquals(before, state(e))
    }

    @Test fun prototypeMergeRejectsFutureBeforeConflictMetadataUpdates() {
        val e = engine()
        e.pushCloudSave()
        val slot = e.player.cloudSaves.first { !it.remoteOnly }
        val conflict = slot.conflict
        val before = state(e)
        e.slotPayloadSource = { SaveIntegrity.sign(payload) }
        assertTrue(e.pullCloudSave(slot.id).contains("newer schema"))
        assertEquals(conflict, slot.conflict)
        assertEquals(before, state(e))
    }
}

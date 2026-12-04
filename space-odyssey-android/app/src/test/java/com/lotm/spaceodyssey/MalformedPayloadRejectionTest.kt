package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class MalformedPayloadRejectionTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }
    private val invalid = listOf("not JSON", "[]", "null", "{", "123")

    @Test fun directLoadRejectsBeforeGameplayOrSchemaMutation() {
        val e = engine()
        val credits = e.player.credits
        val migrations = e.player.saveSchema.migrationsRun
        for (raw in invalid) {
            try { SaveManager.deserializeState(raw, e); fail("Expected malformed payload refusal") }
            catch (_: MalformedSavePayloadException) { }
            assertEquals(credits, e.player.credits)
            assertEquals(migrations, e.player.saveSchema.migrationsRun)
        }
    }

    @Test fun validEnvelopeIsNotProofOfReadableInnerPayload() {
        val e = engine()
        e.ensureSaveSlots()
        val index = e.player.saveSlots.first().index
        e.saveToSlot(index)
        e.pushAutoSaveHistory("قبل", "Before")
        e.createRestorePoint("قبل", "Before")
        val credits = e.player.credits
        for (raw in invalid) {
            val envelope = SaveIntegrity.sign(raw)
            assertTrue(SaveIntegrity.verify(envelope) is SaveIntegrity.VerifyResult.Ok)
            e.slotPayloadSource = { envelope }
            assertTrue(e.loadFromSlot(index).contains("malformed JSON"))
            assertTrue(e.rollbackToAutoSave().contains("malformed JSON"))
            assertTrue(e.restoreFromPoint().contains("malformed JSON"))
            assertEquals(credits, e.player.credits)
            assertFalse(e.player.autoSaveHistory.last().restored)
            assertFalse(e.player.restorePoints.last().used)
        }
    }

    @Test fun importAndPrototypeDoNotCountOrMergeMalformedContent() {
        val e = engine()
        e.pushCloudSave()
        val slot = e.player.cloudSaves.first { !it.remoteOnly }
        val count = e.player.jsonBackup.importedCount
        val conflicts = e.player.cloudConflictCount
        val conflictFlag = slot.conflict
        for (raw in invalid) {
            val envelope = SaveIntegrity.sign(raw)
            e.player.jsonBackup.lastImportValid = true
            assertTrue(e.importJsonBackup(envelope).contains("malformed JSON"))
            assertFalse(e.player.jsonBackup.lastImportValid)
            assertEquals(count, e.player.jsonBackup.importedCount)
            e.slotPayloadSource = { envelope }
            assertTrue(e.pullCloudSave(slot.id).contains("malformed JSON"))
            assertEquals(conflicts, e.player.cloudConflictCount)
            assertEquals(conflictFlag, slot.conflict)
        }
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class MigrationBackupFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }
    private fun counters(e: GameEngine): List<Any> = e.player.saveSchema.let {
        listOf(it.backupsCreated, it.migrationsRun, it.corruptedFieldsRepaired,
            it.unknownKeysDropped, it.lastMigrationDay, it.schemaVersion, it.validatorPassed)
    }

    @Test fun failingBackupDoesNotAdvanceAnyMigrationCounter() {
        val e = engine()
        val before = counters(e)
        val credits = e.player.credits
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected backup failure") }
        assertTrue(e.migrateSaveSchema(14, 3).contains("Pre-migration backup failed"))
        assertEquals(before, counters(e))
        assertEquals(credits, e.player.credits)
    }

    @Test fun retryReusesUncommittedBackupNumberAndWritesVerifiedPayload() {
        val e = engine()
        val number = e.player.saveSchema.backupsCreated + 1
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected backup failure") }
        e.migrateSaveSchema(14)
        val store = mutableMapOf<String, String>()
        e.slotPayloadSink = { key, value -> store[key] = value }
        e.migrateSaveSchema(14)
        assertEquals(setOf("backup_$number"), store.keys)
        assertTrue(SaveIntegrity.verify(store.values.single()) is SaveIntegrity.VerifyResult.Ok)
        assertEquals(number, e.player.saveSchema.backupsCreated)
        assertTrue(e.player.saveSchema.migrationsRun > 0)
    }

    @Test fun invalidOrOverflowingCounterDoesNotWriteOrAdvanceProbe() {
        val e = engine()
        var writes = 0
        e.slotPayloadSink = { _, _ -> writes++ }
        for (value in listOf(-1, Int.MAX_VALUE)) {
            e.player.saveSchema.backupsCreated = value
            val before = counters(e)
            assertTrue(e.migrateSaveSchema(14).contains("counter invalid or at capacity"))
            assertEquals(before, counters(e))
        }
        assertEquals(0, writes)
    }
}

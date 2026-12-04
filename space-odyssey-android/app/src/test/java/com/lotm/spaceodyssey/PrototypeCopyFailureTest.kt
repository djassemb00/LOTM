package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class PrototypeCopyFailureTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN; ensureCloudSaves() }
    private fun metadata(e: GameEngine): List<Any> {
        val s = e.player.cloudSaves.first { !it.remoteOnly }
        return listOf(s.version, s.lastSyncDay, s.sizeKb, s.conflict,
            e.player.cloudPushCount, e.player.lastCloudSyncDay)
    }

    @Test fun firstWriteFailureDoesNotClaimCopyOrAdvanceMetadata() {
        val e = engine()
        val before = metadata(e)
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected storage failure") }
        val result = e.pushCloudSave()
        assertTrue(result.contains("write failed"))
        assertTrue(result.contains("no upload"))
        assertEquals(before, metadata(e))
    }

    @Test fun failedOverwritePreservesPreviousExternalCopyAndMetadata() {
        val e = engine()
        val storage = mutableMapOf<String, String>()
        e.slotPayloadSink = { key, value -> storage[key] = value }
        e.pushCloudSave()
        val saved = storage.toMap()
        val before = metadata(e)
        e.player.credits = 777
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected failure") }
        assertTrue(e.pushCloudSave().contains("write failed"))
        assertEquals(saved, storage)
        assertEquals(before, metadata(e))
        assertEquals(777, e.player.credits)
    }

    @Test fun retryStoresVerifiedLocalCopyAndAdvancesOnlyOnce() {
        val e = engine()
        val before = e.player.cloudPushCount
        val version = e.player.cloudSaves.first { !it.remoteOnly }.version
        e.slotPayloadSink = { _, _ -> throw IllegalStateException("injected failure") }
        e.pushCloudSave()
        val storage = mutableMapOf<String, String>()
        e.slotPayloadSink = { key, value -> storage[key] = value }
        assertTrue(e.pushCloudSave().contains("not uploaded"))
        assertEquals(before + 1, e.player.cloudPushCount)
        assertEquals(version + 1, e.player.cloudSaves.first { !it.remoteOnly }.version)
        assertEquals(1, storage.size)
        assertTrue(SaveIntegrity.verify(storage.values.single()) is SaveIntegrity.VerifyResult.Ok)
    }

    @Test fun exhaustedOrInvalidCountersRejectBeforeStorageWrite() {
        val e = engine()
        val s = e.player.cloudSaves.first { !it.remoteOnly }
        var writes = 0
        e.slotPayloadSink = { _, _ -> writes++ }
        for ((version, count) in listOf(-1 to 0, Int.MAX_VALUE to 0, 0 to -1, 0 to Int.MAX_VALUE)) {
            s.version = version
            e.player.cloudPushCount = count
            val before = metadata(e)
            assertTrue(e.pushCloudSave().contains("counter invalid or at capacity"))
            assertEquals(before, metadata(e))
        }
        assertEquals(0, writes)
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.AtomicSaveStore
import com.lotm.spaceodyssey.game.BackupDiff
import com.lotm.spaceodyssey.game.CloudMerge
import com.lotm.spaceodyssey.game.DayMath
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.ProgressionMode
import com.lotm.spaceodyssey.game.RoundTrip
import com.lotm.spaceodyssey.game.SaveIntegrity
import com.lotm.spaceodyssey.game.SaveKeyRegistry
import com.lotm.spaceodyssey.game.SaveManager
import com.lotm.spaceodyssey.game.SaveSchemaMigrations
import com.lotm.spaceodyssey.game.SaveSizeCap
import com.lotm.spaceodyssey.game.SaveValidator
import com.lotm.spaceodyssey.game.SlotDescriptors
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/**
 * Section 8 (issues 701-800) — save integrity, atomic writes, schema
 * migration, validation, slots, backup diff, round-trip stability, cloud
 * merge, day math and size caps.
 *
 * Every test here exercises the pure model in SaveModel.kt (or the engine
 * wiring that calls it), so a failure names the exact rule that broke.
 */
class SaveTest {

    private fun serialize(engine: GameEngine): String = SaveManager.serializeState(
        engine.player,
        engine.missions,
        engine.storySystems,
        engine.currentSystem(),
        engine.wingman,
        LoadedSettings(engine.language, engine.gyroEnabled, engine.flightAssist, false)
    )

    private fun english(engine: GameEngine): GameEngine {
        engine.language = Language.EN
        return engine
    }

    // ---- Integrity (#732, #733, #800) ----

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            SaveIntegrity.sha256Hex("abc")
        )
    }

    @Test
    fun crc32MatchesKnownVector() {
        // Standard CRC-32 check value for "123456789".
        assertEquals(3421780262L, SaveIntegrity.crc32("123456789"))
    }

    @Test
    fun signedEnvelopeVerifies() {
        val payload = "{\"credits\":42}"
        val result = SaveIntegrity.verify(SaveIntegrity.sign(payload))
        assertTrue(result is SaveIntegrity.VerifyResult.Ok)
        assertEquals(payload, (result as SaveIntegrity.VerifyResult.Ok).payload)
        assertFalse(result.ironman)
    }

    @Test
    fun tamperedPayloadIsDetected() {
        val envelope = SaveIntegrity.sign("{\"credits\":1000}")
        val tampered = envelope.replace("1000", "9000")
        val result = SaveIntegrity.verify(tampered)
        assertTrue(result is SaveIntegrity.VerifyResult.Tampered)
    }

    @Test
    fun legacyUnsignedSaveIsAcceptedButMarked() {
        val result = SaveIntegrity.verify("{\"credits\":5,\"level\":2}")
        assertTrue(result is SaveIntegrity.VerifyResult.LegacyUnsigned)
    }

    @Test
    fun malformedInputIsRejected() {
        assertTrue(SaveIntegrity.verify("not-json") is SaveIntegrity.VerifyResult.Malformed)
        assertTrue(SaveIntegrity.verify("") is SaveIntegrity.VerifyResult.Malformed)
    }

    @Test
    fun ironmanEnvelopeCarriesTheFlag() {
        val result = SaveIntegrity.verify(SaveIntegrity.sign("{}", ironman = true))
        assertTrue(result is SaveIntegrity.VerifyResult.Ok)
        assertTrue((result as SaveIntegrity.VerifyResult.Ok).ironman)
    }

    @Test
    fun compressionRoundTripsUnicode() {
        val payload = "{\"name\":\"مركبة الفضاء\",\"credits\":12345}".repeat(50)
        val compressed = SaveIntegrity.compressToText(payload)
        assertTrue(compressed.length < payload.length)
        assertEquals(payload, SaveIntegrity.decompressFromText(compressed))
    }

    @Test
    fun decompressRejectsGarbage() {
        assertNull(SaveIntegrity.decompressFromText("!!!not-base64!!!"))
    }

    // ---- Atomic writes (#713, #714) ----

    @Test
    fun atomicCommitStoresAndReads() {
        val store = mutableMapOf<String, String>()
        val result = AtomicSaveStore.commit(store, "k", "v1")
        assertTrue(result is AtomicSaveStore.CommitResult.Committed)
        assertEquals("v1", AtomicSaveStore.read(store, "k"))
        assertNull(AtomicSaveStore.readTmp(store, "k"))
    }

    @Test
    fun crashAfterTmpWriteKeepsPreviousValue() {
        val store = mutableMapOf("k" to "old")
        val result = AtomicSaveStore.commit(store, "k", "new", AtomicSaveStore.CrashPoint.AFTER_TMP_WRITE)
        assertTrue(result is AtomicSaveStore.CommitResult.Crashed)
        assertEquals("old", AtomicSaveStore.read(store, "k"))
        assertEquals("new", AtomicSaveStore.readTmp(store, "k"))
    }

    @Test
    fun crashAfterRenameKeepsNewValueAndIgnoresTmp() {
        val store = mutableMapOf("k" to "old")
        AtomicSaveStore.commit(store, "k", "new", AtomicSaveStore.CrashPoint.AFTER_RENAME)
        assertEquals("new", AtomicSaveStore.read(store, "k"))
        // A leftover tmp is never mistaken for the committed value.
        assertEquals("new", AtomicSaveStore.readTmp(store, "k"))
    }

    // ---- Migration ladder (#719, #720, #762, #786) ----

    @Test
    fun v1FixtureMigratesWithRealRewrites() {
        val text = SaveTest::class.java.getResourceAsStream("/save_v1.json")!!.bufferedReader().readText()
        val outcome = SaveSchemaMigrations.migrate(JSONObject(text))
        assertEquals(12345, outcome.root.optInt("credits"))
        assertEquals(7, outcome.root.optInt("level"))
        assertEquals(42, outcome.root.optInt("sciCampaignDay"))
        assertEquals(SaveSchemaMigrations.CURRENT_SCHEMA, outcome.root.optInt("perfSchemaVersion"))
        assertEquals(listOf("haxx"), outcome.droppedKeys)
        assertFalse(outcome.downgradeBlocked)
        assertTrue(outcome.steps.size >= 4)
    }

    @Test
    fun migrationDoesNotMutateTheInput() {
        val input = JSONObject("{\"cr\":10,\"perfSchemaVersion\":1}")
        SaveSchemaMigrations.migrate(input)
        assertTrue(input.has("cr"))
        assertFalse(input.has("credits"))
    }

    @Test
    fun downgradeFromNewerSchemaIsBlocked() {
        val outcome = SaveSchemaMigrations.migrate(JSONObject("{\"perfSchemaVersion\":99,\"credits\":1}"))
        assertTrue(outcome.downgradeBlocked)
        assertTrue(outcome.steps.isEmpty())
        assertEquals(99, outcome.root.optInt("perfSchemaVersion"))
    }

    @Test
    fun currentSchemaIsANoOp() {
        val outcome = SaveSchemaMigrations.migrate(
            JSONObject("{\"perfSchemaVersion\":20,\"credits\":5}")
        )
        assertFalse(outcome.downgradeBlocked)
        assertTrue(outcome.droppedKeys.isEmpty())
        assertEquals(5, outcome.root.optInt("credits"))
    }

    // ---- Validation (#723, #725, #777, #779) ----

    @Test
    fun negativeCreditsAreClampedToZero() {
        val report = SaveValidator.validateAndRepair(JSONObject("{\"credits\":-500}"))
        assertEquals(0, report.root.optInt("credits"))
        assertFalse(report.ok)
        assertEquals("credits", report.repairs.first().field)
    }

    @Test
    fun zeroLevelIsRaisedToOne() {
        val report = SaveValidator.validateAndRepair(JSONObject("{\"level\":0}"))
        assertEquals(1, report.root.optInt("level"))
    }

    @Test
    fun negativeHullIsRepaired() {
        val report = SaveValidator.validateAndRepair(JSONObject("{\"hull\":-12.5}"))
        assertEquals(0.0, report.root.optDouble("hull"), 0.0)
    }

    @Test
    fun infiniteFuelIsRepairedToZero() {
        // 1e999 is valid JSON syntax that parses to Infinity.
        val report = SaveValidator.validateAndRepair(JSONObject("{\"fuel\":1e999}"))
        assertEquals(0.0, report.root.optDouble("fuel"), 0.0)
    }

    @Test
    fun cleanSaveHasNoRepairs() {
        val report = SaveValidator.validateAndRepair(
            JSONObject("{\"credits\":100,\"level\":5,\"hull\":80.0,\"fuel\":50.0}")
        )
        assertTrue(report.ok)
        assertTrue(report.repairs.isEmpty())
    }

    @Test
    fun wingmanLevelWithoutOwnershipIsFlagged() {
        val issues = SaveValidator.validateCorrelations(
            JSONObject("{\"wingmanOwned\":false,\"wingmanLevel\":3}"),
            systemsCount = 10
        )
        assertEquals(1, issues.size)
        assertEquals("wingmanLevel", issues.first().field)
    }

    @Test
    fun systemIndexOutsideGalaxyIsFlagged() {
        val issues = SaveValidator.validateCorrelations(
            JSONObject("{\"sysIndex\":99}"),
            systemsCount = 10
        )
        assertEquals(1, issues.size)
        assertEquals("sysIndex", issues.first().field)
    }

    @Test
    fun cargoOverCapacityIsFlagged() {
        assertNotNull(SaveValidator.checkCargoCapacity(500, 100))
        assertNull(SaveValidator.checkCargoCapacity(50, 100))
    }

    // ---- Slots (#701-#704) ----

    @Test
    fun slotDescriptorMeasuresTheRealPayload() {
        val payload = "{\"credits\":1}"
        val descriptor = SlotDescriptors.describe(
            index = 1, used = true, day = 3, credits = 1, level = 2,
            payload = payload, savedAtEpochSec = 123L
        )
        assertEquals(payload.toByteArray(Charsets.UTF_8).size, descriptor.sizeBytes)
        assertEquals(SaveIntegrity.sha256Hex(payload).take(12), descriptor.checksum)
    }

    @Test
    fun slotReportCountsOccupancy() {
        val used = SlotDescriptors.describe(1, true, 1, 0, 1, "{}", 0L)
        val free = SlotDescriptors.describe(2, false, 0, 0, 1, "", 0L)
        val report = SlotDescriptors.report(listOf(used, free))
        assertEquals(1, report.usedCount)
        assertEquals(1, report.freeCount)
    }

    // ---- Backup diff + changelog (#764, #765) ----

    @Test
    fun diffListsChangedKeysWithOldAndNewValues() {
        val old = JSONObject("{\"credits\":100,\"level\":2}")
        val new = JSONObject("{\"credits\":250,\"level\":2,\"hull\":90}")
        val changes = BackupDiff.diff(old, new)
        assertEquals(2, changes.size)
        val credits = changes.first { it.key == "credits" }
        assertEquals("100", credits.oldValue)
        assertEquals("250", credits.newValue)
        val hull = changes.first { it.key == "hull" }
        assertNull(hull.oldValue)
    }

    @Test
    fun identicalSavesHaveAnEmptyDiff() {
        val save = JSONObject("{\"credits\":100,\"level\":2}")
        assertTrue(BackupDiff.diff(save, JSONObject(save.toString())).isEmpty())
    }

    @Test
    fun changelogIsHumanReadable() {
        val changes = BackupDiff.diff(JSONObject("{\"credits\":1}"), JSONObject("{\"credits\":2}"))
        val lines = BackupDiff.changelog(changes)
        assertEquals(1, lines.size)
        assertTrue(lines.first().contains("credits"))
    }

    // ---- Round-trip stability (#768) ----

    @Test
    fun canonicalFormSortsKeysRecursively() {
        val a = RoundTrip.canonical("{\"b\":1,\"a\":{\"d\":4,\"c\":3}}")
        val b = RoundTrip.canonical("{\"a\":{\"c\":3,\"d\":4},\"b\":1}")
        assertEquals(a, b)
    }

    @Test
    fun saveLoadSaveReachesAFixedPoint() {
        // The first load may normalize derived fields (e.g. galPosLy is
        // re-derived from the active system); after one pass the serialized
        // form must be byte-stable.
        val e1 = GameEngine(soundEngine = null)
        val json1 = serialize(e1)
        val e2 = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json1, e2)
        val json2 = serialize(e2)
        val e3 = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json2, e3)
        val json3 = serialize(e3)
        val drift = BackupDiff.diff(JSONObject(json2), JSONObject(json3))
        assertTrue("save/load/save drifted in ${drift.take(25)}", RoundTrip.isStable(json2, json3))
    }

    // ---- Cloud merge (#744, #745) ----

    @Test
    fun newerRemoteWinsPerKey() {
        val local = JSONObject("{\"credits\":100,\"level\":2}")
        val remote = JSONObject("{\"credits\":900,\"level\":2}")
        val outcome = CloudMerge.merge(local, remote, localTs = 100L, remoteTs = 200L)
        assertTrue(outcome.remoteWon)
        assertEquals(900, outcome.merged.optInt("credits"))
        assertEquals(1, outcome.conflicts.size)
        assertEquals("remote", outcome.conflicts.first().winner)
    }

    @Test
    fun newerLocalKeepsItsValues() {
        val local = JSONObject("{\"credits\":100}")
        val remote = JSONObject("{\"credits\":900}")
        val outcome = CloudMerge.merge(local, remote, localTs = 300L, remoteTs = 200L)
        assertFalse(outcome.remoteWon)
        assertEquals(100, outcome.merged.optInt("credits"))
        assertEquals("local", outcome.conflicts.first().winner)
    }

    @Test
    fun equalTimestampsKeepLocalAndRecordATie() {
        val local = JSONObject("{\"credits\":100}")
        val remote = JSONObject("{\"credits\":900}")
        val outcome = CloudMerge.merge(local, remote, localTs = 200L, remoteTs = 200L)
        assertEquals(100, outcome.merged.optInt("credits"))
        assertEquals("local-tie", outcome.conflicts.first().winner)
    }

    @Test
    fun identicalSavesMergeWithoutConflicts() {
        val save = JSONObject("{\"credits\":100}")
        val outcome = CloudMerge.merge(save, JSONObject(save.toString()), 1L, 2L)
        assertTrue(outcome.conflicts.isEmpty())
    }

    // ---- Day math (#798) ----

    @Test
    fun dayOfEpochUsesUtcBoundaries() {
        assertEquals(0L, DayMath.dayOfEpoch(0L))
        assertEquals(0L, DayMath.dayOfEpoch(86_399L))
        assertEquals(1L, DayMath.dayOfEpoch(86_400L))
        assertEquals(-1L, DayMath.dayOfEpoch(-1L))
    }

    @Test
    fun daysBetweenCountsUtcDays() {
        assertEquals(2L, DayMath.daysBetween(0L, 2 * 86_400L + 100L))
        assertEquals(0L, DayMath.daysBetween(100L, 86_300L))
    }

    @Test
    fun dayMathIsTimezoneIndependent() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
            val a = DayMath.dayOfEpoch(1_700_000_000L)
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val b = DayMath.dayOfEpoch(1_700_000_000L)
            assertEquals(a, b)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    // ---- Size cap (#746, #747) ----

    @Test
    fun sizeCapVerdicts() {
        assertEquals(SaveSizeCap.Verdict.OK, SaveSizeCap.check(1024))
        assertEquals(SaveSizeCap.Verdict.WARN, SaveSizeCap.check(SaveSizeCap.WARN_BYTES + 1))
        assertEquals(SaveSizeCap.Verdict.REJECT, SaveSizeCap.check(SaveSizeCap.MAX_BYTES + 1))
    }

    // ---- Key registry (#772-#774, #795) ----

    @Test
    fun realSaveContainsNoUnregisteredKeys() {
        val engine = GameEngine(soundEngine = null)
        val root = JSONObject(serialize(engine))
        val keys = root.keys()
        val unknown = mutableListOf<String>()
        while (keys.hasNext()) {
            val k = keys.next()
            if (!SaveKeyRegistry.isKnown(k)) unknown += k
        }
        assertTrue("unregistered keys: $unknown", unknown.isEmpty())
    }

    @Test
    fun schemaDocCoversTheCoreKeys() {
        val doc = SaveKeyRegistry.schemaDoc()
        assertTrue(doc.contains("credits"))
        assertTrue(doc.contains("core"))
    }

    // ---- Stress (#792) ----

    @Test
    fun tenThousandKeySaveCanonicalizesAndDiffs() {
        val big = JSONObject()
        for (i in 0 until 10_000) big.put("k$i", i)
        val canon = RoundTrip.canonical(big.toString())
        assertTrue(canon.contains("\"k9999\""))
        val other = JSONObject(big.toString())
        other.put("k5000", -1)
        val changes = BackupDiff.diff(big, other)
        assertEquals(1, changes.size)
        assertEquals("k5000", changes.first().key)
    }

    // ---- Engine wiring: slots, autosaves, restore points, cloud, backups ----

    @Test
    fun slotSaveAndLoadRestoresWorldState() {
        val engine = english(GameEngine(soundEngine = null))
        engine.player.credits = 31337
        engine.player.pos = Vec3d(111.0, 222.0, 333.0)
        engine.saveToSlot(1)
        engine.player.credits = 1
        engine.player.pos = Vec3d.ZERO
        engine.loadFromSlot(1)
        assertEquals(31337, engine.player.credits)
        assertEquals(111.0, engine.player.pos.x, 0.0)
        assertEquals(222.0, engine.player.pos.y, 0.0)
    }

    @Test
    fun slotPayloadSurvivesARestartViaTheStore() {
        val store = mutableMapOf<String, String>()
        val first = GameEngine(soundEngine = null)
        first.slotPayloadSink = { k, v -> store[k] = v }
        first.slotPayloadSource = { k -> store[k] }
        first.player.credits = 4242
        first.saveToSlot(1)

        val second = GameEngine(soundEngine = null)
        second.slotPayloadSink = { k, v -> store[k] = v }
        second.slotPayloadSource = { k -> store[k] }
        second.loadFromSlot(1)
        assertEquals(4242, second.player.credits)
    }

    @Test
    fun autosaveRollbackRestoresState() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 500
        engine.pushAutoSaveHistory("before jump", "Before jump")
        engine.player.credits = 1
        engine.rollbackToAutoSave()
        assertEquals(500, engine.player.credits)
    }

    @Test
    fun restorePointRestoresState() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 600
        engine.createRestorePoint("warp", "Warp")
        engine.player.credits = 2
        engine.restoreFromPoint()
        assertEquals(600, engine.player.credits)
    }

    @Test
    fun exportThenImportRestoresState() {
        val source = GameEngine(soundEngine = null)
        source.player.credits = 777
        source.exportJsonBackup()
        val exported = source.player.jsonBackup.lastExportPayload
        assertTrue(exported.isNotEmpty())

        val target = GameEngine(soundEngine = null)
        target.importJsonBackup(exported)
        assertEquals(777, target.player.credits)
    }

    @Test
    fun tamperedBackupIsRejectedAndStateIsUntouched() {
        val engine = english(GameEngine(soundEngine = null))
        engine.player.credits = 111
        val tampered = SaveIntegrity.sign("{\"credits\":999,\"level\":1,\"sysSeed\":1}")
            .replace("999", "000")
        val message = engine.importJsonBackup(tampered)
        assertTrue(message.contains("Invalid"))
        assertEquals(111, engine.player.credits)
    }

    @Test
    fun cloudPushThenNewerRemotePullRestoresPushedState() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 1000
        engine.pushCloudSave()
        engine.player.credits = 5
        val slot = engine.player.cloudSaves.first { it.id == "cloud_phone" }
        slot.lastSyncDay = engine.player.campaignDay + 10
        engine.pullCloudSave("cloud_phone")
        assertEquals(1000, engine.player.credits)
    }

    @Test
    fun migrateSaveSchemaRunsTheRealLadderAndBacksUp() {
        val engine = GameEngine(soundEngine = null)
        val backupsBefore = engine.player.saveSchema.backupsCreated
        engine.migrateSaveSchema(14, 0)
        assertEquals(backupsBefore + 1, engine.player.saveSchema.backupsCreated)
        assertEquals(SaveSchemaMigrations.CURRENT_SCHEMA, engine.player.saveSchema.schemaVersion)
        assertTrue(engine.player.saveSchema.migrationsRun > 0)
    }

    @Test
    fun migrateSaveSchemaRefusesNewerSaves() {
        val engine = english(GameEngine(soundEngine = null))
        val message = engine.migrateSaveSchema(99, 0)
        assertTrue(message.contains("newer"))
        assertEquals(SaveSchemaMigrations.CURRENT_SCHEMA, engine.player.saveSchema.schemaVersion)
    }

    @Test
    fun ironmanSlotPayloadIsSignedAsIronman() {
        val store = mutableMapOf<String, String>()
        val engine = GameEngine(soundEngine = null)
        engine.slotPayloadSink = { k, v -> store[k] = v }
        engine.player.progressionMode = ProgressionMode.IRONMAN
        engine.saveToSlot(2)
        val envelope = store["slot_2"]
        assertNotNull(envelope)
        val result = SaveIntegrity.verify(envelope!!)
        assertTrue(result is SaveIntegrity.VerifyResult.Ok)
        assertTrue((result as SaveIntegrity.VerifyResult.Ok).ironman)
    }

    @Test
    fun loadingAnOldSaveRecordsMigrationAndRepairs() {
        // A v1 save with out-of-range values: the load path must migrate it,
        // repair it, and count both.
        val engine = GameEngine(soundEngine = null)
        val old = JSONObject(
            "{\"cr\":-50,\"lvl\":0,\"day\":3,\"perfSchemaVersion\":1,\"haxx\":1}"
        )
        SaveManager.deserializeState(old.toString(), engine)
        assertTrue(engine.player.saveSchema.migrationsRun > 0)
        assertTrue(engine.player.saveSchema.unknownKeysDropped >= 1)
        assertTrue(engine.player.credits >= 0)
        assertTrue(engine.player.level >= 1)
    }
}

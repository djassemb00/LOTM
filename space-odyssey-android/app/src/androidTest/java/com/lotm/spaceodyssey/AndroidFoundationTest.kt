package com.lotm.spaceodyssey

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Isolated emulator app data only. No external backup/deletion or performance claim. */
@RunWith(AndroidJUnit4::class)
class AndroidFoundationTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun resetOwnedTestData() {
        assertTrue(context.getSharedPreferences("lotm_privacy", Context.MODE_PRIVATE).edit().clear().commit())
        assertTrue(context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE).edit().clear().commit())
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
    }

    @After fun cleanup() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun diagnosticsDefaultOffAndTogglePersistsInAndroidPreferences() {
        assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
        SpaceOdysseyApp.setDiagnosticsEnabled(context, true)
        assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context.applicationContext))
        context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE).edit()
            .putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
            .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, System.currentTimeMillis()).commit()
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
        assertFalse(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
            .contains(SpaceOdysseyApp.KEY_LAST_CRASH))
    }

    @Test fun slotWrittenThroughAndroidStoreLoadsInFreshEngineWithoutSharedCache() {
        val first = GameEngine(soundEngine = null).apply { language = Language.EN }
        SaveManager.installSlotStore(context, first)
        first.player.credits = 4321
        assertTrue(first.saveToSlot(1).contains("Saved to"))
        val second = GameEngine(soundEngine = null).apply { language = Language.EN }
        SaveManager.installSlotStore(context, second)
        second.player.credits = 1
        assertTrue(second.loadFromSlot(1).contains("Loaded"))
        assertEquals(4321, second.player.credits)
    }

    @Test fun corruptedAndroidSlotIsRejectedWithoutUsingWarmCache() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        SaveManager.installSlotStore(context, engine)
        engine.player.credits = 4321
        assertTrue(engine.saveToSlot(1).contains("Saved to"))
        val prefs = context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE)
        val original = prefs.getString("slot_1", null)
        assertNotNull(original)
        // A known malformed envelope, not merely an arbitrary JSON gameplay object.
        assertTrue(prefs.edit().putString("slot_1", "{\"v\":1,\"payload\":false}").commit())
        engine.player.credits = 9876
        assertTrue(engine.loadFromSlot(1).contains("corrupt"))
        assertEquals(9876, engine.player.credits)
        assertTrue(prefs.edit().putString("slot_1", original).commit())
        assertTrue(engine.loadFromSlot(1).contains("Loaded"))
        assertEquals(4321, engine.player.credits)
    }

    @Test fun androidCrashRetentionRejectsExpiredFutureLegacyAndWrongTypes() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, true)
        val prefs = context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
        val now = 2_000_000_000_000L
        fun seed(at: Long) {
            assertTrue(prefs.edit().clear()
                .putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
                .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, at).commit())
        }
        seed(now - com.lotm.spaceodyssey.game.CrashPrivacy.RETENTION_MS + 1)
        SpaceOdysseyApp.purgeExpiredCrash(context, now)
        assertTrue(prefs.contains(SpaceOdysseyApp.KEY_LAST_CRASH))
        for (at in listOf(0L, now + 1, now - com.lotm.spaceodyssey.game.CrashPrivacy.RETENTION_MS)) {
            seed(at)
            SpaceOdysseyApp.purgeExpiredCrash(context, now)
            assertTrue("Rejected timestamp $at must clear all owned crash fields", prefs.all.isEmpty())
        }
        seed(now)
        assertTrue(prefs.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH_THREAD, "legacy-thread").commit())
        SpaceOdysseyApp.purgeExpiredCrash(context, now)
        assertTrue(prefs.all.isEmpty())
        seed(now)
        assertTrue(prefs.edit().putInt(SpaceOdysseyApp.KEY_LAST_CRASH, 7).commit())
        SpaceOdysseyApp.purgeExpiredCrash(context, now)
        assertTrue(prefs.all.isEmpty())
        seed(now)
        assertTrue(prefs.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH_AT, "wrong-type").commit())
        SpaceOdysseyApp.purgeExpiredCrash(context, now)
        assertTrue(prefs.all.isEmpty())
    }

    @Test fun disablingDiagnosticsClearsCrashButPreservesSlotPayload() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        SaveManager.installSlotStore(context, engine)
        engine.player.credits = 2468
        assertTrue(engine.saveToSlot(1).contains("Saved to"))
        val slots = context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE)
        val saved = slots.getString("slot_1", null)
        assertNotNull(saved)
        SpaceOdysseyApp.setDiagnosticsEnabled(context, true)
        val crash = context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
        assertTrue(crash.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
            .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, System.currentTimeMillis()).commit())
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
        assertTrue(crash.all.isEmpty())
        assertEquals(saved, slots.getString("slot_1", null))
        engine.player.credits = 1
        assertTrue(engine.loadFromSlot(1).contains("Loaded"))
        assertEquals(2468, engine.player.credits)
    }

    @Test fun mainActivityCanPauseResumeAndRecreate() {
        val launched = try {
            ActivityScenario.launch(MainActivity::class.java)
        } catch (failure: Throwable) {
            val traces = Thread.getAllStackTraces().entries.sortedBy { it.key.name }
            val full = traces.joinToString("\n\n") { (thread, stack) ->
                "Thread ${thread.name} (${thread.state})\n" + stack.joinToString("\n")
            }
            context.getExternalFilesDir(null)?.let { folder ->
                java.io.File(folder, "foundation-thread-dump.txt").writeText(full)
            }
            val selected = traces.filter { (thread, _) ->
                thread == android.os.Looper.getMainLooper().thread ||
                    thread.name.contains("GLThread") || thread.name.contains("RenderThread")
            }.joinToString("\n\n") { (thread, stack) ->
                "Thread ${thread.name} (${thread.state})\n" + stack.take(25).joinToString("\n")
            }
            throw AssertionError("Activity launch failed; sampled threads:\n$selected", failure)
        }
        launched.use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            scenario.onActivity { activity ->
                assertEquals(android.content.Intent.ACTION_MAIN, activity.intent.action)
                assertEquals(setOf(android.content.Intent.CATEGORY_LAUNCHER), activity.intent.categories)
                assertNull(activity.intent.data)
                assertNull(activity.intent.clipData)
                assertNull(activity.intent.extras)
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.recreate()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }
}

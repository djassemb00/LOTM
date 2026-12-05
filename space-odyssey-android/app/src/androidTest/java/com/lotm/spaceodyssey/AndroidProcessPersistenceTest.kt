package com.lotm.spaceodyssey

import android.content.Context
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Run only through run_android_process_persistence.sh; phases deliberately retain data. */
@RunWith(AndroidJUnit4::class)
class AndroidProcessPersistenceTest {
    @Test fun persistedStateAcrossForcedStops() {
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("persistencePhase")
        assumeTrue("Requires the ordered host-side process protocol", phase != null)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val marker = context.getSharedPreferences("foundation_process_protocol", Context.MODE_PRIVATE)
        val token = args.getString("protocolToken")!!
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        SaveManager.installSlotStore(context, engine)
        val pid = Process.myPid()
        if (phase == "seed") {
            assertTrue(context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE).edit().clear().commit())
            SpaceOdysseyApp.setDiagnosticsEnabled(context, true)
            engine.player.credits = 314159
            assertTrue(engine.saveToSlot(1).contains("Saved to"))
            assertTrue(marker.edit().clear().putString("token", token).putInt("pid", pid)
                .putString("phase", "seed").commit())
        } else {
            assertEquals(token, marker.getString("token", null))
            assertNotEquals("Must execute in a different OS process", marker.getInt("pid", -1), pid)
            engine.player.credits = 1
            assertTrue(engine.loadFromSlot(1).contains("Loaded"))
            assertEquals(314159, engine.player.credits)
            when (phase) {
                "disable" -> {
                    assertEquals("seed", marker.getString("phase", null))
                    assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
                    SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
                    assertTrue(marker.edit().putInt("pid", pid).putString("phase", "disable").commit())
                }
                "verifyDisabled" -> {
                    assertEquals("disable", marker.getString("phase", null))
                    assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
                    assertTrue(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE).all.isEmpty())
                    assertTrue(marker.edit().clear().commit())
                    assertTrue(context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE).edit().clear().commit())
                }
                else -> fail("Unexpected process protocol phase")
            }
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
            putString("stream", "PROCESS_PROTOCOL_OK phase=$phase pid=$pid token=$token\n")
        })
    }
}

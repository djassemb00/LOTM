package com.lotm.spaceodyssey

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.Configurator
import com.lotm.spaceodyssey.game.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Actual menu/reset/save callback with OS taps; entry callback is not a HUD touch test. */
@RunWith(AndroidJUnit4::class)
class AndroidNewGameMenuTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE)
    private val slots get() = context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE)
    private var oldIdleTimeout = 0L
    @Before fun reset() {
        oldIdleTimeout = Configurator.getInstance().waitForIdleTimeout
        Configurator.getInstance().setWaitForIdleTimeout(0)
        assertTrue(prefs.edit().clear().commit())
        assertTrue(slots.edit().clear().commit())
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, true))
    }
    @After fun cleanup() {
        Configurator.getInstance().setWaitForIdleTimeout(oldIdleTimeout)
        assertTrue(prefs.edit().clear().commit())
        assertTrue(slots.edit().clear().commit())
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, false))
    }
    private fun savedCredits(): Int? {
        val raw = prefs.getString("game_state_json", null) ?: return null
        val verified = SaveIntegrity.verify(raw)
        return if (verified is SaveIntegrity.VerifyResult.Ok) JSONObject(verified.payload).getInt("credits") else null
    }
    private fun exercise(language: Language) {
        val input = GameUiInput()
        val seed = GameEngine(soundEngine = null).apply { this.language = language }
        seed.player.credits = 86420
        SaveManager.installSlotStore(context, seed)
        // saveToSlot uses the engine language, so do not assert a language-specific banner.
        seed.saveToSlot(1)
        val previousSlot = requireNotNull(slots.getString("slot_1", null))
        assertTrue(SaveManager.saveToPrefs(context, seed, LoadedSettings(language = language)))
        val reset = Localization.resetSave(language)
        val cancel = if (language == Language.EN) "Cancel" else "إلغاء"
        val confirm = if (language == Language.EN) "Start new game" else "بدء لعبة جديدة"
        val title = if (language == Language.EN) "Start a new game?" else "بدء لعبة جديدة؟"
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.onMenuClicked() }
            input.tap(reset, scroll = true)
            assertEquals(86420, savedCredits())
            input.tap(cancel)
            input.gone(title)
            assertEquals(86420, savedCredits())
            assertEquals(previousSlot, slots.getString("slot_1", null))

            input.tap(reset, scroll = true)
            input.tap(confirm)
            input.await("new main save has initial credits") { savedCredits() == 1200 }
            input.gone(title)
            input.gone(reset)
            assertEquals(previousSlot, slots.getString("slot_1", null))
            assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
            scenario.recreate()
            assertEquals(1200, savedCredits())
            assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
        }
        val restored = GameEngine(soundEngine = null)
        val settings = requireNotNull(SaveManager.loadFromPrefs(context, restored))
        assertEquals(language, settings.language)
        assertEquals(1200, restored.player.credits)
        SaveManager.installSlotStore(context, restored)
        restored.language = Language.EN
        // Loading also restores the snapshot language before constructing its banner.
        val outcome = restored.loadFromSlot(1)
        assertTrue("Slot must load successfully: $outcome", outcome.contains("Loaded") || outcome.contains("حُمّل"))
        assertEquals(86420, restored.player.credits)
    }
    @Test fun englishNewGameCancelConfirmPersistAndPreserveSlot() = exercise(Language.EN)
    @Test fun arabicNewGameCancelConfirmPersistAndPreserveSlot() = exercise(Language.AR)
}

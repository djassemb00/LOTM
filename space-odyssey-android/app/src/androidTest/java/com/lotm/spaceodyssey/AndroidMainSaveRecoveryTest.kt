package com.lotm.spaceodyssey

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic persisted recovery layouts, not actual interrupted disk transactions. */
@RunWith(AndroidJUnit4::class)
class AndroidMainSaveRecoveryTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE)
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    @Before fun reset() { assertTrue(prefs.edit().clear().commit()) }
    @After fun cleanup() { assertTrue(prefs.edit().clear().commit()) }

    private fun savedEnvelope(credits: Int): String {
        val source = engine()
        source.player.credits = credits
        assertTrue(SaveManager.saveToPrefs(context, source, LoadedSettings(language = Language.EN)))
        assertFalse(prefs.contains("game_state_json_tmp"))
        return requireNotNull(prefs.getString("game_state_json", null))
    }

    @Test fun missingMainRecoversStagedEnvelope() {
        val good = savedEnvelope(13579)
        assertTrue(prefs.edit().remove("game_state_json").putString("game_state_json_tmp", good).commit())
        val target = engine()
        target.player.credits = 1
        val before = SaveManager.tmpRecoveries
        assertNotNull(SaveManager.loadFromPrefs(context, target))
        assertEquals(13579, target.player.credits)
        assertEquals(before + 1, SaveManager.tmpRecoveries)
        assertEquals("recovered-from-tmp", SaveManager.lastIntegrityStatus)
        assertFalse(SaveManager.lastLoadWasCorrupt)
    }

    @Test fun corruptMainRecoversButValidMainWinsOverStagedCopy() {
        val older = savedEnvelope(1111)
        val newer = savedEnvelope(2222)
        assertTrue(prefs.edit().putString("game_state_json", "{\"v\":1,\"payload\":false}")
            .putString("game_state_json_tmp", older).commit())
        val recovered = engine()
        assertNotNull(SaveManager.loadFromPrefs(context, recovered))
        assertEquals(1111, recovered.player.credits)
        assertTrue(prefs.edit().putString("game_state_json", newer).commit())
        val target = engine()
        val before = SaveManager.tmpRecoveries
        assertNotNull(SaveManager.loadFromPrefs(context, target))
        assertEquals(2222, target.player.credits)
        assertEquals(before, SaveManager.tmpRecoveries)
        assertEquals("signed", SaveManager.lastIntegrityStatus)
    }

    @Test fun bothCorruptOrOnlyCorruptStageRejectWithoutChangingCredits() {
        val bad = "{\"v\":1,\"payload\":false}"
        for (hasMain in listOf(true, false)) {
            val edit = prefs.edit().clear().putString("game_state_json_tmp", bad)
            if (hasMain) edit.putString("game_state_json", bad)
            assertTrue(edit.commit())
            val target = engine()
            target.player.credits = 97531
            val before = SaveManager.corruptLoadCount
            assertNull(SaveManager.loadFromPrefs(context, target))
            assertEquals(97531, target.player.credits)
            assertEquals(before + 1, SaveManager.corruptLoadCount)
            assertTrue(SaveManager.lastLoadWasCorrupt)
            // Rejection must not silently overwrite the evidence with a fresh game.
            assertEquals(bad, prefs.getString("game_state_json_tmp", null))
            assertEquals(hasMain, prefs.contains("game_state_json"))
        }
    }
}

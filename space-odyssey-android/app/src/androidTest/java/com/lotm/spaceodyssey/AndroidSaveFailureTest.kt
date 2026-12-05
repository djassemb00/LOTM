package com.lotm.spaceodyssey

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Injected failures BEFORE delegate commit; not Android's partial in-memory update semantics. */
@RunWith(AndroidJUnit4::class)
class AndroidSaveFailureTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE)
    private val settings = LoadedSettings(language = Language.EN)
    @Before fun reset() { assertTrue(prefs.edit().clear().commit()) }
    @After fun cleanup() { assertTrue(prefs.edit().clear().commit()) }

    private class FaultContext(base: Context, private val failAt: Int, private val throws: Boolean) : ContextWrapper(base) {
        var commits = 0
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val real = super.getSharedPreferences(name, mode)
            if (name != "space_odyssey_save_v2") return real
            return object : SharedPreferences by real {
                override fun edit(): SharedPreferences.Editor {
                    val editor = real.edit()
                    return object : SharedPreferences.Editor by editor {
                        // Fluent calls must return the wrapper, not bypass the injected commit.
                        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                            editor.putString(key, value)
                            return this
                        }
                        override fun remove(key: String?): SharedPreferences.Editor {
                            editor.remove(key)
                            return this
                        }
                        override fun commit(): Boolean {
                            commits++
                            if (commits == failAt) {
                                if (throws) throw IllegalStateException("injected pre-commit failure")
                                return false
                            }
                            return editor.commit()
                        }
                    }
                }
            }
        }
    }

    private fun checkFailure(at: Int, throws: Boolean) {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        engine.player.credits = 1234
        assertTrue(SaveManager.saveToPrefs(context, engine, settings))
        val original = prefs.getString("game_state_json", null)
        val attempts = SaveManager.saveAttempts
        val failures = SaveManager.saveFailures
        val successes = SaveManager.saveSuccesses
        val timestamp = SaveManager.lastSaveAtEpochSec
        val fault = FaultContext(context, at, throws)
        engine.player.credits = 5678
        assertFalse(SaveManager.saveToPrefs(fault, engine, settings))
        assertEquals(at, fault.commits)
        assertEquals(attempts + 1, SaveManager.saveAttempts)
        assertEquals(failures + 1, SaveManager.saveFailures)
        assertEquals(successes, SaveManager.saveSuccesses)
        assertEquals(timestamp, SaveManager.lastSaveAtEpochSec)
        assertFalse(SaveManager.lastSaveSucceeded)
        assertEquals(original, prefs.getString("game_state_json", null))
        assertEquals(at == 2, prefs.contains("game_state_json_tmp"))
        val restored = GameEngine(soundEngine = null)
        assertNotNull(SaveManager.loadFromPrefs(context, restored))
        assertEquals(1234, restored.player.credits)
        // Retry on the real store succeeds and clears any staged copy.
        assertTrue(SaveManager.saveToPrefs(context, engine, settings))
        assertFalse(prefs.contains("game_state_json_tmp"))
        assertNotNull(SaveManager.loadFromPrefs(context, restored))
        assertEquals(5678, restored.player.credits)
    }

    @Test fun stagingFalseStopsBeforePromotion() = checkFailure(1, false)
    @Test fun promotionFalseRetainsStageAndPreviousMain() = checkFailure(2, false)
    @Test fun stagingExceptionCountsOneAttemptAndFailure() = checkFailure(1, true)
    @Test fun promotionExceptionCountsOneAttemptAndFailure() = checkFailure(2, true)
}

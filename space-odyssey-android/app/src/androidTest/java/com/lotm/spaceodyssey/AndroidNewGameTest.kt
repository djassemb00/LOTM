package com.lotm.spaceodyssey

import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.SaveManager
import com.lotm.spaceodyssey.ui.OverlayDialogs
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidNewGameTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE)
    @Before fun reset() { assertTrue(prefs.edit().clear().commit()) }
    @After fun cleanup() {
        assertTrue(prefs.edit().clear().commit())
        assertTrue(context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE).edit().clear().commit())
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
    }
    private fun fault(throwing: Boolean): Context = object : ContextWrapper(context) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val real = super.getSharedPreferences(name, mode)
            if (name != "space_odyssey_save_v2") return real
            return object : SharedPreferences by real {
                override fun edit(): SharedPreferences.Editor {
                    val editor = real.edit()
                    return object : SharedPreferences.Editor by editor {
                        override fun clear(): SharedPreferences.Editor { editor.clear(); return this }
                        override fun commit(): Boolean {
                            if (throwing) throw IllegalStateException("injected clear failure")
                            return false
                        }
                    }
                }
            }
        }
    }
    private fun rejectClear(throwing: Boolean) {
        assertTrue(prefs.edit().putString("sentinel", "previous").commit())
        assertFalse(SaveManager.clearPrefs(fault(throwing)))
        assertEquals("previous", prefs.getString("sentinel", null))
    }
    @Test fun clearFalseIsReported() = rejectClear(false)
    @Test fun clearExceptionIsReported() = rejectClear(true)
    @Test fun successfulClearDoesNotDeleteSlotsOrPrivacy() {
        assertTrue(prefs.edit().putString("sentinel", "previous").commit())
        val slots = context.getSharedPreferences("space_odyssey_slots_v1", Context.MODE_PRIVATE)
        assertTrue(slots.edit().putString("sentinel", "slot bytes").commit())
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, true))
        assertTrue(SaveManager.clearPrefs(context))
        assertTrue(prefs.all.isEmpty())
        assertEquals("slot bytes", slots.getString("sentinel", null))
        assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
    }
    private fun exerciseDialog(language: Language) {
        var resets = 0
        var confirmations = 0
        lateinit var dialog: AlertDialog
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                dialog = OverlayDialogs.showNewGameConfirmation(activity, language,
                    { resets++; true }, { confirmations++ })
                assertTrue(dialog.findViewById<TextView>(android.R.id.message).text.toString()
                    .contains(if (language == Language.EN) "NOT be deleted" else "لن تُحذف"))
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            assertEquals(0, resets)
            assertEquals(0, confirmations)
            scenario.onActivity { activity ->
                dialog = OverlayDialogs.showNewGameConfirmation(activity, language,
                    { resets++; true }, { confirmations++ })
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            assertEquals(1, resets)
            assertEquals(1, confirmations)
            scenario.onActivity { activity ->
                dialog = OverlayDialogs.showNewGameConfirmation(activity, language,
                    { resets++; false }, { confirmations++ })
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            assertEquals(2, resets)
            assertEquals(1, confirmations)
            scenario.onActivity {
                val expected = if (language == Language.EN) "New game not confirmed" else "لم يُؤكّد بدء اللعبة"
                fun containsTitle(view: android.view.View): Boolean {
                    if (view is TextView && view.text.toString() == expected) return true
                    return view is android.view.ViewGroup && (0 until view.childCount).any { i -> containsTitle(view.getChildAt(i)) }
                }
                assertTrue(android.view.inspector.WindowInspector.getGlobalWindowViews().any { view -> containsTitle(view) })
            }
        }
    }
    @Test fun englishConfirmationDoesNotTreatFailureAsSuccess() = exerciseDialog(Language.EN)
    @Test fun arabicConfirmationDoesNotTreatFailureAsSuccess() = exerciseDialog(Language.AR)
}

package com.lotm.spaceodyssey

import android.app.AlertDialog
import android.content.Context
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.ui.OverlayDialogs
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real dialog buttons, not touch coordinates, accessibility acceptance or a full menu journey. */
@RunWith(AndroidJUnit4::class)
class AndroidPrivacyDialogTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Before fun reset() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE).edit().clear().commit())
    }
    @After fun cleanup() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE).edit().clear().commit())
    }

    private fun exercise(language: Language) {
        // Same production dialog builder, bound to an isolated engine and a callback spy.
        val engine = GameEngine(soundEngine = null).apply { this.language = language }
        engine.player.credits = 8642
        var saves = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                fun dialog() = OverlayDialogs.showLocalPrivacy(activity, engine) { saves++ }
                val closed = dialog()
                assertTrue(closed.isShowing)
                val disclosure = closed.findViewById<TextView>(android.R.id.message).text.toString()
                assertTrue(disclosure.contains("14"))
                assertTrue(disclosure.contains(if (language == Language.EN) "not full data erasure" else "ليس حذف كل بياناتك"))
                assertEquals(if (language == Language.EN) "Enable locally" else "تفعيل محلي",
                    closed.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
                closed.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                assertFalse(SpaceOdysseyApp.diagnosticsEnabled(activity))
                assertFalse(engine.player.crashReporting.enabled)
                assertEquals(0, saves)

                OverlayDialogs.showLocalPrivacy(activity, engine) { saves++ }
                    .getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                assertTrue(SpaceOdysseyApp.diagnosticsEnabled(activity))
                assertTrue(engine.player.crashReporting.enabled)
                assertEquals(1, saves)
                engine.logCrash("سبب اختبار", "Test reason")
                assertFalse(engine.player.crashLogs.isEmpty())
                val crash = activity.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
                assertTrue(crash.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
                    .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, System.currentTimeMillis()).commit())

                // Closing while enabled must likewise leave consent unchanged.
                OverlayDialogs.showLocalPrivacy(activity, engine) { saves++ }
                    .getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                assertTrue(SpaceOdysseyApp.diagnosticsEnabled(activity))
                assertEquals(1, saves)
                val disabled = OverlayDialogs.showLocalPrivacy(activity, engine) { saves++ }
                assertEquals(if (language == Language.EN) "Disable & clear records" else "تعطيل وحذف السجلات",
                    disabled.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString())
                disabled.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                val crash = activity.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
                assertFalse(SpaceOdysseyApp.diagnosticsEnabled(activity))
                assertFalse(engine.player.crashReporting.enabled)
                assertTrue(engine.player.crashLogs.isEmpty())
                assertTrue(crash.all.isEmpty())
                assertEquals(2, saves)
                assertEquals(8642, engine.player.credits)
            }
        }
    }
    @Test fun englishPrivacyDialogConsentAndClear() = exercise(Language.EN)
    @Test fun arabicPrivacyDialogConsentAndClear() = exercise(Language.AR)
}

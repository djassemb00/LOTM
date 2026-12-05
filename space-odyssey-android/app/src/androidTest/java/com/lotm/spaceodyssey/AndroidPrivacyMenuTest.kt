package com.lotm.spaceodyssey

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.Root
import org.hamcrest.Description
import org.hamcrest.TypeSafeMatcher
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.SaveIntegrity
import com.lotm.spaceodyssey.game.SaveManager
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real pause-menu wiring, Activity engine and save callback; HUD menu entry is invoked directly. */
@RunWith(AndroidJUnit4::class)
class AndroidPrivacyMenuTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("space_odyssey_save_v2", Context.MODE_PRIVATE)
    @Before fun reset() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(prefs.edit().clear().commit())
    }
    @After fun cleanup() {
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(prefs.edit().clear().commit())
    }
    private fun focusedDialog() = object : TypeSafeMatcher<Root>() {
        override fun describeTo(description: Description) { description.appendText("focused dialog window") }
        override fun matchesSafely(root: Root): Boolean =
            root.decorView.hasWindowFocus() && root.windowLayoutParams.isPresent &&
                root.windowLayoutParams.get().type == android.view.WindowManager.LayoutParams.TYPE_APPLICATION
    }
    private fun persistedConsentFlag(): Boolean {
        val raw = requireNotNull(prefs.getString("game_state_json", null))
        val verified = SaveIntegrity.verify(raw)
        assertTrue("Activity callback must write a valid envelope", verified is SaveIntegrity.VerifyResult.Ok)
        return JSONObject((verified as SaveIntegrity.VerifyResult.Ok).payload).getBoolean("perfCrashReporting")
    }
    private var stage = "seed"
    private var recreationSnapshot = "not recreated"
    private fun snapshot(label: String): String {
        val traces = Thread.getAllStackTraces().entries.filter { (thread, _) ->
            thread == android.os.Looper.getMainLooper().thread || thread.name.contains("GLThread")
        }.joinToString("\n") { (thread, stack) ->
            "${thread.name} ${thread.state}\n" + stack.take(15).joinToString("\n")
        }
        val windows = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("dumpsys window").use { fd ->
                java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
            }
        context.getExternalFilesDir(null)?.let { folder ->
            java.io.File(folder, "privacy-$label.txt").writeText("$traces\n$windows")
        }
        val focus = windows.lineSequence().filter {
            it.contains("mCurrentFocus") || it.contains("mFocusedApp") ||
                it.contains("mTopFocusedDisplayId") || it.contains("mDreamingLockscreen")
        }.joinToString("\n")
        return "$label\n$focus\n$traces"
    }
    private fun exercise(language: Language) = exerciseJourney(language)
    private fun reportFailure(failure: Throwable, language: Language): Nothing {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val dump = automation.executeShellCommand("dumpsys window windows").use { fd ->
                java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
            }
            val events = automation.executeShellCommand("logcat -d -b events -t 120").use { fd ->
                java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
            }
            val focus = dump.lineSequence().filter { it.contains("mCurrentFocus") || it.contains("mFocusedApp") }.joinToString("\n")
            val selected = dump.lineSequence().filter { line ->
                listOf("mCurrentFocus", "mFocusedApp", "mTopFocusedDisplayId", "Window #",
                    "mHasSurface", "isOnScreen", "mViewVisibility", "mObscuringWindow",
                    "mOwnerUid", "mAttrs=", "mPolicyVisibility").any { line.contains(it) }
            }.joinToString("\n").takeLast(6000)
            throw AssertionError("Privacy journey failed at $stage ($language)\n${generateSequence(failure) { it.cause }.take(8).joinToString("\nCAUSE: ") { it.toString() }.take(3500)}\n$recreationSnapshot\n$focus\n${events.lineSequence().filter { it.contains("spaceodyssey") || it.contains("focus") || it.contains("resumed") }.joinToString("\n").takeLast(4500)}\n${selected.takeLast(1000)}", failure)
    }
    private fun exerciseJourney(language: Language) {
        val seed = GameEngine(soundEngine = null).apply { this.language = language }
        seed.player.credits = 7531
        assertTrue(SaveManager.saveToPrefs(context, seed, LoadedSettings(language = language)))
        val privacy = if (language == Language.EN) "Privacy & local diagnostics" else "الخصوصية والتشخيصات المحلية"
        val enable = if (language == Language.EN) "Enable locally" else "تفعيل محلي"
        val disable = if (language == Language.EN) "Disable & clear records" else "تعطيل وحذف السجلات"
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
            stage = "initial-menu"
            scenario.onActivity { it.onMenuClicked() }
            onView(withText(privacy)).inRoot(focusedDialog()).perform(scrollTo(), click())
            stage = "enable"
            val successes = SaveManager.saveSuccesses
            onView(withText(enable)).inRoot(focusedDialog()).perform(click())
            assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
            assertTrue(SaveManager.saveSuccesses > successes)
            assertTrue(persistedConsentFlag())

            val crash = context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
            assertTrue(crash.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
                .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, System.currentTimeMillis()).commit())
            onView(withText(privacy)).inRoot(focusedDialog()).perform(scrollTo(), click())
            stage = "disable"
            onView(withText(disable)).inRoot(focusedDialog()).perform(click())
            assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
            assertFalse(persistedConsentFlag())
            assertTrue(crash.all.isEmpty())
            stage = "dismiss-before-recreate"
            pressBack() // Dismiss pause menu before Activity recreation.
            stage = "recreate"
            scenario.recreate()
            assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
            recreationSnapshot = snapshot("after-recreate-$language")
            stage = "open-menu-after-recreate"
            scenario.onActivity { it.onMenuClicked() }
            // Saving again through the real dialog after recreation must remain disabled.
            onView(withText(privacy)).inRoot(focusedDialog()).perform(scrollTo(), click())
            onView(withText(disable)).inRoot(focusedDialog()).perform(click())
            assertFalse(persistedConsentFlag())
            pressBack()
            } catch (failure: Throwable) {
                // Capture BEFORE ActivityScenario.use closes the Activity and steals focus.
                reportFailure(failure, language)
            }
        }
        val restored = GameEngine(soundEngine = null)
        assertNotNull(SaveManager.loadFromPrefs(context, restored))
        assertEquals(7531, restored.player.credits)
    }
    @Test fun englishPauseMenuPersistsPrivacyActions() = exercise(Language.EN)
    @Test fun arabicPauseMenuPersistsPrivacyActions() = exercise(Language.AR)
}

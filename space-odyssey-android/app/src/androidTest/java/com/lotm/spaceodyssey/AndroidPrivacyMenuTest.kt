package com.lotm.spaceodyssey

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import android.os.SystemClock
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
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        previousIdleTimeout = Configurator.getInstance().waitForIdleTimeout
        // A running game is not globally idle; use explicit bounded UI/state predicates.
        Configurator.getInstance().setWaitForIdleTimeout(0)
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(prefs.edit().clear().commit())
    }
    @After fun cleanup() {
        Configurator.getInstance().setWaitForIdleTimeout(previousIdleTimeout)
        SpaceOdysseyApp.setDiagnosticsEnabled(context, false)
        assertTrue(prefs.edit().clear().commit())
    }
    private val device get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var previousIdleTimeout = 0L
    private val inputTrace = java.util.concurrent.ConcurrentLinkedQueue<String>()
    private fun traceTarget(label: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            fun inspect(view: android.view.View) {
                if (view is android.widget.Button && view.text.toString() == label) {
                    val rect = android.graphics.Rect()
                    view.getGlobalVisibleRect(rect)
                    val location = IntArray(2)
                    view.getLocationOnScreen(location)
                    inputTrace.add("VIEW $label rect=$rect screen=${location.toList()} size=${view.width}x${view.height} root=${view.rootView.width}x${view.rootView.height} focus=${view.hasWindowFocus()}")
                    view.setOnTouchListener { _, event ->
                        inputTrace.add("TOUCH $label action=${event.actionMasked} raw=${event.rawX},${event.rawY} local=${event.x},${event.y}")
                        false // Observe only. Preserve normal dispatch and the production click listener.
                    }
                }
                if (view is android.view.ViewGroup) for (i in 0 until view.childCount) inspect(view.getChildAt(i))
            }
            android.view.inspector.WindowInspector.getGlobalWindowViews().forEach { inspect(it) }
        }
    }
    private fun awaitResult(label: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000L
        while (!condition()) {
            if (SystemClock.uptimeMillis() >= deadline) fail("Timed out waiting for $label")
            SystemClock.sleep(50)
        }
    }
    private fun tap(label: String, scroll: Boolean = false) {
        if (scroll) {
            assertTrue("Pause scroll container not ready", device.wait(
                Until.hasObject(By.scrollable(true).pkg(context.packageName)), 10_000))
            val list = UiScrollable(UiSelector().scrollable(true).packageName(context.packageName))
            assertTrue("Cannot reveal $label", list.scrollIntoView(UiSelector().text(label)))
        }
        if (android.os.Build.VERSION.SDK_INT == 29) {
            awaitResult("focused visible InputDispatcher app window") {
                val state = InstrumentationRegistry.getInstrumentation().uiAutomation
                    .executeShellCommand("dumpsys input").use { fd ->
                        java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
                    }
                state.lineSequence().any { it.contains(context.packageName) &&
                    it.contains("hasFocus=true") && it.contains("visible=true") }
            }
        }
        val target = requireNotNull(device.wait(Until.findObject(By.pkg(context.packageName).text(java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(label), java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.UNICODE_CASE))), 10_000)) {
            "No visible app target: $label"
        }
        assertEquals(context.packageName, target.applicationPackage)
        awaitResult("native input-focused target window") {
            var focused = false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                fun containsTarget(view: android.view.View): Boolean {
                    if (view is android.widget.Button && view.text.toString().equals(label, ignoreCase = true) &&
                        view.isShown && view.isEnabled && view.isClickable) return true
                    return view is android.view.ViewGroup && (0 until view.childCount).any { containsTarget(view.getChildAt(it)) }
                }
                focused = android.view.inspector.WindowInspector.getGlobalWindowViews()
                    .any { it.hasWindowFocus() && containsTarget(it) }
            }
            focused
        }
        val bounds = target.visibleBounds
        assertTrue("Target must be enabled/clickable", target.isEnabled && target.isClickable)
        assertTrue("Target must be on screen", !bounds.isEmpty && bounds.left >= 0 && bounds.top >= 0 &&
            bounds.right <= device.displayWidth && bounds.bottom <= device.displayHeight)
        traceTarget(label)
        inputTrace.add("NODE $label bounds=$bounds display=${device.displayWidth}x${device.displayHeight} rotation=${device.displayRotation}")
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val inputState = automation.executeShellCommand("dumpsys input").use { fd ->
            java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
        }
        context.getExternalFilesDir(null)?.let { folder ->
            java.io.File(folder, "privacy-input-before-${SystemClock.uptimeMillis()}.txt").writeText(inputState)
        }
        inputTrace.add(inputState.lineSequence().filter {
            it.contains("spaceodyssey") || it.contains("Viewport") || it.contains("FocusedWindow")
        }.joinToString("\n").takeLast(1800))
        val downTime = SystemClock.uptimeMillis()
        fun inject(action: Int): Boolean {
            val event = android.view.MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                bounds.centerX().toFloat(), bounds.centerY().toFloat(), 0)
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            return try { automation.injectInputEvent(event, false) } finally { event.recycle() }
        }
        val down = inject(android.view.MotionEvent.ACTION_DOWN)
        SystemClock.sleep(60) // Actual gesture duration, not a UI readiness delay.
        val injected = inject(android.view.MotionEvent.ACTION_UP) && down
        inputTrace.add("INJECT $label result=$injected")
        assertTrue("OS rejected tap: $label", injected)
    }
    private fun awaitDialogDismissed(label: String) {
        val text = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(label),
            java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.UNICODE_CASE)
        assertTrue("Privacy dialog did not finish dismissing", device.wait(Until.gone(By.text(text)), 10_000))
    }
    private val backTrace = java.util.concurrent.ConcurrentLinkedQueue<String>()
    private fun nativeWindows(label: String): List<android.view.View> {
        var roots = emptyList<android.view.View>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            roots = android.view.inspector.WindowInspector.getGlobalWindowViews().toList()
            roots.forEach { root ->
                fun scrolls(view: android.view.View): Int = (if (view is android.widget.ScrollView) 1 else 0) +
                    (if (view is android.view.ViewGroup) (0 until view.childCount).sumOf { scrolls(view.getChildAt(it)) } else 0)
                backTrace.add("BACK: $label time=${SystemClock.uptimeMillis()} root=${System.identityHashCode(root)} attached=${root.isAttachedToWindow} focus=${root.hasWindowFocus()} shown=${root.isShown} scrolls=${scrolls(root)} size=${root.width}x${root.height}")
            }
        }
        return roots
    }
    private fun dismissMenu() {
        val roots = nativeWindows("before")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            roots.forEach { root ->
                root.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(view: android.view.View) {
                        backTrace.add("BACK: attach root=${System.identityHashCode(view)} time=${SystemClock.uptimeMillis()}")
                    }
                    override fun onViewDetachedFromWindow(view: android.view.View) {
                        backTrace.add("BACK: detach root=${System.identityHashCode(view)} time=${SystemClock.uptimeMillis()}")
                        view.removeOnAttachStateChangeListener(this)
                    }
                })
            }
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val downTime = SystemClock.uptimeMillis()
        for (action in listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) {
            val event = android.view.KeyEvent(downTime, SystemClock.uptimeMillis(), action,
                android.view.KeyEvent.KEYCODE_BACK, 0, 0,
                android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                android.view.KeyEvent.FLAG_FROM_SYSTEM, android.view.InputDevice.SOURCE_KEYBOARD)
            val accepted = automation.injectInputEvent(event, false)
            backTrace.add("BACK: inject action=$action accepted=$accepted time=${SystemClock.uptimeMillis()}")
            assertTrue("OS rejected Back", accepted)
            if (action == android.view.KeyEvent.ACTION_DOWN) SystemClock.sleep(60)
        }
        val gone = device.wait(Until.gone(By.scrollable(true).pkg(context.packageName)), 10_000)
        nativeWindows("after accessibilityGone=$gone")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            roots.forEach { root ->
                backTrace.add("BACK: original root=${System.identityHashCode(root)} attached=${root.isAttachedToWindow} focus=${root.hasWindowFocus()}")
            }
        }
        assertTrue("Pause menu did not dismiss", gone)
    }
    private fun persistedConsentFlag(): Boolean {
        val raw = requireNotNull(prefs.getString("game_state_json", null))
        val verified = SaveIntegrity.verify(raw)
        assertTrue("Activity callback must write a valid envelope", verified is SaveIntegrity.VerifyResult.Ok)
        return JSONObject((verified as SaveIntegrity.VerifyResult.Ok).payload).getBoolean("perfCrashReporting")
    }
    private var stage = "seed"
    private var recreationSnapshot = "not recreated"
    private val orientationTrace = java.util.concurrent.ConcurrentLinkedQueue<String>()
    private fun recordOrientation(activity: MainActivity, label: String) {
        orientationTrace.add("ORIENTATION: $label config=${activity.resources.configuration.orientation} rotation=${device.displayRotation} requested=${activity.requestedOrientation} size=${device.displayWidth}x${device.displayHeight} focus=${activity.hasWindowFocus()}")
    }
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
            val inputLog = automation.executeShellCommand("logcat -d -t 1500").use { fd ->
                java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
            }.lineSequence().filter { line ->
                !line.contains("TestRunner") &&
                    listOf("InputDispatcher", "InputManager", "inject", "Injection", "SecurityException").any { line.contains(it) }
            }.joinToString("\n").takeLast(3000)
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
            throw AssertionError("Privacy journey failed at $stage ($language)\n${generateSequence(failure) { it.cause }.take(8).joinToString("\nCAUSE: ") { it.toString() }.take(3500)}\n${orientationTrace.joinToString("\n")}\n${backTrace.joinToString("\n")}\nDELIVERY: ${inputTrace.joinToString("\n").takeLast(2500)}\nINPUT: $inputLog\n$recreationSnapshot\n$focus\n${events.lineSequence().filter { it.contains("spaceodyssey") || it.contains("focus") || it.contains("resumed") }.joinToString("\n").takeLast(4500)}\n${selected.takeLast(1000)}", failure)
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
            scenario.onActivity {
                recordOrientation(it, stage)
                it.onMenuClicked()
            }
            tap(privacy, scroll = true)
            stage = "enable"
            val successes = SaveManager.saveSuccesses
            tap(enable)
            awaitResult("enabled consent and persisted engine flag") {
                SpaceOdysseyApp.diagnosticsEnabled(context) && persistedConsentFlag()
            }
            awaitDialogDismissed(enable)
            assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
            assertTrue(SaveManager.saveSuccesses > successes)
            assertTrue(persistedConsentFlag())

            val crash = context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
            assertTrue(crash.edit().putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException")
                .putLong(SpaceOdysseyApp.KEY_LAST_CRASH_AT, System.currentTimeMillis()).commit())
            tap(privacy, scroll = true)
            stage = "disable"
            tap(disable)
            awaitResult("disabled consent and persisted engine flag") {
                !SpaceOdysseyApp.diagnosticsEnabled(context) && !persistedConsentFlag()
            }
            awaitDialogDismissed(disable)
            assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
            assertFalse(persistedConsentFlag())
            assertTrue(crash.all.isEmpty())
            stage = "dismiss-before-recreate"
            dismissMenu() // Inject Back and observe dismissal without waiting for game idleness.
            stage = "recreate"
            scenario.recreate()
            assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
            recreationSnapshot = snapshot("after-recreate-$language")
            stage = "open-menu-after-recreate"
            scenario.onActivity {
                recordOrientation(it, stage)
                it.onMenuClicked()
            }
            // Saving again through the real dialog after recreation must remain disabled.
            tap(privacy, scroll = true)
            tap(disable)
            awaitResult("disabled consent and persisted engine flag") {
                !SpaceOdysseyApp.diagnosticsEnabled(context) && !persistedConsentFlag()
            }
            awaitDialogDismissed(disable)
            assertFalse(persistedConsentFlag())
            dismissMenu()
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

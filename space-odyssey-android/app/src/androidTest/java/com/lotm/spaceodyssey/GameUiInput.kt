package com.lotm.spaceodyssey

import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import java.util.regex.Pattern

/** Real coordinate input with bounded observable readiness; no global game-idle assumption. */
internal class GameUiInput {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val app = instrumentation.targetContext.packageName

    fun await(label: String, predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (!predicate()) {
            if (SystemClock.uptimeMillis() >= deadline) fail("Timed out: $label")
            SystemClock.sleep(50)
        }
    }
    fun tap(label: String, scroll: Boolean = false) {
        if (scroll) {
            assertTrue("Pause scroll container not ready", device.wait(Until.hasObject(By.scrollable(true).pkg(app)), 10_000))
            assertTrue("Cannot reveal $label", UiScrollable(UiSelector().scrollable(true)
                .packageName(app)).scrollIntoView(UiSelector().text(label)))
        }
        if (Build.VERSION.SDK_INT == 29) await("visible input window") {
            val state = instrumentation.uiAutomation.executeShellCommand("dumpsys input").use { fd ->
                java.io.FileInputStream(fd.fileDescriptor).bufferedReader().use { it.readText() }
            }
            state.lineSequence().any { it.contains(app) && it.contains("hasFocus=true") && it.contains("visible=true") }
        }
        val pattern = Pattern.compile(Pattern.quote(label), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)
        val target = requireNotNull(device.wait(Until.findObject(By.pkg(app).text(pattern)), 10_000)) { "Missing $label" }
        assertEquals(app, target.applicationPackage)
        await("native input-focused target window") {
            var focused = false
            instrumentation.runOnMainSync {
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
        assertTrue(target.isClickable && target.isEnabled)
        assertTrue(!bounds.isEmpty && bounds.left >= 0 && bounds.top >= 0 &&
            bounds.right <= device.displayWidth && bounds.bottom <= device.displayHeight)
        val downTime = SystemClock.uptimeMillis()
        fun inject(action: Int) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                bounds.centerX().toFloat(), bounds.centerY().toFloat(), 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            try { assertTrue("OS rejected $label", instrumentation.uiAutomation.injectInputEvent(event, false)) }
            finally { event.recycle() }
        }
        inject(MotionEvent.ACTION_DOWN)
        SystemClock.sleep(60)
        inject(MotionEvent.ACTION_UP)
    }
    fun gone(label: String) {
        val pattern = Pattern.compile(Pattern.quote(label), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)
        assertTrue("Still visible: $label", device.wait(Until.gone(By.text(pattern)), 10_000))
    }
}

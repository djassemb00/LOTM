package com.lotm.spaceodyssey

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.StrictMode
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.GameEventBus
import com.lotm.spaceodyssey.game.HudSnapshot
import java.io.PrintWriter
import java.io.StringWriter

/**
 * (#86, #87) The application entry point the project never had.
 *
 * Two gaps this closes:
 *  - there was no `UncaughtExceptionHandler`, so a crash produced a system dialog
 *    and nothing else — no breadcrumb, no last-known-state, no way for a player to
 *    report anything useful;
 *  - `StrictMode` was a settings toggle that did nothing (see #985), while the
 *    project has 201 `String.format` calls, a 704-key save writer and all asset
 *    loading on the main thread.
 */
class SpaceOdysseyApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // (#87) StrictMode diagnostics are only enabled on debuggable builds; a
        // release build logs them rather than crashing the player's session.
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectActivityLeaks()
                    .penaltyLog()
                    .build()
            )
        }

        installCrashHandler()
        EngineLog.verbose = BuildConfig.DEBUG
        EngineLog.info("App", "started on API ${Build.VERSION.SDK_INT}")
    }

    /**
     * (#86) Records the last state before handing control to the platform handler.
     *
     * The previous handler (none) meant the crash was invisible to the game. Now the
     * failure is written to the game's own crash log via the same path §13 uses, so
     * `logCrash` entries and real crashes finally share one format.
     */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                recordFatal(thread, error)
            } catch (secondary: Throwable) {
                EngineLog.error("App", "crash handler itself failed", secondary)
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
    }

    private fun recordFatal(thread: Thread, error: Throwable) {
        val stack = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        EngineLog.error("App", "FATAL on thread '${thread.name}': ${error.javaClass.simpleName}", error)
        getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CRASH, stack.take(8_000))
            .putLong(KEY_LAST_CRASH_AT, System.currentTimeMillis())
            .putString(KEY_LAST_CRASH_THREAD, thread.name)
            .commit()
        EngineLog.recent().takeLast(40).forEach { EngineLog.debug("App", "breadcrumb $it") }
    }

    companion object {
        const val CRASH_PREFS = "lotm_crash"
        const val KEY_LAST_CRASH = "last_stack"
        const val KEY_LAST_CRASH_AT = "last_at"
        const val KEY_LAST_CRASH_THREAD = "last_thread"

        /** (#86) Read back by the diagnostics dialog so a crash is survivable evidence. */
        fun lastCrashSummary(ctx: Context): String? {
            val prefs = ctx.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            val stack = prefs.getString(KEY_LAST_CRASH, null) ?: return null
            val firstLine = stack.lineSequence().firstOrNull { it.contains("Exception") || it.contains("Error") }
                ?: stack.lineSequence().firstOrNull()
            return firstLine
        }
    }
}

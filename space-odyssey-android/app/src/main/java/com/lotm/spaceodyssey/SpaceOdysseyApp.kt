package com.lotm.spaceodyssey

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.StrictMode
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.CrashPrivacy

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

        EngineLog.diagnosticsEnabled = diagnosticsEnabled(this)
        purgeExpiredCrash(this)
        installCrashHandler()
        EngineLog.verbose = BuildConfig.DEBUG
        EngineLog.info("App", "started on API ${Build.VERSION.SDK_INT}")
    }

    /** Local minimal crash category; always delegate to Android's previous handler. */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                recordFatal(error)
            } catch (secondary: Throwable) {
                EngineLog.error("App", "local crash record failed")
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
    }

    private fun recordFatal(error: Throwable) {
        if (!diagnosticsEnabled(this)) return
        // This private preference is separate from engine.crashLogs. Do not serialize
        // Throwable messages/stacks or arbitrary thread names into app-owned storage.
        getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putString(KEY_LAST_CRASH, CrashPrivacy.category(error))
            .putLong(KEY_LAST_CRASH_AT, System.currentTimeMillis())
            .commit()
    }

    companion object {
        private const val PRIVACY_PREFS = "lotm_privacy"
        private const val CONSENT_KEY = "local_diagnostics_v1"

        // A failed preference commit may still update Android's in-process cache.
        // Never interpret that cache update as permission to collect in this session.
        @Volatile private var diagnosticsBlockedForSession = false

        fun diagnosticsEnabled(ctx: Context): Boolean = !diagnosticsBlockedForSession &&
            ctx.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE).getBoolean(CONSENT_KEY, false)

        fun setDiagnosticsEnabled(ctx: Context, enabled: Boolean): Boolean {
            diagnosticsBlockedForSession = true
            EngineLog.diagnosticsEnabled = false
            val persisted = try {
                ctx.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(CONSENT_KEY, enabled).commit()
            } catch (_: Exception) { false }
            // Opt-out must still attempt deletion when the consent write fails.
            val cleared = if (!enabled) clearFatalRecord(ctx) else true
            if (enabled && persisted) {
                diagnosticsBlockedForSession = false
                EngineLog.diagnosticsEnabled = true
            }
            return persisted && cleared
        }

        fun clearFatalRecord(ctx: Context): Boolean = try {
            ctx.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        } catch (_: Exception) { false }

        const val CRASH_PREFS = "lotm_crash"
        const val KEY_LAST_CRASH = "last_stack"
        const val KEY_LAST_CRASH_AT = "last_at"
        const val KEY_LAST_CRASH_THREAD = "last_thread"

        /** Delete legacy raw stacks too; a valid record is one bounded category only. */
        fun purgeExpiredCrash(ctx: Context, now: Long = System.currentTimeMillis()) {
            if (!diagnosticsEnabled(ctx)) {
                clearFatalRecord(ctx)
                return
            }
            val prefs = ctx.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_LAST_CRASH)) return
            val valid = try {
                CrashPrivacy.validStoredCategory(prefs.getString(KEY_LAST_CRASH, null)) &&
                    !CrashPrivacy.expired(prefs.getLong(KEY_LAST_CRASH_AT, 0L), now) &&
                    !prefs.contains(KEY_LAST_CRASH_THREAD)
            } catch (_: ClassCastException) { false }
            if (!valid) prefs.edit().clear().apply()
        }

        fun lastCrashSummary(ctx: Context): String? {
            purgeExpiredCrash(ctx)
            return ctx.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
        }
    }
}

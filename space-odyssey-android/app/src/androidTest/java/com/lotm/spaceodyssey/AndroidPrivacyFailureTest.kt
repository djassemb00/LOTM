package com.lotm.spaceodyssey

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lotm.spaceodyssey.game.EngineLog
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Controlled commit outcomes, not a filesystem ENOSPC or crash-handler test. */
@RunWith(AndroidJUnit4::class)
class AndroidPrivacyFailureTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Before fun reset() {
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, false))
    }
    @After fun cleanup() {
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, false))
    }
    private class FaultContext(base: Context, val store: String, val afterCommit: Boolean = false,
        val throwing: Boolean = false) : ContextWrapper(base) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val real = super.getSharedPreferences(name, mode)
            if (name != store) return real
            return object : SharedPreferences by real {
                override fun edit(): SharedPreferences.Editor {
                    val editor = real.edit()
                    return object : SharedPreferences.Editor by editor {
                        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                            editor.putBoolean(key, value)
                            return this
                        }
                        override fun clear(): SharedPreferences.Editor {
                            editor.clear()
                            return this
                        }
                        override fun commit(): Boolean {
                            if (afterCommit) check(editor.commit())
                            if (throwing) throw IllegalStateException("injected commit failure")
                            return false
                        }
                    }
                }
            }
        }
    }
    private fun assertOff() {
        assertFalse(SpaceOdysseyApp.diagnosticsEnabled(context))
        assertFalse(EngineLog.diagnosticsEnabled)
    }
    private fun seedFatal() {
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, true))
        assertTrue(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE).edit()
            .putString(SpaceOdysseyApp.KEY_LAST_CRASH, "IllegalStateException").commit())
    }
    @Test fun failedEnableDoesNotOpenRuntimeGate() {
        assertFalse(SpaceOdysseyApp.setDiagnosticsEnabled(FaultContext(context, "lotm_privacy"), true))
        assertOff()
        assertTrue(SpaceOdysseyApp.setDiagnosticsEnabled(context, true))
        assertTrue(SpaceOdysseyApp.diagnosticsEnabled(context))
    }
    @Test fun reportedFailureAfterDelegateCommitStillBlocksSession() {
        // Simulates changed preference state despite reported failure. The delegate really
        // writes here: this is NOT Android cache-only or failed-disk behavior.
        assertFalse(SpaceOdysseyApp.setDiagnosticsEnabled(FaultContext(context, "lotm_privacy", afterCommit = true), true))
        assertTrue(context.getSharedPreferences("lotm_privacy", Context.MODE_PRIVATE).getBoolean("local_diagnostics_v1", false))
        assertOff()
    }
    @Test fun failedOptOutStillAttemptsFatalDeletion() {
        seedFatal()
        assertFalse(SpaceOdysseyApp.setDiagnosticsEnabled(FaultContext(context, "lotm_privacy"), false))
        assertOff()
        assertTrue(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE).all.isEmpty())
    }
    @Test fun failedDeletionIsReportedAndRuntimeRemainsOff() {
        seedFatal()
        assertFalse(SpaceOdysseyApp.setDiagnosticsEnabled(FaultContext(context, SpaceOdysseyApp.CRASH_PREFS), false))
        assertOff()
        assertTrue(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE)
            .contains(SpaceOdysseyApp.KEY_LAST_CRASH))
    }
    @Test fun thrownConsentWriteStillBlocksAndDeletesFatal() {
        seedFatal()
        assertFalse(SpaceOdysseyApp.setDiagnosticsEnabled(FaultContext(context, "lotm_privacy", throwing = true), false))
        assertOff()
        assertTrue(context.getSharedPreferences(SpaceOdysseyApp.CRASH_PREFS, Context.MODE_PRIVATE).all.isEmpty())
    }
}

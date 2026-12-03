package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.Test

class SecurityBoundaryTest {
    @Test fun disabledBuildPolicyCannotBeBypassedByStaleConsoleFlag() {
        val e = GameEngine(soundEngine = null, debugToolsRequested = false)
        e.language = Language.EN
        e.player.debugConsole.enabled = true
        val commands = e.player.debugConsole.commandsRun
        assertTrue(e.debugSpawn("give credits").contains("unavailable"))
        assertFalse(e.player.debugConsole.enabled)
        assertTrue(e.toggleDebugConsole(true).contains("unavailable"))
        assertFalse(e.player.debugConsole.enabled)
        assertEquals(commands, e.player.debugConsole.commandsRun)
        assertTrue(e.player.debugConsole.history.isEmpty())
    }

    @Test fun saveCannotEnableDeveloperConsole() {
        val e = GameEngine(soundEngine = null)
        SaveManager.deserializeState("""{"cr":100,"lvl":1,"day":1,"perfDebugConsole":true}""", e)
        assertFalse(e.player.debugConsole.enabled)
    }

    @Test fun unavailableExportDoesNotClaimDeliveryOrDiscloseRawDetails() {
        val e = GameEngine(soundEngine = null)
        e.language = Language.EN
        e.player.crashReporting.enabled = true
        e.logCrash("private@example.invalid", "private@example.invalid /private/path")
        val count = e.player.crashReporting.logsExported
        repeat(2) {
            val result = e.exportCrashLogs()
            assertTrue(result.contains("unavailable"))
            assertFalse(result.contains("private@example.invalid"))
            assertFalse(result.contains("/private/path"))
        }
        assertEquals(count, e.player.crashReporting.logsExported)
        assertTrue(e.player.crashLogs.none { it.exported || it.shared })
        assertTrue(e.player.crashLogs.single().stackSnippet.isEmpty())
    }

    @Test fun diagnosticsAreOptInAndImportedSavesCannotGrantConsent() {
        val e = GameEngine(soundEngine = null)
        e.language = Language.EN
        assertFalse(e.player.crashReporting.enabled)
        assertTrue(e.logCrash("test", "test").contains("disabled"))
        assertTrue(e.player.crashLogs.isEmpty())
        SaveManager.deserializeState("""{"cr":100,"lvl":1,"day":1,"perfCrashReporting":true}""", e)
        assertFalse(e.player.crashReporting.enabled)
    }

    @Test fun clearingDiagnosticsRemovesEntriesAndCountersButNotProgress() {
        val e = GameEngine(soundEngine = null)
        e.player.crashReporting.enabled = true
        val credits = e.player.credits
        e.logCrash("test", "test")
        assertEquals(1, e.player.crashLogs.size)
        repeat(2) { e.clearLocalDiagnosticEntries() }
        assertTrue(e.player.crashLogs.isEmpty())
        assertEquals(0, e.player.crashReporting.crashCount)
        assertEquals(0, e.player.crashReporting.totalReportsSizeKb)
        assertEquals(credits, e.player.credits)
    }

    @Test fun unkeyedSaveEnvelopeDoesNotAuthenticateAnEditorsPayload() {
        val forged = """{"cr":999999,"lvl":1,"day":1}"""
        val envelope = com.lotm.spaceodyssey.game.SaveIntegrity.sign(forged, ironman = true)
        val result = com.lotm.spaceodyssey.game.SaveIntegrity.verify(envelope)
        assertTrue(result is com.lotm.spaceodyssey.game.SaveIntegrity.VerifyResult.Ok)
        // A malicious editor can call the same public checksum algorithm. This acceptance
        // must never be described as authenticated player progress or anti-cheat proof.
        assertEquals(forged, (result as com.lotm.spaceodyssey.game.SaveIntegrity.VerifyResult.Ok).payload)
    }

    @Test fun importedDiagnosticsCannotResurrectPrivateReasonsOrCounters() {
        val e = GameEngine(soundEngine = null)
        e.player.crashReporting.enabled = true
        e.logCrash("old", "old")
        val json = """{"cr":100,"lvl":1,"day":1,"perfCrashReporting":true,
            "perfCrashLogs":[{"id":1,"reasonEn":"private@example.invalid","stack":"private/path","exported":true}]}"""
        SaveManager.deserializeState(json, e)
        assertTrue(e.player.crashLogs.isEmpty())
        assertEquals(0, e.player.crashReporting.crashCount)
        assertEquals(0, e.player.crashReporting.logsExported)
        assertFalse(e.player.crashReporting.enabled)
    }

    @Test fun engineDiagnosticsAreBoundedAndNeverInventBundleSize() {
        val e = GameEngine(soundEngine = null)
        e.language = com.lotm.spaceodyssey.game.Language.EN
        e.player.crashReporting.enabled = true
        repeat(25) {
            assertTrue(e.logCrash("ع".repeat(500), "x".repeat(500)).contains("export unavailable"))
        }
        assertEquals(20, e.player.crashLogs.size)
        assertTrue(e.player.crashLogs.all { it.reasonAr.length == 256 && it.reasonEn.length == 256 })
        assertEquals(0, e.player.crashReporting.totalReportsSizeKb)
        assertEquals(0, e.player.crashReporting.logsExported)
    }
}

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
}

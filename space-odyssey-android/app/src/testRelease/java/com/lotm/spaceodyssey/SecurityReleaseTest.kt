package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

/** Compiled only for the release unit-test variant; requires the real generated BuildConfig. */
class SecurityReleaseTest {
    @Test fun releaseBuildRejectsExplicitDeveloperToolRequestAndStaleEnabledFlag() {
        assertFalse(BuildConfig.DEBUG)
        val e = GameEngine(soundEngine = null, debugToolsRequested = true)
        e.language = Language.EN
        assertTrue(e.toggleDebugConsole(true).contains("unavailable"))
        assertFalse(e.player.debugConsole.enabled)
        e.player.debugConsole.enabled = true
        assertTrue(e.debugSpawn("give credits").contains("unavailable"))
        assertFalse(e.player.debugConsole.enabled)
        assertEquals(0, e.player.debugConsole.commandsRun)
        assertTrue(e.player.debugConsole.history.isEmpty())
    }
}

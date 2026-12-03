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

    @Test fun releaseEngineLogDoesNotRetainRawMessagesOrIgnoreOptOut() {
        val log = com.lotm.spaceodyssey.game.EngineLog
        log.diagnosticsEnabled = false
        log.error("private@example.invalid", "secret path", IllegalStateException("secret"))
        assertTrue(log.recent().isEmpty())
        try {
            log.diagnosticsEnabled = true
            log.error("private@example.invalid", "secret path", IllegalStateException("secret"))
            assertEquals(1, log.recent().size)
            assertFalse(log.recent().single().contains("secret"))
            assertFalse(log.recent().single().contains("private"))
        } finally { log.diagnosticsEnabled = false }
        assertTrue(log.recent().isEmpty())
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class NetworkHonestyTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    @Test fun simulatedWingDoesNotClaimConnectivity() {
        val e = engine()
        assertTrue(e.startWingSession(2).contains("Local simulation"))
        assertFalse(e.player.networkOnline)
        assertTrue(e.wingReport().contains("Local simulation"))
        e.joinPilot("TEST-1")
        assertFalse(e.player.networkOnline)
    }

    @Test fun callsignValidationRejectsBlankControlLongAndDuplicateNames() {
        val e = engine()
        e.startWingSession(1)
        for (name in listOf("", " ", "bad\nname", "x".repeat(25))) {
            assertTrue(e.joinPilot(name).contains("Invalid"))
            assertEquals(1, e.player.netPilots.size)
        }
        e.joinPilot(" TEST-1 ", -20)
        assertEquals("TEST-1", e.player.netPilots.last().callsign)
        assertEquals(0, e.player.netPilots.last().latencyMs)
        assertTrue(e.joinPilot("test-1").contains("duplicate"))
        assertEquals(2, e.player.netPilots.size)
    }

    @Test fun localReportCannotImposeModerationPenalty() {
        val e = engine()
        e.fileBehaviourReport("TEST", "GRIEFING", "test", "test")
        val report = e.player.behaviourReports.last()
        val score = e.player.conduct.scorePct
        e.reviewBehaviourReport(report.id)
        e.reviewBehaviourReport(report.id)
        assertFalse(report.reviewed)
        assertFalse(report.upheld)
        assertEquals(0, report.penaltyPoints)
        assertEquals(score, e.player.conduct.scorePct, 0f)
    }

    @Test fun publishingCannotInventAWebsiteOrQrCode() {
        val e = engine()
        e.player.webPortal.url = "https://example.invalid/stale"
        e.player.webPortal.publishedMap = true
        assertTrue(e.publishWebPortal().contains("unavailable"))
        assertFalse(e.player.webPortal.enabled)
        assertFalse(e.player.webPortal.publishedMap)
        assertFalse(e.player.webPortal.shareQrReady)
        assertEquals("", e.player.webPortal.url)
    }
}

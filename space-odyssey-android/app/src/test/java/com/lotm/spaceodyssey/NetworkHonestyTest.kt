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

    @Test fun unavailableServicesCannotManufactureAuthenticationOrCrossPlay() {
        val e = engine()
        assertTrue(e.connectPlayGames("LocalPilot").contains("unavailable"))
        assertFalse(e.player.playGames.signedIn)
        assertEquals(0f, e.player.playGames.achievementSyncPct, 0f)
        assertEquals(0, e.player.playGames.accountsLinked)
        assertEquals(0L, e.player.playGames.lastSyncEpochSec)
        assertTrue(e.enableCrossPlatformPlay(true).contains("unavailable"))
        assertFalse(e.player.crossPlayEnabled)
        assertFalse(e.player.networkOnline)
    }

    @Test fun legacySaveCannotRestoreRemoteCapabilities() {
        val e = engine()
        // Also reset stale flags on an existing engine, not just a fresh object.
        e.player.webPortal.publishedStats = true
        e.player.webPortal.shareQrReady = true
        val json = """{"cr":100,"lvl":1,"day":1,"netOnline":true,
            "netCrossPlay":true,"netPlayGamesSigned":true,"netPlayGamesSync":100,
            "netPortalEnabled":true,"netPortalUrl":"https://example.invalid/stale"}"""
        com.lotm.spaceodyssey.game.SaveManager.deserializeState(json, e)
        assertFalse(e.player.networkOnline)
        assertFalse(e.player.crossPlayEnabled)
        assertFalse(e.player.playGames.signedIn)
        assertEquals(0f, e.player.playGames.achievementSyncPct, 0f)
        assertFalse(e.player.webPortal.enabled)
        assertFalse(e.player.webPortal.publishedStats)
        assertFalse(e.player.webPortal.shareQrReady)
        assertEquals("", e.player.webPortal.url)
    }

    @Test fun localBackupDoesNotAcknowledgeACloudOrPlayGamesSync() {
        val e = engine()
        assertTrue(e.pushCloudSave().contains("not uploaded"))
        assertFalse(e.createHudSnapshot().networkHud.cloudSaveSynced)
        assertEquals(0L, e.player.playGames.lastSyncEpochSec)
        val slot = e.player.cloudSaves.first { !it.remoteOnly }
        assertTrue(e.pullCloudSave(slot.id).contains("no download"))
    }

    @Test fun unavailableAssetDownloadDoesNotInstallOrChangeProgress() {
        val e = engine()
        e.ensureAssetPacks()
        val pack = e.player.assetPacks.first { it.id == "pack_galaxy" }
        val progress = pack.downloadPct
        assertTrue(e.downloadAssetPack(pack.id).contains("unavailable"))
        assertEquals(progress, pack.downloadPct, 0f)
        assertFalse(pack.installed)
    }
}

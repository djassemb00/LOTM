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
            "netLanHost":true,"netCrossPlay":true,"netPlayGamesSigned":true,"netPlayGamesSync":100,
            "netPortalEnabled":true,"netPortalUrl":"https://example.invalid/stale"}"""
        com.lotm.spaceodyssey.game.SaveManager.deserializeState(json, e)
        assertFalse(e.player.networkOnline)
        assertFalse(e.player.crossPlayEnabled)
        assertFalse(e.player.playGames.signedIn)
        assertEquals(0f, e.player.playGames.achievementSyncPct, 0f)
        assertFalse(e.player.lanHost)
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

    @Test fun lanRequestsDoNotCreateHostGuestSessionOrCode() {
        val e = engine()
        e.startWingSession(2)
        val count = e.player.netPilots.size
        val code = e.player.sessionCode
        assertTrue(e.hostLanSession().contains("unavailable"))
        assertFalse(e.player.lanHost)
        for (input in listOf("", "LAN-778", "untrusted\ncode")) {
            assertTrue(e.joinLanSession(input).contains("unavailable"))
        }
        assertEquals(0, e.player.lanSessions)
        assertEquals(count, e.player.netPilots.size)
        assertEquals(code, e.player.sessionCode)
        assertFalse(e.player.networkOnline)
    }

    @Test fun serverAuditCannotInventFairnessOrChangePlayerValues() {
        val e = engine()
        val credits = e.player.credits
        val flags = e.player.antiCheatFlags
        assertTrue(e.runAntiCheatAudit().contains("unavailable"))
        assertTrue(e.player.antiCheatAudits.isEmpty())
        assertEquals(credits, e.player.credits)
        assertEquals(flags, e.player.antiCheatFlags)
        assertFalse(e.createHudSnapshot().networkHud.antiCheatClean)
    }

    @Test fun unavailableClockCannotClaimSyncOrAdvanceRemoteTicks() {
        val e = engine()
        val clock = e.player.serverClock
        clock.synced = true // A stale in-memory claim must also be rejected.
        clock.serverTick = 123L
        clock.tick = 99L
        clock.driftMs = 42
        assertTrue(e.syncServerClock().contains("unavailable"))
        assertFalse(clock.synced)
        repeat(140) { e.update(0.05f) }
        assertEquals(123L, clock.serverTick)
        assertEquals(99L, clock.tick)
        assertEquals(0, clock.convergences)
        assertTrue(e.orbitalConvergenceReport().contains("Local orbital preview"))
        assertFalse(e.createHudSnapshot().networkHud.serverClockSynced)
    }

    @Test fun localHeartbeatDoesNotGenerateLatencyMeasurementsOrPings() {
        val e = engine()
        e.startWingSession(3)
        val latencies = e.player.netPilots.map { it.latencyMs }
        repeat(140) { e.update(0.05f) }
        assertEquals(0, e.player.netPings)
        assertEquals(latencies, e.player.netPilots.map { it.latencyMs })
        assertTrue(e.networkQualityLabel().contains("not measured"))
    }

    @Test fun fictionalEncounterAndAllDiscoveryBranchesAreLabeledLocal() {
        val e = engine()
        assertTrue(e.openPlayEncounter().contains("fictional pilot"))
        for (body in listOf("A", "B", "C", "A")) {
            assertTrue(e.claimFirstDiscovery(body, body).contains("Local sample register"))
        }
        assertFalse(e.player.networkOnline)
        e.language = Language.AR
        assertTrue(e.openPlayEncounter().contains("شخصية خيالية"))
        assertTrue(e.claimFirstDiscovery("A", "A").contains("محلي"))
    }

    @Test fun localLeaderboardDoesNotPublishOrCountPlayGamesSubmissions() {
        val e = engine()
        val count = e.player.playGames.leaderboardSubmits
        val result = e.submitLeaderboardScore("explore", 123L)
        assertTrue(result.contains("not published"))
        assertTrue(e.leaderboardReport("explore").contains("Local sample board"))
        assertTrue(e.leaderboardReport("missing").contains("local sample board"))
        assertEquals(count, e.player.playGames.leaderboardSubmits)
        assertTrue(e.player.leaderboard.any { it.isPlayer && it.score == 123L })
    }

    @Test fun contactsAndInvitesCannotInventPresenceOrAJoinedPeer() {
        val e = engine()
        e.addFriend("TEST")
        val friend = e.player.friends.last()
        assertFalse(friend.online)
        friend.online = true // Even a legacy flag must not appear as live presence.
        val peers = e.player.netPilots.size
        assertTrue(e.inviteFriendToSquad("TEST").contains("no message sent"))
        assertEquals(0, e.player.squadInvites)
        assertEquals(peers, e.player.netPilots.size)
        assertTrue(e.friendsReport().contains("Local contacts"))
        assertEquals(0, e.createHudSnapshot().networkHud.friendsOnline)
    }

    @Test fun repeatedLocalContributionsDoNotInventParticipantsOrAcceptNegativeUnits() {
        val e = engine()
        e.ensureCommunityGoals()
        val goal = e.player.communityGoals.first()
        val credits = e.player.credits
        val progress = goal.globalProgress
        for (units in listOf(0, -1, Int.MAX_VALUE)) {
            assertTrue(e.contributeToCommunityGoal(goal.id, units).contains("between"))
        }
        assertEquals(credits, e.player.credits)
        assertEquals(progress, goal.globalProgress)
        repeat(2) { assertTrue(e.contributeToCommunityGoal(goal.id, 1).contains("local", ignoreCase = true)) }
        assertEquals(1, goal.participantCount)
        assertEquals(2L, goal.playerContribution)
        assertEquals(progress + 2L, goal.globalProgress)
    }

    @Test fun behaviourReportDoesNotClaimDeliveryOrReview() {
        val e = engine()
        assertTrue(e.fileBehaviourReport("TEST", "GRIEFING", "test", "test")
            .contains("not sent to a moderation service"))
        assertFalse(e.player.behaviourReports.last().reviewed)
    }

    @Test fun beaconsAndTradesDiscloseLocalMessagesAndNoEscrow() {
        val e = engine()
        assertTrue(e.dropGhostBeacon("test", "test").contains("not transmitted"))
        assertTrue(e.scanGhostBeacons().contains("Local sample"))
        assertTrue(e.readGhostBeacon(e.player.ghostBeacons.first().id).contains("Local sample"))
        e.player.credits = 100_000
        val credits = e.player.credits
        assertTrue(e.proposeTrade("FICTIONAL", 100, 200).contains("no funds reserved"))
        val offer = e.player.tradeOffers.last()
        assertFalse(offer.escrowSecured)
        assertEquals(credits, e.player.credits)
        assertTrue(e.declineTrade(offer.id).contains("no funds were reserved"))
        assertEquals(credits, e.player.credits)
    }

    @Test fun bountyIsExplicitlyASelfFundedLocalRefundNotVerifiedCombat() {
        val e = engine()
        e.player.credits = 100_000
        assertTrue(e.postPlayerBounty("FICTIONAL", 10_000, "test", "test").contains("Local simulation"))
        val id = e.player.playerBounties.last().id
        assertTrue(e.claimPlayerBounty(id).contains("refunded your own"))
        assertEquals(100_000, e.player.credits)
        e.claimPlayerBounty(id)
        assertEquals(100_000, e.player.credits)
    }

    @Test fun fictionalRescueCannotRepeatFuelRewardsOrClaimMessageDelivery() {
        val e = engine()
        e.player.fuel = 0f
        assertTrue(e.sendRescueCall().contains("no call transmitted"))
        assertTrue(e.player.notifications.queue.last().bodyEn.contains("Fictional local"))
        val call = e.player.rescueCalls.last()
        assertTrue(e.respondToRescueCall(call.id).contains("Local scripted responder"))
        val fuel = e.player.fuel
        val count = e.player.rescuesAnswered
        assertTrue(e.respondToRescueCall(call.id).contains("already complete"))
        assertEquals(fuel, e.player.fuel, 0f)
        assertEquals(count, e.player.rescuesAnswered)
        assertEquals(1, call.responders)
    }

    @Test fun sampleRacePathIsNotARecordingAndInvalidDurationsDoNotAllocateFrames() {
        val e = engine()
        for (duration in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f, 3601f)) {
            assertTrue(e.recordRaceLap(duration).contains("finite"))
        }
        assertTrue(e.player.raceEvents.isEmpty())
        assertTrue(e.player.ghostReplayFrames.isEmpty())
        assertTrue(e.enterRaceEvent().contains("Local sample race"))
        assertTrue(e.recordRaceLap(10f).contains("not recorded motion"))
        assertEquals(21, e.player.ghostReplayFrames.size)
        assertTrue(e.playbackGhostReplay().contains("not recorded replay"))
    }

    @Test fun spectatorAndMentorResultsDoNotImplyRealParticipants() {
        val e = engine()
        assertTrue(e.engageSpectatorDrone("FICTIONAL", true).contains("no broadcast"))
        assertTrue(e.cycleSpectatorMode().contains("Local preview"))
        assertTrue(e.mentorNewPilot("FICTIONAL").contains("Local fictional"))
        assertTrue(e.createSafeTradeRoute().contains("Local scenario"))
        assertFalse(e.player.networkOnline)
    }

    @Test fun coordinateBookmarksDoNotClaimClipboardTransmissionOrUriSupport() {
        val e = engine()
        val shares = e.player.coordinatesShared
        val result = e.shareCoordinates("sample")
        assertTrue(result.contains("not copied or sent"))
        assertFalse(result.contains("lotm://"))
        val link = e.player.coordinateLinks.single()
        assertFalse(link.copied)
        assertEquals(shares, e.player.coordinatesShared)
        e.shareCoordinates("again")
        assertEquals(1, e.player.coordinateLinks.size)
        assertEquals(shares, e.player.coordinatesShared)
        val preview = e.openCoordinateLink("  " + link.code.lowercase() + "  ")
        assertTrue(preview.contains("no navigation or friend map update"))
        assertEquals(1, link.openedBy)
    }

    @Test fun externalOrUnknownCoordinateInputDoesNotCreateBookmarks() {
        val e = engine()
        for (code in listOf("", "lotm://nav/SO-1", "SO-UNKNOWN", "https://example.invalid")) {
            assertTrue(e.openCoordinateLink(code).contains("import unavailable"))
        }
        assertTrue(e.player.coordinateLinks.isEmpty())
        assertTrue(GameEngine(soundEngine = null).player.coordinateLinks.isEmpty())
    }

    @Test fun localCoordinateIdentifiersKeepAllSeedBits() {
        val encode = com.lotm.spaceodyssey.game.LocalCoordinateCode::forSeed
        val seeds = listOf(0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE,
            0x1234567800000001L, 0x1234567800000002L)
        val codes = seeds.map(encode)
        assertEquals(seeds.size, codes.distinct().size)
        assertTrue(codes.all { it.matches(Regex("SO-[0-9A-F]{16}")) })
        assertEquals("SO-FFFFFFFFFFFFFFFF", encode(-1L))
    }

    @Test fun hudDoesNotTrustPrototypeOrStaleCapabilityFlags() {
        val e = engine()
        e.player.networkOnline = true
        e.player.serverClock.synced = true
        e.player.webPortal.enabled = true
        e.player.playGames.signedIn = true
        e.player.crossPlayEnabled = true
        e.player.voiceChannel.enabled = true
        e.player.voiceChannel.talkingPilots = 4
        val hud = e.createHudSnapshot().networkHud
        assertFalse(hud.online)
        assertFalse(hud.serverClockSynced)
        assertFalse(hud.webPortalLive)
        assertFalse(hud.playGamesSignedIn)
        assertFalse(hud.crossPlayEnabled)
        assertFalse(hud.voiceActive)
        assertEquals(0, hud.voiceTalking)
        assertEquals(0, hud.lowestLatencyMs)
        assertEquals(0, hud.squadronOnline)
        assertFalse(hud.scannerShared)
    }

    @Test fun voiceIsUnavailableAndProbeResultsStayLocal() {
        val e = engine()
        e.startWingSession(2)
        assertTrue(e.toggleProximityVoice(true).contains("unavailable"))
        assertFalse(e.player.voiceChannel.enabled)
        assertTrue(e.player.netPilots.none { it.voiceActive })
        assertTrue(e.deployScoutProbe().contains("local simulation only"))
        assertTrue(e.pingScoutProbe(e.player.scoutProbes.last().id).contains("local data only"))
        assertFalse(e.createHudSnapshot().networkHud.scannerShared)
        assertTrue(e.setSoloMode(false).contains("no connected players"))
        assertTrue(e.setSoloMode(true, true).contains("preference stored locally only"))
    }

    @Test fun localEventsNeverClaimAndroidDelivery() {
        val e = engine()
        for ((enabled, quiet) in listOf(true to false, true to true, false to false)) {
            assertTrue(e.configureNotifications(enabled, quiet).contains("Android notifications unavailable"))
            val result = e.pushNotification("TEST", "اختبار", "Test", "نص", "Body")
            assertTrue(result.contains("no Android notification sent"))
            assertFalse(e.player.notifications.queue.last().delivered)
            assertEquals(!enabled || quiet, e.player.notifications.queue.last().muted)
        }
    }

    @Test fun localEventQueueRemainsBoundedWithoutDeliveryReceipts() {
        val e = engine()
        repeat(55) { e.notifyEvent("CONVOY") }
        assertEquals(40, e.player.notifications.queue.size)
        assertTrue(e.player.notifications.queue.none { it.delivered })
    }
}

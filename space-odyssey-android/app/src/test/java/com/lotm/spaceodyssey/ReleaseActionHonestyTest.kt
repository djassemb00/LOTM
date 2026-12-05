package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class ReleaseActionHonestyTest {
    @Test fun signingDoesNotCreateEvidenceOrEchoAnAlias() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        val p = engine.player.packaging
        val result = engine.signRelease("sensitive-alias-sentinel")
        assertTrue(result.contains("unavailable"))
        assertFalse(result.contains("sensitive-alias-sentinel"))
        assertFalse(p.signedRelease)
        assertEquals("", p.keystoreAlias)
        assertFalse(p.codeObscured)
        assertEquals(0f, p.apkSizeMb, 0f)
        assertEquals(0f, p.aabSizeMb, 0f)
    }

    @Test fun packagingIgnoresUntrustedImportedFlagsAndDoesNotFabricateCounts() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        val p = engine.player.packaging
        p.signedRelease = true
        p.keystoreAlias = "imported-alias-sentinel"
        p.unusedResourcesRemoved = 17
        p.minifiedClasses = 23
        val report = engine.packagingReport()
        assertTrue(report.contains("unavailable"))
        assertFalse(report.contains("imported-alias-sentinel"))
        assertFalse(report.contains("17"))
        assertFalse(report.contains("23"))
        assertEquals(17, p.unusedResourcesRemoved)
        assertEquals(23, p.minifiedClasses)
        engine.signRelease("replacement")
        assertEquals("imported-alias-sentinel", p.keystoreAlias)
        // Legacy metadata is retained for compatibility, not relabeled as verified.
        assertTrue(p.signedRelease)
    }

    @Test fun localVersionsNeverProduceUpdateEvidence() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        val hub = engine.player.settingsHub
        val previousVersion = hub.latestVersion
        val previousDay = hub.updateCheckedDay
        for (candidate in listOf("", hub.appVersion, "99.9.9", "invalid-private-version")) {
            val report = engine.checkForUpdates(candidate)
            assertTrue(report.contains("unavailable"))
            assertFalse(report.contains("invalid-private-version"))
            assertFalse(hub.updateAvailable)
            assertEquals(previousVersion, hub.latestVersion)
            assertEquals(previousDay, hub.updateCheckedDay)
        }
    }

    @Test fun staleUpdateFlagsAreNotDisplayedAsVerifiedResults() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.EN }
        val hub = engine.player.settingsHub
        hub.updateAvailable = true
        hub.latestVersion = "untrusted-version-sentinel"
        hub.updateCheckedDay = 47
        val report = engine.checkForUpdates()
        assertTrue(report.contains("unavailable"))
        assertFalse(report.contains("untrusted-version-sentinel"))
        assertTrue(hub.updateAvailable)
        assertEquals(47, hub.updateCheckedDay)
    }

    @Test fun arabicReportsStateUnavailableWithoutClaimingSuccess() {
        val engine = GameEngine(soundEngine = null).apply { language = Language.AR }
        assertTrue(engine.signRelease("x").contains("غير متاح"))
        assertTrue(engine.packagingReport().contains("غير متاح"))
        assertTrue(engine.checkForUpdates("9").contains("غير متاح"))
        assertFalse(engine.player.packaging.signedRelease)
        assertFalse(engine.player.settingsHub.updateAvailable)
    }
}

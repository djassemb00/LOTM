package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LocalisationAudit
import org.junit.Assert.*
import org.junit.Test

class AccessibilityHonestyTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    @Test fun accessibilityDoesNotInventHintOrContrastMeasurements() {
        val e = engine()
        e.player.accessibility.hintsWritten = 48
        e.player.accessibility.auditedComponents = 48
        for (enabled in listOf(false, true)) {
            e.setContrastMode(enabled)
            assertTrue(e.runAccessibilityAudit().contains("unmeasured"))
            assertEquals(0, e.player.accessibility.hintsWritten)
            assertEquals(0, e.player.accessibility.auditedComponents)
            assertEquals(-1, e.player.accessibility.contrastFailures)
        }
    }

    @Test fun rtlDirectionDoesNotCertifyMirroringOrDeviceRotation() {
        val e = engine()
        e.player.rtlAudit.rtlMirrored = 18
        e.player.rtlAudit.layoutsChecked = 18
        repeat(2) { assertTrue(e.auditRtlLayout().contains("unmeasured")) }
        assertEquals(0, e.player.rtlAudit.layoutsChecked)
        assertEquals(0, e.player.rtlAudit.rtlMirrored)
        assertEquals(0, e.player.rtlAudit.landscapeRotationChecks)
        assertEquals(-1, e.player.rtlAudit.misaligned)
        assertEquals("LTR", e.player.rtlAudit.textDirection)
        e.language = Language.AR
        e.auditRtlLayout()
        assertEquals("RTL", e.player.rtlAudit.textDirection)
    }

    @Test fun modelTranslationFlagsAreNotSourceVerification() {
        val e = engine()
        e.player.localisationAudit.add(LocalisationAudit("imaginary", verified = true))
        assertTrue(e.runLocalisationAudit().contains("unavailable"))
        assertFalse(e.player.localisationAudit.single().verified)
        assertEquals("imaginary", e.player.localisationAudit.single().key)
    }
}

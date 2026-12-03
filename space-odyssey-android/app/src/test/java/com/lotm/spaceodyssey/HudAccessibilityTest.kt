package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.HudAccessibility
import com.lotm.spaceodyssey.game.HudAccessAction
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class HudAccessibilityTest {
    @Test fun everyActionHasANonBlankDistinctLabelInBothLanguages() {
        for (language in Language.entries) {
            val labels = HudAccessAction.entries.map { HudAccessibility.label(it, language) }
            assertTrue(labels.all { it.isNotBlank() })
            assertEquals(4, labels.distinct().size)
        }
    }

    @Test fun summaryDescribesCurrentStatusAndItsLimitedScope() {
        val e = GameEngine(soundEngine = null)
        val snapshot = e.createHudSnapshot().copy(language = Language.EN,
            systemName = "Test system", hull = 50f, maxHull = 100f,
            shield = 25f, maxShield = 100f, fuel = 10f, maxFuel = 20f)
        val text = HudAccessibility.summary(snapshot)
        assertTrue(text.contains("Test system"))
        assertTrue(text.contains("Hull 50%"))
        assertTrue(text.contains("Shield 25%"))
        assertTrue(text.contains("Fuel 50%"))
        assertTrue(text.contains("not a full scene description"))
        val arabic = HudAccessibility.summary(snapshot.copy(language = Language.AR))
        assertTrue(arabic.contains("حالة الطيران"))
        assertTrue(arabic.contains("الهيكل \u2066٥٠٪\u2069"))
    }

    @Test fun summaryClampsOrRejectsInvalidPercentagesWithoutNanOrInfinity() {
        val snapshot = GameEngine(soundEngine = null).createHudSnapshot().copy(
            language = Language.EN, hull = Float.NaN, maxHull = 0f,
            shield = Float.POSITIVE_INFINITY, maxShield = 100f,
            fuel = 200f, maxFuel = 100f)
        val text = HudAccessibility.summary(snapshot)
        assertTrue(text.contains("Hull 0%"))
        assertTrue(text.contains("Shield 0%"))
        assertTrue(text.contains("Fuel 100%"))
    }
    @Test fun mapOverviewPointsToExistingTextListWithoutClaimingFullMapAccess() {
        val en = HudAccessibility.mapOverview(Language.EN, "Test system")
        assertTrue(en.contains("Test system"))
        assertTrue(en.contains("adjacent text system list"))
        assertTrue(en.contains("not exposed"))
        val ar = HudAccessibility.mapOverview(Language.AR, "نظام تجريبي")
        assertTrue(ar.contains("نظام تجريبي"))
        assertTrue(ar.contains("قائمة الأنظمة النصية"))
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LanguagePolicy
import com.lotm.spaceodyssey.game.SaveManager
import org.junit.Assert.*
import org.junit.Test

class LanguagePolicyTest {
    @Test fun firstRunUsesArabicPrimaryLanguageAndEnglishFallback() {
        for (tag in listOf("ar", "ar-DZ", "AR_sa", " ar ")) {
            assertEquals(Language.AR, LanguagePolicy.startup(null, tag))
        }
        for (tag in listOf(null, "", "en", "fr-DZ", "de", "arabic")) {
            assertEquals(Language.EN, LanguagePolicy.startup(null, tag))
        }
    }

    @Test fun savedChoiceWinsOverDeviceLocale() {
        assertEquals(Language.EN, LanguagePolicy.startup(Language.EN, "ar"))
        assertEquals(Language.AR, LanguagePolicy.startup(Language.AR, "en"))
        assertEquals(Language.AR, LanguagePolicy.startup(Language.AR, null))
    }

    @Test fun loadedSettingsFeedStartupPolicyWithoutDeviceOverride() {
        val e = GameEngine(soundEngine = null)
        val loaded = SaveManager.deserializeState(
            """{"cr":100,"lvl":1,"day":1,"lang":"EN"}""", e
        )
        assertEquals(Language.EN, LanguagePolicy.startup(loaded.language, "ar"))
    }

    @Test fun explicitLanguageSwitchReturnsDirectionPlanAndPreservesChoice() {
        val e = GameEngine(soundEngine = null)
        e.language = Language.EN
        val (_, plan) = e.switchLanguage(Language.AR)
        assertTrue(plan.directionChanged)
        assertEquals(Language.AR, e.language)
        assertEquals(Language.AR, LanguagePolicy.startup(e.language, "en"))
    }
}

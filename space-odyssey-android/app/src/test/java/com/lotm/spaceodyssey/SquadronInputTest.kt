package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.SquadronInput
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class SquadronInputTest {
    @Test fun tagAlphabetAndLengthAreExplicit() {
        assertEquals("A1", SquadronInput.tag("a1"))
        assertEquals("ORIW", SquadronInput.tag(""))
        assertEquals("ORIW", SquadronInput.tag("   "))
        for (bad in listOf("abcde", "a b", "عرب", "\ni", "i\u202E", "１２", "ß", "a-b")) {
            assertNull(SquadronInput.tag(bad))
        }
    }

    @Test fun tagUppercaseDoesNotDependOnTurkishLocale() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("I1", SquadronInput.tag("i1"))
        } finally { Locale.setDefault(old) }
    }

    @Test fun invalidFieldCannotPartiallyChangeSquadron() {
        val e = GameEngine(soundEngine = null).apply { language = Language.EN }
        val s = e.player.squadron
        val before = listOf(s.nameAr, s.nameEn, s.tag, s.foundedDay.toString())
        for ((ar, en, tag) in listOf(Triple("New", "New", "abcde"), Triple("New", "bad\u202E", "OK"), Triple("x".repeat(49), "New", "OK"))) {
            assertTrue(e.foundSquadron(ar, en, tag).contains("Invalid squadron input"))
            assertEquals(before, listOf(s.nameAr, s.nameEn, s.tag, s.foundedDay.toString()))
        }
    }

    @Test fun validArabicNamesAndBlankFallbackRemainLocal() {
        val e = GameEngine(soundEngine = null).apply { language = Language.EN }
        val message = e.foundSquadron("  نجوم المجرة  ", "Galaxy Stars", "i1")
        assertEquals("نجوم المجرة", e.player.squadron.nameAr)
        assertEquals("I1", e.player.squadron.tag)
        assertTrue(message.contains("Local squadron"))
        assertTrue(message.contains("no connected membership or presence service"))
        e.foundSquadron("", "", "")
        assertEquals("نجوم المجرة", e.player.squadron.nameAr)
        assertEquals("ORIW", e.player.squadron.tag)
    }
}

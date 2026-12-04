package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.RegistrationInput
import org.junit.Assert.*
import org.junit.Test

class RegistrationInputTest {
    @Test fun arabicAndSupplementaryCharactersHaveCodePointBounds() {
        assertEquals("نجم البحر", RegistrationInput.shipName("  نجم البحر  "))
        assertEquals("🚀".repeat(48), RegistrationInput.shipName("🚀".repeat(48)))
        assertNull(RegistrationInput.shipName("🚀".repeat(49)))
        assertNull(RegistrationInput.shipName("x".repeat(49)))
        assertEquals("", RegistrationInput.shipName("   "))
    }

    @Test fun hiddenControlsAndMalformedSurrogatesAreRejectedBeforeTrim() {
        for (bad in listOf("\nShip", "Ship\u0000", "Ship\u202E", "Ship\u200D", "Ship\u2028", "\uD800")) {
            assertNull(RegistrationInput.shipName(bad))
            assertNull(RegistrationInput.plate(bad))
        }
    }

    @Test fun plateHasAnExplicitAsciiAlphabetAndBound() {
        assertEquals("SO-7777", RegistrationInput.plate(" SO-7777 "))
        assertEquals("A".repeat(16), RegistrationInput.plate("A".repeat(16)))
        for (bad in listOf("A".repeat(17), "لوحة", "SO/7777", "SO<7777", "１２３")) {
            assertNull(RegistrationInput.plate(bad))
        }
    }

    @Test fun rejectionIsAtomicAndDoesNotIncrementRenameCounter() {
        val e = GameEngine(soundEngine = null).apply { language = Language.EN }
        val reg = e.player.shipRegistration
        val oldName = reg.shipName
        val oldPlate = reg.registrationId
        val count = reg.renameCount
        assertTrue(e.setShipRegistration("Valid", "bad/plate").contains("Invalid input"))
        assertEquals(oldName, reg.shipName)
        assertEquals(oldPlate, reg.registrationId)
        assertEquals(count, reg.renameCount)
        assertTrue(e.setShipRegistration("Bad\u202E", "SO-1").contains("Invalid input"))
        assertEquals(oldPlate, reg.registrationId)
        e.setShipRegistration("  نجم البحر  ", " SO-1 ")
        assertEquals("نجم البحر", reg.shipName)
        assertEquals("SO-1", reg.registrationId)
        e.setShipRegistration("", "")
        assertEquals("نجم البحر", reg.shipName)
        assertEquals("SO-1", reg.registrationId)
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.LogPrivacy
import org.junit.Assert.*
import org.junit.Test

class LogPrivacyTest {
    @Test fun releaseWithoutOptInProducesNoOutputAtAnyLevel() {
        for (level in listOf("D", "I", "W", "E", "unknown")) {
            assertNull(LogPrivacy.line(false, false, level, "private", "secret"))
        }
    }

    @Test fun releaseOptInDoesNotExposeAreaMessageOrUnknownLevel() {
        for (level in listOf("W", "E")) {
            val line = LogPrivacy.line(false, true, level, "customer@example.invalid", "/private/path token=secret")!!
            assertTrue(line.contains("details omitted"))
            assertFalse(line.contains("customer"))
            assertFalse(line.contains("secret"))
        }
        assertNull(LogPrivacy.line(false, true, "I", "private", "private"))
        assertNull(LogPrivacy.line(false, true, "unknown", "private", "private"))
    }

    @Test fun debugDetailsAreExplicitAndBounded() {
        assertEquals("[test] example", LogPrivacy.line(true, false, "D", "test", "example"))
        assertEquals(2000, LogPrivacy.line(true, false, "E", "test", "x".repeat(5000))!!.length)
    }
}

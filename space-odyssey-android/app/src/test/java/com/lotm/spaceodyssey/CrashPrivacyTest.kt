package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.CrashPrivacy
import org.junit.Assert.*
import org.junit.Test

class CrashPrivacyTest {
    @Test fun retentionExpiresAtFourteenRealDaysNotBefore() {
        val recorded = 1_700_000_000_000L
        assertFalse(CrashPrivacy.expired(recorded, recorded + CrashPrivacy.RETENTION_MS - 1))
        assertTrue(CrashPrivacy.expired(recorded, recorded + CrashPrivacy.RETENTION_MS))
        assertTrue(CrashPrivacy.expired(recorded, recorded + CrashPrivacy.RETENTION_MS + 1))
    }

    @Test fun missingFutureOrInvalidDatesDoNotRetainRecords() {
        assertTrue(CrashPrivacy.expired(0, 1_000))
        assertTrue(CrashPrivacy.expired(-1, 1_000))
        assertTrue(CrashPrivacy.expired(2_000, 1_000))
        assertFalse(CrashPrivacy.expired(1_000, 1_000))
    }

    @Test fun categoryDoesNotIncludeMessageCauseOrCustomClassName() {
        class PrivateCustomerException(message: String) : RuntimeException(message)
        val error = PrivateCustomerException("customer@example.invalid /private/path token=secret")
        error.initCause(IllegalStateException("more secrets"))
        assertEquals("RuntimeException", CrashPrivacy.category(error))
        assertEquals("IllegalStateException", CrashPrivacy.category(IllegalStateException("private")))
        assertEquals("OutOfMemoryError", CrashPrivacy.category(OutOfMemoryError("private")))
    }

    @Test fun onlyClosedCategoriesQualifyForStorage() {
        assertFalse(CrashPrivacy.validStoredCategory(null))
        assertFalse(CrashPrivacy.validStoredCategory("RuntimeException: customer@example.invalid"))
        assertFalse(CrashPrivacy.validStoredCategory("at com.lotm.spaceodyssey.Frame"))
        assertTrue(CrashPrivacy.validStoredCategory("RuntimeException"))
        assertTrue(CrashPrivacy.validStoredCategory("Exception"))
    }

    @Test fun localReasonBoundPreservesSupplementaryCharactersAndArabic() {
        val reason = "🚀".repeat(300)
        val bounded = CrashPrivacy.boundedReason(reason)
        assertEquals(256, bounded.codePointCount(0, bounded.length))
        assertEquals("سبب عربي", CrashPrivacy.boundedReason("سبب عربي"))
        assertEquals("a b c", CrashPrivacy.boundedReason("a\nb\u0000c"))
        assertEquals("", CrashPrivacy.boundedReason(""))
        // Bounding is deliberately not advertised as personal-data redaction.
        assertEquals("secret@example.invalid", CrashPrivacy.boundedReason("secret@example.invalid"))
    }
}

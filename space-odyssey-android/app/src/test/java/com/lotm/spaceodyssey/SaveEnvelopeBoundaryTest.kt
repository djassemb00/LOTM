package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class SaveEnvelopeBoundaryTest {
    @Test fun oversizeEnvelopeIsRejectedBeforeTrimAndParse() {
        val raw = " ".repeat(SaveIntegrity.MAX_ENVELOPE_BYTES + 1)
        assertTrue(SaveIntegrity.verify(raw) is SaveIntegrity.VerifyResult.Malformed)
    }

    @Test fun deepOuterObjectIsRejectedEvenIfItIsNotAnEnvelope() {
        val depth = SavePayloadInput.MAX_DEPTH + 1
        val raw = "{\"a\":".repeat(depth) + "0" + "}".repeat(depth)
        assertTrue(SaveIntegrity.verify(raw) is SaveIntegrity.VerifyResult.Malformed)
    }

    @Test fun halfEnvelopeCannotDowngradeToLegacyAcceptance() {
        for (raw in listOf("""{"sha256":"abc"}""", """{"payload":"{}"}""")) {
            assertTrue(SaveIntegrity.verify(raw) is SaveIntegrity.VerifyResult.Malformed)
        }
        assertTrue(SaveIntegrity.verify("""{"credits":123,"level":2}""") is SaveIntegrity.VerifyResult.LegacyUnsigned)
    }

    @Test fun parserDiagnosticsDoNotEchoRawSaveContent() {
        val result = SaveIntegrity.verify("""{"private@example.invalid" """)
        assertTrue(result is SaveIntegrity.VerifyResult.Malformed)
        assertFalse((result as SaveIntegrity.VerifyResult.Malformed).reason.contains("private"))
    }

    @Test fun escapingAndArabicDoNotBreakNormalEnvelopeRoundTrip() {
        val payload = org.json.JSONObject().put("text", "ع\\\"\n\u0000".repeat(2000)).toString()
        val result = SaveIntegrity.verify(SaveIntegrity.sign(payload))
        assertTrue(result is SaveIntegrity.VerifyResult.Ok)
        assertEquals(payload, (result as SaveIntegrity.VerifyResult.Ok).payload)
    }
}

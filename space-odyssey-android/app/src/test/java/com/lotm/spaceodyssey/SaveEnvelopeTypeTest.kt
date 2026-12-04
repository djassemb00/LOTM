package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.SaveIntegrity
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SaveEnvelopeTypeTest {
    private fun envelope() = JSONObject(SaveIntegrity.sign("{}"))
    private fun malformed(key: String, value: Any) {
        assertTrue("Wrong field $key=$value must be refused",
            SaveIntegrity.verify(envelope().put(key, value).toString()) is SaveIntegrity.VerifyResult.Malformed)
    }

    @Test fun versionMustBeSupportedNumericInteger() {
        for (value in listOf<Any>("1", 0, 2, 1.5, JSONObject.NULL, true)) malformed("v", value)
        val missing = envelope().apply { remove("v") }
        assertTrue(SaveIntegrity.verify(missing.toString()) is SaveIntegrity.VerifyResult.Malformed)
    }

    @Test fun payloadAndDigestDoNotUseOptStringCoercion() {
        for (value in listOf<Any>(JSONObject(), 123, JSONObject.NULL, false)) {
            malformed("payload", value)
            malformed("sha256", value)
        }
        for (value in listOf("", "abc", "z".repeat(64))) malformed("sha256", value)
    }

    @Test fun presentCrcCannotDisableCheckWithNegativeTextOrFraction() {
        for (value in listOf<Any>(-1, "-1", "0", 0.5, 4294967296L, JSONObject.NULL, true)) {
            malformed("crc32", value)
        }
        val wrong = envelope().put("crc32", 0)
        assertTrue(SaveIntegrity.verify(wrong.toString()) is SaveIntegrity.VerifyResult.Tampered)
    }

    @Test fun ironmanIsOptionalButNeverCoercedFromText() {
        malformed("ironman", "true")
        malformed("ironman", 1)
        malformed("ironman", JSONObject.NULL)
        val missing = envelope().apply { remove("ironman") }
        val result = SaveIntegrity.verify(missing.toString()) as SaveIntegrity.VerifyResult.Ok
        assertFalse(result.ironman)
    }

    @Test fun shaOnlyEnvelopeAndUppercaseDigestRemainCompatible() {
        val obj = envelope().apply { remove("crc32") }
        obj.put("sha256", obj.getString("sha256").uppercase(java.util.Locale.ROOT))
        assertTrue(SaveIntegrity.verify(obj.toString()) is SaveIntegrity.VerifyResult.Ok)
    }
}

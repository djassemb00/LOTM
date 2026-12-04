package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.Base64
import com.lotm.spaceodyssey.game.SaveIntegrity
import org.junit.Assert.*
import org.junit.Test

class SaveBase64ContractTest {
    @Test fun rfc4648VectorsStayCompatible() {
        for ((raw, encoded) in listOf("" to "", "f" to "Zg==", "fo" to "Zm8=", "foo" to "Zm9v",
            "foob" to "Zm9vYg==", "fooba" to "Zm9vYmE=", "foobar" to "Zm9vYmFy")) {
            assertEquals(encoded, Base64.encode(raw.toByteArray(Charsets.UTF_8)))
            assertArrayEquals(raw.toByteArray(Charsets.UTF_8), Base64.decode(encoded))
        }
    }

    @Test fun sampledBinaryLengthsMatchJvmReferenceEncoder() {
        for (length in 0..128) {
            val bytes = ByteArray(length) { ((it * 73 + length) and 255).toByte() }
            val encoded = java.util.Base64.getEncoder().encodeToString(bytes)
            assertEquals(encoded, Base64.encode(bytes))
            assertArrayEquals(bytes, Base64.decode(encoded))
        }
    }

    @Test fun malformedPaddingAlphabetAndPadBitsAreRejectedExplicitly() {
        for (text in listOf("A", "AAA", "=AAA", "A===", "AA=A", "Zg==AAAA", "Zm8=AAAA",
            "Zh==", "Zm9=", "عAAA", "AA\u0000A", "AA_A", "AA-A", "AA\tA")) {
            try { Base64.decode(text); fail("Invalid base64 accepted: $text") }
            catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun historicalSpaceCrLfToleranceIsRetained() {
        assertArrayEquals("foo".toByteArray(), Base64.decode(" Zm\r\n9v "))
    }

    @Test fun decompressionRefusesMalformedPaddingAndTrailingCompressedStream() {
        assertNull(SaveIntegrity.decompressFromText("AA=A"))
        val stream = Base64.decode(SaveIntegrity.compressToText("first"))
        val second = Base64.decode(SaveIntegrity.compressToText("second"))
        assertNull(SaveIntegrity.decompressFromText(Base64.encode(stream + second)))
        assertNull(SaveIntegrity.decompressFromText(Base64.encode(stream + byteArrayOf(0))))
    }
}

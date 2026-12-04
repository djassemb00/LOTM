package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.SaveIntegrity
import com.lotm.spaceodyssey.game.SaveSizeCap
import org.junit.Assert.*
import org.junit.Test

class SaveDecompressionLimitTest {
    @Test fun exactOutputByteLimitCanRoundTrip() {
        val text = "x".repeat(SaveSizeCap.MAX_BYTES)
        assertEquals(text, SaveIntegrity.decompressFromText(SaveIntegrity.compressToText(text)))
    }

    @Test fun highlyCompressibleOversizeOutputIsRejected() {
        val text = "x".repeat(SaveSizeCap.MAX_BYTES + 1)
        val compressed = SaveIntegrity.compressToText(text)
        assertTrue(compressed.length < 10_000)
        assertNull(SaveIntegrity.decompressFromText(compressed))
    }

    @Test fun unicodeOutputLimitUsesBytesAndPreservesValidArabic() {
        val valid = "ع".repeat(SaveSizeCap.MAX_BYTES / 2)
        assertEquals(valid, SaveIntegrity.decompressFromText(SaveIntegrity.compressToText(valid)))
        assertNull(SaveIntegrity.decompressFromText(SaveIntegrity.compressToText(valid + "ع")))
    }

    @Test fun encodedLengthIsBoundedBeforeWhitespaceFiltering() {
        assertNull(SaveIntegrity.decompressFromText(" ".repeat(SaveIntegrity.MAX_ENCODED_CHARS + 1)))
        assertNull(SaveIntegrity.decompressFromText("A".repeat(SaveIntegrity.MAX_ENCODED_CHARS + 4)))
    }

    @Test fun malformedAndTruncatedStreamsAreRejectedWithoutPartialOutput() {
        val compressed = SaveIntegrity.compressToText("valid content".repeat(100))
        assertNull(SaveIntegrity.decompressFromText(compressed.dropLast(4)))
        assertNull(SaveIntegrity.decompressFromText("AAAA"))
        assertNull(SaveIntegrity.decompressFromText(""))
        assertEquals("", SaveIntegrity.decompressFromText(SaveIntegrity.compressToText("")))
        assertEquals("valid content".repeat(100), SaveIntegrity.decompressFromText(compressed))
    }
}

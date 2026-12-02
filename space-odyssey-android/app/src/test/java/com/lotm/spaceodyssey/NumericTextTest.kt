package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.DisplayUnit
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.NumericText
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class NumericTextTest {
    @Test fun arabicNumbersUseExplicitDigitsAndDecimalSeparator() {
        assertEquals("١٢٫٥", NumericText.decimal(12.5, 1, Language.AR))
        assertEquals("-١٢٫٥", NumericText.decimal(-12.5, 1, Language.AR))
        assertEquals("12.5", NumericText.decimal(12.5, 1, Language.EN))
    }

    @Test fun arabicUnitTokensHaveOneBalancedIsolatePair() {
        assertEquals("\u2066١٢٫٥ ly\u2069",
            NumericText.quantity(12.5, DisplayUnit.LIGHT_YEAR, 1, Language.AR))
        assertEquals("\u2066٥٠٪\u2069",
            NumericText.quantity(50.0, DisplayUnit.PERCENT, 0, Language.AR))
        assertEquals("50%", NumericText.quantity(50.0, DisplayUnit.PERCENT, 0, Language.EN))
    }

    @Test fun formattingDoesNotDependOnDeviceDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            for (locale in listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-DZ"))) {
                Locale.setDefault(locale)
                assertEquals("12.50", NumericText.decimal(12.5, 2, Language.EN))
                assertEquals("١٢٫٥٠", NumericText.decimal(12.5, 2, Language.AR))
            }
        } finally { Locale.setDefault(previous) }
    }

    @Test fun nonFiniteValuesDoNotAcquireMisleadingUnitOrIsolates() {
        for (value in listOf(Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
            for (language in Language.entries) {
                assertEquals("—", NumericText.quantity(value, DisplayUnit.LIGHT_YEAR, 1, language))
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsupportedPrecisionIsRejected() {
        NumericText.decimal(1.0, 100, Language.EN)
    }
}

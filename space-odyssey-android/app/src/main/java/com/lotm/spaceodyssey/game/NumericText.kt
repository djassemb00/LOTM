package com.lotm.spaceodyssey.game

import java.util.Locale

enum class DisplayUnit(val symbol: String) { LIGHT_YEAR("ly"), PERCENT("%") }

/** Display-only formatting. Never use localized or bidi-wrapped strings as save keys. */
object NumericText {
    fun decimal(value: Double, decimals: Int, language: Language): String {
        require(decimals in 0..3)
        if (!value.isFinite()) return "—"
        val ascii = String.format(Locale.ROOT, "%.${decimals}f", value)
        if (language == Language.EN) return ascii
        return ascii.map { c -> when (c) {
            in '0'..'9' -> ('٠'.code + (c - '0')).toChar()
            '.' -> '٫'
            else -> c
        } }.joinToString("")
    }

    fun quantity(value: Double, unit: DisplayUnit, decimals: Int, language: Language): String {
        val number = decimal(value, decimals, language)
        if (number == "—") return number
        val symbol = if (unit == DisplayUnit.PERCENT && language == Language.AR) "٪" else unit.symbol
        val gap = if (unit == DisplayUnit.PERCENT) "" else " "
        val token = number + gap + symbol
        // Keep the numeric/unit token together in surrounding Arabic prose.
        return if (language == Language.AR) "\u2066$token\u2069" else token
    }
}

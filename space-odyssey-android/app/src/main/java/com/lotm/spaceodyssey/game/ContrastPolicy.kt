package com.lotm.spaceodyssey.game

import kotlin.math.pow

/** Static opaque sRGB pairs only. Not screenshot/composited scene measurements. */
object ContrastPolicy {
    fun ratio(foreground: Int, background: Int): Double {
        require((foreground ushr 24) == 255 && (background ushr 24) == 255) {
            "Composite translucent colors over their actual background before checking contrast"
        }
        fun luminance(argb: Int): Double {
            fun channel(shift: Int): Double {
                val s = ((argb ushr shift) and 255) / 255.0
                return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }
        val a = luminance(foreground)
        val b = luminance(background)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}

/** Shared enabled default Button pair, not a claim about arbitrary caller overrides. */
object DialogPalette {
    val buttonBackground: Int = 0xFF0E7490.toInt()
    val buttonText: Int = 0xFFFFFFFF.toInt()
}

enum class WingMarkerShape { CIRCLE, SQUARE }

object WingMarkerPolicy {
    fun shape(isLeader: Boolean): WingMarkerShape =
        if (isLeader) WingMarkerShape.SQUARE else WingMarkerShape.CIRCLE
}

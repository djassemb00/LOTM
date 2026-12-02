package com.lotm.spaceodyssey.game

/** In-game multiplier on SP, in addition to the native widget's system font scaling. */
object DialogTextPolicy {
    fun scale(preset: TextScalePreset, legacyLargeText: Boolean): Float =
        maxOf(preset.scale, if (legacyLargeText) TextScalePreset.LARGE.scale else preset.scale)

    fun sizeSp(baseSp: Float, preset: TextScalePreset, legacyLargeText: Boolean): Float {
        val safeBase = if (baseSp.isFinite() && baseSp > 0f) baseSp else 13.5f
        return safeBase * scale(preset, legacyLargeText)
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.DialogTextPolicy
import com.lotm.spaceodyssey.game.TextScalePreset
import org.junit.Assert.*
import org.junit.Test

class DialogTextPolicyTest {
    @Test fun presetsAffectNativeTextSizeMonotonically() {
        val sizes = TextScalePreset.entries.map { DialogTextPolicy.sizeSp(12f, it, false) }
        assertEquals(sizes.sorted(), sizes)
        assertEquals(12f, DialogTextPolicy.sizeSp(12f, TextScalePreset.NORMAL, false), 0.001f)
        assertEquals(16.08f, DialogTextPolicy.sizeSp(12f, TextScalePreset.XL, false), 0.001f)
    }

    @Test fun legacyLargeFlagImposesMinimumButDoesNotShrinkExtraLarge() {
        for (preset in TextScalePreset.entries) {
            val scale = DialogTextPolicy.scale(preset, true)
            assertTrue(scale >= TextScalePreset.LARGE.scale)
            assertTrue(scale >= preset.scale)
        }
        assertEquals(TextScalePreset.XL.scale,
            DialogTextPolicy.scale(TextScalePreset.XL, true), 0f)
    }

    @Test fun invalidBaseSizeFallsBackAndReapplyingSameBaselineDoesNotCompound() {
        for (base in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertEquals(13.5f, DialogTextPolicy.sizeSp(base, TextScalePreset.NORMAL, false), 0f)
        }
        val first = DialogTextPolicy.sizeSp(12f, TextScalePreset.LARGE, false)
        repeat(10) { assertEquals(first, DialogTextPolicy.sizeSp(12f, TextScalePreset.LARGE, false), 0f) }
    }
}

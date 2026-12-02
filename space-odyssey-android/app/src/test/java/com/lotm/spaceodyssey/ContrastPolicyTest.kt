package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.ContrastPolicy
import com.lotm.spaceodyssey.game.DialogPalette
import com.lotm.spaceodyssey.game.WingMarkerPolicy
import com.lotm.spaceodyssey.game.WingMarkerShape
import org.junit.Assert.*
import org.junit.Test

class ContrastPolicyTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    @Test fun blackWhiteAndIdenticalColorReferenceRatios() {
        assertEquals(21.0, ContrastPolicy.ratio(white, black), 0.000001)
        assertEquals(1.0, ContrastPolicy.ratio(white, white), 0.000001)
        assertEquals(ContrastPolicy.ratio(white, black), ContrastPolicy.ratio(black, white), 0.0)
    }

    @Test fun intermediateSrgbReferenceDoesNotRoundIntoAPass() {
        val ratio = ContrastPolicy.ratio(0xFF777777.toInt(), white)
        assertEquals(4.478089, ratio, 0.00001)
        assertTrue(ratio < 4.5)
    }

    @Test fun enabledDefaultDialogButtonMeetsNormalTextThreshold() {
        assertTrue(ContrastPolicy.ratio(DialogPalette.buttonText, DialogPalette.buttonBackground) >= 4.5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun translucentForegroundRequiresActualCompositingContext() {
        ContrastPolicy.ratio(0x80FFFFFF.toInt(), black)
    }

    @Test(expected = IllegalArgumentException::class)
    fun translucentBackgroundCannotBeAssumedBlack() {
        ContrastPolicy.ratio(white, 0x00000000)
    }

    @Test fun wingLeaderAndMemberHaveDistinctGeometricMarkers() {
        assertEquals(WingMarkerShape.SQUARE, WingMarkerPolicy.shape(true))
        assertEquals(WingMarkerShape.CIRCLE, WingMarkerPolicy.shape(false))
        assertNotEquals(WingMarkerPolicy.shape(true), WingMarkerPolicy.shape(false))
    }
}

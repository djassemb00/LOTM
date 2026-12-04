package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import org.junit.Assert.*
import org.junit.Test

class DonationBoundaryTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    private fun snapshot(e: GameEngine) = listOf(e.player.credits,
        e.player.stationFunding.creditsDonated, e.player.stationFunding.stationsFunded,
        e.player.stationFunding.founderTitleEarned, e.player.honorTitles.map { it.toString() })

    @Test fun zeroAndNegativeAmountsCannotMintCreditsOrChangeFunding() {
        val e = engine()
        val before = snapshot(e)
        for (amount in listOf(0, -1, Int.MIN_VALUE)) {
            assertTrue(e.donateToStation(amount).contains("must be positive"))
            assertEquals(before, snapshot(e))
        }
    }

    @Test fun unaffordableDonationDoesNotPartiallyCommit() {
        val e = engine()
        e.player.credits = 49
        val before = snapshot(e)
        assertTrue(e.donateToStation(50).contains("Not enough credits"))
        assertEquals(before, snapshot(e))
    }

    @Test fun overflowAndInvalidExistingCounterAreRejectedBeforeDebit() {
        val e = engine()
        e.player.credits = 100
        for (counter in listOf(Int.MAX_VALUE, Int.MAX_VALUE - 1, -1)) {
            e.player.stationFunding.creditsDonated = counter
            val before = snapshot(e)
            assertTrue(e.donateToStation(2).contains("no credits deducted"))
            assertEquals(before, snapshot(e))
        }
    }

    @Test fun validDonationConservesCreditsAndFundingExactly() {
        val e = engine()
        e.player.credits = 100
        e.player.stationFunding.creditsDonated = 10
        e.donateToStation(100)
        assertEquals(0, e.player.credits)
        assertEquals(110, e.player.stationFunding.creditsDonated)
        assertFalse(e.player.stationFunding.founderTitleEarned)
    }

    @Test fun fundingThresholdAwardsOnlyOnce() {
        val e = engine()
        e.player.credits = 2
        e.player.stationFunding.creditsDonated = 249_999
        val funded = e.player.stationFunding.stationsFunded
        e.donateToStation(1)
        assertEquals(250_000, e.player.stationFunding.creditsDonated)
        assertTrue(e.player.stationFunding.founderTitleEarned)
        assertEquals(funded + 1, e.player.stationFunding.stationsFunded)
        e.donateToStation(1)
        assertEquals(250_001, e.player.stationFunding.creditsDonated)
        assertEquals(funded + 1, e.player.stationFunding.stationsFunded)
        assertEquals(0, e.player.credits)
    }
}

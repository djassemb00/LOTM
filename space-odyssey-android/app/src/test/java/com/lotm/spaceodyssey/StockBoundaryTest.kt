package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class StockBoundaryTest {
    private val sector = StockSector.MINING_CORP
    private fun engine() = GameEngine(soundEngine = null)
    private fun price(e: GameEngine, value: Float) { e.stockListings().first { it.sector == sector }.price = value }

    @Test fun invalidQuotesCannotCreateHoldingsOrDebitFunds() {
        val e = engine()
        val balance = e.player.credits
        for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f, 0.1f, Float.MAX_VALUE)) {
            price(e, value)
            assertFalse(e.buyShares(sector, 1))
            assertEquals(balance, e.player.credits)
            assertFalse(e.player.stockHoldings.containsKey(sector))
        }
        price(e, 10f)
        for (amount in listOf(Int.MIN_VALUE, -1, 0, Int.MAX_VALUE)) assertFalse(e.buyShares(sector, amount))
        assertTrue(e.player.pnlLedger.isEmpty())
    }

    @Test fun holdingOverflowAndInsufficientFundsDoNotPartiallyBuy() {
        val e = engine()
        price(e, 10f)
        e.player.credits = 9
        assertFalse(e.buyShares(sector, 1))
        assertFalse(e.player.stockHoldings.containsKey(sector))
        e.player.credits = 100
        val h = StockHolding(Int.MAX_VALUE, 10f)
        e.player.stockHoldings[sector] = h
        assertFalse(e.buyShares(sector, 1))
        assertEquals(Int.MAX_VALUE, h.shares)
        assertEquals(100, e.player.credits)
    }

    @Test fun sellCannotOverflowWalletOrProfitOrUseInvalidPrice() {
        val e = engine()
        val h = StockHolding(2, 5f)
        e.player.stockHoldings[sector] = h
        price(e, 10f)
        e.player.credits = Int.MAX_VALUE
        assertEquals(0, e.sellShares(sector, 1))
        e.player.credits = 100
        e.player.totalTradeProfit = Int.MAX_VALUE
        assertEquals(0, e.sellShares(sector, 1))
        e.player.totalTradeProfit = 0
        price(e, Float.NaN)
        assertEquals(0, e.sellShares(sector, 1))
        assertEquals(2, h.shares)
        assertEquals(100, e.player.credits)
        assertTrue(e.player.pnlLedger.isEmpty())
    }

    @Test fun validTradesConserveWholeCreditsAndShares() {
        val e = engine()
        e.player.credits = 100
        price(e, 10f)
        assertTrue(e.buyShares(sector, 2))
        assertEquals(80, e.player.credits)
        assertEquals(2, e.player.stockHoldings[sector]!!.shares)
        assertEquals(10f, e.player.stockHoldings[sector]!!.avgPrice, 0f)
        price(e, 15f)
        assertEquals(15, e.sellShares(sector, 1))
        assertEquals(95, e.player.credits)
        assertEquals(1, e.player.stockHoldings[sector]!!.shares)
        assertEquals(5, e.player.totalTradeProfit)
        assertEquals(0, e.sellShares(sector, 2))
    }
}

package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.Authority
import com.lotm.spaceodyssey.game.EscrowVerdict
import com.lotm.spaceodyssey.game.MarketModel
import com.lotm.spaceodyssey.game.PerformanceGrade
import com.lotm.spaceodyssey.game.PurchaseVerdict
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.StationSpecialization
import com.lotm.spaceodyssey.game.SpaceStation
import com.lotm.spaceodyssey.game.StarKind
import com.lotm.spaceodyssey.game.SystemEconState
import com.lotm.spaceodyssey.engine.Vec3d
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Section 4 (issues 301-400) — economy, trade and contracts.
 *
 * These assertions target the properties the section set out to guarantee: prices
 * respond to supply instead of being constants, a big trade moves the book, quotes
 * admit how wrong they might be, credits saturate instead of wrapping, a mission
 * grade can no longer be S by construction, and escrow has real conditions.
 */
class EconomyTest {

    private fun mid(
        base: Int = 100,
        stock: Int = 400,
        target: Int = 400,
        liquidity: Int = 1_200,
        regional: Float = 1f,
        econ: Float = 1f,
        spec: Float = 1f,
        event: Float = 1f
    ): Long = MarketModel.midPrice(base, stock, target, liquidity, regional, econ, spec, event)

    // ------------------------------------------------------------------
    // Pricing book (#301, #304, #305, #313, #334, #336, #337)
    // ------------------------------------------------------------------

    @Test
    fun testSection4PriceIsNotAConstant() {
        // Two stations of the same type holding different stocks must disagree.
        val rich = mid(stock = 1_200)
        val poor = mid(stock = 40)
        assertTrue("stock must move the price", poor > rich)
        assertNotEquals(rich, poor)
    }

    @Test
    fun testSection4ScarcityIsMonotonicInStock() {
        var previous = Long.MAX_VALUE
        for (stock in listOf(0, 50, 150, 400, 800, 1_600)) {
            val price = mid(stock = stock)
            assertTrue("price must fall as stock rises (stock=$stock)", price <= previous)
            previous = price
        }
    }

    @Test
    fun testSection4ScarcityStaysBounded() {
        // An empty book and a glut must both stay inside sane multipliers.
        val empty = mid(stock = 0)
        val glut = mid(stock = 100_000)
        assertTrue(empty > 0)
        assertTrue("empty book price must not explode", empty < 100L * 3)
        assertTrue("glut must not go negative or zero", glut >= 4L)
    }

    @Test
    fun testSection4LiquidityDampsShock() {
        val deepShock = mid(stock = 20, liquidity = 2_400)
        val thinShock = mid(stock = 20, liquidity = 420)
        assertTrue("a thin book must react harder than a deep one", thinShock > deepShock)
    }

    @Test
    fun testSection4RegionalBiasCoreVersusRim() {
        val core = MarketModel.regionalBias(200.0, 4)
        val mid = MarketModel.regionalBias(12_000.0, 3)
        val rim = MarketModel.regionalBias(48_000.0, 1)
        assertTrue("core must be dearer than mid", core > mid)
        assertTrue("mid must be dearer than rim", mid > rim)
        assertTrue(core in 0.78f..1.62f)
        assertTrue(rim in 0.78f..1.62f)
    }

    @Test
    fun testSection4HigherEconomyTierCostsMore() {
        val low = MarketModel.regionalBias(10_000.0, 1)
        val high = MarketModel.regionalBias(10_000.0, 5)
        assertTrue(high > low)
    }

    @Test
    fun testSection4RarityMultiplierRisesWhenStockIsThin() {
        val scarce = MarketModel.rarityMultiplier(2.1f, 5)
        val common = MarketModel.rarityMultiplier(2.1f, 4_000)
        assertTrue(scarce > common)
        assertTrue(scarce <= 12f)
    }

    @Test
    fun testSection4SpreadIsAnActualSpread() {
        val m = 1_000L
        val ask = MarketModel.askPrice(m)
        val bid = MarketModel.bidPrice(m)
        assertTrue(ask > m)
        assertTrue(bid < m)
        // No free arbitrage against a single station.
        assertTrue(ask - bid > 0)
    }

    @Test
    fun testSection4ClosedMarketIsWorseNotAbsent() {
        assertEquals(1f, MarketModel.marketOpenMultiplier(true), 0.0001f)
        assertTrue(MarketModel.marketOpenMultiplier(false) > 1f)
    }

    @Test
    fun testSection4ZeroBaseValueIsFree() {
        assertEquals(0L, mid(base = 0))
    }

    // ------------------------------------------------------------------
    // Market impact & restock (#314, #337)
    // ------------------------------------------------------------------

    @Test
    fun testSection4ImpactOfSellingPushesPriceDown() {
        val small = MarketModel.impactFactor(10, 1_200, selling = true)
        val large = MarketModel.impactFactor(900, 1_200, selling = true)
        assertEquals(1f, MarketModel.impactFactor(0, 1_200, true), 0.0001f)
        assertTrue(small < 1f)
        assertTrue("dumping 900 t into a 1 200 t book must hurt more", large < small)
        assertTrue(large >= 0.45f)
    }

    @Test
    fun testSection4ImpactOfBuyingPushesPriceUp() {
        val large = MarketModel.impactFactor(900, 1_200, selling = false)
        assertTrue(large > 1f)
        assertTrue(large <= 1.9f)
    }

    @Test
    fun testSection4RestockMovesTowardTargetAndStops() {
        val converged = MarketModel.restock(400, 400)
        assertEquals(400, converged)
        val low = MarketModel.restock(100, 400)
        assertTrue("a starved station must recover", low in 101..399)
        var day = 0
        var current = 100
        while (day < 40) {
            current = MarketModel.restock(current, 400)
            day++
        }
        assertTrue("restock must approach the target within a week", current > 380)
        // A station with no defined target keeps what it has rather than draining.
        assertEquals(10, MarketModel.restock(10, 0))
    }

    // ------------------------------------------------------------------
    // Mission grading & payout (#387, #390, #391, #392, #393, #398)
    // ------------------------------------------------------------------

    @Test
    fun testSection4MissionGradeIsNoLongerAlwaysS() {
        // The old bug: passing a fixed 95/30/90 always produced an S.
        val sloppy = MarketModel.missionGrade(accuracyPct = 40f, timeSec = 240f, parTimeSec = 120f, damageTakenPct = 75f)
        assertNotEquals("a bad run must not be graded S", PerformanceGrade.S, sloppy)
        val flawless = MarketModel.missionGrade(100f, 60f, 120f, 0f)
        assertEquals(PerformanceGrade.S, flawless)
    }

    @Test
    fun testSection4MissionGradeOrdering() {
        val s = MarketModel.missionGrade(100f, 60f, 120f, 0f)
        val a = MarketModel.missionGrade(85f, 90f, 120f, 10f)
        val b = MarketModel.missionGrade(65f, 120f, 120f, 30f)
        val c = MarketModel.missionGrade(45f, 200f, 120f, 55f)
        val d = MarketModel.missionGrade(10f, 400f, 120f, 95f)
        val order = listOf(s, a, b, c, d)
        assertEquals(listOf("S", "A", "B", "C", "D"), order.map { it.name })
    }

    @Test
    fun testSection4MissionGradeDegradesWithDamage() {
        val clean = MarketModel.missionGrade(90f, 90f, 120f, 0f)
        val wrecked = MarketModel.missionGrade(90f, 90f, 120f, 90f)
        assertTrue(wrecked.ordinal > clean.ordinal)
    }

    @Test
    fun testSection4PayoutScalesWithDifficultyAndDanger() {
        val easy = MarketModel.missionPayout(1_000, 1, 0, PerformanceGrade.B)
        val hard = MarketModel.missionPayout(1_000, 5, 4, PerformanceGrade.B)
        val best = MarketModel.missionPayout(1_000, 5, 4, PerformanceGrade.S)
        assertTrue(hard > easy)
        assertTrue(best > hard)
        assertTrue(easy > 0)
    }

    @Test
    fun testSection4SpeedPremiumRewardsFastDelivery() {
        val fast = MarketModel.speedPremium(4f)
        val slow = MarketModel.speedPremium(80f)
        assertTrue(fast > slow)
        assertEquals(1f, slow, 0.0001f)
    }

    @Test
    fun testSection4DeliveryIntegrityFallsWithJumpsAndDanger() {
        val short = MarketModel.deliveryIntegrity(0, 0, hasEscort = true)
        val long = MarketModel.deliveryIntegrity(6, 4, hasEscort = false)
        assertTrue(short > long)
        assertTrue(long > 0f)
    }

    @Test
    fun testSection4FailureCostsReputation() {
        assertTrue(MarketModel.failureReputationDelta(1) < 0)
        assertTrue(MarketModel.failureReputationDelta(5) < MarketModel.failureReputationDelta(1))
    }

    // ------------------------------------------------------------------
    // Purchase checks (#352, #353)
    // ------------------------------------------------------------------

    @Test
    fun testSection4PurchaseCheckVerdicts() {
        assertEquals(5, MarketModel.purchaseCheck(5, 20, 10_000, 100, 400).affordableTons)
        assertEquals(PurchaseVerdict.OK, MarketModel.purchaseCheck(5, 20, 10_000, 100, 400).verdict)
        assertEquals(PurchaseVerdict.INVALID, MarketModel.purchaseCheck(0, 20, 10_000, 100, 400).verdict)
        assertEquals(PurchaseVerdict.NO_CARGO_SPACE, MarketModel.purchaseCheck(5, 0, 10_000, 100, 400).verdict)
        assertEquals(PurchaseVerdict.NO_CREDITS, MarketModel.purchaseCheck(5, 20, 50, 100, 400).verdict)
        val partial = MarketModel.purchaseCheck(100, 20, 10_000, 100, 400)
        assertEquals(PurchaseVerdict.PARTIAL, partial.verdict)
        assertEquals(20, partial.affordableTons)
    }

    @Test
    fun testSection4PurchaseCheckRespectsDailyCap() {
        val capped = MarketModel.purchaseCheck(50, 400, 1_000_000, 100, 12)
        assertEquals(PurchaseVerdict.PARTIAL, capped.verdict)
        assertEquals(12, capped.affordableTons)
        assertEquals(PurchaseVerdict.DAILY_LIMIT, MarketModel.purchaseCheck(5, 20, 10_000, 100, 0).verdict)
    }

    @Test
    fun testSection4UndoWindowIsShortAndConditional() {
        assertTrue(MarketModel.canUndoPurchase(1f, cargoUntouched = true))
        assertFalse("goods already moved cannot be undone", MarketModel.canUndoPurchase(1f, cargoUntouched = false))
        assertFalse("stale undo", MarketModel.canUndoPurchase(30f, cargoUntouched = true))
    }

    // ------------------------------------------------------------------
    // Credit safety (#306, #309, #310)
    // ------------------------------------------------------------------

    @Test
    fun testSection4SafeAddSaturatesInsteadOfWrapping() {
        assertEquals(MarketModel.MAX_CREDITS, MarketModel.safeAdd(MarketModel.MAX_CREDITS - 5, 100))
        assertEquals(-MarketModel.MAX_CREDITS, MarketModel.safeAdd(-MarketModel.MAX_CREDITS + 5, -100))
        assertEquals(15L, MarketModel.safeAdd(10, 5))
    }

    @Test
    fun testSection4SafeMultiplySaturatesInsteadOfWrapping() {
        assertEquals(50L, MarketModel.safeMultiply(10, 5))
        assertEquals(0L, MarketModel.safeMultiply(0, Long.MAX_VALUE))
        assertEquals(MarketModel.MAX_CREDITS, MarketModel.safeMultiply(Long.MAX_VALUE / 2, 4))
        assertEquals(-MarketModel.MAX_CREDITS, MarketModel.safeMultiply(Long.MAX_VALUE / 2, -4))
        // Sign must survive saturation.
        assertTrue(MarketModel.safeMultiply(-1_000_000_000L, 1_000_000_000L) < 0)
    }

    @Test
    fun testSection4MoneySinksExist() {
        assertTrue(MarketModel.upkeepCost(40.0, 3, 2) > 0)
        assertTrue(MarketModel.upkeepCost(80.0, 3, 2) > MarketModel.upkeepCost(40.0, 3, 2))
        assertTrue(MarketModel.dockingFee(30.0, 0) > 0)
        assertTrue("standing must buy a discount", MarketModel.dockingFee(30.0, 90) < MarketModel.dockingFee(30.0, 0))
        assertTrue(MarketModel.repairCost(60f, 2f) > MarketModel.repairCost(60f, 0.5f))
        assertEquals(0L, MarketModel.repairCost(0f, 2f))
    }

    @Test
    fun testSection4CommissionFallsWithStanding() {
        val newcomer = MarketModel.commissionPercent(0)
        val veteran = MarketModel.commissionPercent(100)
        assertTrue(veteran < newcomer)
        assertTrue(veteran >= 0.6f)
        assertTrue(newcomer <= 5.5f)
    }

    // ------------------------------------------------------------------
    // Contracts, credit and information (#302, #303, #308, #340, #341, #354, #355, #367)
    // ------------------------------------------------------------------

    @Test
    fun testSection4LoanTermsImproveWithStanding() {
        val poor = MarketModel.loanTerms(10_000, standing = 0, collateralValue = 0)
        val good = MarketModel.loanTerms(10_000, standing = 100, collateralValue = 40_000)
        assertTrue(good.aprPercent < poor.aprPercent)
        assertTrue(good.approvedCredits >= poor.approvedCredits)
        assertTrue(poor.approvedCredits <= 10_000)
        assertTrue(poor.aprPercent in 6f..34f)
        assertTrue(good.termDays >= poor.termDays)
    }

    @Test
    fun testSection4QuoteConfidenceIsHonest() {
        val unvisited = MarketModel.quoteConfidence(visited = false, ageHours = 0f, hasMarketData = false)
        val marketData = MarketModel.quoteConfidence(visited = false, ageHours = 0f, hasMarketData = true)
        val fresh = MarketModel.quoteConfidence(visited = true, ageHours = 1f, hasMarketData = true)
        val stale = MarketModel.quoteConfidence(visited = true, ageHours = 200f, hasMarketData = true)
        assertTrue(unvisited < marketData)
        assertTrue(marketData < fresh)
        assertTrue("a week-old quote must be less trusted", stale < fresh)
        assertTrue(fresh <= 1f)
    }

    @Test
    fun testSection4ProfitPreviewCarriesAnErrorBand() {
        val preview = MarketModel.profitPreview(100, 160, 20, confidence = 0.6f, jumpCount = 3)
        assertEquals(1_200L, preview.expectedCredits)
        assertTrue(preview.lowCredits < preview.expectedCredits)
        assertTrue(preview.highCredits > preview.expectedCredits)
        assertTrue(preview.errorPct > 0f)
        // Low confidence must widen the band.
        val vague = MarketModel.profitPreview(100, 160, 20, confidence = 0.2f, jumpCount = 3)
        assertTrue(vague.errorPct > preview.errorPct)
    }

    @Test
    fun testSection4DailyAllowanceScalesWithStanding() {
        assertTrue(MarketModel.dailyTradeAllowance(80, 4) > MarketModel.dailyTradeAllowance(10, 0))
        assertTrue(MarketModel.dailyTradeAllowance(0, 0) > 0)
    }

    @Test
    fun testSection4AuthoritativeValueAdmitsThereIsNoServer() {
        val value = MarketModel.authoritativeValue(9_999)
        assertEquals(9_999L, value.local)
        assertEquals(null, value.remote)
        assertEquals(Authority.NONE, value.authority)
    }

    // ------------------------------------------------------------------
    // Escrow, instalments, discovery (#350, #360, #361, #362, #369-#378)
    // ------------------------------------------------------------------

    @Test
    fun testSection4EscrowVerdicts() {
        assertEquals(EscrowVerdict.MISSING_PARTY, MarketModel.escrowVerdict(false, true, 500, 500, 1f, 24f))
        assertEquals(EscrowVerdict.MISSING_PARTY, MarketModel.escrowVerdict(true, false, 500, 500, 1f, 24f))
        assertEquals(EscrowVerdict.UNDERFUNDED, MarketModel.escrowVerdict(true, true, 100, 500, 1f, 24f))
        assertEquals(EscrowVerdict.EXPIRED, MarketModel.escrowVerdict(true, true, 500, 500, 30f, 24f))
        assertEquals(EscrowVerdict.HELD, MarketModel.escrowVerdict(true, true, 500, 500, 2f, 24f))
    }

    @Test
    fun testSection4InstalmentsAddUp() {
        val plan = MarketModel.instalmentPlan(total = 10_000, depositPct = 20, months = 4)
        assertEquals(2_000L, plan.depositCredits)
        assertTrue("financing must cost more than cash", plan.totalOwedCredits > 8_000)
        assertEquals(4, plan.months)
        assertTrue(plan.monthlyCredits * 4 >= plan.totalOwedCredits - 3)
    }

    @Test
    fun testSection4DiscoveryValueUsesRealParameters() {
        val dull = MarketModel.discoveryValue(0.4, 3_000.0, 500_000_000.0, 20.0, isFirstDiscovery = false)
        val grand = MarketModel.discoveryValue(24.0, 32_000.0, 9_000_000_000.0, 12_000.0, isFirstDiscovery = false)
        val first = MarketModel.discoveryValue(24.0, 32_000.0, 9_000_000_000.0, 12_000.0, isFirstDiscovery = true)
        assertTrue(grand > dull)
        assertTrue("first discovery must pay more", first > grand)
        assertTrue(dull >= 120L)
    }

    @Test
    fun testSection4DiscoveryIdIsStableAndDistinct() {
        val a = MarketModel.discoveryId(42L, "Kepler-9b")
        val b = MarketModel.discoveryId(42L, "Kepler-9b")
        val c = MarketModel.discoveryId(42L, "Kepler-9c")
        val d = MarketModel.discoveryId(43L, "Kepler-9b")
        assertEquals("the same find must hash the same", a, b)
        assertNotEquals(a, c)
        assertNotEquals(a, d)
        // A 64-bit id, not the 32-bit hashCode of a string.
        assertTrue(a > Int.MAX_VALUE || a < Int.MIN_VALUE)
    }

    @Test
    fun testSection4NamingRightsExpire() {
        assertFalse(MarketModel.namingRightsExpired(0, 100))
        assertTrue(MarketModel.namingRightsExpired(0, 400))
    }

    @Test
    fun testSection4ContrabandPremiumAndScanRisk() {
        assertEquals(1f, MarketModel.contrabandPremium(legalInSystem = true, securityLevel = 3), 0.0001f)
        val risky = MarketModel.contrabandPremium(legalInSystem = false, securityLevel = 5)
        val lax = MarketModel.contrabandPremium(legalInSystem = false, securityLevel = 0)
        assertTrue(risky > lax)
        assertTrue(risky >= 1.9f)
        val noCompartment = MarketModel.scanDetectionChance(4, hasSmugglingCompartment = false)
        val compartment = MarketModel.scanDetectionChance(4, hasSmugglingCompartment = true)
        assertTrue("a smuggling hold must help", compartment < noCompartment)
        assertTrue(compartment >= 0.05f)
        assertTrue(noCompartment <= 0.95f)
    }

    // ------------------------------------------------------------------
    // UI-facing book (#399, #400) and the station itself (#304)
    // ------------------------------------------------------------------

    @Test
    fun testSection4PriceBoardIsSortedAndSearchable() {
        val rows = ResourceType.entries.take(6).map { Triple(it, 90L, 110L) }
        val snapshot = MarketModel.priceListSnapshot(rows)
        assertEquals(rows.size, snapshot.size)
        assertEquals(snapshot.map { it.resource.nameEn }.sorted(), snapshot.map { it.resource.nameEn })
        assertTrue(snapshot.all { it.ask > it.bid })
    }

    @Test
    fun testSection4StationEconomyTierIsDerived() {
        fun station(spec: StationSpecialization, tier: Int) = SpaceStation(
            id = "s", nameAr = "محطة", nameEn = "Station", pos = Vec3d(0.0, 0.0, 0.0),
            specialization = spec, techTier = tier
        )
        assertEquals(5, station(StationSpecialization.HIGH_TECH, 2).economyTier)
        assertEquals(5, station(StationSpecialization.TOURISM, 2).economyTier)
        assertEquals(4, station(StationSpecialization.INDUSTRIAL, 2).economyTier)
        assertEquals(3, station(StationSpecialization.MINING_OUTPOST, 2).economyTier)
        assertEquals(2, station(StationSpecialization.AGRICULTURAL, 2).economyTier)
        val tier = station(StationSpecialization.HIGH_TECH, 3).economyTier
        assertTrue("tier must stay in the documented 1..5 range", tier in 1..5)
    }

    @Test
    fun testSection4StationWithoutStockStillQuotes() {
        val st = SpaceStation("s2", "محطة", "Station", Vec3d(0.0, 0.0, 0.0))
        assertTrue(st.stock.isEmpty())
        assertTrue(st.priceTrend(ResourceType.HYDRO_FOOD) == 0f)
    }

    @Test
    fun testSection4PriceTrendReadsHistory() {
        val st = SpaceStation("s3", "محطة", "Station", Vec3d(0.0, 0.0, 0.0))
        st.recordPrice(ResourceType.IRON, 1, 100)
        st.recordPrice(ResourceType.IRON, 2, 150)
        assertTrue("a rise must read positive", st.priceTrend(ResourceType.IRON) > 0f)
        st.recordPrice(ResourceType.IRON, 3, 75)
        assertTrue("a fall must read negative", st.priceTrend(ResourceType.IRON) < 0f)
        // History is capped at a week.
        for (day in 4..20) st.recordPrice(ResourceType.IRON, day, 100)
        assertTrue(st.priceHistory[ResourceType.IRON]!!.size <= 7)
    }

    @Test
    fun testSection4TuningSheetIsDiscoverable() {
        val sheet = MarketModel.tuningSheet().toMap()
        assertTrue(sheet.containsKey("BASE_DAILY_DEPTH_TONS"))
        assertTrue(sheet.containsKey("RESTOCK_RATE"))
        assertTrue(sheet.containsKey("SPREAD"))
        assertTrue(sheet.containsKey("MAX_CREDITS"))
        assertEquals("1200", sheet["BASE_DAILY_DEPTH_TONS"])
    }

    @Test
    fun testSection4EconStatesStillMatter() {
        // A war economy must not price identically to a normal one.
        val normal = mid(econ = SystemEconState.BOOM.priceMult)
        val war = mid(econ = SystemEconState.WAR.priceMult)
        assertNotEquals(normal, war)
        assertTrue(war > normal)
        // And the star kind enum keeps distinct shader modes rather than one branch.
        assertTrue(StarKind.BLACK_HOLE.shaderMode != StarKind.NORMAL.shaderMode)
    }
}

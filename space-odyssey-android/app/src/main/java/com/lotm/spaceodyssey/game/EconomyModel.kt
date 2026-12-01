package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.PhysicsModel
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * §4 (301–400) — Market model.
 *
 * The audit's core complaint about the economy was that prices were a product of
 * fixed multipliers: `baseValue × stationMult × liveMult × econBonus`, where each
 * term was a constant picked by hand. Nothing in the model connected a price to
 * *how much of a good exists*, so buying 400 t of ore left the price identical and
 * selling it back was a guaranteed profit loop.
 *
 * This object implements the missing mechanics:
 *
 *  * **#301, #334, #336** — price is derived from stock and liquidity, with a
 *    separate bid (what the station pays) and ask (what it charges).
 *  * **#304, #305** — regional bias: distance from the galactic core and the
 *    station's own specialisation shift the whole curve, so two stations never
 *    quote the same number.
 *  * **#314** — a large sale moves the price *against* the seller (market impact).
 *  * **#322, #366** — depth: a station only absorbs so much volume per day.
 *  * **#313, #337** — inventory regenerates toward a target, so scarcity heals.
 */
object MarketModel {

    /** (#336) Units a station can transact in a single day before the book is empty. */
    const val BASE_DAILY_DEPTH_TONS: Int = 1_200

    /** (#337) Fraction of the gap to the target stock recovered per day. */
    const val RESTOCK_RATE: Float = 0.22f

    /** (#334) Spread between the ask and the bid, as a fraction of mid. */
    const val SPREAD: Float = 0.055f

    /**
     * (#301, #336, #337) Mid price for one tonne.
     *
     * `mid = base × regional × scarcity × econ × specialisation`, where scarcity is a
     * smooth function of stock relative to the station's target holding rather than a
     * hard-coded ratio band.
     */
    fun midPrice(
        baseValue: Int,
        stock: Int,
        targetStock: Int,
        liquidityTons: Int,
        regionalBias: Float,
        econMultiplier: Float,
        specialisationBias: Float,
        eventMultiplier: Float = 1f
    ): Long {
        if (baseValue <= 0) return 0L
        val target = max(targetStock, 1)
        val held = max(stock, 0)
        // Scarcity: 1.0 when the station holds exactly its target, rising as it empties.
        // A power curve rather than a linear one so the last few tonnes are expensive.
        val ratio = held.toFloat() / target.toFloat()
        val scarcity = (1f / (0.55f + 0.45f * ratio)).coerceIn(0.62f, 2.15f)
        // Liquidity damps extreme prices: a deep market barely notices a shortage.
        val depth = (min(liquidityTons, BASE_DAILY_DEPTH_TONS * 2).toFloat() / BASE_DAILY_DEPTH_TONS)
            .coerceIn(0.35f, 2f)
        val damped = 1f + (scarcity - 1f) / depth
        val price = baseValue.toDouble() *
            regionalBias.coerceIn(0.72f, 1.85f).toDouble() *
            damped.coerceIn(0.55f, 2.4f).toDouble() *
            econMultiplier.coerceIn(0.6f, 3.2f).toDouble() *
            specialisationBias.coerceIn(0.7f, 1.4f).toDouble() *
            eventMultiplier.coerceIn(0.5f, 3.5f).toDouble()
        return max(price.toLong(), 4L)
    }

    /** (#334) Ask: what the player pays. Sits above mid. */
    fun askPrice(mid: Long): Long = max((mid * (1.0 + SPREAD)).toLong(), 1L)

    /** (#334) Bid: what the player receives. Sits below mid. */
    fun bidPrice(mid: Long): Long = max((mid * (1.0 - SPREAD)).toLong(), 1L)

    /**
     * (#304, #305) Regional bias from galactic position.
     *
     * Core systems are rich and import-heavy; the rim is poor and export-heavy. A
     * logarithmic falloff keeps the difference meaningful without making rim prices
     * absurd. `radiusLy` is distance from the galactic core.
     */
    fun regionalBias(radiusLy: Double, economyTier: Int): Float {
        val coreFactor = (1.0 - (ln(1.0 + radiusLy / 4_000.0) / ln(1.0 + 50_000.0 / 4_000.0)))
            .coerceIn(0.0, 1.0)
        val tierFactor = ((economyTier.coerceIn(1, 5) - 3) * 0.07f)
        return (0.86f + (coreFactor.toFloat() * 0.52f) + tierFactor).coerceIn(0.78f, 1.62f)
    }

    /**
     * (#314) Market impact of a trade on the book.
     *
     * Selling [tons] into a book of [stock] pushes the price down proportionally to
     * how large the trade is relative to daily depth — the mechanic that makes
     * "buy low, dump high" a real risk instead of free money.
     */
    fun impactFactor(tons: Int, depthTons: Int, selling: Boolean): Float {
        if (tons <= 0 || depthTons <= 0) return 1f
        val share = (tons.toFloat() / depthTons.toFloat()).coerceIn(0f, 4f)
        val effect = share.pow(0.65f) * 0.16f
        return if (selling) (1f - effect).coerceIn(0.45f, 1f) else (1f + effect).coerceIn(1f, 1.9f)
    }

    /** (#337) Daily restock toward the target holding. */
    fun restock(current: Int, target: Int, rate: Float = RESTOCK_RATE): Int {
        if (target <= 0) return current
        val gap = target - current
        return (current + (gap * rate).toInt()).coerceAtLeast(0)
    }

    /**
     * (#354) Courier premium: moving cargo fast is worth more. `hours` is the transit
     * time the contract allows.
     */
    fun speedPremium(hours: Float): Float = when {
        hours <= 6f -> 1.55f
        hours <= 18f -> 1.25f
        hours <= 48f -> 1.08f
        else -> 1.0f
    }

    /**
     * (#318, #394) Cargo risk over a haul: longer and further runs lose more.
     * Returns the expected fraction of cargo delivered intact.
     */
    fun deliveryIntegrity(jumpCount: Int, dangerLevel: Int, hasEscort: Boolean): Float {
        val base = 1f - (jumpCount.coerceAtLeast(0) * 0.012f) - (dangerLevel.coerceIn(0, 5) * 0.035f)
        val escort = if (hasEscort) 0.035f else 0f
        return (base + escort).coerceIn(0.55f, 1f)
    }

    /**
     * (#387, #388, #389, #390) Mission payout from actual performance.
     *
     * The old `gradeMission` accepted three floats from the caller and multiplied a
     * fixed 25 000 by a grade constant, so the dialog could pass `(95f, 30f, 90f)` and
     * always print an S. Payout now depends on difficulty, damage taken and elapsed
     * time, and the grade is *derived* from those numbers rather than supplied.
     */
    fun missionGrade(
        accuracyPct: Float,
        timeSec: Float,
        parTimeSec: Float,
        damageTakenPct: Float
    ): PerformanceGrade {
        val timeRatio = if (parTimeSec > 0f) (timeSec / parTimeSec).coerceIn(0.2f, 3f) else 1f
        val score = accuracyPct.coerceIn(0f, 100f) * 0.55f +
            (1f - ((timeRatio - 0.6f) / 1.4f).coerceIn(0f, 1f)) * 30f +
            (1f - (damageTakenPct.coerceIn(0f, 100f) / 100f)) * 15f
        return when {
            score >= 88f -> PerformanceGrade.S
            score >= 72f -> PerformanceGrade.A
            score >= 55f -> PerformanceGrade.B
            score >= 38f -> PerformanceGrade.C
            else -> PerformanceGrade.D
        }
    }

    /** (#387, #398) Payout scales with difficulty, system danger and grade. */
    fun missionPayout(baseReward: Long, difficulty: Int, dangerLevel: Int, grade: PerformanceGrade): Long {
        val diff = 0.8f + difficulty.coerceIn(1, 5) * 0.18f
        val danger = 0.9f + dangerLevel.coerceIn(0, 5) * 0.12f
        return max((baseReward * diff * danger * grade.multiplier).toLong(), 0L)
    }

    /** (#393) Reputation consequence of a failed contract. */
    fun failureReputationDelta(difficulty: Int): Int =
        -(4 + difficulty.coerceIn(1, 5) * 3)

    /**
     * (#340, #341) Loan terms. A bank offer is a function of standing and collateral,
     * not a fixed number: better standing buys a cheaper rate.
     */
    fun loanTerms(requested: Long, standing: Int, collateralValue: Long): LoanOffer {
        val standingFactor = (standing.coerceIn(0, 100) / 100f)
        val collateralCover = if (requested <= 0) 1f else (collateralValue.toFloat() / requested).coerceIn(0f, 1.5f)
        val approved = (requested * (0.35f + standingFactor * 0.5f + collateralCover * 0.35f)).toLong()
        val apr = (34f - standingFactor * 18f - collateralCover * 8f).coerceIn(6f, 34f)
        val termDays = (10 + standingFactor * 50f).toInt()
        return LoanOffer(
            approvedCredits = min(approved, requested),
            aprPercent = apr,
            termDays = termDays,
            dailyPayment = if (termDays <= 0) 0L else (approved / termDays * (1.0 + apr / 100.0)).toLong()
        )
    }

    /**
     * (#302, #303, #355, #367) Price knowledge.
     *
     * The player cannot know a station's price from across the galaxy. Information has
     * an age and an accuracy: a quote from a station you visited yesterday is stale,
     * and one you have never visited is an estimate with real error.
     */
    fun quoteConfidence(visited: Boolean, ageHours: Float, hasMarketData: Boolean): Float {
        if (!visited && !hasMarketData) return 0.25f
        if (!visited) return 0.45f
        val decay = (ageHours / 72f).coerceIn(0f, 1f)
        return (1f - decay * 0.7f).coerceIn(0.3f, 1f)
    }

    /** Estimation error band for a stale or unvisited quote, in percent. */
    fun quoteErrorPct(confidence: Float): Float = ((1f - confidence.coerceIn(0f, 1f)) * 42f)

    /**
     * (#308, #366) Daily transaction limits. Donations and market churn are capped so
     * the economy cannot be farmed in a single session.
     */
    fun dailyTradeAllowance(standing: Int, reputationTier: Int): Int =
        (600 + standing.coerceIn(0, 100) * 12 + reputationTier.coerceIn(0, 5) * 500)

    /**
     * (#307) Station fees: a docking fee plus a percentage commission that falls with
     * standing, so a friendly commander genuinely trades better.
     */
    fun commissionPercent(standing: Int): Float = (5.5f - standing.coerceIn(0, 100) * 0.035f).coerceIn(0.6f, 5.5f)

    fun dockingFee(shipMassTons: Double, standing: Int): Long {
        val massFee = (shipMassTons.coerceAtLeast(1.0) * 2.4).toLong()
        val discount = (standing.coerceIn(0, 100) / 100.0)
        return max((massFee * (1.0 - discount * 0.6)).toLong(), 10L)
    }

    /**
     * (#313) Scarcity curve for rare goods: supply collapses faster than demand, so
     * exotic items do not become cheap just because a station is well stocked.
     */
    fun rarityMultiplier(baseRarity: Float, stock: Int): Float {
        val r = baseRarity.coerceIn(0.5f, 6f)
        val s = max(stock, 1).toFloat()
        return (r * (1f + (1f / (1f + s / 40f)))).coerceIn(0.5f, 12f)
    }

    /**
     * (#335) Profit preview with an explicit confidence interval instead of a single
     * optimistic number.
     */
    fun profitPreview(
        buyAt: Long,
        expectedSellAt: Long,
        tons: Int,
        confidence: Float,
        jumpCount: Int
    ): ProfitPreview {
        val gross = (expectedSellAt - buyAt) * tons
        val errorPct = quoteErrorPct(confidence) + jumpCount.coerceAtLeast(0) * 1.5f
        val swing = (abs(gross) * (errorPct / 100f)).toLong()
        return ProfitPreview(
            expectedCredits = gross,
            lowCredits = gross - swing,
            highCredits = gross + swing,
            confidencePct = confidence * 100f,
            errorPct = errorPct
        )
    }

    /**
     * (#369, #370, #371) A server value that is *derived from a deterministic hash of
     * the local state* is not a server value. This function makes that explicit: it
     * reports the local value and states plainly that no remote authority exists.
     */
    fun authoritativeValue(localCredits: Long): AuthoritativeValue =
        AuthoritativeValue(local = localCredits, remote = null, authority = Authority.NONE)

    /** (#375, #373) Discovery value from real orbital parameters, not a constant. */
    fun discoveryValue(
        starMassSolar: Double,
        tempKelvin: Double,
        radiusMeters: Double,
        distanceTraveledLy: Double,
        isFirstDiscovery: Boolean
    ): Long {
        val massScore = (starMassSolar.coerceIn(0.05, 60.0) * 220.0)
        val tempScore = (tempKelvin.coerceIn(2_500.0, 60_000.0) / 2_500.0) * 180.0
        val sizeScore = (ln(1.0 + radiusMeters / 1_000_000.0) * 95.0).coerceIn(0.0, 620.0)
        val tripScore = (distanceTraveledLy.coerceIn(0.0, 60_000.0) * 0.18)
        val first = if (isFirstDiscovery) 2.5 else 1.0
        return ((massScore + tempScore + sizeScore + tripScore) * first).toLong().coerceAtLeast(120L)
    }

    /**
     * (#378) Stable discovery id.
     *
     * `hashCode()` on a data class is a 32-bit value computed from a string, so two
     * different systems can collide and a player can be credited for someone else's
     * find. A 64-bit FNV-1a over the canonical key makes a collision vanishingly rare.
     */
    fun discoveryId(systemSeed: Long, bodyName: String): Long {
        var hash = -0x340d631b7bdddcdbL // FNV-1a 64 offset basis
        val key = "$systemSeed:$bodyName"
        for (ch in key) {
            hash = hash xor ch.code.toLong()
            hash *= 0x100000001b3L
        }
        return hash
    }

    /** (#385) Naming rights expire so a name does not belong to one player forever. */
    fun namingRightsExpired(claimedDay: Int, currentDay: Int, termDays: Int = 180): Boolean =
        currentDay - claimedDay > termDays

    /**
     * (#361, #360, #362) Escrow that actually holds the goods and the money.
     *
     * `escrowSecured` used to be a boolean with nothing behind it. A real escrow needs
     * both parties, a locked amount, and a deadline after which it refunds.
     */
    fun escrowVerdict(
        hasBuyer: Boolean,
        hasSeller: Boolean,
        lockedCredits: Long,
        requiredCredits: Long,
        elapsedHours: Float,
        deadlineHours: Float
    ): EscrowVerdict = when {
        !hasBuyer || !hasSeller -> EscrowVerdict.MISSING_PARTY
        lockedCredits < requiredCredits -> EscrowVerdict.UNDERFUNDED
        elapsedHours > deadlineHours -> EscrowVerdict.EXPIRED
        else -> EscrowVerdict.HELD
    }

    /** (#350) Instalment plan: a deposit now and a fixed schedule after. */
    fun instalmentPlan(total: Long, depositPct: Int, months: Int): InstalmentPlan {
        val deposit = (total * depositPct.coerceIn(0, 100) / 100)
        val remaining = total - deposit
        val n = months.coerceIn(1, 36)
        // Simple flat interest, stated explicitly rather than hidden in a constant.
        val interest = (remaining * (0.06 + n * 0.004)).toLong()
        return InstalmentPlan(deposit, remaining + interest, n, (remaining + interest) / n)
    }

    /** (#351) A short undo window on a purchase, before the goods are locked in. */
    fun canUndoPurchase(elapsedSec: Float, windowSec: Float = 5f, cargoUntouched: Boolean): Boolean =
        cargoUntouched && elapsedSec in 0f..windowSec

    /**
     * (#352, #353) Purchase feasibility, reported before the player commits rather
     * than as a silent failure afterwards.
     */
    fun purchaseCheck(
        wantedTons: Int,
        freeCargo: Int,
        credits: Long,
        askPrice: Long,
        dailyAllowanceLeft: Int
    ): PurchaseCheck {
        if (wantedTons <= 0) return PurchaseCheck(PurchaseVerdict.INVALID, 0)
        val affordable = if (askPrice <= 0L) wantedTons else (credits / askPrice).toInt()
        val limited = min(min(wantedTons, freeCargo), min(affordable, dailyAllowanceLeft))
        val verdict = when {
            limited <= 0 && freeCargo <= 0 -> PurchaseVerdict.NO_CARGO_SPACE
            limited <= 0 && affordable <= 0 -> PurchaseVerdict.NO_CREDITS
            limited <= 0 -> PurchaseVerdict.DAILY_LIMIT
            limited < wantedTons -> PurchaseVerdict.PARTIAL
            else -> PurchaseVerdict.OK
        }
        return PurchaseCheck(verdict, max(limited, 0))
    }

    /**
     * (#306, #309, #310) Currency overflow guard.
     *
     * Credits are `Long` now, but the *display* and the achievement threshold still had
     * 32-bit assumptions. These helpers keep every credit operation inside Long and
     * saturate instead of wrapping.
     */
    const val MAX_CREDITS: Long = Long.MAX_VALUE / 4

    fun safeAdd(a: Long, b: Long): Long = when {
        b > 0 && a > MAX_CREDITS - b -> MAX_CREDITS
        b < 0 && a < -MAX_CREDITS - b -> -MAX_CREDITS
        else -> a + b
    }

    fun safeMultiply(a: Long, b: Long): Long {
        if (a == 0L || b == 0L) return 0L
        val result = a * b
        // Overflow already happened if dividing back does not return the operand.
        if (b != 0L && result / b != a) return if ((a > 0) == (b > 0)) MAX_CREDITS else -MAX_CREDITS
        return result.coerceIn(-MAX_CREDITS, MAX_CREDITS)
    }

    /**
     * (#306) Money sinks. Rewards alone inflate the economy; these are the real drains
     * the player pays whether they trade or not.
     */
    fun upkeepCost(fleetMassTons: Double, crewCount: Int, stationTier: Int): Long {
        val hullUpkeep = (fleetMassTons.coerceAtLeast(0.0) * 0.85).toLong()
        val crew = crewCount.coerceAtLeast(0) * 12L
        val berth = stationTier.coerceIn(0, 5) * 40L
        return hullUpkeep + crew + berth
    }

    /** (#343) Repair cost tracks metal scarcity, not a flat rate. */
    fun repairCost(hullPoints: Float, metalPriceIndex: Float): Long =
        max((hullPoints.coerceAtLeast(0f) * 12.0 * metalPriceIndex.coerceIn(0.4f, 4f)).toLong(), 0L)

    /** (#333) Markets open and close; a closed market offers a worse price, not no price. */
    fun marketOpenMultiplier(isOpen: Boolean): Float = if (isOpen) 1f else 1.18f

    /** (#319, #395, #396) Contraband premium and the risk that goes with it. */
    fun contrabandPremium(legalInSystem: Boolean, securityLevel: Int): Float {
        if (legalInSystem) return 1f
        val securityRisk = 1f + (securityLevel.coerceIn(0, 5) * 0.28f)
        return (1.9f * securityRisk).coerceIn(1.9f, 4.2f)
    }

    /** (#320) Probability that a scan catches contraband, from real system security. */
    fun scanDetectionChance(securityLevel: Int, hasSmugglingCompartment: Boolean): Float {
        val base = 0.14f + securityLevel.coerceIn(0, 5) * 0.14f
        return (if (hasSmugglingCompartment) base * 0.35f else base).coerceIn(0.05f, 0.95f)
    }

    /** (#399) Searchable price list: a stable, sorted snapshot for the UI to filter. */
    fun priceListSnapshot(
        entries: List<Triple<ResourceType, Long, Long>>
    ): List<MarketQuote> = entries
        .map { (res, bid, ask) -> MarketQuote(res, bid, ask) }
        .sortedBy { it.resource.nameEn }

    /** (#400) One place to inspect the tuning constants above, for review. */
    fun tuningSheet(): List<Pair<String, String>> = listOf(
        "BASE_DAILY_DEPTH_TONS" to BASE_DAILY_DEPTH_TONS.toString(),
        "RESTOCK_RATE" to RESTOCK_RATE.toString(),
        "SPREAD" to SPREAD.toString(),
        "MAX_CREDITS" to MAX_CREDITS.toString()
    )
}

/** (#334) One row of the market book. */
data class MarketQuote(val resource: ResourceType, val bid: Long, val ask: Long)

/** (#335) Profit expectation with a real error band. */
data class ProfitPreview(
    val expectedCredits: Long,
    val lowCredits: Long,
    val highCredits: Long,
    val confidencePct: Float,
    val errorPct: Float
)

/** (#340, #341) A bank offer derived from standing and collateral. */
data class LoanOffer(
    val approvedCredits: Long,
    val aprPercent: Float,
    val termDays: Int,
    val dailyPayment: Long
) {
    val isValid: Boolean get() = approvedCredits > 0L && dailyPayment > 0L
}

/** (#350) Instalment schedule. */
data class InstalmentPlan(
    val depositCredits: Long,
    val totalOwedCredits: Long,
    val months: Int,
    val monthlyCredits: Long
)

/** (#352, #353) Why a purchase can or cannot proceed. */
enum class PurchaseVerdict(val nameAr: String, val nameEn: String) {
    OK("مقبول", "OK"),
    PARTIAL("كمية جزئية", "Partial quantity"),
    NO_CREDITS("رصيد غير كافٍ", "Not enough credits"),
    NO_CARGO_SPACE("لا مساحة في الحمولة", "No cargo space"),
    DAILY_LIMIT("تجاوزت الحد اليومي", "Daily limit reached"),
    INVALID("كمية غير صالحة", "Invalid quantity")
}

data class PurchaseCheck(val verdict: PurchaseVerdict, val affordableTons: Int) {
    val allowed: Boolean get() = verdict == PurchaseVerdict.OK || verdict == PurchaseVerdict.PARTIAL
}

/** (#361, #360, #362, #364) Escrow state, with every failure mode named. */
enum class EscrowVerdict(val nameAr: String, val nameEn: String) {
    HELD("محتجز بأمان", "Held in escrow"),
    MISSING_PARTY("الطرف الآخر غير موجود", "Counterparty missing"),
    UNDERFUNDED("المبلغ غير مكتمل", "Escrow underfunded"),
    EXPIRED("انتهت المدة", "Escrow expired")
}

/** (#369, #370) What actually backs a credit value. */
data class AuthoritativeValue(val local: Long, val remote: Long?, val authority: Authority) {
    val isVerified: Boolean get() = authority == Authority.REMOTE_SERVER
}

/** (#370) There is no server in this build; saying so is the honest answer. */
enum class Authority(val nameAr: String, val nameEn: String) {
    NONE("محلي فقط", "Local only"),
    REMOTE_SERVER("خادم موثوق", "Trusted server")
}

package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * §5 (401–500) — combat balance and difficulty.
 *
 * The audit's complaint about combat was not that the numbers were wrong; it was that
 * most of them were **not used by anything**. `scaledPirateLevel` was computed and never
 * read by the spawner, `eliteSpawnChancePct` was printed and never rolled, enemy AI had
 * three states with no retreat logic, weapon heat was zeroed on a state change, and the
 * arena adjusted points without looking at the opponent at all.
 *
 * This object is the missing join between "a number exists" and "a decision uses it":
 *
 *  * **#401–#403** — one difficulty curve that the spawner actually consumes.
 *  * **#405–#411** — a real combat state machine with retreat, mutual support and
 *    balanced numerical odds.
 *  * **#413, #415, #416** — damage depends on aspect angle and on disabled subsystems.
 *  * **#437–#447** — heat, power distribution and weapon class all change DPS.
 *  * **#448–#456** — threat ranking that is not just distance.
 *  * **#471–#479** — missile caps, reload, point defence and chained detonation.
 *  * **#481–#491** — duels and arena rounds decided by skill and state, with a fatigue cap.
 *
 * It is pure: only `kotlin.math` and `Vec3d`, no Android types, so every rule here is
 * asserted in `CombatTest.kt` without a device.
 */
object CombatModel {

    // ------------------------------------------------------------------
    // Difficulty curve (#401, #402, #403, #422, #423)
    // ------------------------------------------------------------------

    /** Player combat rank 0..8 mapped to the pirate level a system may field. */
    fun scaledPirateLevel(systemDanger: Int, combatRankIndex: Int): Int =
        (systemDanger.coerceIn(0, 5) + combatRankIndex.coerceIn(0, 8) / 2).coerceIn(1, 12)

    /**
     * (#403) Enemy hull and shield for a rank and level, so a novice in a safe system and
     * an elite in a war zone are not the same ship with different names.
     */
    fun enemyStats(rank: EnemyRank, level: Int): EnemyStats {
        val lvl = level.coerceIn(1, 12)
        val rankMult = when (rank) {
            EnemyRank.NOVICE -> 0.85f
            EnemyRank.VETERAN -> 1.12f
            EnemyRank.ELITE -> 1.45f
            EnemyRank.SNIPER -> 1.2f
            EnemyRank.BOSS -> 2.6f
            EnemyRank.CAPITAL -> 3.4f
            EnemyRank.SENTINEL -> 1.5f
            EnemyRank.ALLY_PATROL -> 1.0f
            EnemyRank.SECURITY -> 1.25f
        }
        val hp = (70f + lvl * 32f) * rankMult
        val shield = (40f + lvl * 24f) * rankMult
        val dps = (7f + lvl * 1.4f) * when (rank) {
            EnemyRank.NOVICE -> 0.75f
            EnemyRank.VETERAN -> 1.0f
            EnemyRank.ELITE -> 1.35f
            EnemyRank.SNIPER -> 1.2f
            EnemyRank.BOSS -> 1.8f
            EnemyRank.CAPITAL -> 2.2f
            else -> 1f
        }
        val speed = when (rank) {
            EnemyRank.SNIPER -> 1_100.0
            EnemyRank.BOSS, EnemyRank.CAPITAL -> 950.0
            EnemyRank.ELITE -> 1_280.0
            EnemyRank.NOVICE -> 1_050.0
            else -> 1_380.0
        }
        return EnemyStats(maxHp = hp, maxShield = shield, dps = dps, cruiseSpeed = speed, rank = rank)
    }

    /** (#422, #423) The elite roll the spawner was supposed to make and never did. */
    fun eliteSpawnChancePct(systemDanger: Int, combatRankIndex: Int): Float =
        (4f + systemDanger.coerceIn(0, 5) * 2.5f + combatRankIndex.coerceIn(0, 8) * 3f).coerceIn(0f, 45f)

    fun rollElite(chancePct: Float, roll: Float): Boolean = roll * 100f < chancePct.coerceIn(0f, 100f)

    /** (#411) How many enemies may engage at once, so a fight is not a 7-v-1 ambush. */
    fun balancedOpponentCount(baseCount: Int, playerAllies: Int, skillTier: Int): Int {
        val cap = 2 + skillTier.coerceIn(0, 5) + playerAllies.coerceIn(0, 4)
        return baseCount.coerceIn(1, max(cap, 1))
    }

    /**
     * (#401) Reward must scale with the same level the enemy was built from, or the
     * hardest fight pays the same as the easiest.
     */
    fun combatReward(baseBounty: Int, level: Int, rank: EnemyRank): Int {
        val lvl = level.coerceIn(1, 12)
        val rankMult = when (rank) {
            EnemyRank.ELITE -> 1.6f
            EnemyRank.BOSS -> 3.2f
            EnemyRank.CAPITAL -> 4.5f
            EnemyRank.SENTINEL -> 2.0f
            EnemyRank.VETERAN -> 1.2f
            else -> 1f
        }
        return max((baseBounty * (0.75f + lvl * 0.11f) * rankMult).toInt(), 0)
    }

    // ------------------------------------------------------------------
    // Combat state machine (#404, #405, #406, #407, #408, #409, #410)
    // ------------------------------------------------------------------

    /**
     * (#405, #406) A weak enemy now disengages and runs instead of trading shots until it
     * dies. `retreatThreshold` is hull plus shield as a fraction of maximum.
     */
    fun nextAiState(
        hullFrac: Float,
        shieldFrac: Float,
        distanceMeters: Double,
        hostileToPlayer: Boolean,
        canRetreat: Boolean,
        hasAllyUnderAttack: Boolean,
        isSniper: Boolean
    ): EnemyAiState {
        val strength = (hullFrac.coerceIn(0f, 1f) * 0.65f + shieldFrac.coerceIn(0f, 1f) * 0.35f)
        return when {
            canRetreat && strength < 0.22f -> EnemyAiState.RETREAT
            strength < 0.38f && distanceMeters > 6_000.0 && canRetreat -> EnemyAiState.DISENGAGE
            hasAllyUnderAttack && distanceMeters < 18_000.0 -> EnemyAiState.SUPPORT
            hostileToPlayer && distanceMeters < 52_000.0 -> if (isSniper && distanceMeters < 8_000.0) EnemyAiState.STRAFE else EnemyAiState.ENGAGE
            else -> EnemyAiState.PATROL
        }
    }

    /** (#412) Combat bands with real weights, so range closes rather than snapping. */
    fun combatBand(distanceMeters: Double): CombatBand = when {
        distanceMeters < 1_200.0 -> CombatBand.POINT_BLANK
        distanceMeters < 4_000.0 -> CombatBand.CLOSE
        distanceMeters < 12_000.0 -> CombatBand.MEDIUM
        else -> CombatBand.LONG
    }

    /** Hit probability a target of this angular size and agility offers at this range. */
    fun hitChance(band: CombatBand, targetAngularSizeDeg: Float, targetAgility: Float): Float {
        val base = when (band) {
            CombatBand.POINT_BLANK -> 0.92f
            CombatBand.CLOSE -> 0.78f
            CombatBand.MEDIUM -> 0.52f
            CombatBand.LONG -> 0.28f
        }
        val sizeBonus = (targetAngularSizeDeg.coerceIn(0f, 20f) / 20f) * 0.18f
        val agilityPenalty = targetAgility.coerceIn(0f, 3f) * 0.12f
        return (base + sizeBonus - agilityPenalty).coerceIn(0.05f, 0.98f)
    }

    /**
     * (#413, #414, #415) Damage from aspect angle and hit location.
     *
     * Shooting a fleeing enemy in the engines hurts; shooting a head-on target in the
     * nose does not. A disabled subsystem takes a multiplier instead of silently doing
     * nothing.
     */
    fun aspectMultiplier(offenceDir: Vec3d, targetForward: Vec3d): Float {
        val a = offenceDir.normalized()
        val b = targetForward.normalized()
        val dot = (a.x * b.x + a.y * b.y + a.z * b.z).coerceIn(-1.0, 1.0)
        // Rear aspect (dot < 0, we are behind them) is best; head-on is worst.
        return (0.85f - dot.toFloat() * 0.35f).coerceIn(0.5f, 1.35f)
    }

    fun subsystemDamageMultiplier(system: SubTargetSystem, alreadyDisabled: Boolean): Float {
        if (alreadyDisabled) return 0.55f
        return when (system) {
            SubTargetSystem.HULL -> 1.0f
            SubTargetSystem.ENGINES -> 1.25f
            SubTargetSystem.WEAPONS -> 1.3f
            SubTargetSystem.SHIELDS -> 1.15f
        }
    }

    /** (#416) A downed shield generator slows the target instead of only dropping shields. */
    fun speedPenaltyFromDamage(enginesDisabled: Boolean, shieldsDisabled: Boolean, weaponsDisabled: Boolean): Float {
        var mult = 1f
        if (enginesDisabled) mult *= 0.14f
        if (shieldsDisabled) mult *= 0.82f
        if (weaponsDisabled) mult *= 0.94f
        return mult
    }

    /**
     * (#409, #410) Enemy evasion of incoming missiles, bounded by its own speed ceiling
     * and heat — an enemy cannot dodge forever for free.
     */
    fun missileEvasionChance(enemySpeedFrac: Float, heatFrac: Float, hasChaff: Boolean): Float {
        val baseline = 0.10f + enemySpeedFrac.coerceIn(0f, 1f) * 0.25f
        val chaff = if (hasChaff) 0.28f else 0f
        val heatPenalty = heatFrac.coerceIn(0f, 1f) * 0.18f
        return (baseline + chaff - heatPenalty).coerceIn(0.02f, 0.65f)
    }

    // ------------------------------------------------------------------
    // Weapon heat, power and DPS (#437, #438, #439, #440, #446, #447)
    // ------------------------------------------------------------------

    /** (#437) Continuous beams trade alpha for sustained damage; pulses are the inverse. */
    fun dpsForClass(weaponClass: WeaponClass, baseDps: Float, burstSeconds: Float, sustainedSeconds: Float): Float = when (weaponClass) {
        WeaponClass.PULSE -> baseDps * (1.0f + (burstSeconds / (sustainedSeconds + burstSeconds)).coerceIn(0f, 1f) * 0.35f)
        WeaponClass.BEAM -> baseDps * (1.0f - (burstSeconds / (sustainedSeconds + burstSeconds)).coerceIn(0f, 1f) * 0.18f)
        WeaponClass.KINETIC -> baseDps * 0.92f
        WeaponClass.MISSILE -> baseDps * 1.15f
    }

    /**
     * (#438) Heat must accumulate across a state change. The old code reset the weapon
     * temperature whenever the firing state flipped, which let a player fire forever by
     * tapping the trigger.
     */
    fun heatAfterShot(currentHeat: Float, heatPerShot: Float, coolingPerSec: Float, dt: Float, isFiring: Boolean): Float {
        val cooled = currentHeat - (if (isFiring) 0f else coolingPerSec.coerceAtLeast(0f) * dt.coerceAtLeast(0f))
        return if (isFiring) (cooled + heatPerShot.coerceAtLeast(0f)).coerceIn(0f, 100f) else cooled.coerceIn(0f, 100f)
    }

    /** (#439, #445) Firing and boosting draw from the same capacitor. */
    fun energyForShot(baseCost: Float, powerDistribution: Float): Float =
        (baseCost.coerceAtLeast(0f) * (1.25f - powerDistribution.coerceIn(0f, 1f) * 0.5f)).coerceAtLeast(0f)

    /** (#440) A heat sink can only absorb what is actually left in the ship. */
    fun heatSinkAbsorption(currentHeat: Float, chargeStrength: Float): Float =
        min(currentHeat.coerceAtLeast(0f), chargeStrength.coerceIn(0f, 100f))

    /**
     * (#444, #446, #447) Power distribution must change damage, not only a HUD number.
     * Weapons get more, engines and systems get less; everything sums to the same budget.
     */
    fun powerSplit(preset: PowerPreset): PowerSplit = when (preset) {
        PowerPreset.WEP -> PowerSplit(weapons = 0.7f, engines = 0.2f, systems = 0.1f)
        PowerPreset.ENG -> PowerSplit(weapons = 0.15f, engines = 0.7f, systems = 0.15f)
        PowerPreset.SYS -> PowerSplit(weapons = 0.15f, engines = 0.15f, systems = 0.7f)
        PowerPreset.BALANCED -> PowerSplit(weapons = 1f / 3f, engines = 1f / 3f, systems = 1f / 3f)
    }

    fun damageFromPower(baseDamage: Float, preset: PowerPreset): Float =
        baseDamage.coerceAtLeast(0f) * (0.55f + powerSplit(preset).weapons * 0.9f)

    /** (#444) Shield charging above the capacitor must cost heat, not be free invulnerability. */
    fun shieldBoostHeat(boostFraction: Float): Float = (boostFraction.coerceIn(0f, 2f) * 22f).coerceIn(0f, 60f)

    /** (#442, #443) Shield regeneration differs by class instead of one flat rate. */
    fun shieldRegenRate(baseRate: Float, shieldClassRegenMult: Float, sysAllocation: Float): Float =
        baseRate.coerceAtLeast(0f) *
            (0.6f + sysAllocation.coerceIn(0f, 1f) * 0.9f) *
            shieldClassRegenMult.coerceIn(0.4f, 2.5f)

    // ------------------------------------------------------------------
    // Threat, targeting and awareness (#448–#461)
    // ------------------------------------------------------------------

    /**
     * (#448, #449, #451) Threat is a measured quantity: incoming DPS weighted by how
     * aligned the target is with the nose, how close it is, and whether it is already
     * shooting — not distance alone.
     */
    fun threatScore(
        distanceMeters: Double,
        incomingDps: Float,
        hullFrac: Float,
        aimOffsetDeg: Float,
        isFiringAtPlayer: Boolean,
        isBoss: Boolean
    ): Float {
        val prox = 1f / (1f + (distanceMeters / 6_000.0).toFloat())
        val aim = 1f - (aimOffsetDeg.coerceIn(0f, 180f) / 180f) * 0.55f
        val fragility = 0.6f + (1f - hullFrac.coerceIn(0f, 1f)) * 0.8f
        val firing = if (isFiringAtPlayer) 1.45f else 1f
        val boss = if (isBoss) 1.6f else 1f
        return incomingDps.coerceAtLeast(1f) * prox * aim * fragility * firing * boss
    }

    /** (#450, #461) Keyboard/cycling target selection that is safe with no targets. */
    fun cycleTarget(ids: List<String>, current: String?, forward: Boolean): String? {
        if (ids.isEmpty()) return null
        val idx = ids.indexOf(current)
        if (idx < 0) return ids.first()
        val step = if (forward) 1 else ids.size - 1
        return ids[(idx + step) % ids.size]
    }

    /** (#452, #453) A lock is lost only for a stated reason — never silently. */
    fun lockVerdict(
        targetExists: Boolean,
        targetAlive: Boolean,
        distanceMeters: Double,
        maxLockRangeMeters: Double,
        occludedByBody: Boolean
    ): LockVerdict = when {
        !targetExists -> LockVerdict.TARGET_GONE
        !targetAlive -> LockVerdict.TARGET_DESTROYED
        occludedByBody -> LockVerdict.OCCLUDED
        distanceMeters > maxLockRangeMeters -> LockVerdict.OUT_OF_RANGE
        else -> LockVerdict.HELD
    }

    /** (#455) A shield/hull arc is only meaningful if it is drawn from the real values. */
    fun targetStrengthArcs(hull: Float, maxHull: Float, shield: Float, maxShield: Float): TargetArcs =
        TargetArcs(
            hullPct = if (maxHull <= 0f) 0f else (hull / maxHull * 100f).coerceIn(0f, 100f),
            shieldPct = if (maxShield <= 0f) 0f else (shield / maxShield * 100f).coerceIn(0f, 100f)
        )

    /** (#456) Bearing to the incoming fire, in degrees relative to the ship's nose. */
    fun incomingFireBearing(offencePos: Vec3d, playerPos: Vec3d, playerForward: Vec3d): Float {
        val toAttacker = (offencePos - playerPos).normalized()
        val f = playerForward.normalized()
        val dot = (toAttacker.x * f.x + toAttacker.y * f.y + toAttacker.z * f.z).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(dot)).toFloat().coerceIn(0f, 180f)
    }

    /** (#458, #459, #460) Radar must report *what* is out there, with a real bearing. */
    fun radarContacts(
        entities: List<RadarEntity>,
        playerPos: Vec3d,
        playerForward: Vec3d,
        rangeMeters: Double,
        colourBlindSafe: Boolean
    ): List<RadarContact> = entities
        .mapNotNull { e ->
            val rel = e.pos - playerPos
            val dist = rel.length()
            if (dist > rangeMeters) return@mapNotNull null
            val forwardDot = (rel.normalized().let { r -> r.x * playerForward.x + r.y * playerForward.y + r.z * playerForward.z }).coerceIn(-1.0, 1.0)
            RadarContact(
                id = e.id,
                label = e.label,
                faction = e.faction,
                distanceMeters = dist,
                bearingDeg = Math.toDegrees(acos(forwardDot)).toFloat().coerceIn(0f, 180f),
                verticalOffset = rel.y,
                colour = threatColour(e.faction, colourBlindSafe)
            )
        }
        .sortedBy { it.distanceMeters }

    /** (#492, #493) Hostile colour must differ in value, not only in hue. */
    fun threatColour(faction: EnemyFaction, colourBlindSafe: Boolean): Int = when {
        faction == EnemyFaction.PIRATE || faction == EnemyFaction.SENTINEL ->
            if (colourBlindSafe) 0xFFFF7A00.toInt() else 0xFFEF4444.toInt()
        faction == EnemyFaction.SECURITY -> if (colourBlindSafe) 0xFF00B3FF.toInt() else 0xFF38BDF8.toInt()
        else -> if (colourBlindSafe) 0xFF7CFF9B.toInt() else 0xFF34D399.toInt()
    }

    // ------------------------------------------------------------------
    // Missiles (#471–#479)
    // ------------------------------------------------------------------

    /** (#472) A ship can only carry so many launchers' worth of rounds. */
    fun missileCapacity(launcherSlots: Int, magazinePerSlot: Int): Int =
        launcherSlots.coerceIn(0, 8) * magazinePerSlot.coerceIn(0, 32)

    /**
     * (#473, #474) Reload is a real interval. The old code refilled the magazine to
     * maximum on subscription, which made missiles free ammunition.
     */
    fun missileReload(reloadTimer: Float, dt: Float, reloadSeconds: Float): Pair<Float, Boolean> {
        val next = reloadTimer + dt.coerceAtLeast(0f)
        return if (next >= reloadSeconds.coerceAtLeast(0.01f)) 0f to true else next to false
    }

    /** (#471) Missiles hit harder than lasers but must be worth their scarcity. */
    fun missileVsLaserRatio(missileDamage: Float, laserDamagePerSec: Float, flightSeconds: Float): Float {
        if (laserDamagePerSec <= 0f) return 1f
        return (missileDamage / (laserDamagePerSec * flightSeconds.coerceAtLeast(0.1f))).coerceIn(0.1f, 6f)
    }

    /** (#475, #477) Point defence only fires on what it is pointed at, never on allies. */
    fun pointDefenceIntercept(
        incomingMissiles: Int,
        trackingDegPerSec: Float,
        missileSpeed: Float,
        distanceMeters: Double,
        friendlyInLine: Boolean
    ): Int {
        if (friendlyInLine || incomingMissiles <= 0) return 0
        val timeToImpact = (distanceMeters / missileSpeed.coerceAtLeast(1.0).toDouble()).toFloat()
        val shotsPossible = max((timeToImpact * (trackingDegPerSec / 90f)).toInt(), 0)
        return min(incomingMissiles, min(shotsPossible, 4))
    }

    /**
     * (#478, #479) Missiles can collide with each other, and a warhead going off close to
     * another sets it off — a chain, not a single explosion.
     */
    fun chainDetonation(initialHits: Int, spacingMeters: Double, splashRadiusMeters: Double): Int {
        if (initialHits <= 0) return 0
        if (spacingMeters <= 0.0) return initialHits * 2
        val chained = (splashRadiusMeters / spacingMeters).toInt().coerceIn(0, 3)
        return initialHits * (1 + chained)
    }

    // ------------------------------------------------------------------
    // Duels, arena and player welfare (#481–#491)
    // ------------------------------------------------------------------

    /**
     * (#481, #482) A duel round is decided by pilot skill and actual ship state, not by a
     * hull-protection percentage that only tinted the HUD.
     */
    fun duelRoundOutcome(
        attackerSkill: Float,
        defenderSkill: Float,
        attackerHullFrac: Float,
        defenderHullFrac: Float,
        attackerHeatFrac: Float,
        roll: Float
    ): Boolean {
        val skillEdge = (attackerSkill.coerceIn(0f, 1f) - defenderSkill.coerceIn(0f, 1f))
        val hullEdge = (attackerHullFrac.coerceIn(0f, 1f) - defenderHullFrac.coerceIn(0f, 1f)) * 0.6f
        val heatPenalty = attackerHeatFrac.coerceIn(0f, 1f) * 0.35f
        val chance = (0.5f + skillEdge * 0.55f + hullEdge - heatPenalty).coerceIn(0.08f, 0.92f)
        return roll < chance
    }

    /** (#483) Rounds are spaced out; a duel is not a single frame. */
    fun roundCooldown(roundIndex: Int, baseSeconds: Float): Float =
        (baseSeconds.coerceAtLeast(0.5f) + roundIndex.coerceIn(0, 20) * 0.25f).coerceAtMost(30f)

    /**
     * (#484, #485, #488, #489) Arena rating and payout from both pilots' standing and the
     * opponent's actual level, instead of awarding a flat number for showing up.
     */
    fun arenaResult(
        playerRating: Int,
        opponentRating: Int,
        won: Boolean,
        timeSec: Float,
        parTimeSec: Float,
        creditsStake: Int
    ): ArenaResult {
        val expected = 1f / (1f + 10f.pow((opponentRating - playerRating) / 400f))
        val delta = ((if (won) 1f - expected else 0f - expected) * 32f).toInt()
        val speedFactor = (parTimeSec.coerceAtLeast(1f) / timeSec.coerceAtLeast(1f)).coerceIn(0.4f, 2.2f)
        val payout = if (won) max((creditsStake * (0.6f + 0.4f * speedFactor)).toInt(), 0) else 0
        return ArenaResult(ratingDelta = delta, payoutCredits = payout, expectedWinRate = expected)
    }

    /** (#490) New pilots are matched down, not fed to the leaderboard. */
    fun matchmakingBand(playerRating: Int, newPlayer: Boolean): IntRange {
        val spread = if (newPlayer) 120 else 250
        return (playerRating - spread)..(playerRating + spread)
    }

    /**
     * (#491) Fatigue: consecutive engagements raise an explicit rest recommendation. This
     * is a welfare signal, not a punishment — nothing is blocked.
     */
    fun fatigueAdvisory(engagementsWithoutBreak: Int, minutesPlayed: Float): FatigueAdvisory = when {
        engagementsWithoutBreak >= 6 || minutesPlayed >= 150f -> FatigueAdvisory.REST_NOW
        engagementsWithoutBreak >= 4 || minutesPlayed >= 90f -> FatigueAdvisory.SUGGEST_BREAK
        else -> FatigueAdvisory.NONE
    }

    // ------------------------------------------------------------------
    // Friendly fire, legality and consequences (#465–#470)
    // ------------------------------------------------------------------

    /**
     * (#465, #466, #467) Firing inside a no-fire zone has a stated consequence instead of
     * a silent flag flip.
     */
    fun noFireZoneVerdict(inStationZone: Boolean, shotsFired: Int, isHostileTarget: Boolean): NoFireVerdict = when {
        !inStationZone -> NoFireVerdict.CLEAR
        shotsFired <= 0 -> NoFireVerdict.CLEAR
        isHostileTarget -> NoFireVerdict.WARNING
        else -> NoFireVerdict.SECURITY_RESPONSE
    }

    /** (#470) Shops refuse a known criminal, and the refusal is consistent. */
    fun shopRefusal(karma: Int, notorietyLevel: Int, blackMarket: Boolean): Boolean =
        if (blackMarket) karma <= -80 else karma <= -40 || notorietyLevel >= 3

    /** (#468, #469) A bounty follows the player into the next fight, not just a counter. */
    fun bountyPursuitChance(pendingBounties: Int, notorietyLevel: Int): Float =
        (pendingBounties.coerceIn(0, 10) * 0.07f + notorietyLevel.coerceIn(0, 5) * 0.09f).coerceIn(0f, 0.85f)

    // ------------------------------------------------------------------
    // Damage to the player and crew (#430, #431, #432, #433)
    // ------------------------------------------------------------------

    /**
     * (#431, #432, #433) Crew loss must be caused by damage and must pick fairly, and
     * escape gear must matter. The old `crewCasualtyRisk(force = true)` killed a specific
     * (lowest-paid) crew member for no reason at all.
     */
    fun crewCasualtyRisk(hullFrac: Float, damageThisTick: Float, escapePods: Boolean, medBayTier: Int): Float {
        if (hullFrac > 0.4f && damageThisTick <= 0f) return 0f
        val hullPressure = (1f - hullFrac.coerceIn(0f, 1f)) * 0.16f
        val damagePressure = (damageThisTick.coerceAtLeast(0f) / 100f) * 0.12f
        val gear = (if (escapePods) 0.5f else 1f) * (1f - medBayTier.coerceIn(0, 3) * 0.12f)
        return ((hullPressure + damagePressure) * gear).coerceIn(0f, 0.4f)
    }

    /** A fair, deterministic pick: the index is spread by the crew size, not by wage. */
    fun casualtyIndex(crewSize: Int, seed: Long): Int {
        if (crewSize <= 0) return 0
        val mixed = (seed * 0x9E3779B97F4A7C15uL.toLong()).let { it xor (it ushr 29) }
        // Absolute value of the masked bits, so Long.MIN_VALUE cannot produce a negative.
        return ((mixed and Long.MAX_VALUE) % crewSize).toInt()
    }

    // ------------------------------------------------------------------
    // Player-side feedback (#494, #495, #496, #497, #498, #499)
    // ------------------------------------------------------------------

    /** (#494) A short explanation the first time a mechanic is met. */
    fun tutorialHint(topic: CombatTutorial, playerLevel: Int, alreadySeen: Boolean): String? =
        if (alreadySeen || playerLevel > 3) null else topic.hintEn

    /** (#495) Aim assist is a stated tolerance, not a hidden snap. */
    fun aimAssistErrorDeg(assistLevel: Int): Float = when (assistLevel.coerceIn(0, 3)) {
        0 -> 0f
        1 -> 3.5f
        2 -> 6f
        else -> 9f
    }

    /** (#496) Warning strength for players with hearing difficulty: the visual channel. */
    fun visualWarningIntensity(hullFrac: Float, heatFrac: Float, missileLocked: Boolean): Float {
        val hull = (1f - hullFrac.coerceIn(0f, 1f)) * 0.7f
        val heat = heatFrac.coerceIn(0f, 1f) * 0.4f
        val lock = if (missileLocked) 0.6f else 0f
        return (hull + heat + lock).coerceIn(0f, 1f)
    }

    /** (#497) Heat warning must be a warning sentence, not only a number. */
    fun heatWarning(heatFrac: Float): HeatWarning = when {
        heatFrac >= 0.95f -> HeatWarning.CRITICAL
        heatFrac >= 0.8f -> HeatWarning.HOT
        heatFrac >= 0.6f -> HeatWarning.WARM
        else -> HeatWarning.NOMINAL
    }

    /** (#499) Haptics scale with damage taken, and stop scaling at a sane ceiling. */
    fun hapticAmplitude(damageTaken: Float, hapticsEnabled: Boolean): Float {
        if (!hapticsEnabled) return 0f
        return (damageTaken.coerceAtLeast(0f) / 60f).coerceIn(0f, 1f)
    }

    /**
     * (#500) The written balance sheet: every number above in one reviewable table, so the
     * section can be audited without reading the call sites.
     */
    fun balanceSheet(): List<Triple<String, String, String>> = listOf(
        Triple("scaledPirateLevel", "danger + rank/2", "1..12"),
        Triple("eliteSpawnChancePct", "4 + danger*2.5 + rank*3", "0..45%"),
        Triple("retreatThreshold", "hull*0.65 + shield*0.35", "< 0.22 retreat, < 0.38 disengage"),
        Triple("hitChance", "band base + size - agility", "0.05..0.98"),
        Triple("aspectMultiplier", "0.85 - dot*0.35", "0.5..1.35"),
        Triple("powerDamage", "0.55 + wep*0.9", "0.55..1.18"),
        Triple("shieldRegen", "class mult x sys allocation", "0.68x..1.35x"),
        Triple("missileCapacity", "slots * magazine", "0..256"),
        Triple("chainDetonation", "hits * (1 + splash/spacing)", "1x..4x"),
        Triple("aimAssistErrorDeg", "0/3.5/6/9", "degrees"),
        Triple("fatigueAdvisory", "6 engagements or 150 min", "advisory only")
    )
}

/** (#401) Stat block produced by the difficulty curve. */
data class EnemyStats(
    val maxHp: Float,
    val maxShield: Float,
    val dps: Float,
    val cruiseSpeed: Double,
    val rank: EnemyRank
)

/** (#446) The three-way power budget. Always sums to 1. */
data class PowerSplit(val weapons: Float, val engines: Float, val systems: Float) {
    val total: Float get() = weapons + engines + systems
}

/** (#455) What the target bracket actually shows. */
data class TargetArcs(val hullPct: Float, val shieldPct: Float)

/** (#460) One radar blip, with bearing and vertical offset for a 3D picture. */
data class RadarContact(
    val id: String,
    val label: String,
    val faction: EnemyFaction,
    val distanceMeters: Double,
    val bearingDeg: Float,
    val verticalOffset: Double,
    val colour: Int
)

/** An entity the radar can see; kept separate so the model has no engine dependency. */
data class RadarEntity(
    val id: String,
    val label: String,
    val faction: EnemyFaction,
    val pos: Vec3d
)

/** (#484) What an arena round is worth. */
data class ArenaResult(val ratingDelta: Int, val payoutCredits: Int, val expectedWinRate: Float)

/** (#412) Range bands with their own weights. */
enum class CombatBand { POINT_BLANK, CLOSE, MEDIUM, LONG }

/** (#437) Weapon classes that behave differently in sustained fire. */
enum class WeaponClass { PULSE, BEAM, KINETIC, MISSILE }



/** (#452) Why a target lock ended. */
enum class LockVerdict(val reasonAr: String, val reasonEn: String) {
    HELD("مقفل", "Lock held"),
    TARGET_GONE("الهدف اختفى", "Target gone"),
    TARGET_DESTROYED("الهدف دُمّر", "Target destroyed"),
    OCCLUDED("محجوب بجسم", "Occluded by body"),
    OUT_OF_RANGE("خارج المدى", "Out of range")
}

/** (#465) What firing inside a protected zone costs. */
enum class NoFireVerdict(val reasonAr: String, val reasonEn: String) {
    CLEAR("مسموح", "Clear"),
    WARNING("تحذير: منطقة آمنة", "Warning: safe zone"),
    SECURITY_RESPONSE("استجابة أمنية فورية", "Immediate security response")
}

/** (#491) Rest advice after sustained fighting. */
enum class FatigueAdvisory { NONE, SUGGEST_BREAK, REST_NOW }

/** (#497) Heat bands the HUD must state in words. */
enum class HeatWarning { NOMINAL, WARM, HOT, CRITICAL }

/** (#494) First-encounter explanations. */
enum class CombatTutorial(val hintEn: String, val hintAr: String) {
    POWER("Power presets change real damage, engines and shields — SYS/ENG/WEP are not cosmetic.", "توزيع الطاقة يغيّر الضرر والسرعة والدرع فعلياً — SYS/ENG/WEP ليست للزينة."),
    HEAT("Heat carries over between shots. Stop firing to cool, or burn a heat sink.", "الحرارة تتراكم بين الطلقات. أوقف الإطلاق لتبرد أو استخدم حصاة حرارية."),
    MISSILES("Missiles are limited and reload slowly. Point defence intercepts them.", "الصواريخ محدودة وتعيد التلقيم ببطء، والدفاع النقطي يعترضها."),
    SUBSYSTEM("Aim at engines, weapons or the shield generator to cripple a ship.", "صوّب على المحركات أو الأسلحة أو مولد الدرع لتعطيل السفينة."),
    BANDS("Damage depends on range band and aspect angle; get behind a target.", "الضرر يعتمد على نطاق المدى وزاوية الوجه؛ اقترب من خلف الهدف.")
}

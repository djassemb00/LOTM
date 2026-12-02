package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.ArenaResult
import com.lotm.spaceodyssey.game.CombatBand
import com.lotm.spaceodyssey.game.CombatDoctrine
import com.lotm.spaceodyssey.game.CombatModel
import com.lotm.spaceodyssey.game.CombatTutorial
import com.lotm.spaceodyssey.game.EnemyAiState
import com.lotm.spaceodyssey.game.EnemyFaction
import com.lotm.spaceodyssey.game.EnemyRank
import com.lotm.spaceodyssey.game.FatigueAdvisory
import com.lotm.spaceodyssey.game.HeatWarning
import com.lotm.spaceodyssey.game.LockVerdict
import com.lotm.spaceodyssey.game.NoFireVerdict
import com.lotm.spaceodyssey.game.PowerPreset
import com.lotm.spaceodyssey.game.RadarEntity
import com.lotm.spaceodyssey.game.SubTargetSystem
import com.lotm.spaceodyssey.game.WeaponClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Section 5 (issues 401-500) — combat balance and difficulty.
 *
 * The audit's phrasing for this section was blunt: most of the numbers existed and
 * nothing used them. These tests assert the *decisions*, not the constants: a level
 * that changes stats, an elite roll that can fail, an AI that retreats, damage that
 * depends on aspect and subsystem, heat that carries over, missiles that run out, a
 * duel decided by skill, and a balance sheet that lists every rule.
 */
class CombatTest {

    // ------------------------------------------------------------------
    // Difficulty curve (#401, #402, #403, #411, #422, #423)
    // ------------------------------------------------------------------

    @Test
    fun testSection5ScaledLevelRisesWithDangerAndRank() {
        val rookieSafe = CombatModel.scaledPirateLevel(0, 0)
        val veteranDangerous = CombatModel.scaledPirateLevel(5, 8)
        assertTrue(veteranDangerous > rookieSafe)
        assertTrue(rookieSafe >= 1)
        assertTrue(veteranDangerous <= 12)
        // (#402) The exact value the spawner consumes must be the documented curve.
        assertEquals(7, CombatModel.scaledPirateLevel(3, 8))
    }

    @Test
    fun testSection5EnemyStatsActuallyDifferByLevel() {
        val low = CombatModel.enemyStats(EnemyRank.NOVICE, 1)
        val high = CombatModel.enemyStats(EnemyRank.NOVICE, 10)
        assertTrue("#403: a level-10 raider must be tougher", high.maxHp > low.maxHp)
        assertTrue(high.dps > low.dps)
        val elite = CombatModel.enemyStats(EnemyRank.ELITE, 10)
        assertTrue("#403: elite must outclass a novice at the same level", elite.maxHp > high.maxHp)
        val capital = CombatModel.enemyStats(EnemyRank.CAPITAL, 10)
        assertTrue(capital.maxHp > elite.maxHp)
    }

    @Test
    fun testSection5EliteRollIsReal() {
        val chance = CombatModel.eliteSpawnChancePct(systemDanger = 3, combatRankIndex = 4)
        assertTrue("#423: the elite chance must be non-zero", chance > 0f)
        assertTrue(CombatModel.rollElite(chance, 0f))
        assertFalse("a low roll must not produce an elite", CombatModel.rollElite(chance, 0.999f))
        assertFalse(CombatModel.rollElite(0f, 0f))
        // Higher danger and rank must make elites more common, not less.
        assertTrue(
            CombatModel.eliteSpawnChancePct(5, 8) > CombatModel.eliteSpawnChancePct(1, 0)
        )
    }

    @Test
    fun testSection5OpponentCountIsBounded() {
        // (#411) A dangerous system cannot spawn a 7-v-1 against a rookie.
        val capped = CombatModel.balancedOpponentCount(baseCount = 9, playerAllies = 0, skillTier = 0)
        assertEquals(2, capped)
        val withHelp = CombatModel.balancedOpponentCount(9, playerAllies = 2, skillTier = 2)
        assertTrue(withHelp > capped)
        assertEquals(1, CombatModel.balancedOpponentCount(0, 0, 0))
    }

    @Test
    fun testSection5RewardScalesWithTheFight() {
        val easy = CombatModel.combatReward(200, 1, EnemyRank.NOVICE)
        val hard = CombatModel.combatReward(200, 10, EnemyRank.ELITE)
        val boss = CombatModel.combatReward(200, 10, EnemyRank.BOSS)
        assertTrue(hard > easy)
        assertTrue(boss > hard)
        assertTrue(easy > 0)
    }

    // ------------------------------------------------------------------
    // State machine and doctrine (#404, #405, #406, #407, #409, #410, #412)
    // ------------------------------------------------------------------

    @Test
    fun testSection5WeakEnemyRetreats() {
        val state = CombatModel.nextAiState(
            hullFrac = 0.10f, shieldFrac = 0f, distanceMeters = 2_000.0,
            hostileToPlayer = true, canRetreat = true, hasAllyUnderAttack = false, isSniper = false
        )
        assertEquals("#406: a nearly dead raider must run", EnemyAiState.RETREAT, state)
    }

    @Test
    fun testSection5DisengageAtMediumStrength() {
        val state = CombatModel.nextAiState(0.3f, 0.2f, 9_000.0, true, true, false, false)
        assertEquals(EnemyAiState.DISENGAGE, state)
        // A berserker has canRetreat=false and must stay in the fight.
        val berserker = CombatModel.nextAiState(0.1f, 0f, 2_000.0, true, false, false, false)
        assertEquals(EnemyAiState.ENGAGE, berserker)
    }

    @Test
    fun testSection5SupportAndPatrol() {
        val supporting = CombatModel.nextAiState(0.9f, 0.9f, 5_000.0, true, true, true, false)
        assertEquals("#407: a wingman in trouble is helped", EnemyAiState.SUPPORT, supporting)
        val patrolling = CombatModel.nextAiState(1f, 1f, 80_000.0, true, true, false, false)
        assertEquals(EnemyAiState.PATROL, patrolling)
        val sniper = CombatModel.nextAiState(1f, 1f, 5_000.0, true, true, false, isSniper = true)
        assertEquals("#412: a sniper holds the band instead of closing", EnemyAiState.STRAFE, sniper)
    }

    @Test
    fun testSection5DoctrineChangesHowAShipFights() {
        val berserker = CombatDoctrine.BERSERKER
        val skirmisher = CombatDoctrine.SKIRMISHER
        assertTrue("a berserker fires faster", berserker.fireIntervalSec < skirmisher.fireIntervalSec)
        assertTrue("a berserker will not retreat", berserker.retreatAtStrength < skirmisher.retreatAtStrength)
        assertEquals(CombatBand.MEDIUM, CombatDoctrine.CAPITAL.preferredBand)
        assertEquals(4, CombatBand.entries.size)
    }

    @Test
    fun testSection5SubsystemDamageChangesSpeed() {
        val healthy = CombatModel.speedPenaltyFromDamage(false, false, false)
        val noEngines = CombatModel.speedPenaltyFromDamage(true, false, false)
        assertEquals(1f, healthy, 0.0001f)
        assertTrue("#416: a dead engine must slow the ship", noEngines < 0.2f)
        // (#410) Heat slows it too, but never to a standstill.
        val evasion = CombatModel.missileEvasionChance(1f, 0f, hasChaff = false)
        val hampered = CombatModel.missileEvasionChance(1f, 1f, hasChaff = false)
        assertTrue("#410: overheating degrades evasion", hampered < evasion)
        assertTrue(evasion <= 0.65f)
        assertTrue(CombatModel.missileEvasionChance(0f, 1f, false) >= 0.02f)
    }

    @Test
    fun testSection5HitChanceByBandAndAspect() {
        val pointBlank = CombatModel.hitChance(CombatBand.POINT_BLANK, 6f, 0.5f)
        val long = CombatModel.hitChance(CombatBand.LONG, 6f, 0.5f)
        assertTrue(pointBlank > long)
        assertTrue(pointBlank <= 0.98f)
        assertTrue(CombatModel.hitChance(CombatBand.LONG, 0f, 3f) >= 0.05f)

        // (#413) Shooting a fleeing target is better than a head-on one.
        val rear = CombatModel.aspectMultiplier(Vec3d(0.0, 0.0, -1.0), Vec3d(0.0, 0.0, 1.0))
        val headOn = CombatModel.aspectMultiplier(Vec3d(0.0, 0.0, 1.0), Vec3d(0.0, 0.0, 1.0))
        assertTrue(rear > headOn)
        assertTrue(rear <= 1.35f)
        assertTrue(headOn >= 0.5f)
    }

    @Test
    fun testSection5SubsystemAimMatters() {
        val hull = CombatModel.subsystemDamageMultiplier(SubTargetSystem.HULL, alreadyDisabled = false)
        val engines = CombatModel.subsystemDamageMultiplier(SubTargetSystem.ENGINES, alreadyDisabled = false)
        assertTrue("#415: hitting engines hurts more than the hull", engines > hull)
        // (#414) Once a subsystem is down, hammering it is less efficient.
        val gone = CombatModel.subsystemDamageMultiplier(SubTargetSystem.ENGINES, alreadyDisabled = true)
        assertTrue(gone < hull)
    }

    // ------------------------------------------------------------------
    // Heat, power and weapons (#437–#447)
    // ------------------------------------------------------------------

    @Test
    fun testSection5HeatAccumulatesAcrossStateChange() {
        // (#438) The exploit: flipping the firing flag used to zero the weapon temperature.
        var heat = 0f
        repeat(10) { heat = CombatModel.heatAfterShot(heat, 10f, 9f, 0.1f, isFiring = false) }
        assertEquals("cooling below zero must clamp", 0f, heat, 0.0001f)
        heat = 0f
        repeat(6) {
            heat = CombatModel.heatAfterShot(heat, 10f, 5f, 0.1f, isFiring = true)
            heat = CombatModel.heatAfterShot(heat, 10f, 5f, 0.1f, isFiring = false) // tap the trigger
        }
        assertTrue("#438: heat must survive the trigger being released", heat > 20f)
        assertTrue(heat <= 100f)
    }

    @Test
    fun testSection5EnergyAndHeatSinksAreBounded() {
        val heavy = CombatModel.energyForShot(10f, 0f)
        val light = CombatModel.energyForShot(10f, 1f)
        assertTrue("#439: weapons allocation must reduce energy cost", light < heavy)
        // (#440) A heat sink removes what is there, never more than exists.
        assertEquals(0f, CombatModel.heatSinkAbsorption(0f, 40f), 0.0001f)
        assertEquals(40f, CombatModel.heatSinkAbsorption(80f, 40f), 0.0001f)
        assertEquals(10f, CombatModel.heatSinkAbsorption(10f, 40f), 0.0001f)
    }

    @Test
    fun testSection5PowerDistributionChangesDamage() {
        val wep = CombatModel.damageFromPower(100f, PowerPreset.WEP)
        val sys = CombatModel.damageFromPower(100f, PowerPreset.SYS)
        val balanced = CombatModel.damageFromPower(100f, PowerPreset.BALANCED)
        assertTrue("#446, #447: WEP must hit harder than SYS", wep > sys)
        assertTrue(wep > balanced && balanced > sys)
        // The budget always adds to 1, so no preset is free extra power.
        for (preset in PowerPreset.entries) {
            assertEquals(preset.name, 1f, CombatModel.powerSplit(preset).total, 0.0001f)
        }
    }

    @Test
    fun testSection5WeaponClassesDiffer() {
        val burst = CombatModel.dpsForClass(WeaponClass.PULSE, 100f, burstSeconds = 4f, sustainedSeconds = 1f)
        val sustained = CombatModel.dpsForClass(WeaponClass.BEAM, 100f, 4f, 1f)
        assertTrue("#437: pulses win in bursts, beams in sustained fire", burst > sustained)
        assertTrue(CombatModel.dpsForClass(WeaponClass.MISSILE, 100f, 4f, 1f) > 100f)
    }

    @Test
    fun testSection5ShieldRegenVariesByClass() {
        val biWeave = CombatModel.shieldRegenRate(10f, shieldClassRegenMult = 2.25f, sysAllocation = 0.5f)
        val prismatic = CombatModel.shieldRegenRate(10f, shieldClassRegenMult = 0.62f, sysAllocation = 0.5f)
        assertTrue("#442, #443: regen must differ per shield class", biWeave > prismatic)
        // (#445) SYS allocation must help.
        assertTrue(
            CombatModel.shieldRegenRate(10f, 1f, 1f) > CombatModel.shieldRegenRate(10f, 1f, 0f)
        )
        assertTrue("#444: boosting shields costs heat", CombatModel.shieldBoostHeat(1f) > 0f)
    }

    // ------------------------------------------------------------------
    // Threat and targeting (#448–#461)
    // ------------------------------------------------------------------

    @Test
    fun testSection5ThreatIsNotJustDistance() {
        val closeButHarmless = CombatModel.threatScore(1_000.0, 1f, 1f, 180f, false, false)
        val farButLethal = CombatModel.threatScore(1_000.0, 40f, 1f, 0f, true, false)
        assertTrue("#448, #449: a lethal shooter outranks a harmless neighbour", farButLethal > closeButHarmless)
        val fragile = CombatModel.threatScore(5_000.0, 20f, 0.1f, 0f, true, false)
        val sturdy = CombatModel.threatScore(5_000.0, 20f, 1f, 0f, true, false)
        assertTrue("a nearly dead ship is the more attractive target", fragile > sturdy)
        assertTrue(CombatModel.threatScore(5_000.0, 20f, 1f, 0f, true, true) > sturdy)
    }

    @Test
    fun testSection5TargetCyclingIsSafe() {
        // (#461) No targets must not throw or lock garbage.
        assertNull(CombatModel.cycleTarget(emptyList(), null, forward = true))
        val ids = listOf("a", "b", "c")
        assertEquals("a", CombatModel.cycleTarget(ids, null, true))
        assertEquals("b", CombatModel.cycleTarget(ids, "a", true))
        assertEquals("a", CombatModel.cycleTarget(ids, "c", true))
        assertEquals("c", CombatModel.cycleTarget(ids, "a", false))
    }

    @Test
    fun testSection5LockVerdictsAreExplicit() {
        // (#452) A lock never ends silently — every ending has a stated reason.
        assertEquals(LockVerdict.HELD, CombatModel.lockVerdict(true, true, 5_000.0, 60_000.0, false))
        assertEquals(LockVerdict.TARGET_DESTROYED, CombatModel.lockVerdict(true, false, 5_000.0, 60_000.0, false))
        assertEquals(LockVerdict.TARGET_GONE, CombatModel.lockVerdict(false, false, 0.0, 60_000.0, false))
        assertEquals(LockVerdict.OUT_OF_RANGE, CombatModel.lockVerdict(true, true, 90_000.0, 60_000.0, false))
        assertEquals("#453: asteroids must block the lock", LockVerdict.OCCLUDED, CombatModel.lockVerdict(true, true, 5_000.0, 60_000.0, true))
        LockVerdict.entries.forEach { assertTrue(it.reasonEn.isNotBlank()) }
    }

    @Test
    fun testSection5TargetArcsUseRealValues() {
        val half = CombatModel.targetStrengthArcs(50f, 100f, 25f, 100f)
        assertEquals(50f, half.hullPct, 0.001f)
        assertEquals(25f, half.shieldPct, 0.001f)
        val dead = CombatModel.targetStrengthArcs(0f, 0f, 0f, 0f)
        assertEquals(0f, dead.hullPct, 0.001f)
        assertEquals("a zero maximum must not divide by zero", 0f, dead.shieldPct, 0.001f)
    }

    @Test
    fun testSection5IncomingFireBearing() {
        val bearingAhead = CombatModel.incomingFireBearing(
            Vec3d(0.0, 0.0, 100.0), Vec3d.ZERO, Vec3d(0.0, 0.0, 1.0)
        )
        val bearingBehind = CombatModel.incomingFireBearing(
            Vec3d(0.0, 0.0, -100.0), Vec3d.ZERO, Vec3d(0.0, 0.0, 1.0)
        )
        assertEquals(0f, bearingAhead, 0.5f)
        assertEquals(180f, bearingBehind, 0.5f)
        assertTrue(bearingAhead in 0f..180f)
    }

    @Test
    fun testSection5RadarHasBearingAndRange() {
        // (#458, #459, #460) A radar that reports bearing and vertical offset, not a list.
        val entities = listOf(
            RadarEntity("e1", "Raider", EnemyFaction.PIRATE, Vec3d(0.0, 0.0, 5_000.0)),
            RadarEntity("e2", "Far", EnemyFaction.PIRATE, Vec3d(0.0, 0.0, 200_000.0)),
            RadarEntity("e3", "Ally", EnemyFaction.ALLIED_PATROL, Vec3d(5_000.0, 2_000.0, 0.0))
        )
        val contacts = CombatModel.radarContacts(entities, Vec3d.ZERO, Vec3d(0.0, 0.0, 1.0), 40_000.0, false)
        assertEquals("out-of-range contacts are dropped", 2, contacts.size)
        assertEquals("nearest first", "e1", contacts.first().id)
        assertEquals(0f, contacts.first().bearingDeg, 0.5f)
        val ally = contacts.first { it.id == "e3" }
        assertTrue("vertical offset must be reported for a 3D picture", ally.verticalOffset != 0.0)
        assertEquals(90f, ally.bearingDeg, 0.5f)
    }

    @Test
    fun testSection5ThreatColourIsReadableWithColourBlindness() {
        // (#492, #493) The colour-blind palette must differ, not only shift hue.
        val hostile = CombatModel.threatColour(EnemyFaction.PIRATE, colourBlindSafe = false)
        val hostileSafe = CombatModel.threatColour(EnemyFaction.PIRATE, colourBlindSafe = true)
        assertTrue(hostile != hostileSafe)
        val ally = CombatModel.threatColour(EnemyFaction.ALLIED_PATROL, colourBlindSafe = true)
        assertTrue(hostileSafe != ally)
    }

    // ------------------------------------------------------------------
    // Missiles (#471–#479)
    // ------------------------------------------------------------------

    @Test
    fun testSection5MissileCapacityIsFinite() {
        // (#472, #473) The magazine is a hard cap, not a free refill.
        assertEquals(24, CombatModel.missileCapacity(4, 6))
        assertEquals(0, CombatModel.missileCapacity(0, 6))
        assertTrue(CombatModel.missileCapacity(99, 99) <= 256)
    }

    @Test
    fun testSection5MissileReloadTakesTime() {
        // (#474) A reloading tube does not fire.
        val first = CombatModel.missileReload(0f, 1f, 12f)
        assertFalse(first.second)
        assertTrue(first.first > 0f)
        val done = CombatModel.missileReload(11.5f, 1f, 12f)
        assertTrue(done.second)
        assertEquals(0f, done.first, 0.0001f)
    }

    @Test
    fun testSection5MissilesAreWorthTheirScarcity() {
        // (#471) A missile must out-damage the laser time it replaces.
        val ratio = CombatModel.missileVsLaserRatio(missileDamage = 200f, laserDamagePerSec = 20f, flightSeconds = 5f)
        assertTrue(ratio > 1f)
        assertTrue(ratio <= 6f)
        assertEquals(1f, CombatModel.missileVsLaserRatio(50f, 0f, 1f), 0.0001f)
    }

    @Test
    fun testSection5PointDefenceRespectsFriendlies() {
        // (#475, #477) Never intercept through a friendly hull.
        assertEquals(
            0,
            CombatModel.pointDefenceIntercept(3, 90f, 5_600f, 9_000.0, friendlyInLine = true)
        )
        assertTrue(
            CombatModel.pointDefenceIntercept(3, 90f, 5_600f, 9_000.0, friendlyInLine = false) > 0
        )
        assertEquals(0, CombatModel.pointDefenceIntercept(0, 90f, 5_600f, 9_000.0, false))
        assertTrue(CombatModel.pointDefenceIntercept(9, 90f, 5_600f, 90_000.0, false) <= 4)
    }

    @Test
    fun testSection5ChainDetonation() {
        // (#478, #479) A warhead next to another sets it off.
        assertEquals(0, CombatModel.chainDetonation(0, 10.0, 30.0))
        assertTrue(CombatModel.chainDetonation(1, 10.0, 30.0) > 1)
        val spread = CombatModel.chainDetonation(2, 100.0, 10.0)
        assertEquals("distant warheads do not chain", 2, spread)
        assertTrue(CombatModel.chainDetonation(4, 1.0, 100.0) <= 16)
    }

    // ------------------------------------------------------------------
    // Duels, arena, welfare (#481–#491)
    // ------------------------------------------------------------------

    @Test
    fun testSection5DuelOutcomeUsesSkill() {
        // (#482) The same claimed result is no longer always accepted.
        val skilled = (1..200).count {
            CombatModel.duelRoundOutcome(0.9f, 0.2f, 1f, 0.5f, 0f, it / 200f)
        }
        val outmatched = (1..200).count {
            CombatModel.duelRoundOutcome(0.2f, 0.9f, 1f, 0.5f, 0f, it / 200f)
        }
        assertTrue("skill must matter", skilled > outmatched)
        assertTrue("even a master can lose", skilled < 200)
        // Heat hurts the attacker.
        val hot = (1..200).count { CombatModel.duelRoundOutcome(0.5f, 0.5f, 1f, 0.5f, 1f, it / 200f) }
        val cool = (1..200).count { CombatModel.duelRoundOutcome(0.5f, 0.5f, 1f, 0.5f, 0f, it / 200f) }
        assertTrue(hot < cool)
    }

    @Test
    fun testSection5RoundCooldownIsSpacedOut() {
        // (#483) Rounds are not resolved in one frame.
        assertTrue(CombatModel.roundCooldown(0, 4f) >= 4f)
        assertTrue(CombatModel.roundCooldown(5, 4f) > CombatModel.roundCooldown(0, 4f))
        assertTrue(CombatModel.roundCooldown(50, 4f) <= 30f)
    }

    @Test
    fun testSection5ArenaRatingIsEloLike() {
        // (#485, #488, #490) Beating a stronger pilot pays more than farming a rookie.
        val upset: ArenaResult = CombatModel.arenaResult(1000, 1400, won = true, timeSec = 60f, parTimeSec = 95f, creditsStake = 5_000)
        val expectedWin: ArenaResult = CombatModel.arenaResult(1000, 600, won = true, timeSec = 60f, parTimeSec = 95f, creditsStake = 5_000)
        assertTrue("an upset must be worth more rating", upset.ratingDelta > expectedWin.ratingDelta)
        assertTrue(upset.payoutCredits > 0)
        assertTrue("a loss pays nothing", CombatModel.arenaResult(1000, 1000, false, 60f, 95f, 5_000).payoutCredits == 0)
        assertTrue(upset.expectedWinRate in 0f..1f)
        // (#484) A loss must not slam a player to zero.
        val loss = CombatModel.arenaResult(1000, 1400, false, 60f, 95f, 5_000)
        assertTrue(abs(loss.ratingDelta) < 32)
    }

    @Test
    fun testSection5MatchmakingProtectsNewPilots() {
        // (#490) A newcomer is matched down, not fed to the ladder leader.
        val rookie = CombatModel.matchmakingBand(1000, newPlayer = true)
        val veteran = CombatModel.matchmakingBand(1000, newPlayer = false)
        assertTrue(rookie.last - rookie.first < veteran.last - veteran.first)
        assertTrue(rookie.contains(1000))
    }

    @Test
    fun testSection5FatigueIsAdvisory() {
        // (#491) The game recommends rest; it never blocks play.
        assertEquals(FatigueAdvisory.NONE, CombatModel.fatigueAdvisory(0, 10f))
        assertEquals(FatigueAdvisory.SUGGEST_BREAK, CombatModel.fatigueAdvisory(4, 30f))
        assertEquals(FatigueAdvisory.REST_NOW, CombatModel.fatigueAdvisory(6, 30f))
        assertEquals(FatigueAdvisory.REST_NOW, CombatModel.fatigueAdvisory(1, 160f))
    }

    // ------------------------------------------------------------------
    // Legality and consequences (#465–#470)
    // ------------------------------------------------------------------

    @Test
    fun testSection5NoFireZone() {
        // (#465, #466) Firing in a protected zone has a stated consequence.
        assertEquals(NoFireVerdict.CLEAR, CombatModel.noFireZoneVerdict(false, 5, false))
        assertEquals(NoFireVerdict.CLEAR, CombatModel.noFireZoneVerdict(true, 0, false))
        assertEquals(NoFireVerdict.WARNING, CombatModel.noFireZoneVerdict(true, 1, true))
        assertEquals(NoFireVerdict.SECURITY_RESPONSE, CombatModel.noFireZoneVerdict(true, 1, false))
    }

    @Test
    fun testSection5CriminalsAreRefusedConsistently() {
        // (#470) The same karma gives the same answer everywhere.
        assertFalse(CombatModel.shopRefusal(karma = 10, notorietyLevel = 0, blackMarket = false))
        assertTrue(CombatModel.shopRefusal(karma = -50, notorietyLevel = 0, blackMarket = false))
        assertTrue(CombatModel.shopRefusal(karma = 0, notorietyLevel = 3, blackMarket = false))
        // A black market has a higher tolerance but is not infinite.
        assertFalse(CombatModel.shopRefusal(-50, 0, blackMarket = true))
        assertTrue(CombatModel.shopRefusal(-90, 0, blackMarket = true))
    }

    @Test
    fun testSection5BountiesFollowThePlayer() {
        // (#468, #469) A bounty is not a local counter.
        val none = CombatModel.bountyPursuitChance(0, 0)
        val hunted = CombatModel.bountyPursuitChance(5, 4)
        assertEquals(0f, none, 0.0001f)
        assertTrue(hunted > none)
        assertTrue("pursuit must not be certain", hunted <= 0.85f)
    }

    // ------------------------------------------------------------------
    // Crew (#431, #432, #433)
    // ------------------------------------------------------------------

    @Test
    fun testSection5CrewLossIsCausedByDamage() {
        // (#431) An intact hull with no damage must not kill anybody.
        assertEquals(0f, CombatModel.crewCasualtyRisk(1f, 0f, escapePods = false, medBayTier = 0), 0.0001f)
        val badlyHurt = CombatModel.crewCasualtyRisk(0.1f, 60f, false, 0)
        assertTrue(badlyHurt > 0f)
        // (#433) Escape pods and a med bay reduce the risk.
        assertTrue(
            CombatModel.crewCasualtyRisk(0.1f, 60f, escapePods = true, medBayTier = 2) < badlyHurt
        )
        assertTrue(CombatModel.crewCasualtyRisk(0f, 999f, false, 0) <= 0.4f)
    }

    @Test
    fun testSection5CasualtyPickIsFairAndBounded() {
        // (#432) The victim is spread across the crew, not always the lowest-paid.
        val picks = (0 until 400).map { CombatModel.casualtyIndex(4, it.toLong() * 7_919L) }.toSet()
        assertTrue("more than one crew member must be eligible", picks.size >= 2)
        assertTrue(picks.all { it in 0 until 4 })
        assertEquals(0, CombatModel.casualtyIndex(0, 12345L))
        // Never negative, even from the worst possible seed.
        assertTrue(CombatModel.casualtyIndex(3, Long.MIN_VALUE) in 0 until 3)
    }

    // ------------------------------------------------------------------
    // Feedback and accessibility (#494–#500)
    // ------------------------------------------------------------------

    @Test
    fun testSection5TutorialHintsAppearOnce() {
        // (#494) A mechanic is explained the first time it matters.
        assertNotNull(CombatModel.tutorialHint(CombatTutorial.HEAT, playerLevel = 1, alreadySeen = false))
        assertNull(CombatModel.tutorialHint(CombatTutorial.HEAT, playerLevel = 1, alreadySeen = true))
        assertNull("a veteran does not need the tutorial", CombatModel.tutorialHint(CombatTutorial.HEAT, playerLevel = 9, alreadySeen = false))
    }

    @Test
    fun testSection5AimAssistIsDeclared() {
        // (#495) Assist is a stated tolerance in degrees, not a hidden snap.
        assertEquals(0f, CombatModel.aimAssistErrorDeg(0), 0.0001f)
        assertTrue(CombatModel.aimAssistErrorDeg(3) > CombatModel.aimAssistErrorDeg(1))
        assertTrue(CombatModel.aimAssistErrorDeg(99) <= 9f)
    }

    @Test
    fun testSection5VisualWarningsScale() {
        // (#496, #497) A player who cannot hear must still see the danger.
        val calm = CombatModel.visualWarningIntensity(1f, 0f, missileLocked = false)
        val dire = CombatModel.visualWarningIntensity(0.1f, 0.95f, missileLocked = true)
        assertEquals(0f, calm, 0.0001f)
        assertTrue(dire > 0.5f)
        assertTrue(dire <= 1f)
        assertEquals(HeatWarning.NOMINAL, CombatModel.heatWarning(0.2f))
        assertEquals(HeatWarning.WARM, CombatModel.heatWarning(0.65f))
        assertEquals(HeatWarning.HOT, CombatModel.heatWarning(0.85f))
        assertEquals(HeatWarning.CRITICAL, CombatModel.heatWarning(0.99f))
    }

    @Test
    fun testSection5HapticsFollowDamage() {
        // (#499) Vibration strength is the damage, not a constant.
        assertEquals(0f, CombatModel.hapticAmplitude(40f, hapticsEnabled = false), 0.0001f)
        assertTrue(CombatModel.hapticAmplitude(40f, true) > CombatModel.hapticAmplitude(5f, true))
        assertTrue(CombatModel.hapticAmplitude(999f, true) <= 1f)
    }

    @Test
    fun testSection5BalanceSheetIsWrittenAndComplete() {
        // (#500) Every balance number is reviewable in one table.
        val sheet = CombatModel.balanceSheet()
        assertTrue(sheet.size >= 10)
        val names = sheet.map { it.first }
        listOf(
            "scaledPirateLevel", "eliteSpawnChancePct", "retreatThreshold", "hitChance",
            "aspectMultiplier", "powerDamage", "shieldRegen", "missileCapacity",
            "chainDetonation", "aimAssistErrorDeg", "fatigueAdvisory"
        ).forEach { assertTrue("missing $it from the balance sheet", names.contains(it)) }
        sheet.forEach {
            assertTrue(it.second.isNotBlank())
            assertTrue(it.third.isNotBlank())
        }
    }
}

package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.PhysicsModel
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.abs
import kotlin.math.max

/**
 * (#134, #135, #136, #160, #161) Jump and navigation rules, separated from the engine.
 *
 * Everything here is pure and testable: given a ship, a destination and a star system,
 * it answers "may I jump, how much fuel will it cost, and why not?" The engine keeps
 * only the side effects (timer, banner, particles).
 */
object NavigationSystem {

    /** Why a jump was refused, so the UI can say something specific. */
    enum class JumpVerdict(val ar: String, val en: String) {
        OK("المسار صالح — يمكن القفز", "Route valid — jump permitted"),
        TOO_FAR("الهدف خارج مدى القفز", "Destination beyond jump range"),
        NO_FUEL("وقود غير كافٍ", "Insufficient fuel"),
        NO_PERMIT("يتطلب تصريح دخول", "System permit required"),
        MASS_TOO_HIGH("الكتلة المحمّلة تقلّص المدى أكثر من المتوقع", "Payload mass exceeds jump capability"),
        SAME_SYSTEM("أنت في هذا النظام بالفعل", "Already in this system"),
        COOLDOWN("محرك FSD في فترة تبريد", "FSD still cooling down")
    }

    data class JumpPlan(
        val verdict: JumpVerdict,
        val distanceLy: Double,
        val fuelCost: Double,
        /** Effective range after mass penalty, light years. */
        val effectiveRangeLy: Double,
        val cooldownSec: Float,
        val routeValid: Boolean
    )

    /** Base jump range before payload penalty, light years. */
    fun baseRangeLy(player: PlayerState): Double {
        // A Vanguard with a stock drive jumps ~90 ly; each engine tier adds ~26 ly and
        // each FSD tier ~18 ly, which keeps the story routes reachable in a few hops.
        // Before §2 this value (320 ly) was so far above the story distance scale that
        // every destination in the game, including a 27 000 ly galactic-core run,
        // validated as "in range" and the range check was decorative.
        val engineTier = player.upgradeLevel(UpgradeType.ENGINE)
        return 92.0 + (engineTier - 1) * 26.0 + player.fsdEngLevel * 18.0
    }

    /**
     * (#135) Payload mass shortens the jump range. A full hold of ore used to be
     * weightless as far as navigation was concerned.
     */
    fun effectiveRangeLy(player: PlayerState): Double {
        val base = baseRangeLy(player)
        val mass = player.totalMassTons().coerceAtLeast(1.0)
        val penalty = (1.0 - (mass - 90.0) / 620.0).coerceIn(0.45, 1.25)
        return base * penalty
    }

    /**
     * (#134) Full route validation: range, fuel, mass, permits and FSD cooldown.
     * Returns a plan even when the verdict is a refusal, so the UI can explain why.
     */
    fun planJump(
        player: PlayerState,
        from: Vec3d,
        to: Vec3d,
        destinationSeed: Long,
        currentSeed: Long,
        requiresPermit: Boolean,
        permitGranted: Boolean,
        fsdCooldownSec: Float = 0f,
        freeJump: Boolean = false,
        ignoreRange: Boolean = false
    ): JumpPlan {
        val distance = from.distanceTo(to)
        val range = effectiveRangeLy(player)
        val cooldown = fsdCooldownSec.coerceAtLeast(0f)

        if (destinationSeed == currentSeed) {
            return JumpPlan(JumpVerdict.SAME_SYSTEM, 0.0, 0.0, range, cooldown, false)
        }
        if (cooldown > 0f) {
            return JumpPlan(JumpVerdict.COOLDOWN, distance, 0.0, range, cooldown, false)
        }
        if (requiresPermit && !permitGranted) {
            return JumpPlan(JumpVerdict.NO_PERMIT, distance, 0.0, range, cooldown, false)
        }
        if (!ignoreRange && distance > range) {
            return JumpPlan(JumpVerdict.TOO_FAR, distance, 0.0, range, cooldown, false)
        }
        val cost = if (freeJump) 0.0 else
            PhysicsModel.jumpFuelCost(distance, player.totalMassTons(), player.maxFuelCapacity().toDouble())
        if (!freeJump && player.fuel < cost) {
            return JumpPlan(JumpVerdict.NO_FUEL, distance, cost, range, cooldown, false)
        }
        return JumpPlan(JumpVerdict.OK, distance, cost, range, cooldown, true)
    }

    /**
     * (#136) A single cooldown shared by warp gates, wormholes and hyperjumps.
     * These used to be three unrelated timers, which let a player chain a wormhole
     * exit straight into a gate jump with no recovery window.
     */
    fun fsdCooldownForTransit(kind: TransitKind): Float = when (kind) {
        TransitKind.HYPERJUMP -> 12f
        TransitKind.WARP_GATE -> 8f
        TransitKind.WORMHOLE -> 20f
        TransitKind.SUPERCRUISE_DISENGAGE -> 3f
    }

    enum class TransitKind { HYPERJUMP, WARP_GATE, WORMHOLE, SUPERCRUISE_DISENGAGE }

    /**
     * (#160, #161) Attitude autopilot: the desired orientation for pointing at a target.
     * The engine used to inline this; keeping it here means the same maths drives the
     * autopilot, the "align to target" button and the drone wingman.
     */
    fun alignQuatToTarget(from: Vec3d, to: Vec3d): com.lotm.spaceodyssey.engine.Quat? {
        val delta = to - from
        if (delta.length() < 1.0) return null
        return com.lotm.spaceodyssey.engine.Quat.lookRotation(delta.normalized().toVec3())
    }

    /**
     * (#107) Supercruise speed ceiling in m/s, modulated by how deep in a gravity well
     * the ship is. Deeper well = lower ceiling, which is what makes approach feel
     * decelerating instead of hitting an invisible wall.
     */
    fun supercruiseCeilingMps(surfaceDistanceMeters: Double, maxSupercruiseC: Double): Double {
        val au = 149_597_870_700.0
        val ratio = (surfaceDistanceMeters / (au * 0.15)).coerceIn(0.0, 1.0)
        val top = maxSupercruiseC * 299_792_458.0
        return 60_000.0 + top * ratio * ratio
    }

    /**
     * (#108) Safe approach distance for a station, scaled by closing speed so a ship
     * arriving at 15 000 m/s is held much further out than one drifting in.
     */
    fun safeApproachDistanceMeters(baseMeters: Double, closingSpeedMps: Double): Double {
        val speedFactor = (1.0 + closingSpeedMps / 2_500.0).coerceIn(1.0, 6.0)
        return baseMeters * speedFactor
    }

    /** (#133) How much the clock advances, clamped so warp cannot skip a whole orbit. */
    fun timeWarpFactor(requested: Int, hostilesNearby: Boolean): Int =
        if (hostilesNearby) 1 else requested.coerceIn(1, 4)

    /**
     * (#151, #152) Landing fuel: a function of gravity and descent rate, so landing on a
     * high-gravity world costs more than a soft touch on a moon.
     */
    fun landingFuelCost(gravityG: Float, descentSpeedMps: Float, massTons: Double): Double {
        val g = gravityG.coerceAtLeast(0f).toDouble()
        val v = descentSpeedMps.coerceAtLeast(0f).toDouble()
        val massFactor = (1.0 + massTons / 260.0).coerceIn(1.0, 2.2)
        return (0.4 + g * 0.35 + v / 90.0) * massFactor
    }

    /**
     * (#123, #124) Re-entry severity 0..1 from descent angle and orbital speed.
     * A shallow graze at low speed is gentle; a vertical drop at orbital velocity is not.
     */
    fun reentrySeverity(entryAngleDeg: Float, orbitalSpeedMps: Double, escapeSpeedMps: Double): Float {
        if (escapeSpeedMps <= 0.0) return 0f
        val angleFactor = (abs(entryAngleDeg).coerceIn(0f, 90f) / 90f)
        val speedFactor = (orbitalSpeedMps / escapeSpeedMps).coerceIn(0.0, 2.0) / 2.0
        return (angleFactor * 0.55f + speedFactor.toFloat() * 0.45f).coerceIn(0f, 1f)
    }

    /**
     * (#163) Deterministic sensor sample for tests: yaw/pitch rates a gyro would report
     * for a given orientation change over a given interval, so the gyro pipeline can be
     * unit-tested without a device.
     */
    fun syntheticGyroSample(yawRad: Float, pitchRad: Float, dtSec: Float): FloatArray {
        if (dtSec <= 0f) return floatArrayOf(0f, 0f, 0f)
        return floatArrayOf(yawRad / dtSec, pitchRad / dtSec, 0f)
    }

    /** (#169) Touch-target size in pixels for a screen of [shortestSidePx]. */
    fun scaledTouchTargetDp(shortestSideDp: Float, baseDp: Float = 44f): Float {
        val scale = (shortestSideDp / 640f).coerceIn(0.75f, 1.35f)
        return max(baseDp * scale, 40f)
    }

    /**
     * (#168) Should a drag be treated as camera look or as steering? The old code
     * guessed from the start point only; this weights the gesture's dominant axis.
     */
    fun dragIntent(dragX: Float, dragY: Float, threshold: Float = 18f): DragIntent {
        val mag = kotlin.math.hypot(dragX, dragY)
        if (mag < threshold) return DragIntent.TAP
        return if (abs(dragX) > abs(dragY) * 1.15f) DragIntent.CAMERA_YAW else DragIntent.STEER_PITCH
    }

    enum class DragIntent { TAP, CAMERA_YAW, STEER_PITCH }
}

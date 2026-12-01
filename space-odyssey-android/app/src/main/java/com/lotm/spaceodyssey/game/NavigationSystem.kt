package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.PhysicsModel
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.abs
import kotlin.math.sqrt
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

    // ---- Input safety (#164, #166, #167, #168, #188, #189, #190, #191) ----------

    /**
     * (#167) A debounce window for destructive HUD buttons.
     *
     * Every button used to fire on `ACTION_DOWN`, so a two-finger roll that landed one
     * finger on "purge fuel" and one on "deploy rover" executed both in the same
     * millisecond. A command button can now fire at most once per [DEBOUNCE_SEC].
     */
    const val DEBOUNCE_SEC: Float = 0.18f

    /** (#164) Minimum separation before two pointers are treated as distinct inputs. */
    const val GHOST_TOUCH_RADIUS_DP: Float = 18f

    /**
     * (#167) Returns true when a command may fire now. [nowSec] is the font time base
     * the caller uses; [lastFireSec] is per-button state the caller owns.
     */
    fun mayFireCommand(nowSec: Float, lastFireSec: Float, windowSec: Float = DEBOUNCE_SEC): Boolean {
        if (nowSec < 0f) return false
        return (nowSec - lastFireSec) >= windowSec
    }

    /**
     * (#166) Ghost-touch guard: a second pointer landing within
     * [GHOST_TOUCH_RADIUS_DP] of the first, inside the same button, is the same
     * physical press reported twice, not a deliberate two-finger input.
     */
    fun isGhostTouch(
        firstXPx: Float,
        firstYPx: Float,
        secondXPx: Float,
        secondYPx: Float,
        densityDpi: Float
    ): Boolean {
        val limitPx = GHOST_TOUCH_RADIUS_DP * (densityDpi / 160f)
        val dx = secondXPx - firstXPx
        val dy = secondYPx - firstYPx
        return sqrt(dx * dx + dy * dy) < limitPx
    }

    /**
     * (#188) Guided calibration: the player traces a figure eight, and we judge whether
     * the trace was stable enough to trust. Previously "calibration" was a flag.
     */
    fun calibrationQuality(samples: Int, maxDriftDegPerSec: Float, durationSec: Float): Int {
        if (samples < 60 || durationSec < 4f) return 0
        return when {
            maxDriftDegPerSec <= 0.6f -> 100
            maxDriftDegPerSec <= 1.2f -> 78
            maxDriftDegPerSec <= 2.5f -> 52
            else -> 24
        }
    }

    /**
     * (#189) Tilt flight can be locked to the horizon: yaw follows the device, pitch does
     * not. Without this, looking at a moon pitched the ship into the ground.
     */
    fun tiltRates(
        devicePitchRad: Float,
        deviceRollRad: Float,
        lockHeading: Boolean,
        sensitivityPct: Float
    ): Pair<Float, Float> {
        val gain = (sensitivityPct / 100f).coerceIn(0.1f, 2.0f)
        val yaw = -deviceRollRad * gain
        val pitch = if (lockHeading) 0f else -devicePitchRad * gain
        return yaw to pitch
    }

    /**
     * (#190) Horizontal and vertical tilt get separate gains. A phone held in landscape
     * has far more horizontal travel than vertical, so a single sensitivity made pitch
     * either twitchy or dead.
     */
    fun splitTiltSensitivity(combinedPct: Float): Pair<Float, Float> {
        val base = combinedPct.coerceIn(10f, 200f)
        return (base * 0.55f) to (base * 1.35f).coerceAtMost(220f)
    }

    /**
     * (#191) Per-second rotation. Input used to be applied per frame, so the same gesture
     * turned the ship twice as far at 120 fps as at 60 fps.
     */
    fun rotationForFrame(rateRadPerSec: Float, dtSec: Float): Float =
        rateRadPerSec * dtSec.coerceIn(0f, 0.1f)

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

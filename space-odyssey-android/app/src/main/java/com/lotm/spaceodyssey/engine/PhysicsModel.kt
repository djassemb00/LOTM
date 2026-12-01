package com.lotm.spaceodyssey.engine

import com.lotm.spaceodyssey.game.StarKind

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * (#200) The physics model, in one place.
 *
 * Units used everywhere in this project — stated once so nobody has to guess:
 *
 * | quantity     | unit            | representation |
 * |--------------|-----------------|----------------|
 * | distance     | metres          | `Vec3d` (Double) |
 * | large coords | light years     | `Vec3d.galPosLy` |
 * | velocity     | metres / second | `Vec3d` |
 * | acceleration | m/s²            | `Vec3d` |
 * | mass         | tonnes → kg     | `PlayerState.totalMassTons()` |
 * | time         | seconds         | `Float` dt, `Double` uptime |
 * | angle        | radians         | `Quat` for orientation |
 *
 * **Why `Vec3` and `Vec3d` both exist (item #199).** `Vec3` is the GPU-facing type:
 * float precision, used for colours, normals, shader uniforms and anything within a
 * few hundred kilometres. `Vec3d` is the simulation type: double precision, used for
 * positions, velocities and anything that may be millions of metres from the origin.
 * The rule this file enforces conceptually:
 *
 *  - simulation arithmetic is always `Vec3d`;
 *  - `Vec3d → Vec3` conversion is only legal for *relative* vectors (camera-space
 *    offsets, directions) or after a floating-origin shift;
 *  - a `Vec3` must never be accumulated across frames as a position.
 *
 * The bug this prevents is real and was present before v1.1: `(a.pos - player.pos)
 * .normalized().toVec3()` silently truncated a 300 000 000 m offset to float, which
 * quantises to ~32 m steps and made the culling and occlusion numbers wrong.
 */
object PhysicsModel {

    /** Newtonian constant, m³·kg⁻¹·s⁻². */
    const val G: Double = 6.67430e-11

    /** kg per tonne — the game works in tonnes, physics needs kilograms. */
    const val KG_PER_TONNE: Double = 1_000.0

    /** Standard gravity, m/s². Used to convert acceleration into g-force. */
    const val STANDARD_G: Double = 9.80665

    /** Speed of light, m/s. */
    const val C: Double = 299_792_458.0

    /** Largest position magnitude where Double still resolves below 1 mm. */
    const val SAFE_DOUBLE_RANGE_METERS: Double = 1.0e13

    /** Float loses sub-metre resolution above roughly 10^7 m; use Vec3d beyond this. */
    const val FLOAT_SAFE_RANGE_METERS: Double = 1.0e7

    // ---- Gravity -----------------------------------------------------------

    /**
     * Newtonian acceleration on [pos] from a body at the origin with standard
     * gravitational parameter [mu] (m³/s²).
     */
    fun gravityAccel(pos: Vec3d, mu: Double, minRadius: Double): Vec3d {
        val d = max(pos.length(), minRadius)
        if (!d.isFinite() || d <= 0.0) return Vec3d.ZERO
        val mag = mu / (d * d)
        if (!mag.isFinite()) return Vec3d.ZERO
        return pos * (-mag / d)
    }

    /** Circular orbital speed at radius [r] for parameter [mu]: v = √(μ/r). */
    fun circularOrbitalSpeed(mu: Double, r: Double): Double =
        if (r <= 0.0) 0.0 else sqrt(max(mu / r, 0.0))

    /** Escape speed at radius [r]: v = √(2μ/r). */
    fun escapeSpeed(mu: Double, r: Double): Double = sqrt(2.0) * circularOrbitalSpeed(mu, r)

    /** Specific orbital energy, J/kg. Negative means bound. */
    fun specificOrbitalEnergy(pos: Vec3d, vel: Vec3d, mu: Double): Double {
        val r = pos.length()
        if (r <= 0.0) return Double.NEGATIVE_INFINITY
        return vel.lengthSq() / 2.0 - mu / r
    }

    /** True when the current state is a closed orbit (does not escape). */
    fun isBound(pos: Vec3d, vel: Vec3d, mu: Double): Boolean =
        specificOrbitalEnergy(pos, vel, mu) < 0.0

    // ---- Collision ---------------------------------------------------------

    /** Result of a swept-sphere test between two moving bodies. */
    data class SweptHit(
        val hit: Boolean,
        /** Fraction of the frame (0..1) at which contact occurs. */
        val timeOfImpact: Double,
        /** Separation at closest approach, metres. */
        val closestDistanceMeters: Double
    )

    /**
     * (#104, #106, #198) Continuous collision test between two spheres moving in a
     * straight line across one frame.
     *
     * The old check was `distanceSq(after) < radius²`, which misses a projectile that
     * crosses a target in a single frame — at 6 800 m/s and a 16 ms frame a missile
     * advances 109 m, far more than an 18 m hit radius. Tunnelling was guaranteed for
     * every fast projectile; this test resolves the *closest approach over the whole
     * interval* instead, and reports when contact happened.
     */
    fun sweptSphere(
        aStart: Vec3d,
        aEnd: Vec3d,
        bStart: Vec3d,
        bEnd: Vec3d,
        combinedRadius: Double
    ): SweptHit {
        val relStart = aStart - bStart
        val relVel = (aEnd - aStart) - (bEnd - bStart)
        val c = relStart.lengthSq() - combinedRadius * combinedRadius
        if (c <= 0.0) {
            return SweptHit(hit = true, timeOfImpact = 0.0, closestDistanceMeters = sqrt(max(relStart.lengthSq(), 0.0)))
        }
        val a = relVel.lengthSq()
        if (a < 1e-12) {
            return SweptHit(hit = false, timeOfImpact = 0.0, closestDistanceMeters = sqrt(relStart.lengthSq()))
        }
        val b = 2.0 * relStart.dot(relVel)
        val disc = b * b - 4.0 * a * c
        if (disc < 0.0) return SweptHit(hit = false, timeOfImpact = 0.0, closestDistanceMeters = sqrt(relStart.lengthSq()))
        val t = (-b - sqrt(disc)) / (2.0 * a)
        if (t !in 0.0..1.0) {
            // Closest approach may still be inside the interval without contact.
            val tClosest = (-b / (2.0 * a)).coerceIn(0.0, 1.0)
            val closest = relStart + relVel * tClosest
            return SweptHit(hit = false, timeOfImpact = tClosest, closestDistanceMeters = closest.length())
        }
        val contactPoint = relStart + relVel * t
        return SweptHit(hit = true, timeOfImpact = t, closestDistanceMeters = contactPoint.length())
    }

    /**
     * (#120) Ramming impact model: an inelastic collision resolved along the normal.
     *
     * Momentum is conserved for the pair and a coefficient of restitution decides how
     * much energy survives; the old code returned `normal * (impact * 0.65)` regardless
     * of mass, so a light fighter ramming a freighter bounced as hard as the reverse.
     */
    fun ramImpulse(
        shipVel: Vec3d,
        shipMassTons: Double,
        otherVel: Vec3d,
        otherMassTons: Double,
        normal: Vec3d,
        restitution: Double = 0.35
    ): Pair<Vec3d, Vec3d> {
        val m1 = max(shipMassTons, 0.01) * KG_PER_TONNE
        val m2 = max(otherMassTons, 0.01) * KG_PER_TONNE
        val vRel = shipVel - otherVel
        val vAlongNormal = vRel.dot(normal)
        if (vAlongNormal >= 0.0) return shipVel to otherVel // already separating
        val j = -(1.0 + restitution) * vAlongNormal / (1.0 / m1 + 1.0 / m2)
        val impulse = normal * j
        return (shipVel + impulse / m1) to (otherVel - impulse / m2)
    }

    // ---- Atmosphere & drag -------------------------------------------------

    /**
     * (#153, #155) Exponential atmosphere density, kg/m³.
     *
     * [surfaceDensity] distinguishes a thick Venus-like world (≈60) from a thin
     * Mars-like one (≈0.02); [scaleHeight] is how fast it thins. The game previously
     * treated every atmosphere as "present or absent", so a gas giant and a dust world
     * flew identically.
     */
    fun atmosphereDensity(altitudeMeters: Double, surfaceDensity: Double, scaleHeightMeters: Double = 8_500.0): Double {
        if (surfaceDensity <= 0.0) return 0.0
        val h = max(altitudeMeters, 0.0)
        val s = max(scaleHeightMeters, 1.0)
        return surfaceDensity * kotlin.math.exp(-h / s)
    }

    /**
     * Drag deceleration magnitude, m/s², for a body of [dragAreaM2] and [dragCoefficient]
     * moving at [speed] through density [rho]. Returns a non-negative scalar; callers
     * subtract it along the velocity direction.
     */
    fun dragDecel(rho: Double, speed: Double, dragAreaM2: Double, dragCoefficient: Double = 0.9): Double {
        if (rho <= 0.0 || speed <= 0.0) return 0.0
        return 0.5 * rho * speed * speed * dragCoefficient * dragAreaM2
    }

    /** Terminal-ish cap so a dense atmosphere cannot fling a light ship backwards. */
    fun clampedDragAccel(decel: Double, dt: Double, speed: Double): Double {
        if (dt <= 0.0) return 0.0
        // Never remove more than the entire velocity in one step.
        return decel.coerceIn(0.0, speed / dt)
    }

    /**
     * (#126) Gravity assist: a real energy exchange with a moving body.
     *
     * In the body's frame the ship leaves along a hyperbola with the same speed it
     * arrived with; the *world* frame energy changes by |v_body| × Δv_direction. That is
     * why a close pass behind a moon accelerates and a pass in front of it brakes. The
     * game had moons but no assist, so orbital mechanics was decoration.
     *
     * [mu] is the body's gravitational parameter (m³/s²), [periapsis] the closest
     * approach (m) and [bodyVel] the body's velocity vector. Returns the new ship
     * velocity and the specific energy change in J/kg.
     */
    fun gravityAssist(
        shipVel: Vec3d,
        bodyVel: Vec3d,
        mu: Double,
        periapsisMeters: Double,
        hyperbolicExcessMps: Double
    ): Pair<Vec3d, Double> {
        val rel = shipVel - bodyVel
        val vInf = if (hyperbolicExcessMps > 0.0) hyperbolicExcessMps else rel.length()
        if (vInf <= 0.0 || mu <= 0.0) return shipVel to 0.0
        val rp = max(periapsisMeters, 1.0)
        // Turn angle of a hyperbolic flyby: sin(δ/2) = 1 / (1 + rp·v∞²/μ).
        val denom = (1.0 + rp * vInf * vInf / mu).coerceAtLeast(1.0001)
        val halfTurn = kotlin.math.asin((1.0 / denom).coerceIn(0.0, 1.0))
        val turn = 2.0 * halfTurn
        // Rotate the relative velocity about the flyby plane normal.
        val planeNormal = rel.cross(bodyVel - rel).let {
            if (it.lengthSq() < 1e-9) Vec3d(0.0, 1.0, 0.0) else it.normalized()
        }
        val rotated = rotateAroundAxis(rel, planeNormal, turn)
        val newVel = bodyVel + rotated
        val before = 0.5 * shipVel.lengthSq()
        val after = 0.5 * newVel.lengthSq()
        return newVel to (after - before)
    }

    /** Rodrigues rotation of [v] about a unit [axis] by [angleRad]. */
    fun rotateAroundAxis(v: Vec3d, axis: Vec3d, angleRad: Double): Vec3d {
        val k = axis.normalized()
        val c = kotlin.math.cos(angleRad)
        val s = kotlin.math.sin(angleRad)
        return v * c + k.cross(v) * s + k * (k.dot(v) * (1.0 - c))
    }

    /** (#114) Specific orbital energy of a body of [mu] parent, J/kg. */
    fun specificEnergy(vMps: Double, rMeters: Double, mu: Double): Double {
        if (rMeters <= 0.0) return 0.0
        return 0.5 * vMps * vMps - mu / rMeters
    }

    // ---- Propulsion --------------------------------------------------------

    /**
     * (#115) Propellant mass flow for a rocket of thrust [thrustNewton] and specific
     * impulse [ispSeconds]: ṁ = F / (Isp · g₀).
     */
    fun propellantFlowKgPerSec(thrustNewton: Double, ispSeconds: Double): Double {
        if (ispSeconds <= 0.0) return 0.0
        return thrustNewton / (ispSeconds * STANDARD_G)
    }

    /**
     * (#135) Fuel cost in "fuel units" for a jump of [distanceLy] carrying [massTons].
     *
     * A short intra-neighbourhood hop costs about [baseCost]; cost then grows with
     * distance and with payload mass, capped at the tank so the UI never quotes a
     * number that cannot be paid. The old code charged a flat 18 units for every jump,
     * so hauling 400 t of ore across 90 ly cost exactly as much as a 4 ly hop.
     */
    fun jumpFuelCost(distanceLy: Double, massTons: Double, tankUnits: Double, baseCost: Double = 18.0): Double {
        if (distanceLy <= 0.0) return 0.0
        val massFactor = (0.85 + massTons / 700.0).coerceIn(0.85, 1.9)
        val distanceFactor = (modeDistanceFactor(distanceLy) * massFactor)
        return (baseCost * distanceFactor).coerceAtMost(tankUnits.coerceAtLeast(1.0))
    }

    /**
     * (#134) Distance multiplier shared by the fuel model and the route planner, so the
     * range a player sees and the fuel a jump burns can never disagree.
     * 1.0 at one base jump length (320 ly), 0.55 for a local hop, 1.65 for two ranges.
     */
    fun modeDistanceFactor(distanceLy: Double): Double = (distanceLy / 120.0).coerceIn(0.35, 2.0)

    // ---- Environment ------------------------------------------------------

    /** (#111) g-force experienced, expressed as a multiple of standard gravity. */
    fun gForce(accelMps2: Double): Double = accelMps2 / STANDARD_G

    /** (#111) Human-tolerance band for the strain readout. */
    fun gForceBand(g: Double): Int = when {
        g < 3.0 -> 0      // comfortable
        g < 6.0 -> 1      // heavy
        g < 9.0 -> 2      // greyout
        else -> 3         // blackout
    }

    /**
     * (#141) Radiative heat flux reaching a hull at [distanceMeters] from a star whose
     * photospheric radius is [starRadiusMeters]. Inverse-square, scaled so that sitting
     * just outside the photosphere yields 1.0.
     */
    fun stellarFluxFactor(distanceMeters: Double, starRadiusMeters: Double): Double {
        val d = max(distanceMeters, starRadiusMeters * 1.01)
        val r0 = starRadiusMeters * 1.01
        return (r0 * r0) / (d * d)
    }

    /**
     * (#137, #139, #140) Ionising-radiation dose per second for a given star kind,
     * falling off with the inverse square of distance. Returns 0 for quiet stars.
     */
    fun radiationDosePerSec(distanceMeters: Double, starRadiusMeters: Double, kind: StarKind): Double {
        val flux = stellarFluxFactor(distanceMeters, starRadiusMeters)
        val intensity = when (kind) {
            StarKind.PULSAR -> 1.0
            StarKind.MAGNETAR -> 2.4
            StarKind.NOVA_REMNANT -> 1.6
            StarKind.QUASAR -> 0.8
            StarKind.BLACK_HOLE -> 0.5
            StarKind.WOLF_RAYET -> 0.9
            else -> 0.0
        }
        if (intensity <= 0.0) return 0.0
        return intensity * 18.0 * flux
    }

    // ---- Numerics ----------------------------------------------------------

    /** (#195) True when a coordinate still has sub-millimetre resolution as a Double. */
    fun hasSubMillimetrePrecision(v: Vec3d): Boolean =
        abs(v.x) < SAFE_DOUBLE_RANGE_METERS && abs(v.y) < SAFE_DOUBLE_RANGE_METERS && abs(v.z) < SAFE_DOUBLE_RANGE_METERS

    /** (#195) True when handing this vector to `toVec3()` would visibly quantise it. */
    fun needsDoublePrecision(v: Vec3d): Boolean =
        v.length() > FLOAT_SAFE_RANGE_METERS

    /** (#192) Linear interpolation between the previous and current physics state. */
    fun interpolate(previous: Vec3d, current: Vec3d, alpha: Double): Vec3d =
        previous + (current - previous) * alpha.coerceIn(0.0, 1.0)

    /** (#194) Steps the accumulator may take this frame, bounded by the real frame time. */
    fun boundedSteps(frameDelta: Double, stepSec: Double, ceiling: Int): Int {
        if (stepSec <= 0.0) return 0
        return (frameDelta / stepSec).toInt().coerceIn(0, ceiling)
    }
}

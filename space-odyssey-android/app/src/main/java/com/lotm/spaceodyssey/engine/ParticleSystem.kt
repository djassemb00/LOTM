package com.lotm.spaceodyssey.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Particle {
    var active: Boolean = false
    var pos: Vec3 = Vec3.ZERO
    var vel: Vec3 = Vec3.ZERO
    var r: Float = 1f
    var g: Float = 1f
    var b: Float = 1f
    var size: Float = 1f
    var life: Float = 0f
    var maxLife: Float = 1f
    var streakLength: Float = 1f
}

class ParticleSystem(capacity: Int = 420) {

    val particles = Array(capacity) { Particle() }
    private var cursor = 0

    /**
     * (#58) Fraction of emitters currently allowed to fire, driven by the graphics
     * tier. It used to be possible to set a particle budget in the settings menu and
     * have absolutely no effect, because nothing outside the settings object read it.
     * 1.0 = every emission, 0.25 = one in four, 0.0 = particles suppressed.
     */
    @Volatile
    var emissionScale: Float = 1f

    /** (#58) Emissions attempted / actually spawned, for the perf HUD. */
    @Volatile
    var emissionsAttempted: Long = 0L
        private set
    @Volatile
    var emissionsSpawned: Long = 0L
        private set

    /** (#58) Active particle count under the budget currently in force. */
    fun activeCount(): Int = particles.count { it.active }

    private fun spawn(
        pos: Vec3,
        vel: Vec3,
        r: Float, g: Float, b: Float,
        size: Float,
        maxLife: Float,
        streakLength: Float = 1f
    ) {
        // (#58) Every emitter funnels through here, so one gate honours the budget for all.
        emissionsAttempted += 1
        if (emissionScale <= 0f) return
        if (emissionScale < 1f && Random.nextFloat() > emissionScale) return
        emissionsSpawned += 1
        val p = particles[cursor]
        cursor = (cursor + 1) % particles.size
        p.active = true
        p.pos = pos
        p.vel = vel
        p.r = r
        p.g = g
        p.b = b
        p.size = size
        p.life = maxLife
        p.maxLife = maxLife.coerceAtLeast(0.01f)
        p.streakLength = streakLength
    }

    fun emitThruster(
        pos: Vec3,
        shipBackwardDir: Vec3,
        boost: Boolean,
        customR: Float = 0.25f,
        customG: Float = 0.85f,
        customB: Float = 1.0f
    ) {
        val jitter = Vec3(
            (Random.nextFloat() - 0.5f) * 2.2f,
            (Random.nextFloat() - 0.5f) * 2.2f,
            (Random.nextFloat() - 0.5f) * 2.2f
        )
        val speed = if (boost) 36f else 18f
        val r = if (boost) (customR * 0.6f + 0.4f) else customR
        val g = if (boost) (customG * 0.6f + 0.25f) else customG
        val b = if (boost) (customB * 0.5f + 0.1f) else customB
        spawn(
            pos = pos,
            vel = shipBackwardDir * speed + jitter,
            r = r, g = g, b = b,
            size = if (boost) 0.72f else 0.44f,
            maxLife = if (boost) 0.34f else 0.22f
        )
    }

    fun emitHullLeak(center: Vec3) {
        val dir = Vec3(Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f).normalized()
        val isSpark = Random.nextFloat() < 0.45f
        spawn(
            pos = center,
            vel = dir * (6f + Random.nextFloat() * 12f),
            r = if (isSpark) 1.0f else 0.65f,
            g = if (isSpark) 0.75f else 0.78f,
            b = if (isSpark) 0.22f else 0.90f,
            size = if (isSpark) 0.32f else 0.58f,
            maxLife = 0.55f
        )
    }

    fun emitExplosion(center: Vec3, count: Int = 28, scale: Float = 1f) {
        for (i in 0 until count) {
            val theta = Random.nextFloat() * 6.28318f
            val phi = (Random.nextFloat() - 0.5f) * 3.14159f
            val cp = cos(phi)
            val dir = Vec3(cp * cos(theta), sin(phi), cp * sin(theta))
            val speed = (12f + Random.nextFloat() * 48f) * scale
            val hot = Random.nextFloat()
            val r = 1.0f
            val g = 0.25f + hot * 0.65f
            val b = hot * 0.25f
            spawn(
                pos = center,
                vel = dir * speed,
                r = r, g = g, b = b,
                size = (0.7f + Random.nextFloat() * 1.4f) * scale,
                maxLife = 0.55f + Random.nextFloat() * 0.7f
            )
        }
    }

    fun emitSparks(center: Vec3, r: Float, g: Float, b: Float, count: Int = 8) {
        for (i in 0 until count) {
            val dir = Vec3(
                Random.nextFloat() - 0.5f,
                Random.nextFloat() - 0.5f,
                Random.nextFloat() - 0.5f
            ).normalized()
            spawn(
                pos = center,
                vel = dir * (14f + Random.nextFloat() * 24f),
                r = r, g = g, b = b,
                size = 0.42f + Random.nextFloat() * 0.35f,
                maxLife = 0.25f + Random.nextFloat() * 0.28f
            )
        }
    }

    fun emitWarpStreak(shipPos: Vec3, forward: Vec3, right: Vec3, up: Vec3) {
        val rx = (Random.nextFloat() - 0.5f) * 55f
        val ry = (Random.nextFloat() - 0.5f) * 34f
        val start = shipPos + forward * (85f + Random.nextFloat() * 50f) + right * rx + up * ry
        spawn(
            pos = start,
            vel = -forward * 240f,
            r = 0.55f, g = 0.90f, b = 1.0f,
            size = 0.35f,
            maxLife = 0.55f,
            streakLength = 18f
        )
    }

    fun emitSpaceDust(shipVelDir: Vec3, right: Vec3, up: Vec3, speedRatio: Float) {
        val rx = (Random.nextFloat() - 0.5f) * 180f
        val ry = (Random.nextFloat() - 0.5f) * 120f
        val start = shipVelDir * (140f + Random.nextFloat() * 90f) + right * rx + up * ry
        val speed = 60f + speedRatio.coerceIn(0f, 3f) * 120f
        spawn(
            pos = start,
            vel = -shipVelDir * speed,
            r = 0.75f, g = 0.88f, b = 1.0f,
            size = 0.18f,
            maxLife = 0.85f,
            streakLength = 3.5f + speedRatio * 8f
        )
    }

    fun emitRcsJet(nozzlePos: Vec3, exhaustDir: Vec3, count: Int = 2) {
        repeat(count) {
            val jitter = Vec3(
                (Random.nextFloat() - 0.5f) * 3.5f,
                (Random.nextFloat() - 0.5f) * 3.5f,
                (Random.nextFloat() - 0.5f) * 3.5f
            )
            spawn(
                pos = nozzlePos,
                vel = exhaustDir * (26f + Random.nextFloat() * 14f) + jitter,
                r = 0.85f, g = 0.96f, b = 1.0f,
                size = 0.24f,
                maxLife = 0.18f,
                streakLength = 3.2f
            )
        }
    }

    fun emitFuelPurgeFlare(shipTailPos: Vec3, backwardDir: Vec3) {
        repeat(10) {
            val jitter = Vec3(
                (Random.nextFloat() - 0.5f) * 16f,
                (Random.nextFloat() - 0.5f) * 16f,
                (Random.nextFloat() - 0.5f) * 16f
            )
            spawn(
                pos = shipTailPos + jitter * 0.3f,
                vel = backwardDir * (45f + Random.nextFloat() * 35f) + jitter,
                r = 1.0f, g = 0.55f + Random.nextFloat() * 0.35f, b = 0.15f,
                size = 0.95f,
                maxLife = 0.9f + Random.nextFloat() * 0.5f,
                streakLength = 2.5f
            )
        }
    }

    // ---- Section 15: motion-stretched sparks, debris, mining & ice ----

    /** (#710, #736) Sparks that stretch along their velocity while they cool. */
    fun emitMotionStretchedSparks(center: Vec3, dir: Vec3, r: Float, g: Float, b: Float, count: Int = 12) {
        val d = if (dir.lengthSq() > 0.0001f) dir.normalized() else Vec3.UP
        repeat(count) {
            val spread = Vec3(
                (Random.nextFloat() - 0.5f) * 1.3f,
                (Random.nextFloat() - 0.5f) * 1.3f,
                (Random.nextFloat() - 0.5f) * 1.3f
            )
            val v = (d + spread).normalized() * (26f + Random.nextFloat() * 46f)
            spawn(
                pos = center,
                vel = v,
                r = r, g = g, b = b,
                size = 0.30f + Random.nextFloat() * 0.35f,
                maxLife = 0.30f + Random.nextFloat() * 0.55f,
                streakLength = 6f + Random.nextFloat() * 12f
            )
        }
    }

    /** (#741, #728) Chunks of asteroid / hull debris tumbling out of a blow-up. */
    fun emitShatterDebris(center: Vec3, count: Int = 20, scale: Float = 1f, dusty: Boolean = true) {
        repeat(count) {
            val dir = Vec3(
                Random.nextFloat() - 0.5f,
                Random.nextFloat() - 0.5f,
                Random.nextFloat() - 0.5f
            ).normalized()
            val tint = 0.32f + Random.nextFloat() * 0.22f
            spawn(
                pos = center + dir * (4f + Random.nextFloat() * 12f),
                vel = dir * (12f + Random.nextFloat() * 30f) * scale,
                r = if (dusty) tint else tint * 1.5f,
                g = if (dusty) tint * 0.94f else tint * 0.9f,
                b = if (dusty) tint * 0.85f else tint * 0.7f,
                size = (0.7f + Random.nextFloat() * 1.5f) * scale,
                maxLife = 1.2f + Random.nextFloat() * 2.2f,
                streakLength = 1f + Random.nextFloat() * 1.6f
            )
        }
    }

    /** (#712, #729) Scrape sparks when the hull grinds a station or asteroid. */
    fun emitScrapeSparks(contact: Vec3, tangent: Vec3, count: Int = 16) {
        val t = if (tangent.lengthSq() > 0.0001f) tangent.normalized() else Vec3.FORWARD
        repeat(count) {
            val v = (t + Vec3(
                (Random.nextFloat() - 0.5f) * 1.5f,
                Random.nextFloat() * 1.2f,
                (Random.nextFloat() - 0.5f) * 1.5f
            )).normalized() * (18f + Random.nextFloat() * 26f)
            spawn(
                pos = contact,
                vel = v,
                r = 1.0f, g = 0.72f + Random.nextFloat() * 0.2f, b = 0.22f,
                size = 0.24f + Random.nextFloat() * 0.2f,
                maxLife = 0.35f + Random.nextFloat() * 0.4f,
                streakLength = 8f + Random.nextFloat() * 10f
            )
        }
    }

    /** (#734) Mining-laser spark fountain at the rock face. */
    fun emitMiningSparks(impact: Vec3, surfaceNormal: Vec3, count: Int = 14) {
        val n = if (surfaceNormal.lengthSq() > 0.0001f) surfaceNormal.normalized() else Vec3.UP
        repeat(count) {
            val v = (n + Vec3(
                (Random.nextFloat() - 0.5f) * 1.6f,
                (Random.nextFloat() - 0.5f) * 1.6f,
                (Random.nextFloat() - 0.5f) * 1.6f
            )).normalized() * (22f + Random.nextFloat() * 30f)
            spawn(
                pos = impact,
                vel = v,
                r = 0.45f, g = 0.95f, b = 1.0f,
                size = 0.22f + Random.nextFloat() * 0.3f,
                maxLife = 0.28f + Random.nextFloat() * 0.35f,
                streakLength = 5f + Random.nextFloat() * 8f
            )
        }
    }

    /** (#749) Melted ice droplets and steam curling off the canopy. */
    fun emitIceMelt(center: Vec3, count: Int = 14) {
        repeat(count) {
            val dir = Vec3(
                (Random.nextFloat() - 0.5f) * 0.8f,
                -0.2f - Random.nextFloat() * 0.6f,
                (Random.nextFloat() - 0.5f) * 0.8f
            ).normalized()
            spawn(
                pos = center + Vec3(
                    (Random.nextFloat() - 0.5f) * 6f,
                    (Random.nextFloat() - 0.5f) * 6f,
                    (Random.nextFloat() - 0.5f) * 6f
                ),
                vel = dir * (4f + Random.nextFloat() * 9f),
                r = 0.82f, g = 0.92f, b = 1.0f,
                size = 0.35f + Random.nextFloat() * 0.5f,
                maxLife = 0.9f + Random.nextFloat() * 1.4f,
                streakLength = 1f
            )
        }
    }

    /** (#716) Missile exhaust trail pulse. */
    fun emitMissileTrail(tailPos: Vec3, backward: Vec3) {
        repeat(4) {
            spawn(
                pos = tailPos,
                vel = backward * (30f + Random.nextFloat() * 18f),
                r = 0.95f, g = 0.95f, b = 1.0f,
                size = 0.5f + Random.nextFloat() * 0.5f,
                maxLife = 0.6f + Random.nextFloat() * 0.5f,
                streakLength = 3.5f
            )
        }
    }

    /** Global radial drag applied to sparks so they slow down instead of flying forever. */
    var drag: Float = 0.55f
    /** Tumble factor for debris chunks (visual wobble of the streak axes). */
    var tumble: Float = 1.0f

    fun update(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
            } else {
                p.pos = p.pos + p.vel * dt
                // Section 15: exponential drag keeps spark tails believable
                if (drag > 0f) {
                    val damp = (1f - drag * dt).coerceIn(0f, 1f)
                    p.vel = p.vel * damp
                }
            }
        }
    }

    fun clear() {
        for (p in particles) p.active = false
    }
}

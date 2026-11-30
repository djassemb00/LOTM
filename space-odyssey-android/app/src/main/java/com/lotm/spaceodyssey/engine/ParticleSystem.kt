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

    private fun spawn(
        pos: Vec3,
        vel: Vec3,
        r: Float, g: Float, b: Float,
        size: Float,
        maxLife: Float,
        streakLength: Float = 1f
    ) {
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

    fun update(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
            } else {
                p.pos = p.pos + p.vel * dt
            }
        }
    }

    fun clear() {
        for (p in particles) p.active = false
    }
}

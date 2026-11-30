package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.audio.SoundEngine
import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.Mat4
import com.lotm.spaceodyssey.engine.ParticleSystem
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    val soundEngine: SoundEngine? = null
) {
    val stateLock = Any()

    val storySystems: List<StarSystem> = GalaxyGenerator.generateGalaxy()
    private var activeSystem: StarSystem = storySystems[0]

    val player = PlayerState()
    val missions: MutableList<Mission> = GalaxyGenerator.defaultMissions()
    val projectiles = ArrayList<Projectile>(128)
    val lootPods = ArrayList<LootPod>(64)
    val particles = ParticleSystem(450)

    // Settings & state
    var language: Language = Language.AR
    var cameraMode: CameraMode = CameraMode.CHASE
    var gyroEnabled: Boolean = false
    var flightAssist: Boolean = true
    var paused: Boolean = false

    // Real-time flight inputs (set by UI thread)
    @Volatile var stickX: Float = 0f
    @Volatile var stickY: Float = 0f
    @Volatile var throttle: Float = 0.25f
    @Volatile var boostHeld: Boolean = false
    @Volatile var fireLaserHeld: Boolean = false
    @Volatile var mineScanHeld: Boolean = false

    @Volatile private var pendingYawDelta: Float = 0f
    @Volatile private var pendingPitchDelta: Float = 0f
    @Volatile private var pendingRollDelta: Float = 0f

    // Combat / Mining / Nav / Warp runtime state
    var lockedTargetId: String? = null
    var miningBeamTarget: Vec3d? = null
    var miningBeamProgress: Float = 0f
    var warpTimer: Float = 0f
    private var pendingWarpSummary: StarSummary? = null
    var totalTime: Float = 0f

    private var statusBanner: String? = null
    private var statusBannerTimer: Float = 0f
    private var thrusterEmitAccum: Float = 0f

    // Camera matrices updated by renderer for HUD 3D projection
    val lastViewRotMatrix = FloatArray(16).also { Mat4.identity(it) }
    val lastProjMatrix = FloatArray(16).also { Mat4.identity(it) }
    var lastCameraPos: Vec3d = Vec3d.ZERO
    var viewportW: Float = 1280f
    var viewportH: Float = 720f

    init {
        player.pos = initialSpawnPos(activeSystem)
        player.galPosLy = activeSystem.galPosLy
        player.currentSystemSeed = activeSystem.seed
        player.currentSystemIndex = activeSystem.index
        lastCameraPos = player.pos + Vec3d(0.0, 12.0, 42.0)
    }

    fun initialSpawnPos(sys: StarSystem): Vec3d {
        val st = sys.stations.firstOrNull()
        return if (st != null) {
            st.pos + Vec3d(0.0, 1_200.0, 14_500.0)
        } else {
            Vec3d(0.0, 1_200.0, AstronomicalUnits.AU_METERS)
        }
    }

    fun currentSystem(): StarSystem = activeSystem

    fun setActiveSystemDirect(sys: StarSystem) {
        activeSystem = sys
        player.currentSystemIndex = sys.index
        player.currentSystemSeed = sys.seed
        player.galPosLy = sys.galPosLy
    }

    fun addLookDelta(yawRad: Float, pitchRad: Float, rollRad: Float = 0f) {
        pendingYawDelta += yawRad
        pendingPitchDelta += pitchRad
        pendingRollDelta += rollRad
    }

    fun clearHeldInputs() {
        stickX = 0f
        stickY = 0f
        boostHeld = false
        fireLaserHeld = false
        mineScanHeld = false
        pendingYawDelta = 0f
        pendingPitchDelta = 0f
        pendingRollDelta = 0f
    }

    fun showBanner(msg: String, duration: Float = 3.0f) {
        statusBanner = msg
        statusBannerTimer = duration
    }

    fun toggleSupercruise() {
        synchronized(stateLock) {
            if (warpTimer > 0f) return
            player.supercruiseActive = !player.supercruiseActive
            soundEngine?.playClick()
            if (player.supercruiseActive) {
                if (throttle < 0.35f) throttle = 0.65f
                showBanner(
                    Localization.text(language, "تم تفعيل محرك السرعة فوق الضوئية (FSD)", "Supercruise FSD Engaged"),
                    2.2f
                )
            } else {
                showBanner(
                    Localization.text(language, "العودة للطيران دون الضوئي", "Disengaged Supercruise"),
                    1.8f
                )
            }
        }
    }

    fun lockNavigationTarget(targetId: String) {
        synchronized(stateLock) {
            lockedTargetId = targetId
            soundEngine?.playClick()
        }
    }

    fun resetNewGame() {
        synchronized(stateLock) {
            val fresh = PlayerState()
            activeSystem = storySystems[0]
            player.pos = initialSpawnPos(activeSystem)
            player.vel = Vec3d.ZERO
            player.orientation = Quat.IDENTITY
            player.galPosLy = activeSystem.galPosLy
            player.currentSystemIndex = 0
            player.currentSystemSeed = activeSystem.seed
            player.supercruiseActive = false

            player.hullType = ShipHullType.VANGUARD
            UpgradeType.entries.forEach { player.upgrades[it] = 1 }
            player.unlockedShips.clear()
            player.unlockedShips.add(ShipHullType.VANGUARD)
            player.hull = player.maxHull()
            player.shield = player.maxShield()
            player.fuel = player.maxFuel
            player.credits = 1200
            player.xp = 0
            player.level = 1
            player.missiles = player.maxMissiles()
            player.cargo.clear()

            for (sys in storySystems) {
                for (p in sys.planets) {
                    p.scanned = false
                    p.anomalyHarvested = false
                }
            }
            missions.clear()
            missions.addAll(GalaxyGenerator.defaultMissions())
            projectiles.clear()
            lootPods.clear()
            particles.clear()
            lockedTargetId = null
            warpTimer = 0f
            pendingWarpSummary = null
            throttle = 0.25f
            showBanner(Localization.text(language, "بدأت رحلة جديدة في المجرة!", "New galaxy odyssey started!"))
        }
    }

    fun update(rawDt: Float) {
        synchronized(stateLock) {
            val dt = rawDt.coerceIn(0.001f, 0.05f)
            if (paused) return

            totalTime += dt
            if (statusBannerTimer > 0f) {
                statusBannerTimer -= dt
                if (statusBannerTimer <= 0f) statusBanner = null
            }

            val sys = currentSystem()

            // Real-scale slow orbital precession & planetary axial spin
            for (p in sys.planets) {
                p.orbitAngle += p.orbitSpeed * dt
                p.axialSpin += 0.025f * dt
                p.pos = Vec3d(cos(p.orbitAngle) * p.orbitRadiusMeters, 0.0, sin(p.orbitAngle) * p.orbitRadiusMeters)
            }
            for (st in sys.stations) st.spinAngle += 0.12f * dt
            for (wg in sys.warpGates) wg.spinAngle += 0.35f * dt
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                ast.rotAngle += ast.rotSpeed * dt
                if (ast.hitFlash > 0f) ast.hitFlash = (ast.hitFlash - dt * 5f).coerceAtLeast(0f)
            }

            // Galactic Hyperdrive transition
            if (warpTimer > 0f) {
                warpTimer -= dt
                val fwdD = player.orientation.forwardDouble()
                val fwd = fwdD.toVec3()
                val right = player.orientation.right()
                val up = player.orientation.up()
                repeat(3) {
                    particles.emitWarpStreak(Vec3.ZERO, fwd, right, up)
                }
                player.vel = fwdD * 18_000.0
                player.pos = player.pos + player.vel * dt.toDouble()
                particles.update(dt)
                if (warpTimer <= 0f && pendingWarpSummary != null) {
                    completeSystemTransition(pendingWarpSummary!!)
                }
                return
            }

            updatePlayerFlight(dt, sys)
            updateWeaponsAndMining(dt, sys)
            updateProjectiles(dt, sys)
            updateEnemies(dt, sys)
            updateLootPods(dt)
            particles.update(dt)
        }
    }

    private fun updatePlayerFlight(dt: Float, sys: StarSystem) {
        val dyaw = pendingYawDelta
        val dpitch = pendingPitchDelta
        val droll = pendingRollDelta
        pendingYawDelta = 0f
        pendingPitchDelta = 0f
        pendingRollDelta = 0f

        if (abs(dyaw) > 1e-5f || abs(dpitch) > 1e-5f || abs(droll) > 1e-5f) {
            val yawQ = Quat.fromAxisAngle(player.orientation.up(), dyaw)
            val pitchQ = Quat.fromAxisAngle(player.orientation.right(), dpitch)
            val rollQ = Quat.fromAxisAngle(player.orientation.forward(), droll)
            player.orientation = (yawQ * pitchQ * rollQ * player.orientation).normalized()
        }

        if (flightAssist && abs(droll) < 1e-4f) {
            val fwdF = player.orientation.forward()
            if (abs(fwdF.y) < 0.92f) {
                val desiredQ = Quat.lookRotation(fwdF, Vec3.UP)
                player.orientation = player.orientation.slerp(desiredQ, (dt * 1.4f).coerceIn(0f, 0.25f))
            }
        }

        val fwd = player.orientation.forwardDouble()
        val right = player.orientation.rightDouble()

        val canBoost = boostHeld && player.fuel > 0.5f && !player.supercruiseActive
        if (canBoost) {
            player.fuel = (player.fuel - dt * 4.5f).coerceAtLeast(0f)
        } else {
            player.fuel = (player.fuel + dt * 0.45f).coerceAtMost(player.maxFuel)
        }

        // Dynamic gravity-well modulated Supercruise (Frame Shift Drive) vs Sublight Thrusters
        val maxSpd: Double
        if (player.supercruiseActive) {
            // Find closest celestial gravity well
            var minSurfaceDist = (player.pos.length() - sys.sunRadiusMeters).coerceAtLeast(1_000.0)
            for (p in sys.planets) {
                val sd = (player.pos.distanceTo(p.pos) - p.radiusMeters).coerceAtLeast(1_000.0)
                if (sd < minSurfaceDist) minSurfaceDist = sd
            }
            // Check proximity to locked station/gate for safe auto drop-out
            val nearStationDrop = sys.stations.any { it.pos.distanceTo(player.pos) < 18_000.0 }
            val nearGateDrop = sys.warpGates.any { it.pos.distanceTo(player.pos) < 18_000.0 }

            if (minSurfaceDist < 180_000.0 || (throttle > 0.1f && (nearStationDrop || nearGateDrop) && player.vel.length() > 15_000.0)) {
                // Safe orbital drop-out if diving close to station/planet
                if (minSurfaceDist < 60_000.0) {
                    player.supercruiseActive = false
                    player.vel = fwd * 1_200.0
                    showBanner(Localization.text(language, "خروج آمن من السرعة الضوئية", "Safe Supercruise Disengage"), 2.0f)
                }
            }

            // Elite-style continuous gravity-well supercruise curve:
            // Far in deep space (> 0.05 AU): up to maxSupercruiseC() * c
            // Near planets (60 km .. 50,000 km): smoothly ramps down for effortless precision approaches!
            val gravityRatio = (minSurfaceDist / (AstronomicalUnits.AU_METERS * 0.15)).coerceIn(0.0, 1.0)
            val topSupercruiseMps = player.maxSupercruiseC() * AstronomicalUnits.SPEED_OF_LIGHT
            maxSpd = 60_000.0 + topSupercruiseMps * (gravityRatio * gravityRatio)
        } else {
            maxSpd = player.maxSublightSpeed() * (if (canBoost) 2.2 else 1.0)
        }

        val forwardDrive = (throttle + stickY * 0.75f).coerceIn(-0.45f, 1.2f).toDouble()
        val desiredVel = fwd * (forwardDrive * maxSpd) +
            right * (stickX.toDouble() * (if (player.supercruiseActive) maxSpd * 0.15 else maxSpd * 0.55))

        val accelRate = if (player.supercruiseActive) 3.0 else if (flightAssist) 4.2 else 1.4
        player.vel = player.vel.lerp(desiredVel, (dt.toDouble() * accelRate).coerceIn(0.0, 1.0))
        player.pos = player.pos + player.vel * dt.toDouble()

        // Outer system heliopause boundary (100 AU!)
        val distFromSun = player.pos.length()
        val heliopause = AstronomicalUnits.AU_METERS * 100.0
        if (distFromSun > heliopause) {
            player.pos = player.pos.normalized() * heliopause
            player.vel = -player.pos.normalized() * 5_000.0
        }

        // Real-scale Sun & Planet spherical collision shells (keeps camera cleanly outside surface)
        val minSunDist = sys.sunRadiusMeters * 1.01 + 250_000.0
        if (distFromSun < minSunDist) {
            val push = player.pos.normalized()
            player.pos = push * minSunDist
            player.vel = push * 15_000.0
        }
        for (p in sys.planets) {
            val delta = player.pos - p.pos
            val d = delta.length()
            val minD = p.minSafeDistanceMeters()
            if (d < minD && d > 1.0) {
                val n = delta / d
                player.pos = p.pos + n * minD
                player.vel = player.vel + n * 2_000.0
                if (player.supercruiseActive) {
                    player.supercruiseActive = false
                    showBanner(Localization.orbitalZoneMsg(language, Localization.text(language, p.nameAr, p.nameEn)), 2.5f)
                }
            }
        }

        // Local-space thruster particles (emitted relative to player ship!)
        val speed = player.vel.length()
        thrusterEmitAccum += dt * (if (player.supercruiseActive || canBoost) 45f else if (speed > 80.0) 24f else 6f)
        while (thrusterEmitAccum >= 1f) {
            thrusterEmitAccum -= 1f
            val tailLocalOffset = -player.orientation.forward() * 14f
            particles.emitThruster(tailLocalOffset, -player.orientation.forward(), canBoost || player.supercruiseActive)
        }

        if (player.hitFlash > 0f) player.hitFlash = (player.hitFlash - dt * 5f).coerceAtLeast(0f)
        if (player.shieldRegenDelay > 0f) {
            player.shieldRegenDelay -= dt
        } else if (player.shield < player.maxShield()) {
            val regenRate = 8f + (player.upgrades[UpgradeType.SHIELD]!! - 1) * 3.5f
            player.shield = (player.shield + regenRate * dt).coerceAtMost(player.maxShield())
        }

        if (player.laserCooldown > 0f) player.laserCooldown -= dt
        if (player.missileCooldown > 0f) player.missileCooldown -= dt
    }

    private fun updateWeaponsAndMining(dt: Float, sys: StarSystem) {
        val fwdD = player.orientation.forwardDouble()
        val rightD = player.orientation.rightDouble()

        // Pulse Laser Firing (sublight)
        if (fireLaserHeld && !player.supercruiseActive && player.laserCooldown <= 0f) {
            player.laserCooldown = player.hullType.baseFireRate
            var aimDir = fwdD
            val targetEnemy = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive }
            if (targetEnemy != null) {
                val toEnemy = targetEnemy.pos - player.pos
                val dist = toEnemy.length()
                if (dist < 28_000.0 && toEnemy.normalized().dot(fwdD) > 0.72) {
                    val leadTime = dist / 9_500.0
                    val leadPos = targetEnemy.pos + targetEnemy.vel * leadTime
                    aimDir = (leadPos - player.pos).normalized()
                }
            }
            val boltSpeed = 9_500.0
            val dmg = player.laserDamage()
            projectiles.add(
                Projectile(
                    pos = player.pos + rightD * 14.0 + fwdD * 12.0,
                    vel = aimDir * boltSpeed + player.vel * 0.25,
                    isPlayer = true,
                    isMissile = false,
                    targetEnemyId = null,
                    damage = dmg * 0.5f,
                    life = 2.6f,
                    color = Vec3(0.18f, 0.95f, 1.0f)
                )
            )
            projectiles.add(
                Projectile(
                    pos = player.pos - rightD * 14.0 + fwdD * 12.0,
                    vel = aimDir * boltSpeed + player.vel * 0.25,
                    isPlayer = true,
                    isMissile = false,
                    targetEnemyId = null,
                    damage = dmg * 0.5f,
                    life = 2.6f,
                    color = Vec3(0.18f, 0.95f, 1.0f)
                )
            )
            soundEngine?.playLaser()
        }

        // Mining & Real-Scale Planetary Orbital Scan Beam
        miningBeamTarget = null
        miningBeamProgress = 0f
        if (mineScanHeld) {
            val range = player.scanRangeMeters()
            val ast = sys.asteroids
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
            if (ast != null && ast.pos.distanceTo(player.pos) <= range) {
                val toAst = (ast.pos - player.pos).normalized()
                if (toAst.dot(fwdD) > 0.30 || ast.pos.distanceTo(player.pos) < 1_500.0) {
                    miningBeamTarget = ast.pos
                    ast.hp -= player.miningPower() * dt
                    ast.hitFlash = 0.6f
                    miningBeamProgress = (1f - (ast.hp / ast.maxHp)).coerceIn(0f, 1f)
                    soundEngine?.playMiningPulse()
                    if (Random.nextFloat() < 0.35f) {
                        val relAst = (ast.pos - player.pos).toVec3()
                        particles.emitSparks(relAst, ast.oreType.colorR, ast.oreType.colorG, ast.oreType.colorB, 2)
                    }
                    if (!ast.alive) {
                        onAsteroidDestroyed(ast)
                    }
                    return
                }
            }

            // Planetary Orbital Scanner (Real Scale!)
            val planet = sys.planets.minByOrNull { it.pos.distanceTo(player.pos) - it.radiusMeters }
            if (planet != null && planet.pos.distanceTo(player.pos) <= planet.orbitalScanRangeMeters()) {
                val dirToShip = (player.pos - planet.pos).normalized()
                miningBeamTarget = planet.pos + dirToShip * planet.radiusMeters
                if (!planet.scanned) {
                    planet.scanned = true
                    val crReward = 260 + sys.dangerLevel * 80
                    player.credits += crReward
                    gainXp(75)
                    advanceMission(MissionType.SCAN_PLANET, 1)
                    soundEngine?.playPickup()
                    val pName = Localization.text(language, planet.nameAr, planet.nameEn)
                    showBanner(
                        Localization.text(
                            language,
                            "تم مسح $pName بنجاح! +$crReward رصيد",
                            "Scanned $pName! +$crReward CR"
                        )
                    )
                } else if (!planet.anomalyHarvested) {
                    harvestOrbitalAnomalyInternal(planet)
                }
            }
        }
    }

    private fun onAsteroidDestroyed(ast: Asteroid) {
        particles.emitExplosion((ast.pos - player.pos).toVec3(), 18, scale = 5.5f)
        soundEngine?.playExplosion()
        val oreCount = 2 + Random.nextInt(3)
        for (i in 0 until oreCount) {
            val offset = Vec3d(
                (Random.nextDouble() - 0.5) * 180.0,
                (Random.nextDouble() - 0.5) * 180.0,
                (Random.nextDouble() - 0.5) * 180.0
            )
            lootPods.add(
                LootPod(
                    id = "loot_${ast.id}_$i",
                    pos = ast.pos + offset,
                    vel = offset * 0.5,
                    resourceType = ast.oreType,
                    resourceAmount = 1,
                    credits = 20
                )
            )
        }
        gainXp(25)
    }

    fun fireMissile() {
        synchronized(stateLock) {
            if (paused || warpTimer > 0f || player.supercruiseActive) return
            if (player.missiles <= 0) {
                showBanner(Localization.text(language, "نفدت الصواريخ! اشترِ من المحطة", "Out of missiles! Restock at station"), 2f)
                return
            }
            if (player.missileCooldown > 0f) return

            player.missiles -= 1
            player.missileCooldown = 0.65f
            val sys = currentSystem()
            val target = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive }
                ?: sys.enemies.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(player.pos) }

            val fwd = player.orientation.forwardDouble()
            projectiles.add(
                Projectile(
                    pos = player.pos + fwd * 18.0,
                    vel = fwd * 5_500.0 + player.vel * 0.4,
                    isPlayer = true,
                    isMissile = true,
                    targetEnemyId = target?.id,
                    damage = 55f + (player.upgrades[UpgradeType.WEAPON]!! - 1) * 18f,
                    life = 5.2f,
                    color = Vec3(1.0f, 0.55f, 0.15f)
                )
            )
            soundEngine?.playMissile()
        }
    }

    fun cycleLockTarget() {
        synchronized(stateLock) {
            val sys = currentSystem()
            val candidates = sys.enemies.filter { it.alive }
                .sortedBy { it.pos.distanceSqTo(player.pos) }
            if (candidates.isEmpty()) {
                // Fallback to locking nearest planet or station
                val nearestPlanet = sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }
                if (nearestPlanet != null) {
                    lockedTargetId = nearestPlanet.id
                    soundEngine?.playClick()
                    val pName = Localization.text(language, nearestPlanet.nameAr, nearestPlanet.nameEn)
                    showBanner(Localization.text(language, "توجيه الملاحة: $pName", "Nav Locked: $pName"), 1.8f)
                } else {
                    lockedTargetId = null
                }
                return
            }
            val idx = candidates.indexOfFirst { it.id == lockedTargetId }
            val next = candidates[(idx + 1) % candidates.size]
            lockedTargetId = next.id
            soundEngine?.playClick()
            val tName = Localization.text(language, next.nameAr, next.nameEn)
            showBanner(Localization.text(language, "تم تثبيت الهدف: $tName", "Target Locked: $tName"), 1.8f)
        }
    }

    fun toggleCameraMode() {
        synchronized(stateLock) {
            cameraMode = when (cameraMode) {
                CameraMode.CHASE -> CameraMode.COCKPIT
                CameraMode.COCKPIT -> CameraMode.ORBIT
                CameraMode.ORBIT -> CameraMode.CHASE
            }
            soundEngine?.playClick()
        }
    }

    private fun updateProjectiles(dt: Float, sys: StarSystem) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val proj = it.next()
            proj.life -= dt
            if (proj.life <= 0f) {
                it.remove()
                continue
            }

            if (proj.isMissile && proj.targetEnemyId != null) {
                val target = sys.enemies.firstOrNull { it.id == proj.targetEnemyId && it.alive }
                if (target != null) {
                    val desired = (target.pos - proj.pos).normalized() * 6_800.0
                    proj.vel = proj.vel.lerp(desired, (dt * 4.5).coerceIn(0.0, 1.0))
                }
            }

            proj.pos = proj.pos + proj.vel * dt.toDouble()

            if (proj.isPlayer) {
                var hitSomething = false
                for (enemy in sys.enemies) {
                    if (!enemy.alive) continue
                    val hitRadius = 18.0 * enemy.scaleMeters
                    if (proj.pos.distanceSqTo(enemy.pos) <= hitRadius * hitRadius) {
                        damageEnemy(enemy, proj.damage)
                        particles.emitSparks((proj.pos - player.pos).toVec3(), 1f, 0.65f, 0.2f, if (proj.isMissile) 14 else 6)
                        hitSomething = true
                        break
                    }
                }
                if (!hitSomething) {
                    for (ast in sys.asteroids) {
                        if (!ast.alive) continue
                        val r = ast.radiusMeters + 65.0
                        if (proj.pos.distanceSqTo(ast.pos) <= r * r) {
                            ast.hp -= proj.damage * 0.7f
                            ast.hitFlash = 0.7f
                            particles.emitSparks((proj.pos - player.pos).toVec3(), 0.8f, 0.8f, 0.9f, 4)
                            if (!ast.alive) onAsteroidDestroyed(ast)
                            hitSomething = true
                            break
                        }
                    }
                }
                if (hitSomething) it.remove()
            } else {
                if (proj.pos.distanceSqTo(player.pos) <= 180.0 * 180.0) {
                    damagePlayer(proj.damage, sys)
                    particles.emitSparks((proj.pos - player.pos).toVec3(), 1f, 0.25f, 0.25f, 6)
                    it.remove()
                }
            }
        }
    }

    private fun damageEnemy(enemy: EnemyShip, dmg: Float) {
        enemy.hitFlash = 1.0f
        var rem = dmg
        if (enemy.shield > 0f) {
            val absorbed = rem.coerceAtMost(enemy.shield)
            enemy.shield -= absorbed
            rem -= absorbed
        }
        if (rem > 0f) {
            enemy.hp -= rem
        }
        soundEngine?.playHit()

        if (!enemy.alive) {
            particles.emitExplosion((enemy.pos - player.pos).toVec3(), if (enemy.isBoss) 55 else 26, if (enemy.isBoss) 10f else 5f)
            soundEngine?.playExplosion()
            player.credits += enemy.bountyCredits
            gainXp(if (enemy.isBoss) 350 else 95)
            advanceMission(MissionType.BOUNTY, 1)

            val dropType = if (enemy.isBoss) ResourceType.ALIEN_RELICS else ResourceType.DARK_MATTER
            lootPods.add(
                LootPod(
                    id = "loot_enemy_${enemy.id}_${totalTime.toInt()}",
                    pos = enemy.pos,
                    vel = Vec3d(0.0, 20.0, 0.0),
                    resourceType = dropType,
                    resourceAmount = if (enemy.isBoss) 4 else 1,
                    credits = enemy.bountyCredits / 2
                )
            )
            val eName = Localization.text(language, enemy.nameAr, enemy.nameEn)
            showBanner(
                Localization.text(
                    language,
                    "تم إسقاط $eName! +${enemy.bountyCredits} رصيد",
                    "Destroyed $eName! +${enemy.bountyCredits} CR"
                )
            )
        }
    }

    private fun damagePlayer(dmg: Float, sys: StarSystem) {
        player.hitFlash = 1.0f
        player.shieldRegenDelay = 3.2f
        var rem = dmg
        if (player.shield > 0f) {
            val absorbed = rem.coerceAtMost(player.shield)
            player.shield -= absorbed
            rem -= absorbed
        }
        if (rem > 0f) {
            player.hull -= rem
        }
        soundEngine?.playHit()

        if (player.hull <= 0f) {
            particles.emitExplosion(Vec3.ZERO, 32, 6f)
            soundEngine?.playExplosion()
            player.pos = initialSpawnPos(sys)
            player.vel = Vec3d.ZERO
            player.supercruiseActive = false
            player.hull = player.maxHull() * 0.75f
            player.shield = player.maxShield()
            player.fuel = player.maxFuel * 0.8f
            showBanner(Localization.shipDestroyedMsg(language), 4.0f)
        }
    }

    private fun updateEnemies(dt: Float, sys: StarSystem) {
        for (enemy in sys.enemies) {
            if (!enemy.alive) continue
            if (enemy.hitFlash > 0f) enemy.hitFlash = (enemy.hitFlash - dt * 5f).coerceAtLeast(0f)

            val toPlayer = player.pos - enemy.pos
            val dist = toPlayer.length()
            val nearStation = sys.stations.any { enemy.pos.distanceTo(it.pos) < 8_500.0 }

            enemy.aiState = when {
                nearStation || (enemy.shield <= 0f && enemy.hp < enemy.maxHp * 0.28f && dist < 8_000.0) -> EnemyAiState.EVADE
                dist < 52_000.0 && !player.supercruiseActive -> EnemyAiState.ENGAGE
                else -> EnemyAiState.PATROL
            }

            val desiredDir: Vec3d
            val speed: Double
            when (enemy.aiState) {
                EnemyAiState.PATROL -> {
                    enemy.patrolAngle += dt * 0.25f
                    val patrolTarget = enemy.homeAnchor + Vec3d(
                        cos(enemy.patrolAngle.toDouble()) * 6_500.0,
                        0.0,
                        sin(enemy.patrolAngle.toDouble()) * 6_500.0
                    )
                    desiredDir = (patrolTarget - enemy.pos).normalized()
                    speed = 650.0
                }
                EnemyAiState.ENGAGE -> {
                    desiredDir = if (dist > 4_200.0) {
                        toPlayer.normalized()
                    } else {
                        toPlayer.normalized().cross(Vec3d.UP).normalized()
                    }
                    speed = if (enemy.isBoss) 950.0 else 1_350.0
                }
                EnemyAiState.EVADE -> {
                    desiredDir = (enemy.pos - player.pos).normalized()
                    speed = 1_550.0
                }
            }

            val targetQ = Quat.lookRotation(desiredDir.toVec3(), Vec3.UP)
            enemy.orientation = enemy.orientation.slerp(targetQ, (dt * 2.5f).coerceIn(0f, 1f))
            enemy.vel = enemy.vel.lerp(enemy.orientation.forwardDouble() * speed, (dt * 2.4).coerceIn(0.0, 1.0))
            enemy.pos = enemy.pos + enemy.vel * dt.toDouble()

            enemy.fireCooldown -= dt
            if (enemy.aiState == EnemyAiState.ENGAGE && dist < 18_000.0 && enemy.fireCooldown <= 0f) {
                enemy.fireCooldown = if (enemy.isBoss) 0.55f else 1.25f + Random.nextFloat() * 0.5f
                val aim = (player.pos + player.vel * 0.35 - enemy.pos).normalized()
                projectiles.add(
                    Projectile(
                        pos = enemy.pos + aim * (30.0 * enemy.scaleMeters),
                        vel = aim * 7_200.0,
                        isPlayer = false,
                        isMissile = false,
                        targetEnemyId = null,
                        damage = if (enemy.isBoss) 18f else 9f + sys.dangerLevel * 2.2f,
                        life = 2.8f,
                        color = Vec3(1.0f, 0.22f, 0.25f)
                    )
                )
            }
        }
    }

    private fun updateLootPods(dt: Float) {
        val it = lootPods.iterator()
        while (it.hasNext()) {
            val pod = it.next()
            pod.life -= dt
            pod.spinAngle += 2.2f * dt
            if (pod.life <= 0f) {
                it.remove()
                continue
            }
            val toPlayer = player.pos - pod.pos
            val dist = toPlayer.length()
            if (dist < 2_800.0 && dist > 1.0) {
                pod.vel = pod.vel.lerp(toPlayer.normalized() * 1_650.0, (dt * 5.0).coerceIn(0.0, 1.0))
            } else {
                pod.vel = pod.vel * (1.0 - dt * 0.8)
            }
            pod.pos = pod.pos + pod.vel * dt.toDouble()

            if (dist < 260.0) {
                var summary = ""
                if (pod.credits > 0) {
                    player.credits += pod.credits
                    summary += "+${pod.credits} CR "
                }
                if (pod.resourceType != null && pod.resourceAmount > 0) {
                    val added = player.addCargo(pod.resourceType, pod.resourceAmount)
                    if (added > 0) {
                        if (pod.resourceType.isOre) advanceMission(MissionType.MINE, added)
                        val rName = Localization.text(language, pod.resourceType.nameAr, pod.resourceType.nameEn)
                        summary += "+$added $rName"
                    } else {
                        summary = Localization.text(language, "المخزن ممتلئ!", "Cargo Hold Full!")
                    }
                }
                soundEngine?.playPickup()
                if (summary.isNotEmpty()) showBanner(summary.trim(), 2.0f)
                it.remove()
            }
        }
    }

    fun nearestStationInDockRange(): SpaceStation? {
        return currentSystem().stations.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.dockRangeMeters
        }
    }

    fun nearestWarpGateInRange(): WarpGate? {
        return currentSystem().warpGates.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.triggerRangeMeters
        }
    }

    fun nearestOrbitalPlanet(): Planet? {
        return currentSystem().planets.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.orbitalScanRangeMeters()
        }
    }

    fun harvestOrbitalAnomaly() {
        synchronized(stateLock) {
            val planet = nearestOrbitalPlanet() ?: return
            harvestOrbitalAnomalyInternal(planet)
        }
    }

    private fun harvestOrbitalAnomalyInternal(planet: Planet) {
        if (planet.anomalyHarvested) return
        planet.anomalyHarvested = true
        planet.scanned = true
        val added = player.addCargo(planet.anomalyResource, 3)
        val bonusCr = 420 + currentSystem().dangerLevel * 120
        player.credits += bonusCr
        gainXp(110)
        advanceMission(MissionType.SCAN_PLANET, 1)
        soundEngine?.playPickup()
        val pName = Localization.text(language, planet.nameAr, planet.nameEn)
        val rName = Localization.text(language, planet.anomalyResource.nameAr, planet.anomalyResource.nameEn)
        showBanner(
            Localization.text(
                language,
                "استخراج شذوذ $pName: +$added $rName و +$bonusCr رصيد",
                "Harvested $pName Anomaly: +$added $rName & +$bonusCr CR"
            ),
            3.2f
        )
    }

    fun triggerWarpToStorySystem(targetIdx: Int): Boolean {
        if (targetIdx !in storySystems.indices) return false
        val s = storySystems[targetIdx]
        return triggerWarpToSummary(
            StarSummary(
                seed = s.seed,
                storyIndex = s.index,
                nameAr = s.nameAr,
                nameEn = s.nameEn,
                descAr = s.descAr,
                descEn = s.descEn,
                spectralClass = s.spectralClass,
                dangerLevel = s.dangerLevel,
                galPosLy = s.galPosLy,
                sunRadiusMeters = s.sunRadiusMeters,
                starCoreColor = s.starCoreColor,
                starEdgeColor = s.starEdgeColor,
                sunLightColor = s.sunLightColor,
                nebulaA = s.nebulaA,
                nebulaB = s.nebulaB
            )
        )
    }

    fun triggerWarpToSummary(summary: StarSummary): Boolean = synchronized(stateLock) {
        if (summary.seed == currentSystem().seed || warpTimer > 0f) {
            return false
        }
        val nearGate = nearestWarpGateInRange()
        val fuelCost = if (nearGate != null && nearGate.targetSystemSeed == summary.seed) 0f else 18f
        if (player.fuel < fuelCost) {
            showBanner(Localization.text(language, "وقود غير كافٍ للقفز الفائق!", "Insufficient fuel for Hyperjump!"), 2.5f)
            return false
        }
        player.fuel -= fuelCost
        player.supercruiseActive = false
        pendingWarpSummary = summary
        warpTimer = 1.4f
        soundEngine?.playWarp()
        val destName = Localization.text(language, summary.nameAr, summary.nameEn)
        showBanner(Localization.warpStartingMsg(language, destName), 2.5f)
        return true
    }

    private fun completeSystemTransition(summary: StarSummary) {
        val nextSys = ProceduralGalaxy.buildSystemFromSummary(summary, storySystems)
        activeSystem = nextSys
        player.currentSystemIndex = nextSys.index
        player.currentSystemSeed = nextSys.seed
        player.galPosLy = nextSys.galPosLy
        player.supercruiseActive = false

        warpTimer = 0f
        pendingWarpSummary = null
        projectiles.clear()
        lootPods.clear()
        particles.clear()
        lockedTargetId = null

        player.pos = initialSpawnPos(nextSys)
        player.vel = Vec3d.ZERO
        player.orientation = Quat.IDENTITY

        for (enemy in nextSys.enemies) {
            if (!enemy.alive) {
                enemy.hp = enemy.maxHp
                enemy.shield = enemy.maxShield
                enemy.pos = enemy.homeAnchor
            }
        }
        val sysName = Localization.text(language, nextSys.nameAr, nextSys.nameEn)
        showBanner(Localization.text(language, "وصلت إلى $sysName", "Arrived at $sysName"), 3.0f)
    }

    // =========================================================================
    // Economy, Upgrades, Shipyard, Missions
    // =========================================================================

    fun priceAtCurrentStation(res: ResourceType): Int {
        val st = currentSystem().stations.firstOrNull()
        val mult = st?.marketMultipliers?.get(res) ?: 1.0f
        return (res.baseValue * mult).toInt().coerceAtLeast(10)
    }

    fun buyResource(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val unitPrice = priceAtCurrentStation(res)
        val totalCost = unitPrice * amount
        if (player.credits < totalCost || player.freeCargo() < amount) return false
        player.credits -= totalCost
        player.addCargo(res, amount)
        soundEngine?.playPickup()
        return true
    }

    fun sellResource(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val qty = player.removeCargo(res, amount)
        if (qty <= 0) return false
        val earned = priceAtCurrentStation(res) * qty
        player.credits += earned
        soundEngine?.playPickup()
        return true
    }

    fun sellAllCargo(): Int = synchronized(stateLock) {
        var totalEarned = 0
        for (res in ResourceType.entries) {
            val qty = player.cargo[res] ?: 0
            if (qty > 0) {
                totalEarned += priceAtCurrentStation(res) * qty
            }
        }
        if (totalEarned > 0) {
            player.cargo.clear()
            player.credits += totalEarned
            soundEngine?.playPickup()
        }
        return totalEarned
    }

    fun upgradeCost(type: UpgradeType): Int {
        val lvl = player.upgrades[type] ?: 1
        return type.baseCost * lvl * lvl
    }

    fun upgradeSubsystem(type: UpgradeType): Boolean = synchronized(stateLock) {
        val cur = player.upgrades[type] ?: 1
        if (cur >= 5) return false
        val cost = upgradeCost(type)
        if (player.credits < cost) return false
        player.credits -= cost
        player.upgrades[type] = cur + 1
        if (type == UpgradeType.HULL) player.hull = player.maxHull()
        if (type == UpgradeType.SHIELD) player.shield = player.maxShield()
        soundEngine?.playPickup()
        return true
    }

    fun buyOrEquipShip(ship: ShipHullType): Boolean = synchronized(stateLock) {
        if (player.unlockedShips.contains(ship)) {
            player.hullType = ship
            player.hull = player.maxHull()
            player.shield = player.maxShield()
            player.missiles = player.maxMissiles()
            soundEngine?.playClick()
            return true
        }
        if (player.credits < ship.price) return false
        player.credits -= ship.price
        player.unlockedShips.add(ship)
        player.hullType = ship
        player.hull = player.maxHull()
        player.shield = player.maxShield()
        player.missiles = player.maxMissiles()
        soundEngine?.playPickup()
        return true
    }

    fun repairAndRefuel(): Boolean = synchronized(stateLock) {
        val cost = serviceCost()
        if (cost <= 0) {
            player.shield = player.maxShield()
            return true
        }
        if (player.credits < cost) return false
        player.credits -= cost
        player.hull = player.maxHull()
        player.shield = player.maxShield()
        player.fuel = player.maxFuel
        player.missiles = player.maxMissiles()
        soundEngine?.playPickup()
        return true
    }

    fun serviceCost(): Int = synchronized(stateLock) {
        val needHull = (player.maxHull() - player.hull).coerceAtLeast(0f)
        val needFuel = (player.maxFuel - player.fuel).coerceAtLeast(0f)
        val needMissiles = (player.maxMissiles() - player.missiles).coerceAtLeast(0)
        (needHull * 1.2f + needFuel * 1.5f + needMissiles * 45f).toInt()
    }

    fun acceptMission(id: String) {
        synchronized(stateLock) {
            missions.firstOrNull { it.id == id }?.let {
                it.accepted = true
                soundEngine?.playClick()
            }
        }
    }

    fun claimMission(id: String): Boolean = synchronized(stateLock) {
        val m = missions.firstOrNull { it.id == id } ?: return false
        if (!m.isCompleted || m.claimed) return false
        m.claimed = true
        player.credits += m.rewardCredits
        gainXp(m.rewardXp)
        soundEngine?.playPickup()
        return true
    }

    private fun advanceMission(type: MissionType, amount: Int) {
        for (m in missions) {
            if (m.accepted && !m.claimed && m.type == type) {
                m.progress = (m.progress + amount).coerceAtMost(m.targetCount)
            }
        }
    }

    private fun gainXp(amount: Int) {
        player.xp += amount
        var req = player.level * 250
        while (player.xp >= req) {
            player.xp -= req
            player.level += 1
            player.credits += 300
            req = player.level * 250
            showBanner(Localization.text(language, "ترقية مستوى! المستوى ${player.level}", "LEVEL UP! Level ${player.level}"), 3.0f)
        }
    }

    fun createHudSnapshot(): HudSnapshot = synchronized(stateLock) {
        val sys = currentSystem()
        val blips = ArrayList<RadarBlip>(64)

        val invOrient = player.orientation.conjugate()
        val localRadarRange = 75_000.0

        fun addBlip(worldPos: Vec3d, color: Int, size: Float, clampRim: Boolean = true) {
            val diff = worldPos - player.pos
            val dist = diff.length()
            val dirLocal = invOrient.rotateDouble(if (dist > 1.0) diff / dist else Vec3d.FORWARD)
            val normDist = (dist / localRadarRange).coerceIn(0.0, 1.0)
            val scaled = if (clampRim && dist > localRadarRange) dirLocal else dirLocal * normDist
            blips.add(RadarBlip(scaled.x.toFloat(), scaled.y.toFloat(), scaled.z.toFloat(), color, size))
        }

        for (p in sys.planets) addBlip(p.pos, 0xFF38BDF8.toInt(), 5.5f, clampRim = true)
        for (st in sys.stations) addBlip(st.pos, 0xFF22C55E.toInt(), 6.0f, clampRim = true)
        for (wg in sys.warpGates) addBlip(wg.pos, 0xFFA855F7.toInt(), 5.5f, clampRim = true)
        for (e in sys.enemies) {
            if (e.alive) addBlip(e.pos, if (e.isBoss) 0xFFFF1E56.toInt() else 0xFFEF4444.toInt(), if (e.isBoss) 6.5f else 4.2f)
        }
        for (pod in lootPods) addBlip(pod.pos, 0xFFFACC15.toInt(), 3.0f)

        val markers = ArrayList<TargetMarker>(16)
        fun addMarker(id: String, label: String, worldPos: Vec3d, color: Int, hpFrac: Float = -1f, locked: Boolean = false) {
            val rel = worldPos - lastCameraPos
            val proj = Mat4.projectRelativeDouble(rel, lastViewRotMatrix, lastProjMatrix, viewportW, viewportH)
            val distStr = AstronomicalUnits.formatDistance(worldPos.distanceTo(player.pos))
            markers.add(TargetMarker(id, label, distStr, proj, color, hpFrac, locked))
        }

        for (st in sys.stations) {
            addMarker(st.id, Localization.text(language, st.nameAr, st.nameEn), st.pos, 0xFF22C55E.toInt(), locked = st.id == lockedTargetId)
        }
        for (wg in sys.warpGates) {
            addMarker(wg.id, Localization.text(language, wg.nameAr, wg.nameEn), wg.pos, 0xFFC084FC.toInt(), locked = wg.id == lockedTargetId)
        }
        for (p in sys.planets) {
            addMarker(p.id, Localization.text(language, p.nameAr, p.nameEn), p.pos, 0xFF38BDF8.toInt(), locked = p.id == lockedTargetId)
        }
        for (e in sys.enemies) {
            if (!e.alive) continue
            val d = e.pos.distanceTo(player.pos)
            if (d < 55_000.0 || e.id == lockedTargetId) {
                val frac = ((e.hp + e.shield) / (e.maxHp + e.maxShield)).coerceIn(0f, 1f)
                addMarker(
                    e.id,
                    Localization.text(language, e.nameAr, e.nameEn),
                    e.pos,
                    0xFFEF4444.toInt(),
                    frac,
                    e.id == lockedTargetId
                )
            }
        }

        val nearStation = nearestStationInDockRange()
        val nearGate = nearestWarpGateInRange()
        val nearPlanet = nearestOrbitalPlanet()

        val activeMission = missions.firstOrNull { it.accepted && !it.claimed }
        val missionText = activeMission?.let {
            val t = Localization.text(language, it.titleAr, it.titleEn)
            "$t (${it.progress}/${it.targetCount})"
        }

        val galCoordLabel = String.format(
            "GAL (%.0f, %.0f, %.0f) ly",
            sys.galPosLy.x, sys.galPosLy.y, sys.galPosLy.z
        )

        HudSnapshot(
            language = language,
            systemName = Localization.text(language, sys.nameAr, sys.nameEn),
            spectralClass = sys.spectralClass,
            dangerLevel = sys.dangerLevel,
            galCoordLabel = galCoordLabel,
            speedFormatted = AstronomicalUnits.formatSpeed(player.vel.length()),
            supercruiseActive = player.supercruiseActive,
            throttle = throttle,
            boosting = boostHeld && player.fuel > 0.5f,
            hull = player.hull,
            maxHull = player.maxHull(),
            shield = player.shield,
            maxShield = player.maxShield(),
            fuel = player.fuel,
            maxFuel = player.maxFuel,
            credits = player.credits,
            level = player.level,
            missiles = player.missiles,
            maxMissiles = player.maxMissiles(),
            cargoUsed = player.usedCargo(),
            cargoMax = player.maxCargo(),
            radarBlips = blips,
            markers = markers,
            nearStationName = nearStation?.let { Localization.text(language, it.nameAr, it.nameEn) },
            nearWarpGateName = nearGate?.let { Localization.text(language, it.nameAr, it.nameEn) },
            nearWarpTargetSeed = nearGate?.targetSystemSeed ?: -1L,
            nearWarpTargetIndex = nearGate?.targetSystemIndex ?: -1,
            nearOrbitalPlanetName = nearPlanet?.let { Localization.text(language, it.nameAr, it.nameEn) },
            nearOrbitalCanHarvest = nearPlanet != null && !nearPlanet.anomalyHarvested,
            miningActive = miningBeamTarget != null,
            miningProgress = miningBeamProgress,
            warpTimer = warpTimer,
            statusBanner = statusBanner,
            activeMissionText = missionText,
            cameraMode = cameraMode,
            gyroEnabled = gyroEnabled,
            flightAssist = flightAssist
        )
    }
}

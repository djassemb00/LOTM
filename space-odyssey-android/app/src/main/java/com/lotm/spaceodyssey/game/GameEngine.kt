package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.audio.SoundEngine
import com.lotm.spaceodyssey.engine.Mat4
import com.lotm.spaceodyssey.engine.ParticleSystem
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    val soundEngine: SoundEngine? = null
) {
    val stateLock = Any()

    val systems: List<StarSystem> = GalaxyGenerator.generateGalaxy()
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
    @Volatile var stickX: Float = 0f       // Strafe (-1..1)
    @Volatile var stickY: Float = 0f       // Forward/Back (-1..1, +1 = forward)
    @Volatile var throttle: Float = 0.25f  // Cruise throttle (-0.3..1.0)
    @Volatile var boostHeld: Boolean = false
    @Volatile var fireLaserHeld: Boolean = false
    @Volatile var mineScanHeld: Boolean = false

    @Volatile private var pendingYawDelta: Float = 0f
    @Volatile private var pendingPitchDelta: Float = 0f
    @Volatile private var pendingRollDelta: Float = 0f

    // Combat / Mining / Warp runtime state
    var lockedTargetId: String? = null
    var miningBeamTarget: Vec3? = null
    var miningBeamProgress: Float = 0f
    var warpTimer: Float = 0f
    var warpTargetSystemIndex: Int = -1
    var totalTime: Float = 0f

    private var statusBanner: String? = null
    private var statusBannerTimer: Float = 0f
    private var thrusterEmitAccum: Float = 0f

    // Camera matrices updated by renderer for HUD 3D projection
    val lastViewRotMatrix = FloatArray(16).also { Mat4.identity(it) }
    val lastProjMatrix = FloatArray(16).also { Mat4.identity(it) }
    var lastCameraPos: Vec3 = player.pos
    var viewportW: Float = 1280f
    var viewportH: Float = 720f

    fun currentSystem(): StarSystem = systems[player.currentSystemIndex]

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

    fun resetNewGame() {
        synchronized(stateLock) {
            val fresh = PlayerState()
            player.pos = fresh.pos
            player.vel = Vec3.ZERO
            player.orientation = Quat.IDENTITY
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
            player.currentSystemIndex = 0
            player.cargo.clear()

            for (sys in systems) {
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

            // Update planetary orbits & spins
            for (p in sys.planets) {
                p.orbitAngle += p.orbitSpeed * dt
                p.axialSpin += 0.06f * dt
                p.pos = Vec3(cos(p.orbitAngle) * p.orbitRadius, 0f, sin(p.orbitAngle) * p.orbitRadius)
            }
            for (st in sys.stations) st.spinAngle += 0.14f * dt
            for (wg in sys.warpGates) wg.spinAngle += 0.35f * dt
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                ast.rotAngle += ast.rotSpeed * dt
                if (ast.hitFlash > 0f) ast.hitFlash = (ast.hitFlash - dt * 5f).coerceAtLeast(0f)
            }

            // Handle Warp Drive transition
            if (warpTimer > 0f) {
                warpTimer -= dt
                val fwd = player.orientation.forward()
                val right = player.orientation.right()
                val up = player.orientation.up()
                repeat(3) {
                    particles.emitWarpStreak(player.pos, fwd, right, up)
                }
                player.vel = fwd * (player.maxSpeed() * 3.8f)
                player.pos = player.pos + player.vel * dt
                particles.update(dt)
                if (warpTimer <= 0f && warpTargetSystemIndex in systems.indices) {
                    completeSystemTransition(warpTargetSystemIndex)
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
        // Consume accumulated look deltas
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

        // Gentle roll auto-leveling when flight assist is enabled
        if (flightAssist && abs(droll) < 1e-4f) {
            val fwd = player.orientation.forward()
            if (abs(fwd.y) < 0.92f) {
                val desiredQ = Quat.lookRotation(fwd, Vec3.UP)
                player.orientation = player.orientation.slerp(desiredQ, (dt * 1.4f).coerceIn(0f, 0.25f))
            }
        }

        val fwd = player.orientation.forward()
        val right = player.orientation.right()

        val canBoost = boostHeld && player.fuel > 0.5f
        if (canBoost) {
            player.fuel = (player.fuel - dt * 5.5f).coerceAtLeast(0f)
        } else {
            // Slow solar recharge of auxiliary fuel
            player.fuel = (player.fuel + dt * 0.45f).coerceAtMost(player.maxFuel)
        }

        val maxSpd = player.maxSpeed() * (if (canBoost) 1.95f else 1.0f)
        val forwardDrive = (throttle + stickY * 0.75f).coerceIn(-0.45f, 1.2f)
        val desiredVel = fwd * (forwardDrive * maxSpd) + right * (stickX * maxSpd * 0.55f)

        val accelRate = if (flightAssist) 4.2f else 1.4f
        player.vel = player.vel.lerp(desiredVel, (dt * accelRate).coerceIn(0f, 1f))
        player.pos = player.pos + player.vel * dt

        // Keep ship inside star system boundary (soft turnback boundary at 9500)
        val distFromOrigin = player.pos.length()
        if (distFromOrigin > 9500f) {
            player.pos = player.pos.normalized() * 9500f
            player.vel = -player.pos.normalized() * 40f
        }

        // Star & Planet collision prevention
        val minSunDist = sys.sunRadius + 45f
        if (distFromOrigin < minSunDist) {
            val push = player.pos.normalized()
            player.pos = push * minSunDist
            player.vel = push * 55f
        }
        for (p in sys.planets) {
            val delta = player.pos - p.pos
            val d = delta.length()
            val minD = p.radius + 14f
            if (d < minD && d > 0.01f) {
                val n = delta / d
                player.pos = p.pos + n * minD
                player.vel = player.vel + n * 42f
            }
        }

        // Thruster exhaust particles
        val speed = player.vel.length()
        thrusterEmitAccum += dt * (if (canBoost) 45f else if (speed > 18f) 24f else 6f)
        while (thrusterEmitAccum >= 1f) {
            thrusterEmitAccum -= 1f
            val tailPos = player.pos - fwd * 2.3f
            particles.emitThruster(tailPos, -fwd, canBoost)
        }

        // Shield regeneration & hit flash decay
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
        val fwd = player.orientation.forward()
        val right = player.orientation.right()

        // Auto-clear dead locked target
        if (lockedTargetId != null) {
            val enemyAlive = sys.enemies.any { it.id == lockedTargetId && it.alive }
            val astAlive = sys.asteroids.any { it.id == lockedTargetId && it.alive }
            if (!enemyAlive && !astAlive) lockedTargetId = null
        }

        // Pulse Laser Firing
        if (fireLaserHeld && player.laserCooldown <= 0f) {
            player.laserCooldown = player.hullType.baseFireRate
            var aimDir = fwd
            val targetEnemy = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive }
            if (targetEnemy != null) {
                val toEnemy = targetEnemy.pos - player.pos
                val dist = toEnemy.length()
                if (dist < 1300f && toEnemy.normalized().dot(fwd) > 0.72f) {
                    // Subtle smart gimbal assist toward locked target
                    val leadTime = dist / 760f
                    val leadPos = targetEnemy.pos + targetEnemy.vel * leadTime
                    aimDir = (leadPos - player.pos).normalized()
                }
            }
            val boltSpeed = 780f
            val dmg = player.laserDamage()
            // Twin wingtip laser bolts
            projectiles.add(
                Projectile(
                    pos = player.pos + right * 2.1f + fwd * 1.5f,
                    vel = aimDir * boltSpeed + player.vel * 0.25f,
                    isPlayer = true,
                    isMissile = false,
                    targetEnemyId = null,
                    damage = dmg * 0.5f,
                    life = 2.0f,
                    color = Vec3(0.18f, 0.95f, 1.0f)
                )
            )
            projectiles.add(
                Projectile(
                    pos = player.pos - right * 2.1f + fwd * 1.5f,
                    vel = aimDir * boltSpeed + player.vel * 0.25f,
                    isPlayer = true,
                    isMissile = false,
                    targetEnemyId = null,
                    damage = dmg * 0.5f,
                    life = 2.0f,
                    color = Vec3(0.18f, 0.95f, 1.0f)
                )
            )
            soundEngine?.playLaser()
        }

        // Mining & Planetary Orbital Scan Beam
        miningBeamTarget = null
        miningBeamProgress = 0f
        if (mineScanHeld) {
            val range = player.scanRange()
            // Priority 1: Nearest asteroid in forward cone or close proximity
            val ast = sys.asteroids
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
            if (ast != null && ast.pos.distanceTo(player.pos) <= range) {
                val toAst = (ast.pos - player.pos).normalized()
                if (toAst.dot(fwd) > 0.35f || ast.pos.distanceTo(player.pos) < 120f) {
                    miningBeamTarget = ast.pos
                    ast.hp -= player.miningPower() * dt
                    ast.hitFlash = 0.6f
                    miningBeamProgress = (1f - (ast.hp / ast.maxHp)).coerceIn(0f, 1f)
                    soundEngine?.playMiningPulse()
                    if (Random.nextFloat() < 0.35f) {
                        particles.emitSparks(ast.pos, ast.oreType.colorR, ast.oreType.colorG, ast.oreType.colorB, 2)
                    }
                    if (!ast.alive) {
                        onAsteroidDestroyed(ast)
                    }
                    return
                }
            }

            // Priority 2: Planet Orbital Scanner
            val planet = sys.planets.minByOrNull { it.pos.distanceTo(player.pos) - it.radius }
            if (planet != null && planet.pos.distanceTo(player.pos) < planet.radius + 260f) {
                miningBeamTarget = planet.pos + (player.pos - planet.pos).normalized() * planet.radius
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
        particles.emitExplosion(ast.pos, 18, scale = 1.2f)
        soundEngine?.playExplosion()
        val oreCount = 2 + Random.nextInt(3)
        for (i in 0 until oreCount) {
            val offset = Vec3(
                (Random.nextFloat() - 0.5f) * 14f,
                (Random.nextFloat() - 0.5f) * 14f,
                (Random.nextFloat() - 0.5f) * 14f
            )
            lootPods.add(
                LootPod(
                    id = "loot_${ast.id}_$i",
                    pos = ast.pos + offset,
                    vel = offset * 0.8f,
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
            if (paused || warpTimer > 0f) return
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

            val fwd = player.orientation.forward()
            projectiles.add(
                Projectile(
                    pos = player.pos + fwd * 2.5f,
                    vel = fwd * 360f + player.vel * 0.4f,
                    isPlayer = true,
                    isMissile = true,
                    targetEnemyId = target?.id,
                    damage = 55f + (player.upgrades[UpgradeType.WEAPON]!! - 1) * 18f,
                    life = 4.2f,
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
                lockedTargetId = null
                showBanner(Localization.text(language, "لا يوجد أعداء في النطاق", "No hostile targets in sector"), 1.6f)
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

            // Homing missile guidance
            if (proj.isMissile && proj.targetEnemyId != null) {
                val target = sys.enemies.firstOrNull { it.id == proj.targetEnemyId && it.alive }
                if (target != null) {
                    val desired = (target.pos - proj.pos).normalized() * 430f
                    proj.vel = proj.vel.lerp(desired, (dt * 4.5f).coerceIn(0f, 1f))
                }
            }

            proj.pos = proj.pos + proj.vel * dt

            if (proj.isPlayer) {
                // Check hit against enemies
                var hitSomething = false
                for (enemy in sys.enemies) {
                    if (!enemy.alive) continue
                    val hitRadius = 5.5f * enemy.scale
                    if (proj.pos.distanceSqTo(enemy.pos) <= hitRadius * hitRadius) {
                        damageEnemy(enemy, proj.damage)
                        particles.emitSparks(proj.pos, 1f, 0.65f, 0.2f, if (proj.isMissile) 14 else 6)
                        hitSomething = true
                        break
                    }
                }
                if (!hitSomething) {
                    // Also allow shooting asteroids directly with lasers!
                    for (ast in sys.asteroids) {
                        if (!ast.alive) continue
                        val r = ast.radius + 2.5f
                        if (proj.pos.distanceSqTo(ast.pos) <= r * r) {
                            ast.hp -= proj.damage * 0.7f
                            ast.hitFlash = 0.7f
                            particles.emitSparks(proj.pos, 0.8f, 0.8f, 0.9f, 4)
                            if (!ast.alive) onAsteroidDestroyed(ast)
                            hitSomething = true
                            break
                        }
                    }
                }
                if (hitSomething) it.remove()
            } else {
                // Enemy projectile hitting player
                if (proj.pos.distanceSqTo(player.pos) <= 22f) {
                    damagePlayer(proj.damage, sys)
                    particles.emitSparks(proj.pos, 1f, 0.25f, 0.25f, 6)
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
            particles.emitExplosion(enemy.pos, if (enemy.isBoss) 55 else 26, if (enemy.isBoss) 2.2f else 1.1f)
            soundEngine?.playExplosion()
            player.credits += enemy.bountyCredits
            gainXp(if (enemy.isBoss) 350 else 95)
            advanceMission(MissionType.BOUNTY, 1)

            val dropType = if (enemy.isBoss) ResourceType.ALIEN_RELICS else ResourceType.DARK_MATTER
            lootPods.add(
                LootPod(
                    id = "loot_enemy_${enemy.id}_${totalTime.toInt()}",
                    pos = enemy.pos,
                    vel = Vec3(0f, 3f, 0f),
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
            // Emergency respawn at safe station without losing ship upgrades/credits
            particles.emitExplosion(player.pos, 32, 1.4f)
            soundEngine?.playExplosion()
            val safeStation = sys.stations.firstOrNull()
            player.pos = if (safeStation != null) safeStation.pos + Vec3(0f, 40f, 230f) else Vec3(0f, 40f, 1850f)
            player.vel = Vec3.ZERO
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

            // Safe zone around stations prevents spawn camping
            val nearStation = sys.stations.any { enemy.pos.distanceTo(it.pos) < 320f }

            enemy.aiState = when {
                nearStation || (enemy.shield <= 0f && enemy.hp < enemy.maxHp * 0.28f && dist < 450f) -> EnemyAiState.EVADE
                dist < 1650f -> EnemyAiState.ENGAGE
                else -> EnemyAiState.PATROL
            }

            val desiredDir: Vec3
            val speed: Float
            when (enemy.aiState) {
                EnemyAiState.PATROL -> {
                    enemy.patrolAngle += dt * 0.35f
                    val patrolTarget = enemy.homeAnchor + Vec3(cos(enemy.patrolAngle) * 260f, 0f, sin(enemy.patrolAngle) * 260f)
                    desiredDir = (patrolTarget - enemy.pos).normalized()
                    speed = 46f
                }
                EnemyAiState.ENGAGE -> {
                    desiredDir = if (dist > 280f) {
                        toPlayer.normalized()
                    } else {
                        // Orbit/strafe around player
                        toPlayer.normalized().cross(Vec3.UP).normalized()
                    }
                    speed = if (enemy.isBoss) 72f else 98f
                }
                EnemyAiState.EVADE -> {
                    desiredDir = (enemy.pos - player.pos).normalized()
                    speed = 115f
                }
            }

            val targetQ = Quat.lookRotation(desiredDir, Vec3.UP)
            enemy.orientation = enemy.orientation.slerp(targetQ, (dt * 2.5f).coerceIn(0f, 1f))
            enemy.vel = enemy.vel.lerp(enemy.orientation.forward() * speed, (dt * 2.4f).coerceIn(0f, 1f))
            enemy.pos = enemy.pos + enemy.vel * dt

            // Enemy firing
            enemy.fireCooldown -= dt
            if (enemy.aiState == EnemyAiState.ENGAGE && dist < 960f && enemy.fireCooldown <= 0f) {
                enemy.fireCooldown = if (enemy.isBoss) 0.55f else 1.25f + Random.nextFloat() * 0.5f
                val aim = (player.pos + player.vel * 0.35f - enemy.pos).normalized()
                projectiles.add(
                    Projectile(
                        pos = enemy.pos + aim * (3.5f * enemy.scale),
                        vel = aim * 490f,
                        isPlayer = false,
                        isMissile = false,
                        targetEnemyId = null,
                        damage = if (enemy.isBoss) 18f else 9f + sys.dangerLevel * 2.2f,
                        life = 2.4f,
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
            if (dist < 175f && dist > 1f) {
                // Magnetic tractor pull
                pod.vel = pod.vel.lerp(toPlayer.normalized() * 145f, (dt * 5.0f).coerceIn(0f, 1f))
            } else {
                pod.vel = pod.vel * (1f - dt * 0.8f)
            }
            pod.pos = pod.pos + pod.vel * dt

            if (dist < 18f) {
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
            it.pos.distanceTo(player.pos) <= it.dockRange
        }
    }

    fun nearestWarpGateInRange(): WarpGate? {
        return currentSystem().warpGates.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.triggerRange
        }
    }

    fun nearestOrbitalPlanet(): Planet? {
        return currentSystem().planets.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.radius + 145f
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

    fun triggerWarpToSystem(targetIdx: Int): Boolean = synchronized(stateLock) {
        if (targetIdx !in systems.indices || targetIdx == player.currentSystemIndex || warpTimer > 0f) {
            return false
        }
        val nearGate = nearestWarpGateInRange()
        val fuelCost = if (nearGate != null && nearGate.targetSystemIndex == targetIdx) 0f else 18f
        if (player.fuel < fuelCost) {
            showBanner(Localization.text(language, "وقود غير كافٍ للقفز الفائق!", "Insufficient fuel for Hyperjump!"), 2.5f)
            return false
        }
        player.fuel -= fuelCost
        warpTargetSystemIndex = targetIdx
        warpTimer = 1.4f
        soundEngine?.playWarp()
        val destName = Localization.text(language, systems[targetIdx].nameAr, systems[targetIdx].nameEn)
        showBanner(Localization.warpStartingMsg(language, destName), 2.5f)
        return true
    }

    private fun completeSystemTransition(targetIdx: Int) {
        player.currentSystemIndex = targetIdx
        warpTimer = 0f
        warpTargetSystemIndex = -1
        projectiles.clear()
        lootPods.clear()
        particles.clear()
        lockedTargetId = null

        val newSys = currentSystem()
        val station = newSys.stations.firstOrNull()
        player.pos = if (station != null) station.pos + Vec3(-120f, 30f, 240f) else Vec3(0f, 40f, 1850f)
        player.vel = Vec3.ZERO
        player.orientation = Quat.IDENTITY

        // Respawn defeated pirates when entering a fresh system
        for (enemy in newSys.enemies) {
            if (!enemy.alive) {
                enemy.hp = enemy.maxHp
                enemy.shield = enemy.maxShield
                enemy.pos = enemy.homeAnchor
            }
        }
        val sysName = Localization.text(language, newSys.nameAr, newSys.nameEn)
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
        // Top off stats upgraded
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
        val needHull = (player.maxHull() - player.hull).coerceAtLeast(0f)
        val needFuel = (player.maxFuel - player.fuel).coerceAtLeast(0f)
        val needMissiles = (player.maxMissiles() - player.missiles).coerceAtLeast(0)
        val cost = (needHull * 1.2f + needFuel * 1.5f + needMissiles * 45f).toInt()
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
        val radarRange = 4200f

        fun addBlip(worldPos: Vec3, color: Int, size: Float) {
            val rel = invOrient.rotate(worldPos - player.pos)
            val dist = rel.length()
            val clamped = if (dist > radarRange) rel.normalized() else (rel / radarRange)
            blips.add(RadarBlip(clamped.x, clamped.y, clamped.z, color, size))
        }

        for (p in sys.planets) addBlip(p.pos, 0xFF38BDF8.toInt(), 5.5f)
        for (st in sys.stations) addBlip(st.pos, 0xFF22C55E.toInt(), 6.0f)
        for (wg in sys.warpGates) addBlip(wg.pos, 0xFFA855F7.toInt(), 5.5f)
        for (e in sys.enemies) {
            if (e.alive) addBlip(e.pos, if (e.isBoss) 0xFFFF1E56.toInt() else 0xFFEF4444.toInt(), if (e.isBoss) 6.5f else 4.2f)
        }
        for (pod in lootPods) addBlip(pod.pos, 0xFFFACC15.toInt(), 3.0f)

        val markers = ArrayList<TargetMarker>(16)
        fun addMarker(id: String, label: String, worldPos: Vec3, color: Int, hpFrac: Float = -1f, locked: Boolean = false) {
            val rel = worldPos - lastCameraPos
            val proj = Mat4.projectRelative(rel, lastViewRotMatrix, lastProjMatrix, viewportW, viewportH)
            val dist = worldPos.distanceTo(player.pos).toInt()
            markers.add(TargetMarker(id, label, dist, proj, color, hpFrac, locked))
        }

        for (st in sys.stations) {
            addMarker(st.id, Localization.text(language, st.nameAr, st.nameEn), st.pos, 0xFF22C55E.toInt())
        }
        for (wg in sys.warpGates) {
            addMarker(wg.id, Localization.text(language, wg.nameAr, wg.nameEn), wg.pos, 0xFFC084FC.toInt())
        }
        for (p in sys.planets) {
            addMarker(p.id, Localization.text(language, p.nameAr, p.nameEn), p.pos, 0xFF38BDF8.toInt())
        }
        for (e in sys.enemies) {
            if (!e.alive) continue
            val d = e.pos.distanceTo(player.pos)
            if (d < 2600f || e.id == lockedTargetId) {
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

        HudSnapshot(
            language = language,
            systemName = Localization.text(language, sys.nameAr, sys.nameEn),
            dangerLevel = sys.dangerLevel,
            speed = player.vel.length(),
            maxSpeed = player.maxSpeed(),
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

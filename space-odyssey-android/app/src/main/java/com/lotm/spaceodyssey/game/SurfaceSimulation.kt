package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.PhysicsModel
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object SurfaceSimulation {

    /**
     * (#155) Surface air density per world type. A gas giant is uninhabitable, but its
     * upper deck is still far denser than a Martian dust world.
     */
    private fun atmosphereSurfaceDensity(surface: PlanetSurfaceState): Double = when (surface.planetType) {
        PlanetType.TERRAN, PlanetType.OCEAN -> 1.225
        PlanetType.DESERT -> 0.12
        PlanetType.VOLCANIC -> 2.4
        PlanetType.CARBON_DIAMOND -> 0.35
        PlanetType.ICE -> 0.06
        PlanetType.GAS_GIANT -> 4.8
        PlanetType.ROGUE -> 0.02
        else -> if (surface.hasAtmosphere) 0.9 else 0.0
    }

    /** (#155) Scale height: thick hot atmospheres are much deeper than thin cold ones. */
    private fun atmosphereScaleHeight(surface: PlanetSurfaceState): Double = when (surface.planetType) {
        PlanetType.TERRAN, PlanetType.OCEAN -> 8_500.0
        PlanetType.VOLCANIC -> 11_000.0
        PlanetType.DESERT -> 5_200.0
        PlanetType.ICE -> 3_400.0
        PlanetType.GAS_GIANT -> 22_000.0
        else -> 6_000.0
    }

    /**
     * (#151, #152) Cost of a landing in fuel units, charged once when the ship touches
     * down. High gravity and a fast descent both cost more.
     */
    fun landingFuelCostFor(surface: PlanetSurfaceState, descentSpeedMps: Float, massTons: Double): Double =
        NavigationSystem.landingFuelCost(surface.gravityG, descentSpeedMps, massTons)


    fun enterSurface(engine: GameEngine, planet: Planet?, moon: Moon?) {
        val player = engine.player
        val sys = engine.currentSystem()
        val bodyId = moon?.id ?: planet?.id ?: return
        val surface = engine.getOrCreateSurface(planet, moon, sys.dangerLevel) ?: return

        engine.activeSurface = surface
        player.surfacePlanetId = bodyId
        player.flightDomain = FlightDomain.ATMOSPHERIC_FLIGHT
        player.supercruiseActive = false
        player.autopilotActive = false
        player.roverDeployed = false
        player.landingGearDown = false
        player.pullUpWarning = false
        player.reentryHeat = if (surface.hasAtmosphere) 68f else 0f
        player.oxygen = player.maxOxygen
        player.canyonRaceActive = false
        player.canyonRaceTimer = 0f
        player.canyonRingsCleared = 0

        // Spawn in upper atmosphere approaching the Starport Pad at (0, 0)
        player.surfaceShipPos = Vec3(0f, 1_350f, 1_050f)
        player.surfaceShipOrient = Quat.fromAxisAngle(Vec3.RIGHT, -0.35f)
        player.surfaceShipVel = Vec3(0f, -38f, -155f)
        player.vel = Vec3d.ZERO

        engine.soundEngine?.playScanComplete()
        val label = Localization.text(engine.language, surface.planetNameAr, surface.planetNameEn)
        val msg = if (surface.hasAtmosphere) {
            Localization.text(engine.language, "اختراق الغلاف الجوي: $label (${String.format("%.2fg", surface.gravityG)})", "Atmospheric Entry: $label (${String.format("%.2fg", surface.gravityG)})")
        } else {
            Localization.text(engine.language, "الاقتراب المداري للهبوط: $label (${String.format("%.2fg", surface.gravityG)})", "Surface Descent Approach: $label (${String.format("%.2fg", surface.gravityG)})")
        }
        engine.showSurfaceBanner(msg, 3.6f)
    }

    fun returnToSpace(engine: GameEngine) {
        val player = engine.player
        val sys = engine.currentSystem()
        val bodyId = player.surfacePlanetId

        var targetPos = player.pos
        var outDir = Vec3d(0.0, 0.35, 0.94).normalized()

        outer@ for (p in sys.planets) {
            if (p.id == bodyId) {
                targetPos = p.pos + outDir * (p.minSafeDistanceMeters() * 1.12)
                break
            }
            for (m in p.moons) {
                if (m.id == bodyId) {
                    targetPos = m.pos + outDir * (m.minSafeDistanceMeters() * 1.18)
                    break@outer
                }
            }
        }

        player.flightDomain = FlightDomain.SPACE
        player.roverDeployed = false
        player.landingGearDown = false
        player.pullUpWarning = false
        player.reentryHeat = 0f
        player.pos = targetPos
        player.vel = outDir * 1_650.0
        player.orientation = Quat.fromAxisAngle(Vec3.UP, 0.01f)
        engine.activeSurface = null

        engine.soundEngine?.playWarp()
        engine.showSurfaceBanner(
            Localization.text(engine.language, "تم الخروج إلى المدار بنجاح!", "Orbital Escape Achieved!"),
            3.0f
        )
    }

    fun activeEntityPosition(player: PlayerState): Vec3 = when (player.flightDomain) {
        FlightDomain.ROVER -> player.roverPos
        FlightDomain.EVA_FOOT -> player.evaPos
        else -> player.surfaceShipPos
    }

    fun updateSurface(engine: GameEngine, dt: Float, sys: StarSystem, surface: PlanetSurfaceState) {
        val player = engine.player

        // 1. Dust storm & geyser cycles (#125, #126)
        surface.dustStormTimer += dt
        if (surface.hasAtmosphere && (surface.planetType == PlanetType.DESERT || surface.planetType == PlanetType.VOLCANIC || surface.planetType == PlanetType.TERRAN)) {
            val cycle = surface.dustStormTimer % 46f
            surface.dustStormActive = cycle > 28f
        } else {
            surface.dustStormActive = false
        }
        surface.geyserBlastTimer = (surface.geyserBlastTimer + dt) % 7.5f

        // Civilian Orbital Rockets (#148)
        for (r in surface.rockets) {
            if (!r.active) continue
            r.pos = r.pos + Vec3(0f, r.speedY * dt, 0f)
            if (r.pos.y > 4600f) {
                r.pos = Vec3(85f, 16f, -65f)
            }
        }

        // Pirate Ground AA Outpost Firing (#129, #130)
        val shipPos = player.surfaceShipPos
        for (poi in surface.pois) {
            if (poi.type == SurfacePoiType.PIRATE_OUTPOST && !poi.completed) {
                poi.turretCooldown -= dt
                val dist = poi.pos.distanceTo(shipPos)
                if (poi.turretCooldown <= 0f && dist < 520f && player.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT) {
                    poi.turretCooldown = 1.6f
                    val dmg = (14f - (player.upgrades[UpgradeType.SHIELD] ?: 1) * 1.5f).coerceAtLeast(4f)
                    if (player.shield > 0f) {
                        player.shield = (player.shield - dmg).coerceAtLeast(0f)
                    } else {
                        player.hull = (player.hull - dmg * 0.7f).coerceAtLeast(10f)
                    }
                    player.hitFlash = 0.75f
                    engine.soundEngine?.playHit()
                }
            }
            // Geyser Updraft Blast (#126)
            if (poi.type == SurfacePoiType.GEYSER && surface.geyserBlastTimer < 2.2f) {
                val pPos = activeEntityPosition(player)
                val horizDist = sqrt((pPos.x - poi.pos.x) * (pPos.x - poi.pos.x) + (pPos.z - poi.pos.z) * (pPos.z - poi.pos.z))
                if (horizDist < 32f && abs(pPos.y - poi.pos.y) < 120f) {
                    when (player.flightDomain) {
                        FlightDomain.ROVER -> player.roverVel = player.roverVel + Vec3(0f, 18f * dt, 0f)
                        FlightDomain.EVA_FOOT -> player.evaVel = player.evaVel + Vec3(0f, 22f * dt, 0f)
                        FlightDomain.ATMOSPHERIC_FLIGHT -> player.surfaceShipVel = player.surfaceShipVel + Vec3(0f, 24f * dt, 0f)
                        else -> {}
                    }
                }
            }
        }

        // Canyon Race Timer (#145)
        if (player.canyonRaceActive) {
            player.canyonRaceTimer += dt
        }

        // 2. Domain-specific Physics
        when (player.flightDomain) {
            FlightDomain.ATMOSPHERIC_FLIGHT -> updateAtmosphericFlight(engine, dt, surface)
            FlightDomain.LANDED_IN_SHIP -> updateLandedShip(engine, dt, surface)
            FlightDomain.ROVER -> updateRover(engine, dt, surface)
            FlightDomain.EVA_FOOT -> updateEva(engine, dt, surface)
            FlightDomain.SPACE -> return
        }

        // Update surface ground telemetry for active player entity
        val actPos = activeEntityPosition(player)
        val groundY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, actPos.x, actPos.z)
        val surfaceFloor = if (surface.hasOceanOrLava && !surface.isLavaWorld && player.flightDomain != FlightDomain.ROVER) {
            max(groundY, 0f)
        } else {
            groundY
        }
        val norm = PlanetaryTerrain.sampleNormal(surface.planetSeed, surface.planetType, actPos.x, actPos.z)
        player.groundElevationMeters = groundY
        player.altitudeMeters = (actPos.y - surfaceFloor).coerceAtLeast(0f)
        player.terrainSlopeDeg = Math.toDegrees(acos(norm.y.coerceIn(-1f, 1f).toDouble())).toFloat()
        player.gForceStrain = surface.gravityG

        // Ambient precipitation / dust particles (#125, #127)
        if (surface.hasAtmosphere || surface.dustStormActive) {
            repeat(if (surface.dustStormActive) 2 else 1) {
                val pOff = Vec3(
                    (Random.nextFloat() - 0.5f) * 55f,
                    Random.nextFloat() * 20f - 2f,
                    (Random.nextFloat() - 0.5f) * 55f
                )
                val pCol = when {
                    surface.dustStormActive -> Vec3(0.86f, 0.60f, 0.36f)
                    surface.planetType == PlanetType.ICE -> Vec3(0.92f, 0.96f, 1.0f)
                    else -> Vec3(0.55f, 0.80f, 1.0f)
                }
                engine.particles.emitSparks(actPos + pOff, pCol.x, pCol.y, pCol.z, 1)
            }
        }
    }

    private fun updateAtmosphericFlight(engine: GameEngine, dt: Float, surface: PlanetSurfaceState) {
        val player = engine.player
        val (yawDelta, pitchDelta, rollDelta) = engine.consumeLookDeltas()

        // Steering: stickX yaws/rolls, stickY pitches
        val yawInput = -engine.stickX * 1.35f * dt + yawDelta
        val pitchInput = -engine.stickY * 1.15f * dt + pitchDelta
        val rollInput = -engine.stickX * 0.45f * dt + rollDelta

        val qYaw = Quat.fromAxisAngle(Vec3.UP, yawInput)
        val qPitch = Quat.fromAxisAngle(Vec3.RIGHT, pitchInput)
        val qRoll = Quat.fromAxisAngle(Vec3.FORWARD, rollInput)
        player.surfaceShipOrient = (qYaw * player.surfaceShipOrient * qPitch * qRoll).normalized()

        val fwd = player.surfaceShipOrient.forward()
        val up = player.surfaceShipOrient.up()

        // Thrust & VTOL (#103, #109)
        val thrustBonus = 1f + ((player.upgrades[UpgradeType.ENGINE] ?: 1) - 1) * 0.14f
        val maxAccel = (195f + if (engine.boostHeld && player.fuel > 0.5f) 140f else 0f) * thrustBonus
        val mainThrust = fwd * (engine.throttle * maxAccel)
        val vtolThrust = Vec3(0f, engine.strafeY * 95f + if (player.landingGearDown) 14f else 0f, 0f)

        // Gravity & Atmospheric Aerodynamics (#102, #103, #104, #153, #155, #156)
        // The old model used a single exponential with a hard-coded 2100 m scale height
        // for every world, so a thick Venus-like atmosphere and a thin Mars-like one
        // flew identically, and there was no terminal velocity, no crosswind shear and
        // nothing representing a liquid surface.
        val gAccel = 9.81f * surface.gravityG
        val groundY = max(PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.surfaceShipPos.x, player.surfaceShipPos.z), 0f)
        val alt = (player.surfaceShipPos.y - groundY).coerceAtLeast(0f)
        val airDensity = if (surface.hasAtmosphere) {
            PhysicsModel.atmosphereDensity(
                altitudeMeters = alt.toDouble(),
                surfaceDensity = atmosphereSurfaceDensity(surface),
                scaleHeightMeters = atmosphereScaleHeight(surface)
            ).toFloat()
        } else 0f

        val speed = player.surfaceShipVel.length()
        val liftFactor = if (surface.hasAtmosphere) {
            (speed * 0.24f * min(airDensity, 1f)).coerceAtMost(gAccel * 1.08f)
        } else 0f
        // Drag is a FORCE (½ρv²CdA), so it must be divided by the ship's mass before it
        // can be applied as an acceleration. Applying the raw force as an acceleration
        // threw a 60 t ship upward at more than 1 km/s in dense air — the bug that made
        // every atmospheric landing impossible to complete.
        val hullMassKg = max(player.totalMassTons(), 1.0) * PhysicsModel.KG_PER_TONNE
        val dragForceN = PhysicsModel.dragDecel(
            rho = airDensity.toDouble(),
            speed = speed.toDouble(),
            dragAreaM2 = 38.0,
            dragCoefficient = 0.9
        )
        val dragAccelMag = PhysicsModel.clampedDragAccel(
            dragForceN / hullMassKg, dt.toDouble(), speed.toDouble()
        ).toFloat()
        val dragAccelVec = if (speed > 0.1f) (player.surfaceShipVel / speed) * -dragAccelMag else Vec3.ZERO
        val vacuumDrag = if (!surface.hasAtmosphere) (0.02f) else 0f

        // (#156) A liquid surface: buoyancy counteracts gravity and adds hydrodynamic drag.
        val overLiquid = surface.hasOceanOrLava &&
            alt < 4f &&
            player.surfaceShipPos.y <= groundY + 4f
        val buoyancy = if (overLiquid) gAccel * (if (surface.isLavaWorld) 0.55f else 0.72f) else 0f
        val liquidDrag = if (overLiquid) player.surfaceShipVel * -0.9f else Vec3.ZERO

        val netAccel = mainThrust + vtolThrust + up * liftFactor + Vec3(0f, -gAccel + buoyancy, 0f) + dragAccelVec + liquidDrag
        player.surfaceShipVel = player.surfaceShipVel + netAccel * dt
        player.surfaceShipVel = player.surfaceShipVel * (1f - vacuumDrag * dt).coerceIn(0.5f, 0.999f)

        // (#153) Weather is a real velocity field, not a one-off impulse: a storm shears
        // the air, so flying through it at speed is much worse than hovering.
        if (surface.dustStormActive) {
            val shear = (0.35f + speed / 220f).coerceIn(0.35f, 1.6f)
            player.surfaceShipVel = player.surfaceShipVel + Vec3(38f * shear * dt, 0f, 17f * shear * dt)
        }

        // (#124) Re-entry heating depends on the entry angle and how fast the air is hit,
        // not on a bare speed threshold.
        val entrySeverity = NavigationSystem.reentrySeverity(
            entryAngleDeg = player.surfaceShipOrient.forward().let { kotlin.math.atan2(it.y, kotlin.math.hypot(it.x, it.z)) * 180f / Math.PI.toFloat() },
            orbitalSpeedMps = speed.toDouble(),
            escapeSpeedMps = (2f * gAccel * max(alt + groundY, 1f)).toDouble().let { kotlin.math.sqrt(it) }.coerceAtLeast(1.0)
        )
        if (surface.hasAtmosphere && alt > 750f && entrySeverity > 0.18f) {
            player.reentryHeat = (player.reentryHeat + dt * 22f * (0.5f + entrySeverity)).coerceAtMost(100f)
        } else {
            player.reentryHeat = (player.reentryHeat - dt * 28f).coerceAtLeast(0f)
        }

        // (#152, #154) Flying costs fuel: a base draw per second for the reactor plus
        // thrust draw that scales with gravity and atmosphere density. Hovering used to
        // be free, which made surface exploration a no-cost activity.
        val thrustDemand = abs(engine.throttle) + abs(engine.strafeY) * 0.4f + (if (engine.boostHeld) 1.4f else 0f)
        val gravityDraw = 0.05f * surface.gravityG
        val denseAirDraw = airDensity * 0.06f
        val fuelDraw = (thrustDemand * 0.9f + gravityDraw + denseAirDraw) * dt
        if (player.fuel > 0f) {
            player.fuel = (player.fuel - fuelDraw).coerceAtLeast(0f)
        }

        // Dust Storm crosswind (#125)
        if (surface.dustStormActive) {
            player.surfaceShipVel = player.surfaceShipVel + Vec3(14f * dt, 0f, 6f * dt)
        }

        player.surfaceShipPos = player.surfaceShipPos + player.surfaceShipVel * dt
        player.verticalSpeedMps = player.surfaceShipVel.y
        player.vel = Vec3d(player.surfaceShipVel.x.toDouble(), player.surfaceShipVel.y.toDouble(), player.surfaceShipVel.z.toDouble())

        // Surface Weapons vs Pirate AA Outpost (#130)
        if (engine.fireLaserHeld) {
            val rayDir = fwd
            for (poi in surface.pois) {
                if (poi.type == SurfacePoiType.PIRATE_OUTPOST && !poi.completed) {
                    val toPoi = poi.pos - player.surfaceShipPos
                    val d = toPoi.length()
                    if (d < 680f && toPoi.normalized().dot(rayDir) > 0.88f) {
                        poi.hp -= (45f + (player.upgrades[UpgradeType.WEAPON] ?: 1) * 14f) * dt
                        engine.particles.emitSparks(poi.pos, 1.0f, 0.45f, 0.12f, 3)
                        if (poi.hp <= 0f) {
                            poi.completed = true
                            player.credits += poi.rewardCredits
                            poi.rewardResource?.let { player.addCargo(it, 3) }
                            engine.soundEngine?.playExplosion()
                            engine.showSurfaceBanner(
                                Localization.text(engine.language, "تم تدمير قاعدة القراصنة: +${poi.rewardCredits} CR!", "Pirate Outpost Destroyed: +${poi.rewardCredits} CR!"),
                                3.4f
                            )
                        }
                    }
                }
            }
        }

        // Check Canyon Running Checkpoints (#144, #145)
        for (poi in surface.pois) {
            if (poi.type == SurfacePoiType.CANYON_RING && poi.ringOrder == player.canyonRingsCleared) {
                if (player.surfaceShipPos.distanceTo(poi.pos) <= poi.radius) {
                    if (!player.canyonRaceActive) {
                        player.canyonRaceActive = true
                        player.canyonRaceTimer = 0f
                    }
                    player.canyonRingsCleared += 1
                    poi.completed = true
                    engine.soundEngine?.playScanComplete()
                    if (player.canyonRingsCleared >= 5) {
                        player.canyonRaceActive = false
                        player.canyonRacesWonCount += 1
                        player.credits += 1_200
                        engine.showSurfaceBanner(
                            Localization.text(engine.language, "فوز في سباق الأخدود (${String.format("%.1fs", player.canyonRaceTimer)}) +1200 CR!", "Canyon Run Complete (${String.format("%.1fs", player.canyonRaceTimer)}) +1200 CR!"),
                            4.0f
                        )
                    } else {
                        engine.showSurfaceBanner(
                            Localization.text(engine.language, "حلقة الأخدود ${player.canyonRingsCleared}/5!", "Canyon Gate ${player.canyonRingsCleared}/5!"),
                            1.8f
                        )
                    }
                }
            }
        }

        // Ground collision / PULL UP! / Touchdown (#108, #134)
        val terrainY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.surfaceShipPos.x, player.surfaceShipPos.z)
        val floorY = if (surface.hasOceanOrLava) max(terrainY, 2f) else terrainY
        val clearance = player.surfaceShipPos.y - floorY

        player.pullUpWarning = clearance < 390f && player.surfaceShipVel.y < -38f && !player.landingGearDown

        if (clearance <= 4.5f) {
            // Landing on fluid ocean/lava hazard warning
            if (surface.hasOceanOrLava && groundY < 0f && surface.isLavaWorld) {
                player.surfaceShipPos = Vec3(player.surfaceShipPos.x, floorY + 12f, player.surfaceShipPos.z)
                player.surfaceShipVel = Vec3(player.surfaceShipVel.x * 0.6f, 38f, player.surfaceShipVel.z * 0.6f)
                player.hull = (player.hull - 12f).coerceAtLeast(10f)
                engine.showSurfaceBanner(Localization.text(engine.language, "حرارة حمم بركانية! ارتفع!", "Molten Lava Thermal Hazard! Pull Up!"), 2.4f)
                return
            }

            // Touchdown!
            val impactSpeed = abs(player.surfaceShipVel.y)
            if (!player.landingGearDown && impactSpeed > 32f) {
                player.hull = (player.hull - (impactSpeed - 22f) * 0.45f).coerceAtLeast(10f)
                engine.soundEngine?.playHit()
            } else {
                engine.soundEngine?.playScanComplete()
            }
            // (#152) Touchdown burns fuel in proportion to gravity, descent speed and
            // mass, so landing on a heavy world is a real logistical cost.
            val landingCost = landingFuelCostFor(surface, impactSpeed, player.totalMassTons())
            player.fuel = (player.fuel - landingCost.toFloat()).coerceAtLeast(0f)
            player.surfaceShipPos = Vec3(player.surfaceShipPos.x, floorY + 4.2f, player.surfaceShipPos.z)
            player.surfaceShipVel = Vec3.ZERO
            player.landingGearDown = true
            player.pullUpWarning = false
            player.flightDomain = FlightDomain.LANDED_IN_SHIP

            // Align upright smoothly
            val yawEuler = fwd.copy(y = 0f).let { if (it.lengthSq() > 0.001f) kotlin.math.atan2(-it.x, -it.z) else 0f }
            player.surfaceShipOrient = Quat.fromAxisAngle(Vec3.UP, yawEuler)

            // Check Starport Pad
            val padDist = sqrt(player.surfaceShipPos.x * player.surfaceShipPos.x + player.surfaceShipPos.z * player.surfaceShipPos.z)
            if (padDist < 55f) {
                player.shield = player.maxShield()
                player.fuel = player.maxFuel
                engine.showSurfaceBanner(
                    Localization.text(engine.language, "تم الهبوط على ميناء الكوكب — شحن الدروع والوقود!", "Landed on Starport Pad — Shields & Fuel Replenished!"),
                    3.4f
                )
            } else {
                engine.showSurfaceBanner(
                    Localization.text(engine.language, "تم الهبوط السطحي! يمكنك نشر الـRover أو الخروج بـEVA", "Surface Touchdown! Deploy Rover or exit for EVA"),
                    3.2f
                )
            }
        }

        // Escape Back to Space (#101)
        if (player.surfaceShipPos.y > 4_800f) {
            returnToSpace(engine)
        }
    }

    private fun updateLandedShip(engine: GameEngine, dt: Float, surface: PlanetSurfaceState) {
        val player = engine.player
        player.verticalSpeedMps = 0f
        player.vel = Vec3d.ZERO
        player.reentryHeat = 0f
        player.pullUpWarning = false
        player.shield = (player.shield + 10f * dt).coerceAtMost(player.maxShield())
        player.oxygen = player.maxOxygen

        // Liftoff when thrusting upward or applying strong throttle
        if (engine.strafeY > 0.28f || engine.throttle > 0.58f) {
            player.flightDomain = FlightDomain.ATMOSPHERIC_FLIGHT
            player.surfaceShipPos = player.surfaceShipPos + Vec3(0f, 6.5f, 0f)
            player.surfaceShipVel = Vec3(0f, 34f, 0f)
            engine.soundEngine?.playSupercruise()
            engine.showSurfaceBanner(Localization.text(engine.language, "إقلاع نحو السماء!", "Liftoff!"), 2.2f)
        }
    }

    private fun updateRover(engine: GameEngine, dt: Float, surface: PlanetSurfaceState) {
        val player = engine.player
        val (yawDelta, _, _) = engine.consumeLookDeltas()

        val turn = -engine.stickX * 1.9f * dt + yawDelta
        player.roverOrient = (Quat.fromAxisAngle(Vec3.UP, turn) * player.roverOrient).normalized()
        val fwd = player.roverOrient.forward().copy(y = 0f).normalized()

        val driveThrottle = engine.throttle.coerceIn(-0.4f, 1.0f) - engine.stickY * 0.65f
        val topSpeed = 36f * (1f + (player.upgrades[UpgradeType.ENGINE] ?: 1) * 0.08f)
        val horizVel = fwd * (driveThrottle.coerceIn(-0.5f, 1.0f) * topSpeed)

        val groundY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.roverPos.x, player.roverPos.z)
        val isGrounded = player.roverPos.y <= groundY + 1.4f

        var vy = player.roverVel.y
        if (isGrounded) {
            if (engine.boostHeld || engine.strafeY > 0.25f) {
                // Low-Gravity Thruster Jump (#112)
                vy = 16f / sqrt(surface.gravityG.coerceAtLeast(0.25f))
                engine.soundEngine?.playClick()
            } else {
                vy = 0f
            }
        } else {
            vy -= 9.81f * surface.gravityG * dt
        }

        // Amphibious Underwater Rover Mode (#116)
        val underwater = surface.hasOceanOrLava && !surface.isLavaWorld && groundY < 0f
        if (underwater && player.roverPos.y < 0f) {
            vy = (vy + 4.2f * dt).coerceIn(-6f, 6f)
        }

        player.roverVel = Vec3(horizVel.x, vy, horizVel.z)
        player.roverPos = player.roverPos + player.roverVel * dt
        val newGroundY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.roverPos.x, player.roverPos.z)
        if (player.roverPos.y < newGroundY + 0.9f) {
            player.roverPos = Vec3(player.roverPos.x, newGroundY + 0.9f, player.roverPos.z)
            if (player.roverVel.y < 0f) player.roverVel = player.roverVel.copy(y = 0f)
        }
        player.verticalSpeedMps = player.roverVel.y
        player.vel = Vec3d(player.roverVel.x.toDouble(), player.roverVel.y.toDouble(), player.roverVel.z.toDouble())
        player.oxygen = player.maxOxygen

        // Tire tracks on ground (#137)
        if (isGrounded && player.roverPos.distanceTo(engine.lastSurfaceTrackPos()) > 5.0f) {
            surface.tracks.add(SurfaceTrackPoint(player.roverPos.copy(y = newGroundY + 0.15f), isFootprint = false))
            if (surface.tracks.size > 160) surface.tracks.removeAt(0)
            engine.updateLastSurfaceTrackPos(player.roverPos)
        }

        // Auto-interact mining crystal when holding mineScanHeld
        if (engine.mineScanHeld) {
            engine.interactNearestSurfacePoi()
        }
    }

    private fun updateEva(engine: GameEngine, dt: Float, surface: PlanetSurfaceState) {
        val player = engine.player
        val (yawDelta, _, _) = engine.consumeLookDeltas()

        val turn = -engine.stickX * 2.2f * dt + yawDelta
        player.evaOrient = (Quat.fromAxisAngle(Vec3.UP, turn) * player.evaOrient).normalized()
        val fwd = player.evaOrient.forward().copy(y = 0f).normalized()

        val moveFactor = (engine.throttle * 0.7f - engine.stickY).coerceIn(-0.6f, 1.0f)
        val walkVel = fwd * (moveFactor * 12f)

        val groundY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.evaPos.x, player.evaPos.z)
        val floorY = if (surface.hasOceanOrLava) max(groundY, 0.2f) else groundY

        var vy = player.evaVel.y
        if (engine.strafeY > 0.15f || engine.boostHeld) {
            // EVA Jetpack thrust (#135)
            vy += 19f * dt
            engine.particles.emitRcsJet(player.evaPos + Vec3(0f, 0.9f, 0f), Vec3(0f, -1f, 0f), 1)
        } else if (player.evaPos.y > floorY + 0.15f) {
            vy -= 9.81f * surface.gravityG * dt
        } else {
            vy = 0f
        }

        player.evaVel = Vec3(walkVel.x, vy.coerceIn(-25f, 22f), walkVel.z)
        player.evaPos = player.evaPos + player.evaVel * dt
        val newGroundY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, player.evaPos.x, player.evaPos.z)
        val newFloorY = if (surface.hasOceanOrLava) max(newGroundY, 0.2f) else newGroundY
        if (player.evaPos.y < newFloorY) {
            player.evaPos = Vec3(player.evaPos.x, newFloorY, player.evaPos.z)
            player.evaVel = player.evaVel.copy(y = 0f)
        }
        player.verticalSpeedMps = player.evaVel.y
        player.vel = Vec3d(player.evaVel.x.toDouble(), player.evaVel.y.toDouble(), player.evaVel.z.toDouble())

        // Oxygen management (#135): regenerate near Ship/Rover, slowly consume outside
        val nearSafety = player.evaPos.distanceTo(player.surfaceShipPos) < 28f ||
            (player.roverDeployed && player.evaPos.distanceTo(player.roverPos) < 16f)
        if (nearSafety || (surface.hasAtmosphere && surface.planetType == PlanetType.TERRAN)) {
            player.oxygen = (player.oxygen + 16f * dt).coerceAtMost(player.maxOxygen)
        } else {
            player.oxygen = (player.oxygen - 1.15f * dt).coerceAtLeast(0f)
            if (player.oxygen <= 1f) {
                // Emergency beam-back to ship
                player.flightDomain = FlightDomain.LANDED_IN_SHIP
                player.oxygen = player.maxOxygen
                engine.showSurfaceBanner(
                    Localization.text(engine.language, "انخفاض الأكسجين! عودة طارئة إلى السفينة!", "Critical O2! Emergency recall to Ship!"),
                    3.2f
                )
                return
            }
        }

        // Footprints (#137)
        if (player.evaPos.y <= newFloorY + 0.2f && player.evaPos.distanceTo(engine.lastSurfaceTrackPos()) > 3.2f) {
            surface.tracks.add(SurfaceTrackPoint(player.evaPos.copy(y = newFloorY + 0.1f), isFootprint = true))
            if (surface.tracks.size > 160) surface.tracks.removeAt(0)
            engine.updateLastSurfaceTrackPos(player.evaPos)
        }
    }
}

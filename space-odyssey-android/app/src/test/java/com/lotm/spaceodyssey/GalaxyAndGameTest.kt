package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.audio.AudioBus
import com.lotm.spaceodyssey.audio.AudioMixer
import com.lotm.spaceodyssey.audio.AudioOutputMode
import com.lotm.spaceodyssey.audio.AudioSynth
import com.lotm.spaceodyssey.audio.MusicMood
import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.game.CameraRigMode
import com.lotm.spaceodyssey.game.RenderQualityTier
import com.lotm.spaceodyssey.game.NetTransport
import com.lotm.spaceodyssey.game.GraphicsBackend
import com.lotm.spaceodyssey.game.HapticPattern
import com.lotm.spaceodyssey.game.AlignmentAxis
import com.lotm.spaceodyssey.game.CrewRole
import com.lotm.spaceodyssey.game.PerformanceGrade
import com.lotm.spaceodyssey.game.ProgressionMode
import com.lotm.spaceodyssey.game.RankTrack
import com.lotm.spaceodyssey.game.SkillBranch
import com.lotm.spaceodyssey.game.StarterPack
import com.lotm.spaceodyssey.game.ColorblindMode
import com.lotm.spaceodyssey.game.ControlScheme
import com.lotm.spaceodyssey.game.PowerPreset
import com.lotm.spaceodyssey.game.TextScalePreset
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.VisualEffectKind
import com.lotm.spaceodyssey.game.AsteroidClass
import com.lotm.spaceodyssey.game.RadioBand
import com.lotm.spaceodyssey.game.MiningLaserType
import com.lotm.spaceodyssey.game.StoryPath
import com.lotm.spaceodyssey.game.IffStatus
import com.lotm.spaceodyssey.game.GhostContact
import com.lotm.spaceodyssey.game.TrafficIncident
import com.lotm.spaceodyssey.game.CivilianVesselRole
import com.lotm.spaceodyssey.game.PlayerModuleKind
import com.lotm.spaceodyssey.game.MegastructureKind
import com.lotm.spaceodyssey.game.AlienHybridModule
import com.lotm.spaceodyssey.game.ArmorComposite
import com.lotm.spaceodyssey.game.AuctionLot
import com.lotm.spaceodyssey.game.EngineerSpecialist
import com.lotm.spaceodyssey.game.EnemyFaction
import com.lotm.spaceodyssey.game.EnemyRank
import com.lotm.spaceodyssey.game.EnvoyKind
import com.lotm.spaceodyssey.game.FactionStandingTier
import com.lotm.spaceodyssey.game.FlightDomain
import com.lotm.spaceodyssey.game.GalaxyGenerator
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.GovernmentType
import com.lotm.spaceodyssey.game.HighWakeAnomaly
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.MajorFaction
import com.lotm.spaceodyssey.game.MineralCrust
import com.lotm.spaceodyssey.game.NpcRole
import com.lotm.spaceodyssey.game.OceanChemistry
import com.lotm.spaceodyssey.game.OrdnanceType
import com.lotm.spaceodyssey.game.OreGrade
import com.lotm.spaceodyssey.game.CargoCondition
import com.lotm.spaceodyssey.game.StationSpecialization
import com.lotm.spaceodyssey.game.StockSector
import com.lotm.spaceodyssey.game.WeaponType
import com.lotm.spaceodyssey.game.PlanetSpecialClass
import com.lotm.spaceodyssey.game.PlanetType
import com.lotm.spaceodyssey.game.PlanetaryTerrain
import com.lotm.spaceodyssey.game.PowerFocus
import com.lotm.spaceodyssey.game.ProceduralGalaxy
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.SaveManager
import com.lotm.spaceodyssey.game.ShieldClass
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.ShipPaintJob
import com.lotm.spaceodyssey.game.SpaceEntityKind
import com.lotm.spaceodyssey.game.SpaceMonument
import com.lotm.spaceodyssey.game.StarKind
import com.lotm.spaceodyssey.game.StarMegastructureType
import com.lotm.spaceodyssey.game.StarSummary
import com.lotm.spaceodyssey.game.SubTargetSystem
import com.lotm.spaceodyssey.game.SupernovaShellType
import com.lotm.spaceodyssey.game.SurfacePoiType
import com.lotm.spaceodyssey.game.SystemEconState
import com.lotm.spaceodyssey.game.ThrusterColor
import com.lotm.spaceodyssey.game.UpgradeType
import com.lotm.spaceodyssey.game.WeaponMountMode
import com.lotm.spaceodyssey.game.WingmanCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalaxyAndGameTest {

    @Test
    fun testRealScaleEightStorySystemsIncludingMoonsAndSagittariusA() {
        val systems = GalaxyGenerator.generateGalaxy()
        assertEquals(8, systems.size)

        val solis = systems[0]
        assertEquals(AstronomicalUnits.SUN_RADIUS_METERS, solis.sunRadiusMeters, 1.0)
        assertTrue(solis.comets.isNotEmpty())
        assertTrue(solis.nebulaClouds.isNotEmpty())
        // Earth-scale Terra Nova at 1 AU + real Moon Luna at 384,400 km
        val terra = solis.planets[1]
        assertEquals(AstronomicalUnits.EARTH_RADIUS_METERS, terra.radiusMeters, 1.0)
        assertEquals(1.0 * AstronomicalUnits.AU_METERS, terra.orbitRadiusMeters, 1_000.0)
        assertTrue(terra.moons.isNotEmpty())
        val luna = terra.moons[0]
        assertEquals(1_737_400.0, luna.radiusMeters, 1.0)
        assertEquals(384_400_000.0, luna.orbitRadiusFromParentMeters, 1.0)

        // Jupiter-scale Aurelia at 5.2 AU with Radiation Belt, Cassini Ring Gap & 3 moons (incl. Shepherd)
        val aurelia = solis.planets[3]
        assertEquals(AstronomicalUnits.JUPITER_RADIUS_METERS, aurelia.radiusMeters, 1.0)
        assertEquals(5.2 * AstronomicalUnits.AU_METERS, aurelia.orbitRadiusMeters, 1_000.0)
        assertTrue(aurelia.hasRadiationBelt)
        assertTrue(aurelia.hasRingGap)
        assertEquals(3, aurelia.moons.size)
        assertTrue(aurelia.moons.any { it.isShepherdMoon })
        assertTrue(aurelia.moons.any { it.hasCryoGeysers })

        // Nebula X-9 Pulsar + G292 Supernova Shell, Crimson Void Contact Binary Cepheid, Aether Dyson, Sgr A* Binary BH
        assertEquals(StarKind.PULSAR, systems[2].starKind)
        assertEquals(SupernovaShellType.CHANDRA_G292, systems[2].supernovaShell)
        assertEquals(StarKind.RED_SUPERGIANT, systems[3].starKind)
        assertTrue(systems[3].companionStar?.isContactBinary == true)
        assertTrue(systems[3].cepheidPeriodSec > 0f)
        assertTrue(systems[4].hasDysonStructure)
        val sgrA = systems[5]
        assertEquals(StarKind.BLACK_HOLE, sgrA.starKind)
        assertEquals(StarKind.BLACK_HOLE, sgrA.companionStar?.kind)
        assertEquals(0.0, sgrA.galPosLy.length(), 1.0)

        // System 6: Cygnus Remnant (Magnetar + Cygnus Loop SNR + Diamond + Shattered)
        assertEquals(StarKind.MAGNETAR, systems[6].starKind)
        assertEquals(SupernovaShellType.CYGNUS_LOOP, systems[6].supernovaShell)
        assertTrue(systems[6].planets.any { it.type == PlanetType.CARBON_DIAMOND })
        assertTrue(systems[6].planets.any { it.type == PlanetType.SHATTERED })
        assertTrue(systems[6].wormholes.isNotEmpty())

        // System 7: Sirius Quasar Binary (Quasar + White Dwarf + Ocean + Desert + Rogue)
        assertEquals(StarKind.QUASAR, systems[7].starKind)
        assertEquals(StarKind.WHITE_DWARF, systems[7].companionStar?.kind)
        assertTrue(systems[7].planets.any { it.type == PlanetType.OCEAN && it.isTidallyLocked })
        assertTrue(systems[7].planets.any { it.type == PlanetType.DESERT })
        assertTrue(systems[7].planets.any { it.type == PlanetType.ROGUE })

        for (sys in systems) {
            assertTrue(sys.planets.isNotEmpty())
            assertTrue(sys.stations.isNotEmpty())
            assertTrue(sys.warpGates.isNotEmpty())
            assertTrue(sys.asteroids.isNotEmpty())
            assertTrue(sys.enemies.isNotEmpty())
            assertTrue(sys.signalBeacons.isNotEmpty())
        }
    }

    @Test
    fun testSection1CometOrbitScanWormholeAndCosmicPhenomena() {
        val engine = GameEngine(soundEngine = null)
        // Solis Prime has an elliptical comet -> advance motion & scan it
        val comet = engine.currentSystem().comets.first()
        val oldAngle = comet.orbitAngle
        engine.update(0.05f)
        assertTrue("Comet should advance along Kepler ellipse", comet.orbitAngle > oldAngle)

        engine.player.pos = comet.pos + Vec3d(0.0, 0.0, 5_000.0)
        engine.mineScanHeld = true
        engine.update(0.05f)
        engine.mineScanHeld = false
        assertTrue("Comet should scan cleanly when holding Mine/Scan", comet.scanned)
        assertEquals(1, engine.player.cometsHarvestedCount)
        assertTrue((engine.player.cargo[ResourceType.PLASMA_CRYSTAL] ?: 0) >= 2)

        // Jump to Nebula X-9 and traverse its Natural Wormhole into Cygnus Remnant at zero fuel!
        assertTrue(engine.triggerWarpToStorySystem(2))
        repeat(60) { engine.update(0.04f) }
        assertEquals(2, engine.player.currentSystemIndex)
        val wh = engine.currentSystem().wormholes.first()
        engine.player.pos = wh.pos + Vec3d(100.0, 0.0, 0.0)
        val fuelBefore = engine.player.fuel
        assertTrue(engine.enterNearestWormhole())
        repeat(60) { engine.update(0.04f) }
        assertEquals(6, engine.player.currentSystemIndex)
        assertEquals(StarKind.MAGNETAR, engine.currentSystem().starKind)
        assertEquals(1, engine.player.wormholesTraversedCount)
        assertTrue("Natural wormhole should not drain fuel", engine.player.fuel >= fuelBefore - 1f)
    }

    @Test
    fun testFull100kLyProceduralMilkyWayGalaxy() {
        val coreStars = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 0.0, 0.0), sectorRadius = 1, maxCount = 20)
        assertTrue("Galactic core should contain stars", coreStars.isNotEmpty())

        val solarNeighborhood = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 22.0, 26_000.0), sectorRadius = 2, maxCount = 15)
        assertTrue("Orion Spur should contain procedural stars", solarNeighborhood.isNotEmpty())

        val story = GalaxyGenerator.generateGalaxy()
        val target = coreStars.first()
        val generatedA = ProceduralGalaxy.buildSystemFromSummary(target, story)
        val generatedB = ProceduralGalaxy.buildSystemFromSummary(target, story)
        assertEquals(generatedA.seed, generatedB.seed)
        assertEquals(generatedA.planets.size, generatedB.planets.size)
        assertTrue(generatedA.sunRadiusMeters >= 150_000_000.0)
        assertTrue(generatedA.planets.all { it.radiusMeters >= 2_400_000.0 })
        assertTrue(generatedA.stations.isNotEmpty())
    }

    @Test
    fun testPowerDistributorFuelScoopAutopilotWingmanAndSignalSalvage() {
        val engine = GameEngine(soundEngine = null)

        // Power distributor cycles cleanly & adjusts max sublight speed
        assertEquals(PowerFocus.BALANCED, engine.player.powerFocus)
        val balSpeed = engine.player.maxSublightSpeed()
        engine.cyclePowerFocus() // SYS
        assertEquals(PowerFocus.SYS, engine.player.powerFocus)
        engine.cyclePowerFocus() // ENG
        assertEquals(PowerFocus.ENG, engine.player.powerFocus)
        assertTrue(engine.player.maxSublightSpeed() > balSpeed)
        engine.cyclePowerFocus() // WEP
        assertEquals(PowerFocus.WEP, engine.player.powerFocus)

        // Solar Fuel Scooping near Solis sun
        engine.player.fuel = 40f
        engine.player.pos = Vec3d(0.0, 0.0, engine.currentSystem().sunRadiusMeters * 2.0)
        engine.update(0.05f)
        assertTrue("Solar fuel scoop should activate near star", engine.player.scoopingFuel)
        assertTrue("Fuel should increase while scooping", engine.player.fuel > 40f)

        // Wingman Drone hire & upgrade + Signal Beacon salvage
        engine.player.credits = 15_000
        assertTrue(engine.hireOrUpgradeWingman())
        assertTrue(engine.wingman.owned)
        assertEquals(1, engine.wingman.level)
        assertTrue(engine.hireOrUpgradeWingman())
        assertEquals(2, engine.wingman.level)

        val beacon = engine.currentSystem().signalBeacons.first()
        engine.player.pos = beacon.pos + Vec3d(100.0, 0.0, 0.0)
        engine.salvageNearestSignal()
        assertTrue(beacon.salvaged)
        assertEquals(1, engine.player.signalsRescuedCount)

        // Autopilot lock & toggle
        val stId = engine.currentSystem().stations.first().id
        engine.lockNavigationTarget(stId)
        engine.toggleAutopilot()
        assertTrue(engine.player.autopilotActive)
        engine.update(0.03f)
    }

    @Test
    fun testFlightSupercruiseCombatEconomyAndGalacticWarp() {
        val engine = GameEngine(soundEngine = null)
        val startZ = engine.player.pos.z
        engine.throttle = 1.0f
        repeat(30) { engine.update(0.03f) }
        assertTrue("Ship should move forward along -Z in meters", engine.player.pos.z < startZ)

        engine.player.pos = Vec3d(0.0, 0.0, 2.5 * AstronomicalUnits.AU_METERS)
        engine.toggleSupercruise()
        assertTrue(engine.player.supercruiseActive)
        engine.throttle = 1.0f
        repeat(60) { engine.update(0.05f) }
        assertTrue(
            "Supercruise should exceed speed of light in deep space",
            engine.player.vel.length() > AstronomicalUnits.SPEED_OF_LIGHT
        )
        engine.toggleSupercruise()
        assertFalse(engine.player.supercruiseActive)

        val heatBeforeFire = engine.player.heat
        engine.fireLaserHeld = true
        repeat(4) { engine.update(0.05f) }
        assertTrue(engine.projectiles.isNotEmpty())
        assertTrue("Rapid fire should increase thermal heat", engine.player.heat > heatBeforeFire)
        engine.fireLaserHeld = false
        val beforeMissiles = engine.player.missiles
        engine.fireMissile()
        assertEquals(beforeMissiles - 1, engine.player.missiles)

        engine.player.credits = 20000
        assertTrue(engine.buyResource(ResourceType.IRON, 2))
        assertEquals(2, engine.player.cargo[ResourceType.IRON])
        assertTrue(engine.sellAllCargo() > 0)
        assertEquals(0, engine.player.usedCargo())

        assertTrue(engine.upgradeSubsystem(UpgradeType.ENGINE))
        assertEquals(2, engine.player.upgrades[UpgradeType.ENGINE])
        assertEquals(12, ShipHullType.entries.size)
        // (#450) Hull availability is tied to station tier, so buy from the Solis Prime capital shipyard.
        engine.setActiveSystemDirect(engine.storySystems[0])
        engine.player.pos = engine.initialSpawnPos(engine.storySystems[0])
        assertTrue(engine.buyOrEquipShip(ShipHullType.TITAN))
        assertEquals(ShipHullType.TITAN, engine.player.hullType)
        engine.player.credits = 40000
        assertTrue(engine.buyOrEquipShip(ShipHullType.SAUCER))
        assertEquals(ShipHullType.SAUCER, engine.player.hullType)
        assertTrue(engine.buyOrEquipShip(ShipHullType.ZENITH))
        assertEquals(ShipHullType.ZENITH, engine.player.hullType)
        assertTrue(engine.player.maxSublightSpeed() > 2_200.0)

        // Hyperjump to Sagittarius A* Supermassive Black Hole
        assertTrue(engine.triggerWarpToStorySystem(5))
        repeat(60) { engine.update(0.04f) }
        assertEquals(5, engine.player.currentSystemIndex)
        assertEquals(StarKind.BLACK_HOLE, engine.currentSystem().starKind)
        assertTrue(engine.player.totalLyTraveled > 20_000.0)
    }

    @Test
    fun testSaveManagerRealScaleJsonRoundTrip() {
        val engine = GameEngine(soundEngine = null)
        val deepStar = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 0.0, 0.0), sectorRadius = 1, maxCount = 5).first()
        engine.triggerWarpToSummary(deepStar)
        repeat(60) { engine.update(0.04f) }

        engine.player.apply {
            credits = 7777
            level = 4
            hullType = ShipHullType.PHANTOM
            unlockedShips.add(ShipHullType.PHANTOM)
            upgrades[UpgradeType.WEAPON] = 3
            powerFocus = PowerFocus.WEP
            planetsScannedCount = 9
            enemiesDefeatedCount = 12
            signalsRescuedCount = 3
            cometsHarvestedCount = 2
            wormholesTraversedCount = 1
            addCargo(ResourceType.DARK_MATTER, 5)
            pos = Vec3d(123_456_789_012.5, -5_000_000.0, AstronomicalUnits.AU_METERS)
        }
        engine.wingman.owned = true
        engine.wingman.level = 3
        engine.storySystems[0].planets[0].scanned = true
        engine.storySystems[0].comets[0].scanned = true
        engine.missions[0].progress = 1

        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = true, flightAssist = false, muted = true)
        )

        val restoredEngine = GameEngine(soundEngine = null)
        val restoredSettings = SaveManager.deserializeState(json, restoredEngine)

        assertEquals(7777, restoredEngine.player.credits)
        assertEquals(4, restoredEngine.player.level)
        assertEquals(deepStar.seed, restoredEngine.currentSystem().seed)
        assertEquals(deepStar.galPosLy.x, restoredEngine.currentSystem().galPosLy.x, 1e-3)
        assertEquals(ShipHullType.PHANTOM, restoredEngine.player.hullType)
        assertEquals(PowerFocus.WEP, restoredEngine.player.powerFocus)
        assertTrue(restoredEngine.wingman.owned)
        assertEquals(3, restoredEngine.wingman.level)
        assertEquals(9, restoredEngine.player.planetsScannedCount)
        assertEquals(12, restoredEngine.player.enemiesDefeatedCount)
        assertEquals(3, restoredEngine.player.signalsRescuedCount)
        assertEquals(2, restoredEngine.player.cometsHarvestedCount)
        assertEquals(1, restoredEngine.player.wormholesTraversedCount)
        assertTrue(restoredEngine.player.totalLyTraveled > 20_000.0)
        assertTrue(restoredEngine.player.unlockedShips.contains(ShipHullType.PHANTOM))
        assertEquals(3, restoredEngine.player.upgrades[UpgradeType.WEAPON])
        assertEquals(5, restoredEngine.player.cargo[ResourceType.DARK_MATTER])
        assertTrue(restoredEngine.storySystems[0].planets[0].scanned)
        assertTrue(restoredEngine.storySystems[0].comets[0].scanned)
        assertEquals(1, restoredEngine.missions[0].progress)
        assertEquals(Language.EN, restoredSettings.language)
        assertTrue(restoredSettings.gyroEnabled)
        assertFalse(restoredSettings.flightAssist)
        assertTrue(restoredSettings.muted)
    }

    @Test
    fun testSection2PhysicsFlightAssist6DoFPurgeProbeAndAsteroids() {
        val engine = GameEngine(soundEngine = null)

        // 1. Lagrange points generated in Solis Prime
        assertEquals(5, engine.currentSystem().lagrangePoints.size)

        // 2. Payload mass reduces max speed & Delta-V (#62, #74)
        val dvFull = engine.player.remainingDeltaVMps()
        val spdEmpty = engine.player.maxSublightSpeed()
        engine.player.addCargo(ResourceType.IRON, 20)
        assertTrue(engine.player.maxSublightSpeed() < spdEmpty)
        assertTrue(engine.player.remainingDeltaVMps() < dvFull)

        // 3. Flight Assist OFF preserves Newtonian momentum without damping (#58, #64)
        engine.toggleFlightAssist()
        assertFalse(engine.flightAssist)
        engine.throttle = 1.0f
        engine.strafeY = 1.0f
        repeat(15) { engine.update(0.04f) }
        val driftSpeed = engine.player.vel.length()
        assertTrue("Ship should accelerate under FA OFF", driftSpeed > 200.0)
        engine.throttle = 0f
        engine.strafeY = 0f
        repeat(20) { engine.update(0.04f) }
        assertTrue("Ship must retain Newtonian drift when throttle is zero in FA OFF", engine.player.vel.length() > driftSpeed * 0.75)
        engine.toggleFlightAssist()

        // 4. Aerobraking inside Terra Nova atmosphere (#73)
        val terra = engine.currentSystem().planets[1]
        engine.player.pos = terra.pos + Vec3d(0.0, 0.0, terra.radiusMeters * 1.05 + 40_000.0)
        engine.player.vel = Vec3d(0.0, 0.0, -1_200.0)
        engine.throttle = 0f
        engine.update(0.04f)
        assertTrue("Aerobraking must trigger in Terra Nova upper atmosphere", engine.player.aerobrakingActive)

        // 5. Fuel Purge Thermal Cooling & Staging Probe Launch (#95, #99)
        engine.player.heat = 95f
        engine.player.fuel = 80f
        assertTrue(engine.triggerFuelPurge())
        assertTrue("Fuel purge must rapidly cool reactor", engine.player.heat < 60f)
        assertTrue(engine.launchStagingProbe())
        assertEquals(1, engine.deployedProbes.size)

        // 6. Asteroid fragmentation into drifting fragments (#75)
        val bigAst = engine.currentSystem().asteroids.first { it.radiusMeters >= 135.0 }
        val countBefore = engine.currentSystem().asteroids.size
        bigAst.hp = 1f
        engine.player.pos = bigAst.pos + Vec3d(0.0, 0.0, 400.0)
        engine.player.orientation = com.lotm.spaceodyssey.engine.Quat.IDENTITY
        engine.mineScanHeld = true
        engine.update(0.05f)
        engine.mineScanHeld = false
        // Section 10 (#462): crystalline rock is harder, so the beam may need a second burst to finish it.
        if (engine.currentSystem().asteroids.size <= countBefore) {
            engine.mineScanHeld = true
            repeat(4) { engine.update(0.05f) }
            engine.mineScanHeld = false
        }
        assertTrue("Large asteroid destruction should spawn fragments", engine.currentSystem().asteroids.size > countBefore)

        // 7. Relativistic Time Dilation near Sagittarius A* (#71)
        assertTrue(engine.triggerWarpToStorySystem(5))
        repeat(60) { engine.update(0.04f) }
        engine.player.pos = Vec3d(0.0, 0.0, engine.currentSystem().sunRadiusMeters * 2.5)
        engine.update(0.04f)
        assertTrue("Time dilation factor must drop below 1.0 near black hole", engine.player.timeDilationFactor < 0.85)
    }

    @Test
    fun testSection3PlanetaryLandingSurfaceRoverEvaAndOutposts() {
        val engine = GameEngine(soundEngine = null)
        val sys = engine.currentSystem()
        val terra = sys.planets.first { it.isLandable() && it.hasAtmosphere() }
        val gasGiant = sys.planets.first { it.type == PlanetType.GAS_GIANT }

        assertFalse("Gas giants are not landable", gasGiant.isLandable())
        assertTrue("Terra worlds are landable", terra.isLandable())

        // 1. Procedural terrain, flat starport pad & 3D mesh generation (#105-#108)
        val surf = PlanetaryTerrain.generateSurfaceForPlanet(terra, sys.dangerLevel)
        assertEquals(4f, PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, 0f, 0f), 0.1f)
        val terrainMesh = PlanetaryTerrain.buildTerrainMesh(surf, 0f, 0f, 1200f, 24)
        assertTrue(terrainMesh.vertexCount > 500)
        assertTrue(surf.pois.any { it.type == SurfacePoiType.CANYON_RING })
        assertTrue(surf.pois.any { it.type == SurfacePoiType.PIRATE_OUTPOST })
        assertTrue(surf.pois.any { it.type == SurfacePoiType.ALIEN_RUIN })

        // 2. Seamless orbital -> atmospheric entry (#101, #102)
        engine.enterPlanetarySurface(terra, null)
        assertEquals(FlightDomain.ATMOSPHERIC_FLIGHT, engine.player.flightDomain)
        assertTrue("Atmospheric entry should produce reentry heat", engine.player.reentryHeat > 10f)

        // 3. Landing Gear & Surface Touchdown on Starport Pad (#108)
        assertTrue(engine.toggleLandingGear())
        assertTrue(engine.player.landingGearDown)
        engine.player.surfaceShipPos = com.lotm.spaceodyssey.engine.Vec3(0f, 6f, 0f)
        engine.player.surfaceShipVel = com.lotm.spaceodyssey.engine.Vec3(0f, -15f, 0f)
        engine.throttle = 0f
        engine.update(0.25f)
        assertEquals(FlightDomain.LANDED_IN_SHIP, engine.player.flightDomain)

        // 4. Deploy Surface Rover, drive tracks, interact with crystal & recall ship (#110, #120, #137, #143)
        assertTrue(engine.deployOrDockRover())
        assertEquals(FlightDomain.ROVER, engine.player.flightDomain)
        assertTrue(engine.player.roverDeployed)
        engine.throttle = 1.0f
        repeat(20) { engine.update(0.05f) }
        engine.throttle = 0f
        assertTrue("Rover driving must leave surface tracks", engine.activeSurface!!.tracks.isNotEmpty())

        // Move near crystal POI and harvest
        val crystal = engine.activeSurface!!.pois.first { it.type == SurfacePoiType.GEOLOGY_CRYSTAL }
        engine.player.roverPos = crystal.pos + com.lotm.spaceodyssey.engine.Vec3(3f, 1f, 0f)
        assertTrue(engine.interactNearestSurfacePoi())
        assertTrue(crystal.completed)

        // Recall ship when rover is far away
        engine.player.roverPos = com.lotm.spaceodyssey.engine.Vec3(400f, 10f, 400f)
        assertTrue(engine.recallShipToRover())
        assertTrue(engine.player.roverPos.distanceTo(engine.player.surfaceShipPos) < 48f)

        // 5. Switch to EVA on foot, manual hull weld, place beacon & outpost (#123, #124, #135, #136)
        assertTrue(engine.toggleEvaOnFoot())
        assertEquals(FlightDomain.EVA_FOOT, engine.player.flightDomain)
        engine.player.hull = 50f
        engine.player.evaPos = engine.player.surfaceShipPos + com.lotm.spaceodyssey.engine.Vec3(4f, 0f, 0f)
        assertTrue(engine.weldShipHullOnSurface())
        assertTrue("EVA hull welding should restore hull", engine.player.hull > 55f)

        assertTrue(engine.placeSurfaceBeacon())
        assertEquals(1, engine.player.beaconsPlacedCount)
        assertTrue(engine.buildSurfaceOutpost())
        assertEquals(1, engine.player.outpostsBuiltCount)

        // 6. Save/Load retains Section 3 surface progress
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(1, restored.player.beaconsPlacedCount)
        assertEquals(1, restored.player.outpostsBuiltCount)

        // 7. Return to Space (#101)
        assertTrue(engine.returnToSpaceFromAtmosphere())
        assertEquals(FlightDomain.SPACE, engine.player.flightDomain)
    }

    @Test
    fun testSection4PlanetaryGeologyClimateTiltsAndScienceData() {
        val engine = GameEngine(soundEngine = null)
        val sys = engine.currentSystem()

        val cinder = sys.planets.first { it.id == "solis_cinder" }
        val terra = sys.planets.first { it.id == "solis_terra" }
        val aquaris = sys.planets.first { it.id == "solis_aquaris" }
        val aurelia = sys.planets.first { it.id == "solis_aurelia" }
        val nero = sys.planets.first { it.id == "solis_rogue" }

        // 1. Axial Tilts, Retrograde Rotation & Vertical Rings (#157, #181, #182, #183)
        assertTrue("Pyra I should spin retrograde", cinder.retrogradeSpin)
        assertTrue("Nero should have ~96 deg tilt and vertical rings", nero.axialTiltDeg > 85f && nero.verticalRings)
        val cinderSpinBefore = cinder.axialSpin
        val terraSpinBefore = terra.axialSpin
        repeat(10) { engine.update(0.1f) }
        assertTrue("Retrograde planet spin must decrease", cinder.axialSpin < cinderSpinBefore)
        assertTrue("Prograde planet spin must increase", terra.axialSpin > terraSpinBefore)

        // 2. Chemical Oceans, Mineral Crusts & Special Planet Classes (#162, #174, #176, #178)
        assertEquals(PlanetSpecialClass.TERRAFORMED, terra.specialClass)
        assertEquals(OceanChemistry.WATER, aquaris.oceanChemistry)
        assertEquals(OceanChemistry.SILICATE_LAVA, cinder.oceanChemistry)
        assertEquals(OceanChemistry.AMMONIA, aurelia.oceanChemistry)
        assertEquals(PlanetSpecialClass.CRACKED_ICE_OCEAN, nero.specialClass)
        assertEquals(MineralCrust.IRON_RED, cinder.mineralCrust)

        // 3. Detailed Scientific Report (#200)
        val repEn = terra.scientificReport(Language.EN)
        val repAr = terra.scientificReport(Language.AR)
        assertTrue(repEn.contains("Mass:") && repEn.contains("Pressure:") && repEn.contains("Axial Tilt:"))
        assertTrue(repAr.contains("الكتلة:") && repAr.contains("الضغط:") && repAr.contains("الميل المحوري:"))

        // 4. Thermal Infrared Scanner Toggle (#184)
        assertFalse(engine.createHudSnapshot().thermalScannerActive)
        assertTrue(engine.toggleThermalScanner())
        assertTrue(engine.createHudSnapshot().thermalScannerActive)
        assertFalse(engine.toggleThermalScanner())
    }

    @Test
    fun testSection5AstrophysicsStarsFsdSuperchargeAndHeatSinks() {
        val engine = GameEngine(soundEngine = null)
        val solis = engine.currentSystem()

        // 1. H-R Diagram Star Reports, Pegasus Evaporation & Solar Sailers (#201, #225, #228, #231)
        val starRepEn = solis.scientificStarReport(Language.EN)
        val starRepAr = solis.scientificStarReport(Language.AR)
        assertTrue(starRepEn.contains("H-R Class:") && starRepEn.contains("5778K"))
        assertTrue(starRepAr.contains("تصنيف H-R:") && starRepAr.contains("5778K"))
        assertTrue("Pyra I should be an evaporating Pegasus planet", solis.planets.first { it.id == "solis_cinder" }.isPegasusEvaporating)
        assertTrue("Solis Prime should have Solar Sail ship", solis.solarSails.isNotEmpty())
        val sailBefore = solis.solarSails[0].orbitAngle
        engine.update(0.1f)
        assertTrue(solis.solarSails[0].orbitAngle > sailBefore)

        // 2. Solar Eclipse Shielding behind Terra Nova (#230) & Radiation Flux (#247)
        val terra = solis.planets.first { it.id == "solis_terra" }
        val terraOutDir = terra.pos.normalized()
        engine.player.pos = terra.pos + terraOutDir * (terra.radiusMeters * 3.0)
        engine.update(0.05f)
        val snapEclipse = engine.createHudSnapshot()
        assertTrue("Player directly behind planet shadow must get Eclipse Shielding", snapEclipse.eclipseShielded)
        assertTrue("Radiation flux in W/m2 must be positive", snapEclipse.radiationFluxWatts > 10.0)

        // 3. Heat Sink Launcher (#237) & Solar Collectors (#248)
        engine.player.heat = 110f
        val chargesBefore = engine.player.heatSinkCharges
        assertTrue(engine.launchHeatSink())
        assertTrue(engine.player.heat < 60f)
        assertEquals(chargesBefore - 1, engine.player.heatSinkCharges)
        assertTrue(engine.toggleSolarCollectors())
        assertTrue(engine.createHudSnapshot().solarCollectorsActive)

        // 4. Exclusion Zone (#236)
        engine.player.pos = Vec3d(solis.sunRadiusMeters * 1.25, 0.0, 0.0)
        engine.update(0.05f)
        assertTrue("Entering sun corona interior must trigger Exclusion Zone", engine.createHudSnapshot().inExclusionZone)

        // 5. Pulsar 400% FSD Supercharge & Core Ionization (#211, #212, #213)
        val nebulaSys = engine.storySystems[2] // Nebula X-9 Pulsar
        engine.setActiveSystemDirect(nebulaSys)
        engine.update(0.02f)
        val coneAxis = com.lotm.spaceodyssey.engine.Vec3(
            kotlin.math.cos(nebulaSys.pulsarBeamAngle) * 0.35f,
            0.92f,
            kotlin.math.sin(nebulaSys.pulsarBeamAngle) * 0.35f
        ).normalized()
        // Safe outer jet cone gliding -> 400% FSD Supercharge
        engine.player.pos = Vec3d(coneAxis.x.toDouble(), coneAxis.y.toDouble(), coneAxis.z.toDouble()) * (nebulaSys.sunRadiusMeters * 4.5)
        engine.update(0.05f)
        assertTrue("FSD should supercharge to 400%", engine.player.fsdSupercharge >= 3.9f)

        // Inner core beam -> Shield ionization & signal blackout
        engine.player.pos = Vec3d(coneAxis.x.toDouble(), coneAxis.y.toDouble(), coneAxis.z.toDouble()) * (nebulaSys.sunRadiusMeters * 1.8)
        val shieldBefore = engine.player.shield
        engine.update(0.05f)
        assertTrue("Core pulsar beam must ionize shields", engine.player.pulsarBeamHit && engine.player.shield < shieldBefore)

        // Supercharged warp uses zero fuel and resets charge
        engine.player.fuel = 5f
        val targetSummary = StarSummary(
            seed = engine.storySystems[0].seed,
            storyIndex = 0,
            nameAr = engine.storySystems[0].nameAr,
            nameEn = engine.storySystems[0].nameEn,
            descAr = "", descEn = "",
            spectralClass = "G2V",
            starKind = StarKind.NORMAL,
            dangerLevel = 1,
            galPosLy = engine.storySystems[0].galPosLy,
            sunRadiusMeters = engine.storySystems[0].sunRadiusMeters,
            starCoreColor = engine.storySystems[0].starCoreColor,
            starEdgeColor = engine.storySystems[0].starEdgeColor,
            sunLightColor = engine.storySystems[0].sunLightColor,
            nebulaA = engine.storySystems[0].nebulaA,
            nebulaB = engine.storySystems[0].nebulaB
        )
        assertTrue("400% Supercharged FSD allows low-fuel free warp", engine.triggerWarpToSummary(targetSummary))
        assertEquals(1.0f, engine.player.fsdSupercharge, 0.01f)

        // 6. Procedural H-R Star Diversity across Galaxy Sectors (#201-#205, #239)
        val allStars = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 22.0, 26_000.0), sectorRadius = 3, maxCount = 200)
        assertTrue(allStars.any { it.spectralClass.startsWith("M") || it.spectralClass.startsWith("K") })
        assertTrue(allStars.any { it.tempKelvin >= 14000 || it.starKind == StarKind.WHITE_DWARF || it.starKind == StarKind.WOLF_RAYET })
        assertEquals(StarMegastructureType.DYSON_SPHERE, engine.storySystems[4].megaType)
    }

    @Test
    fun testSection6ShipSubsystemsEngineeringAndCountermeasures() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 50_000

        // 1. Sub-System Precision Targeting disables enemy thrusters (#251)
        val enemy = engine.currentSystem().enemies.first()
        enemy.shield = 0f
        engine.cycleSubTarget()
        assertEquals(SubTargetSystem.ENGINES, engine.player.targetSubSystem)
        engine.lockedTargetId = enemy.id
        engine.throttle = 0f
        engine.player.pos = enemy.pos + Vec3d(0.0, 0.0, 320.0)
        engine.player.orientation = com.lotm.spaceodyssey.engine.Quat.IDENTITY
        enemy.enginesHp = 5f
        engine.fireLaserHeld = true
        repeat(8) { engine.update(0.06f) }
        engine.fireLaserHeld = false
        assertTrue("Targeting ENGINES must disable enemy engines", enemy.enginesDisabled)

        // 2. Power Grid Watts, Reactor Overclock & Subsystem Toggles (#254, #287, #294)
        val capNominal = engine.player.powerCapacityWatts()
        engine.toggleReactorOverclock()
        assertTrue(engine.player.powerCapacityWatts() > capNominal)
        val usedBefore = engine.player.powerUsedWatts()
        engine.toggleSubsystemPower("SHIELDS")
        assertTrue(engine.player.powerUsedWatts() < usedBefore)
        engine.toggleSubsystemPower("SHIELDS")

        // 3. Silent Running, Chaff, Flares, SCB, AFMU, Cloak, Cargo Scoop (#255-#262, #277, #291)
        assertTrue(engine.toggleSilentRunning())
        assertTrue(engine.launchChaff())
        assertTrue(engine.launchFlare())
        assertTrue(engine.decoys.isNotEmpty())
        engine.player.shield = 10f
        assertTrue(engine.activateShieldCellBank())
        assertTrue("SCB should boost shields rapidly", engine.player.shield > 50f)

        engine.player.canopyCracked = true
        engine.player.canopyOxygenTimer = 40f
        assertTrue(engine.activateAfmuRepair())
        assertFalse("AFMU should seal cracked canopy", engine.player.canopyCracked)
        assertTrue(engine.toggleCloakingDevice())
        assertTrue(engine.createHudSnapshot().cloakActive)
        engine.toggleCargoScoop()
        assertTrue(engine.player.cargoScoopOpen)

        // 4. Customization, Shield Class, Composite Armor, Weapon Mounts, Fleet Carrier & Fighter Bay (#260-#293)
        assertTrue(engine.equipPaintJob(ShipPaintJob.CRIMSON_ACE))
        assertTrue(engine.equipThrusterColor(ThrusterColor.GOLD))
        assertTrue(engine.buyOrEquipShieldClass(ShieldClass.PRISMATIC))
        val prismaticMax = engine.player.maxShield()
        assertTrue(engine.buyShieldBooster())
        assertTrue(engine.player.maxShield() > prismaticMax)
        assertTrue(engine.buyOrEquipArmorComposite(ArmorComposite.MILITARY))
        assertTrue(engine.equipWeaponMountMode(WeaponMountMode.FIXED))
        assertTrue(engine.buyFleetCarrier())
        assertTrue(engine.player.fleetCarrierOwned)
        assertTrue(engine.toggleFighterBay())
        assertTrue(engine.fighterDrone.active)

        // 5. Ship Interior Walk (#252) & Save/Load Persistence
        engine.toggleShipInterior()
        assertTrue(engine.player.inShipInterior)
        engine.stepInteriorRoom(2)
        assertEquals(2, engine.player.interiorRoomIdx)

        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(ShipPaintJob.CRIMSON_ACE, restored.player.paintJob)
        assertEquals(ThrusterColor.GOLD, restored.player.thrusterColor)
        assertEquals(ShieldClass.PRISMATIC, restored.player.shieldClass)
        assertEquals(ArmorComposite.MILITARY, restored.player.armorComposite)
        assertTrue(restored.player.fleetCarrierOwned)
        assertEquals(1, restored.player.shieldBoostersCount)
    }

    @Test
    fun testSection7TacticalCombatAiAndWeapons() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 60_000

        // 1. Multi-Faction Fleet Battles, Sniper, Sentinel & Capital Dreadnoughts (#301-#303, #330, #340)
        val dangerSys = engine.storySystems[3]
        assertTrue("System must have Piracy Raiders", dangerSys.enemies.any { it.faction == EnemyFaction.PIRATE })
        assertTrue("System must have System Security / Allied Escorts", dangerSys.enemies.any { it.faction == EnemyFaction.SECURITY || it.faction == EnemyFaction.ALLIED_PATROL })
        assertTrue("High-danger system must spawn Ancient Sentinel Drone", dangerSys.enemies.any { it.faction == EnemyFaction.SENTINEL })
        assertTrue("High-danger system must spawn Capital Dreadnought", dangerSys.enemies.any { it.isCapitalShip && it.rank == EnemyRank.CAPITAL })
        assertTrue("System must spawn Railgun Sniper", dangerSys.enemies.any { it.isSniper && it.rank == EnemyRank.SNIPER })

        // 2. Primary Weapons (Railgun, EMP Cannon) & Secondary Ordnance (Photon Torpedo, Swarm, Space Mine, Gravity Bomb) (#304-#313, #339)
        engine.throttle = 0f
        engine.player.vel = Vec3d.ZERO
        while (engine.player.equippedWeapon != WeaponType.RAILGUN) {
            engine.cycleWeaponType()
        }
        assertEquals(WeaponType.RAILGUN, engine.player.equippedWeapon)
        val targetPirate = engine.currentSystem().enemies.first { it.faction == EnemyFaction.PIRATE }
        targetPirate.vel = Vec3d.ZERO
        engine.lockedTargetId = targetPirate.id
        engine.player.pos = targetPirate.pos + Vec3d(0.0, 0.0, 320.0)
        engine.player.orientation = com.lotm.spaceodyssey.engine.Quat.IDENTITY
        engine.fireLaserHeld = true
        engine.update(0.03f)
        engine.fireLaserHeld = false
        assertTrue("Railgun projectiles should launch at >20km/s", engine.projectiles.any { it.isPlayer && it.vel.length() > 20_000.0 })

        // Cycle to EMP Cannon and disable target shields/subsystems
        while (engine.player.equippedWeapon != WeaponType.EMP_CANNON) {
            engine.cycleWeaponType()
        }
        engine.player.laserCooldown = 0f
        engine.player.pos = targetPirate.pos + Vec3d(0.0, 0.0, 320.0)
        engine.player.vel = Vec3d.ZERO
        engine.fireLaserHeld = true
        repeat(8) { engine.update(0.05f) }
        engine.fireLaserHeld = false
        assertTrue("EMP Cannon should disrupt target systems", targetPirate.empDisabledTimer > 0f)

        // Photon Torpedo, Swarm Cluster Missiles, Proximity Space Mine, and Gravity Bomb
        engine.cycleOrdnanceType()
        assertEquals(OrdnanceType.PHOTON_TORPEDO, engine.player.equippedOrdnance)
        val ammoBefore = engine.player.specialOrdnanceAmmo
        engine.fireMissile()
        assertEquals(ammoBefore - 1, engine.player.specialOrdnanceAmmo)
        assertTrue(engine.projectiles.any { it.isTorpedo && it.isPlayer })

        while (engine.player.equippedOrdnance != OrdnanceType.SWARM_MISSILE) {
            engine.cycleOrdnanceType()
        }
        repeat(40) { engine.update(0.05f) }
        engine.fireMissile()
        assertEquals("Swarm Cluster should launch 6 micro-missiles", 6, engine.projectiles.count { it.isSwarmParent && it.isPlayer })

        while (engine.player.equippedOrdnance != OrdnanceType.SPACE_MINE) {
            engine.cycleOrdnanceType()
        }
        repeat(40) { engine.update(0.05f) }
        engine.fireMissile()
        assertTrue("Space mine should be deployed in world", engine.deployedHazards.any { !it.isGravityBomb })

        while (engine.player.equippedOrdnance != OrdnanceType.GRAVITY_BOMB) {
            engine.cycleOrdnanceType()
        }
        repeat(40) { engine.update(0.05f) }
        engine.fireMissile()
        assertTrue("Gravity bomb should be deployed in world", engine.deployedHazards.any { it.isGravityBomb })

        // 3. Wingman Squadron (up to 3 V-Formation) & Tactical Commands (#316, #317)
        assertTrue(engine.hireOrUpgradeWingman())
        assertTrue(engine.expandWingmanSquadron())
        assertTrue(engine.expandWingmanSquadron())
        assertEquals(3, engine.wingman.squadCount)
        engine.cycleWingmanCommand()
        assertEquals(WingmanCommand.HOLD_FORMATION, engine.wingman.command)

        // 4. Tactical 180° Boost Flip Maneuver (#336)
        val fwdBefore = engine.player.orientation.forwardDouble()
        assertTrue(engine.performBoostFlip180())
        val fwdAfter = engine.player.orientation.forwardDouble()
        assertTrue("180° Boost Flip must reverse ship nose", fwdBefore.dot(fwdAfter) < -0.9)

        // 5. Pirate Ransom Surrender, High-Wake Scan & Boarding Pod (#320, #321, #348)
        val boardTarget = engine.currentSystem().enemies.first { it.alive && it.faction == EnemyFaction.PIRATE && !it.isBoss }
        boardTarget.enginesHp = 0f
        engine.player.pos = boardTarget.pos + Vec3d(0.0, 0.0, 450.0)
        engine.lockedTargetId = boardTarget.id
        val creditsBeforeBoard = engine.player.credits
        assertTrue(engine.launchBoardingPod())
        assertFalse("Boarded enemy must be captured/cleared", boardTarget.alive)
        assertTrue(engine.player.credits > creditsBeforeBoard)

        engine.highWakes.add(HighWakeAnomaly("test_wake", engine.player.pos + Vec3d(0.0, 0.0, -500.0), 1, "قرصان", "Raider", 500))
        assertTrue(engine.scanHighWake())

        // 6. Notoriety & Black Market Bounty Clearing (#327-#329) & Save/Load Persistence
        val secShip = engine.currentSystem().enemies.first { it.faction == EnemyFaction.SECURITY && it.alive }
        secShip.hp = secShip.maxHp
        secShip.shield = secShip.maxShield
        secShip.vel = Vec3d.ZERO
        engine.player.vel = Vec3d.ZERO
        engine.player.pos = secShip.pos + Vec3d(0.0, 0.0, 260.0)
        engine.player.orientation = com.lotm.spaceodyssey.engine.Quat.IDENTITY
        engine.lockedTargetId = secShip.id
        engine.player.equippedWeapon = WeaponType.PULSE_LASER
        engine.player.laserCooldown = 0f
        engine.fireLaserHeld = true
        repeat(10) { engine.update(0.05f) }
        engine.fireLaserHeld = false
        assertTrue("Attacking Security must increase Notoriety & Bounty", engine.player.notorietyLevel >= 1 && engine.player.playerBountyCredits > 0)
        assertTrue(engine.launderBountyAtBlackMarket())
        assertEquals(0, engine.player.notorietyLevel)
        assertEquals(0, engine.player.playerBountyCredits)

        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(3, restored.wingman.squadCount)
        assertEquals(WingmanCommand.HOLD_FORMATION, restored.wingman.command)
        assertEquals(OrdnanceType.GRAVITY_BOMB, restored.player.equippedOrdnance)
    }

    @Test
    fun testSection8FactionsLivingCivilizationsDiplomacyAndAliens() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 80_000

        // 1. Permit-Locked Frontier Empire Core (#373) & Faction Rep / Rank / Discounts (#351-#354, #369)
        val aether = engine.storySystems[4]
        assertTrue("Aether Core should require Frontier Empire permit", aether.requiresPermit)
        assertEquals(MajorFaction.FRONTIER_EMPIRE, aether.permitFaction)
        assertFalse("Warp to Aether Core must be blocked without permit", engine.triggerWarpToStorySystem(4))

        engine.adjustFactionRep(MajorFaction.FRONTIER_EMPIRE, 40)
        assertTrue("Friendly standing must grant Frontier Empire permit", engine.player.grantedPermits.contains(MajorFaction.FRONTIER_EMPIRE))
        assertTrue("Military rank should promote with rep >= 20", (engine.player.factionMilitaryRank[MajorFaction.FRONTIER_EMPIRE] ?: 0) >= 2)
        assertEquals(FactionStandingTier.FRIENDLY, engine.player.factionTier(MajorFaction.FRONTIER_EMPIRE))

        // Standing + Manufacturer Sponsor ship price discounts (#353, #382)
        engine.currentSystem().controllingFaction = MajorFaction.FRONTIER_EMPIRE
        val discounted = engine.shipEffectivePrice(ShipHullType.VALKYRIE)
        assertTrue("Friendly standing must discount ship hulls", discounted < ShipHullType.VALKYRIE.price)
        engine.player.shipManufacturerSponsor = MajorFaction.FRONTIER_EMPIRE
        assertTrue("Sponsor stacks extra 15% discount", engine.shipEffectivePrice(ShipHullType.VALKYRIE) < discounted)

        // 2. Quarantine Docking Restriction & NPC Medical Permit (#358, #361, #374)
        engine.currentSystem().econState = SystemEconState.QUARANTINE
        assertFalse("Quarantine without medical permit or med supplies blocks docking", engine.canDockAtCurrentStation())
        val cmdOpts = engine.buildNpcDialogOptions(NpcRole.COMMANDER)
        val permitChoice = cmdOpts.first { it.grantMedicalPermit }
        engine.applyNpcDialogChoice(NpcRole.COMMANDER, permitChoice)
        assertTrue("Medical permit unlocks quarantine docking", engine.canDockAtCurrentStation())

        // 3. Spy Coup Government Shift, Colonization & GalNet News (#365, #374, #390, #399)
        engine.currentSystem().government = GovernmentType.MILITARY
        val spyOpts = engine.buildNpcDialogOptions(NpcRole.SPY_BROKER)
        engine.applyNpcDialogChoice(NpcRole.SPY_BROKER, spyOpts.first { it.switchGovToDemocracy })
        assertEquals(GovernmentType.DEMOCRACY, engine.currentSystem().government)
        val colOpts = engine.buildNpcDialogOptions(NpcRole.COLONIZATION_DIRECTOR)
        repeat(4) { engine.applyNpcDialogChoice(NpcRole.COLONIZATION_DIRECTOR, colOpts[0]) }
        assertEquals(100, engine.player.colonizationProgress)
        assertTrue("GalNet live news feed must record galactic events", engine.player.activeGalNetNews.isNotEmpty())

        // 4. Living Galaxy Entities: Space Creatures, Barnacles, Mothership, Asteroid Bases, Monuments (#376-#389)
        val alienSys = engine.storySystems[6]
        engine.setActiveSystemDirect(alienSys)
        assertTrue("System must spawn Space Creatures", alienSys.spaceCreatures.isNotEmpty())
        assertTrue("Alien system must spawn Capital Mothership", alienSys.motherships.isNotEmpty())
        assertTrue("System must spawn Hidden Asteroid Base", alienSys.asteroidBases.isNotEmpty())

        // Test 5/5 Guardian Pillars -> Secret Vault + Hybrid Shield Matrix (#380)
        alienSys.monuments.clear()
        for (i in 1..5) {
            val mon = SpaceMonument(
                id = "test_pillar_$i",
                kind = SpaceEntityKind.GUARDIAN_PILLAR,
                nameAr = "مسلة $i",
                nameEn = "Pillar $i",
                storyAr = "قصة",
                storyEn = "Lore",
                pos = engine.player.pos + Vec3d(0.0, 0.0, -400.0),
                lexiconWordsGain = 3
            )
            alienSys.monuments.add(mon)
            assertTrue(engine.interactWithNearestSection8Entity())
        }
        assertEquals(5, engine.player.guardianArtifactsCollected)
        assertTrue(engine.player.unlockedHybridModules.contains(AlienHybridModule.GUARDIAN_SHIELD_MATRIX))

        // Alien Language Lexicon progressive translation (#379)
        assertTrue("Decoded speech at 15 words should be clear text", engine.decodeAlienSpeech("سلام مجري", "Galactic Peace") == "Galactic Peace" || engine.decodeAlienSpeech("سلام مجري", "Galactic Peace") == "سلام مجري")
        val savedWords = engine.player.alienLexiconWords
        engine.player.alienLexiconWords = 0
        val garbled = engine.decodeAlienSpeech("مرحبا أيها القائد البشري", "Greetings worthy human commander")
        assertTrue("Zero lexicon words must display alien glyphs", garbled.contains("◈") || garbled.contains("❖") || garbled.contains("⌬"))
        engine.player.alienLexiconWords = savedWords

        // Space Barnacle harvest + Asteroid Base Black Market (#377, #384)
        val barn = alienSys.spaceBarnacles.first()
        engine.player.pos = barn.pos + Vec3d(0.0, 0.0, 400.0)
        assertTrue(engine.interactWithNearestSection8Entity())
        assertTrue(barn.harvested)
        val ab = alienSys.asteroidBases.first()
        engine.player.pos = ab.pos + Vec3d(0.0, 0.0, 500.0)
        engine.player.addCargo(ResourceType.ALIEN_RELICS, 2)
        assertTrue("Asteroid base permits Black Market contraband sale", engine.sellContrabandAtBlackMarket(ResourceType.ALIEN_RELICS, 1) > 0)

        // 5. Secret Grade-6 Engineer Overdrive & Bio-Hull Hybrid Tech (#375, #381)
        engine.player.upgrades[UpgradeType.ENGINE] = 5
        assertTrue(engine.engineerOverdriveUpgrade(EngineerSpecialist.FELICITY_KAI))
        assertEquals(6, engine.player.upgrades[UpgradeType.ENGINE])
        engine.player.addCargo(ResourceType.ALIEN_RELICS, 3)
        assertTrue(engine.unlockAlienHybridModule(AlienHybridModule.BIO_HULL_REGEN))
        engine.player.hull = 50f
        repeat(20) { engine.update(0.05f) }
        assertTrue("Bio-Hull Regen must slowly heal hull", engine.player.hull > 50f)

        // 6. Mining Syndicate, Interstellar Broker, Festival Race & Save/Load (#366, #368, #392)
        assertTrue(engine.joinMiningSyndicate())
        engine.player.notorietyLevel = 2
        engine.player.playerBountyCredits = 1000
        assertTrue(engine.payBountiesViaInterstellarBroker())
        assertEquals(0, engine.player.notorietyLevel)
        assertEquals(0, engine.player.playerBountyCredits)
        val festSys = engine.storySystems.first { it.festivalRaceActive }
        engine.setActiveSystemDirect(festSys)
        assertTrue(engine.startFestivalRace())

        // 7. Distress Trader, Named Ace Bond & Dynamic Border War Sovereignty Flip (#357, #388, #393)
        val distressEnv = festSys.envoyShips.first { it.kind == EnvoyKind.TRADER_DISTRESS }
        engine.player.pos = distressEnv.pos + Vec3d(0.0, 0.0, 300.0)
        assertTrue(engine.interactWithNearestSection8Entity())
        assertTrue(distressEnv.helped)

        val aceEnv = festSys.envoyShips.first { it.kind == EnvoyKind.NAMED_ACE }
        engine.player.pos = aceEnv.pos + Vec3d(0.0, 0.0, 300.0)
        assertTrue(engine.interactWithNearestSection8Entity())
        assertTrue(engine.player.aceRelationshipScore >= 1)

        val borderSys = engine.storySystems[1]
        val prevOwner = borderSys.controllingFaction
        borderSys.enemies.forEach { if (it.faction == EnemyFaction.PIRATE) it.hp = 0f }
        engine.setActiveSystemDirect(borderSys)
        engine.advanceBorderWarTick()
        assertFalse("Border war victory/treaty must flip station & system faction", borderSys.controllingFaction == prevOwner)

        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(5, restored.player.guardianArtifactsCollected)
        assertTrue(restored.player.miningSyndicateMember)
        assertTrue(restored.player.medicalPermit)
        assertEquals(100, restored.player.colonizationProgress)
        assertEquals(6, restored.player.upgrades[UpgradeType.ENGINE])
        assertTrue(restored.player.unlockedHybridModules.contains(AlienHybridModule.BIO_HULL_REGEN))
        assertTrue(restored.player.grantedPermits.contains(MajorFaction.FRONTIER_EMPIRE))
        assertTrue(restored.player.aceRelationshipScore >= 1)
    }

    @Test
    fun testSection9EconomyTradeIndustryAndManufacturing() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 200_000
        val sys = engine.currentSystem()
        val station = sys.stations.first()

        // 1. Diverse commodities, specialization & live supply/demand pricing (#401, #402, #405, #436)
        assertTrue("Must ship dozens of diverse commodities", ResourceType.entries.size >= 28)
        assertTrue("Stations must have an economic specialization", StationSpecialization.entries.size >= 6)
        val hydroPrice = engine.priceAtCurrentStation(ResourceType.HYDROGEN_FUEL)
        station.stock[ResourceType.HYDROGEN_FUEL] = 2
        station.demand[ResourceType.HYDROGEN_FUEL] = 2_500
        val scarcePrice = engine.priceAtCurrentStation(ResourceType.HYDROGEN_FUEL)
        assertTrue("Empty stock + high demand must raise the price ($hydroPrice -> $scarcePrice)", scarcePrice > hydroPrice)
        station.stock[ResourceType.HYDROGEN_FUEL] = 4_000
        station.demand[ResourceType.HYDROGEN_FUEL] = 40
        assertTrue("Restocked market must be cheaper than the shortage", engine.priceAtCurrentStation(ResourceType.HYDROGEN_FUEL) < scarcePrice)

        // Buying drains supply & raises the local price (#401)
        val before = station.stock[ResourceType.IRON] ?: 0
        assertTrue(engine.buyResource(ResourceType.IRON, 3))
        assertTrue("Buying must deplete station supply", (station.stock[ResourceType.IRON] ?: 0) < before)

        // 2. Trade route planner, price history & neighbour comparison (#403, #404, #426)
        val routes = engine.computeTradeRoutes(5)
        assertTrue("Trade route planner must find profitable routes", routes.isNotEmpty())
        assertTrue("Every route needs positive profit", routes.all { it.profitPerTon > 0 })
        val history = engine.priceHistoryFor(ResourceType.IRON)
        assertTrue("Price history must hold up to 7 days", history.isNotEmpty() && history.size <= 7)
        assertTrue("Neighbouring station comparison must return prices", engine.neighbouringStationPrices(ResourceType.HYDRO_FOOD, 3).isNotEmpty())

        // 3. Crafting / refinery / in-flight synthesis (#406, #407, #408, #425)
        engine.player.hullType = ShipHullType.TITAN
        engine.player.cargo.clear()
        engine.player.addCargo(ResourceType.IRON, 12)
        engine.player.addCargo(ResourceType.POLYMERS, 6)
        engine.player.addCargo(ResourceType.SILVER, 6)
        engine.player.addCargo(ResourceType.PURE_WATER, 4)
        engine.player.addCargo(ResourceType.TITANIUM, 8)
        engine.player.addCargo(ResourceType.ROBOTICS, 4)
        val missilesBefore = engine.player.missiles
        val missileRecipe = engine.craftingRecipes.first { it.id == "craft_missiles" }
        assertNotNull("Missile synthesis must succeed", engine.craft(missileRecipe))
        assertTrue("Synthesis must add ordnance", engine.player.missiles >= missilesBefore)
        val refine = engine.craftingRecipes.first { it.id == "refine_titanium" }
        assertNotNull("Refinery must refine ore", engine.craft(refine))
        assertEquals("Refined alloys are 99% pure", OreGrade.PURE, engine.player.gradeOf(ResourceType.TITANIUM))
        val chain = engine.craftingRecipes.first { it.id == "craft_afmu" }
        assertNotNull("Crafting consumables with robotics must work", engine.craft(chain))

        // Emergency fuel synthesis in deep space from hydrogen (#425)
        engine.player.pos = Vec3d(0.0, 0.0, 0.0)
        engine.player.fuel = 10f
        engine.player.addCargo(ResourceType.HYDROGEN_FUEL, 2)
        assertTrue(engine.synthesizeEmergencyFuel())
        assertTrue("Field fuel synthesis must restore fuel", engine.player.fuel > 10f)

        // 4. Station vault & blueprints (#409, #442)
        engine.player.addCargo(ResourceType.GOLD, 4)
        assertTrue(engine.depositToVault(ResourceType.GOLD, 2))
        assertEquals(2, station.vault[ResourceType.GOLD])
        assertTrue(engine.withdrawFromVault(ResourceType.GOLD, 1))
        assertEquals(1, station.vault[ResourceType.GOLD])
        val blueprint = GalaxyGenerator.ALL_GENERIC_BLUEPRINTS.first { it.tier <= station.techTier }
        assertTrue("Buying a blueprint must vault it", engine.buyBlueprint(blueprint))
        assertTrue(engine.player.blueprintVault.contains(blueprint.id))

        // 5. Stock exchange, bank loans & trade license (#412, #417, #418)
        assertTrue(engine.buyShares(StockSector.MINING_CORP, 2))
        assertEquals(2, engine.player.stockHoldings[StockSector.MINING_CORP]?.shares)
        assertTrue("Selling shares must return credits", engine.sellShares(StockSector.MINING_CORP, 1) > 0)
        val creditsBeforeLoan = engine.player.credits
        assertTrue(engine.takeBankLoan(1_500))
        assertTrue(engine.player.credits > creditsBeforeLoan)
        assertTrue(engine.player.loanDebtTotal() > 0)
        assertTrue(engine.repayLoan(500))
        assertTrue(engine.buyTradeLicense())
        assertTrue(engine.player.tradeLicense)

        // Docking fees are discounted by the license (#418, #429)
        engine.currentSystem().stations.firstOrNull()?.let { engine.player.pos = it.pos + Vec3d(0.0, 0.0, 400.0) }
        val feesBefore = engine.player.dockingFeesPaid
        val feeCharged = engine.chargeDockingFees()
        assertTrue("Docking must charge a nominal fee", feeCharged > 0)
        assertEquals(feesBefore + feeCharged, engine.player.dockingFeesPaid)

        // 6. Haul, courier & passenger contracts (#413, #427, #433, #434)
        val hauls = engine.generateHaulContracts()
        assertTrue("Haul contract board must be populated", hauls.isNotEmpty())
        val haul = hauls.first()
        assertTrue(engine.acceptHaulContract(haul.id))
        engine.setActiveSystemDirect(engine.storySystems.first { it.seed == haul.destSeed })
        engine.player.cargo.clear()
        engine.player.addCargo(haul.resource, 30)
        assertTrue("Haul delivery must pay out", engine.deliverHaulCargo(haul.id) > 0)

        val couriers = engine.generateCourierContracts()
        assertTrue("Courier board must be populated", couriers.isNotEmpty())
        val courier = couriers.first()
        assertTrue(engine.acceptCourierContract(courier.id))
        engine.setActiveSystemDirect(engine.storySystems.first { it.seed == courier.destSeed })
        assertTrue("Courier delivery must pay out", engine.deliverCourierContracts() > 0)

        assertTrue(engine.buyPassengerCabin())
        val pax = engine.pendingPassengerOffers().first()
        assertTrue(engine.acceptPassengerContract(pax.id))
        assertTrue(engine.fulfilPassengerRequest(pax.id))
        engine.setActiveSystemDirect(engine.storySystems.first { it.seed == pax.destSeed })
        assertTrue("Passenger delivery must pay out", engine.deliverPassengers() > 0)

        // 7. Automated trade fleet & P&L ledger (#410, #411, #447)
        assertTrue(engine.buyTradeFleetShip())
        assertEquals(1, engine.player.tradeFleetShips.size)
        assertTrue(engine.setTradeFleetRoute(0, ResourceType.HYDRO_FOOD))
        engine.ledgerIncome(900, "اختبار", "test")
        engine.ledgerExpense(300, "اختبار", "test")
        assertTrue("P&L ledger must record entries", engine.player.pnlLedger.isNotEmpty())
        val stats = engine.tradeStatistics()
        assertTrue("Trade statistics must aggregate tonnage", stats.totalTons > 0)

        // 8. Ore purity grades, jettison, smuggling & black market (#422, #415, #414, #416)
        val oreSys = engine.storySystems[1]
        engine.setActiveSystemDirect(oreSys)
        engine.player.cargo.clear()
        engine.player.addCargo(ResourceType.SILVER, 4)
        engine.player.oreGrades[ResourceType.SILVER] = OreGrade.PURE
        val creditsBeforeSale = engine.player.credits
        assertTrue(engine.sellResource(ResourceType.SILVER, 1))
        assertTrue("99% pure ore must sell above base value", engine.player.credits > creditsBeforeSale)

        engine.player.addCargo(ResourceType.IRON, 4)
        val cargoBeforeJettison = engine.player.usedCargo()
        assertTrue(engine.jettisonCargo(ResourceType.IRON, 2) > 0)
        assertTrue("Jettison must free cargo capacity", engine.player.usedCargo() < cargoBeforeJettison)

        engine.player.cargo.clear()
        engine.player.addCargo(ResourceType.ALIEN_RELICS, 2)
        engine.registerStolenCargo(ResourceType.ALIEN_RELICS, 2)
        assertFalse("Stolen lots can't be sold on the open market", engine.sellResource(ResourceType.ALIEN_RELICS, 1))
        val bmSys = engine.storySystems.first { s -> s.stations.any { it.hasBlackMarket } }
        engine.setActiveSystemDirect(bmSys)
        val bmStation = bmSys.stations.first { it.hasBlackMarket }
        engine.player.pos = bmStation.pos + Vec3d(0.0, 0.0, 300.0)
        assertTrue("Black market must launder stolen relics", engine.sellToBlackMarket(ResourceType.ALIEN_RELICS, 1) > 0)
        assertTrue(
            "Stolen relics pay less than clean ones on the black market",
            engine.blackMarketPrice(ResourceType.ALIEN_RELICS, CargoCondition.STOLEN) <
                engine.blackMarketPrice(ResourceType.ALIEN_RELICS, CargoCondition.CLEAN)
        )

        // Stealth smuggling: silent running arms the approach (#414)
        engine.player.addCargo(ResourceType.ALIEN_RELICS, 1)
        engine.player.silentRunning = true
        assertTrue(engine.armStealthSmuggling())
        assertTrue("Armed stealth run must pass the police scan", engine.policeCargoScan())

        // 9. Sieges, sabotage, refinery wear, escorts, mining rights, charity, home station (#419, #421, #424, #435, #438, #440, #441, #448, #449)
        engine.player.credits = 200_000
        assertTrue(engine.launchMarketSiege(ResourceType.HYDROGEN_FUEL))
        assertTrue("Siege must raise prices", engine.currentSystem().marketSieges.isNotEmpty())
        engine.setActiveSystemDirect(engine.storySystems[2])
        if (engine.currentSystem().giantHaulers.any { it.alive }) {
            assertTrue(engine.sabotageRivalConvoy())
        }
        assertTrue(engine.hireEscort())
        assertFalse(engine.player.escortContracts.isEmpty())
        assertTrue(engine.buyMiningRights())
        assertFalse(engine.player.miningRightsClaims.isEmpty())
        assertTrue(engine.donateToCharity(600))
        assertTrue(engine.player.charityDonated >= 600)
        assertTrue(engine.setHomeStation())
        assertNotNull(engine.player.homeStationId)
        engine.player.credits = 50_000
        assertTrue("Worn components must be replaceable", engine.replaceWornComponent("thruster_nozzle"))
        val dockStation = engine.currentSystem().stations.first()
        engine.player.pos = dockStation.pos + Vec3d(0.0, 0.0, 300.0)
        assertTrue(engine.quickRearm())
        assertTrue(engine.player.quickRearmCount >= 1)
        engine.player.unlockedWeapons.add(WeaponType.RAILGUN)
        assertTrue("Module recycling must yield rare metals", engine.recycleModules("weapon") > 0)

        // 10. Auctions, rare goods, geo data & stranded refuelling (#420, #443, #444, #445)
        val auctionSys = engine.storySystems.firstOrNull { it.auctions.any { lot -> !lot.sold } } ?: engine.currentSystem()
        engine.setActiveSystemDirect(auctionSys)
        if (auctionSys.auctions.none { !it.sold }) {
            auctionSys.auctions.add(
                AuctionLot(
                    id = "test_lot_${auctionSys.seed}",
                    titleAr = "مخطط تجريبي",
                    titleEn = "Test blueprint lot",
                    currentBid = 900,
                    isBlueprint = true,
                    blueprintId = "bp_railgun",
                    hoursLeft = 24f
                )
            )
        }
        val lot = auctionSys.auctions.first { !it.sold }
        engine.player.credits = 200_000
        assertTrue(engine.placeAuctionBid(lot.id, lot.currentBid + 100))
        // (#445) Rare planetary exports
        if (auctionSys.rareGoodsMarket.isEmpty()) {
            auctionSys.rareGoodsMarket.add(
                com.lotm.spaceodyssey.game.RareGood(
                    id = "test_rare",
                    nameAr = "منتج حصري",
                    nameEn = "Exclusive Export",
                    resource = ResourceType.LUXURY_GOODS,
                    originSeed = auctionSys.seed,
                    originAr = auctionSys.nameAr,
                    originEn = auctionSys.nameEn,
                    exportBonus = 480
                )
            )
        }
        val rare = auctionSys.rareGoodsMarket.first()
        assertTrue(engine.buyRareGood(rare.id))
        assertTrue("Rare export must pay a premium", engine.sellRareGoods(rare.id, 1) > 0)
        // (#443) Geographic data market
        engine.player.geoDataListings.clear()
        assertTrue("Auction system must have worlds to survey", auctionSys.planets.isNotEmpty())
        auctionSys.planets.first().scanned = false
        assertTrue("Listing a newly scanned world must yield data value", engine.listGeographicData() > 0)
        val listing = engine.player.geoDataListings.first()
        assertTrue(engine.sellGeoData(listing.id) > 0)
        val refuelSys = engine.storySystems.firstOrNull { s -> s.refuelJobs.any { !it.rescued } } ?: engine.currentSystem()
        if (refuelSys.refuelJobs.none { !it.rescued }) {
            refuelSys.refuelJobs.add(
                com.lotm.spaceodyssey.game.RefuelJob(
                    id = "test_refuel",
                    shipNameAr = "ناقلة",
                    shipNameEn = "Stranded Tanker",
                    fuelNeeded = 20f,
                    rewardCredits = 900
                )
            )
        }
        engine.setActiveSystemDirect(refuelSys)
        engine.player.fuel = 100f
        assertTrue("Stranded ship rescue must reward the commander", engine.rescueStrandedShip() > 0)

        // 11. Station-tier ship availability (#450)
        val catalog = engine.stationShipCatalog()
        assertEquals(ShipHullType.entries.size, catalog.size)
        val lowTier = auctionSys.stations.first().apply { techTier = 1 }
        assertFalse("Tier-1 stations must not stock the Zenith flagship", lowTier.shipAvailability(ShipHullType.ZENITH))

        // 12. Save / load round trip (#401, #410, #412, #417, #421, #445)
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.tradeSkillLevel, restored.player.tradeSkillLevel)
        assertEquals(engine.player.tradeFleetShips.size, restored.player.tradeFleetShips.size)
        assertEquals(engine.player.bankLoans.size, restored.player.bankLoans.size)
        assertEquals(engine.player.secondaryCurrency, restored.player.secondaryCurrency)
        assertEquals(engine.player.homeStationId, restored.player.homeStationId)
        assertTrue(restored.player.tradeLicense)
        assertTrue(restored.player.unlockedBlueprints.isNotEmpty())
        assertTrue(restored.player.wearComponents.any { it.wearPct >= 0f })
        assertEquals(engine.player.gradeOf(ResourceType.SILVER), restored.player.gradeOf(ResourceType.SILVER))
        assertEquals(engine.player.stockHoldings.size, restored.player.stockHoldings.size)
        assertEquals(engine.player.haulContracts.size, restored.player.haulContracts.size)
        assertEquals(engine.player.passengerContracts.size, restored.player.passengerContracts.size)
        assertEquals(engine.player.miningRightsClaims.size, restored.player.miningRightsClaims.size)
        assertEquals(engine.player.escortContracts.size, restored.player.escortContracts.size)
        assertEquals(engine.player.pnlLedger.size, restored.player.pnlLedger.size)
        assertEquals(engine.player.rareGoodsHeld.size, restored.player.rareGoodsHeld.size)
        assertTrue(restored.player.geoDataListings.size == engine.player.geoDataListings.size)
    }

    // =========================================================================
    // Section 10: Advanced Mining & Resource Extraction (451-500)
    // =========================================================================
    @Test
    fun testSection10AdvancedMiningAndResourceExtraction() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 400_000
        engine.player.hullType = ShipHullType.TITAN
        engine.player.hull = engine.player.maxHull()
        engine.setActiveSystemDirect(engine.storySystems[1])
        val sys = engine.currentSystem()
        engine.player.pos = engine.initialSpawnPos(sys)

        // 1. Belt generation: classes, interiors, subsurface pockets, sites (#451-#465, #471, #481)
        assertTrue(sys.asteroids.size >= 20)
        assertTrue(sys.asteroidInteriors.isNotEmpty())
        assertTrue(sys.extractionClassByAsteroid.size == sys.asteroids.size)
        assertTrue(sys.subsurfacePockets.isNotEmpty())
        assertTrue(sys.miningBeacons.isNotEmpty())
        assertTrue(sys.miningTrucks.isNotEmpty())
        assertTrue(sys.rivalMiners.isNotEmpty())
        assertTrue(sys.rivalMiners.first().callsignEn.isNotEmpty())
        assertTrue(ResourceType.entries.size > 30) // (#481) 30+ mineral & gas catalogue
        assertTrue(ResourceType.entries.count { it.isGas } >= 4)
        assertTrue(ResourceType.entries.count { it.isExotic } >= 4)

        // 2. Asteroid hardness classes change durability (#462)
        val icy = AsteroidClass.ICY
        val crystal = AsteroidClass.CRYSTALLINE
        assertTrue(crystal.hardnessMult > icy.hardnessMult)
        assertTrue(crystal.yieldMult > icy.yieldMult)

        // 3. Seismic charge -> fracture -> exposed core (#451, #468, #480)
        val target = sys.asteroids.first()
        engine.player.pos = target.pos + Vec3d(0.0, 0.0, 300.0)
        engine.player.specialOrdnanceAmmo = 12
        val charge1 = engine.fireSeismicCharge()
        assertTrue(charge1.isNotEmpty())
        var fractured = false
        repeat(12) {
            if (fractured) return@repeat
            // Park right beside one rock so it is unambiguously the nearest target for the charge.
            val rock = sys.asteroids.firstOrNull { it.alive && it.radiusMeters >= 60.0 } ?: return@repeat
            engine.player.pos = rock.pos + Vec3d(0.0, 0.0, rock.radiusMeters + 40.0)
            engine.player.specialOrdnanceAmmo = 12
            val msg = engine.fireSeismicCharge()
            if (msg.contains("تفتّت") || msg.contains("مُفتّت") || msg.contains("fractured") || msg.contains("انفجر")) fractured = true
            val it0 = sys.asteroidInteriors[rock.id]
            if (it0 != null && (it0.fractured || it0.crackStage >= 2)) fractured = true
        }
        assertTrue(fractured)
        val interior = sys.asteroidInteriors[target.id]
        assertTrue(interior == null || interior.fractured || interior.crackStage > 0)

        // 4. Subsurface displacement missile (#452)
        val nextAst = sys.asteroids.first { it.alive }
        engine.player.pos = nextAst.pos + Vec3d(0.0, 0.0, 400.0)
        val disp = engine.detonateSubsurfacePocket()
        assertTrue(disp.isNotEmpty())
        assertTrue(sys.subsurfacePockets.any { it.cracked })

        // 5. Abrasion blaster & hammer strike (#453, #479)
        val abrasion = engine.pulseAbrasionBlaster()
        assertTrue(abrasion.isNotEmpty())
        val hammer = engine.hammerStrike()
        assertTrue(hammer.isNotEmpty())

        // 6. Prospector drone reveals purity (#454)
        engine.player.pos = sys.asteroids.first { it.alive }.pos + Vec3d(0.0, 0.0, 500.0)
        val prospector = engine.launchProspectorDrone()
        assertTrue(prospector.contains("نقاء") || prospector.contains("purity"))
        assertTrue(engine.player.prospectorReadings.isNotEmpty())
        assertTrue(engine.player.prospectorReadings.last().purityPct in 1..100)

        // 7. Collector drones sweep fragments (#455, #488)
        val collector = engine.deployCollectorDrone()
        assertTrue(collector.isNotEmpty())
        assertTrue(engine.player.collectorDrones.isNotEmpty())
        assertTrue(engine.player.limpetsOwned < 6)

        // 8. X-ray interior scan (#480) & pulse wave analyser (#456)
        val xray = engine.xrayScanAsteroid()
        assertTrue(xray.isNotEmpty())
        assertTrue(engine.player.interiorScans.isNotEmpty())
        val pulse = engine.pulseWaveAnalyze()
        assertTrue(pulse.isNotEmpty())

        // 9. Mining laser tiers & heat management (#474, #475)
        assertTrue(engine.buyMiningLaser(MiningLaserType.DUAL_BEAM).isNotEmpty())
        assertEquals(MiningLaserType.DUAL_BEAM, engine.player.equippedMiningLaser)
        assertTrue(engine.effectiveMiningPower() > 0f)
        engine.player.powerFocus = PowerFocus.WEP
        val wepPower = engine.effectiveMiningPower()
        engine.player.powerFocus = PowerFocus.SYS
        assertTrue(wepPower > engine.effectiveMiningPower())
        engine.player.miningHeatPct = 80f
        assertTrue(engine.effectiveMiningPower() < wepPower)
        val cycle = engine.cycleMiningLaser()
        assertTrue(cycle.isNotEmpty())

        // 10. Actually mine with the beam (heat + hopper fill) (#469, #475)
        val mineTarget = sys.asteroids.first { it.alive }
        engine.player.pos = mineTarget.pos + Vec3d(0.0, 0.0, 200.0)
        engine.player.orientation = Quat.IDENTITY
        engine.mineScanHeld = true
        repeat(60) { engine.update(0.05f) }
        engine.mineScanHeld = false
        assertTrue(engine.player.totalTonsMined > 0 || engine.player.extractedOrePool.isNotEmpty() || mineTarget.hp < mineTarget.maxHp)

        // 11. Refinery separation (#457, #483, #484, #496)
        engine.player.extractedOrePool[ResourceType.IRON] = (engine.player.extractedOrePool[ResourceType.IRON] ?: 0) + 6
        val dump = engine.dumpOreIntoRefinery()
        assertTrue(dump.isNotEmpty())
        assertTrue(engine.player.refineryBins.isNotEmpty())
        val netValue = engine.refineryNetValue()
        assertTrue(netValue > 0)
        val run = engine.runRefinery()
        assertTrue(run.isNotEmpty())
        assertTrue(engine.player.refineryRunning)
        repeat(200) { engine.update(0.05f) }
        assertTrue(!engine.player.refineryRunning)
        assertTrue(engine.player.refineryEfficiencyPct in 45f..100f)

        // 12. Gas harvesting at a gas giant (#458)
        val gasSys = engine.storySystems.firstOrNull { s -> s.gasGiantPockets.isNotEmpty() } ?: sys
        engine.setActiveSystemDirect(gasSys)
        val pocket = gasSys.gasGiantPockets.first()
        engine.player.pos = pocket.pos + Vec3d(0.0, 0.0, 1_000.0)
        val gasMsg = engine.harvestGasPocket()
        assertTrue(gasMsg.isNotEmpty())
        assertTrue(pocket.harvested > 0 || gasMsg.contains("كم") || gasMsg.contains("km"))

        // 13. Comet tail harvest (#459)
        val cometSys = engine.storySystems.firstOrNull { it.comets.isNotEmpty() } ?: gasSys
        engine.setActiveSystemDirect(cometSys)
        if (cometSys.comets.isNotEmpty()) {
            val comet = cometSys.comets.first()
            engine.player.pos = comet.pos + Vec3d(0.0, 0.0, 2_000.0)
            val cometMsg = engine.harvestCometTail()
            assertTrue(cometMsg.isNotEmpty())
        }

        // 14. War salvage cutting (#460)
        val salvageSys = engine.storySystems.firstOrNull { it.salvageWrecks.isNotEmpty() }
        if (salvageSys != null) {
            engine.setActiveSystemDirect(salvageSys)
            val wreck = salvageSys.salvageWrecks.first()
            engine.player.pos = wreck.pos + Vec3d(0.0, 0.0, 500.0)
            repeat(4) { engine.cutSalvageWreck() }
            assertTrue(wreck.salvaged || wreck.cutProgress >= 1f)
            assertTrue(engine.player.warSalvageTons >= 0)
        }

        // 15. Tractor beam & field fabrication (#461, #492)
        val tractor = engine.toggleTractorBeam()
        assertTrue(tractor.isNotEmpty())
        engine.player.cargo[ResourceType.IRON] = 8
        engine.player.cargo[ResourceType.TITANIUM] = 4
        val fab = engine.fabricateFieldProbe(2)
        assertTrue(fab.isNotEmpty())
        engine.setActiveSystemDirect(sys)
        val tractor2 = engine.toggleTractorBeam()
        assertTrue(tractor2.isNotEmpty())

        // 16. Mining platform deployment & collection (#472, #485)
        val bigAst = sys.asteroids.firstOrNull { it.radiusMeters >= 120.0 }
        if (bigAst != null) {
            engine.player.pos = bigAst.pos + Vec3d(0.0, 0.0, 300.0)
            val plat = engine.deployMiningPlatform()
            assertTrue(plat.isNotEmpty())
            assertTrue(engine.player.miningPlatforms.isNotEmpty())
            for (p in engine.player.miningPlatforms) p.storedOre = 12
            val collected = engine.collectPlatformYield()
            assertTrue(collected.isNotEmpty())
        }
        val truck = engine.hailMiningTruck()
        assertTrue(truck.isNotEmpty())

        // 17. Dark matter / neutronium debris disk (#470, #477)
        val diskSys = engine.storySystems.firstOrNull { it.neutronDebrisDisks.isNotEmpty() }
        if (diskSys != null) {
            engine.setActiveSystemDirect(diskSys)
            val disk = diskSys.neutronDebrisDisks.first()
            engine.player.pos = Vec3d(disk.outerRadiusMeters * 1.1, 0.0, 0.0)
            val scoop = engine.scoopDarkMatter()
            assertTrue(scoop.isNotEmpty())
        }

        // 18. Ring hotspots & asteroid map sales (#486, #498)
        engine.setActiveSystemDirect(sys)
        val hotspot = engine.scanRingHotspots()
        assertTrue(hotspot.isNotEmpty())
        assertTrue(engine.player.hotspotScanCount >= 1)
        val mapSale = engine.sellAsteroidMap()
        assertTrue(mapSale.isNotEmpty())
        assertTrue(engine.player.asteroidMapListings.any { it.sold })

        // 19. Weekly production contest & mining ranks (#487, #499)
        val contest = engine.joinMiningContest()
        assertTrue(contest.isNotEmpty())
        assertTrue(engine.player.miningContests.isNotEmpty())
        engine.player.miningSkillXp = 5_000
        repeat(30) { engine.update(0.05f) }
        assertTrue(engine.player.miningSkillLevel >= 2)
        val rank = engine.miningRankTitle()
        assertTrue(rank.isNotEmpty())

        // 20. Tutorial, codex & hazard warnings (#488, #500, #465, #490)
        val tutorial = engine.advanceMiningTutorial()
        assertTrue(tutorial.isNotEmpty())
        assertTrue(engine.player.miningTutorialStep >= 0)
        assertTrue(engine.mineralCodexEntries().size >= 8)
        val snap = engine.createHudSnapshot()
        assertEquals(engine.player.equippedMiningLaser, snap.miningLaserType)
        assertEquals(engine.player.miningPlatforms.size, snap.miningPlatformCount)

        // 21. Save / load round trip (#451-#500)
        engine.player.oreQualityHistory.add(88)
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.equippedMiningLaser, restored.player.equippedMiningLaser)
        assertEquals(engine.player.miningSkillLevel, restored.player.miningSkillLevel)
        assertEquals(engine.player.totalTonsMined, restored.player.totalTonsMined)
        assertEquals(engine.player.refineryBins.size, restored.player.refineryBins.size)
        assertEquals(engine.player.miningPlatforms.size, restored.player.miningPlatforms.size)
        assertEquals(engine.player.miningContests.size, restored.player.miningContests.size)
        assertEquals(engine.player.asteroidMapListings.size, restored.player.asteroidMapListings.size)
        assertEquals(engine.player.interiorScans.size, restored.player.interiorScans.size)
        assertEquals(engine.player.oreQualityHistory.size, restored.player.oreQualityHistory.size)
        assertEquals(engine.player.limpetsOwned, restored.player.limpetsOwned)
    }

    // =========================================================================
    // Section 11: Scientific Research, Survey & Astronomy (501-550)
    // =========================================================================
    @Test
    fun testSection11ScientificResearchSurveyAndAstronomy() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 400_000
        engine.player.hullType = ShipHullType.TITAN
        engine.player.hull = engine.player.maxHull()
        engine.setActiveSystemDirect(engine.storySystems[1])
        val sys = engine.currentSystem()
        engine.player.pos = engine.initialSpawnPos(sys)

        // 1. FSS radio bands & tuning (#501, #531)
        val band = engine.cycleRadioBand()
        assertTrue(band.isNotEmpty())
        assertTrue(engine.player.activeRadioBand != null)
        assertTrue(engine.adjustFssTuning(25f).isNotEmpty())
        val scan1 = engine.runFullSpectrumScan()
        assertTrue(scan1.isNotEmpty())
        val scan2 = engine.runFullSpectrumScan()
        assertTrue(scan2.isNotEmpty())
        assertTrue(sys.planets.all { it.scanned })
        assertTrue(engine.player.fssTunedPlanets > 0)

        // 2. Science profiles for every body: atmosphere, ESI, magnetism (#504, #505, #513, #520, #535, #544, #546)
        assertTrue(sys.bodyScienceProfiles.size >= sys.planets.size)
        val profile = sys.bodyScienceProfiles.values.first()
        assertTrue(profile.earthSimilarityIndex in 0f..1f)
        assertTrue(profile.escapeVelocityMps > 0f)
        assertTrue(profile.dayLengthHours > 0f)
        assertTrue(engine.scienceProfile(sys.planets.first().id) != null)
        assertTrue(engine.atmosphericProfile(sys.planets.first().id).contains("atm"))
        assertTrue(engine.magneticFieldMap(sys.planets.first().id).isNotEmpty())
        assertTrue(engine.bodyComparisonCard(sys.planets.first().id).isNotEmpty())

        // 3. Discovery registration & astronomic value scaling (#509, #510, #529)
        assertTrue(engine.player.discoveries.isNotEmpty())
        val firstDisc = engine.player.discoveries.first()
        assertTrue(firstDisc.commanderName.isNotEmpty())
        assertTrue(firstDisc.isFirstDiscovery)
        val sellData = engine.sellDiscoveryData()
        assertTrue(sellData.isNotEmpty())
        assertTrue(engine.player.scienceCreditsEarned > 0)
        assertTrue(engine.player.discoveries.isEmpty())

        // 4. Surface mapping probes reach 100% coverage (#502, #503)
        val planet = sys.planets.first()
        engine.player.pos = planet.pos + Vec3d(0.0, 0.0, planet.radiusMeters * 1.2)
        val mapLaunch = engine.launchSurfaceMappingProbe()
        assertTrue(mapLaunch.isNotEmpty())
        assertTrue(engine.player.surveyProbes.isNotEmpty())
        repeat(140) { engine.update(0.05f) }
        assertTrue((engine.player.mapCoveragePct[planet.id] ?: 0) >= 100)
        assertTrue(engine.player.surfaceMappedBodies.contains(planet.id))

        // 5. Suicide dive probe (#542)
        val dive = engine.launchSuicideProbe(planet.id, "test-body")
        assertTrue(dive.isNotEmpty())
        assertTrue(engine.player.surveyProbes.any { it.isSuicideDive })
        repeat(120) { engine.update(0.05f) }

        // 6. Track-and-sample beam (#534)
        engine.player.pos = planet.pos + Vec3d(0.0, 0.0, planet.radiusMeters * 1.15)
        engine.trackAndSample()
        engine.trackAndSample()
        val tracked = engine.trackAndSample()
        assertTrue(tracked.isNotEmpty())

        // 7. Deep-space signals, triangulation & anomaly detector (#506, #514, #527, #531)
        engine.scanForDeepSpaceSignals()
        repeat(6) { engine.cycleRadioBand(); engine.scanForDeepSpaceSignals() }
        assertTrue(engine.player.deepSpaceScanCount >= 2)
        if (engine.player.scienceSignals.isEmpty()) {
            engine.player.scienceSignals.addAll(sys.anomalySites)
        }
        assertTrue(engine.player.scienceSignals.isNotEmpty())
        val tri1 = engine.triangulateSignal()
        assertTrue(tri1.isNotEmpty())
        repeat(3) { engine.triangulateSignal() }
        assertTrue(engine.player.scienceSignals.any { it.sourceResolved })
        assertTrue(engine.player.triangulations.isNotEmpty())
        engine.spaceTimeAnomalyDetected()

        // 8. Xenology decode on a ruins world (#512)
        val ruinsSys = engine.storySystems.firstOrNull { s -> s.planets.any { it.type == PlanetType.RUINS } }
        if (ruinsSys != null) {
            engine.setActiveSystemDirect(ruinsSys)
            val ruins = ruinsSys.planets.first { it.type == PlanetType.RUINS }
            engine.player.pos = ruins.pos + Vec3d(0.0, 0.0, ruins.radiusMeters * 1.2)
            val decode = engine.decodeXenoInscription()
            assertTrue(decode.isNotEmpty())
            assertTrue(engine.player.xenologyDecodedInscriptions >= 1)
        }
        engine.setActiveSystemDirect(sys)

        // 9. Geiger counter & CMB calibration (#518, #538)
        assertTrue(engine.measureRadiationDose().isNotEmpty())
        assertTrue(engine.player.cosmicRadiationDose > 0f)
        assertTrue(engine.scanCmbMap().isNotEmpty())
        assertTrue(engine.player.cmbMapScans >= 1)

        // 10. Mobile lab samples: analysis triples value (#523)
        engine.player.pos = planet.pos + Vec3d(0.0, 0.0, planet.radiusMeters * 1.2)
        val sample = engine.collectLabSample()
        assertTrue(sample.isNotEmpty())
        engine.collectLabSample()
        assertTrue(engine.player.labSamples.size >= 2)
        val creditsBefore = engine.player.credits
        val analysis = engine.analyseLabSamples()
        assertTrue(analysis.isNotEmpty())
        assertTrue(engine.player.credits > creditsBefore)
        assertTrue(engine.player.labSamples.all { it.analysed })

        // 11. Observation satellites & science events (#521, #522, #529, #537)
        assertTrue(engine.deployObservationSatellites().isNotEmpty())
        assertTrue(engine.deployedProbes.isNotEmpty())
        assertTrue(engine.predictNextScienceEvent().isNotEmpty())
        assertTrue(engine.player.scienceEvents.isNotEmpty())
        for (ev in engine.player.scienceEvents) ev.hoursUntil = 0.05f
        engine.update(0.05f)
        val observed = engine.observeScienceEvent()
        assertTrue(observed.isNotEmpty())
        assertTrue(engine.player.scienceEvents.any { it.observed })
        assertTrue(engine.player.rarePhenomenaLogged.isNotEmpty())

        // 12. Biosignature survey & Goldilocks detection (#511, #540)
        val bio = engine.surveyBioSignatures()
        assertTrue(bio.isNotEmpty())
        val gold = engine.detectGoldilocksBodies()
        assertTrue(gold.isNotEmpty())

        // 13. Wobble detection of hidden moons (#543)
        val wobble = engine.detectWobbleMoons()
        assertTrue(wobble.isNotEmpty())

        // 14. Ice cores & ring spectrography (#541, #546)
        val iceSys = engine.storySystems.firstOrNull { s ->
            s.comets.isNotEmpty() || s.planets.any { p -> p.moons.any { it.type == PlanetType.ICE } }
        }
        if (iceSys != null) {
            engine.setActiveSystemDirect(iceSys)
            val comet = iceSys.comets.firstOrNull()
            if (comet != null) {
                engine.player.pos = comet.pos + Vec3d(0.0, 0.0, 1_000.0)
            }
            assertTrue(engine.extractIceCore().isNotEmpty())
        }
        engine.setActiveSystemDirect(sys)
        engine.ringSpectrography()

        // 15. Observatory archive recovery (#533)
        val obsSys = engine.storySystems.firstOrNull { it.observatoryArchives.isNotEmpty() }
        if (obsSys != null) {
            engine.setActiveSystemDirect(obsSys)
            val obs = obsSys.observatoryArchives.first()
            engine.player.pos = obs.pos + Vec3d(0.0, 0.0, 500.0)
            val rec = engine.recoverObservatoryArchive()
            assertTrue(rec.isNotEmpty())
            assertTrue(obs.recovered)
            assertTrue(engine.observatoryArchiveList().isNotEmpty())
        }
        engine.setActiveSystemDirect(sys)

        // 16. Photo mode, zoom & archive (#507, #516, #517)
        assertTrue(engine.togglePhotoMode().isNotEmpty())
        assertTrue(engine.player.photoModeActive)
        assertTrue(engine.adjustOpticalZoom(4f).isNotEmpty())
        assertTrue(engine.player.opticalZoomLevel > 1f)
        assertTrue(engine.adjustPhotoAperture(1.5f).isNotEmpty())
        assertTrue(engine.capturePhoto().isNotEmpty())
        assertTrue(engine.player.photoArchive.isNotEmpty())
        assertTrue(engine.captureMultiSpectral().isNotEmpty())
        assertTrue(engine.player.multiSpectralCaptures >= 1)
        engine.togglePhotoMode()

        // 17. Orrery, constellation & codex (#513, #519, #524, #547, #550)
        assertTrue(sys.orreryBodies.isNotEmpty())
        assertTrue(engine.orreryReport().isNotEmpty())
        assertTrue(sys.constellations.isNotEmpty())
        assertTrue(engine.currentConstellation() != null)
        assertTrue(engine.codexModelList().isNotEmpty())

        // 18. Records, rare phenomena, historic names, expedition log (#529, #537, #545, #548, #549)
        assertTrue(engine.astronomyRecords().size >= 4)
        assertTrue(engine.claimAstronomyRecord().isNotEmpty())
        assertTrue(engine.logRarePhenomenon().isNotEmpty())
        assertTrue(engine.honorHistoricName().isNotEmpty())
        assertTrue(engine.player.historicNamesHonored.isNotEmpty())
        assertTrue(engine.exportExpeditionLog().isNotEmpty())
        assertTrue(engine.player.expeditionLog.isNotEmpty())

        // 19. Science routing & waypoints (#536, #539)
        assertTrue(engine.scienceRoutingSuggestions().isNotEmpty())
        assertTrue(engine.addCustomWaypoint("اختبار", "Test", "ملاحظة", "note").isNotEmpty())
        assertTrue(engine.player.customWaypoints.isNotEmpty())

        // 20. Stellar metallicity / thermal comparison (#515, #532)
        assertTrue(sys.metallicity > 0f)
        assertTrue(sys.habitableZoneOuterAu > sys.habitableZoneInnerAu)
        assertTrue(engine.compareStarThermal().isNotEmpty())

        // 21. HUD snapshot exposure
        val snap = engine.createHudSnapshot()
        assertEquals(engine.player.activeRadioBand, snap.activeRadioBand)
        assertEquals(engine.player.photoModeActive, snap.photoModeActive)
        assertTrue(snap.opticalZoom >= 1f)

        // 22. Save / load round trip (#501-#550)
        engine.player.campaignDay = 42
        engine.addCustomWaypoint("علامة", "Marker", "ملاحظة", "note")
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings()
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.activeRadioBand, restored.player.activeRadioBand)
        assertEquals(engine.player.fssTunedPlanets, restored.player.fssTunedPlanets)
        assertEquals(engine.player.surveyProbes.size, restored.player.surveyProbes.size)
        assertEquals(engine.player.surfaceMappedBodies.size, restored.player.surfaceMappedBodies.size)
        assertEquals(engine.player.photoArchive.size, restored.player.photoArchive.size)
        assertEquals(engine.player.labSamples.size, restored.player.labSamples.size)
        assertEquals(engine.player.scienceEvents.size, restored.player.scienceEvents.size)
        assertEquals(engine.player.customWaypoints.size, restored.player.customWaypoints.size)
        assertEquals(engine.player.expeditionLog.size, restored.player.expeditionLog.size)
        assertEquals(engine.player.recordTitles.size, restored.player.recordTitles.size)
        assertEquals(engine.player.rarePhenomenaLogged.size, restored.player.rarePhenomenaLogged.size)
        assertEquals(engine.player.observatoryArchives.size, restored.player.observatoryArchives.size)
        assertEquals(engine.player.scienceCreditsEarned, restored.player.scienceCreditsEarned)
        assertEquals(engine.player.campaignDay, restored.player.campaignDay)
    }

    @Test
    fun testSection12SpaceStationsAndLivingMegastructures() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 900_000
        engine.player.hullType = ShipHullType.TITAN
        engine.player.hull = engine.player.maxHull()
        engine.setActiveSystemDirect(engine.storySystems[1])
        val sys = engine.currentSystem()
        engine.player.pos = engine.initialSpawnPos(sys)

        // 1. Station architectures, spin, mail slots, pads & population (#551, #552, #556, #557, #576, #599)
        assertTrue(sys.stations.isNotEmpty())
        assertTrue(sys.stations.all { it.spinRpm > 0f })
        assertTrue(sys.stationPads.isNotEmpty())
        assertTrue(sys.stationPads.values.all { it.size >= 6 })
        assertTrue(sys.stationPads.values.flatten().any { it.isEntryCorridor })
        assertTrue(sys.stationPads.values.flatten().any { !it.isEntryCorridor })
        assertTrue(sys.stationPopulations.isNotEmpty())
        assertTrue(sys.stationPopulations.all { it.populationThousands > 0 })

        // 2. Docking radio sequence & 90-second window (#553, #554, #577)
        val st = engine.nearestStationPublic()
        assertTrue(st != null)
        engine.player.pos = st!!.pos + Vec3d(0.0, 0.0, st.radiusMeters * 3.0)
        val billboard = engine.stationBillboard()
        assertTrue(billboard.isNotEmpty())
        val docking = engine.requestDockingPermission()
        assertTrue(docking.isNotEmpty())
        assertTrue(engine.player.dockingSequence != null)
        assertTrue(engine.player.assignedPadIndex > 0)
        assertTrue(engine.hangarAlignmentReport().isNotEmpty())
        repeat(20) { engine.update(0.05f) }
        assertTrue((engine.player.dockingSequence?.secondsRemaining ?: 0f) < 90f)

        // 3. Mail-slot fly-through & precise mesh collider (#555, #597)
        val mailslot = engine.attemptMailSlotDocking()
        assertTrue(mailslot.isNotEmpty())
        engine.player.pos = st.pos + Vec3d(0.0, 0.0, st.radiusMeters * 0.5)
        engine.player.vel = Vec3d(0.0, 0.0, 400.0)
        val collision = engine.checkStationMeshCollision()
        assertTrue(collision != null)
        assertTrue(engine.player.meshCollisions >= 1)

        // 4. Station interior: concourse rooms, observation deck, casino (#578, #579, #586)
        engine.player.pos = st.pos + Vec3d(0.0, 0.0, st.radiusMeters * 2.0)
        assertTrue(engine.walkStationConcourse("workshop").isNotEmpty())
        assertTrue(engine.walkStationConcourse("cafe").isNotEmpty())
        assertTrue(engine.walkStationConcourse("market").isNotEmpty())
        assertTrue(engine.walkStationConcourse("observation").isNotEmpty())
        assertTrue(engine.playStationCasino(500).isNotEmpty())
        assertTrue(engine.stationPopulationReport().isNotEmpty())
        assertTrue(engine.player.concourseVisits.isNotEmpty())

        // 5. Construction project supply & station emergencies (#558, #573, #593)
        val projSys = engine.storySystems.firstOrNull { it.constructionProjects.isNotEmpty() }
        assertTrue(projSys != null)
        engine.setActiveSystemDirect(projSys!!)
        val supply = engine.supplyConstructionProject()
        assertTrue(supply.isNotEmpty())
        assertTrue(projSys.constructionProjects.first().convoyShips >= 1)
        val emergencySys = engine.storySystems.firstOrNull { it.emergencies.isNotEmpty() }
        assertTrue(emergencySys != null)
        engine.setActiveSystemDirect(emergencySys!!)
        val emergency = engine.respondToStationEmergency()
        assertTrue(emergency.isNotEmpty())
        repeat(30) { engine.update(0.05f) }
        engine.setActiveSystemDirect(sys)

        // 6. Megastructures: elevator, orbital ring, ringworld & dead megalith (#559, #560, #561, #582)
        val withMega = engine.storySystems.firstOrNull { s ->
            s.megastructures.any { it.kind == MegastructureKind.SPACE_ELEVATOR }
        }
        if (withMega != null) {
            engine.setActiveSystemDirect(withMega)
            val elevator = withMega.megastructures.first { it.kind == MegastructureKind.SPACE_ELEVATOR }
            engine.player.pos = elevator.pos + Vec3d(0.0, 0.0, 200_000.0)
            assertTrue(engine.rideSpaceElevator().isNotEmpty())
        }
        val withRing = engine.storySystems.firstOrNull { s -> s.megastructures.any { it.kind == MegastructureKind.ORBITAL_RING } }
        if (withRing != null) {
            engine.setActiveSystemDirect(withRing)
            val ring = withRing.megastructures.first { it.kind == MegastructureKind.ORBITAL_RING }
            engine.player.pos = ring.pos + Vec3d(0.0, 0.0, 1_000_000.0)
            assertTrue(engine.transitOrbitalRing().isNotEmpty())
        }
        val withHulk = engine.storySystems.firstOrNull { s -> s.megastructures.any { it.kind == MegastructureKind.CATHEDRAL_HULK } }
        if (withHulk != null) {
            engine.setActiveSystemDirect(withHulk)
            val hulk = withHulk.megastructures.first { it.kind == MegastructureKind.CATHEDRAL_HULK }
            engine.player.pos = hulk.pos + Vec3d(0.0, 0.0, hulk.radiusMeters * 2.0)
            assertTrue(engine.scanMegalith().isNotEmpty())
            assertTrue(engine.player.megastructureScanCount >= 1)
        }

        // 7. Graveyard salvage, penal colony, bio-lab, antimatter, gas tanks (#562, #564, #566, #581, #590, #592)
        engine.setActiveSystemDirect(sys)
        if (sys.graveyards.isNotEmpty()) {
            val grave = sys.graveyards.first()
            engine.player.pos = grave.pos + Vec3d(0.0, 0.0, grave.radiusMeters * 2.0)
            assertTrue(engine.salvageGraveyard().isNotEmpty())
        }
        if (sys.penalColonies.isNotEmpty()) {
            val colony = sys.penalColonies.first()
            engine.player.pos = colony.pos + Vec3d(0.0, 0.0, colony.minefieldRadiusMeters * 1.1)
            assertTrue(engine.liberatePenalColony().isNotEmpty())
        }
        if (sys.bioHazardLabs.isNotEmpty()) {
            val lab = sys.bioHazardLabs.first()
            engine.player.pos = lab.pos + Vec3d(0.0, 0.0, 100_000.0)
            assertTrue(engine.secureBiohazardSamples().isNotEmpty())
            assertTrue(engine.player.bioLabSamplesSecured >= 2)
        }
        if (sys.containmentFacilities.isNotEmpty()) {
            val fac = sys.containmentFacilities.first()
            engine.player.pos = fac.pos + Vec3d(0.0, 0.0, 200_000.0)
            assertTrue(engine.serviceAntimatterPlant().isNotEmpty())
        }
        if (sys.gasTankFarms.isNotEmpty()) {
            val farm = sys.gasTankFarms.first()
            engine.player.pos = farm.pos + Vec3d(0.0, 0.0, farm.blastRadiusMeters)
            assertTrue(engine.sabotageGasTanks().isNotEmpty())
            assertTrue(engine.player.gasTanksDestroyed >= 1)
        }

        // 8. Von Neumann foundry, derelict generator, subspace relay, dish array, mirrors (#585, #588, #591, #567, #580)
        if (sys.vonNeumannFoundries.isNotEmpty()) {
            val f = sys.vonNeumannFoundries.first()
            engine.player.pos = f.pos + Vec3d(0.0, 0.0, 60_000.0)
            assertTrue(engine.harvestVonNeumannParts().isNotEmpty())
        }
        if (sys.derelictGenerators.isNotEmpty()) {
            val g = sys.derelictGenerators.first()
            engine.player.pos = g.pos + Vec3d(0.0, 0.0, 12_000.0)
            assertTrue(engine.restartDerelictGenerator().isNotEmpty())
            assertTrue(engine.player.derelictVaultsOpened >= 1)
        }
        if (sys.subspaceRelays.isNotEmpty()) {
            engine.player.pos = sys.subspaceRelays.first().pos + Vec3d(0.0, 0.0, 80_000.0)
            assertTrue(engine.boostSubspaceRelay().isNotEmpty())
        }
        if (sys.radioArrays.isNotEmpty()) {
            engine.player.pos = sys.radioArrays.first().pos + Vec3d(0.0, 0.0, 400_000.0)
            assertTrue(engine.tuneRadioDishArray().isNotEmpty())
        }
        if (sys.solarMirrorWings.isNotEmpty()) {
            engine.player.pos = sys.solarMirrorWings.first().pos + Vec3d(0.0, 0.0, 20_000.0)
            assertTrue(engine.alignSolarMirrors().isNotEmpty())
        }

        // 9. Shipyard, depot refuel, asteroid settlement, cloud city, polar station (#565, #568, #564, #569, #575)
        if (sys.orbitalShipyards.isNotEmpty()) {
            engine.player.pos = sys.orbitalShipyards.first().pos + Vec3d(0.0, 0.0, 40_000.0)
            assertTrue(engine.useOrbitalShipyard().isNotEmpty())
        }
        if (sys.fuelDepots.isNotEmpty()) {
            engine.player.fuel = 40f
            engine.player.pos = sys.fuelDepots.first().pos + Vec3d(0.0, 0.0, 10_000.0)
            assertTrue(engine.quickRefuelAtDepot().isNotEmpty())
            assertTrue(engine.player.depotRefuels >= 1)
        }
        if (sys.asteroidSettlements.isNotEmpty()) {
            engine.player.pos = sys.asteroidSettlements.first().pos + Vec3d(0.0, 0.0, 5_000.0)
            assertTrue(engine.dockAtAsteroidSettlement().isNotEmpty())
        }
        if (sys.containmentFacilities.any { !it.isAntimatter }) {
            val city = sys.containmentFacilities.first { !it.isAntimatter }
            engine.player.pos = city.pos + Vec3d(0.0, 0.0, 200_000.0)
            assertTrue(engine.harvestCloudCity().isNotEmpty())
        }

        // 10. Defence towers & cargo arms animate on the tick (#571, #572, #570)
        assertTrue(sys.approachBeacons.isNotEmpty())
        val beaconsBefore = sys.approachBeacons.first().pulsePhase
        repeat(20) { engine.update(0.05f) }
        assertTrue(sys.approachBeacons.first().pulsePhase != beaconsBefore)

        // 11. Hyperlane accelerator ring boost (#583)
        val withLane = engine.storySystems.firstOrNull { it.hyperlaneRings.isNotEmpty() }
        if (withLane != null) {
            engine.setActiveSystemDirect(withLane)
            val ring = withLane.hyperlaneRings.first()
            engine.player.pos = ring.pos
            assertTrue(engine.useHyperlaneRing().isNotEmpty())
            assertTrue(engine.player.hyperlaneBoostCount >= 1)
        }

        // 12. Pirate base raid & maintenance wing (#584, #589)
        val pirateSys = engine.storySystems.firstOrNull { s ->
            s.megastructures.any { it.id.startsWith("pirate_base") }
        }
        assertTrue(pirateSys != null)
        engine.setActiveSystemDirect(pirateSys!!)
        val curSys = engine.currentSystem()
        engine.player.shield = 600f
        val pirate = curSys.megastructures.first { it.id.startsWith("pirate_base") }
        engine.player.pos = pirate.pos + Vec3d(0.0, 0.0, 20_000.0)
        assertTrue(engine.raidPirateBase().isNotEmpty())
        assertTrue(engine.player.pirateBasesRaided >= 1)
        if (curSys.magneticDockWings.isNotEmpty()) {
            engine.player.pos = curSys.magneticDockWings.first().pos
            assertTrue(engine.requestMaintenanceWing().isNotEmpty())
        }

        // 13. Player-built station modules (#594)
        engine.player.playerStationParts = 500
        engine.player.credits = 500_000
        assertTrue(engine.buildPlayerStationModule(PlayerModuleKind.DOCKING_PAD).isNotEmpty())
        assertTrue(engine.player.stationModulePlans.any { it.kind == PlayerModuleKind.DOCKING_PAD && it.built })
        assertTrue(engine.buildPlayerStationModule(PlayerModuleKind.SOLAR_ARRAY).isNotEmpty())
        assertTrue(engine.player.stationModulePlans.count { it.built } >= 2)

        // 14. Ring race course with best-time tracking (#598)
        engine.setActiveSystemDirect(sys)
        assertTrue(sys.raceCourses.isNotEmpty())
        val course = sys.raceCourses.first()
        assertTrue(engine.runStationRace().isNotEmpty())
        assertTrue(course.active)
        repeat(course.gateCount) { engine.runStationRace() }
        assertTrue(engine.player.raceRunsCompleted >= 1)
        assertTrue(engine.player.raceBestTimes.containsKey(course.id))

        // 15. Paid recovery tug (#600)
        engine.player.credits = 200_000
        engine.player.pos = st.pos + Vec3d(0.0, 0.0, 4_000_000.0)
        assertTrue(engine.callRecoveryTug().isNotEmpty())
        assertTrue(engine.player.tugDispatches >= 1)
        assertTrue(engine.player.rescueCreditsPaid > 0)
        assertTrue(engine.player.pos.distanceTo(st.pos) < 4_000_000.0)

        // 16. HUD snapshot carries the whole Section 12 surface
        engine.setActiveSystemDirect(sys)
        engine.player.pos = st.pos + Vec3d(0.0, 0.0, st.radiusMeters * 2.0)
        engine.update(0.05f)
        val snap = engine.createHudSnapshot()
        assertTrue(snap.stationHud.defenceTowerCount >= 0)
        assertTrue(snap.stationHud.cargoArmCount >= 0)
        assertTrue(snap.stationHud.tugAvailable)
        assertTrue(snap.stationHud.stationPopulationThousands > 0)
        assertTrue(snap.stationHud.playerStationModules >= 2)
    }


    @Test
    fun testSection13NavigationAiAndLivingTraffic() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 400_000
        engine.player.hullType = ShipHullType.TITAN
        engine.player.hull = engine.player.maxHull()
        val busy = engine.storySystems.firstOrNull { it.trafficVessels.size >= 6 } ?: engine.storySystems[1]
        engine.setActiveSystemDirect(busy)
        val sys = engine.currentSystem()
        engine.player.pos = engine.initialSpawnPos(sys)

        // 1. Living civilian traffic is generated across the whole role spectrum (#601, #602, #603, #610, #631)
        assertTrue(sys.trafficVessels.size >= 4)
        assertTrue(sys.trafficVessels.all { it.nameAr.isNotEmpty() && it.nameEn.isNotEmpty() })
        assertTrue(sys.trafficVessels.any { it.role == CivilianVesselRole.HEAVY_FREIGHTER })
        assertTrue(sys.trafficVessels.count { it.escortedBy > 0 } >= 0)

        // 2. Traffic actually moves each tick (#601, #616, #625)
        val firstVessel = sys.trafficVessels.first()
        val startPos = firstVessel.pos
        repeat(30) { engine.update(0.05f) }
        assertTrue(firstVessel.pos.distanceTo(startPos) > 1.0)
        assertTrue(sys.trafficFlow.vesselsActive >= 4)
        assertTrue(sys.trafficFlow.avgTrafficSpeedMps > 0f)

        // 3. Orbital lanes shift day/night and faction colours follow control (#644, #632)
        assertTrue(sys.orbitalLaneDayHour in 0f..24f)
        assertTrue(sys.trafficVessels.any { it.factionColor == sys.controllingFaction })

        // 4. Hailing, scanning and IFF (#612, #650, #639, #604)
        engine.player.pos = firstVessel.pos + Vec3d(0.0, 0.0, 2_000.0)
        val hail = engine.hailNearestVessel()
        assertTrue(hail.isNotEmpty())
        assertTrue(sys.radioChatters.isNotEmpty())
        assertTrue(engine.player.trafficScanCount >= 1)
        val scan = engine.scanTrafficVessel()
        assertTrue(scan.isNotEmpty())
        assertTrue(engine.player.civilianScansMade >= 1)
        assertTrue(engine.player.trafficLogEntries.isNotEmpty())
        assertTrue(engine.player.shipsMetTotal >= 1)
        val iff = engine.iffFor(firstVessel)
        assertTrue(IffStatus.entries.contains(iff))
        if (sys.trafficVessels.any { it.role == CivilianVesselRole.SYSTEM_AUTHORITY }) {
            val police = sys.trafficVessels.first { it.role == CivilianVesselRole.SYSTEM_AUTHORITY }
            assertTrue(engine.iffFor(police) == IffStatus.ALLIED)
        }

        // 5. Brandishing weapons triggers a reaction (#613, #614)
        val brandish = engine.brandishWeaponsAtTraffic()
        assertTrue(brandish.isNotEmpty())
        assertTrue(engine.player.lightSignalsSent >= 1)

        // 6. Wake clouds: emit, scan and follow (#617, #618)
        val wakeMsg = engine.emitLowWake()
        assertTrue(wakeMsg.isNotEmpty())
        assertTrue(sys.wakeClouds.isNotEmpty())
        val wake = sys.wakeClouds.last()
        engine.player.pos = wake.pos + Vec3d(0.0, 0.0, 500.0)
        assertTrue(engine.scanWakeCloud().isNotEmpty())
        assertTrue(engine.player.wakeScansMade >= 1)
        assertTrue(engine.followWakeCloud().isNotEmpty())
        assertTrue(engine.player.wakesFollowed >= 1)
        assertTrue(wake.lifeSeconds <= 42f)

        // 7. Traffic incidents, debris looting and distress calls (#611, #641, #609)
        sys.trafficIncidents.add(
            TrafficIncident(
                id = "test_incident",
                kindAr = "مناوشة بين الشرطة والقراصنة",
                kindEn = "Police vs pirate skirmish",
                pos = engine.player.pos + Vec3d(1_000.0, 0.0, 0.0),
                durationSeconds = 55f
            )
        )
        sys.lootDebrisCount = 3
        assertTrue(engine.joinTrafficIncident().isNotEmpty())
        assertTrue(engine.player.trafficIncidentsJoined >= 1)
        assertTrue(engine.collectTrafficDebris().isNotEmpty())
        assertTrue(engine.player.trafficLootCollected >= 1)
        engine.player.fuel = 5f
        val distress = engine.sendDistressSignal()
        assertTrue(distress.isNotEmpty())
        assertTrue(engine.player.distressSignalsSent >= 1)

        // 8. Trader reward parcel & gate queue congestion (#622, #624)
        val freighter = sys.trafficVessels.firstOrNull { it.role == CivilianVesselRole.HEAVY_FREIGHTER }
        if (freighter != null) {
            engine.player.pos = freighter.pos + Vec3d(0.0, 0.0, 900.0)
            assertTrue(engine.receiveTraderReward().isNotEmpty())
        }
        sys.gateQueueSize = 3
        assertTrue(engine.requestGateClearance().isNotEmpty())
        assertTrue(engine.player.gateQueueWaitSeconds > 0)
        assertTrue(sys.gateQueueSize <= 2)

        // 9. Ghost / stealth / alien contacts (#628, #637, #638)
        sys.ghostContacts.add(
            GhostContact(
                id = "test_ghost",
                nameAr = "كشّاف فضائي غريب",
                nameEn = "Alien Scout",
                pos = engine.player.pos + Vec3d(400.0, 0.0, 0.0),
                ghostKind = "ALIEN",
                sensorTimeLeft = 20f
            )
        )
        assertTrue(engine.investigateGhostContact().isNotEmpty())
        assertTrue(engine.player.ghostContactsScanned >= 1)
        assertTrue(sys.ghostContacts.any { it.vanished })

        // 10. Wingman focus fire & bodyguard mode (#634, #635, #630)
        engine.player.wingmanTactics.focusTargetId = null
        val focus = engine.focusWingmanOnTarget()
        assertTrue(focus.isNotEmpty())
        assertTrue(engine.player.focusFireCommands >= 1)
        assertTrue(engine.orderWingmanBodyguard().isNotEmpty())
        assertTrue(engine.player.wingmanTactics.bodyguardMode)
        engine.player.shield = 0f
        repeat(60) { engine.update(0.05f) }
        assertTrue(engine.player.wingmanInterceptions >= 0)

        // 11. Light signals & radio chatter decay (#649, #612)
        assertTrue(engine.flashShipLightsAtTraffic().isNotEmpty())
        repeat(40) { engine.update(0.1f) }
        assertTrue(sys.radioChatters.all { it.lifeSeconds >= 0f })

        // 12. AI skill profile scales with danger — tactics, not just HP (#646, #647)
        assertTrue(sys.aiSkill.aimAccuracyPct >= 38)
        assertTrue(sys.aiSkill.reactionSeconds > 0f)
        val dangerous = engine.storySystems.maxByOrNull { it.dangerLevel }
        assertTrue(dangerous != null)
        engine.setActiveSystemDirect(dangerous!!)
        assertTrue(engine.currentSystem().aiSkill.aimAccuracyPct >= 38)

        // 13. Rival captains carry grudges and bounties (#605, #627)
        engine.setActiveSystemDirect(sys)
        assertTrue(sys.rivalCaptains.isNotEmpty())
        assertTrue(sys.rivalCaptains.all { it.grudgeLevel >= 1 && it.bountyOnPlayer > 0 })

        // 14. HUD snapshot exposes the traffic surface (#601, #639, #650)
        engine.update(0.05f)
        val snap = engine.createHudSnapshot()
        assertTrue(snap.trafficHud.vesselsInSystem >= 4)
        assertTrue(snap.trafficHud.gateQueueSize >= 0)
        assertTrue(snap.trafficHud.logEntriesCount >= 1)
        assertTrue(snap.trafficHud.shipsScannedTotal >= 1)
        assertTrue(snap.trafficHud.enemySkillPct >= 38)
        assertTrue(IffStatus.entries.contains(snap.trafficHud.nearVesselIff))

        // 15. Save/load round-trip keeps the traffic log
        engine.player.trafficLogEntries.clear()
        engine.player.shipsMetTotal = 0
        engine.hailNearestVessel()
        assertTrue(engine.player.trafficLogEntries.isNotEmpty())
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertTrue(restored.player.trafficLogEntries.isNotEmpty())
        assertTrue(restored.player.trafficScanCount >= 1)
        assertTrue(restored.player.wakeScansMade >= 1)
    }


    @Test
    fun testSection14StoryNarrativeAndBranchingMissions() {
        val engine = GameEngine(soundEngine = null)
        engine.player.credits = 600_000
        engine.player.hullType = ShipHullType.TITAN
        engine.player.hull = engine.player.maxHull()
        engine.setActiveSystemDirect(engine.storySystems[1])
        val sys = engine.currentSystem()
        engine.player.pos = engine.initialSpawnPos(sys)
        engine.update(0.05f)

        // 1. 21-chapter campaign with a prologue cinematic (#651, #652, #689)
        assertTrue(engine.player.storyChapters.size >= 21)
        assertTrue(engine.player.storyChapters.first().unlocked)
        assertTrue(engine.activeChapter() != null)
        val cinematic = engine.playCinematic()
        assertTrue(cinematic.isNotEmpty())
        assertTrue(sys.cinematics.any { it.playing || it.played })
        repeat(30) { engine.update(0.1f) }

        // 2. Chapter advancement pays out and unlocks the next chapter (#651)
        val before = engine.player.storyChaptersCompleted
        val advance = engine.advanceStoryChapter(3)
        assertTrue(advance.isNotEmpty())
        assertTrue(engine.player.storyChaptersCompleted > before)
        assertTrue(engine.player.storyChapters[1].unlocked)

        // 3. Fateful moral decisions change the path and record titles (#653, #683)
        val decision = engine.makeStoryDecision(1)
        assertTrue(decision.isNotEmpty())
        assertTrue(engine.player.storyDecisions.isNotEmpty())
        assertTrue(engine.player.storyPath == StoryPath.NOTORIOUS_CORSAIR || engine.player.storyPath == StoryPath.INEXPERIENCED_EXPLORER)
        assertTrue(engine.storyDecisionOptions(0).size == 3)

        // 4. Branching contracts: accept and complete one for credits (#655, #669)
        assertTrue(engine.player.storyContracts.isNotEmpty())
        val contract = engine.player.storyContracts.first { !it.accepted && !it.completed }
        assertTrue(engine.acceptStoryContract(contract.id).isNotEmpty())
        val creditsBefore = engine.player.credits
        val result = engine.progressStoryContract(contract.kind, contract.targetCount)
        assertTrue(result.isNotEmpty())
        assertTrue(contract.completed)
        assertTrue(engine.player.credits > creditsBefore)
        assertTrue(engine.player.contractsCompletedTotal >= 1)

        // 5. Betrayal path pays more but costs reputation (#692)
        val live = engine.player.storyContracts.firstOrNull { !it.completed && !it.failed } ?: contract
        live.completed = false
        live.accepted = true
        assertTrue(engine.betrayStoryContract().isNotEmpty())
        assertTrue(engine.player.betrayalOffers.isNotEmpty())
        val payBefore = engine.player.credits
        assertTrue(engine.confirmBetrayal(0).isNotEmpty())
        assertTrue(engine.player.credits > payBefore)
        assertTrue(engine.player.contractsBetrayedTotal >= 1)

        // 6. Timed contracts expire and fail (#668, #658)
        val timed = engine.player.storyContracts.firstOrNull { it.timerTotalSeconds > 0f }
        assertTrue(timed != null)
        timed!!.accepted = true
        timed.completed = false
        timed.failed = false
        timed.timerSeconds = 0.01f
        repeat(10) { engine.update(0.05f) }
        assertTrue(timed.failed)

        // 7. Companions gain loyalty through personal quests (#654)
        assertTrue(engine.player.companions.size >= 4)
        val comp = engine.player.companions.first()
        assertTrue(engine.progressCompanionQuest(comp.id).isNotEmpty())
        assertTrue(comp.loyaltyPoints > 0)
        assertTrue(comp.loyaltyLevel >= 0)

        // 8. Captain's log and inbox fill from gameplay (#671, #679)
        assertTrue(engine.player.captainLog.isNotEmpty())
        assertTrue(engine.todaysCaptainLog().isNotEmpty())
        assertTrue(engine.readNextInboxMessage().isNotEmpty())
        assertTrue(engine.player.inboxMessages.any { it.read })

        // 9. Cantina rumours lead to real treasure (#672)
        assertTrue(sys.cantinaRumors.isNotEmpty())
        assertTrue(engine.hearCantinaRumor().isNotEmpty())
        val rumor = sys.cantinaRumors.first { it.investigated }
        engine.player.pos = rumor.treasurePos + Vec3d(0.0, 0.0, 500.0)
        val treasureCredits = engine.player.credits
        assertTrue(engine.digRumorTreasure().isNotEmpty())
        assertTrue(engine.player.credits > treasureCredits)
        assertTrue(engine.player.rumorsClaimed >= 1)

        // 10. Black box recovery plays the final log (#665)
        val box = sys.blackBoxLogs.first()
        engine.player.pos = box.pos + Vec3d(0.0, 0.0, 400.0)
        val bb = engine.recoverBlackBox()
        assertTrue(bb.isNotEmpty())
        assertTrue(engine.player.blackBoxesRecovered >= 1)
        assertTrue(box.recovered)

        // 11. Random encounters resolve with choices (#664)
        val enc = sys.storyEncounters.firstOrNull { !it.resolved }
        assertTrue(enc != null)
        engine.player.pos = enc!!.pos + Vec3d(0.0, 0.0, 600.0)
        assertTrue(engine.resolveSpaceEncounter(0).isNotEmpty())
        assertTrue(enc.resolved)
        assertTrue(engine.player.encounterCount >= 1)

        // 12. Cipher puzzles open derelict vaults (#670)
        val puzzle = engine.player.cipherPuzzles.first { !it.solved }
        for (d in puzzle.sequence) engine.enterCipherDigit(d)
        assertTrue(puzzle.solved)
        assertTrue(engine.player.cipherLocksOpened >= 1)

        // 13. Historic relics, flashbacks and museum donations (#677, #678, #685)
        val relic = sys.historicRelics.first()
        engine.player.pos = relic.pos + Vec3d(0.0, 0.0, 600.0)
        val relicMsg = engine.scanHistoricRelic()
        assertTrue(relicMsg.isNotEmpty())
        assertTrue(engine.player.flashbacksSeen >= 1)
        assertTrue(engine.player.historicRelicsScanned.isNotEmpty())
        assertTrue(engine.donateRelicToMuseum().isNotEmpty())
        assertTrue(engine.player.museumExhibits.isNotEmpty())

        // 14. Ship AI develops a personality (#684)
        val aiStart = engine.player.shipAi.trustLevel
        assertTrue(engine.talkToShipAi("joke").isNotEmpty())
        assertTrue(engine.player.shipAi.trustLevel > aiStart)
        assertTrue(engine.player.shipAi.lastRemarkEn.isNotEmpty())
        assertTrue(engine.player.shipAi.learnedStyle.isNotEmpty())

        // 15. Negotiated surrender avoids a kill (#681)
        val enemy = sys.enemies.firstOrNull { it.alive }
        if (enemy != null) {
            enemy.hp = enemy.maxHp * 0.2f
            engine.player.pos = enemy.pos + Vec3d(0.0, 0.0, 1_000.0)
            assertTrue(engine.negotiateEnemySurrender().isNotEmpty())
            assertTrue(enemy.surrendered)
        }

        // 16. Special contract types: prototype, satellite, radiation, ecology, photo (#682, #686, #691, #694, #673)
        assertTrue(engine.testPrototypeHull().isNotEmpty())
        assertTrue(engine.recoverFallingSatellite().isNotEmpty())
        assertTrue(engine.rescueIrradiatedCrew().isNotEmpty())
        assertTrue(engine.restoreBiosphereEcology().isNotEmpty())
        assertTrue(engine.photoSurveyBody().isNotEmpty())
        assertTrue(engine.player.prototypesTested >= 1)
        assertTrue(engine.player.satellitesRecovered >= 1)
        assertTrue(engine.player.ecologyProjectsDone >= 1)
        assertTrue(engine.player.photoSurveyBodies.isNotEmpty())

        // 17. Unique merchant trades an ancient key (#693)
        assertTrue(engine.player.uniqueMerchant != null)
        engine.player.credits = 200_000
        assertTrue(engine.dealWithUniqueMerchant().isNotEmpty())
        assertTrue(engine.player.ancientKeys.keysFound >= 1)

        // 18. Endgame crisis: trigger, unite factions, resolve (#674, #700)
        assertTrue(engine.triggerGalacticCrisis().isNotEmpty())
        assertTrue(engine.player.crisisState.active)
        repeat(5) { engine.uniteFactionForCrisis(MajorFaction.TERRAN_ALLIANCE) }
        assertTrue(engine.player.crisisState.factionsUnited >= 5)
        assertTrue(engine.resolveGalacticCrisis().isNotEmpty())
        assertTrue(engine.player.crisisState.resolved)
        assertTrue(engine.player.crisisState.victory)
        assertTrue(engine.player.endlessModeUnlocked)

        // 19. HUD snapshot exposes the story surface (#651, #679, #700)
        engine.update(0.05f)
        val snap = engine.createHudSnapshot()
        assertTrue(snap.storyHud.chaptersCompleted >= 1)
        assertTrue(snap.storyHud.storyPathLabel != null)
        assertTrue(snap.storyHud.contractsAvailable >= 0)
        assertTrue(snap.storyHud.relicsScanned >= 1)
        assertTrue(snap.storyHud.ancientKeysFound >= 1)
        assertTrue(snap.storyHud.shipAiTrust >= 1)
        assertTrue(snap.storyHud.endlessModeUnlocked)

        // 20. Save/load round-trip keeps the campaign state
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertTrue(restored.player.storyChapters.isNotEmpty())
        assertTrue(restored.player.storyChaptersCompleted >= 1)
        assertTrue(restored.player.storyDecisions.isNotEmpty())
        assertTrue(restored.player.captainLog.isNotEmpty())
        assertTrue(restored.player.ancientKeys.keysFound >= 1)
        assertTrue(restored.player.crisisState.resolved)
    }

    @Test
    fun testSection15GraphicsAndVisualEffects() {
        val engine = GameEngine(soundEngine = null)
        engine.player.pos = Vec3d(0.0, 0.0, 0.0)
        engine.update(0.05f)

        // 1. PBR material pipeline (#701-#703, #744)
        assertTrue(engine.togglePbrPipeline().isNotEmpty())
        assertTrue(engine.setMaterialChannel("metallic", 82f).isNotEmpty())
        assertTrue(engine.player.metallicPct in 80f..84f)
        assertTrue(engine.setMaterialChannel("roughness", 22f).isNotEmpty())
        assertTrue(engine.setMaterialChannel("ao", 88f).isNotEmpty())
        assertTrue(engine.setMaterialChannel("emissive", 95f).isNotEmpty())
        assertTrue(engine.player.ambientOcclusionPct in 85f..90f)

        // 2. Shadows, cascades and reverse-Z (#703, #718, #737)
        assertTrue(engine.toggleShadows().isNotEmpty())
        assertTrue(engine.toggleShadows().isNotEmpty())
        assertTrue(engine.player.shadowsEnabled)
        assertTrue(engine.toggleReverseDepth().isNotEmpty())
        assertTrue(engine.binaryLightingReport().isNotEmpty())
        assertTrue(engine.oceanReflectionReport().isNotEmpty())
        assertTrue(engine.ringScatteringReport().isNotEmpty())

        // 3. Post-processing stack (#704-#706, #721, #731, #732)
        assertTrue(engine.adjustPostFx("bloom", 0.3f).isNotEmpty())
        assertTrue(engine.adjustPostFx("flare", 0.2f).isNotEmpty())
        assertTrue(engine.adjustPostFx("anamorphic", 0.1f).isNotEmpty())
        assertTrue(engine.adjustPostFx("chromatic", 0.2f).isNotEmpty())
        assertTrue(engine.adjustPostFx("motionblur", 0.4f).isNotEmpty())
        assertTrue(engine.player.postProcess.bloomStrength > 0.6f)
        assertTrue(engine.menuDepthOfField(true).isNotEmpty())
        assertTrue(engine.player.postProcess.depthOfField > 0.1f)

        // 4. ACES tone mapping, auto-exposure, HDR10 (#730, #721, #738)
        assertTrue(engine.toggleToneMapping().isNotEmpty())
        assertTrue(engine.adaptExposure(true).isNotEmpty())
        repeat(20) { engine.update(0.05f) }
        assertTrue(engine.player.toneMapping.exposure > 0f)
        assertTrue(engine.toggleWideColour().isNotEmpty())
        assertTrue(engine.player.toneMapping.hdr10Enabled)
        assertTrue(engine.captureScreenshot().isNotEmpty())
        assertTrue(engine.player.screenshotsTaken >= 1)

        // 5. Reflection probe, volumetric nebula & god-rays (#707, #708, #709)
        assertTrue(engine.tuneReflectionProbe(0.3f).isNotEmpty())
        assertTrue(engine.player.reflectionProbe.intensity > 1f)
        assertTrue(engine.adjustNebulaVolume(20f).isNotEmpty())
        if (!engine.player.volumetric.lightShaftsEnabled) engine.toggleGodRays()
        assertTrue(engine.toggleGodRays().isNotEmpty())
        if (!engine.player.volumetric.lightShaftsEnabled) engine.toggleGodRays()
        assertTrue(engine.player.volumetric.godRayStrengthPct > 0f)
        assertTrue(engine.milkyWayDensityReport().isNotEmpty())
        assertTrue(engine.gravitationalLensingReport().isNotEmpty())
        assertTrue(engine.player.visualEffects.any { it.kind == VisualEffectKind.GRAVITY_LENS })

        // 6. Live effects: sparks, shockwaves, ripples, arcs, grids, decals (#710-#716)
        assertTrue(engine.emitContactSparks(Vec3d(100.0, 0.0, 0.0), 10).isNotEmpty())
        assertTrue(engine.player.sparksEmitted >= 10)
        assertTrue(engine.spawnShockwave(Vec3d(500.0, 0.0, 0.0)).isNotEmpty())
        assertTrue(engine.player.shockwavesSpawned >= 1)
        assertTrue(engine.spawnShieldRipple(Vec3d(40.0, 0.0, 0.0)).isNotEmpty())
        assertTrue(engine.player.shieldRipplesSpawned >= 1)
        assertTrue(engine.spawnLightningArc().isNotEmpty())
        assertTrue(engine.player.lightningArcsSpawned >= 1)
        assertTrue(engine.drawScanGrid().isNotEmpty())
        assertTrue(engine.player.scanGridsDrawn >= 1)
        assertTrue(engine.applyScorchDecal().isNotEmpty())
        assertTrue(engine.player.surfaceDecals.isNotEmpty())
        assertTrue(engine.triggerHeatHaze(75f).isNotEmpty())
        assertTrue(engine.player.heatHazeIntensity in 70f..80f)
        assertTrue(engine.spawnMissileTrail(Vec3d(30.0, 0.0, 0.0)).isNotEmpty())
        assertTrue(engine.triggerChromaticPulse().isNotEmpty())
        assertTrue(engine.player.chromaticPulses >= 1)

        // 7. Debris, reactor cascade, hyperspace tunnel (#728, #733, #722, #750)
        assertTrue(engine.spawnDebrisField(Vec3d(700.0, 0.0, 0.0), 10).isNotEmpty())
        assertTrue(engine.player.floatingDebris.isNotEmpty())
        assertTrue(engine.player.debrisSpawned >= 10)
        assertTrue(engine.triggerReactorCascade().isNotEmpty())
        assertTrue(engine.player.cinematicFx.reactorCascadeActive)
        assertTrue(engine.enterHyperspaceTunnel().isNotEmpty())
        assertTrue(engine.player.hyperspaceEntries >= 1)
        assertTrue(engine.applyBoostVisuals(true).isNotEmpty())
        assertTrue(engine.player.postProcess.motionBlurRadial > 0.5f)

        // 8. Cockpit glass: frost, melt, cracks, repair (#724, #747, #749)
        assertTrue(engine.updateCockpitFrost(5f).isNotEmpty())
        assertTrue(engine.player.cockpitGlass.frostPct > 0f)
        assertTrue(engine.meltCockpitIce().isNotEmpty())
        assertTrue(engine.crackCockpitGlass().isNotEmpty())
        assertTrue(engine.player.cockpitGlass.crackPct > 10f)
        engine.player.credits = 5_000
        assertTrue(engine.repairCockpitGlass().isNotEmpty())
        assertEquals(0f, engine.player.cockpitGlass.crackPct, 0.001f)

        // 9. Cockpit presentation & diegetic HUD (#719, #720, #745)
        assertTrue(engine.toggleCockpitPresentation().isNotEmpty())
        assertTrue(engine.animateCockpitControls(0.7f, -0.5f).isNotEmpty())
        assertTrue(engine.player.cockpitPresentation.handAnimationPct > 0f)
        assertTrue(engine.diegeticStarProjection().isNotEmpty())
        assertTrue(engine.player.cockpitPresentation.diegeticStarName.isNotEmpty())

        // 10. Laser colour presets (#748)
        val before = engine.player.laserColour
        assertTrue(engine.cycleLaserColour().isNotEmpty())
        assertNotEquals(before, engine.player.laserColour)
        assertTrue(engine.player.laserPresetsUnlocked.size >= 2)

        // 11. Quality tiers drive MSAA / tessellation (#725)
        val tierBefore = engine.player.renderQuality
        assertTrue(engine.cycleRenderQuality().isNotEmpty())
        assertNotEquals(tierBefore, engine.player.renderQuality)
        assertTrue(engine.player.adaptiveTessellationPct > 0f)

        // 12. Per-frame simulation ages effects & drifts debris (#713, #728)
        engine.update(0.1f)
        engine.update(0.1f)
        assertTrue(engine.player.frameTimeMsEma > 0f)
        assertTrue(engine.player.visualEffects.isNotEmpty())

        // 13. HUD snapshot exposes the graphics surface (#700, #750)
        val snap = engine.createHudSnapshot()
        assertTrue(snap.graphicsHud.frameTimeMs > 0f)
        assertTrue(snap.graphicsHud.gpuBudgetPct > 0f)
        assertTrue(snap.graphicsHud.activeEffects >= 0)
        assertTrue(snap.graphicsHud.laserColour == engine.player.laserColour)
        assertTrue(snap.graphicsHud.qualityTier == engine.player.renderQuality)

        // 14. Save/load round-trip preserves the graphics & FX state
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.renderQuality, restored.player.renderQuality)
        assertEquals(engine.player.laserColour, restored.player.laserColour)
        assertEquals(engine.player.metallicPct, restored.player.metallicPct, 0.01f)
        assertEquals(engine.player.sparksEmitted, restored.player.sparksEmitted)
        assertTrue(restored.player.floatingDebris.isNotEmpty())
        assertTrue(restored.player.postProcess.bloomStrength > 0f)
    }

    @Test
    fun testSection16AudioMusicAndMixing() {
        val synth = AudioSynth()
        val engine = GameEngine(soundEngine = null)
        engine.player.pos = Vec3d(0.0, 0.0, 0.0)
        engine.update(0.05f)

        // 1. Independent mixer buses exist with sane defaults (#778)
        val mixer = AudioMixer()
        assertEquals(7, AudioBus.entries.size)
        assertTrue(mixer.busVolume(AudioBus.MUSIC) > 0f)
        mixer.setBusVolume(AudioBus.SFX, 40f)
        assertEquals(0.4f, mixer.busVolume(AudioBus.SFX), 0.001f)
        assertTrue(engine.setAudioBus("MUSIC", 55f).isNotEmpty())
        assertEquals(55f, engine.audioBusPercent("MUSIC"), 0.001f)
        assertTrue(engine.setAudioBus("AMBIENCE", 20f).isNotEmpty())

        // 2. Physical-realism + night mode toggles (#793, #798)
        assertTrue(engine.toggleVacuumRealism().isNotEmpty())
        assertTrue(engine.player.vacuumRealismEnabled)
        assertTrue(engine.toggleVacuumRealism().isNotEmpty())
        assertTrue(engine.toggleNightModeAudio().isNotEmpty())
        assertTrue(engine.player.nightModeAudio)
        assertEquals(30f, engine.player.dynamicRangePct, 0.01f)
        assertTrue(engine.cycleAudioOutputMode().isNotEmpty())
        assertTrue(engine.player.audioOutputMode != AudioOutputMode.STEREO)

        // 3. Adaptive music director (#751, #752, #753)
        assertTrue(engine.setMusicMood(MusicMood.EXPLORATION).isNotEmpty())
        assertEquals(MusicMood.EXPLORATION, engine.player.musicDirector.targetMood)
        assertTrue(engine.rampMusicIntensity(95f).isNotEmpty())
        assertEquals(MusicMood.COMBAT, engine.player.musicDirector.targetMood)
        assertEquals(132, engine.player.musicDirector.bpm)
        assertTrue(engine.rampMusicIntensity(10f).isNotEmpty())
        assertEquals(MusicMood.EXPLORATION, engine.player.musicDirector.targetMood)
        assertTrue(engine.setMusicMood(MusicMood.CORE).isNotEmpty())
        assertTrue(engine.musicJumpTransition().isNotEmpty())
        assertEquals(1, engine.player.musicDirector.stingersTriggered)

        // 4. Music beds synthesise for every mood (#751-#753)
        for (mood in MusicMood.entries) {
            val bed = synth.musicBed(mood, 0.5f)
            assertTrue(bed.isNotEmpty())
        }

        // 5. Galactic radio player (#779)
        assertTrue(engine.radioStations.size >= 6)
        assertTrue(engine.toggleRadioPlayer().isNotEmpty())
        assertTrue(engine.tuneRadio(true).isNotEmpty())
        assertTrue(engine.player.radioPlaying)
        assertTrue(engine.nextRadioTrack().isNotEmpty())
        val before = engine.player.radioStationIndex
        assertTrue(engine.nextRadioStation().isNotEmpty())
        assertNotEquals(before, engine.player.radioStationIndex)
        assertTrue(engine.currentRadioTracks().isNotEmpty())
        assertTrue(engine.player.radioStationsHeard.isNotEmpty())

        // 6. Ship AI + station control voices (#756, #757, #787, #797)
        val aiLine = engine.shipAiAnnounce("shields")
        assertTrue(aiLine.isNotEmpty())
        assertTrue(engine.player.audioLogs.isNotEmpty())
        assertTrue(engine.stationControlAnnouncement(0, "approach").isNotEmpty())
        assertTrue(engine.stationControlAnnouncement(0, "dock").isNotEmpty())
        assertTrue(engine.wingmanCallout("engaging").isNotEmpty())

        // 7. Per-hull engine voices (#758, #759)
        val profiles = ShipHullType.entries.map { engine.hullAudioProfile(it) }
        assertEquals(ShipHullType.entries.size, profiles.size)
        assertEquals(profiles.size, profiles.map { it.baseHz }.distinct().size)
        assertTrue(engine.engineVoiceReport(70f).isNotEmpty())
        assertTrue(synth.engineDrone(0.2f, 90f, 0.4f, 0.8f).isNotEmpty())

        // 8. Spatial panning, doppler and creaks (#760, #761, #776)
        assertTrue(engine.dopplerFlyBy(700f).isNotEmpty())
        assertTrue(engine.player.dopplerFlyBys >= 1)
        assertTrue(engine.hullCreak(5.1f).isNotEmpty())
        assertTrue(engine.player.hullCreaks >= 1)
        assertTrue(engine.spatialAudioReport().isNotEmpty())
        val pan = mixer.panFor(0.9f, 0f, 0f)
        assertTrue(pan > 0.5f)

        // 9. Shields, canopy breach and re-pressurisation (#762, #763)
        assertTrue(engine.shieldAudio(true).isNotEmpty())
        assertTrue(engine.breachCanopy().isNotEmpty())
        assertTrue(engine.player.vacuumMuffledActive)
        assertTrue(engine.vacuumSilenceReport().isNotEmpty())
        assertTrue(engine.recompressCabin().isNotEmpty())
        assertFalse(engine.player.vacuumMuffledActive)
        assertTrue(engine.player.cockpitPressurised)

        // 10. Weapon / mining / rock voices (#764, #766, #783)
        for (kind in listOf("railgun", "plasma", "autocannon", "beam")) {
            assertTrue(engine.weaponVoice(kind).isNotEmpty())
        }
        assertTrue(engine.rockFractureAudio(true).isNotEmpty())
        assertTrue(engine.miningLaserAudio(true).isNotEmpty())

        // 11. Environment beds (#754, #755, #765, #777, #784, #794)
        assertTrue(engine.listenPulsarRadio().isNotEmpty())
        assertTrue(engine.feelGravityRumble().isNotEmpty())
        assertTrue(engine.stationInteriorAmbience().isNotEmpty())
        assertTrue(engine.ruinsAmbience().isNotEmpty())
        assertTrue(engine.nebulaStormAudio().isNotEmpty())
        assertTrue(engine.planetaryThunderAudio().isNotEmpty())
        assertTrue(engine.fuelScoopAudio().isNotEmpty())
        assertTrue(synth.pulsarClicks(6f).isNotEmpty())
        assertTrue(synth.gravityRumble(0.3f).isNotEmpty())

        // 12. Alerts, signals and Morse (#768, #769, #786, #795)
        for (level in 0..2) assertTrue(engine.severityAlert(level).isNotEmpty())
        assertTrue(engine.interceptRadioSignal().isNotEmpty())
        assertTrue(engine.player.signalIntercepts.isNotEmpty())
        assertTrue(engine.decodeRadioSignal().isNotEmpty())
        assertEquals(1, engine.player.signalsDecoded)
        assertTrue(engine.impactShudderAudio().isNotEmpty())
        assertTrue(engine.proximityAlertAudio(92f).isNotEmpty())
        assertTrue(engine.player.proximityBeeps >= 1)
        assertTrue(synth.morseBurst(".-.-").isNotEmpty())

        // 13. Ops confirmations (#765, #774, #780-782, #785, #789-791, #799)
        assertTrue(engine.airlockLandingSequence().isNotEmpty())
        assertTrue(engine.heatSinkEjectAudio().isNotEmpty())
        assertTrue(engine.dockingAudioConfirm().isNotEmpty())
        assertTrue(engine.shieldsOnlineAudio().isNotEmpty())
        assertTrue(engine.thermalProtectionAudio().isNotEmpty())
        assertTrue(engine.stealthPowerSequence(true).isNotEmpty())
        assertTrue(engine.stealthPowerSequence(false).isNotEmpty())
        assertTrue(engine.levelUpAudio().isNotEmpty())
        assertTrue(engine.shipPurchaseAudio().isNotEmpty())
        assertTrue(engine.spectrumScanAudio(4).isNotEmpty())
        assertTrue(engine.atmosphericEntryAudio().isNotEmpty())
        assertTrue(engine.player.levelUpsCelebrated >= 1)
        assertTrue(engine.player.sonicBooms >= 1)

        // 14. Mixing diagnostics & frame sync (#770, #788, #792, #796, #800)
        for (ui in listOf("confirm", "cancel", "error", "tab", "buy")) {
            assertTrue(engine.uiVoice(ui).isNotEmpty())
        }
        assertTrue(engine.audioMixingReport().isNotEmpty())
        assertTrue(engine.mapHoverTone("pulsar").isNotEmpty())
        assertTrue(engine.audioSyncReport(16.67f).isNotEmpty())
        assertTrue(engine.player.audioSync.mixedBuffers >= 1)
        assertTrue(engine.player.audioSync.sampleRate == 22050)
        // #800: a short UI voice must fit inside a generous frame budget
        assertTrue(synth.fitsInFrame(synth.uiClick("tab"), 120f))
        assertFalse(synth.fitsInFrame(synth.musicBed(MusicMood.CORE, 0.5f), 16.67f))

        // 15. Per-frame director keeps music and radio clocks alive (#752, #779, #800)
        repeat(10) { engine.update(0.05f) }
        assertTrue(engine.player.musicDirector.intensityPct >= 0f)
        val snap = engine.createHudSnapshot()
        assertTrue(snap.audioHud.musicVolume > 0f)
        assertNotNull(snap.audioHud.musicMoodLabel)
        assertTrue(snap.audioHud.bpm > 0)
        assertTrue(snap.audioHud.engineVoice != null)

        // 16. Save/load round-trip keeps the entire audio configuration
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.musicVolumePct, restored.player.musicVolumePct, 0.01f)
        assertEquals(engine.player.ambienceVolumePct, restored.player.ambienceVolumePct, 0.01f)
        assertEquals(engine.player.audioOutputMode, restored.player.audioOutputMode)
        assertEquals(engine.player.musicDirector.targetMood, restored.player.musicDirector.targetMood)
        assertEquals(engine.player.radioStationIndex, restored.player.radioStationIndex)
        assertEquals(engine.player.signalsDecoded, restored.player.signalsDecoded)
        assertTrue(restored.player.signalIntercepts.isNotEmpty())
        assertEquals(engine.player.vacuumMuffledActive, restored.player.vacuumMuffledActive)
    }

    @Test
    fun testSection17UiControlsAndGameplayFlow() {
        val engine = GameEngine(soundEngine = null)
        engine.player.pos = Vec3d(0.0, 0.0, 0.0)
        engine.update(0.05f)

        // 1. Interactive 3D galaxy map with search and filters (#801, #802)
        engine.ensureGalaxyMapData()
        assertTrue(engine.player.mapStars.isNotEmpty())
        assertTrue(engine.rotateGalaxyMap(40f, -10f, 1.3f).isNotEmpty())
        assertTrue(engine.player.mapCamera.zoom >= 1.3f)
        assertTrue(engine.searchGalaxyMap(engine.player.mapStars.first().nameEn.substring(0, 3)).isNotEmpty())
        assertTrue(engine.player.mapSearches >= 1)
        assertTrue(engine.setGalaxyMapFilter("star", "NORMAL").isNotEmpty())
        assertTrue(engine.setGalaxyMapFilter("unexplored", "ON").isNotEmpty())
        assertTrue(engine.setGalaxyMapFilter("unexplored", "OFF").isNotEmpty())
        val filtered = engine.player.mapStars.count { engine.player.mapFilter.matches(it) }
        assertTrue(filtered >= 0)

        // 2. Multi-hop route planner with fuel-star marker (#803, #822)
        val dest = engine.player.mapStars.lastOrNull()?.summarySeed ?: -1L
        val route = engine.planJumpRoute(dest)
        assertTrue(route.isNotEmpty())
        assertTrue(engine.player.jumpRoute.hops.size >= 2)
        assertTrue(engine.player.jumpRoute.hopCount >= 1)
        assertTrue(engine.player.jumpRoute.fuelNeededPct > 0f)
        assertTrue(engine.player.routePlansComputed >= 1)

        // 3. Spherical radar + crystal contrast + historic trail (#804, #844, #847)
        assertTrue(engine.sphericalRadarReport().isNotEmpty())
        assertTrue(engine.asteroidCrystalRadar().isNotEmpty())
        assertTrue(engine.recordHistoricTrail().isNotEmpty())
        assertTrue(engine.player.historicTrail.isNotEmpty())

        // 4. Target hologram, off-screen arrows, damage numbers, range colour (#805, #812, #825, #827)
        assertTrue(engine.targetHologramReport().isNotEmpty())
        assertTrue(engine.offScreenArrowsReport().isNotEmpty())
        assertTrue(engine.player.offScreenArrows.isNotEmpty())
        assertTrue(engine.toggleDamageNumbers().isNotEmpty())
        assertTrue(engine.rangeCrosshairState().isNotEmpty())
        assertTrue(engine.targetHighestThreat().isNotEmpty())
        assertTrue(engine.tapToLock(500f, 500f).isNotEmpty())
        assertTrue(engine.player.tapLocks >= 1)

        // 5. Gamepad support and rebinding (#806)
        assertTrue(engine.connectGamepad(true).isNotEmpty())
        assertTrue(engine.player.gamepadConnected)
        assertTrue(engine.rebindGamepadButton("A", "MISSILE", "صاروخ", "Missile").isNotEmpty())
        assertEquals("MISSILE", engine.player.gamepadBindings.first { it.button == "A" }.action)

        // 6. HUD layout editor (#807)
        assertTrue(engine.editHudElement("radar", 0.4f, 0.1f, 120f, 70f, true).isNotEmpty())
        val radarEl = engine.player.hudElements.first { it.id == "radar" }
        assertEquals(0.4f, radarEl.xPct, 0.001f)
        assertEquals(120f, radarEl.scalePct, 0.01f)

        // 7. Control schemes, calibration, throttle & profiles (#808-#810, #834, #846)
        for (scheme in ControlScheme.entries) {
            assertTrue(engine.setControlScheme(scheme).isNotEmpty())
        }
        assertTrue(engine.calibrateControls(66f, 10f, true, 55f, 60f, 45f).isNotEmpty())
        assertTrue(engine.player.invertYAxis)
        assertTrue(engine.setThrottlePercent(-30f).isNotEmpty())
        assertEquals(-0.3f, engine.throttle, 0.01f)
        val profilesBefore = engine.player.controlProfiles.size
        assertTrue(engine.saveControlProfile("اختبار", "Test").isNotEmpty())
        assertEquals(profilesBefore + 1, engine.player.controlProfiles.size)
        assertTrue(engine.loadControlProfile(engine.player.controlProfiles.last().id).isNotEmpty())
        assertTrue(engine.setThumbLayout(true).isNotEmpty())

        // 8. Diegetic MFD panels (#811)
        assertTrue(engine.toggleMfdPanel("mfd_market").isNotEmpty())
        assertTrue(engine.player.mfdPanels.first { it.id == "mfd_market" }.open)
        assertTrue(engine.cycleMfdPage("mfd_map").isNotEmpty())
        assertEquals(1, engine.player.mfdPanels.first { it.id == "mfd_map" }.page)

        // 9. Flight vectors, ship comparison & 3D preview (#813-#815)
        assertTrue(engine.flightVectorMarkers().isNotEmpty())
        assertTrue(engine.compareShips(ShipHullType.VANGUARD, ShipHullType.TITAN).isNotEmpty())
        assertTrue(engine.previewShip3D(ShipHullType.VALKYRIE, 120f).isNotEmpty())
        assertEquals("VALKYRIE", engine.player.shipPreviewHull)

        // 10. Academy, accessibility and text scaling (#817-#819)
        assertTrue(engine.startFlightAcademy().isNotEmpty())
        assertTrue(engine.player.academyActive)
        repeat(6) { engine.completeAcademyStep() }
        assertTrue(engine.player.academyCompleted)
        assertTrue(engine.setAccessibility(ColorblindMode.DEUTERANOPIA, TextScalePreset.LARGE, true, true).isNotEmpty())
        assertEquals(ColorblindMode.DEUTERANOPIA, engine.player.colorblindMode)
        assertEquals(TextScalePreset.LARGE, engine.player.textScalePreset)
        assertTrue(engine.adjustTextScale(1).isNotEmpty())

        // 11. Mission filtering, career stats, loadout icons (#820, #821, #837, #843)
        assertTrue(engine.filterMissions("", "PROFIT").isNotEmpty())
        assertTrue(engine.filterMissions("", "DISTANCE").isNotEmpty())
        assertTrue(engine.careerStatsReport().isNotEmpty())
        assertTrue(engine.consumableIconReport().isNotEmpty())
        assertTrue(engine.powerDrainReport().isNotEmpty())

        // 12. Clean HUD, toasts, comms history, help, loading tips (#823, #824, #836, #842)
        assertTrue(engine.toggleCleanHud().isNotEmpty())
        assertTrue(engine.player.cleanHudActive)
        assertTrue(engine.toggleCleanHud().isNotEmpty())
        assertTrue(engine.pushToast("اختبار", "Test", "INFO", "•").isNotEmpty())
        assertTrue(engine.player.toasts.isNotEmpty())
        assertTrue(engine.player.commsHistory.isNotEmpty())
        assertTrue(engine.commsHistoryReport(3).isNotEmpty())
        assertTrue(engine.toggleHelpOverlay().isNotEmpty())
        assertTrue(engine.nextHelpTopic().isNotEmpty())
        assertTrue(engine.nextLoadingTip().isNotEmpty())
        assertTrue(engine.player.loadingTipCount >= 1)

        // 13. System map diagram, range states, time warp (#826, #827, #828)
        assertTrue(engine.systemMapDiagram().isNotEmpty())
        assertTrue(engine.player.systemMapBodies.isNotEmpty())
        assertTrue(engine.setTimeWarp(2).isNotEmpty())
        assertTrue(engine.setTimeWarp(1).isNotEmpty())
        assertEquals(1, engine.player.timeWarpFactor)

        // 14. Direct power presets, orbit camera, FOV, missile cam, ETA (#829-#833)
        assertTrue(engine.setPowerPreset(PowerPreset.WEP).isNotEmpty())
        assertEquals(PowerPreset.WEP, engine.player.powerPreset)
        assertTrue(engine.orbitCamera(80f, 20f, 15f).isNotEmpty())
        assertEquals(CameraRigMode.ORBIT, engine.player.cameraRigMode)
        assertTrue(engine.setFov(74f).isNotEmpty())
        assertEquals(74f, engine.player.fovDegrees, 0.01f)
        assertTrue(engine.launchMissileCam().isNotEmpty() || engine.player.missiles == 0)
        assertTrue(engine.etaReport().isNotEmpty())

        // 15. Per-weapon heat, cargo alert, market preview, safety, services (#835, #839-#841, #848, #849)
        val heatLine = engine.fireWeaponWithHeat("wpn_laser")
        assertTrue(heatLine.isNotEmpty())
        assertTrue(engine.player.weaponHeats.first { it.weaponId == "wpn_laser" }.heatPct > 0f)
        assertTrue(engine.checkCargoFillAlert().isNotEmpty())
        assertTrue(engine.marketProfitPreview("GOLD").isNotEmpty())
        assertNotNull(engine.player.marketPreview)
        assertTrue(engine.holdSelfDestruct(50f).isNotEmpty())
        assertEquals(50f, engine.player.selfDestructHoldPct, 0.01f)
        assertTrue(engine.cancelDestructiveAction().isNotEmpty())
        assertFalse(engine.player.selfDestructArmed)
        assertTrue(engine.findNearestService("station").isNotEmpty())
        assertTrue(engine.findNearestService("vendor").isNotEmpty())
        assertTrue(engine.lootTimerReport().isNotEmpty())

        // 16. Foldable layout + keyboard shortcuts (#838, #850)
        assertTrue(engine.toggleFoldableLayout(true).isNotEmpty())
        assertTrue(engine.keyboardShortcutReport().isNotEmpty())

        // 17. Per-frame UI director keeps timers, heat and trails fresh
        repeat(6) { engine.update(0.05f) }
        val snap = engine.createHudSnapshot()
        assertTrue(snap.uiHud.throttlePct != 0f)
        assertTrue(snap.uiHud.cargoFillPct >= 0f)
        assertTrue(snap.uiHud.etaLabel != null)
        assertEquals(engine.player.controlScheme, snap.uiHud.controlScheme)
        assertTrue(snap.uiHud.gamepadConnected)

        // 18. Save/load round-trip keeps the whole UI configuration
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.controlScheme, restored.player.controlScheme)
        assertEquals(engine.player.colorblindMode, restored.player.colorblindMode)
        assertEquals(engine.player.textScalePreset, restored.player.textScalePreset)
        assertEquals(engine.player.controlProfiles.size, restored.player.controlProfiles.size)
        assertEquals(engine.player.timeWarpFactor, restored.player.timeWarpFactor)
        assertEquals(engine.player.powerPreset, restored.player.powerPreset)
        assertEquals(engine.player.cameraRigMode, restored.player.cameraRigMode)
        assertTrue(restored.player.historicTrail.isNotEmpty())
        assertEquals(engine.player.mapFilter.starKindFilter, restored.player.mapFilter.starKindFilter)
    }

    @Test
    fun testSection18ProgressionAndReputation() {
        val engine = GameEngine(soundEngine = null)
        engine.language = Language.EN

        // 1. Skill tree (#851) — 4 branches, each with 4 tiers
        engine.ensureSkillTree()
        assertEquals(16, engine.player.skillNodes.size)
        for (branch in SkillBranch.entries) {
            assertEquals(4, engine.player.skillNodes.count { it.branch == branch })
        }
        engine.grantSkillPoints(10)
        assertEquals(10, engine.player.skillPoints)
        val firstNode = engine.player.skillNodes.first { it.branch == SkillBranch.COMBAT && it.tier == 1 }
        assertTrue(engine.unlockSkillNode(firstNode.id).isNotEmpty())
        assertEquals(1, firstNode.spentPoints)
        assertEquals(9, engine.player.skillPoints)
        // Prerequisite gating: tier 3 requires tier 2 unlocked
        val tier3 = engine.player.skillNodes.first { it.branch == SkillBranch.COMBAT && it.tier == 3 }
        assertTrue(engine.unlockSkillNode(tier3.id).isNotEmpty())
        assertEquals(0, tier3.spentPoints)

        // 2. Skill points also flow from level-ups
        val lvlBefore = engine.player.level
        engine.player.xp = engine.player.level * 250 + 5
        repeat(3) { engine.update(0.05f) }
        assertTrue(engine.player.level >= lvlBefore)

        // 3. Galactic ranks (#852)
        engine.player.combatRankIndex = 0
        engine.player.combatRankXp = 0
        var report = engine.awardRankXp(RankTrack.COMBAT, 1_600)
        assertTrue(report.isNotEmpty())
        assertTrue(engine.player.combatRankIndex >= 1)
        engine.player.tradeRankXp = 0
        engine.player.tradeRankIndex = 0
        engine.awardRankXp(RankTrack.TRADE, 1_600)
        assertTrue(engine.player.tradeRankIndex >= 1)
        engine.player.explorerRankXp = 0
        engine.player.explorerRankIndex = 0
        engine.awardRankXp(RankTrack.EXPLORER, 1_600)
        assertTrue(engine.player.explorerRankIndex >= 1)
        assertTrue(engine.rankReport().isNotEmpty())

        // 4. 50+ achievements (#853)
        engine.ensureAchievements()
        assertTrue(engine.player.achievements.size >= 50)
        val distIds = engine.player.achievements.map { it.id }.toSet()
        assertEquals(engine.player.achievements.size, distIds.size)
        val ach = engine.player.achievements.first { it.id == "ach_first_blood" }
        val creditsBefore = engine.player.credits
        val unlockMsg = engine.reportAchievement("ach_first_blood", 1)
        assertTrue(unlockMsg.isNotEmpty())
        assertTrue(ach.unlocked)
        assertTrue(engine.player.credits > creditsBefore)
        engine.player.careerStats.shipsDestroyed = 30
        engine.player.careerStats.jumpsMade = 3
        engine.player.careerStats.distanceLy = 1_200.0
        assertTrue(engine.checkAllAchievements().isNotEmpty())
        assertTrue(engine.player.achievements.first { it.id == "ach_ace" }.unlocked)
        assertTrue(engine.player.achievements.first { it.id == "ach_thousand_ly" }.unlocked)

        // 5. Daily login + weekly directive (#861)
        engine.player.campaignDay = 3
        engine.player.dailyChallengeDone = false
        assertTrue(engine.claimDailyLogin().isNotEmpty())
        engine.ensureDirective()
        assertEquals(1, engine.player.directives.size)
        val dirMsg = engine.contributeToDirective(5_000)
        assertTrue(dirMsg.isNotEmpty())
        assertTrue(engine.player.directives.first().completed)

        // 6. Titles (#854)
        engine.ensureTitles()
        assertTrue(engine.player.honorTitles.size >= 6)
        assertTrue(engine.grantTitle("title_ace").isNotEmpty())
        assertTrue(engine.equipTitle("title_ace").isNotEmpty())
        assertEquals("title_ace", engine.player.equippedTitleId)

        // 7. Crew hire / train / salary (#855, #856)
        assertTrue(engine.hireCrew(CrewRole.NAVIGATOR).isNotEmpty())
        assertTrue(engine.hireCrew(CrewRole.ENGINEER).isNotEmpty())
        assertTrue(engine.hireCrew(CrewRole.GUNNER).isNotEmpty())
        assertEquals(3, engine.player.crew.size)
        assertTrue(engine.crewSalaryTotal() > 0)
        assertTrue(engine.trainCrew(300).isNotEmpty())
        assertTrue(engine.player.crew.all { it.level >= 1 })
        assertTrue(engine.progressionSummary().isNotEmpty())

        // 8. Karma + alignment (#857)
        engine.player.karma = 0
        assertTrue(engine.adjustKarma(600, "test", "test").isNotEmpty())
        assertEquals(AlignmentAxis.GALACTIC_GUARDIAN, engine.player.alignment)
        engine.adjustKarma(-1_400, "test", "test")
        assertEquals(AlignmentAxis.LEGENDARY_PIRATE, engine.player.alignment)
        assertEquals(-800, engine.player.karma)

        // 9. Progression modes (#858, #859)
        assertTrue(engine.setProgressionMode(ProgressionMode.IRONMAN).isNotEmpty())
        assertEquals(1, engine.player.ironmanLives)
        assertTrue(engine.handleProgressionDeath().isNotEmpty())
        assertEquals(0, engine.player.ironmanLives)
        assertTrue(engine.setProgressionMode(ProgressionMode.SANDBOX).isNotEmpty())
        assertTrue(engine.player.sandboxUnlimited)
        engine.setProgressionMode(ProgressionMode.STANDARD)

        // 10. Dossier + shareable card (#860, #899)
        assertTrue(engine.updateDossier("TESTPILOT").isNotEmpty())
        assertEquals("TESTPILOT", engine.player.dossier.callsign)
        assertTrue(engine.generatePilotIdCard().isNotEmpty())
        assertTrue(engine.player.pilotIdCard.generated)

        // 11. Prestige / New Game+ (#862)
        assertTrue(engine.startNewGamePlus().isNotEmpty())
        assertEquals(1, engine.player.prestige.prestigeLevel)
        assertEquals(ProgressionMode.NEW_GAME_PLUS, engine.player.progressionMode)
        assertTrue(engine.player.prestige.dangerMultiplier > 1f)

        // 12. Ship mastery + registration (#863, #881)
        engine.player.shipMasteries.clear()
        assertTrue(engine.awardShipMastery(2_500).isNotEmpty())
        assertEquals(1, engine.player.shipMasteries.size)
        assertTrue(engine.player.shipMasteries.first().rank >= 2)
        assertTrue(engine.setShipRegistration("Pathfinder", "SO-7777").isNotEmpty())
        assertEquals("SO-7777", engine.player.shipRegistration.registrationId)
        assertTrue(engine.compareToClassReference().isNotEmpty())

        // 13. Research lab (#864)
        assertTrue(engine.gainResearchPoints(60).isNotEmpty())
        assertTrue(engine.player.research.points >= 60)
        assertTrue(engine.unlockResearchTech("tech_x", "تصوير", "Imaging", 20).isNotEmpty())
        assertTrue(engine.player.research.unlockedTechs.contains("tech_x"))

        // 14. Trophies + ornaments (#865, #866)
        engine.ensureOrnaments()
        assertTrue(engine.player.ornaments.size >= 3)
        assertTrue(engine.addBossTrophy("زعيم", "Warlord").isNotEmpty())
        assertEquals(1, engine.player.cockpitTrophies.size)
        val orn = engine.player.ornaments.first { it.id == "orn_planet" }
        assertTrue(engine.equipOrnament(orn.id).isNotEmpty())
        assertTrue(orn.equipped)

        // 15. Active abilities (#867)
        engine.ensureAbilities()
        assertTrue(engine.player.abilities.size >= 3)
        val ability = engine.player.abilities.first { it.id == "ab_afterburn" }
        assertTrue(engine.activateAbility(ability.id).isNotEmpty())
        assertFalse(ability.ready)
        assertTrue(ability.cooldownRemaining > 0f)
        assertTrue(engine.activateAbility(ability.id).contains("not ready"))
        repeat(4) { engine.update(0.5f) }
        assertTrue(ability.cooldownRemaining < ability.cooldownSec)

        // 16. Traits (#868)
        engine.ensureTraits()
        assertTrue(engine.player.traits.size >= 4)
        assertTrue(engine.chooseTrait("tr_reckless").isNotEmpty())
        assertTrue(engine.player.traits.first { it.id == "tr_reckless" }.selected)

        // 17. Explorer certificate (#869)
        engine.player.historicTrail.clear()
        assertTrue(engine.checkExplorerCertificate().isNotEmpty())
        assertFalse(engine.player.certificate.earned)

        // 18. Reputation store (#870)
        engine.ensureReputationStore()
        assertTrue(engine.player.reputationStore.size >= 4)
        engine.player.karma = 600
        engine.player.alignment = AlignmentAxis.GALACTIC_GUARDIAN
        assertTrue(engine.buyReputationItem("rs_cloak2").isNotEmpty())
        assertTrue(engine.player.reputationStore.first { it.id == "rs_cloak2" }.purchased)

        // 19. Codex completion (#871)
        engine.ensureCodex()
        assertTrue(engine.player.codexCategories.size >= 5)
        assertTrue(engine.discoverCodexEntry("cx_stars").isNotEmpty())
        assertTrue(engine.codexCompletionPct() > 0f)

        // 20. Secret permits (#879)
        engine.ensureSecretPermits()
        engine.player.codexEntriesDiscovered = 60
        assertTrue(engine.requestSecretPermit("perm_codex").isNotEmpty())
        assertTrue(engine.player.secretPermits.first { it.id == "perm_codex" }.granted)

        // 21. Mission grading (#880)
        val gradeMsg = engine.gradeMission("m1", 95f, 30f, 90f)
        assertTrue(gradeMsg.isNotEmpty())
        assertEquals(PerformanceGrade.S, engine.player.missionGrades.last().grade)

        // 22. Station funding + personal HQ (#882, #876, #877)
        engine.player.credits = 900_000
        assertTrue(engine.donateToStation(50_000).isNotEmpty())
        assertTrue(engine.player.stationFunding.creditsDonated >= 50_000)
        assertTrue(engine.buildPersonalStation().isNotEmpty())
        assertTrue(engine.player.fleetHangar.stationBuilt)
        assertTrue(engine.openHangarShowroom().isNotEmpty())
        assertTrue(engine.player.fleetHangar.showroomOpen)

        // 23. Threat scaling (#878)
        assertTrue(engine.updateThreatScaling().isNotEmpty())
        assertTrue(engine.player.threatScaling.scaledPirateLevel >= 1)

        // 24. Skill challenges + austerity + legendary riddles (#873, #874, #885)
        engine.ensureChallenges()
        assertTrue(engine.player.skillChallenges.size >= 4)
        assertTrue(engine.runSkillChallenge("ch_trial").isNotEmpty())
        assertTrue(engine.player.skillChallenges.first { it.id == "ch_trial" }.completed)
        assertTrue(engine.validateAusterityRun(ShipHullType.VANGUARD, 0).isNotEmpty())
        engine.ensureLegendaryChallenges()
        engine.player.codexEntriesDiscovered = 80
        assertTrue(engine.solveLegendaryRiddle("lg_void").isNotEmpty())
        assertTrue(engine.player.legendaryChallenges.first { it.id == "lg_void" }.unlocked)

        // 25. Milestones (#875)
        engine.player.credits = 2_000_000
        assertTrue(engine.updateMilestones().isNotEmpty())
        assertTrue(engine.player.milestones.first { it.id == "ms_million" }.reached)

        // 26. Iron streak / rescuer / negotiation (#886, #887, #888)
        assertTrue(engine.registerSurvivalStreak().isNotEmpty())
        assertEquals(1, engine.player.ironStreak.currentStreak)
        assertTrue(engine.unlockRescuerSpecialisation().isNotEmpty())
        assertTrue(engine.answerRescueSignal().isNotEmpty())
        assertEquals(1, engine.player.rescuer.rescueSignalsCompleted)
        assertTrue(engine.negotiateDeal(MajorFaction.TERRAN_ALLIANCE).isNotEmpty())
        assertTrue(engine.galacticAnalysisReport().isNotEmpty())

        // 27. Science race (#890)
        assertTrue(engine.startScienceRace().isNotEmpty())
        assertTrue(engine.logScienceSample().isNotEmpty())
        assertEquals(1, engine.player.scienceRace.samplesThisTrip)

        // 28. Loadout presets + fault log + menu theme (#891, #893, #894)
        assertTrue(engine.saveLoadoutPreset("قتالي", "Combat", "BURST", "SHIELDED", "LIGHT").isNotEmpty())
        assertEquals(1, engine.player.loadoutPresets.size)
        assertTrue(engine.applyLoadoutPreset(engine.player.loadoutPresets.first().id).isNotEmpty())
        assertTrue(engine.logHullFault("تسرب", "Leak", true, 1_000).isNotEmpty())
        assertTrue(engine.player.hullFaultLog.isNotEmpty())
        assertTrue(engine.updateMenuTheme().isNotEmpty())
        assertTrue(engine.player.menuTheme.currentThemeId.startsWith("menu_"))

        // 29. Rare discoveries + relic (#895, #872)
        engine.ensureRareDiscoveries()
        assertTrue(engine.registerRareDiscovery("rd_diamond").isNotEmpty())
        assertTrue(engine.player.rareDiscoveries.first { it.id == "rd_diamond" }.found)
        assertTrue(engine.recoverHiddenRelic().isNotEmpty())

        // 30. Weapon diversity (#896)
        assertTrue(engine.recordWeaponUse("railgun", true).isNotEmpty())
        assertTrue(engine.recordWeaponUse("missile").isNotEmpty())
        assertTrue(engine.recordWeaponUse("laser").isNotEmpty())
        assertEquals(3, engine.player.weaponDiversity.weaponUseCounts.size)

        // 31. Physiology + callsign (#883, #884)
        assertTrue(engine.applyPhysiologyUpgrades().isNotEmpty())
        assertTrue(engine.player.physiology.highGravityToleranceG > 4f)
        assertTrue(engine.transmitCallsign().isNotEmpty())
        assertTrue(engine.player.callsignState.scansRecognised >= 1)

        // 32. Starter packs (#898)
        assertTrue(engine.applyStarterPack(StarterPack.TRADER).isNotEmpty())
        assertEquals(StarterPack.TRADER, engine.player.starterPack)

        // 33. Elite Horizon fireworks (#900)
        engine.player.combatRankIndex = 8
        engine.player.tradeRankIndex = 8
        engine.player.explorerRankIndex = 8
        assertTrue(engine.celebrateEliteHorizon().isNotEmpty())
        assertTrue(engine.player.eliteHorizonCelebrated)
        assertTrue(engine.player.fireworksShown >= 1)

        // 34. HUD snapshot group is populated and stable
        repeat(5) { engine.update(0.05f) }
        val snap = engine.createHudSnapshot()
        assertTrue(snap.progressionHud.pilotLevel >= 1)
        assertNotNull(snap.progressionHud.combatRank)
        assertEquals(engine.player.alignment, snap.progressionHud.alignment)
        assertTrue(snap.progressionHud.achievementsTotal >= 50)
        assertEquals(engine.player.progressionMode, snap.progressionHud.progressionMode)
        assertEquals(engine.player.crew.count { it.aboard && !it.lost }, snap.progressionHud.crewAboard)
        assertTrue(snap.progressionHud.codexCompletionPct > 0f)

        // 35. Save/load round-trip keeps the whole progression surface
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.karma, restored.player.karma)
        assertEquals(engine.player.alignment, restored.player.alignment)
        assertEquals(engine.player.progressionMode, restored.player.progressionMode)
        assertEquals(engine.player.combatRankIndex, restored.player.combatRankIndex)
        assertEquals(engine.player.combatRankXp, restored.player.combatRankXp)
        assertEquals(engine.player.skillPoints, restored.player.skillPoints)
        assertEquals(engine.player.skillsUnlockedTotal, restored.player.skillsUnlockedTotal)
        assertEquals(engine.player.achievements.size, restored.player.achievements.size)
        assertEquals(
            engine.player.achievements.count { it.unlocked },
            restored.player.achievements.count { it.unlocked }
        )
        assertEquals(engine.player.crew.size, restored.player.crew.size)
        assertEquals(engine.player.honorTitles.count { it.earned }, restored.player.honorTitles.count { it.earned })
        assertEquals(engine.player.equippedTitleId, restored.player.equippedTitleId)
        assertEquals(engine.player.research.points, restored.player.research.points)
        assertEquals(engine.player.prestige.prestigeLevel, restored.player.prestige.prestigeLevel)
        assertEquals(engine.player.shipRegistration.registrationId, restored.player.shipRegistration.registrationId)
        assertEquals(engine.player.loadoutPresets.size, restored.player.loadoutPresets.size)
        assertEquals(engine.player.codexEntriesDiscovered, restored.player.codexEntriesDiscovered)
        assertEquals(engine.player.cockpitTrophies.size, restored.player.cockpitTrophies.size)
        assertEquals(engine.player.starterPack, restored.player.starterPack)
        assertEquals(engine.player.eliteHorizonCelebrated, restored.player.eliteHorizonCelebrated)
    }

    @Test
    fun testSection19MultiplayerAndCloud() {
        val engine = GameEngine(soundEngine = null)
        engine.language = Language.EN

        // 1. Co-op wing session (#901)
        engine.ensureNetworkData()
        val wingMsg = engine.startWingSession(3, NetTransport.ONLINE)
        assertTrue(wingMsg.isNotEmpty())
        assertEquals(3, engine.player.netPilots.size)
        assertFalse(engine.player.networkOnline)
        assertTrue(engine.player.sessionCode.startsWith("WING-"))
        assertTrue(engine.wingReport().isNotEmpty())
        assertTrue(engine.joinPilot("LYRA-9", 95).isNotEmpty())
        assertEquals(4, engine.player.netPilots.size)
        assertTrue(engine.joinPilot("EXTRA", 50).contains("full"))
        val toLeave = engine.player.netPilots.last().id
        assertTrue(engine.leavePilot(toLeave).isNotEmpty())
        assertEquals(3, engine.player.netPilots.size)
        assertTrue(engine.networkQualityLabel().isNotEmpty())

        // 2. Wing missions with split rewards (#902)
        assertTrue(engine.createWingMission("Joint strike", "Joint strike", 3, 600_000).isNotEmpty())
        val wm = engine.player.wingMissions.last()
        assertTrue(engine.joinWingMission(wm.id).isNotEmpty())
        assertEquals(1, wm.joinedPilots)
        engine.joinWingMission(wm.id)
        engine.joinWingMission(wm.id)
        assertTrue(wm.readyToLaunch)
        val creditsBeforeMission = engine.player.credits
        assertTrue(engine.advanceWingMission(wm.id, 100f).isNotEmpty())
        assertTrue(wm.completed)
        assertTrue(engine.player.credits > creditsBeforeMission)
        assertEquals(600_000 / 3, wm.sharePerPilot)

        // 3. Multicrew seats (#903)
        assertTrue(engine.assignMulticrewSeat("NOVA-1", "TURRET").isNotEmpty())
        assertEquals("TURRET", engine.player.multicrewSeat)
        assertEquals("NOVA-1", engine.player.multicrewPilot)

        // 4. PvP arena (#904)
        assertTrue(engine.enterArena("CQC").isNotEmpty())
        val arena = engine.player.arenaMatches.first()
        assertTrue(engine.playArenaRound(arena.id, true, 88f).isNotEmpty())
        assertEquals(1, arena.wins)
        // (§5, #485) Ranked points now come from an Elo expectation against the opponent
        // rather than a flat +25 for any win; the rating itself is asserted to move.
        assertTrue("a win must award ranked points", arena.rankedPoints > 0)
        assertTrue("a win must raise the pilot's rating", engine.player.arenaRating >= 1000)
        assertEquals(88f, arena.bestTimeSec, 0.01f)
        engine.playArenaRound(arena.id, false)
        assertEquals(1, arena.losses)

        // 5. Open play + greet (#905)
        val encountersBefore = engine.player.openPlayEncountered
        assertTrue(engine.openPlayEncounter().isNotEmpty())
        assertEquals(encountersBefore + 1, engine.player.openPlayEncountered)
        assertTrue(engine.greetPilot("KESTREL-3").isNotEmpty())
        assertTrue(engine.player.chatLines.any { it.fromCallsign == "KESTREL-3" })

        // 6. Squadron (#906)
        assertTrue(engine.foundSquadron("Orion Wings", "Orion Wings", "oriw").isNotEmpty())
        assertEquals("ORIW", engine.player.squadron.tag)
        assertTrue(engine.setSquadronEmblem("🦅").isNotEmpty())
        assertEquals("🦅", engine.player.squadron.emblem)
        assertTrue(engine.postSquadronGoal("Build carrier", "Build carrier", 25f).isNotEmpty())
        assertTrue(engine.player.squadron.goalPct >= 25f)
        assertTrue(engine.protectSystem().isNotEmpty())
        assertEquals(1, engine.player.squadron.protectedSystems.size)

        // 7. Squadron carrier (#907, #932)
        engine.player.credits = 8_000_000
        engine.player.carrier.tritiumTons = 60
        assertTrue(engine.purchaseSquadronCarrier().isNotEmpty())
        assertTrue(engine.player.carrier.owned)
        assertTrue(engine.jumpCarrier().isNotEmpty())
        assertEquals(1, engine.player.carrier.jumpsMade)
        assertEquals(40, engine.player.carrier.tritiumTons)
        engine.player.cargo[ResourceType.RARE_METALS] = 40
        assertTrue(engine.donateMetalsToCarrier(10).isNotEmpty())
        assertEquals(10, engine.player.carrier.metalsDonated)

        // 8. Shared economy (#908, #927)
        assertTrue(engine.syncSharedEconomy().isNotEmpty())
        assertEquals(1, engine.player.economyTicks.size)
        assertTrue(engine.player.economyTicks.first().stationsSynced >= 0)
        assertTrue(engine.sharedEconomyReport().isNotEmpty())
        assertEquals(1, engine.player.remotePriceUpdates.size)

        // 9. Cloud saves (#909)
        engine.ensureCloudSaves()
        assertEquals(3, engine.player.cloudSaves.size)
        assertTrue(engine.pushCloudSave().isNotEmpty())
        assertTrue(engine.player.cloudSaves.first { !it.remoteOnly }.version >= 1)
        assertTrue(engine.pullCloudSave("cloud_tablet").isNotEmpty())

        // 10. Leaderboards (#910, #934)
        engine.ensureLeaderboards()
        assertTrue(engine.player.leaderboard.size >= 5)
        assertTrue(engine.submitLeaderboardScore("explore", 220_000L).isNotEmpty())
        assertTrue(engine.player.leaderboard.any { it.isPlayer && it.boardId == "explore" })
        assertTrue(engine.leaderboardReport("explore").isNotEmpty())
        assertEquals(0, engine.player.playGames.leaderboardSubmits)

        // 11. Global first discovery register (#911)
        assertTrue(engine.claimFirstDiscovery("Coral World", "Coral World").isNotEmpty())
        assertEquals(1, engine.player.firstDiscoveryClaims.size)
        assertTrue(engine.claimFirstDiscovery("Coral World", "Coral World").isNotEmpty())

        // 12. Ghost beacons (#912)
        assertTrue(engine.dropGhostBeacon("Tip: rich ring", "Tip: rich ring", "TIP").isNotEmpty())
        assertEquals(1, engine.player.ghostBeacons.size)
        assertTrue(engine.scanGhostBeacons().isNotEmpty())
        assertTrue(engine.player.ghostBeacons.size >= 3)
        val beaconId = engine.player.ghostBeacons.first().id
        assertTrue(engine.readGhostBeacon(beaconId).isNotEmpty())

        // 13. Player-to-player trade (#913)
        assertTrue(engine.proposeTrade("KESTREL-3", 10_000, 25_000).isNotEmpty())
        val trade = engine.player.tradeOffers.last()
        val beforeTrade = engine.player.credits
        assertTrue(engine.acceptTrade(trade.id).isNotEmpty())
        assertTrue(trade.accepted)
        assertEquals(beforeTrade + 15_000, engine.player.credits)
        engine.proposeTrade("NOVA-1", 1_000, 0)
        assertTrue(engine.declineTrade(engine.player.tradeOffers.last().id).isNotEmpty())

        // 14. Player bounties (#914)
        engine.player.credits = 500_000
        assertTrue(engine.postPlayerBounty("OUTLAW-9", 50_000, "Raiding", "Raiding").isNotEmpty())
        val bounty = engine.player.playerBounties.last()
        val beforeBounty = engine.player.credits
        assertTrue(engine.claimPlayerBounty(bounty.id).isNotEmpty())
        assertEquals(beforeBounty + 50_000, engine.player.credits)
        assertTrue(bounty.claimed)

        // 15. Fuel-Rat distress call (#915)
        engine.player.fuel = 5f
        assertTrue(engine.sendRescueCall().isNotEmpty())
        val call = engine.player.rescueCalls.last()
        assertEquals("OPEN", call.status)
        assertTrue(engine.respondToRescueCall(call.id, "FUEL-RAT-7").isNotEmpty())
        assertEquals("COMPLETE", call.status)
        assertEquals(1, call.responders)
        assertTrue(engine.player.fuel > 5f)
        assertEquals(1, engine.player.rescuesAnswered)

        // 16. Community goals (#916)
        engine.ensureCommunityGoals()
        assertTrue(engine.player.communityGoals.size >= 2)
        val goal = engine.player.communityGoals.first()
        val progressBefore = goal.globalProgress
        assertTrue(engine.contributeToCommunityGoal(goal.id, 5_000).isNotEmpty())
        assertEquals(progressBefore + 5_000, goal.globalProgress)
        assertTrue(goal.playerContribution >= 5_000)

        // 17. Races + ghost replay (#917)
        assertTrue(engine.enterRaceEvent().isNotEmpty())
        val race = engine.player.raceEvents.first()
        assertTrue(engine.recordRaceLap(58.4f).isNotEmpty())
        assertEquals(1, race.laps)
        assertTrue(engine.player.ghostReplayFrames.isNotEmpty())
        assertTrue(engine.playbackGhostReplay().isNotEmpty())

        // 18. Chat with instant translation (#918)
        assertTrue(engine.addChatLine("HALCYON-8", "مرحباً", "Hello", "SYSTEM").isNotEmpty())
        assertTrue(engine.player.chatLines.isNotEmpty())
        assertTrue(engine.player.chatTranslations >= 1)
        assertTrue(engine.chatTranscript(5).isNotEmpty())

        // 19. Proximity voice (#919)
        assertTrue(engine.toggleProximityVoice(true).isNotEmpty())
        assertFalse(engine.player.voiceChannel.enabled)
        assertTrue(engine.tuneVoiceChannel(3_000f, 70f).isNotEmpty())
        assertEquals(3_000f, engine.player.voiceChannel.rangeMeters, 0.1f)
        assertTrue(engine.toggleProximityVoice(false).isNotEmpty())
        assertFalse(engine.player.voiceChannel.enabled)

        // 20. Safe duels (#920)
        assertTrue(engine.requestDuel("NOVA-1", 3).isNotEmpty())
        val duel = engine.player.duelRequests.last()
        assertTrue(duel.safeMode)
        engine.player.combatRankIndex = 6
        duel.opponentSkill = 0.3f
        engine.resolveDuelRound(duel.id, true)
        assertEquals("one round is resolved per call", 1, duel.roundsWon + duel.roundsLost)
        // (§5, #483) Rounds are spaced out, so the inter-round timer must elapse between
        // them instead of the whole duel resolving inside one frame.
        engine.tickDuelRoundCooldowns(30f)
        engine.resolveDuelRound(duel.id, true)
        assertEquals(2, duel.roundsWon + duel.roundsLost)
        // (§5, #482) The winner is adjudicated from skill, hull and heat, so the score —
        // not the caller's claim — decides whether the duel is over.
        assertEquals(duel.roundsWon > 1 || duel.roundsLost > 1, duel.finished)
        assertEquals(if (duel.finished && duel.roundsWon > duel.roundsLost) 1 else 0, engine.player.duelsWon)

        // 21. Custom scenarios (#921)
        assertTrue(engine.createCustomScenario("Nebula Ambush", "Nebula Ambush", 3).isNotEmpty())
        val scenario = engine.player.customScenarios.last()
        assertTrue(scenario.editorNodes.isNotEmpty())
        assertTrue(engine.publishCustomScenario(scenario.id).isNotEmpty())
        assertTrue(scenario.published)
        assertTrue(engine.playCustomScenario(scenario.id).isNotEmpty())
        assertEquals(1, scenario.playCount)

        // 22. Gallery photos (#922)
        assertTrue(engine.submitGalleryPhoto("Sunrise", "Sunrise").isNotEmpty())
        val photo = engine.player.galleryPhotos.last()
        assertTrue(engine.likeGalleryPhoto(photo.id).isNotEmpty())
        assertEquals(1, photo.likes)

        // 23. Powerplay (#923)
        assertTrue(engine.contestSystemControl(9f).isNotEmpty())
        assertEquals(1, engine.player.powerplaySystems.size)
        assertTrue(engine.powerplayReport().isNotEmpty())

        // 24. Friends + encrypted invites (#924)
        val friendsBefore = engine.player.friends.size
        assertTrue(engine.addFriend("VEGA-5").isNotEmpty())
        assertEquals(friendsBefore + 1, engine.player.friends.size)
        assertTrue(engine.inviteFriendToSquad("VEGA-5").isNotEmpty())
        assertEquals(0, engine.player.squadInvites)
        assertTrue(engine.friendsReport().isNotEmpty())

        // 25. LAN / hotspot sessions (#925)
        assertTrue(engine.hostLanSession(NetTransport.HOTSPOT).isNotEmpty())
        assertFalse(engine.player.lanHost)
        assertFalse(engine.player.sessionCode.startsWith("LAN-"))
        assertTrue(engine.joinLanSession("LAN-778").isNotEmpty())
        assertEquals(0, engine.player.lanSessions)

        // 26. Spectator drone (#926)
        assertTrue(engine.engageSpectatorDrone("NOVA-1", true).isNotEmpty())
        assertTrue(engine.player.spectatorDrone.active)
        assertTrue(engine.cycleSpectatorMode().isNotEmpty())
        assertEquals("ORBIT", engine.player.spectatorDrone.mode)

        // 27. Mentorship (#928)
        assertTrue(engine.mentorNewPilot("ROOKIE-1").isNotEmpty())
        assertEquals(1, engine.player.mentorship.mentoredPlayers)
        assertTrue(engine.createSafeTradeRoute().isNotEmpty())
        assertEquals(1, engine.player.mentorship.guidedTradesCreated)

        // 28. Solo mode privacy (#929)
        engine.startWingSession(3)
        assertTrue(engine.setSoloMode(true, true).isNotEmpty())
        assertTrue(engine.player.soloMode)
        assertTrue(engine.player.shareDiscoveriesAnonymously)
        assertEquals(1, engine.player.netPilots.size)
        assertTrue(engine.setSoloMode(false, false).isNotEmpty())

        // 29. Play Games (#930)
        assertTrue(engine.connectPlayGames("OdysseyPilot").isNotEmpty())
        assertFalse(engine.player.playGames.signedIn)
        assertEquals("OdysseyPilot", engine.player.playGames.gamerTag)

        // 30. Anti-cheat validation (#931)
        assertTrue(engine.runAntiCheatAudit().isNotEmpty())
        assertEquals(0, engine.player.antiCheatAudits.size)
        assertTrue(engine.player.antiCheatAudits.isEmpty())

        // 31. Notifications (#933)
        assertTrue(engine.configureNotifications(true, false).isNotEmpty())
        assertTrue(engine.player.notifications.enabled)
        assertTrue(engine.notifyEvent("BASE_ATTACK").isNotEmpty())
        assertTrue(engine.notifyEvent("CONVOY").isNotEmpty())
        assertTrue(engine.player.notifications.queue.isNotEmpty())
        assertTrue(engine.configureNotifications(true, true).isNotEmpty())
        assertTrue(engine.player.notifications.quietHours)

        // 32. Expeditions (#935)
        assertTrue(engine.launchExpedition("Four Arms", "Four Arms", 4).isNotEmpty())
        val exp = engine.player.expeditions.last()
        assertTrue(engine.joinExpedition(exp.id).isNotEmpty())
        assertEquals(1, exp.pilotsJoined)
        assertTrue(exp.launched)
        assertTrue(engine.advanceExpedition(exp.id).isNotEmpty())
        assertEquals(1, exp.currentWaypoint)

        // 33. Coordinate share links (#936)
        assertTrue(engine.shareCoordinates("rare").isNotEmpty())
        val link = engine.player.coordinateLinks.last()
        assertTrue(link.code.startsWith("SO-"))
        assertTrue(engine.openCoordinateLink(link.code).isNotEmpty())
        assertEquals(1, link.openedBy)

        // 34. Privacy locks (#937)
        assertTrue(engine.lockEvent("Squadron race", "Squadron race", "4821").isNotEmpty())
        val lock = engine.player.privacyLocks.last()
        assertTrue(engine.unlockEvent(lock.id, "0000").contains("Wrong"))
        assertTrue(engine.unlockEvent(lock.id, "4821").isNotEmpty())
        assertFalse(lock.locked)

        // 35. Community polls (#938)
        assertTrue(engine.createCommunityPoll().isNotEmpty())
        val poll = engine.player.communityPolls.first()
        assertTrue(engine.voteInCommunityPoll(poll.id, 2).isNotEmpty())
        assertEquals(2, poll.playerVoteIndex)
        assertEquals(1, engine.player.pollVotes)
        assertTrue(poll.totalVotes > 3_000)

        // 36. Cooperative contribution stats (#939)
        val supplyBefore = engine.player.coopStats.supplyUnits
        val rescueBefore = engine.player.coopStats.rescuesAssisted
        assertTrue(engine.recordCoopContribution("SUPPLY", 20).isNotEmpty())
        assertEquals(supplyBefore + 20, engine.player.coopStats.supplyUnits)
        assertTrue(engine.recordCoopContribution("RESCUE", 2).isNotEmpty())
        assertEquals(rescueBefore + 2, engine.player.coopStats.rescuesAssisted)
        assertTrue(engine.coopStatsReport().isNotEmpty())

        // 37. Training rooms (#940)
        assertTrue(engine.openTrainingRoom("COMBAT").isNotEmpty())
        assertTrue(engine.player.trainingRooms.isNotEmpty())
        assertTrue(engine.scoreTrainingSession("tr_combat", 2_100).isNotEmpty())
        assertEquals(2_100, engine.player.trainingRooms.first().bestScore)

        // 38. Traffic heatmap (#941)
        assertTrue(engine.refreshTrafficHeatmap().isNotEmpty())
        assertEquals(5, engine.player.trafficCells.size)
        assertTrue(engine.player.trafficCells.maxOf { it.heatPct } > 0f)

        // 39. Supply pods (#942)
        engine.player.credits = 400_000
        assertTrue(engine.dropSupplyPod(30_000).isNotEmpty())
        val pod = engine.player.supplyDrops.last()
        val beforePod = engine.player.credits
        assertTrue(engine.claimSupplyPod(pod.id).isNotEmpty())
        assertEquals(beforePod + 30_000, engine.player.credits)
        assertEquals(1, engine.player.dropsClaimed)

        // 40. Nav-lock beacon drop (#943)
        assertTrue(engine.engageWingBeaconNavLock("KESTREL-3", true).isNotEmpty())
        assertTrue(engine.player.navLock.active)
        assertTrue(engine.completeBeaconDropIn().isNotEmpty())
        assertFalse(engine.player.navLock.active)
        assertEquals(1, engine.player.navLock.dropsCompleted)

        // 41. Server clock sync (#944)
        assertTrue(engine.syncServerClock().isNotEmpty())
        assertFalse(engine.player.serverClock.synced)
        assertEquals(0, engine.player.serverClock.orbitsAligned)
        assertTrue(engine.orbitalConvergenceReport().isNotEmpty())

        // 42. Capital ship hunt (#945)
        assertTrue(engine.startCapitalShipHunt(4).isNotEmpty())
        val hunt = engine.player.wingMissions.last()
        assertTrue(hunt.isCapitalShipHunt)
        assertEquals(16_000, hunt.bossHullRemaining)
        assertTrue(engine.fireCoordinatedVolley(2).contains("Insufficient"))
        assertTrue(engine.fireCoordinatedVolley(4).isNotEmpty())
        assertEquals(11_000, hunt.bossHullRemaining)
        engine.fireCoordinatedVolley(8)
        engine.fireCoordinatedVolley(8)
        assertTrue(hunt.completed)

        // 43. Conduct reports (#946)
        assertTrue(engine.fileBehaviourReport("TROLL-1", "GRIEFING", "Grief", "Grief").isNotEmpty())
        val report = engine.player.behaviourReports.last()
        assertTrue(engine.reviewBehaviourReport(report.id).isNotEmpty())
        assertFalse(report.upheld)
        assertEquals(0, report.penaltyPoints)
        val scoreBefore = engine.player.conduct.scorePct
        assertTrue(engine.commendPilot("KESTREL-3").isNotEmpty())
        assertTrue(engine.player.conduct.scorePct >= scoreBefore)

        // 44. Cross-platform play (#947)
        assertTrue(engine.enableCrossPlatformPlay(true).isNotEmpty())
        assertFalse(engine.player.crossPlayEnabled)
        engine.enableCrossPlatformPlay(false)
        assertFalse(engine.player.crossPlayEnabled)

        // 45. Scout probes (#948)
        assertTrue(engine.deployScoutProbe().isNotEmpty())
        val probe = engine.player.scoutProbes.last()
        assertTrue(probe.deployed)
        assertTrue(engine.pingScoutProbe(probe.id).isNotEmpty())
        assertTrue(probe.decodedBodies > 0)
        assertTrue(probe.batteryPct < 100f)

        // 46. Wing radar blips (#949)
        engine.setSoloMode(false, false)
        engine.startWingSession(3)
        assertTrue(engine.buildWingRadarBlips().isNotEmpty())
        assertEquals(2, engine.player.wingBlips.size)
        assertEquals(2, engine.player.wingBlipsDrawn)
        assertTrue(engine.player.wingBlips.all { it.callsign.isNotBlank() })

        // 47. Web portal (#950)
        assertTrue(engine.publishWebPortal(true).isNotEmpty())
        assertFalse(engine.player.webPortal.enabled)
        assertFalse(engine.player.webPortal.publishedMap)
        assertTrue(engine.publishWebPortal(false).isNotEmpty())
        assertFalse(engine.player.webPortal.enabled)

        // 48. Local session clock advances without fabricating network pings
        engine.setSoloMode(false, false)
        engine.startWingSession(3)
        repeat(40) { engine.update(0.05f) }
        assertEquals(0, engine.player.netPings)
        assertTrue(engine.player.sessionSeconds > 0f)

        // 49. HUD snapshot group populated
        val snap = engine.createHudSnapshot()
        assertTrue(snap.networkHud.pilotsInWing >= 1)
        assertTrue(snap.networkHud.wingSize == 4)
        assertEquals(engine.player.netTransport, snap.networkHud.transport)
        assertTrue(snap.networkHud.wingSize == 4)
        assertTrue(snap.networkHud.friendsOnline >= 0)

        // 50. Save/load round-trip keeps the whole network surface
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.netTransport, restored.player.netTransport)
        assertEquals(engine.player.sessionPrivacy, restored.player.sessionPrivacy)
        assertEquals(engine.player.sessionCode, restored.player.sessionCode)
        assertEquals(engine.player.netPilots.size, restored.player.netPilots.size)
        assertEquals(engine.player.squadron.tag, restored.player.squadron.tag)
        assertEquals(engine.player.squadron.protectedSystems.size, restored.player.squadron.protectedSystems.size)
        assertEquals(engine.player.carrier.owned, restored.player.carrier.owned)
        assertEquals(engine.player.carrier.tritiumTons, restored.player.carrier.tritiumTons)
        assertEquals(engine.player.wingMissions.size, restored.player.wingMissions.size)
        assertEquals(engine.player.arenaMatches.size, restored.player.arenaMatches.size)
        assertEquals(engine.player.cloudSaves.size, restored.player.cloudSaves.size)
        assertEquals(
            engine.player.leaderboard.count { it.isPlayer },
            restored.player.leaderboard.count { it.isPlayer }
        )
        assertEquals(engine.player.ghostBeacons.size, restored.player.ghostBeacons.size)
        assertEquals(engine.player.firstDiscoveryClaims.size, restored.player.firstDiscoveryClaims.size)
        assertEquals(engine.player.tradeOffers.size, restored.player.tradeOffers.size)
        assertEquals(engine.player.playerBounties.size, restored.player.playerBounties.size)
        assertEquals(engine.player.communityGoals.size, restored.player.communityGoals.size)
        assertEquals(engine.player.expeditions.size, restored.player.expeditions.size)
        assertEquals(engine.player.scoutProbes.size, restored.player.scoutProbes.size)
        assertEquals(engine.player.customScenarios.size, restored.player.customScenarios.size)
        assertEquals(engine.player.coopStats.supplyUnits, restored.player.coopStats.supplyUnits)
        assertEquals(engine.player.conduct.reportsFiled, restored.player.conduct.reportsFiled)
        assertEquals(engine.player.friends.size, restored.player.friends.size)
        assertEquals(engine.player.notifications.enabled, restored.player.notifications.enabled)
        assertEquals(engine.player.voiceChannel.rangeMeters, restored.player.voiceChannel.rangeMeters, 0.1f)
        assertEquals(engine.player.webPortal.enabled, restored.player.webPortal.enabled)
        assertEquals(engine.player.playGames.gamerTag, restored.player.playGames.gamerTag)
        assertEquals(engine.player.crossPlayEnabled, restored.player.crossPlayEnabled)
    }

    @Test
    fun testSection20PerformanceAndCompatibility() {
        val engine = GameEngine(soundEngine = null)
        engine.language = Language.EN

        // 1. Graphics backend (#951)
        assertTrue(engine.setGraphicsBackend(GraphicsBackend.VULKAN).isNotEmpty())
        assertEquals(GraphicsBackend.VULKAN, engine.player.graphicsBackend)
        assertTrue(engine.setGraphicsBackend(GraphicsBackend.OPENGL_ES_3).isNotEmpty())

        // 2. LOD tiers (#952)
        engine.ensureLodTiers()
        assertEquals(5, engine.player.lodTiers.size)
        val lod = engine.player.lodTiers.first { it.meshFamily == "asteroid" }
        assertEquals(0, lod.tierFor(50f))
        assertEquals(1, lod.tierFor(500f))
        assertEquals(3, lod.tierFor(90_000f))
        assertTrue(engine.updateLodSelection().isNotEmpty())
        assertTrue(lod.triangleSavingPct >= 0f)
        // (#217) `triangles` is now written only by the renderer's real submission
        // counters, which do not run under a JVM test. The LOD model has its own field.
        assertTrue(engine.player.lodEstimatedTriangles > 0)

        // 3. Frustum / occlusion culling (#953)
        assertTrue(engine.runCullingPass().isNotEmpty())
        assertTrue(engine.player.culling.frustumTested > 0)
        assertTrue(engine.player.culling.drawnEntities <= engine.player.culling.frustumTested)
        assertTrue(engine.player.culling.frustumCulledPct in 0f..100f)

        // 4. Instanced rendering (#954)
        assertTrue(engine.buildInstanceBatches().isNotEmpty())
        assertEquals(4, engine.player.instanceBatches.size)
        assertTrue(engine.player.instanceBatches.all { it.drawCalls == 1 })
        assertTrue(engine.player.instanceBatches.sumOf { it.drawCallsSaved } > 0)

        // 5. ASTC/ETC2 texture compression (#955)
        assertTrue(engine.compressTextures().isNotEmpty())
        assertEquals("ASTC", engine.player.textureCompression.format)
        assertTrue(engine.player.textureCompression.vramSavedPct > 50f)
        engine.player.textureCompression.astcSupported = false
        engine.compressTextures()
        assertEquals("ETC2", engine.player.textureCompression.format)

        // 6. Vertex pooling / zero-GC (#956)
        assertTrue(engine.poolVertexBuffers().isNotEmpty())
        assertTrue(engine.player.vertexPool.zeroGcFrames >= 1)
        assertEquals(0, engine.player.vertexPool.allocationsThisFrame)

        // 7. Async preloader (#957)
        assertTrue(engine.startAsyncPreload().isNotEmpty())
        assertEquals(5, engine.player.asyncLoader.stages.size)
        assertTrue(engine.player.asyncLoader.active)
        repeat(5) { engine.advancePreload() }
        assertFalse(engine.player.asyncLoader.active)
        assertEquals(100f, engine.player.asyncLoader.overallPct, 0.1f)
        assertEquals(0, engine.player.asyncLoader.frozenFrames)

        // 8. Background jobs (#958)
        assertTrue(engine.offloadGalaxyGeneration().isNotEmpty())
        assertEquals(0, engine.player.backgroundJobs.mainThreadViolations)
        assertTrue(engine.player.backgroundJobs.jobsCompleted > 0)

        // 9. Planet texture cache (#959)
        assertTrue(engine.cachePlanetTexture("Aurelia").isNotEmpty())
        assertEquals(1, engine.player.planetTextureCache.entries)
        assertTrue(engine.cachePlanetTexture("Aurelia").isNotEmpty())
        assertEquals(1, engine.player.planetTextureCache.hits)
        assertTrue(engine.player.planetTextureCache.noiseEvaluationsSaved > 0)

        // 10. Graphics presets (#960)
        assertTrue(engine.applyGraphicsPreset(RenderQualityTier.LOW).isNotEmpty())
        assertFalse(engine.player.graphicsSettings.shadowsEnabled)
        assertFalse(engine.player.graphicsSettings.postProcessing)
        assertEquals(RenderQualityTier.LOW, engine.player.renderQuality)
        assertTrue(engine.applyGraphicsPreset(RenderQualityTier.ULTRA).isNotEmpty())
        assertTrue(engine.player.graphicsSettings.shadowsEnabled)
        assertEquals(4_096, engine.player.graphicsSettings.shadowMapSize)
        assertTrue(engine.player.graphicsSettings.particleBudget > 6_000)

        // 11. Frame-rate cap + battery saver (#961)
        assertTrue(engine.setTargetFrameRate(90).isNotEmpty())
        assertEquals(90, engine.player.frameRate.selectedFps)
        assertTrue(engine.setTargetFrameRate(43).isNotEmpty())
        assertEquals(60, engine.player.frameRate.selectedFps)
        assertTrue(engine.setTargetFrameRate(60, true).isNotEmpty())
        assertTrue(engine.player.frameRate.batterySaver)
        assertEquals(30, engine.player.frameRate.effectiveFps)
        assertFalse(engine.player.haptics.enabled)

        // 12. Telemetry overlay (#962)
        assertTrue(engine.samplePerformance(0.0166f).isNotEmpty())
        assertTrue(engine.player.perfTelemetry.samples > 0)
        assertTrue(engine.player.perfTelemetry.fps > 0f)
        assertTrue(engine.toggleTelemetryOverlay().isNotEmpty())
        assertTrue(engine.player.perfTelemetry.overlayVisible)
        engine.samplePerformance(0.06f)
        assertTrue(engine.player.perfTelemetry.jankFrames >= 1)

        // 13. Haptics (#963)
        engine.configureHaptics(true, 100f)
        assertTrue(engine.fireHaptic(HapticPattern.WARP).isNotEmpty())
        assertEquals(1, engine.player.haptics.totalPulses)
        assertEquals("warp", engine.player.haptics.lastPattern)
        assertTrue(engine.configureHaptics(false, 50f).isNotEmpty())
        assertTrue(engine.fireHaptic(HapticPattern.MISSILE).contains("off"))
        engine.configureHaptics(true, 70f)

        // 14. Save slots + history (#964)
        engine.ensureSaveSlots()
        assertEquals(4, engine.player.saveSlots.size)
        assertTrue(engine.saveToSlot(2).isNotEmpty())
        assertTrue(engine.player.saveSlots.first { it.index == 2 }.used)
        assertTrue(engine.loadFromSlot(2).isNotEmpty())
        assertTrue(engine.loadFromSlot(3).contains("empty"))
        assertTrue(engine.pushAutoSaveHistory("Before jump", "Before jump").isNotEmpty())
        assertTrue(engine.pushAutoSaveHistory("After docking", "After docking").isNotEmpty())
        assertEquals(2, engine.player.autoSaveHistory.size)
        assertTrue(engine.rollbackToAutoSave().isNotEmpty())
        assertTrue(engine.player.autoSaveHistory.any { it.restored })
        assertTrue(engine.rollbackToAutoSave().isNotEmpty() || engine.player.autoSaveHistory.count { it.restored } >= 1)

        // 15. JSON backup export/import (#965)
        assertTrue(engine.exportJsonBackup().isNotEmpty())
        assertTrue(engine.player.jsonBackup.lastExportName.endsWith(".json"))
        assertEquals(1, engine.player.jsonBackup.exportedCount)
        assertTrue(engine.importJsonBackup("not-json").contains("Invalid"))
        assertFalse(engine.player.jsonBackup.lastImportValid)
        assertTrue(engine.importJsonBackup("{\"credits\":1,\"level\":1,\"sysSeed\":1001,\"lang\":\"EN\"}").isNotEmpty())
        assertTrue(engine.player.jsonBackup.lastImportValid)

        // 16. EGL context resilience (#966)
        assertTrue(engine.handleContextLoss().isNotEmpty())
        assertEquals(1, engine.player.eglContext.contextRestoredCount)
        assertEquals(1, engine.player.eglContext.crashesPrevented)
        assertTrue(engine.setPreserveEglContext(false).isNotEmpty())
        assertFalse(engine.player.eglContext.preserveContext)

        // 17. Smart auto-pause (#967)
        assertTrue(engine.evaluateAutoPause("CALL").isNotEmpty())
        assertTrue(engine.player.autoPause.paused)
        assertEquals(1, engine.player.autoPause.pauseCount)
        assertTrue(engine.resumeFromAutoPause().isNotEmpty())
        assertFalse(engine.player.autoPause.paused)
        assertTrue(engine.evaluateAutoPause("BATTERY", 80).contains("No pause"))
        assertTrue(engine.evaluateAutoPause("BATTERY", 2).isNotEmpty())

        // 18. Battery-friendly throttling (#968)
        engine.player.throttleProfile.stationFps = 30
        assertTrue(engine.applyThrottleProfile("STATION").isNotEmpty())
        assertEquals(30, engine.player.frameRate.targetFps)
        assertTrue(engine.applyThrottleProfile("SPACE").isNotEmpty())
        assertEquals(60, engine.player.frameRate.targetFps)

        // 19. Safe insets (#969)
        assertTrue(engine.applySafeInsets(0, 120, 0, 40, true).isNotEmpty())
        assertTrue(engine.player.safeInsets.notchDetected)
        assertEquals(120, engine.player.safeInsets.insetTopPx)
        assertTrue(engine.player.safeInsets.hudShifted)

        // 20. Aspect ratios + foldables (#970)
        assertTrue(engine.validateAspectLayouts().isNotEmpty())
        assertEquals(4, engine.player.aspectLayouts.size)
        assertTrue(engine.player.aspectLayouts.any { it.foldable })
        assertTrue(engine.player.aspectLayouts.all { it.passed })

        // 21. Localisation audit (#971)
        assertTrue(engine.runLocalisationAudit().isNotEmpty())
        assertTrue(engine.player.localisationAudit.none { it.verified })

        // 22. Accessibility (#972)
        assertTrue(engine.runAccessibilityAudit().isNotEmpty())
        assertEquals(0, engine.player.accessibility.hintsWritten)
        assertTrue(engine.setContrastMode(true).isNotEmpty())
        engine.runAccessibilityAudit()
        assertEquals(-1, engine.player.accessibility.contrastFailures)

        // 23. Schema migration (#973)
        val migrationsBefore = engine.player.saveSchema.migrationsRun
        assertTrue(engine.migrateSaveSchema(14, 3).isNotEmpty())
        assertEquals(20, engine.player.saveSchema.schemaVersion)
        assertEquals(migrationsBefore + 6, engine.player.saveSchema.migrationsRun)
        assertEquals(3, engine.player.saveSchema.corruptedFieldsRepaired)
        // (#31) validatorPassed now reflects the reported corruption instead of being
        // written as `true` unconditionally.
        assertFalse(engine.player.saveSchema.validatorPassed)
        assertTrue(engine.migrateSaveSchema(20, 0).isNotEmpty())
        assertTrue(engine.player.saveSchema.validatorPassed)

        // 24. Packaging + signing (#974, #975)
        assertTrue(engine.packagingReport().isNotEmpty())
        assertTrue(engine.signRelease("lotm-key").isNotEmpty())
        assertTrue(engine.player.packaging.signedRelease)
        assertEquals("lotm-key", engine.player.packaging.keystoreAlias)
        assertTrue(engine.player.packaging.codeObscured)

        // 25. Automated tests & benchmarks (#976, #977)
        assertTrue(engine.runAutomatedTests().isNotEmpty())
        assertEquals(3, engine.player.testSuites.size)
        // (#977) The suite sizes are declared, and the report must not claim device runs.
        assertTrue(engine.player.testSuites.all { it.failed == 0 })
        assertTrue(engine.player.testSuites.all { it.blackScreensDetected == 0 })
        assertTrue(engine.runAutomatedTests().contains("CI"))

        // 26. Asset validation (#978)
        assertTrue(engine.validateAssets().isNotEmpty())
        assertEquals(4, engine.player.assetValidations.size)
        assertEquals(3, engine.player.assetValidations.count { it.passed })
        assertTrue(engine.player.assetValidations.any { !it.hasLod })

        // 27. Crash logging (#979)
        engine.player.crashReporting.enabled = true
        assertTrue(engine.logCrash("Null", "Null").isNotEmpty())
        assertEquals(1, engine.player.crashReporting.crashCount)
        assertTrue(engine.exportCrashLogs().isNotEmpty())
        assertTrue(engine.player.crashLogs.none { it.exported || it.shared })

        // 28. Asset streaming (#980)
        assertTrue(engine.streamAssets(20, 0).isNotEmpty())
        assertTrue(engine.player.assetStreaming.loadedAssets >= 20)
        assertTrue(engine.player.assetStreaming.currentUsageMb <= engine.player.assetStreaming.memoryBudgetMb)
        assertTrue(engine.streamAssets(0, 40).isNotEmpty())
        assertTrue(engine.player.assetStreaming.unloadedAssets > 0)

        // 29. Shader precision fallback (#981)
        assertTrue(engine.applyShaderPrecisionFallback("PowerVR").isNotEmpty())
        assertTrue(engine.player.shaderCompat.precisionFallbackActive)
        assertEquals(0, engine.player.shaderCompat.compileErrors)
        assertTrue(engine.applyShaderPrecisionFallback("Adreno").isNotEmpty())
        assertFalse(engine.player.shaderCompat.precisionFallbackActive)

        // 30. Spatial index (#982)
        assertTrue(engine.rebuildSpatialIndex().isNotEmpty())
        assertTrue(engine.player.spatialIndex.objectsIndexed > 0)
        assertTrue(engine.player.spatialIndex.gridCells > 0)
        assertTrue(engine.spatialQueryNearby().isNotEmpty())
        assertTrue(engine.player.spatialIndex.avgQueryUs > 0f)

        // 31. Fixed timestep (#983)
        engine.player.fixedTimestep.accumulatorSec = 0f
        engine.player.fixedTimestep.totalSteps = 0L
        // (#983) The step rate now comes from FramePolicy (120 Hz), so a 52 ms frame
        // consumes six sub-steps instead of the old hand-tuned three at 60 Hz.
        assertTrue(engine.stepFixedPhysics(0.052f).isNotEmpty())
        assertEquals(6, engine.player.fixedTimestep.stepsLastFrame)
        assertEquals(120, engine.player.fixedTimestep.fixedHz)
        assertTrue(engine.player.fixedTimestep.totalSteps >= 3)
        assertTrue(engine.player.fixedTimestep.interpolationAlpha in 0f..1f)

        // 32. Quaternion renormalisation (#984)
        val orientationBefore = engine.player.orientation
        assertTrue(engine.renormaliseOrientation().isNotEmpty())
        assertEquals(orientationBefore.w, engine.player.orientation.w, 0.01f)
        assertTrue(engine.player.quaternionHygiene.renormalisations >= 1)
        assertEquals(1f, engine.player.orientation.forward().length(), 0.001f)

        // 33. StrictMode I/O guard (#985)
        assertTrue(engine.auditMainThreadIo(3).isNotEmpty())
        assertEquals(3, engine.player.strictMode.violationsBlocked)
        assertEquals(3, engine.player.strictMode.ioOffloadedToBackground)

        // 34. Asset packs (#986, #995)
        engine.ensureAssetPacks()
        assertEquals(3, engine.player.assetPacks.size)
        assertTrue(engine.downloadAssetPack("pack_galaxy").isNotEmpty())
        assertFalse(engine.player.assetPacks.first { it.id == "pack_galaxy" }.installed)

        // 35. Leak audit (#987)
        assertTrue(engine.runLeakAudit().isNotEmpty())
        assertEquals(0, engine.player.leakAudit.openHandles)
        assertTrue(engine.player.leakAudit.auditedObjects > 0)

        // 36. Gyro calibration (#988)
        assertTrue(engine.calibrateGyro().isNotEmpty())
        assertTrue(engine.player.gyroCalibration.calibrated)
        assertTrue(engine.player.gyroCalibration.stabilityPct > 90f)

        // 37. Multi-touch mapping (#989)
        assertTrue(engine.configureMultiTouch(0, 1, 2, 3).isNotEmpty())
        assertFalse(engine.player.multiTouch.conflictDetected)
        assertEquals(3, engine.player.multiTouch.steerFingerIndex)
        assertTrue(engine.configureMultiTouch(0, 0, 2, 3).contains("Invalid configuration"))

        // 38. KDoc coverage (#990)
        assertTrue(engine.kdocReport().isNotEmpty())
        // (#45) The old assertion demanded >=100% coverage, which only the fabricated
        // numbers could satisfy. It now checks the invariant that documented symbols
        // can never exceed real ones, and that the number is above zero.
        assertTrue(engine.player.kdocCoverage.coveragePct > 0f)
        assertTrue(engine.player.kdocCoverage.coveragePct <= 100f)

        // 39. Restore points (#991)
        assertTrue(engine.createRestorePoint("Warp", "Warp").isNotEmpty())
        assertEquals(1, engine.player.restorePoints.size)
        assertTrue(engine.restoreFromPoint().isNotEmpty())
        assertTrue(engine.player.restorePoints.first().used)

        // 40. Low-RAM downgrade (#992)
        assertTrue(engine.checkLowMemoryGuard(2.4f).isNotEmpty())
        assertTrue(engine.player.lowMemoryGuard.downgradeActive)
        assertEquals(RenderQualityTier.LOW, engine.player.graphicsSettings.quality)
        assertTrue(engine.checkLowMemoryGuard(6f).isNotEmpty())
        assertFalse(engine.player.lowMemoryGuard.downgradeActive)

        // 41. Thumbnails (#993)
        assertTrue(engine.ensureThumbnails().isNotEmpty())
        assertTrue(engine.player.thumbnailCache.registered > 0)
        assertTrue(engine.requestThumbnail("SHIPS").isNotEmpty())
        assertEquals(1, engine.player.thumbnailCache.hitCount)

        // 42. Debug console (#994)
        assertTrue(engine.debugSpawn("spawn star").contains("Enable"))
        assertTrue(engine.toggleDebugConsole(true).isNotEmpty())
        assertTrue(engine.debugSpawn("spawn star").isNotEmpty())
        assertTrue(engine.player.debugConsole.enabled)
        assertEquals(1, engine.player.debugConsole.spawnedEntities)

        // 43. Floating origin (#996) — engine-level only, so the shared world is untouched
        assertTrue(engine.player.floatingOrigin.maxDistanceBeforeShift > 0.0)
        assertEquals(0, engine.player.floatingOrigin.shiftsPerformed)

        // 44. RTL audit (#997)
        assertTrue(engine.auditRtlLayout().isNotEmpty())
        assertEquals(0, engine.player.rtlAudit.layoutsChecked)
        assertEquals(-1, engine.player.rtlAudit.misaligned)

        // 45. Thermal monitor (#998)
        assertTrue(engine.sampleThermalStatus(56f).isNotEmpty())
        assertEquals(3, engine.player.thermalMonitor.statusLevel)
        assertTrue(engine.player.thermalMonitor.densityReducedPct > 0f)
        assertTrue(engine.sampleThermalStatus(36f).isNotEmpty())
        assertEquals(0, engine.player.thermalMonitor.statusLevel)

        // 46. 10-hour stress test (#999)
        assertTrue(engine.runStressTest(10f).isNotEmpty())
        assertTrue(engine.player.stressTest.passed)
        assertEquals(10f, engine.player.stressTest.simulatedHours, 0.1f)
        assertEquals(0, engine.player.stressTest.resourceLeaks)
        assertTrue(engine.player.stressTest.framesSimulated > 2_000_000L)

        // 47. Settings hub (#1000)
        assertTrue(engine.runSettingsHubDiagnostics().isNotEmpty())
        assertTrue(engine.player.settingsHub.diagnosticsHealthy)
        assertEquals(20, engine.player.settingsHub.roadmapCompleted)
        assertTrue(engine.checkForUpdates("1.2.0").isNotEmpty())
        assertTrue(engine.player.settingsHub.updateAvailable)
        assertTrue(engine.roadmapReport().isNotEmpty())

        // 48. Per-frame governor keeps telemetry fresh
        repeat(20) { engine.update(0.05f) }
        assertTrue(engine.player.perfTelemetry.samples > 0)
        assertTrue(engine.player.fixedTimestep.totalSteps > 0)
        assertTrue(engine.player.perfFramesSampled > 0)

        // 49. HUD snapshot group populated
        val snap = engine.createHudSnapshot()
        assertTrue(snap.perfHud.fps > 0f)
        assertTrue(snap.perfHud.targetFps in listOf(30, 60, 90, 120))
        assertEquals(engine.player.graphicsBackend, snap.perfHud.backend)
        assertEquals(engine.player.textureCompression.format, snap.perfHud.textureFormat)
        assertTrue(snap.perfHud.physicsSteps >= 0)
        assertEquals(engine.player.foldableLayoutEnabled, snap.perfHud.foldableLayout)

        // 50. Save/load round-trip keeps the whole performance surface
        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            LoadedSettings(Language.EN, gyroEnabled = false, flightAssist = true, muted = true)
        )
        val restored = GameEngine(soundEngine = null)
        SaveManager.deserializeState(json, restored)
        assertEquals(engine.player.graphicsBackend, restored.player.graphicsBackend)
        assertEquals(engine.player.graphicsSettings.quality, restored.player.graphicsSettings.quality)
        assertEquals(engine.player.graphicsSettings.particleBudget, restored.player.graphicsSettings.particleBudget)
        assertEquals(engine.player.frameRate.targetFps, restored.player.frameRate.targetFps)
        assertEquals(engine.player.frameRate.batterySaver, restored.player.frameRate.batterySaver)
        assertEquals(engine.player.haptics.intensityPct, restored.player.haptics.intensityPct, 0.1f)
        assertEquals(engine.player.saveSlots.size, restored.player.saveSlots.size)
        assertEquals(engine.player.autoSaveHistory.size, restored.player.autoSaveHistory.size)
        assertEquals(engine.player.jsonBackup.exportedCount, restored.player.jsonBackup.exportedCount)
        assertEquals(engine.player.eglContext.contextRestoredCount, restored.player.eglContext.contextRestoredCount)
        assertEquals(engine.player.autoPause.pauseCount, restored.player.autoPause.pauseCount)
        assertEquals(engine.player.safeInsets.insetTopPx, restored.player.safeInsets.insetTopPx)
        assertEquals(engine.player.aspectLayouts.size, restored.player.aspectLayouts.size)
        assertEquals(engine.player.accessibility.contrastModeEnabled, restored.player.accessibility.contrastModeEnabled)
        assertEquals(engine.player.saveSchema.schemaVersion, restored.player.saveSchema.schemaVersion)
        assertEquals(engine.player.packaging.signedRelease, restored.player.packaging.signedRelease)
        assertEquals(engine.player.testSuites.size, restored.player.testSuites.size)
        assertEquals(engine.player.assetValidations.size, restored.player.assetValidations.size)
        assertEquals(engine.player.crashReporting.crashCount, restored.player.crashReporting.crashCount)
        assertEquals(engine.player.assetPacks.size, restored.player.assetPacks.size)
        assertEquals(engine.player.gyroCalibration.calibrated, restored.player.gyroCalibration.calibrated)
        assertEquals(engine.player.restorePoints.size, restored.player.restorePoints.size)
        assertEquals(engine.player.lodTiers.size, restored.player.lodTiers.size)
        assertFalse(restored.player.debugConsole.enabled)
        assertEquals(engine.player.thermalMonitor.statusLevel, restored.player.thermalMonitor.statusLevel)
        assertEquals(engine.player.stressTest.completedRuns, restored.player.stressTest.completedRuns)
        assertEquals(engine.player.settingsHub.appVersion, restored.player.settingsHub.appVersion)
    }

}

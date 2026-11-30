package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.GalaxyGenerator
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.ProceduralGalaxy
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.SaveManager
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalaxyAndGameTest {

    @Test
    fun testRealScaleFiveStorySystems() {
        val systems = GalaxyGenerator.generateGalaxy()
        assertEquals(5, systems.size)

        val solis = systems[0]
        assertEquals(AstronomicalUnits.SUN_RADIUS_METERS, solis.sunRadiusMeters, 1.0)
        // Earth-scale Terra Nova at 1 AU
        val terra = solis.planets[1]
        assertEquals(AstronomicalUnits.EARTH_RADIUS_METERS, terra.radiusMeters, 1.0)
        assertEquals(1.0 * AstronomicalUnits.AU_METERS, terra.orbitRadiusMeters, 1_000.0)
        // Jupiter-scale Aurelia at 5.2 AU
        val aurelia = solis.planets[2]
        assertEquals(AstronomicalUnits.JUPITER_RADIUS_METERS, aurelia.radiusMeters, 1.0)
        assertEquals(5.2 * AstronomicalUnits.AU_METERS, aurelia.orbitRadiusMeters, 1_000.0)

        for (sys in systems) {
            assertTrue(sys.planets.isNotEmpty())
            assertTrue(sys.stations.isNotEmpty())
            assertTrue(sys.warpGates.isNotEmpty())
            assertTrue(sys.asteroids.isNotEmpty())
            assertTrue(sys.enemies.isNotEmpty())
        }
    }

    @Test
    fun testFull100kLyProceduralMilkyWayGalaxy() {
        // Galactic center should be densely populated
        val coreStars = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 0.0, 0.0), sectorRadius = 1, maxCount = 20)
        assertTrue("Galactic core should contain stars", coreStars.isNotEmpty())

        // Solar neighborhood (~26,000 ly out)
        val solarNeighborhood = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 22.0, 26_000.0), sectorRadius = 2, maxCount = 15)
        assertTrue("Orion Spur should contain procedural stars", solarNeighborhood.isNotEmpty())

        // Deterministic generation of full real-scale StarSystem from StarSummary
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
    fun testFlightSupercruiseCombatEconomyAndGalacticWarp() {
        val engine = GameEngine(soundEngine = null)
        val startZ = engine.player.pos.z
        engine.throttle = 1.0f
        repeat(30) { engine.update(0.03f) }
        assertTrue("Ship should move forward along -Z in meters", engine.player.pos.z < startZ)

        // Supercruise (FSD) accelerates to high-c in deep space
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

        // Fire laser & missile
        engine.fireLaserHeld = true
        engine.update(0.02f)
        assertTrue(engine.projectiles.isNotEmpty())
        engine.fireLaserHeld = false
        val beforeMissiles = engine.player.missiles
        engine.fireMissile()
        assertEquals(beforeMissiles - 1, engine.player.missiles)

        // Economy & Upgrades
        engine.player.credits = 20000
        assertTrue(engine.buyResource(ResourceType.IRON, 2))
        assertEquals(2, engine.player.cargo[ResourceType.IRON])
        assertTrue(engine.sellAllCargo() > 0)
        assertEquals(0, engine.player.usedCargo())

        assertTrue(engine.upgradeSubsystem(UpgradeType.ENGINE))
        assertEquals(2, engine.player.upgrades[UpgradeType.ENGINE])
        assertTrue(engine.buyOrEquipShip(ShipHullType.TITAN))
        assertEquals(ShipHullType.TITAN, engine.player.hullType)

        // Galactic Hyperjump to a Procedural Star across the Milky Way
        val coreStar = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 0.0, 0.0), sectorRadius = 1, maxCount = 5).first()
        assertTrue(engine.triggerWarpToSummary(coreStar))
        repeat(60) { engine.update(0.04f) }
        assertEquals(coreStar.seed, engine.currentSystem().seed)
        assertEquals(-1, engine.player.currentSystemIndex)
    }

    @Test
    fun testSaveManagerRealScaleJsonRoundTrip() {
        val engine = GameEngine(soundEngine = null)
        // Jump to a procedural star in the Milky Way first
        val deepStar = ProceduralGalaxy.findStarsNear(Vec3d(0.0, 0.0, 0.0), sectorRadius = 1, maxCount = 5).first()
        engine.triggerWarpToSummary(deepStar)
        repeat(60) { engine.update(0.04f) }

        engine.player.apply {
            credits = 7777
            level = 4
            hullType = ShipHullType.PHANTOM
            unlockedShips.add(ShipHullType.PHANTOM)
            upgrades[UpgradeType.WEAPON] = 3
            addCargo(ResourceType.DARK_MATTER, 5)
            pos = Vec3d(123_456_789_012.5, -5_000_000.0, AstronomicalUnits.AU_METERS)
        }
        engine.storySystems[0].planets[0].scanned = true
        engine.missions[0].progress = 1

        val json = SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            LoadedSettings(Language.EN, gyroEnabled = true, flightAssist = false, muted = true)
        )

        val restoredEngine = GameEngine(soundEngine = null)
        val restoredSettings = SaveManager.deserializeState(json, restoredEngine)

        assertEquals(7777, restoredEngine.player.credits)
        assertEquals(4, restoredEngine.player.level)
        assertEquals(deepStar.seed, restoredEngine.currentSystem().seed)
        assertEquals(deepStar.galPosLy.x, restoredEngine.currentSystem().galPosLy.x, 1e-3)
        assertEquals(ShipHullType.PHANTOM, restoredEngine.player.hullType)
        assertTrue(restoredEngine.player.unlockedShips.contains(ShipHullType.PHANTOM))
        assertEquals(3, restoredEngine.player.upgrades[UpgradeType.WEAPON])
        assertEquals(5, restoredEngine.player.cargo[ResourceType.DARK_MATTER])
        assertTrue(restoredEngine.storySystems[0].planets[0].scanned)
        assertEquals(1, restoredEngine.missions[0].progress)
        assertEquals(Language.EN, restoredSettings.language)
        assertTrue(restoredSettings.gyroEnabled)
        assertFalse(restoredSettings.flightAssist)
        assertTrue(restoredSettings.muted)
    }
}

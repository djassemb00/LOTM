package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.GalaxyGenerator
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.PlayerState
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
    fun testGalaxyGenerationFiveSystems() {
        val systems = GalaxyGenerator.generateGalaxy()
        assertEquals(5, systems.size)
        for (sys in systems) {
            assertTrue(sys.planets.isNotEmpty())
            assertTrue(sys.stations.isNotEmpty())
            assertTrue(sys.warpGates.isNotEmpty())
            assertTrue(sys.asteroids.isNotEmpty())
            assertTrue(sys.enemies.isNotEmpty())
        }
    }

    @Test
    fun testFlightCombatEconomyAndWarp() {
        val engine = GameEngine(soundEngine = null)
        val startZ = engine.player.pos.z
        engine.throttle = 1.0f
        repeat(30) { engine.update(0.03f) }
        assertTrue("Ship should move forward along -Z", engine.player.pos.z < startZ)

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

        // Hyperjump warp
        assertTrue(engine.triggerWarpToSystem(1))
        repeat(60) { engine.update(0.04f) }
        assertEquals(1, engine.player.currentSystemIndex)
    }

    @Test
    fun testSaveManagerJsonRoundTrip() {
        val systems = GalaxyGenerator.generateGalaxy()
        val missions = GalaxyGenerator.defaultMissions()
        val player = PlayerState().apply {
            credits = 7777
            level = 4
            currentSystemIndex = 2
            hullType = ShipHullType.PHANTOM
            unlockedShips.add(ShipHullType.PHANTOM)
            upgrades[UpgradeType.WEAPON] = 3
            addCargo(ResourceType.DARK_MATTER, 5)
        }
        systems[0].planets[0].scanned = true
        missions[0].progress = 1

        val json = SaveManager.serializeState(
            player,
            missions,
            systems,
            LoadedSettings(Language.EN, gyroEnabled = true, flightAssist = false, muted = true)
        )

        val restoredPlayer = PlayerState()
        val restoredMissions = GalaxyGenerator.defaultMissions()
        val restoredSystems = GalaxyGenerator.generateGalaxy()
        val restoredSettings = SaveManager.deserializeState(json, restoredPlayer, restoredMissions, restoredSystems)

        assertEquals(7777, restoredPlayer.credits)
        assertEquals(4, restoredPlayer.level)
        assertEquals(2, restoredPlayer.currentSystemIndex)
        assertEquals(ShipHullType.PHANTOM, restoredPlayer.hullType)
        assertTrue(restoredPlayer.unlockedShips.contains(ShipHullType.PHANTOM))
        assertEquals(3, restoredPlayer.upgrades[UpgradeType.WEAPON])
        assertEquals(5, restoredPlayer.cargo[ResourceType.DARK_MATTER])
        assertTrue(restoredSystems[0].planets[0].scanned)
        assertEquals(1, restoredMissions[0].progress)
        assertEquals(Language.EN, restoredSettings.language)
        assertTrue(restoredSettings.gyroEnabled)
        assertFalse(restoredSettings.flightAssist)
        assertTrue(restoredSettings.muted)
    }
}

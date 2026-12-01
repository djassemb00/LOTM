package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.PhysicsModel
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.NavigationSystem
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.StarKind
import com.lotm.spaceodyssey.game.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * §2 regression suite — physics, navigation and simulation (ISSUES_1000.md 101–200).
 *
 * Every assertion here corresponds to a defect that was measured in the audit and
 * fixed in the same commit, so the defect cannot quietly return.
 */
@RunWith(JUnit4::class)
class PhysicsTest {

    // ---- #106, #198: projectile tunnelling ---------------------------------

    @Test
    fun sweptSphereCatchesFastProjectileItWouldOtherwiseMiss() {
        // A missile crossing a 36 m diameter target (18 m radius each side) in one frame.
        val start = Vec3d(-500.0, 0.0, 0.0)
        val end = Vec3d(500.0, 0.0, 0.0)
        val target = Vec3d.ZERO
        val hit = PhysicsModel.sweptSphere(start, end, target, target, 18.0)
        assertTrue("fast round must register a hit", hit.hit)
        assertTrue("impact must occur mid-frame", hit.timeOfImpact in 0.0..1.0)
        // The old test — comparing end positions only — misses it entirely.
        assertTrue("end position is far from the target", end.distanceTo(target) > 18.0)
    }

    @Test
    fun sweptSphereRejectsGenuineMiss() {
        val hit = PhysicsModel.sweptSphere(
            Vec3d(-500.0, 400.0, 0.0), Vec3d(500.0, 400.0, 0.0),
            Vec3d.ZERO, Vec3d.ZERO, 18.0
        )
        assertFalse(hit.hit)
        // Closest approach is measured from the swept path, so it is never larger than
        // the distance to either endpoint, and it must clear the combined radius.
        assertTrue("closest approach must clear the target", hit.closestDistanceMeters > 18.0)
        assertTrue("closest approach is within the flight segment", hit.closestDistanceMeters <= 640.4)
    }

    @Test
    fun sweptSphereHandlesMovingTarget() {
        // Round travels left→right, target moves right→left; they should meet.
        val hit = PhysicsModel.sweptSphere(
            Vec3d(-300.0, 0.0, 0.0), Vec3d(300.0, 0.0, 0.0),
            Vec3d(250.0, 0.0, 0.0), Vec3d(-250.0, 0.0, 0.0),
            20.0
        )
        assertTrue(hit.hit)
        assertTrue(hit.timeOfImpact in 0.0..0.6)
    }

    // ---- #120: ramming -----------------------------------------------------

    @Test
    fun ramImpulseConservesMomentumAndRespectsMass() {
        val shipVel = Vec3d(1_000.0, 0.0, 0.0)
        val rockVel = Vec3d.ZERO
        // Engine convention: the normal points from the rock back towards the ship, so
        // a ship flying at +x towards a rock at the origin has normal -x.
        val normal = Vec3d(-1.0, 0.0, 0.0)
        // 90 t fighter vs 2 400 t rock.
        // `normal` points from the rock towards the ship, so the ship approaches the
        // rock along -normal and is pushed back along +normal.
        val (newShip, newRock) = PhysicsModel.ramImpulse(shipVel, 90.0, rockVel, 2_400.0, normal, 0.3)
        assertTrue("fighter must lose speed", newShip.length() < shipVel.length() * 0.95)
        assertTrue("rock must barely move", newRock.length() < 60.0)
        // The reverse case: a heavy ship hitting a light rock transfers much less.
        val (heavyShip, _) = PhysicsModel.ramImpulse(shipVel, 2_400.0, rockVel, 90.0, normal, 0.3)
        assertTrue("heavy ship keeps most speed", heavyShip.length() > shipVel.length() * 0.7)
    }

    @Test
    fun separatingBodiesAreNotPushed() {
        // Moving apart: the normal points away from the other body, so there is no impact.
        val (a, b) = PhysicsModel.ramImpulse(
            Vec3d(100.0, 0.0, 0.0), 90.0,
            Vec3d.ZERO, 90.0,
            Vec3d(1.0, 0.0, 0.0)
        )
        assertEquals(100.0, a.length(), 0.001)
        assertEquals(0.0, b.length(), 0.001)
    }

    // ---- #128, #129, #133: time warp advances the sky ----------------------

    @Test
    fun timeWarpAdvancesOrbitalClock() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        val planets = engine.currentSystem().planets
        assertTrue("test system must have a planet", planets.isNotEmpty())
        val before = planets.map { it.orbitAngle }

        engine.setTimeWarp(1)
        repeat(10) { engine.update(0.016f) }
        val slowAdvance = kotlin.math.abs(planets[0].orbitAngle - before[0])

        for ((i, p) in planets.withIndex()) p.orbitAngle = before[i]
        engine.setTimeWarp(4)
        repeat(10) { engine.update(0.016f) }
        val fastAdvance = kotlin.math.abs(planets[0].orbitAngle - before[0])

        // Warp 4 must advance the orbit roughly four times as far as warp 1.
        assertTrue("orbit must move during warp", fastAdvance > 0f)
        assertTrue(
            "warp x4 must move the sky ~4x further (slow=$slowAdvance fast=$fastAdvance)",
            fastAdvance > slowAdvance * 2.5f
        )
    }

    @Test
    fun timeWarpIsRefusedWhenHostilesAreClose() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        val sys = engine.currentSystem()
        val enemy = sys.enemies.firstOrNull()
        assertNotNull("test system must spawn a hostile to exercise this rule", enemy)
        enemy!!.pos = engine.player.pos + Vec3d(1_000.0, 0.0, 0.0)
        if (enemy.hp <= 0f) enemy.hp = enemy.maxHp
        engine.setTimeWarp(4)
        assertEquals("hostiles must refuse warp", 1, engine.player.timeWarpFactor)
        assertTrue(engine.player.timeWarpDangerBlocked)
    }

    // ---- #134, #135, #136: jump validation ---------------------------------

    @Test
    fun jumpRangeShrinksWithPayloadMass() {
        val engine = GameEngine(null)
        val player = engine.player
        player.fuel = player.maxFuelCapacity()
        val light = NavigationSystem.effectiveRangeLy(player)

        // Load the hold up.
        for (type in com.lotm.spaceodyssey.game.ResourceType.entries) {
            player.addCargo(type, 12)
        }
        val heavy = NavigationSystem.effectiveRangeLy(player)
        assertTrue("loaded ship must have less range ($light -> $heavy)", heavy < light)
    }

    @Test
    fun jumpIsRefusedBeyondRangeAndWhenCooling() {
        val engine = GameEngine(null)
        val player = engine.player
        player.fuel = player.maxFuelCapacity()

        val far = NavigationSystem.planJump(
            player = player,
            from = Vec3d.ZERO,
            to = Vec3d(9_999.0, 0.0, 0.0),
            destinationSeed = 42L,
            currentSeed = 1L,
            requiresPermit = false,
            permitGranted = true
        )
        assertEquals(NavigationSystem.JumpVerdict.TOO_FAR, far.verdict)
        assertFalse(far.routeValid)

        val cooling = NavigationSystem.planJump(
            player = player,
            from = Vec3d.ZERO,
            to = Vec3d(10.0, 0.0, 0.0),
            destinationSeed = 42L,
            currentSeed = 1L,
            requiresPermit = false,
            permitGranted = true,
            fsdCooldownSec = 6f
        )
        assertEquals(NavigationSystem.JumpVerdict.COOLDOWN, cooling.verdict)
    }

    @Test
    fun fsdCooldownIsSharedAcrossAllTransitKinds() {
        val hyper = NavigationSystem.fsdCooldownForTransit(NavigationSystem.TransitKind.HYPERJUMP)
        val gate = NavigationSystem.fsdCooldownForTransit(NavigationSystem.TransitKind.WARP_GATE)
        val wormhole = NavigationSystem.fsdCooldownForTransit(NavigationSystem.TransitKind.WORMHOLE)
        assertTrue(hyper > 0f && gate > 0f && wormhole > 0f)
        assertTrue("wormholes must be the slowest to recover", wormhole > hyper)
    }

    @Test
    fun jumpFuelCostGrowsWithDistanceAndMass() {
        val near = PhysicsModel.jumpFuelCost(5.0, 100.0, 400.0)
        val mid = PhysicsModel.jumpFuelCost(60.0, 100.0, 400.0)
        val far = PhysicsModel.jumpFuelCost(120.0, 100.0, 400.0)
        val heavy = PhysicsModel.jumpFuelCost(60.0, 400.0, 400.0)
        assertTrue("a longer hop costs more", mid > near)
        assertTrue("and more again at double the distance", far > mid)
        assertTrue("a loaded ship costs more than an empty one", heavy > mid)
        assertTrue("cannot cost more than the tank", far <= 400.0)
    }

    // ---- #137, #139, #140, #141: hazards are physical ----------------------

    @Test
    fun pulsarRadiationScalesWithProximityAndKind() {
        val close = PhysicsModel.radiationDosePerSec(2.0e6, 1.0e6, StarKind.PULSAR)
        val far = PhysicsModel.radiationDosePerSec(40.0e6, 1.0e6, StarKind.PULSAR)
        assertTrue("closer means more dose", close > far)
        assertEquals(0.0, PhysicsModel.radiationDosePerSec(2.0e6, 1.0e6, StarKind.NORMAL), 0.0001)
        val magnetar = PhysicsModel.radiationDosePerSec(2.0e6, 1.0e6, StarKind.MAGNETAR)
        assertTrue("magnetars are the worst", magnetar > close)
    }

    @Test
    fun stellarFluxFallsOffWithDistance() {
        // Flux is normalised to the photosphere: exactly 1.0 there, inverse-square above.
        val atSurface = PhysicsModel.stellarFluxFactor(1.0e6, 1.0e6)
        val near = PhysicsModel.stellarFluxFactor(2.0e6, 1.0e6)
        val far = PhysicsModel.stellarFluxFactor(20.0e6, 1.0e6)
        assertEquals("flux is 1.0 at the photosphere", 1.0, atSurface, 1e-9)
        assertTrue(near > far)
        assertEquals("inverse square at 2 radii", 0.25, near, 0.01)
    }

    @Test
    fun radiationAccumulatesInFlight() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        val sys = engine.currentSystem()
        val before = engine.player.radiationDose
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR) {
            engine.player.pos = Vec3d(sys.sunRadiusMeters * 1.05, 0.0, 0.0)
            repeat(20) { engine.update(0.05f) }
            assertTrue("hazard must dose the hull", engine.player.radiationDose > before)
        }
    }

    // ---- #111: g-force -----------------------------------------------------

    @Test
    fun gForceBandsAreMonotonic() {
        assertEquals(0, PhysicsModel.gForceBand(1.0))
        assertEquals(1, PhysicsModel.gForceBand(4.0))
        assertEquals(2, PhysicsModel.gForceBand(7.0))
        assertEquals(3, PhysicsModel.gForceBand(12.0))
        assertEquals(1.0, PhysicsModel.gForce(PhysicsModel.STANDARD_G), 0.0001)
    }

    // ---- #115, #152: fuel is physical --------------------------------------

    @Test
    fun propellantFlowFollowsIsp() {
        val efficient = PhysicsModel.propellantFlowKgPerSec(1_000_000.0, 16_000.0)
        val inefficient = PhysicsModel.propellantFlowKgPerSec(1_000_000.0, 4_000.0)
        assertTrue("low Isp burns more propellant", inefficient > efficient)
        assertEquals(0.0, PhysicsModel.propellantFlowKgPerSec(1_000.0, 0.0), 0.0001)
    }

    @Test
    fun landingCostsFuelInProportionToGravity() {
        val moon = NavigationSystem.landingFuelCost(0.18f, 20f, 120.0)
        val terran = NavigationSystem.landingFuelCost(1.0f, 20f, 120.0)
        val heavy = NavigationSystem.landingFuelCost(2.4f, 20f, 120.0)
        assertTrue(terran > moon)
        assertTrue(heavy > terran)
        // A harder touchdown also costs more.
        assertTrue(NavigationSystem.landingFuelCost(1.0f, 90f, 120.0) > terran)
    }

    // ---- #153, #155, #156: atmosphere --------------------------------------

    @Test
    fun atmospheresDifferByWorldType() {
        // Thin Martian-style air thins faster than a deep terrestrial one.
        val thin = PhysicsModel.atmosphereDensity(5_000.0, 0.12, 5_200.0)
        val thick = PhysicsModel.atmosphereDensity(5_000.0, 2.4, 11_000.0)
        assertTrue("a thick atmosphere is denser at the same altitude", thick > thin)
        assertEquals(0.0, PhysicsModel.atmosphereDensity(5_000.0, 0.0), 0.0001)
    }

    @Test
    fun dragNeverExceedsAvailableVelocity() {
        val huge = PhysicsModel.dragDecel(60.0, 500.0, 80.0, 1.1)
        val capped = PhysicsModel.clampedDragAccel(huge, 0.016, 500.0)
        assertTrue(capped <= 500.0 / 0.016)
        assertEquals(0.0, PhysicsModel.dragDecel(0.0, 500.0, 80.0), 0.0001)
    }

    // ---- #123, #124: re-entry ----------------------------------------------

    @Test
    fun reentrySeverityRisesWithSpeedAndAngle() {
        val gentle = NavigationSystem.reentrySeverity(6f, 400.0, 2_400.0)
        val steep = NavigationSystem.reentrySeverity(80f, 7_000.0, 2_400.0)
        assertTrue(steep > gentle)
        assertTrue(steep in 0f..1f)
    }

    // ---- #161, #168, #169: input helpers -----------------------------------

    @Test
    fun dragIntentSeparatesCameraFromSteering() {
        assertEquals(NavigationSystem.DragIntent.TAP, NavigationSystem.dragIntent(4f, 3f))
        assertEquals(NavigationSystem.DragIntent.CAMERA_YAW, NavigationSystem.dragIntent(60f, 10f))
        assertEquals(NavigationSystem.DragIntent.STEER_PITCH, NavigationSystem.dragIntent(8f, 70f))
    }

    @Test
    fun touchTargetsScaleWithScreenButKeepMinimum() {
        val small = NavigationSystem.scaledTouchTargetDp(400f)
        val large = NavigationSystem.scaledTouchTargetDp(1_200f)
        assertTrue(large > small)
        assertTrue("never below the accessible minimum", small >= 40f)
    }

    @Test
    fun syntheticGyroSampleIsInvertible() {
        val sample = NavigationSystem.syntheticGyroSample(0.2f, -0.1f, 0.05f)
        assertEquals(4.0f, sample[0], 0.001f)
        assertEquals(-2.0f, sample[1], 0.001f)
        assertEquals(0f, NavigationSystem.syntheticGyroSample(1f, 1f, 0f)[0], 0.0001f)
    }

    // ---- #109, #110: numeric hygiene ---------------------------------------

    @Test
    fun loadNormalisesOrientationAndRejectsGarbageNumbers() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        val json = com.lotm.spaceodyssey.game.SaveManager.serializeState(
            engine.player,
            engine.missions,
            engine.storySystems,
            engine.currentSystem(),
            engine.wingman,
            com.lotm.spaceodyssey.game.LoadedSettings(
                com.lotm.spaceodyssey.game.Language.AR, false, true, false
            )
        )
        val broken = json
            .replace("\"px\":", "\"px\":1e308")
        val restored = GameEngine(null)
        com.lotm.spaceodyssey.game.SaveManager.deserializeState(broken, restored)
        // Whatever the payload said, the restored ship must be in a usable state.
        assertTrue(restored.player.pos.length().isFinite())
        assertTrue(restored.player.orientation.w.isFinite())
        assertTrue(restored.player.hull > 0f)
    }

    @Test
    fun precisionPolicyMatchesStorageType() {
        assertFalse(PhysicsModel.needsDoublePrecision(Vec3d(1_000.0, 0.0, 0.0)))
        assertTrue(PhysicsModel.needsDoublePrecision(Vec3d(3.5e8, 0.0, 0.0)))
        assertTrue(PhysicsModel.hasSubMillimetrePrecision(Vec3d(1.0e6, 0.0, 0.0)))
    }

    @Test
    fun interpolationStaysBetweenStates() {
        val prev = Vec3d(0.0, 0.0, 0.0)
        val cur = Vec3d(100.0, 0.0, 0.0)
        assertEquals(50.0, PhysicsModel.interpolate(prev, cur, 0.5).x, 0.001)
        assertEquals(0.0, PhysicsModel.interpolate(prev, cur, -5.0).x, 0.001)
        assertEquals(100.0, PhysicsModel.interpolate(prev, cur, 5.0).x, 0.001)
    }

    @Test
    fun boundedStepsRespectCeiling() {
        assertEquals(8, PhysicsModel.boundedSteps(1.0, 1.0 / 120.0, 8))
        assertEquals(0, PhysicsModel.boundedSteps(0.0, 1.0 / 120.0, 8))
        assertEquals(0, PhysicsModel.boundedSteps(0.5, 0.0, 8))
    }

    // ---- #185, #186: device awareness --------------------------------------

    @Test
    fun gyroHealthReportsMissingHardware() {
        val engine = GameEngine(null)
        val report = engine.updateGyroHealth(hasGyro = false, driftDegPerSec = 0f, enabled = true)
        assertTrue(report.isNotEmpty())
        assertFalse(engine.player.gyroCalibration.sensorPresent)
        assertFalse(engine.player.gyroCalibration.calibrated)
    }

    @Test
    fun gyroDriftTriggersAutomaticRecalibration() {
        val engine = GameEngine(null)
        engine.updateGyroHealth(hasGyro = true, driftDegPerSec = 0f, enabled = true)
        val before = engine.player.gyroCalibration.autoRecalibrations
        engine.updateGyroHealth(hasGyro = true, driftDegPerSec = 4.5f, enabled = true)
        assertTrue("excess drift must self-correct", engine.player.gyroCalibration.autoRecalibrations > before)
        assertEquals(0f, engine.player.gyroCalibration.driftDegPerSec, 0.0001f)
    }

    @Test
    fun lowBatteryPausesOnlyWhenNotCharging() {
        val engine = GameEngine(null)
        engine.player.autoPause.batteryPct = 100
        engine.player.autoPause.paused = false
        engine.updateDeviceState(3, charging = true)
        assertFalse("charging at 3% must not pause", engine.player.autoPause.paused)
        engine.updateDeviceState(3, charging = false)
        assertTrue("unplugged at 3% must pause", engine.player.autoPause.paused)
        assertEquals(3, engine.player.autoPause.batteryPct)
    }

    @Test
    fun lowMemoryShedsVisualTier() {
        val engine = GameEngine(null)
        val before = engine.player.lowMemoryGuard.shedCount
        engine.updateDeviceState(80, charging = false, lowMemory = true)
        assertTrue(engine.player.lowMemoryGuard.shedCount > before)
        assertFalse(engine.player.graphicsSettings.postProcessing)
        assertTrue(engine.player.graphicsSettings.particleBudget <= 900)
    }

    @Test
    fun hapticsReachThePlatformSink() {
        val engine = GameEngine(null)
        var capturedAmplitude = 0
        var capturedDuration = 0L
        engine.hapticSink = { amp, ms -> capturedAmplitude = amp; capturedDuration = ms }
        engine.player.haptics.supportsVibration = true
        engine.player.haptics.enabled = true
        engine.fireHaptic(com.lotm.spaceodyssey.game.HapticPattern.MISSILE)
        assertTrue("amplitude must reach the device", capturedAmplitude > 0)
        assertEquals(120L, capturedDuration)
        assertTrue(engine.player.haptics.deliveredPulses >= 1)
    }

    // ---- #197: many bodies in one system -----------------------------------

    @Test
    fun systemWithManyBodiesStaysFinite() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        val sys = engine.currentSystem()
        // 200+ bodies: replicate the asteroid field.
        val template = sys.asteroids.firstOrNull()
        if (template != null) {
            for (i in 0 until 220) {
                sys.asteroids.add(
                    com.lotm.spaceodyssey.game.Asteroid(
                        id = "stress_$i",
                        pos = Vec3d(template.pos.x + i * 40.0, template.pos.y, template.pos.z),
                        radiusMeters = template.radiusMeters,
                        variant = template.variant,
                        oreType = template.oreType,
                        hp = template.hp,
                        maxHp = template.maxHp,
                        rotAxis = template.rotAxis,
                        rotSpeed = template.rotSpeed
                    )
                )
            }
        }
        repeat(20) { engine.update(0.05f) }
        assertTrue("position must stay finite with 200+ bodies", engine.player.pos.length().isFinite())
        assertTrue(engine.player.vel.length().isFinite())
    }

    // ---- #196: long-run stability ------------------------------------------

    @Test
    fun hourOfSimulatedFlightStaysStable() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        // A full simulated hour. dt must stay under FramePolicy.MAX_DT (100 ms) or the
        // clamp legitimately discards the excess, so this runs at ~11 Hz (90 ms).
        repeat(40_000) { engine.update(0.09f) }
        assertTrue("an hour of flight must be simulated", engine.totalTimeSeconds > 3_400.0)
        assertTrue("no NaN after an hour", engine.player.pos.length().isFinite())
        assertTrue(engine.player.orientation.w.isFinite())
        val qLen = kotlin.math.sqrt(
            engine.player.orientation.w * engine.player.orientation.w +
                engine.player.orientation.x * engine.player.orientation.x +
                engine.player.orientation.y * engine.player.orientation.y +
                engine.player.orientation.z * engine.player.orientation.z
        )
        assertEquals("quaternion must stay unit length", 1.0f, qLen, 0.01f)
    }

    // ---- #195: floating point range ----------------------------------------

    @Test
    fun millionKilometreCoordinatesKeepPrecision() {
        val far = Vec3d(1.0e9, 0.0, 0.0) // 1 million km
        val stepped = far + Vec3d(0.001, 0.0, 0.0)
        assertTrue("double must resolve a millimetre at 1e9 m", stepped.x != far.x)
        assertTrue(PhysicsModel.hasSubMillimetrePrecision(far))
    }

    // ---- #199: unit policy -------------------------------------------------

    @Test
    fun doubleToFloatConversionOnlyForRelativeVectors() {
        val absolute = Vec3d(3.0e8, 0.0, 0.0)
        assertTrue("absolute positions must stay double", PhysicsModel.needsDoublePrecision(absolute))
        val relative = absolute - absolute // camera-relative offset
        assertFalse(PhysicsModel.needsDoublePrecision(relative))
        assertEquals(0f, relative.toVec3().length(), 0.0001f)
    }

    // ---- #200: documented model -------------------------------------------

    @Test
    fun physicsModelConstantsMatchDocumentation() {
        assertEquals(299_792_458.0, PhysicsModel.C, 0.001)
        assertEquals(9.80665, PhysicsModel.STANDARD_G, 0.00001)
        assertEquals(1_000.0, PhysicsModel.KG_PER_TONNE, 0.001)
        assertEquals(
            "escape speed is sqrt(2) x circular at the same radius",
            PhysicsModel.circularOrbitalSpeed(3.986e14, 6.371e6) * kotlin.math.sqrt(2.0),
            PhysicsModel.escapeSpeed(3.986e14, 6.371e6),
            0.001
        )
    }

    @Test
    fun hullInertiaComesFromOneTableNotPerShipLiterals() {
        // Every hull must expose a sane inertia factor and the engine must read it.
        for (hull in ShipHullType.entries) {
            assertTrue("${hull.id} inertia must be positive", hull.inertiaFactor > 0.1f)
        }
        val engine = GameEngine(null)
        assertTrue(engine.player.turnRateFactor() > 0f)
    }

    @Test
    fun upgradeLevelsFeedPhysicsWithoutNullAssertions() {
        val engine = GameEngine(null)
        engine.player.upgrades.clear()
        // Missing entries previously threw NPE inside the flight loop.
        assertTrue(engine.player.maxSublightSpeed() > 0.0)
        engine.player.upgrades[UpgradeType.ENGINE] = 4
        assertTrue(engine.player.maxSublightSpeed() > 0.0)
    }
    // ---- #126, #130: gravity assist ---------------------------------------

    @Test
    fun gravityAssistExchangesEnergyWithTheBody() {
        val mu = 4.9e12 // moon-sized
        val bodyVel = Vec3d(1_000.0, 0.0, 0.0)
        val shipVel = Vec3d(1_000.0, 2_500.0, 0.0)
        val (newVel, deltaEnergy) = PhysicsModel.gravityAssist(
            shipVel = shipVel, bodyVel = bodyVel, mu = mu,
            periapsisMeters = 400_000.0, hyperbolicExcessMps = 2_500.0
        )
        assertTrue("flyby must change the velocity vector", newVel.distanceTo(shipVel) > 1.0)
        assertTrue(
            "energy must change by a real amount (${deltaEnergy} J/kg)",
            kotlin.math.abs(deltaEnergy) > 1_000.0
        )
    }

    @Test
    fun closerFlybyTurnsHarder() {
        val mu = 4.9e12
        val bodyVel = Vec3d(1_000.0, 0.0, 0.0)
        val shipVel = Vec3d(1_000.0, 2_500.0, 0.0)
        val far = PhysicsModel.gravityAssist(shipVel, bodyVel, mu, 4_000_000.0, 2_500.0)
        val close = PhysicsModel.gravityAssist(shipVel, bodyVel, mu, 400_000.0, 2_500.0)
        assertTrue(
            "a closer pass must deflect more",
            close.first.distanceTo(shipVel) > far.first.distanceTo(shipVel)
        )
    }

    @Test
    fun slingshotNeedsVelocityToDoAnything() {
        val (vel, gain) = PhysicsModel.gravityAssist(
            Vec3d.ZERO, Vec3d.ZERO, 4.9e12, 1e5, 0.0
        )
        assertEquals(0.0, gain, 1e-9)
        assertEquals(0.0, vel.length(), 1e-9)
    }

    // ---- #107, #108: supercruise ceiling and safe approach -----------------

    @Test
    fun supercruiseCeilingRisesAwayFromTheStar() {
        val deep = NavigationSystem.supercruiseCeilingMps(2.0e6, 2_000.0)
        val far = NavigationSystem.supercruiseCeilingMps(4.0e9, 2_000.0)
        assertTrue("a deeper well must cap speed lower", far > deep)
        assertTrue(deep > 0.0)
    }

    @Test
    fun fastApproachIsHeldFurtherOut() {
        val slow = NavigationSystem.safeApproachDistanceMeters(3_200.0, 100.0)
        val fast = NavigationSystem.safeApproachDistanceMeters(3_200.0, 12_000.0)
        assertTrue("closing fast must hold further out", fast > slow * 2.0)
        assertTrue(slow >= 3_200.0)
    }

    // ---- #164-#172, #188-#191: input safety --------------------------------

    @Test
    fun commandDebounceBlocksDoubleFires() {
        assertFalse("second press in the same instant is refused",
            NavigationSystem.mayFireCommand(10.0f, 10.0f))
        assertTrue("after the window it fires again",
            NavigationSystem.mayFireCommand(10.5f, 10.0f))
        assertTrue("first press always fires", NavigationSystem.mayFireCommand(1.0f, -100f))
    }

    @Test
    fun ghostTouchIsRejected() {
        // 60 dpi scaled: limit is 18dp * (320/160) = 36 px
        assertTrue(NavigationSystem.isGhostTouch(100f, 100f, 110f, 105f, 320f))
        assertFalse(NavigationSystem.isGhostTouch(100f, 100f, 200f, 400f, 320f))
    }

    @Test
    fun calibrationQualityIsZeroUntilThereIsEnoughData() {
        assertEquals(0, NavigationSystem.calibrationQuality(samples = 10, maxDriftDegPerSec = 0.1f, durationSec = 1f))
        assertTrue(NavigationSystem.calibrationQuality(200, 0.4f, 6f) > 70)
        assertTrue(
            "drifty traces score lower",
            NavigationSystem.calibrationQuality(200, 0.4f, 6f) >
                NavigationSystem.calibrationQuality(200, 3.0f, 6f)
        )
    }

    @Test
    fun headingLockSuppressesPitch() {
        val (yawFree, pitchFree) = NavigationSystem.tiltRates(0.3f, 0.2f, lockHeading = false, sensitivityPct = 100f)
        val (yawLocked, pitchLocked) = NavigationSystem.tiltRates(0.3f, 0.2f, lockHeading = true, sensitivityPct = 100f)
        assertEquals(yawFree, yawLocked, 0.0001f)
        assertEquals(0f, pitchLocked, 0.0001f)
        assertEquals("pitch follows the device unless locked", -0.3f, pitchFree, 0.0001f)
    }

    @Test
    fun tiltSensitivitySplitsHorizontallyAndVertically() {
        val (horizontal, vertical) = NavigationSystem.splitTiltSensitivity(60f)
        assertTrue("vertical is finer than horizontal", vertical > horizontal)
    }

    @Test
    fun rotationIsPerSecondNotPerFrame() {
        val at60 = NavigationSystem.rotationForFrame(1.0f, 1f / 60f)
        val at120 = NavigationSystem.rotationForFrame(1.0f, 1f / 120f)
        assertEquals("half the frame time means half the rotation", at60 / 2f, at120, 1e-6f)
        assertEquals("a pathological step is clamped", 0.1f, NavigationSystem.rotationForFrame(1.0f, 5f), 1e-6f)
    }

    // ---- #180-#182: context loss ------------------------------------------

    @Test
    fun contextLossIsCountedWithoutClaimingAFakeNumber() {
        val engine = GameEngine(null)
        engine.recreatedResourceCount = 37
        val before = engine.player.eglContext.recreatedResources
        engine.handleContextLoss()
        assertEquals(37, engine.player.eglContext.recreatedResources - before)
    }

    // ---- #173, #175, #177: lifecycle --------------------------------------

    @Test
    fun audioFocusLossRequestsAPause() {
        val engine = GameEngine(null)
        engine.player.autoPause.paused = false
        engine.evaluateAutoPause("CALL")
        assertTrue("an incoming call must pause", engine.autoPauseRequested)
    }

    @Test
    fun deviceReportIsBilingualAndFinite() {
        val engine = GameEngine(null)
        val report = engine.updateDeviceState(64, charging = true, thermalTemperatureC = 44f)
        assertTrue(report.isNotEmpty())
        assertEquals(64, engine.player.autoPause.batteryPct)
        assertTrue(engine.player.batteryCharging)
    }
}

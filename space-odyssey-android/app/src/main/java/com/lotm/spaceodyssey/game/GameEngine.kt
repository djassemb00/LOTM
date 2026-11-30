package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.audio.SoundEngine
import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.Mat4
import com.lotm.spaceodyssey.engine.OrbitalMechanics
import com.lotm.spaceodyssey.engine.ParticleSystem
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.ScreenProjection
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameEngine(
    val soundEngine: SoundEngine? = null
) {
    val stateLock = Any()

    val storySystems: List<StarSystem> = GalaxyGenerator.generateGalaxy()
    private var activeSystem: StarSystem = storySystems[0]

    val player = PlayerState()
    val wingman = WingmanDrone()
    val missions: MutableList<Mission> = GalaxyGenerator.defaultMissions()
    val projectiles = ArrayList<Projectile>(128)
    val lootPods = ArrayList<LootPod>(64)
    val solarFlares = ArrayList<SolarFlareWave>(8)
    val meteorStreaks = ArrayList<MeteorStreak>(24)
    val debrisChunks = ArrayList<DebrisChunk>(32)
    val deployedProbes = ArrayList<DeployedProbe>(6)
    val shockwaves = ArrayList<ShockwaveRing>(8)
    val decoys = ArrayList<DecoyCountermeasure>(16)
    val highWakes = ArrayList<HighWakeAnomaly>(8)
    val deployedHazards = ArrayList<DeployedMineOrHazard>(16)
    val fighterDrone = ShipFighterDrone()
    val particles = ParticleSystem(540)

    var fleetCarrierPos: Vec3d = Vec3d(2_200.0, 220.0, -3_200.0)
    private var pointDefenseCooldown: Float = 0f
    private var stationTurretCooldown: Float = 0f
    private var ordnanceCooldown: Float = 0f
    private var noFireZoneActive: Boolean = false
    private var noFireViolationTimer: Float = 0f
    private var nebulaSensorDisruption: Boolean = false
    private var pirateRansomCredits: Int = 0
    private var hullLeakAccum: Float = 0f
    private var distressRescueTimer: Float = 0f
    private var borderWarTickTimer: Float = 42f
    private var stationGreetingSentForSeed: Long = -1L
    var festivalRaceActive: Boolean = false
    var festivalRaceTimer: Float = 0f
    var festivalCheckpointsHit: Int = 0

    // Settings & state
    var language: Language = Language.AR
    var cameraMode: CameraMode = CameraMode.CHASE
    var gyroEnabled: Boolean = false
    var flightAssist: Boolean = true
    var paused: Boolean = false

    // Real-time flight inputs (set by UI thread — Full 6-DoF!)
    @Volatile var stickX: Float = 0f
    @Volatile var stickY: Float = 0f
    @Volatile var strafeY: Float = 0f
    @Volatile var throttle: Float = 0.25f
    @Volatile var boostHeld: Boolean = false
    @Volatile var fireLaserHeld: Boolean = false
    @Volatile var mineScanHeld: Boolean = false

    @Volatile private var pendingYawDelta: Float = 0f
    @Volatile private var pendingPitchDelta: Float = 0f
    @Volatile private var pendingRollDelta: Float = 0f
    private var rcsEmitAccum: Float = 0f
    private var slingshotBannerCooldown: Float = 0f
    private var lastEnemyAccelUpdate: Float = 0f

    // Combat / Mining / Nav / Warp runtime state
    var lockedTargetId: String? = null
    var miningBeamTarget: Vec3d? = null
    var miningBeamProgress: Float = 0f
    var warpTimer: Float = 0f
    private var pendingWarpSummary: StarSummary? = null
    var totalTime: Float = 0f

    // Section 3: Planetary Surface & Atmospheric Simulation State
    var activeSurface: PlanetSurfaceState? = null
    private val surfaceCache = HashMap<String, PlanetSurfaceState>()
    private var surfaceLastTrackPos: Vec3 = Vec3.ZERO
    private var surfaceWeatherAccum: Float = 0f
    private var surfaceMiningTarget: Vec3? = null

    private var statusBanner: String? = null
    private var statusBannerTimer: Float = 0f
    private var thrusterEmitAccum: Float = 0f
    private var dustEmitAccum: Float = 0f
    private var solarFlareTimer: Float = 14f
    private var meteorStreakTimer: Float = 0.7f
    private var currentNebulaName: String? = null
    private var currentHazardWarning: String? = null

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
        player.visitedSeeds.add(activeSystem.seed)
        lastCameraPos = player.pos + Vec3d(0.0, 12.0, 42.0)
        wingman.pos = player.pos + Vec3d(120.0, 24.0, 45.0)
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
        player.visitedSeeds.add(sys.seed)
    }

    fun addLookDelta(yawRad: Float, pitchRad: Float, rollRad: Float = 0f) {
        pendingYawDelta += yawRad
        pendingPitchDelta += pitchRad
        pendingRollDelta += rollRad
        if (abs(yawRad) > 0.004f || abs(pitchRad) > 0.004f) {
            player.autopilotActive = false
        }
    }

    fun clearHeldInputs() {
        stickX = 0f
        stickY = 0f
        strafeY = 0f
        boostHeld = false
        fireLaserHeld = false
        mineScanHeld = false
        pendingYawDelta = 0f
        pendingPitchDelta = 0f
        pendingRollDelta = 0f
    }

    fun toggleFlightAssist() {
        synchronized(stateLock) {
            flightAssist = !flightAssist
            if (flightAssist) {
                player.angularVel = Vec3.ZERO
            }
            soundEngine?.playClick()
            showBanner(
                Localization.text(
                    language,
                    if (flightAssist) "مساعد الطيران: مفعّل (تخميد تلقائي)" else "مساعد الطيران: معطّل — فيزياء نيوتنية حرة!",
                    if (flightAssist) "Flight Assist: ON (Dampened)" else "Flight Assist: OFF — Pure Newtonian Inertia!"
                ),
                2.4f
            )
        }
    }

    fun triggerFuelPurge(): Boolean = synchronized(stateLock) {
        if (paused || warpTimer > 0f) return false
        if (player.fuelPurgeCooldown > 0f || player.fuel < 8f) return false
        player.fuel = (player.fuel - 8f).coerceAtLeast(0f)
        player.heat = (player.heat - 52f).coerceAtLeast(14f)
        player.fuelPurgeCooldown = 6.0f
        // Flare decoy breaks incoming enemy homing missile locks (#95)
        for (proj in projectiles) {
            if (!proj.isPlayer && proj.isMissile) {
                proj.life = proj.life.coerceAtMost(0.35f)
            }
        }
        val bwd = -player.orientation.forward()
        particles.emitFuelPurgeFlare(bwd * 14f, bwd)
        soundEngine?.playWarp()
        showBanner(
            Localization.text(
                language,
                "تفريغ الوقود المشتعل! تبريد فوري وتشتيت الصواريخ",
                "Ignited Fuel Purge! Rapid Cooling & Missile Decoy"
            ),
            2.4f
        )
        return true
    }

    fun launchStagingProbe(): Boolean = synchronized(stateLock) {
        if (paused || warpTimer > 0f || player.probeCooldown > 0f) return false
        player.probeCooldown = 8.0f
        val fwd = player.orientation.forwardDouble()
        deployedProbes.add(
            DeployedProbe(
                id = "probe_${totalTime.toInt()}_${deployedProbes.size}",
                pos = player.pos + fwd * 26.0,
                vel = player.vel + fwd * 4_500.0,
                orientation = player.orientation,
                life = 36f
            )
        )
        // Recoil impulse from probe stage separation (#99)
        val sepImpulse = 160.0 * (48.0 / player.totalMassTons()).coerceIn(0.4, 1.8)
        player.vel = player.vel - fwd * sepImpulse
        particles.emitRcsJet(-player.orientation.forward() * 12f, player.orientation.forward(), 6)
        soundEngine?.playMissile()
        showBanner(
            Localization.text(
                language,
                "تم فصل المسبار الاستطلاعي بنجاح!",
                "Staging Recon Probe Deployed!"
            ),
            2.2f
        )
        return true
    }

    fun showBanner(msg: String, duration: Float = 3.0f) {
        statusBanner = msg
        statusBannerTimer = duration
    }

    fun cyclePowerFocus() {
        synchronized(stateLock) {
            val all = PowerFocus.entries
            player.powerFocus = all[(player.powerFocus.ordinal + 1) % all.size]
            soundEngine?.playClick()
            showBanner(Localization.btnPowerFocus(language, player.powerFocus), 1.6f)
        }
    }

    fun toggleAutopilot() {
        synchronized(stateLock) {
            if (!player.autopilotActive) {
                if (lockedTargetId == null) {
                    val sys = currentSystem()
                    val fallback = sys.stations.firstOrNull()?.id ?: sys.planets.firstOrNull()?.id
                    lockedTargetId = fallback
                }
                if (lockedTargetId != null) {
                    player.autopilotActive = true
                    soundEngine?.playTargetLock()
                    showBanner(
                        Localization.text(language, "تم تفعيل الطيار الآلي نحو الهدف", "Autopilot Engaging Locked Target"),
                        2.0f
                    )
                }
            } else {
                player.autopilotActive = false
                soundEngine?.playClick()
            }
        }
    }

    fun toggleSupercruise() {
        synchronized(stateLock) {
            if (warpTimer > 0f) return
            player.supercruiseActive = !player.supercruiseActive
            if (player.supercruiseActive) {
                if (throttle < 0.35f) throttle = 0.72f
                soundEngine?.playSupercruise()
                showBanner(
                    Localization.text(language, "تم تفعيل محرك السرعة فوق الضوئية (FSD)", "Supercruise FSD Engaged"),
                    2.2f
                )
            } else {
                soundEngine?.playClick()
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
            soundEngine?.playTargetLock()
        }
    }

    fun resetNewGame() {
        synchronized(stateLock) {
            activeSystem = storySystems[0]
            player.pos = initialSpawnPos(activeSystem)
            player.vel = Vec3d.ZERO
            player.orientation = Quat.IDENTITY
            player.galPosLy = activeSystem.galPosLy
            player.currentSystemIndex = 0
            player.currentSystemSeed = activeSystem.seed
            player.supercruiseActive = false
            player.autopilotActive = false
            player.powerFocus = PowerFocus.BALANCED
            player.heat = 18f
            player.scoopingFuel = false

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

            // Reset Section 6 engineering/subsystems
            player.targetSubSystem = SubTargetSystem.HULL
            player.paintJob = ShipPaintJob.STANDARD
            player.thrusterColor = ThrusterColor.CYAN
            player.shieldClass = ShieldClass.STANDARD
            player.armorComposite = ArmorComposite.STANDARD
            player.weaponMountMode = WeaponMountMode.GIMBALLED
            player.fireGroup = FireGroup.GROUP_1
            player.silentRunning = false
            player.reactorOverclock = false
            player.cloakTimer = 0f
            player.cloakCooldown = 0f
            player.headlightsOn = true
            player.cargoScoopOpen = false
            player.pointDefenseActive = true
            player.autoDockingActive = false
            player.distressBeaconActive = false
            player.empHardeningLevel = 0
            player.interdictorDisruptorOwned = false
            player.fuelScoopFilterOwned = false
            player.coldThrustersOwned = false
            player.extraFuelTanksCount = 0
            player.shieldBoostersCount = 0
            player.fsdEngLevel = 0
            player.chaffCharges = 6
            player.flareCharges = 6
            player.chaffActiveTimer = 0f
            player.scbCharges = 3
            player.afmuCharges = 4
            player.limpetCharges = 4
            player.scannerPowered = true
            player.shieldsPowered = true
            player.weaponsPowered = true
            player.lifeSupportPowered = true
            player.canopyCracked = false
            player.canopyOxygenTimer = 120f
            player.emergencyBatteryActive = false
            player.hullStressPct = 0f
            player.fighterBayActive = false
            player.fleetCarrierOwned = false
            player.shipInsurancePaid = true
            player.escapePodCount = 0
            player.storedShips.clear()
            player.inShipInterior = false
            player.interiorRoomIdx = 0
            player.interiorWalkZ = 0f
            decoys.clear()
            highWakes.clear()
            deployedHazards.clear()
            fighterDrone.active = false

            player.equippedWeapon = WeaponType.PULSE_LASER
            player.equippedOrdnance = OrdnanceType.HOMING_MISSILE
            player.multiCannonAmmo = player.maxMultiCannonAmmo
            player.specialOrdnanceAmmo = 6
            player.notorietyLevel = 0
            player.playerBountyCredits = 0
            player.killStreak = 0
            player.killStreakTimer = 0f
            player.flipCooldown = 0f
            player.lastCritBannerTimer = 0f
            player.lastPirateDemandId = null
            player.stationUnderSiege = false
            player.fleetBattleActive = false
            ordnanceCooldown = 0f
            noFireZoneActive = false
            noFireViolationTimer = 0f
            nebulaSensorDisruption = false
            pirateRansomCredits = 0
            borderWarTickTimer = 42f
            stationGreetingSentForSeed = -1L
            festivalRaceActive = false
            festivalRaceTimer = 0f
            festivalCheckpointsHit = 0

            MajorFaction.entries.forEach { f ->
                player.factionReputation[f] = when (f) {
                    MajorFaction.TERRAN_ALLIANCE, MajorFaction.EXPLORERS_GUILD -> 20
                    MajorFaction.CORSAIR_CLANS, MajorFaction.ROGUE_AI_COLLECTIVE -> -35
                    MajorFaction.VOID_CULT -> -25
                    else -> 0
                }
                player.factionMilitaryRank[f] = 0
            }
            player.grantedPermits.clear()
            player.grantedPermits.add(MajorFaction.TERRAN_ALLIANCE)
            player.miningSyndicateMember = false
            player.explorersGuildRank = 1
            player.alienLexiconWords = 0
            player.guardianArtifactsCollected = 0
            player.unlockedHybridModules.clear()
            player.engineerOverdriveCount = 0
            player.shipManufacturerSponsor = null
            player.activeGalNetNews.clear()
            player.aceRelationshipScore = 0
            player.medicalPermit = false
            player.colonizationProgress = 0
            player.activeTraderDistressId = null
            player.hyperdictionCooldown = 25f
            player.hyperdictionTimer = 0f
            addGalNetNews(
                "افتتاح موسم التجارة والاستكشاف المجري",
                "Galactic Trade & Exploration Season Opens",
                "تحالف الأرض يرحب بالقادة في سوليس برايم وسط توتر حدودي في نواة الأثير وتفشّي وباء في فيغا.",
                "Terran Alliance welcomes pilots to Solis Prime amid Frontier Empire border clashes and a medical outbreak in Vega Frontier."
            )

            player.totalLyTraveled = 0.0
            player.visitedSeeds.clear()
            player.visitedSeeds.add(activeSystem.seed)
            player.planetsScannedCount = 0
            player.enemiesDefeatedCount = 0
            player.signalsRescuedCount = 0
            player.cometsHarvestedCount = 0
            player.wormholesTraversedCount = 0

            wingman.owned = false
            wingman.level = 1
            wingman.squadCount = 1
            wingman.command = WingmanCommand.DEFEND_PLAYER
            wingman.pos = player.pos + Vec3d(120.0, 24.0, 45.0)

            for (sys in storySystems) {
                for (p in sys.planets) {
                    p.scanned = false
                    p.anomalyHarvested = false
                    for (m in p.moons) m.scanned = false
                }
                for (b in sys.signalBeacons) b.salvaged = false
                for (c in sys.comets) c.scanned = false
            }
            missions.clear()
            missions.addAll(GalaxyGenerator.defaultMissions())
            projectiles.clear()
            lootPods.clear()
            solarFlares.clear()
            meteorStreaks.clear()
            debrisChunks.clear()
            deployedProbes.clear()
            shockwaves.clear()
            particles.clear()
            player.angularVel = Vec3.ZERO
            player.solarPanelsBroken = false
            player.fuelPurgeCooldown = 0f
            player.probeCooldown = 0f
            player.fsdSupercharge = 1.0f
            player.heatSinkCharges = 3
            player.heatSinkCooldown = 0f
            player.solarCollectorsActive = false
            player.eclipseShielded = false
            player.inExclusionZone = false
            player.radiationFluxWatts = 0.0
            player.pulsarBeamHit = false
            player.flightDomain = FlightDomain.SPACE
            player.surfacePlanetId = null
            player.roverDeployed = false
            player.landingGearDown = false
            player.oxygen = player.maxOxygen
            player.canyonRaceActive = false
            player.canyonRaceTimer = 0f
            player.canyonRingsCleared = 0
            activeSurface = null
            surfaceCache.clear()
            currentNebulaName = null
            currentHazardWarning = null
            lockedTargetId = null
            warpTimer = 0f
            pendingWarpSummary = null
            throttle = 0.25f
            showBanner(Localization.text(language, "بدأت رحلة جديدة في المجرة!", "New galaxy odyssey started!"))
        }
    }

    private fun resolveTargetPositionAndSafeDist(sys: StarSystem, targetId: String?): Pair<Vec3d, Double>? {
        if (targetId == null) return null
        sys.stations.firstOrNull { it.id == targetId }?.let { return it.pos to 3_200.0 }
        sys.warpGates.firstOrNull { it.id == targetId }?.let { return it.pos to 4_200.0 }
        sys.wormholes.firstOrNull { it.id == targetId }?.let { return it.pos to 4_500.0 }
        sys.lagrangePoints.firstOrNull { it.id == targetId }?.let { return it.pos to 4_000.0 }
        sys.comets.firstOrNull { it.id == targetId }?.let { return it.pos to (it.nucleusRadiusMeters * 2.5 + 3_500.0) }
        sys.signalBeacons.firstOrNull { it.id == targetId && !it.salvaged }?.let { return it.pos to 2_200.0 }
        sys.enemies.firstOrNull { it.id == targetId && it.alive }?.let { return it.pos to 2_500.0 }
        for (p in sys.planets) {
            if (p.id == targetId) return p.pos to (p.radiusMeters * 1.12 + 25_000.0)
            for (m in p.moons) {
                if (m.id == targetId) return m.pos to (m.radiusMeters * 1.18 + 18_000.0)
            }
        }
        return null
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
            if (player.fuelPurgeCooldown > 0f) player.fuelPurgeCooldown = (player.fuelPurgeCooldown - dt).coerceAtLeast(0f)
            if (player.probeCooldown > 0f) player.probeCooldown = (player.probeCooldown - dt).coerceAtLeast(0f)
            if (player.heatSinkCooldown > 0f) player.heatSinkCooldown = (player.heatSinkCooldown - dt).coerceAtLeast(0f)
            if (player.chaffActiveTimer > 0f) player.chaffActiveTimer = (player.chaffActiveTimer - dt).coerceAtLeast(0f)
            if (player.cloakTimer > 0f) {
                player.cloakTimer = (player.cloakTimer - dt).coerceAtLeast(0f)
                player.heat = (player.heat + dt * 5.2f).coerceAtMost(155f)
            }
            if (player.cloakCooldown > 0f) player.cloakCooldown = (player.cloakCooldown - dt).coerceAtLeast(0f)
            if (ordnanceCooldown > 0f) ordnanceCooldown = (ordnanceCooldown - dt).coerceAtLeast(0f)
            if (player.flipCooldown > 0f) player.flipCooldown = (player.flipCooldown - dt).coerceAtLeast(0f)
            if (player.lastCritBannerTimer > 0f) player.lastCritBannerTimer = (player.lastCritBannerTimer - dt).coerceAtLeast(0f)
            if (player.killStreakTimer > 0f) {
                player.killStreakTimer = (player.killStreakTimer - dt).coerceAtLeast(0f)
                if (player.killStreakTimer <= 0f) player.killStreak = 0
            }
            if (noFireViolationTimer > 0f) noFireViolationTimer = (noFireViolationTimer - dt).coerceAtLeast(0f)
            if (pointDefenseCooldown > 0f) pointDefenseCooldown = (pointDefenseCooldown - dt).coerceAtLeast(0f)
            if (stationTurretCooldown > 0f) stationTurretCooldown = (stationTurretCooldown - dt).coerceAtLeast(0f)
            if (slingshotBannerCooldown > 0f) slingshotBannerCooldown = (slingshotBannerCooldown - dt).coerceAtLeast(0f)
            if (player.hyperdictionCooldown > 0f) player.hyperdictionCooldown = (player.hyperdictionCooldown - dt).coerceAtLeast(0f)
            if (player.hyperdictionTimer > 0f) player.hyperdictionTimer = (player.hyperdictionTimer - dt).coerceAtLeast(0f)
            if (player.unlockedHybridModules.contains(AlienHybridModule.BIO_HULL_REGEN) && player.hull < player.maxHull()) {
                player.hull = (player.hull + dt * 1.8f).coerceAtMost(player.maxHull())
            }

            val sys = currentSystem()
            sys.pulsarBeamAngle += (if (sys.starKind == StarKind.MAGNETAR) 2.4f else 1.55f) * dt
            for (sail in sys.solarSails) {
                sail.orbitAngle += sail.orbitSpeed * dt
                sail.pos = Vec3d(cos(sail.orbitAngle) * sail.orbitRadiusMeters, 0.0, sin(sail.orbitAngle) * sail.orbitRadiusMeters)
            }

            // Companion star + Keplerian elliptical planets, moons, Lagrange points & comets
            sys.companionStar?.let { comp ->
                comp.orbitAngle += comp.orbitSpeed * dt
                comp.pos = Vec3d(cos(comp.orbitAngle) * comp.orbitRadiusMeters, 0.0, sin(comp.orbitAngle) * comp.orbitRadiusMeters)
            }
            for (p in sys.planets) {
                val eFactor = if (p.eccentricity > 0.01) {
                    val rRatio = (1.0 - p.eccentricity * p.eccentricity) / (1.0 + p.eccentricity * cos(p.orbitAngle)).coerceAtLeast(0.1)
                    (1.0 / (rRatio * rRatio)).coerceIn(0.4, 3.0)
                } else 1.0
                p.orbitAngle += p.orbitSpeed * eFactor * dt
                p.axialSpin += p.effectiveSpinSpeed() * dt
                p.pos = OrbitalMechanics.computeKeplerPosition(p.orbitRadiusMeters, p.eccentricity, p.orbitalInclination, p.orbitAngle)
                for (m in p.moons) {
                    m.orbitAngle += m.orbitSpeed * dt
                    m.pos = p.pos + OrbitalMechanics.computeKeplerPosition(m.orbitRadiusFromParentMeters, m.eccentricity, m.orbitalInclination, m.orbitAngle)
                }
            }
            if (sys.lagrangePoints.isNotEmpty() && sys.planets.isNotEmpty()) {
                val host = sys.planets.firstOrNull { it.id == sys.lagrangePoints[0].planetId } ?: sys.planets[0]
                val updated = OrbitalMechanics.computeLagrangePoints(sys.sunPos, host.pos, host.radiusMeters)
                for (i in sys.lagrangePoints.indices) {
                    if (i < updated.size) sys.lagrangePoints[i].pos = updated[i].second
                }
            }
            for (c in sys.comets) {
                val oldCometPos = c.pos
                c.orbitAngle += c.orbitSpeed * dt
                c.pos = GalaxyGenerator.computeCometPosition(c)
                if (!player.supercruiseActive && player.pos.distanceTo(oldCometPos) <= c.scanRangeMeters()) {
                    player.pos = player.pos + (c.pos - oldCometPos)
                }
            }
            for (st in sys.stations) st.spinAngle += 0.12f * dt
            for (wg in sys.warpGates) wg.spinAngle += 0.35f * dt
            for (sb in sys.signalBeacons) sb.spinAngle += 0.65f * dt
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                ast.rotAngle += ast.rotSpeed * dt
                if (ast.vel.lengthSq() > 0.01) {
                    ast.pos = ast.pos + ast.vel * dt.toDouble()
                    ast.vel = ast.vel * (1.0 - dt * 0.08)
                }
                if (ast.hitFlash > 0f) ast.hitFlash = (ast.hitFlash - dt * 5f).coerceAtLeast(0f)
            }

            updateCosmicPhenomena(dt, sys)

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

            if (player.flightDomain != FlightDomain.SPACE && activeSurface != null) {
                SurfaceSimulation.updateSurface(this, dt, sys, activeSurface!!)
                particles.update(dt)
                return
            }

            updatePlayerFlight(dt, sys)
            updateSection6Subsystems(dt, sys)
            updateSection7Systems(dt, sys)
            updateSection8Systems(dt, sys)
            updateWingman(dt, sys)
            updateProbesAndDebris(dt, sys)
            updateWeaponsAndMining(dt, sys)
            updateProjectiles(dt, sys)
            updateEnemies(dt, sys)
            updateLootPods(dt)
            particles.update(dt)
        }
    }

    private fun updateCosmicPhenomena(dt: Float, sys: StarSystem) {
        // 1. Expanding CME Solar Flare Shockwaves
        val flareIt = solarFlares.iterator()
        while (flareIt.hasNext()) {
            val f = flareIt.next()
            f.life -= dt
            f.radiusMeters += f.speedMps * dt
            if (f.life <= 0f) flareIt.remove()
        }
        solarFlareTimer -= dt
        val flareInterval = when (sys.starKind) {
            StarKind.MAGNETAR, StarKind.WOLF_RAYET, StarKind.QUASAR -> 9f
            StarKind.RED_SUPERGIANT, StarKind.PULSAR -> 13f
            StarKind.BLACK_HOLE -> 999f
            else -> 20f
        }
        if (solarFlareTimer <= 0f) {
            solarFlareTimer = flareInterval
            if (sys.starKind != StarKind.BLACK_HOLE) {
                solarFlares.add(
                    SolarFlareWave(
                        radiusMeters = sys.sunRadiusMeters * 1.2,
                        speedMps = AstronomicalUnits.AU_METERS * 0.08,
                        life = 8f,
                        maxLife = 8f,
                        color = sys.starEdgeColor
                    )
                )
            }
        }

        // 2. Ambient Shooting-Star Meteor Streaks across local space
        val meteorIt = meteorStreaks.iterator()
        while (meteorIt.hasNext()) {
            val m = meteorIt.next()
            m.life -= dt
            m.pos = m.pos + m.vel * dt.toDouble()
            if (m.life <= 0f) meteorIt.remove()
        }
        meteorStreakTimer -= dt
        if (meteorStreakTimer <= 0f) {
            meteorStreakTimer = 0.45f + Random.nextFloat() * 0.85f
            if (meteorStreaks.size < 16) {
                val angle = Random.nextDouble() * Math.PI * 2.0
                val dist = 9_000.0 + Random.nextDouble() * 32_000.0
                val start = player.pos + Vec3d(
                    cos(angle) * dist,
                    (Random.nextDouble() - 0.5) * 14_000.0,
                    sin(angle) * dist
                )
                val vDir = Vec3d(
                    Random.nextDouble() - 0.5,
                    (Random.nextDouble() - 0.5) * 0.35,
                    Random.nextDouble() - 0.5
                ).normalized()
                meteorStreaks.add(
                    MeteorStreak(
                        pos = start,
                        vel = vDir * (12_000.0 + Random.nextDouble() * 14_000.0),
                        life = 1.6f,
                        maxLife = 1.6f,
                        lengthMeters = 450f + Random.nextFloat() * 650f,
                        color = if (Random.nextBoolean()) Vec3(0.55f, 0.88f, 1.0f) else Vec3(1.0f, 0.78f, 0.45f)
                    )
                )
            }
        }

        // 3. Evaluate Local Nebula Clouds, Magnetar EMP, Planetary Radiation Belts,
        //    Aerobraking, Ring Dust, Roche Limit, Time Dilation & Signal Blackout
        currentNebulaName = null
        currentHazardWarning = null
        player.insideIonCloud = false
        player.radiationAlert = false
        player.aerobrakingActive = false
        player.ringDustDrag = false
        player.tidalStressAlert = false
        player.rocheLimitAlert = false
        player.signalBlackout = false
        val pDistSun = player.pos.length()
        player.coldBatteryPenalty = pDistSun > AstronomicalUnits.AU_METERS * 10.0

        // Shockwave ring expansion (#81, #82)
        val swIt = shockwaves.iterator()
        while (swIt.hasNext()) {
            val sw = swIt.next()
            sw.life -= dt
            sw.radiusMeters += sw.speedMps * dt
            if (sw.life <= 0f) swIt.remove()
        }

        // Ejected Solar Plasma Blobs (#235), Periodic Nova Explosions (#206, #226) & Gamma-Ray Bursts (#234)
        val blobIt = sys.plasmaBlobs.iterator()
        while (blobIt.hasNext()) {
            val blob = blobIt.next()
            blob.life -= dt
            blob.pos = blob.pos + blob.vel * dt.toDouble()
            if (blob.pos.distanceTo(player.pos) < blob.radiusMeters) {
                player.heat = (player.heat + dt * 28f).coerceAtMost(155f)
                if (player.shield > 0f) player.shield = (player.shield - dt * 16f).coerceAtLeast(0f)
                currentHazardWarning = Localization.text(
                    language,
                    "تحذير: اصطدام بكتلة بلازما شمسية مقذوفة!",
                    "PLASMA EJECTION IMPACT: High Thermal Surge!"
                )
            }
            if (blob.life <= 0f) blobIt.remove()
        }
        if (sys.starKind != StarKind.BLACK_HOLE && sys.starKind != StarKind.BLACK_DWARF && pDistSun < sys.sunRadiusMeters * 6.5) {
            if (sys.plasmaBlobs.size < 6 && Random.nextFloat() < dt * 0.45f) {
                val ejectDir = (player.pos.normalized() + Vec3d(Random.nextDouble(-0.3, 0.3), Random.nextDouble(-0.15, 0.15), Random.nextDouble(-0.3, 0.3))).normalized()
                sys.plasmaBlobs.add(
                    EjectedPlasmaBlob(
                        pos = ejectDir * (sys.sunRadiusMeters * 1.15),
                        vel = ejectDir * (sys.sunRadiusMeters * 0.48),
                        radiusMeters = sys.sunRadiusMeters * 0.32,
                        life = 14f
                    )
                )
            }
        }
        if (sys.novaThreatActive) {
            sys.novaBurstTimer -= dt
            if (sys.novaBurstTimer <= 0f) {
                sys.novaBurstTimer = 22f
                solarFlares.add(
                    SolarFlareWave(
                        radiusMeters = sys.sunRadiusMeters * 1.4,
                        speedMps = AstronomicalUnits.AU_METERS * 0.14,
                        life = 9f,
                        maxLife = 9f,
                        color = Vec3(1.0f, 0.45f, 0.92f)
                    )
                )
                showBanner(
                    Localization.text(
                        language,
                        "تحذير إخلاء فلكي: ثوران مستعر (Nova) يضرب القطاع!",
                        "ASTRONOMY ALERT: Nova Outburst Sweeping Sector!"
                    ),
                    3.4f
                )
            }
        }
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.QUASAR || sys.starKind == StarKind.MAGNETAR) {
            sys.gammaBurstTimer -= dt
            if (sys.gammaBurstTimer <= 0f) {
                sys.gammaBurstTimer = 28f
                shockwaves.add(
                    ShockwaveRing(
                        origin = sys.sunPos,
                        radiusMeters = sys.sunRadiusMeters * 1.5,
                        speedMps = AstronomicalUnits.AU_METERS * 0.18,
                        life = 7f,
                        maxLife = 7f,
                        color = Vec3(0.42f, 0.96f, 1.0f)
                    )
                )
                if (pDistSun < AstronomicalUnits.AU_METERS * 1.5) {
                    player.signalBlackout = true
                }
            }
        }

        // Pulsar / Magnetar / White Dwarf Lighthouse Jet Cone Supercharge (400%) & Ionization (#211, #212, #213)
        player.pulsarBeamHit = false
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR || sys.starKind == StarKind.WHITE_DWARF) {
            val dirFromSun = if (pDistSun > 10.0) (player.pos / pDistSun).toVec3() else Vec3.UP
            val coneAxis = Vec3(cos(sys.pulsarBeamAngle) * 0.35f, 0.92f, sin(sys.pulsarBeamAngle) * 0.35f).normalized()
            val coneAlign = abs(dirFromSun.dot(coneAxis))
            if (coneAlign > 0.86f && pDistSun < sys.sunRadiusMeters * 9.5) {
                if (pDistSun < sys.sunRadiusMeters * 2.5) {
                    // Direct inner core beam: shield ionization & nav collapse (#212)
                    player.pulsarBeamHit = true
                    player.signalBlackout = true
                    player.shield = (player.shield - dt * 24f).coerceAtLeast(0f)
                    currentHazardWarning = Localization.text(
                        language,
                        "خطر شعاع النجم النابض! تأيّن الدروع وتعطل الملاحة!",
                        "PULSAR CORE BEAM: Shield Ionized & Nav Jammed!"
                    )
                } else if (player.fsdSupercharge < 3.9f) {
                    // Outer jet gliding: FSD Supercharge to 400%! (#213)
                    player.fsdSupercharge = 4.0f
                    soundEngine?.playSupercharge()
                    showBanner(
                        Localization.text(
                            language,
                            "تم شحن محرك القفز الفائق FSD إلى 400% من مخروط النابض!",
                            "FSD SUPERCHARGED TO 400% via Neutron Jet Cone!"
                        ),
                        3.5f
                    )
                }
            }
        }

        // Stellar Exclusion Zone (#236), Radiation Flux Watts (#247), Solar Eclipse Shielding (#230) & Star Radio (#217, #250)
        val exclusionRadius = sys.sunRadiusMeters * 1.65 + 800_000.0
        player.inExclusionZone = pDistSun <= exclusionRadius
        val lumW = sys.luminositySolar.coerceAtLeast(0.01) * 1361.0
        val auDist = (pDistSun / AstronomicalUnits.AU_METERS).coerceAtLeast(0.04)
        player.radiationFluxWatts = lumW / (auDist * auDist)

        var eclipsed = false
        for (p in sys.planets) {
            val toSun = -player.pos
            val dSun = toSun.length()
            if (dSun > p.radiusMeters) {
                val sunDir = toSun / dSun
                val toPlanet = p.pos - player.pos
                val proj = toPlanet.dot(sunDir)
                if (proj > 0.0 && proj < dSun) {
                    val perp = (toPlanet - sunDir * proj).length()
                    if (perp < p.radiusMeters * 0.96) {
                        eclipsed = true
                        break
                    }
                }
            }
        }
        player.eclipseShielded = eclipsed

        player.starRadioTimer -= dt
        if (player.starRadioTimer <= 0f && (pDistSun < sys.sunRadiusMeters * 6.0 || sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.PULSAR)) {
            player.starRadioTimer = 3.2f
            soundEngine?.playStarRadioTone(
                sys.starRadioFreqHz,
                sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR
            )
        }

        nebulaSensorDisruption = false
        for (nc in sys.nebulaClouds) {
            if (player.pos.distanceTo(nc.pos) <= nc.radiusMeters) {
                currentNebulaName = Localization.text(language, nc.nameAr, nc.nameEn)
                nebulaSensorDisruption = true
                when (nc.kind) {
                    NebulaCloudKind.IONIZED, NebulaCloudKind.PULSAR_WIND -> {
                        player.insideIonCloud = true
                        if (player.shield < player.maxShield()) {
                            player.shield = (player.shield + dt * 5f).coerceAtMost(player.maxShield())
                        }
                        if (player.fuel < player.maxFuel) {
                            player.fuel = (player.fuel + dt * 2.2f).coerceAtMost(player.maxFuel)
                        }
                    }
                    NebulaCloudKind.MOLECULAR -> {
                        if (player.fuel < player.maxFuel) {
                            player.fuel = (player.fuel + dt * 1.8f).coerceAtMost(player.maxFuel)
                        }
                    }
                    NebulaCloudKind.DARK_DUST -> {
                        currentHazardWarning = Localization.text(
                            language,
                            "غبار جزيئي كثيف — انخفاض الرؤية البصرية",
                            "Dense Dark Dust Cloud — Low Visibility"
                        )
                    }
                }
                break
            }
        }

        // Magnetar / Quasar intense electromagnetic hazard near star + Signal Blackout (#92)
        if ((sys.starKind == StarKind.MAGNETAR || sys.starKind == StarKind.QUASAR) &&
            pDistSun < AstronomicalUnits.AU_METERS * 0.95
        ) {
            player.radiationAlert = true
            player.signalBlackout = pDistSun < AstronomicalUnits.AU_METERS * 0.45
            val shieldMit = if (player.powerFocus == PowerFocus.SYS) 0.4f else 1.0f
            player.heat = (player.heat + dt * 2.8f * shieldMit).coerceAtMost(155f)
            currentHazardWarning = Localization.text(
                language,
                if (sys.starKind == StarKind.MAGNETAR) "تحذير: مجال مغناطيسي قاتل (مغناطير)!" else "تحذير: إشعاع كوازار فائق الطاقة!",
                if (sys.starKind == StarKind.MAGNETAR) "HAZARD: Extreme Magnetar EMP Flux!" else "HAZARD: Intense Quasar Radiation!"
            )
        }

        // Planetary Radiation Belts, Aerobraking (#73), Planetary Rings Dust (#80, #90, #91) & Signal Blackout (#92)
        val anchorStation = sys.stations.firstOrNull()
        for (p in sys.planets) {
            val deltaP = player.pos - p.pos
            val dP = deltaP.length()

            if (p.hasRadiationBelt && dP in (p.radiusMeters * 1.45)..(p.radiusMeters * 2.85)) {
                player.radiationAlert = true
                currentHazardWarning = Localization.text(
                    language,
                    "تحذير: حزام إشعاع كوكبي كثيف حول ${p.nameAr}",
                    "RADIATION BELT: Van Allen Flux around ${p.nameEn}"
                )
                player.heat = (player.heat + dt * 1.8f).coerceAtMost(155f)
            }

            // Aerobraking in upper planetary atmosphere (#73)
            if (p.hasAtmosphere() && dP in p.minSafeDistanceMeters()..p.atmosphereTopMeters() && player.vel.length() > 180.0) {
                player.aerobrakingActive = true
                val dragFactor = (1.0 - dt * 0.65).coerceIn(0.4, 0.99)
                player.vel = player.vel * dragFactor
                player.heat = (player.heat + dt * 9.5f).coerceAtMost(155f)
                currentHazardWarning = Localization.text(
                    language,
                    "فرملة جوية في غلاف ${p.nameAr} — توفير الوقود!",
                    "AEROBRAKING in ${p.nameEn} upper atmosphere — Fuel-free braking!"
                )
            }

            // Planetary Ring Ice/Dust Friction & Static Discharge (#80, #90, #91)
            if (p.hasRings && abs(deltaP.y) < p.radiusMeters * 0.22 && dP in (p.radiusMeters * 1.38)..(p.radiusMeters * 2.45)) {
                player.ringDustDrag = true
                player.vel = player.vel * (1.0 - dt * 0.45).coerceIn(0.5, 0.99)
                if (player.shield > 0f) {
                    player.shield = (player.shield - dt * 4.2f).coerceAtLeast(0f)
                } else {
                    player.hull = (player.hull - dt * 2.2f).coerceAtLeast(1f)
                }
                if (Random.nextFloat() < 0.4f) {
                    particles.emitSparks(Vec3(0f, 0f, -8f), 0.72f, 0.88f, 1.0f, 2)
                }
                currentHazardWarning = Localization.text(
                    language,
                    "تحذير: احتكاك غبار حلقات ${p.nameAr} وكهرباء ساكنة!",
                    "RING DUST FRICTION & Static around ${p.nameEn}!"
                )
            }

            // Line-of-sight Radio Blackout behind massive worlds (#92)
            if (anchorStation != null && anchorStation.pos.distanceTo(player.pos) > p.radiusMeters * 1.2) {
                val toSt = anchorStation.pos - player.pos
                val stLen = toSt.length()
                if (stLen > 1_000.0) {
                    val toPlanet = p.pos - player.pos
                    val proj = toPlanet.dot(toSt / stLen)
                    if (proj > 0.0 && proj < stLen) {
                        val perpDist = (toPlanet - (toSt / stLen) * proj).length()
                        if (perpDist < p.radiusMeters * 0.92) {
                            player.signalBlackout = true
                        }
                    }
                }
            }
        }

        // Roche Limit & Tidal Stress Forces (#57, #72) & Relativistic Time Dilation (#71)
        val starRoche = OrbitalMechanics.rocheLimitMeters(sys.sunRadiusMeters)
        val horizonMeters = if (sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR) {
            sys.sunRadiusMeters * 1.35
        } else 0.0
        player.timeDilationFactor = OrbitalMechanics.computeGravityTimeDilation(pDistSun, horizonMeters)

        if (pDistSun < starRoche && !player.supercruiseActive) {
            player.rocheLimitAlert = true
            player.tidalStressAlert = true
            val stress = ((starRoche - pDistSun) / starRoche).coerceIn(0.1, 1.0).toFloat()
            if (player.shield > 0f) {
                player.shield = (player.shield - dt * 12f * stress).coerceAtLeast(0f)
            } else {
                player.hull = (player.hull - dt * 6f * stress).coerceAtLeast(1f)
            }
            currentHazardWarning = Localization.text(
                language,
                "خطر حدّ روش: قوى المدّ والجزر النجمية تمزّق الدروع!",
                "ROCHE LIMIT BREACH: Severe Tidal Forces!"
            )
        }
    }

    fun computeNewtonianGravityAccel(pos: Vec3d, sys: StarSystem): Vec3d {
        var acc = Vec3d.ZERO
        // Primary star gravity pull
        val dSun = pos.length().coerceAtLeast(sys.sunRadiusMeters * 1.05)
        val starPull = (sys.starGravitationalMu() / (dSun * dSun)).coerceAtMost(4_500.0)
        acc = acc + (-pos / dSun) * starPull

        // Nearby planetary gravity wells (for slingshot & orbital capture #51, #53)
        for (p in sys.planets) {
            val rel = pos - p.pos
            val dP = rel.length()
            if (dP in (p.radiusMeters * 1.02)..(p.radiusMeters * 35.0)) {
                val pPull = (p.gravitationalMu() / (dP * dP)).coerceAtMost(1_200.0)
                acc = acc + (-rel / dP) * pPull
            }
        }
        return acc
    }

    private fun updatePlayerFlight(dt: Float, sys: StarSystem) {
        // Autopilot orientation steering toward locked destination
        if (player.autopilotActive) {
            val targetPair = resolveTargetPositionAndSafeDist(sys, lockedTargetId)
            if (targetPair != null) {
                val (tPos, safeDist) = targetPair
                val toTarget = tPos - player.pos
                val dist = toTarget.length()
                if (dist > 10.0) {
                    val desiredQ = Quat.lookRotation((toTarget / dist).toVec3(), Vec3.UP)
                    player.orientation = player.orientation.slerp(desiredQ, (dt * 2.8f).coerceIn(0f, 1f))
                }
                if (dist <= safeDist) {
                    player.autopilotActive = false
                    player.supercruiseActive = false
                    throttle = 0.0f
                    player.vel = player.vel * 0.25
                    soundEngine?.playScanComplete()
                    showBanner(Localization.text(language, "تم الوصول للهدف — إيقاف الطيار الآلي", "Arrived at Destination"), 2.2f)
                } else if (dist > 120_000.0 && !player.supercruiseActive) {
                    player.supercruiseActive = true
                    throttle = 0.85f
                    soundEngine?.playSupercruise()
                }
            } else {
                player.autopilotActive = false
            }
        }

        // Frictionless Gyroscopic Angular Momentum (#58, #63, #64) + RCS attitude jets (#60)
        val dyaw = pendingYawDelta
        val dpitch = pendingPitchDelta
        val droll = pendingRollDelta
        pendingYawDelta = 0f
        pendingPitchDelta = 0f
        pendingRollDelta = 0f

        val inertiaScale = (1f / player.hullType.inertiaFactor) * player.massAccelFactor().toFloat()
        if (flightAssist) {
            if (abs(dyaw) > 1e-5f || abs(dpitch) > 1e-5f || abs(droll) > 1e-5f) {
                val yawQ = Quat.fromAxisAngle(player.orientation.up(), dyaw * inertiaScale)
                val pitchQ = Quat.fromAxisAngle(player.orientation.right(), dpitch * inertiaScale)
                val rollQ = Quat.fromAxisAngle(player.orientation.forward(), droll * inertiaScale)
                player.orientation = (yawQ * pitchQ * rollQ * player.orientation).normalized()
            }
            if (!player.autopilotActive && abs(droll) < 1e-4f) {
                val fwdF = player.orientation.forward()
                if (abs(fwdF.y) < 0.92f) {
                    val desiredQ = Quat.lookRotation(fwdF, Vec3.UP)
                    player.orientation = player.orientation.slerp(desiredQ, (dt * 1.4f).coerceIn(0f, 0.25f))
                }
            }
            player.angularVel = Vec3.ZERO
        } else {
            // Pure Newtonian angular momentum without auto-damping (#64)
            player.angularVel = Vec3(
                (player.angularVel.x + dyaw * 6.5f * inertiaScale).coerceIn(-2.2f, 2.2f),
                (player.angularVel.y + dpitch * 6.5f * inertiaScale).coerceIn(-2.2f, 2.2f),
                (player.angularVel.z + droll * 6.5f * inertiaScale).coerceIn(-2.2f, 2.2f)
            )
            if (player.angularVel.lengthSq() > 1e-6f) {
                val yawQ = Quat.fromAxisAngle(player.orientation.up(), player.angularVel.x * dt)
                val pitchQ = Quat.fromAxisAngle(player.orientation.right(), player.angularVel.y * dt)
                val rollQ = Quat.fromAxisAngle(player.orientation.forward(), player.angularVel.z * dt)
                player.orientation = (yawQ * pitchQ * rollQ * player.orientation).normalized()
            }
        }

        val fwd = player.orientation.forwardDouble()
        val right = player.orientation.rightDouble()
        val up = player.orientation.upDouble()

        // Emit crisp RCS attitude & 6-DoF translation gas jets (#59, #60)
        val rcsActive = abs(dyaw) > 0.002f || abs(dpitch) > 0.002f || abs(stickX) > 0.12f || abs(strafeY) > 0.12f
        if (rcsActive) {
            rcsEmitAccum += dt * 28f
            while (rcsEmitAccum >= 1f) {
                rcsEmitAccum -= 1f
                if (stickX > 0.12f) particles.emitRcsJet(-player.orientation.right() * 11f, -player.orientation.right(), 2)
                if (stickX < -0.12f) particles.emitRcsJet(player.orientation.right() * 11f, player.orientation.right(), 2)
                if (strafeY > 0.12f) particles.emitRcsJet(-player.orientation.up() * 8f, -player.orientation.up(), 2)
                if (strafeY < -0.12f) particles.emitRcsJet(player.orientation.up() * 8f, player.orientation.up(), 2)
                if (abs(dyaw) > 0.002f) {
                    val side = if (dyaw > 0f) player.orientation.right() else -player.orientation.right()
                    particles.emitRcsJet(player.orientation.forward() * 10f - side * 5f, -side, 1)
                }
            }
        }

        val canBoost = boostHeld && player.fuel > 0.5f && !player.supercruiseActive
        // Payload mass increases fuel burn (#62)
        val massFuelMult = (1.0 / player.massAccelFactor()).toFloat().coerceIn(1.0f, 1.85f)
        val coldThrusterSave = if (player.coldThrustersOwned) 0.72f else 1.0f
        if (canBoost) {
            player.fuel = (player.fuel - dt * 4.5f * massFuelMult).coerceAtLeast(0f)
            player.heat = (player.heat + dt * 11f * coldThrusterSave).coerceAtMost(155f)
        } else if (abs(throttle) > 0.65f && !player.supercruiseActive) {
            // Subtle fuel consumption scaled by total payload mass
            player.fuel = (player.fuel - dt * 0.18f * (massFuelMult - 0.7f)).coerceAtLeast(0f)
        } else {
            val solarPenalty = if (player.solarPanelsBroken || player.coldBatteryPenalty) 0.55f else 1.0f
            val passiveRecov = (if (player.powerFocus == PowerFocus.ENG) 0.72f else 0.46f) * solarPenalty
            player.fuel = (player.fuel + dt * passiveRecov).coerceAtMost(player.maxFuelCapacity())
        }

        // Solar Fuel Scooping & Thermal Heat near stars (mitigated by Solar Eclipse Shielding #230 & Scoop Filter #290)!
        val distFromSun = player.pos.length()
        val scoopRange = sys.sunRadiusMeters * 3.2 + 2_000_000.0
        if (sys.starKind != StarKind.BLACK_HOLE && sys.starKind != StarKind.BLACK_DWARF && distFromSun <= scoopRange && player.fuel < player.maxFuelCapacity()) {
            player.scoopingFuel = true
            val scoopRate = if (player.fuelScoopFilterOwned) 12.0f else 7.8f
            player.fuel = (player.fuel + dt * scoopRate).coerceAtMost(player.maxFuelCapacity())
            val filterMult = if (player.fuelScoopFilterOwned) 0.52f else 1.0f
            val heatGain = (if (player.eclipseShielded) 0.8f else 7.0f) * filterMult * player.armorComposite.heatResist
            player.heat = (player.heat + dt * heatGain).coerceAtMost(155f)
        } else {
            player.scoopingFuel = false
        }

        if (player.solarCollectorsActive && !player.solarPanelsBroken && sys.starKind != StarKind.BLACK_HOLE) {
            val proxFactor = (1.5 / (distFromSun / AstronomicalUnits.AU_METERS).coerceAtLeast(0.3)).toFloat().coerceIn(0.4f, 3.0f)
            if (player.shieldsPowered) {
                player.shield = (player.shield + dt * 2.8f * proxFactor).coerceAtMost(player.maxShield())
            }
            player.fuel = (player.fuel + dt * 1.4f * proxFactor).coerceAtMost(player.maxFuelCapacity())
        }

        // Radiative Cooling (#85) + Eclipse Cooling (#230) + Silent Running Heat Trap (#255) + Overclock (#294)
        val coldBonus = if (player.coldBatteryPenalty) 4.0f else 0f
        val eclipseCool = if (player.eclipseShielded) 12.0f else 0f
        val baseCool = (if (player.powerFocus == PowerFocus.WEP) 16f else 11.5f) + coldBonus + eclipseCool
        val coolRate = if (player.silentRunning) 0f else baseCool
        if (player.silentRunning) {
            player.heat = (player.heat + dt * 5.8f).coerceAtMost(155f)
        }
        if (player.reactorOverclock) {
            player.heat = (player.heat + dt * 3.4f).coerceAtMost(155f)
        }
        player.heat = (player.heat - coolRate * dt).coerceIn(14f, 155f)
        if (player.heat >= 86f) {
            soundEngine?.playAlert()
            if (player.heat >= 102f) {
                player.hull = (player.hull - dt * 4.5f).coerceAtLeast(1f)
            }
            if (player.heat >= 150f) {
                // Catastrophic Reactor Overheat Explosion (#82)!
                shockwaves.add(ShockwaveRing(player.pos, 30.0, 2_800.0, 1.5f, 1.5f, Vec3(1.0f, 0.35f, 0.12f)))
                particles.emitExplosion(Vec3.ZERO, 48, 8f)
                soundEngine?.playExplosion()
                player.heat = 60f
                damagePlayer(player.maxHull() * 0.55f, sys)
                showBanner(Localization.text(language, "انفجار حرج في المفاعل (>150% حرارة)!", "CRITICAL REACTOR MELTDOWN (>150% Heat)!"), 3.6f)
            }
        }

        // Compute Newtonian Gravity, Oberth Effect (#61), Gravity Slingshot (#53) & Orbit Prediction (#54, #55)
        val gravAcc = computeNewtonianGravityAccel(player.pos, sys)
        player.currentGravityAccel = gravAcc
        player.gForceStrain = (gravAcc.length() / 9.81).toFloat()

        // Dominant gravity body for Orbit Prediction & Oberth boost
        val nearestPlanet = sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }
        val nearPlanetDist = nearestPlanet?.pos?.distanceTo(player.pos) ?: Double.MAX_VALUE
        val usePlanetOrbit = nearestPlanet != null && (lockedTargetId == nearestPlanet.id || nearPlanetDist < nearestPlanet.radiusMeters * 18.0)
        val orbBodyPos = if (usePlanetOrbit && nearestPlanet != null) nearestPlanet.pos else sys.sunPos
        val orbMu = if (usePlanetOrbit && nearestPlanet != null) nearestPlanet.gravitationalMu() else sys.starGravitationalMu()

        // Oberth Effect (#61): burning thrust deep inside a gravity well multiplies effective Delta-V up to +45%
        val wellDepth = if (usePlanetOrbit && nearestPlanet != null) {
            (nearestPlanet.radiusMeters * 3.5 / nearPlanetDist.coerceAtLeast(nearestPlanet.radiusMeters)).coerceIn(0.0, 1.0)
        } else {
            (sys.sunRadiusMeters * 8.0 / distFromSun.coerceAtLeast(sys.sunRadiusMeters)).coerceIn(0.0, 1.0)
        }
        val burning = abs(throttle) > 0.35f || canBoost
        player.oberthBonusPct = if (burning && wellDepth > 0.12 && !player.supercruiseActive) {
            (wellDepth * 45.0).toInt().coerceIn(5, 45)
        } else 0
        val oberthMult = 1.0 + player.oberthBonusPct / 100.0

        // Gravity Slingshot detection (#53) when whipping tangentially past a planet
        if (nearestPlanet != null && !player.supercruiseActive && nearPlanetDist < nearestPlanet.radiusMeters * 4.5) {
            val relP = (player.pos - nearestPlanet.pos).normalized()
            val tangentDot = abs(player.vel.normalized().dot(relP))
            val spd = player.vel.length()
            if (tangentDot < 0.45 && spd > 900.0 && slingshotBannerCooldown <= 0f) {
                val boostDir = player.vel.normalized()
                player.vel = player.vel + boostDir * (140.0 * dt.toDouble())
                slingshotBannerCooldown = 9.0f
                showBanner(
                    Localization.text(
                        language,
                        "مناورة مقلاع جاذبي حول ${nearestPlanet.nameAr}!",
                        "Gravity Slingshot Assist around ${nearestPlanet.nameEn}!"
                    ),
                    2.6f
                )
            }
        }

        // Dynamic gravity-well modulated Supercruise vs 6-DoF Newtonian Sublight
        val maxSpd: Double
        if (player.supercruiseActive) {
            var minSurfaceDist = (distFromSun - sys.sunRadiusMeters).coerceAtLeast(1_000.0)
            for (p in sys.planets) {
                val sd = (player.pos.distanceTo(p.pos) - p.radiusMeters).coerceAtLeast(1_000.0)
                if (sd < minSurfaceDist) minSurfaceDist = sd
                for (m in p.moons) {
                    val msd = (player.pos.distanceTo(m.pos) - m.radiusMeters).coerceAtLeast(1_000.0)
                    if (msd < minSurfaceDist) minSurfaceDist = msd
                }
            }
            val nearStationDrop = sys.stations.any { it.pos.distanceTo(player.pos) < 18_000.0 }
            val nearGateDrop = sys.warpGates.any { it.pos.distanceTo(player.pos) < 18_000.0 }

            if (minSurfaceDist < 180_000.0 || (throttle > 0.1f && (nearStationDrop || nearGateDrop) && player.vel.length() > 15_000.0)) {
                if (minSurfaceDist < 60_000.0) {
                    player.supercruiseActive = false
                    player.vel = fwd * 1_200.0
                    showBanner(Localization.text(language, "خروج آمن من السرعة الضوئية", "Safe Supercruise Disengage"), 2.0f)
                }
            }

            val gravityRatio = (minSurfaceDist / (AstronomicalUnits.AU_METERS * 0.15)).coerceIn(0.0, 1.0)
            val topSupercruiseMps = player.maxSupercruiseC() * AstronomicalUnits.SPEED_OF_LIGHT
            maxSpd = 60_000.0 + topSupercruiseMps * (gravityRatio * gravityRatio)
        } else {
            maxSpd = player.maxSublightSpeed() * (if (canBoost) 2.2 else 1.0) * oberthMult
        }

        val forwardDrive = (throttle + stickY * 0.75f).coerceIn(-0.45f, 1.2f).toDouble()
        val strafeScale = if (player.supercruiseActive) maxSpd * 0.15 else maxSpd * 0.55

        if (flightAssist || player.supercruiseActive) {
            val desiredVel = fwd * (forwardDrive * maxSpd) +
                right * (stickX.toDouble() * strafeScale) +
                up * (strafeY.toDouble() * strafeScale)
            val accelRate = if (player.supercruiseActive) 3.0 else 4.2 * player.massAccelFactor()
            player.vel = player.vel.lerp(desiredVel, (dt.toDouble() * accelRate).coerceIn(0.0, 1.0))
        } else {
            // Pure 6-DoF Newtonian Inertia Flight Assist OFF (#58, #59):
            // Zero artificial space drag — thrust adds onto momentum + continuous Newtonian gravity!
            val thrustPower = player.maxSublightSpeed() * 1.45 * player.massAccelFactor() * oberthMult * (if (canBoost) 2.0 else 1.0)
            val thrustAccel = fwd * (forwardDrive * thrustPower) +
                right * (stickX.toDouble() * thrustPower * 0.75) +
                up * (strafeY.toDouble() * thrustPower * 0.75)
            player.vel = player.vel + (thrustAccel + gravAcc) * dt.toDouble()
            val curSpd = player.vel.length()
            if (curSpd > maxSpd * 1.65) {
                player.vel = player.vel * ((maxSpd * 1.65) / curSpd)
            }
        }

        // Gravitational well slip warning (#93) when in deep black-hole/quasar well without sufficient thrust
        if ((sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR) &&
            !player.supercruiseActive && gravAcc.length() > 80.0 && abs(throttle) < 0.2f
        ) {
            currentHazardWarning = Localization.text(
                language,
                "انزلاق جاذبي خطير! زد الدفع للهرب من البئر!",
                "GRAVITY WELL SLIP! Increase Thrust to Escape!"
            )
        }

        player.pos = player.pos + player.vel * dt.toDouble()

        // Elastic Asteroid Collisions & Rebound (#65) + Solar Panel damage (#87)
        if (!player.supercruiseActive) {
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                val shipColR = ast.radiusMeters + 22.0
                val deltaA = player.pos - ast.pos
                val distSqA = deltaA.lengthSq()
                if (distSqA < shipColR * shipColR && distSqA > 1.0) {
                    val distA = sqrt(distSqA)
                    val normal = deltaA / distA
                    player.pos = ast.pos + normal * (shipColR + 4.0)
                    val relSpd = player.vel.length()
                    val impact = relSpd.coerceAtLeast(180.0)
                    player.vel = normal * (impact * 0.65)
                    ast.vel = ast.vel - normal * (impact * 0.25)
                    ast.hitFlash = 0.9f
                    val colDmg = (impact / 70.0).toFloat().coerceIn(5f, 38f)
                    if (player.shield <= 0f && colDmg > 14f) {
                        player.solarPanelsBroken = true
                    }
                    damagePlayer(colDmg, sys)
                    particles.emitSparks(Vec3.ZERO, 0.9f, 0.7f, 0.4f, 8)
                }
            }
        }

        // Update instant orbital prediction (Trajectory + Periapsis + Apoapsis #54, #55)
        player.orbitPrediction = OrbitalMechanics.computeOrbitTrajectory(player.pos, player.vel, orbBodyPos, orbMu, 20)

        // Outer system heliopause boundary (100 AU)
        val newDistSun = player.pos.length()
        val heliopause = AstronomicalUnits.AU_METERS * 100.0
        if (newDistSun > heliopause) {
            player.pos = player.pos.normalized() * heliopause
            player.vel = -player.pos.normalized() * 5_000.0
        }

        // Real-scale Sun / Black Hole & Planets / Moons spherical collision shells
        val minSunDist = sys.sunRadiusMeters * 1.01 + 250_000.0
        if (newDistSun < minSunDist) {
            val push = player.pos.normalized()
            player.pos = push * minSunDist
            player.vel = push * 15_000.0
        }
        for (p in sys.planets) {
            val delta = player.pos - p.pos
            val d = delta.length()
            val minD = p.minSafeDistanceMeters()
            if (d < minD && d > 1.0) {
                if (p.isLandable() && !player.supercruiseActive) {
                    enterPlanetarySurface(p, null)
                    return
                }
                val n = delta / d
                player.pos = p.pos + n * minD
                player.vel = player.vel + n * 2_000.0
                if (player.supercruiseActive) {
                    player.supercruiseActive = false
                    showBanner(Localization.orbitalZoneMsg(language, Localization.text(language, p.nameAr, p.nameEn)), 2.5f)
                }
            }
            for (m in p.moons) {
                val mDelta = player.pos - m.pos
                val md = mDelta.length()
                val mMin = m.minSafeDistanceMeters()
                if (md < mMin && md > 1.0) {
                    if (!player.supercruiseActive) {
                        enterPlanetarySurface(p, m)
                        return
                    }
                    val mn = mDelta / md
                    player.pos = m.pos + mn * mMin
                    player.vel = player.vel + mn * 1_500.0
                    if (player.supercruiseActive) {
                        player.supercruiseActive = false
                        showBanner(Localization.orbitalZoneMsg(language, Localization.text(language, m.nameAr, m.nameEn)), 2.2f)
                    }
                }
            }
        }

        // Thruster & canopy space dust particles (local relative!) + Custom Thruster Colors (#273) + Hull Sparks (#261)
        val speed = player.vel.length()
        thrusterEmitAccum += dt * (if (player.supercruiseActive || canBoost) 45f else if (speed > 80.0) 24f else 6f)
        while (thrusterEmitAccum >= 1f) {
            thrusterEmitAccum -= 1f
            val tailLocalOffset = -player.orientation.forward() * 14f
            particles.emitThruster(
                tailLocalOffset,
                -player.orientation.forward(),
                canBoost || player.supercruiseActive,
                player.thrusterColor.r,
                player.thrusterColor.g,
                player.thrusterColor.b
            )
        }
        if (player.hull < player.maxHull() * 0.55f) {
            hullLeakAccum += dt * 12f
            while (hullLeakAccum >= 1f) {
                hullLeakAccum -= 1f
                particles.emitHullLeak(-player.orientation.forward() * 8f)
            }
        }

        val speedRatio = (speed / 1_400.0).toFloat().coerceAtMost(3.0f)
        if (speed > 120.0) {
            dustEmitAccum += dt * (18f + speedRatio * 14f)
            val velDir = (player.vel / speed).toVec3()
            val pRight = player.orientation.right()
            val pUp = player.orientation.up()
            while (dustEmitAccum >= 1f) {
                dustEmitAccum -= 1f
                particles.emitSpaceDust(velDir, pRight, pUp, speedRatio)
            }
        }

        if (player.hitFlash > 0f) player.hitFlash = (player.hitFlash - dt * 5f).coerceAtLeast(0f)
        if (!player.shieldsPowered || player.silentRunning) {
            // Silent running drops active shield emissions (#255) & powered-off shields fade
            if (player.shield > 0f) {
                player.shield = (player.shield - dt * 14f).coerceAtLeast(0f)
            }
        } else if (player.shieldRegenDelay > 0f) {
            player.shieldRegenDelay -= dt
        } else if (player.shield < player.maxShield()) {
            val focusBonus = if (player.powerFocus == PowerFocus.SYS) 1.65f else 1.0f
            val regenRate = (8f + (player.upgrades[UpgradeType.SHIELD]!! - 1) * 3.5f) * focusBonus * player.shieldClass.regenMult
            player.shield = (player.shield + regenRate * dt).coerceAtMost(player.maxShield())
        }

        if (player.laserCooldown > 0f) player.laserCooldown -= dt
        if (player.missileCooldown > 0f) player.missileCooldown -= dt
    }

    private fun isHostileToPlayer(e: EnemyShip): Boolean {
        return when (e.faction) {
            EnemyFaction.PIRATE, EnemyFaction.SENTINEL -> true
            EnemyFaction.SECURITY, EnemyFaction.ALLIED_PATROL -> player.notorietyLevel > 0
        }
    }

    private fun updateWingman(dt: Float, sys: StarSystem) {
        if (!wingman.owned) return
        wingman.orbitPhase += dt * 0.85f
        val formationPos = player.pos +
            player.orientation.rightDouble() * (95.0 + cos(wingman.orbitPhase.toDouble()) * 25.0) +
            player.orientation.upDouble() * (28.0 + sin(wingman.orbitPhase.toDouble()) * 14.0) -
            player.orientation.forwardDouble() * 45.0

        val lockedHostile = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive && isHostileToPlayer(it) }
        val nearestHostile = if (player.supercruiseActive || wingman.command == WingmanCommand.RETREAT) {
            null
        } else when (wingman.command) {
            WingmanCommand.ATTACK_TARGET -> lockedHostile ?: sys.enemies.filter { it.alive && isHostileToPlayer(it) && it.pos.distanceTo(player.pos) < 35_000.0 }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            WingmanCommand.DEFEND_PLAYER -> sys.enemies.filter { it.alive && isHostileToPlayer(it) && it.pos.distanceTo(player.pos) < 12_000.0 }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            WingmanCommand.HOLD_FORMATION -> sys.enemies.filter { it.alive && isHostileToPlayer(it) && it.pos.distanceTo(player.pos) < 30_000.0 }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            WingmanCommand.RETREAT -> null
        }

        if (nearestHostile != null) {
            val aimDir = (nearestHostile.pos - wingman.pos).normalized()
            val desiredQ = Quat.lookRotation(aimDir.toVec3(), Vec3.UP)
            wingman.orientation = wingman.orientation.slerp(desiredQ, (dt * 4f).coerceIn(0f, 1f))
            val combatOrbit = formationPos.lerp(nearestHostile.pos - aimDir * 1_800.0, if (wingman.command == WingmanCommand.DEFEND_PLAYER) 0.25 else 0.45)
            wingman.pos = wingman.pos.lerp(combatOrbit, (dt * 3.5).coerceIn(0.0, 1.0))

            wingman.fireCooldown -= dt
            if (wingman.fireCooldown <= 0f) {
                wingman.fireCooldown = (0.85f - wingman.level * 0.11f).coerceAtLeast(0.26f)
                val sq = wingman.squadCount.coerceIn(1, 3)
                val wRight = wingman.orientation.rightDouble()
                for (si in 0 until sq) {
                    val latOff = when (si) {
                        0 -> Vec3d.ZERO
                        1 -> -wRight * 65.0
                        else -> wRight * 65.0
                    }
                    projectiles.add(
                        Projectile(
                            pos = wingman.pos + latOff + aimDir * 18.0,
                            vel = aimDir * 9_000.0,
                            isPlayer = true,
                            isMissile = false,
                            targetEnemyId = null,
                            damage = 10f + wingman.level * 4.5f,
                            life = 2.4f,
                            color = Vec3(0.25f, 1.0f, 0.72f)
                        )
                    )
                }
            }
        } else {
            wingman.pos = wingman.pos.lerp(formationPos, (dt * 4.5).coerceIn(0.0, 1.0))
            wingman.orientation = wingman.orientation.slerp(player.orientation, (dt * 4f).coerceIn(0f, 1f))
        }
    }

    private fun updateProbesAndDebris(dt: Float, sys: StarSystem) {
        // Section 2 (#99): Deployed Reconnaissance Probes advance and remotely scan nearby worlds/comets!
        val prIt = deployedProbes.iterator()
        while (prIt.hasNext()) {
            val pr = prIt.next()
            pr.life -= dt
            if (pr.life <= 0f) {
                prIt.remove()
                continue
            }
            pr.pos = pr.pos + pr.vel * dt.toDouble()
            if (!pr.scanDone) {
                for (c in sys.comets) {
                    if (!c.scanned && pr.pos.distanceTo(c.pos) <= c.scanRangeMeters() * 1.6) {
                        c.scanned = true
                        pr.scanDone = true
                        player.planetsScannedCount += 1
                        player.cometsHarvestedCount += 1
                        player.credits += 420
                        gainXp(120)
                        soundEngine?.playScanComplete()
                        showBanner(Localization.text(language, "مسح المسبار المذنب! +420 CR", "Recon Probe Sampled Comet! +420 CR"), 2.6f)
                        break
                    }
                }
                if (!pr.scanDone) {
                    for (p in sys.planets) {
                        if (!p.scanned && pr.pos.distanceTo(p.pos) <= p.orbitalScanRangeMeters() * 1.4) {
                            p.scanned = true
                            pr.scanDone = true
                            player.planetsScannedCount += 1
                            player.credits += 250
                            gainXp(70)
                            advanceMission(MissionType.SCAN_PLANET, 1)
                            soundEngine?.playScanComplete()
                            val pName = Localization.text(language, p.nameAr, p.nameEn)
                            showBanner(Localization.text(language, "المسبار مسح $pName! +250 CR", "Probe Scanned $pName! +250 CR"), 2.6f)
                            break
                        }
                    }
                }
            }
        }

        // Section 2 (#66, #83): Persistent spinning ship debris chunks + collision damage
        val debIt = debrisChunks.iterator()
        while (debIt.hasNext()) {
            val deb = debIt.next()
            deb.life -= dt
            if (deb.life <= 0f) {
                debIt.remove()
                continue
            }
            deb.rotAngle += deb.rotSpeed * dt
            deb.pos = deb.pos + deb.vel * dt.toDouble()
            deb.vel = deb.vel * (1.0 - dt * 0.05)

            if (!player.supercruiseActive && deb.pos.distanceTo(player.pos) < deb.scaleMeters * 2.2 + 18.0) {
                val relSpd = (player.vel - deb.vel).length()
                if (relSpd > 220.0) {
                    damagePlayer((relSpd / 110.0).toFloat().coerceIn(4f, 20f), sys)
                    val bounce = (player.pos - deb.pos).normalized()
                    deb.vel = deb.vel - bounce * 420.0
                    particles.emitSparks(Vec3.ZERO, 1.0f, 0.7f, 0.3f, 5)
                }
            }
        }
    }

    private fun updateWeaponsAndMining(dt: Float, sys: StarSystem) {
        val fwdD = player.orientation.forwardDouble()
        val rightD = player.orientation.rightDouble()

        if (fireLaserHeld && !player.supercruiseActive && player.laserCooldown <= 0f) {
            if (!player.weaponsPowered) {
                showBanner(Localization.text(language, "الأسلحة مفصولة عن الطاقة! شغّلها من شبكة الطاقة", "Weapons Unpowered — Enable in Power Grid!"), 1.8f)
                player.laserCooldown = 0.5f
                return
            }
            if (player.cloakTimer > 0f) {
                player.cloakTimer = 0f
                showBanner(Localization.text(language, "تم كشف الإخفاء بسبب إطلاق النار!", "Cloak Disengaged on Weapon Fire!"), 2.0f)
            }
            // Section 7 (#337): Station No-Fire Zone infraction check
            if (noFireZoneActive && noFireViolationTimer <= 0f) {
                noFireViolationTimer = 5.0f
                player.playerBountyCredits += 150
                if (player.notorietyLevel == 0) player.notorietyLevel = 1
                soundEngine?.playAlert()
                showBanner(Localization.text(language, "انتهاك منطقة حظر إطلاق النار قرب المحطة! غرامة +150 CR", "NO-FIRE ZONE VIOLATION! +150 CR Bounty Issued!"), 2.6f)
            }

            val wep = player.equippedWeapon
            val isGroup2 = player.fireGroup == FireGroup.GROUP_2
            if (wep == WeaponType.MULTI_CANNON && player.multiCannonAmmo <= 0) {
                showBanner(Localization.text(language, "نفدت ذخيرة المدفع الرشاش! ارسُ لإعادة التلقيم", "Multi-Cannon Out of Ammo!"), 1.8f)
                player.laserCooldown = 0.4f
                return
            }
            if (wep == WeaponType.MULTI_CANNON) {
                player.multiCannonAmmo = (player.multiCannonAmmo - 2).coerceAtLeast(0)
            }

            val baseRate = player.fireRate()
            player.laserCooldown = baseRate * wep.fireRateMult * (if (isGroup2) 1.2f else 1.0f)
            player.heat = (player.heat + wep.heatCost * (if (isGroup2) 1.2f else 1.0f)).coerceAtMost(155f)

            val boltSpeed = wep.speedMps
            var aimDir = fwdD
            val targetEnemy = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive }
            if (targetEnemy != null) {
                val toEnemy = targetEnemy.pos - player.pos
                val dist = toEnemy.length()
                val trackCone = when (player.weaponMountMode) {
                    WeaponMountMode.TURRETED -> -1.0
                    WeaponMountMode.GIMBALLED -> 0.70
                    WeaponMountMode.FIXED -> 0.96
                }
                if (dist < 36_000.0 && toEnemy.normalized().dot(fwdD) >= trackCone) {
                    val leadPos = OrbitalMechanics.computeLeadTargetPos(
                        player.pos, player.vel, boltSpeed, targetEnemy.pos, targetEnemy.vel, targetEnemy.accel
                    )
                    aimDir = (leadPos - player.pos).normalized()
                }
            }
            val dmg = player.laserDamage() * wep.dmgMult * (if (isGroup2) 1.28f else 1.0f)
            val boltColor = when (wep) {
                WeaponType.RAILGUN -> Vec3(0.55f, 0.95f, 1.0f)
                WeaponType.PLASMA_ACCEL -> Vec3(1.0f, 0.35f, 0.85f)
                WeaponType.BEAM_LASER -> Vec3(1.0f, 0.22f, 0.22f)
                WeaponType.BURST_LASER -> Vec3(0.30f, 1.0f, 0.55f)
                WeaponType.MULTI_CANNON -> Vec3(1.0f, 0.82f, 0.32f)
                WeaponType.FRAG_CANNON -> Vec3(1.0f, 0.58f, 0.18f)
                WeaponType.EMP_CANNON -> Vec3(0.35f, 0.65f, 1.0f)
                WeaponType.REPULSOR_BEAM -> Vec3(0.75f, 0.45f, 1.0f)
                WeaponType.PULSE_LASER -> if (isGroup2) Vec3(1.0f, 0.45f, 0.20f) else Vec3(0.18f, 0.95f, 1.0f)
            }
            val isEmp = wep == WeaponType.EMP_CANNON
            val isRep = wep == WeaponType.REPULSOR_BEAM
            val isRail = wep == WeaponType.RAILGUN
            val isPlas = wep == WeaponType.PLASMA_ACCEL

            when (wep) {
                WeaponType.FRAG_CANNON -> {
                    for (pIdx in -2..2) {
                        val spreadDir = (aimDir + rightD * (pIdx * 0.055) + player.orientation.upDouble() * ((pIdx % 2) * 0.03)).normalized()
                        projectiles.add(
                            Projectile(
                                pos = player.pos + fwdD * 14.0,
                                vel = spreadDir * boltSpeed + player.vel * 0.25,
                                isPlayer = true,
                                isMissile = false,
                                targetEnemyId = null,
                                damage = dmg * 0.42f,
                                life = 1.25f,
                                color = boltColor,
                                isThermal = false,
                                isKinetic = true
                            )
                        )
                    }
                }
                WeaponType.BURST_LASER -> {
                    for (bIdx in 0..2) {
                        projectiles.add(
                            Projectile(
                                pos = player.pos + fwdD * (12.0 + bIdx * 18.0),
                                vel = aimDir * boltSpeed + player.vel * 0.25,
                                isPlayer = true,
                                isMissile = false,
                                targetEnemyId = null,
                                damage = dmg * 0.45f,
                                life = 2.4f,
                                color = boltColor,
                                isThermal = true,
                                isKinetic = false
                            )
                        )
                    }
                }
                else -> {
                    for (side in intArrayOf(1, -1)) {
                        projectiles.add(
                            Projectile(
                                pos = player.pos + rightD * (14.0 * side) + fwdD * 12.0,
                                vel = aimDir * boltSpeed + player.vel * 0.25,
                                isPlayer = true,
                                isMissile = false,
                                targetEnemyId = null,
                                damage = dmg * 0.5f,
                                life = if (isRail) 1.8f else 2.6f,
                                color = boltColor,
                                isThermal = wep.isThermal,
                                isKinetic = wep.isKinetic,
                                isEmp = isEmp,
                                isRepulsor = isRep,
                                isThermalShock = isPlas
                            )
                        )
                    }
                }
            }
            val recoilImpulse = (if (isRail) 42.0 else if (isPlas) 34.0 else 18.0) * (48.0 / player.totalMassTons()).coerceIn(0.35, 1.8)
            player.vel = player.vel - aimDir * recoilImpulse
            when (wep) {
                WeaponType.RAILGUN -> soundEngine?.playRailgun()
                WeaponType.PLASMA_ACCEL -> soundEngine?.playPlasma()
                WeaponType.EMP_CANNON, WeaponType.REPULSOR_BEAM -> soundEngine?.playEmp()
                else -> soundEngine?.playLaser()
            }
        }

        miningBeamTarget = null
        miningBeamProgress = 0f
        if (mineScanHeld) {
            // Section 2 (#84): Tractor Beam pulls LootPods and nearby debris smoothly toward ship!
            for (pod in lootPods) {
                val dPod = pod.pos.distanceTo(player.pos)
                if (dPod in 150.0..player.scanRangeMeters() * 1.4) {
                    val pullDir = (player.pos - pod.pos).normalized()
                    pod.vel = pod.vel.lerp(pullDir * 2_800.0, (dt * 6.5).coerceIn(0.0, 1.0))
                    if (miningBeamTarget == null) miningBeamTarget = pod.pos
                }
            }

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

            // Section 8 (#373): Harvest Bio Space Barnacles around asteroids with Mining Beam
            val barn = sys.spaceBarnacles.firstOrNull { !it.harvested && it.pos.distanceTo(player.pos) <= range }
            if (barn != null && ((barn.pos - player.pos).normalized().dot(fwdD) > 0.25 || barn.pos.distanceTo(player.pos) < 1_500.0)) {
                miningBeamTarget = barn.pos
                barn.harvested = true
                player.addCargo(barn.bioResource, 2)
                player.alienLexiconWords += 2
                player.credits += 380
                gainXp(110)
                soundEngine?.playScanComplete()
                val bName = Localization.text(language, barn.bioResource.nameAr, barn.bioResource.nameEn)
                showBanner(Localization.text(language, "حصاد كائنات Space Barnacle: +2 $bName و +2 مفردات أجنبية!", "Bio-Barnacle Harvested: +2 $bName & +2 Alien Lexicon!"), 2.8f)
                return
            }

            // Section 8 (#361, #372): Scan Alien Motherships & Living Space Creatures
            val mShip = sys.motherships.firstOrNull { it.alive && !it.scanned && it.pos.distanceTo(player.pos) <= range * 1.4 }
            if (mShip != null && (mShip.pos - player.pos).normalized().dot(fwdD) > 0.25) {
                miningBeamTarget = mShip.pos
                mShip.scanned = true
                player.alienLexiconWords += 6
                player.credits += 750
                adjustFactionRep(MajorFaction.EXPLORERS_GUILD, 8, "مسح سفينة أم أجنبية", "Alien Mothership Scan")
                soundEngine?.playScanComplete()
                showBanner(Localization.text(language, "تم مسح السفينة الأم الأجنبية! +750 CR و +6 مفردات لغوية!", "Alien Mothership Scanned! +750 CR & +6 Lexicon!"), 3.0f)
                return
            }
            val crit = sys.spaceCreatures.firstOrNull { it.alive && !it.scanned && it.pos.distanceTo(player.pos) <= range * 1.4 }
            if (crit != null && (crit.pos - player.pos).normalized().dot(fwdD) > 0.25) {
                miningBeamTarget = crit.pos
                crit.scanned = true
                player.exobiologySamplesCount += 1
                player.credits += 520
                gainXp(130)
                soundEngine?.playScanComplete()
                val cName = Localization.text(language, crit.nameAr, crit.nameEn)
                showBanner(Localization.text(language, "مسح بيولوجي لـ $cName! +520 CR", "Exobiology Scan: $cName (+520 CR)!"), 2.8f)
                return
            }

            // Moon scan (with Cryo-Geyser / Volcanic bonus!)
            for (p in sys.planets) {
                for (m in p.moons) {
                    if (m.pos.distanceTo(player.pos) <= m.orbitalScanRangeMeters()) {
                        val dirToShip = (player.pos - m.pos).normalized()
                        miningBeamTarget = m.pos + dirToShip * m.radiusMeters
                        if (!m.scanned) {
                            m.scanned = true
                            player.planetsScannedCount += 1
                            val cryoBonus = if (m.hasCryoGeysers || m.hasVolcanoes) 140 else 0
                            val crReward = 220 + sys.dangerLevel * 75 + cryoBonus
                            player.credits += crReward
                            if (m.hasCryoGeysers) player.addCargo(ResourceType.PLASMA_CRYSTAL, 1)
                            gainXp(65 + if (cryoBonus > 0) 35 else 0)
                            advanceMission(MissionType.SCAN_PLANET, 1)
                            soundEngine?.playScanComplete()
                            val mName = Localization.text(language, m.nameAr, m.nameEn)
                            showBanner(Localization.text(language, "تم مسح القمر $mName! +$crReward CR", "Scanned Moon $mName! +$crReward CR"))
                        }
                        return
                    }
                }
            }

            // Active Comet Nucleus & Ion-Tail Scan!
            for (c in sys.comets) {
                if (c.pos.distanceTo(player.pos) <= c.scanRangeMeters()) {
                    miningBeamTarget = c.pos
                    if (!c.scanned) {
                        c.scanned = true
                        player.planetsScannedCount += 1
                        player.cometsHarvestedCount += 1
                        val crReward = 450 + sys.dangerLevel * 110
                        player.credits += crReward
                        val added = player.addCargo(ResourceType.PLASMA_CRYSTAL, 2)
                        gainXp(130)
                        advanceMission(MissionType.SCAN_PLANET, 1)
                        soundEngine?.playScanComplete()
                        val cName = Localization.text(language, c.nameAr, c.nameEn)
                        showBanner(
                            Localization.text(
                                language,
                                "تم مسح المذنب $cName! +$added بلورات و +$crReward CR",
                                "Sampled Comet $cName! +$added Crystals & +$crReward CR"
                            ),
                            3.2f
                        )
                    }
                    return
                }
            }

            // Planetary Orbital Scanner
            val planet = sys.planets.minByOrNull { it.pos.distanceTo(player.pos) - it.radiusMeters }
            if (planet != null && planet.pos.distanceTo(player.pos) <= planet.orbitalScanRangeMeters()) {
                val dirToShip = (player.pos - planet.pos).normalized()
                miningBeamTarget = planet.pos + dirToShip * planet.radiusMeters
                if (!planet.scanned) {
                    planet.scanned = true
                    player.planetsScannedCount += 1
                    val crReward = 260 + sys.dangerLevel * 80
                    player.credits += crReward
                    gainXp(75)
                    advanceMission(MissionType.SCAN_PLANET, 1)
                    soundEngine?.playScanComplete()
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
        val sys = currentSystem()
        // Section 2 (#75): Large asteroids shatter physically into 2 dynamic drifting fragments!
        if (!ast.isFragment && ast.radiusMeters >= 135.0 && sys.asteroids.size < 110) {
            val fragRad = ast.radiusMeters * 0.48
            for (fi in 0..1) {
                val dir = Vec3d(
                    (if (fi == 0) 1.0 else -1.0) * (0.6 + Random.nextDouble() * 0.4),
                    (Random.nextDouble() - 0.5) * 0.5,
                    (Random.nextDouble() - 0.5) * 0.8
                ).normalized()
                sys.asteroids.add(
                    Asteroid(
                        id = "${ast.id}_frag_$fi",
                        pos = ast.pos + dir * (fragRad + 25.0),
                        radiusMeters = fragRad,
                        variant = (ast.variant + fi + 1) % 9,
                        oreType = ast.oreType,
                        hp = ast.maxHp * 0.42f,
                        maxHp = ast.maxHp * 0.42f,
                        rotAxis = Vec3(Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f).normalized(),
                        rotSpeed = ast.rotSpeed * 1.8f,
                        vel = dir * (160.0 + Random.nextDouble() * 140.0),
                        isFragment = true
                    )
                )
            }
        }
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
            val sys = currentSystem()
            val target = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive && isHostileToPlayer(it) }
                ?: sys.enemies.filter { it.alive && isHostileToPlayer(it) }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            val fwd = player.orientation.forwardDouble()
            val rightD = player.orientation.rightDouble()

            when (player.equippedOrdnance) {
                OrdnanceType.HOMING_MISSILE -> {
                    if (player.missiles <= 0) {
                        showBanner(Localization.text(language, "نفدت الصواريخ! اشترِ من المحطة", "Out of missiles! Restock at station"), 2f)
                        return
                    }
                    if (player.missileCooldown > 0f) return
                    player.missiles -= 1
                    player.missileCooldown = 0.65f
                    player.heat = (player.heat + 7f).coerceAtMost(155f)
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
                    val recoil = 75.0 * (48.0 / player.totalMassTons()).coerceIn(0.35, 1.8)
                    player.vel = player.vel - fwd * recoil
                    soundEngine?.playMissile()
                }
                OrdnanceType.PHOTON_TORPEDO, OrdnanceType.SHIELD_BREAKER -> {
                    if (player.specialOrdnanceAmmo <= 0) {
                        showBanner(Localization.text(language, "نفدت ذخيرة الذخائر الثقيلة!", "Out of Heavy Ordnance Ammo!"), 2f)
                        return
                    }
                    if (ordnanceCooldown > 0f) return
                    player.specialOrdnanceAmmo -= 1
                    ordnanceCooldown = 1.6f
                    player.heat = (player.heat + 11f).coerceAtMost(155f)
                    val isBreaker = player.equippedOrdnance == OrdnanceType.SHIELD_BREAKER
                    projectiles.add(
                        Projectile(
                            pos = player.pos + fwd * 24.0,
                            vel = fwd * 3_500.0 + player.vel * 0.3,
                            isPlayer = true,
                            isMissile = true,
                            targetEnemyId = target?.id,
                            damage = (if (isBreaker) 140f else 210f) + (player.upgrades[UpgradeType.WEAPON]!! - 1) * 35f,
                            life = 8.0f,
                            color = if (isBreaker) Vec3(0.35f, 0.85f, 1.0f) else Vec3(1.0f, 0.18f, 0.55f),
                            isTorpedo = true,
                            isShieldBreaker = isBreaker
                        )
                    )
                    soundEngine?.playMissile()
                    showBanner(
                        Localization.text(
                            language,
                            if (isBreaker) "إطلاق طوربيد كاسر للدروع!" else "إطلاق طوربيد فوتوني ثقيل!",
                            if (isBreaker) "Shield-Breaker Torpedo Away!" else "Heavy Photon Torpedo Away!"
                        ),
                        2.0f
                    )
                }
                OrdnanceType.SWARM_MISSILE -> {
                    if (player.specialOrdnanceAmmo <= 0) {
                        showBanner(Localization.text(language, "نفدت الصواريخ العنقودية!", "Out of Swarm Cluster Missiles!"), 2f)
                        return
                    }
                    if (ordnanceCooldown > 0f) return
                    player.specialOrdnanceAmmo -= 1
                    ordnanceCooldown = 1.8f
                    player.heat = (player.heat + 9f).coerceAtMost(155f)
                    for (si in 0 until 6) {
                        val lat = (si - 2.5) * 0.12
                        val dir = (fwd + rightD * lat + player.orientation.upDouble() * ((si % 2 - 0.5) * 0.12)).normalized()
                        projectiles.add(
                            Projectile(
                                pos = player.pos + dir * 20.0,
                                vel = dir * 4_900.0 + player.vel * 0.3,
                                isPlayer = true,
                                isMissile = true,
                                targetEnemyId = target?.id,
                                damage = 24f + (player.upgrades[UpgradeType.WEAPON]!! - 1) * 6f,
                                life = 4.6f,
                                color = Vec3(1.0f, 0.72f, 0.22f),
                                isSwarmParent = true
                            )
                        )
                    }
                    soundEngine?.playMissile()
                    showBanner(Localization.text(language, "إطلاق سرب 6 صواريخ عنقودية!", "Swarm Cluster Salvo (6 Micro-Missiles)!"), 2.0f)
                }
                OrdnanceType.SPACE_MINE -> {
                    if (player.specialOrdnanceAmmo <= 0) {
                        showBanner(Localization.text(language, "نفدت الألغام الفضائية!", "Out of Space Mines!"), 2f)
                        return
                    }
                    if (ordnanceCooldown > 0f) return
                    player.specialOrdnanceAmmo -= 1
                    ordnanceCooldown = 0.9f
                    deployedHazards.add(
                        DeployedMineOrHazard(
                            id = "mine_${totalTime.toInt()}_${player.specialOrdnanceAmmo}",
                            pos = player.pos - fwd * 35.0,
                            isGravityBomb = false,
                            radiusMeters = 680.0,
                            life = 28f
                        )
                    )
                    soundEngine?.playChaffOrFlare()
                    showBanner(Localization.text(language, "تم زرع لغم تقارب فضائي!", "Space Proximity Mine Deployed!"), 1.8f)
                }
                OrdnanceType.GRAVITY_BOMB -> {
                    if (player.specialOrdnanceAmmo <= 0) {
                        showBanner(Localization.text(language, "نفدت قنابل الجاذبية!", "Out of Gravity Bombs!"), 2f)
                        return
                    }
                    if (ordnanceCooldown > 0f) return
                    player.specialOrdnanceAmmo -= 1
                    ordnanceCooldown = 2.5f
                    deployedHazards.add(
                        DeployedMineOrHazard(
                            id = "grav_${totalTime.toInt()}_${player.specialOrdnanceAmmo}",
                            pos = player.pos + fwd * 850.0,
                            isGravityBomb = true,
                            radiusMeters = 3_600.0,
                            life = 7.5f
                        )
                    )
                    soundEngine?.playGravityBomb()
                    showBanner(Localization.text(language, "إطلاق قنبلة جاذبية — سحب الأعداء!", "Gravity Vortex Bomb Deployed!"), 2.2f)
                }
                OrdnanceType.BOARDING_POD -> {
                    launchBoardingPod()
                }
            }
        }
    }

    fun cycleLockTarget() {
        synchronized(stateLock) {
            val sys = currentSystem()
            val candidates = sys.enemies.filter { it.alive }
                .sortedBy { it.pos.distanceSqTo(player.pos) }
            if (candidates.isEmpty()) {
                val nearestPlanet = sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }
                if (nearestPlanet != null) {
                    lockedTargetId = nearestPlanet.id
                    soundEngine?.playTargetLock()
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
            soundEngine?.playTargetLock()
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

            if (proj.isMissile) {
                val targetPosVel: Pair<Vec3d, Vec3d>? = if (proj.isPlayer && proj.targetEnemyId != null) {
                    sys.enemies.firstOrNull { it.id == proj.targetEnemyId && it.alive }?.let { it.pos to it.vel }
                } else if (!proj.isPlayer && proj.targetEnemyId == "player") {
                    // Section 6 (#256, #257): Flares lure enemy missiles away; Chaff/Cloak/SilentRunning break lock!
                    val nearestFlare = decoys.filter { it.isFlare }.minByOrNull { it.pos.distanceSqTo(proj.pos) }
                    when {
                        nearestFlare != null -> nearestFlare.pos to nearestFlare.vel
                        player.chaffActiveTimer > 0f || player.cloakTimer > 0f || player.silentRunning -> null
                        else -> player.pos to player.vel
                    }
                } else null

                if (targetPosVel != null) {
                    // Section 2 (#96, #97): Proportional Navigation guidance with realistic lateral G limit
                    val pnAccel = OrbitalMechanics.computeProportionalNavigationAccel(
                        missilePos = proj.pos,
                        missileVel = proj.vel,
                        targetPos = targetPosVel.first,
                        targetVel = targetPosVel.second,
                        navGain = 3.8,
                        maxLateralAccelMps2 = 2_400.0
                    )
                    proj.vel = proj.vel + pnAccel * dt.toDouble()
                    val desiredSpeed = 6_800.0
                    val curSpd = proj.vel.length().coerceAtLeast(10.0)
                    proj.vel = proj.vel * (desiredSpeed / curSpd)
                }

                // Section 6 (#258): Automated Point Defense Turret intercepts incoming missiles!
                if (!proj.isPlayer && player.pointDefenseActive && pointDefenseCooldown <= 0f) {
                    val dToPlayer = proj.pos.distanceTo(player.pos)
                    if (dToPlayer in 150.0..1_250.0) {
                        pointDefenseCooldown = 0.75f
                        particles.emitSparks((proj.pos - player.pos).toVec3(), 0.35f, 0.95f, 1.0f, 12)
                        soundEngine?.playLaser()
                        showBanner(Localization.text(language, "الدفاع النقطي دمّر صاروخاً مقترباً!", "Point Defense Intercepted Enemy Missile!"), 1.6f)
                        it.remove()
                        continue
                    }
                }
            }

            proj.pos = proj.pos + proj.vel * dt.toDouble()

            if (proj.isPlayer) {
                var hitSomething = false
                for (enemy in sys.enemies) {
                    if (!enemy.alive) continue
                    val hitRadius = 18.0 * enemy.scaleMeters
                    if (proj.pos.distanceSqTo(enemy.pos) <= hitRadius * hitRadius) {
                        damageEnemy(
                            enemy = enemy,
                            dmg = proj.damage,
                            isEmp = proj.isEmp,
                            isRepulsor = proj.isRepulsor,
                            isTorpedo = proj.isTorpedo,
                            isShieldBreaker = proj.isShieldBreaker,
                            isThermalShock = proj.isThermalShock,
                            isKinetic = proj.isKinetic,
                            fromPlayer = true
                        )
                        particles.emitSparks((proj.pos - player.pos).toVec3(), 1f, 0.65f, 0.2f, if (proj.isMissile) 14 else 6)
                        if (proj.isRepulsor) {
                            val pushDir = (enemy.pos - player.pos).normalized()
                            enemy.vel = enemy.vel + pushDir * 1_450.0
                        }
                        if (proj.vel.length() > 20_000.0) {
                            // High-velocity Railgun pierces through light craft!
                            proj.damage *= 0.55f
                        } else {
                            hitSomething = true
                            break
                        }
                    }
                }
                if (!hitSomething) {
                    for (creat in sys.spaceCreatures) {
                        if (!creat.alive) continue
                        val crR = 26.0 * creat.scaleMeters
                        if (proj.pos.distanceSqTo(creat.pos) <= crR * crR) {
                            creat.hp -= proj.damage
                            if (creat.isLeviathan) creat.provoked = true
                            particles.emitSparks((proj.pos - player.pos).toVec3(), 0.25f, 0.95f, 0.85f, 8)
                            if (!creat.alive) {
                                player.credits += 900
                                lootPods.add(LootPod("lev_loot_${creat.id}", creat.pos, Vec3d.ZERO, ResourceType.ALIEN_RELICS, 2, 0))
                                showBanner(Localization.text(language, "تم إسقاط لوياثان الفضاء! غنائم حيوية نادرة", "Space Leviathan Defeated! Bio-Relics Dropped!"), 2.8f)
                            }
                            hitSomething = true
                            break
                        }
                    }
                }
                if (!hitSomething) {
                    for (ms in sys.motherships) {
                        if (!ms.alive) continue
                        val msR = 1400.0
                        if (proj.pos.distanceSqTo(ms.pos) <= msR * msR) {
                            if (ms.shield > 0f) ms.shield = (ms.shield - proj.damage).coerceAtLeast(0f)
                            else ms.hp = (ms.hp - proj.damage).coerceAtLeast(0f)
                            particles.emitSparks((proj.pos - player.pos).toVec3(), 0.2f, 0.9f, 1.0f, 10)
                            if (!ms.alive) {
                                player.credits += 3500
                                player.addCargo(ResourceType.ALIEN_RELICS, 2)
                                adjustFactionRep(MajorFaction.EXPLORERS_GUILD, 15, "تدمير سفينة أم معادية", "Alien Mothership Neutralized")
                                showBanner(Localization.text(language, "تم تدمير السفينة الأم الأجنبية! +3500 CR!", "Alien Mothership Destroyed! +3500 CR!"), 3.2f)
                            }
                            hitSomething = true
                            break
                        }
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
                // Multi-faction NPC projectile hits (#301): Security/Allies fight Pirates/Sentinels!
                var hitNpc = false
                for (enemy in sys.enemies) {
                    if (!enemy.alive || enemy.faction == proj.sourceFaction) continue
                    val hitRadius = 18.0 * enemy.scaleMeters
                    if (proj.pos.distanceSqTo(enemy.pos) <= hitRadius * hitRadius) {
                        damageEnemy(enemy, proj.damage * 0.65f, fromPlayer = false)
                        hitNpc = true
                        break
                    }
                }
                if (hitNpc) {
                    it.remove()
                } else if (proj.pos.distanceSqTo(player.pos) <= 180.0 * 180.0) {
                    damagePlayer(proj.damage, sys)
                    particles.emitSparks((proj.pos - player.pos).toVec3(), 1f, 0.25f, 0.25f, 6)
                    it.remove()
                }
            }
        }
    }

    private fun damageEnemy(
        enemy: EnemyShip,
        dmg: Float,
        isEmp: Boolean = false,
        isRepulsor: Boolean = false,
        isTorpedo: Boolean = false,
        isShieldBreaker: Boolean = false,
        isThermalShock: Boolean = false,
        isKinetic: Boolean = false,
        fromPlayer: Boolean = true
    ) {
        enemy.hitFlash = 1.0f
        if (fromPlayer) player.totalHitsCount += 1

        // Section 7 (#327, #328): Attacking System Security or Allied Patrol triggers Notoriety & Bounty!
        if (fromPlayer && (enemy.faction == EnemyFaction.SECURITY || enemy.faction == EnemyFaction.ALLIED_PATROL)) {
            player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
            player.playerBountyCredits += 450
            showBanner(Localization.text(language, "تحذير جنائي! أطلقت النار على قوات الأمن (سمعة إجرامية: ${player.notorietyLevel})!", "CRIME: Fired on Security! Notoriety ${player.notorietyLevel}, Bounty +450 CR!"), 2.8f)
        }

        // Section 7 (#311): EMP Disruptor temporarily cripples shields & systems
        if (isEmp) {
            enemy.empDisabledTimer = 6.5f
            enemy.shield = (enemy.shield - dmg * 2.4f).coerceAtLeast(0f)
            if (fromPlayer) showBanner(Localization.text(language, "صدمة EMP شلّت أنظمة الهدف!", "EMP Disruptor Shocked Enemy Subsystems!"), 1.6f)
        }
        if (isShieldBreaker && enemy.shield > 0f) {
            enemy.shield = (enemy.shield - dmg * 3.5f).coerceAtLeast(0f)
            if (fromPlayer) showBanner(Localization.text(language, "طوربيد كاسر للدروع اخترق الدرع!", "Shield-Breaker Shattered Enemy Shields!"), 1.8f)
        }

        // Section 7 (#303, #326, #332): Weakpoint Strike & Critical Hit Multiplier!
        var mult = 1.0f
        if (enemy.isBoss && (player.targetSubSystem != SubTargetSystem.HULL || isTorpedo || isThermalShock)) {
            mult = 1.75f
            enemy.weakPointFlash = 1.0f
            if (fromPlayer) {
                player.critHitCount += 1
                player.lastCritBannerTimer = 1.4f
            }
        } else if (fromPlayer && Random.nextFloat() < (0.14f + (player.upgrades[UpgradeType.WEAPON] ?: 1) * 0.03f)) {
            mult = 2.0f
            player.critHitCount += 1
            player.lastCritBannerTimer = 1.4f
            showBanner(Localization.text(language, "إصابة حرجة (2x)!", "CRITICAL HIT (2.0x)!"), 1.3f)
        }

        val effectiveDmg = dmg * mult
        var rem = effectiveDmg
        if (enemy.shield > 0f && !enemy.shieldsDisabled) {
            val pierceFrac = if (isTorpedo || (isKinetic && !isRepulsor)) 0.40f else 0f
            val shieldDmg = effectiveDmg * (1f - pierceFrac)
            val shieldHit = if (player.targetSubSystem == SubTargetSystem.SHIELDS) shieldDmg * 1.4f else shieldDmg
            val absorbed = shieldHit.coerceAtMost(enemy.shield)
            enemy.shield -= absorbed
            rem = (effectiveDmg - absorbed).coerceAtLeast(0f)
        }
        if (rem > 0f) {
            val hullDmg = if (isThermalShock || isTorpedo || isKinetic) rem * 1.25f else rem
            when (player.targetSubSystem) {
                SubTargetSystem.ENGINES -> {
                    val wasOnline = !enemy.enginesDisabled
                    enemy.enginesHp = (enemy.enginesHp - hullDmg * 1.15f).coerceAtLeast(0f)
                    enemy.hp -= hullDmg * 0.72f
                    if (wasOnline && enemy.enginesDisabled) {
                        showBanner(Localization.text(language, "تم تعطيل محركات الهدف! سفينة العدو تدور بلا سيطرة", "Target ENGINES Disabled! Target Spinning Out!"), 2.4f)
                    }
                }
                SubTargetSystem.SHIELDS -> {
                    val wasOnline = !enemy.shieldsDisabled
                    enemy.shieldsGenHp = (enemy.shieldsGenHp - hullDmg * 1.15f).coerceAtLeast(0f)
                    enemy.hp -= hullDmg * 0.75f
                    if (wasOnline && enemy.shieldsDisabled) {
                        enemy.shield = 0f
                        showBanner(Localization.text(language, "تم تدمير مولد دروع العدو!", "Target SHIELD GENERATOR Destroyed!"), 2.4f)
                    }
                }
                SubTargetSystem.WEAPONS -> {
                    val wasOnline = !enemy.weaponsDisabled
                    enemy.weaponsHp = (enemy.weaponsHp - hullDmg * 1.15f).coerceAtLeast(0f)
                    enemy.hp -= hullDmg * 0.75f
                    if (wasOnline && enemy.weaponsDisabled) {
                        showBanner(Localization.text(language, "تم تعطيل أسلحة العدو! غير قادر على الإطلاق", "Target WEAPONS Hardpoints Neutralized!"), 2.4f)
                    }
                }
                SubTargetSystem.HULL -> {
                    enemy.hp -= hullDmg
                }
            }
        }
        if (fromPlayer) soundEngine?.playHit()

        // Section 7 (#325): Multi-Phase Boss Transitions (Phase 2 < 65% HP, Phase 3 < 30% HP)
        if (enemy.alive && enemy.isBoss) {
            val hpRatio = enemy.hp / enemy.maxHp.coerceAtLeast(1f)
            if (enemy.bossPhase == 1 && hpRatio < 0.65f) {
                enemy.bossPhase = 2
                enemy.shield = enemy.maxShield * 0.65f
                showBanner(Localization.text(language, "الزعيم: المرحلة القتالية 2 — شحن الدروع ووابل الصواريخ!", "BOSS PHASE 2: Emergency Shields & Missile Barrage!"), 3.0f)
            } else if (enemy.bossPhase == 2 && hpRatio < 0.30f) {
                enemy.bossPhase = 3
                showBanner(Localization.text(language, "الزعيم: المرحلة النهائية 3 — هياج المفاعل!", "BOSS PHASE 3: Overdrive Enrage Mode!"), 3.0f)
            }
        }

        // Section 7 (#321): Pirate Surrender & Ransom Offer when badly damaged (keep alive until accepted or destroyed)
        if (fromPlayer && enemy.alive && !enemy.isBoss && enemy.faction == EnemyFaction.PIRATE &&
            !enemy.cargoDemanded && enemy.hp < enemy.maxHp * 0.28f && player.lastPirateDemandId == null
        ) {
            enemy.cargoDemanded = true
            player.lastPirateDemandId = enemy.id
            pirateRansomCredits = (enemy.bountyCredits * 0.85f).toInt().coerceAtLeast(180)
            showBanner(
                Localization.text(
                    language,
                    "القرصان يستسلم ويعرض فدية $pirateRansomCredits CR للنجاة!",
                    "Raider Surrenders! Offering $pirateRansomCredits CR Ransom!"
                ),
                3.4f
            )
        }

        if (!enemy.alive) {
            particles.emitExplosion((enemy.pos - player.pos).toVec3(), if (enemy.isBoss) 55 else 26, if (enemy.isBoss) 10f else 5f)
            soundEngine?.playExplosion()
            if (player.lastPirateDemandId == enemy.id) {
                player.lastPirateDemandId = null
                pirateRansomCredits = 0
            }

            if (fromPlayer) {
                // Section 7 (#333): Killstreak Multiplier Bonus!
                player.killStreak += 1
                player.killStreakTimer = 24f
                val streakMult = 1.0f + ((player.killStreak - 1).coerceIn(0, 5) * 0.25f)
                val totalReward = (enemy.bountyCredits * streakMult).toInt()
                player.credits += totalReward
                player.enemiesDefeatedCount += 1
                gainXp(if (enemy.isBoss) 380 else 100)
                advanceMission(MissionType.BOUNTY, 1)

                val eName = Localization.text(language, enemy.nameAr, enemy.nameEn)
                val streakTag = if (player.killStreak >= 2) " [${player.killStreak}x STREAK!]" else ""
                showBanner(
                    Localization.text(
                        language,
                        "تم إسقاط $eName!$streakTag +$totalReward رصيد",
                        "Destroyed $eName!$streakTag +$totalReward CR"
                    )
                )

                // Section 8 (#355, #393): Faction Reputation & Immediate Trader Protection Reward
                if (enemy.faction == EnemyFaction.PIRATE || enemy.faction == EnemyFaction.SENTINEL) {
                    val sys = currentSystem()
                    if (!sys.controllingFaction.isOutlaw) {
                        adjustFactionRep(sys.controllingFaction, 5, "حماية النظام", "Sector Defense", silent = true)
                    }
                    adjustFactionRep(MajorFaction.CORSAIR_CLANS, -4, "قتال القراصنة", "Corsair Skirmish", silent = true)
                    val distressTrader = sys.envoyShips.firstOrNull { it.kind == EnvoyKind.TRADER_DISTRESS && it.alive && !it.helped && it.pos.distanceTo(enemy.pos) < 28_000.0 }
                    if (distressTrader != null) {
                        distressTrader.helped = true
                        player.activeTraderDistressId = null
                        player.credits += 650
                        adjustFactionRep(MajorFaction.INDEPENDENT_TRADERS, 10, "حماية قافلة تاجر", "Merchant Distress Saved", silent = true)
                        showBanner(Localization.text(language, "شكراً لحماية القافلة! التاجر يمنحك مكافأة +650 CR!", "Merchant Saved! Immediate Protection Bounty +650 CR!"), 3.0f)
                    }
                }
            }

            val debCount = if (enemy.isBoss) 4 else 2
            for (di in 0 until debCount) {
                val dir = Vec3d(Random.nextDouble() - 0.5, Random.nextDouble() - 0.5, Random.nextDouble() - 0.5).normalized()
                debrisChunks.add(
                    DebrisChunk(
                        id = "deb_${enemy.id}_$di",
                        pos = enemy.pos + dir * 35.0,
                        vel = enemy.vel * 0.4 + dir * (120.0 + Random.nextDouble() * 180.0),
                        scaleMeters = if (enemy.isBoss) 18f else 9f,
                        rotAxis = Vec3(Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f, Random.nextFloat() - 0.5f).normalized(),
                        rotSpeed = 0.8f + Random.nextFloat() * 1.4f
                    )
                )
            }

            if (enemy.isBoss) {
                shockwaves.add(ShockwaveRing(enemy.pos, 40.0, 3_600.0, 1.8f, 1.8f, Vec3(1.0f, 0.62f, 0.20f)))
                val pushVec = player.pos - enemy.pos
                val pDist = pushVec.length()
                if (pDist < 12_000.0 && pDist > 1.0) {
                    val pushMag = ((12_000.0 - pDist) / 12_000.0) * 950.0
                    player.vel = player.vel + (pushVec / pDist) * pushMag
                }
            }

            val dropType = when {
                enemy.isBoss || enemy.faction == EnemyFaction.SENTINEL -> ResourceType.ALIEN_RELICS
                else -> ResourceType.DARK_MATTER
            }
            lootPods.add(
                LootPod(
                    id = "loot_enemy_${enemy.id}_${totalTime.toInt()}",
                    pos = enemy.pos,
                    vel = Vec3d(0.0, 20.0, 0.0),
                    resourceType = dropType,
                    resourceAmount = if (enemy.isBoss) 4 else 1,
                    credits = (enemy.bountyCredits / 2).coerceAtLeast(100)
                )
            )
        }
    }

    private fun damagePlayer(dmg: Float, sys: StarSystem) {
        player.hitFlash = 1.0f
        player.shieldRegenDelay = 3.2f
        val empShieldSave = 1.0f - (player.empHardeningLevel * 0.12f).coerceAtMost(0.45f)
        val shieldMitigation = (if (player.powerFocus == PowerFocus.SYS) 0.78f else 1.0f) * empShieldSave
        var rem = dmg
        if (player.shield > 0f && player.shieldsPowered) {
            val eff = rem * shieldMitigation
            val absorbed = eff.coerceAtMost(player.shield)
            player.shield -= absorbed
            rem = (eff - absorbed).coerceAtLeast(0f)
        }
        if (rem > 0f) {
            player.hull -= rem
            // Section 6 (#269): Canopy Crack when hull is critically damaged without shields
            if (!player.canopyCracked && player.hull < player.maxHull() * 0.35f && Random.nextFloat() < 0.45f) {
                player.canopyCracked = true
                player.canopyOxygenTimer = 120f
                soundEngine?.playCanopyCrack()
                showBanner(
                    Localization.text(
                        language,
                        "تحذير حرج: تصدع زجاج قمرة القيادة! تسرب الأكسجين 120 ثانية!",
                        "CRITICAL: CANOPY BREACHED! Emergency O2 Reserve 120s!"
                    ),
                    3.8f
                )
            }
        }
        soundEngine?.playHit()

        if (player.hull <= 0f) {
            // Section 6 (#278, #279): Escape Pod Ejection & Insurance Rebuy Recovery
            particles.emitExplosion(Vec3.ZERO, 32, 6f)
            soundEngine?.playExplosion()
            player.escapePodCount += 1
            val insurancePenalty = if (player.shipInsurancePaid) (player.hullType.price * 0.05).toInt() else (player.hullType.price * 0.15).toInt()
            if (insurancePenalty > 0 && player.credits >= insurancePenalty) {
                player.credits -= insurancePenalty
            }
            player.pos = initialSpawnPos(sys)
            player.vel = Vec3d.ZERO
            player.supercruiseActive = false
            player.autopilotActive = false
            player.canopyCracked = false
            player.canopyOxygenTimer = 120f
            player.heat = 20f
            player.hull = player.maxHull() * (if (player.shipInsurancePaid) 0.90f else 0.55f)
            player.shield = player.maxShield()
            player.fuel = player.maxFuelCapacity() * 0.85f
            showBanner(
                Localization.text(
                    language,
                    "إجلاء بكبسولة الهروب (#${player.escapePodCount})! إعادة بناء بالتأمين (-$insurancePenalty CR)",
                    "Escape Pod Ejected (#${player.escapePodCount})! Insurance Rebuy (-$insurancePenalty CR)"
                ),
                4.2f
            )
        }
    }

    private fun updateEnemies(dt: Float, sys: StarSystem) {
        var hostileNearStationCount = 0
        val mainStation = sys.stations.firstOrNull()

        for (enemy in sys.enemies) {
            if (!enemy.alive) continue
            if (enemy.hitFlash > 0f) enemy.hitFlash = (enemy.hitFlash - dt * 5f).coerceAtLeast(0f)
            if (enemy.weakPointFlash > 0f) enemy.weakPointFlash = (enemy.weakPointFlash - dt * 3f).coerceAtLeast(0f)
            if (enemy.chaffActiveTimer > 0f) enemy.chaffActiveTimer = (enemy.chaffActiveTimer - dt).coerceAtLeast(0f)
            if (enemy.empDisabledTimer > 0f) enemy.empDisabledTimer = (enemy.empDisabledTimer - dt).coerceAtLeast(0f)
            if (enemy.dragSlowTimer > 0f) enemy.dragSlowTimer = (enemy.dragSlowTimer - dt).coerceAtLeast(0f)
            if (enemy.scbCooldown > 0f) enemy.scbCooldown -= dt
            if (enemy.enginesDisabled || enemy.empDisabledTimer > 0f) {
                enemy.spinOutAngle += dt * 4.2f
            }

            val hostileToPlayer = isHostileToPlayer(enemy)
            val toPlayer = player.pos - enemy.pos
            val dist = toPlayer.length()
            val nearStation = mainStation != null && enemy.pos.distanceTo(mainStation.pos) < 8_500.0
            if (hostileToPlayer && nearStation) hostileNearStationCount += 1

            // Section 7 (#323, #324): Enemy Chaff & Shield Cell Bank (SCB) Countermeasures
            if (!enemy.isBoss && enemy.rank in listOf(EnemyRank.VETERAN, EnemyRank.ELITE, EnemyRank.SENTINEL)) {
                if (enemy.scbCooldown <= 0f && enemy.shield <= 5f && enemy.hp < enemy.maxHp * 0.7f && enemy.empDisabledTimer <= 0f) {
                    enemy.scbCooldown = 999f
                    enemy.shield = enemy.maxShield * 0.65f
                }
                if (enemy.chaffCooldown <= 0f && enemy.hp < enemy.maxHp * 0.85f && dist < 14_000.0) {
                    enemy.chaffActiveTimer = 3.5f
                    enemy.chaffCooldown = 14f
                }
            }
            if (enemy.chaffCooldown > 0f) enemy.chaffCooldown -= dt

            // Section 7 (#320): Critically damaged Raiders may attempt High-Wake FSD Escape!
            if (hostileToPlayer && !enemy.isBoss && enemy.faction == EnemyFaction.PIRATE &&
                !enemy.enginesDisabled && enemy.empDisabledTimer <= 0f &&
                enemy.hp < enemy.maxHp * 0.14f && enemy.cargoDemanded && Random.nextFloat() < dt * 0.18f
            ) {
                highWakes.add(
                    HighWakeAnomaly(
                        id = "wake_${enemy.id}_${totalTime.toInt()}",
                        pos = enemy.pos,
                        targetSystemIndex = (sys.index + 1) % storySystems.size,
                        fugitiveNameAr = enemy.nameAr,
                        fugitiveNameEn = enemy.nameEn,
                        bountyBonus = enemy.bountyCredits
                    )
                )
                enemy.hp = 0f
                showBanner(Localization.text(language, "هرب القرصان بقفزة FSD تاركاً أثر موجة عالية!", "Raider Escaped via High-Wake FSD! Scan Wake to Track!"), 2.8f)
                continue
            }

            // Section 7 (#301): Multi-Faction Fleet Target Selection (Allies fight Pirates; Pirates fight Allies OR Player)
            val npcRival = sys.enemies.firstOrNull { other ->
                other.alive && other !== enemy && (
                    ((enemy.faction == EnemyFaction.ALLIED_PATROL || enemy.faction == EnemyFaction.SECURITY) &&
                        (other.faction == EnemyFaction.PIRATE || other.faction == EnemyFaction.SENTINEL) &&
                        other.pos.distanceTo(enemy.pos) < 22_000.0) ||
                    ((enemy.faction == EnemyFaction.PIRATE || enemy.faction == EnemyFaction.SENTINEL) &&
                        (other.faction == EnemyFaction.ALLIED_PATROL || other.faction == EnemyFaction.SECURITY) &&
                        other.pos.distanceTo(enemy.pos) < 16_000.0)
                )
            }

            val stealthRadius = when {
                player.cloakTimer > 0f -> 900.0
                player.silentRunning -> 2_200.0
                else -> 52_000.0
            }

            val nearestAstCover = if (enemy.shield <= 0f && enemy.hp < enemy.maxHp * 0.45f) {
                sys.asteroids.filter { it.alive && it.pos.distanceTo(enemy.pos) < 6_500.0 }.minByOrNull { it.pos.distanceSqTo(enemy.pos) }
            } else null

            enemy.aiState = when {
                enemy.cargoDemanded || (nearStation && enemy.faction == EnemyFaction.PIRATE) ||
                    (enemy.shield <= 0f && enemy.hp < enemy.maxHp * 0.28f && dist < 8_000.0) -> EnemyAiState.EVADE
                (hostileToPlayer && dist < stealthRadius && !player.supercruiseActive) || npcRival != null -> EnemyAiState.ENGAGE
                else -> EnemyAiState.PATROL
            }

            val combatTargetPos: Vec3d
            val combatTargetVel: Vec3d
            val firingAtPlayer: Boolean
            if (npcRival != null && (!hostileToPlayer || npcRival.pos.distanceSqTo(enemy.pos) < dist * dist)) {
                combatTargetPos = npcRival.pos
                combatTargetVel = npcRival.vel
                firingAtPlayer = false
            } else {
                combatTargetPos = player.pos
                combatTargetVel = player.vel
                firingAtPlayer = hostileToPlayer
            }

            val toTarget = combatTargetPos - enemy.pos
            val targetDist = toTarget.length()
            val desiredDir: Vec3d
            val baseSpeed: Double
            when (enemy.aiState) {
                EnemyAiState.PATROL -> {
                    enemy.patrolAngle += dt * 0.25f
                    val patrolTarget = enemy.homeAnchor + Vec3d(
                        cos(enemy.patrolAngle.toDouble()) * 6_500.0,
                        0.0,
                        sin(enemy.patrolAngle.toDouble()) * 6_500.0
                    )
                    desiredDir = (patrolTarget - enemy.pos).normalized()
                    baseSpeed = 650.0
                }
                EnemyAiState.ENGAGE -> {
                    desiredDir = if (enemy.isSniper && targetDist < 9_500.0) {
                        -toTarget.normalized()
                    } else if (targetDist > 4_200.0) {
                        toTarget.normalized()
                    } else {
                        toTarget.normalized().cross(Vec3d.UP).normalized()
                    }
                    baseSpeed = when {
                        enemy.isBoss -> if (enemy.bossPhase == 3) 1_250.0 else 950.0
                        enemy.isSniper -> 1_100.0
                        else -> 1_380.0
                    }
                }
                EnemyAiState.EVADE -> {
                    desiredDir = if (nearestAstCover != null) {
                        val awayDir = (nearestAstCover.pos - player.pos).normalized()
                        (nearestAstCover.pos + awayDir * (nearestAstCover.radiusMeters + 350.0) - enemy.pos).normalized()
                    } else {
                        (enemy.pos - player.pos).normalized()
                    }
                    baseSpeed = 1_550.0
                }
            }
            val speed = when {
                enemy.enginesDisabled || enemy.empDisabledTimer > 0f -> baseSpeed * 0.14
                enemy.dragSlowTimer > 0f -> baseSpeed * 0.45
                else -> baseSpeed
            }

            val targetQ = Quat.lookRotation(desiredDir.toVec3(), Vec3.UP)
            enemy.orientation = enemy.orientation.slerp(targetQ, (dt * 2.5f).coerceIn(0f, 1f))
            enemy.prevVel = enemy.vel
            enemy.vel = enemy.vel.lerp(enemy.orientation.forwardDouble() * speed, (dt * 2.4).coerceIn(0.0, 1.0))
            enemy.accel = (enemy.vel - enemy.prevVel) / dt.toDouble().coerceAtLeast(0.001)
            enemy.pos = enemy.pos + enemy.vel * dt.toDouble()

            enemy.fireCooldown -= dt
            val fireRange = if (enemy.isSniper) 32_000.0 else 19_000.0
            if (!enemy.weaponsDisabled && enemy.empDisabledTimer <= 0f && !enemy.cargoDemanded &&
                enemy.aiState == EnemyAiState.ENGAGE && targetDist < fireRange && enemy.fireCooldown <= 0f
            ) {
                enemy.fireCooldown = when {
                    enemy.isBoss && enemy.bossPhase == 3 -> 0.35f
                    enemy.isBoss -> 0.55f
                    enemy.isSniper -> 2.1f
                    else -> 1.25f + Random.nextFloat() * 0.5f
                }
                val aim = (combatTargetPos + combatTargetVel * 0.35 - enemy.pos).normalized()
                val fireHoming = (enemy.isBoss || sys.dangerLevel >= 3) && Random.nextFloat() < (if (enemy.bossPhase >= 2) 0.42f else 0.22f)
                val projSpd = if (enemy.isSniper) 17_500.0 else if (fireHoming) 5_600.0 else 7_200.0
                val projCol = when (enemy.faction) {
                    EnemyFaction.ALLIED_PATROL, EnemyFaction.SECURITY -> Vec3(0.25f, 0.85f, 1.0f)
                    EnemyFaction.SENTINEL -> Vec3(0.85f, 0.35f, 1.0f)
                    EnemyFaction.PIRATE -> if (fireHoming) Vec3(1.0f, 0.55f, 0.12f) else if (enemy.isSniper) Vec3(0.4f, 1.0f, 1.0f) else Vec3(1.0f, 0.22f, 0.25f)
                }
                projectiles.add(
                    Projectile(
                        pos = enemy.pos + aim * (30.0 * enemy.scaleMeters),
                        vel = aim * projSpd,
                        isPlayer = false,
                        isMissile = fireHoming,
                        targetEnemyId = if (fireHoming && firingAtPlayer) "player" else null,
                        damage = if (fireHoming) 26f else if (enemy.isBoss) 18f else if (enemy.isSniper) 24f else 9f + sys.dangerLevel * 2.2f,
                        life = if (fireHoming) 4.2f else 2.8f,
                        color = projCol,
                        isKinetic = enemy.isSniper || fireHoming,
                        isThermal = !enemy.isSniper && !fireHoming,
                        sourceFaction = enemy.faction
                    )
                )
            }
        }
        player.stationUnderSiege = hostileNearStationCount > 0
        player.fleetBattleActive = sys.enemies.any { it.alive && (it.faction == EnemyFaction.SECURITY || it.faction == EnemyFaction.ALLIED_PATROL) } &&
            sys.enemies.any { it.alive && (it.faction == EnemyFaction.PIRATE || it.faction == EnemyFaction.SENTINEL) }
    }

    // =========================================================================
    // Section 7: Space Combat Mines, Gravity Bombs, High-Wakes, Ramming & Station Defense
    // =========================================================================

    private fun updateSection7Systems(dt: Float, sys: StarSystem) {
        // 1. Station No-Fire Zone & Automated Defense Turrets (#337, #341, #347)
        val st = sys.stations.firstOrNull()
        noFireZoneActive = st != null && st.pos.distanceTo(player.pos) < 3_800.0
        if (st != null && stationTurretCooldown <= 0f) {
            val targetThreat = if (player.notorietyLevel >= 2 && st.pos.distanceTo(player.pos) < 6_500.0) {
                null to true
            } else {
                val pirate = sys.enemies.firstOrNull { it.alive && it.faction == EnemyFaction.PIRATE && it.pos.distanceTo(st.pos) < 9_000.0 }
                pirate to false
            }
            if (targetThreat.second) {
                stationTurretCooldown = 1.2f
                val aim = (player.pos - st.pos).normalized()
                projectiles.add(
                    Projectile(
                        pos = st.pos + aim * 450.0,
                        vel = aim * 9_500.0,
                        isPlayer = false,
                        isMissile = false,
                        targetEnemyId = null,
                        damage = 16f,
                        life = 2.0f,
                        color = Vec3(1.0f, 0.35f, 0.2f),
                        sourceFaction = EnemyFaction.SECURITY
                    )
                )
            } else if (targetThreat.first != null) {
                val p = targetThreat.first!!
                stationTurretCooldown = 0.85f
                val aim = (p.pos - st.pos).normalized()
                projectiles.add(
                    Projectile(
                        pos = st.pos + aim * 450.0,
                        vel = aim * 10_000.0,
                        isPlayer = true,
                        isMissile = false,
                        targetEnemyId = null,
                        damage = 28f,
                        life = 2.2f,
                        color = Vec3(0.25f, 1.0f, 0.65f),
                        sourceFaction = EnemyFaction.SECURITY
                    )
                )
            }
        }

        // 2. Deployed Space Mines & Gravity Vortex Bombs (#310, #339)
        val hzIt = deployedHazards.iterator()
        while (hzIt.hasNext()) {
            val hz = hzIt.next()
            hz.life -= dt
            if (hz.life <= 0f) {
                if (hz.isGravityBomb) {
                    shockwaves.add(ShockwaveRing(hz.pos, 40.0, 2_200.0, 1.2f, 1.2f, Vec3(0.65f, 0.3f, 1.0f)))
                    for (e in sys.enemies) {
                        if (e.alive && isHostileToPlayer(e) && e.pos.distanceTo(hz.pos) < hz.radiusMeters) {
                            damageEnemy(e, 175f, isThermalShock = true, fromPlayer = true)
                        }
                    }
                    soundEngine?.playExplosion()
                }
                hzIt.remove()
                continue
            }

            if (hz.isGravityBomb) {
                for (e in sys.enemies) {
                    if (!e.alive || !isHostileToPlayer(e)) continue
                    val rel = hz.pos - e.pos
                    val d = rel.length()
                    if (d in 120.0..hz.radiusMeters) {
                        e.pos = e.pos + (rel / d) * (720.0 * dt)
                        e.dragSlowTimer = 2.0f
                    }
                }
            } else {
                val victim = sys.enemies.firstOrNull { it.alive && isHostileToPlayer(it) && it.pos.distanceTo(hz.pos) <= hz.radiusMeters }
                if (victim != null) {
                    particles.emitExplosion((hz.pos - player.pos).toVec3(), 26, 6f)
                    soundEngine?.playExplosion()
                    for (e in sys.enemies) {
                        if (e.alive && isHostileToPlayer(e) && e.pos.distanceTo(hz.pos) <= hz.radiusMeters * 1.4) {
                            damageEnemy(e, 145f, isKinetic = true, fromPlayer = true)
                        }
                    }
                    hzIt.remove()
                }
            }
        }

        // 3. Expire High-Wake FSD Anomalies (#320)
        val wkIt = highWakes.iterator()
        while (wkIt.hasNext()) {
            val wk = wkIt.next()
            wk.life -= dt
            if (wk.life <= 0f) wkIt.remove()
        }

        // 4. Tactical Ramming Shield Bash (#334)
        if (!player.supercruiseActive && player.vel.length() > 750.0) {
            for (e in sys.enemies) {
                if (!e.alive || !isHostileToPlayer(e)) continue
                val colR = 24.0 * e.scaleMeters
                if (player.pos.distanceTo(e.pos) < colR) {
                    val push = (e.pos - player.pos).normalized()
                    e.pos = player.pos + push * (colR + 80.0)
                    val ramDmg = ((player.totalMassTons() / 35.0) * (player.vel.length() / 240.0)).toFloat().coerceIn(25f, 180f)
                    damageEnemy(e, ramDmg, fromPlayer = true)
                    damagePlayer(if (player.shield > 15f) 10f else 22f, sys)
                    soundEngine?.playExplosion()
                    showBanner(Localization.text(language, "صدمة دروع تكتيكية! ضرر ${ramDmg.toInt()} للعدو!", "Tactical Ramming Bash! ${ramDmg.toInt()} Damage!"), 1.8f)
                    break
                }
            }
        }
    }

    // =========================================================================
    // Section 8: Alien Civilizations, Factions, Living Space, Envoys & GalNet
    // =========================================================================

    private fun updateSection8Systems(dt: Float, sys: StarSystem) {
        // 1. Living Space Creatures: Void Whales & Defensive Leviathans (#372)
        for (c in sys.spaceCreatures) {
            if (!c.alive) continue
            c.swimPhase += dt * (if (c.isLeviathan) 2.2f else 1.4f)
            val anchor = sys.stations.firstOrNull()?.pos ?: Vec3d(1.0 * AstronomicalUnits.AU_METERS, 0.0, 0.0)
            if (c.isLeviathan && c.provoked) {
                val toP = player.pos - c.pos
                val dist = toP.length()
                val dir = if (dist > 1.0) toP / dist else Vec3d.FORWARD
                c.orientation = c.orientation.slerp(Quat.lookRotation(dir.toVec3(), Vec3.UP), (dt * 1.8f).coerceIn(0f, 1f))
                c.vel = dir * 820.0
                c.pos = c.pos + c.vel * dt.toDouble()
                if (dist < 4_200.0 && Random.nextFloat() < dt * 0.45f) {
                    projectiles.add(
                        Projectile(
                            pos = c.pos + dir * 240.0,
                            vel = dir * 6_200.0,
                            isPlayer = false,
                            isMissile = false,
                            targetEnemyId = null,
                            damage = 19f,
                            life = 2.6f,
                            color = Vec3(0.18f, 0.96f, 0.85f),
                            isThermalShock = true,
                            sourceFaction = EnemyFaction.SENTINEL
                        )
                    )
                }
            } else {
                val swimDir = Vec3d(cos(c.swimPhase.toDouble() * 0.15), sin(c.swimPhase.toDouble() * 0.4) * 0.12, sin(c.swimPhase.toDouble() * 0.15)).normalized()
                c.orientation = c.orientation.slerp(Quat.lookRotation(swimDir.toVec3(), Vec3.UP), (dt * 1.2f).coerceIn(0f, 1f))
                c.vel = swimDir * (if (c.isLeviathan) 240.0 else 170.0)
                c.pos = c.pos + c.vel * dt.toDouble()
                if (c.pos.distanceTo(anchor) > 120_000.0) {
                    c.pos = anchor + (c.pos - anchor).normalized() * 35_000.0
                }
            }
        }

        // 2. Alien Motherships in Deep / Black Hole / Rogue AI Sectors (#361)
        for (ms in sys.motherships) {
            if (!ms.alive) continue
            ms.pulseTimer += dt
            ms.orientation = Quat.fromAxisAngle(Vec3.UP, ms.pulseTimer * 0.18f)
            if (ms.isHostile && !player.supercruiseActive && ms.pos.distanceTo(player.pos) < 18_000.0) {
                if (Random.nextFloat() < dt * 0.35f) {
                    val aim = (player.pos - ms.pos).normalized()
                    projectiles.add(
                        Projectile(
                            pos = ms.pos + aim * 600.0,
                            vel = aim * 7_500.0,
                            isPlayer = false,
                            isMissile = false,
                            targetEnemyId = null,
                            damage = 22f,
                            life = 3.0f,
                            color = Vec3(0.95f, 0.25f, 0.72f),
                            isEmp = true,
                            sourceFaction = EnemyFaction.SENTINEL
                        )
                    )
                }
            }
        }

        // 3. NPC Envoy Ships: Core Pilgrims, Diplomats, Distress Traders & Named Aces (#382, #388, #389, #393)
        val anchor = sys.stations.firstOrNull()?.pos ?: Vec3d.ZERO
        for (env in sys.envoyShips) {
            if (!env.alive) continue
            env.orbitAngle += dt * 0.08f
            val rOrb = when (env.kind) {
                EnvoyKind.PILGRIM -> 9_500.0
                EnvoyKind.DIPLOMAT -> 6_200.0
                EnvoyKind.TRADER_DISTRESS -> 15_500.0
                EnvoyKind.NAMED_ACE -> 12_500.0
            }
            val nextPos = anchor + Vec3d(cos(env.orbitAngle.toDouble()) * rOrb, sin(env.orbitAngle.toDouble() * 2.0) * 600.0, sin(env.orbitAngle.toDouble()) * rOrb)
            val moveDir = (nextPos - env.pos).normalized()
            env.orientation = env.orientation.slerp(Quat.lookRotation(moveDir.toVec3(), Vec3.UP), (dt * 2f).coerceIn(0f, 1f))
            env.vel = moveDir * 320.0
            env.pos = nextPos
            if (env.kind == EnvoyKind.TRADER_DISTRESS && !env.helped && env.pos.distanceTo(player.pos) < 14_000.0) {
                player.activeTraderDistressId = env.id
            }
        }

        // 4. Hyperdiction Event during Supercruise near Deep/Alien Sectors (#362)
        if (player.supercruiseActive && player.hyperdictionCooldown <= 0f &&
            (sys.controllingFaction == MajorFaction.AURELIAN_CONSORTIUM || sys.starKind == StarKind.BLACK_HOLE || (player.cargo[ResourceType.ALIEN_RELICS] ?: 0) > 0)
        ) {
            if (Random.nextFloat() < dt * 0.015f) {
                player.hyperdictionCooldown = 140f
                player.hyperdictionTimer = 6.5f
                player.supercruiseActive = false
                player.vel = Vec3d.ZERO
                if (sys.motherships.isEmpty()) {
                    sys.motherships.add(
                        AlienMothership(
                            id = "hyper_${totalTime.toInt()}",
                            nameAr = "كيان أوريليا المعترض (Hyperdiction)",
                            nameEn = "Unknown Hyperdiction Mothership",
                            pos = player.pos + player.orientation.forwardDouble() * 2_800.0,
                            isHostile = false
                        )
                    )
                }
                soundEngine?.playEmp()
                showBanner(Localization.text(language, "تحذير Hyperdiction! كيان فضائي سحبك من السوبركروز!", "HYPERDICTION ALERT! Unknown Entity Pulled You Out of Supercruise!"), 3.8f)
            }
        }

        // 5. Personalized Station ATC Greeting based on Standing (#391)
        val mainSt = sys.stations.firstOrNull()
        if (mainSt != null && stationGreetingSentForSeed != sys.seed && mainSt.pos.distanceTo(player.pos) <= mainSt.dockRangeMeters) {
            stationGreetingSentForSeed = sys.seed
            val tier = player.factionTier(sys.controllingFaction)
            val greetMsg = when {
                player.notorietyLevel > 0 || tier == FactionStandingTier.HOSTILE ->
                    Localization.text(language, "برج المراقبة: راقبوا هذا المشتبه به! حظر الأسلحة مُفعّل!", "ATC: Watch this suspect closely — weapons lock active!")
                tier == FactionStandingTier.ALLIED || tier == FactionStandingTier.FRIENDLY ->
                    Localization.text(language, "برج المراقبة: أهلاً بالبطل الحليف! خصم ${tier.discountPct}% بانتظارك", "ATC: Welcome Allied Hero! ${tier.discountPct}% Docking Discount Active!")
                else ->
                    Localization.text(language, "برج المراقبة: مسموح لك بالاقتراب من ${mainSt.nameAr}", "ATC: Cleared for approach at ${mainSt.nameEn}")
            }
            showBanner(greetMsg, 3.2f)
        }

        // 6. Mining Syndicate Asteroid Security Protection (#364)
        if (player.miningSyndicateMember && sys.asteroids.any { it.alive && it.pos.distanceTo(player.pos) < 8_000.0 }) {
            val nearPirate = sys.enemies.firstOrNull { it.alive && it.faction == EnemyFaction.PIRATE && it.pos.distanceTo(player.pos) < 12_000.0 }
            if (nearPirate != null && Random.nextFloat() < dt * 0.4f) {
                nearPirate.hp -= 12f
                if (player.shield < player.maxShield()) player.shield = (player.shield + dt * 5f).coerceAtMost(player.maxShield())
            }
        }

        // 7. Festival Race Timer (#397)
        if (festivalRaceActive) {
            festivalRaceTimer += dt
            val gatePos = mainSt?.pos?.plus(Vec3d(cos(festivalCheckpointsHit * 1.4) * 5_500.0, 400.0, sin(festivalCheckpointsHit * 1.4) * 5_500.0))
            if (gatePos != null && player.pos.distanceTo(gatePos) < 1_400.0) {
                festivalCheckpointsHit += 1
                soundEngine?.playPickup()
                if (festivalCheckpointsHit >= 5) {
                    festivalRaceActive = false
                    player.credits += 1200
                    adjustFactionRep(sys.controllingFaction, 12, "بطل سباق المهرجان المجري", "Galactic Festival Winner")
                    showBanner(Localization.text(language, "فزت بسباق المهرجان المجري! +1200 CR وسمعة!", "Galactic Festival Race Won! +1200 CR & Rep!"), 3.2f)
                } else {
                    showBanner(Localization.text(language, "بوابة المهرجان $festivalCheckpointsHit/5!", "Festival Gate $festivalCheckpointsHit/5!"), 1.5f)
                }
            }
        }

        // 8. Dynamic Border Wars & GalNet News Feed Tick (#357, #359)
        borderWarTickTimer -= dt
        if (borderWarTickTimer <= 0f) {
            borderWarTickTimer = 55f
            advanceBorderWarTick()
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
            val scoopRadius = if (player.cargoScoopOpen) 6_800.0 else 2_800.0
            val pullSpeed = if (player.cargoScoopOpen) 2_600.0 else 1_650.0
            if (dist < scoopRadius && dist > 1.0) {
                pod.vel = pod.vel.lerp(toPlayer.normalized() * pullSpeed, (dt * 5.5).coerceIn(0.0, 1.0))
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

    fun nearestWormholeInRange(): NaturalWormhole? {
        return currentSystem().wormholes.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.triggerRangeMeters
        }
    }

    fun enterNearestWormhole(): Boolean = synchronized(stateLock) {
        val wh = nearestWormholeInRange() ?: return false
        if (warpTimer > 0f) return false
        val summary = if (wh.targetSystemIndex in storySystems.indices) {
            val s = storySystems[wh.targetSystemIndex]
            StarSummary(
                seed = s.seed, storyIndex = s.index,
                nameAr = s.nameAr, nameEn = s.nameEn,
                descAr = s.descAr, descEn = s.descEn,
                spectralClass = s.spectralClass, starKind = s.starKind,
                dangerLevel = s.dangerLevel, galPosLy = s.galPosLy,
                sunRadiusMeters = s.sunRadiusMeters, starCoreColor = s.starCoreColor,
                starEdgeColor = s.starEdgeColor, sunLightColor = s.sunLightColor,
                nebulaA = s.nebulaA, nebulaB = s.nebulaB,
                tempKelvin = s.tempKelvin, massSolar = s.massSolar,
                luminositySolar = s.luminositySolar, ageBillionYears = s.ageBillionYears,
                controllingFaction = s.controllingFaction, econState = s.econState,
                lawLevel = s.lawLevel, requiresPermit = s.requiresPermit, permitFaction = s.permitFaction
            )
        } else {
            // Procedural sector destination via deterministic Einstein-Rosen bridge
            val rng = Random(wh.targetSystemSeed)
            val galPos = Vec3d(
                (rng.nextDouble() - 0.5) * 35_000.0,
                (rng.nextDouble() - 0.5) * 800.0,
                (rng.nextDouble() - 0.5) * 35_000.0
            )
            StarSummary(
                seed = wh.targetSystemSeed,
                storyIndex = -1,
                nameAr = "قطاع دودي بعيد #${kotlin.math.abs(wh.targetSystemSeed % 999)}",
                nameEn = "Wormhole Sector #${kotlin.math.abs(wh.targetSystemSeed % 999)}",
                descAr = "نظام بعيد تم الوصول إليه عبر جسر أينشتاين-روزن",
                descEn = "Remote star system reached via Einstein-Rosen bridge",
                spectralClass = "QSO-WH",
                starKind = StarKind.WOLF_RAYET,
                dangerLevel = 4,
                galPosLy = galPos,
                sunRadiusMeters = AstronomicalUnits.SUN_RADIUS_METERS * 3.8,
                starCoreColor = Vec3(0.75f, 0.96f, 1.0f),
                starEdgeColor = Vec3(0.48f, 0.35f, 1.0f),
                sunLightColor = Vec3(0.84f, 0.94f, 1.0f),
                nebulaA = Vec3(0.18f, 0.08f, 0.38f),
                nebulaB = Vec3(0.22f, 0.72f, 0.96f)
            )
        }
        val started = triggerWarpToSummary(summary, freeJump = true)
        if (started) player.wormholesTraversedCount += 1
        return started
    }

    fun nearestOrbitalPlanet(): Planet? {
        return currentSystem().planets.firstOrNull {
            it.pos.distanceTo(player.pos) <= it.orbitalScanRangeMeters()
        }
    }

    fun nearestSignalBeaconInRange(): SignalBeacon? {
        return currentSystem().signalBeacons.firstOrNull {
            !it.salvaged && it.pos.distanceTo(player.pos) <= it.interactRangeMeters
        }
    }

    fun salvageNearestSignal() {
        synchronized(stateLock) {
            val sb = nearestSignalBeaconInRange() ?: return
            sb.salvaged = true
            player.credits += sb.rewardCredits
            val added = player.addCargo(sb.rewardResource, sb.rewardAmount)
            player.fuel = (player.fuel + 30f).coerceAtMost(player.maxFuel)
            player.signalsRescuedCount += 1
            gainXp(140)
            soundEngine?.playScanComplete()
            val rName = Localization.text(language, sb.rewardResource.nameAr, sb.rewardResource.nameEn)
            showBanner(
                Localization.text(
                    language,
                    "تم استرجاع الحطام: +${sb.rewardCredits} CR و +$added $rName ووقود!",
                    "Salvaged Wreck: +${sb.rewardCredits} CR, +$added $rName & Fuel!"
                ),
                3.4f
            )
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
        if (!planet.scanned) {
            planet.scanned = true
            player.planetsScannedCount += 1
        }
        val added = player.addCargo(planet.anomalyResource, 3)
        val bonusCr = 420 + currentSystem().dangerLevel * 120
        player.credits += bonusCr
        gainXp(110)
        advanceMission(MissionType.SCAN_PLANET, 1)
        soundEngine?.playScanComplete()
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

    internal fun consumeLookDeltas(): Triple<Float, Float, Float> {
        val t = Triple(pendingYawDelta, pendingPitchDelta, pendingRollDelta)
        pendingYawDelta = 0f
        pendingPitchDelta = 0f
        pendingRollDelta = 0f
        return t
    }

    internal fun showSurfaceBanner(text: String, duration: Float = 3.0f) {
        showBanner(text, duration)
    }

    internal fun lastSurfaceTrackPos(): Vec3 = surfaceLastTrackPos
    internal fun updateLastSurfaceTrackPos(p: Vec3) {
        surfaceLastTrackPos = p
    }

    internal fun getOrCreateSurface(planet: Planet?, moon: Moon?, dangerLevel: Int): PlanetSurfaceState {
        val key = moon?.id ?: planet?.id ?: "surface"
        return surfaceCache.getOrPut(key) {
            if (moon != null && planet != null) {
                PlanetaryTerrain.generateSurfaceForMoon(moon, planet, dangerLevel)
            } else {
                PlanetaryTerrain.generateSurfaceForPlanet(planet!!, dangerLevel)
            }
        }
    }

    fun enterPlanetarySurface(planet: Planet?, moon: Moon?) {
        synchronized(stateLock) {
            SurfaceSimulation.enterSurface(this, planet, moon)
        }
    }

    fun enterNearestLandableSurface(): Boolean = synchronized(stateLock) {
        val planet = nearestOrbitalPlanet()
        if (planet != null && planet.isLandable()) {
            SurfaceSimulation.enterSurface(this, planet, null)
            return true
        }
        val sys = currentSystem()
        for (p in sys.planets) {
            for (m in p.moons) {
                if (m.pos.distanceTo(player.pos) <= m.minSafeDistanceMeters() * 3.5) {
                    SurfaceSimulation.enterSurface(this, p, m)
                    return true
                }
            }
        }
        return false
    }

    fun returnToSpaceFromAtmosphere(): Boolean = synchronized(stateLock) {
        if (player.flightDomain == FlightDomain.SPACE) return false
        SurfaceSimulation.returnToSpace(this)
        return true
    }

    fun toggleThermalScanner(): Boolean = synchronized(stateLock) {
        player.thermalScannerActive = !player.thermalScannerActive
        soundEngine?.playClick()
        showBanner(
            if (player.thermalScannerActive) {
                Localization.text(language, "نمط الرؤية الحرارية (IR): مفعّل", "Thermal Infrared Scanner: ON")
            } else {
                Localization.text(language, "نمط الرؤية الطيفية: قياسي", "Optical Scanner Mode: Standard")
            },
            2.2f
        )
        return player.thermalScannerActive
    }

    fun launchHeatSink(): Boolean = synchronized(stateLock) {
        if (player.heatSinkCharges <= 0 || player.heatSinkCooldown > 0f) return false
        player.heatSinkCharges -= 1
        player.heatSinkCooldown = 4.5f
        player.heat = (player.heat - 65f).coerceAtLeast(14f)
        particles.emitFuelPurgeFlare(Vec3(0f, 0f, 6f), -player.orientation.forward())
        soundEngine?.playWarp()
        showBanner(
            Localization.text(
                language,
                "تم قذف كبسولة المبرد الحراري! (${player.heatSinkCharges} متبقية)",
                "Heat Sink Ejected! Instant Cooling (${player.heatSinkCharges} left)"
            ),
            2.4f
        )
        return true
    }

    fun toggleSolarCollectors(): Boolean = synchronized(stateLock) {
        if (player.solarPanelsBroken) {
            showBanner(Localization.text(language, "الألواح الشمسية معطلة! أصلحها بالخروج الفضائي", "Solar Arrays Damaged — EVA Weld Required!"), 2.4f)
            return false
        }
        player.solarCollectorsActive = !player.solarCollectorsActive
        soundEngine?.playClick()
        showBanner(
            if (player.solarCollectorsActive) {
                Localization.text(language, "مجمعات الطاقة الشمسية: منشورة للشحن", "Solar Collectors: DEPLOYED")
            } else {
                Localization.text(language, "مجمعات الطاقة الشمسية: مطوية", "Solar Collectors: RETRACTED")
            },
            2.0f
        )
        return player.solarCollectorsActive
    }

    fun toggleLandingGear(): Boolean = synchronized(stateLock) {
        if (player.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT) {
            player.landingGearDown = !player.landingGearDown
            soundEngine?.playClick()
            showBanner(
                if (player.landingGearDown) Localization.text(language, "قوائم الهبوط: مُنزلة (جاهز للهبوط)", "Landing Gear: DEPLOYED")
                else Localization.text(language, "قوائم الهبوط: مرفوعة", "Landing Gear: RETRACTED"),
                2.0f
            )
            return true
        }
        return false
    }

    fun deployOrDockRover(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        return when (player.flightDomain) {
            FlightDomain.LANDED_IN_SHIP -> {
                val fwd = player.surfaceShipOrient.forward().copy(y = 0f).normalized()
                val spawnX = player.surfaceShipPos.x + fwd.x * 16f
                val spawnZ = player.surfaceShipPos.z + fwd.z * 16f
                val groundY = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, spawnX, spawnZ)
                player.roverPos = Vec3(spawnX, groundY + 1.0f, spawnZ)
                player.roverVel = Vec3.ZERO
                player.roverOrient = player.surfaceShipOrient
                player.roverDeployed = true
                player.flightDomain = FlightDomain.ROVER
                surfaceLastTrackPos = player.roverPos
                soundEngine?.playScanComplete()
                showBanner(Localization.text(language, "تم نشر المركبة السطحية Rover!", "Surface Rover Deployed!"), 2.5f)
                true
            }
            FlightDomain.ROVER -> {
                if (player.roverPos.distanceTo(player.surfaceShipPos) <= 48f) {
                    player.roverDeployed = false
                    player.flightDomain = FlightDomain.LANDED_IN_SHIP
                    soundEngine?.playScanComplete()
                    showBanner(Localization.text(language, "تم التحام Rover في حظيرة السفينة!", "Rover Docked inside Ship Bay!"), 2.4f)
                    true
                } else {
                    showBanner(Localization.text(language, "اقترب من السفينة للالتحام (< 48m) أو استدعِها!", "Approach Ship (< 48m) to Dock or Recall Ship!"), 2.4f)
                    false
                }
            }
            FlightDomain.EVA_FOOT -> {
                if (player.roverDeployed && player.evaPos.distanceTo(player.roverPos) <= 18f) {
                    player.flightDomain = FlightDomain.ROVER
                    soundEngine?.playClick()
                    true
                } else false
            }
            else -> false
        }
    }

    fun toggleEvaOnFoot(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        return when (player.flightDomain) {
            FlightDomain.LANDED_IN_SHIP -> {
                val r = player.surfaceShipOrient.right().copy(y = 0f).normalized()
                val ex = player.surfaceShipPos.x + r.x * 11f
                val ez = player.surfaceShipPos.z + r.z * 11f
                val ey = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, ex, ez)
                player.evaPos = Vec3(ex, ey, ez)
                player.evaVel = Vec3.ZERO
                player.evaOrient = player.surfaceShipOrient
                player.oxygen = player.maxOxygen
                player.flightDomain = FlightDomain.EVA_FOOT
                surfaceLastTrackPos = player.evaPos
                soundEngine?.playClick()
                showBanner(Localization.text(language, "خروج EVA على السطح — حقيبة النفاث جاهزة!", "EVA Surface Walk — Jetpack Active!"), 2.4f)
                true
            }
            FlightDomain.ROVER -> {
                val r = player.roverOrient.right().copy(y = 0f).normalized()
                val ex = player.roverPos.x + r.x * 5f
                val ez = player.roverPos.z + r.z * 5f
                val ey = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, ex, ez)
                player.evaPos = Vec3(ex, ey, ez)
                player.evaVel = Vec3.ZERO
                player.evaOrient = player.roverOrient
                player.flightDomain = FlightDomain.EVA_FOOT
                soundEngine?.playClick()
                true
            }
            FlightDomain.EVA_FOOT -> {
                if (player.evaPos.distanceTo(player.surfaceShipPos) <= 28f) {
                    player.flightDomain = FlightDomain.LANDED_IN_SHIP
                    player.oxygen = player.maxOxygen
                    soundEngine?.playClick()
                    showBanner(Localization.text(language, "عدت إلى مقصورة السفينة", "Boarded Ship Cabin"), 2.0f)
                    true
                } else if (player.roverDeployed && player.evaPos.distanceTo(player.roverPos) <= 18f) {
                    player.flightDomain = FlightDomain.ROVER
                    player.oxygen = player.maxOxygen
                    soundEngine?.playClick()
                    showBanner(Localization.text(language, "ركبت المركبة Rover", "Entered Surface Rover"), 2.0f)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    fun recallShipToRover(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        if (player.flightDomain != FlightDomain.ROVER && player.flightDomain != FlightDomain.EVA_FOOT) return false
        val me = SurfaceSimulation.activeEntityPosition(player)
        val sx = me.x + 28f
        val sz = me.z + 18f
        val sy = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, sx, sz)
        val safeY = if (surf.hasOceanOrLava) kotlin.math.max(sy, 2f) else sy
        player.surfaceShipPos = Vec3(sx, safeY + 4.2f, sz)
        player.surfaceShipVel = Vec3.ZERO
        player.landingGearDown = true
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم استدعاء السفينة الآلي وهبطت بجانبك!", "Ship Recalled & Auto-Landed Nearby!"), 3.0f)
        return true
    }

    fun weldShipHullOnSurface(): Boolean = synchronized(stateLock) {
        if (player.flightDomain != FlightDomain.EVA_FOOT) return false
        if (player.evaPos.distanceTo(player.surfaceShipPos) > 28f) return false
        if (player.hull >= player.maxHull() && !player.solarPanelsBroken) return false
        player.hull = (player.hull + 28f).coerceAtMost(player.maxHull())
        player.solarPanelsBroken = false
        particles.emitSparks(player.surfaceShipPos, 0.35f, 0.88f, 1.0f, 14)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم لحام وإصلاح هيكل السفينة يدوياً!", "Manual EVA Hull Weld Repair Complete!"), 2.8f)
        return true
    }

    fun placeSurfaceBeacon(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        if (player.flightDomain != FlightDomain.ROVER && player.flightDomain != FlightDomain.EVA_FOOT && player.flightDomain != FlightDomain.LANDED_IN_SHIP) {
            return false
        }
        val me = SurfaceSimulation.activeEntityPosition(player)
        val gy = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, me.x, me.z)
        player.beaconsPlacedCount += 1
        surf.pois.add(
            SurfacePoi(
                id = "beacon_${surf.planetId}_${player.beaconsPlacedCount}",
                type = SurfacePoiType.PLAYER_BEACON,
                nameAr = "منارتك العلمية #${player.beaconsPlacedCount}",
                nameEn = "Commander Beacon #${player.beaconsPlacedCount}",
                pos = Vec3(me.x, gy, me.z),
                radius = 18f,
                completed = true
            )
        )
        player.credits += 150
        gainXp(60)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم تثبيت منارة استكشاف باسمك (+150 CR)!", "Scientific Surface Beacon Deployed (+150 CR)!"), 2.8f)
        return true
    }

    fun buildSurfaceOutpost(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        if (player.flightDomain != FlightDomain.ROVER && player.flightDomain != FlightDomain.EVA_FOOT && player.flightDomain != FlightDomain.LANDED_IN_SHIP) {
            return false
        }
        val cost = 600
        if (player.credits < cost) {
            showBanner(Localization.text(language, "تحتاج 600 CR لتشييد قاعدة تعدين سطحية!", "Need 600 CR to Construct Surface Outpost!"), 2.4f)
            return false
        }
        player.credits -= cost
        player.outpostsBuiltCount += 1
        val me = SurfaceSimulation.activeEntityPosition(player)
        val gy = PlanetaryTerrain.sampleHeight(surf.planetSeed, surf.planetType, me.x + 8f, me.z - 8f)
        surf.pois.add(
            SurfacePoi(
                id = "outpost_${surf.planetId}_${player.outpostsBuiltCount}",
                type = SurfacePoiType.PLAYER_OUTPOST,
                nameAr = "محطتك التعدينية #${player.outpostsBuiltCount}",
                nameEn = "Commander Mining Outpost #${player.outpostsBuiltCount}",
                pos = Vec3(me.x + 8f, gy, me.z - 8f),
                radius = 30f,
                completed = true
            )
        )
        player.addCargo(ResourceType.TITANIUM, 4)
        gainXp(220)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم بناء محطة تعدين شخصية (+4 تيتانيوم دوري)!", "Personal Surface Outpost Constructed (+4 Titanium)!"), 3.2f)
        return true
    }

    fun nearestSurfacePoi(): SurfacePoi? {
        val surf = activeSurface ?: return null
        val me = SurfaceSimulation.activeEntityPosition(player)
        return surf.pois
            .filter { !it.completed && it.type != SurfacePoiType.STARPORT_PAD && it.type != SurfacePoiType.CANYON_RING }
            .minByOrNull { it.pos.distanceTo(me) }
            ?.takeIf { it.pos.distanceTo(me) <= (it.radius + 32f) }
    }

    fun interactNearestSurfacePoi(): Boolean = synchronized(stateLock) {
        val surf = activeSurface ?: return false
        val poi = nearestSurfacePoi() ?: return false
        poi.completed = true
        player.credits += poi.rewardCredits
        poi.rewardResource?.let { player.addCargo(it, 3) }
        when (poi.type) {
            SurfacePoiType.EXOBIOLOGY -> {
                player.exobiologySamplesCount += 1
                advanceMission(MissionType.SCAN_PLANET, 1)
                showBanner(Localization.text(language, "تم مسح العينة الحيوية: +${poi.rewardCredits} CR!", "Exobiology Sample Cataloged: +${poi.rewardCredits} CR!"), 3.2f)
            }
            SurfacePoiType.ALIEN_RUIN -> {
                gainXp(250)
                showBanner(Localization.text(language, "تم حل لغز المسلة الأجنبية: +آثار و +${poi.rewardCredits} CR!", "Ancient Obelisk Decoded: +Relics & +${poi.rewardCredits} CR!"), 3.5f)
            }
            SurfacePoiType.ICE_DEPOSIT -> {
                player.fuel = (player.fuel + 45f).coerceAtMost(player.maxFuel)
                showBanner(Localization.text(language, "تقطير الجليد: شحن +45% وقود!", "Ice Condenser: +45% Hydrogen Fuel!"), 3.0f)
            }
            SurfacePoiType.ESCAPE_POD -> {
                player.signalsRescuedCount += 1
                showBanner(Localization.text(language, "تم إنقاذ طاقم الكبسولة: +${poi.rewardCredits} CR!", "Escape Pod Crew Rescued: +${poi.rewardCredits} CR!"), 3.2f)
            }
            else -> {
                advanceMission(MissionType.MINE, 1)
                gainXp(120)
                showBanner(Localization.text(language, "استخراج ناجح: +${poi.rewardCredits} CR!", "Surface Harvest Complete: +${poi.rewardCredits} CR!"), 2.8f)
            }
        }
        particles.emitSparks(poi.pos + Vec3(0f, 3f, 0f), 0.35f, 0.96f, 0.85f, 16)
        soundEngine?.playScanComplete()
        return true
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
                starKind = s.starKind,
                dangerLevel = s.dangerLevel,
                galPosLy = s.galPosLy,
                sunRadiusMeters = s.sunRadiusMeters,
                starCoreColor = s.starCoreColor,
                starEdgeColor = s.starEdgeColor,
                sunLightColor = s.sunLightColor,
                nebulaA = s.nebulaA,
                nebulaB = s.nebulaB,
                tempKelvin = s.tempKelvin,
                massSolar = s.massSolar,
                luminositySolar = s.luminositySolar,
                ageBillionYears = s.ageBillionYears,
                controllingFaction = s.controllingFaction,
                econState = s.econState,
                lawLevel = s.lawLevel,
                requiresPermit = s.requiresPermit,
                permitFaction = s.permitFaction
            )
        )
    }

    fun triggerWarpToSummary(summary: StarSummary, freeJump: Boolean = false): Boolean = synchronized(stateLock) {
        if (summary.seed == currentSystem().seed || warpTimer > 0f) {
            return false
        }
        // Section 8 (#356): System Permits check for Restricted Capital/Imperial Sectors
        if (!freeJump && summary.requiresPermit && summary.permitFaction != null &&
            !player.grantedPermits.contains(summary.permitFaction) &&
            player.factionTier(summary.permitFaction) != FactionStandingTier.FRIENDLY &&
            player.factionTier(summary.permitFaction) != FactionStandingTier.ALLIED
        ) {
            val fName = Localization.text(language, summary.permitFaction.nameAr, summary.permitFaction.nameEn)
            showBanner(Localization.text(language, "يتطلب تصريح دخول من $fName! ارفع سمعتك إلى FRIENDLY", "System Permit Required ($fName)! Reach FRIENDLY Standing!"), 3.0f)
            return false
        }
        val nearGate = nearestWarpGateInRange()
        val isSupercharged = player.fsdSupercharge >= 3.5f
        val hybridFuelMult = if (player.unlockedHybridModules.contains(AlienHybridModule.SINGULARITY_FSD_CORE)) 0.65f else 1.0f
        val fuelCost = if (freeJump || isSupercharged || (nearGate != null && nearGate.targetSystemSeed == summary.seed)) 0f else 18f * hybridFuelMult
        if (player.fuel < fuelCost) {
            showBanner(Localization.text(language, "وقود غير كافٍ للقفز الفائق!", "Insufficient fuel for Hyperjump!"), 2.5f)
            return false
        }
        player.fuel -= fuelCost
        if (isSupercharged) player.fsdSupercharge = 1.0f
        player.supercruiseActive = false
        player.autopilotActive = false
        pendingWarpSummary = summary
        warpTimer = 1.4f
        soundEngine?.playWarp()
        val destName = Localization.text(language, summary.nameAr, summary.nameEn)
        showBanner(Localization.warpStartingMsg(language, destName), 2.5f)
        return true
    }

    private fun completeSystemTransition(summary: StarSummary) {
        val jumpDistLy = currentSystem().galPosLy.distanceTo(summary.galPosLy)
        player.totalLyTraveled += jumpDistLy
        val nextSys = ProceduralGalaxy.buildSystemFromSummary(summary, storySystems)
        activeSystem = nextSys
        player.currentSystemIndex = nextSys.index
        player.currentSystemSeed = nextSys.seed
        player.galPosLy = nextSys.galPosLy
        player.visitedSeeds.add(nextSys.seed)
        player.supercruiseActive = false
        player.autopilotActive = false
        stationGreetingSentForSeed = -1L
        festivalRaceActive = false
        player.activeTraderDistressId = null

        warpTimer = 0f
        pendingWarpSummary = null
        player.flightDomain = FlightDomain.SPACE
        player.surfacePlanetId = null
        player.roverDeployed = false
        activeSurface = null
        projectiles.clear()
        lootPods.clear()
        solarFlares.clear()
        meteorStreaks.clear()
        debrisChunks.clear()
        deployedProbes.clear()
        shockwaves.clear()
        particles.clear()
        currentNebulaName = null
        currentHazardWarning = null
        lockedTargetId = null

        player.pos = initialSpawnPos(nextSys)
        player.vel = Vec3d.ZERO
        player.angularVel = Vec3.ZERO
        player.orientation = Quat.IDENTITY
        if (wingman.owned) {
            wingman.pos = player.pos + Vec3d(120.0, 24.0, 45.0)
        }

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
    // Economy, Upgrades, Shipyard, Wingman, Missions
    // =========================================================================

    fun priceAtCurrentStation(res: ResourceType): Int {
        val sys = currentSystem()
        val st = sys.stations.firstOrNull()
        val mult = st?.marketMultipliers?.get(res) ?: 1.0f
        val bhResearchBonus = if ((sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR) && !res.isOre) 1.60f else 1.0f
        // Section 8 (#358, #377, #384): Economic State & Embargo/Outbreak 300% Surge!
        val econBonus = when {
            (sys.econState == SystemEconState.OUTBREAK || sys.econState == SystemEconState.QUARANTINE) && res == ResourceType.MED_SUPPLIES -> 3.0f
            sys.econState == SystemEconState.WAR && (res == ResourceType.TITANIUM || res == ResourceType.FUSION_CELLS) -> 2.4f
            sys.econState == SystemEconState.FAMINE && res == ResourceType.MED_SUPPLIES -> 2.6f
            sys.econState == SystemEconState.LOCKDOWN && res == ResourceType.QUANTUM_CHIPS -> 2.1f
            else -> sys.econState.priceMult
        }
        return (res.baseValue * mult * bhResearchBonus * econBonus).toInt().coerceAtLeast(10)
    }

    fun canDockAtCurrentStation(): Boolean {
        val sys = currentSystem()
        if (sys.econState != SystemEconState.QUARANTINE) return true
        return player.medicalPermit || (player.cargo[ResourceType.MED_SUPPLIES] ?: 0) >= 1
    }

    fun buyResource(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val disc = 1.0f - (player.factionTier(currentSystem().controllingFaction).discountPct / 100f)
        val unitPrice = (priceAtCurrentStation(res) * disc).toInt().coerceAtLeast(8)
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
        val sys = currentSystem()
        val earned = priceAtCurrentStation(res) * qty
        player.credits += earned
        // Section 8 (#384, #385): Outbreak / Quarantine Medical Aid Relief
        if (res == ResourceType.MED_SUPPLIES && (sys.econState == SystemEconState.OUTBREAK || sys.econState == SystemEconState.QUARANTINE)) {
            player.medicalPermit = true
            adjustFactionRep(sys.controllingFaction, 14 * qty, "توصيل إمدادات طبية عاجلة", "Medical Outbreak Relief")
            if (qty >= 2) {
                sys.econState = SystemEconState.BOOM
                addGalNetNews(
                    "انحسار الوباء في ${sys.nameAr} بفضل القائد",
                    "Outbreak Contained in ${sys.nameEn}",
                    "تمكن طيار شجاع من إيصال شحنة إمدادات طبية عاجلة وإنهاء الحجر الصحي.",
                    "Emergency medical deliveries halted the crisis and restored trade boom."
                )
            }
        }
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

    fun wingmanCost(): Int = if (!wingman.owned) 2500 else 1500 * wingman.level * wingman.level

    fun hireOrUpgradeWingman(): Boolean = synchronized(stateLock) {
        if (wingman.owned && wingman.level >= 5) return false
        val cost = wingmanCost()
        if (player.credits < cost) return false
        player.credits -= cost
        if (!wingman.owned) {
            wingman.owned = true
            wingman.level = 1
            wingman.pos = player.pos + Vec3d(120.0, 24.0, 45.0)
        } else {
            wingman.level += 1
        }
        soundEngine?.playScanComplete()
        return true
    }

    fun shipEffectivePrice(ship: ShipHullType): Int {
        val sys = currentSystem()
        val repDisc = player.factionTier(sys.controllingFaction).discountPct / 100f
        val sponsorDisc = if (player.shipManufacturerSponsor != null && player.shipManufacturerSponsor!!.sponsorHull == ship) 0.15f else 0f
        return (ship.price * (1.0f - repDisc - sponsorDisc).coerceAtLeast(0.60f)).toInt()
    }

    fun buyOrEquipShip(ship: ShipHullType): Boolean = synchronized(stateLock) {
        if (player.hullType != ship) {
            player.storedShips[player.hullType] = currentSystem().seed
        }
        if (player.unlockedShips.contains(ship)) {
            player.hullType = ship
            player.hull = player.maxHull()
            player.shield = player.maxShield()
            player.missiles = player.maxMissiles()
            soundEngine?.playClick()
            return true
        }
        val finalPrice = shipEffectivePrice(ship)
        if (player.credits < finalPrice) return false
        player.credits -= finalPrice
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
        player.fuel = player.maxFuelCapacity()
        player.missiles = player.maxMissiles()
        player.multiCannonAmmo = player.maxMultiCannonAmmo
        player.specialOrdnanceAmmo = 6
        player.chaffCharges = 6
        player.flareCharges = 6
        player.scbCharges = 3
        player.afmuCharges = 4
        player.limpetCharges = 4
        player.heatSinkCharges = 3
        player.heat = 18f
        player.solarPanelsBroken = false
        player.canopyCracked = false
        player.canopyOxygenTimer = 120f
        player.hullStressPct = 0f
        soundEngine?.playPickup()
        return true
    }

    fun serviceCost(): Int = synchronized(stateLock) {
        val needHull = (player.maxHull() - player.hull).coerceAtLeast(0f)
        val needFuel = (player.maxFuelCapacity() - player.fuel).coerceAtLeast(0f)
        val needMissiles = (player.maxMissiles() - player.missiles).coerceAtLeast(0)
        val needAmmo = ((6 - player.chaffCharges) + (6 - player.flareCharges) + (3 - player.scbCharges) * 2 + (4 - player.afmuCharges) * 2 + (6 - player.specialOrdnanceAmmo) * 2).coerceAtLeast(0)
        val solarFix = if (player.solarPanelsBroken || player.canopyCracked) 140 else 0
        (needHull * 1.2f + needFuel * 1.5f + needMissiles * 45f + needAmmo * 25f).toInt() + solarFix
    }

    // =========================================================================
    // Section 7: Space Combat Weapons, Ordnance, Wingman Squad & Tactical Maneuvers
    // =========================================================================

    fun cycleWeaponType() = synchronized(stateLock) {
        val all = WeaponType.entries
        player.equippedWeapon = all[(player.equippedWeapon.ordinal + 1) % all.size]
        soundEngine?.playClick()
        val lbl = Localization.text(language, player.equippedWeapon.nameAr, player.equippedWeapon.nameEn)
        showBanner(Localization.text(language, "السلاح الأساسي: $lbl", "Primary Weapon: $lbl"), 2.0f)
    }

    fun cycleOrdnanceType() = synchronized(stateLock) {
        val all = OrdnanceType.entries
        player.equippedOrdnance = all[(player.equippedOrdnance.ordinal + 1) % all.size]
        soundEngine?.playClick()
        val lbl = Localization.text(language, player.equippedOrdnance.nameAr, player.equippedOrdnance.nameEn)
        showBanner(Localization.text(language, "الذخيرة الثقيلة: $lbl", "Secondary Ordnance: $lbl"), 2.0f)
    }

    fun cycleWingmanCommand() = synchronized(stateLock) {
        if (!wingman.owned) {
            showBanner(Localization.text(language, "لا تملك مرافقاً بعد! استأجره من المحطة", "No Wingman Hired — Recruit at Station!"), 2.0f)
            return
        }
        val all = WingmanCommand.entries
        wingman.command = all[(wingman.command.ordinal + 1) % all.size]
        soundEngine?.playClick()
        val lbl = Localization.text(language, wingman.command.nameAr, wingman.command.nameEn)
        showBanner(Localization.text(language, "أمر السرب المرافق: $lbl", "Wingman Order: $lbl"), 2.0f)
    }

    fun expandWingmanSquadron(): Boolean = synchronized(stateLock) {
        if (!wingman.owned) return hireOrUpgradeWingman()
        if (wingman.squadCount >= 3) return false
        val cost = 2200 * wingman.squadCount
        if (player.credits < cost) return false
        player.credits -= cost
        wingman.squadCount += 1
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "انضمت مقاتلة مرافقة جديدة! السرب: ${wingman.squadCount}/3", "Wingman Squadron Expanded (${wingman.squadCount}/3 V-Formation)!"), 2.6f)
        return true
    }

    fun performBoostFlip180(): Boolean = synchronized(stateLock) {
        if (player.supercruiseActive || player.flipCooldown > 0f) return false
        if (player.fuel < 4f) {
            showBanner(Localization.text(language, "وقود غير كافٍ لمناورة الالتفاف 180°!", "Insufficient Fuel for 180° Boost Flip!"), 1.8f)
            return false
        }
        player.fuel -= 4f
        player.flipCooldown = 3.5f
        val flipRot = Quat.fromAxisAngle(player.orientation.up(), PI.toFloat())
        player.orientation = (flipRot * player.orientation).normalized()
        soundEngine?.playSupercruise()
        showBanner(Localization.text(language, "مناورة Boost Flip 180° — قتال عكسي فوري!", "180° Boost Flip Executed — Rear Guns on Target!"), 2.0f)
        return true
    }

    fun acceptPirateSurrender(): Boolean = synchronized(stateLock) {
        val eid = player.lastPirateDemandId ?: return false
        val sys = currentSystem()
        val enemy = sys.enemies.firstOrNull { it.id == eid && it.alive }
        val ransom = pirateRansomCredits
        player.lastPirateDemandId = null
        pirateRansomCredits = 0
        if (enemy != null) {
            enemy.surrendered = true
            enemy.hp = 0f
            player.credits += ransom
            lootPods.add(
                LootPod(
                    id = "ransom_${enemy.id}",
                    pos = enemy.pos,
                    vel = Vec3d.ZERO,
                    resourceType = ResourceType.QUANTUM_CHIPS,
                    resourceAmount = 2,
                    credits = 0
                )
            )
            soundEngine?.playScanComplete()
            showBanner(Localization.text(language, "تم قبول استسلام القرصان! +$ransom CR وبضائع", "Pirate Surrender Accepted! +$ransom CR & Cargo!"), 2.8f)
            return true
        }
        return false
    }

    fun scanHighWake(): Boolean = synchronized(stateLock) {
        val nearestWake = highWakes.minByOrNull { it.pos.distanceSqTo(player.pos) }
        if (nearestWake == null || nearestWake.pos.distanceTo(player.pos) > 12_000.0) {
            showBanner(Localization.text(language, "لا يوجد أثر قفز FSD قريب للمسح!", "No High-Wake FSD Signature Within Scanner Range!"), 2.0f)
            return false
        }
        highWakes.remove(nearestWake)
        val reward = (nearestWake.bountyBonus * 0.7f).toInt().coerceAtLeast(200)
        player.credits += reward
        gainXp(110)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم مسح أثر قفز ${nearestWake.fugitiveNameAr}! بيانات تكتيكية +$reward CR", "High-Wake Scanned (${nearestWake.fugitiveNameEn})! Telemetry +$reward CR"), 2.8f)
        return true
    }

    fun launchBoardingPod(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val target = sys.enemies.firstOrNull { it.id == lockedTargetId && it.alive && isHostileToPlayer(it) }
            ?: sys.enemies.filter { it.alive && isHostileToPlayer(it) && (it.enginesDisabled || it.hp < it.maxHp * 0.45f) }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
        if (target == null || target.pos.distanceTo(player.pos) > 4_800.0) {
            showBanner(Localization.text(language, "اقترب (<4.8km) وأضعف سفينة معادية لإرسال كبسولة الاقتحام!", "Approach (<4.8km) & Disable Hostile Ship to Board!"), 2.4f)
            return false
        }
        val prize = target.bountyCredits * 2 + 450
        target.hp = 0f
        player.credits += prize
        player.addCargo(ResourceType.ALIEN_RELICS, 1)
        player.addCargo(ResourceType.TITANIUM, 2)
        player.enemiesDefeatedCount += 1
        gainXp(260)
        advanceMission(MissionType.BOUNTY, 1)
        soundEngine?.playScanComplete()
        val eName = Localization.text(language, target.nameAr, target.nameEn)
        showBanner(Localization.text(language, "تم الاستيلاء على $eName بكبسولة الاقتحام! +$prize CR وغنائم", "Boarding Pod Captured $eName! +$prize CR & Loot!"), 3.2f)
        return true
    }

    fun launderBountyAtBlackMarket(): Boolean = synchronized(stateLock) {
        if (player.notorietyLevel == 0 && player.playerBountyCredits == 0) {
            showBanner(Localization.text(language, "سجلك الجنائي نظيف بالفعل!", "Your Criminal Record is Clean!"), 2.0f)
            return false
        }
        val fee = (player.playerBountyCredits * 0.65f).toInt().coerceAtLeast(150)
        if (player.credits < fee) return false
        player.credits -= fee
        player.notorietyLevel = 0
        player.playerBountyCredits = 0
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "تم مسح الجوائز والسمعة الإجرامية في السوق السوداء (-$fee CR)!", "Bounty & Notoriety Cleared via Black Market (-$fee CR)!"), 2.8f)
        return true
    }

    // =========================================================================
    // Section 6: Ship Subsystems, Internal Engineering & Countermeasures
    // =========================================================================

    private fun updateSection6Subsystems(dt: Float, sys: StarSystem) {
        // 1. Update Chaff & Flare Decoys (#256, #257)
        val decIt = decoys.iterator()
        while (decIt.hasNext()) {
            val d = decIt.next()
            d.life -= dt
            d.pos = d.pos + d.vel * dt.toDouble()
            if (d.life <= 0f) decIt.remove()
        }

        // 2. Hangar Fighter Drone AI (#264)
        if (fighterDrone.active) {
            val formPos = player.pos - player.orientation.rightDouble() * 85.0 + player.orientation.upDouble() * 32.0 - player.orientation.forwardDouble() * 30.0
            val host = if (player.supercruiseActive) null else sys.enemies.filter { it.alive && it.pos.distanceTo(player.pos) < 30_000.0 }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            if (host != null) {
                val aim = (host.pos - fighterDrone.pos).normalized()
                fighterDrone.orientation = fighterDrone.orientation.slerp(Quat.lookRotation(aim.toVec3(), Vec3.UP), (dt * 6f).coerceIn(0f, 1f))
                fighterDrone.pos = fighterDrone.pos.lerp(host.pos - aim * 1_100.0, (dt * 3.8).coerceIn(0.0, 1.0))
                fighterDrone.fireCooldown -= dt
                if (fighterDrone.fireCooldown <= 0f) {
                    fighterDrone.fireCooldown = 0.42f
                    projectiles.add(
                        Projectile(
                            pos = fighterDrone.pos + aim * 14.0,
                            vel = aim * 9_400.0,
                            isPlayer = true,
                            isMissile = false,
                            targetEnemyId = null,
                            damage = 14f,
                            life = 2.2f,
                            color = Vec3(0.32f, 1.0f, 0.55f)
                        )
                    )
                }
            } else {
                fighterDrone.pos = fighterDrone.pos.lerp(formPos, (dt * 4.5).coerceIn(0.0, 1.0))
                fighterDrone.orientation = fighterDrone.orientation.slerp(player.orientation, (dt * 5f).coerceIn(0f, 1f))
            }
        }

        // 3. Canopy Breach & Life Support Oxygen Timer (#269)
        if (player.canopyCracked || !player.lifeSupportPowered) {
            player.canopyOxygenTimer = (player.canopyOxygenTimer - dt).coerceAtLeast(0f)
            if (player.canopyOxygenTimer < 20f) soundEngine?.playAlert()
            if (player.canopyOxygenTimer <= 0f) {
                damagePlayer(dt * 12f, sys)
            }
        } else {
            player.canopyOxygenTimer = (player.canopyOxygenTimer + dt * 6f).coerceAtMost(120f)
        }

        // 4. High-G & Gravity Well Hull Structural Stress (#299)
        val turnIntensity = (abs(stickX) + abs(stickY) + player.gForceStrain * 0.25f)
        if (turnIntensity > 0.7f && player.vel.length() > 450.0) {
            player.hullStressPct = (player.hullStressPct + dt * (turnIntensity - 0.5f) * 8.5f).coerceAtMost(100f)
            if (player.hullStressPct > 88f && Random.nextFloat() < dt * 0.6f) {
                damagePlayer(4f, sys)
                showBanner(Localization.text(language, "تحذير: إجهاد هيكلي حاد! خفف المناورة", "STRUCTURAL HULL STRESS! Ease Maneuver!"), 2.0f)
            }
        } else {
            player.hullStressPct = (player.hullStressPct - dt * 11f).coerceAtLeast(0f)
        }

        // 5. Auto-Docking Computer Glide Path (#297)
        if (player.autoDockingActive) {
            val st = sys.stations.minByOrNull { it.pos.distanceSqTo(player.pos) }
            if (st != null && st.pos.distanceTo(player.pos) < 8_000.0) {
                val distSt = st.pos.distanceTo(player.pos)
                if (distSt <= st.dockRangeMeters * 0.85) {
                    player.autoDockingActive = false
                    player.vel = Vec3d.ZERO
                    throttle = 0f
                    soundEngine?.playScanComplete()
                    showBanner(Localization.text(language, "تم الالتحام الآلي بالمحطة ${st.nameAr} بنجاح!", "Auto-Dock Complete at ${st.nameEn}!"), 2.8f)
                } else {
                    val dirToSt = (st.pos - player.pos).normalized()
                    player.orientation = player.orientation.slerp(Quat.lookRotation(dirToSt.toVec3(), Vec3.UP), (dt * 3.5f).coerceIn(0f, 1f))
                    player.vel = dirToSt * 480.0
                    player.supercruiseActive = false
                }
            } else {
                player.autoDockingActive = false
            }
        }

        // 6. Distress Signal Rescue Drone (#295)
        if (player.distressBeaconActive) {
            distressRescueTimer += dt
            if (distressRescueTimer >= 6.5f) {
                distressRescueTimer = 0f
                player.distressBeaconActive = false
                val fee = 180.coerceAtMost(player.credits)
                player.credits -= fee
                player.fuel = (player.fuel + 35f).coerceAtMost(player.maxFuelCapacity())
                player.hull = (player.hull + 25f).coerceAtMost(player.maxHull())
                soundEngine?.playScanComplete()
                showBanner(
                    Localization.text(
                        language,
                        "وصلت سفينة الإنقاذ! تزويد +35 وقود وإصلاح (-$fee CR)",
                        "Rescue Fuel Rat Arrived! +35 Fuel & Patch (-$fee CR)"
                    ),
                    3.2f
                )
            }
        } else {
            distressRescueTimer = 0f
        }

        // 7. Personal Fleet Carrier Orbit Follow (#293)
        if (player.fleetCarrierOwned) {
            if (fleetCarrierPos.distanceTo(player.pos) > 35_000.0 && !player.supercruiseActive) {
                fleetCarrierPos = fleetCarrierPos.lerp(player.pos + Vec3d(2_800.0, 260.0, -3_600.0), (dt * 0.5).coerceIn(0.0, 1.0))
            }
        }
    }

    fun cycleSubTarget() {
        synchronized(stateLock) {
            val all = SubTargetSystem.entries
            player.targetSubSystem = all[(player.targetSubSystem.ordinal + 1) % all.size]
            soundEngine?.playClick()
            val lbl = Localization.text(language, player.targetSubSystem.nameAr, player.targetSubSystem.nameEn)
            showBanner(Localization.text(language, "هدف النظام الفرعي: $lbl", "Sub-Target System: $lbl"), 2.0f)
        }
    }

    fun toggleSilentRunning(): Boolean = synchronized(stateLock) {
        player.silentRunning = !player.silentRunning
        soundEngine?.playClick()
        showBanner(
            if (player.silentRunning) Localization.text(language, "التشغيل الصامت مفعّل! تخفي حراري وراداري", "Silent Running ON! Thermal Signature Masked")
            else Localization.text(language, "التشغيل الصامت: معطّل (تبريد طبيعي)", "Silent Running OFF (Radiators Open)"),
            2.4f
        )
        return player.silentRunning
    }

    fun launchChaff(): Boolean = synchronized(stateLock) {
        if (player.chaffCharges <= 0) {
            showBanner(Localization.text(language, "نفدت رقائق التشويش Chaff!", "Out of Chaff! Restock at Station"), 2.0f)
            return false
        }
        player.chaffCharges -= 1
        player.chaffActiveTimer = 5.0f
        repeat(3) {
            val spread = Vec3d(Random.nextDouble(-120.0, 120.0), Random.nextDouble(-60.0, 60.0), Random.nextDouble(-120.0, 120.0))
            decoys.add(DecoyCountermeasure(player.pos + spread * 0.25, player.vel * 0.2 - player.orientation.forwardDouble() * 350.0 + spread, isFlare = false, life = 5.5f))
        }
        soundEngine?.playChaffOrFlare()
        showBanner(Localization.text(language, "تم إطلاق رقائق التشويش Chaff (${player.chaffCharges})", "Chaff Dispersed! Lock Broken (${player.chaffCharges} left)"), 2.0f)
        return true
    }

    fun launchFlare(): Boolean = synchronized(stateLock) {
        if (player.flareCharges <= 0) {
            showBanner(Localization.text(language, "نفدت الشعلات الحرارية!", "Out of Thermal Flares!"), 2.0f)
            return false
        }
        player.flareCharges -= 1
        repeat(2) { idx ->
            val side = if (idx == 0) 1.0 else -1.0
            decoys.add(
                DecoyCountermeasure(
                    pos = player.pos + player.orientation.rightDouble() * (side * 24.0),
                    vel = player.vel * 0.3 + player.orientation.rightDouble() * (side * 650.0) - player.orientation.forwardDouble() * 400.0,
                    isFlare = true,
                    life = 6.0f
                )
            )
        }
        soundEngine?.playChaffOrFlare()
        showBanner(Localization.text(language, "إطلاق شعلات حرارية! صرف الصواريخ (${player.flareCharges})", "Thermal Flares Launched! (${player.flareCharges} left)"), 2.0f)
        return true
    }

    fun activateShieldCellBank(): Boolean = synchronized(stateLock) {
        if (player.scbCharges <= 0) {
            showBanner(Localization.text(language, "نفدت خلايا الشحن الفوري للدرع SCB!", "No Shield Cell Banks Left!"), 2.0f)
            return false
        }
        player.scbCharges -= 1
        player.shield = (player.shield + player.maxShield() * 0.65f).coerceAtMost(player.maxShield())
        player.heat = (player.heat + 28f).coerceAtMost(155f)
        soundEngine?.playSupercharge()
        showBanner(Localization.text(language, "حقن خلية الدرع! +65% درع (+حرارة)", "Shield Cell Bank Fired! +65% Shield!"), 2.4f)
        return true
    }

    fun activateAfmuRepair(): Boolean = synchronized(stateLock) {
        if (player.afmuCharges <= 0) {
            showBanner(Localization.text(language, "نفدت شحنات وحدة الصيانة AFMU!", "AFMU Out of Charges!"), 2.0f)
            return false
        }
        player.afmuCharges -= 1
        player.canopyCracked = false
        player.canopyOxygenTimer = 120f
        player.solarPanelsBroken = false
        player.hull = (player.hull + player.maxHull() * 0.30f).coerceAtMost(player.maxHull())
        player.hullStressPct = 0f
        soundEngine?.playAfmuRepair()
        showBanner(Localization.text(language, "وحدة AFMU: إصلاح القمرة والأنظمة (+30% هيكل)", "AFMU Repair Complete: Canopy Sealed & Systems Restored!"), 2.8f)
        return true
    }

    fun deployRepairLimpet(): Boolean = synchronized(stateLock) {
        if (player.limpetCharges <= 0) return false
        player.limpetCharges -= 1
        player.hull = (player.hull + player.maxHull() * 0.45f).coerceAtMost(player.maxHull())
        particles.emitSparks(Vec3.ZERO, 0.35f, 1.0f, 0.65f, 14)
        soundEngine?.playAfmuRepair()
        showBanner(Localization.text(language, "طائرة الصيانة Limpet رمّمت الهيكل +45%!", "Repair Limpet Patched Hull +45%!"), 2.6f)
        return true
    }

    fun toggleFighterBay(): Boolean = synchronized(stateLock) {
        if (player.hullType.dryMassTons < 70.0 && !player.fleetCarrierOwned) {
            showBanner(Localization.text(language, "تتطلب حظيرة المقاتلات سفينة ثقيلة أو حاملة أسطول!", "Fighter Hangar requires Heavy Ship (>70t) or Fleet Carrier!"), 2.6f)
            return false
        }
        fighterDrone.active = !fighterDrone.active
        player.fighterBayActive = fighterDrone.active
        if (fighterDrone.active) {
            fighterDrone.pos = player.pos - player.orientation.upDouble() * 30.0
            fighterDrone.orientation = player.orientation
            soundEngine?.playSupercruise()
            showBanner(Localization.text(language, "تم إطلاق المقاتلة المرافقة من الحظيرة!", "Ship-Launched Fighter Deployed!"), 2.4f)
        } else {
            soundEngine?.playClick()
            showBanner(Localization.text(language, "عادت المقاتلة إلى حظيرة السفينة", "Fighter Docked in Hangar"), 2.0f)
        }
        return fighterDrone.active
    }

    fun toggleCloakingDevice(): Boolean = synchronized(stateLock) {
        if (player.cloakTimer > 0f) {
            player.cloakTimer = 0f
            soundEngine?.playCloakToggle()
            return false
        }
        if (player.cloakCooldown > 0f) {
            showBanner(Localization.text(language, "جهاز الإخفاء يبرد (${player.cloakCooldown.toInt()}ث)", "Cloak Recharging (${player.cloakCooldown.toInt()}s)"), 2.0f)
            return false
        }
        player.cloakTimer = 14f
        player.cloakCooldown = 28f
        soundEngine?.playCloakToggle()
        showBanner(Localization.text(language, "تم تفعيل جهاز الإخفاء الشبحي (14ث)!", "Stealth Cloaking Field Engaged (14s)!"), 2.5f)
        return true
    }

    fun toggleHeadlights() = synchronized(stateLock) {
        player.headlightsOn = !player.headlightsOn
        soundEngine?.playClick()
        showBanner(Localization.text(language, if (player.headlightsOn) "الكشافات الأمامية: مضاءة" else "الكشافات الأمامية: مطفأة", if (player.headlightsOn) "Ship Floodlights: ON" else "Ship Floodlights: OFF"), 1.8f)
    }

    fun toggleCargoScoop() = synchronized(stateLock) {
        player.cargoScoopOpen = !player.cargoScoopOpen
        soundEngine?.playClick()
        showBanner(Localization.text(language, if (player.cargoScoopOpen) "فوهة شفط الشحنات: مفتوحة (مدى مضاعف)" else "فوهة الشحنات: مغلقة", if (player.cargoScoopOpen) "Cargo Scoop: OPEN (Long-Range Tractor)" else "Cargo Scoop: CLOSED"), 2.0f)
    }

    fun toggleFireGroup() = synchronized(stateLock) {
        player.fireGroup = if (player.fireGroup == FireGroup.GROUP_1) FireGroup.GROUP_2 else FireGroup.GROUP_1
        soundEngine?.playClick()
        showBanner(Localization.text(language, player.fireGroup.nameAr, player.fireGroup.nameEn), 1.8f)
    }

    fun toggleReactorOverclock() = synchronized(stateLock) {
        player.reactorOverclock = !player.reactorOverclock
        soundEngine?.playClick()
        showBanner(
            Localization.text(
                language,
                if (player.reactorOverclock) "كسر سرعة المفاعل: +35% طاقة وليزر (+حرارة)" else "المفاعل: الوضع القياسي المستقر",
                if (player.reactorOverclock) "Reactor Overclocked: +35% Power & DPS (+Heat)" else "Reactor: Normal Nominal Output"
            ),
            2.4f
        )
    }

    fun toggleAutoDocking() = synchronized(stateLock) {
        player.autoDockingActive = !player.autoDockingActive
        soundEngine?.playClick()
        showBanner(Localization.text(language, if (player.autoDockingActive) "كمبيوتر الالتحام الآلي: مفعّل" else "كمبيوتر الالتحام الآلي: متوقف", if (player.autoDockingActive) "Auto-Docking Computer Engaged" else "Auto-Docking Disengaged"), 2.2f)
    }

    fun toggleDistressBeacon() = synchronized(stateLock) {
        player.distressBeaconActive = !player.distressBeaconActive
        soundEngine?.playAlert()
        showBanner(Localization.text(language, if (player.distressBeaconActive) "بث نداء استغاثة مجري للإنقاذ..." else "تم إيقاف نداء الاستغاثة", if (player.distressBeaconActive) "Broadcasting Galactic Distress Beacon..." else "Distress Beacon Cancelled"), 2.5f)
    }

    fun toggleShipInterior() = synchronized(stateLock) {
        player.inShipInterior = !player.inShipInterior
        player.interiorRoomIdx = 0
        player.interiorWalkZ = 0f
        soundEngine?.playClick()
        showBanner(
            Localization.text(
                language,
                if (player.inShipInterior) "وضع التجول داخل السفينة — جسر القيادة والمفاعل" else "العودة لمقعد القيادة الخارجي",
                if (player.inShipInterior) "Ship Interior Walk — Bridge, Corridor & Reactor" else "Returned to Flight Seat"
            ),
            2.4f
        )
    }

    fun stepInteriorRoom(delta: Int) = synchronized(stateLock) {
        if (!player.inShipInterior) return
        player.interiorRoomIdx = (player.interiorRoomIdx + delta).coerceIn(0, 2)
        soundEngine?.playClick()
        val roomName = when (player.interiorRoomIdx) {
            0 -> Localization.text(language, "جسر القيادة (Bridge)", "Command Bridge")
            1 -> Localization.text(language, "ممر الطاقم ومخزن الأسلحة", "Crew Corridor & Armory")
            else -> Localization.text(language, "غرفة المفاعل النووي", "Fusion Reactor Bay")
        }
        showBanner(roomName, 1.8f)
    }

    fun toggleSubsystemPower(key: String) = synchronized(stateLock) {
        when (key) {
            "SHIELDS" -> player.shieldsPowered = !player.shieldsPowered
            "WEAPONS" -> player.weaponsPowered = !player.weaponsPowered
            "SCANNER" -> player.scannerPowered = !player.scannerPowered
            "LIFE" -> player.lifeSupportPowered = !player.lifeSupportPowered
            "PD" -> player.pointDefenseActive = !player.pointDefenseActive
        }
        soundEngine?.playClick()
    }

    fun activateEmergencyBattery(): Boolean = synchronized(stateLock) {
        player.emergencyBatteryActive = !player.emergencyBatteryActive
        if (player.emergencyBatteryActive && player.fuel < 8f) {
            player.fuel = 12f
        }
        soundEngine?.playClick()
        return player.emergencyBatteryActive
    }

    fun equipPaintJob(paint: ShipPaintJob): Boolean = synchronized(stateLock) {
        val cost = if (paint == ShipPaintJob.STANDARD) 0 else 320
        if (player.credits < cost) return false
        if (player.paintJob != paint) player.credits -= cost
        player.paintJob = paint
        soundEngine?.playPickup()
        return true
    }

    fun equipThrusterColor(col: ThrusterColor): Boolean = synchronized(stateLock) {
        val cost = if (col == ThrusterColor.CYAN) 0 else 280
        if (player.credits < cost) return false
        if (player.thrusterColor != col) player.credits -= cost
        player.thrusterColor = col
        soundEngine?.playPickup()
        return true
    }

    fun buyOrEquipShieldClass(cls: ShieldClass): Boolean = synchronized(stateLock) {
        val cost = when (cls) {
            ShieldClass.STANDARD -> 0
            ShieldClass.BI_WEAVE -> 950
            ShieldClass.PRISMATIC -> 1850
        }
        if (player.credits < cost) return false
        if (player.shieldClass != cls) player.credits -= cost
        player.shieldClass = cls
        player.shield = player.maxShield()
        soundEngine?.playPickup()
        return true
    }

    fun buyOrEquipArmorComposite(arm: ArmorComposite): Boolean = synchronized(stateLock) {
        val cost = when (arm) {
            ArmorComposite.STANDARD -> 0
            ArmorComposite.LIGHTWEIGHT -> 800
            ArmorComposite.MILITARY -> 1600
            ArmorComposite.THERMAL_MIRRORED -> 1400
        }
        if (player.credits < cost) return false
        if (player.armorComposite != arm) player.credits -= cost
        player.armorComposite = arm
        player.hull = player.maxHull()
        soundEngine?.playPickup()
        return true
    }

    fun equipWeaponMountMode(mode: WeaponMountMode): Boolean = synchronized(stateLock) {
        val cost = 450
        if (player.credits < cost && mode != WeaponMountMode.GIMBALLED) return false
        if (player.weaponMountMode != mode && mode != WeaponMountMode.GIMBALLED) player.credits -= cost
        player.weaponMountMode = mode
        soundEngine?.playClick()
        return true
    }

    fun buyShieldBooster(): Boolean = synchronized(stateLock) {
        if (player.shieldBoostersCount >= 4 || player.credits < 650) return false
        player.credits -= 650
        player.shieldBoostersCount += 1
        player.shield = player.maxShield()
        soundEngine?.playPickup()
        return true
    }

    fun buyExtraFuelTank(): Boolean = synchronized(stateLock) {
        if (player.extraFuelTanksCount >= 3 || player.credits < 520) return false
        player.credits -= 520
        player.extraFuelTanksCount += 1
        player.fuel = player.maxFuelCapacity()
        soundEngine?.playPickup()
        return true
    }

    fun upgradeFsdEngineering(): Boolean = synchronized(stateLock) {
        if (player.fsdEngLevel >= 4 || player.credits < 1100) return false
        player.credits -= 1100
        player.fsdEngLevel += 1
        soundEngine?.playSupercharge()
        return true
    }

    fun upgradeEmpHardening(): Boolean = synchronized(stateLock) {
        if (player.empHardeningLevel >= 3 || player.credits < 780) return false
        player.credits -= 780
        player.empHardeningLevel += 1
        soundEngine?.playPickup()
        return true
    }

    fun buyFleetCarrier(): Boolean = synchronized(stateLock) {
        if (player.fleetCarrierOwned) {
            fleetCarrierPos = player.pos + Vec3d(2_200.0, 220.0, -3_000.0)
            soundEngine?.playSupercruise()
            showBanner(Localization.text(language, "قفزت حاملة الأسطول إلى موقعك!", "Fleet Carrier Warped to Your Position!"), 2.8f)
            return true
        }
        val price = 15_000
        if (player.credits < price) return false
        player.credits -= price
        player.fleetCarrierOwned = true
        fleetCarrierPos = player.pos + Vec3d(2_200.0, 220.0, -3_000.0)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "مبارك! امتلكت حاملة الأسطول الفضائية العملاقة!", "Acquired Mobile Fleet Carrier Battleship!"), 3.4f)
        return true
    }

    fun buyFuelScoopFilter(): Boolean = synchronized(stateLock) {
        if (player.fuelScoopFilterOwned || player.credits < 720) return false
        player.credits -= 720
        player.fuelScoopFilterOwned = true
        soundEngine?.playPickup()
        return true
    }

    fun buyColdThrusters(): Boolean = synchronized(stateLock) {
        if (player.coldThrustersOwned || player.credits < 840) return false
        player.credits -= 840
        player.coldThrustersOwned = true
        soundEngine?.playPickup()
        return true
    }

    fun toggleInsurance(): Boolean = synchronized(stateLock) {
        player.shipInsurancePaid = !player.shipInsurancePaid
        soundEngine?.playClick()
        return player.shipInsurancePaid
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
        soundEngine?.playScanComplete()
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

    // =========================================================================
    // Section 8: Diplomacy, Factions, Alien Language, Engineers & GalNet API
    // =========================================================================

    fun adjustFactionRep(
        faction: MajorFaction,
        delta: Int,
        reasonAr: String = "",
        reasonEn: String = "",
        silent: Boolean = false
    ) = synchronized(stateLock) {
        val cur = player.factionReputation[faction] ?: 0
        val next = (cur + delta).coerceIn(-100, 100)
        player.factionReputation[faction] = next
        val prevTier = FactionStandingTier.fromReputation(cur)
        val newTier = FactionStandingTier.fromReputation(next)
        if ((newTier == FactionStandingTier.FRIENDLY || newTier == FactionStandingTier.ALLIED) &&
            !player.grantedPermits.contains(faction)
        ) {
            player.grantedPermits.add(faction)
            val fName = Localization.text(language, faction.nameAr, faction.nameEn)
            showBanner(Localization.text(language, "تم منحك تصريح دخول أنظمة $fName!", "Granted System Entry Permit for $fName!"), 3.2f)
        }
        if (delta > 0 && next >= 20) {
            val newRank = (next / 20).coerceIn(0, 5)
            val oldRank = player.factionMilitaryRank[faction] ?: 0
            if (newRank > oldRank) {
                player.factionMilitaryRank[faction] = newRank
                if (!silent) {
                    val fName = Localization.text(language, faction.nameAr, faction.nameEn)
                    showBanner(Localization.text(language, "ترقية رتبة لدى $fName -> الرتبة $newRank!", "Promoted to Rank $newRank in $fName!"), 2.8f)
                }
            }
        }
        if (!silent && prevTier != newTier) {
            val fName = Localization.text(language, faction.nameAr, faction.nameEn)
            val tName = Localization.text(language, newTier.nameAr, newTier.nameEn)
            showBanner(Localization.text(language, "علاقتك مع $fName أصبحت: $tName", "Standing with $fName is now: $tName"), 2.6f)
        }
    }

    fun addGalNetNews(headAr: String, headEn: String, bodyAr: String, bodyEn: String) {
        val id = "news_${player.activeGalNetNews.size}_${totalTime.toInt()}"
        val ts = "Cycle ${3306 + player.visitedSeeds.size}.${(totalTime.toInt() % 99) + 1}"
        player.activeGalNetNews.add(0, GalNetNewsItem(id, headAr, headEn, bodyAr, bodyEn, ts))
        if (player.activeGalNetNews.size > 12) {
            player.activeGalNetNews.removeAt(player.activeGalNetNews.lastIndex)
        }
    }

    fun nearestAsteroidBaseInRange(): AsteroidBase? {
        return currentSystem().asteroidBases.firstOrNull { it.pos.distanceTo(player.pos) <= it.radiusMeters * 3.2 }
    }

    fun nearestSection8InteractLabel(): String? {
        val sys = currentSystem()
        val candidates = ArrayList<Pair<Double, String>>(4)
        sys.monuments.filter { !it.scanned && it.pos.distanceTo(player.pos) <= 4_500.0 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
            ?.let { candidates.add(it.pos.distanceTo(player.pos) to Localization.text(language, "مسح: ${it.nameAr}", "Scan: ${it.nameEn}")) }
        sys.spaceBarnacles.filter { !it.harvested && it.pos.distanceTo(player.pos) <= 3_500.0 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
            ?.let { candidates.add(it.pos.distanceTo(player.pos) to Localization.text(language, "حصاد أصداف حيوية", "Harvest Space Barnacles")) }
        sys.envoyShips.filter { it.alive && it.pos.distanceTo(player.pos) <= 4_500.0 && (it.kind == EnvoyKind.TRADER_DISTRESS || it.kind == EnvoyKind.NAMED_ACE) }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
            ?.let { candidates.add(it.pos.distanceTo(player.pos) to Localization.text(language, "تواصل: ${it.nameAr}", "Hail: ${it.nameEn}")) }
        nearestAsteroidBaseInRange()?.let {
            candidates.add(it.pos.distanceTo(player.pos) to Localization.text(language, "اكتشاف: ${it.nameAr}", "Dock/Hail: ${it.nameEn}"))
        }
        return candidates.minByOrNull { it.first }?.second
    }

    fun interactWithNearestSection8Entity(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val mon = sys.monuments.filter { !it.scanned && it.pos.distanceTo(player.pos) <= 4_500.0 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
        val barn = sys.spaceBarnacles.filter { !it.harvested && it.pos.distanceTo(player.pos) <= 3_500.0 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
        val env = sys.envoyShips.filter { it.alive && it.pos.distanceTo(player.pos) <= 4_500.0 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
        val abase = nearestAsteroidBaseInRange()

        val monDist = mon?.pos?.distanceTo(player.pos) ?: Double.MAX_VALUE
        val barnDist = barn?.pos?.distanceTo(player.pos) ?: Double.MAX_VALUE
        val envDist = env?.pos?.distanceTo(player.pos) ?: Double.MAX_VALUE
        val abaseDist = abase?.pos?.distanceTo(player.pos) ?: Double.MAX_VALUE
        val minDist = minOf(monDist, barnDist, envDist, abaseDist)
        if (minDist == Double.MAX_VALUE) return false

        if (mon != null && minDist == monDist) {
            mon.scanned = true
            player.alienLexiconWords += mon.lexiconWordsGain
            player.credits += 450
            gainXp(140)
            if (mon.kind == SpaceEntityKind.GUARDIAN_PILLAR && !mon.artifactCollected) {
                mon.artifactCollected = true
                player.guardianArtifactsCollected += 1
                if (player.guardianArtifactsCollected == 5) {
                    player.credits += 12_000
                    player.unlockedHybridModules.add(AlienHybridModule.GUARDIAN_SHIELD_MATRIX)
                    addGalNetNews(
                        "فتح الخزينة السرية للحارس القديم!",
                        "Ancient Guardian Vault Unlocked!",
                        "جمع أحد القادة القطع الأثرية الخمس وفكّ شيفرة الحضارة المفقودة.",
                        "A commander recovered all 5 Guardian artifacts and unlocked ancient shield technology."
                    )
                    showBanner(Localization.text(language, "تم جمع 5/5 قطع الحارس القديم! فتح الخزينة +12,000 CR وتقنية درع هجينة!", "5/5 Guardian Artifacts! Secret Vault Opened (+12,000 CR & Hybrid Shield)!"), 3.8f)
                } else {
                    showBanner(Localization.text(language, "تم مسح مسلة الحارس القديم (${player.guardianArtifactsCollected}/5) و+${mon.lexiconWordsGain} مفردات!", "Guardian Obelisk Decoded (${player.guardianArtifactsCollected}/5) & +${mon.lexiconWordsGain} Lexicon!"), 3.2f)
                }
            } else {
                val st = Localization.text(language, mon.storyAr, mon.storyEn)
                showBanner("$st (+${mon.lexiconWordsGain} Lexicon)", 3.4f)
            }
            soundEngine?.playScanComplete()
            return true
        }
        if (barn != null && minDist == barnDist) {
            barn.harvested = true
            player.addCargo(barn.bioResource, 2)
            player.alienLexiconWords += 2
            player.credits += 380
            soundEngine?.playScanComplete()
            showBanner(Localization.text(language, "حصاد Space Barnacle بنجاح! +380 CR و +2 مفردات", "Space Barnacles Harvested! +380 CR & +2 Lexicon!"), 2.8f)
            return true
        }
        if (env != null && minDist == envDist) {
            when (env.kind) {
                EnvoyKind.TRADER_DISTRESS -> if (!env.helped) {
                    env.helped = true
                    player.activeTraderDistressId = null
                    player.credits += 650
                    adjustFactionRep(MajorFaction.INDEPENDENT_TRADERS, 10, "إسعاف قافلة تاجر", "Merchant Rescue")
                    soundEngine?.playScanComplete()
                    showBanner(Localization.text(language, "تم إنقاذ التاجر المهدد! مكافأة فورية +650 CR!", "Merchant Distress Assisted! +650 CR Reward!"), 2.8f)
                    return true
                }
                EnvoyKind.NAMED_ACE -> {
                    player.aceRelationshipScore += 1
                    player.credits += 300
                    adjustFactionRep(MajorFaction.EXPLORERS_GUILD, 6, "لقاء القبطان زين", "Ace Encounter")
                    soundEngine?.playScanComplete()
                    showBanner(Localization.text(language, "القبطان زين يشاركك إحداثيات كنز فضائي! (+300 CR، علاقة #${player.aceRelationshipScore})", "Capt. Zain shares deep-space charts! (+300 CR, Bond Lv.${player.aceRelationshipScore})"), 3.0f)
                    return true
                }
                else -> {
                    showBanner(Localization.text(language, "تحية دبلوماسية من ${env.nameAr}!", "Diplomatic Hail from ${env.nameEn}!"), 2.2f)
                    return true
                }
            }
        }
        if (abase != null) {
            abase.discovered = true
            player.credits += 450
            soundEngine?.playScanComplete()
            showBanner(Localization.text(language, "اكتشفت ${abase.nameAr}! تم تأمين إحداثياتها (+450 CR)", "Discovered ${abase.nameEn}! +450 CR!"), 2.8f)
            return true
        }
        return false
    }

    fun deliverExplorationDataToFaction(faction: MajorFaction): Int = synchronized(stateLock) {
        val dataUnits = (player.planetsScannedCount + player.visitedSeeds.size + player.exobiologySamplesCount).coerceAtLeast(1)
        val bonusMult = when (faction) {
            MajorFaction.EXPLORERS_GUILD -> 1.45f
            MajorFaction.AURELIAN_CONSORTIUM -> 1.35f
            else -> 1.15f
        }
        val reward = (dataUnits * 125 * bonusMult).toInt()
        player.credits += reward
        player.explorersGuildRank = (player.explorersGuildRank + 1).coerceAtMost(10)
        adjustFactionRep(faction, 14, "تسليم بيانات استكشاف", "Exploration Cartographics")
        addGalNetNews(
            "تسليم خرائط فضائية نادرة لصالح ${faction.nameAr}",
            "Rare Cartographics Sold to ${faction.nameEn}",
            "سلمت سفينة استكشاف بيانات سدم وثقوب سوداء بقيمة $reward CR.",
            "Deep-space telemetry worth $reward CR delivered to ${faction.nameEn}."
        )
        soundEngine?.playScanComplete()
        return reward
    }

    fun joinMiningSyndicate(): Boolean = synchronized(stateLock) {
        if (player.miningSyndicateMember) return false
        if (player.credits < 600) return false
        player.credits -= 600
        player.miningSyndicateMember = true
        adjustFactionRep(MajorFaction.MINING_SYNDICATE, 30, "الانضمام لنقابة التعدين", "Joined Mining Syndicate")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "انضممت لنقابة التعدين! حماية أمنية مفعلة في أحزمة الكويكبات", "Joined Deep-Core Mining Syndicate! Asteroid Security Active!"), 3.0f)
        return true
    }

    fun payBountiesViaInterstellarBroker(): Boolean = synchronized(stateLock) {
        if (player.playerBountyCredits <= 0 && player.notorietyLevel == 0) return false
        val fee = (player.playerBountyCredits * 1.15f).toInt().coerceAtLeast(250)
        if (player.credits < fee) return false
        player.credits -= fee
        player.playerBountyCredits = 0
        player.notorietyLevel = 0
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "شبكة الوسطاء الأحرار: تم تسوية جميع الغرامات (-$fee CR)", "Interstellar Brokers: All Bounties & Fines Settled (-$fee CR)!"), 2.8f)
        return true
    }

    fun sellContrabandAtBlackMarket(res: ResourceType, amount: Int = 1): Int = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull()
        val atBase = nearestAsteroidBaseInRange() != null
        if (!atBase && st?.hasBlackMarket != true) return 0
        val qty = player.removeCargo(res, amount)
        if (qty <= 0) return 0
        val payout = (priceAtCurrentStation(res) * 1.45f * qty).toInt()
        player.credits += payout
        adjustFactionRep(MajorFaction.CORSAIR_CLANS, 5, "تجارة السوق السوداء", "Black Market Trade", silent = true)
        soundEngine?.playPickup()
        return payout
    }

    fun engineerOverdriveUpgrade(spec: EngineerSpecialist): Boolean = synchronized(stateLock) {
        val sysRep = player.factionReputation.values.maxOrNull() ?: 0
        val discoveries = player.visitedSeeds.size + player.planetsScannedCount
        if (discoveries < spec.minRepOrDiscoveries && sysRep < 25) {
            showBanner(Localization.text(language, "يتطلب المهندس ${spec.minRepOrDiscoveries} اكتشافات أو سمعة عالية!", "Requires ${spec.minRepOrDiscoveries} discoveries or higher rep!"), 2.4f)
            return false
        }
        val cost = 1_600 + player.engineerOverdriveCount * 750
        if (player.credits < cost) return false
        player.credits -= cost
        player.engineerOverdriveCount += 1
        val curLvl = player.upgrades[spec.upgradeTarget] ?: 1
        player.upgrades[spec.upgradeTarget] = (curLvl + 1).coerceAtMost(6)
        player.hull = player.maxHull()
        player.shield = player.maxShield()
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تعديل هندسي فوق-قياسي لدى ${spec.nameAr}!", "Overcharged Engineering Applied by ${spec.nameEn}!"), 3.0f)
        return true
    }

    fun unlockAlienHybridModule(mod: AlienHybridModule): Boolean = synchronized(stateLock) {
        if (player.unlockedHybridModules.contains(mod)) return true
        val relicsOwned = player.cargo[ResourceType.ALIEN_RELICS] ?: 0
        if (relicsOwned < mod.relicCost || player.credits < mod.creditCost) return false
        player.removeCargo(ResourceType.ALIEN_RELICS, mod.relicCost)
        player.credits -= mod.creditCost
        player.unlockedHybridModules.add(mod)
        player.shield = player.maxShield()
        soundEngine?.playScanComplete()
        val mName = Localization.text(language, mod.nameAr, mod.nameEn)
        showBanner(Localization.text(language, "تم تركيب وحدة هجينة فضائية: $mName!", "Installed Alien-Human Hybrid Module: $mName!"), 3.2f)
        return true
    }

    fun startFestivalRace(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        if (!sys.festivalRaceActive || festivalRaceActive) return false
        festivalRaceActive = true
        festivalRaceTimer = 0f
        festivalCheckpointsHit = 0
        soundEngine?.playSupercruise()
        showBanner(Localization.text(language, "انطلق سباق المهرجان المجري! عبر 5 بوابات حول المحطة!", "Galactic Festival Race Started! Pass 5 Orbital Gates!"), 3.0f)
        return true
    }

    fun advanceBorderWarTick() = synchronized(stateLock) {
        val sys = currentSystem()
        if (sys.atBorderWarWith != null && sys.enemies.count { it.alive && it.faction == EnemyFaction.PIRATE } <= 1) {
            val prev = sys.controllingFaction
            val rival = sys.atBorderWarWith!!
            sys.controllingFaction = rival
            sys.atBorderWarWith = prev
            sys.stations.firstOrNull()?.faction = rival
            sys.econState = SystemEconState.PEACE_TREATY
            addGalNetNews(
                "معاهدة سلام وتبدل سيطرة في ${sys.nameAr}",
                "Border Peace & Control Shift in ${sys.nameEn}",
                "آلت سيادة المحطة إلى ${rival.nameAr} بعد انتهاء الاشتباكات مع ${prev.nameAr}.",
                "Station sovereignty transferred to ${rival.nameEn} following border treaty with ${prev.nameEn}."
            )
        } else if (storySystems.size > 4) {
            val warSys = storySystems[4]
            val prev = warSys.controllingFaction
            val rival = warSys.atBorderWarWith
            val newState = if (warSys.econState == SystemEconState.WAR) SystemEconState.BOOM else SystemEconState.WAR
            warSys.econState = newState
            if (rival != null && newState == SystemEconState.WAR) {
                warSys.controllingFaction = rival
                warSys.atBorderWarWith = prev
                warSys.stations.firstOrNull()?.faction = rival
            }
            addGalNetNews(
                "تغير وضع الحدود في ${warSys.nameAr}: ${newState.nameAr}",
                "Border Shift in ${warSys.nameEn}: ${newState.nameEn}",
                "تشهد الأسواق والأمن والسيادة تحولاً فورياً نتيجة معارك الحدود بين الفصائل الكبرى.",
                "Frontier skirmishes shifted local economy, station faction ownership, and defense posture to ${newState.nameEn}."
            )
        }
    }

    fun decodeAlienSpeech(clearAr: String, clearEn: String): String {
        val clear = Localization.text(language, clearAr, clearEn)
        val pct = (player.alienLexiconWords * 10).coerceIn(0, 100)
        if (pct >= 100) return clear
        val words = clear.split(" ")
        val glyphs = listOf("◈◊∆", "❖⌘⟡", "⌬⟐✶", "⚶☍◬")
        return words.mapIndexed { idx, w ->
            val reveal = ((idx * 37) % 100) < pct
            if (reveal) w else glyphs[idx % glyphs.size]
        }.joinToString(" ")
    }

    fun buildNpcDialogOptions(role: NpcRole): List<NpcDialogChoice> {
        val sys = currentSystem()
        return when (role) {
            NpcRole.COMMANDER -> listOf(
                NpcDialogChoice(
                    "cmd_permit",
                    "طلب تصريح طبي / تسهيلات رسو ومكافحة وباء",
                    "Request Medical Permit & Dock Clearance",
                    "تم توثيق تصريحك الطبي وتسهيل أولوية الرسو.",
                    "Medical & quarantine docking clearance granted.",
                    creditDelta = -120,
                    repFaction = sys.controllingFaction,
                    repDelta = 10,
                    grantMedicalPermit = true
                ),
                NpcDialogChoice(
                    "cmd_sponsor",
                    "توقيع عقد رعاية شركة صناعة السفن (-15% سعر)",
                    "Sign Ship Manufacturer Sponsorship (-15% Hull Cost)",
                    "وقّعت عقد رعاية حصرية مع مصانع الفضاء في النظام!",
                    "Exclusive ship-builder sponsorship signed (-15% ship price)!",
                    repFaction = sys.controllingFaction,
                    repDelta = 8,
                    triggerSponsor = true
                )
            )
            NpcRole.SPY_BROKER -> listOf(
                NpcDialogChoice(
                    "spy_coup",
                    "دعم الفصيل الإصلاحي وتغيير نظام المحطة لديمقراطي",
                    "Back Reformist Coup (Switch Station to Democracy)",
                    "نجحت عملية الاستخبارات وتحولت المحطة لحكم ديمقراطي مفتوح!",
                    "Covert operation succeeded — station transitioned to Federal Democracy!",
                    creditDelta = 550,
                    repFaction = MajorFaction.TERRAN_ALLIANCE,
                    repDelta = 12,
                    switchGovToDemocracy = true
                ),
                NpcDialogChoice(
                    "spy_smuggle",
                    "تسليم وثائق تجسس سرية (+مفردات أجنبية ومكافأة)",
                    "Hand Over Encrypted Spy Dossier (+Lexicon & Credits)",
                    "وثائق قيّمة! تم فك تشفير 5 مفردات جديدة ومنحك المكافأة.",
                    "Valuable intel! Decoded 5 alien glyphs and wired payment.",
                    creditDelta = 700,
                    repFaction = MajorFaction.INDEPENDENT_TRADERS,
                    repDelta = 8,
                    lexiconGain = 5
                )
            )
            NpcRole.PIRATE_WARLORD -> listOf(
                NpcDialogChoice(
                    "pir_hostage",
                    "دفع فدية دبلوماسية لفك أسرى الرهائن المدنيين (500 CR)",
                    "Negotiate Hostage Release Ransom (500 CR)",
                    "أطلق الزعيم سراح الرهائن بسلام وارتفعت سمعتك لدى التحالف والتجار!",
                    "Civilian hostages freed peacefully — Alliance & Traders commend your diplomacy!",
                    creditDelta = -500,
                    repFaction = MajorFaction.TERRAN_ALLIANCE,
                    repDelta = 16
                ),
                NpcDialogChoice(
                    "pir_truce",
                    "اتفاق عدم اعتداء مؤقت وتصفية الغرامات لدى العشائر",
                    "Broker Clan Truce & Clear Corsair Bounty",
                    "قبلت العشائر هدنة مؤقتة معك في هذا القطاع.",
                    "Corsair Clans agreed to a sector non-aggression truce.",
                    creditDelta = -350,
                    repFaction = MajorFaction.CORSAIR_CLANS,
                    repDelta = 18,
                    clearBounties = true
                )
            )
            NpcRole.ALIEN_ENVOY -> listOf(
                NpcDialogChoice(
                    "al_lexicon",
                    "تبادل مخطوطات لغوية لفك تشفير لغة أوريليا",
                    "Exchange Star Charts for Aurelian Language Lexicon",
                    "مبعوث أوريليا يمنحك +6 مفردات لغوية ويزيد التوافق السلمي!",
                    "Aurelian Envoy grants +6 Lexicon words and diplomatic harmony!",
                    creditDelta = -200,
                    repFaction = MajorFaction.AURELIAN_CONSORTIUM,
                    repDelta = 14,
                    lexiconGain = 6
                ),
                NpcDialogChoice(
                    "al_peace",
                    "توقيع ميثاق سلام علمي مع حضارة أوريليا",
                    "Sign Scientific Peace Accord with Aurelians",
                    "تم توثيق الميثاق ومنحك تصريح دخول أنظمة أوريليا البلورية!",
                    "Scientific Accord ratified — Aurelian Sector Permit granted!",
                    repFaction = MajorFaction.AURELIAN_CONSORTIUM,
                    repDelta = 28
                )
            )
            NpcRole.COLONIZATION_DIRECTOR -> listOf(
                NpcDialogChoice(
                    "col_escort",
                    "تمويل وتأمين قافلة بناء مستعمرة فضائية جديدة",
                    "Sponsor & Escort New Space Colony Convoy",
                    "تقدمت قافلة الاستعمار بنسبة +25% نحو بناء المحطة الجديدة!",
                    "Colonial convoy progressed +25% toward building a new frontier station!",
                    creditDelta = -400,
                    repFaction = MajorFaction.EXPLORERS_GUILD,
                    repDelta = 15,
                    colonizationStep = true
                ),
                NpcDialogChoice(
                    "col_supplies",
                    "التبرع بوحدات التعدين لدعم البنية التحتية",
                    "Donate Ore & Support Colonial Infrastructure",
                    "ازدادت وتيرة التوسع البشري في القطاع البكر!",
                    "Frontier infrastructure expanded ahead of schedule!",
                    repFaction = MajorFaction.INDEPENDENT_TRADERS,
                    repDelta = 12,
                    colonizationStep = true
                )
            )
        }
    }

    fun applyNpcDialogChoice(role: NpcRole, choice: NpcDialogChoice): String = synchronized(stateLock) {
        if (choice.creditDelta < 0 && player.credits < -choice.creditDelta) {
            return Localization.text(language, "رصيدك غير كافٍ لهذا الخيار!", "Insufficient credits for this dialog option!")
        }
        player.credits = (player.credits + choice.creditDelta).coerceAtLeast(0)
        choice.repFaction?.let { adjustFactionRep(it, choice.repDelta, choice.labelAr, choice.labelEn) }
        if (choice.lexiconGain > 0) player.alienLexiconWords += choice.lexiconGain
        if (choice.grantMedicalPermit) player.medicalPermit = true
        if (choice.clearBounties) {
            player.playerBountyCredits = 0
            player.notorietyLevel = 0
        }
        if (choice.colonizationStep) {
            player.colonizationProgress = (player.colonizationProgress + 25).coerceAtMost(100)
            if (player.colonizationProgress >= 100) {
                player.credits += 3500
                addGalNetNews(
                    "تدشين محطة استعمارية جديدة في القطاع البكر!",
                    "New Frontier Colony Station Inaugurated!",
                    "نجحت القوافل الممولة في بناء محطة فضائية جديدة وفتح طرق تجارية إضافية.",
                    "Escorted colony convoys completed a brand-new starport on the frontier."
                )
            }
        }
        if (choice.triggerSponsor) {
            player.shipManufacturerSponsor = currentSystem().controllingFaction
        }
        if (choice.switchGovToDemocracy) {
            val sys = currentSystem()
            sys.government = GovernmentType.DEMOCRACY
            sys.stations.firstOrNull()?.government = GovernmentType.DEMOCRACY
        }
        soundEngine?.playScanComplete()
        return Localization.text(language, choice.resultAr, choice.resultEn)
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
        for (wh in sys.wormholes) addBlip(wh.pos, 0xFFEC4899.toInt(), 6.0f, clampRim = true)
        for (c in sys.comets) addBlip(c.pos, 0xFF22D3EE.toInt(), 5.0f, clampRim = true)
        for (sb in sys.signalBeacons) {
            if (!sb.salvaged) addBlip(sb.pos, 0xFFF59E0B.toInt(), 5.0f, clampRim = true)
        }
        if (wingman.owned) addBlip(wingman.pos, 0xFF34D399.toInt(), 4.5f)
        for (wk in highWakes) addBlip(wk.pos, 0xFFA855F7.toInt(), 5.0f)
        for (creat in sys.spaceCreatures) if (creat.alive) addBlip(creat.pos, 0xFF2DD4BF.toInt(), 6.2f)
        for (ms in sys.motherships) if (ms.alive) addBlip(ms.pos, if (ms.isHostile) 0xFFEF4444.toInt() else 0xFF2DD4BF.toInt(), 7.5f)
        for (ab in sys.asteroidBases) addBlip(ab.pos, 0xFFF97316.toInt(), 5.8f)
        for (env in sys.envoyShips) if (env.alive) addBlip(env.pos, 0xFFFACC15.toInt(), 4.5f)
        // Nebula Sensor Disruption (#331) obscures far enemy radar blips
        val enemyRadarLimit = if (nebulaSensorDisruption) 18_000.0 else 95_000.0
        for (e in sys.enemies) {
            if (!e.alive || e.pos.distanceTo(player.pos) > enemyRadarLimit) continue
            val blipCol = when {
                !isHostileToPlayer(e) -> 0xFF38BDF8.toInt()
                e.faction == EnemyFaction.SENTINEL -> 0xFFC084FC.toInt()
                e.isBoss -> 0xFFFF1E56.toInt()
                else -> 0xFFEF4444.toInt()
            }
            addBlip(e.pos, blipCol, if (e.isBoss) 6.5f else 4.2f)
        }
        for (pod in lootPods) addBlip(pod.pos, 0xFFFACC15.toInt(), 3.0f)

        val markers = ArrayList<TargetMarker>(24)
        var lockedLabel: String? = null
        fun addMarker(id: String, label: String, worldPos: Vec3d, color: Int, hpFrac: Float = -1f, locked: Boolean = false) {
            val rel = worldPos - lastCameraPos
            val proj = Mat4.projectRelativeDouble(rel, lastViewRotMatrix, lastProjMatrix, viewportW, viewportH)
            val distStr = AstronomicalUnits.formatDistance(worldPos.distanceTo(player.pos))
            if (locked) lockedLabel = "$label ($distStr)"
            markers.add(TargetMarker(id, label, distStr, proj, color, hpFrac, locked))
        }

        for (st in sys.stations) {
            addMarker(st.id, Localization.text(language, st.nameAr, st.nameEn), st.pos, 0xFF22C55E.toInt(), locked = st.id == lockedTargetId)
        }
        for (lp in sys.lagrangePoints) {
            if (lp.id == lockedTargetId || lp.pos.distanceTo(player.pos) < 300_000_000.0) {
                addMarker(lp.id, lp.label, lp.pos, 0xFF2DD4BF.toInt(), locked = lp.id == lockedTargetId)
            }
        }
        for (wg in sys.warpGates) {
            addMarker(wg.id, Localization.text(language, wg.nameAr, wg.nameEn), wg.pos, 0xFFC084FC.toInt(), locked = wg.id == lockedTargetId)
        }
        for (wh in sys.wormholes) {
            addMarker(wh.id, Localization.text(language, wh.nameAr, wh.nameEn), wh.pos, 0xFFEC4899.toInt(), locked = wh.id == lockedTargetId)
        }
        for (c in sys.comets) {
            addMarker(c.id, Localization.text(language, c.nameAr, c.nameEn), c.pos, 0xFF22D3EE.toInt(), locked = c.id == lockedTargetId)
        }
        for (sb in sys.signalBeacons) {
            if (!sb.salvaged) {
                addMarker(sb.id, Localization.text(language, sb.nameAr, sb.nameEn), sb.pos, 0xFFF59E0B.toInt(), locked = sb.id == lockedTargetId)
            }
        }
        for (p in sys.planets) {
            addMarker(p.id, Localization.text(language, p.nameAr, p.nameEn), p.pos, 0xFF38BDF8.toInt(), locked = p.id == lockedTargetId)
            for (m in p.moons) {
                if (m.pos.distanceTo(player.pos) < p.radiusMeters * 35.0 || m.id == lockedTargetId) {
                    addMarker(m.id, Localization.text(language, m.nameAr, m.nameEn), m.pos, 0xFF93C5FD.toInt(), locked = m.id == lockedTargetId)
                }
            }
        }
        for (wk in highWakes) {
            if (wk.pos.distanceTo(player.pos) < 35_000.0) {
                addMarker(wk.id, Localization.text(language, "أثر قفز: ${wk.fugitiveNameAr}", "High Wake: ${wk.fugitiveNameEn}"), wk.pos, 0xFFA855F7.toInt())
            }
        }
        for (creat in sys.spaceCreatures) {
            if (creat.alive && creat.pos.distanceTo(player.pos) < 42_000.0) {
                addMarker(creat.id, Localization.text(language, creat.nameAr, creat.nameEn), creat.pos, 0xFF2DD4BF.toInt())
            }
        }
        for (ms in sys.motherships) {
            if (ms.alive && ms.pos.distanceTo(player.pos) < 85_000.0) {
                addMarker(ms.id, Localization.text(language, ms.nameAr, ms.nameEn), ms.pos, if (ms.isHostile) 0xFFEF4444.toInt() else 0xFF2DD4BF.toInt(), (ms.hp + ms.shield) / (ms.maxHp + ms.maxShield))
            }
        }
        for (mon in sys.monuments) {
            if (!mon.scanned && mon.pos.distanceTo(player.pos) < 35_000.0) {
                addMarker(mon.id, Localization.text(language, mon.nameAr, mon.nameEn), mon.pos, 0xFFA855F7.toInt())
            }
        }
        for (ab in sys.asteroidBases) {
            if (ab.pos.distanceTo(player.pos) < 45_000.0) {
                addMarker(ab.id, Localization.text(language, ab.nameAr, ab.nameEn), ab.pos, 0xFFF97316.toInt())
            }
        }
        for (env in sys.envoyShips) {
            if (env.alive && env.pos.distanceTo(player.pos) < 30_000.0) {
                addMarker(env.id, Localization.text(language, env.nameAr, env.nameEn), env.pos, 0xFFFACC15.toInt())
            }
        }
        var leadProj: ScreenProjection? = null
        val activeBoltSpd = player.equippedWeapon.speedMps
        for (e in sys.enemies) {
            if (!e.alive) continue
            val d = e.pos.distanceTo(player.pos)
            if (d < 55_000.0 || e.id == lockedTargetId) {
                val frac = ((e.hp + e.shield) / (e.maxHp + e.maxShield)).coerceIn(0f, 1f)
                val isLocked = e.id == lockedTargetId
                val mCol = when {
                    !isHostileToPlayer(e) -> 0xFF38BDF8.toInt()
                    e.faction == EnemyFaction.SENTINEL -> 0xFFC084FC.toInt()
                    else -> 0xFFEF4444.toInt()
                }
                addMarker(
                    e.id,
                    Localization.text(language, e.nameAr, e.nameEn),
                    e.pos,
                    mCol,
                    frac,
                    isLocked
                )
                if (isLocked && d < 32_000.0) {
                    val leadPos = OrbitalMechanics.computeLeadTargetPos(
                        player.pos, player.vel, activeBoltSpd, e.pos, e.vel, e.accel
                    )
                    leadProj = Mat4.projectRelativeDouble(
                        leadPos - lastCameraPos,
                        lastViewRotMatrix,
                        lastProjMatrix,
                        viewportW,
                        viewportH
                    )
                }
            }
        }

        // Orbital Telemetry strings: Delta-V, Periapsis/Apoapsis & Hohmann Phase
        val op = player.orbitPrediction
        val peLabel = op?.periapsisPos?.let { "Pe ${AstronomicalUnits.formatDistance(op.periapsisDistMeters)}" }
        val apLabel = op?.apoapsisPos?.let { "Ap ${AstronomicalUnits.formatDistance(op.apoapsisDistMeters)}" }
        val deltaV = player.remainingDeltaVMps()
        val dvFormatted = if (deltaV >= 1_000.0) {
            String.format("%.1f km/s", deltaV / 1_000.0)
        } else {
            String.format("%.0f m/s", deltaV)
        }

        // Mark 3D Apoapsis/Periapsis markers on HUD when bound in orbit (#55)
        if (op != null && op.periapsisPos != null) {
            addMarker("orb_pe", "Pe", op.periapsisPos, 0xFF34D399.toInt())
        }
        if (op != null && op.apoapsisPos != null && op.isBound) {
            addMarker("orb_ap", "Ap", op.apoapsisPos, 0xFFFACC15.toInt())
        }

        val surf = activeSurface
        val isOnSurface = player.flightDomain != FlightDomain.SPACE && surf != null

        if (isOnSurface && surf != null) {
            markers.clear()
            blips.clear()
            val me = SurfaceSimulation.activeEntityPosition(player)
            val surfOrient = when (player.flightDomain) {
                FlightDomain.ROVER -> player.roverOrient
                FlightDomain.EVA_FOOT -> player.evaOrient
                else -> player.surfaceShipOrient
            }
            val invSurf = surfOrient.conjugate()
            val surfRadarRange = 950.0
            for (poi in surf.pois) {
                if (poi.completed && poi.type != SurfacePoiType.STARPORT_PAD && poi.type != SurfacePoiType.PLAYER_BEACON && poi.type != SurfacePoiType.PLAYER_OUTPOST) continue
                val rel = poi.pos - me
                val dist = rel.length()
                val local = invSurf.rotate(if (dist > 0.1f) rel / dist else Vec3.FORWARD)
                val normR = (dist / surfRadarRange).coerceIn(0.0, 1.0).toFloat()
                val blipCol = when (poi.type) {
                    SurfacePoiType.STARPORT_PAD -> 0xFF22C55E.toInt()
                    SurfacePoiType.PIRATE_OUTPOST -> 0xFFEF4444.toInt()
                    SurfacePoiType.ALIEN_RUIN -> 0xFFA855F7.toInt()
                    SurfacePoiType.CANYON_RING -> 0xFF38BDF8.toInt()
                    SurfacePoiType.PLAYER_BEACON, SurfacePoiType.PLAYER_OUTPOST -> 0xFF2DD4BF.toInt()
                    else -> 0xFFFACC15.toInt()
                }
                blips.add(RadarBlip(local.x * normR, local.y * normR, local.z * normR, blipCol, 4.8f))

                if (dist < 1400f || poi.type == SurfacePoiType.STARPORT_PAD || (poi.type == SurfacePoiType.CANYON_RING && poi.ringOrder == player.canyonRingsCleared)) {
                    val poiD = Vec3d(poi.pos.x.toDouble(), poi.pos.y.toDouble(), poi.pos.z.toDouble())
                    val proj = Mat4.projectRelativeDouble(poiD - lastCameraPos, lastViewRotMatrix, lastProjMatrix, viewportW, viewportH)
                    markers.add(
                        TargetMarker(
                            poi.id,
                            Localization.text(language, poi.nameAr, poi.nameEn),
                            "${dist.toInt()} m",
                            proj,
                            blipCol,
                            hpFraction = if (poi.type == SurfacePoiType.PIRATE_OUTPOST) (poi.hp / poi.maxHp).coerceIn(0f, 1f) else -1f
                        )
                    )
                }
            }
            if (player.flightDomain != FlightDomain.LANDED_IN_SHIP && player.flightDomain != FlightDomain.ATMOSPHERIC_FLIGHT) {
                val shipD = Vec3d(player.surfaceShipPos.x.toDouble(), player.surfaceShipPos.y.toDouble(), player.surfaceShipPos.z.toDouble())
                val proj = Mat4.projectRelativeDouble(shipD - lastCameraPos, lastViewRotMatrix, lastProjMatrix, viewportW, viewportH)
                val sd = me.distanceTo(player.surfaceShipPos).toInt()
                markers.add(TargetMarker("my_ship_surface", Localization.text(language, "سفينتك", "Your Ship"), "$sd m", proj, 0xFF38BDF8.toInt()))
            }
        }

        val nearStation = if (isOnSurface) null else nearestStationInDockRange()
        val nearGate = if (isOnSurface) null else nearestWarpGateInRange()
        val nearWormhole = if (isOnSurface) null else nearestWormholeInRange()
        val nearPlanet = if (isOnSurface) null else nearestOrbitalPlanet()
        val nearSignal = if (isOnSurface) null else nearestSignalBeaconInRange()
        val nearPoi = if (isOnSurface) nearestSurfacePoi() else null
        val actPosSurf = if (isOnSurface) SurfaceSimulation.activeEntityPosition(player) else Vec3.ZERO
        val padDist = if (isOnSurface) sqrt(actPosSurf.x * actPosSurf.x + actPosSurf.z * actPosSurf.z) else 9999f
        val nearPadService = isOnSurface && padDist < 62f
        val shipDistSurf = if (isOnSurface) actPosSurf.distanceTo(player.surfaceShipPos) else 9999f
        val canBoardOrDock = (player.flightDomain == FlightDomain.ROVER && shipDistSurf <= 48f) ||
            (player.flightDomain == FlightDomain.EVA_FOOT && (shipDistSurf <= 28f || (player.roverDeployed && actPosSurf.distanceTo(player.roverPos) <= 18f)))
        val canRecall = (player.flightDomain == FlightDomain.ROVER || player.flightDomain == FlightDomain.EVA_FOOT) && shipDistSurf > 55f
        val canWeld = player.flightDomain == FlightDomain.EVA_FOOT && shipDistSurf <= 28f && (player.hull < player.maxHull() || player.solarPanelsBroken)

        val canyonText = if (isOnSurface && (player.canyonRaceActive || player.canyonRingsCleared > 0)) {
            Localization.text(language, "سباق الأخدود: ${player.canyonRingsCleared}/5 (${String.format("%.1fs", player.canyonRaceTimer)})", "Canyon Run: ${player.canyonRingsCleared}/5 (${String.format("%.1fs", player.canyonRaceTimer)})")
        } else null

        val activeMission = missions.firstOrNull { it.accepted && !it.claimed }
        val missionText = activeMission?.let {
            val t = Localization.text(language, it.titleAr, it.titleEn)
            "$t (${it.progress}/${it.targetCount})"
        }

        val galCoordLabel = String.format(
            "GAL (%.0f, %.0f, %.0f) ly",
            sys.galPosLy.x, sys.galPosLy.y, sys.galPosLy.z
        )

        val banner = statusBanner ?: when {
            player.canopyCracked -> Localization.text(language, "تصدع زجاج القمرة! متبقي ${player.canopyOxygenTimer.toInt()}ث أكسجين!", "CANOPY BREACH! ${player.canopyOxygenTimer.toInt()}s Emergency O2!")
            player.pullUpWarning -> Localization.text(language, "تحذير ارتطام بالأرض! ارفع الأنف PULL UP!", "TERRAIN WARNING! PULL UP!")
            player.inExclusionZone -> Localization.text(language, "تحذير: النطاق الحرج للنجم EXCLUSION ZONE!", "WARNING: STELLAR EXCLUSION ZONE!")
            player.heat >= 86f -> Localization.overheatMsg(language)
            isOnSurface && surf?.dustStormActive == true -> Localization.text(language, "عاصفة غبار سطحية نشطة — رياح جانبية!", "Surface Dust Storm — High Crosswind!")
            currentHazardWarning != null -> currentHazardWarning
            player.eclipseShielded -> Localization.text(language, "حماية الكسوف: تبريد فوري خلف الكوكب!", "ECLIPSE SHIELDING: Solar Heat Blocked!")
            player.scoopingFuel -> Localization.fuelScoopMsg(language)
            nearPlanet != null -> Localization.orbitalZoneMsg(language, Localization.text(language, nearPlanet.nameAr, nearPlanet.nameEn))
            else -> null
        }

        // Section 6 (#283): Rear Threat / Missile Warning Detector
        val fwdD = player.orientation.forwardDouble()
        var closestRear = Double.MAX_VALUE
        for (e in sys.enemies) {
            if (!e.alive) continue
            val dE = e.pos.distanceTo(player.pos)
            if (dE < 5_000.0 && (e.pos - player.pos).normalized().dot(fwdD) < -0.42 && dE < closestRear) {
                closestRear = dE
            }
        }
        for (p in projectiles) {
            if (!p.isPlayer && p.isMissile) {
                val dP = p.pos.distanceTo(player.pos)
                if (dP < 5_000.0 && (p.pos - player.pos).normalized().dot(fwdD) < -0.25 && dP < closestRear) {
                    closestRear = dP
                }
            }
        }
        val rearThreatStr = if (closestRear < 5_000.0) "${(closestRear / 1000.0).let { String.format("%.1f", it) }} km" else null

        HudSnapshot(
            language = language,
            systemName = Localization.text(language, sys.nameAr, sys.nameEn),
            spectralClass = sys.spectralClass,
            starKind = sys.starKind,
            dangerLevel = sys.dangerLevel,
            galCoordLabel = galCoordLabel,
            speedFormatted = AstronomicalUnits.formatSpeed(player.vel.length()),
            supercruiseActive = player.supercruiseActive,
            autopilotActive = player.autopilotActive,
            powerFocus = player.powerFocus,
            heat = player.heat,
            scoopingFuel = player.scoopingFuel,
            throttle = throttle,
            boosting = boostHeld && player.fuel > 0.5f,
            hull = player.hull,
            maxHull = player.maxHull(),
            shield = player.shield,
            maxShield = player.maxShield(),
            fuel = player.fuel,
            maxFuel = player.maxFuelCapacity(),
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
            nearWormholeName = nearWormhole?.let { Localization.text(language, it.nameAr, it.nameEn) },
            nearOrbitalPlanetName = nearPlanet?.let { Localization.text(language, it.nameAr, it.nameEn) },
            nearOrbitalCanHarvest = nearPlanet != null && !nearPlanet.anomalyHarvested,
            nearSignalName = nearSignal?.let { Localization.text(language, it.nameAr, it.nameEn) },
            activeNebulaHazard = currentNebulaName,
            activeHazardWarning = currentHazardWarning,
            discoveredPhenomenaCount = player.visitedSeeds.size + player.planetsScannedCount,
            miningActive = miningBeamTarget != null,
            miningProgress = miningBeamProgress,
            warpTimer = warpTimer,
            statusBanner = banner,
            activeMissionText = missionText,
            lockedTargetLabel = lockedLabel,
            cameraMode = cameraMode,
            gyroEnabled = gyroEnabled,
            flightAssist = flightAssist,
            deltaVFormatted = dvFormatted,
            massTons = player.totalMassTons(),
            timeDilationFactor = player.timeDilationFactor,
            oberthBonusPct = player.oberthBonusPct,
            gravityG = player.gForceStrain,
            periapsisLabel = peLabel,
            apoapsisLabel = apLabel,
            leadProj = leadProj,
            signalBlackout = player.signalBlackout,
            aerobrakingActive = player.aerobrakingActive || player.reentryHeat > 15f,
            purgeCooldown = player.fuelPurgeCooldown,
            probeCooldown = player.probeCooldown,
            solarPanelsBroken = player.solarPanelsBroken,
            flightDomain = player.flightDomain,
            surfacePlanetName = surf?.let { Localization.text(language, it.planetNameAr, it.planetNameEn) },
            altitudeMeters = player.altitudeMeters,
            verticalSpeedMps = player.verticalSpeedMps,
            surfaceGravityG = surf?.gravityG ?: 1f,
            landingGearDown = player.landingGearDown,
            roverDeployed = player.roverDeployed,
            oxygen = player.oxygen,
            maxOxygen = player.maxOxygen,
            reentryHeat = player.reentryHeat,
            pullUpWarning = player.pullUpWarning,
            terrainSlopeDeg = player.terrainSlopeDeg,
            surfaceDustStorm = surf?.dustStormActive == true,
            nearSurfacePoiLabel = nearPoi?.let { Localization.text(language, it.nameAr, it.nameEn) },
            canBoardOrDockShip = canBoardOrDock,
            canRecallShip = canRecall,
            canWeldShip = canWeld,
            canyonRaceText = canyonText,
            nearStarportService = nearPadService,
            thermalScannerActive = player.thermalScannerActive,
            fsdSupercharge = player.fsdSupercharge,
            heatSinkCharges = player.heatSinkCharges,
            solarCollectorsActive = player.solarCollectorsActive,
            eclipseShielded = player.eclipseShielded,
            inExclusionZone = player.inExclusionZone,
            radiationFluxWatts = player.radiationFluxWatts,
            subTarget = player.targetSubSystem,
            silentRunning = player.silentRunning,
            cloakActive = player.cloakTimer > 0f,
            reactorOverclock = player.reactorOverclock,
            headlightsOn = player.headlightsOn,
            cargoScoopOpen = player.cargoScoopOpen,
            canopyCracked = player.canopyCracked,
            canopyOxygenTimer = player.canopyOxygenTimer,
            hullStressPct = player.hullStressPct,
            chaffCharges = player.chaffCharges,
            flareCharges = player.flareCharges,
            scbCharges = player.scbCharges,
            afmuCharges = player.afmuCharges,
            fireGroup = player.fireGroup,
            inShipInterior = player.inShipInterior,
            interiorRoomIdx = player.interiorRoomIdx,
            rearThreatDist = rearThreatStr,
            usedWatts = player.powerUsedWatts(),
            totalWatts = player.powerCapacityWatts(),
            fleetCarrierOwned = player.fleetCarrierOwned,
            autoDockingActive = player.autoDockingActive,
            distressBeaconActive = player.distressBeaconActive,
            equippedWeapon = player.equippedWeapon,
            equippedOrdnance = player.equippedOrdnance,
            multiCannonAmmo = player.multiCannonAmmo,
            specialOrdnanceAmmo = player.specialOrdnanceAmmo,
            wingmanCommand = wingman.command,
            wingmanSquadCount = if (wingman.owned) wingman.squadCount else 0,
            notorietyLevel = player.notorietyLevel,
            playerBountyCredits = player.playerBountyCredits,
            killStreak = player.killStreak,
            critFlashActive = player.lastCritBannerTimer > 0f,
            pirateDemandActive = player.lastPirateDemandId != null,
            wakeAnomalyNear = highWakes.any { it.pos.distanceTo(player.pos) < 12_000.0 },
            noFireZoneActive = noFireZoneActive,
            stationUnderSiege = player.stationUnderSiege,
            fleetBattleActive = player.fleetBattleActive,
            controllingFaction = sys.controllingFaction,
            systemEconState = sys.econState,
            systemLawLevel = sys.lawLevel,
            alienLexiconWords = player.alienLexiconWords,
            guardianArtifacts = player.guardianArtifactsCollected,
            hyperdictionActive = player.hyperdictionTimer > 0f,
            nearEntityInteractLabel = if (isOnSurface) null else nearestSection8InteractLabel(),
            nearAsteroidBaseName = if (isOnSurface) null else nearestAsteroidBaseInRange()?.let { Localization.text(language, it.nameAr, it.nameEn) },
            activeDistressTrader = player.activeTraderDistressId != null,
            festivalRaceAvailable = !isOnSurface && sys.festivalRaceActive && !festivalRaceActive && nearStation != null
        )
    }
}

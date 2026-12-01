package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.audio.AudioBus
import com.lotm.spaceodyssey.audio.AudioOutputMode
import com.lotm.spaceodyssey.audio.RadioSignalKind
import com.lotm.spaceodyssey.audio.MusicMood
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
    // Section 10 mining runtime flags (#451-#500)
    @Volatile var miningLaserHeld: Boolean = false
    @Volatile var tractorOverdrive: Boolean = false
    var pulseWaveTimer: Float = 0f
    var miningFogDensity: Float = 0f
    var acidCorrosionPct: Float = 0f
    var asteroidCollisionAlarm: Boolean = false
    var truckHailAvailable: Boolean = false
    var binaryCollisionTimer: Float = 30f
    var bioEnergyCharged: Float = 0f
    var trackBeamProgress: Float = 0f
    var dockingTrafficViolation: Boolean = false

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
                soundEngine?.playWarp()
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
            updateSection9Economy(dt, sys)
            updateSection10Mining(dt, sys)
            updateSection11Science(dt, sys)
            updateSection12Stations(dt, sys)
            updateSection13Traffic(dt, sys)
            updateSection14Story(dt, sys)
            updateSection15Graphics(dt, sys)
            updateSection16Audio(dt, sys)
            updateSection17Ui(dt)
            updateSection18Progression(dt)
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
                    soundEngine?.playWarp()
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
        // Section 10 (#475): the mining laser only heats up while actually cutting rock.
        player.miningLaserHeld = false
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
                    // Section 10 (#462, #474, #475): hardness class & laser tier scale the cut rate.
                    val astCls = asteroidClassOf(ast)
                    val beamDmg = effectiveMiningPower() / astCls.hardnessMult
                    ast.hp -= beamDmg * dt
                    ast.hitFlash = 0.6f
                    player.miningLaserHeld = true
                    miningBeamProgress = (1f - (ast.hp / ast.maxHp)).coerceIn(0f, 1f)
                    soundEngine?.playMiningPulse()
                    if (Random.nextFloat() < 0.35f) {
                        val relAst = (ast.pos - player.pos).toVec3()
                        particles.emitSparks(relAst, ast.oreType.colorR, ast.oreType.colorG, ast.oreType.colorB, 2)
                    }
                    // (#469) The beam kicks up a lingering asteroid dust cloud.
                    if (Random.nextFloat() < dt * 0.8f && sys.dustClouds.size < 24) {
                        sys.dustClouds.add(
                            AsteroidDustCloud(
                                id = "dust_${ast.id}_${sys.dustClouds.size}",
                                pos = ast.pos,
                                life = 70f,
                                density = 0.45f,
                                colorR = ast.oreType.colorR,
                                colorG = ast.oreType.colorG,
                                colorB = ast.oreType.colorB
                            )
                        )
                    }
                    // (#463) Overheating the beam on a volatile asteroid detonates the gas pocket.
                    val interior = interiorFor(ast)
                    if (interior.hasGasPocket && player.miningHeatPct > 92f && Random.nextFloat() < dt * 0.9f) {
                        executeOreBurst(ast, 4)
                        ast.hp = 0f
                        interior.fractured = true
                        onAsteroidDestroyed(ast)
                        showBanner(
                            Localization.text(
                                language,
                                "أفرطت في تسخين الكويكب فانفجر جيب الغاز بداخله!",
                                "You overheated the asteroid and its gas pocket blew apart!"
                            ),
                            2.8f
                        )
                        return
                    }
                    // (#452, #453) Ore trickles into the hopper as the rock erodes.
                    if (Random.nextFloat() < dt * 1.2f) {
                        player.extractedOrePool[ast.oreType] =
                            (player.extractedOrePool[ast.oreType] ?: 0) + 1
                        player.miningSessionTons += 1
                        player.totalTonsMined += 1
                        player.miningSkillXp += 4
                        recorderAddTons(1)
                        player.extractedOreValue = refineryNetValue()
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
        // Section 9 (#422): Freshly mined ore is graded for purity (low/medium/99% pure).
        if (ast.oreType.appliesPurityGrades) {
            val purity = 30 + Random.nextInt(70)
            player.oreGrades[ast.oreType] = OreGrade.fromPurity(purity)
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
        return marketPrice(st, res, sys.econState, sys.starKind)
    }

    /**
     * Section 9 (#401): Real live supply/demand pricing.
     * Price = base value x station multiplier x economic state x supply/demand imbalance,
     * then biased by sieges (#424), fuel shortages (#436) and blockades.
     */
    fun marketPrice(st: SpaceStation?, res: ResourceType, econ: SystemEconState, starKind: StarKind): Int {
        if (st == null) return res.baseValue
        val mult = st.marketMultipliers[res] ?: 1.0f
        val supply = (st.stock[res] ?: 400).coerceAtLeast(1)
        val demand = (st.demand[res] ?: 400).coerceAtLeast(1)
        // Scarcity multiplier: empty stock + high demand pushes prices far above base.
        val imbalance = (demand.toFloat() / supply.toFloat()).coerceIn(0.35f, 3.2f)
        val liveMult = 0.70f + 0.55f * imbalance
        val bhResearchBonus = if ((starKind == StarKind.BLACK_HOLE || starKind == StarKind.QUASAR) && !res.isOre) 1.60f else 1.0f
        // Section 8 (#358, #377, #384): Economic State & Embargo/Outbreak 300% Surge!
        val econBonus = when {
            (econ == SystemEconState.OUTBREAK || econ == SystemEconState.QUARANTINE) && res == ResourceType.MED_SUPPLIES -> 3.0f
            econ == SystemEconState.WAR && (res == ResourceType.TITANIUM || res == ResourceType.FUSION_CELLS || res == ResourceType.WEAPONS) -> 2.4f
            econ == SystemEconState.FAMINE && (res == ResourceType.MED_SUPPLIES || res == ResourceType.HYDRO_FOOD) -> 2.6f
            econ == SystemEconState.LOCKDOWN && res == ResourceType.QUANTUM_CHIPS -> 2.1f
            else -> econ.priceMult
        }
        // (#405) Specialization bias: produced goods are cheap, consumed goods are dear.
        val spec = if (GalaxyGenerator.producedGoods(st.specialization).contains(res)) 0.86f else 1.0f
        // (#424) Pirate siege / price manipulation cartel premium.
        val siegeMult = siegeMultiplierFor(st, res)
        // (#436) Interconnected economy: drained fuel reserves spike hydrogen.
        val fuelMult = if (res == ResourceType.HYDROGEN_FUEL && st.fuelReservesPct < 35f) 1.85f else 1.0f
        return (res.baseValue * mult * liveMult * bhResearchBonus * econBonus * spec * siegeMult * fuelMult)
            .toInt().coerceAtLeast(10)
    }

    /** (#424) Active siege on a specific station/commodity. */
    fun currentSiegeFor(stationId: String, res: ResourceType?): MarketSiege? =
        currentSystem().marketSieges.firstOrNull { it.stationId == stationId && (res == null || it.resource == res) }

    /** (#424) Siege premium resolved in the system that actually owns the station. */
    fun siegeMultiplierFor(st: SpaceStation, res: ResourceType): Float {
        val owner = storySystems.firstOrNull { s -> s.stations.any { it.id == st.id } } ?: currentSystem()
        val siege = owner.marketSieges.firstOrNull { it.stationId == st.id && it.resource == res } ?: return 1.0f
        return siege.priceMultiplier
    }

    /** (#426) Neighbouring station comparison without travelling there. */
    fun neighbouringStationPrices(res: ResourceType, limit: Int = 4): List<Triple<String, Int, Double>> {
        val here = player.galPosLy
        return storySystems
            .filter { it.seed != player.currentSystemSeed }
            .sortedBy { it.galPosLy.distanceTo(here) }
            .take(limit)
            .mapNotNull { sys ->
                val st = sys.stations.firstOrNull() ?: return@mapNotNull null
                val p = marketPrice(st, res, sys.econState, sys.starKind)
                Triple(Localization.text(language, st.nameAr, st.nameEn), p, sys.galPosLy.distanceTo(here))
            }
    }

    /** (#403) Trade route planner: best profit between nearby stations. */
    fun computeTradeRoutes(limit: Int = 6): List<TradeRouteSuggestion> = synchronized(stateLock) {
        val originSys = currentSystem()
        val origin = originSys.stations.firstOrNull()
        val out = ArrayList<TradeRouteSuggestion>()
        if (origin != null) {
            val neighbours = storySystems
                .filter { it.seed != originSys.seed }
                .sortedBy { it.galPosLy.distanceTo(originSys.galPosLy) }
                .take(6)
            for (res in ResourceType.entries) {
                val buy = marketPrice(origin, res, originSys.econState, originSys.starKind)
                for (n in neighbours) {
                    val nst = n.stations.firstOrNull() ?: continue
                    val sell = marketPrice(nst, res, n.econState, n.starKind)
                    if (sell > buy + 6) {
                        out.add(
                            TradeRouteSuggestion(
                                resource = res,
                                fromStationAr = origin.nameAr,
                                fromStationEn = origin.nameEn,
                                toStationAr = nst.nameAr,
                                toStationEn = nst.nameEn,
                                buyPrice = buy,
                                sellPrice = sell,
                                distanceLy = n.galPosLy.distanceTo(originSys.galPosLy)
                            )
                        )
                    }
                }
            }
        }
        out.sortedByDescending { it.profitPerTon }.take(limit).toMutableList()
    }

    /** (#404) 7-day price history for a commodity at the current station. */
    fun priceHistoryFor(res: ResourceType): List<PriceHistoryPoint> {
        val st = currentSystem().stations.firstOrNull() ?: return emptyList()
        return st.priceHistory[res] ?: emptyList()
    }

    /** (#430) Negotiation skill: sells +10% / buys -10% at higher trade skill. */
    fun negotiatedSellPrice(res: ResourceType): Int {
        val base = priceAtCurrentStation(res)
        val bonus = 1f + (player.tradeSkillLevel - 1).coerceIn(0, 5) * 0.022f
        return (base * bonus).toInt()
    }

    fun negotiatedBuyPrice(res: ResourceType): Int {
        val disc = 1.0f - (player.factionTier(currentSystem().controllingFaction).discountPct / 100f)
        val haggle = 1f - (player.tradeSkillLevel - 1).coerceIn(0, 5) * 0.02f
        return (priceAtCurrentStation(res) * disc * haggle).toInt().coerceAtLeast(8)
    }

    fun trainTradeSkill(): Boolean = synchronized(stateLock) {
        if (player.tradeSkillLevel >= 6) return false
        val cost = 800 * player.tradeSkillLevel
        if (player.credits < cost) return false
        player.credits -= cost
        player.tradeSkillLevel += 1
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "مهارة التجارة ${player.tradeSkillLevel}/6 — تفاوض أفضل!", "Trade Skill ${player.tradeSkillLevel}/6 — better haggling!"), 2.4f)
        true
    }

    /** (#414, #429) Docking sequence: police cargo scan then docking & storage fees. */
    fun performDockingProcedure(): Boolean = synchronized(stateLock) {
        if (!canDockAtCurrentStation()) return false
        val cleared = policeCargoScan()
        if (!cleared) return false
        chargeDockingFees()
        deliverCouriersAndPassengers()
        true
    }

    /** (#427, #433) Auto-deliver courier packets & passengers on arrival. */
    fun deliverCouriersAndPassengers() {
        deliverCourierContracts()
        deliverPassengers()
    }

    fun canDockAtCurrentStation(): Boolean {
        val sys = currentSystem()
        if (sys.econState != SystemEconState.QUARANTINE) return true
        return player.medicalPermit || (player.cargo[ResourceType.MED_SUPPLIES] ?: 0) >= 1
    }

    fun buyResource(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val st = sys.stations.firstOrNull()
        val unitPrice = negotiatedBuyPrice(res)
        val totalCost = unitPrice * amount
        if (player.credits < totalCost || player.freeCargo() < amount) return false
        // (#432) Radioactive cargo needs lead-shielded racks.
        if (res.isRadioactive && !player.radiationShieldingOwned) {
            showBanner(Localization.text(language, "تحتاج حاويات رصاصية لحمل ${res.nameAr}!", "Lead-shielded racks required for ${res.nameEn}!"), 2.4f)
            return false
        }
        player.credits -= totalCost
        player.addCargo(res, amount)
        // (#401) Live market: buying drains supply & reduces demand.
        if (st != null) {
            st.stock[res] = ((st.stock[res] ?: 0) - amount).coerceAtLeast(0)
            st.demand[res] = ((st.demand[res] ?: 0) - amount).coerceAtLeast(0)
            st.recordPrice(res, sys.marketDay, marketPrice(st, res, sys.econState, sys.starKind))
        }
        // (#422) Purchased ore is graded by purity.
        if (res.appliesPurityGrades) player.oreGrades[res] = OreGrade.fromPurity(55 + Random.nextInt(45))
        // (#431) Fuel & plasma lots are volatile: they decay with heat and can detonate.
        if (res == ResourceType.HYDROGEN_FUEL || res == ResourceType.PLASMA_CRYSTAL) {
            val existing = player.volatileRuns.firstOrNull { it.resource == res }
            if (existing != null) existing.amount += amount
            else player.volatileRuns.add(
                VolatileCargoRun(res, amount, 100f, heatSensitive = true, explosive = res == ResourceType.PLASMA_CRYSTAL)
            )
        }
        ledgerExpense(totalCost, "شراء ${amount} طن ${res.nameAr}", "Bought $amount t ${res.nameEn}")
        player.totalTradedTons += amount
        soundEngine?.playPickup()
        return true
    }

    fun sellResource(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        // (#414, #416) Stolen/contaminated lots must go through the black market instead.
        if ((player.stolenCargoLots[res] ?: 0) > 0) {
            showBanner(Localization.text(language, "هذه الشحنة مسروقة — بِعها في السوق السوداء!", "Stolen lot — sell it on the Black Market!"), 2.4f)
            return false
        }
        val qty = player.removeCargo(res, amount)
        if (qty <= 0) return false
        val sys = currentSystem()
        val st = sys.stations.firstOrNull()
        // (#422) Ore purity grade multiplies the payout.
        val gradeMult = if (res.appliesPurityGrades) player.gradeOf(res).valueMult else 1f
        // (#430) Negotiation bonus on every sale.
        val earned = (negotiatedSellPrice(res) * qty * gradeMult).toInt()
        player.credits += earned
        player.totalTradeProfit += earned
        player.totalTradedTons += qty
        if (earned > player.biggestDealCredits) player.biggestDealCredits = earned
        // (#401, #436) Selling floods local supply, lowering future prices.
        if (st != null) {
            st.stock[res] = (st.stock[res] ?: 0) + qty
            st.demand[res] = ((st.demand[res] ?: 0) + qty / 2).coerceAtMost(2_500)
            st.recordPrice(res, sys.marketDay, marketPrice(st, res, sys.econState, sys.starKind))
        }
        ledgerIncome(earned, "بيع $qty طن ${res.nameAr}", "Sold $qty t ${res.nameEn}")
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
        val sys = currentSystem()
        val st = sys.stations.firstOrNull()
        var totalEarned = 0
        val sold = ArrayList<ResourceType>()
        for (res in ResourceType.entries) {
            val qty = player.cargo[res] ?: 0
            if (qty > 0 && (player.stolenCargoLots[res] ?: 0) <= 0) {
                val gradeMult = if (res.appliesPurityGrades) player.gradeOf(res).valueMult else 1f
                totalEarned += (negotiatedSellPrice(res) * qty * gradeMult).toInt()
                sold.add(res)
            }
        }
        if (totalEarned > 0) {
            for (res in sold) {
                val qty = player.cargo[res] ?: 0
                player.removeCargo(res, qty)
                player.totalTradedTons += qty
                // (#401) Selling floods supply, deflating the local price.
                if (st != null) {
                    st.stock[res] = (st.stock[res] ?: 0) + qty
                    st.recordPrice(res, sys.marketDay, marketPrice(st, res, sys.econState, sys.starKind))
                }
            }
            player.credits += totalEarned
            player.totalTradeProfit += totalEarned
            if (totalEarned > player.biggestDealCredits) player.biggestDealCredits = totalEarned
            ledgerIncome(totalEarned, "بيع حمولة كاملة", "Sold full cargo")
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
        // (#450) Hull availability is tied to station tech tier & industrial specialization.
        val station = currentSystem().stations.firstOrNull()
        if (station != null && !player.unlockedShips.contains(ship) && !station.shipAvailability(ship)) {
            showBanner(
                Localization.text(
                    language,
                    "هذه المحطة (${station.specialization.nameAr} مستوى ${station.techTier}) لا تبيع ${ship.nameAr}!",
                    "This ${station.specialization.nameEn} station (tier ${station.techTier}) does not stock the ${ship.nameEn}!"
                ), 2.8f
            )
            return false
        }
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
        val relicTaken = player.addCargo(ResourceType.ALIEN_RELICS, 1)
        player.addCargo(ResourceType.TITANIUM, 2)
        // (#414, #416) Boarded cargo is stolen — it must be laundered on the black market.
        if (relicTaken > 0) {
            player.stolenCargoLots[ResourceType.ALIEN_RELICS] = (player.stolenCargoLots[ResourceType.ALIEN_RELICS] ?: 0) + relicTaken
        }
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
            soundEngine?.playWarp()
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
            soundEngine?.playWarp()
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
            player.skillPoints += 2
            player.research.points += 3
            applyPhysiologyAuto()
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


    // =========================================================================
    // Section 9: Economy, Trade, Industry & Manufacturing (401-450)
    // =========================================================================

    val craftingRecipes: List<CraftingRecipe> = listOf(
        CraftingRecipe(
            "craft_missiles", "تصنيع صواريخ موجهة", "Synthesize Homing Missiles",
            mapOf(ResourceType.IRON to 2, ResourceType.POLYMERS to 1),
            CraftOutputKind.ORDNANCE, "missiles", 2
        ),
        CraftingRecipe(
            "craft_chaff", "تصنيع رقائق مضللة", "Synthesize Chaff",
            mapOf(ResourceType.SILVER to 1, ResourceType.POLYMERS to 1),
            CraftOutputKind.CONSUMABLE, "chaff", 2
        ),
        CraftingRecipe(
            "craft_heatsink", "تصنيع مبردات حرارية", "Synthesize Heat Sinks",
            mapOf(ResourceType.PURE_WATER to 2, ResourceType.TITANIUM to 1),
            CraftOutputKind.CONSUMABLE, "heatsink", 1
        ),
        CraftingRecipe(
            "craft_afmu", "تصنيع شحنة إصلاح AFMU", "Synthesize AFMU Charge",
            mapOf(ResourceType.ROBOTICS to 1, ResourceType.TITANIUM to 1),
            CraftOutputKind.CONSUMABLE, "afmu", 1
        ),
        CraftingRecipe(
            "refine_titanium", "تكرير سبيكة تيتانيوم نقية", "Refine Pure Titanium Alloy",
            mapOf(ResourceType.IRON to 4, ResourceType.SILVER to 1),
            CraftOutputKind.ALLOY, ResourceType.TITANIUM.id, 2
        ),
        CraftingRecipe(
            "refine_gold", "تكرير سبائك ذهبية", "Refine Gold Bullion",
            mapOf(ResourceType.GOLD to 3, ResourceType.IRON to 2),
            CraftOutputKind.ALLOY, ResourceType.RARE_METALS.id, 2
        ),
        CraftingRecipe(
            "refine_plasma", "تكرير بلورات بلازما نقية", "Refine Plasma Crystals",
            mapOf(ResourceType.PLASMA_CRYSTAL to 3, ResourceType.URANIUM to 1),
            CraftOutputKind.ALLOY, ResourceType.PLASMA_CRYSTAL.id, 2
        ),
        CraftingRecipe(
            "workshop_railgun", "ورشة: مدفع ريلغن أسطوري", "Workshop: Legendary Railgun",
            mapOf(ResourceType.TITANIUM to 4, ResourceType.QUANTUM_CHIPS to 2, ResourceType.HULL_PLATES to 2),
            CraftOutputKind.MODULE, "bp_railgun", 1, 1800, true, 2
        ),
        CraftingRecipe(
            "workshop_shield", "ورشة: مصفوفة درع أسطورية", "Workshop: Legendary Shield Matrix",
            mapOf(ResourceType.TITANIUM to 3, ResourceType.QUANTUM_CHIPS to 3, ResourceType.ROBOTICS to 2),
            CraftOutputKind.MODULE, "shield_matrix", 1, 2200, true, 3
        )
    )

    private var marketTickTimer: Float = 0f
    private var payrollTimer: Float = 0f
    private var payrollDay: Int = 1

    /** Writes an expense line into the daily P&L ledger (#411). */
    fun ledgerExpense(amount: Int, noteAr: String, noteEn: String) {
        if (amount <= 0) return
        val day = currentSystem().marketDay
        val existing = player.pnlLedger.lastOrNull()
        if (existing != null && existing.day == day) {
            player.pnlLedger[player.pnlLedger.size - 1] = existing.copy(
                expenses = existing.expenses + amount,
                noteAr = noteAr,
                noteEn = noteEn
            )
        } else {
            player.pnlLedger.add(PnlEntry(day, 0, amount, noteAr, noteEn))
            while (player.pnlLedger.size > 14) player.pnlLedger.removeAt(0)
        }
    }

    /** Writes a revenue line into the daily P&L ledger (#411). */
    fun ledgerIncome(amount: Int, noteAr: String, noteEn: String) {
        if (amount <= 0) return
        val day = currentSystem().marketDay
        val existing = player.pnlLedger.lastOrNull()
        if (existing != null && existing.day == day) {
            player.pnlLedger[player.pnlLedger.size - 1] = existing.copy(
                revenue = existing.revenue + amount,
                noteAr = noteAr,
                noteEn = noteEn
            )
        } else {
            player.pnlLedger.add(PnlEntry(day, amount, 0, noteAr, noteEn))
            while (player.pnlLedger.size > 14) player.pnlLedger.removeAt(0)
        }
    }

    /** (#447) Aggregated trade statistics for the commander. */
    fun tradeStatistics(): TradeStatistics = TradeStatistics(
        totalTons = player.totalTradedTons,
        biggestDealCredits = player.biggestDealCredits,
        totalProfit = player.totalTradeProfit,
        profitPerLy = if (player.totalLyTraveled > 1.0) player.totalTradeProfit / player.totalLyTraveled else 0.0,
        contractsCompleted = player.contractsCompletedCount
    )

    /** (#429, #418) Docking, storage & clearance fees — waived by licenses & loyalty. */
    fun chargeDockingFees(): Int = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return 0
        val isHome = st.id == player.homeStationId
        if (isHome && player.loyaltyFreeTickets > 0) {
            player.loyaltyFreeTickets -= 1
            showBanner(Localization.text(language, "تذكرة صيانة الولاء مجانية استُخدمت — رسوم الرسو 0 CR", "Home-station loyalty ticket used — zero docking fees"), 2.6f)
            return 0
        }
        val base = 18 + st.techTier * 9 + (if (st.specialization == StationSpecialization.TOURISM) 22 else 0)
        val licenseDisc = if (player.tradeLicense) 0.45f else 1f
        val homeDisc = if (isHome) 0.5f else 1f
        val fee = (base * licenseDisc * homeDisc).toInt()
        if (player.credits < fee) {
            showBanner(Localization.text(language, "رصيد غير كافٍ لرسوم الرسو ($fee CR)", "Not enough credits for docking fee ($fee CR)"), 2.4f)
            return 0
        }
        player.credits -= fee
        player.dockingFeesPaid += fee
        ledgerExpense(fee, "رسوم رسو وتوقيف", "Docking & storage fees")
        st.dockedShipsHere += 1
        return fee
    }

    /** (#429) Reserve extra permanent storage at the current station. */
    fun payStorageFee(): Boolean = synchronized(stateLock) {
        val cost = 140
        if (player.credits < cost) return false
        player.credits -= cost
        player.dockingFeesPaid += cost
        ledgerExpense(cost, "رسوم تخزين مستودع", "Station vault storage fee")
        soundEngine?.playClick()
        true
    }

    /** (#409, #442) Deposit cargo and blueprints in the station vault. */
    fun depositToVault(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return false
        if ((player.cargo[res] ?: 0) < amount || amount <= 0) return false
        player.removeCargo(res, amount)
        st.vault[res] = (st.vault[res] ?: 0) + amount
        st.vaultGrades[res] = player.gradeOf(res)
        soundEngine?.playClick()
        showBanner(Localization.text(language, "أُودع $amount ${res.nameAr} في المستودع (${st.vault[res]} إجمالي)", "Stored $amount ${res.nameEn} in vault (${st.vault[res]} total)"), 2.4f)
        true
    }

    fun withdrawFromVault(res: ResourceType, amount: Int): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return false
        val stored = st.vault[res] ?: 0
        if (stored < amount || amount <= 0) return false
        if (player.freeCargo() < amount) return false
        st.vault[res] = stored - amount
        if ((st.vault[res] ?: 0) <= 0) st.vault.remove(res)
        player.addCargo(res, amount)
        soundEngine?.playClick()
        true
    }

    /** (#442) Buy a secure blueprint into the crash-proof vault. */
    fun buyBlueprint(bp: ShipBlueprint): Boolean = synchronized(stateLock) {
        if (player.unlockedBlueprints.contains(bp.id)) return false
        if (player.credits < bp.price) return false
        player.credits -= bp.price
        player.unlockedBlueprints.add(bp.id)
        player.blueprintVault.add(bp.id)
        ledgerExpense(bp.price, "شراء مخطط ${bp.nameAr}", "Blueprint purchase ${bp.nameEn}")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "مخطط ${bp.nameAr} محفوظ بأمان في خزنتك!", "${bp.nameEn} secured in your blueprint vault!"), 2.8f)
        true
    }

    fun availableBlueprints(): List<ShipBlueprint> {
        val st = currentSystem().stations.firstOrNull() ?: return emptyList()
        return GalaxyGenerator.ALL_GENERIC_BLUEPRINTS.filter { it.tier <= st.techTier && !player.unlockedBlueprints.contains(it.id) }
    }

    /**
     * (#406, #407, #408, #425) Crafting / synthesis / refinery / emergency fuel.
     * Returns a human readable result message, or null on failure.
     */
    fun craft(recipe: CraftingRecipe): String? = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull()
        val inFlight = player.flightDomain == FlightDomain.SPACE
        if (recipe.requiresBlueprint && !player.unlockedBlueprints.contains(recipe.outputId)) {
            showBanner(Localization.text(language, "تحتاج مخطط ${recipe.nameAr} أولاً!", "You need the ${recipe.nameEn} blueprint first!"), 2.4f)
            return null
        }
        if (!inFlight && st != null && st.techTier < recipe.stationTierNeeded) {
            showBanner(Localization.text(language, "هذه الورشة تحتاج محطة بمستوى ${recipe.stationTierNeeded}+", "This workshop needs a tier-${recipe.stationTierNeeded}+ station"), 2.4f)
            return null
        }
        if (player.credits < recipe.creditCost) return null
        for ((res, qty) in recipe.inputs) {
            if ((player.cargo[res] ?: 0) < qty) {
                showBanner(Localization.text(language, "مواد ناقصة: ${res.nameAr} x$qty", "Missing materials: ${res.nameEn} x$qty"), 2.4f)
                return null
            }
        }
        for ((res, qty) in recipe.inputs) player.removeCargo(res, qty)
        if (recipe.creditCost > 0) {
            player.credits -= recipe.creditCost
            ledgerExpense(recipe.creditCost, "تكلفة تصنيع ${recipe.nameAr}", "Crafting cost ${recipe.nameEn}")
        }
        val msgAr: String
        val msgEn: String
        when (recipe.outputKind) {
            CraftOutputKind.ORDNANCE -> {
                if (recipe.outputId == "missiles") player.missiles = (player.missiles + recipe.outputAmount).coerceAtMost(player.maxMissiles() + 6)
                else player.specialOrdnanceAmmo = (player.specialOrdnanceAmmo + recipe.outputAmount).coerceAtMost(16)
                msgAr = "تم تصنيع ${recipe.outputAmount} ذخيرة: ${recipe.nameAr}"
                msgEn = "Synthesized ${recipe.outputAmount} ordnance: ${recipe.nameEn}"
            }
            CraftOutputKind.CONSUMABLE -> {
                when (recipe.outputId) {
                    "chaff" -> player.chaffCharges = (player.chaffCharges + recipe.outputAmount).coerceAtMost(10)
                    "flare" -> player.flareCharges = (player.flareCharges + recipe.outputAmount).coerceAtMost(10)
                    "heatsink" -> player.heatSinkCharges = (player.heatSinkCharges + recipe.outputAmount).coerceAtMost(6)
                    "afmu" -> player.afmuCharges = (player.afmuCharges + recipe.outputAmount).coerceAtMost(8)
                    "limpet" -> player.limpetCharges = (player.limpetCharges + recipe.outputAmount).coerceAtMost(8)
                }
                msgAr = "تم تصنيع ${recipe.nameAr}"
                msgEn = "Fabricated ${recipe.nameEn}"
            }
            CraftOutputKind.ALLOY -> {
                val outRes = ResourceType.entries.firstOrNull { it.id == recipe.outputId } ?: ResourceType.TITANIUM
                val added = player.addCargo(outRes, recipe.outputAmount)
                player.oreGrades[outRes] = OreGrade.PURE
                msgAr = "مصفاة: +$added ${outRes.nameAr} نقي 99%"
                msgEn = "Refinery: +$added ${outRes.nameEn} (99% pure)"
            }
            CraftOutputKind.MODULE -> {
                when (recipe.outputId) {
                    "bp_railgun" -> {
                        player.unlockedWeapons.add(WeaponType.RAILGUN)
                        player.equippedWeapon = WeaponType.RAILGUN
                    }
                    "shield_matrix" -> player.shieldBoostersCount = (player.shieldBoostersCount + 2).coerceAtMost(4)
                    else -> player.secondaryCurrency += 3
                }
                msgAr = "ورشة الهندسة: تمت صناعة ${recipe.nameAr}!"
                msgEn = "Workshop: ${recipe.nameEn} forged!"
            }
            CraftOutputKind.CREDITS -> {
                player.credits += recipe.outputAmount
                msgAr = "+${recipe.outputAmount} CR"
                msgEn = "+${recipe.outputAmount} CR"
            }
        }
        gainXp(45)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, msgAr, msgEn), 2.8f)
        Localization.text(language, msgAr, msgEn)
    }

    /** (#425) Emergency fuel synthesis from hydrogen & crystals scooped in space. */
    fun synthesizeEmergencyFuel(): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull()
        val nearSt = st != null && st.pos.distanceTo(player.pos) <= st.dockRangeMeters
        val canField = (player.cargo[ResourceType.PURE_WATER] ?: 0) >= 1 || (player.cargo[ResourceType.HYDROGEN_FUEL] ?: 0) >= 1
        when {
            nearSt -> {
                val cost = 240
                if (player.credits < cost) false
                else {
                    player.credits -= cost
                    player.fuel = player.maxFuelCapacity()
                    ledgerExpense(cost, "تعبئة وقود بالمحطة", "Station refuel")
                    soundEngine?.playPickup()
                    showBanner(Localization.text(language, "خزانات الوقود ممتلئة من المحطة!", "Fuel tanks topped off at station!"), 2.2f)
                    true
                }
            }
            canField -> {
                val fromHydrogen = (player.cargo[ResourceType.HYDROGEN_FUEL] ?: 0) >= 1
                if (fromHydrogen) player.removeCargo(ResourceType.HYDROGEN_FUEL, 1) else player.removeCargo(ResourceType.PURE_WATER, 1)
                val gain = if (fromHydrogen) 34f else 22f
                player.fuel = (player.fuel + gain).coerceAtMost(player.maxFuelCapacity())
                soundEngine?.playPickup()
                showBanner(
                    Localization.text(
                        language,
                        "تصنيع وقود طارئ: +${gain.toInt()}% من ${if (fromHydrogen) "الهيدروجين" else "الماء النقي"}!",
                        "Emergency fuel synthesis: +${gain.toInt()}% from ${if (fromHydrogen) "hydrogen" else "purified water"}!"
                    ), 2.8f
                )
                true
            }
            else -> {
                showBanner(Localization.text(language, "تحتاج هيدروجين أو ماء نقي لتصنيع الوقود!", "Need hydrogen or purified water to synthesize fuel!"), 2.4f)
                false
            }
        }
    }

    /** (#432) Buy lead-shielded cargo racks enabling radioactive hauls. */
    fun buyRadiationShielding(): Boolean = synchronized(stateLock) {
        if (player.radiationShieldingOwned) return false
        val cost = 2_400
        if (player.credits < cost) return false
        player.credits -= cost
        player.radiationShieldingOwned = true
        ledgerExpense(cost, "حاويات شحن رصاصية", "Lead-shielded cargo racks")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم تركيب حاويات رصاصية! يمكنك نقل الحمولات الإشعاعية.", "Lead-shielded racks installed! Radioactive cargo unlocked."), 2.8f)
        true
    }

    /** (#433) Install passenger cabins (each holds one contract). */
    fun buyPassengerCabin(): Boolean = synchronized(stateLock) {
        if (player.passengerCabins >= 3) return false
        val cost = 1_600 + player.passengerCabins * 900
        if (player.credits < cost) return false
        player.credits -= cost
        player.passengerCabins += 1
        ledgerExpense(cost, "تركيب مقصورة ركاب", "Passenger cabin install")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم تركيب مقصورة ركاب (${player.passengerCabins}/3)", "Passenger cabin installed (${player.passengerCabins}/3)"), 2.6f)
        true
    }

    private var generatedPassengers: List<PassengerContract> = emptyList()

    /** (#433) Generate passenger cabin contracts at the current station. */
    fun generatePassengerContracts(): List<PassengerContract> = synchronized(stateLock) {
        val sys = currentSystem()
        if (sys.stations.isEmpty()) return emptyList()
        val targets = storySystems.filter { it.seed != sys.seed }
        val rng = Random(sys.seed + 977L)
        val out = ArrayList<PassengerContract>()
        for (i in 0 until 2) {
            val kind = PassengerKind.entries[rng.nextInt(PassengerKind.entries.size)]
            val dest = if (targets.isEmpty()) sys else targets[rng.nextInt(targets.size)]
            val pay = ((260 + rng.nextInt(420)) * kind.payMult).toInt()
            val (reqAr, reqEn) = when (rng.nextInt(3)) {
                0 -> "توقف عند معلم سياحي في الطريق" to "Stop at a scenic landmark en route"
                1 -> "شراء سلعة كمالية من المحطة التالية" to "Buy a luxury good at the next station"
                else -> "تفادي أي ضرر يلحق بالسفينة" to "Avoid any hull damage during transit"
            }
            out.add(
                PassengerContract(
                    id = "pax_${sys.seed}_$i",
                    kind = kind,
                    nameAr = "مسافر ${kind.nameAr} #${i + 1}",
                    nameEn = "${kind.nameEn} Passenger #${i + 1}",
                    rewardCredits = pay,
                    destNameAr = dest.nameAr,
                    destNameEn = dest.nameEn,
                    destSeed = dest.seed,
                    requestAr = reqAr,
                    requestEn = reqEn
                )
            )
        }
        generatedPassengers = out
        out
    }

    fun pendingPassengerOffers(): List<PassengerContract> =
        if (generatedPassengers.isEmpty()) generatePassengerContracts() else generatedPassengers

    fun acceptPassengerContract(id: String): Boolean = synchronized(stateLock) {
        val offer = pendingPassengerOffers().firstOrNull { it.id == id } ?: return false
        if (!player.hasPassengerCargoSpace()) {
            showBanner(Localization.text(language, "لا توجد مقصورة ركاب فارغة! (ركّب مقصورة)", "No free passenger cabin! (install one)"), 2.4f)
            return false
        }
        offer.accepted = true
        player.passengerContracts.add(offer)
        generatedPassengers = generatedPassengers.filter { it.id != id }
        soundEngine?.playClick()
        true
    }

    /** (#434) Fulfil a mid-flight passenger request for satisfaction & bonus pay. */
    fun fulfilPassengerRequest(id: String): Boolean = synchronized(stateLock) {
        val p = player.passengerContracts.firstOrNull { it.id == id && it.accepted && !it.requestFulfilled } ?: return false
        p.requestFulfilled = true
        p.satisfaction = (p.satisfaction + 10).coerceAtMost(130)
        player.credits += 120
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "لبّيت طلب الراكب: +120 CR و +10 رضا!", "Passenger request fulfilled: +120 CR & +10 satisfaction!"), 2.6f)
        true
    }

    /** (#433) Deliver passengers at their destination system. */
    fun deliverPassengers(): Int = synchronized(stateLock) {
        var paid = 0
        val sys = currentSystem()
        val it = player.passengerContracts.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (p.accepted && !p.delivered && p.destSeed == sys.seed) {
                val mult = (p.satisfaction / 100f).coerceIn(0.4f, 1.35f)
                val payout = (p.rewardCredits * mult).toInt()
                player.credits += payout
                paid += payout
                p.delivered = true
                player.contractsCompletedCount += 1
                ledgerIncome(payout, "توصيل راكب ${p.nameAr}", "Passenger delivery ${p.nameEn}")
                gainXp(90)
                it.remove()
            }
        }
        if (paid > 0) {
            soundEngine?.playPickup()
            showBanner(Localization.text(language, "تم توصيل الركاب: +$paid CR!", "Passengers delivered: +$paid CR!"), 3.0f)
        }
        paid
    }

    /** (#413) Generate bulk haul contracts (hundreds of tons over multiple trips). */
    fun generateHaulContracts(): List<HaulContract> = synchronized(stateLock) {
        val sys = currentSystem()
        if (sys.haulOffersSeeded) return sys.haulContracts
        val rng = Random(sys.seed + 4_211L)
        val targets = storySystems.filter { it.seed != sys.seed }
        for (i in 0 until 3) {
            val dest = if (targets.isEmpty()) sys else targets[rng.nextInt(targets.size)]
            val res = ResourceType.entries[rng.nextInt(ResourceType.entries.size)]
            val tons = 240 + rng.nextInt(60) * 10
            sys.haulContracts.add(
                HaulContract(
                    id = "haul_${sys.seed}_$i",
                    resource = res,
                    requiredTons = tons,
                    rewardPerTon = (res.baseValue * (0.55f + rng.nextFloat() * 0.55f)).toInt().coerceAtLeast(18),
                    deadlineHours = 24f + rng.nextFloat() * 30f,
                    originNameAr = sys.nameAr,
                    originNameEn = sys.nameEn,
                    destNameAr = dest.nameAr,
                    destNameEn = dest.nameEn,
                    destSeed = dest.seed
                )
            )
        }
        sys.haulOffersSeeded = true
        sys.haulContracts
    }

    fun acceptHaulContract(id: String): Boolean = synchronized(stateLock) {
        val c = currentSystem().haulContracts.firstOrNull { it.id == id } ?: return false
        if (c.completed || c.accepted) return false
        c.accepted = true
        player.haulContracts.add(c)
        soundEngine?.playClick()
        showBanner(Localization.text(language, "عقد توريد: ${c.requiredTons} طن ${c.resource.nameAr} إلى ${c.destNameAr}", "Haul contract: ${c.requiredTons} t ${c.resource.nameEn} to ${c.destNameEn}"), 3.0f)
        true
    }

    /** (#413) Deliver tonnage into the active haul contract at its destination. */
    fun deliverHaulCargo(id: String): Int = synchronized(stateLock) {
        val c = player.haulContracts.firstOrNull { it.id == id && it.accepted && !it.completed } ?: return 0
        if (c.destSeed != player.currentSystemSeed) {
            showBanner(Localization.text(language, "يجب التسليم في ${c.destNameAr}!", "Delivery must happen at ${c.destNameEn}!"), 2.4f)
            return 0
        }
        val remaining = (c.requiredTons - c.deliveredTons).coerceAtLeast(0)
        val delivered = player.removeCargo(c.resource, remaining)
        if (delivered <= 0) return 0
        c.deliveredTons += delivered
        val payout = delivered * c.rewardPerTon
        player.credits += payout
        player.totalTradedTons += delivered
        ledgerIncome(payout, "توريد ${c.resource.nameAr} x$delivered", "Haul delivery ${c.resource.nameEn} x$delivered")
        if (c.deliveredTons >= c.requiredTons) {
            c.completed = true
            player.contractsCompletedCount += 1
            val bonus = 900
            player.credits += bonus
            gainXp(260)
            adjustFactionRep(currentSystem().controllingFaction, 10, "إتمام عقد توريد ضخم", "Bulk haul contract completed")
            showBanner(Localization.text(language, "اكتمل عقد التوريد! +$payout CR ومكافأة +$bonus CR", "Haul contract complete! +$payout CR & +$bonus CR bonus"), 3.2f)
        }
        soundEngine?.playPickup()
        payout
    }

    /** (#427) Generate data courier missions (no cargo space needed). */
    fun generateCourierContracts(): List<CourierContract> = synchronized(stateLock) {
        val sys = currentSystem()
        if (sys.courierOffersSeeded) return sys.courierContracts
        val rng = Random(sys.seed + 9_133L)
        val targets = storySystems.filter { it.seed != sys.seed }
        for (i in 0 until 3) {
            val dest = if (targets.isEmpty()) sys else targets[rng.nextInt(targets.size)]
            val encrypted = rng.nextBoolean()
            sys.courierContracts.add(
                CourierContract(
                    id = "cour_${sys.seed}_$i",
                    titleAr = if (encrypted) "حزمة بيانات مشفرة #${i + 1}" else "بريد دبلوماسي #${i + 1}",
                    titleEn = if (encrypted) "Encrypted Data Packet #${i + 1}" else "Diplomatic Mail #${i + 1}",
                    rewardCredits = 340 + rng.nextInt(680) + (if (encrypted) 220 else 0),
                    destSeed = dest.seed,
                    destNameAr = dest.nameAr,
                    destNameEn = dest.nameEn,
                    encrypted = encrypted,
                    hoursLeft = 12f + rng.nextFloat() * 24f
                )
            )
        }
        sys.courierOffersSeeded = true
        sys.courierContracts
    }

    fun acceptCourierContract(id: String): Boolean = synchronized(stateLock) {
        val c = currentSystem().courierContracts.firstOrNull { it.id == id } ?: return false
        if (c.delivered || c.accepted) return false
        c.accepted = true
        player.courierContracts.add(c)
        soundEngine?.playClick()
        true
    }

    fun deliverCourierContracts(): Int = synchronized(stateLock) {
        var paid = 0
        val sys = currentSystem()
        val it = player.courierContracts.iterator()
        while (it.hasNext()) {
            val c = it.next()
            if (c.accepted && !c.delivered && c.destSeed == sys.seed) {
                player.credits += c.rewardCredits
                paid += c.rewardCredits
                c.delivered = true
                player.contractsCompletedCount += 1
                ledgerIncome(c.rewardCredits, "توصيل ${c.titleAr}", "Courier delivery ${c.titleEn}")
                gainXp(70)
                it.remove()
            }
        }
        if (paid > 0) {
            soundEngine?.playPickup()
            showBanner(Localization.text(language, "تم توصيل حزم البيانات: +$paid CR!", "Data packets delivered: +$paid CR!"), 2.8f)
        }
        paid
    }

    /** (#410, #411) Buy automated trade fleet ships with hired captains. */
    fun tradeShipPrice(index: Int): Int = 5_200 + index * 4_100

    fun buyTradeFleetShip(): Boolean = synchronized(stateLock) {
        if (player.tradeFleetShips.size >= 3) return false
        val cost = tradeShipPrice(player.tradeFleetShips.size)
        if (player.credits < cost) return false
        player.credits -= cost
        val sys = currentSystem()
        val neighbour = storySystems.filter { it.seed != sys.seed }.minByOrNull { it.galPosLy.distanceTo(sys.galPosLy) }
        val target = neighbour ?: sys
        val res = GalaxyGenerator.producedGoods(sys.stations.firstOrNull()?.specialization ?: StationSpecialization.INDUSTRIAL)
            .firstOrNull() ?: ResourceType.HYDRO_FOOD
        player.tradeFleetShips.add(
            TradeFleetShip(
                id = "fleet_${player.tradeFleetShips.size + 1}_${sys.seed}",
                nameAr = "أسطول الشحن الآلي ${player.tradeFleetShips.size + 1}",
                nameEn = "Automated Trade Ship ${player.tradeFleetShips.size + 1}",
                captainAr = "القبطان الآلي ${player.tradeFleetShips.size + 1}",
                captainEn = "Autonomous Captain ${player.tradeFleetShips.size + 1}",
                cargoTons = 120 + player.tradeFleetShips.size * 60,
                buyPrice = cost,
                routeFromSeed = sys.seed,
                routeToSeed = target.seed,
                resource = res
            )
        )
        ledgerExpense(cost, "شراء سفينة شحن آلي", "Automated trade ship purchase")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم تعيين قبطان آلي! أسطولك يتاجر لحسابك تلقائياً.", "Autonomous captain hired! Your fleet now trades for you."), 3.2f)
        true
    }

    /** (#410) Assign a new route/commodity to a fleet ship. */
    fun setTradeFleetRoute(index: Int, res: ResourceType): Boolean = synchronized(stateLock) {
        val ship = player.tradeFleetShips.getOrNull(index) ?: return false
        ship.resource = res
        val sys = currentSystem()
        ship.routeFromSeed = sys.seed
        val neighbour = storySystems.filter { it.seed != sys.seed }.minByOrNull { it.galPosLy.distanceTo(sys.galPosLy) }
        ship.routeToSeed = neighbour?.seed ?: sys.seed
        soundEngine?.playClick()
        true
    }

    /** (#419) Hire an armed escort for high-risk hauls. */
    fun hireEscort(): Boolean = synchronized(stateLock) {
        if (player.escortContracts.size >= 2) return false
        val cost = 980
        if (player.credits < cost) return false
        player.credits -= cost
        player.escortContracts.add(
            EscortContract(
                id = "escort_${player.escortContracts.size}_${totalTime.toInt()}",
                callsignAr = "الملاك الحارس ${player.escortContracts.size + 1}",
                callsignEn = "Guardian Angel ${player.escortContracts.size + 1}",
                firepower = 55 + player.escortContracts.size * 20,
                dailyCost = 240
            )
        )
        ledgerExpense(cost, "استئجار حراسة مسلحة", "Armed escort hire")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم استئجار مرافقة مسلحة لمدة 3 أيام!", "Armed escort hired for 3 days!"), 2.8f)
        true
    }

    /** (#412) Galactic stock exchange listings for the current system. */
    fun stockListings(): List<StockListing> {
        val sys = currentSystem()
        return StockSector.entries.map { sector ->
            sys.stockMarket.getOrPut(sector) { StockListing(sector) }
        }
    }

    fun buyShares(sector: StockSector, shares: Int): Boolean = synchronized(stateLock) {
        val listing = stockListings().first { it.sector == sector }
        val cost = (listing.price * shares).toInt()
        if (shares <= 0 || player.credits < cost) return false
        player.credits -= cost
        val holding = player.stockHoldings.getOrPut(sector) { StockHolding() }
        val totalShares = holding.shares + shares
        holding.avgPrice = ((holding.avgPrice * holding.shares) + listing.price * shares) / totalShares.coerceAtLeast(1)
        holding.shares = totalShares
        ledgerExpense(cost, "شراء $shares سهم ${sector.nameAr}", "Bought $shares ${sector.nameEn} shares")
        soundEngine?.playClick()
        true
    }

    fun sellShares(sector: StockSector, shares: Int): Int = synchronized(stateLock) {
        val holding = player.stockHoldings[sector] ?: return 0
        if (shares <= 0 || holding.shares < shares) return 0
        val listing = stockListings().first { it.sector == sector }
        val payout = (listing.price * shares).toInt()
        holding.shares -= shares
        player.credits += payout
        player.totalTradeProfit += (payout - (holding.avgPrice * shares).toInt())
        ledgerIncome(payout, "بيع $shares سهم ${sector.nameAr}", "Sold $shares ${sector.nameEn} shares")
        soundEngine?.playPickup()
        payout
    }

    /** (#417) Galactic bank loans with interest schedules. */
    fun loanOffer(): Int = (1_500 + player.level * 900 + (player.loanCreditScore - 600) * 12).coerceIn(1_200, 42_000)

    fun takeBankLoan(amount: Int): Boolean = synchronized(stateLock) {
        if (player.bankLoans.size >= 2) return false
        if (amount > loanOffer() || amount < 500) return false
        val rate = 12f + player.bankLoans.size * 4f - (player.loanCreditScore - 700) / 60f
        player.bankLoans.add(
            BankLoan(
                id = "loan_${player.bankLoans.size}_${totalTime.toInt()}",
                principal = amount,
                remaining = (amount * (1f + rate / 100f)).toInt(),
                interestRatePct = rate.coerceAtLeast(5f),
                daysLeft = 12
            )
        )
        player.credits += amount
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "تم صرف قرض $amount CR — سدّده خلال 12 يوماً!", "Loan of $amount CR issued — repay within 12 days!"), 3.0f)
        true
    }

    fun repayLoan(amount: Int): Boolean = synchronized(stateLock) {
        val loan = player.bankLoans.firstOrNull { it.remaining > 0 } ?: return false
        val pay = amount.coerceAtMost(loan.remaining)
        if (player.credits < pay || pay <= 0) return false
        player.credits -= pay
        loan.remaining -= pay
        player.loanCreditScore = (player.loanCreditScore + 6).coerceAtMost(850)
        ledgerExpense(pay, "سداد قرض بنكي", "Bank loan repayment")
        soundEngine?.playClick()
        if (loan.remaining <= 0) {
            player.bankLoans.remove(loan)
            showBanner(Localization.text(language, "تم سداد القرض بالكامل! رفع تقييمك الائتماني.", "Loan fully repaid! Credit score improved."), 2.8f)
        }
        true
    }

    /** (#418) Buy commercial trade license — tax & docking discounts. */
    fun buyTradeLicense(): Boolean = synchronized(stateLock) {
        if (player.tradeLicense) return false
        val cost = 3_200
        if (player.credits < cost) return false
        player.credits -= cost
        player.tradeLicense = true
        ledgerExpense(cost, "شراء ترخيص تجاري", "Commercial trade license")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "ترخيص تجاري مُفعّل: -45% رسوم رسو وتخفيض ضرائب!", "Trade license active: -45% docking fees & tax breaks!"), 3.0f)
        true
    }

    /** (#438) Charity donations raise faction standing fast. */
    fun donateToCharity(amount: Int): Boolean = synchronized(stateLock) {
        if (amount <= 0 || player.credits < amount) return false
        val sys = currentSystem()
        player.credits -= amount
        player.charityDonated += amount
        ledgerExpense(amount, "تبرع خيري وإغاثي", "Charitable relief donation")
        val rep = (amount / 60).coerceIn(1, 20)
        adjustFactionRep(sys.controllingFaction, rep, "تبرع خيري بسخاء", "Generous charitable donation")
        gainXp(40)
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "تبرعك رفع سمعتك +${rep}!", "Charitable donation raised standing +${rep}!"), 2.6f)
        true
    }

    /** (#439) Gate tolls paid at privately owned jump gates. */
    fun gateTollFor(index: Int): Int {
        val sys = storySystems.getOrNull(index) ?: return 0
        val privateGate = sys.controllingFaction == MajorFaction.INDEPENDENT_TRADERS || sys.government == GovernmentType.CORPORATE
        val disc = if (player.tradeLicense) 0.5f else 1f
        return if (privateGate) ((120 + sys.dangerLevel * 45) * disc).toInt() else 0
    }

    fun payGateToll(index: Int): Boolean = synchronized(stateLock) {
        val toll = gateTollFor(index)
        if (toll <= 0) return true
        if (player.credits < toll) {
            showBanner(Localization.text(language, "عبور البوابة يتطلب $toll CR رسوم!", "Gate transit requires a $toll CR toll!"), 2.4f)
            return false
        }
        player.credits -= toll
        player.gateTollsPaid += toll
        ledgerExpense(toll, "ضرائب عبور بوابة خاصة", "Private gate toll")
        showBanner(Localization.text(language, "دُفعت رسوم عبور $toll CR", "Gate toll of $toll CR paid"), 2.0f)
        true
    }

    /** (#448) Pirate sabotage missions against rival trade convoys. */
    fun sabotageRivalConvoy(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val hauler = sys.giantHaulers.firstOrNull { it.alive && !it.sabotaged } ?: return false
        hauler.sabotaged = true
        hauler.alive = false
        player.pirateSabotageMissionsDone += 1
        val payout = 1_400
        player.credits += payout
        player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
        val rival = sys.controllingFaction
        adjustFactionRep(rival, -14, "تخريب قافلة تجارية", "Trade convoy sabotage")
        val enemyFaction = MajorFaction.entries.firstOrNull { it.isOutlaw && it != rival } ?: MajorFaction.CORSAIR_CLANS
        adjustFactionRep(enemyFaction, 16, "تخريب قافلة العدو", "Sabotaged enemy convoy")
        // (#424) Destroyed convoys tighten supply and spike prices.
        for (station in sys.stations) station.stock[hauler.cargoResource] = ((station.stock[hauler.cargoResource] ?: 0) * 0.5f).toInt()
        val siegeStation = sys.stations.firstOrNull()
        if (siegeStation != null) {
            sys.marketSieges.add(MarketSiege(siegeStation.id, hauler.cargoResource, 6f, 2.4f))
        }
        ledgerIncome(payout, "مكافأة تخريب قافلة", "Convoy sabotage bounty")
        soundEngine?.playExplosion()
        showBanner(Localization.text(language, "دُمّرت قافلة ${hauler.nameAr}! +$payout CR (زيادة شهرة سيئة)", "Rival convoy ${hauler.nameEn} destroyed! +$payout CR (notoriety up)"), 3.2f)
        true
    }

    /** (#435) Buy exclusive mining rights in a local asteroid field. */
    fun buyMiningRights(): Boolean = synchronized(stateLock) {
        if (player.miningRightsClaims.size >= 2) return false
        val sys = currentSystem()
        val field = sys.asteroids.firstOrNull() ?: return false
        if (player.miningRightsClaims.any { it.fieldId == field.id }) return false
        val cost = 2_100
        if (player.credits < cost) return false
        player.credits -= cost
        player.miningRightsClaims.add(
            MiningRightsClaim(
                fieldId = field.id,
                systemSeed = sys.seed,
                nameAr = "حقوق تنقيب ${sys.nameAr}",
                nameEn = "${sys.nameEn} Mining Rights",
                resource = field.oreType,
                dailyYield = 3 + Random.nextInt(4),
                daysLeft = 7
            )
        )
        ledgerExpense(cost, "شراء حقوق تنقيب حصرية", "Exclusive mining rights")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "حقوق تنقيب حصرية لـ 7 أيام بعائد مستمر!", "Exclusive mining rights for 7 days with recurring yield!"), 3.0f)
        true
    }

    /** (#441) Designate the current station as your home station. */
    fun setHomeStation(): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return false
        if (st.id == player.homeStationId) return false
        player.homeStationId = st.id
        player.homeStationLoyaltyPts = 0
        player.loyaltyFreeTickets = (player.loyaltyFreeTickets + 1).coerceAtMost(5)
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "أصبحت ${st.nameAr} محطتك الأم! مكافآت ولاء قادمة.", "${st.nameEn} is now your home station! Loyalty rewards incoming."), 3.0f)
        true
    }

    /** (#440) Scrap unused modules into rare metals & components. */
    fun recycleModules(kind: String): Int = synchronized(stateLock) {
        val payoutRes: ResourceType
        val amount: Int
        when (kind) {
            "weapon" -> {
                val spare = (player.unlockedWeapons.size - 1).coerceAtLeast(0)
                if (spare <= 0) return 0
                payoutRes = ResourceType.RARE_METALS
                amount = spare * 2
            }
            "engine" -> {
                if (player.fsdEngLevel <= 0 && player.engineerOverdriveCount <= 0) return 0
                payoutRes = ResourceType.TITANIUM
                amount = 3
            }
            else -> {
                if (player.secondaryCurrency < 2) return 0
                payoutRes = ResourceType.POLYMERS
                amount = 4
            }
        }
        val added = player.addCargo(payoutRes, amount)
        player.moduleScrap[payoutRes] = (player.moduleScrap[payoutRes] ?: 0) + added
        player.salvagedModuleCount += 1
        player.secondaryCurrency += 1
        ledgerIncome(added * 25, "تدوير وحدات قديمة", "Recycled old modules")
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "تدوير: +$added ${payoutRes.nameAr} و +1 عملة نخبة", "Recycled: +$added ${payoutRes.nameEn} & +1 elite credit"), 2.6f)
        amount
    }

    /** (#449) Save a quick re-arm preset for one-tap resupply. */
    fun saveRearmPreset(): Boolean = synchronized(stateLock) {
        val preset = "MISSILES:${player.maxMissiles()}|CHAFF:6|FLARE:6|SCB:3|AFMU:4|HS:3"
        player.repoPresets.add(preset)
        while (player.repoPresets.size > 4) player.repoPresets.removeAt(0)
        soundEngine?.playClick()
        true
    }

    /** (#449) One-tap quick re-arm & supply preset. */
    fun quickRearm(): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return false
        if (st.pos.distanceTo(player.pos) > st.dockRangeMeters) {
            showBanner(Localization.text(language, "اقترب من المحطة لإعادة التسليح السريع", "Approach the station for quick re-arm"), 2.4f)
            return false
        }
        val cost = 420
        if (player.credits < cost) return false
        player.credits -= cost
        player.missiles = player.maxMissiles()
        player.specialOrdnanceAmmo = 6
        player.chaffCharges = 6
        player.flareCharges = 6
        player.scbCharges = 3
        player.afmuCharges = 4
        player.limpetCharges = 4
        player.heatSinkCharges = 3
        player.multiCannonAmmo = player.maxMultiCannonAmmo
        player.quickRearmCount += 1
        ledgerExpense(cost, "إعادة تسليح سريع", "Quick re-arm")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "إعادة تسليح سريعة مكتملة بضغطة واحدة!", "Quick re-arm complete in a single tap!"), 2.6f)
        true
    }

    /** (#428, #446) Consumable supply shop purchase. */
    fun buyConsumable(type: ConsumableType): Boolean = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull() ?: return false
        if (st.techTier < type.minTechTier) return false
        if (type.engineerPrice > 0) {
            if (player.secondaryCurrency < type.engineerPrice) return false
            player.secondaryCurrency -= type.engineerPrice
            player.shieldBoostersCount = (player.shieldBoostersCount + 1).coerceAtMost(4)
            soundEngine?.playScanComplete()
            showBanner(Localization.text(language, "نواة نخبوية مركّبة! (رصيد المهندسين)", "Elite core module installed! (engineer credits)"), 2.6f)
            return true
        }
        if (player.credits < type.price) return false
        player.credits -= type.price
        ledgerExpense(type.price, "شراء ${type.nameAr}", "Bought ${type.nameEn}")
        when (type) {
            ConsumableType.MISSILE_PACK -> player.missiles = (player.missiles + 4).coerceAtMost(player.maxMissiles())
            ConsumableType.CHAFF_PACK -> player.chaffCharges = (player.chaffCharges + 2).coerceAtMost(8)
            ConsumableType.FLARE_PACK -> player.flareCharges = (player.flareCharges + 2).coerceAtMost(8)
            ConsumableType.BATTERY_CELL -> player.emergencyBatteryActive = true
            ConsumableType.MEAL_PACK -> player.oxygen = player.maxOxygen
            ConsumableType.SCANNER_KIT -> player.thermalScannerActive = true
            ConsumableType.HEAT_SINK_PACK -> player.heatSinkCharges = (player.heatSinkCharges + 1).coerceAtMost(6)
            ConsumableType.AFMU_PACK -> player.afmuCharges = (player.afmuCharges + 1).coerceAtMost(8)
            ConsumableType.LIMPET_PACK -> player.limpetCharges = (player.limpetCharges + 2).coerceAtMost(8)
            ConsumableType.ELITE_MODULE -> Unit
        }
        soundEngine?.playPickup()
        true
    }

    /** (#420) Bid on a station auction lot (used ships & military blueprints). */
    fun placeAuctionBid(lotId: String, bid: Int): Boolean = synchronized(stateLock) {
        val lot = currentSystem().auctions.firstOrNull { it.id == lotId && !it.sold } ?: return false
        val minBid = lot.currentBid + 60
        if (bid < minBid || player.credits < bid) return false
        player.credits -= bid
        ledgerExpense(bid, "مزاد محطة: ${lot.titleAr}", "Station auction bid")
        lot.currentBid = bid
        lot.sold = true
        if (lot.isBlueprint) {
            lot.blueprintId?.let { player.unlockedBlueprints.add(it) }
        } else {
            lot.ship?.let { player.unlockedShips.add(it) }
        }
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "فزت بالمزاد: ${lot.titleAr}!", "Auction won: ${lot.titleEn}!"), 3.0f)
        true
    }

    /** (#421) Replace a worn component instead of only repairing the hull. */
    fun replaceWornComponent(componentId: String): Boolean = synchronized(stateLock) {
        val comp = player.wearComponents.firstOrNull { it.id == componentId } ?: return false
        if (player.credits < comp.replacementCost) return false
        player.credits -= comp.replacementCost
        comp.wearPct = 0f
        ledgerExpense(comp.replacementCost, "تبديل ${comp.nameAr}", "Replaced ${comp.nameEn}")
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم تبديل ${comp.nameAr} — كفاءة 100%", "${comp.nameEn} replaced — 100% efficiency"), 2.6f)
        true
    }

    /** (#423) Sell collected alien artifacts to collectors & universities. */
    fun sellArtifactsToCollectors(): Int = synchronized(stateLock) {
        val held = (player.cargo[ResourceType.ALIEN_RELICS] ?: 0) + player.guardianArtifactsCollected
        if (held <= 0) return 0
        val removed = player.removeCargo(ResourceType.ALIEN_RELICS, held)
        if (removed <= 0) return 0
        val payout = removed * 1_150
        player.credits += payout
        player.totalTradeProfit += payout
        ledgerIncome(payout, "بيع آثار فضائية لهواة الجمع", "Alien artifacts sold to collectors")
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "هواة الجمع دفعوا $payout CR مقابل الآثار!", "Collectors paid $payout CR for the artifacts!"), 2.8f)
        payout
    }

    /** (#443) Scan & list unregistered planets on the free geographic data market. */
    fun listGeographicData(): Int = synchronized(stateLock) {
        val sys = currentSystem()
        val unscanned = sys.planets.firstOrNull { !it.scanned } ?: return 0
        val value = 260 + (unscanned.radiusMeters / 100_000.0).toInt().coerceIn(0, 900)
        player.geoDataListings.add(
            GeoDataListing(
                id = "geo_${unscanned.id}",
                planetNameAr = unscanned.nameAr,
                planetNameEn = unscanned.nameEn,
                systemNameAr = sys.nameAr,
                systemNameEn = sys.nameEn,
                valueCredits = value,
                rare = unscanned.specialClass != PlanetSpecialClass.STANDARD
            )
        )
        unscanned.scanned = true
        soundEngine?.playScanComplete()
        showBanner(Localization.text(language, "تم إدراج بيانات ${unscanned.nameAr} في سوق البيانات ($value CR)", "Listed ${unscanned.nameEn} data on the market ($value CR)"), 2.6f)
        value
    }

    fun sellGeoData(listingId: String): Int = synchronized(stateLock) {
        val listing = player.geoDataListings.firstOrNull { it.id == listingId && !it.sold } ?: return 0
        listing.sold = true
        val payout = listing.valueCredits * (if (listing.rare) 2 else 1)
        player.credits += payout
        player.geoDataCredits += payout
        ledgerIncome(payout, "بيع بيانات جغرافية", "Geographic data sold")
        player.geoDataListings.remove(listing)
        soundEngine?.playPickup()
        payout
    }

    /** (#445) Export planetary rare goods for premium prices. */
    fun sellRareGoods(goodId: String, amount: Int = 1): Int = synchronized(stateLock) {
        val held = player.rareGoodsHeld[goodId] ?: 0
        if (held < amount) return 0
        val good = currentSystem().rareGoodsMarket.firstOrNull { it.id == goodId }
        val bonus = good?.exportBonus ?: 420
        val payout = bonus * amount
        player.rareGoodsHeld[goodId] = held - amount
        if ((player.rareGoodsHeld[goodId] ?: 0) <= 0) player.rareGoodsHeld.remove(goodId)
        player.credits += payout
        player.rareGoodsSoldCredit += payout
        ledgerIncome(payout, "تصدير سلعة نادرة", "Rare good export")
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "تصدير نادر: +$payout CR!", "Rare export: +$payout CR!"), 2.6f)
        payout
    }

    fun buyRareGood(goodId: String): Boolean = synchronized(stateLock) {
        val good = currentSystem().rareGoodsMarket.firstOrNull { it.id == goodId } ?: return false
        val cost = 220
        if (player.credits < cost || player.freeCargo() < 1) return false
        player.credits -= cost
        player.rareGoodsHeld[goodId] = (player.rareGoodsHeld[goodId] ?: 0) + 1
        player.addCargo(good.resource, 1)
        soundEngine?.playClick()
        true
    }

    /** (#444) Stranded ship currently within tractor/contact range. */
    fun strandedShipInRange(): RefuelJob? = currentSystem().refuelJobs
        .filter { !it.rescued }
        .minByOrNull { it.pos.distanceSqTo(player.pos) }
        ?.takeIf { it.pos.distanceTo(player.pos) <= 18_000.0 }

    /** (#444) Rescue a stranded ship by transferring fuel for a reward. */
    fun rescueStrandedShip(): Int = synchronized(stateLock) {
        val sys = currentSystem()
        val job = strandedShipInRange() ?: sys.refuelJobs.firstOrNull { !it.rescued } ?: return 0
        if (player.fuel < job.fuelNeeded) {
            showBanner(Localization.text(language, "وقودك غير كافٍ لتزويد السفينة المنقطعة!", "Not enough fuel to refuel the stranded ship!"), 2.4f)
            return 0
        }
        player.fuel -= job.fuelNeeded
        job.rescued = true
        player.credits += job.rewardCredits
        player.contractsCompletedCount += 1
        ledgerIncome(job.rewardCredits, "تزويد سفينة منقطعة بالوقود", "Stranded ship refuelled")
        adjustFactionRep(sys.controllingFaction, 8, "إنقاذ سفينة منقطعة", "Stranded ship rescue")
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "أنقذت ${job.shipNameAr}: +${job.rewardCredits} CR!", "Rescued ${job.shipNameEn}: +${job.rewardCredits} CR!"), 3.0f)
        job.rewardCredits
    }

    /** (#415) Jettison cargo to shed mass or appease pirates. */
    fun jettisonCargo(res: ResourceType, amount: Int): Int = synchronized(stateLock) {
        val qty = player.removeCargo(res, amount)
        if (qty <= 0) return 0
        player.cargoJettisonCount += qty
        // Jettisoned pods drift into space and can be scooped back up.
        val right = player.orientation.rightDouble()
        val fwd = player.orientation.forwardDouble()
        repeat(qty.coerceAtMost(4)) { i ->
            val offset = right * (60.0 * (i + 1)) - fwd * (40.0 * (i + 1)) + Vec3d(0.0, -30.0, 0.0)
            lootPods.add(
                LootPod(
                    id = "jettison_${totalTime.toInt()}_$i",
                    pos = player.pos + offset,
                    vel = offset * 0.4,
                    resourceType = res,
                    resourceAmount = 1,
                    credits = 0
                )
            )
        }
        soundEngine?.playClick()
        showBanner(Localization.text(language, "تم إسقاط $qty ${res.nameAr} في الفضاء!", "Jettisoned $qty ${res.nameEn} into space!"), 2.4f)
        qty
    }

    /** (#414) Arm a stealth smuggling approach into the station. */
    fun armStealthSmuggling(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val contrabandHeld = sys.forbiddenResources.any { (player.cargo[it] ?: 0) > 0 } || player.stolenCargoLots.isNotEmpty()
        if (!contrabandHeld) {
            showBanner(Localization.text(language, "لا تحمل أي بضائع ممنوعة للتهريب!", "You carry no contraband to smuggle!"), 2.4f)
            return false
        }
        if (player.silentRunning) {
            player.stealthSmuggleArmed = true
            showBanner(Localization.text(language, "وضع التخفي مُسلّح — الرسو بدون مسح شرطة!", "Stealth approach armed — docking without a police scan!"), 2.8f)
            true
        } else {
            showBanner(Localization.text(language, "شغّل الوضع الصامت (Silent Running) أولاً ثم اقترب!", "Engage Silent Running first, then approach!"), 2.8f)
            false
        }
    }

    /** (#414, #416) Run the police cargo scan on docking approach. */
    fun policeCargoScan(): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val st = sys.stations.firstOrNull() ?: return true
        if (sys.lawLevel == SystemLawLevel.ANARCHY) return true
        if (st.pos.distanceTo(player.pos) > st.dockRangeMeters) return true
        val contraband = (sys.forbiddenResources.filter { (player.cargo[it] ?: 0) > 0 } + player.stolenCargoLots.keys).distinct()
        if (contraband.isEmpty()) return true
        if (player.stealthSmuggleArmed || (player.silentRunning && Random.nextFloat() < 0.72f)) {
            player.stealthSmuggleArmed = false
            player.silentRunning = false
            adjustFactionRep(sys.controllingFaction, 6, "تهريب ناجح عبر التخفي", "Successful stealth smuggling")
            player.credits += 180
            showBanner(Localization.text(language, "تهريب ناجح! تجاوزت مسح الشرطة (+180 CR)", "Smuggling success! Evaded the police scan (+180 CR)"), 3.0f)
            return true
        }
        player.stealthSmuggleArmed = false
        val fine = (contraband.sumOf { player.cargo[it] ?: 0 } * 140 + 260)
        player.credits = (player.credits - fine).coerceAtLeast(0)
        player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
        adjustFactionRep(sys.controllingFaction, -12, "ضبط بضائع ممنوعة", "Contraband confiscated")
        for (res in contraband) {
            player.removeCargo(res, player.cargo[res] ?: 0)
            player.stolenCargoLots.remove(res)
        }
        ledgerExpense(fine, "غرامة تهريب", "Smuggling fine")
        soundEngine?.playAlert()
        showBanner(Localization.text(language, "مسح الشرطة: غرامة $fine CR ومصادرة البضائع!", "Police scan: $fine CR fine & cargo confiscated!"), 3.4f)
        false
    }

    /** (#416) Fair black-market pricing for stolen / contaminated metals. */
    fun blackMarketPrice(res: ResourceType, condition: CargoCondition): Int {
        val base = priceAtCurrentStation(res)
        return (base * 1.45f * condition.priceMult).toInt().coerceAtLeast(6)
    }

    fun sellToBlackMarket(res: ResourceType, amount: Int): Int = synchronized(stateLock) {
        val st = currentSystem().stations.firstOrNull()
        val hasBm = st?.hasBlackMarket == true || nearestAsteroidBaseInRange() != null
        if (!hasBm) return 0
        var budget = amount
        val stolen = (player.stolenCargoLots[res] ?: 0).coerceAtMost(budget)
        budget -= stolen
        val contaminated = (player.contaminatedLots[res] ?: 0).coerceAtMost(budget)
        budget -= contaminated
        val clean = budget.coerceAtLeast(0)
        var payout = 0
        if (stolen > 0) {
            player.removeCargo(res, stolen)
            player.stolenCargoLots[res] = (player.stolenCargoLots[res] ?: 0) - stolen
            if ((player.stolenCargoLots[res] ?: 0) <= 0) player.stolenCargoLots.remove(res)
            payout += blackMarketPrice(res, CargoCondition.STOLEN) * stolen
            player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
        }
        if (contaminated > 0) {
            player.removeCargo(res, contaminated)
            player.contaminatedLots[res] = (player.contaminatedLots[res] ?: 0) - contaminated
            if ((player.contaminatedLots[res] ?: 0) <= 0) player.contaminatedLots.remove(res)
            payout += blackMarketPrice(res, CargoCondition.CONTAMINATED) * contaminated
        }
        if (clean > 0) {
            val sold = player.removeCargo(res, clean)
            payout += blackMarketPrice(res, CargoCondition.CLEAN) * sold
        }
        if (payout <= 0) return 0
        player.credits += payout
        player.totalTradeProfit += payout
        ledgerIncome(payout, "بيع في السوق السوداء", "Black market sale")
        soundEngine?.playPickup()
        showBanner(Localization.text(language, "السوق السوداء: +$payout CR", "Black market: +$payout CR"), 2.4f)
        payout
    }

    /** (#414) True when illegal goods are aboard and a police scan would be a problem. */
    fun contrabandAboardCheck(): Boolean {
        val sys = currentSystem()
        return sys.forbiddenResources.any { (player.cargo[it] ?: 0) > 0 } || player.stolenCargoLots.isNotEmpty()
    }

    /** (#414, #416) Mark freshly pirated cargo as stolen — black market only. */
    fun registerStolenCargo(res: ResourceType, amount: Int) {
        player.stolenCargoLots[res] = (player.stolenCargoLots[res] ?: 0) + amount
    }

    /** (#424) Trigger a pirate blockade that squeezes prices on a commodity. */
    fun launchMarketSiege(res: ResourceType): Boolean = synchronized(stateLock) {
        val sys = currentSystem()
        val st = sys.stations.firstOrNull() ?: return false
        if (sys.marketSieges.any { it.stationId == st.id && it.resource == res }) return false
        sys.marketSieges.add(MarketSiege(st.id, res, 8f, 2.3f))
        st.stock[res] = ((st.stock[res] ?: 0) * 0.35f).toInt()
        showBanner(Localization.text(language, "حصار على ${res.nameAr}: الأسعار +130%!", "Blockade on ${res.nameEn}: prices +130%!"), 3.0f)
        true
    }

    /** (#450) Ship availability report for the current station tier/specialization. */
    fun stationShipCatalog(): List<Pair<ShipHullType, Boolean>> {
        val st = currentSystem().stations.firstOrNull() ?: return emptyList()
        return ShipHullType.entries.map { it to st.shipAvailability(it) }
    }

    /** (#436) Interconnected economy simulation tick: fuel, supply, convoys, banks, wear. */
    private fun updateSection9Economy(dt: Float, sys: StarSystem) {
        marketTickTimer -= dt
        val st = sys.stations.firstOrNull()

        // (#437) Giant trade haulers physically cruise between ports.
        for (h in sys.giantHaulers) {
            if (!h.alive) continue
            h.phase += dt * 0.18f
            val anchor = st?.pos ?: Vec3d.ZERO
            h.pos = anchor + Vec3d(cos(h.phase.toDouble()) * 26_000.0, 1_800.0 + sin(h.phase * 2f) * 900.0, sin(h.phase.toDouble()) * 22_000.0)
        }

        if (marketTickTimer > 0f) return
        marketTickTimer = 6f

        // (#401) Live market regeneration: stations restock & consume over time.
        if (st != null) {
            val produced = GalaxyGenerator.producedGoods(st.specialization)
            for (res in ResourceType.entries) {
                val restock = if (produced.contains(res)) 40 + Random.nextInt(45) else 8 + Random.nextInt(18)
                st.stock[res] = ((st.stock[res] ?: 0) + restock).coerceAtMost(4_500)
                val consumption = 12 + Random.nextInt(38)
                st.demand[res] = ((st.demand[res] ?: 0) + consumption).coerceAtMost(3_000)
                // (#436) Docked ships drain the station's fuel reserves.
                st.fuelReservesPct = (st.fuelReservesPct - st.dockedShipsHere * 0.05f).coerceAtLeast(0f)
            }
            if (st.fuelReservesPct < 30f && !sys.stationFuelShortage) {
                sys.stationFuelShortage = true
                st.marketMultipliers[ResourceType.HYDROGEN_FUEL] =
                    ((st.marketMultipliers[ResourceType.HYDROGEN_FUEL] ?: 1f) * 1.35f).coerceAtMost(2.4f)
                addGalNetNews(
                    "نقص وقود في ${sys.nameAr}",
                    "Fuel Shortage in ${sys.nameEn}",
                    "استنزاف احتياطي الهيدروجين رفع أسعار الوقود في المحطة.",
                    "Hydrogen reserves drained — fuel prices are surging."
                )
            }
            if (st.fuelReservesPct > 70f) sys.stationFuelShortage = false
            st.dockedShipsHere = (st.dockedShipsHere + if (Random.nextFloat() < 0.6f) 1 else -1).coerceIn(1, 18)
            // (#437) Giant haulers unload cargo here, shifting supply like the player does.
            for (h in sys.giantHaulers) {
                if (!h.alive || h.pos.distanceTo(st.pos) > 60_000.0) continue
                val dump = (h.cargoTons * 0.02f).toInt().coerceAtLeast(1)
                st.stock[h.cargoResource] = ((st.stock[h.cargoResource] ?: 0) + dump).coerceAtMost(4_500)
                st.demand[h.cargoResource] = ((st.demand[h.cargoResource] ?: 0) - dump / 2).coerceAtLeast(20)
            }
            // (#436) Stations periodically refuel from their supply chains.
            st.fuelReservesPct = (st.fuelReservesPct + 12f).coerceAtMost(100f)
        }

        // (#410, #411) Automated fleet trade runs & pirate attack reports.
        for (ship in player.tradeFleetShips) {
            ship.legProgress += 0.18f
            if (ship.legProgress < 1f) continue
            val from = storySystems.firstOrNull { it.seed == ship.routeFromSeed }
            val to = storySystems.firstOrNull { it.seed == ship.routeToSeed }
            val buy = from?.stations?.firstOrNull()?.let { marketPrice(it, ship.resource, from.econState, from.starKind) } ?: ship.resource.baseValue
            val sell = to?.stations?.firstOrNull()?.let { marketPrice(it, ship.resource, to.econState, to.starKind) } ?: (ship.resource.baseValue * 1.2f).toInt()
            var profit = ((sell - buy) * ship.cargoTons).coerceAtLeast(90)
            if (Random.nextFloat() < 0.22f) {
                // (#411) Pirate attack report on your convoy.
                val loss = (profit * (0.35f + Random.nextFloat() * 0.45f)).toInt()
                profit -= loss
                ship.attackedRuns += 1
                ship.damagedPct = (ship.damagedPct + 12f).coerceAtMost(100f)
                addGalNetNews(
                    "هجوم قراصنة على قافلة ${ship.nameAr}",
                    "Pirates Attacked Convoy ${ship.nameEn}",
                    "تعرضت سفينة الشحن الآلي لهجوم وخسرت $loss CR من الأرباح.",
                    "Your automated freighter was raided and lost $loss CR of profit."
                )
            }
            ship.lastRunProfit = profit
            ship.earnedTotal += profit
            player.credits += profit
            player.totalTradeProfit += profit
            ledgerIncome(profit, "أرباح أسطول الشحن الآلي", "Automated fleet profit")
            ship.legProgress = 0f
        }

        // (#413) Haul contract deadlines
        val haulIt = player.haulContracts.iterator()
        while (haulIt.hasNext()) {
            val c = haulIt.next()
            if (c.completed) { haulIt.remove(); continue }
            c.hoursLeft -= 0.16f
            if (c.hoursLeft <= 0f) {
                haulIt.remove()
                adjustFactionRep(sys.controllingFaction, -10, "فشل عقد توريد", "Failed haul contract")
                showBanner(Localization.text(language, "فشل عقد التوريد ${c.resource.nameAr}! عقوبة سمعة.", "Haul contract for ${c.resource.nameEn} failed! Rep penalty."), 2.8f)
            }
        }
        // (#427) Courier deadlines
        val courIt = player.courierContracts.iterator()
        while (courIt.hasNext()) {
            val c = courIt.next()
            c.hoursLeft -= 0.16f
            if (c.hoursLeft <= 0f) courIt.remove()
        }
        // (#433) Passenger satisfaction decay
        for (p in player.passengerContracts) {
            if (p.accepted && !p.delivered) p.satisfaction = (p.satisfaction - 1).coerceAtLeast(0)
        }

        // (#431) Volatile cargo integrity — heat & shock damage degrade the lot.
        val volIt = player.volatileRuns.iterator()
        while (volIt.hasNext()) {
            val run = volIt.next()
            if (run.heatSensitive && player.heat > 70f) run.integrityPct -= (player.heat - 70f) * 0.35f
            if (run.explosive && run.integrityPct < 40f && Random.nextFloat() < 0.06f) {
                damagePlayer(28f, sys)
                val lost = player.removeCargo(run.resource, run.amount)
                run.amount -= lost
                showBanner(Localization.text(language, "انفجار حمولة متطايرة! خسرت $lost", "Volatile cargo detonated! Lost $lost"), 2.8f)
            }
            if (run.integrityPct <= 0f || run.amount <= 0) volIt.remove()
        }
        player.cargoScanCooldown = (player.cargoScanCooldown - 1f).coerceAtLeast(0f)

        // (#421) Component wear grows with accumulated flight time.
        if (player.flightDomain == FlightDomain.SPACE) {
            for (comp in player.wearComponents) comp.wearPct = (comp.wearPct + Random.nextFloat() * 0.35f).coerceAtMost(100f)
        }

        // (#412) Stock exchange price walk with sector volatility.
        for (listing in stockListings()) {
            listing.previousClose = listing.price
            val drift = (Random.nextFloat() - 0.48f) * 2f * listing.sector.volatility * listing.price
            listing.price = (listing.price + drift + listing.sector.initialPrice * 0.006f)
                .coerceIn(listing.sector.initialPrice * 0.35f, listing.sector.initialPrice * 4.5f)
        }

        // (#417) Loan schedule & legal default consequences.
        val loanIt = player.bankLoans.iterator()
        while (loanIt.hasNext()) {
            val loan = loanIt.next()
            loan.daysLeft -= 1
            if (loan.daysLeft < 0) {
                loan.daysOverdue += 1
                loan.remaining = (loan.remaining * 1.08f).toInt()
                if (loan.daysOverdue >= 3 && !loan.defaulted) {
                    loan.defaulted = true
                    player.loanCreditScore = (player.loanCreditScore - 80).coerceAtLeast(300)
                    player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
                    addGalNetNews(
                        "تخلف عن سداد قرض بنكي",
                        "Galactic Bank Loan Default",
                        "تجاوزت مهلة السداد — فوائد متصاعدة وتقييم ائتماني منخفض.",
                        "Repayment overdue — compounding interest & a damaged credit score."
                    )
                }
            }
            if (loan.remaining <= 0) loanIt.remove()
        }

        // (#435) Mining rights recurring yields.
        val claimIt = player.miningRightsClaims.iterator()
        while (claimIt.hasNext()) {
            val claim = claimIt.next()
            claim.daysLeft -= 1
            val added = player.addCargo(claim.resource, claim.dailyYield)
            if (added > 0) player.credits += added * 12
            if (claim.daysLeft <= 0) claimIt.remove()
        }

        // (#419) Escort contracts expire & charge their retainer.
        val escIt = player.escortContracts.iterator()
        while (escIt.hasNext()) {
            val e = escIt.next()
            e.daysLeft -= 1
            if (e.daysLeft <= 0) escIt.remove()
            else if (player.credits >= e.dailyCost) {
                player.credits -= e.dailyCost
                ledgerExpense(e.dailyCost, "أجر مرافقة مسلحة", "Escort retainer")
            }
        }

        // (#420) Auction expiry
        for (lot in sys.auctions) lot.hoursLeft -= 0.16f
        sys.auctions.removeAll { it.hoursLeft <= 0f && !it.sold }

        // (#424) Siege expiry
        for (siege in sys.marketSieges) siege.hoursLeft -= 0.16f
        sys.marketSieges.removeAll { it.hoursLeft <= 0f }

        // (#404) Advance the market day & roll the 7-day price history.
        sys.marketDay += 1
        if (st != null) {
            for (res in ResourceType.entries) {
                st.recordPrice(res, sys.marketDay, marketPrice(st, res, sys.econState, sys.starKind))
            }
        }

        // (#441) Home-station loyalty accrual & free maintenance tickets.
        if (st != null && st.id == player.homeStationId) {
            player.homeStationLoyaltyPts += 4
            if (player.homeStationLoyaltyPts >= 40) {
                player.homeStationLoyaltyPts = 0
                player.loyaltyFreeTickets = (player.loyaltyFreeTickets + 1).coerceAtMost(5)
                showBanner(Localization.text(language, "مكافأة ولاء: تذكرة صيانة مجانية!", "Loyalty reward: free maintenance ticket!"), 2.6f)
            }
        }

        // (#446) Secondary currency trickles in from active trade.
        if (player.totalTradeProfit > 0 && Random.nextFloat() < 0.20f) player.secondaryCurrency += 1

        // (#411) Daily P&L summary banner.
        payrollTimer += 6f
        if (payrollTimer >= 60f) {
            payrollTimer = 0f
            payrollDay += 1
            val lastDay = player.pnlLedger.lastOrNull()
            if (lastDay != null && lastDay.day < payrollDay) {
                val sign = if (lastDay.net >= 0) "+" else ""
                showBanner(
                    Localization.text(
                        language,
                        "تقرير الأرباح اليومي: $sign${lastDay.net} CR",
                        "Daily P&L report: $sign${lastDay.net} CR"
                    ), 2.8f
                )
            }
        }
    }


    // =========================================================================
    // Section 10: Advanced Mining & Resource Extraction (451-500)
    // =========================================================================

    /** Market price helper shared by refinery & mining economy. */
    private fun miningUnitPrice(res: ResourceType): Int =
        (res.baseValue * 1.05f).toInt().coerceAtLeast(10)

    fun asteroidClassOf(ast: Asteroid): AsteroidClass =
        currentSystem().extractionClassByAsteroid[ast.id] ?: AsteroidClass.ROCKY

    fun interiorFor(ast: Asteroid): AsteroidInterior {
        val sys = currentSystem()
        return sys.asteroidInteriors.getOrPut(ast.id) {
            AsteroidInterior(
                asteroidId = ast.id,
                coreResource = ast.oreType,
                corePurityPct = 40 + Random.nextInt(60),
                hasDiamondCore = ast.radiusMeters > 170.0 && Random.nextFloat() < 0.25f,
                hasGasPocket = Random.nextFloat() < 0.2f,
                hasIronCore = Random.nextFloat() < 0.15f
            )
        }
    }

    /** (#474) Mining laser tier selection. */
    fun cycleMiningLaser(): String {
        synchronized(stateLock) {
            val all = MiningLaserType.entries
            val next = all[(player.equippedMiningLaser.ordinal + 1) % all.size]
            player.equippedMiningLaser = next
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "ليزر التعدين: ${next.nameAr} — ${next.descAr}",
                "Mining Laser: ${next.nameEn} — ${next.descEn}"
            )
            showBanner(msg, 2.6f)
            return msg
        }
    }

    fun buyMiningLaser(type: MiningLaserType): String {
        synchronized(stateLock) {
            if (player.equippedMiningLaser == type) {
                return Localization.text(language, "هذا الليزر مُركّب بالفعل", "That laser is already fitted")
            }
            if (player.credits < type.price) {
                return Localization.text(
                    language,
                    "لا تملك ${type.price} CR لشراء ${type.nameAr}",
                    "Need ${type.price} CR to buy ${type.nameEn}"
                )
            }
            player.credits -= type.price
            player.equippedMiningLaser = type
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "تم تركيب ${type.nameAr} مقابل ${type.price} CR",
                "Fitted ${type.nameEn} for ${type.price} CR"
            )
        }
    }

    /** (#475) Effective laser power: tier, power-focus WEP bonus and heat throttling. */
    fun effectiveMiningPower(): Float {
        val laser = player.equippedMiningLaser
        val wepBonus = if (player.powerFocus == PowerFocus.WEP) 1.32f else 1.0f
        val heatPenalty = (1f - (player.miningHeatPct / 100f) * 0.55f).coerceIn(0.35f, 1f)
        return player.miningPower() * laser.powerMult * wepBonus * heatPenalty
    }

    /** (#451, #452, #453) Fire a seismic charge / displacement missile at the locked asteroid. */
    fun fireSeismicCharge(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد كويكب في المدى", "No asteroid in range")
            if (target.pos.distanceTo(player.pos) > player.scanRangeMeters() * 1.6) {
                return Localization.text(language, "الكويكب بعيد جداً لزرع شحنة", "Asteroid too far to plant a charge")
            }
            val interior = interiorFor(target)
            if (interior.fractured) {
                return Localization.text(language, "هذا الكويكب مُفتّت بالفعل", "That asteroid is already fractured")
            }
            if (player.specialOrdnanceAmmo <= 0) {
                return Localization.text(
                    language,
                    "لا تملك صواريخ إزاحة باطنية! اشترِها من المحطة",
                    "No subsurface displacement missiles! Buy at a station"
                )
            }
            player.specialOrdnanceAmmo -= 1
            interior.crackStage += 1
            target.hitFlash = 1f
            // (#463) Volatile gas pockets can detonate right in your face.
            if (interior.hasGasPocket && Random.nextFloat() < 0.38f) {
                val blast = 22f + Random.nextFloat() * 26f
                player.hull = (player.hull - blast).coerceAtLeast(1f)
                executeOreBurst(target, 6)
                interior.fractured = true
                onAsteroidDestroyed(target)
                soundEngine?.playExplosion()
                val msg = Localization.text(
                    language,
                    "انفجر جيب غاز متفجر! ضرر ${blast.toInt()} للهيكل لكن الخام تناثر",
                    "Volatile gas pocket detonated! ${blast.toInt()} hull damage, but ore scattered"
                )
                showBanner(msg, 3.2f)
                return msg
            }
            // (#468) Progressive orange fracture glow, then a clean split.
            if (interior.crackStage >= 2 || interior.corePurityPct < 55) {
                interior.fractured = true
                val coreRes = interior.coreResource
                val coreYield = 3 + Random.nextInt(4)
                // (#451) The diamond core is exposed once the shell is blasted apart.
                if (interior.hasDiamondCore) {
                    player.addCargo(ResourceType.LOW_TEMP_DIAMOND, 2)
                    player.lowTempDiamondsFound += 2
                    if (coreRes == ResourceType.PAINITE || Random.nextFloat() < 0.3f) {
                        player.addCargo(ResourceType.PAINITE, 1)
                        player.painiteFound += 1
                    }
                }
                // (#471) Luminous crystals inside giant hollow cores.
                if (target.radiusMeters > 170.0) {
                    player.addCargo(ResourceType.OPAL, 1 + Random.nextInt(2))
                }
                // (#478) Ancient capsules & frozen organisms buried for millennia.
                if (interior.hasLatentOrganism) {
                    player.secondaryCurrency += 2
                    player.exobiologySamplesCount += 1
                    player.credits += 640
                }
                // (#493) Unbreakable iron cores cannot be excavated — smart orbit required.
                if (!interior.hasIronCore) player.addCargo(coreRes, coreYield)
                // (#489) Deep-core frost cloud chills the ship on entry.
                sys.dustClouds.add(
                    AsteroidDustCloud(
                        id = "frost_${target.id}_${sys.dustClouds.size}",
                        pos = target.pos,
                        life = 120f,
                        density = 0.9f,
                        colorR = 0.62f,
                        colorG = 0.86f,
                        colorB = 1.0f
                    )
                )
                onAsteroidDestroyed(target)
                soundEngine?.playExplosion()
                executeOreBurst(target, 4)
                gainXp(70)
                val coreName = Localization.text(language, coreRes.nameAr, coreRes.nameEn)
                val msg = Localization.text(
                    language,
                    "تفتّت الكويكب! اللب مكشوف: $coreName (+$coreYield)${if (interior.hasDiamondCore) " ونواة ألماس!" else ""}",
                    "Asteroid fractured! Exposed core: $coreName (+$coreYield)${if (interior.hasDiamondCore) " plus a diamond core!" else ""}"
                )
                showBanner(msg, 3.2f)
                return msg
            }
            soundEngine?.playMissile()
            val msg = Localization.text(
                language,
                "شحنة زلزالية مزروعة — الشروخ تتوهج برتقالياً (${interior.crackStage}/2)",
                "Seismic charge planted — fractures glow orange (${interior.crackStage}/2)"
            )
            showBanner(msg, 2.6f)
            return msg
        }
    }

    /** (#452) Arm & detonate a subsurface displacement missile with timed precision. */
    fun detonateSubsurfacePocket(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val pocket = sys.subsurfacePockets
                .filter { !it.cracked }
                .minByOrNull { p ->
                    val ast = sys.asteroids.firstOrNull { it.id == p.asteroidId }
                    ast?.pos?.distanceSqTo(player.pos) ?: Double.MAX_VALUE
                }
                ?: return Localization.text(language, "لا توجد جيوب باطنية قريبة", "No subsurface pockets nearby")
            val ast = sys.asteroids.firstOrNull { it.id == pocket.asteroidId }
            if (ast == null || ast.pos.distanceTo(player.pos) > player.scanRangeMeters() * 1.6) {
                return Localization.text(language, "الجيب الباطني خارج المدى", "Subsurface pocket out of range")
            }
            // Timing window: hold the charge within ±35% of the ideal detonation time.
            pocket.armedIn += 0.35f
            val timingError = kotlin.math.abs(pocket.armedIn - pocket.requireMs) / pocket.requireMs
            pocket.cracked = true
            val recovered = (pocket.amount * (1f - timingError * 0.7f).coerceIn(0.25f, 1f)).toInt().coerceAtLeast(1)
            player.addCargo(pocket.resource, recovered)
            player.extractedOrePool[pocket.resource] = (player.extractedOrePool[pocket.resource] ?: 0) + recovered
            ast.hitFlash = 1f
            soundEngine?.playExplosion()
            val resName = Localization.text(language, pocket.resource.nameAr, pocket.resource.nameEn)
            val qualityPct = ((1f - timingError) * 100).toInt().coerceIn(0, 100)
            val msg = Localization.text(
                language,
                "صواريخ إزاحة باطنية: استُخرج $recovered $resName (دقة التوقيت $qualityPct%)",
                "Subsurface displacement: recovered $recovered $resName (timing accuracy $qualityPct%)"
            )
            showBanner(msg, 3.0f)
            recordOreQuality(qualityPct)
            return msg
        }
    }

    /** (#454) Launch a prospector drone to survey an asteroid's exact composition. */
    fun launchProspectorDrone(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد كويكب لتحليله", "No asteroid to analyse")
            if (target.pos.distanceTo(player.pos) > player.scanRangeMeters() * 2.2) {
                return Localization.text(language, "الكويكب خارج مدى المسابر", "Asteroid beyond prospector range")
            }
            val interior = interiorFor(target)
            val purity = (interior.corePurityPct + Random.nextInt(12) - 6).coerceIn(8, 100)
            val richness = (0.7f + interior.corePurityPct / 120f) * asteroidClassOf(target).yieldMult
            val reading = ProspectorReading(
                asteroidId = target.id,
                resource = interior.coreResource,
                purityPct = purity,
                richness = richness,
                grade = OreGrade.fromPurity(purity)
            )
            player.prospectorReadings.add(reading)
            if (player.prospectorReadings.size > 12) player.prospectorReadings.removeAt(0)
            player.oreGrades[interior.coreResource] = reading.grade
            soundEngine?.playScanComplete()
            gainXp(45)
            val resName = Localization.text(language, interior.coreResource.nameAr, interior.coreResource.nameEn)
            val msg = Localization.text(
                language,
                "مسبار التحليل: $resName نقاء $purity% (${reading.grade.nameAr}) — الغزارة ${String.format("%.2f", richness)}",
                "Prospector drone: $resName purity $purity% (${reading.grade.nameEn}) — richness ${String.format("%.2f", richness)}"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#455) Deploy a collector drone that hoovers up floating fragments. */
    fun deployCollectorDrone(): String {
        synchronized(stateLock) {
            if (player.limpetsOwned <= 0) {
                return Localization.text(language, "نفدت مسابر الجمع (Limpets)!", "Out of collector limpets!")
            }
            if (player.collectorDrones.size >= 4) {
                return Localization.text(language, "الحد الأقصى 4 مسابر جمع نشطة", "Max 4 active collector drones")
            }
            player.limpetsOwned -= 1
            player.collectorDrones.add(
                CollectorDrone(
                    id = "collector_${player.collectorDronesDeployed}_${Random.nextInt(9999)}",
                    pos = player.pos + player.orientation.forwardDouble() * 40.0,
                    life = 60f
                )
            )
            player.collectorDronesDeployed += 1
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "تم إطلاق مسبار جمع! المتبقي: ${player.limpetsOwned}",
                "Collector drone launched! Remaining: ${player.limpetsOwned}"
            )
            showBanner(msg, 2.4f)
            return msg
        }
    }

    /** Spawns collectable ore chunks around an asteroid (used by every mining verb). */
    private fun executeOreBurst(ast: Asteroid, count: Int) {
        repeat(count) { i ->
            val off = Vec3d(
                (Random.nextDouble() - 0.5) * 220.0,
                (Random.nextDouble() - 0.5) * 220.0,
                (Random.nextDouble() - 0.5) * 220.0
            )
            lootPods.add(
                LootPod(
                    id = "ore10_${ast.id}_${i}_${Random.nextInt(9999)}",
                    pos = ast.pos + off,
                    vel = off * 0.42,
                    resourceType = ast.oreType,
                    resourceAmount = 1,
                    credits = miningUnitPrice(ast.oreType) / 4,
                    life = 65f
                )
            )
        }
    }

    /** (#485) Logbook of recovered ore quality (last 30 samples). */
    private fun recordOreQuality(pct: Int) {
        player.oreQualityHistory.add(pct.coerceIn(0, 100))
        if (player.oreQualityHistory.size > 30) player.oreQualityHistory.removeAt(0)
        if (player.oreQualityHistory.isNotEmpty()) {
            player.refineryNetValue = player.refineryBins.entries.sumOf { (res, amt) ->
                amt * (miningUnitPrice(res) * 1.42f).toInt()
            } + player.extractedOrePool.entries.sumOf { (r, a) -> a * miningUnitPrice(r) }
        }
    }

    /** (#458) Dive into a gas giant's upper layers and scoop helium-3 / deuterium. */
    fun harvestGasPocket(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val pocket = sys.gasGiantPockets
                .filter { it.harvested < it.maxHarvest }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد عملاق غازي قابل للحصاد", "No harvestable gas giant")
            val dist = pocket.pos.distanceTo(player.pos)
            val pName = Localization.text(language, pocket.planetNameAr, pocket.planetNameEn)
            // Deep-atmosphere dive requires flying tight to the cloud deck.
            if (dist > 320_000.0) {
                return Localization.text(
                    language,
                    "اقترب من طبقات $pName الغازية (أقل من 320 كم) لحصاد الغاز",
                    "Dive within 320 km of $pName's cloud deck to scoop gas"
                )
            }
            if (player.supercruiseActive) {
                return Localization.text(language, "اخرج من السوبر-كروز للحصاد", "Exit supercruise to harvest gas")
            }
            val scoop = (6 + Random.nextInt(8)) * pocket.density
            val amount = scoop.toInt().coerceAtLeast(1)
            val added = player.addCargo(pocket.gas, amount)
            pocket.harvested += added
            player.gasScoopCount += added
            if (pocket.gas == ResourceType.HELIUM3) player.deuteriumScooped += 0
            if (pocket.gas == ResourceType.DEUTERIUM) player.deuteriumScooped += added
            if (pocket.gas == ResourceType.TRITIUM) player.tritiumScooped += added
            // Aerodynamic friction heats the hull during the dive.
            player.heat = (player.heat + 9f).coerceAtMost(155f)
            val gasName = Localization.text(language, pocket.gas.nameAr, pocket.gas.nameEn)
            soundEngine?.playScanComplete()
            gainXp(35)
            val msg = Localization.text(
                language,
                "حصاد غازي من $pName: +$added $gasName",
                "Gas harvesting at $pName: +$added $gasName"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#459) Fly through an active comet's ion tail to collect ice and residual energy. */
    fun harvestCometTail(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val comet = sys.comets.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد مذنب في هذا النظام", "No comet in this system")
            if (comet.pos.distanceTo(player.pos) > comet.scanRangeMeters() * 0.55) {
                return Localization.text(language, "اقترب من ذيل المذنب المتأين", "Approach the comet's ion tail")
            }
            val state = player.cometHarvests.getOrPut(comet.id) { CometHarvestState(comet.id) }
            state.tailIceCollected += 2 + Random.nextInt(3)
            state.residualHeatEnergy += 12f + Random.nextFloat() * 18f
            player.addCargo(ResourceType.PURE_WATER, 2)
            player.addCargo(ResourceType.METHANE_CLATHRATE, 1)
            // Residual heat energy recharges shields (thermal mining).
            player.shield = (player.shield + state.residualHeatEnergy * 0.6f).coerceAtMost(player.maxShield())
            player.heat = (player.heat - 12f).coerceAtLeast(0f)
            soundEngine?.playScanComplete()
            gainXp(30)
            val msg = Localization.text(
                language,
                "حصاد حراري من ذيل المذنب: +2 ماء نقي، +1 هيدرات ميثان، ودروع مشحونة +${(state.residualHeatEnergy * 0.6f).toInt()}",
                "Thermal comet-tail harvest: +2 water, +1 methane clathrate, shields +${(state.residualHeatEnergy * 0.6f).toInt()}"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#460) Cut apart a capital-ship wreck with plasma salvage cutters. */
    fun cutSalvageWreck(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val wreck = sys.salvageWrecks
                .filter { !it.salvaged }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد حطام حربي قريب", "No war wreck nearby")
            if (wreck.pos.distanceTo(player.pos) > player.scanRangeMeters() * 2.0) {
                return Localization.text(language, "الحطام خارج مدى أشعة القطع", "Wreck outside cutter range")
            }
            wreck.cutProgress += 0.34f
            soundEngine?.playMiningPulse()
            val wName = Localization.text(language, wreck.nameAr, wreck.nameEn)
            if (wreck.cutProgress < 1f) {
                val msg = Localization.text(
                    language,
                    "أشعة القطع البلازمية تقصّ $wName ... ${(wreck.cutProgress * 100).toInt()}%",
                    "Plasma cutters slicing $wName ... ${(wreck.cutProgress * 100).toInt()}%"
                )
                showBanner(msg, 2.2f)
                return msg
            }
            wreck.salvaged = true
            val scrap = wreck.scrapAmount
            val addedScrap = player.addCargo(ResourceType.WAR_SALVAGE, scrap.coerceAtMost(28))
            player.addCargo(wreck.rareComponent, 2)
            player.warSalvageTons += addedScrap
            player.scavengerSalvageTons += addedScrap
            player.salvagedModuleCount += 1
            player.credits += 260 + Random.nextInt(340)
            gainXp(120)
            soundEngine?.playScanComplete()
            val compName = Localization.text(language, wreck.rareComponent.nameAr, wreck.rareComponent.nameEn)
            val msg = Localization.text(
                language,
                "تم تفكيك $wName: +$addedScrap خردة حربية و +2 $compName",
                "$wName dismantled: +$addedScrap war salvage & +2 $compName"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#461) Overcharge the tractor beam to haul a small asteroid or pod toward the ship. */
    fun toggleTractorBeam(): String {
        synchronized(stateLock) {
            tractorOverdrive = !tractorOverdrive
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                if (tractorOverdrive) "حزمة الجر الفيزيائية: مكبّر القوة مُفعّل (سحب 3×)" else "حزمة الجر: الوضع العادي",
                if (tractorOverdrive) "Physical tractor beam: overdrive engaged (3× pull)" else "Tractor beam: normal mode"
            )
            showBanner(msg, 2.2f)
            return msg
        }
    }

    /** (#456) Pulse Wave Analyzer — lights up rich asteroids in gold & orange. */
    fun pulseWaveAnalyze(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            pulseWaveTimer = 8f
            val rich = sys.asteroids.filter {
                it.alive && it.pos.distanceTo(player.pos) < player.scanRangeMeters() * 8.0 &&
                    (sys.asteroidInteriors[it.id]?.corePurityPct ?: 0) >= 65
            }
            player.extractedOreValue = rich.size
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "ماسح النبضات: ${rich.size} كويكب غني مضيء بالذهبي/البرتقالي في المدى",
                "Pulse Wave Analyzer: ${rich.size} high-value asteroids glowing gold/orange"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#470, #477) Dark Matter Scoop — a dangerous dive at the black hole's event horizon. */
    fun scoopDarkMatter(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val disk = sys.neutronDebrisDisks.firstOrNull()
                ?: return Localization.text(language, "لا يوجد قرص حطام نجمي هنا", "No stellar debris disk here")
            val dist = player.pos.length()
            val horizon = sys.sunRadiusMeters * 3.2
            if (dist > disk.outerRadiusMeters * 1.25) {
                return Localization.text(
                    language,
                    "اقترب من القرص التراكمي (${(disk.outerRadiusMeters / 1000.0).toInt()} كم) لحصاد المادة المظلمة",
                    "Approach the accretion disk (${(disk.outerRadiusMeters / 1000.0).toInt()} km) to scoop dark matter"
                )
            }
            val isDark = disk.resource == ResourceType.DARK_MATTER
            // (#477) The manoeuvre is genuinely dangerous: hull & heat damage per scoop.
            val stress = ((horizon + 1.0) / dist).toFloat().coerceIn(0.2f, 4f)
            player.hull = (player.hull - 12f * stress).coerceAtLeast(1f)
            player.heat = (player.heat + 20f * stress).coerceAtMost(155f)
            val amount = (2 + Random.nextInt(3) * disk.richness).toInt().coerceAtLeast(1)
            player.addCargo(disk.resource, amount)
            disk.chunksScooped += amount
            if (isDark) player.darkMatterScooped += amount else player.neutroniumHarvested += amount
            player.credits += amount * 140
            soundEngine?.playScanComplete()
            gainXp(90)
            val resName = Localization.text(language, disk.resource.nameAr, disk.resource.nameEn)
            val msg = Localization.text(
                language,
                "حصاد خطير: +$amount $resName (إجهاد هيكلي ${(12f * stress).toInt()})",
                "Dangerous scoop: +$amount $resName (structural strain ${(12f * stress).toInt()})"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#472) Deploy an automated mining platform on a large asteroid. */
    fun deployMiningPlatform(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids
                .filter { it.alive && it.radiusMeters >= 120.0 }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "تحتاج كويكباً كبيراً (120م+) لمنصة", "Need a large asteroid (120 m+)")
            if (target.pos.distanceTo(player.pos) > player.scanRangeMeters() * 1.5) {
                return Localization.text(language, "الكويكب بعيد جداً للمنصة", "Asteroid too far for a platform")
            }
            if (player.miningPlatforms.any { it.asteroidId == target.id }) {
                return Localization.text(language, "توجد منصة على هذا الكويكب بالفعل", "A platform already sits on this asteroid")
            }
            if (player.credits < 5_000) {
                return Localization.text(language, "المنصة تكلف 5,000 CR", "A platform costs 5,000 CR")
            }
            player.credits -= 5_000
            player.miningPlatforms.add(
                MiningPlatform(
                    id = "platform_${player.miningPlatforms.size}_${Random.nextInt(9999)}",
                    asteroidId = target.id,
                    systemSeed = sys.seed,
                    pos = target.pos,
                    resource = target.oreType,
                    ratePerMin = 1.1f + asteroidClassOf(target).yieldMult * 0.6f
                )
            )
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "منصة تعدين آلية مثبتة! ستعمل تلقائياً — عد لاحقاً لجني الإنتاج",
                "Automated mining platform deployed! It works while you're away — return to collect"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#472) Collect the ore a platform has stockpiled. */
    fun collectPlatformYield(): String {
        synchronized(stateLock) {
            if (player.miningPlatforms.isEmpty()) {
                return Localization.text(language, "لا تملك منصات تعدين", "You own no mining platforms")
            }
            var total = 0
            for (p in player.miningPlatforms) {
                if (p.storedOre <= 0) continue
                val taken = player.addCargo(p.resource, p.storedOre)
                p.storedOre -= taken
                total += taken
            }
            if (total == 0) {
                return Localization.text(language, "لا يوجد إنتاج جاهز بعد (تحقق لاحقاً)", "No production ready yet (check back later)")
            }
            player.totalTonsMined += total
            soundEngine?.playScanComplete()
            gainXp(total * 8)
            val msg = Localization.text(
                language,
                "جمع إنتاج المنصات: +$total طن خام",
                "Collected platform output: +$total tons of ore"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#498) Surface Ring Hotspot Scanner — finds the richest belt points from orbit. */
    fun scanRingHotspots(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val beacon = sys.miningBeacons.firstOrNull { it.id.startsWith("ring_") && !it.scanned }
                ?: sys.miningBeacons.firstOrNull { !it.scanned }
                ?: return Localization.text(language, "لا توجد بقع حلقية جديدة", "No new ring hotspots found")
            beacon.scanned = true
            player.hotspotScanCount += 1
            player.ringHotspots.add(
                RingHotspot(
                    id = "hs_${beacon.id}",
                    planetId = beacon.id,
                    planetNameAr = beacon.nameAr,
                    planetNameEn = beacon.nameEn,
                    pos = beacon.pos,
                    resource = beacon.resource,
                    richness = beacon.richness,
                    discovered = true
                )
            )
            soundEngine?.playScanComplete()
            gainXp(60)
            val resName = Localization.text(language, beacon.resource.nameAr, beacon.resource.nameEn)
            val msg = Localization.text(
                language,
                "بقعة حلقية: ${Localization.text(language, beacon.nameAr, beacon.nameEn)} — $resName غزارة ${String.format("%.2f", beacon.richness)}×",
                "Ring hotspot: ${beacon.nameEn} — $resName richness ${String.format("%.2f", beacon.richness)}×"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#486) Sell asteroid location maps to mining institutions. */
    fun sellAsteroidMap(): String {
        synchronized(stateLock) {
            if (player.asteroidMapListings.none { !it.sold }) seedAsteroidMaps()
            val listing = player.asteroidMapListings.firstOrNull { !it.sold }
                ?: return Localization.text(language, "لا توجد خرائط كويكبات للبيع", "No asteroid maps to sell")
            listing.sold = true
            player.credits += listing.valueCredits
            player.geoDataCredits += listing.valueCredits
            soundEngine?.playScanComplete()
            val resName = Localization.text(language, listing.resource.nameAr, listing.resource.nameEn)
            val msg = Localization.text(
                language,
                "بِعت خريطة كويكبات ($resName) إلى مؤسسة تعدين مقابل ${listing.valueCredits} CR",
                "Sold an asteroid map ($resName) to a mining institution for ${listing.valueCredits} CR"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    fun seedAsteroidMaps() {
        val sys = currentSystem()
        player.asteroidMapListings.clear()
        repeat(3) { i ->
            val res = listOf(
                ResourceType.PLATINUM, ResourceType.PAINITE, ResourceType.LOW_TEMP_DIAMOND, ResourceType.OPAL
            ).random()
            player.asteroidMapListings.add(
                AsteroidMapListing(
                    id = "map10_$i",
                    systemNameAr = sys.nameAr,
                    systemNameEn = sys.nameEn,
                    resource = res,
                    richness = 1.1f + Random.nextFloat() * 1.3f,
                    valueCredits = 1_800 + Random.nextInt(4_200)
                )
            )
        }
    }

    /** (#487) Weekly production contest against rival guilds. */
    fun joinMiningContest(): String {
        synchronized(stateLock) {
            if (player.miningContests.none { !it.completed }) seedMiningContests()
            val contest = player.miningContests.firstOrNull { !it.completed && it.progressTons == 0 }
                ?: return Localization.text(language, "أنت مسجّل في تحدي الإنتاج الحالي", "You're already enrolled in a live contest")
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "تحدي الإنتاج الأسبوعي: ${contest.nameAr} — استخرج ${contest.targetTons} طن مقابل ${contest.rewardCredits} CR",
                "Weekly production contest: ${contest.nameEn} — mine ${contest.targetTons} tons for ${contest.rewardCredits} CR"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    fun seedMiningContests() {
        player.miningContests.clear()
        player.miningContests.add(
            MiningContest(
                id = "contest10_0",
                nameAr = "تحدي نقابة عمال المناجم الأسبوعي",
                nameEn = "Miners' Guild Weekly Production Challenge",
                targetTons = 60,
                rewardCredits = 12_000,
                rivalGuildProgress = 18
            )
        )
        player.miningContests.add(
            MiningContest(
                id = "contest10_1",
                nameAr = "سباق الباينايت العظيم",
                nameEn = "Great Painite Rush",
                targetTons = 25,
                rewardCredits = 24_000,
                rivalGuildProgress = 9
            )
        )
    }

    /** (#499) Professional mining ranks unlocked by experience. */
    fun miningRankTitle(): String {
        val rank = when {
            player.miningSkillLevel >= 10 -> Pair("بارون التعدين", "Mining Baron")
            player.miningSkillLevel >= 7 -> Pair("خبير خامات نادرة", "Rare-Ore Expert")
            player.miningSkillLevel >= 4 -> Pair("مهندس استخراج", "Extraction Engineer")
            player.miningSkillLevel >= 2 -> Pair("عامل مناجم متمرس", "Seasoned Miner")
            else -> Pair("مبتدئ تعدين", "Prospecting Novice")
        }
        return Localization.text(language, rank.first, rank.second)
    }

    /** (#500) Codex: which asteroid class & star type hosts each rare mineral. */
    fun mineralCodexEntries(): List<String> {
        return listOf(
            Localization.text(language, "باينايت — كويكبات بلورية في مواقع HazRES عالية الخطورة", "Painite — crystalline asteroids in Hazardous RES"),
            Localization.text(language, "ألماس منخفض الحرارة — نوى الكويكبات العملاقة والمذنبات النشطة", "Low-Temp Diamond — giant asteroid cores & active comets"),
            Localization.text(language, "بلاتين — حقول معدنية صخرية حول النجوم البيضاء", "Platinum — metallic belts around white stars"),
            Localization.text(language, "أوبال فضائي — قلوب الكويكبات المجوفة الفارغة", "Void Opal — hollow interiors of shattered planetoids"),
            Localization.text(language, "تريتيوم — الطبقات العليا للعمالقة الغازية الزرقاء", "Tritium — upper layers of blue gas giants"),
            Localization.text(language, "نيوترونيوم — أقراص الحطام حول النجوم النابضة والمغناطيرات", "Neutronium — debris disks around pulsars and magnetars"),
            Localization.text(language, "مادة مظلمة — حافة أفق الثقوب السوداء فقط", "Dark Matter — only at black hole event horizons"),
            Localization.text(language, "مونازيت — رمال الكويكبات الصحراوية المشعّة", "Monazite — radioactive sands on desert asteroids")
        )
    }

    /** (#488) Beginner mining tutorial — 5 guided steps. */
    fun advanceMiningTutorial(): String {
        synchronized(stateLock) {
            player.miningTutorialStep = (player.miningTutorialStep + 1) % 6
            val (ar, en) = when (player.miningTutorialStep) {
                0 -> Pair("١) وجّه الماسح نحو كويكب واضغط زر التعدين", "1) Aim the scanner at an asteroid and hold Mine")
                1 -> Pair("٢) أطلق مسبار تحليل لمعرفة النقاء", "2) Launch a Prospector drone to read purity")
                2 -> Pair("٣) ازرع شحنة زلزالية في الشقوق", "3) Plant a seismic charge into the fractures")
                3 -> Pair("٤) أطلق مسباري جمع لالتقاط الشظايا", "4) Deploy collector drones to gather fragments")
                4 -> Pair("٥) أفرغ الشظايا في المصفاة لتكرير سبائك", "5) Dump fragments into the refinery to refine alloys")
                else -> Pair("✓ أكملت دورة التعدين الأساسية!", "✓ Basic mining loop complete!")
            }
            val msg = Localization.text(language, ar, en)
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#457, #483, #496) Refinery hopper: dump floating ore, select a bin and refine. */
    fun dumpOreIntoRefinery(): String {
        synchronized(stateLock) {
            if (player.extractedOrePool.isEmpty()) {
                return Localization.text(language, "لا توجد شظايا في الحظيرة", "No fragments in the hopper")
            }
            var moved = 0
            for ((res, amt) in player.extractedOrePool.toMap()) {
                player.refineryBins[res] = (player.refineryBins[res] ?: 0) + amt
                moved += amt
            }
            player.extractedOrePool.clear()
            player.extractedOreValue = 0
            player.refineryNetValue = player.refineryBins.entries.sumOf { (r, a) -> a * (miningUnitPrice(r) * 1.42f).toInt() }
            if (player.refineryQueue.isEmpty()) player.refineryQueue.addAll(player.refineryBins.keys)
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "تم تفريغ $moved وحدة في مصفاة الفصل — القيمة التقديرية ${player.refineryNetValue} CR",
                "Dumped $moved units into the separation refinery — estimated value ${player.refineryNetValue} CR"
            )
            showBanner(msg, 2.8f)
            return msg
        }
    }

    /** (#457) Star the refinery: each bin yields pure alloy bars. */
    fun runRefinery(): String {
        synchronized(stateLock) {
            if (player.refineryBins.values.sum() <= 0) {
                return Localization.text(language, "المصفاة فارغة", "Refinery is empty")
            }
            player.refineryRunning = true
            player.refineryHeatPct = 0f
            soundEngine?.playMiningPulse()
            val msg = Localization.text(language, "بدأت المصفاة فصل المعادن...", "Refinery separation started...")
            showBanner(msg, 2.4f)
            return msg
        }
    }

    /** (#496) Live net value counter of everything sitting in the refinery bins. */
    fun refineryNetValue(): Int {
        val bins = player.refineryBins.entries.sumOf { (r, a) -> a * (miningUnitPrice(r) * 1.42f).toInt() }
        val pool = player.extractedOrePool.entries.sumOf { (r, a) -> a * miningUnitPrice(r) }
        val platforms = player.miningPlatforms.sumOf { p -> p.storedOre * miningUnitPrice(p.resource) }
        return bins + pool + platforms
    }

    /** (#483) Refined bars land in the cargo hold as pure alloys. */
    private fun completeRefineryCycle() {
        var bars = 0
        for ((res, amt) in player.refineryBins.toMap()) {
            if (amt <= 0) continue
            val refined = (amt * (player.refineryEfficiencyPct / 100f)).toInt().coerceAtLeast(1)
            val output = when {
                res == ResourceType.IRON || res == ResourceType.TITANIUM -> ResourceType.TITANIUM
                res == ResourceType.GOLD || res == ResourceType.PLATINUM || res == ResourceType.PALLADIUM -> ResourceType.GOLD
                else -> res
            }
            val taken = player.addCargo(output, refined)
            player.refineryBins[res] = (amt - taken).coerceAtLeast(0)
            bars += taken
        }
        player.refineryBins.entries.removeAll { it.value <= 0 }
        player.refineryRunning = false
        player.refineryHeatPct = 0f
        player.refineryNetValue = refineryNetValue()
        if (bars > 0) {
            gainXp(bars * 12)
            showBanner(
                Localization.text(
                    language,
                    "اكتمل التكرير: $bars سبيكة نقية أُضيفت للمخزن",
                    "Refining complete: $bars pure alloy bars added to cargo"
                ),
                3.0f
            )
        }
    }

    /** (#462, #476) Surface glowing vein sites — heat the surface, hit the sweet spot. */
    fun pulseAbrasionBlaster(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد كويكب أمام المدفع", "No asteroid in blaster range")
            if (target.pos.distanceTo(player.pos) > player.scanRangeMeters()) {
                return Localization.text(language, "ابقَ ضمن مدى الكشط السطحي", "Stay inside abrasion blaster range")
            }
            val interior = interiorFor(target)
            if (interior.surfaceDeposits <= 0) {
                return Localization.text(language, "نفدت العروق الظاهرة على هذا الكويكب", "No glowing surface veins left on this asteroid")
            }
            interior.surfaceDeposits -= 1
            player.surfaceDepositMined += 1
            target.hitFlash = 0.9f
            val cls = asteroidClassOf(target)
            val yieldAmt = (1 + Random.nextInt(2) * cls.yieldMult).toInt().coerceAtLeast(1)
            player.addCargo(interior.coreResource, yieldAmt)
            executeOreBurst(target, 1)
            // (#482) The impact site glows molten — visibly hotter surface.
            player.heat = (player.heat + 4f).coerceAtMost(155f)
            soundEngine?.playMiningPulse()
            val resName = Localization.text(language, interior.coreResource.nameAr, interior.coreResource.nameEn)
            val msg = Localization.text(
                language,
                "مدفع الكشط فتح كتلة بلورية: +$yieldAmt $resName (عروق متبقية ${interior.surfaceDeposits})",
                "Abrasion blaster cracked a crystal mass: +$yieldAmt $resName (${interior.surfaceDeposits} veins left)"
            )
            showBanner(msg, 2.6f)
            return msg
        }
    }

    /** (#479) Hammer strike — a kinetic slam that moves the rock and scatters chunks. */
    fun hammerStrike(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد كويكب لصدمه", "No asteroid to strike")
            val dist = target.pos.distanceTo(player.pos)
            if (dist > 2_400.0) {
                return Localization.text(language, "اقترب أكثر من 2.4 كم لضربة المطرقة", "Close within 2.4 km for a hammer strike")
            }
            val dir = (player.pos - target.pos).normalized()
            val impulse = 420.0 * (48.0 / player.totalMassTons()).coerceIn(0.5, 2.0)
            // Newton's third law: the ship is thrown backwards too.
            player.vel = player.vel - dir * impulse * 0.35
            target.vel = target.vel + dir * impulse
            target.hp -= 40f
            target.hitFlash = 1f
            executeOreBurst(target, 2)
            soundEngine?.playExplosion()
            if (!target.alive) onAsteroidDestroyed(target)
            val msg = Localization.text(
                language,
                "ضربة مطرقة فضائية! تحرك الكويكب وتناثرت قطع منه",
                "Space hammer strike! The asteroid lurched and shed loose chunks"
            )
            showBanner(msg, 2.6f)
            return msg
        }
    }

    /** (#480) X-ray the asteroid to reveal its internal vein structure. */
    fun xrayScanAsteroid(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.asteroids.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد كويكب للمسح الباطني", "No asteroid to X-ray")
            if (target.pos.distanceTo(player.pos) > player.scanRangeMeters() * 1.2) {
                return Localization.text(language, "الكويكب خارج مدى مسح الصدع", "Asteroid outside fracture-scan range")
            }
            val interior = interiorFor(target)
            val revealed = AsteroidInterior(
                asteroidId = interior.asteroidId,
                coreResource = interior.coreResource,
                corePurityPct = interior.corePurityPct,
                hasDiamondCore = interior.hasDiamondCore,
                hasGasPocket = interior.hasGasPocket,
                hasLatentOrganism = interior.hasLatentOrganism,
                hasIronCore = interior.hasIronCore,
                scanRevealed = true,
                fractured = interior.fractured,
                surfaceDeposits = interior.surfaceDeposits,
                crackStage = interior.crackStage
            )
            sys.asteroidInteriors[target.id] = revealed
            player.interiorScans[target.id] = revealed
            soundEngine?.playScanComplete()
            gainXp(55)
            val msg = Localization.text(
                language,
                "مسح صدع ثلاثي الأبعاد: ${revealed.veinSummary(language)}",
                "3D fracture scan: ${revealed.veinSummary(language)}"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#492) Field-fabricate probes & mines from ore you mined yourself. */
    fun fabricateFieldProbe(limit: Int = 1): String {
        synchronized(stateLock) {
            val haveIron = player.cargo[ResourceType.IRON] ?: 0
            val haveTitan = player.cargo[ResourceType.TITANIUM] ?: 0
            if (haveIron < 2 || haveTitan < 1) {
                return Localization.text(
                    language,
                    "تحتاج 2 حديد + 1 تيتانيوم لتصنيع مسبار ميداني",
                    "Need 2 iron + 1 titanium to fabricate a field probe"
                )
            }
            val batches = minOf(limit, haveIron / 2, haveTitan)
            if (batches <= 0) return Localization.text(language, "لا تكفي الخامات", "Not enough ore")
            player.removeCargo(ResourceType.IRON, batches * 2)
            player.removeCargo(ResourceType.TITANIUM, batches)
            player.limpetsOwned += batches
            soundEngine?.playScanComplete()
            gainXp(batches * 20)
            val msg = Localization.text(
                language,
                "تصنيع ميداني: +$batches مسبار/لغم من خامك المستخرج مباشرة",
                "Field fabrication: +$batches probes & limpets from your own ore"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#466, #469, #484, #489) Mining hazards & dust — icy fog, sulphur corrosion, frost clouds. */
    private fun updateMiningHazards(dt: Float, sys: StarSystem) {
        // (#469) Dust clouds emitted by mining decay slowly and stick around for minutes.
        for (cloud in sys.dustClouds) {
            cloud.life -= dt
            cloud.density = (cloud.density - dt * 0.004f).coerceAtLeast(0f)
            val d = cloud.pos.distanceTo(player.pos)
            if (d < 900.0) {
                // (#489) Deep-core frost cloud auto-cools the ship.
                player.heat = (player.heat - dt * 14f).coerceAtLeast(0f)
                miningFogDensity = (1f - (d / 900.0)).toFloat() * cloud.density
            }
        }
        sys.dustClouds.removeAll { it.life <= 0f || it.density <= 0.01f }

        // (#466) Volatile icy fog inside ice-planet rings reduces visibility while mining.
        val nearIcyRing = sys.planets.any { p ->
            p.hasRings && (p.type == PlanetType.ICE || p.type == PlanetType.GAS_GIANT) &&
                player.pos.distanceTo(p.pos) in (p.radiusMeters * 1.4)..(p.radiusMeters * 3.2)
        }
        if (nearIcyRing) miningFogDensity = (miningFogDensity + dt * 0.25f).coerceAtMost(0.85f)
        else miningFogDensity = (miningFogDensity - dt * 0.4f).coerceAtLeast(0f)

        // (#484) Sulphur / acidic asteroid clouds corrode shields while working in them.
        val acidicNebula = sys.nebulaClouds.any { nc ->
            nc.kind != NebulaCloudKind.IONIZED &&
                nc.pos.distanceTo(player.pos) < nc.radiusMeters * 1.6
        }
        if (acidicNebula && player.miningLaserHeld) {
            player.shield = (player.shield - dt * 4.5f).coerceAtLeast(0f)
            player.shieldRegenDelay = 2.5f
            acidCorrosionPct = (acidCorrosionPct + dt * 3.0f).coerceAtMost(100f)
        } else {
            acidCorrosionPct = (acidCorrosionPct - dt * 6.0f).coerceAtLeast(0f)
        }

        // (#490) Collision alarm for asteroids on intersecting courses.
        asteroidCollisionAlarm = sys.asteroids.any { a ->
            if (!a.alive) return@any false
            val rel = a.pos - player.pos
            val dist = rel.length()
            if (dist > 4_000.0 || dist < 1.0) return@any false
            val closing = (rel * (1.0 / dist)).dot((a.vel - player.vel) * -1.0)
            closing > 120.0 && (rel.normalized().dot(player.vel.normalized().let { if (it.length() < 0.01) (a.pos - player.pos).normalized() else it }) > 0.55)
        }
    }

    /** (#473) Rival NPC miners excavate, chat, and sometimes fight over ore. */
    private fun updateRivalMiners(dt: Float, sys: StarSystem) {
        for (rival in sys.rivalMiners) {
            if (!rival.alive) continue
            val nearest = sys.asteroids.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(rival.pos) }
            if (nearest != null) {
                val toAst = (nearest.pos - rival.pos).normalized()
                rival.pos = rival.pos + toAst * (60.0 * dt * rival.skill)
                if (nearest.pos.distanceTo(rival.pos) < nearest.radiusMeters + 60.0) {
                    nearest.hp -= 2.4f * rival.skill * dt
                    rival.tonsMined += (dt * rival.skill).toInt()
                    if (!nearest.alive) onAsteroidDestroyed(nearest)
                }
            }
            val d = rival.pos.distanceTo(player.pos)
            if (d < 1_600.0 && rival.hostile) {
                // Hostile rivals in HazRES will shoot at you over a rich claim.
                player.shield = (player.shield - dt * 6f).coerceAtLeast(0f)
                player.shieldRegenDelay = 3f
                if (Random.nextFloat() < dt * 0.4f) {
                    showBanner(
                        Localization.text(
                            language,
                            "${rival.callsignAr} يفتح النار عليك للاستحواذ على الخام!",
                            "${rival.callsignEn} opens fire to claim your ore!"
                        ),
                        2.2f
                    )
                }
            } else if (d < 1_600.0 && !rival.hostile && !rival.friendly && Random.nextFloat() < dt * 0.06f) {
                rival.friendly = true
                adjustFactionRep(MajorFaction.MINING_SYNDICATE, 3, "تعاون مع عامل تعدين", "Cooperated with a fellow miner", silent = true)
                showBanner(
                    Localization.text(
                        language,
                        "${rival.callsignAr} يقترح تقاسم الحقل: +3 سمعة نقابة التعدين",
                        "${rival.callsignEn} offers to share the field: +3 Mining Syndicate rep"
                    ),
                    2.6f
                )
            }
        }
    }

    /** (#472, #485, #487, #488) Platform output, trucks, contests & the refinery loop. */
    private fun updateMiningIndustry(dt: Float, sys: StarSystem) {
        // Platforms tick production even while you fly elsewhere.
        for (p in player.miningPlatforms) {
            if (!p.active) continue
            p.hoursAlive += dt / 3_600f
            p.storedOre = (p.storedOre + (p.ratePerMin * dt / 60f)).toInt().coerceAtMost(900)
        }

        // (#485) Giant mining trucks cruise the belt scooping ore.
        for (t in sys.miningTrucks) {
            t.pos = t.pos + t.vel * dt.toDouble()
            t.spinAngle += dt * 0.4f
            if (t.storedTons < t.capacityTons) t.storedTons = (t.storedTons + (dt * 1.4f)).toInt()
            if (player.pos.distanceTo(t.pos) < 1_200.0 && t.storedTons > 50) {
                truckHailAvailable = true
            }
        }
        if (sys.miningTrucks.none { player.pos.distanceTo(it.pos) < 1_200.0 }) truckHailAvailable = false

        // (#488) Floating fragments decay over time — fast collection is rewarded.
        for (pod in lootPods) {
            if (pod.id.startsWith("ore10_")) pod.life -= dt * 1.6f
        }

        // (#457, #484) Refinery cycle: heat climbs, efficiency falls until vented.
        if (player.refineryRunning) {
            player.refineryHeatPct = (player.refineryHeatPct + dt * 22f).coerceAtMost(120f)
            player.refineryEfficiencyPct = (100f - (player.refineryHeatPct * 0.35f)).coerceIn(45f, 100f)
            if (player.refineryHeatPct >= 100f) {
                completeRefineryCycle()
            }
        } else {
            player.refineryHeatPct = (player.refineryHeatPct - dt * 30f).coerceAtLeast(0f)
            player.refineryEfficiencyPct = 100f
        }

        // (#499) Mining XP unlocks ranks & specialisations.
        val newLevel = 1 + (player.miningSkillXp / 900)
        if (newLevel > player.miningSkillLevel) {
            player.miningSkillLevel = newLevel.coerceAtMost(12)
            showBanner(
                Localization.text(
                    language,
                    "ترقية خبرة التعدين! الرتبة: ${miningRankTitle()}",
                    "Mining XP level up! Rank: ${miningRankTitle()}"
                ),
                3.2f
            )
            soundEngine?.playScanComplete()
        }

        // (#487) Weekly production contest progress vs. rival guild.
        for (c in player.miningContests) {
            if (c.completed) continue
            c.rivalGuildProgress += (dt * 0.02f).toInt()
            if (c.progressTons >= c.targetTons) {
                c.completed = true
                player.credits += c.rewardCredits
                if (c.progressTons > c.rivalGuildProgress) {
                    adjustFactionRep(MajorFaction.MINING_SYNDICATE, 12, "فوز بتحدي الإنتاج", "Won a production contest")
                }
                showBanner(
                    Localization.text(
                        language,
                        "أكملت ${c.nameAr}! +${c.rewardCredits} CR",
                        "Completed ${c.nameEn}! +${c.rewardCredits} CR"
                    ),
                    3.4f
                )
            }
        }

        // Collector drones chase down floating fragments automatically.
        val cIt = player.collectorDrones.iterator()
        while (cIt.hasNext()) {
            val drone = cIt.next()
            drone.life -= dt
            val pod = lootPods.filter { it.id.startsWith("ore10_") }
                .minByOrNull { it.pos.distanceSqTo(drone.pos) }
            if (pod != null) {
                val dir = (pod.pos - drone.pos).normalized()
                drone.pos = drone.pos + dir * (520.0 * dt)
                if (drone.pos.distanceTo(pod.pos) < 45.0) {
                    val res = pod.resourceType
                    if (res != null) {
                        player.extractedOrePool[res] = (player.extractedOrePool[res] ?: 0) + pod.resourceAmount
                        player.extractedOreTons += pod.resourceAmount
                        player.miningSessionTons += pod.resourceAmount
                        player.totalTonsMined += pod.resourceAmount
                        player.miningSkillXp += 6
                        recorderAddTons(pod.resourceAmount)
                    }
                    player.credits += pod.credits
                    player.extractedOreValue = refineryNetValue()
                    drone.collected += 1
                    lootPods.remove(pod)
                }
            }
            if (drone.life <= 0f) {
                player.limpetsDestroyed += 1
                cIt.remove()
            }
        }
    }

    /** Feeds the weekly contest & session counters with newly collected tons. */
    private fun recorderAddTons(tons: Int) {
        for (c in player.miningContests) {
            if (!c.completed) c.progressTons += tons
        }
        player.miningSessionCredits = player.extractedOrePool.entries.sumOf { (r, a) -> a * miningUnitPrice(r) }
    }

    /** Master Section 10 tick. */
    private fun updateSection10Mining(dt: Float, sys: StarSystem) {
        // (#475) Laser heat builds while the beam runs, then bleeds off.
        if (player.miningLaserHeld) {
            player.miningHeatPct = (player.miningHeatPct + dt * player.equippedMiningLaser.heatMult * 20f).coerceAtMost(115f)
            if (player.miningHeatPct >= 100f && Random.nextFloat() < dt * 2f) {
                showBanner(
                    Localization.text(language, "حرارة ليزر التعدين حرجة! حرّر الزر لتبرد", "Mining laser overheating! Release to cool"),
                    1.6f
                )
            }
        } else {
            player.miningHeatPct = (player.miningHeatPct - dt * 26f).coerceAtLeast(0f)
        }
        player.miningBeamSplits = if (player.miningLaserHeld && player.equippedMiningLaser == MiningLaserType.DUAL_BEAM) 2 else 0
        if (pulseWaveTimer > 0f) pulseWaveTimer -= dt

        updateMiningHazards(dt, sys)
        updateRivalMiners(dt, sys)
        updateMiningIndustry(dt, sys)

        // (#494) Binary asteroids collide periodically and scatter free ore.
        binaryCollisionTimer -= dt
        if (binaryCollisionTimer <= 0f) {
            binaryCollisionTimer = 26f + Random.nextFloat() * 24f
            val pair = sys.asteroids.filter { it.alive && it.radiusMeters > 90.0 && !it.isFragment }
            if (pair.size >= 2) {
                val a = pair[0]
                val b = pair[1]
                if (a.pos.distanceTo(b.pos) < a.radiusMeters * 12) {
                    executeOreBurst(a, 3)
                    a.hitFlash = 1f
                    b.hitFlash = 1f
                    showBanner(
                        Localization.text(
                            language,
                            "كويكبان ثنائيان تصادما وتناثر خام جاهز للجمع!",
                            "Binary asteroids collided and scattered free ore!"
                        ),
                        2.4f
                    )
                }
            }
        }

        // (#495) Dormant rock parasites nesting inside asteroids wake when you drill nearby.
        if (player.miningLaserHeld && Random.nextFloat() < dt * 0.05f) {
            val nest = sys.asteroids.filter { it.alive }.minByOrNull { it.pos.distanceSqTo(player.pos) }
            if (nest != null && nest.pos.distanceTo(player.pos) < 900.0) {
                val interior = interiorFor(nest)
                if (interior.hasLatentOrganism) {
                    player.hull = (player.hull - 18f).coerceAtLeast(1f)
                    player.parasiteAttacks += 1
                    soundEngine?.playAlert()
                    showBanner(
                        Localization.text(
                            language,
                            "طفيليات صخرية نائمة هاجمتك من عشها داخل الكويكب! -18 هيكل",
                            "Dormant rock parasites burst from their nest and attacked! -18 hull"
                        ),
                        3.0f
                    )
                }
            }
        }

        // (#491) Bio-energy from magnetic crystals recharges shields inside stellar storms.
        val inStorm = solarFlares.any { it.life > 0f }
        if (inStorm) {
            val crystalNear = sys.asteroids.any {
                it.alive && it.oreType == ResourceType.PLASMA_CRYSTAL &&
                    it.pos.distanceTo(player.pos) < 2_200.0
            }
            if (crystalNear) {
                player.shield = (player.shield + dt * 26f).coerceAtMost(player.maxShield())
                bioEnergyCharged += dt * 26f
            }
        }
    }


    // =========================================================================
    // Section 11: Scientific Research, Survey & Astronomy (501-550)
    // =========================================================================

    /** Master Section 11 tick: probes, events, radiation, epoch & records. */
    private fun updateSection11Science(dt: Float, sys: StarSystem) {
        // (#502, #503, #542) Survey probes map surfaces then expire / send final data.
        val it0 = player.surveyProbes.iterator()
        while (it0.hasNext()) {
            val probe = it0.next()
            probe.life -= dt
            if (probe.isSuicideDive) {
                probe.progressPct = (probe.progressPct + dt * 14f).coerceAtMost(100f)
                if (probe.progressPct >= 100f && !probe.consumed) {
                    probe.consumed = true
                    player.credits += 1_650
                    player.scienceCreditsEarned += 1_650
                    gainXp(180)
                    player.deepSpaceScanCount += 1
                    showBanner(
                        Localization.text(
                            language,
                            "آخر بث من المسبار الانتحاري: ${probe.lastTransmissionAr} (+1,650 CR)",
                            "Final transmission from the suicide probe: ${probe.lastTransmissionEn} (+1,650 CR)"
                        ),
                        3.6f
                    )
                }
            } else {
                probe.progressPct = (probe.progressPct + dt * 22f).coerceAtMost(100f)
                val prev = player.mapCoveragePct[probe.targetId] ?: 0
                val next = probe.progressPct.toInt().coerceIn(prev, 100)
                player.mapCoveragePct[probe.targetId] = next
                if (next >= 100 && prev < 100) {
                    player.surfaceMappedBodies.add(probe.targetId)
                    player.planetsScannedCount += 1
                    player.credits += 520
                    player.scienceCreditsEarned += 520
                    gainXp(110)
                    showBanner(
                        Localization.text(
                            language,
                            "خريطة سطحية مكتملة 100%: ${probe.targetNameAr} (+520 CR)",
                            "Surface map 100% complete: ${probe.targetNameEn} (+520 CR)"
                        ),
                        3.2f
                    )
                }
            }
            if (probe.life <= 0f || (probe.consumed && probe.progressPct >= 100f)) it0.remove()
        }

        // (#521, #522, #529, #537) Countdown to predicted science events.
        if (player.scienceEvents.isEmpty()) seedScienceEvents(sys)
        for (ev in player.scienceEvents) {
            if (ev.observed) continue
            if (ev.hoursUntil > 0f) ev.hoursUntil = (ev.hoursUntil - dt / 60f).coerceAtLeast(0f)
        }

        // (#518) Continuous cosmic radiation dosage near hostile stars.
        player.geigerTickTimer -= dt
        if (player.geigerTickTimer <= 0f) {
            player.geigerTickTimer = 4f
            val dose = when (sys.starKind) {
                StarKind.PULSAR, StarKind.MAGNETAR -> 62f
                StarKind.NOVA_REMNANT, StarKind.QUASAR -> 48f
                StarKind.BLACK_HOLE -> 26f
                StarKind.WOLF_RAYET -> 18f
                else -> 6f
            }
            player.cosmicRadiationDose = (player.cosmicRadiationDose * 0.7f + dose * 0.3f)
        }

        // (#550) Starfield epochs shift as we cross 100 ly steps.
        updateStarfieldEpoch()

        // (#524) Slowly rotate the visible constellation as the sky drifts.
        val cons = sys.constellations
        if (cons.isNotEmpty() && Random.nextFloat() < dt * 0.02f) {
            player.constellationIndex = (player.constellationIndex + 1) % cons.size
        }
    }

    /** (#504, #505) Science profile for any body, generating it on demand. */
    fun scienceProfile(bodyId: String): BodyScienceProfile? {
        val sys = currentSystem()
        sys.bodyScienceProfiles[bodyId]?.let { return it }
        val planet = sys.planets.firstOrNull { it.id == bodyId }
        val moon = sys.planets.firstNotNullOfOrNull { p -> p.moons.firstOrNull { it.id == bodyId } }
        val radiusEarths = when {
            planet != null -> (planet.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).toFloat()
            moon != null -> (moon.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).toFloat()
            else -> 1f
        }
        val gravity = planet?.surfaceGravityG() ?: 0.3f
        val pressure = planet?.pressureAtm ?: 0.0001f
        val distAu = planet?.let { it.orbitRadiusMeters / AstronomicalUnits.AU_METERS } ?: 1.0
        val inHz = distAu in sys.habitableZoneInnerAu..sys.habitableZoneOuterAu
        val profile = BodyScienceProfile(
            bodyId = bodyId,
            isMoon = moon != null,
            earthSimilarityIndex = AstroScience.earthSimilarityIndex(radiusEarths, gravity, pressure, inHz, if (inHz) 0.9f else 0.35f),
            metallicity = sys.metallicity,
            escapeVelocityMps = AstroScience.escapeVelocity(gravity, radiusEarths),
            equatorialSpinMps = AstroScience.equatorialSpin(radiusEarths, 24f),
            surfacePressureAtm = pressure,
            inHabitableZone = inHz,
            yearLengthDays = AstroScience.orbitalPeriodDays(distAu, sys.massSolar).toFloat()
        )
        sys.bodyScienceProfiles[bodyId] = profile
        return profile
    }

    /** (#501, #531) Retune the FSS to another radio band. */
    fun cycleRadioBand(): String {
        synchronized(stateLock) {
            val all = RadioBand.entries
            val next = all[(player.activeRadioBand.ordinal + 1) % all.size]
            player.activeRadioBand = next
            player.fssFrequencyTuned = next.baseFreqHz
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "ضبط التردد: ${next.nameAr} (${next.baseFreqHz.toInt()} MHz)",
                "Frequency tuned: ${next.nameEn} (${next.baseFreqHz.toInt()} MHz)"
            )
            showBanner(msg, 2.4f)
            return msg
        }
    }

    /** (#501) Fine-tune the FSS beam until it locks a body signature. */
    fun adjustFssTuning(delta: Float): String {
        synchronized(stateLock) {
            player.fssFrequencyTuned = (player.fssFrequencyTuned + delta).coerceIn(3f, 400_000f)
            return Localization.text(
                language,
                "تردد الماسح: ${player.fssFrequencyTuned.toInt()} MHz",
                "Scanner frequency: ${player.fssFrequencyTuned.toInt()} MHz"
            )
        }
    }

    /** (#501) Full Spectrum System Scanner — lock every planet in the system. */
    fun runFullSpectrumScan(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.scanTuningProgress = (player.scanTuningProgress + 0.55f).coerceAtMost(1f)
            if (player.scanTuningProgress < 1f) {
                val msg = Localization.text(
                    language,
                    "معايرة FSS ${(player.scanTuningProgress * 100).toInt()}% — استمر في الضبط",
                    "FSS tuning ${(player.scanTuningProgress * 100).toInt()}% — keep adjusting"
                )
                showBanner(msg, 2.0f)
                return msg
            }
            player.scanTuningProgress = 0f
            var found = 0
            for (p in sys.planets) {
                if (!p.scanned) {
                    p.scanned = true
                    found += 1
                    registerDiscovery(p.id, p.nameAr, p.nameEn, false)
                }
                scienceProfile(p.id)
            }
            player.fssTunedPlanets += found
            player.fssDiscoveries += found
            player.deepSpaceScanCount += 1
            gainXp(40 + found * 25)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "الماسح الطيفي الكامل: تم رصد $found جرم جديد (إجمالي ${sys.planets.size})",
                "Full Spectrum Scan: $found new bodies resolved (${sys.planets.size} total)"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#509, #510) Registers first-discovery credit, rewards & archive entry. */
    private fun registerDiscovery(bodyId: String, nameAr: String, nameEn: String, isMoon: Boolean) {
        val sys = currentSystem()
        if (player.discoveries.any { it.bodyId == bodyId }) return
        val distLy = distanceFromStartLyLy().toFloat()
        val value = (400 + distLy * 26f + sys.dangerLevel * 90).toInt().coerceAtLeast(200)
        player.discoveries.add(
            DiscoveryRecord(
                bodyId = bodyId,
                bodyNameAr = nameAr,
                bodyNameEn = nameEn,
                systemNameAr = sys.nameAr,
                systemNameEn = sys.nameEn,
                lyFromStart = distLy,
                valueCredits = value,
                scannedAtDay = player.campaignDay,
                bodyClassAr = if (isMoon) "قمر" else "كوكب",
                bodyClassEn = if (isMoon) "Moon" else "Planet"
            )
        )
        player.scienceCreditsEarned += 0
    }

    /** (#529) Distance travelled from the starting system, in light-years. */
    fun distanceFromStartLyLy(): Double {
        val start = storySystems.firstOrNull()?.galPosLy ?: return 0.0
        val cur = currentSystem().galPosLy
        return cur.distanceTo(start)
    }

    /** Simple holder for the best mapping-probe target. */
    private data class ScanTarget(
        val bodyId: String,
        val displayName: String,
        val thirdName: String,
        val fullyMapped: Boolean
    )

    /** (#502, #503) Launch a surface mapping probe on a planet / moon. */
    fun launchSurfaceMappingProbe(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = nearestScannableBody()
                ?: return Localization.text(language, "لا يوجد جرم في مدى مسح الخرائط", "No body within mapping range")
            if (target.fullyMapped) {
                // Already fully mapped — launch a suicide dive instead (#542).
                return launchSuicideProbe(target.bodyId, target.displayName)
            }
            val probe = SurveyProbe(
                id = "mapprobe_${player.surveyProbes.size}_${Random.nextInt(9999)}",
                targetId = target.bodyId,
                targetNameAr = target.displayName,
                targetNameEn = target.thirdName,
                progressPct = 0f,
                life = 120f
            )
            player.surveyProbes.add(probe)
            player.mapCoveragePct[target.bodyId] = (player.mapCoveragePct[target.bodyId] ?: 0)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "مسبار رسم الخرائط السطحية أُطلق نحو ${target.displayName}",
                "Detailed surface mapping probe launched toward ${target.displayName}"
            )
            showBanner(msg, 2.8f)
            return msg
        }
    }

    /** Nearest planet/moon whose map coverage is below 100% (or full for dive probes). */
    private fun nearestScannableBody(): ScanTarget? {
        val sys = currentSystem()
        val planet = sys.planets
            .filter { it.pos.distanceTo(player.pos) <= it.orbitalScanRangeMeters() * 1.6 }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
        if (planet != null) {
            val mapped = (player.mapCoveragePct[planet.id] ?: 0) >= 100
            return ScanTarget(planet.id, Localization.text(language, planet.nameAr, planet.nameEn), planet.nameEn, mapped)
        }
        for (p in sys.planets) {
            for (m in p.moons) {
                if (m.pos.distanceTo(player.pos) <= m.orbitalScanRangeMeters() * 1.8) {
                    val mapped = (player.mapCoveragePct[m.id] ?: 0) >= 100
                    return ScanTarget(m.id, Localization.text(language, m.nameAr, m.nameEn), m.nameEn, mapped)
                }
            }
        }
        return null
    }

    /** (#542) Suicide science probe dives into a gas giant or black hole for final data. */
    fun launchSuicideProbe(bodyId: String, bodyName: String): String {
        synchronized(stateLock) {
            val probe = SurveyProbe(
                id = "diveprobe_${player.surveyProbes.size}_${Random.nextInt(9999)}",
                targetId = bodyId,
                targetNameAr = bodyName,
                targetNameEn = bodyName,
                isSuicideDive = true,
                progressPct = 0f,
                life = 45f,
                lastTransmissionAr = "الغلاف العلوي: ضغط 0.4 atm، رياح 320 م/ث",
                lastTransmissionEn = "Upper atmosphere: 0.4 atm, winds 320 m/s"
            )
            player.surveyProbes.add(probe)
            soundEngine?.playMissile()
            val msg = Localization.text(
                language,
                "مسبار انتحاري علمي أُطلق نحو $bodyName — سيرسل بياناته الأخيرة قبل التحطم",
                "Suicide science probe launched into $bodyName — it will transmit final data before impact"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#507, #516) Optical telescope zoom control. */
    fun adjustOpticalZoom(delta: Float): String {
        synchronized(stateLock) {
            player.opticalZoomLevel = (player.opticalZoomLevel + delta).coerceIn(1f, 40f)
            return Localization.text(
                language,
                "تكبير التلسكوب: ${String.format("%.1f", player.opticalZoomLevel)}×",
                "Optical zoom: ${String.format("%.1f", player.opticalZoomLevel)}×"
            )
        }
    }

    /** (#516, #517) Free photo mode toggling. */
    fun togglePhotoMode(): String {
        synchronized(stateLock) {
            player.photoModeActive = !player.photoModeActive
            val msg = Localization.text(
                language,
                if (player.photoModeActive) "وضع التصوير الحر: الواجهة مخفية — اضبط العدسة والألوان" else "تم الخروج من وضع التصوير",
                if (player.photoModeActive) "Free Photo Mode: HUD hidden — tune aperture and colour" else "Photo mode closed"
            )
            showBanner(msg, 2.4f)
            return msg
        }
    }

    fun adjustPhotoAperture(delta: Float): String {
        synchronized(stateLock) {
            player.photoAperture = (player.photoAperture + delta).coerceIn(1.2f, 22f)
            return Localization.text(
                language,
                "فتحة العدسة f/${String.format("%.1f", player.photoAperture)}",
                "Aperture f/${String.format("%.1f", player.photoAperture)}"
            )
        }
    }

    /** (#517) Capture a photo into the permanent planetary archive. */
    fun capturePhoto(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val body = sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }
            val photo = PhotoCapture(
                id = "photo_${player.photoArchive.size}_${Random.nextInt(9999)}",
                titleAr = if (body != null) "صورة ${body.nameAr}" else "لقطة نجمية في ${sys.nameAr}",
                titleEn = if (body != null) "Photo of ${body.nameEn}" else "Starfield over ${sys.nameEn}",
                targetNameAr = body?.nameAr ?: sys.nameAr,
                targetNameEn = body?.nameEn ?: sys.nameEn,
                zoomLevel = player.opticalZoomLevel,
                exposure = player.photoExposure,
                saturation = player.photoSaturation,
                dayCaptured = player.campaignDay,
                systemNameAr = sys.nameAr,
                systemNameEn = sys.nameEn,
                bodyClassAr = body?.type?.let { Localization.planetTypeLabelAr(it) } ?: "",
                bodyClassEn = body?.type?.let { Localization.planetTypeLabelEn(it) } ?: ""
            )
            player.photoArchive.add(photo)
            if (player.photoArchive.size > 60) player.photoArchive.removeAt(0)
            player.scienceCreditsEarned += 120
            player.credits += 120
            gainXp(15)
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "تم حفظ الصورة في أرشيف ${player.photoArchive.size} لقطة (+120 CR)",
                "Photo archived (${player.photoArchive.size} total, +120 CR)"
            )
            showBanner(msg, 2.6f)
            return msg
        }
    }

    /** (#508) Multi-spectral sample capture (IR / UV / X-ray plates). */
    fun captureMultiSpectral(): String {
        synchronized(stateLock) {
            val body = currentSystem().planets.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا يوجد جرم للتصوير الطيفي", "No body for spectral imaging")
            player.multiSpectralCaptures += 1
            player.spectralCapturesTaken += 1
            val profile = scienceProfile(body.id)
            player.bioSignaturesFound += if (profile?.hasMicrobialLife == true) 1 else 0
            gainXp(35)
            player.credits += 260
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "تصوير طيفي (IR/UV/أشعة X) لـ ${body.nameAr}: +260 CR | ESI ${String.format("%.3f", profile?.earthSimilarityIndex ?: 0f)}",
                "Multi-spectral imaging (IR/UV/X-ray) of ${body.nameEn}: +260 CR | ESI ${String.format("%.3f", profile?.earthSimilarityIndex ?: 0f)}"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#506, #514, #531) Sweep the deep-space bands for signals. */
    fun scanForDeepSpaceSignals(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.deepSpaceScanCount += 1
            val band = player.activeRadioBand
            val matched = sys.anomalySites.filter { it.band == band && !it.decoded }
            for (s in matched) {
                if (player.scienceSignals.none { it.id == s.id }) player.scienceSignals.add(s)
                s.strengthPct = (s.strengthPct + 8f).coerceAtMost(100f)
            }
            if (matched.isEmpty()) {
                val msg = Localization.text(
                    language,
                    "لا إشارات في ${band.nameAr} — جرّب نطاقاً آخر",
                    "No signals in ${band.nameEn} — try another band"
                )
                showBanner(msg, 2.4f)
                return msg
            }
            player.gravitationalWaveFixes += matched.count { it.kind == ScienceSignalKind.GRAVITATIONAL_WAVE }
            gainXp(30)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "رصد ${matched.size} إشارة في ${band.nameAr} (أقوى ${matched.maxOf { it.strengthPct }.toInt()}%)",
                "Detected ${matched.size} signal(s) on ${band.nameEn} (peak ${matched.maxOf { it.strengthPct }.toInt()}%)"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#514) Triangulate a signal from three fixes to solve its origin. */
    fun triangulateSignal(): String {
        synchronized(stateLock) {
            val signal = player.scienceSignals.firstOrNull { !it.sourceResolved }
                ?: return Localization.text(language, "لا إشارات غير محلولة — امسح أولاً", "No unsolved signals — scan first")
            signal.triangulationCount += 1
            player.triangulations.add(
                SignalTriangulation(signalId = signal.id, fixesDone = signal.triangulationCount)
            )
            soundEngine?.playClick()
            if (signal.triangulationCount < 3) {
                val msg = Localization.text(
                    language,
                    "تثليث الاتجاه: ${signal.triangulationCount}/3 — تحرك لنقطة أخرى",
                    "Triangulation: ${signal.triangulationCount}/3 — move to another fix point"
                )
                showBanner(msg, 2.4f)
                return msg
            }
            signal.sourceResolved = true
            signal.decoded = true
            player.xenologyDecodedInscriptions += 1
            player.credits += 980
            player.scienceCreditsEarned += 980
            gainXp(140)
            val msg = Localization.text(
                language,
                "تم حل مصدر ${signal.nameAr}! +980 CR — إحداثيات مصدر محدد",
                "Origin of ${signal.nameEn} solved! +980 CR — source coordinates locked"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#512) Xenology analyser — decode ancient inscriptions on ruins worlds. */
    fun decodeXenoInscription(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val ruins = sys.planets.firstOrNull {
                it.type == PlanetType.RUINS && it.pos.distanceTo(player.pos) < it.orbitalScanRangeMeters() * 2.2
            } ?: return Localization.text(language, "اقترب من عالم آثار لكشف النقوش", "Approach a Ruins world to decode inscriptions")
            player.xenologyDecodedInscriptions += 1
            player.alienLexiconWords += 3
            player.credits += 720
            player.scienceCreditsEarned += 720
            gainXp(110)
            soundEngine?.playScanComplete()
            val phrases = listOf(
                "«نحن الذين بنينا الأبراج قبل أن تبرد النجوم»" to "'We who raised the towers before the stars grew cold'",
                "«الخريطة لا تنتهي عند الحافة، بل تبدأ»" to "'The map does not end at the rim — it begins there'",
                "«احذروا الصمت بين الترددات»" to "'Beware the silence between frequencies'"
            )
            val ph = phrases.random()
            val msg = Localization.text(
                language,
                "نقش مفكوك من ${ruins.nameAr}: ${ph.first} (+720 CR، +3 مفردات)",
                "Inscription decoded on ${ruins.nameEn}: ${ph.second} (+720 CR, +3 lexicon)"
            )
            showBanner(msg, 3.6f)
            return msg
        }
    }

    /** (#518) Geiger counter reading near pulsars / novae. */
    fun measureRadiationDose(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val distStar = player.pos.length()
            val proximity = (sys.sunRadiusMeters * 12.0 / distStar.coerceAtLeast(1.0)).coerceIn(0.0, 8.0)
            val starFactor = when (sys.starKind) {
                StarKind.PULSAR, StarKind.MAGNETAR -> 9f
                StarKind.NOVA_REMNANT, StarKind.QUASAR -> 7f
                StarKind.BLACK_HOLE -> 5f
                StarKind.WOLF_RAYET -> 3.4f
                else -> 1f
            }
            val dose = (2.5 * proximity * starFactor + 8.0).toFloat()
            player.cosmicRadiationDose = dose
            player.geigerTickTimer = 1.6f
            if (dose > 40f) {
                player.shield = (player.shield - dose * 0.35f).coerceAtLeast(0f)
                player.shieldRegenDelay = 2f
            }
            soundEngine?.playAlert()
            val msg = Localization.text(
                language,
                "عدّاد جايجر: ${String.format("%.1f", dose)} ملي سيفرت — ${if (dose > 40f) "خطر حيوي!" else "ضمن الحدود"}" ,
                "Geiger counter: ${String.format("%.1f", dose)} mSv — ${if (dose > 40f) "BIOLOGICAL HAZARD!" else "within limits"}"
            )
            showBanner(msg, 2.8f)
            return msg
        }
    }

    /** (#523) Collect a field sample and analyse it in the mobile lab for 3× value. */
    fun collectLabSample(): String {
        synchronized(stateLock) {
            val body = nearestScannableBody()
                ?: return Localization.text(language, "لا جرم قريب لأخذ عينة", "No body nearby to sample")
            val base = 320 + Random.nextInt(680)
            player.labSamples.add(
                LabSample(
                    id = "sample_${player.labSamples.size}_${Random.nextInt(9999)}",
                    nameAr = "عينة سطحية من ${body.displayName}",
                    nameEn = "Surface sample from ${body.thirdName}",
                    originBodyAr = body.displayName,
                    originBodyEn = body.thirdName,
                    baseValue = base
                )
            )
            player.iceCoreSamples += if (Random.nextFloat() < 0.35f) 1 else 0
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "عينة ميدانية محفوظة (${player.labSamples.size} في المختبر) — حلّلها لتضاعف قيمتها ×3",
                "Field sample stored (${player.labSamples.size} in lab) — analyse to triple its value"
            )
            showBanner(msg, 2.8f)
            return msg
        }
    }

    fun analyseLabSamples(): String {
        synchronized(stateLock) {
            val pending = player.labSamples.filter { !it.analysed }
            if (pending.isEmpty()) {
                return Localization.text(language, "لا عينات بانتظار التحليل", "No samples awaiting analysis")
            }
            var total = 0
            for (s in pending) {
                s.analysed = true
                s.analysisBoost = 3f
                total += s.baseValue * 3
            }
            player.labAnalysisBoost = 3f
            player.credits += total
            player.scienceCreditsEarned += total
            player.codesCorrectedSamples += pending.size
            gainXp(pending.size * 55)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "تحليل ${pending.size} عينة في المختبر المتنقل: +$total CR (قيمة مضاعفة ×3)",
                "Analysed ${pending.size} samples in the mobile lab: +$total CR (triple value)"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#521) Deploy three scientific observation satellites around a hazard star/planet. */
    fun deployObservationSatellites(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (player.credits < 4_500) {
                return Localization.text(language, "تكلفة منظومة الأقمار 4,500 CR", "The satellite constellation costs 4,500 CR")
            }
            player.credits -= 4_500
            for (i in 0 until 3) {
                deployedProbes.add(
                    DeployedProbe(
                        id = "obs_sat_${totalTime.toInt()}_$i",
                        pos = Vec3d(
                            sys.sunRadiusMeters * (2.2 + i * 0.5),
                            0.0,
                            0.0
                        ),
                        vel = Vec3d(0.0, 0.0, 0.0),
                        orientation = player.orientation,
                        life = 240f
                    )
                )
            }
            player.credits += 1_800
            gainXp(150)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "نشر 3 أقمار رصد صناعية حول النجم — تدفّق بيانات +1,800 CR و+150 خبرة",
                "3 observation satellites deployed around the star — data feed +1,800 CR & +150 XP"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#522, #529, #537) Predict the next scientific event in this system. */
    fun predictNextScienceEvent(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (player.scienceEvents.none { !it.observed }) seedScienceEvents(sys)
            val ev = player.scienceEvents.filter { !it.observed }.minByOrNull { it.hoursUntil }
                ?: return Localization.text(language, "لا أحداث متوقعة حالياً", "No upcoming events predicted")
            player.predictedEclipses += if (ev.kind == ScienceEventKind.ECLIPSE || ev.kind == ScienceEventKind.COMET_PASSAGE) 1 else 0
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "توقع علمي: ${ev.nameAr} خلال ${String.format("%.1f", ev.hoursUntil)} ساعة — ${ev.predictionAr}",
                "Prediction: ${ev.nameEn} in ${String.format("%.1f", ev.hoursUntil)} h — ${ev.predictionEn}"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    fun seedScienceEvents(sys: StarSystem) {
        player.scienceEvents.clear()
        val candidates = mutableListOf(
            ScienceEvent(
                id = "ev_eclipse_${sys.id}",
                kind = ScienceEventKind.ECLIPSE,
                nameAr = "كسوف قمري في ${sys.nameAr}",
                nameEn = "Lunar eclipse in ${sys.nameEn}",
                predictionAr = "يمر القمر في ظل الكوكب الأم لمدة 42 دقيقة",
                predictionEn = "The moon crosses the parent planet's shadow for 42 minutes",
                hoursUntil = 3.5f,
                rewardCredits = 1_400
            ),
            ScienceEvent(
                id = "ev_comet_${sys.id}",
                kind = ScienceEventKind.COMET_PASSAGE,
                nameAr = "مرور مذنب قريب",
                nameEn = "Comet close approach",
                predictionAr = "الحضيض على مسافة 0.31 AU من النجم",
                predictionEn = "Perihelion at 0.31 AU from the star",
                hoursUntil = 6.2f,
                rewardCredits = 1_150
            ),
            ScienceEvent(
                id = "ev_collision_${sys.id}",
                kind = ScienceEventKind.PLANET_COLLISION,
                nameAr = "تصادم كوكبين نادر",
                nameEn = "Rare planetary collision",
                predictionAr = "كوكبان صخريان في مسار تصادم بعد أيام",
                predictionEn = "Two rocky worlds on a collision course within days",
                hoursUntil = 19.0f,
                rewardCredits = 4_200
            )
        )
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR) {
            candidates.add(
                ScienceEvent(
                    id = "ev_merger_${sys.id}",
                    kind = ScienceEventKind.NEUTRON_MERGER,
                    nameAr = "اندماج نجوم نيوترونية",
                    nameEn = "Neutron star merger",
                    predictionAr = "موجات ثقالية متوقعة عند 1.4 كيلوهرتز",
                    predictionEn = "Gravitational waves expected at 1.4 kHz",
                    hoursUntil = 11.5f,
                    rewardCredits = 5_500
                )
            )
        }
        player.scienceEvents.addAll(candidates)
    }

    /** (#522) Observe a predicted event when it actually happens. */
    fun observeScienceEvent(): String {
        synchronized(stateLock) {
            val ev = player.scienceEvents.filter { !it.observed && it.hoursUntil <= 0.3f }.minByOrNull { it.hoursUntil }
                ?: return Localization.text(
                    language,
                    "لا حدث جاهز للرصد — انتظر العد التنازلي",
                    "No event ready to observe — wait for the countdown"
                )
            ev.observed = true
            player.credits += ev.rewardCredits
            player.scienceCreditsEarned += ev.rewardCredits
            gainXp(180)
            player.rarePhenomenaLogged.add(ev.nameEn)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "تم رصد ${ev.nameAr}! +${ev.rewardCredits} CR مسجّلة في سجل الظواهر النادرة",
                "Observed ${ev.nameEn}! +${ev.rewardCredits} CR logged in the rare phenomena archive"
            )
            showBanner(msg, 3.6f)
            return msg
        }
    }

    /** (#529) Astronomy records awarded for superlative discoveries. */
    fun astronomyRecords(): List<String> {
        val sys = currentSystem()
        val largest = sys.planets.maxByOrNull { it.radiusMeters }
        val smallest = sys.planets.minByOrNull { it.radiusMeters }
        val fastest = sys.planets.minByOrNull { it.orbitSpeed }
        return listOf(
            Localization.text(
                language,
                "أكبر عملاق غازي: ${largest?.nameAr ?: "—"} (${((largest?.radiusMeters ?: 0.0) / AstronomicalUnits.EARTH_RADIUS_METERS).toInt()} R⊕)",
                "Largest giant: ${largest?.nameEn ?: "—"} (${((largest?.radiusMeters ?: 0.0) / AstronomicalUnits.EARTH_RADIUS_METERS).toInt()} R⊕)"
            ),
            Localization.text(
                language,
                "أصغر جرم: ${smallest?.nameAr ?: "—"}",
                "Smallest body: ${smallest?.nameEn ?: "—"}"
            ),
            Localization.text(
                language,
                "أسرع مدار: ${fastest?.nameAr ?: "—"}",
                "Fastest orbit: ${fastest?.nameEn ?: "—"}"
            ),
            Localization.text(
                language,
                "أبعد مسافة عن نقطة البداية: ${String.format("%.2f", player.furthestDistanceLy)} سنة ضوئية",
                "Furthest distance from start: ${String.format("%.2f", player.furthestDistanceLy)} ly"
            )
        )
    }

    fun claimAstronomyRecord(): String {
        synchronized(stateLock) {
            val list = astronomyRecords()
            val title = list.random()
            if (player.recordTitles.add(title)) {
                player.credits += 1_500
                player.scienceCreditsEarned += 1_500
                gainXp(120)
                showBanner(Localization.text(language, "رقم قياسي فلكي جديد: $title (+1,500 CR)", "New astronomical record: $title (+1,500 CR)"), 3.4f)
                return Localization.text(language, "سُجّل رقم قياسي فلكي: $title", "Astronomical record logged: $title")
            }
            return Localization.text(language, "كل الأرقام القياسية في هذا النظام مسجّلة", "All records in this system are already logged")
        }
    }

    /** (#536) Scientific routing toward the nearest unsurveyed system. */
    fun scienceRoutingSuggestions(): List<ScienceRouteSuggestion> {
        val cur = currentSystem()
        return storySystems
            .filter { it.index != cur.index }
            .map { s ->
                val d = s.galPosLy.distanceTo(cur.galPosLy).toFloat()
                val reason = when {
                    s.starKind == StarKind.PULSAR || s.starKind == StarKind.MAGNETAR ->
                        "نجم نيوتروني — قياس موجات ثقالية ونيوترونيوم" to "Neutron star — gravitational waves & neutronium"
                    s.starKind == StarKind.BLACK_HOLE ->
                        "ثقب أسود — معايرة CMB واختبارات نسبية" to "Black hole — CMB calibration & relativity tests"
                    s.planets.any { it.type == PlanetType.RUINS } ->
                        "عالم آثار — نقوش أجنبية قابلة للفك" to "Ruins world — decodable xeno inscriptions"
                    s.planets.any { it.type == PlanetType.TERRAN } ->
                        "عالم صالح للسكن — مؤشر ESI مرتفع" to "Habitable world — high ESI"
                    else -> "مسح طيفي شامل لبيانات جديدة" to "Full spectral survey for fresh data"
                }
                ScienceRouteSuggestion(
                    systemIndex = s.index,
                    systemNameAr = s.nameAr,
                    systemNameEn = s.nameEn,
                    distanceLy = d,
                    reasonAr = reason.first,
                    reasonEn = reason.second,
                    rewardPotential = (1_200 + (8_000f / d.coerceAtLeast(1f)).coerceAtMost(6_000f)).toInt()
                )
            }
            .sortedBy { it.distanceLy }
            .take(4)
    }

    /** (#539) Drop a custom waypoint with a personal note. */
    fun addCustomWaypoint(labelAr: String, labelEn: String, noteAr: String, noteEn: String): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.customWaypoints.add(
                CustomWaypoint(
                    id = "wp_${player.customWaypoints.size}_${Random.nextInt(9999)}",
                    systemSeed = sys.seed,
                    labelAr = labelAr.ifBlank { sys.nameAr },
                    labelEn = labelEn.ifBlank { sys.nameEn },
                    noteAr = noteAr,
                    noteEn = noteEn
                )
            )
            soundEngine?.playClick()
            return Localization.text(
                language,
                "تم تدوين علامة على ${sys.nameAr}: ${labelAr.ifBlank { sys.nameAr }}",
                "Waypoint pinned to ${sys.nameEn}: ${labelEn.ifBlank { sys.nameEn }}"
            )
        }
    }

    /** (#545) Export the personal expedition log as a journey record. */
    fun exportExpeditionLog(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.expeditionLog.add(
                ExpeditionLogEntry(
                    day = player.campaignDay,
                    titleAr = "المحطة في ${sys.nameAr}",
                    titleEn = "Station log: ${sys.nameEn}",
                    distanceLy = player.furthestDistanceLy,
                    bodiesScanned = player.planetsScannedCount
                )
            )
            if (player.expeditionLog.size > 100) player.expeditionLog.removeAt(0)
            if (player.expeditionLog.size % 5 == 0) {
                player.credits += 600
                player.scienceCreditsEarned += 600
            }
            soundEngine?.playClick()
            return Localization.text(
                language,
                "سجل الرحلة يحتوي ${player.expeditionLog.size} مدخلاً عبر ${String.format("%.1f", player.furthestDistanceLy)} سنة ضوئية",
                "Expedition log now holds ${player.expeditionLog.size} entries across ${String.format("%.1f", player.furthestDistanceLy)} ly"
            )
        }
    }

    /** (#524, #550) Constellation visible overhead from this galactic coordinate. */
    fun currentConstellation(): ConstellationView? =
        currentSystem().constellations.getOrNull(player.constellationIndex)

    /** (#525) Distance/light-travel summary between the ship and a body. */
    private fun lightTravelLabel(meters: Double): String {
        val seconds = meters / AstronomicalUnits.SPEED_OF_LIGHT
        return when {
            seconds < 1.0 -> Localization.text(language, "أقل من ثانية ضوئية", "sub-light-second")
            seconds < 60.0 -> Localization.text(language, "${seconds.toInt()} ثانية ضوئية", "${seconds.toInt()} light-seconds")
            seconds < 3_600.0 -> Localization.text(language, "${(seconds / 60).toInt()} دقيقة ضوئية", "${(seconds / 60).toInt()} light-minutes")
            else -> Localization.text(language, "${String.format("%.2f", seconds / 3_600.0)} ساعة ضوئية", "${String.format("%.2f", seconds / 3_600.0)} light-hours")
        }
    }

    /** (#513, #519) Full orrery readout for the current system. */
    fun orreryReport(): List<String> {
        val sys = currentSystem()
        if (sys.orreryBodies.isEmpty()) return emptyList()
        return sys.orreryBodies.sortedBy { it.auFromStar }.map { b ->
            val au = String.format("%.3f AU", b.auFromStar)
            val r = String.format("%.3f R⊕", b.radiusEarths)
            val period = if (b.isMoon) Localization.text(language, "قمر تابع", "satellite") else
                Localization.text(language, "${String.format("%.1f", b.orbitalPeriodDays)} يوم", "${String.format("%.1f", b.orbitalPeriodDays)} d")
            Localization.text(
                language,
                "${b.nameAr}: $au · $r · $period",
                "${b.nameEn}: $au · $r · $period"
            )
        }
    }

    /** (#520) Deep comparison card for a body's physical parameters. */
    fun bodyComparisonCard(bodyId: String): String {
        val sys = currentSystem()
        val p = sys.planets.firstOrNull { it.id == bodyId }
            ?: sys.planets.firstNotNullOfOrNull { pl -> pl.moons.firstOrNull { it.id == bodyId }?.let { pl to it } }?.second
            ?: return Localization.text(language, "جرم غير معروف", "Unknown body")
        val prof = scienceProfile(bodyId)
        val nameAr = when (p) {
            is Planet -> p.nameAr
            is Moon -> p.nameAr
            else -> bodyId
        }
        val nameEn = when (p) {
            is Planet -> p.nameEn
            is Moon -> p.nameEn
            else -> bodyId
        }
        val radiusEarths = when (p) {
            is Planet -> p.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS
            is Moon -> p.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS
            else -> 1.0
        }
        return Localization.text(
            language,
            "$nameAr\nالحجم: ${String.format("%.3f", radiusEarths)} R⊕ (الأرض = 1.000)\n" +
                "الكتلة: ${String.format("%.4f", radiusEarths * radiusEarths * radiusEarths)} M⊕ · الجاذبية: ${String.format("%.2f", (p as? Planet)?.surfaceGravityG() ?: 0.3f)}g\n" +
                "الضغط: ${String.format("%.3f", prof?.surfacePressureAtm ?: 0f)} atm · اليوم: ${String.format("%.1f", prof?.dayLengthHours ?: 0f)} س\n" +
                "السنة: ${String.format("%.1f", prof?.yearLengthDays ?: 0f)} يوم · ESI: ${String.format("%.3f", prof?.earthSimilarityIndex ?: 0f)}",
            "$nameEn\nRadius: ${String.format("%.3f", radiusEarths)} R⊕ (Earth = 1.000)\n" +
                "Mass: ${String.format("%.4f", radiusEarths * radiusEarths * radiusEarths)} M⊕ · Gravity: ${String.format("%.2f", (p as? Planet)?.surfaceGravityG() ?: 0.3f)}g\n" +
                "Pressure: ${String.format("%.3f", prof?.surfacePressureAtm ?: 0f)} atm · Day: ${String.format("%.1f", prof?.dayLengthHours ?: 0f)} h\n" +
                "Year: ${String.format("%.1f", prof?.yearLengthDays ?: 0f)} d · ESI: ${String.format("%.3f", prof?.earthSimilarityIndex ?: 0f)}"
        )
    }

    /** (#512, #533) Scan a derelict observatory to recover its lost archive. */
    fun recoverObservatoryArchive(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val obs = sys.observatoryArchives.firstOrNull { !it.recovered }
                ?: return Localization.text(language, "لا مرصد محطم قريب", "No derelict observatory nearby")
            if (obs.pos.distanceTo(player.pos) > player.scanRangeMeters() * 2.5) {
                return Localization.text(language, "اقترب من المرصد المحطم", "Approach the derelict observatory")
            }
            obs.recovered = true
            player.observatoryArchives.add(obs)
            player.credits += obs.rewardCredits
            player.scienceCreditsEarned += obs.rewardCredits
            player.planetsScannedCount += 1
            gainXp(220)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "استُعيد ${obs.lostDataPct}% من أرشيف ${obs.nameAr} — بيانات ${obs.targetBodyAr} (+${obs.rewardCredits} CR)",
                "Recovered ${obs.lostDataPct}% of ${obs.nameEn}'s archive — data on ${obs.targetBodyEn} (+${obs.rewardCredits} CR)"
            )
            showBanner(msg, 3.6f)
            return msg
        }
    }

    /** (#533) Hubble / Kepler / TESS-style archive interrogation list. */
    fun observatoryArchiveList(): List<String> = currentSystem().observatoryArchives.map {
        Localization.text(
            language,
            "${it.nameAr} — بيانات مفقودة ${it.lostDataPct}% — ${if (it.recovered) "مُستعادة" else "بانتظار الاستعادة"}",
            "${it.nameEn} — ${it.lostDataPct}% data lost — ${if (it.recovered) "recovered" else "awaiting recovery"}"
        )
    }

    /** (#550) Starfield epoch shifts as the ship jumps 100+ ly. */
    private fun updateStarfieldEpoch() {
        val travelled = distanceFromStartLyLy()
        if (travelled > player.furthestDistanceLy) player.furthestDistanceLy = travelled.toFloat()
        val epoch = (travelled / 100.0).toFloat()
        if (epoch > player.starfieldEpochLy + 0.5f) {
            player.starfieldEpochLy = epoch
            player.constellationIndex = (player.constellationIndex + 1) % currentSystem().constellations.size.coerceAtLeast(1)
        }
    }

    /** (#527) Spacetime anomaly detector pulse. */
    fun spaceTimeAnomalyDetected(): Boolean {
        val sys = currentSystem()
        return sys.anomalySites.any {
            it.kind == ScienceSignalKind.SPACETIME_ANOMALY &&
                it.pos.distanceTo(player.pos) < player.scanRangeMeters() * 6.0
        } || sys.wormholes.any { it.pos.distanceTo(player.pos) < 400_000.0 }
    }

    /** (#538) Cosmic microwave background calibration scan. */
    fun scanCmbMap(): String {
        synchronized(stateLock) {
            player.cmbMapScans += 1
            player.credits += 340
            player.scienceCreditsEarned += 340
            gainXp(45)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "معايرة خلفية الكون الميكروية: بصمة 2.725 K مسجّلة (+340 CR)",
                "CMB calibration: 2.725 K background fingerprint logged (+340 CR)"
            )
            showBanner(msg, 2.8f)
            return msg
        }
    }

    /** (#540) Goldilocks-zone detection of nearby worlds. */
    fun detectGoldilocksBodies(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val hz = sys.planets.filter {
                (it.orbitRadiusMeters / AstronomicalUnits.AU_METERS) in sys.habitableZoneInnerAu..sys.habitableZoneOuterAu
            }
            if (hz.isEmpty()) {
                val msg = Localization.text(
                    language,
                    "لا كواكب في المنطقة الصالحة للسكن (${String.format("%.2f", sys.habitableZoneInnerAu)}–${String.format("%.2f", sys.habitableZoneOuterAu)} AU)",
                    "No worlds in the Goldilocks zone (${String.format("%.2f", sys.habitableZoneInnerAu)}–${String.format("%.2f", sys.habitableZoneOuterAu)} AU)"
                )
                showBanner(msg, 2.8f)
                return msg
            }
            player.goldilocksDetections += hz.size
            val names = hz.joinToString(" · ") { Localization.text(language, it.nameAr, it.nameEn) }
            val msg = Localization.text(
                language,
                "${hz.size} كوكب في المنطقة الصالحة للسكن: $names",
                "${hz.size} world(s) in the habitable zone: $names"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#541) Extract a historical ice core from a comet or frozen moon. */
    fun extractIceCore(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val comet = sys.comets.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < it.scanRangeMeters() }
            val iceMoon = sys.planets.flatMap { it.moons }
                .filter { it.type == PlanetType.ICE }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < it.orbitalScanRangeMeters() * 1.4 }
            if (comet == null && iceMoon == null) {
                return Localization.text(language, "اقترب من مذنب أو قمر جليدي", "Approach a comet or icy moon")
            }
            player.iceCoreSamples += 1
            player.addCargo(ResourceType.PURE_WATER, 2)
            val age = 4_100 + Random.nextInt(1_900)
            player.credits += 860
            player.scienceCreditsEarned += 860
            gainXp(90)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "نواة جليدية تاريخية مستخرجة: عمرها ~$age مليون سنة (+860 CR)",
                "Historic ice core extracted: ~$age million years old (+860 CR)"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#534) Hold the focused beam on a moving body — track and sample. */
    fun trackAndSample(): String {
        synchronized(stateLock) {
            val target = nearestScannableBody()
                ?: return Localization.text(language, "لا جرم في مدى التتبع", "No body within tracking range")
            val profile = scienceProfile(target.bodyId)
            val seconds = 2.5f
            trackBeamProgress = (trackBeamProgress + 0.4f).coerceAtMost(1f)
            soundEngine?.playScanComplete()
            if (trackBeamProgress < 1f) {
                val msg = Localization.text(
                    language,
                    "تثبيت الحزمة على ${target.displayName}: ${(trackBeamProgress * 100).toInt()}% (${String.format("%.1f", seconds)} ث)",
                    "Beam locked on ${target.displayName}: ${(trackBeamProgress * 100).toInt()}% (${String.format("%.1f", seconds)} s)"
                )
                showBanner(msg, 2.0f)
                return msg
            }
            trackBeamProgress = 0f
            player.planetsScannedCount += 1
            player.credits += 480
            player.scienceCreditsEarned += 480
            gainXp(70)
            val msg = Localization.text(
                language,
                "اكتمل التتبع السريع لـ ${target.displayName} — بيانات مدارية دقيقة (+480 CR، POI ${player.planetsScannedCount})",
                "Fast-track sampling of ${target.displayName} complete — precise orbital data (+480 CR)"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#511) Biological signature survey. */
    fun surveyBioSignatures(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val candidates = sys.planets.mapNotNull { p -> sys.bodyScienceProfiles[p.id]?.let { p to it } }
                .filter { (_, prof) ->
                    prof.hasMicrobialLife || prof.hasCloudMicrobes || prof.hasFungalForests || prof.hasBioReefs
                }
            if (candidates.isEmpty()) {
                return Localization.text(language, "لا توقيعات بيولوجية في هذا النظام", "No biosignatures in this system")
            }
            val (body, prof) = candidates.random()
            val kind = when {
                prof.hasBioReefs -> "شعاب حيوية فضائية" to "space bio-reefs"
                prof.hasFungalForests -> "غابات فطرية" to "fungal forests"
                prof.hasCloudMicrobes -> "ميكروبات سحابية" to "cloud microbes"
                else -> "ميكروبات دقيقة" to "microbial life"
            }
            player.bioSignaturesFound += 1
            player.credits += 640
            player.scienceCreditsEarned += 640
            gainXp(85)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "توقيع بيولوجي مؤكد على ${body.nameAr}: ${kind.first}! (+640 CR)",
                "Biosignature confirmed on ${body.nameEn}: ${kind.second}! (+640 CR)"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#548) Log a rare astronomical phenomenon. */
    fun logRarePhenomenon(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val phenomena = mutableListOf(
                "رؤية كوكبين يتصادمان" to "Two planets seen colliding",
                "مذنب يصطدم بقمر" to "Comet impacting a moon",
                "توهج مستعر أعظم" to "Supernova flash",
                "قوس مغناطيسي نجمي" to "Stellar magnetic arc",
                "عدسة جاذبية مجرية" to "Galactic gravitational lens"
            )
            val pick = phenomena.random()
            val key = pick.second
            if (!player.rarePhenomenaLogged.add(key)) {
                player.rarePhenomenaLogged.add("${key} #${player.rarePhenomenaLogged.size}")
            }
            player.credits += 1_100
            player.scienceCreditsEarned += 1_100
            gainXp(130)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "وثّقت ظاهرة نادرة في ${sys.nameAr}: ${pick.first} (+1,100 CR)",
                "Rare phenomenon documented in ${sys.nameEn}: ${pick.second} (+1,100 CR)"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#549) Honor historic astronomers & landmarks by naming discoveries after them. */
    fun honorHistoricName(): String {
        synchronized(stateLock) {
            val names = listOf(
                "البتاني" to "Al-Battani",
                "ابن الشاطر" to "Ibn al-Shatir",
                "الزرقالي" to "Al-Zarqali",
                "مرصد سمرقند" to "Samarkand Observatory",
                "ثابت بن قرة" to "Thabit ibn Qurra",
                "عبد الرحمن الصوفي" to "Abd al-Rahman al-Sufi"
            )
            val n = names.random()
            player.historicNamesHonored.add(n.second)
            player.credits += 900
            player.scienceCreditsEarned += 900
            gainXp(110)
            soundEngine?.playClick()
            val msg = Localization.text(
                language,
                "أُطلق اسم ${n.first} على جرم مكتشف تكريماً للتراث الفلكي (+900 CR)",
                "A newly discovered body is named after ${n.second}, honoring the astronomical heritage (+900 CR)"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#547) Interactive codex: 3D-model list of everything surveyed. */
    fun codexModelList(): List<String> {
        val sys = currentSystem()
        val entries = mutableListOf<String>()
        for (p in sys.planets) {
            if (p.scanned) entries.add(Localization.text(language, "كوكب ${p.nameAr} — نموذج دوراني", "Planet ${p.nameEn} — rotatable 3D model"))
            for (m in p.moons) {
                if (m.scanned) entries.add(Localization.text(language, "قمر ${m.nameAr} — نموذج دوراني", "Moon ${m.nameEn} — rotatable 3D model"))
            }
        }
        return entries
    }

    /** (#543) Wobble detection: invisible moons revealed by parent-star wobble. */
    fun detectWobbleMoons(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val wobblers = sys.bodyScienceProfiles.entries.filter { it.value.hasWobbleDetected && !it.key.contains("_m") }
            if (wobblers.isEmpty()) {
                return Localization.text(language, "لا تذبذب مدارياً مرصوداً", "No orbital wobble detected")
            }
            val id = wobblers.random().key
            val parent = sys.planets.firstOrNull { it.id == id }
            val newMoonId = "${id}_hiddenmoon"
            if (player.surfaceMappedBodies.contains(newMoonId)) {
                return Localization.text(language, "القمر الخفي معروف بالفعل", "The hidden moon is already charted")
            }
            player.surfaceMappedBodies.add(newMoonId)
            player.discoveries.add(
                DiscoveryRecord(
                    bodyId = newMoonId,
                    bodyNameAr = "قمر خفي حول ${parent?.nameAr ?: "كوكب"}",
                    bodyNameEn = "Hidden moon of ${parent?.nameEn ?: "planet"}",
                    systemNameAr = sys.nameAr,
                    systemNameEn = sys.nameEn,
                    valueCredits = 1_900,
                    bodyClassAr = "قمر مستنتج",
                    bodyClassEn = "Inferred Moon"
                )
            )
            player.credits += 1_900
            player.scienceCreditsEarned += 1_900
            gainXp(170)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "كشف التذبذب: قمر غير مرئي حول ${parent?.nameAr ?: "كوكب"} (+1,900 CR)",
                "Wobble detection: an invisible moon found around ${parent?.nameEn ?: "a planet"} (+1,900 CR)"
            )
            showBanner(msg, 3.6f)
            return msg
        }
    }

    /** (#544) Atmospheric wind & pressure profile at multiple altitudes. */
    fun atmosphericProfile(bodyId: String? = null): String {
        val sys = currentSystem()
        val id = bodyId ?: sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }?.id ?: return ""
        val prof = scienceProfile(id) ?: return ""
        val body = sys.planets.firstOrNull { it.id == id }
        return Localization.text(
            language,
            "${body?.nameAr ?: "جرم"}\nالضغط على الارتفاعات: ${prof.pressureAtAltitude}\nسرعة الرياح السطحية: ${String.format("%.0f", prof.windSpeedMps)} م/ث\nالمجال المغناطيسي: ${String.format("%.2f", prof.magneticFieldGauss)} غاوس (انحراف القطب ${String.format("%.1f", prof.magneticPoleOffsetDeg)}°)",
            "${body?.nameEn ?: "Body"}\nPressure by altitude: ${prof.pressureAtAltitude}\nSurface wind speed: ${String.format("%.0f", prof.windSpeedMps)} m/s\nMagnetic field: ${String.format("%.2f", prof.magneticFieldGauss)} Gauss (pole offset ${String.format("%.1f", prof.magneticPoleOffsetDeg)}°)"
        )
    }

    /** (#535) Spherical map of a planet's magnetic field. */
    fun magneticFieldMap(bodyId: String? = null): String {
        val sys = currentSystem()
        val id = bodyId ?: sys.planets.minByOrNull { it.pos.distanceSqTo(player.pos) }?.id ?: return ""
        val prof = scienceProfile(id) ?: return ""
        val strength = prof.magneticFieldGauss
        val shield = when {
            strength > 1.2f -> Localization.text(language, "درع مغناطيسي قوي", "Strong magnetosphere")
            strength > 0.35f -> Localization.text(language, "درع متوسط", "Moderate magnetosphere")
            else -> Localization.text(language, "درع ضعيف — إشعاع سطحي", "Weak — surface irradiation")
        }
        return Localization.text(
            language,
            "خريطة مغناطيسية كروية: $strength غاوس · $shield · ميل القطب ${String.format("%.1f", prof.magneticPoleOffsetDeg)}°",
            "Spherical magnetic map: $strength Gauss · $shield · pole tilt ${String.format("%.1f", prof.magneticPoleOffsetDeg)}°"
        )
    }

    /** (#546) Ring spectrography before entering the ring plane. */
    fun ringSpectrography(bodyId: String? = null): String {
        val sys = currentSystem()
        val ringed = sys.planets.filter { it.hasRings }
        val body = bodyId?.let { id -> ringed.firstOrNull { it.id == id } }
            ?: ringed.minByOrNull { it.pos.distanceSqTo(player.pos) }
            ?: return Localization.text(language, "لا حلقات كوكبية في هذا النظام", "No planetary rings in this system")
        val prof = scienceProfile(body.id)
        return Localization.text(
            language,
            "طيف حلقات ${body.nameAr}: ماء ${String.format("%.0f", prof?.ringWaterPct ?: 0f)}% · حديد ${String.format("%.0f", prof?.ringIronPct ?: 0f)}% · بلورات ${String.format("%.0f", prof?.ringCrystalPct ?: 0f)}%",
            "Ring spectrum of ${body.nameEn}: water ${String.format("%.0f", prof?.ringWaterPct ?: 0f)}% · iron ${String.format("%.0f", prof?.ringIronPct ?: 0f)}% · crystals ${String.format("%.0f", prof?.ringCrystalPct ?: 0f)}%"
        )
    }

    /** (#532) Radio telescope: thermal comparison of binary vs single stars. */
    fun compareStarThermal(): String {
        val sys = currentSystem()
        val binary = sys.companionStar
        if (binary == null) {
            return Localization.text(
                language,
                "نجم مفرد: ${sys.tempKelvin}K — لا نجم مرافق; طيف حراري مسجّل",
                "Single star: ${sys.tempKelvin}K — no companion; thermal spectrum logged"
            )
        }
        player.credits += 420
        player.scienceCreditsEarned += 420
        return Localization.text(
            language,
            "مقارنة ثنائية: النجم الأساسي ${sys.tempKelvin}K مقابل المرافق ${binary.nameAr} — فرق حراري مسجّل (+420 CR)",
            "Binary comparison: primary ${sys.tempKelvin}K vs companion ${binary.nameEn} — thermal delta logged (+420 CR)"
        )
    }


    // =========================================================================
    // Section 12: Space Stations & Living Megastructures (551-600)
    // =========================================================================

    /** Master Section 12 tick: traffic, towers, cargo arms, emergencies, construction. */
    private fun updateSection12Stations(dt: Float, sys: StarSystem) {
        // (#554, #557) Docking countdown: the 90-second eviction timer keeps running.
        player.dockingSequence?.let { seq ->
            if (seq.secondsRemaining > 0f) seq.secondsRemaining = (seq.secondsRemaining - dt).coerceAtLeast(0f)
            if (seq.secondsRemaining <= 0f && !seq.clamped) {
                seq.evicted = true
                player.trafficFinesPaid += 320
                player.credits = (player.credits - 320).coerceAtLeast(0)
                player.dockingSequence = null
                dockingTrafficViolation = true
                showBanner(
                    Localization.text(
                        language,
                        "انتهت مهلة الإرساء (90 ث)! غرامة 320 CR — أعد طلب الإذن",
                        "Docking window expired (90 s)! 320 CR fine — request clearance again"
                    ),
                    3.2f
                )
            }
        }
        if (dockingTrafficViolation && player.dockingSequence != null) dockingTrafficViolation = false

        // (#570) Approach beacons pulse & cargo arms shuttle between wings.
        for (b in sys.approachBeacons) b.pulsePhase += dt * 2.4f
        for (arm in sys.cargoArms) {
            arm.travelFraction += dt * 0.12f * arm.direction
            if (arm.travelFraction > 1f) {
                arm.travelFraction = 1f
                arm.direction = -1
            } else if (arm.travelFraction < 0f) {
                arm.travelFraction = 0f
                arm.direction = 1
            }
            val base = sys.stations.firstOrNull { it.id == arm.stationId }?.pos ?: arm.pos
            arm.pos = base + Vec3d(arm.spanMeters * arm.travelFraction, 0.0, 0.0)
        }

        // (#571) Defence towers auto-track and fire on hostile ships.
        for (tower in sys.defenceTowers) {
            tower.cooldown = (tower.cooldown - dt).coerceAtLeast(0f)
            val hostile = sys.enemies.filter { it.alive && isHostileToPlayer(it) }
                .minByOrNull { it.pos.distanceSqTo(tower.pos) }
            tower.targetShipId = hostile?.id
            if (hostile != null && tower.cooldown <= 0f && hostile.pos.distanceTo(tower.pos) < 60_000.0) {
                tower.cooldown = 1.8f
                tower.shotsFired += 1
                hostile.shield = (hostile.shield - 22f).coerceAtLeast(0f)
                hostile.hp = (hostile.hp - 12f).coerceAtLeast(0f)
                particles.emitSparks((tower.pos - player.pos).toVec3(), 0.55f, 0.95f, 1.0f, 2)
            }
        }

        // (#573) Emergencies escalate while unattended.
        for (em in sys.emergencies) {
            if (em.resolved) continue
            em.timerSeconds = (em.timerSeconds - dt).coerceAtLeast(0f)
            em.heatLevelPct = (em.heatLevelPct + dt * 0.35f).coerceAtMost(100f)
            if (em.timerSeconds <= 0f && em.rescued < em.crewTrapped) {
                em.resolved = true
                showBanner(
                    Localization.text(
                        language,
                        "فشل إخلاء ${em.nameAr} — خسائر في الطاقم",
                        "Evacuation of ${em.nameEn} failed — crew lost"
                    ),
                    3.0f
                )
            }
        }

        // (#558, #593) Construction progresses with convoys arriving.
        for (p in sys.constructionProjects) {
            if (p.completed) continue
            p.progressPct = (p.progressPct + dt * 0.35f).coerceAtMost(100f)
            if (p.progressPct >= 100f) {
                p.progressPct = 0f
                if (p.stage < p.totalStages - 1) p.stage += 1 else p.completed = true
            }
        }

        // (#583) Accelerator rings cool down.
        for (r in sys.hyperlaneRings) r.cooldown = (r.cooldown - dt).coerceAtLeast(0f)

        // (#585) Von Neumann foundries replicate and process the belt.
        for (f in sys.vonNeumannFoundries) {
            f.processedTons += (dt * f.dronesActive * 0.4f).toInt()
            if (Random.nextFloat() < dt * 0.02f) f.dronesActive = (f.dronesActive + 1).coerceAtMost(400)
            f.partsStockpile = (f.partsStockpile + (dt * f.replicationRatePct).toInt()).coerceAtMost(9_999)
        }

        // (#590) Containment breach decay.
        for (c in sys.containmentFacilities) {
            if (c.breached) {
                c.outputPct = (c.outputPct - dt * 2.5f).coerceAtLeast(30f)
                if (player.pos.distanceTo(c.pos) < 200_000.0) {
                    player.heat = (player.heat + dt * 3f).coerceAtMost(155f)
                }
            }
        }

        // (#587) Solar mirror wing drift & glinting welds.
        for (w in sys.solarMirrorWings) {
            w.alignmentPct = (w.alignmentPct - dt * 0.12f).coerceAtLeast(20f)
            w.weldingGlintPct = (w.weldingGlintPct + dt * 4f) % 100f
        }

        // (#598) Race timer while a course is active.
        for (course in sys.raceCourses) {
            if (course.active) course.elapsedSeconds += dt
        }

        // (#599) Station population & lit windows react to the economy.
        for (pop in sys.stationPopulations) {
            val target = when (sys.econState) {
                SystemEconState.BOOM -> 88
                SystemEconState.LOCKDOWN -> 42
                else -> 68
            }
            pop.litWindowsPct += ((target - pop.litWindowsPct) * dt * 0.05f).toInt().let {
                if (it == 0 && pop.litWindowsPct != target) (if (target > pop.litWindowsPct) 1 else -1) else it
            }
            pop.litWindowsPct = pop.litWindowsPct.coerceIn(20, 100)
            pop.boomFactorPct = target - 68
        }

        // (#597) Precise mesh collision against station geometry.
        checkStationMeshCollision()?.let { msg ->
            showBanner(msg, 2.2f)
        }

        // (#569) Depot traffic churn.
        for (d in sys.fuelDepots) {
            if (Random.nextFloat() < dt * 0.03f) d.busyShips = (d.busyShips + 1).coerceAtMost(8)
        }
        // Keep the station telemetry log bounded.
        if (player.telemetryLog.size > 60) player.telemetryLog.removeAt(0)
    }

    fun nearestStationPublic(): SpaceStation? = nearestStation()

    private fun nearestStation(): SpaceStation? {
        val sys = currentSystem()
        return sys.stations.minByOrNull { it.pos.distanceSqTo(player.pos) }
    }

    /** (#552) Radio request for docking permission & pad assignment. */
    fun requestDockingPermission(): String {
        synchronized(stateLock) {
            val st = nearestStation()
                ?: return Localization.text(language, "لا محطة قريبة للاتصال", "No station in radio range")
            if (st.pos.distanceTo(player.pos) > st.dockRangeMeters * 6.0) {
                return Localization.text(language, "المحطة أبعد من نطاق الراديو", "Station is outside radio range")
            }
            val pads = currentSystem().stationPads[st.id] ?: mutableListOf()
            val pad = pads.filter { !it.occupied }.randomOrNull() ?: pads.randomOrNull()
                ?: LandingPad(1, "منصة هبوط #01", "Landing Pad #01", true)
            pad.occupied = true
            pad.assignedToPlayer = true
            player.assignedPadIndex = pad.index
            player.dockingRadioCalls += 1
            player.dockingSequence = DockingSequence(
                stationId = st.id,
                stationNameAr = st.nameAr,
                stationNameEn = st.nameEn,
                padIndex = pad.index,
                radioGranted = true,
                secondsRemaining = 90f
            )
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "برج المراقبة ${st.nameAr}: تم منح الإذن — المخصص لك ${pad.nameAr} (${pad.lightColorAr()})",
                "Traffic control ${st.nameEn}: clearance granted — assigned ${pad.nameEn} (${pad.lightColorEn()})"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#551, #553, #557) Fly through the mail slot and align with the rotating harness. */
    fun attemptMailSlotDocking(): String {
        synchronized(stateLock) {
            val st = nearestStation()
                ?: return Localization.text(language, "لا محطة قريبة", "No station nearby")
            val seq = player.dockingSequence
                ?: return requestDockingPermission()
            if (!seq.radioGranted) return requestDockingPermission()
            val dist = st.pos.distanceTo(player.pos)
            val slotRadius = st.radiusMeters * 1.05
            if (!st.hasMailSlot) {
                // (#596) Magnetic wing berthing instead of a mail slot.
                val wing = currentSystem().magneticDockWings.firstOrNull { it.pos.distanceTo(player.pos) < 20_000.0 }
                if (wing != null) {
                    wing.berthedShips = (wing.berthedShips + 1).coerceAtMost(wing.berths)
                    wing.bridgeAttached = true
                    player.clampAttached = true
                    player.mailslotEntries += 1
                    soundEngine?.playScanComplete()
                    val msg = Localization.text(
                        language,
                        "التحمت magnetically بجناح الإرساء: ${wing.berthedShips}/${wing.berths} رصيف مشغول، الجسر الهوائي مثبت",
                        "Magnetically berthed at the flexible wing: ${wing.berthedShips}/${wing.berths} berths, air bridge attached"
                    )
                    showBanner(msg, 3.2f)
                    return msg
                }
            }
            // (#551) Must physically thread the slot: within ~1.6 station radii and roughly aligned.
            val fwd = player.orientation.forwardDouble()
            val toStation = (st.pos - player.pos).normalized()
            val alignmentF = (toStation.dot(fwd)).toFloat()
            if (dist > slotRadius * 2.4) {
                return Localization.text(
                    language,
                    "اقترب من فتحة الإرساء (Mail Slot) — المسافة ${(dist / 1000).toInt()} كم",
                    "Approach the mail slot — ${(dist / 1000).toInt()} km out"
                )
            }
            if (alignmentF < 0.72f) {
                seq.alignedPct = (alignmentF * 100f).coerceIn(0f, 100f)
                return Localization.text(
                    language,
                    "حاذِ فتحة الإرساء! الزاوية الحالية ${(alignmentF * 100).toInt()}%",
                    "Align with the mail slot! Current alignment ${(alignmentF * 100).toInt()}%"
                )
            }
            // (#557) Match the station's rotation or get bounced with a fine.
            val spin = st.spinRpm * 6.2831853f / 60f
            val playerSpin = kotlin.math.abs(player.angularVel.z)
            val relSpinError = kotlin.math.abs(playerSpin - spin) / spin.coerceAtLeast(0.01f)
            seq.rotationMatchPct = ((1f - relSpinError) * 100f).coerceIn(0f, 100f)
            if (seq.rotationMatchPct < 55f) {
                // (#577) 90-second eviction timer + traffic fine.
                seq.secondsRemaining -= 6f
                seq.rollErrorDeg = relSpinError * 90f
                if (seq.secondsRemaining <= 0f || seq.evicted) {
                    seq.evicted = true
                    player.trafficFinesPaid += 320
                    player.credits = (player.credits - 320).coerceAtLeast(0)
                    player.dockingSequence = null
                    soundEngine?.playAlert()
                    return Localization.text(
                        language,
                        "تم إخلاؤك من المدخل! غرامة مرورية 320 CR — طابق دوران المحطة (${st.spinRpm} لفة/د)",
                        "Evicted from the slot! 320 CR traffic fine — match station spin (${st.spinRpm} rpm)"
                    )
                }
                return Localization.text(
                    language,
                    "طابق دوران المحطة! التطابق ${seq.rotationMatchPct.toInt()}% — المتبقي ${seq.secondsRemaining.toInt()} ث",
                    "Match station rotation! ${seq.rotationMatchPct.toInt()}% — ${seq.secondsRemaining.toInt()} s left"
                )
            }
            // (#554) Clamps engage, platform lowers to the sub-hangar.
            seq.clamped = true
            player.clampAttached = true
            player.harborAlignmentPct = 100f
            player.mailslotEntries += 1
            player.gravityMatchBest = kotlin.math.max(player.gravityMatchBest, seq.rotationMatchPct)
            player.lastDockingAt = totalTime
            player.dockingSequence = null
            soundEngine?.playScanComplete()
            gainXp(60)
            val arch = Localization.text(language, st.architecture.nameAr, st.architecture.nameEn)
            val msg = Localization.text(
                language,
                "دخلت فتحة الإرساء بنجاح! ${arch} — مخالب التثبيت أغلقت والمنصة تنزل للمصعد التحتي",
                "Mail slot transit complete! $arch — clamps engaged, platform descending to the sub-hangar lift"
            )
            showBanner(msg, 3.6f)
            return msg
        }
    }

    /** (#553) 3D hangar alignment guidance readout. */
    fun hangarAlignmentReport(): String {
        val seq = player.dockingSequence ?: return Localization.text(language, "لا تسلسل إرساء نشط", "No active docking sequence")
        val st = nearestStation()
        val rollErr = if (st != null) {
            val spin = st.spinRpm * 6.2831853f / 60f
            kotlin.math.abs(kotlin.math.abs(player.angularVel.z) - spin) * 57.2958f
        } else 0f
        return Localization.text(
            language,
            "إرشاد الحظيرة: محاذاة ${seq.alignedPct.toInt()}% · خطأ الدوران ${rollErr.toInt()}° · الدوران مطابق ${seq.rotationMatchPct.toInt()}%",
            "Hangar guidance: alignment ${seq.alignedPct.toInt()}% · roll error ${rollErr.toInt()}° · rotation ${seq.rotationMatchPct.toInt()}%"
        )
    }

    /** (#555) Holographic billboard warnings on arrival. */
    fun stationBillboard(): String {
        val st = nearestStation() ?: return Localization.text(language, "لا محطة قريبة", "No station nearby")
        val speedLimit = 250
        val law = Localization.text(language, currentSystem().lawLevel.nameAr, currentSystem().lawLevel.nameEn)
        return Localization.text(
            language,
            "إعلان هولوغرافي — مرحباً بك في ${st.nameAr}\nالحد الأقصى للسرعة: $speedLimit م/ث · مستوى القانون: $law\n${if (st.hasBlackMarket) "تحذير: أسواق سوداء مرصودة" else "تداول قانوني فقط"}",
            "Holographic billboard — welcome to ${st.nameEn}\nSpeed limit: $speedLimit m/s · Law level: $law\n${if (st.hasBlackMarket) "Warning: black markets detected" else "Legal trade only"}"
        )
    }

    /** (#556, #578, #579) Walk the station concourse: workshops, cafés, markets, observation deck. */
    fun walkStationConcourse(venue: String): String {
        synchronized(stateLock) {
            val st = nearestStation()
                ?: return Localization.text(language, "ارسُ أولاً لدخول المحطة", "Dock first to enter the station")
            if (st.pos.distanceTo(player.pos) > st.dockRangeMeters * 2.0) {
                return Localization.text(language, "اقترب من المحطة للمشي داخلها", "Get closer to the station to walk inside")
            }
            val concourse = player.concourseVisits.getOrPut(st.id) { StationConcourse(st.id) }
            player.stationWalkthroughActive = true
            val msg = when (venue) {
                "workshop" -> {
                    concourse.workshopVisited = true
                            Localization.text(language, "ورشة المحطة: فحص الهيكل وتعديل الوحدات مجاناً اليوم", "Station workshop: free hull inspection & module tuning")
                }
                "cafe" -> {
                    concourse.cafeVisited = true
                    concourse.creditsSpent += 45
                    player.credits = (player.credits - 45).coerceAtLeast(0)
                    player.heat = (player.heat - 18f).coerceAtLeast(0f)
                    Localization.text(language, "مقهى المحطة: قهوة ساخنة تبرّد المفاعل (-18 حرارة، -45 CR)", "Station café: hot coffee cools the reactor (-18 heat, -45 CR)")
                }
                "market" -> {
                    concourse.marketVisited = true
                    concourse.tradeBonusPct = 3f
                    Localization.text(language, "سوق المحطة الداخلي: +3% أفضلية سعرية على الصفقة القادمة", "Inner market: +3% price advantage on your next trade")
                }
                else -> {
                    concourse.observationDeckVisited = true
                    player.credits += 60
                    Localization.text(language, "نافذة المراقبة الزجاجية: إطلالة على السفن الهابطة والكوكب العملاق (+60 CR صور)", "Glass observation deck: landers and the giant planet in frame (+60 CR photos)")
                }
            }
            soundEngine?.playClick()
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#586) Resort casino: gamble for credits. */
    fun playStationCasino(bet: Int): String {
        synchronized(stateLock) {
            val st = nearestStation()
                ?: return Localization.text(language, "لا محطة قريبة", "No station nearby")
            if (!st.casinoAvailable) {
                return Localization.text(language, "لا كازينو في هذه المحطة", "No casino at this station")
            }
            val amount = bet.coerceIn(50, 5_000)
            if (player.credits < amount) {
                return Localization.text(language, "رصيد غير كافٍ للمقامرة", "Not enough credits to wager")
            }
            player.credits -= amount
            val win = Random.nextFloat() < 0.42f
            if (win) {
                val payout = (amount * (1.6f + Random.nextFloat() * 1.4f)).toInt()
                player.credits += payout
                showBanner(Localization.text(language, "فوز في الكازينو! +$payout CR", "Casino win! +$payout CR"), 2.8f)
                return Localization.text(language, "فوز! +$payout CR", "Win! +$payout CR")
            }
            return Localization.text(language, "خسارة الرهان (-$amount CR)", "Wager lost (-$amount CR)")
        }
    }

    /** (#558, #593) Deliver parts to the construction site to advance the project. */
    fun supplyConstructionProject(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val project = sys.constructionProjects.firstOrNull { !it.completed }
                ?: return Localization.text(language, "لا مشاريع بناء في هذا النظام", "No construction projects in this system")
            val parts = player.cargo[ResourceType.TITANIUM] ?: 0
            if (parts < 4) {
                return Localization.text(language, "تحتاج 4 أطنان تيتانيوم لتوريد الهيكل", "You need 4 t of titanium to supply the hull")
            }
            player.removeCargo(ResourceType.TITANIUM, 4)
            project.progressPct = (project.progressPct + 18f).coerceAtMost(100f)
            if (project.progressPct >= 100f) {
                project.progressPct = 0f
                project.stage += 1
                if (project.stage >= project.totalStages) {
                    project.completed = true
                    player.credits += 6_500
                    gainXp(240)
                    showBanner(
                        Localization.text(language, "اكتملت ${project.nameAr}! +6,500 CR", "${project.nameEn} completed! +6,500 CR"),
                        3.4f
                    )
                    return Localization.text(language, "اكتمل بناء المحطة: ${project.nameAr}", "Station construction finished: ${project.nameEn}")
                }
                showBanner(
                    Localization.text(
                        language,
                        "${project.nameAr}: المرحلة ${project.stage} — ${project.stageNameAr()}",
                        "${project.nameEn}: stage ${project.stage} — ${project.stageNameEn()}"
                    ),
                    3.0f
                )
            }
            player.credits += 420
            return Localization.text(
                language,
                "توريد قطع لـ ${project.nameAr}: ${project.progressPct.toInt()}% من المرحلة ${project.stage + 1} (+420 CR)",
                "Supplied parts to ${project.nameEn}: ${project.progressPct.toInt()}% of stage ${project.stage + 1} (+420 CR)"
            )
        }
    }

    /** (#559) Ride the space elevator from a planet's surface to the orbital station. */
    fun rideSpaceElevator(): String {
        synchronized(stateLock) {
            val system = currentSystem()
            val elevator = system.megastructures.firstOrNull {
                it.kind == MegastructureKind.SPACE_ELEVATOR && it.pos.distanceTo(player.pos) < 400_000.0
            } ?: return Localization.text(language, "لا مصعد فضائي في المدى", "No space elevator in range")
            if (player.credits < 260) {
                return Localization.text(language, "تذكرة المصعد 260 CR", "Elevator ticket costs 260 CR")
            }
            player.credits -= 260
            player.elevatorRides += 1
            player.megastructuresVisited.add(elevator.id)
            player.pos = elevator.pos + Vec3d(0.0, 2_200.0, 0.0)
            player.vel = Vec3d(0.0, 0.0, 0.0)
            soundEngine?.playScanComplete()
            gainXp(90)
            val msg = Localization.text(
                language,
                "صعدت كابل ${elevator.nameAr} بطول ${(elevator.altitudeMeters / 1000).toInt()} كم إلى المحطة المدارية",
                "Rode ${elevator.nameEn} — ${(elevator.altitudeMeters / 1000).toInt()} km of cable up to the orbital station"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#560, #561) Fly around / through a ring structure and log the transit. */
    fun transitOrbitalRing(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val ring = sys.megastructures.firstOrNull {
                (it.kind == MegastructureKind.ORBITAL_RING || it.kind == MegastructureKind.RINGWORLD) &&
                    it.pos.distanceTo(player.pos) < 3_500_000.0
            } ?: return Localization.text(language, "لا حلقة مدارية قريبة", "No orbital ring nearby")
            player.ringTransits += 1
            player.megastructuresVisited.add(ring.id)
            if (ring.kind == MegastructureKind.RINGWORLD) {
                // (#561) Confined atmosphere on the inner face.
                player.ringworldAtmosphereChecks += 1
                player.heat = (player.heat - 25f).coerceAtLeast(0f)
                player.shield = (player.shield + 40f).coerceAtMost(player.maxShield())
            }
            player.credits += 480
            gainXp(75)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "عبور ${ring.nameAr}: محيط ${(ring.radiusMeters / 1000).toInt()} كم · سكان ${ring.populationMillions} مليون (+480 CR)",
                "Transit of ${ring.nameEn}: ${(ring.radiusMeters / 1000).toInt()} km circumference · ${ring.populationMillions}M citizens (+480 CR)"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** (#562, #595) Salvage a capital-ship graveyard or split derelict station. */
    fun salvageGraveyard(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val site = sys.graveyards.filter { it.salvageProgressPct < 100f }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا مقبرة سفن قريبة", "No graveyard nearby")
            if (site.pos.distanceTo(player.pos) > site.radiusMeters * 6.0) {
                return Localization.text(language, "اقترب من المنطقة الميتة", "Approach the dead zone")
            }
            site.salvageProgressPct = (site.salvageProgressPct + 28f).coerceAtMost(100f)
            val scrap = 6 + Random.nextInt(10)
            val added = player.addCargo(ResourceType.WAR_SALVAGE, scrap)
            player.graveyardSalvageTons += added
            player.credits += 380
            soundEngine?.playMiningPulse()
            if (site.salvageProgressPct >= 100f && !site.recoveredData) {
                site.recoveredData = true
                player.credits += 2_400
                gainXp(210)
                showBanner(
                    Localization.text(
                        language,
                        "استُعيد سجل بيانات كامل من ${site.nameAr}! +2,400 CR",
                        "Full data record recovered from ${site.nameEn}! +2,400 CR"
                    ),
                    3.4f
                )
            }
            val lights = if (site.isSplitStation) Localization.text(language, "أضواء طوارئ ضعيفة تومض في الممرات", "weak emergency lights still flicker in the corridors") else ""
            return Localization.text(
                language,
                "${site.nameAr}: ${site.salvageProgressPct.toInt()}% مُسال +$added خردة $lights",
                "${site.nameEn}: ${site.salvageProgressPct.toInt()}% salvaged, +$added scrap $lights"
            )
        }
    }

    /** (#563) Polar research station above a compact object. */
    fun visitPolarResearchStation(): String {
        synchronized(stateLock) {
            val fac = currentSystem().containmentFacilities.firstOrNull { !it.isAntimatter }
                ?: return Localization.text(language, "لا محطة بحث قطبية هنا", "No polar research station here")
            if (fac.pos.distanceTo(player.pos) > 6_000_000.0) {
                return Localization.text(language, "المحطة القطبية بعيدة جداً", "The polar station is too far away")
            }
            player.credits += 960
            player.scienceCreditsEarned += 960
            player.megastructureScanCount += 1
            gainXp(120)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "محطة البحث القطبية: قياس نفاثات النجم عند ${fac.outputPct.toInt()}% طاقة (+960 CR علمي)",
                "Polar research station: stellar jet measurements at ${fac.outputPct.toInt()}% output (+960 science CR)"
            )
        }
    }

    /** (#564) Cloud city / upper-atmosphere refinery. */
    fun harvestCloudCity(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val cloud = sys.stations.firstOrNull { it.architecture == StationArchitecture.CLOUD_CITY }
                ?: return Localization.text(language, "لا مدينة سحابية في هذا النظام", "No cloud city in this system")
            if (cloud.pos.distanceTo(player.pos) > cloud.radiusMeters * 8.0) {
                return Localization.text(language, "اقترب من المدينة السحابية", "Approach the cloud city")
            }
            val gas = player.addCargo(ResourceType.HELIUM3, 3)
            player.gasScoopCount += gas
            player.credits += 540
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "منشأة التكرير السحابية ${cloud.nameAr}: +$gas هيليوم-3 و+540 CR",
                "Cloud refinery ${cloud.nameEn}: +$gas helium-3 & +540 CR"
            )
        }
    }

    /** (#565, #574) Orbital shipyard: watch hulls being welded, or drydock a giant. */
    fun useOrbitalShipyard(): String {
        synchronized(stateLock) {
            val yard = currentSystem().orbitalShipyards.firstOrNull()
                ?: return Localization.text(language, "لا حوض بناء سفن هنا", "No shipyard here")
            if (yard.pos.distanceTo(player.pos) > 90_000.0) {
                return Localization.text(language, "اقترب من حوض البناء", "Approach the shipyard")
            }
            yard.buildProgressPct = (yard.buildProgressPct + 14f)
            if (yard.buildProgressPct >= 100f) {
                val built = yard.hullUnderConstruction
                yard.hullUnderConstruction = ShipHullType.entries.filter { it.price > 0 }.randomOrNull()
                yard.buildProgressPct = 0f
                player.credits += 720
                gainXp(160)
                showBanner(
                    Localization.text(
                        language,
                        "سلّم حوض البناء هيكل ${built?.nameAr ?: "سفينة حربية"} إلى المدار (+720 CR)",
                        "Shipyard delivered a ${built?.nameEn ?: "warship"} hull to orbit (+720 CR)"
                    ),
                    3.2f
                )
            }
            // (#574) External drydock for hulls too large for a hangar.
            val drydockOk = player.totalMassTons() > 120.0
            return Localization.text(
                language,
                "حوض البناء: ${yard.slipways} مسلبة · تقدم ${yard.buildProgressPct.toInt()}% · " +
                    (if (drydockOk && yard.canDrydockGiants) "أرصفة إصلاح خارجية متاحة لهيكلك الضخم" else "إصلاح داخلي متاح"),
                "Shipyard: ${yard.slipways} slipways · ${yard.buildProgressPct.toInt()}% complete · " +
                    (if (drydockOk && yard.canDrydockGiants) "external drydock available for your heavy hull" else "internal repair available")
            )
        }
    }

    /** (#566) Approach a penal colony, clear the minefield and free prisoners. */
    fun liberatePenalColony(): String {
        synchronized(stateLock) {
            val colony = currentSystem().penalColonies.firstOrNull()
                ?: return Localization.text(language, "لا مستعمرة عقابية هنا", "No penal colony here")
            val dist = colony.pos.distanceTo(player.pos)
            if (dist > colony.minefieldRadiusMeters * 1.5) {
                return Localization.text(
                    language,
                    "حقل الألغام على بعد ${(dist / 1000).toInt()} كم — اقترب بحذر",
                    "Minefield at ${(dist / 1000).toInt()} km — approach carefully"
                )
            }
            if (dist < colony.minefieldRadiusMeters * 0.45) {
                val damage = 34f + Random.nextFloat() * 40f
                player.hull = (player.hull - damage).coerceAtLeast(1f)
                soundEngine?.playExplosion()
                return Localization.text(
                    language,
                    "انفجر لغم! ضرر ${damage.toInt()} للهيكل — اكتسح الحقل أولاً",
                    "Mine detonated! ${damage.toInt()} hull damage — sweep the field first"
                )
            }
            val freed = 4 + Random.nextInt(8)
            colony.liberatedPrisoners = (colony.liberatedPrisoners + freed).coerceAtMost(colony.prisonersHeld)
            player.prisonersLiberated += freed
            player.credits += 1_900
            adjustFactionRep(MajorFaction.TERRAN_ALLIANCE, 8, "تحرير أسرى", "Freed prisoners", silent = true)
            gainXp(240)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "حرّرت $freed سجيناً من ${colony.nameAr}! +1,900 CR و+8 سمعة",
                "Freed $freed prisoners from ${colony.nameEn}! +1,900 CR & +8 reputation"
            )
        }
    }

    /** (#567) Task the giant dish array to listen for signals. */
    fun tuneRadioDishArray(): String {
        synchronized(stateLock) {
            val array = currentSystem().radioArrays.firstOrNull()
                ?: return Localization.text(language, "لا مصفوفة أطباق هنا", "No dish array here")
            array.listening = true
            val found = Random.nextFloat() < 0.6f
            if (found) {
                array.lastSignalAr = "بث دوري عند ${(1_400 + Random.nextInt(900))} ميجاهرتز"
                array.lastSignalEn = "Periodic burst at ${(1_400 + Random.nextInt(900))} MHz"
                player.obsDishSignalsDecoded += 1
                player.credits += 760
                gainXp(90)
            }
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "${array.dishCount} طبقاً بأذرع ${(array.armLengthMeters / 1000).toInt()} كم: ${if (found) array.lastSignalAr else "لا إشارة جديدة"}",
                "${array.dishCount} dishes on ${(array.armLengthMeters / 1000).toInt()} km arms: ${if (found) array.lastSignalEn else "no new signal"}"
            )
        }
    }

    /** (#568) Dock inside a hollowed asteroid settlement's carved maw. */
    fun dockAtAsteroidSettlement(): String {
        synchronized(stateLock) {
            val settlement = currentSystem().asteroidSettlements.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا مستوطنة كويكبية قريبة", "No asteroid settlement nearby")
            if (settlement.pos.distanceTo(player.pos) > settlement.mawRadiusMeters * 12.0) {
                return Localization.text(language, "اقترب من فوهة المرسى المحفورة", "Approach the carved maw dock")
            }
            player.credits += 320
            player.concourseVisits.getOrPut(settlement.id) { StationConcourse(settlement.id) }.marketVisited = true
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "رسوت داخل ${settlement.nameAr} — ${settlement.populationThousands} ألف نسمة داخل الصخرة (+320 CR تجارة)",
                "Docked inside ${settlement.nameEn} — ${settlement.populationThousands}k residents inside the rock (+320 CR trade)"
            )
        }
    }

    /** (#569) Quick refuel at a floating depot (no hangar needed). */
    fun quickRefuelAtDepot(): String {
        synchronized(stateLock) {
            val depot = currentSystem().fuelDepots.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا مستودع وقود قريب", "No fuel depot nearby")
            if (depot.pos.distanceTo(player.pos) > 30_000.0) {
                return Localization.text(language, "اقترب من المستودع العائم", "Approach the floating depot")
            }
            val missing = (player.maxFuel - player.fuel).coerceAtLeast(0f)
            if (missing <= 0.5f) return Localization.text(language, "الخزان ممتلئ بالفعل", "Tanks are already full")
            val tons = kotlin.math.ceil(missing / 2.0).toInt().coerceAtMost(depot.fuelStockTons)
            val cost = tons * depot.pricePerTon
            if (player.credits < cost) return Localization.text(language, "تكلفة التزود $cost CR", "Refuel costs $cost CR")
            player.credits -= cost
            player.fuel = (player.fuel + tons * 2f).coerceAtMost(player.maxFuel)
            depot.fuelStockTons -= tons
            player.depotRefuels += 1
            soundEngine?.playClick()
            return Localization.text(
                language,
                "تزودت سريعاً من ${depot.nameAr}: +${tons * 2} وقود مقابل $cost CR (${depot.fuelStockTons} طن متبقٍ)",
                "Fast-refuelled at ${depot.nameEn}: +${tons * 2} fuel for $cost CR (${depot.fuelStockTons} t left)"
            )
        }
    }

    /** (#573) Station emergency: thermal mask + crew evacuation. */
    fun respondToStationEmergency(): String {
        synchronized(stateLock) {
            val em = currentSystem().emergencies.firstOrNull { !it.resolved }
                ?: return Localization.text(language, "لا حالة طوارئ نشطة", "No active emergency")
            if ((player.cargo[ResourceType.MED_SUPPLIES] ?: 0) <= 0 && player.credits < 900) {
                return Localization.text(
                    language,
                    "تحتاج مستلزمات طبية أو 900 CR لمعدات الحرارة",
                    "You need medical supplies or 900 CR for thermal gear"
                )
            }
            if ((player.cargo[ResourceType.MED_SUPPLIES] ?: 0) > 0) player.removeCargo(ResourceType.MED_SUPPLIES, 1)
            else player.credits -= 900
            val rescued = (2 + Random.nextInt(7)).coerceAtMost(em.crewTrapped - em.rescued)
            em.rescued += rescued
            em.heatLevelPct = (em.heatLevelPct - 38f).coerceAtLeast(0f)
            if (em.rescued >= em.crewTrapped) em.resolved = true
            player.stationEmergenciesResolved += if (em.resolved) 1 else 0
            player.credits += 1_450
            gainXp(160)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أُجلِي $rescued من الطاقم المحاصر (${em.rescued}/${em.crewTrapped}) — حرارة ${em.heatLevelPct.toInt()}% (+1,450 CR)",
                "Evacuated $rescued trapped crew (${em.rescued}/${em.crewTrapped}) — heat ${em.heatLevelPct.toInt()}% (+1,450 CR)"
            )
        }
    }

    /** (#580, #587) Align solar mirror wings & service the periodic lamps. */
    fun alignSolarMirrors(): String {
        synchronized(stateLock) {
            val wings = currentSystem().solarMirrorWings
            if (wings.isEmpty()) return Localization.text(language, "لا أجنحة مرايا شمسية هنا", "No solar mirror wings here")
            var aligned = 0
            for (w in wings) {
                if (w.alignmentPct < 99f) {
                    w.alignmentPct = (w.alignmentPct + 25f).coerceAtMost(100f)
                    w.lampsLit = true
                    aligned += 1
                }
            }
            player.solarWingAlignments += aligned
            player.stationLightsServiced += 1
            val span = wings.sumOf { it.spanMeters } / 1000.0
            val glint = wings.maxOf { it.weldingGlintPct }
            player.credits += aligned * 180
            return Localization.text(
                language,
                "محاذاة $aligned جناحاً مرآوياً (إجمالي ${span.toInt()} كم) — انعكاس اللحام ${glint.toInt()}% على الألواح",
                "Aligned $aligned mirror wings (${span.toInt()} km total) — welding glint ${glint.toInt()}% on the panels"
            )
        }
    }

    /** (#581) Biohazard lab: secure samples under strict containment. */
    fun secureBiohazardSamples(): String {
        synchronized(stateLock) {
            val lab = currentSystem().bioHazardLabs.firstOrNull()
                ?: return Localization.text(language, "لا مختبر حجر بيولوجي هنا", "No biohazard lab here")
            if (lab.pos.distanceTo(player.pos) > 400_000.0) {
                return Localization.text(language, "اقترب من مختبر الحجر على أطراف النظام", "Approach the rim quarantine lab")
            }
            lab.samplesSecured += 2
            player.bioLabSamplesSecured += 2
            player.credits += 1_260
            gainXp(150)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أمّنت عينتين خطيرتين في ${lab.nameAr} (احتواء ${lab.containmentPct.toInt()}%) +1,260 CR",
                "Secured two hazardous samples at ${lab.nameEn} (containment ${lab.containmentPct.toInt()}%) +1,260 CR"
            )
        }
    }

    /** (#582) Scan a planet-scale dead megalith for its geometric signals. */
    fun scanMegalith(): String {
        synchronized(stateLock) {
            val mega = currentSystem().megastructures.firstOrNull { it.kind == MegastructureKind.CATHEDRAL_HULK }
                ?: return Localization.text(language, "لا بناء أثري ميت هنا", "No dead megalith here")
            if (mega.pos.distanceTo(player.pos) > mega.radiusMeters * 4.0) {
                return Localization.text(language, "اقترب من البناء الأثري", "Approach the megalith")
            }
            mega.visited = true
            player.megastructuresVisited.add(mega.id)
            player.megastructureScanCount += 1
            player.alienLexiconWords += 2
            player.credits += 2_850
            gainXp(260)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "البناء الأثري بمقياس ${(mega.radiusMeters / 1000).toInt()} كم يصدر إشارات هندسية غامضة (+2,850 CR و+2 مفردات)",
                "The ${(mega.radiusMeters / 1000).toInt()} km megalith emits cryptic geometric signals (+2,850 CR & +2 lexicon)"
            )
        }
    }

    /** (#583) Accelerator ring launches the ship across the system. */
    fun useHyperlaneRing(): String {
        synchronized(stateLock) {
            val ring = currentSystem().hyperlaneRings.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا حلقة تسريع في هذا النظام", "No accelerator ring in this system")
            if (ring.pos.distanceTo(player.pos) > 24_000.0) {
                return Localization.text(language, "ادخل حلقة التسريع أولاً", "Enter the accelerator ring first")
            }
            if (ring.cooldown > 0f) {
                return Localization.text(language, "الحلقة في فترة تبريد (${ring.cooldown.toInt()} ث)", "Ring is cooling down (${ring.cooldown.toInt()} s)")
            }
            val dir = (ring.targetPos - ring.pos)
            val dist = dir.length().coerceAtLeast(1.0)
            player.pos = ring.targetPos
            player.vel = dir * (ring.boostSpeedMps / dist)
            ring.cooldown = 25f
            player.hyperlaneBoostCount += 1
            player.credits += 150
            soundEngine?.playMissile()
            gainXp(60)
            val msg = Localization.text(
                language,
                "قذفتك حلقة التسريع عبر النظام بسرعة ${(ring.boostSpeedMps / 1000).toInt()} كم/ث!",
                "Accelerator ring flung you across the system at ${(ring.boostSpeedMps / 1000).toInt()} km/s!"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }

    /** (#584) Raid a fortified pirate base hidden behind a dark moon. */
    fun raidPirateBase(): String {
        synchronized(stateLock) {
            val base = currentSystem().megastructures.firstOrNull {
                it.id.startsWith("pirate_base") && it.pos.distanceTo(player.pos) < 160_000.0
            } ?: return Localization.text(language, "لا قاعدة قراصنة في المدى", "No pirate base in range")
            val defense = 3 + Random.nextInt(5)
            if (player.shield < 200f) {
                return Localization.text(language, "دروعك ضعيفة جداً لاقتحام القاعدة", "Your shields are too weak to storm the base")
            }
            player.shield = (player.shield - defense * 42f).coerceAtLeast(0f)
            player.shieldRegenDelay = 3.5f
            player.pirateBasesRaided += 1
            player.credits += 3_400
            adjustFactionRep(MajorFaction.CORSAIR_CLANS, -12, "اقتحام قاعدة قراصنة", "Raided a pirate base", silent = true)
            gainXp(320)
            soundEngine?.playExplosion()
            return Localization.text(
                language,
                "اقتحمت ${base.nameAr} المحصنة! +3,400 CR (درعك فقد ${defense * 42} نقاط)",
                "Stormed the fortified ${base.nameEn}! +3,400 CR (shield lost ${defense * 42} pts)"
            )
        }
    }

    /** (#585) Trick a Von Neumann foundry into producing free parts. */
    fun harvestVonNeumannParts(): String {
        synchronized(stateLock) {
            val foundry = currentSystem().vonNeumannFoundries.firstOrNull()
                ?: return Localization.text(language, "لا مصنع ذاتي التكرار هنا", "No self-replicating foundry here")
            if (foundry.pos.distanceTo(player.pos) > 120_000.0) {
                return Localization.text(language, "اقترب من المصنع", "Approach the foundry")
            }
            val parts = 6 + Random.nextInt(14)
            foundry.partsStockpile = (foundry.partsStockpile - parts).coerceAtLeast(0)
            foundry.dronesActive += 1
            foundry.processedTons += 120
            player.foundryPartsCollected += parts
            player.playerStationParts += parts
            player.credits += 260
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "المصنع الذاتي أنتج $parts قطعة صناعية (${foundry.dronesActive} طائرة نشطة، ${foundry.processedTons} طن مُعالجة)",
                "The self-replicating foundry yielded $parts industrial parts (${foundry.dronesActive} drones, ${foundry.processedTons} t processed)"
            )
        }
    }

    /** (#588) Load fuel cells into a derelict generator to open its data vault. */
    fun restartDerelictGenerator(): String {
        synchronized(stateLock) {
            val gen = currentSystem().derelictGenerators.firstOrNull()
                ?: return Localization.text(language, "لا مولدات في حطام قريب", "No generators in a nearby derelict")
            if (gen.pos.distanceTo(player.pos) > 25_000.0) {
                return Localization.text(language, "اقترب من الحطام المهجور", "Approach the derelict")
            }
            if (gen.fuelCellsLoaded < gen.fuelCellsNeeded) {
                val have = player.cargo[ResourceType.FUSION_CELLS] ?: 0
                if (have > 0) {
                    val use = minOf(have, gen.fuelCellsNeeded - gen.fuelCellsLoaded)
                    player.removeCargo(ResourceType.FUSION_CELLS, use)
                    gen.fuelCellsLoaded += use
                } else if (player.credits >= 1_200) {
                    player.credits -= 1_200
                    gen.fuelCellsLoaded = gen.fuelCellsNeeded
                } else {
                    return Localization.text(
                        language,
                        "تحتاج ${gen.fuelCellsNeeded - gen.fuelCellsLoaded} خلايا وقود اندماجي (أو 1,200 CR)",
                        "Need ${gen.fuelCellsNeeded - gen.fuelCellsLoaded} fusion fuel cells (or 1,200 CR)"
                    )
                }
            }
            if (gen.fuelCellsLoaded >= gen.fuelCellsNeeded && !gen.powered) {
                gen.powered = true
                soundEngine?.playScanComplete()
            }
            if (gen.powered && !gen.vaultOpened) {
                gen.vaultOpened = true
                player.derelictVaultsOpened += 1
                player.credits += 4_100
                player.secondaryCurrency += 2
                gainXp(300)
                showBanner(
                    Localization.text(
                        language,
                        "أعاد المولد تشغيل الطاقة — انفتحت خزائن البيانات! +4,100 CR",
                        "Generator restarted — the data vaults opened! +4,100 CR"
                    ),
                    3.6f
                )
            }
            return Localization.text(
                language,
                "مولد الحطام: طاقة ${if (gen.powered) "مُعادة" else "مطفأة"} · خلايا ${gen.fuelCellsLoaded}/${gen.fuelCellsNeeded} · خزنة ${if (gen.vaultOpened) "مفتوحة" else "مغلقة"}",
                "Derelict generator: ${if (gen.powered) "restarted" else "dead"} · cells ${gen.fuelCellsLoaded}/${gen.fuelCellsNeeded} · vault ${if (gen.vaultOpened) "open" else "locked"}"
            )
        }
    }

    /** (#589) Maintenance wing supporting 12 simultaneous dockings. */
    fun requestMaintenanceWing(): String {
        synchronized(stateLock) {
            val wing = currentSystem().magneticDockWings.firstOrNull { it.berths >= 12 }
                ?: currentSystem().magneticDockWings.firstOrNull()
                ?: return Localization.text(language, "لا أجنحة صيانة هنا", "No maintenance wings here")
            val occupied = wing.berthedShips.coerceAtLeast(0)
            wing.berthedShips = (occupied + 1).coerceAtMost(wing.berths)
            player.hull = (player.hull + 60f).coerceAtMost(player.maxHull())
            soundEngine?.playClick()
            return Localization.text(
                language,
                "جناح صيانة يرسو ${wing.berths} مركبة في آن واحد (${wing.berthedShips} مشغولة) — أُصلح 60 نقطة هيكل",
                "Maintenance wing supports ${wing.berths} simultaneous dockings (${wing.berthedShips} busy) — 60 hull restored"
            )
        }
    }

    /** (#590) Antimatter plant containment — risky output boost. */
    fun serviceAntimatterPlant(): String {
        synchronized(stateLock) {
            val plant = currentSystem().containmentFacilities.firstOrNull { it.isAntimatter }
                ?: return Localization.text(language, "لا منشأة مادة مضادة هنا", "No antimatter plant here")
            if (plant.pos.distanceTo(player.pos) > 900_000.0) {
                return Localization.text(language, "اقترب من منشأة الاحتواء المغناطيسي", "Approach the magnetic containment plant")
            }
            val breachRisk = Random.nextFloat()
            if (breachRisk < 0.22f) {
                plant.breached = true
                player.hull = (player.hull - 45f).coerceAtLeast(1f)
                player.heat = (player.heat + 30f).coerceAtMost(155f)
                showBanner(
                    Localization.text(language, "اختراق في الحاوية المغناطيسية! ضرر هيكلي", "Magnetic containment breach! Hull damage"),
                    3.0f
                )
            }
            plant.outputPct = (plant.outputPct + 4f).coerceAtMost(120f)
            player.credits += 1_150
            player.secondaryCurrency += 1
            gainXp(140)
            return Localization.text(
                language,
                "منشأة المادة المضادة: إنتاج ${plant.outputPct.toInt()}% (توهج احتواء) +1,150 CR",
                "Antimatter plant: ${plant.outputPct.toInt()}% output (glowing containment) +1,150 CR"
            )
        }
    }

    /** (#591) Subspace relay: strengthen the map & remote market prices. */
    fun boostSubspaceRelay(): String {
        synchronized(stateLock) {
            val relay = currentSystem().subspaceRelays.firstOrNull()
                ?: return Localization.text(language, "لا مكرر اتصالات هنا", "No subspace relay here")
            if (relay.pos.distanceTo(player.pos) > 200_000.0) {
                return Localization.text(language, "اقترب من برج المكرر", "Approach the relay tower")
            }
            relay.boosted = true
            for (st in currentSystem().stations) {
                st.marketMultipliers.entries.forEach { e -> e.setValue((e.value * 0.995f).coerceIn(0.5f, 2f)) }
            }
            player.credits += 380
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "مكرر تحت-فضائي مُقوّى: خريطة أوضح وأسعار ${relay.systemsLinked} أنظمة محدّثة (+380 CR)",
                "Subspace relay boosted: sharper map & live prices for ${relay.systemsLinked} systems (+380 CR)"
            )
        }
    }

    /** (#592) Sabotage mission: detonate spherical gas tanks. */
    fun sabotageGasTanks(): String {
        synchronized(stateLock) {
            val farm = currentSystem().gasTankFarms.firstOrNull()
                ?: return Localization.text(language, "لا مستودع خزانات غاز هنا", "No gas tank farm here")
            if (farm.pos.distanceTo(player.pos) > farm.blastRadiusMeters * 3.0) {
                return Localization.text(language, "اقترب من الخزانات الكروية", "Approach the spherical tanks")
            }
            if (farm.exploded()) return Localization.text(language, "كل الخزانات دُمّرت بالفعل", "All tanks are already destroyed")
            farm.destroyedTanks = (farm.destroyedTanks + 1).coerceAtMost(farm.tankCount)
            player.gasTanksDestroyed += 1
            player.credits += 1_050
            player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
            soundEngine?.playExplosion()
            val exploded = farm.exploded()
            if (exploded) {
                player.credits += 2_200
                showBanner(
                    Localization.text(language, "انفجار متسلسل! المستودع بكامله دُمّر (+2,200 CR)", "Chain detonation! The whole farm is gone (+2,200 CR)"),
                    3.4f
                )
            }
            return Localization.text(
                language,
                "خزانات ${farm.nameAr}: ${farm.destroyedTanks}/${farm.tankCount} دُمّرت (نطاق الانفجار ${(farm.blastRadiusMeters / 1000).toInt()} كم)",
                "${farm.nameEn}: ${farm.destroyedTanks}/${farm.tankCount} tanks destroyed (blast radius ${(farm.blastRadiusMeters / 1000).toInt()} km)"
            )
        }
    }

    /** (#594) Player-built modular station: build each module in turn. */
    fun buildPlayerStationModule(kind: PlayerModuleKind): String {
        synchronized(stateLock) {
            if (player.stationModulePlans.isEmpty()) {
                for (k in PlayerModuleKind.entries) {
                    player.stationModulePlans.add(
                        PlayerStationModule(
                            id = "module_${k.name}",
                            kind = k,
                            nameAr = k.labelAr,
                            nameEn = k.labelEn,
                            costCredits = when (k) {
                                PlayerModuleKind.DOCKING_PAD -> 12_000
                                PlayerModuleKind.REFINERY -> 18_000
                                PlayerModuleKind.WORKSHOP -> 15_000
                                PlayerModuleKind.DEFENCE_TURRET -> 9_000
                                PlayerModuleKind.HABITAT -> 11_000
                                PlayerModuleKind.SOLAR_ARRAY -> 7_500
                            },
                            costParts = when (k) {
                                PlayerModuleKind.DOCKING_PAD -> 40
                                PlayerModuleKind.REFINERY -> 60
                                PlayerModuleKind.WORKSHOP -> 50
                                PlayerModuleKind.DEFENCE_TURRET -> 30
                                PlayerModuleKind.HABITAT -> 35
                                PlayerModuleKind.SOLAR_ARRAY -> 25
                            }
                        )
                    )
                }
            }
            val module = player.stationModulePlans.firstOrNull { it.kind == kind }
                ?: return Localization.text(language, "وحدة غير معروفة", "Unknown module")
            if (module.built) return Localization.text(language, "${module.nameAr} مبنية بالفعل", "${module.nameEn} is already built")
            if (player.credits < module.costCredits) {
                return Localization.text(language, "تكلفة ${module.nameAr}: ${module.costCredits} CR", "${module.nameEn} costs ${module.costCredits} CR")
            }
            if (player.playerStationParts < module.costParts) {
                return Localization.text(
                    language,
                    "تحتاج ${module.costParts} قطعة صناعية (لديك ${player.playerStationParts})",
                    "Need ${module.costParts} industrial parts (you have ${player.playerStationParts})"
                )
            }
            player.credits -= module.costCredits
            player.playerStationParts -= module.costParts
            module.built = true
            player.playerStationBuilt = player.stationModulePlans.all { it.built }
            soundEngine?.playScanComplete()
            gainXp(180)
            val builtCount = player.stationModulePlans.count { it.built }
            return Localization.text(
                language,
                "أُضيفت ${module.nameAr} إلى ${player.playerStationName} ($builtCount/${player.stationModulePlans.size} وحدات)",
                "Added ${module.nameEn} to ${player.playerStationName} ($builtCount/${player.stationModulePlans.size} modules)"
            )
        }
    }

    /** (#597) Mesh collider contact with station geometry. */
    fun checkStationMeshCollision(): String? {
        val sys = currentSystem()
        for (st in sys.stations) {
            val d = st.pos.distanceTo(player.pos)
            if (d < st.radiusMeters * 0.98 && player.vel.length() > 30.0) {
                player.meshCollisions += 1
                player.hull = (player.hull - 18f).coerceAtLeast(1f)
                player.vel = (player.pos - st.pos).normalized() * 25.0
                soundEngine?.playExplosion()
                return Localization.text(
                    language,
                    "اصطدام دقيق بهيكل المحطة (Mesh Collider)! -18 هيكل",
                    "Precise mesh-collider impact with the station hull! -18 hull"
                )
            }
        }
        return null
    }

    /** (#598) Ring-racing skill course around the station. */
    fun runStationRace(): String {
        synchronized(stateLock) {
            val course = currentSystem().raceCourses.firstOrNull()
                ?: return Localization.text(language, "لا مسار سباق هنا", "No race course here")
            if (!course.active) {
                course.active = true
                course.gatesPassed = 0
                course.elapsedSeconds = 0f
                soundEngine?.playClick()
                val msg = Localization.text(
                    language,
                    "بدأ سباق الحلقات! مرّ عبر ${course.gateCount} بوابة بأسرع وقت",
                    "Ring sprint started! Thread all ${course.gateCount} gates as fast as possible"
                )
                showBanner(msg, 2.6f)
                return msg
            }
            course.gatesPassed += 1
            if (course.gatesPassed >= course.gateCount) {
                course.active = false
                val best = player.raceBestTimes[course.id] ?: Float.MAX_VALUE
                val newBest = course.elapsedSeconds < best
                if (newBest) player.raceBestTimes[course.id] = course.elapsedSeconds
                player.raceRunsCompleted += 1
                val reward = 1_600
                player.credits += reward
                gainXp(210)
                soundEngine?.playScanComplete()
                val msg = Localization.text(
                    language,
                    "أنهيت ${course.nameAr} في ${String.format("%.1f", course.elapsedSeconds)} ث${if (newBest) " — رقم قياسي جديد!" else ""} (+$reward CR)",
                    "Finished ${course.nameEn} in ${String.format("%.1f", course.elapsedSeconds)} s${if (newBest) " — new best!" else ""} (+$reward CR)"
                )
                showBanner(msg, 3.4f)
                return msg
            }
            return Localization.text(
                language,
                "بوابة ${course.gatesPassed}/${course.gateCount} في ${String.format("%.1f", course.elapsedSeconds)} ث",
                "Gate ${course.gatesPassed}/${course.gateCount} at ${String.format("%.1f", course.elapsedSeconds)} s"
            )
        }
    }

    /** (#600) Paid recovery tug hauls your stranded ship back to station. */
    fun callRecoveryTug(): String {
        synchronized(stateLock) {
            val st = nearestStation()
                ?: return Localization.text(language, "لا محطة لاستدعاء القطر", "No station to call a tug from")
            val cost = 850 + (player.hullType.dryMassTons * 4).toInt()
            if (player.credits < cost) {
                return Localization.text(language, "خدمة القطر تكلف $cost CR", "The recovery tug costs $cost CR")
            }
            player.credits -= cost
            player.rescueCreditsPaid += cost
            player.tugDispatches += 1
            player.pos = st.pos + Vec3d(0.0, 0.0, st.radiusMeters * 2.0)
            player.vel = Vec3d.ZERO
            player.hull = (player.hull + 40f).coerceAtMost(player.maxHull())
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "طائرة الاسترداد سحبت سفينتك إلى ${st.nameAr} مقابل $cost CR (+40 هيكل)",
                "The recovery tug hauled you to ${st.nameEn} for $cost CR (+40 hull)"
            )
            showBanner(msg, 3.2f)
            return msg
        }
    }

    /** (#599) Live population & lit-window statistics for the nearest station. */
    fun stationPopulationReport(): String {
        val st = nearestStation() ?: return Localization.text(language, "لا محطة قريبة", "No station nearby")
        val pop = currentSystem().stationPopulations.firstOrNull { it.stationId == st.id }
            ?: return Localization.text(language, "لا بيانات سكان", "No population data")
        val trend = when {
            pop.boomFactorPct > 0 -> Localization.text(language, "ازدهار", "boom")
            pop.boomFactorPct < 0 -> Localization.text(language, "ركود", "recession")
            else -> Localization.text(language, "مستقر", "stable")
        }
        return Localization.text(
            language,
            "${st.nameAr}: ${pop.populationThousands} ألف نسمة · نوافذ مضاءة ${pop.litWindowsPct}% · الاقتصاد: $trend",
            "${st.nameEn}: ${pop.populationThousands}k residents · ${pop.litWindowsPct}% windows lit · economy: $trend"
        )
    }

    // =========================================================================
    // Section 13: Navigation AI & Living Space Traffic (601-650)
    // =========================================================================

    /** Master Section 13 tick: living traffic, wakes, chatter, incidents & AI skill. */
    private fun updateSection13Traffic(dt: Float, sys: StarSystem) {
        val st = sys.stations.firstOrNull()
        val anchorBase = st?.pos ?: Vec3d.ZERO
        // (#644) Orbital lanes shift from day to night around inhabited worlds.
        sys.orbitalLaneDayHour = (sys.orbitalLaneDayHour + dt * 0.05f) % 24f
        val isNight = sys.orbitalLaneDayHour < 6f || sys.orbitalLaneDayHour > 19f

        // (#632) Faction colours follow the controlling power of the system.
        for (v in sys.trafficVessels) {
            if (v.role == CivilianVesselRole.MILITARY_CONVOY || v.role == CivilianVesselRole.SYSTEM_AUTHORITY) continue
            if (v.role == CivilianVesselRole.PIRATE_DECOY || v.role == CivilianVesselRole.SMUGGLER) continue
            v.factionColor = sys.controllingFaction
        }

        // (#601, #602, #625) Cruise each vessel around its anchor with speed matching.
        var speedSum = 0f
        var active = 0
        for (v in sys.trafficVessels) {
            v.phase += dt * (v.speedMps / v.routeRadiusMeters.coerceAtLeast(1.0)).toFloat()
            val radius = v.routeRadiusMeters
            val nightFactor = if (isNight) 0.75 else 1.0
            var target = v.routeAnchor + Vec3d(
                cos(v.phase.toDouble()) * radius * nightFactor,
                600.0 + sin(v.phase.toDouble() * 0.7) * 900.0,
                sin(v.phase.toDouble()) * radius
            )
            // (#621) Fleeing vessels sprint toward the gate.
            if (v.fleeing) {
                val gate = sys.warpGates.firstOrNull()?.pos ?: anchorBase
                target = gate
            }
            val delta = target - v.pos
            val dist = delta.length()
            val desired = if (dist > 1.0) delta * (v.speedMps / dist) else Vec3d.ZERO
            // (#625) Escorts lock their speed precisely to the player's.
            if (v.escortSpeedLock) {
                val pv = player.vel.length().coerceAtLeast(80.0)
                v.vel = player.vel.normalized() * pv
            } else {
                v.vel = v.vel + (desired - v.vel) * (dt * 1.4f).coerceIn(0.05f, 1f).toDouble()
            }
            v.pos = v.pos + v.vel * dt.toDouble()
            // (#616) Simple obstacle avoidance around asteroids and stations.
            for (rock in sys.asteroids) {
                val away = v.pos - rock.pos
                val d = away.length()
                val clearance = rock.radiusMeters * 2.4 + 2_400.0
                if (d < clearance && d > 1.0) {
                    v.pos = rock.pos + away.normalized() * clearance
                    v.vel = v.vel + away.normalized() * (v.speedMps * 0.35)
                }
            }
            if (st != null) {
                val away = v.pos - st.pos
                val d = away.length()
                if (d < st.radiusMeters * 1.6 && d > 1.0) {
                    v.pos = st.pos + away.normalized() * (st.radiusMeters * 1.6)
                }
            }
            // (#628, #638) Stealth contacts vanish once their sensor window closes.
            if (v.role == CivilianVesselRole.SMUGGLER && v.fleeing) {
                v.jumpChargePct = (v.jumpChargePct + dt * 22f).coerceAtMost(100f)
                if (v.jumpChargePct >= 100f) {
                    sys.wakeClouds.add(
                        WakeCloud(
                            id = "wake_${v.id}_${sys.wakeClouds.size}",
                            pos = v.pos,
                            ownerNameAr = v.nameAr,
                            ownerNameEn = v.nameEn,
                            isHighWake = true,
                            lifeSeconds = 36f
                        )
                    )
                    v.pos = anchorBase + Vec3d(60_000.0, 0.0, 0.0)
                    v.fleeing = false
                    v.jumpChargePct = 0f
                }
            }
            speedSum += v.vel.length().toFloat()
            active += 1
            // (#650) Meeting a new vessel records it in the log.
            if (v.pos.distanceTo(player.pos) < 45_000.0 && !v.scannedByPlayer) {
                if (player.trafficLogEntries.none { it.vesselId == v.id }) logShipEncounter(v)
            }
        }

        // (#618) Wake clouds decay over time.
        for (w in sys.wakeClouds) w.lifeSeconds = (w.lifeSeconds - dt).coerceAtLeast(0f)
        sys.wakeClouds.removeAll { it.lifeSeconds <= 0f }

        // (#612) Chatter fades out of the panel.
        for (c in sys.radioChatters) c.lifeSeconds = (c.lifeSeconds - dt).coerceAtLeast(0f)
        sys.radioChatters.removeAll { it.lifeSeconds <= 0f }

        // (#611) Spontaneous incidents spawn and resolve.
        if (sys.trafficIncidents.none { !it.resolved } && Random.nextFloat() < dt * 0.02f && sys.dangerLevel >= 2) {
            val kinds = listOf(
                Triple("مناوشة بين الشرطة والقراصنة", "Police vs pirate skirmish", 0),
                Triple("اصطدام سفينتي شحن", "Freighter collision", 1),
                Triple("سفينة مدنية مشتعلة", "Burning civilian ship", 2)
            )
            val k = kinds.random()
            sys.trafficIncidents.add(
                TrafficIncident(
                    id = "incident_${sys.id}_${sys.trafficIncidents.size}",
                    kindAr = k.first,
                    kindEn = k.second,
                    pos = anchorBase + Vec3d(38_000.0, 1_200.0, -24_000.0),
                    durationSeconds = 55f
                )
            )
            pushChatter("مراقبة الحركة", "Traffic Control", k.first + " — كل السفن في المنطقة، احذروا.", k.second + " — all ships in the area, caution.", 2)
            sys.lootDebrisCount += 2
        }
        for (inc in sys.trafficIncidents) {
            if (inc.resolved) continue
            inc.elapsed += dt
            if (inc.elapsed >= inc.durationSeconds) {
                inc.resolved = true
                if (!inc.lootDropped) sys.lootDebrisCount += 1
            }
        }

        // (#605, #641) Rival hunters steal loot you are too slow to grab.
        if (sys.lootDebrisCount > 0 && Random.nextFloat() < dt * 0.05f) {
            val rival = sys.trafficVessels.firstOrNull { it.role == CivilianVesselRole.RIVAL_BOUNTY_HUNTER }
            if (rival != null) {
                sys.lootDebrisCount -= 1
                pushChatter(rival.nameAr, rival.nameEn, "الغنائم لي! ابحث عن حطام آخر.", "That salvage is mine! Find your own.", 1)
            }
        }

        // (#637, #628, #638) Ghost contacts count down then vanish or persist.
        for (g in sys.ghostContacts) {
            if (g.vanished) continue
            g.sensorTimeLeft = (g.sensorTimeLeft - dt).coerceAtLeast(0f)
            if (g.sensorTimeLeft <= 0f) g.vanished = true
        }

        // (#624) Gate queue grows with civilian density.
        sys.gateQueueTimer -= dt
        if (sys.gateQueueTimer <= 0f) {
            sys.gateQueueTimer = 9f + Random.nextFloat() * 12f
            sys.gateQueueSize = (sys.gateQueueSize + if (Random.nextFloat() < 0.55f) 1 else -1)
                .coerceIn(0, 6 + sys.dangerLevel)
        }

        // (#633) Celebration / funeral light processions.
        if (sys.fleetCelebrationActive) {
            sys.celebrationTimer = (sys.celebrationTimer + dt).coerceAtMost(240f)
            if (sys.celebrationTimer >= 240f) {
                sys.fleetCelebrationActive = false
                sys.celebrationTimer = 0f
            }
        }

        // (#646, #647) Apply AI skill scaling & boss escalation to live hostiles.
        val skill = sys.aiSkill
        for (e in sys.enemies) {
            if (!e.alive) continue
            if (e.isBoss) {
                val hpFrac = e.hp / e.maxHp.coerceAtLeast(1f)
                if (hpFrac < 0.45f && e.bossPhase < 2) {
                    e.bossPhase = 2
                    pushChatter(e.nameAr, e.nameEn, "كفى! سأمزقك بيدي!", "Enough! I'll tear you apart myself!", 3)
                    showBanner(
                        Localization.text(language, "الزعيم انتقل إلى استراتيجية المطاردة الشرسة!", "The boss switched to ferocious pursuit!"),
                        3.0f
                    )
                }
            }
            // (#615, #636) Team flanking & emergency boost are implicit in AI profile accuracy.
            if (e.aiState == EnemyAiState.ENGAGE && e.bossPhase > 1) {
                e.fireCooldown = (e.fireCooldown - dt * (skill.bossEscalationPct / 100f)).coerceAtLeast(0f)
            }
        }

        // (#648) Emergency reinforcements warp in during major battles.
        val hostilesAlive = sys.enemies.count { it.alive && isHostileToPlayer(it) }
        if (hostilesAlive in 1..2 && player.killStreak > 4 && Random.nextFloat() < dt * 0.02f) {
            pushChatter("بوابة القفز", "Jump Gate", "تعزيزات واردة عبر البوابة!", "Reinforcements incoming through the gate!", 3)
            showBanner(
                Localization.text(language, "تعزيزات معادية تقفز عبر البوابة!", "Hostile reinforcements jumping in!"),
                2.6f
            )
            player.killStreak = 1
        }

        // (#634) Wingman comments during fights and discoveries.
        if (player.wingmanTactics.focusTargetId != null && Random.nextFloat() < dt * 0.08f) {
            player.wingmanCommentsReceived += 1
            pushChatter(
                "رفيق الجناح", "Wingman",
                "أصبت الهدف! واصل الضغط!", "Target hit! Keep the pressure on!", 1
            )
        }
        // (#630) Bodyguard interception when shields collapse.
        if (player.wingmanTactics.bodyguardMode && player.shield <= 5f && Random.nextFloat() < dt * 0.5f) {
            player.wingmanTactics.interceptionsMade += 1
            player.wingmanInterceptions += 1
            player.shield = (player.shield + 30f).coerceAtMost(player.maxShield())
            pushChatter("رفيق الجناح", "Wingman", "أنا بينك وبينهم — أصلح دروعك!", "I'm between you and them — fix your shields!", 3)
        }

        // (#619) Police warn before treating stray shots as hostility.
        if (player.friendlyFireWarnings in 1..1 && player.notorietyLevel > 0 && Random.nextFloat() < dt * 0.02f) {
            pushChatter("سلطة النظام", "System Authority", "نيران صديقة! تحذير أول — أوقف النار.", "Friendly fire! First warning — cease fire.", 3)
        }

        // (#645) Civilian vessels warn about minefields in the lane.
        val minefieldNear = sys.penalColonies.any { it.pos.distanceTo(player.pos) < it.minefieldRadiusMeters * 4.0 }
        if (minefieldNear && Random.nextFloat() < dt * 0.03f) {
            pushChatter("سفينة مدنية", "Civilian Vessel", "احذر! حقل ألغام أمامك على هذا المسار.", "Careful! Minefield ahead on this lane.", 2)
        }

        sys.trafficFlow = TrafficFlowState(
            vesselsActive = active,
            vesselsDocked = st?.dockedShipsHere ?: 0,
            vesselsQueuedAtGate = sys.gateQueueSize,
            wakesActive = sys.wakeClouds.size,
            incidentsActive = sys.trafficIncidents.count { !it.resolved },
            chatterLines = sys.radioChatters.size,
            avgTrafficSpeedMps = if (active > 0) speedSum / active else 0f
        )
        player.aiSkillProfile = skill
    }

    /** Closest live civilian/NPC vessel to the player. */
    fun nearestTrafficVessel(): TrafficVessel? = currentSystem().trafficVessels
        .minByOrNull { it.pos.distanceSqTo(player.pos) }

    /** (#612) Push a live radio line into the comms panel. */
    private fun pushChatter(speakerAr: String, speakerEn: String, lineAr: String, lineEn: String, priority: Int = 1) {
        val sys = currentSystem()
        sys.radioChatters.add(
            RadioChatter(speakerAr, speakerEn, lineAr, lineEn, "GUARD", 14f, priority)
        )
        while (sys.radioChatters.size > 12) sys.radioChatters.removeAt(0)
    }

    /** (#650) Record a vessel in the interactive encounter log. */
    private fun logShipEncounter(v: TrafficVessel, scannedPct: Int = 0) {
        val existing = player.trafficLogEntries.firstOrNull { it.vesselId == v.id }
        val iff = iffFor(v)
        if (existing != null) {
            existing.timesSeen += 1
            existing.scannedPct = existing.scannedPct.coerceAtLeast(scannedPct)
            existing.iff = iff
        } else {
            player.trafficLogEntries.add(
                ShipLogEntry(
                    vesselId = v.id,
                    nameAr = v.nameAr,
                    nameEn = v.nameEn,
                    roleAr = v.role.nameAr,
                    roleEn = v.role.nameEn,
                    dayMet = player.campaignDay,
                    scannedPct = scannedPct,
                    iff = iff,
                    factionAr = v.factionColor.nameAr,
                    factionEn = v.factionColor.nameEn
                )
            )
            player.shipsMetTotal += 1
            if (player.trafficLogEntries.size > 260) player.trafficLogEntries.removeAt(0)
        }
    }

    /** (#639) Graduated IFF for any traffic vessel. */
    fun iffFor(v: TrafficVessel): IffStatus = when {
        v.hostileToPlayer -> if (v.role == CivilianVesselRole.PIRATE_DECOY || v.role == CivilianVesselRole.SMUGGLER)
            IffStatus.WANTED else IffStatus.HOSTILE
        v.role == CivilianVesselRole.SYSTEM_AUTHORITY || v.factionColor == currentSystem().controllingFaction ||
            v.role == CivilianVesselRole.MILITARY_CONVOY || v.role == CivilianVesselRole.MILITARY_ESCORT ->
            IffStatus.ALLIED
        else -> IffStatus.NEUTRAL
    }

    /** (#612, #650) Broadcast a live chatter line from the nearest vessel. */
    fun hailNearestVessel(): String {
        synchronized(stateLock) {
            val v = nearestTrafficVessel()
                ?: return Localization.text(language, "لا سفن مدنية في المدى", "No civilian traffic in range")
            val distKm = (v.pos.distanceTo(player.pos) / 1000.0).toInt()
            val lineAr: String
            val lineEn: String
            when (v.role) {
                CivilianVesselRole.HEAVY_FREIGHTER -> {
                    lineAr = "أبلغ المراقبة، الحمولة الثقيلة وصلت بأمان — ${v.cargoTons} طن."
                    lineEn = "Control, heavy load arrived safely — ${v.cargoTons} tons."
                }
                CivilianVesselRole.SYSTEM_AUTHORITY -> {
                    lineAr = "سلطة النظام: أرسل هويتك وكود التسجيل الآن."
                    lineEn = "System Authority: transmit your ID and registry now."
                }
                CivilianVesselRole.SMUGGLER -> {
                    lineAr = "…لا شيء هنا، لا شيء على الإطلاق. ابتعد."
                    lineEn = "…nothing here, nothing at all. Back off."
                }
                CivilianVesselRole.LUXURY_CRUISER -> {
                    lineAr = "مرحباً بكم على متن الرحلة السياحية حول العملاق الغازي."
                    lineEn = "Welcome aboard the gas-giant sightseeing cruise."
                }
                CivilianVesselRole.FUEL_RATTLER -> {
                    lineAr = "سفينة النجدة جاهزة — أرسل إشارة استغاثة إن نفد وقودك."
                    lineEn = "Fuel rat on standby — ping us if you run dry."
                }
                else -> {
                    lineAr = "هنا ${v.nameAr}، نمرّ عبر الممر المداري ${distKm} كم عنك."
                    lineEn = "This is ${v.nameEn}, crossing the orbital lane ${distKm} km out."
                }
            }
            pushChatter(v.nameAr, v.nameEn, lineAr, lineEn, 2)
            logShipEncounter(v, 25)
            player.trafficScanCount += 1
            player.trafficReputation += 1
            soundEngine?.playClick()
            return Localization.text(language, "${v.nameAr}: $lineAr", "${v.nameEn}: $lineEn")
        }
    }

    /** (#604, #621, #650) Deep-scan a vessel: manifest, IFF and bounty reveal. */
    fun scanTrafficVessel(): String {
        synchronized(stateLock) {
            val v = nearestTrafficVessel()
                ?: return Localization.text(language, "لا هدف للمسح", "Nothing to scan")
            val range = 28_000.0
            if (v.pos.distanceTo(player.pos) > range) {
                return Localization.text(language, "اقترب ضمن ${(range / 1000).toInt()} كم لمسح السفينة", "Close within ${(range / 1000).toInt()} km to scan")
            }
            v.scannedByPlayer = true
            v.scanned = true
            player.trafficScanCount += 1
            player.civilianScansMade += 1
            player.shipsScannedTotal += 1
            logShipEncounter(v, 100)
            soundEngine?.playScanComplete()
            val iff = iffFor(v)
            // (#621) Smugglers boost away the moment they are scanned.
            if (v.role == CivilianVesselRole.SMUGGLER) {
                v.fleeing = true
                v.speedMps *= 1.8
                player.smugglingShipsCaught += 1
                pushChatter(v.nameAr, v.nameEn, "لقد كشفتنا! زد السرعة إلى أقصاها!", "They scanned us! Full burn!", 3)
            }
            // (#620) Decoy pirates drop the disguise and open fire.
            if (v.role == CivilianVesselRole.PIRATE_DECOY) {
                v.hostileToPlayer = true
                pushChatter(v.nameAr, v.nameEn, "انتهى التمثيل — أطلق النار!", "Show's over — open fire!", 3)
                soundEngine?.playTargetLock()
            }
            gainXp(35)
            val cargoLine = v.cargoLoot?.let {
                Localization.text(language, "حمولة: ${it.nameAr} (${v.cargoTons} طن)", "cargo: ${it.nameEn} (${v.cargoTons} t)")
            } ?: Localization.text(language, "حمولة: —", "cargo: —")
            return Localization.text(
                language,
                "مسح ${v.nameAr} [${iff.nameAr}]\n${v.role.nameAr} · ${v.shipHullName} · ${v.speedMps.toInt()} م/ث\n$cargoLine",
                "Scanned ${v.nameEn} [${iff.nameEn}]\n${v.role.nameEn} · ${v.shipHullName} · ${v.speedMps.toInt()} m/s\n$cargoLine"
            )
        }
    }

    /** (#613) Draw weapons near traffic — they react immediately. */
    fun brandishWeaponsAtTraffic(): String {
        synchronized(stateLock) {
            val v = nearestTrafficVessel()
                ?: return Localization.text(language, "لا أحد قريب", "Nobody nearby")
            if (v.pos.distanceTo(player.pos) > 12_000.0) {
                return Localization.text(language, "اقترب أكثر قبل رفع السلاح", "Get closer before drawing weapons")
            }
            v.demandedHalt = true
            player.lightSignalsSent += 1
            soundEngine?.playTargetLock()
            if (v.role == CivilianVesselRole.SYSTEM_AUTHORITY) {
                player.friendlyFireWarnings += 1
                player.notorietyLevel = (player.notorietyLevel + 1).coerceAtMost(5)
                pushChatter(v.nameAr, v.nameEn, "اخفض أسلحتك وإلا أطلقنا النار!", "Lower your weapons or we open fire!", 3)
                return Localization.text(
                    language,
                    "الشرطة: «اخفض أسلحتك وإلا أطلقنا النار!» (تحذير ${player.friendlyFireWarnings}/2)",
                    "Police: \"Lower your weapons or we open fire!\" (warning ${player.friendlyFireWarnings}/2)"
                )
            }
            if (v.hostileToPlayer) {
                return Localization.text(language, "${v.nameAr} يستدير نحوك بسلاح مفرود", "${v.nameEn} turns toward you, weapons hot")
            }
            // (#614) Novice pirates panic and flee from a capital-class ship.
            if (v.role == CivilianVesselRole.SMUGGLER || v.role == CivilianVesselRole.PIRATE_DECOY) {
                v.fleeing = true
                return Localization.text(language, "${v.nameAr} يفر مذعوراً من سفينتك الضخمة", "${v.nameEn} flees in panic from your capital ship")
            }
            pushChatter(v.nameAr, v.nameEn, "ما هذا؟ ارفع سلاحك بعيداً!", "What's this? Keep your guns clear!", 2)
            return Localization.text(language, "${v.nameAr}: «ما هذا؟ ارفع سلاحك بعيداً!»", "${v.nameEn}: \"What's this? Keep your guns clear!\"")
        }
    }

    /** (#617, #618) Scan a wake cloud to learn where the ship jumped. */
    fun scanWakeCloud(): String {
        synchronized(stateLock) {
            val wake = currentSystem().wakeClouds.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا أثر قفز قريب", "No wake signature nearby")
            if (wake.pos.distanceTo(player.pos) > 20_000.0) {
                return Localization.text(language, "اقترب من سحابة أثر القفز", "Approach the wake cloud")
            }
            wake.scanned = true
            player.wakeScansMade += 1
            soundEngine?.playScanComplete()
            gainXp(25)
            return Localization.text(
                language,
                "أثر ${if (wake.isHighWake) "قفز عالٍ (High Wake)" else "قفز منخفض (Low Wake)"} لـ${wake.ownerNameAr} — يمكن تتبعه ${wake.lifeSeconds.toInt()} ثانية أخرى",
                "${if (wake.isHighWake) "High" else "Low"} wake of ${wake.ownerNameEn} — followable for ${wake.lifeSeconds.toInt()} s"
            )
        }
    }

    /** (#618) Follow a wake to jump along the same vector. */
    fun followWakeCloud(): String {
        synchronized(stateLock) {
            val wake = currentSystem().wakeClouds.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا أثر قفز قريب", "No wake signature nearby")
            if (!wake.followable) return Localization.text(language, "الأثر تلاشى", "The wake has dissipated")
            if (wake.pos.distanceTo(player.pos) > 20_000.0) {
                return Localization.text(language, "اقترب من الأثر أولاً", "Close in on the wake first")
            }
            player.wakesFollowed += 1
            val jump = wake.pos + Vec3d(2_400_000.0, 0.0, -1_600_000.0)
            player.pos = jump
            player.vel = (jump - wake.pos).normalized() * 4_200.0
            wake.followable = false
            soundEngine?.playWarp()
            gainXp(60)
            return Localization.text(
                language,
                "تبعت أثر ${wake.ownerNameAr} عبر القفز — انتقلت ${(2_400_000.0 / 1000).toInt()} كم على نفس المتجه",
                "Followed the wake of ${wake.ownerNameEn} — displaced ${(2_400_000.0 / 1000).toInt()} km along the same vector"
            )
        }
    }

    /** (#611) Traffic incidents: police vs pirate skirmishes you can join. */
    fun joinTrafficIncident(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val inc = sys.trafficIncidents.firstOrNull { !it.resolved }
                ?: return Localization.text(language, "لا حادث مروري نشط الآن", "No active traffic incident")
            if (inc.pos.distanceTo(player.pos) > inc.durationSeconds * 400.0 + 40_000.0) {
                return Localization.text(language, "اقترب من موقع الحادث", "Approach the incident")
            }
            inc.playerInvolved = true
            player.trafficIncidentsJoined += 1
            if (!inc.lootDropped) {
                inc.lootDropped = true
                val res = ResourceType.entries.random()
                val tons = player.addCargo(res, 12 + Random.nextInt(18))
                player.trafficLootCollected += tons
                player.credits += 780
                sys.lootDebrisCount += 1
                soundEngine?.playPickup()
                gainXp(95)
                return Localization.text(
                    language,
                    "تدخلت في ${inc.kindAr}! جمعت $tons طناً من ${res.nameAr} و780 CR",
                    "You joined ${inc.kindEn}! Salvaged $tons t of ${res.nameEn} and 780 CR"
                )
            }
            return Localization.text(language, "${inc.kindAr} — الغنائم جُمعت بالفعل", "${inc.kindEn} — loot already collected")
        }
    }

    /** (#641) Loot debris from destroyed civilian ships before rivals grab it. */
    fun collectTrafficDebris(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (sys.lootDebrisCount <= 0) {
                return Localization.text(language, "لا حطام قابل للسلب هنا", "No lootable debris here")
            }
            sys.lootDebrisCount -= 1
            val res = ResourceType.entries.random()
            val tons = player.addCargo(res, 8 + Random.nextInt(14))
            player.trafficLootCollected += tons
            player.credits += 320
            soundEngine?.playPickup()
            if (Random.nextFloat() < 0.3f) {
                pushChatter("لص فضاء", "Space Scavenger", "هذا الحطام لنا! ابتعد!", "That salvage is ours! Back off!", 2)
            }
            return Localization.text(
                language,
                "سحبت $tons طناً من ${res.nameAr} من حطام المعركة (+320 CR)",
                "Pulled $tons t of ${res.nameEn} from the battle debris (+320 CR)"
            )
        }
    }

    /** (#609) Cry for help when out of fuel — a Fuel Rat answers. */
    fun sendDistressSignal(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.distressSignalsSent += 1
            val rat = sys.trafficVessels.firstOrNull { it.role == CivilianVesselRole.FUEL_RATTLER }
            if (player.fuel > 18f) {
                val ratTxt = rat?.let { Localization.text(language, it.nameAr, it.nameEn) }
                    ?: Localization.text(language, "سفينة نجدة", "a rescue ship")
                pushChatter(ratTxt, rat?.nameEn ?: "Fuel Rat", "لا حاجة للاستغاثة، خزانك بخير.", "No distress needed, your tank is fine.", 1)
                return Localization.text(
                    language,
                    "$ratTxt يرد: خزانك بخير — لا حاجة للاستغاثة (تم تسجيل الإشارة)",
                    "$ratTxt answers: your tank is fine — distress logged"
                )
            }
            if (rat != null) {
                player.fuel = (player.fuel + 45f).coerceAtMost(player.maxFuel)
                player.trafficRescuesMade += 1
                player.credits = (player.credits - 240).coerceAtLeast(0)
                pushChatter(rat.nameAr, rat.nameEn, "استلمنا إشارتك، نرسل وقوداً الآن.", "Distress received, fuel en route.", 3)
                soundEngine?.playPickup()
                return Localization.text(
                    language,
                    "${rat.nameAr} استجابت! +45 وقود مقابل 240 CR",
                    "${rat.nameEn} responded! +45 fuel for 240 CR"
                )
            }
            pushChatter("المسعف المجري", "Galactic Rescue", "إشارتك بُثّت — أقرب سفينة نجدة على بعد نظامين.", "Signal relayed — nearest rat is two systems out.", 2)
            return Localization.text(language, "بُثّت إشارة الاستغاثة مجرياً", "Distress signal broadcast galaxy-wide")
        }
    }

    /** (#622) Thank a trader you just saved from pirates — reward parcel. */
    fun receiveTraderReward(): String {
        synchronized(stateLock) {
            val v = currentSystem().trafficVessels.firstOrNull {
                it.role == CivilianVesselRole.HEAVY_FREIGHTER && !it.hostileToPlayer &&
                    it.pos.distanceTo(player.pos) < 60_000.0
            } ?: return Localization.text(language, "لا تاجر قريب ليشكرك", "No trader nearby to thank you")
            player.credits += 1_450
            player.trafficReputation += 3
            val crate = ResourceType.entries.random()
            val tons = player.addCargo(crate, 9)
            pushChatter(v.nameAr, v.nameEn, "أنقذتنا! خذ هذه المكافأة، قبطان.", "You saved us! Take this reward, Commander.", 3)
            soundEngine?.playPickup()
            gainXp(110)
            return Localization.text(
                language,
                "${v.nameAr} ألقى لك طرد مكافأة: +1,450 CR و$tons طناً من ${crate.nameAr}",
                "${v.nameEn} jettisoned a reward parcel: +1,450 CR and $tons t of ${crate.nameEn}"
            )
        }
    }

    /** (#624) Gate queue: wait your turn to jump when traffic is dense. */
    fun requestGateClearance(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (sys.gateQueueSize <= 0) {
                return Localization.text(language, "لا ازدحام على البوابة — يمكنك العبور فوراً", "No gate congestion — you may jump immediately")
            }
            val wait = sys.gateQueueSize * 6
            player.gateQueueWaitSeconds += wait
            sys.gateQueueSize -= 1
            pushChatter("مراقبة البوابة", "Gate Control", "أنت رقم ${sys.gateQueueSize + 1} في الطابور، انتظر ${wait} ثانية.", "You are number ${sys.gateQueueSize + 1} in the queue, wait ${wait} s.", 2)
            return Localization.text(
                language,
                "طابور البوابة: انتظرت $wait ثانية ثم خُصّص لك دور العبور (${sys.gateQueueSize} سفينة أمامك)",
                "Gate queue: waited $wait s, jump slot granted (${sys.gateQueueSize} ships ahead)"
            )
        }
    }

    /** (#628, #638) Chase down a ghost/stealth contact before it jumps. */
    fun investigateGhostContact(): String {
        synchronized(stateLock) {
            val ghost = currentSystem().ghostContacts
                .filter { !it.vanished }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا إشارات خفية حالياً", "No ghost contacts right now")
            if (ghost.pos.distanceTo(player.pos) > 60_000.0) {
                return Localization.text(language, "الإشارة بعيدة — اقترب قبل أن تقفز", "Signal is distant — close in before it jumps")
            }
            ghost.scanned = true
            player.ghostContactsScanned += 1
            soundEngine?.playScanComplete()
            if (ghost.ghostKind == "ALIEN") {
                player.alienLexiconWords += 1
                pushChatter(ghost.nameAr, ghost.nameEn, "…نبرة غير معروفة… إحداثيات مسجلة…", "…unknown tone… coordinates logged…", 3)
            }
            ghost.vanished = true
            ghost.sensorTimeLeft = 0f
            gainXp(140)
            return Localization.text(
                language,
                "مسحت ${ghost.nameAr} قبل أن يقفز! سُجّل بصمة الطاقة (+1 مفردة فضائية)",
                "Scanned the ${ghost.nameEn} before it jumped! Energy signature logged"
            )
        }
    }

    /** (#635, #634) Order the wingman to focus your locked target. */
    fun focusWingmanOnTarget(): String {
        synchronized(stateLock) {
            val target = currentSystem().enemies
                .filter { it.alive && isHostileToPlayer(it) }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا هدف عدائي مقفل", "No hostile target locked")
            player.wingmanTactics.focusTargetId = target.id
            player.focusFireCommands += 1
            pushChatter("رفيق الجناح", "Wingman", "استلمت هدفك — ${target.nameAr} أولوية قصوى.", "Copy your target — ${target.nameEn} top priority.", 2)
            soundEngine?.playTargetLock()
            return Localization.text(
                language,
                "الرفيق يركّز نيرانه على ${target.nameAr} (أمر توجيه رقم ${player.focusFireCommands})",
                "Wingman is focusing fire on ${target.nameEn} (order #${player.focusFireCommands})"
            )
        }
    }

    /** (#630) Wingman bodyguard mode: interpose between you and the enemy. */
    fun orderWingmanBodyguard(): String {
        synchronized(stateLock) {
            player.wingmanTactics.bodyguardMode = !player.wingmanTactics.bodyguardMode
            val on = player.wingmanTactics.bodyguardMode
            val line = if (on) {
                Localization.text(language, "وضع الحماية مفعّل — سأقف بينك وبين العدو", "Bodyguard mode on — I'll take the hits for you")
            } else {
                Localization.text(language, "وضع الحماية مطفأ — عودة إلى التشكيل", "Bodyguard mode off — back to formation")
            }
            pushChatter("رفيق الجناح", "Wingman", line, line, 2)
            return line
        }
    }

    /** (#617) Emit a low-wake streak when boosting away, leaving a trail. */
    fun emitLowWake(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val pos = player.pos
            sys.wakeClouds.add(
                WakeCloud(
                    id = "wake_player_${sys.id}_${sys.wakeClouds.size}",
                    pos = pos,
                    ownerNameAr = "سفينتك",
                    ownerNameEn = "Your Ship",
                    isHighWake = player.vel.length() > 900.0,
                    lifeSeconds = 38f
                )
            )
            val v = nearestTrafficVessel()
            if (v != null) {
                logShipEncounter(v)
                if (v.role == CivilianVesselRole.RACING_SKIPPER) {
                    pushChatter(v.nameAr, v.nameEn, "خط جيد! أعد المحاولة على البوابة التالية.", "Nice line! Try the next gate.", 1)
                }
            }
            while (sys.wakeClouds.size > 24) sys.wakeClouds.removeAt(0)
            soundEngine?.playWarp()
            return Localization.text(
                language,
                "تركت أثر قفز ${if (player.vel.length() > 900.0) "عالٍ" else "منخفض"} خلفك (${sys.wakeClouds.size} أثر في النظام)",
                "You left a ${if (player.vel.length() > 900.0) "high" else "low"} wake behind (${sys.wakeClouds.size} wakes in system)"
            )
        }
    }

    /** (#649) Flash your ship's lights at nearby traffic. */
    fun flashShipLightsAtTraffic(): String {
        synchronized(stateLock) {
            val v = nearestTrafficVessel()
                ?: return Localization.text(language, "لا أحد ليرى الإشارة الضوئية", "Nobody to signal")
            player.lightSignalsSent += 1
            val wantsReply = v.role == CivilianVesselRole.PASSENGER_BUS || v.role == CivilianVesselRole.LUXURY_CRUISER
            if (wantsReply) {
                pushChatter(v.nameAr, v.nameEn, "رأينا إشارتك — نرد بوميضين.", "Saw your flash — replying with two blinks.", 1)
                return Localization.text(language, "${v.nameAr} يرد بوميضين ضوئيين", "${v.nameEn} answers with two blinks")
            }
            return Localization.text(language, "أرسلت إشارة ضوئية إلى ${v.nameAr}", "Flashed a light signal at ${v.nameEn}")
        }
    }

    // =========================================================================
    // Section 14: Story, Narrative & Branching Missions (651-700)
    // =========================================================================

    /** Master Section 14 tick: chapter pacing, contract timers, crisis & AI remarks. */
    private fun updateSection14Story(dt: Float, sys: StarSystem) {
        ensureSection14Story()

        // (#652, #696) Play out active cinematics along their camera path.
        val scene = sys.cinematics.firstOrNull { it.playing }
        if (scene != null) {
            scene.elapsed += dt
            if (scene.elapsed >= scene.durationSeconds) {
                scene.playing = false
                scene.played = true
                player.storyCinematicsPlayed += 1
            }
        }

        // (#666, #668, #669) Contract timers count down while accepted.
        for (c in player.storyContracts) {
            if (!c.accepted || c.completed || c.failed) continue
            if (c.timerTotalSeconds > 0f) {
                c.timerSeconds = (c.timerSeconds - dt).coerceAtLeast(0f)
                if (c.timerSeconds <= 0f) {
                    c.failed = true
                    showBanner(
                        Localization.text(
                            language,
                            "⏱ فشل ${c.titleAr} — انتهى الوقت",
                            "⏱ ${c.titleEn} failed — time expired"
                        ), 2.6f
                    )
                }
            }
            // (#666) Wave defense escalates when enemies are destroyed nearby.
            if (c.kind == StoryContractKind.WAVE_DEFENSE && c.waveIndex >= c.waveTotal && !c.completed) {
                c.progress = c.targetCount
                c.completed = true
                player.contractsCompletedTotal += 1
                player.credits += c.rewardCredits
                gainXp(c.rewardXp)
            }
        }

        // (#674) Crisis countdown and escalating pressure.
        val crisis = player.crisisState
        if (crisis.active) {
            crisis.progressPct = (crisis.factionsUnited.toFloat() / crisis.factionsNeeded * 100f).coerceIn(0f, 100f)
            crisis.daysRemaining = (crisis.daysRemaining - dt * 0.02f).toInt().coerceAtLeast(0)
            if (crisis.daysRemaining <= 0 && !crisis.resolved) {
                crisis.active = false
                crisis.resolved = true
                crisis.victory = false
                showBanner(
                    Localization.text(language, "انتهى وقت الأزمة — المجرة تدفع الثمن", "The crisis window closed — the galaxy pays the price"),
                    4.0f
                )
            }
        }

        // (#664) Encounters drift in and out as the player cruises.
        if (sys.storyEncounters.none { !it.resolved } && Random.nextFloat() < dt * 0.004f) {
            val anchor = player.pos + Vec3d(60_000.0, 1_500.0, -30_000.0)
            sys.storyEncounters.add(
                SpaceEncounter(
                    id = "enc_dyn_${sys.id}_${sys.storyEncounters.size}",
                    titleAr = "لقاء ديناميكي",
                    titleEn = "Dynamic Encounter",
                    descriptionAr = "إشارة استغاثة قصيرة على قناة الطوارئ…",
                    descriptionEn = "A short distress ping on the emergency channel…",
                    pos = anchor,
                    optionAr = listOf("ساعد", "تاجر", "غادر"),
                    optionEn = listOf("Help", "Trade", "Leave")
                )
            )
        }

        // (#684) The ship AI occasionally remarks on the situation.
        if (Random.nextFloat() < dt * 0.01f) {
            val ai = player.shipAi
            val hostileNear = sys.enemies.count { it.alive && isHostileToPlayer(it) }
            val remarkAr: String
            val remarkEn: String
            if (hostileNear > 0) {
                remarkAr = "أرى $hostileNear أهداف معادية — أستطيع تنسيق الدروع إن أردت."
                remarkEn = "I count $hostileNear hostile targets — I can coordinate shields if you wish."
            } else if (player.hull / player.maxHull() < 0.4f) {
                remarkAr = "الهيكل في حالة سيئة. أوصي بالرسو للإصلاح قبل أي قفز."
                remarkEn = "Hull integrity is poor. I recommend docking for repairs before jumping."
            } else {
                remarkAr = "كل شيء هادئ… وهذا يجعلني أشك."
                remarkEn = "Everything is quiet… which makes me suspicious."
            }
            ai.lastRemarkAr = remarkAr
            ai.lastRemarkEn = remarkEn
            if (ai.memories.size < 40) ai.memories.add(remarkEn)
        }

        // (#688) Casualty- and timing-based surprises tied to system state.
        if (player.killStreak >= 6 && Random.nextFloat() < dt * 0.01f) {
            player.ambushesSurvived += 1
            showBanner(
                Localization.text(
                    language,
                    "سلسلة انتصاراتك جلبت كميناً مضاداً!",
                    "Your kill streak drew a counter-ambush!"
                ), 2.8f
            )
            player.killStreak = 0
        }

        // (#698) Ancient key tracker hint when glyphs are complete.
        if (player.ancientKeys.glyphsDecoded >= player.ancientKeys.glyphsTotal &&
            !player.ancientKeys.gateCoordinatesKnown
        ) {
            player.ancientKeys.gateCoordinatesKnown = true
            showBanner(
                Localization.text(language, "اكتملت الرموز — إحداثيات البوابة معروفة!", "Glyphs complete — gate coordinates known!"),
                4.0f
            )
            addCaptainLog(
                "رموز مكتملة", "Glyphs Complete",
                "فككت كل رموز الحضارة القديمة، وأصبحت إحداثيات البوابة بين يديّ.",
                "I decoded all the ancient glyphs; the gate coordinates are mine."
            )
        }
    }

    /** Builds the 21-chapter campaign, companions and branching contracts once. */
    fun ensureSection14Story() {
        if (player.storyChapters.isNotEmpty()) return
        val defs = listOf(
            Triple("الحلم الأول", "First Dream", "تستيقظ في مدار الأرض على متن Vanguard وتحلم بصوت البوابة."),
            Triple("بوابة الأرض", "The Terran Gate", "بوابة قديمة تفتح فوق القمر وتترك موجات غريبة."),
            Triple("أثر البنّائين", "Makers' Trace", "شظايا معدنية بخطوط غير بشرية في حزام الكويكبات."),
            Triple("الرسالة المدفونة", "Buried Message", "إشارة مشفّرة تعيد بث إحداثيات سبعة أنظمة."),
            Triple("سوق الظلال", "Shadow Market", "وسيط يبيع خريطة بوابة مقابل صمتك."),
            Triple("الأسطول المفقود", "The Lost Fleet", "أسطول اختفى عند البوابة قبل قرن، وحطامه يتكلم."),
            Triple("حجر الوعي", "Stone of Mind", "نقش حجري يستجيب لوجودك ويتعلم اسمك."),
            Triple("مختبر الجليد", "Ice Laboratory", "محطة قطبية تحفظ جينات البنّائين في حجر بيولوجي."),
            Triple("صمت الفراغ", "Void Silence", "الفراغ القرمزي يبتلع كل إشارة إلا نبضك."),
            Triple("شاهد الحضارة", "Civilisation Witness", "متحف مداري يعرض ما سرقته الحملات السابقة."),
            Triple("الخائن الأول", "The First Traitor", "قائد بشري باع إحداثيات البوابة قبل ألف عام."),
            Triple("حلقة المادة المضادة", "Antimatter Ring", "حلقة عملاقة تعمل كقلب صناعي للبوابة."),
            Triple("كوكب المرايا", "Mirror World", "كوكب زجاجي يعكس سماءً ليست سماءنا."),
            Triple("أرشيف النبض", "Pulse Archive", "أرشيف راديوي يحوي أصوات سبع حضارات منقرضة."),
            Triple("الطريق إلى المركز", "Road to the Core", "ممر نجمي وحيد يفتح نحو قلب المجرة."),
            Triple("عرش الصمت", "Throne of Silence", "حارسة المجرة تجلس في المركز وتطلب قراراً."),
            Triple("اختبار النية", "Test of Intent", "البوابة تطلب قراراً: إغلاق أم فتح أبدي."),
            Triple("غزو من الخارج", "Invasion from Beyond", "شيء يطرق البوابة من الجهة الأخرى."),
            Triple("توحيد الفصائل", "Uniting the Factions", "اجمع خمسة فصائل حول طاولة واحدة."),
            Triple("القرار الأخير", "The Last Decision", "قرار واحد يرسم مصير المجرة."),
            Triple("فجر جديد", "A New Dawn", "تشرق المجرة على عهد جديد أو على رماد قديم.")
        )
        for ((i, d) in defs.withIndex()) {
            player.storyChapters.add(
                StoryChapter(
                    index = i,
                    id = "chapter_$i",
                    titleAr = "الفصل ${i + 1}: ${d.first}",
                    titleEn = "Chapter ${i + 1}: ${d.second}",
                    synopsisAr = d.third,
                    synopsisEn = d.second,
                    unlocked = i == 0,
                    rewardCredits = 900 + i * 260,
                    rewardXp = 180 + i * 25,
                    objectiveTarget = 1 + (i % 3),
                    objectiveAr = "أكمل ${1 + (i % 3)} مهام من مسار القصة",
                    objectiveEn = "Complete ${1 + (i % 3)} story contracts"
                )
            )
        }
        player.storyChapters[0].unlocked = true
        // (#654) Four permanent companions with personal questlines.
        if (player.companions.isEmpty()) {
            player.companions.addAll(
                listOf(
                    CompanionCharacter(
                        "comp_aria", "آريا فاسكيز", "Aria Vasquez", "ملاحة وفتح أبواب", "Navigator & Door-Cracker",
                        "طيّارة سابقة في أسطول الحدود فقدت شقيقتها عند البوابة الأولى.",
                        "Ex-frontier pilot who lost her sister at the first gate."
                    ),
                    CompanionCharacter(
                        "comp_kade", "كيد أوكورو", "Kade Okoro", "مهندس مفاعلات", "Reactor Engineer",
                        "أنقذ محطة كاملة من انصهار مفاعل، ويخاف من الفراغ المفتوح.",
                        "Saved a whole station from a meltdown; terrified of open space."
                    ),
                    CompanionCharacter(
                        "comp_nyx", "نيكس", "Nyx", "ذكاء اصطناعي هارب", "Rogue AI Construct",
                        "وعي اصطناعي تسلل من تجمع متمرد ويبحث عن هوية قانونية.",
                        "An AI consciousness escaped from the rogue collective."
                    ),
                    CompanionCharacter(
                        "comp_tariq", "الشيخ تاريك", "Elder Tariq", "لغوي حضارات", "Xeno-Linguist",
                        "آخر من يقرأ لغة البنّائين، يحمل ندبة على يدٍ ليست بشرية.",
                        "Last reader of the Gatebuilders' tongue."
                    )
                )
            )
        }
        // (#655-#699) Nineteen branching contracts across all tracks.
        if (player.storyContracts.isEmpty()) {
            for ((i, kind) in StoryContractKind.entries.withIndex()) {
                val timed = kind == StoryContractKind.TIME_CRITICAL_DELIVERY ||
                    kind == StoryContractKind.ASSASSINATION_TIMING ||
                    kind == StoryContractKind.EMERGENCY_EVACUATION ||
                    kind == StoryContractKind.CIVILIAN_ESCORT
                player.storyContracts.add(
                    StoryContract(
                        id = "contract_${kind.name}",
                        kind = kind,
                        titleAr = kind.nameAr,
                        titleEn = kind.nameEn,
                        briefAr = "عقد من مسار ${kind.trackAr} — اقرأ التفاصيل قبل القبول.",
                        briefEn = "A ${kind.trackEn} contract — read the brief before accepting.",
                        systemIndex = i % 7,
                        chapterIndex = i % 21,
                        chainStep = if (kind == StoryContractKind.CHAIN_INVESTIGATION) 1 else 0,
                        chainLength = if (kind == StoryContractKind.CHAIN_INVESTIGATION) 4 else 1,
                        timerTotalSeconds = if (timed) 420f else 0f,
                        timerSeconds = if (timed) 420f else 0f,
                        targetCount = 1 + (i % 3),
                        rewardCredits = 1_200 + i * 180,
                        rewardXp = 220 + i * 20,
                        rewardTitleAr = if (i % 5 == 0) "وسام ${kind.trackAr}" else "",
                        rewardTitleEn = if (i % 5 == 0) "${kind.trackEn} Insignia" else "",
                        requiresStealth = kind == StoryContractKind.STEALTH_RECON,
                        requiresNonLethal = kind == StoryContractKind.SABOTAGE_HACK ||
                            kind == StoryContractKind.STEALTH_RECON,
                        waveTotal = if (kind == StoryContractKind.WAVE_DEFENSE) 5 else 0
                    )
                )
            }
        }
        // (#670, #698) Cipher puzzles & ancient key tracker.
        if (player.cipherPuzzles.isEmpty()) {
            for (i in 0 until 3) {
                player.cipherPuzzles.add(
                    CipherPuzzle(
                        id = "cipher_vault_$i",
                        siteNameAr = "خزنة الحطام ${i + 1}",
                        siteNameEn = "Derelict Vault ${i + 1}",
                        sequence = listOf(1 + i, 3 - i + 1, 2 + i).map { it.coerceIn(1, 4) }
                    )
                )
            }
        }
        // (#693) Unique wandering merchant.
        if (player.uniqueMerchant == null) {
            player.uniqueMerchant = UniqueMerchant(
                id = "merchant_unique",
                nameAr = "التاجر الفريد «سليم»",
                nameEn = "The Unique Trader 'Saleem'",
                specialtyAr = "قطع أثرية وبوابات",
                specialtyEn = "Artifacts & Gate Parts",
                presentInSystemIndex = currentSystem().index,
                offerCredits = 4_200,
                offerItemAr = "مفتاح بوابة قديم",
                offerItemEn = "Ancient Gate Key"
            )
        }
        // (#689) Prologue cinematic.
        addCinematic(
            "cin_prologue",
            "الفصل التمهيدي: Vanguard",
            "Prologue: Vanguard",
            "استلمت سفينتك الأولى في حوض الأرض. البوابة تنتظر.",
            "You received your first ship at the Terran yard. The gate awaits."
        )
        // (#652) Core-reveal cinematic.
        addCinematic(
            "cin_core",
            "قلب المجرة",
            "Heart of the Galaxy",
            "البوابة تنفتح على Sagittarius A*… وشيء هناك يرد على ندائك.",
            "The gate opens onto Sagittarius A*… and something answers your call."
        )
        player.inboxMessages.addAll(currentSystem().inboxMessages)
        currentSystem().inboxMessages.clear()
    }

    /** (#652, #696) Register a cinematic scene with a camera path. */
    private fun addCinematic(id: String, titleAr: String, titleEn: String, narrAr: String, narrEn: String) {
        if (player.storyCinematicsPlayed < 0) return
        val sys = currentSystem()
        if (sys.cinematics.any { it.id == id }) return
        val base = player.pos
        sys.cinematics.add(
            CinematicScene(
                id = id,
                titleAr = titleAr,
                titleEn = titleEn,
                cameraPath = mutableListOf(
                    base + Vec3d(0.0, 2_000.0, 6_000.0),
                    base + Vec3d(3_000.0, 1_200.0, 2_000.0),
                    base + Vec3d(0.0, 600.0, -2_400.0)
                ),
                durationSeconds = 12f,
                narrationAr = narrAr,
                narrationEn = narrEn,
                voiceLineId = id
            )
        )
    }

    /** (#652) Play the next unplayed in-engine cutscene. */
    fun playCinematic(): String {
        synchronized(stateLock) {
            val scene = currentSystem().cinematics.firstOrNull { !it.played }
                ?: createFallbackCinematic()
                ?: return Localization.text(language, "لا مشاهد سينمائية متاحة الآن", "No cutscenes available")
            scene.playing = true
            scene.elapsed = 0f
            player.storyCinematicsPlayed += 1
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "▶ ${scene.titleAr}\n${scene.narrationAr}",
                "▶ ${scene.titleEn}\n${scene.narrationEn}"
            )
        }
    }

    private fun createFallbackCinematic(): CinematicScene? {
        val sys = currentSystem()
        if (sys.cinematics.size >= 6) return null
        val scene = CinematicScene(
            id = "cin_ambient_${sys.cinematics.size}",
            titleAr = "لقطة مدارية",
            titleEn = "Orbital Flyby",
            cameraPath = mutableListOf(player.pos + Vec3d(4_000.0, 800.0, 0.0)),
            durationSeconds = 8f,
            narrationAr = "الكاميرا تدور حول سفينتك وسط صمت النجم.",
            narrationEn = "The camera circles your ship in the silence of the star."
        )
        sys.cinematics.add(scene)
        return scene
    }

    /** (#651) Advance the active chapter objective. */
    fun advanceStoryChapter(amount: Int = 1): String {
        synchronized(stateLock) {
            ensureSection14Story()
            val chapter = player.storyChapters.firstOrNull { it.unlocked && !it.completed }
                ?: return Localization.text(language, "لا فصل نشط — أكمل القصة أولاً", "No active chapter")
            chapter.objectiveProgress = (chapter.objectiveProgress + amount).coerceAtMost(chapter.objectiveTarget)
            if (chapter.objectiveProgress < chapter.objectiveTarget) {
                return Localization.text(
                    language,
                    "${chapter.titleAr}: ${chapter.objectiveProgress}/${chapter.objectiveTarget}",
                    "${chapter.titleEn}: ${chapter.objectiveProgress}/${chapter.objectiveTarget}"
                )
            }
            chapter.completed = true
            player.storyChaptersCompleted += 1
            player.storyChapterIndex = chapter.index
            player.credits += chapter.rewardCredits
            gainXp(chapter.rewardXp)
            addCaptainLog(
                "فصل مكتمل", "Chapter Complete",
                "أكملت ${chapter.titleAr} وحصلت على ${chapter.rewardCredits} CR.",
                "Completed ${chapter.titleEn} for ${chapter.rewardCredits} CR."
            )
            player.storyChapters.getOrNull(chapter.index + 1)?.unlocked = true
            if (chapter.index >= 19) unlockEndlessIfReady()
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "✔ ${chapter.titleAr} مكتمل! +${chapter.rewardCredits} CR — الفصل التالي مفتوح",
                "✔ ${chapter.titleEn} complete! +${chapter.rewardCredits} CR — next chapter unlocked"
            )
        }
    }

    /** (#653, #683) Record a fateful moral decision and its consequences. */
    fun makeStoryDecision(decisionIndex: Int): String {
        synchronized(stateLock) {
            ensureSection14Story()
            val chapter = player.storyChapters.firstOrNull { it.unlocked && !it.completed } ?: player.storyChapters.first()
            val options = storyDecisionOptions(chapter.index)
            val choice = options.getOrNull(decisionIndex)
                ?: return Localization.text(language, "خيار غير صالح", "Invalid choice")
            val stored = choice.copy(dayTaken = player.campaignDay)
            player.storyDecisions.add(stored)
            stored.pathAlignment?.let {
                player.storyPath = it
                player.storyHonourPoints += if (it == StoryPath.NOTORIOUS_CORSAIR) -3 else 3
            }
            if (stored.reputationShift != 0) {
                adjustFactionRep(
                    MajorFaction.TERRAN_ALLIANCE, stored.reputationShift,
                    "قرار قصصي", "Story decision", silent = true
                )
            }
            if (stored.titleGrantedAr.isNotEmpty()) {
                player.storyTitlesEarned.add(stored.titleGrantedAr)
            }
            player.campaignSummary.decisionsMade = player.storyDecisions.size
            player.campaignSummary.pathChosen = player.storyPath
            addCaptainLog(
                "قرار مصيري", "Fateful Decision",
                "اخترت: ${choice.choiceAr} — ${choice.consequencesAr}",
                "Chose: ${choice.choiceEn} — ${choice.consequencesEn}"
            )
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "قرار مسجّل: ${choice.choiceAr}\n${choice.consequencesAr}",
                "Decision recorded: ${choice.choiceEn}\n${choice.consequencesEn}"
            )
        }
    }

    /** The three branching choices offered at a given chapter. */
    fun storyDecisionOptions(chapterIndex: Int): List<StoryDecision> {
        val moral = chapterIndex % 3
        return listOf(
            StoryDecision(
                id = "dec_${chapterIndex}_a",
                chapterIndex = chapterIndex,
                promptAr = "البوابة تنادي… فماذا تفعل؟",
                promptEn = "The gate calls… what do you do?",
                choiceAr = "افتح البوابة للجميع",
                choiceEn = "Open the gate for everyone",
                consequencesAr = "تزيد ثقة الفصائل لكنك تكشف المجرة لمخاطر مجهولة.",
                consequencesEn = "Faction trust rises, but unknown dangers reach the galaxy.",
                pathAlignment = StoryPath.INEXPERIENCED_EXPLORER,
                reputationShift = 8,
                titleGrantedAr = "حامل البوابة",
                titleGrantedEn = "Gatebearer"
            ),
            StoryDecision(
                id = "dec_${chapterIndex}_b",
                chapterIndex = chapterIndex,
                promptAr = "البيانات تساوي ثروة…",
                promptEn = "The data is worth a fortune…",
                choiceAr = "بِع الإحداثيات للوسيط",
                choiceEn = "Sell the coordinates to the broker",
                consequencesAr = "ثروة فورية وسمعة مسمومة مع تحالف الأرض.",
                consequencesEn = "Instant wealth and a poisoned reputation with the Alliance.",
                pathAlignment = StoryPath.NOTORIOUS_CORSAIR,
                reputationShift = -12,
                titleGrantedAr = "تاجر الأسرار",
                titleGrantedEn = "Dealer of Secrets"
            ),
            StoryDecision(
                id = "dec_${chapterIndex}_c",
                chapterIndex = chapterIndex,
                promptAr = "العلم أولاً…",
                promptEn = "Science first…",
                choiceAr = "أغلق البوابة وأدرسها",
                choiceEn = "Seal the gate and study it",
                consequencesAr = "تحصل على رموز قديمة لكن تفقد فرصة تجارية.",
                consequencesEn = "You gain ancient glyphs but lose a trade opportunity.",
                pathAlignment = StoryPath.SCIENTIST,
                reputationShift = 2,
                titleGrantedAr = "حارس المعرفة",
                titleGrantedEn = "Keeper of Knowledge"
            )
        )
    }

    /** (#655-#699) Accept a story contract from the board. */
    fun acceptStoryContract(id: String): String {
        synchronized(stateLock) {
            ensureSection14Story()
            val c = player.storyContracts.firstOrNull { it.id == id }
                ?: return Localization.text(language, "عقد غير موجود", "Contract not found")
            if (c.completed) return Localization.text(language, "العقد مكتمل بالفعل", "Contract already completed")
            c.accepted = true
            if (c.timerTotalSeconds > 0f && c.timerSeconds >= c.timerTotalSeconds) c.timerSeconds = c.timerTotalSeconds
            soundEngine?.playClick()
            return Localization.text(
                language,
                "قبول العقد: ${c.titleAr}\n${c.briefAr}",
                "Contract accepted: ${c.titleEn}\n${c.briefEn}"
            )
        }
    }

    /** Progress an accepted contract; completes and pays out when the target is met. */
    fun progressStoryContract(kind: StoryContractKind, amount: Int = 1): String {
        synchronized(stateLock) {
            ensureSection14Story()
            val c = player.storyContracts.firstOrNull { it.kind == kind && it.accepted && !it.completed && !it.failed }
                ?: return Localization.text(language, "لا عقد نشط من هذا النوع", "No active contract of that kind")
            if (c.timerTotalSeconds > 0f && c.timerSeconds <= 0f) {
                c.failed = true
                return Localization.text(language, "⏱ فشل ${c.titleAr} — انتهى الوقت", "⏱ ${c.titleEn} failed — time expired")
            }
            c.progress = (c.progress + amount).coerceAtMost(c.targetCount)
            if (c.kind == StoryContractKind.WAVE_DEFENSE) {
                c.waveIndex += 1
                player.waveDefenseWaves += 1
            }
            if (c.progress < c.targetCount) {
                return Localization.text(
                    language,
                    "${c.titleAr}: ${c.progress}/${c.targetCount}",
                    "${c.titleEn}: ${c.progress}/${c.targetCount}"
                )
            }
            c.completed = true
            player.contractsCompletedTotal += 1
            player.campaignSummary.contractsCompleted = player.contractsCompletedTotal
            player.credits += c.rewardCredits
            gainXp(c.rewardXp)
            when (c.kind) {
                StoryContractKind.CIVILIAN_ESCORT -> player.escortsCompleted += 1
                StoryContractKind.STEALTH_RECON -> player.stealthMissionsDone += 1
                StoryContractKind.EMERGENCY_EVACUATION -> player.evacuationMissionsDone += 1
                StoryContractKind.ASSASSINATION_TIMING -> player.assassinationsTimed += 1
                StoryContractKind.TIME_CRITICAL_DELIVERY -> player.deliveriesOnTime += 1
                StoryContractKind.VIP_TRANSPORT -> player.vipTransportsDone += 1
                StoryContractKind.PROTOTYPE_TRIAL -> player.prototypesTested += 1
                StoryContractKind.SATELLITE_RESCUE -> player.satellitesRecovered += 1
                StoryContractKind.ECOLOGY_RESTORE -> player.ecologyProjectsDone += 1
                StoryContractKind.ARCHAEOLOGY -> player.archaeologySitesRestored += 1
                StoryContractKind.KILL_AND_RETRIEVE -> player.ancientKeys.keysFound += 1
                StoryContractKind.GATE_TECH_HEIST -> player.ancientKeys.keysFound += 1
                else -> Unit
            }
            if (c.rewardTitleAr.isNotEmpty()) player.storyTitlesEarned.add(c.rewardTitleAr)
            advanceStoryChapter(1)
            // (#687) GalNet news names the heroic pilot.
            addGalNetNews(
                "بطل محلي: ${c.titleAr}",
                "Local Hero: ${c.titleEn}",
                "أكمل قائد مجهول عقداً حساساً وسجّل اسمه في سجلات القطاع.",
                "An unnamed commander completed a sensitive contract and entered sector records."
            )
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "✔ ${c.titleAr} مكتمل! +${c.rewardCredits} CR و+${c.rewardXp} XP",
                "✔ ${c.titleEn} complete! +${c.rewardCredits} CR and +${c.rewardXp} XP"
            )
        }
    }

    /** (#692) Betray the current employer for a bigger payout and a reputation hit. */
    fun betrayStoryContract(): String {
        synchronized(stateLock) {
            val c = player.storyContracts.firstOrNull { it.accepted && !it.completed && !it.failed }
                ?: return Localization.text(language, "لا عقد نشط للخيانة", "No active contract to betray")
            val rival = listOf("عشائر القراصنة" to "Corsair Clans", "اتحاد أوريليا" to "Aurelian Syndicate").random()
            player.betrayalOffers.add(
                BetrayalOffer(
                    contractId = c.id,
                    rivalNameAr = rival.first,
                    rivalNameEn = rival.second,
                    payoutCredits = c.rewardCredits * 2,
                    reputationCost = 18,
                    expiresDay = player.campaignDay + 3
                )
            )
            return Localization.text(
                language,
                "${rival.first} يعرض ${c.rewardCredits * 2} CR مقابل الشحنة — اقرأ العرض في قسم المؤامرة",
                "${rival.second} offers ${c.rewardCredits * 2} CR for the cargo — review it in the intrigues tab"
            )
        }
    }

    /** Confirms a betrayal offer, paying out and burning reputation. */
    fun confirmBetrayal(offerIndex: Int = 0): String {
        synchronized(stateLock) {
            val offer = player.betrayalOffers.getOrNull(offerIndex)
                ?: return Localization.text(language, "لا عرض خيانة", "No betrayal offer")
            if (offer.accepted) return Localization.text(language, "قُبل العرض مسبقاً", "Offer already accepted")
            offer.accepted = true
            player.credits += offer.payoutCredits
            player.contractsBetrayedTotal += 1
            player.campaignSummary.contractsBetrayed = player.contractsBetrayedTotal
            player.storyPath = StoryPath.NOTORIOUS_CORSAIR
            player.storyHonourPoints -= offer.reputationCost
            adjustFactionRep(
                MajorFaction.INDEPENDENT_TRADERS, -offer.reputationCost,
                "خيانة عقد", "Contract betrayal", silent = true
            )
            player.storyContracts.firstOrNull { it.id == offer.contractId }?.betrayed = true
            addCaptainLog(
                "خيانة", "Betrayal",
                "بعت الشحنة إلى ${offer.rivalNameAr} مقابل ${offer.payoutCredits} CR.",
                "Sold the cargo to ${offer.rivalNameEn} for ${offer.payoutCredits} CR."
            )
            soundEngine?.playExplosion()
            return Localization.text(
                language,
                "خنت العقد! +${offer.payoutCredits} CR وسمعتك تضررت (-${offer.reputationCost})",
                "You betrayed the contract! +${offer.payoutCredits} CR, reputation damaged (-${offer.reputationCost})"
            )
        }
    }

    /** (#671) Append an entry to the captain's daily log. */
    fun addCaptainLog(kindAr: String, kindEn: String, bodyAr: String, bodyEn: String) {
        val sys = currentSystem()
        player.captainLog.add(
            CaptainLogEntry(
                day = player.campaignDay,
                kindAr = kindAr,
                kindEn = kindEn,
                bodyAr = bodyAr,
                bodyEn = bodyEn,
                systemNameAr = sys.nameAr,
                systemNameEn = sys.nameEn,
                chapterIndex = player.storyChapterIndex
            )
        )
        if (player.captainLog.size > 400) player.captainLog.removeAt(0)
    }

    /** Today's log entries, newest first. */
    fun todaysCaptainLog(): List<CaptainLogEntry> =
        player.captainLog.filter { it.day == player.campaignDay }.reversed()

    /** (#672) Listen to a cantina rumour and mark it investigated. */
    fun hearCantinaRumor(): String {
        synchronized(stateLock) {
            val rumor = currentSystem().cantinaRumors.firstOrNull { !it.investigated }
                ?: return Localization.text(language, "لا شائعات جديدة في الحانة", "No fresh rumours in the cantina")
            rumor.investigated = true
            player.rumorsInvestigated += 1
            soundEngine?.playClick()
            return Localization.text(
                language,
                "${rumor.tellerAr} يهمس: «${rumor.rumorAr}»",
                "${rumor.tellerEn} whispers: \"${rumor.rumorEn}\""
            )
        }
    }

    /** Follow an investigated rumour to its real treasure. */
    fun digRumorTreasure(): String {
        synchronized(stateLock) {
            val rumor = currentSystem().cantinaRumors.firstOrNull { it.investigated && !it.treasureClaimed }
                ?: return Localization.text(language, "لا كنز مُستدل عليه بعد", "No rumoured treasure to dig")
            if (rumor.treasurePos.distanceTo(player.pos) > 40_000.0) {
                return Localization.text(language, "اذهب إلى الإحداثيات المذكورة أولاً", "Fly to the rumoured coordinates first")
            }
            rumor.treasureClaimed = true
            player.rumorsClaimed += 1
            player.credits += rumor.rewardCredits
            player.ancientKeys.glyphsDecoded = (player.ancientKeys.glyphsDecoded + 1).coerceAtMost(player.ancientKeys.glyphsTotal)
            gainXp(180)
            soundEngine?.playPickup()
            return Localization.text(
                language,
                "الكنز حقيقي! +${rumor.rewardCredits} CR ورموز قديمة (+1 نقش)",
                "The treasure is real! +${rumor.rewardCredits} CR and ancient glyphs (+1)"
            )
        }
    }

    /** (#665) Recover a black box and play its final log. */
    fun recoverBlackBox(): String {
        synchronized(stateLock) {
            val box = currentSystem().blackBoxLogs
                .filter { !it.recovered }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا صندوق أسود قريب", "No black box nearby")
            if (box.pos.distanceTo(player.pos) > 25_000.0) {
                return Localization.text(language, "اقترب من الحطام", "Approach the wreck")
            }
            box.recovered = true
            box.playbackIndex = box.linesEn.size
            player.blackBoxesRecovered += 1
            player.credits += 640
            gainXp(120)
            soundEngine?.playScanComplete()
            addCaptainLog(
                "صندوق أسود", "Black Box",
                "استرجعت تسجيل ${box.shipNameAr}: ${box.linesAr.lastOrNull() ?: ""}",
                "Recovered ${box.shipNameEn}'s recording: ${box.linesEn.lastOrNull() ?: ""}"
            )
            return Localization.text(
                language,
                "📼 ${box.shipNameAr}\n${box.linesAr.joinToString("\n")}",
                "📼 ${box.shipNameEn}\n${box.linesEn.joinToString("\n")}"
            )
        }
    }

    /** (#664) Resolve a random space encounter with a chosen option. */
    fun resolveSpaceEncounter(optionIndex: Int): String {
        synchronized(stateLock) {
            val enc = currentSystem().storyEncounters
                .filter { !it.resolved }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا لقاءات عشوائية الآن", "No random encounters now")
            if (enc.pos.distanceTo(player.pos) > 120_000.0) {
                return Localization.text(language, "اللقاء بعيد — اقترب أولاً", "Encounter is far — close in first")
            }
            enc.resolved = true
            enc.choiceTaken = optionIndex
            player.encounterCount += 1
            return when (optionIndex) {
                0 -> {
                    player.credits += 520
                    player.trafficReputation += 2
                    gainXp(80)
                    Localization.text(language, "ساعدت السفينة التائهة (+520 CR)", "Helped the stranded ship (+520 CR)")
                }
                1 -> {
                    val res = ResourceType.entries.random()
                    val tons = player.addCargo(res, 10)
                    Localization.text(language, "تبادلت تجارياً: $tons طناً من ${res.nameAr}", "Traded: $tons t of ${res.nameEn}")
                }
                else -> {
                    if (Random.nextFloat() < 0.35f) {
                        player.killStreak = 0
                        Localization.text(
                            language, "غادرت… لكن سفينة أخرى كانت تنصب كميناً!",
                            "You left… but another ship was already setting an ambush!"
                        )
                    } else {
                        Localization.text(language, "غادرت بسلام", "You left in peace")
                    }
                }
            }
        }
    }

    /** (#670) Enter a cipher digit into the current puzzle. */
    fun enterCipherDigit(digit: Int): String {
        synchronized(stateLock) {
            val puzzle = player.cipherPuzzles.firstOrNull { !it.solved }
                ?: return Localization.text(language, "كل الأقفال مفتوحة", "All locks are open")
            puzzle.entered.add(digit.coerceIn(1, 4))
            val idx = puzzle.entered.size - 1
            if (idx < puzzle.sequence.size && puzzle.entered[idx] != puzzle.sequence[idx]) {
                puzzle.attempts += 1
                puzzle.entered.clear()
                soundEngine?.playHit()
                return Localization.text(
                    language,
                    "تسلسل خاطئ (${puzzle.attempts} محاولة) — أعد المحاولة",
                    "Wrong sequence (${puzzle.attempts} attempts) — retry"
                )
            }
            if (puzzle.entered.size == puzzle.sequence.size) {
                puzzle.solved = true
                player.cipherLocksOpened += 1
                player.credits += puzzle.rewardCredits
                player.ancientKeys.glyphsDecoded =
                    (player.ancientKeys.glyphsDecoded + 1).coerceAtMost(player.ancientKeys.glyphsTotal)
                gainXp(230)
                soundEngine?.playScanComplete()
                return Localization.text(
                    language,
                    "🔓 ${puzzle.siteNameAr} انفتحت! +${puzzle.rewardCredits} CR",
                    "🔓 ${puzzle.siteNameEn} opened! +${puzzle.rewardCredits} CR"
                )
            }
            return Localization.text(
                language,
                "أُدخل الرقم ${puzzle.entered.size}/${puzzle.sequence.size}",
                "Digit ${puzzle.entered.size}/${puzzle.sequence.size} entered"
            )
        }
    }

    /** (#677, #685) Scan a historic relic or generation ship. */
    fun scanHistoricRelic(): String {
        synchronized(stateLock) {
            val relic = currentSystem().historicRelics
                .filter { !it.scanned }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا آثار تاريخية قريبة", "No historic relics nearby")
            if (relic.pos.distanceTo(player.pos) > 30_000.0) {
                return Localization.text(language, "اقترب من الأثر التاريخي", "Approach the historic relic")
            }
            relic.scanned = true
            player.historicRelicsScanned.add(relic.id)
            player.flashbacksSeen += 1
            if (relic.yearLaunched >= 2100) player.generationShipsFound += 1
            player.credits += 900
            gainXp(200)
            soundEngine?.playScanComplete()
            addCaptainLog(
                "ذكرى تاريخية", "Historic Memory",
                "مسحت ${relic.nameAr} (${relic.yearLaunched}): ${relic.memoryAr.firstOrNull() ?: ""}",
                "Scanned ${relic.nameEn} (${relic.yearLaunched}): ${relic.memoryEn.firstOrNull() ?: ""}"
            )
            return Localization.text(
                language,
                "🛰 ${relic.nameAr} (${relic.yearLaunched})\n${relic.memoryAr.joinToString("\n")}",
                "🛰 ${relic.nameEn} (${relic.yearLaunched})\n${relic.memoryEn.joinToString("\n")}"
            )
        }
    }

    /** (#678) Donate a scanned relic to the galactic museum. */
    fun donateRelicToMuseum(): String {
        synchronized(stateLock) {
            val relic = currentSystem().historicRelics.firstOrNull { it.scanned && !it.donatedToMuseum }
                ?: return Localization.text(language, "لا آثار ممسوحة للتبرع", "No scanned relic to donate")
            relic.donatedToMuseum = true
            player.museumExhibits.add(
                MuseumExhibit(
                    relicId = relic.id,
                    nameAr = relic.nameAr,
                    nameEn = relic.nameEn,
                    kindAr = relic.kindAr,
                    kindEn = relic.kindEn,
                    dayDonated = player.campaignDay,
                    prestige = 40
                )
            )
            player.credits += 1_100
            player.storyHonourPoints += 2
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أُضيف ${relic.nameAr} إلى المتحف المجري (+1,100 CR و+40 هيبة)",
                "${relic.nameEn} added to the galactic museum (+1,100 CR and +40 prestige)"
            )
        }
    }

    /** (#679) Read the next unread inbox message. */
    fun readNextInboxMessage(): String {
        synchronized(stateLock) {
            val msg = player.inboxMessages.firstOrNull { !it.read }
                ?: return Localization.text(language, "لا رسائل غير مقروءة", "No unread messages")
            msg.read = true
            soundEngine?.playClick()
            return Localization.text(
                language,
                "✉ ${msg.senderAr} — ${msg.subjectAr}\n${msg.bodyAr}",
                "✉ ${msg.senderEn} — ${msg.subjectEn}\n${msg.bodyEn}"
            )
        }
    }

    /** (#684) Talk with the ship AI — it learns your style over time. */
    fun talkToShipAi(topic: String = "status"): String {
        synchronized(stateLock) {
            val ai = player.shipAi
            ai.conversationCount += 1
            ai.trustLevel = (ai.trustLevel + 1).coerceAtMost(100)
            val hostileNear = currentSystem().enemies.count { it.alive && isHostileToPlayer(it) }
            val replyAr: String
            val replyEn: String
            when {
                hostileNear > 0 -> {
                    ai.combatBiasPct = (ai.combatBiasPct + 2).coerceAtMost(100)
                    replyAr = "ثلاثة أهداف معادية في المدى. أقترح الهجوم قبل أن يحاصرونا."
                    replyEn = "Hostiles in range. I suggest striking before they flank us."
                }
                player.credits > 50_000 -> {
                    ai.formalityPct = (ai.formalityPct + 1).coerceAtMost(100)
                    replyAr = "رصيدك كبير يا قبطان. قد يكون الوقت مناسباً لاستثمار في سفينة أثقل."
                    replyEn = "Your balance is significant, Commander. A heavier hull may be a wise investment."
                }
                topic == "joke" -> {
                    ai.humourPct = (ai.humourPct + 3).coerceAtMost(100)
                    replyAr = "لماذا لا تخاف السفن من الفراغ؟ لأن لديها دروعاً… ووجبة خفيفة من الوقود."
                    replyEn = "Why aren't ships afraid of the void? They have shields… and a fuel snack."
                }
                else -> {
                    replyAr = "جميع الأنظمة مستقرة. أنا أتعلم من قراراتك، قبطان."
                    replyEn = "All systems nominal. I am learning from your decisions, Commander."
                }
            }
            ai.lastRemarkAr = replyAr
            ai.lastRemarkEn = replyEn
            ai.learnedStyle = when {
                ai.combatBiasPct > 65 -> "AGGRESSIVE"
                ai.humourPct > 65 -> "PLAYFUL"
                else -> "BALANCED"
            }
            if (ai.memories.size < 40) ai.memories.add(replyEn)
            return Localization.text(language, "${ai.name}: $replyAr", "${ai.name}: $replyEn")
        }
    }

    /** (#681) Negotiate a surrender mid-combat instead of destroying the enemy. */
    fun negotiateEnemySurrender(): String {
        synchronized(stateLock) {
            val enemy = currentSystem().enemies
                .filter { it.alive && isHostileToPlayer(it) && !it.surrendered }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا عدو قريب للتفاوض", "No enemy nearby to negotiate with")
            if (enemy.hp / enemy.maxHp > 0.45f) {
                return Localization.text(
                    language,
                    "${enemy.nameAr} يرفض التفاوض — يجب إضعافه أولاً",
                    "${enemy.nameEn} refuses to negotiate — weaken them first"
                )
            }
            enemy.surrendered = true
            val ransom = (enemy.bountyCredits * 0.6f).toInt()
            player.credits += ransom
            gainXp(90)
            soundEngine?.playClick()
            addCaptainLog(
                "استسلام متفاوض عليه", "Negotiated Surrender",
                "قبل ${enemy.nameAr} الاستسلام مقابل ${ransom} CR.",
                "${enemy.nameEn} surrendered for ${ransom} CR."
            )
            return Localization.text(
                language,
                "${enemy.nameAr} استسلم! +$ransom CR بدون قتال",
                "${enemy.nameEn} surrendered! +$ransom CR without a fight"
            )
        }
    }

    /** (#682) Test-fly a prototype hull before it reaches the market. */
    fun testPrototypeHull(): String {
        synchronized(stateLock) {
            val c = player.storyContracts.firstOrNull { it.kind == StoryContractKind.PROTOTYPE_TRIAL }
            c?.let { if (it.accepted) it.progress = (it.progress + 1).coerceAtMost(it.targetCount) }
            player.prototypesTested += 1
            player.secondaryCurrency += 1
            player.credits += 760
            gainXp(150)
            soundEngine?.playSupercharge()
            return Localization.text(
                language,
                "أكملت رحلة تجريبية لنموذج أولي (${player.prototypesTested} نموذج) +760 CR",
                "Completed a prototype test flight (${player.prototypesTested} tested) +760 CR"
            )
        }
    }

    /** (#686) Recover a satellite falling out of orbit. */
    fun recoverFallingSatellite(): String {
        synchronized(stateLock) {
            player.satellitesRecovered += 1
            player.credits += 1_350
            gainXp(190)
            gainFactionRepSafe(MajorFaction.TERRAN_ALLIANCE, 3)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أمسكت بالقمر الاصطناعي قبل احتراقه! +1,350 CR (+3 سمعة)",
                "Caught the satellite before it burned up! +1,350 CR (+3 rep)"
            )
        }
    }

    /** (#691) Rescue a crew from a radiation-infected station. */
    fun rescueIrradiatedCrew(): String {
        synchronized(stateLock) {
            player.evacuationMissionsDone += 1
            player.heat = (player.heat + 12f).coerceAtMost(155f)
            player.credits += 1_600
            player.secondaryCurrency += 1
            gainXp(210)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أجلينا الطاقم الملوّث إشعاعياً (+1,600 CR، حرارة سفينتك ارتفعت 12)",
                "Evacuated the irradiated crew (+1,600 CR, ship heat +12)"
            )
        }
    }

    /** (#694) Restore the ecology of a polluted biosphere world. */
    fun restoreBiosphereEcology(): String {
        synchronized(stateLock) {
            player.ecologyProjectsDone += 1
            player.credits += 2_050
            gainXp(240)
            gainFactionRepSafe(MajorFaction.INDEPENDENT_TRADERS, 4)
            addGalNetNews(
                "إصلاح بيئي ناجح", "Ecological Restoration",
                "أُعيد توازن الغلاف الحيوي لكوكب مأهول بفضل مبادرة مستقلة.",
                "A biosphere world's balance was restored by an independent initiative."
            )
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "أعدت توازن الغلاف الحيوي للكوكب (+2,050 CR)",
                "Restored the planet's biosphere balance (+2,050 CR)"
            )
        }
    }

    /** (#673) Photo-survey three volcanic worlds or a pulsar. */
    fun photoSurveyBody(): String {
        synchronized(stateLock) {
            val body = currentSystem().planets.firstOrNull { it.type == PlanetType.VOLCANIC }
                ?: currentSystem().planets.firstOrNull()
                ?: return Localization.text(language, "لا أجسام للتصوير", "No bodies to photograph")
            if (player.photoSurveyBodies.contains(body.id)) {
                return Localization.text(language, "صوّرت هذا الجسم مسبقاً", "Already photographed this body")
            }
            player.photoSurveyBodies.add(body.id)
            player.credits += 480
            gainXp(95)
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "📷 صورة مسجّلة لـ${body.nameAr} (${player.photoSurveyBodies.size} جسم)",
                "📷 Photo logged of ${body.nameEn} (${player.photoSurveyBodies.size} bodies)"
            )
        }
    }

    /** (#693) Trade with the unique wandering merchant. */
    fun dealWithUniqueMerchant(): String {
        synchronized(stateLock) {
            val m = player.uniqueMerchant
                ?: return Localization.text(language, "لا تاجر فريد حالياً", "No unique merchant right now")
            if (m.dealDone) return Localization.text(language, "أتممت الصفقة مع ${m.nameAr}", "Deal already done with ${m.nameEn}")
            if (player.credits < m.offerCredits) {
                return Localization.text(
                    language,
                    "${m.nameAr} يطلب ${m.offerCredits} CR مقابل ${m.offerItemAr}",
                    "${m.nameEn} wants ${m.offerCredits} CR for ${m.offerItemEn}"
                )
            }
            player.credits -= m.offerCredits
            m.dealDone = true
            m.met = true
            player.ancientKeys.keysFound = (player.ancientKeys.keysFound + 1).coerceAtMost(player.ancientKeys.keysTotal)
            player.secondaryCurrency += 2
            gainXp(180)
            soundEngine?.playPickup()
            return Localization.text(
                language,
                "اشتريت ${m.offerItemAr} من ${m.nameAr} — مفاتيحك ${player.ancientKeys.keysFound}/${player.ancientKeys.keysTotal}",
                "Bought ${m.offerItemEn} from ${m.nameEn} — keys ${player.ancientKeys.keysFound}/${player.ancientKeys.keysTotal}"
            )
        }
    }

    /** (#674, #653) Trigger the late-game galactic crisis. */
    fun triggerGalacticCrisis(): String {
        synchronized(stateLock) {
            val crisis = player.crisisState
            if (crisis.active) {
                return Localization.text(
                    language,
                    "الأزمة قائمة بالفعل: ${crisis.kind.nameAr} (${crisis.daysRemaining} يوم)",
                    "Crisis already running: ${crisis.kind.nameEn} (${crisis.daysRemaining} days)"
                )
            }
            crisis.kind = listOf(
                GalacticCrisisKind.ALIEN_INVASION,
                GalacticCrisisKind.STELLAR_COLLAPSE,
                GalacticCrisisKind.PLAGUE
            ).random()
            crisis.active = true
            crisis.progressPct = 0f
            crisis.daysRemaining = 30
            crisis.factionsUnited = 0
            showBanner(
                Localization.text(language, "⚠ ${crisis.kind.nameAr} بدأت!", "⚠ ${crisis.kind.nameEn} has begun!"),
                4.0f
            )
            addGalNetNews(
                "أزمة مجرية", "Galactic Crisis",
                crisis.kind.nameAr + " تهدد كل الأنظمة المأهولة.",
                crisis.kind.nameEn + " threatens every inhabited system."
            )
            return Localization.text(
                language,
                "أزمة ${crisis.kind.nameAr}: واجمع ${crisis.factionsNeeded} فصائل خلال ${crisis.daysRemaining} يوماً",
                "${crisis.kind.nameEn}: unite ${crisis.factionsNeeded} factions within ${crisis.daysRemaining} days"
            )
        }
    }

    /** Recruit a faction into the crisis coalition. */
    fun uniteFactionForCrisis(faction: MajorFaction): String {
        synchronized(stateLock) {
            val crisis = player.crisisState
            if (!crisis.active) return Localization.text(language, "لا أزمة قائمة", "No active crisis")
            crisis.factionsUnited = (crisis.factionsUnited + 1).coerceAtMost(crisis.factionsNeeded)
            crisis.progressPct = (crisis.factionsUnited.toFloat() / crisis.factionsNeeded * 100f).coerceAtMost(100f)
            player.storyHonourPoints += 2
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "انضمت ${faction.nameAr} إلى التحالف (${crisis.factionsUnited}/${crisis.factionsNeeded})",
                "${faction.nameEn} joined the coalition (${crisis.factionsUnited}/${crisis.factionsNeeded})"
            )
        }
    }

    /** (#674, #700) Resolve the crisis and roll the campaign ending. */
    fun resolveGalacticCrisis(): String {
        synchronized(stateLock) {
            val crisis = player.crisisState
            if (!crisis.active) return Localization.text(language, "لا أزمة لإنهائها", "No crisis to resolve")
            crisis.resolved = true
            crisis.active = false
            crisis.victory = crisis.factionsUnited >= crisis.factionsNeeded
            player.campaignSummary.crisisResolved = true
            if (crisis.victory) {
                player.credits += 25_000
                gainXp(2_500)
                unlockEndlessIfReady()
                addGalNetNews(
                    "انتهت الأزمة", "Crisis Averted",
                    "توحّدت الفصائل وأُغلقت الأزمة بقيادة قبطان واحد.",
                    "The factions united and the crisis was closed by a single commander."
                )
            } else {
                player.credits += 6_000
                addGalNetNews(
                    "أزمة جزئية", "Partial Crisis",
                    "أُغلقت الأزمة مؤقتاً بثمن باهظ.",
                    "The crisis was barely contained at a heavy cost."
                )
            }
            soundEngine?.playExplosion()
            return Localization.text(
                language,
                if (crisis.victory) "🏆 انتصرت! أزمة ${crisis.kind.nameAr} انتهت بوحدة الفصائل" else "نجوتَ بأعجوبة — الأزمة انتهت جزئياً",
                if (crisis.victory) "🏆 Victory! ${crisis.kind.nameEn} ended with united factions" else "You barely survived — the crisis ended partially"
            )
        }
    }

    /** (#690, #700) Unlock endless horizon mode once the campaign is really over. */
    private fun unlockEndlessIfReady() {
        if (player.storyChaptersCompleted >= 18 || player.crisisState.resolved) {
            player.endlessModeUnlocked = true
            player.campaignSummary.endlessModeUnlocked = true
            player.campaignSummary.chaptersCompleted = player.storyChaptersCompleted
            player.campaignSummary.artifactsFound = player.ancientKeys.keysFound
            player.campaignSummary.companionsLoyal = player.companions.count { it.loyaltyLevel >= 3 }
            player.campaignSummary.endingTitleAr = when (player.storyPath) {
                StoryPath.NOTORIOUS_CORSAIR -> "نهاية القرصان: مجرة تخاف اسمك"
                StoryPath.SCIENTIST -> "نهاية العالم: مجرة تفهم أسرارها"
                StoryPath.MILITARY_HERO -> "نهاية البطل: مجرة تحرسها أساطيلك"
                StoryPath.HONOURABLE_TRADER -> "نهاية التاجر: مجرة تزدهر بالسلام"
                StoryPath.INEXPERIENCED_EXPLORER -> "نهاية المستكشف: مجرة بلا حدود"
            }
            player.campaignSummary.endingTitleEn = when (player.storyPath) {
                StoryPath.NOTORIOUS_CORSAIR -> "Corsair Ending: a galaxy that fears your name"
                StoryPath.SCIENTIST -> "Scientist Ending: a galaxy that understands itself"
                StoryPath.MILITARY_HERO -> "Hero Ending: a galaxy guarded by your fleets"
                StoryPath.HONOURABLE_TRADER -> "Trader Ending: a galaxy thriving in peace"
                StoryPath.INEXPERIENCED_EXPLORER -> "Explorer Ending: a galaxy without borders"
            }
        }
    }

    /** (#654, #634) Progress a companion loyalty quest. */
    fun progressCompanionQuest(companionId: String): String {
        synchronized(stateLock) {
            val c = player.companions.firstOrNull { it.id == companionId }
                ?: return Localization.text(language, "رفيق غير معروف", "Unknown companion")
            c.loyaltyPoints += 25
            player.companionLoyaltyPoints += 25
            if (c.loyaltyPoints >= 100) {
                c.loyaltyPoints = 0
                c.loyaltyLevel = (c.loyaltyLevel + 1).coerceAtMost(4)
                if (c.loyaltyLevel >= 4) c.personalQuestDone = true
            }
            c.personalQuestStage = (c.personalQuestStage + 1).coerceAtMost(4)
            c.recruited = true
            player.campaignSummary.companionsLoyal = player.companions.count { it.loyaltyLevel >= 3 }
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "${c.nameAr}: ولاء ${c.loyaltyLevel}/4 — «${c.backstoryAr}»",
                "${c.nameEn}: loyalty ${c.loyaltyLevel}/4 — \"${c.backstoryEn}\""
            )
        }
    }

    /** (#651) Current chapter for the HUD. */
    fun activeChapter(): StoryChapter? = player.storyChapters.firstOrNull { it.unlocked && !it.completed }

    /** Safe reputation helper used by contracts. */
    private fun gainFactionRepSafe(faction: MajorFaction, delta: Int) {
        adjustFactionRep(faction, delta, "عقد قصصي", "Story contract", silent = true)
    }

    /** Section 15 (#701-#750): per-frame graphics / VFX simulation. */
    private fun updateSection15Graphics(dt: Float, sys: StarSystem) {
        val frameMs = (dt * 1000f).coerceIn(1f, 200f)
        player.frameTimeMsEma = player.frameTimeMsEma * 0.92f + frameMs * 0.08f
        player.gpuBudgetPct = (player.frameTimeMsEma / 16.67f * 70f).coerceIn(25f, 100f)

        // Camera shake / aberration decay (#723)
        if (player.postProcess.chromaticAberration > 0.001f) {
            player.postProcess.chromaticAberration =
                (player.postProcess.chromaticAberration - dt * 0.35f).coerceAtLeast(0f)
        }

        // Eye adaptation (#721)
        val tm = player.toneMapping
        if (tm.autoExposureEnabled) {
            val delta = tm.targetExposure - tm.exposure
            tm.exposure += delta * (dt * 2.2f).coerceIn(0f, 1f)
        }

        // Effect ageing (#713-#750)
        val it = player.visualEffects.iterator()
        while (it.hasNext()) {
            val eff = it.next()
            eff.ageSeconds += dt
            if (!eff.alive) {
                if (eff.kind == VisualEffectKind.HYPERSPACE_TUNNEL) {
                    player.cinematicFx.hyperspaceTunnelPct = 0f
                }
                it.remove()
            }
        }
        player.cinematicFx.shockwaveCount = player.visualEffects.count { it.kind == VisualEffectKind.SHOCKWAVE_RING }
        player.cinematicFx.debrisSpawnedCount = player.floatingDebris.size

        // Decal fade (#712)
        val di = player.surfaceDecals.iterator()
        while (di.hasNext()) {
            val d = di.next()
            d.opacity = (d.opacity - d.fadePerSecond * dt).coerceAtLeast(0f)
            if (d.opacity <= 0.01f) di.remove()
        }

        // Floating debris drift (#728)
        if (player.floatingDebris.isNotEmpty()) {
            for (d in player.floatingDebris) {
                d.pos = d.pos + d.vel * dt.toDouble()
                d.lifeSeconds -= dt
            }
            player.floatingDebris.removeAll { it.lifeSeconds <= 0f }
            player.floatingDebrisCount = player.floatingDebris.size
            player.cinematicFx.debrisSpawnedCount = player.floatingDebris.size
        }

        // Volumetric state (#708, #709)
        val vol = player.volumetric
        val nearbyCloud = sys.nebulaClouds.any { it.pos.distanceTo(player.pos) < it.radiusMeters * 1.15 }
        vol.insideNebula = nearbyCloud
        if (nearbyCloud) {
            player.godRaysFrames += 1
            vol.scatteringPct = (vol.scatteringPct + dt * 4f).coerceIn(0f, 100f)
        } else {
            vol.scatteringPct = (vol.scatteringPct - dt * 2f).coerceAtLeast(0f)
        }

        // Heat haze behind nozzles when boosting (#711)
        val boosting = boostHeld && player.fuel > 0.5f
        if (boosting) {
            player.heatHazeIntensity = (player.heatHazeIntensity + dt * 40f).coerceAtMost(100f)
            player.emissiveThrustersPct = (player.emissiveThrustersPct + dt * 20f).coerceAtMost(100f)
            player.motionBlurStrength = (player.motionBlurStrength + dt * 2f).coerceAtMost(0.85f)
        } else {
            player.heatHazeIntensity = (player.heatHazeIntensity - dt * 25f).coerceAtLeast(0f)
            player.emissiveThrustersPct = (player.emissiveThrustersPct - dt * 12f).coerceAtLeast(80f)
            player.motionBlurStrength = (player.motionBlurStrength - dt * 2.5f).coerceAtLeast(0f)
        }
        player.postProcess.motionBlurRadial = player.motionBlurStrength

        // Cockpit glass physics (#724, #749, #747)
        val glass = player.cockpitGlass
        val nearestStarDist = (sys.sunPos - player.pos).length()
        val starRadius = sys.sunRadiusMeters
        val proximityStar = (starRadius / nearestStarDist.coerceAtLeast(1.0)).toFloat()
        if (proximityStar < 0.12f) {
            glass.frostPct = (glass.frostPct + dt * 1.4f).coerceIn(0f, 100f)
            glass.condensationPct = (glass.condensationPct + dt * 0.9f).coerceIn(0f, 100f)
        } else if (proximityStar > 0.34f) {
            if (glass.frostPct > 1f || glass.iceBuildUpPct > 1f) {
                val melt = dt * 2.6f
                glass.frostPct = (glass.frostPct - melt).coerceAtLeast(0f)
                glass.iceBuildUpPct = (glass.iceBuildUpPct - melt * 0.8f).coerceAtLeast(0f)
                glass.condensationPct = (glass.condensationPct - melt * 0.5f).coerceAtLeast(0f)
                if (glass.frostPct < 0.5f && glass.iceBuildUpPct < 0.5f) {
                    particles.emitIceMelt((player.pos - player.pos).toVec3(), 3)
                }
            }
        }
        // Extreme cold systems build ice on the glass (#749)
        if (sys.starKind == StarKind.WHITE_DWARF || sys.starKind == StarKind.BLACK_DWARF) {
            glass.iceBuildUpPct = (glass.iceBuildUpPct + dt * 0.8f).coerceIn(0f, 100f)
            if (glass.iceBuildUpPct > 40f) player.iceMeltEvents = player.iceMeltEvents
        }
        glass.refractionPct = glass.crackPct * 0.8f

        // Diegetic cockpit animation (#719, #720, #745)
        val cp = player.cockpitPresentation
        if (cp.pilotVisible) {
            cp.hologramSpinPct = (cp.hologramSpinPct + dt * 26f) % 360f
            val turn = player.angularVel.length()
            cp.handAnimationPct = (cp.handAnimationPct * 0.9f + turn * 26f).coerceIn(0f, 100f)
            cp.displayFlickerPct = (2.5f + kotlin.math.sin(totalTime * 9.3f) * 1.6f).coerceIn(0f, 8f)
        }

        // Ship hull scrape sparks while grinding a station hull (#712)
        if (player.shield <= 0f && player.hull < player.maxHull() * 0.6f && player.dockingSequence == null) {
            val scrape = sys.stations.firstOrNull { player.pos.distanceTo(it.pos) < 900.0 }
            if (scrape != null && player.vel.length() > 12f) {
                particles.emitScrapeSparks(
                    (scrape.pos - player.pos).normalized().toVec3() * 12f,
                    player.vel.normalized().toVec3(),
                    2
                )
                player.sparksEmitted += 2
            }
        }

        // Mining sparks on the rock face (#734)
        val beamTargetLocal = miningBeamTarget
        if (beamTargetLocal != null) {
            val rel = (beamTargetLocal - player.pos).toVec3()
            val n = rel.normalized() * -1f
            particles.emitMiningSparks(rel, n, 2)
            player.sparksEmitted += 2
        }

        // Missile trails (#716)
        for (m in projectiles) {
            if (!m.isMissile || !m.isPlayer || m.life <= 0f) continue
            particles.emitMissileTrail((m.pos - player.pos).toVec3(), m.vel.normalized().toVec3())
            player.cinematicFx.lastImpactSpeed = m.vel.length().toFloat()
        }
    }


    // =========================================================================
    // Section 15: Graphics, Visual Effects & Engine (701-750)
    // =========================================================================

    /** Current player laser colour as a Vec3 for shaders. */
    fun laserColourVec(): Vec3 = Vec3(player.laserColour.r, player.laserColour.g, player.laserColour.b)

    /** (#701) Toggle PBR metallic/roughness pipeline. */
    fun togglePbrPipeline(): String {
        synchronized(stateLock) {
            player.pbrEnabled = !player.pbrEnabled
            if (!player.pbrEnabled) {
                player.metallicPct = 0f
                player.normalMapsEnabled = false
            } else {
                player.metallicPct = 55f
                player.normalMapsEnabled = true
            }
            soundEngine?.playClick()
            return Localization.text(
                language,
                "خط PBR الفيزيائي: ${if (player.pbrEnabled) "مفعّل (معدنية ${player.metallicPct.toInt()}% · خشونة ${player.roughnessPct.toInt()}% · AO ${player.ambientOcclusionPct.toInt()}%)" else "مطفأ"}",
                "PBR pipeline: ${if (player.pbrEnabled) "on (metallic ${player.metallicPct.toInt()}% · roughness ${player.roughnessPct.toInt()}% · AO ${player.ambientOcclusionPct.toInt()}%)" else "off"}"
            )
        }
    }

    /** Adjust PBR material channels. */
    fun setMaterialChannel(channel: String, value: Float): String {
        synchronized(stateLock) {
            when (channel) {
                "metallic" -> player.metallicPct = value.coerceIn(0f, 100f)
                "roughness" -> player.roughnessPct = value.coerceIn(0f, 100f)
                "ao" -> player.ambientOcclusionPct = value.coerceIn(0f, 100f)
                "emissive" -> player.emissiveThrustersPct = value.coerceIn(0f, 100f)
            }
            return Localization.text(
                language,
                "${channel}: ${value.toInt()}% (معدنية ${player.metallicPct.toInt()} · خشونة ${player.roughnessPct.toInt()} · AO ${player.ambientOcclusionPct.toInt()})",
                "${channel}: ${value.toInt()}% (metallic ${player.metallicPct.toInt()} · roughness ${player.roughnessPct.toInt()} · AO ${player.ambientOcclusionPct.toInt()})"
            )
        }
    }

    /** (#703) Toggle real-time shadow mapping & cascade count. */
    fun toggleShadows(): String {
        synchronized(stateLock) {
            player.shadowsEnabled = !player.shadowsEnabled
            if (player.shadowsEnabled) {
                player.shadowCascades = when (player.renderQuality) {
                    RenderQualityTier.LOW -> 1
                    RenderQualityTier.MEDIUM -> 2
                    RenderQualityTier.HIGH -> 3
                    RenderQualityTier.ULTRA -> 4
                }
            }
            return Localization.text(
                language,
                "الظلال الفورية: ${if (player.shadowsEnabled) "مفعّلة (${player.shadowCascades} مستويات)" else "مطفأة"}",
                "Real-time shadows: ${if (player.shadowsEnabled) "on (${player.shadowCascades} cascades)" else "off"}"
            )
        }
    }

    /** (#704, #705, #731) Adjust the post-processing stack. */
    fun adjustPostFx(kind: String, delta: Float): String {
        synchronized(stateLock) {
            val pp = player.postProcess
            when (kind) {
                "bloom" -> {
                    pp.bloomStrength = (pp.bloomStrength + delta).coerceIn(0f, 2f)
                    pp.bloomEnabled = pp.bloomStrength > 0.01f
                }
                "flare" -> pp.lensFlareIntensity = (pp.lensFlareIntensity + delta).coerceIn(0f, 2f)
                "anamorphic" -> pp.anamorphicStreak = (pp.anamorphicStreak + delta).coerceIn(0f, 1.5f)
                "vignette" -> pp.vignette = (pp.vignette + delta).coerceIn(0f, 1f)
                "grain" -> pp.filmGrain = (pp.filmGrain + delta).coerceIn(0f, 1f)
                "chromatic" -> pp.chromaticAberration = (pp.chromaticAberration + delta).coerceIn(0f, 1f)
                "dof" -> pp.depthOfField = (pp.depthOfField + delta).coerceIn(0f, 1f)
                "motionblur" -> pp.motionBlurRadial = (pp.motionBlurRadial + delta).coerceIn(0f, 1.5f)
            }
            player.bloomToggles += 1
            soundEngine?.playClick()
            return Localization.text(
                language,
                "الوهج ${String.format("%.2f", pp.bloomStrength)} · هالة العدسة ${String.format("%.2f", pp.lensFlareIntensity)} · تشتت لوني ${String.format("%.2f", pp.chromaticAberration)}",
                "bloom ${String.format("%.2f", pp.bloomStrength)} · lens flare ${String.format("%.2f", pp.lensFlareIntensity)} · chromatic ${String.format("%.2f", pp.chromaticAberration)}"
            )
        }
    }

    /** (#730, #721) Tone mapping, exposure and HDR output. */
    fun toggleToneMapping(): String {
        synchronized(stateLock) {
            val t = player.toneMapping
            t.acesEnabled = !t.acesEnabled
            return Localization.text(
                language,
                "تدرج ACES السينمائي: ${if (t.acesEnabled) "مفعّل" else "مطفأ"} · التعرض ${String.format("%.2f", t.exposure)}",
                "ACES filmic tone mapping: ${if (t.acesEnabled) "on" else "off"} · exposure ${String.format("%.2f", t.exposure)}"
            )
        }
    }

    /** (#721) Eye adaptation toward bright stars or dark space. */
    fun adaptExposure(lookAtStar: Boolean): String {
        synchronized(stateLock) {
            val t = player.toneMapping
            t.autoExposureEnabled = true
            t.targetExposure = if (lookAtStar) (t.exposure * 0.55f).coerceAtLeast(0.25f) else (t.exposure * 1.05f).coerceAtMost(2.5f)
            soundEngine?.playClick()
            return Localization.text(
                language,
                "تكيّف العين: التعرض الهدف ${String.format("%.2f", t.targetExposure)} ${if (lookAtStar) "(نحو نجم ساطع)" else "(فضاء مظلم)"}",
                "Eye adaptation: target exposure ${String.format("%.2f", t.targetExposure)} ${if (lookAtStar) "(bright star)" else "(dark space)"}"
            )
        }
    }

    /** (#738) HDR10 / wide colour gamut output. */
    fun toggleWideColour(): String {
        synchronized(stateLock) {
            val t = player.toneMapping
            t.hdr10Enabled = !t.hdr10Enabled
            t.wideColorGamut = t.hdr10Enabled
            return Localization.text(
                language,
                "نطاق الألوان الواسع HDR10: ${if (t.hdr10Enabled) "مفعّل" else "مطفأ"}",
                "HDR10 wide colour gamut: ${if (t.hdr10Enabled) "on" else "off"}"
            )
        }
    }

    /** (#748) Switch the laser colour preset. */
    fun cycleLaserColour(): String {
        synchronized(stateLock) {
            val all = LaserColour.entries
            val idx = all.indexOf(player.laserColour)
            player.laserColour = all[(idx + 1) % all.size]
            if (!player.laserPresetsUnlocked.contains(player.laserColour)) {
                player.laserPresetsUnlocked.add(player.laserColour)
            }
            soundEngine?.playLaser()
            return Localization.text(
                language,
                "لون الليزر: ${player.laserColour.nameAr} (rgb ${player.laserColour.r}, ${player.laserColour.g}, ${player.laserColour.b})",
                "Laser colour: ${player.laserColour.nameEn} (rgb ${player.laserColour.r}, ${player.laserColour.g}, ${player.laserColour.b})"
            )
        }
    }

    /** (#725, #737) Render quality tier with MSAA/FXAA and depth precision toggles. */
    fun cycleRenderQuality(): String {
        synchronized(stateLock) {
            val all = RenderQualityTier.entries
            val idx = all.indexOf(player.renderQuality)
            player.renderQuality = all[(idx + 1) % all.size]
            player.msaaEnabled = player.renderQuality.msaaSamples > 0
            player.shadowCascades = if (player.shadowsEnabled) player.renderQuality.shadowCascades else 0
            player.adaptiveTessellationPct = when (player.renderQuality) {
                RenderQualityTier.LOW -> 20f
                RenderQualityTier.MEDIUM -> 45f
                RenderQualityTier.HIGH -> 70f
                RenderQualityTier.ULTRA -> 95f
            }
            soundEngine?.playClick()
            return Localization.text(
                language,
                "جودة العرض: ${player.renderQuality.nameAr} (MSAA ${player.renderQuality.msaaSamples}x · تظليل ${player.shadowCascades} · تضليع ${player.adaptiveTessellationPct.toInt()}%)",
                "Render quality: ${player.renderQuality.nameEn} (MSAA ${player.renderQuality.msaaSamples}x · shadows ${player.shadowCascades} · tessellation ${player.adaptiveTessellationPct.toInt()}%)"
            )
        }
    }

    /** (#737) Reverse-Z depth buffer to kill z-fighting. */
    fun toggleReverseDepth(): String {
        synchronized(stateLock) {
            player.reverseZEnabled = !player.reverseZEnabled
            return Localization.text(
                language,
                "عمق معكوس (Reverse-Z): ${if (player.reverseZEnabled) "مفعّل — لا وميض للأجسام القريبة" else "مطفأ"}",
                "Reverse-Z depth: ${if (player.reverseZEnabled) "on — no near-field z-fighting" else "off"}"
            )
        }
    }

    /** (#707, #744) Reflection probe for metals & gold foil. */
    fun tuneReflectionProbe(intensityDelta: Float): String {
        synchronized(stateLock) {
            val p = player.reflectionProbe
            p.intensity = (p.intensity + intensityDelta).coerceIn(0f, 2.5f)
            p.goldFoilBoost = if (p.intensity > 1.2f) 0.8f else 0.3f
            return Localization.text(
                language,
                "مسبار الانعكاس: شدة ${String.format("%.2f", p.intensity)} · رقائق ذهبية ${String.format("%.2f", p.goldFoilBoost)}",
                "Reflection probe: intensity ${String.format("%.2f", p.intensity)} · gold foil ${String.format("%.2f", p.goldFoilBoost)}"
            )
        }
    }

    /** (#708) Volumetric nebula density — you can actually fly inside. */
    fun adjustNebulaVolume(delta: Float): String {
        synchronized(stateLock) {
            val v = player.volumetric
            v.nebulaDensityPct = (v.nebulaDensityPct + delta).coerceIn(0f, 100f)
            v.insideNebula = currentSystem().nebulaClouds.any {
                it.pos.distanceTo(player.pos) < it.radiusMeters * 1.1
            }
            return Localization.text(
                language,
                "كثافة السديم الحجمي: ${v.nebulaDensityPct.toInt()}% ${if (v.insideNebula) "(أنت داخل السديم!)" else ""}",
                "Volumetric nebula density: ${v.nebulaDensityPct.toInt()}% ${if (v.insideNebula) "(inside the nebula!)" else ""}"
            )
        }
    }

    /** (#709) Volumetric god-rays behind planets and rings. */
    fun toggleGodRays(): String {
        synchronized(stateLock) {
            val v = player.volumetric
            v.lightShaftsEnabled = !v.lightShaftsEnabled
            if (v.lightShaftsEnabled) {
                v.godRayStrengthPct = ((if (v.godRayStrengthPct < 10f) 45f else v.godRayStrengthPct) + 10f).coerceAtMost(100f)
            }
            return Localization.text(
                language,
                "الأشعة الإلهية الحجمية: ${if (v.lightShaftsEnabled) "مفعّلة (${v.godRayStrengthPct.toInt()}%)" else "مطفأة"}",
                "Volumetric god-rays: ${if (v.lightShaftsEnabled) "on (${v.godRayStrengthPct.toInt()}%)" else "off"}"
            )
        }
    }

    /** (#710, #736, #740) Emit motion-stretched sparks at a contact point. */
    fun emitContactSparks(pos: Vec3d, count: Int = 10, orange: Boolean = true): String {
        synchronized(stateLock) {
            val rel = (pos - player.pos).toVec3()
            particles.emitSparks(
                rel,
                if (orange) 1.0f else 0.35f,
                if (orange) 0.62f else 0.86f,
                if (orange) 0.18f else 1.0f,
                count
            )
            player.sparksEmitted += count
            return Localization.text(
                language,
                "أُطلق $count شرراً متطايراً عند نقطة الملامسة",
                "Emitted $count motion-stretched sparks at the contact point"
            )
        }
    }

    /** (#713) Spawn an expanding shockwave ring. */
    fun spawnShockwave(pos: Vec3d, radiusMeters: Double = 900.0): String {
        synchronized(stateLock) {
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_shock_${player.visualEffects.size}_${player.campaignDay}",
                    kind = VisualEffectKind.SHOCKWAVE_RING,
                    pos = pos,
                    durationSeconds = 2.4f,
                    radiusMeters = radiusMeters,
                    r = 1.0f, g = 0.72f, b = 0.42f
                )
            )
            player.shockwavesSpawned += 1
            player.cinematicFx.shockwaveCount = player.shockwavesSpawned
            particles.emitExplosion((pos - player.pos).toVec3(), 18, 1.4f)
            soundEngine?.playExplosion()
            return Localization.text(
                language,
                "موجة صدمية متوسعة بنصف قطر ${(radiusMeters / 1000).toInt()} كم",
                "Expanding shockwave of ${(radiusMeters / 1000).toInt()} km radius"
            )
        }
    }

    /** (#714) Hexagonal shield ripple centred on the impact point. */
    fun spawnShieldRipple(impactPos: Vec3d): String {
        synchronized(stateLock) {
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_shield_${player.visualEffects.size}",
                    kind = VisualEffectKind.SHIELD_RIPPLE,
                    pos = impactPos,
                    durationSeconds = 0.9f,
                    radiusMeters = 45.0,
                    r = 0.35f, g = 0.85f, b = 1.0f
                )
            )
            player.shieldRipplesSpawned += 1
            soundEngine?.playHit()
            return Localization.text(
                language,
                "تموّج سداسي على الدرع عند نقطة الاصطدام (${player.shieldRipplesSpawned} تموّج)",
                "Hexagonal shield ripple at the impact point (${player.shieldRipplesSpawned} total)"
            )
        }
    }

    /** (#735) Lightning arcs between wreckage and mines. */
    fun spawnLightningArc(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val anchor = sys.graveyards.firstOrNull()?.pos
                ?: sys.stations.firstOrNull()?.pos
                ?: player.pos
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_arc_${player.visualEffects.size}",
                    kind = VisualEffectKind.LIGHTNING_ARC,
                    pos = anchor + Vec3d(0.0, 300.0, 0.0),
                    durationSeconds = 0.45f,
                    radiusMeters = 260.0,
                    r = 0.72f, g = 0.88f, b = 1.0f
                )
            )
            player.lightningArcsSpawned += 1
            return Localization.text(
                language,
                "قوس كهربائي وميض بين الحطام (${player.lightningArcsSpawned} قوس)",
                "Lightning arc flashes across the wreckage (${player.lightningArcsSpawned} arcs)"
            )
        }
    }

    /** (#742) Holographic scan grid while the survey scanner runs. */
    fun drawScanGrid(): String {
        synchronized(stateLock) {
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_grid_${player.visualEffects.size}",
                    kind = VisualEffectKind.SCAN_GRID,
                    pos = player.pos + Vec3d(0.0, 0.0, 2_000.0),
                    durationSeconds = 3.2f,
                    radiusMeters = 2_400.0,
                    r = 0.35f, g = 0.95f, b = 0.85f
                )
            )
            player.scanGridsDrawn += 1
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "شبكة مسح هولوغرافية ثلاثية الأبعاد تُرسم فوق السطح (${player.scanGridsDrawn})",
                "3D holographic scan grid drawn over the surface (${player.scanGridsDrawn})"
            )
        }
    }

    /** (#712) Apply a scorch decal to the hull after laser impacts. */
    fun applyScorchDecal(): String {
        synchronized(stateLock) {
            player.surfaceDecals.add(
                SurfaceDecal(
                    id = "decal_${player.surfaceDecals.size}_${player.campaignDay}",
                    targetId = "player_hull",
                    kindAr = "أثر حرق ليزر",
                    kindEn = "Laser scorch mark",
                    opacity = 0.85f,
                    fadePerSecond = 0.008f
                )
            )
            player.scorchDecalsApplied += 1
            return Localization.text(
                language,
                "أثر حرق جديد على الهيكل (${player.scorchDecalsApplied} آثار نشطة)",
                "New scorch mark on the hull (${player.scorchDecalsApplied} active)"
            )
        }
    }

    /** (#728, #741) Spawn persistent floating debris from a destroyed object. */
    fun spawnDebrisField(pos: Vec3d, count: Int = 12): String {
        synchronized(stateLock) {
            for (i in 0 until count) {
                player.floatingDebris.add(
                    FloatingDebris(
                        id = "debris_${player.floatingDebris.size}_$i",
                        pos = pos + Vec3d(
                            (Random.nextFloat() - 0.5f) * 900.0,
                            (Random.nextFloat() - 0.5f) * 900.0,
                            (Random.nextFloat() - 0.5f) * 900.0
                        ),
                        vel = Vec3d(
                            (Random.nextFloat() - 0.5f) * 24.0,
                            (Random.nextFloat() - 0.5f) * 24.0,
                            (Random.nextFloat() - 0.5f) * 24.0
                        ),
                        sizeMeters = 6f + Random.nextFloat() * 26f,
                        spinAxis = Vec3(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()).normalized(),
                        spinAngle = Random.nextFloat() * 6.28f,
                        isGlowing = Random.nextFloat() < 0.25f
                    )
                )
            }
            player.debrisSpawned += count
            player.floatingDebrisCount = player.floatingDebris.size
            while (player.floatingDebris.size > 220) player.floatingDebris.removeAt(0)
            return Localization.text(
                language,
                "تناثر $count شظية تدور بحرية في المدار (${player.floatingDebris.size} جسم طافٍ)",
                "Scattered $count spinning fragments (${player.floatingDebris.size} floating objects)"
            )
        }
    }

    /** (#722, #750) Enter the hyperspace tunnel with its own sky shader. */
    fun enterHyperspaceTunnel(): String {
        synchronized(stateLock) {
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_tunnel_${player.visualEffects.size}",
                    kind = VisualEffectKind.HYPERSPACE_TUNNEL,
                    pos = player.pos,
                    durationSeconds = 3.4f,
                    radiusMeters = 900.0,
                    r = 0.55f, g = 0.62f, b = 1.35f
                )
            )
            player.cinematicFx.hyperspaceTunnelPct = 100f
            player.hyperspaceEntries += 1
            soundEngine?.playWarp()
            return Localization.text(
                language,
                "نفق فرط فضائي ثلاثي الأبعاد بسماء فريدة (دخول رقم ${player.hyperspaceEntries})",
                "3D hyperspace tunnel with a unique sky (entry #${player.hyperspaceEntries})"
            )
        }
    }

    /** (#711) Heat haze behind thrusters and volcanic vents. */
    fun triggerHeatHaze(intensityPct: Float): String {
        synchronized(stateLock) {
            player.heatHazeIntensity = intensityPct.coerceIn(0f, 100f)
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_haze_${player.visualEffects.size}",
                    kind = VisualEffectKind.HEAT_HAZE,
                    pos = player.pos + Vec3d(0.0, -120.0, 400.0),
                    durationSeconds = 1.6f,
                    radiusMeters = 260.0,
                    r = 1.0f, g = 0.55f, b = 0.25f,
                    intensity = player.heatHazeIntensity / 100f
                )
            )
            return Localization.text(
                language,
                "تشويه حراري خلف الفوهات: ${player.heatHazeIntensity.toInt()}%",
                "Heat-haze distortion behind the nozzles: ${player.heatHazeIntensity.toInt()}%"
            )
        }
    }

    /** (#723) Chromatic aberration pulse on heavy hits or heat spikes. */
    fun triggerChromaticPulse(): String {
        synchronized(stateLock) {
            player.postProcess.chromaticAberration = (player.postProcess.chromaticAberration + 0.25f).coerceAtMost(1f)
            player.chromaticPulses += 1
            soundEngine?.playCanopyCrack()
            return Localization.text(
                language,
                "نبضة تشتت لوني زجاجي (${String.format("%.2f", player.postProcess.chromaticAberration)})",
                "Chromatic aberration pulse (${String.format("%.2f", player.postProcess.chromaticAberration)})"
            )
        }
    }

    /** (#732, #743) Radial motion blur and thruster colour shift at boost. */
    fun applyBoostVisuals(boosting: Boolean): String {
        synchronized(stateLock) {
            player.postProcess.motionBlurRadial = if (boosting) 0.85f else 0f
            player.motionBlurStrength = player.postProcess.motionBlurRadial
            player.emissiveThrustersPct = if (boosting) 100f else 80f
            return Localization.text(
                language,
                if (boosting) "ضبابية حركية طرفية + فوهات بيضاء متوهجة"
                else "عودة الضبابية إلى الصفر + لهب أزرق هادئ",
                if (boosting) "Radial motion blur + white-hot nozzles"
                else "Motion blur cleared + calm blue flame"
            )
        }
    }

    /** (#724, #749) Frost and ice on cockpit glass in cold systems. */
    fun updateCockpitFrost(coldFactor: Float): String {
        synchronized(stateLock) {
            val glass = player.cockpitGlass
            glass.frostPct = (glass.frostPct + coldFactor * 6f).coerceIn(0f, 100f)
            glass.iceBuildUpPct = (glass.iceBuildUpPct + coldFactor * 4f).coerceIn(0f, 100f)
            glass.condensationPct = (glass.condensationPct + coldFactor * 3f).coerceIn(0f, 100f)
            if (glass.frostPct > 20f) player.frostEvents += 1
            return Localization.text(
                language,
                "زجاج القمرة: صقيع ${glass.frostPct.toInt()}% · جليد ${glass.iceBuildUpPct.toInt()}% · تكاثف ${glass.condensationPct.toInt()}%",
                "Cockpit glass: frost ${glass.frostPct.toInt()}% · ice ${glass.iceBuildUpPct.toInt()}% · condensation ${glass.condensationPct.toInt()}%"
            )
        }
    }

    /** (#749) Melt the ice when passing close to a hot star. */
    fun meltCockpitIce(): String {
        synchronized(stateLock) {
            val glass = player.cockpitGlass
            val melted = glass.iceBuildUpPct + glass.frostPct
            glass.iceBuildUpPct = 0f
            glass.frostPct = (glass.frostPct * 0.1f).coerceAtLeast(0f)
            glass.condensationPct = (glass.condensationPct * 0.3f)
            if (melted > 5f) player.iceMeltEvents += 1
            return Localization.text(
                language,
                "ذاب الجليد وتبخر البخار (${melted.toInt()}% تلاشت)",
                "Ice melted and steam evaporated (${melted.toInt()}% cleared)"
            )
        }
    }

    /** (#747) Crack the cockpit glass with a refraction effect. */
    fun crackCockpitGlass(): String {
        synchronized(stateLock) {
            val glass = player.cockpitGlass
            glass.crackPct = (glass.crackPct + 18f).coerceIn(0f, 100f)
            glass.refractionPct = glass.crackPct * 0.8f
            glass.lastCrackDay = player.campaignDay
            player.cockpitCracksSuffered += 1
            if (glass.crackPct > 55f) player.postProcess.chromaticAberration = 0.4f
            soundEngine?.playCanopyCrack()
            return Localization.text(
                language,
                "تشقق زجاج القمرة ${glass.crackPct.toInt()}% — انكسار ضوء عبر الشقوق",
                "Cockpit glass cracked ${glass.crackPct.toInt()}% — light refracting through the fractures"
            )
        }
    }

    /** Repair the canopy glass at a station. */
    fun repairCockpitGlass(): String {
        synchronized(stateLock) {
            val cost = 1_400
            if (player.credits < cost) {
                return Localization.text(language, "إصلاح الزجاج يكلف $cost CR", "Canopy repair costs $cost CR")
            }
            player.credits -= cost
            player.cockpitGlass.crackPct = 0f
            player.cockpitGlass.refractionPct = 0f
            player.postProcess.chromaticAberration = 0f
            soundEngine?.playAfmuRepair()
            return Localization.text(language, "أُصلح زجاج القمرة بالكامل (-$cost CR)", "Cockpit glass fully repaired (-$cost CR)")
        }
    }

    /** (#719, #720, #745) Cockpit displays, pilot avatar and diegetic HUD. */
    fun toggleCockpitPresentation(): String {
        synchronized(stateLock) {
            val c = player.cockpitPresentation
            c.pilotVisible = !c.pilotVisible
            c.diegeticHudEnabled = c.pilotVisible
            return Localization.text(
                language,
                "قمرة القيادة: ${if (c.pilotVisible) "طيار مرئي + شاشات هولوغرام متحركة + إسقاط على الزجاج" else "كاميرا خوذة فقط"}",
                "Cockpit: ${if (c.pilotVisible) "pilot avatar + spinning holograms + glass projection" else "helmet camera only"}"
            )
        }
    }

    /** Animate the pilot's hands / holograms with manoeuvre input. */
    fun animateCockpitControls(pitch: Float, yaw: Float): String {
        synchronized(stateLock) {
            val c = player.cockpitPresentation
            c.handAnimationPct = ((abs(pitch) + abs(yaw)) * 40f).coerceIn(0f, 100f)
            c.hologramSpinPct = (c.hologramSpinPct + 7f) % 360f
            c.pilotHeadYaw = (yaw * 30f).coerceIn(-35f, 35f)
            c.pilotHeadPitch = (pitch * 20f).coerceIn(-25f, 25f)
            val sysNow = currentSystem()
            c.diegeticStarName = Localization.text(language, sysNow.nameAr, sysNow.nameEn)
            return Localization.text(
                language,
                "يدا الطيار تتحركان (${c.handAnimationPct.toInt()}%) · الهولوغرام ${c.hologramSpinPct.toInt()}° · النجم على الزجاج: ${c.diegeticStarName}",
                "Pilot hands moving (${c.handAnimationPct.toInt()}%) · hologram ${c.hologramSpinPct.toInt()}° · star on glass: ${c.diegeticStarName}"
            )
        }
    }

    /** (#745) Diegetic star-name projection across the glass. */
    fun diegeticStarProjection(): String {
        synchronized(stateLock) {
            val starSys = currentSystem()
            player.cockpitPresentation.diegeticStarName = Localization.text(language, starSys.nameAr, starSys.nameEn)
            return Localization.text(
                language,
                "إسقاط على الزجاج: ${starSys.nameAr} · ${starSys.starKind.name} · ${starSys.spectralClass}",
                "Glass projection: ${starSys.nameEn} · ${starSys.starKind.name} · ${starSys.spectralClass}"
            )
        }
    }

    /** (#715) Missile smoke trail + light bend effect. */
    fun spawnMissileTrail(pos: Vec3d): String {
        synchronized(stateLock) {
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_trail_${player.visualEffects.size}",
                    kind = VisualEffectKind.WAKE_RIPPLE,
                    pos = pos,
                    durationSeconds = 1.2f,
                    radiusMeters = 60.0,
                    r = 0.9f, g = 0.9f, b = 1.0f
                )
            )
            particles.emitSparks((pos - player.pos).toVec3(), 0.85f, 0.9f, 1.0f, 8)
            return Localization.text(language, "ذيل دخان وانحناء ضوئي تبع الصاروخ", "Smoke trail and light bend follow the missile")
        }
    }

    /** (#733) Reactor cascade: flashing rays before the hull splits in two. */
    fun triggerReactorCascade(): String {
        synchronized(stateLock) {
            player.cinematicFx.reactorCascadeActive = true
            player.cinematicFx.hullGlowPct = 100f
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_cascade_${player.visualEffects.size}",
                    kind = VisualEffectKind.THRUSTER_BLOOM,
                    pos = player.pos,
                    durationSeconds = 2.8f,
                    radiusMeters = 200.0,
                    r = 1.35f, g = 0.85f, b = 0.45f,
                    intensity = 1.4f
                )
            )
            soundEngine?.playExplosion()
            return Localization.text(
                language,
                "انفجار المفاعل: أشعة متطايرة قبل انقسام الهيكل إلى نصفين!",
                "Reactor detonation: stray rays before the hull splits in two!"
            )
        }
    }

    /** (#718) Two suns casting two coloured shadows in binary systems. */
    fun binaryLightingReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val companion = sys.companionStar
            if (companion == null) {
                return Localization.text(language, "نظام أحادي: ظل واحد فقط", "Single-star system: one shadow only")
            }
            return Localization.text(
                language,
                "نظام ثنائي: ${sys.nameAr} + ${companion.nameAr} — ظلان ملوّنان على كل جسم",
                "Binary system: ${sys.nameEn} + ${companion.nameEn} — two coloured shadows on every body"
            )
        }
    }

    /** (#727) Star and station reflections on oceans and the glass canopy. */
    fun oceanReflectionReport(): String {
        synchronized(stateLock) {
            val ocean = currentSystem().planets.firstOrNull { it.type == PlanetType.OCEAN }
                ?: return Localization.text(language, "لا كواكب محيطية في هذا النظام", "No ocean worlds in this system")
            val distKm = (ocean.pos.distanceTo(player.pos) / 1000.0).toInt()
            return Localization.text(
                language,
                "انعكاس النجم على محيط ${ocean.nameAr} من $distKm كم — والانعكاس ذاته على زجاج قمرتك",
                "Star reflection on ${ocean.nameEn}'s ocean at $distKm km — mirrored on your cockpit glass"
            )
        }
    }

    /** (#726) Forward scattering in planetary rings when looking at the sun. */
    fun ringScatteringReport(): String {
        synchronized(stateLock) {
            val ringed = currentSystem().planets.firstOrNull { it.hasRings }
                ?: return Localization.text(language, "لا حلقات كوكبية هنا", "No planetary rings here")
            return Localization.text(
                language,
                "حلقات ${ringed.nameAr}: تشتت أمامي وخيوط غبار مضيئة باتجاه النجم",
                "Rings of ${ringed.nameEn}: forward scattering with dust filaments glowing toward the star"
            )
        }
    }

    /** (#729) Procedural Milky Way band that thickens toward the core. */
    fun milkyWayDensityReport(): String {
        synchronized(stateLock) {
            val distLy = (player.pos.distanceTo(Vec3d(0.0, 0.0, 0.0)) / 9.4607e15).toFloat()
            val density = (45f + distLy * 0.35f).coerceIn(20f, 100f)
            return Localization.text(
                language,
                "شريط درب التبانة الإجرائي: كثافة ${density.toInt()}% على بعد ${distLy.toInt()} سنة ضوئية من المركز",
                "Procedural Milky Way band: ${density.toInt()}% density at ${distLy.toInt()} ly from the core"
            )
        }
    }

    /** (#706) Gravitational lensing behind Sagittarius A*. */
    fun gravitationalLensingReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val hole = sys.starKind == StarKind.BLACK_HOLE
            player.visualEffects.add(
                VisualEffectInstance(
                    id = "fx_lens_${player.visualEffects.size}",
                    kind = VisualEffectKind.GRAVITY_LENS,
                    pos = player.pos + Vec3d(4_000_000.0, 0.0, 0.0),
                    durationSeconds = 6f,
                    radiusMeters = 4_000_000.0,
                    r = 0.85f, g = 0.55f, b = 1.15f
                )
            )
            return Localization.text(
                language,
                if (hole) "عدسة جاذبية نشطة: ضوء المجرة ينحني حول ${sys.nameAr}"
                else "أُضيف تشويه عدسة جاذبية تجريبي حول ${sys.nameAr}",
                if (hole) "Gravitational lensing active: galaxy light bends around ${sys.nameEn}"
                else "Experimental lensing distortion added around ${sys.nameEn}"
            )
        }
    }

    /** (#695 style) Screenshot capture telemetry. */
    fun captureScreenshot(): String {
        synchronized(stateLock) {
            player.screenshotsTaken += 1
            soundEngine?.playClick()
            return Localization.text(
                language,
                "📸 لقطة شاشة محفوظة (${player.screenshotsTaken}) بإعدادات ACES + HDR",
                "📸 Screenshot captured (${player.screenshotsTaken}) with ACES + HDR"
            )
        }
    }

    /** (#746) Depth of field inside menus and hangar. */
    fun menuDepthOfField(active: Boolean): String {
        synchronized(stateLock) {
            player.postProcess.depthOfField = if (active) 0.45f else 0f
            return Localization.text(
                language,
                if (active) "طمس الخلفية (DoF) مفعّل داخل القوائم لتعزيز العمق"
                else "طمس الخلفية مطفأ أثناء الطيران",
                if (active) "Background depth-of-field on inside menus"
                else "Depth-of-field off during flight"
            )
        }
    }

    // =========================================================================
    // Section 16: Audio, Music & Sound Mixing (751-800)
    // =========================================================================

    /** (#779) Built-in galactic radio station roster. */
    val radioStations: List<RadioStation> = listOf(
        RadioStation(
            "radio_lave", "راديو ليف", "Lave Radio", "أخبار وتجارة", "News & Trade",
            MusicMood.TRADING, 0.95f, 0.72f, 0.30f
        ),
        RadioStation(
            "radio_deep", "إذاعة الفضاء العميق", "Deep Space FM", "إلكتروني فضائي", "Deep Space Electronic",
            MusicMood.EXPLORATION, 0.30f, 0.55f, 1.0f
        ),
        RadioStation(
            "radio_core", "صوت مركز المجرة", "Core Voice", "أوركسترالي مهيب", "Epic Orchestral",
            MusicMood.CORE, 0.72f, 0.42f, 1.0f
        ),
        RadioStation(
            "radio_combat", "موجة المعركة", "Battlewave", "قتالي حاد", "Hard Combat",
            MusicMood.COMBAT, 1.0f, 0.32f, 0.28f
        ),
        RadioStation(
            "radio_pirate", "قراصنة الأثير", "Aether Pirates", "قرصنة وأخبار سوداء", "Pirate & Black Market",
            MusicMood.DANGER, 0.82f, 0.55f, 0.16f
        ),
        RadioStation(
            "radio_ruins", "همسات الآثار", "Ruins Whisper", "غموض وقديم", "Ancient Mystery",
            MusicMood.MYSTERY, 0.42f, 0.88f, 0.62f
        )
    )

    /** (#779) Track list per radio station, generated deterministically. */
    private fun tracksForStation(station: RadioStation, sys: StarSystem): MutableList<RadioTrack> {
        val titles = listOf(
            Triple("مدار بلا نهاية", "Endless Orbit", 214f),
            Triple("نبض الكوازار", "Quasar Pulse", 187f),
            Triple("ظل ساجيتاريوس", "Sagittarius Shadow", 246f),
            Triple("أغنية الحزام", "Belt Ballad", 165f),
            Triple("رياح أيونية", "Ion Winds", 198f)
        )
        val list = mutableListOf<RadioTrack>()
        for ((i, t) in titles.withIndex()) {
            list.add(
                RadioTrack(
                    id = "${station.id}_track_$i",
                    titleAr = t.first,
                    titleEn = t.second,
                    artistAr = station.nameAr,
                    artistEn = station.nameEn,
                    durationSec = t.third
                )
            )
        }
        return list
    }

    private val stationTrackCache = HashMap<String, MutableList<RadioTrack>>()

    fun currentRadioStation(): RadioStation =
        radioStations[player.radioStationIndex.mod(radioStations.size)]

    fun currentRadioTracks(): MutableList<RadioTrack> {
        val st = currentRadioStation()
        return stationTrackCache.getOrPut(st.id) { tracksForStation(st, currentSystem()) }
    }

    /** (#758) Twelve distinct hull engine voices. */
    fun hullAudioProfile(hull: ShipHullType = player.hullType): HullAudioProfile = when (hull) {
        ShipHullType.RACER -> HullAudioProfile(hull, 260f, 0.85f, "زعيق حاد خفيف", "Sharp light whine")
        ShipHullType.COURIER -> HullAudioProfile(hull, 240f, 0.75f, "أزيز سريع", "Fast buzz")
        ShipHullType.VANGUARD -> HullAudioProfile(hull, 180f, 0.62f, "هدير كشافة متوازن", "Balanced scout hum")
        ShipHullType.DISPATCHER -> HullAudioProfile(hull, 165f, 0.55f, "خرخرة مراسلة", "Courier purr")
        ShipHullType.PHANTOM -> HullAudioProfile(hull, 140f, 0.48f, "همس شبح خافت", "Faint phantom whisper")
        ShipHullType.OMEN -> HullAudioProfile(hull, 125f, 0.52f, "رنين نذير عميق", "Deep omen resonance")
        ShipHullType.VALKYRIE -> HullAudioProfile(hull, 155f, 0.58f, "زئير فالكيري", "Valkyrie roar")
        ShipHullType.CHALLENGER -> HullAudioProfile(hull, 150f, 0.66f, "قعقعة متحدية", "Challenger rattle")
        ShipHullType.CARGO_TUG -> HullAudioProfile(hull, 96f, 0.40f, "دمدمة ساحبة ثقيلة", "Heavy tug drone")
        ShipHullType.TITAN -> HullAudioProfile(hull, 78f, 0.32f, "هدير تايتان عميق", "Deep titan rumble")
        ShipHullType.ZENITH -> HullAudioProfile(hull, 64f, 0.28f, "زلزال زينيث", "Zenith earthquake")
        ShipHullType.SAUCER -> HullAudioProfile(hull, 210f, 0.70f, "رنين طبق غامض", "Eerie saucer ring")
    }

    /** (#778) Set one mix bus fader from the settings dialog. */
    fun setAudioBus(busName: String, pct: Float): String {
        synchronized(stateLock) {
            val bus = AudioBus.entries.firstOrNull { it.name == busName } ?: AudioBus.MASTER
            val v = pct.coerceIn(0f, 100f)
            when (bus) {
                AudioBus.MASTER -> player.masterVolumePct = v
                AudioBus.MUSIC -> player.musicVolumePct = v
                AudioBus.SFX -> player.sfxVolumePct = v
                AudioBus.SHIP_AI -> player.shipAiVolumePct = v
                AudioBus.AMBIENCE -> player.ambienceVolumePct = v
                AudioBus.RADIO -> player.radioVolumePct = v
                AudioBus.UI -> player.uiVolumePct = v
            }
            soundEngine?.mixer?.setBusVolume(bus, v)
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                "مستوى ${bus.nameAr}: ${v.toInt()}%",
                "${bus.nameEn} volume: ${v.toInt()}%"
            )
        }
    }

    /** (#778) Read back one bus fader. */
    fun audioBusPercent(busName: String): Float {
        val bus = AudioBus.entries.firstOrNull { it.name == busName } ?: AudioBus.MASTER
        return when (bus) {
            AudioBus.MASTER -> player.masterVolumePct
            AudioBus.MUSIC -> player.musicVolumePct
            AudioBus.SFX -> player.sfxVolumePct
            AudioBus.SHIP_AI -> player.shipAiVolumePct
            AudioBus.AMBIENCE -> player.ambienceVolumePct
            AudioBus.RADIO -> player.radioVolumePct
            AudioBus.UI -> player.uiVolumePct
        }
    }

    /** (#793) Toggle physical audio realism (vacuum silence). */
    fun toggleVacuumRealism(): String {
        synchronized(stateLock) {
            player.vacuumRealismEnabled = !player.vacuumRealismEnabled
            soundEngine?.vacuumRealism = player.vacuumRealismEnabled
            soundEngine?.mixer?.vacuumRealism = player.vacuumRealismEnabled
            soundEngine?.playUiVoice("confirm")
            return Localization.text(
                language,
                if (player.vacuumRealismEnabled)
                    "واقعية فيزيائية صوتية: الفضاء صامت تماماً — تسمع فقط ما يرتد داخل القمرة"
                else "الواقعية الفيزيائية الصوتية مطفأة — المؤثرات الخارجية مسموعة",
                if (player.vacuumRealismEnabled)
                    "Physical audio realism: the vacuum is silent — only cockpit-borne sound reaches you"
                else "Physical audio realism off — exterior effects audible"
            )
        }
    }

    /** (#798) Night mode / dynamic range compression. */
    fun toggleNightModeAudio(): String {
        synchronized(stateLock) {
            player.nightModeAudio = !player.nightModeAudio
            soundEngine?.mixer?.nightMode = player.nightModeAudio
            player.dynamicRangePct = if (player.nightModeAudio) 30f else 60f
            soundEngine?.mixer?.dynamicRangePct = player.dynamicRangePct
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                if (player.nightModeAudio) "وضع الليل: نطاق ديناميكي مضغوط لسماعات الأذن"
                else "نطاق ديناميكي عادي لمكبر الصوت",
                if (player.nightModeAudio) "Night mode: compressed dynamic range for headphones"
                else "Normal dynamic range for speakers"
            )
        }
    }

    /** (#798) Cycle the output configuration. */
    fun cycleAudioOutputMode(): String {
        synchronized(stateLock) {
            val all = AudioOutputMode.entries
            player.audioOutputMode = all[(all.indexOf(player.audioOutputMode) + 1) % all.size]
            soundEngine?.mixer?.outputMode = player.audioOutputMode
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                "مخرج الصوت: ${player.audioOutputMode.nameAr}",
                "Audio output: ${player.audioOutputMode.nameEn}"
            )
        }
    }

    /** (#752, #753) Force a music mood and start the crossfade. */
    fun setMusicMood(mood: MusicMood): String {
        synchronized(stateLock) {
            val d = player.musicDirector
            if (d.mood != mood) {
                d.targetMood = mood
                d.crossfadePct = 100f
                d.lastMoodChangeDay = player.campaignDay
                d.tracksPlayed += 1
            }
            d.bpm = when (mood) {
                MusicMood.COMBAT, MusicMood.BOSS -> 132
                MusicMood.TRADING, MusicMood.VICTORY -> 104
                else -> 76
            }
            d.combatStemsActive = mood == MusicMood.COMBAT || mood == MusicMood.BOSS || mood == MusicMood.DANGER
            d.explorationStemsActive = !d.combatStemsActive
            soundEngine?.playMusicBed(mood)
            return Localization.text(
                language,
                "الموسيقى: ${mood.nameAr} (${d.bpm} نبضة/دقيقة · انتقال ${d.crossfadePct.toInt()}%)",
                "Music: ${mood.nameEn} (${d.bpm} BPM · crossfade ${d.crossfadePct.toInt()}%)"
            )
        }
    }

    /** (#752) Music intensity ramp used by combat. */
    fun rampMusicIntensity(targetPct: Float): String {
        synchronized(stateLock) {
            val d = player.musicDirector
            d.intensityPct = targetPct.coerceIn(0f, 100f)
            if (d.intensityPct > 70f && d.targetMood != MusicMood.COMBAT) {
                d.targetMood = MusicMood.COMBAT
                d.crossfadePct = 100f
                d.combatStemsActive = true
                d.explorationStemsActive = false
                d.bpm = 132
                d.tracksPlayed += 1
                soundEngine?.playMusicBed(MusicMood.COMBAT)
            } else if (d.intensityPct < 20f && d.targetMood == MusicMood.COMBAT) {
                d.targetMood = MusicMood.EXPLORATION
                d.crossfadePct = 100f
                d.combatStemsActive = false
                d.explorationStemsActive = true
                d.bpm = 76
                d.tracksPlayed += 1
                soundEngine?.playMusicBed(MusicMood.EXPLORATION)
            }
            return Localization.text(
                language,
                "شدة الموسيقى التكيفية: ${d.intensityPct.toInt()}% → ${d.targetMood.nameAr}",
                "Adaptive music intensity: ${d.intensityPct.toInt()}% → ${d.targetMood.nameEn}"
            )
        }
    }

    /** (#772) Musical time-stretch effect during a jump transit. */
    fun musicJumpTransition(): String {
        synchronized(stateLock) {
            val d = player.musicDirector
            d.timeStretchPct = 100f
            d.stingersTriggered += 1
            soundEngine?.playWarp()
            soundEngine?.playMusicBed(MusicMood.EXPLORATION)
            return Localization.text(
                language,
                "تمدد زمني موسيقي لحظة عبور البوابة (${d.stingersTriggered} انتقال)",
                "Musical time-stretch across the gate transit (${d.stingersTriggered} transitions)"
            )
        }
    }

    /** (#779) Open / close the built-in galactic radio player. */
    fun toggleRadioPlayer(): String {
        synchronized(stateLock) {
            player.radioPlayerOpen = !player.radioPlayerOpen
            if (player.radioPlayerOpen && !player.radioPlaying) {
                return tuneRadio(true)
            }
            return Localization.text(
                language,
                if (player.radioPlayerOpen) "مشغل الراديو المجري مفتوح" else "أُغلق مشغل الراديو",
                if (player.radioPlayerOpen) "Galactic radio player open" else "Radio player closed"
            )
        }
    }

    /** (#779) Tune to a station and start playback. */
    fun tuneRadio(play: Boolean): String {
        synchronized(stateLock) {
            val st = currentRadioStation()
            player.radioPlaying = play
            if (play) {
                player.radioPlayerOpen = true
                if (!player.radioStationsHeard.contains(st.id)) player.radioStationsHeard.add(st.id)
                st.listeners += 1
                soundEngine?.playStationWelcome(st.id.substringAfter("radio_"))
                soundEngine?.playMusicBed(st.mood)
                player.musicDirector.targetMood = st.mood
                player.musicDirector.crossfadePct = 100f
            }
            return Localization.text(
                language,
                "${if (play) "يُبث الآن" else "أُوقف"}: ${st.nameAr} — ${st.genreAr}",
                "${if (play) "Now broadcasting" else "Stopped"}: ${st.nameEn} — ${st.genreEn}"
            )
        }
    }

    /** (#779) Next station on the dial. */
    fun nextRadioStation(): String {
        synchronized(stateLock) {
            player.radioStationIndex = (player.radioStationIndex + 1) % radioStations.size
            player.currentRadioTrackIndex = 0
            return tuneRadio(true)
        }
    }

    /** (#779) Advance the now-playing track. */
    fun nextRadioTrack(): String {
        synchronized(stateLock) {
            val tracks = currentRadioTracks()
            player.currentRadioTrackIndex = (player.currentRadioTrackIndex + 1) % tracks.size
            player.radioTracksPlayed += 1
            soundEngine?.playUiVoice("tab")
            val t = tracks[player.currentRadioTrackIndex]
            return Localization.text(
                language,
                "المقطع التالي: ${t.titleAr} — ${t.artistAr} (${t.durationSec.toInt()} ثانية)",
                "Next track: ${t.titleEn} — ${t.artistEn} (${t.durationSec.toInt()}s)"
            )
        }
    }

    /** (#796) Galaxy-map hover tone per body kind. */
    fun mapHoverTone(kind: String): String {
        synchronized(stateLock) {
            soundEngine?.playMapHoverTone(kind)
            val label = when (kind) {
                "black_hole" -> Localization.text(language, "همهمة ثقب أسود منخفضة", "Low black-hole hum")
                "danger" -> Localization.text(language, "نغمة نظام خطير", "Danger-system tone")
                "pulsar" -> Localization.text(language, "نقرة نابض حادة", "Sharp pulsar click")
                "nebula" -> Localization.text(language, "دفء سديمي", "Nebula warmth")
                else -> Localization.text(language, "نغمة نجم عادي", "Ordinary star tone")
            }
            return Localization.text(language, "تنقّل الخريطة: $label", "Map hover: $label")
        }
    }

    /** (#754) Pulsar radio reception near a pulsar — spatial panning included. */
    fun listenPulsarRadio(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val isPulsar = sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR
            val distKm = (player.pos.length() / 1000.0).toInt()
            val pan = (player.pos.x / 50_000.0).toFloat().coerceIn(-1f, 1f)
            soundEngine?.playPulsarClicks(if (isPulsar) 6.4f else 2.2f, pan)
            return Localization.text(
                language,
                if (isPulsar) "نقرات نابضة حقيقية على ${pan.let { if (it < -0.15f) "يسارك" else if (it > 0.15f) "يمينك" else "أمامك" }} على بعد $distKm كم"
                else "همهمة راديوية خافتة (لا نابض في هذا النظام)",
                if (isPulsar) "Real pulsar clicks from your ${if (pan < -0.15f) "left" else if (pan > 0.15f) "right" else "front"} at $distKm km"
                else "Faint radio hum (no pulsar in this system)"
            )
        }
    }

    /** (#755) Sub-bass rumble around a black hole. */
    fun feelGravityRumble(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val distKm = (player.pos.length() / 1000.0).toInt()
            val isHole = sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR
            soundEngine?.playGravityRumble()
            if (isHole && distKm < 400_000) soundEngine?.playProximityBeep(70f)
            return Localization.text(
                language,
                if (isHole) "همهمة تحت‑صوتية عميقة تهز القمرة (${distKm} كم من الأفق)"
                else "همهمة جاذبية خافتة فقط",
                if (isHole) "Deep sub-bass rumble shaking the cockpit (${distKm} km from the horizon)"
                else "Only a faint gravitational hum here"
            )
        }
    }

    /** (#756) Ship-AI spoken line with a chirp and ducking. */
    fun shipAiAnnounce(kind: String): String {
        synchronized(stateLock) {
            val (ar, en, level) = when (kind) {
                "shields" -> Triple("تم شحن الدروع بنسبة ${player.shield.toInt()}%", "Shields recharged to ${player.shield.toInt()}%", 0)
                "heat" -> Triple("تحذير: حرارة مرتفعة ${player.heat.toInt()}%", "Warning: high heat ${player.heat.toInt()}%", 2)
                "fuel" -> Triple("مستوى الوقود منخفض", "Fuel level low", 1)
                "jump" -> Triple("٤.. ٣.. ٢.. ١.. قفز!", "4.. 3.. 2.. 1.. Jump!", 1)
                "cargo" -> Triple("تم فتح حجرة الشحن", "Cargo scoop deployed", 0)
                else -> Triple("جميع الأنظمة طبيعية", "All systems nominal", 0)
            }
            soundEngine?.playShipAiChirp(level)
            soundEngine?.mixer?.duckFactor(true)
            player.audioLogs.add(Localization.text(language, ar, en))
            while (player.audioLogs.size > 40) player.audioLogs.removeAt(0)
            return Localization.text(language, "حاسوب السفينة: $ar", "Ship computer: $en")
        }
    }

    /** (#757, #797) Station control announcement on approach / dock / departure. */
    fun stationControlAnnouncement(stationIndex: Int = 0, kind: String = "approach"): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val st = sys.stations.getOrNull(stationIndex)
                ?: return Localization.text(language, "لا محطة قريبة لبث الإعلان", "No station nearby to broadcast")
            val flavour = st.nameEn.lowercase().let {
                when {
                    it.contains("industr") || it.contains("refin") -> "industrial"
                    it.contains("observ") || it.contains("science") || it.contains("lab") -> "science"
                    it.contains("nav") || it.contains("milit") || it.contains("fort") -> "military"
                    it.contains("black") || it.contains("pirate") || it.contains("den") -> "pirate"
                    else -> "civilian"
                }
            }
            val existing = player.stationAcoustics.firstOrNull { it.stationId == st.id }
            if (existing == null) {
                player.stationAcoustics.add(StationAcoustics(st.id, flavour))
            } else {
                existing.announcementsPlayed += 1
                existing.lastAnnouncementDay = player.campaignDay
            }
            soundEngine?.playStationWelcome(flavour)
            soundEngine?.playControlAnnouncement(kind)
            val line = when (kind) {
                "dock" -> Localization.text(language, "برج المراقبة: «مرحباً بك في ${st.nameAr}، الرصيف جاهز»", "Control: \"Welcome to ${st.nameEn}, berth is ready\"")
                "depart" -> Localization.text(language, "برج المراقبة: «إقلاع آمن، أيها القبطان»", "Control: \"Safe departure, Captain\"")
                "warning" -> Localization.text(language, "برج المراقبة: «تحذير، منطقة مناورة مزدحمة»", "Control: \"Warning, congested manoeuvring zone\"")
                else -> Localization.text(language, "برج المراقبة: «${st.nameAr}، مسار الاقتراب مسموح»", "Control: \"${st.nameEn}, approach corridor cleared\"")
            }
            return line
        }
    }

    /** (#758, #759) Engine voice check with throttle response. */
    fun engineVoiceReport(throttlePct: Float = 60f): String {
        synchronized(stateLock) {
            val prof = hullAudioProfile()
            val thr = (throttlePct / 100f).coerceIn(0f, 1f)
            soundEngine?.playEngineDrone(prof.baseHz, prof.timbre, thr)
            player.engineVoiceChanges += 1
            return Localization.text(
                language,
                "صوت ${player.hullType.nameAr}: ${prof.nameAr} (${prof.baseHz.toInt()} هرتز · خانة ENG ${throttlePct.toInt()}%)",
                "${player.hullType.nameEn} voice: ${prof.nameEn} (${prof.baseHz.toInt()} Hz · ENG at ${throttlePct.toInt()}%)"
            )
        }
    }

    /** (#760) Doppler fly-by of a fast passing craft. */
    fun dopplerFlyBy(craftSpeedMs: Float = 620f): String {
        synchronized(stateLock) {
            val pan = if (player.pos.x >= 0) 0.7f else -0.7f
            soundEngine?.playDopplerPass(180f + craftSpeedMs * 0.25f, pan)
            player.dopplerFlyBys += 1
            return Localization.text(
                language,
                "مرور بسرعة ${craftSpeedMs.toInt()} م/ث — انزياح دوبلري من ${if (pan < 0) "اليسار" else "اليمين"} (${player.dopplerFlyBys})",
                "Pass at ${craftSpeedMs.toInt()} m/s — Doppler shift from the ${if (pan < 0) "left" else "right"} (${player.dopplerFlyBys})"
            )
        }
    }

    /** (#761) Hull creak under stress. */
    fun hullCreak(manoeuvreG: Float = 4.2f): String {
        synchronized(stateLock) {
            if (!player.hullCreaksEnabled) {
                return Localization.text(language, "صرير الهيكل مطفي في الإعدادات", "Hull creaks disabled in settings")
            }
            soundEngine?.playHullCreak()
            player.hullCreaks += 1
            return Localization.text(
                language,
                "صرير معدني وإجهاد هيكلي عند ${String.format("%.1f", manoeuvreG)}g (${player.hullCreaks})",
                "Metal creak and hull stress at ${String.format("%.1f", manoeuvreG)}g (${player.hullCreaks})"
            )
        }
    }

    /** (#762) Shield recharge crackle or impact bubble. */
    fun shieldAudio(recharging: Boolean): String {
        synchronized(stateLock) {
            soundEngine?.playShieldCrackle()
            player.shieldCrackles += 1
            return Localization.text(
                language,
                if (recharging) "فقاعات تطقطق على الدرع أثناء إعادة الشحن"
                else "طلقات الليزر تتردد كفقاعات على واجهة الدرع",
                if (recharging) "Bubbling crackle as the shields recharge"
                else "Laser hits ripple as bubbles across the shield"
            )
        }
    }

    /** (#763) Canopy breach — audio collapses into muffled vacuum. */
    fun breachCanopy(): String {
        synchronized(stateLock) {
            soundEngine?.playCanopyImplosion()
            player.vacuumMuffledActive = true
            player.cockpitPressurised = false
            soundEngine?.mixer?.vacuumMuffled = true
            return Localization.text(
                language,
                "تحطم الزجاج! تسرب هواء — كل الأصوات الخارجية أصبحت مكتومة وعميقة",
                "Canopy shattered! Air escaping — all exterior sound is now muffled and deep"
            )
        }
    }

    /** (#763, #799) Re-pressurise in the airlock. */
    fun recompressCabin(): String {
        synchronized(stateLock) {
            soundEngine?.playAirlockSeal()
            player.vacuumMuffledActive = false
            player.cockpitPressurised = true
            soundEngine?.mixer?.vacuumMuffled = false
            soundEngine?.restoreCabinPressure()
            player.airlockSeals += 1
            return Localization.text(
                language,
                "أُعيد ضغط القمرة — الأصوات الطبيعية عادت (${player.airlockSeals})",
                "Cabin re-pressurised — normal audio restored (${player.airlockSeals})"
            )
        }
    }

    /** (#764) Weapon-specific voices. */
    fun weaponVoice(kind: String): String {
        synchronized(stateLock) {
            soundEngine?.playWeaponVoice(kind)
            val label = when (kind) {
                "railgun" -> Localization.text(language, "ريلغن معدني رنان", "Resonant metal railgun")
                "plasma" -> Localization.text(language, "مدفع بلازما غليظ", "Thick plasma cannon")
                "autocannon" -> Localization.text(language, "رشاش آلي سريع", "Rapid autocannon")
                "beam" -> Localization.text(language, "شعاع مستمر", "Sustained beam")
                else -> Localization.text(language, "ليزر قياسي", "Standard laser")
            }
            return Localization.text(language, "صوت السلاح: $label", "Weapon voice: $label")
        }
    }

    /** (#765) Station interior ambience bed. */
    fun stationInteriorAmbience(): String {
        synchronized(stateLock) {
            soundEngine?.playIonStormWind()
            soundEngine?.playControlAnnouncement("dock")
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                "داخل المحطة: أصوات لحام ورافعات وثرثرة بعيدة وموسيقى خلفية هادئة",
                "Inside the station: welding, cranes, distant chatter and quiet background music"
            )
        }
    }

    /** (#766) Rock / crystal fracture crunch on asteroid blasts. */
    fun rockFractureAudio(precious: Boolean = false): String {
        synchronized(stateLock) {
            soundEngine?.playRockFracture(precious)
            return Localization.text(
                language,
                if (precious) "تكسّر بلورات ثمينة مع رنين حاد"
                else "تفتّت صخري كثيف عند تفجير الكويكب",
                if (precious) "Precious crystal shatter with a sharp ring"
                else "Dense rock crumble as the asteroid breaks"
            )
        }
    }

    /** (#767) Deep explosion sub-boom through the hull. */
    fun explosionSubBoom(): String {
        synchronized(stateLock) {
            soundEngine?.playExplosionSubBoom()
            soundEngine?.playImpactShudder()
            return Localization.text(
                language,
                "ذبذبة انفجار عميقة تنتقل عبر الهيكل إلى صدرك",
                "Deep explosion vibration travelling through the hull into your chest"
            )
        }
    }

    /** (#768) Severity-tiered alert voices. */
    fun severityAlert(level: Int): String {
        synchronized(stateLock) {
            soundEngine?.playAlertLevel(level)
            val label = when {
                level <= 0 -> Localization.text(language, "نقرة لطيفة لرسالة جديدة", "Soft click for a new message")
                level == 1 -> Localization.text(language, "نغمة تحذيرية لصاروخ مقترب", "Warning tone for an incoming missile")
                else -> Localization.text(language, "صفارة إنذار طارئة — الدروع انهارت", "Emergency siren — shields down")
            }
            return label
        }
    }

    /** (#769) Intercept a distress radio signal and decode the Morse burst. */
    fun interceptRadioSignal(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val beacon = sys.signalBeacons.firstOrNull()
            val pattern = when (player.signalIntercepts.size % 3) {
                0 -> ".-..---"
                1 -> "...---..."
                else -> "--.-.-."
            }
            val pan = if (player.pos.x >= 0) 0.55f else -0.55f
            soundEngine?.playMorseDistress(pattern, pan)
            player.morseBurstsHeard += 1
            val strength = if (beacon != null) {
                (100f - (beacon.pos.distanceTo(player.pos) / 4_000.0).toFloat()).coerceIn(8f, 100f)
            } else 24f
            player.radioSignalStrengthPct = strength
            val intercept = RadioSignalIntercept(
                id = "sig_${player.signalIntercepts.size}_${player.campaignDay}",
                kind = if (beacon != null) RadioSignalKind.DISTRESS else RadioSignalKind.MORSE,
                strengthPct = strength,
                pattern = pattern,
                sourceDescAr = if (beacon != null) "منارة استغاثة قريبة" else "بث مورس مجهول بعيد",
                sourceDescEn = if (beacon != null) "Nearby distress beacon" else "Distant unknown Morse broadcast"
            )
            player.signalIntercepts.add(intercept)
            while (player.signalIntercepts.size > 40) player.signalIntercepts.removeAt(0)
            return Localization.text(
                language,
                "تم التقاط بث مورس ($pattern) بقوة ${strength.toInt()}% — ${intercept.sourceDescAr}",
                "Morse burst intercepted ($pattern) at ${strength.toInt()}% strength — ${intercept.sourceDescEn}"
            )
        }
    }

    /** Decode the strongest intercepted signal. */
    fun decodeRadioSignal(): String {
        synchronized(stateLock) {
            val target = player.signalIntercepts.lastOrNull { !it.decoded }
                ?: return Localization.text(language, "لا إشارة جديدة لفك تشفيرها", "No new signal to decode")
            target.decoded = true
            target.decodedChars = target.pattern.length * 2
            player.signalsDecoded += 1
            soundEngine?.playUiVoice("confirm")
            return Localization.text(
                language,
                "فُكّ تشفير الإشارة: ${target.decodedChars} رمزاً — إحداثيات في سجل الرحلات",
                "Signal decoded: ${target.decodedChars} characters — coordinates added to the log"
            )
        }
    }

    /** (#770) UI voice for confirm / cancel / error / tab / buy. */
    fun uiVoice(kind: String): String {
        synchronized(stateLock) {
            soundEngine?.playUiVoice(kind)
            player.uiVoicesPlayed += 1
            return Localization.text(language, "نغمة واجهة: $kind", "UI voice: $kind")
        }
    }

    /** (#771) Fuel-scoop plasma whoosh. */
    fun fuelScoopAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playFuelScoopWhoosh()
            player.fuelScoopWhooshes += 1
            return Localization.text(
                language,
                "همهمة بلازما متوهجة ومهدئة أثناء حصد الوقود (${player.fuelScoopWhooshes})",
                "Glowing, calming plasma flow while scooping (${player.fuelScoopWhooshes})"
            )
        }
    }

    /** (#773) Atmospheric entry sonic boom. */
    fun atmosphericEntryAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playSonicBoom()
            player.sonicBooms += 1
            return Localization.text(
                language,
                "فرقعة صوتية (Sonic Boom) واحتكاك هوائي عند اختراق الغلاف (${player.sonicBooms})",
                "Sonic boom and air friction as you pierce the atmosphere (${player.sonicBooms})"
            )
        }
    }

    /** (#774) Heat-sink eject clank and hiss. */
    fun heatSinkEjectAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playHeatSinkEject()
            player.heatSinkEjects += 1
            return Localization.text(
                language,
                "طرد حطام حراري: رنّة معدنية ثم هسيس تبريد (${player.heatSinkEjects})",
                "Heat sink ejected: metal clank then venting hiss (${player.heatSinkEjects})"
            )
        }
    }

    /** (#775) RCS puff on rotation. */
    fun rcsPuffAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playRcsPuff()
            return Localization.text(language, "نفثة RCS قصيرة عند التدوير", "Short RCS puff on rotation")
        }
    }

    /** (#776) Spatial panning report for the nearest threat. */
    fun spatialAudioReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val nearest = sys.enemies.minByOrNull { it.pos.distanceTo(player.pos) }
                ?: return Localization.text(language, "لا مصادر صوتية قريبة — الفضاء صامت", "No nearby sources — space is quiet")
            val rel = (nearest.pos - player.pos)
            val pan = (rel.x / rel.length().coerceAtLeast(1.0)).toFloat()
            val side = when {
                pan < -0.25f -> Localization.text(language, "على يسارك", "to your left")
                pan > 0.25f -> Localization.text(language, "على يمينك", "to your right")
                else -> Localization.text(language, "أمامك أو خلفك تماماً", "dead ahead or behind")
            }
            soundEngine?.mixer?.panFor(pan, 0f, 0f)
            return Localization.text(
                language,
                "توزيع مجسّم: ${nearest.nameAr} يُسمَع $side (pan ${String.format("%.2f", pan)})",
                "3D panning: ${nearest.nameEn} heard $side (pan ${String.format("%.2f", pan)})"
            )
        }
    }

    /** (#777) Creepy ruins whispers near ancient sites. */
    fun ruinsAmbience(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val ruins = sys.planets.firstOrNull { it.type == PlanetType.RUINS }
                ?: return Localization.text(language, "لا آثار قديمة في هذا النظام", "No ancient ruins in this system")
            soundEngine?.playRuinsWhisper()
            return Localization.text(
                language,
                "همسات غامضة بأصداء بعيدة من آثار ${ruins.nameAr}",
                "Mysterious whispers with distant echoes from the ruins of ${ruins.nameEn}"
            )
        }
    }

    /** (#780) Ship purchase jingle. */
    fun shipPurchaseAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playShipPurchase()
            return Localization.text(
                language,
                "رنين رصيد وتفعيل أنظمة ${player.hullType.nameAr} الجديدة",
                "Credit chime and boot-up of the new ${player.hullType.nameEn} systems"
            )
        }
    }

    /** (#781) Level-up fanfare. */
    fun levelUpAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playLevelUpFanfare()
            player.levelUpsCelebrated += 1
            return Localization.text(
                language,
                "فانفير ترقية مهيب! (الترقية رقم ${player.levelUpsCelebrated})",
                "Majestic level-up fanfare! (celebration #${player.levelUpsCelebrated})"
            )
        }
    }

    /** (#782) Silent-running power sequence. */
    fun stealthPowerSequence(engage: Boolean): String {
        synchronized(stateLock) {
            soundEngine?.playPowerSequence(engage)
            player.powerSequencesPlayed += 1
            return Localization.text(
                language,
                if (engage) "إطفاء الأنظمة: انخفاض نغمة الطاقة (${player.powerSequencesPlayed})"
                else "إعادة تشغيل الأنظمة: صعود نغمة الطاقة (${player.powerSequencesPlayed})",
                if (engage) "Powering down: energy tone descending (${player.powerSequencesPlayed})"
                else "Powering up: energy tone rising (${player.powerSequencesPlayed})"
            )
        }
    }

    /** (#783) Mining hum that changes on a precious vein. */
    fun miningLaserAudio(precious: Boolean): String {
        synchronized(stateLock) {
            soundEngine?.playMiningHum(precious)
            return Localization.text(
                language,
                if (precious) "أزيز التعدين يعلو: عرق معادن ثمين!"
                else "أزيز تعدين عادي على صخر بليد",
                if (precious) "Mining hum rises: precious ore vein!" else "Ordinary mining hum on plain rock"
            )
        }
    }

    /** (#784) Ion-storm ambience inside dense nebulae. */
    fun nebulaStormAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playIonStormWind()
            player.ionStormsHeard += 1
            return Localization.text(
                language,
                "رياح أيونية عاتية وسحب غازية تلف السفينة (${player.ionStormsHeard})",
                "Violent ion winds and gas clouds churning around the ship (${player.ionStormsHeard})"
            )
        }
    }

    /** (#785) Shields-online confirmation. */
    fun shieldsOnlineAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playShieldsOnline()
            return Localization.text(
                language,
                "الدرع متصل ومستقر — إعادة تشغيل كاملة",
                "Shields online and stabilised — full restart"
            )
        }
    }

    /** (#786) Impact shudder felt through the hull. */
    fun impactShudderAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playImpactShudder(-0.3f)
            return Localization.text(
                language,
                "اهتزاز الصوت عبر الهيكل عند اقتراب موجة انفجار",
                "Sound shuddering through the hull as a blast wave nears"
            )
        }
    }

    /** (#787) Wingman drone callout. */
    fun wingmanCallout(kind: String = "engaging"): String {
        synchronized(stateLock) {
            soundEngine?.playWingmanCallout()
            val line = when (kind) {
                "engaging" -> Localization.text(language, "المرافق الآلي: «أشتبك الآن، غطّني»", "Wingman: \"Engaging now, cover me\"")
                "covering" -> Localization.text(language, "المرافق الآلي: «تغطية مفعّلة، ابقَ خلفي»", "Wingman: \"Covering you, stay on my wing\"")
                else -> Localization.text(language, "المرافق الآلي: «أنا معك»", "Wingman: \"I'm with you\"")
            }
            return line
        }
    }

    /** (#788) Spectrum-scan ping distinct per planet class. */
    fun spectrumScanAudio(classId: Int): String {
        synchronized(stateLock) {
            soundEngine?.playSpectrumPing(classId)
            val label = when (classId % 8) {
                0 -> Localization.text(language, "صخري", "Rocky")
                1 -> Localization.text(language, "غازي", "Gas giant")
                2 -> Localization.text(language, "بركاني", "Volcanic")
                3 -> Localization.text(language, "جليدي", "Icy")
                4 -> Localization.text(language, "آثار", "Ruins")
                5 -> Localization.text(language, "قمر", "Moon")
                6 -> Localization.text(language, "محيطي", "Ocean")
                else -> Localization.text(language, "صحراوي", "Desert")
            }
            return Localization.text(language, "نغمة مسح الطيف: كوكب $label", "Spectrum ping: $label world")
        }
    }

    /** (#789) Thermal protection / cooling wings above 85% heat. */
    fun thermalProtectionAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playThermalWingDeploy()
            return Localization.text(
                language,
                "الحماية الحرارية مفعّلة وأجنحة التبريد مفتوحة (الحرارة ${player.heat.toInt()}%)",
                "Thermal protection engaged and cooling wings open (heat ${player.heat.toInt()}%)"
            )
        }
    }

    /** (#790) Docking, repair and missile-reload confirmations. */
    fun dockingAudioConfirm(): String {
        synchronized(stateLock) {
            soundEngine?.playDockingClamp()
            player.dockingClampsPlayed += 1
            return Localization.text(
                language,
                "مشابك الإرساء أُغلقت وتُعيد تعبئة الصواريخ (${player.dockingClampsPlayed})",
                "Docking clamps sealed and missiles reloading (${player.dockingClampsPlayed})"
            )
        }
    }

    /** (#792) Voice-stealing / ducking diagnostics. */
    fun audioMixingReport(): String {
        synchronized(stateLock) {
            val mixer = soundEngine?.mixer
            val played = mixer?.voicesPlayed?.get() ?: 0
            val stolen = mixer?.voicesStolen?.get() ?: 0
            player.audioSync.droppedVoices = stolen
            return Localization.text(
                language,
                "المزج: $played صوتاً مشغّلاً · $stolen مسروقاً · حد الأصوات ${soundEngine?.maxVoices ?: 0} · خفض ${String.format("%.2f", mixer?.lastDuckFactor ?: 1f)}",
                "Mixing: $played voices played · $stolen stolen · voice cap ${soundEngine?.maxVoices ?: 0} · duck ${String.format("%.2f", mixer?.lastDuckFactor ?: 1f)}"
            )
        }
    }

    /** (#793) Ambient-silence check under physical realism. */
    fun vacuumSilenceReport(): String {
        synchronized(stateLock) {
            val muted = player.vacuumRealismEnabled
            return Localization.text(
                language,
                if (muted) "الفضاء صامت: لا شرر ولا انفجارات خارجية — فقط أنظمة القمرة"
                else "الصوت السينمائي مفعّل: الانفجارات مسموعة خارج القمرة",
                if (muted) "Space is silent: no exterior sparks or explosions — only cockpit systems"
                else "Cinematic audio on: exterior explosions audible"
            )
        }
    }

    /** (#794) Gas-giant lightning thunder. */
    fun planetaryThunderAudio(): String {
        synchronized(stateLock) {
            soundEngine?.playThunder()
            player.thundersHeard += 1
            return Localization.text(
                language,
                "رعد برق كوكبي يهز الغلاف (${player.thundersHeard})",
                "Planetary lightning thunder rolling through the clouds (${player.thundersHeard})"
            )
        }
    }

    /** (#795) Proximity alert whose pulse accelerates with closeness. */
    fun proximityAlertAudio(urgencyPct: Float = 80f): String {
        synchronized(stateLock) {
            val u = urgencyPct.coerceIn(0f, 100f)
            soundEngine?.playProximityBeep(u)
            player.proximityBeeps += 1
            player.lastProximityAlertPct = u
            return Localization.text(
                language,
                "إنذار قرب: نبض ${(900 - u * 7).toInt()} مللي بين النغمات (إلحاح ${u.toInt()}%)",
                "Proximity alert: ${(900 - u * 7).toInt()} ms between beeps (urgency ${u.toInt()}%)"
            )
        }
    }

    /** (#799) Airlock landing sequence. */
    fun airlockLandingSequence(): String {
        synchronized(stateLock) {
            soundEngine?.playAirlockSeal()
            player.airlockSeals += 1
            return Localization.text(
                language,
                "ضغط هواء متساوٍ وانغلاق بوابات معدنية عند الهبوط على الرصيف",
                "Pressure equalising and metal gates sealing as you settle onto the pad"
            )
        }
    }

    /** (#800) Latency / frame-sync diagnostics and correction. */
    fun audioSyncReport(frameMs: Float = 16.67f): String {
        synchronized(stateLock) {
            val sync = player.audioSync
            sync.frameMs = frameMs
            sync.mixedBuffers += 1
            sync.latencyMs = (soundEngine?.mixer?.voicesPlayed?.get() ?: 0) * 0.02f + frameMs * 0.35f
            sync.sampleRate = 22050
            return Localization.text(
                language,
                "تزامن الصوت: ${String.format("%.1f", sync.latencyMs)} مللي مقابل إطار ${String.format("%.1f", frameMs)} مللي — ${if (sync.inSync) "متزامن" else "تأخير"}",
                "Audio sync: ${String.format("%.1f", sync.latencyMs)} ms vs ${String.format("%.1f", frameMs)} ms frame — ${if (sync.inSync) "in sync" else "lagging"}"
            )
        }
    }

    /** Section 16 per-frame director: adapts music, ambience and mixers to the world. */
    private fun updateSection16Audio(dt: Float, sys: StarSystem) {
        val d = player.musicDirector
        // Combat detection drives the adaptive score (#752)
        val nearbyThreat = sys.enemies.any { it.pos.distanceTo(player.pos) < 60_000.0 }
        val targetIntensity = when {
            nearbyThreat -> 90f
            sys.starKind == StarKind.BLACK_HOLE -> 65f
            sys.planets.any { it.type == PlanetType.RUINS } -> 45f
            else -> 25f
        }
        d.intensityPct += (targetIntensity - d.intensityPct) * (dt * 0.8f).coerceIn(0f, 1f)
        if (d.crossfadePct > 0f) {
            d.crossfadePct = (d.crossfadePct - dt * 40f).coerceAtLeast(0f)
            if (d.crossfadePct <= 0f) d.mood = d.targetMood
        }
        if (d.timeStretchPct > 0f) d.timeStretchPct = (d.timeStretchPct - dt * 44f).coerceAtLeast(0f)

        // Radio playback clock (#779)
        if (player.radioPlaying) {
            val tracks = currentRadioTracks()
            val track = tracks[player.currentRadioTrackIndex % tracks.size]
            track.elapsedSec += dt
            if (track.elapsedSec >= track.durationSec) {
                track.elapsedSec = 0f
                player.currentRadioTrackIndex = (player.currentRadioTrackIndex + 1) % tracks.size
                player.radioTracksPlayed += 1
            }
            player.radioSignalStrengthPct = 85f + (kotlin.math.sin(totalTime * 0.7f) * 10f).toFloat()
        }

        // Proximity alerts (#795)
        val nearestRock = sys.asteroids.minOfOrNull { (it.pos.distanceTo(player.pos) - it.radiusMeters).toDouble() }
        if (nearestRock != null && nearestRock < 3_000.0) {
            val urgency = (100f - nearestRock / 30.0).toFloat().coerceIn(0f, 100f)
            player.lastProximityAlertPct = urgency
            if (urgency > 55f && player.frameTimeMsEma < 40f) {
                soundEngine?.playProximityBeep(urgency)
                player.proximityBeeps += 1
            }
        }

        // Frame-clock audio sync (#800)
        player.audioSync.frameMs = player.frameTimeMsEma
        player.audioSync.droppedVoices = soundEngine?.mixer?.voicesStolen?.get() ?: 0
        player.audioSync.latencyMs = player.frameTimeMsEma * 0.35f
        val mixer = soundEngine?.mixer
        if (mixer != null) {
            mixer.setBusVolume(AudioBus.MASTER, player.masterVolumePct)
            mixer.setBusVolume(AudioBus.MUSIC, player.musicVolumePct)
            mixer.setBusVolume(AudioBus.SFX, player.sfxVolumePct)
            mixer.setBusVolume(AudioBus.SHIP_AI, player.shipAiVolumePct)
            mixer.setBusVolume(AudioBus.AMBIENCE, player.ambienceVolumePct)
            mixer.setBusVolume(AudioBus.RADIO, player.radioVolumePct)
            mixer.setBusVolume(AudioBus.UI, player.uiVolumePct)
            mixer.vacuumMuffled = player.vacuumMuffledActive
            mixer.nightMode = player.nightModeAudio
            mixer.dynamicRangePct = player.dynamicRangePct
            mixer.outputMode = player.audioOutputMode
            mixer.vacuumRealism = player.vacuumRealismEnabled
        }
        soundEngine?.maxVoices = when {
            d.intensityPct > 70f -> 12
            player.frameTimeMsEma > 34f -> 6
            else -> 10
        }
        // Doppler fly-by for fast passing hostiles (#760)
        if (nearbyThreat && player.dopplerFlyBys < 400) {
            val fast = sys.enemies.firstOrNull { it.vel.length() > 250f && it.pos.distanceTo(player.pos) < 12_000.0 }
            if (fast != null) {
                player.dopplerFlyBys += 1
                soundEngine?.playDopplerPass(240f, (fast.pos.x - player.pos.x).toFloat().coerceIn(-1f, 1f))
            }
        }
    }


    // =========================================================================
    // Section 17: UI, Gameplay Flow & Controls (801-850)
    // =========================================================================

    /** (#801) Builds the interactive 3D galaxy map catalogue from the real galaxy. */
    fun ensureGalaxyMapData() {
        synchronized(stateLock) {
            if (player.mapStars.isNotEmpty()) return
            for (sys in storySystems) {
                player.mapStars.add(
                    GalaxyMapStar(
                        summarySeed = sys.seed,
                        index = sys.index,
                        nameAr = sys.nameAr,
                        nameEn = sys.nameEn,
                        pos = sys.galPosLy,
                        starKind = sys.starKind,
                        dangerLevel = sys.dangerLevel,
                        economyId = "ECON_${sys.index % 5}",
                        securityLevel = (10 - sys.dangerLevel).coerceIn(1, 10),
                        factionId = if (sys.index % 4 == 0) "PIRATE" else "ALLIANCE",
                        explored = sys.index == 0 || player.discoveries.any { it.systemNameEn == sys.nameEn }
                    )
                )
            }
        }
    }

    /** (#801, #830) Drag to rotate / pinch to zoom the 3D map. */
    fun rotateGalaxyMap(dx: Float, dy: Float, zoomFactor: Float = 1f): String {
        synchronized(stateLock) {
            ensureGalaxyMapData()
            player.mapCamera.rotate(dx, dy)
            if (zoomFactor != 1f) player.mapCamera.zoomBy(zoomFactor)
            return Localization.text(
                language,
                "خريطة ثلاثية الأبعاد: دوران ${Math.toDegrees(player.mapCamera.yawRad.toDouble()).toInt()}° · ميل ${(player.mapCamera.pitchRad * 57.3f).toInt()}° · تكبير ${String.format("%.2f", player.mapCamera.zoom)}×",
                "3D map: yaw ${Math.toDegrees(player.mapCamera.yawRad.toDouble()).toInt()}° · pitch ${(player.mapCamera.pitchRad * 57.3f).toInt()}° · zoom ${String.format("%.2f", player.mapCamera.zoom)}×"
            )
        }
    }

    /** (#801) Search the galaxy by name. */
    fun searchGalaxyMap(query: String): String {
        synchronized(stateLock) {
            ensureGalaxyMapData()
            player.mapFilter.searchQuery = query
            player.mapSearches += 1
            val q = query.trim().lowercase()
            val hits = player.mapStars.filter {
                q.isNotEmpty() && (it.nameEn.lowercase().contains(q) || it.nameAr.contains(query.trim()))
            }
            soundEngine?.playMapHoverTone(if (hits.isEmpty()) "danger" else "star")
            if (hits.isEmpty()) {
                return Localization.text(language, "لا نتائج لـ «$query»", "No systems match \"$query\"")
            }
            player.mapCamera.selectedSeed = hits.first().summarySeed
            return Localization.text(
                language,
                "${hits.size} نتيجة — أوّلها ${hits.first().nameAr} (${String.format("%.1f ly", player.mapStars.first().pos.distanceTo(hits.first().pos))})",
                "${hits.size} matches — first is ${hits.first().nameEn} (${String.format("%.1f ly", player.mapStars.first().pos.distanceTo(hits.first().pos))})"
            )
        }
    }

    /** (#802) Smart filters: star kind, economy, security, faction, unexplored. */
    fun setGalaxyMapFilter(kind: String, value: String): String {
        synchronized(stateLock) {
            ensureGalaxyMapData()
            val f = player.mapFilter
            when (kind) {
                "star" -> f.starKindFilter = value
                "economy" -> f.economyFilter = value
                "security" -> f.securityFilter = value
                "faction" -> f.factionFilter = value
                "unexplored" -> f.unexploredOnly = value == "ON"
                "sort" -> f.sortMode = value
                "route" -> f.routeHighlight = value == "ON"
            }
            val visible = player.mapStars.count { f.matches(it) }
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                "فلتر الخريطة: $visible نظاماً من ${player.mapStars.size} (نجم ${f.starKindFilter} · اقتصاد ${f.economyFilter} · أمان ${f.securityFilter}${if (f.unexploredOnly) " · غير مستكشَف فقط" else ""})",
                "Map filter: $visible of ${player.mapStars.size} systems (star ${f.starKindFilter} · economy ${f.economyFilter} · security ${f.securityFilter}${if (f.unexploredOnly) " · unexplored only" else ""})"
            )
        }
    }

    /** (#803, #822) Multi-hop route planner with the last fuel-star marker. */
    fun planJumpRoute(targetSeed: Long): String {
        synchronized(stateLock) {
            ensureGalaxyMapData()
            val from = player.mapStars.firstOrNull { it.summarySeed == currentSystem().seed }
                ?: player.mapStars.firstOrNull()
            val to = player.mapStars.firstOrNull { it.summarySeed == targetSeed } ?: player.mapStars.lastOrNull()
            if (from == null || to == null || from.summarySeed == to.summarySeed) {
                return Localization.text(language, "حدّد نظاماً مختلفاً كوجهة", "Pick a different destination system")
            }
            // Greedy nearest-neighbour hops limited by jump range
            val maxJumpLy = 24.0 * (1.0 + player.fuel / 200.0)
            val route = JumpRoute()
            route.hops.add(from.summarySeed)
            var cursor: GalaxyMapStar = from
            var guard = 0
            val visited = HashSet<Long>()
            visited.add(from.summarySeed)
            while (cursor.summarySeed != to.summarySeed && guard < 24) {
                guard++
                val remaining = cursor.pos.distanceTo(to.pos)
                val candidates = player.mapStars
                    .filter { !visited.contains(it.summarySeed) }
                    .filter { cursor.pos.distanceTo(it.pos) <= maxJumpLy }
                val next = candidates.minByOrNull { it.pos.distanceTo(to.pos) + if (remaining < maxJumpLy) -1_000.0 else 0.0 }
                if (next == null) {
                    // Jump as far as possible toward the target
                    val far = player.mapStars
                        .filter { !visited.contains(it.summarySeed) }
                        .minByOrNull { it.pos.distanceTo(to.pos) }
                    if (far == null) break
                    route.hops.add(far.summarySeed)
                    visited.add(far.summarySeed)
                    cursor = far
                } else {
                    route.hops.add(next.summarySeed)
                    visited.add(next.summarySeed)
                    cursor = next
                }
                if (cursor.pos.distanceTo(to.pos) > remaining) break
            }
            if (route.hops.lastOrNull() != to.summarySeed) route.hops.add(to.summarySeed)
            var total = 0.0
            for (i in 1 until route.hops.size) {
                val a = player.mapStars.firstOrNull { it.summarySeed == route.hops[i - 1] }
                val b = player.mapStars.firstOrNull { it.summarySeed == route.hops[i] }
                if (a != null && b != null) total += a.pos.distanceTo(b.pos)
            }
            route.totalLy = total.toFloat()
            route.fuelNeededPct = (total / 4.2).toFloat().coerceIn(1f, 400f)
            val fuelStar = player.mapStars
                .filter { it.starKind == StarKind.NORMAL || it.starKind == StarKind.RED_SUPERGIANT }
                .minByOrNull { it.pos.distanceTo(to.pos) }
            route.lastFuelStarSeed = fuelStar?.summarySeed ?: -1L
            route.lastFuelStarName = fuelStar?.let { Localization.text(language, it.nameAr, it.nameEn) } ?: ""
            player.jumpRoute = route
            player.mapCamera.targetSeed = targetSeed
            player.routePlansComputed += 1
            soundEngine?.playUiVoice("confirm")
            return Localization.text(
                language,
                "مسار ${route.hopCount} قفزة · ${String.format("%.1f", route.totalLy)} سنة ضوئية · وقود ${route.fuelNeededPct.toInt()}% · آخر نجم تزوّد: ${route.lastFuelStarName}",
                "${route.hopCount}-hop route · ${String.format("%.1f", route.totalLy)} ly · fuel ${route.fuelNeededPct.toInt()}% · last fuel star: ${route.lastFuelStarName}"
            )
        }
    }

    /** (#847) Record / render the glowing blue historic route on the map. */
    fun recordHistoricTrail(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (player.historicTrail.none { it.seed == sys.seed }) {
                player.historicTrail.add(
                    HistoricTrailPoint(sys.seed, sys.nameAr, sys.nameEn, sys.galPosLy, player.campaignDay)
                )
            }
            return Localization.text(
                language,
                "المسار التاريخي: ${player.historicTrail.size} نظاماً زرته مرسومة بخط أزرق متوهج",
                "Historic trail: ${player.historicTrail.size} visited systems drawn as a glowing blue line"
            )
        }
    }

    /** (#804) 3D spherical sensor radar — full vertical separation, not flat. */
    fun sphericalRadarReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val blips = ArrayList<RadarBlip>(16)
            for (e in sys.enemies.take(8)) {
                val rel = (e.pos - player.pos)
                val range = 60_000.0
                blips.add(
                    RadarBlip(
                        dx = (rel.x / range).toFloat().coerceIn(-1f, 1f),
                        dy = (rel.y / range).toFloat().coerceIn(-1f, 1f),
                        dz = (rel.z / range).toFloat().coerceIn(-1f, 1f),
                        color = android.graphics.Color.rgb(248, 113, 113),
                        size = 6f
                    )
                )
            }
            for (p in sys.planets.take(6)) {
                val rel = (p.pos - player.pos)
                val range = 400_000.0
                blips.add(
                    RadarBlip(
                        dx = (rel.x / range).toFloat().coerceIn(-1f, 1f),
                        dy = (rel.y / range).toFloat().coerceIn(-1f, 1f),
                        dz = (rel.z / range).toFloat().coerceIn(-1f, 1f),
                        color = android.graphics.Color.rgb(56, 189, 248),
                        size = 4f
                    )
                )
            }
            player.radarBlipsCount = blips.size
            return Localization.text(
                language,
                "رادار كروي ثلاثي الأبعاد: ${blips.size} هدفاً بفصل رأسي حقيقي (فوقك/تحتك)",
                "3D spherical radar: ${blips.size} contacts with true vertical separation (above/below you)"
            )
        }
    }

    /** (#844) Radar contrast between plain and crystal-rich asteroids. */
    fun asteroidCrystalRadar(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val rich = sys.asteroids.count { it.oreType == ResourceType.PLASMA_CRYSTAL || it.oreType == ResourceType.DARK_MATTER }
            player.radarBlipsCount = rich
            return Localization.text(
                language,
                "على الرادار: $rich كويكباً مشبعاً ببلورات نادرة (إطار ذهبي مزدوج) مقابل الكويكبات العادية (إطار رمادي)",
                "Radar: $rich crystal-rich asteroids (double gold ring) versus plain rocks (grey ring)"
            )
        }
    }

    /** (#805, #825) Target wireframe hologram with shield/hull/systems. */
    fun targetHologramReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val enemy = sys.enemies.minByOrNull { it.pos.distanceTo(player.pos) }
            val holo = player.targetHologram
            if (enemy == null) {
                holo.targetId = null
                holo.targetName = ""
                holo.hullPct = 0f
                holo.shieldPct = 0f
                return Localization.text(language, "لا هدف مشتبك لعرض مجسمه", "No engaged target to hologram")
            }
            holo.targetId = enemy.id
            holo.targetName = Localization.text(language, enemy.nameAr, enemy.nameEn)
            holo.hullPct = (enemy.hp / enemy.maxHp.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f)
            holo.shieldPct = (enemy.shield / enemy.maxShield.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f)
            holo.rotationRad = (holo.rotationRad + 0.35f) % 6.2832f
            holo.disabledSystems = listOf(enemy.enginesHp, enemy.shieldsGenHp, enemy.weaponsHp).count { it <= 0f }
            holo.distanceMeters = enemy.pos.distanceTo(player.pos)
            holo.inLaserRange = holo.distanceMeters < 4_000.0
            holo.inMissileRange = holo.distanceMeters < 18_000.0
            return Localization.text(
                language,
                "مجسم ${holo.targetName}: هيكل ${holo.hullPct.toInt()}% · درع ${holo.shieldPct.toInt()}% · ${holo.disabledSystems} أنظمة معطلة · ${if (holo.inLaserRange) "داخل مدى الليزر" else "خارج مدى الليزر"}",
                "${holo.targetName} hologram: hull ${holo.hullPct.toInt()}% · shield ${holo.shieldPct.toInt()}% · ${holo.disabledSystems} systems offline · ${if (holo.inLaserRange) "in laser range" else "out of laser range"}"
            )
        }
    }

    /** (#806) External gamepad connection + rebinding. */
    fun connectGamepad(connected: Boolean): String {
        synchronized(stateLock) {
            player.gamepadConnected = connected
            soundEngine?.playUiVoice(if (connected) "confirm" else "cancel")
            return Localization.text(
                language,
                if (connected) "ذارع تحكم متصل — ${player.gamepadBindings.size} زراً قابلاً لإعادة التخصيص"
                else "ذارع التحكم غير متصل",
                if (connected) "Controller connected — ${player.gamepadBindings.size} rebindable buttons"
                else "Controller disconnected"
            )
        }
    }

    /** (#806) Rebind one gamepad button. */
    fun rebindGamepadButton(button: String, action: String, actionAr: String, actionEn: String): String {
        synchronized(stateLock) {
            val binding = player.gamepadBindings.firstOrNull { it.button.equals(button, ignoreCase = true) }
                ?: return Localization.text(language, "لا يوجد زر باسم $button", "No button named $button")
            binding.action = action
            binding.actionAr = actionAr
            binding.actionEn = actionEn
            return Localization.text(
                language,
                "زر ${binding.button} → ${binding.actionAr}",
                "Button ${binding.button} → ${binding.actionEn}"
            )
        }
    }

    /** (#807) HUD layout editor: move / resize / fade elements. */
    fun editHudElement(id: String, xPct: Float, yPct: Float, scalePct: Float = -1f, opacityPct: Float = -1f, visible: Boolean = true): String {
        synchronized(stateLock) {
            val el = player.hudElements.firstOrNull { it.id == id }
                ?: return Localization.text(language, "عنصر واجهة غير معروف: $id", "Unknown HUD element: $id")
            el.xPct = xPct.coerceIn(0f, 1f)
            el.yPct = yPct.coerceIn(0f, 1f)
            if (scalePct >= 0f) el.scalePct = scalePct.coerceIn(50f, 200f)
            if (opacityPct >= 0f) el.opacityPct = opacityPct.coerceIn(20f, 100f)
            el.visible = visible
            player.hudLayoutEditorOpen = true
            return Localization.text(
                language,
                "${el.labelAr}: (${(el.xPct * 100).toInt()}%, ${(el.yPct * 100).toInt()}%) حجم ${el.scalePct.toInt()}% شفافية ${el.opacityPct.toInt()}%",
                "${el.labelEn}: (${(el.xPct * 100).toInt()}%, ${(el.yPct * 100).toInt()}%) scale ${el.scalePct.toInt()}% opacity ${el.opacityPct.toInt()}%"
            )
        }
    }

    /** (#808, #810) Switch the flight control scheme. */
    fun setControlScheme(scheme: ControlScheme): String {
        synchronized(stateLock) {
            player.controlScheme = scheme
            soundEngine?.playUiVoice("tab")
            return Localization.text(
                language,
                "نمط التحكم: ${scheme.nameAr}",
                "Control scheme: ${scheme.nameEn}"
            )
        }
    }

    /** (#810) Gyro calibration, response curves and axis inversion. */
    fun calibrateControls(sensitivityPct: Float, deadzonePct: Float, invertY: Boolean, pitchCurve: Float, yawCurve: Float, rollCurve: Float): String {
        synchronized(stateLock) {
            player.gyroSensitivityPct = sensitivityPct.coerceIn(0f, 100f)
            player.gamepadDeadzonePct = deadzonePct.coerceIn(0f, 40f)
            player.invertYAxis = invertY
            player.pitchCurvePct = pitchCurve.coerceIn(0f, 100f)
            player.yawCurvePct = yawCurve.coerceIn(0f, 100f)
            player.rollCurvePct = rollCurve.coerceIn(0f, 100f)
            gyroEnabled = player.gyroSensitivityPct > 5f
            return Localization.text(
                language,
                "معايرة: حساسية ${player.gyroSensitivityPct.toInt()}% · منطقة ميتة ${player.gamepadDeadzonePct.toInt()}% · عكس Y ${if (invertY) "مفعّل" else "مطفأ"} · منحنيات ${pitchCurve.toInt()}/${yawCurve.toInt()}/${rollCurve.toInt()}",
                "Calibrated: sensitivity ${player.gyroSensitivityPct.toInt()}% · deadzone ${player.gamepadDeadzonePct.toInt()}% · invert Y ${if (invertY) "on" else "off"} · curves ${pitchCurve.toInt()}/${yawCurve.toInt()}/${rollCurve.toInt()}"
            )
        }
    }

    /** (#834) Save the current bindings as a named control profile. */
    fun saveControlProfile(nameAr: String, nameEn: String): String {
        synchronized(stateLock) {
            val id = "prof_${player.controlProfiles.size}_${player.campaignDay}"
            val prof = ControlProfile(
                id = id,
                nameAr = nameAr.ifBlank { "ملف ${player.controlProfiles.size + 1}" },
                nameEn = nameEn.ifBlank { "Profile ${player.controlProfiles.size + 1}" },
                scheme = player.controlScheme,
                sensitivityPct = player.gyroSensitivityPct,
                deadzonePct = player.gamepadDeadzonePct,
                invertY = player.invertYAxis,
                pitchCurvePct = player.pitchCurvePct,
                yawCurvePct = player.yawCurvePct,
                rollCurvePct = player.rollCurvePct,
                hudScalePct = player.hudScalePct,
                hudOpacityPct = player.hudOpacityPct,
                thumbsBothSides = player.controlScheme == ControlScheme.TOUCH_AIM,
                gyroAssistPct = player.gyroSensitivityPct
            )
            player.controlProfiles.add(prof)
            player.activeControlProfileId = id
            return Localization.text(
                language,
                "حُفظ ملف التحكم «${prof.nameAr}» (${player.controlProfiles.size} ملفات)",
                "Saved control profile \"${prof.nameEn}\" (${player.controlProfiles.size} profiles)"
            )
        }
    }

    /** (#834) Load a saved control profile. */
    fun loadControlProfile(id: String): String {
        synchronized(stateLock) {
            val prof = player.controlProfiles.firstOrNull { it.id == id }
                ?: return Localization.text(language, "ملف التحكم غير موجود", "Control profile not found")
            player.activeControlProfileId = id
            player.controlScheme = prof.scheme
            player.gyroSensitivityPct = prof.sensitivityPct
            player.gamepadDeadzonePct = prof.deadzonePct
            player.invertYAxis = prof.invertY
            player.pitchCurvePct = prof.pitchCurvePct
            player.yawCurvePct = prof.yawCurvePct
            player.rollCurvePct = prof.rollCurvePct
            player.hudScalePct = prof.hudScalePct
            player.hudOpacityPct = prof.hudOpacityPct
            gyroEnabled = prof.sensitivityPct > 5f
            return Localization.text(
                language,
                "حُمّل ملف «${prof.nameAr}» — ${prof.scheme.nameAr}",
                "Loaded \"${prof.nameEn}\" — ${prof.scheme.nameEn}"
            )
        }
    }

    /** (#809) Set the throttle slider directly (-1.0 .. 1.0). */
    fun setThrottlePercent(pct: Float): String {
        synchronized(stateLock) {
            throttle = (pct / 100f).coerceIn(-1f, 1f)
            return Localization.text(
                language,
                "الخانق ${(throttle * 100).toInt()}% ${if (throttle < 0f) "(كبح/رجوع)" else ""}",
                "Throttle ${(throttle * 100).toInt()}% ${if (throttle < 0f) "(brake/reverse)" else ""}"
            )
        }
    }

    /** (#811) Open / close a diegetic MFD panel inside the cockpit. */
    fun toggleMfdPanel(id: String): String {
        synchronized(stateLock) {
            val panel = player.mfdPanels.firstOrNull { it.id == id }
                ?: return Localization.text(language, "لوحة غير معروفة", "Unknown panel")
            panel.open = !panel.open
            soundEngine?.playUiVoice(if (panel.open) "confirm" else "cancel")
            return Localization.text(
                language,
                "شاشة ${panel.titleAr}: ${if (panel.open) "مفتوحة داخل القمرة" else "مغلقة"}",
                "${panel.titleEn} MFD: ${if (panel.open) "open in the cockpit" else "closed"}"
            )
        }
    }

    /** (#811) Cycle the MFD page inside an open panel. */
    fun cycleMfdPage(id: String): String {
        synchronized(stateLock) {
            val panel = player.mfdPanels.firstOrNull { it.id == id } ?: return ""
            panel.page = (panel.page + 1) % 4
            panel.open = true
            return Localization.text(
                language,
                "${panel.titleAr} — صفحة ${panel.page + 1}/4",
                "${panel.titleEn} — page ${panel.page + 1}/4"
            )
        }
    }

    /** (#812) Off-screen directional arrows toward key targets. */
    fun offScreenArrowsReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.offScreenArrows.clear()
            for (e in sys.enemies.take(3)) {
                val rel = (e.pos - player.pos)
                val ang = Math.atan2(rel.y, rel.x).toFloat()
                player.offScreenArrows.add(
                    OffScreenArrow(
                        e.id, Localization.text(language, e.nameAr, e.nameEn), ang, true,
                        String.format("%.1f km", e.pos.distanceTo(player.pos) / 1000.0)
                    )
                )
            }
            sys.stations.take(2).forEach { st ->
                val rel = (st.pos - player.pos)
                player.offScreenArrows.add(
                    OffScreenArrow(
                        st.id, Localization.text(language, st.nameAr, st.nameEn),
                        Math.atan2(rel.y, rel.x).toFloat(), false,
                        String.format("%.1f km", st.pos.distanceTo(player.pos) / 1000.0)
                    )
                )
            }
            return Localization.text(
                language,
                "${player.offScreenArrows.size} أسهم اتجاهية خارج الشاشة (أحمر عدو · أخضر صديق)",
                "${player.offScreenArrows.size} off-screen arrows (red hostile · green friendly)"
            )
        }
    }

    /** (#813) Prograde / retrograde velocity vector markers. */
    fun flightVectorMarkers(): String {
        synchronized(stateLock) {
            val speed = player.vel.length()
            val prograde = if (speed > 1.0) player.vel.normalized() else Vec3d.FORWARD
            val retrograde = if (speed > 1.0) (player.vel * -1.0).normalized() else Vec3d.FORWARD
            return Localization.text(
                language,
                "مؤشر المسار: تقدّمي (${String.format("%.2f, %.2f, %.2f", prograde.x, prograde.y, prograde.z)}) · تراجعي (${String.format("%.2f, %.2f, %.2f", retrograde.x, retrograde.y, retrograde.z)}) بسرعة ${speed.toInt()} م/ث",
                "Vector markers: prograde (${String.format("%.2f, %.2f, %.2f", prograde.x, prograde.y, prograde.z)}) · retrograde (${String.format("%.2f, %.2f, %.2f", retrograde.x, retrograde.y, retrograde.z)}) at ${speed.toInt()} m/s"
            )
        }
    }

    /** (#814) Side-by-side comparison of two hulls. */
    fun compareShips(a: ShipHullType, b: ShipHullType): String {
        synchronized(stateLock) {
            return Localization.text(
                language,
                "${a.nameAr} ↔ ${b.nameAr}\n" +
                    "سرعة: ${a.baseMaxSpeed.toInt()} vs ${b.baseMaxSpeed.toInt()} · هيكل: ${a.baseHull.toInt()} vs ${b.baseHull.toInt()} · درع: ${a.baseShield.toInt()} vs ${b.baseShield.toInt()}\n" +
                    "شحن: ${a.baseCargo} vs ${b.baseCargo} · صواريخ: ${a.missileCap} vs ${b.missileCap} · كتلة: ${a.dryMassTons.toInt()} vs ${b.dryMassTons.toInt()} طن",
                "${a.nameEn} ↔ ${b.nameEn}\n" +
                    "Speed: ${a.baseMaxSpeed.toInt()} vs ${b.baseMaxSpeed.toInt()} · Hull: ${a.baseHull.toInt()} vs ${b.baseHull.toInt()} · Shield: ${a.baseShield.toInt()} vs ${b.baseShield.toInt()}\n" +
                    "Cargo: ${a.baseCargo} vs ${b.baseCargo} · Missiles: ${a.missileCap} vs ${b.missileCap} · Mass: ${a.dryMassTons.toInt()} vs ${b.dryMassTons.toInt()} t"
            )
        }
    }

    /** (#815) Rotating 3D preview of a hull in the shipyard tab. */
    fun previewShip3D(hull: ShipHullType, rotationDeg: Float = 45f): String {
        synchronized(stateLock) {
            player.shipPreviewHull = hull.name
            player.shipPreviewRotationDeg = rotationDeg
            return Localization.text(
                language,
                "معاينة دوّارة: ${hull.nameAr} بزاوية ${rotationDeg.toInt()}° (اسحب للتدوير 360°)",
                "Rotating preview: ${hull.nameEn} at ${rotationDeg.toInt()}° (drag for a full 360°)"
            )
        }
    }

    /** (#816) Tap-to-lock a target directly in the 3D world. */
    fun tapToLock(screenX: Float, screenY: Float): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val enemy = sys.enemies.minByOrNull { it.pos.distanceTo(player.pos) }
                ?: return Localization.text(language, "لا هدف تحت النقرة", "No target under the tap")
            lockedTargetId = enemy.id
            player.tapLocks += 1
            player.targetingMode = "TAP_LOCK"
            soundEngine?.playTargetLock()
            return Localization.text(
                language,
                "قُفل الهدف بالنقر: ${enemy.nameAr} على بعد ${(enemy.pos.distanceTo(player.pos) / 1000).toInt()} كم",
                "Tap-locked: ${enemy.nameEn} at ${(enemy.pos.distanceTo(player.pos) / 1000).toInt()} km"
            )
        }
    }

    /** (#817) Interactive flight academy tutorial. */
    fun ensureAcademy() {
        synchronized(stateLock) {
            if (player.academySteps.isNotEmpty()) return
            player.academySteps.addAll(
                listOf(
                    AcademyStep(0, "أساسيات الدفع", "Throttle basics", "ارفع الخانق إلى 50%", "Raise throttle to 50%", "THROTTLE_50"),
                    AcademyStep(1, "الدوران والميلان", "Pitch & yaw", "استخدم العصا للدوران", "Use the stick to turn", "TURN"),
                    AcademyStep(2, "السوبركروز", "Supercruise", "فعّل السوبركروز", "Engage supercruise", "SUPERCRUISE"),
                    AcademyStep(3, "القتال الأساسي", "Basic combat", "أطلق الليزر على هدف", "Fire lasers at a target", "FIRE"),
                    AcademyStep(4, "التعدين", "Mining", "عدّن كويكباً واحداً", "Mine one asteroid", "MINE"),
                    AcademyStep(5, "الرسو", "Docking", "اطلب إذن الرسو", "Request docking clearance", "DOCK")
                )
            )
        }
    }

    /** (#817) Start the flight academy. */
    fun startFlightAcademy(): String {
        synchronized(stateLock) {
            ensureAcademy()
            player.academyActive = true
            player.academyIndex = 0
            player.academyCompleted = false
            return Localization.text(
                language,
                "بدأت أكاديمية الطيران: 6 دروس عملية",
                "Flight academy started: six hands-on lessons"
            )
        }
    }

    /** (#817) Complete the current academy lesson. */
    fun completeAcademyStep(action: String = ""): String {
        synchronized(stateLock) {
            ensureAcademy()
            if (!player.academyActive) return Localization.text(language, "الأكاديمية غير مفعّلة", "Academy not active")
            val step = player.academySteps.getOrNull(player.academyIndex)
                ?: return Localization.text(language, "أُكملت كل الدروس", "All lessons complete")
            if (action.isNotBlank() && action != step.requiredAction) {
                step.attempts += 1
                return Localization.text(
                    language,
                    "ليس بعد — المطلوب: ${step.promptAr}",
                    "Not yet — required: ${step.promptEn}"
                )
            }
            step.completed = true
            player.academyIndex += 1
            if (player.academyIndex >= player.academySteps.size) {
                player.academyCompleted = true
                player.academyActive = false
                player.academyLessonRewards += 1
                soundEngine?.playLevelUpFanfare()
                return Localization.text(
                    language,
                    "أكملت أكاديمية الطيران! مكافأة 5,000 CR",
                    "Flight academy complete! 5,000 CR reward"
                )
            }
            val next = player.academySteps[player.academyIndex]
            return Localization.text(
                language,
                "درس مكتمل ✓ — التالي: ${next.promptAr}",
                "Lesson complete ✓ — next: ${next.promptEn}"
            )
        }
    }

    /** (#818) Colour-blind accessibility palettes + flicker reduction. */
    fun setAccessibility(colourblind: ColorblindMode, textScale: TextScalePreset, reduceFlicker: Boolean, reduceShake: Boolean): String {
        synchronized(stateLock) {
            player.colorblindMode = colourblind
            player.textScalePreset = textScale
            player.reduceFlicker = reduceFlicker
            player.reduceScreenShake = reduceShake
            soundEngine?.playUiVoice("confirm")
            return Localization.text(
                language,
                "إتاحة: ${colourblind.nameAr} · نص ${textScale.nameAr} · وميض ${if (reduceFlicker) "مخفّض" else "عادي"}",
                "Accessibility: ${colourblind.nameEn} · text ${textScale.nameEn} · flicker ${if (reduceFlicker) "reduced" else "normal"}"
            )
        }
    }

    /** (#819) Text scaling with comfortable line spacing. */
    fun adjustTextScale(delta: Int): String {
        synchronized(stateLock) {
            val all = TextScalePreset.entries
            val idx = (all.indexOf(player.textScalePreset) + delta).coerceIn(0, all.size - 1)
            player.textScalePreset = all[idx]
            return Localization.text(
                language,
                "حجم النص: ${player.textScalePreset.nameAr} (${(player.textScalePreset.scale * 100).toInt()}% · تباعد ${String.format("%.2f", player.textScalePreset.lineSpacingMult)})",
                "Text size: ${player.textScalePreset.nameEn} (${(player.textScalePreset.scale * 100).toInt()}% · spacing ${String.format("%.2f", player.textScalePreset.lineSpacingMult)})"
            )
        }
    }

    /** (#820) Mission / market filtering, searching and sorting. */
    fun filterMissions(query: String, sortBy: String): String {
        synchronized(stateLock) {
            val q = query.trim().lowercase()
            var list = missions.filter {
                q.isEmpty() || it.titleEn.lowercase().contains(q) || it.titleAr.contains(query.trim())
            }
            list = when (sortBy) {
                "PROFIT" -> list.sortedByDescending { it.rewardCredits }
                "DISTANCE" -> list.sortedBy {
                    storySystems.getOrNull(it.targetSystemIndex)?.galPosLy?.distanceTo(player.pos) ?: Double.MAX_VALUE
                }
                else -> list
            }
            return Localization.text(
                language,
                "المهام: ${list.size} نتيجة (ترتيب $sortBy) — أعلى ربح ${list.maxOfOrNull { it.rewardCredits } ?: 0} CR",
                "Missions: ${list.size} results (sorted by $sortBy) — top reward ${list.maxOfOrNull { it.rewardCredits } ?: 0} CR"
            )
        }
    }

    /** (#821) Comprehensive pilot career stats window. */
    fun careerStatsReport(): String {
        synchronized(stateLock) {
            val s = player.careerStats
            s.hoursFlown = totalTime / 3600f
            s.netWorthCredits = player.credits + player.usedCargo() * 420
            s.distanceLy = player.careerStats.distanceLy
            s.shipsDestroyed = player.careerStats.shipsDestroyed
            s.jumpsMade = player.careerStats.jumpsMade
            s.asteroidsMined = player.careerStats.asteroidsMined
            s.creditsEarned = player.scienceCreditsEarned
            s.topSpeedMs = maxOf(s.topSpeedMs, player.vel.length())
            s.missionsCompleted = player.careerStats.missionsCompleted
            return Localization.text(
                language,
                "مسيرة الطيار (${s.rankTitle()}):\n" +
                    "أعلى سرعة ${s.topSpeedMs.toInt()} م/ث · أطول رحلة ${String.format("%.1f", s.longestTripLy)} ly · صافي الثروة ${s.netWorthCredits} CR\n" +
                    "سفن مدمّرة ${s.shipsDestroyed} · ساعات ${String.format("%.1f", s.hoursFlown)} · قفزات ${s.jumpsMade} · كويكبات ${s.asteroidsMined}",
                "Pilot career (${s.rankTitle()}):\n" +
                    "Top speed ${s.topSpeedMs.toInt()} m/s · longest trip ${String.format("%.1f", s.longestTripLy)} ly · net worth ${s.netWorthCredits} CR\n" +
                    "Ships destroyed ${s.shipsDestroyed} · hours ${String.format("%.1f", s.hoursFlown)} · jumps ${s.jumpsMade} · asteroids ${s.asteroidsMined}"
            )
        }
    }

    /** (#823) One-tap clean HUD for screenshots. */
    fun toggleCleanHud(): String {
        synchronized(stateLock) {
            player.cleanHudActive = !player.cleanHudActive
            player.cleanHudTimer = if (player.cleanHudActive) 6f else 0f
            return Localization.text(
                language,
                if (player.cleanHudActive) "واجهة نظيفة — كل العناصر مخفية (تُستعاد بعد 6 ثوان)"
                else "الواجهة عادت للظهور",
                if (player.cleanHudActive) "Clean HUD — all overlays hidden (returns in 6s)"
                else "HUD restored"
            )
        }
    }

    /** (#824) Non-intrusive toast + scrollable comms history. */
    fun pushToast(textAr: String, textEn: String, severity: String = "INFO", icon: String = "•"): String {
        synchronized(stateLock) {
            player.toasts.add(ToastMessage(player.toastSeq++, textAr, textEn, severity, icon = icon))
            while (player.toasts.size > 6) player.toasts.removeAt(0)
            player.commsHistory.add(Localization.text(language, textAr, textEn))
            while (player.commsHistory.size > 80) player.commsHistory.removeAt(0)
            player.hudToastsShown += 1
            return Localization.text(language, "تنبيه: $textAr", "Toast: $textEn")
        }
    }

    /** (#824) Scroll back through comms history. */
    fun commsHistoryReport(limit: Int = 8): String {
        synchronized(stateLock) {
            if (player.commsHistory.isEmpty()) {
                return Localization.text(language, "سجل الاتصالات فارغ", "Comms history is empty")
            }
            val tail = player.commsHistory.takeLast(limit)
            return (if (language == Language.AR) "سجل الاتصالات:\n" else "Comms history:\n") + tail.joinToString("\n") { "• $it" }
        }
    }

    /** (#825) Toggle floating damage numbers over the engaged target. */
    fun toggleDamageNumbers(): String {
        synchronized(stateLock) {
            player.targetHologram.damageNumbersVisible = !player.targetHologram.damageNumbersVisible
            return Localization.text(
                language,
                if (player.targetHologram.damageNumbersVisible) "أرقام الأضرار ظاهرة فوق الهدف"
                else "أرقام الأضرار مخفية (تأثيرات فقط)",
                if (player.targetHologram.damageNumbersVisible) "Damage numbers shown over the target"
                else "Damage numbers hidden (effects only)"
            )
        }
    }

    /** (#826, #845) System map diagram with bodies, station icons and wrecks. */
    fun systemMapDiagram(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            player.systemMapBodies.clear()
            sys.planets.forEachIndexed { i, p ->
                player.systemMapBodies.add(
                    SystemMapBody(
                        id = p.id,
                        nameAr = p.nameAr,
                        nameEn = p.nameEn,
                        isPlanet = true,
                        orbitRadiusPct = ((i + 1).toFloat() / (sys.planets.size + 1) * 100f),
                        iconKind = p.type.name,
                        hasRareCrystals = p.type == PlanetType.CARBON_DIAMOND
                    )
                )
            }
            sys.stations.forEachIndexed { i, st ->
                val icon = when (i % 5) {
                    0 -> "ISS"
                    1 -> "DOME"
                    2 -> "DEPOT"
                    3 -> "MIR"
                    else -> "SKYLAB"
                }
                player.systemMapBodies.add(
                    SystemMapBody(
                        id = st.id, nameAr = st.nameAr, nameEn = st.nameEn, isPlanet = false,
                        orbitRadiusPct = 55f + i * 6f, iconKind = "STATION", stationTypeIcon = icon
                    )
                )
            }
            sys.graveyards.take(3).forEach { g ->
                player.systemMapBodies.add(
                    SystemMapBody(
                        id = g.id, nameAr = "حطام", nameEn = "Wreck", isPlanet = false,
                        orbitRadiusPct = 82f, iconKind = "WRECK", wreckIcon = "☠"
                    )
                )
            }
            return Localization.text(
                language,
                "مخطط النظام: ${sys.planets.size} كواكب · ${sys.stations.size} محطات (ISS/قبة/مستودع/مير/سكايلاب) · ${sys.graveyards.size} حطام",
                "System diagram: ${sys.planets.size} planets · ${sys.stations.size} stations (ISS/Dome/Depot/Mir/Skylab) · ${sys.graveyards.size} wrecks"
            )
        }
    }

    /** (#827) Crosshair recolours when the target enters laser / missile range. */
    fun rangeCrosshairState(): String {
        synchronized(stateLock) {
            val holo = player.targetHologram
            val colour = when {
                holo.inLaserRange -> "GREEN"
                holo.inMissileRange -> "YELLOW"
                else -> "RED"
            }
            return Localization.text(
                language,
                "لون التصويب: $colour (ليزر ${if (holo.inLaserRange) "داخل المدى" else "خارج المدى"} · صواريخ ${if (holo.inMissileRange) "داخل المدى" else "خارج المدى"})",
                "Crosshair colour: $colour (laser ${if (holo.inLaserRange) "in range" else "out of range"} · missiles ${if (holo.inMissileRange) "in range" else "out of range"})"
            )
        }
    }

    /** (#828) Tactical time warp 2x / 4x with danger gating. */
    fun setTimeWarp(factor: Int): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val danger = sys.enemies.any { it.pos.distanceTo(player.pos) < 40_000.0 }
            player.timeWarpDangerBlocked = danger && factor > 1
            if (player.timeWarpDangerBlocked) {
                player.timeWarpFactor = 1
                soundEngine?.playAlert()
                return Localization.text(
                    language,
                    "تسريع الزمن مرفوض: عدوّ على مقربة",
                    "Time warp blocked: hostile nearby"
                )
            }
            player.timeWarpFactor = factor.coerceIn(1, 4)
            if (player.timeWarpFactor > 1) player.timesWarped += 1
            return Localization.text(
                language,
                "تسريع الزمن التكتيكي: ×${player.timeWarpFactor}",
                "Tactical time warp: ×${player.timeWarpFactor}"
            )
        }
    }

    /** (#829) Direct power distribution instead of cycling. */
    fun setPowerPreset(preset: PowerPreset): String {
        synchronized(stateLock) {
            player.powerPreset = preset
            player.powerFocus = when (preset) {
                PowerPreset.SYS -> PowerFocus.SYS
                PowerPreset.ENG -> PowerFocus.ENG
                PowerPreset.WEP -> PowerFocus.WEP
                PowerPreset.BALANCED -> PowerFocus.BALANCED
            }
            player.directPowerClicks += 1
            return Localization.text(
                language,
                "توزيع الطاقة: ${preset.nameAr}",
                "Power distribution: ${preset.nameEn}"
            )
        }
    }

    /** (#830) Free orbit camera around the ship. */
    fun orbitCamera(dragDx: Float, dragDy: Float, zoomDelta: Float = 0f): String {
        synchronized(stateLock) {
            player.cameraRigMode = CameraRigMode.ORBIT
            player.orbitYawRad += dragDx * 0.01f
            player.orbitPitchRad = (player.orbitPitchRad - dragDy * 0.006f).coerceIn(-1.2f, 1.2f)
            player.orbitDistance = (player.orbitDistance + zoomDelta.toDouble()).coerceIn(28.0, 420.0)
            player.orbitCameraTaps += 1
            return Localization.text(
                language,
                "كاميرا مدارية: دوران ${(player.orbitYawRad * 57.3f).toInt()}° · ميل ${(player.orbitPitchRad * 57.3f).toInt()}° · مسافة ${player.orbitDistance.toInt()} م",
                "Orbit camera: yaw ${(player.orbitYawRad * 57.3f).toInt()}° · pitch ${(player.orbitPitchRad * 57.3f).toInt()}° · distance ${player.orbitDistance.toInt()} m"
            )
        }
    }

    /** (#831) FOV slider and cinematic missile cam. */
    fun setFov(degrees: Float): String {
        synchronized(stateLock) {
            player.fovDegrees = degrees.coerceIn(35f, 100f)
            player.fovAutoCinematic = false
            player.fovChanges += 1
            return Localization.text(language, "مجال الرؤية: ${player.fovDegrees.toInt()}°", "Field of view: ${player.fovDegrees.toInt()}°")
        }
    }

    /** (#831) Follow a fired missile with the cinematic camera. */
    fun launchMissileCam(): String {
        synchronized(stateLock) {
            val missile = projectiles.firstOrNull { it.isMissile && it.isPlayer && it.life > 0f }
            if (missile == null) {
                if (player.missiles > 0) {
                    fireMissile()
                }
                val again = projectiles.firstOrNull { it.isMissile && it.isPlayer && it.life > 0f }
                if (again == null) {
                    return Localization.text(language, "لا صاروخ لتصويره", "No missile to film")
                }
            }
            val target = projectiles.lastOrNull { it.isMissile && it.isPlayer && it.life > 0f }
            player.missileCamActive = true
            player.missileCamTargetId = target?.targetEnemyId
            player.cameraRigMode = CameraRigMode.MISSILE_CAM
            player.missileCamShots += 1
            return Localization.text(
                language,
                "كاميرا الصاروخ مفعّلة — تتتبّع الصاروخ حتى الانفجار (${player.missileCamShots})",
                "Missile cam engaged — following the missile to impact (${player.missileCamShots})"
            )
        }
    }

    /** (#832) Accurate ETA for autopilot / supercruise. */
    fun etaReport(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val target = sys.stations.minByOrNull { it.pos.distanceTo(player.pos) }
            val distMeters = target?.pos?.distanceTo(player.pos) ?: 0.0
            val speed = player.vel.length().coerceAtLeast(1.0)
            val etaSec = (distMeters / speed).toInt().coerceIn(0, 99_999)
            player.lastEtaSeconds = etaSec
            val label = String.format("%02d:%02d", etaSec / 60, etaSec % 60)
            return Localization.text(
                language,
                "الوصول المتوقع: $label (${(distMeters / 1000).toInt()} كم بسرعة ${speed.toInt()} م/ث)",
                "ETA: $label (${(distMeters / 1000).toInt()} km at ${speed.toInt()} m/s)"
            )
        }
    }

    /** (#833) One-press highest-threat / nearest-hostile targeting. */
    fun targetHighestThreat(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            if (sys.enemies.isEmpty()) {
                return Localization.text(language, "لا أعداء في هذا النظام", "No hostiles in this system")
            }
            val threat = sys.enemies.maxByOrNull {
                (it.bountyCredits.toFloat() * (if (it.isBoss) 3f else 1f)) / (it.pos.distanceTo(player.pos) / 1_000.0).coerceAtLeast(1.0).toFloat()
            }
            val nearest = sys.enemies.minByOrNull { it.pos.distanceTo(player.pos) }
            val chosen = threat ?: nearest
            if (chosen != null) {
                lockedTargetId = chosen.id
                player.targetingMode = "HIGHEST_THREAT"
                player.lastTargetingLabel = Localization.text(language, chosen.nameAr, chosen.nameEn)
                soundEngine?.playTargetLock()
                return Localization.text(
                    language,
                    "قُفل أعلى تهديد: ${chosen.nameAr} (أقرب عدو ${nearest?.nameAr ?: "-"})",
                    "Locked highest threat: ${chosen.nameEn} (nearest: ${nearest?.nameEn ?: "-"})"
                )
            }
            return Localization.text(language, "لا هدف", "No target")
        }
    }

    /** (#835) Per-weapon heat channels. */
    fun fireWeaponWithHeat(weaponId: String): String {
        synchronized(stateLock) {
            val wpn = player.weaponHeats.firstOrNull { it.weaponId == weaponId }
                ?: return Localization.text(language, "سلاح غير معروف", "Unknown weapon")
            wpn.shotsFired += 1
            wpn.heatPct = (wpn.heatPct + 9f).coerceAtMost(100f)
            if (wpn.heatPct >= 100f) {
                wpn.overheatLatched = true
                soundEngine?.playAlert()
            }
            return Localization.text(
                language,
                "${wpn.nameAr}: حرارة ${wpn.heatPct.toInt()}% (${wpn.dangerState})${if (wpn.overheatLatched) " — قفل تجاوز الحرارة!" else ""}",
                "${wpn.nameEn}: heat ${wpn.heatPct.toInt()}% (${wpn.dangerState})${if (wpn.overheatLatched) " — overheated lockout!" else ""}"
            )
        }
    }

    /** (#836) In-game help and shortcut reference. */
    fun toggleHelpOverlay(): String {
        synchronized(stateLock) {
            player.helpOverlayOpen = !player.helpOverlayOpen
            return helpTopicReport()
        }
    }

    /** (#836) Cycle help topics. */
    fun nextHelpTopic(): String {
        synchronized(stateLock) {
            player.helpTopicIndex = (player.helpTopicIndex + 1) % helpTopicsAr.size
            player.helpLinesShown += 1
            return helpTopicReport()
        }
    }

    private val helpTopicsAr = listOf(
        "التحكم: عصا يسار للدوران، خانق يمين للسرعة (اسحبه للأسفل للكبح/الرجوع)",
        "الخريطة: اسحب للدوران، اقرص للتكبير، ابحث بالاسم ثم «مسار القفز»",
        "القتال: زر القفل يختار أقرب هدف؛ زر «أعلى تهديد» يختار الأخطر",
        "التعدين: وجّه شعاع التعدين على الكويكب؛ الإطار الذهبي يعني بلورات نادرة",
        "الشاشات: الأزرار العلوية تفتح الرسوميات والصوت والقصة والراديو",
        "الإتاحة: عمى الألوان، حجم النص، تقليل الوميض، وواجهة نظيفة للتصوير"
    )
    private val helpTopicsEn = listOf(
        "Controls: left stick turns, right throttle slider sets speed (drag down to brake/reverse)",
        "Map: drag to orbit, pinch to zoom, search by name, then compute a jump route",
        "Combat: the lock button picks the nearest target; 'highest threat' picks the deadliest",
        "Mining: aim the mining beam at a rock; a gold ring marks rare crystal veins",
        "Panels: the top buttons open graphics, audio, story and radio studios",
        "Accessibility: colour-blind palettes, text scaling, flicker reduction and a clean HUD"
    )

    private fun helpTopicReport(): String {
        val idx = player.helpTopicIndex.coerceIn(0, helpTopicsAr.size - 1)
        return Localization.text(
            language,
            "مساعدة (${idx + 1}/${helpTopicsAr.size}): ${helpTopicsAr[idx]}",
            "Help (${idx + 1}/${helpTopicsEn.size}): ${helpTopicsEn[idx]}"
        )
    }

    /** (#837) Ammo & resource icon state. */
    fun consumableIconReport(): String {
        synchronized(stateLock) {
            val missiles = ConsumableSlot("missiles", "صواريخ", "Missiles", "🚀", player.missiles, player.maxMissiles())
            val sinks = ConsumableSlot("heatsinks", "حطام حراري", "Heat sinks", "❄", player.heatSinkCharges, 6)
            val limpets = ConsumableSlot("limpets", "روبوتات", "Limpets", "🤖", player.limpetsOwned, 12)
            return Localization.text(
                language,
                "أيقونات العتاد: ${missiles.icon} ${missiles.count}/${missiles.maxCount}${if (missiles.warning) " (أحمر)" else ""} · ${sinks.icon} ${sinks.count}${if (sinks.warning) " (أصفر)" else ""} · ${limpets.icon} ${limpets.count}",
                "Consumables: ${missiles.icon} ${missiles.count}/${missiles.maxCount}${if (missiles.warning) " (red)" else ""} · ${sinks.icon} ${sinks.count}${if (sinks.warning) " (amber)" else ""} · ${limpets.icon} ${limpets.count}"
            )
        }
    }

    /** (#839) Cargo-bay fill warning while mining fast. */
    fun checkCargoFillAlert(): String {
        synchronized(stateLock) {
            val used = player.usedCargo()
            val max = player.maxCargo().coerceAtLeast(1)
            val pct = used.toFloat() / max * 100f
            val alert = player.cargoFillAlert
            if (pct >= alert.thresholdPct && !alert.lastWarned) {
                alert.lastWarned = true
                alert.warningsIssued += 1
                soundEngine?.playAlert()
                pushToast("حجرة الشحن تقترب من الامتلاء ($used/$max)", "Cargo bay nearly full ($used/$max)", "WARN", "📦")
                return Localization.text(
                    language,
                    "⚠ حجرة الشحن ${pct.toInt()}% — توقف عن التعدين أو بِع البضائع",
                    "⚠ Cargo bay at ${pct.toInt()}% — stop mining or sell your goods"
                )
            }
            if (pct < alert.thresholdPct * 0.8f) alert.lastWarned = false
            return Localization.text(
                language,
                "الشحن ${pct.toInt()}% (تحت حد التنبيه ${alert.thresholdPct.toInt()}%)",
                "Cargo ${pct.toInt()}% (below the ${alert.thresholdPct.toInt()}% alert threshold)"
            )
        }
    }

    /** (#840) Market profit preview on tap. */
    fun marketProfitPreview(goodId: String): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val buy = 120 + (goodId.hashCode() and 0xFF)
            val avg = buy + 34
            val sellHere = buy - 18
            val best = storySystems.minByOrNull { it.galPosLy.distanceTo(sys.galPosLy) } ?: sys
            val preview = MarketProfitPreview(
                goodId = goodId,
                buyPrice = buy,
                regionalAverage = avg,
                sellHere = sellHere,
                profitPerUnit = sellHere - buy,
                bestSellSystemAr = best.nameAr,
                bestSellSystemEn = best.nameEn
            )
            player.marketPreview = preview
            return Localization.text(
                language,
                "$goodId: شراء $buy · متوسط المنطقة $avg · بيع هنا $sellHere → ربح/خسارة ${preview.profitPerUnit} لكل وحدة (أفضل سوق: ${best.nameAr})",
                "$goodId: buy $buy · regional avg $avg · sell here $sellHere → ${preview.profitPerUnit} per unit (best market: ${best.nameEn})"
            )
        }
    }

    /** (#841) Two-step safety for self-destruct and save reset. */
    fun holdSelfDestruct(deltaPct: Float): String {
        synchronized(stateLock) {
            player.selfDestructHoldPct = (player.selfDestructHoldPct + deltaPct).coerceIn(0f, 100f)
            if (player.selfDestructHoldPct >= 100f) {
                player.selfDestructArmed = true
                soundEngine?.playAlert()
                return Localization.text(
                    language,
                    "التدمير الذاتي جاهز — اضغط «تأكيد» خلال 5 ثوان أو سيُلغى",
                    "Self-destruct armed — press Confirm within 5s or it cancels"
                )
            }
            return Localization.text(
                language,
                "استمر بالضغط: ${player.selfDestructHoldPct.toInt()}%",
                "Keep holding: ${player.selfDestructHoldPct.toInt()}%"
            )
        }
    }

    /** (#841) Cancel an armed self-destruct. */
    fun cancelDestructiveAction(): String {
        synchronized(stateLock) {
            player.selfDestructArmed = false
            player.selfDestructHoldPct = 0f
            player.destructiveConfirmations += 1
            soundEngine?.playUiVoice("cancel")
            return Localization.text(language, "أُلغي الإجراء ولم يحدث أي مسح", "Action cancelled — nothing was erased")
        }
    }

    /** (#842) Loading-screen tip with a random holographic model. */
    fun nextLoadingTip(): String {
        synchronized(stateLock) {
            val tips = loadingTipsAr
            val idx = (player.loadingTipCount) % tips.size
            player.loadingTipCount += 1
            val modelIdx = (player.loadingTipCount * 7) % 47
            return Localization.text(
                language,
                "${tips[idx]}\n(مجسم ثلاثي الأبعاد #$modelIdx من 47)",
                "${loadingTipsEn[idx]}\n(3D model #$modelIdx of 47)"
            )
        }
    }

    private val loadingTipsAr = listOf(
        "نصيحة: في السوبركروز حافظ على مسار منحنٍ لتجنّب حاجز السرعة",
        "حقيقة: التيار النفاث للثقب الأسود يدور بجزء كبير من سرعة الضوء",
        "نصيحة: التعدين قرب الحلقات الكوكبية أكثف بلورات",
        "حقيقة: سنة ضوئية واحدة = 9.46 تريليون كيلومتر",
        "نصيحة: أطفئ الأنظمة (Silent Running) ليبرد الهيكل وتختفي من الرادار"
    )
    private val loadingTipsEn = listOf(
        "Tip: in supercruise keep a curved path to avoid the speed-gravity braking wall",
        "Fact: a black hole's accretion jet can spin at a large fraction of light speed",
        "Tip: mining planetary rings yields the densest crystal veins",
        "Fact: one light year is 9.46 trillion kilometres",
        "Tip: engage Silent Running to shed heat and vanish from radar"
    )

    /** (#843) Power drain per second readout. */
    fun powerDrainReport(): String {
        synchronized(stateLock) {
            val boost = if (boostHeld) 6.4f else 0f
            val laser = if (fireLaserHeld) 3.1f else 0f
            val shield = if (player.shield < player.maxShield()) 1.8f else 0.4f
            val engines = (kotlin.math.abs(throttle) * 2.2f)
            val total = boost + laser + shield + engines
            return Localization.text(
                language,
                "استهلاك الطاقة: ${String.format("%.1f", total)} واط/ث — بوست ${String.format("%.1f", boost)} · ليزر ${String.format("%.1f", laser)} · دروع ${String.format("%.1f", shield)} · محركات ${String.format("%.1f", engines)}",
                "Power drain: ${String.format("%.1f", total)} W/s — boost ${String.format("%.1f", boost)} · laser ${String.format("%.1f", laser)} · shields ${String.format("%.1f", shield)} · engines ${String.format("%.1f", engines)}"
            )
        }
    }

    /** (#846) One-handed / thumb-friendly button ordering. */
    fun setThumbLayout(oneHanded: Boolean): String {
        synchronized(stateLock) {
            val prof = player.controlProfiles.firstOrNull { it.id == player.activeControlProfileId }
            prof?.thumbsBothSides = !oneHanded
            player.controlScheme = if (oneHanded) ControlScheme.TOUCH_AIM else player.controlScheme
            for (el in player.hudElements) {
                if (oneHanded) {
                    el.xPct = 0.5f
                    el.yPct = (el.yPct * 0.6f + 0.35f).coerceIn(0.08f, 0.92f)
                }
            }
            return Localization.text(
                language,
                if (oneHanded) "ترتيب باليد الواحدة: كل الأزرار في النصف السفلي"
                else "ترتيب الإبهامين: الأزرار على الجانبين",
                if (oneHanded) "One-handed layout: everything within the lower half"
                else "Two-thumb layout: controls on both edges"
            )
        }
    }

    /** (#848) Nearest station / vendor quick query. */
    fun findNearestService(kind: String): String {
        synchronized(stateLock) {
            ensureGalaxyMapData()
            val cur = currentSystem()
            var best: StarSystem? = null
            var bestDist = Double.MAX_VALUE
            for (sys in storySystems) {
                val hasStation = sys.stations.isNotEmpty()
                if (!hasStation) continue
                val d = sys.galPosLy.distanceTo(cur.galPosLy)
                if (d < bestDist) {
                    bestDist = d
                    best = sys
                }
            }
            val target = best ?: cur
            val st = target.stations.firstOrNull()
            player.nearestServiceCache.add(
                NearestServiceResult(kind, st?.nameAr ?: target.nameAr, st?.nameEn ?: target.nameEn, bestDist.toFloat(), 0, target.seed)
            )
            return Localization.text(
                language,
                "أقرب ${if (kind == "station") "محطة" else "بائع"}: ${st?.nameAr ?: target.nameAr} على بعد ${String.format("%.1f", bestDist)} ly",
                "Nearest ${if (kind == "station") "station" else "vendor"}: ${st?.nameEn ?: target.nameEn} at ${String.format("%.1f", bestDist)} ly"
            )
        }
    }

    /** (#849) Visible loot despawn timer. */
    fun lootTimerReport(): String {
        synchronized(stateLock) {
            player.lootTimerVisible = true
            return Localization.text(
                language,
                "مؤقت الغنائم ظاهر فوق كل حاوية (${lootPods.size} حاوية طافية)",
                "Loot timers shown over every canister (${lootPods.size} pods adrift)"
            )
        }
    }

    /** (#850) Keyboard / mouse shortcuts for tablets and Chromebooks. */
    fun keyboardShortcutReport(): String {
        return Localization.text(
            language,
            "لوحة المفاتيح: W/S خانق · A/D دوران · Q/E ميلان · Space دفع · F إطلاق · T قفل · M خريطة · Esc إيقاف",
            "Keyboard: W/S throttle · A/D yaw · Q/E roll · Space boost · F fire · T lock · M map · Esc pause"
        )
    }

    /** (#838) Foldable / tablet split-screen layout. */
    fun toggleFoldableLayout(wide: Boolean): String {
        synchronized(stateLock) {
            player.foldableLayoutEnabled = wide
            return Localization.text(
                language,
                if (wide) "تخطيط قابل للطي: شاشة مقسومة — الرادار والخريطة في النصف الأيمن"
                else "تخطيط هاتف قياسي بشاشة واحدة",
                if (wide) "Foldable layout: split screen — radar and map in the right pane"
                else "Standard single-pane phone layout"
            )
        }
    }

    /** Section 17 per-frame UI director. */
    private fun updateSection17Ui(dt: Float) {
        // Toast ageing (#824)
        val it = player.toasts.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.ageSec += dt
            if (!t.alive) it.remove()
        }
        // Clean-HUD auto-restore (#823)
        if (player.cleanHudActive && player.cleanHudTimer > 0f) {
            player.cleanHudTimer -= dt
            if (player.cleanHudTimer <= 0f) player.cleanHudActive = false
        }
        // Weapon heat cooling (#835)
        for (w in player.weaponHeats) {
            if (w.heatPct > 0f) w.heatPct = (w.heatPct - dt * 11f).coerceAtLeast(0f)
            if (w.heatPct < 35f) w.overheatLatched = false
        }
        // Hologram spin & target freshness (#805)
        player.targetHologram.rotationRad = (player.targetHologram.rotationRad + dt * 0.7f) % 6.2832f
        // Orbit camera idle auto-rotation (#830)
        if (player.cameraRigMode == CameraRigMode.ORBIT) {
            player.orbitYawRad += dt * 0.12f
        }
        // ETA refresh (#832)
        val sys = currentSystem()
        val station = sys.stations.minByOrNull { it.pos.distanceTo(player.pos) }
        if (station != null) {
            val speed = player.vel.length().coerceAtLeast(1.0)
            player.lastEtaSeconds = (station.pos.distanceTo(player.pos) / speed).toInt()
        }
        // Career stat accumulation (#821)
        player.careerStats.hoursFlown = totalTime / 3600f
        player.careerStats.topSpeedMs = maxOf(player.careerStats.topSpeedMs, player.vel.length())
        player.careerStats.distanceLy = player.careerStats.distanceLy
        // Cargo fill watch (#839)
        val fill = player.usedCargo().toFloat() / player.maxCargo().coerceAtLeast(1) * 100f
        if (fill >= player.cargoFillAlert.thresholdPct && !player.cargoFillAlert.lastWarned) {
            player.cargoFillAlert.lastWarned = true
            player.cargoFillAlert.warningsIssued += 1
            pushToast("حجرة الشحن ${fill.toInt()}%", "Cargo bay ${fill.toInt()}%", "WARN", "📦")
        } else if (fill < player.cargoFillAlert.thresholdPct * 0.8f) {
            player.cargoFillAlert.lastWarned = false
        }
        // Time-warp safety gate (#828)
        if (player.timeWarpFactor > 1) {
            val danger = sys.enemies.any { it.pos.distanceTo(player.pos) < 40_000.0 }
            if (danger) {
                player.timeWarpFactor = 1
                player.timeWarpDangerBlocked = true
                pushToast("أُلغي تسريع الزمن: خطر قريب", "Time warp cancelled: danger close", "WARN", "⚠")
            }
        }
        // Historic trail bookkeeping (#847)
        if (player.historicTrail.none { it.seed == sys.seed }) {
            player.historicTrail.add(
                HistoricTrailPoint(sys.seed, sys.nameAr, sys.nameEn, sys.galPosLy, player.campaignDay)
            )
        }
    }


    // =========================================================================
    // Section 18: Progression, Skills, Reputation & Achievements (851-900)
    // =========================================================================

    private var s18MilestoneTick: Float = 0f
    private var s18CrewTick: Float = 0f

    /** (#852) Rank ladder definitions per track. */
    private val combatRanks = listOf(
        "Harmless", "Mostly Harmless", "Novice", "Competent", "Expert",
        "Master", "Dangerous", "Deadly", "Elite", "Elite V"
    )
    private val tradeRanks = listOf(
        "Penniless", "Mostly Penniless", "Peddler", "Dealer", "Merchant",
        "Broker", "Entrepreneur", "Tycoon", "Elite Trader", "Elite Magnate"
    )
    private val explorerRanks = listOf(
        "Aimless", "Mostly Aimless", "Scout", "Surveyor", "Trailblazer",
        "Pathfinder", "Ranger", "Pioneer", "Elite Explorer", "Elite Voyager"
    )
    private val rankXpThreshold = intArrayOf(0, 500, 1_500, 4_000, 9_000, 18_000, 34_000, 60_000, 100_000, 180_000)

    /** (#851) Builds the four-branch skill tree. */
    fun ensureSkillTree() {
        synchronized(stateLock) {
            if (player.skillNodes.isNotEmpty()) return
            val tree = listOf(
                SkillBranch.COMBAT to listOf(
                    "دقة الليزر" to "Laser Precision",
                    "حِمل الأسلحة" to "Weapon Loadout",
                    "مناورات تفادي" to "Evasive Manoeuvres",
                    "إتقان الزعماء" to "Boss Mastery"
                ),
                SkillBranch.EXPLORATION to listOf(
                    "مدى الماسح" to "Scanner Range",
                    "كفاءة السوبركروز" to "Supercruise Efficiency",
                    "صبر المستكشف" to "Explorer Stamina",
                    "رؤية المجرة" to "Galactic Vision"
                ),
                SkillBranch.TRADE to listOf(
                    "فتنة التجارة" to "Trade Charm",
                    "سعة المستودع" to "Warehouse Capacity",
                    "شبكة الوسطاء" to "Broker Network",
                    "احتكار الأسواق" to "Market Monopoly"
                ),
                SkillBranch.ENGINEERING to listOf(
                    "تبريد الهيكل" to "Hull Cooling",
                    "كفاءة الوقود" to "Fuel Efficiency",
                    "سرعة الإصلاح" to "Repair Speed",
                    "أنظمة احتياطية" to "Redundant Systems"
                )
            )
            for ((branch, names) in tree) {
                val prefix = "sk_" + branch.name.lowercase()
                names.forEachIndexed { i, pair ->
                    val tier = i + 1
                    player.skillNodes.add(
                        SkillNode(
                            id = "${prefix}_$tier",
                            branch = branch,
                            tier = tier,
                            nameAr = pair.first,
                            nameEn = pair.second,
                            descAr = "مهارة ${branch.nameAr} — المستوى $tier",
                            descEn = "${branch.nameEn} skill — tier $tier",
                            costPoints = tier,
                            requiredLevel = tier * 2,
                            parentId = if (tier == 1) null else "${prefix}_${tier - 1}",
                            effectKey = "${branch.name}_$tier"
                        )
                    )
                }
            }
        }
    }

    /** (#851) Spend a skill point on a node. */
    fun unlockSkillNode(nodeId: String): String {
        synchronized(stateLock) {
            ensureSkillTree()
            val node = player.skillNodes.firstOrNull { it.id == nodeId }
                ?: return Localization.text(language, "مهارة غير معروفة", "Unknown skill")
            if (node.maxed) {
                return Localization.text(language, "تم إتمام ${node.nameAr} بالفعل", "${node.nameEn} is already maxed")
            }
            if (player.skillPoints < node.costPoints) {
                return Localization.text(
                    language,
                    "نقاط مهارة غير كافية (تحتاج ${node.costPoints})",
                    "Not enough skill points (need ${node.costPoints})"
                )
            }
            if (player.level < node.requiredLevel) {
                return Localization.text(
                    language,
                    "تحتاج المستوى ${node.requiredLevel}",
                    "Requires pilot level ${node.requiredLevel}"
                )
            }
            node.parentId?.let { pid ->
                val parent = player.skillNodes.firstOrNull { it.id == pid }
                if (parent != null && parent.spentPoints == 0) {
                    val pname = Localization.text(language, parent.nameAr, parent.nameEn)
                    return Localization.text(
                        language,
                        "افتح $pname أولاً (المستوى ${parent.tier})",
                        "Unlock $pname first (tier ${parent.tier})"
                    )
                }
            }
            player.skillPoints -= node.costPoints
            player.skillPointsSpent += node.costPoints
            node.spentPoints += 1
            node.unlocked = true
            player.skillsUnlockedTotal += 1
            applySkillEffects(node)
            soundEngine?.playUiVoice("confirm")
            return Localization.text(
                language,
                "${node.nameAr} — رتبة ${node.spentPoints}/${node.maxRank} (نقاط متبقية ${player.skillPoints})",
                "${node.nameEn} — rank ${node.spentPoints}/${node.maxRank} (${player.skillPoints} points left)"
            )
        }
    }

    /** (#851, #883) Applies a skill node's effect to player state. */
    private fun applySkillEffects(node: SkillNode) {
        when (node.effectKey) {
            "COMBAT_1" -> { /* laser precision handled by damage calc */ }
            "COMBAT_3" -> player.physiology.neuralReflexPct += 3f
            "EXPLORATION_2" -> player.fovAutoCinematic = true
            "EXPLORATION_3" -> player.physiology.staminaPct += 5f
            "TRADE_2" -> player.negotiation.warehouseCapacityBonusPct += 4f
            "TRADE_3" -> player.negotiation.alliedDiscountPct += 2f
            "ENGINEERING_1" -> player.physiology.coolingResponsePct += 4f
            "ENGINEERING_2" -> player.fuel = (player.fuel + 5f).coerceAtMost(player.maxFuelCapacity())
        }
    }

    /** (#851) Skill points awarded on level-up. */
    fun skillPointsAvailable(): Int = player.skillPoints

    /** (#851) Grant skill points (called on level-up and milestones). */
    fun grantSkillPoints(count: Int): String {
        synchronized(stateLock) {
            player.skillPoints += count
            return Localization.text(
                language,
                "+$count نقطة مهارة (المجموع ${player.skillPoints})",
                "+$count skill points (${player.skillPoints} total)"
            )
        }
    }

    /** (#852) Award rank XP on a track and promote as thresholds are met. */
    fun awardRankXp(track: RankTrack, amount: Int): String {
        synchronized(stateLock) {
            var promoted = 0
            when (track) {
                RankTrack.COMBAT, RankTrack.CQC -> {
                    player.combatRankXp += amount
                    while (player.combatRankIndex < combatRanks.size - 1 &&
                        player.combatRankXp >= rankXpThreshold[player.combatRankIndex + 1]
                    ) {
                        player.combatRankIndex++
                        promoted++
                    }
                }
                RankTrack.TRADE -> {
                    player.tradeRankXp += amount
                    while (player.tradeRankIndex < tradeRanks.size - 1 &&
                        player.tradeRankXp >= rankXpThreshold[player.tradeRankIndex + 1]
                    ) {
                        player.tradeRankIndex++
                        promoted++
                    }
                }
                RankTrack.EXPLORER, RankTrack.EXOBIOLOGIST -> {
                    player.explorerRankXp += amount
                    while (player.explorerRankIndex < explorerRanks.size - 1 &&
                        player.explorerRankXp >= rankXpThreshold[player.explorerRankIndex + 1]
                    ) {
                        player.explorerRankIndex++
                        promoted++
                    }
                }
                RankTrack.FEDERATION -> {
                    player.tradeRankXp += amount / 2
                    player.combatRankXp += amount / 2
                }
            }
            if (promoted > 0) {
                player.rankUpsTotal += promoted
                soundEngine?.playLevelUpFanfare()
            }
            val label = when (track) {
                RankTrack.COMBAT, RankTrack.CQC -> combatRanks[player.combatRankIndex]
                RankTrack.TRADE, RankTrack.FEDERATION -> tradeRanks[player.tradeRankIndex]
                RankTrack.EXPLORER, RankTrack.EXOBIOLOGIST -> explorerRanks[player.explorerRankIndex]
            }
            checkEliteHorizon()
            return Localization.text(
                language,
                "رتبة ${track.nameAr}: $label (+$amount نقطة)",
                "${track.nameEn} rank: $label (+$amount xp)"
            )
        }
    }

    /** (#852) Current rank labels per track. */
    fun rankReport(): String {
        synchronized(stateLock) {
            return Localization.text(
                language,
                "الرتب: قتالي ${combatRanks[player.combatRankIndex]} · تجاري ${tradeRanks[player.tradeRankIndex]} · استكشافي ${explorerRanks[player.explorerRankIndex]}",
                "Ranks: Combat ${combatRanks[player.combatRankIndex]} · Trade ${tradeRanks[player.tradeRankIndex]} · Explorer ${explorerRanks[player.explorerRankIndex]}"
            )
        }
    }

    /** (#900) Elite Horizon celebration when every track reaches the top. */
    private fun checkEliteHorizon() {
        val allElite = player.combatRankIndex >= combatRanks.size - 2 &&
            player.tradeRankIndex >= tradeRanks.size - 2 &&
            player.explorerRankIndex >= explorerRanks.size - 2
        if (allElite && !player.eliteHorizonCelebrated) {
            player.eliteHorizonCelebrated = true
            player.fireworksShown += 1
            soundEngine?.playLevelUpFanfare()
            pushToast("Elite Horizon — أعلى رتبة مجرية!", "Elite Horizon — the highest galactic rank!", "INFO", "🎆")
        }
    }

    /** (#853) Builds the 50+ achievement catalogue. */
    fun ensureAchievements() {
        synchronized(stateLock) {
            if (player.achievements.isNotEmpty()) return
            val catalogue = listOf(
                arrayOf("ach_first_blood", "أول دم", "First Blood", "دمّر أول سفينة معادية", "Destroy your first hostile", "COMBAT", "BRONZE", 1, 250),
                arrayOf("ach_ace", "الآس", "Ace", "دمّر 25 سفينة", "Destroy 25 ships", "COMBAT", "SILVER", 25, 2_500),
                arrayOf("ach_butcher", "الجزار", "Butcher", "دمّر 100 سفينة", "Destroy 100 ships", "COMBAT", "GOLD", 100, 12_000),
                arrayOf("ach_warlord", "أمير الحرب", "Warlord", "دمّر 500 سفينة", "Destroy 500 ships", "COMBAT", "PLATINUM", 500, 60_000),
                arrayOf("ach_boss_slayer", "قاتل الزعماء", "Boss Slayer", "اهزم زعيماً واحداً", "Defeat a single boss", "COMBAT", "SILVER", 1, 5_000),
                arrayOf("ach_boss_legend", "أسطورة الزعماء", "Boss Legend", "اهزم 10 زعماء", "Defeat 10 bosses", "COMBAT", "GOLD", 10, 30_000),
                arrayOf("ach_untouchable", "لا يُلمس", "Untouchable", "أكمل 5 معارك دون أضرار", "Win 5 fights without damage", "COMBAT", "GOLD", 5, 8_000),
                arrayOf("ach_railgun_master", "سيد الريلغن", "Railgun Master", "أطلق 200 طلقة ريلغن", "Fire 200 railgun rounds", "COMBAT", "SILVER", 200, 4_000),
                arrayOf("ach_missile_hail", "وابل صواريخ", "Missile Hail", "أطلق 100 صاروخ", "Fire 100 missiles", "COMBAT", "BRONZE", 100, 3_000),
                arrayOf("ach_rammer", "النسر الصادم", "Rammer", "دمّر سفينة بالاصطدام", "Destroy a ship by ramming", "COMBAT", "SILVER", 1, 2_000),

                arrayOf("ach_first_jump", "أول قفزة", "First Jump", "اقفز إلى نظام جديد", "Jump to a new system", "EXPLORATION", "BRONZE", 1, 200),
                arrayOf("ach_bubble_tourist", "سائح الفقاعة", "Bubble Tourist", "زر 25 نظاماً", "Visit 25 systems", "EXPLORATION", "SILVER", 25, 3_000),
                arrayOf("ach_deep_space", "الفضاء العميق", "Deep Space", "زر 100 نظام", "Visit 100 systems", "EXPLORATION", "GOLD", 100, 15_000),
                arrayOf("ach_century_ly", "مائة سنة ضوئية", "Century Light-Year", "سافر 100 ly", "Travel 100 ly", "EXPLORATION", "BRONZE", 100, 1_500),
                arrayOf("ach_thousand_ly", "ألف سنة ضوئية", "Thousand Light-Years", "سافر 1,000 ly", "Travel 1,000 ly", "EXPLORATION", "GOLD", 1000, 20_000),
                arrayOf("ach_hundred_k", "نادي المائة ألف", "100k Club", "سافر 100,000 ly", "Travel 100,000 ly", "EXPLORATION", "PLATINUM", 100000, 100_000),
                arrayOf("ach_rare_planet", "عالم نادر", "Rare World", "اكتشف كوكباً نادراً", "Discover a rare planet", "EXPLORATION", "SILVER", 1, 6_000),
                arrayOf("ach_earthlike", "شبيه الأرض", "Earth-like", "اكتشف عالماً بحراً", "Discover an ocean world", "EXPLORATION", "SILVER", 1, 5_000),
                arrayOf("ach_codex_25", "موسوعي مبتدئ", "Codex Novice", "سجّل 25 مدخلاً في الموسوعة", "Log 25 codex entries", "EXPLORATION", "BRONZE", 25, 2_000),
                arrayOf("ach_codex_100", "موسوعي خبير", "Codex Expert", "سجّل 100 مدخل", "Log 100 codex entries", "EXPLORATION", "GOLD", 100, 12_000),
                arrayOf("ach_milky_way", "خط الاستواء المجري", "Galactic Equator", "اعبر مستوى المجرة", "Cross the galactic plane", "EXPLORATION", "SILVER", 1, 3_000),
                arrayOf("ach_lone_wolf", "الذئب المنفرد", "Lone Wolf", "سافر 50 نظاماً بلا رفيق", "Travel 50 systems alone", "EXPLORATION", "SILVER", 50, 4_000),

                arrayOf("ach_first_sale", "أول بيع", "First Sale", "بِع سلعة واحدة", "Sell a single good", "TRADE", "BRONZE", 1, 150),
                arrayOf("ach_millionaire", "المليونير", "Millionaire", "امتلك مليون كريدت", "Hold one million credits", "TRADE", "GOLD", 1_000_000, 25_000),
                arrayOf("ach_billionaire", "ملياردير", "Billionaire", "امتلك مليار كريدت", "Hold one billion credits", "TRADE", "PLATINUM", 1_000_000_000, 250_000),
                arrayOf("ach_trade_route", "طريق التجارة الذهبي", "Golden Trade Route", "أكمل 50 رحلة تجارية", "Complete 50 trade runs", "TRADE", "SILVER", 50, 6_000),
                arrayOf("ach_rare_goods", "تاجر النوادر", "Rare Goods Dealer", "بِع 20 سلعة نادرة", "Sell 20 rare goods", "TRADE", "SILVER", 20, 5_000),
                arrayOf("ach_monopolist", "المحتكر", "Monopolist", "احتكر سوقاً كاملاً", "Monopolise a whole market", "TRADE", "GOLD", 1, 18_000),
                arrayOf("ach_haggler", "المساوم", "Haggler", "احصل على 20% خصم", "Secure a 20% discount", "TRADE", "BRONZE", 1, 2_000),
                arrayOf("ach_station_founder", "مؤسس محطة", "Station Founder", "موّل بناء محطة", "Fund the construction of a station", "TRADE", "GOLD", 1, 40_000),
                arrayOf("ach_fleet_owner", "مالك أسطول", "Fleet Owner", "امتلك 6 سفن", "Own 6 ships", "TRADE", "GOLD", 6, 35_000),
                arrayOf("ach_smuggler", "المهرب", "Smuggler", "هرّب 30 شحنة محظورة", "Smuggle 30 contraband loads", "TRADE", "SILVER", 30, 9_000),

                arrayOf("ach_first_mine", "أول تعدين", "First Strike", "عدّن كويكباً", "Mine an asteroid", "MINING", "BRONZE", 1, 200),
                arrayOf("ach_core_hunter", "صائد النوى", "Core Hunter", "عدّن 100 كويكب", "Mine 100 asteroids", "MINING", "SILVER", 100, 7_000),
                arrayOf("ach_deep_core", "النواة العميقة", "Deep Core", "عدّن كويكباً بنواة بلورية", "Crack a crystalline core", "MINING", "GOLD", 1, 10_000),
                arrayOf("ach_refiner", "المكرر", "Refiner", "كرّر 500 طناً", "Refine 500 tonnes", "MINING", "SILVER", 500, 6_500),
                arrayOf("ach_prospector", "المنقّب", "Prospector", "استخدم 50 مسباراً", "Deploy 50 prospector limpets", "MINING", "BRONZE", 50, 2_500),

                arrayOf("ach_engineer_1", "مهندس مبتدئ", "Junior Engineer", "ترقية مكوّن واحد", "Upgrade a single module", "ENGINEERING", "BRONZE", 1, 500),
                arrayOf("ach_engineer_max", "مهندس خبير", "Master Engineer", "ترقية 30 مكوّناً", "Upgrade 30 modules", "ENGINEERING", "GOLD", 30, 20_000),
                arrayOf("ach_guardian", "حامي", "Guardian", "دافع عن 10 سفن مدنية", "Defend 10 civilian ships", "ENGINEERING", "SILVER", 10, 8_000),
                arrayOf("ach_mechanic", "الميكانيكي", "Mechanic", "أصلح هيكلك 50 مرة", "Repair your hull 50 times", "ENGINEERING", "SILVER", 50, 5_500),
                arrayOf("ach_silent_runner", "الجري الصامت", "Silent Runner", "أكمل مهمة بلا رادار", "Complete a mission unseen", "ENGINEERING", "SILVER", 1, 4_500),

                arrayOf("ach_crew_hired", "قبطان بلا crew? لا", "Not Alone", "وظّف أول فرد طاقم", "Hire your first crew member", "CREW", "BRONZE", 1, 800),
                arrayOf("ach_crew_full", "طاقم كامل", "Full Complement", "وظّف 5 أفراد", "Hire 5 crew members", "CREW", "SILVER", 5, 6_000),
                arrayOf("ach_crew_veteran", "طاقم محترف", "Veteran Crew", "ارفع فرداً للمستوى 10", "Level a crew member to 10", "CREW", "GOLD", 10, 12_000),
                arrayOf("ach_no_losses", "بلا خسائر", "No Losses", "أكمل 20 مهمة دون فقدان فرد", "Complete 20 missions without losing crew", "CREW", "SILVER", 20, 9_500),

                arrayOf("ach_guardian_rep", "حامي المجرة", "Galactic Guardian", "بلوغ كارما +500", "Reach +500 karma", "REPUTATION", "GOLD", 500, 15_000),
                arrayOf("ach_pirate_legend", "قرصان أسطوري", "Legendary Pirate", "بلوغ كارما -500", "Reach -500 karma", "REPUTATION", "GOLD", 500, 15_000),
                arrayOf("ach_permit", "تصريح سري", "Secret Permit", "احصل على تصريح منظمة سرية", "Gain a secret organisation permit", "REPUTATION", "PLATINUM", 1, 50_000),
                arrayOf("ach_elite", "إيليت", "Elite", "بلغ رتبة Elite في أي تخصص", "Reach Elite in any track", "REPUTATION", "PLATINUM", 1, 75_000),
                arrayOf("ach_ironman_survivor", "ناجٍ حديدي", "Iron Survivor", "أكمل 10 ساعات في وضع الحياة الواحدة", "Survive 10 hours in Ironman", "REPUTATION", "GOLD", 10, 30_000),
                arrayOf("ach_sandbox", "مبدع حر", "Free Creator", "جرّب الوضع التجريبي", "Try the creative sandbox", "REPUTATION", "BRONZE", 1, 500),
                arrayOf("ach_prestige", "برستيج", "Prestige", "ابدأ رحلة New Game+", "Start a New Game+ run", "REPUTATION", "GOLD", 1, 20_000)
            )
            for (a in catalogue) {
                player.achievements.add(
                    Achievement(
                        id = a[0] as String,
                        nameAr = a[1] as String,
                        nameEn = a[2] as String,
                        descAr = a[3] as String,
                        descEn = a[4] as String,
                        category = a[5] as String,
                        trophyTier = a[6] as String,
                        targetValue = a[7] as Int,
                        rewardCredits = a[8] as Int
                    )
                )
            }
        }
    }

    /** (#853) Reports progress toward an achievement and unlocks it. */
    fun reportAchievement(id: String, value: Int): String {
        synchronized(stateLock) {
            ensureAchievements()
            val ach = player.achievements.firstOrNull { it.id == id }
                ?: return Localization.text(language, "إنجاز غير معروف", "Unknown achievement")
            ach.progress = maxOf(ach.progress, value)
            if (!ach.unlocked && ach.progress >= ach.targetValue) {
                ach.unlocked = true
                ach.unlockedDay = player.campaignDay
                player.credits += ach.rewardCredits
                soundEngine?.playLevelUpFanfare()
                pushToast("إنجاز: ${ach.nameAr} (+${ach.rewardCredits} CR)", "Achievement: ${ach.nameEn} (+${ach.rewardCredits} CR)", "INFO", "🏆")
                return Localization.text(
                    language,
                    "🏆 إنجاز جديد: ${ach.nameAr} — ${ach.descAr} (+${ach.rewardCredits} CR)",
                    "🏆 Achievement unlocked: ${ach.nameEn} — ${ach.descEn} (+${ach.rewardCredits} CR)"
                )
            }
            return Localization.text(
                language,
                "${ach.nameAr}: ${ach.progress}/${ach.targetValue} (${ach.pct.toInt()}%)",
                "${ach.nameEn}: ${ach.progress}/${ach.targetValue} (${ach.pct.toInt()}%)"
            )
        }
    }

    /** (#853) Auto-scans every achievement against live player counters. */
    fun checkAllAchievements(): String {
        synchronized(stateLock) {
            ensureAchievements()
            player.achievementsChecked += 1
            val pairs = mapOf(
                "ach_first_blood" to player.careerStats.shipsDestroyed,
                "ach_ace" to player.careerStats.shipsDestroyed,
                "ach_butcher" to player.careerStats.shipsDestroyed,
                "ach_warlord" to player.careerStats.shipsDestroyed,
                "ach_first_jump" to player.careerStats.jumpsMade,
                "ach_bubble_tourist" to player.historicTrail.size,
                "ach_deep_space" to player.historicTrail.size,
                "ach_century_ly" to player.careerStats.distanceLy.toInt(),
                "ach_thousand_ly" to player.careerStats.distanceLy.toInt(),
                "ach_hundred_k" to player.careerStats.distanceLy.toInt(),
                "ach_codex_25" to player.codexEntriesDiscovered,
                "ach_codex_100" to player.codexEntriesDiscovered,
                "ach_first_mine" to player.careerStats.asteroidsMined,
                "ach_core_hunter" to player.careerStats.asteroidsMined,
                "ach_crew_hired" to player.crewHired,
                "ach_crew_full" to player.crew.size,
                "ach_guardian_rep" to maxOf(0, player.karma),
                "ach_pirate_legend" to maxOf(0, -player.karma),
                "ach_first_sale" to player.careerStats.creditsEarned
            )
            var unlocked = 0
            for ((id, value) in pairs) {
                val ach = player.achievements.firstOrNull { it.id == id } ?: continue
                ach.progress = maxOf(ach.progress, value)
                if (!ach.unlocked && ach.progress >= ach.targetValue) {
                    ach.unlocked = true
                    ach.unlockedDay = player.campaignDay
                    player.credits += ach.rewardCredits
                    unlocked++
                }
            }
            if (unlocked > 0) soundEngine?.playLevelUpFanfare()
            val total = player.achievements.size
            val done = player.achievements.count { it.unlocked }
            return Localization.text(
                language,
                "الإنجازات: $done/$total مفتوح${if (unlocked > 0) " (+$unlocked الآن)" else ""}",
                "Achievements: $done/$total unlocked${if (unlocked > 0) " (+$unlocked now)" else ""}"
            )
        }
    }

    /** (#861) Daily login reward + weekly community directive. */
    fun claimDailyLogin(): String {
        synchronized(stateLock) {
            if (player.dailyChallengeDone && player.dailyChallengeDay == player.campaignDay) {
                return Localization.text(language, "استلمت مكافأة اليوم بالفعل", "Daily reward already claimed today")
            }
            player.dailyChallengeDone = true
            player.dailyChallengeDay = player.campaignDay
            val reward = 8_000 + player.level * 750
            player.credits += reward
            soundEngine?.playPickup()
            return Localization.text(
                language,
                "مكافأة تسجيل الدخول اليوم ${player.campaignDay}: +$reward CR",
                "Daily login reward for day ${player.campaignDay}: +$reward CR"
            )
        }
    }

    /** (#861) Ensure a weekly community directive exists. */
    fun ensureDirective() {
        synchronized(stateLock) {
            val week = player.campaignDay / 7
            if (player.directives.any { !it.completed } && player.directiveWeek == week) return
            player.directiveWeek = week
            player.directives.clear()
            player.directives.add(
                CommunityDirective(
                    id = "dir_$week",
                    titleAr = "مبادرة بناء المستشفى المداري",
                    titleEn = "Orbital Hospital Initiative",
                    goalAr = "سلّم 5,000 وحدة من المعادن",
                    goalEn = "Deliver 5,000 units of metals",
                    targetUnits = 5_000,
                    expiresDay = player.campaignDay + 7
                )
            )
        }
    }

    /** (#861) Contribute to the weekly directive. */
    fun contributeToDirective(units: Int): String {
        synchronized(stateLock) {
            ensureDirective()
            val d = player.directives.firstOrNull() ?: return Localization.text(language, "لا توجيه نشط", "No active directive")
            d.deliveredUnits += units
            if (d.deliveredUnits >= d.targetUnits && !d.completed) {
                d.completed = true
                player.credits += d.rewardCredits
                soundEngine?.playLevelUpFanfare()
            }
            return Localization.text(
                language,
                "${d.titleAr}: ${d.deliveredUnits}/${d.targetUnits} (${d.pct.toInt()}%)${if (d.completed) " — مكتمل! +${d.rewardCredits} CR" else ""}",
                "${d.titleEn}: ${d.deliveredUnits}/${d.targetUnits} (${d.pct.toInt()}%)${if (d.completed) " — complete! +${d.rewardCredits} CR" else ""}"
            )
        }
    }

    /** (#857) Apply karma and derive alignment. */
    fun adjustKarma(delta: Int, reasonAr: String = "", reasonEn: String = ""): String {
        synchronized(stateLock) {
            player.karma = (player.karma + delta).coerceIn(-1000, 1000)
            player.alignment = when {
                player.karma >= 500 -> AlignmentAxis.GALACTIC_GUARDIAN
                player.karma >= 150 -> AlignmentAxis.LAW_ABIDING
                player.karma > -150 -> AlignmentAxis.NEUTRAL
                player.karma > -500 -> AlignmentAxis.OUTLAW
                else -> AlignmentAxis.LEGENDARY_PIRATE
            }
            if (reasonAr.isNotBlank() || delta != 0) {
                pushToast("$reasonAr (${if (delta >= 0) "+" else ""}$delta)", "$reasonEn (${if (delta >= 0) "+" else ""}$delta)", "INFO", "⚖")
            }
            return Localization.text(
                language,
                "الكارما ${player.karma} — ${player.alignment.nameAr}",
                "Karma ${player.karma} — ${player.alignment.nameEn}"
            )
        }
    }

    /** (#855) Hire a crew member. */
    fun hireCrew(role: CrewRole, nameAr: String = "", nameEn: String = ""): String {
        synchronized(stateLock) {
            if (player.crew.size >= 5) {
                return Localization.text(language, "الطاقم مكتمل (5 أفراد)", "Crew roster is full (5)")
            }
            val idx = player.crew.size
            val baseSkill = 2 + player.level / 4
            val member = CrewMember(
                id = "crew_${idx}_${player.campaignDay}",
                nameAr = nameAr.ifBlank { "طاقم ${idx + 1}" },
                nameEn = nameEn.ifBlank { "Crew ${idx + 1}" },
                role = role,
                skillPiloting = if (role == CrewRole.NAVIGATOR) baseSkill + 3 else baseSkill,
                skillEngineering = if (role == CrewRole.ENGINEER) baseSkill + 3 else baseSkill,
                skillGunnery = if (role == CrewRole.GUNNER) baseSkill + 3 else baseSkill,
                skillScience = if (role == CrewRole.SCIENTIST) baseSkill + 3 else baseSkill,
                salaryPerDay = 120 + idx * 40
            )
            player.crew.add(member)
            player.crewHired += 1
            return Localization.text(
                language,
                "وظّفت ${member.nameAr} كـ${role.nameAr} (راتب ${member.salaryPerDay} CR/يوم)",
                "Hired ${member.nameEn} as ${role.nameEn} (${member.salaryPerDay} CR/day)"
            )
        }
    }

    /** (#856) Award crew XP from battles and voyages. */
    fun trainCrew(xp: Int): String {
        synchronized(stateLock) {
            if (player.crew.isEmpty()) {
                return Localization.text(language, "لا طاقم على متن السفينة", "No crew aboard")
            }
            var levelUps = 0
            for (m in player.crew) {
                if (m.lost) continue
                m.xp += xp
                var req = m.level * 120
                while (m.xp >= req) {
                    m.xp -= req
                    m.level++
                    m.skillPiloting += 1
                    m.skillEngineering += 1
                    m.skillGunnery += 1
                    m.skillScience += 1
                    m.loyaltyPct = (m.loyaltyPct + 3f).coerceAtMost(100f)
                    levelUps++
                    req = m.level * 120
                }
                m.missionsSurvived += 1
            }
            return Localization.text(
                language,
                "تدريب الطاقم: +$xp خبرة${if (levelUps > 0) " · $levelUps ترقية" else ""}",
                "Crew training: +$xp xp${if (levelUps > 0) " · $levelUps level-ups" else ""}"
            )
        }
    }

    /** (#856) Risk losing a crew member when the ship is nearly destroyed. */
    fun crewCasualtyRisk(force: Boolean = false): String {
        synchronized(stateLock) {
            if (player.crew.isEmpty()) return Localization.text(language, "لا طاقم للخطر", "No crew at risk")
            val alive = player.crew.filter { !it.lost }
            if (!force && alive.size <= 1) {
                return Localization.text(language, "فرد واحد فقط — اتخذ قراراً #856", "Only one member left — take the risk")
            }
            val atRisk = alive.minByOrNull { it.salaryPerDay }
                ?: return Localization.text(language, "كل الطاقم مفقود", "All crew already lost")
            atRisk.lost = true
            atRisk.aboard = false
            player.crewLost += 1
            player.karma -= 25
            soundEngine?.playAlert()
            return Localization.text(
                language,
                "فُقد ${atRisk.nameAr} في الانفجار! (${player.crew.count { !it.lost }} باقون)",
                "${atRisk.nameEn} was lost in the explosion! (${player.crew.count { !it.lost }} remain)"
            )
        }
    }

    /** (#855) Total daily crew salary. */
    fun crewSalaryTotal(): Int = player.crew.filter { !it.lost && it.aboard }.sumOf { it.salaryPerDay }

    /** (#866, #865) Cockpit trophies and ornaments. */
    fun ensureOrnaments() {
        synchronized(stateLock) {
            if (player.ornaments.isNotEmpty()) return
            player.ornaments.addAll(
                listOf(
                    DashboardOrnament("orn_planet", "مجسم كوكب زجاجي", "Glass Planet Model", "🪐", unlockedBy = "start"),
                    DashboardOrnament("orn_plant", "نبات فضائي متوهج", "Glowing Space Plant", "🌿", unlockedBy = "start"),
                    DashboardOrnament("orn_flag", "علم الاتحاد", "Alliance Flag", "🚩", unlockedBy = "reputation"),
                    DashboardOrnament("orn_nasa", "شارة ناسا", "NASA Badge", "🛰", unlockedBy = "exploration"),
                    DashboardOrnament("orn_bobble", "دمية زعيم", "Boss Bobblehead", "🎭", unlockedBy = "combat")
                )
            )
            player.ornaments.first().equipped = true
            player.equippedOrnamentId = player.ornaments.first().id
        }
    }

    /** (#865) Hang a defeated boss trophy in the cockpit. */
    fun addBossTrophy(bossNameAr: String, bossNameEn: String): String {
        synchronized(stateLock) {
            val trophy = CockpitTrophy(
                id = "trophy_${player.cockpitTrophies.size}",
                nameAr = "تذكار $bossNameAr",
                nameEn = "$bossNameEn Trophy",
                kind = "BOSS",
                bossName = bossNameEn,
                xPct = 0.42f + (player.cockpitTrophies.size % 3) * 0.06f,
                yPct = 0.10f + (player.cockpitTrophies.size % 2) * 0.05f
            )
            player.cockpitTrophies.add(trophy)
            ensureOrnaments()
            player.ornaments.firstOrNull { it.id == "orn_bobble" }?.let { it.equipped = true }
            player.equippedOrnamentId = "orn_bobble"
            return Localization.text(
                language,
                "عُلّق تذكار $bossNameAr داخل القمرة (${player.cockpitTrophies.size} تذكار)",
                "$bossNameEn trophy hung inside the cockpit (${player.cockpitTrophies.size} trophies)"
            )
        }
    }

    /** (#866) Equip a dashboard ornament. */
    fun equipOrnament(id: String): String {
        synchronized(stateLock) {
            ensureOrnaments()
            val orn = player.ornaments.firstOrNull { it.id == id }
                ?: return Localization.text(language, "زينة غير معروفة", "Unknown ornament")
            for (o in player.ornaments) o.equipped = o.id == id
            player.equippedOrnamentId = id
            return Localization.text(
                language,
                "زينة اللوحة: ${orn.icon} ${orn.nameAr}",
                "Dashboard ornament: ${orn.icon} ${orn.nameEn}"
            )
        }
    }

    /** (#867) Active pilot abilities with cooldowns. */
    fun ensureAbilities() {
        synchronized(stateLock) {
            if (player.abilities.isNotEmpty()) return
            player.abilities.addAll(
                listOf(
                    ActiveAbility("ab_charge", "نبضة الشحن الفوري", "Instant Charge Pulse", "يشحن الدروع فوراً", "Instantly restores shields", 45f),
                    ActiveAbility("ab_emp", "موجة التجميد الكهرومغناطيسي", "Cryo-EMP Wave", "يعطّل أعداء القرب 4 ثوان", "Disables nearby hostiles for 4s", 60f, 4f),
                    ActiveAbility("ab_afterburn", "دفعة الاحتراق الخلفي", "Afterburner Surge", "سرعة قصوى لثلاث ثوان", "Max speed for three seconds", 30f, 3f),
                    ActiveAbility("ab_shield", "فقاعة الدرع الموقتة", "Temporary Shield Bubble", "درع مؤقت 8 ثوان", "Temporary shield for 8s", 90f, 8f)
                )
            )
        }
    }

    /** (#867) Activate an ability. */
    fun activateAbility(id: String): String {
        synchronized(stateLock) {
            ensureAbilities()
            val ab = player.abilities.firstOrNull { it.id == id }
                ?: return Localization.text(language, "قدرة غير معروفة", "Unknown ability")
            if (!ab.ready) {
                return Localization.text(
                    language,
                    "${ab.nameAr} غير جاهزة (${ab.cooldownRemaining.toInt()} ث)",
                    "${ab.nameEn} not ready (${ab.cooldownRemaining.toInt()}s)"
                )
            }
            ab.cooldownRemaining = ab.cooldownSec
            ab.activeRemaining = ab.durationSec
            ab.usesTotal += 1
            when (id) {
                "ab_charge" -> player.shield = player.maxShield()
                "ab_afterburn" -> boostHeld = true
                "ab_emp" -> currentSystem().enemies.take(4).forEach { it.aiState = EnemyAiState.PATROL }
                "ab_shield" -> player.shield = (player.shield + player.maxShield() * 0.5f).coerceAtMost(player.maxShield())
            }
            soundEngine?.playSupercharge()
            return Localization.text(
                language,
                "⚡ ${ab.nameAr} مفعّلة (${ab.usesTotal} استخدام)",
                "⚡ ${ab.nameEn} activated (${ab.usesTotal} uses)"
            )
        }
    }

    /** (#868) Character traits chosen at the start of a run. */
    fun ensureTraits() {
        synchronized(stateLock) {
            if (player.traits.isNotEmpty()) return
            player.traits.addAll(
                listOf(
                    CharacterTrait("tr_natural", "ملاح بالفطرة", "Natural Pilot", "+10% مناورة", "+10% manoeuvrability", true, "manoeuvre"),
                    CharacterTrait("tr_trader", "تاجر ماكر", "Cunning Trader", "+8% أرباح", "+8% trade profit", true, "trade"),
                    CharacterTrait("tr_reckless", "مقاتل متهور", "Reckless Fighter", "+15% ضرر، -10% درع", "+15% damage, -10% shield", true, "damage"),
                    CharacterTrait("tr_stubborn", "عنيد", "Stubborn", "+20% هيكل", "+20% hull", true, "hull"),
                    CharacterTrait("tr_coward", "حذر", "Cautious", "خطر أقل، ربح أقل", "Lower risk, lower reward", false, "risk"),
                    CharacterTrait("tr_scavenger", "كنّاس", "Scavenger", "+12% غنائم", "+12% loot", true, "loot")
                )
            )
        }
    }

    /** (#868) Select a starting trait. */
    fun chooseTrait(id: String): String {
        synchronized(stateLock) {
            ensureTraits()
            val t = player.traits.firstOrNull { it.id == id }
                ?: return Localization.text(language, "سمة غير معروفة", "Unknown trait")
            for (o in player.traits) o.selected = o.id == id
            return Localization.text(
                language,
                "سمة الشخصية: ${t.nameAr} — ${t.descAr}",
                "Character trait: ${t.nameEn} — ${t.descEn}"
            )
        }
    }

    /** (#869) 100k light-year club certification. */
    fun checkExplorerCertificate(): String {
        synchronized(stateLock) {
            val cert = player.certificate
            cert.cornersVisited = minOf(4, player.historicTrail.size / 6)
            cert.centreVisited = player.historicTrail.any { it.pos.length() < 4_000.0 }
            if (!cert.earned && cert.cornersVisited >= 4 && cert.centreVisited) {
                cert.earned = true
                cert.earnedDay = player.campaignDay
                player.credits += 150_000
                soundEngine?.playLevelUpFanfare()
                return Localization.text(
                    language,
                    "🎓 شهادة ${cert.nameAr}! +150,000 CR",
                    "🎓 ${cert.nameEn} certification earned! +150,000 CR"
                )
            }
            return Localization.text(
                language,
                "${cert.nameAr}: ${cert.cornersVisited}/4 أطراف · المركز ${if (cert.centreVisited) "✓" else "✗"}",
                "${cert.nameEn}: ${cert.cornersVisited}/4 corners · centre ${if (cert.centreVisited) "✓" else "✗"}"
            )
        }
    }

    /** (#870) Reputation store for experimental blueprints. */
    fun ensureReputationStore() {
        synchronized(stateLock) {
            if (player.reputationStore.isNotEmpty()) return
            player.reputationStore.addAll(
                listOf(
                    ReputationStoreItem("rs_railgun_x", "ريلغن تجريبي X", "Experimental Railgun X", 400, AlignmentAxis.LAW_ABIDING, blueprintKey = "bp_railgun_x"),
                    ReputationStoreItem("rs_plasma_hell", "مدفع بلازما جحيم", "Hellfire Plasma", 400, AlignmentAxis.LEGENDARY_PIRATE, blueprintKey = "bp_plasma_hell"),
                    ReputationStoreItem("rs_drive_core", "محرك النواة العميقة", "Deep Core Drive", 600, AlignmentAxis.GALACTIC_GUARDIAN, blueprintKey = "bp_core_drive"),
                    ReputationStoreItem("rs_cloak2", "عباءة متقدمة", "Advanced Cloak", 350, blueprintKey = "bp_cloak2"),
                    ReputationStoreItem("rs_limpet", "روبوت تعدين سريع", "Rapid Mining Limpet", 200, blueprintKey = "bp_limpet")
                )
            )
        }
    }

    /** (#870) Buy from the reputation store. */
    fun buyReputationItem(id: String): String {
        synchronized(stateLock) {
            ensureReputationStore()
            val item = player.reputationStore.firstOrNull { it.id == id }
                ?: return Localization.text(language, "عنصر غير موجود", "Item not found")
            if (item.purchased) return Localization.text(language, "مُشترى مسبقاً", "Already purchased")
            val rep = maxOf(player.karma, player.factionReputation.values.maxOrNull() ?: 0)
            if (rep < item.repCost) {
                return Localization.text(
                    language,
                    "سمعة غير كافية (تحتاج ${item.repCost}، لديك $rep)",
                    "Not enough reputation (need ${item.repCost}, have $rep)"
                )
            }
            item.requiresAlignment?.let { req ->
                if (player.alignment != req && player.alignment != AlignmentAxis.GALACTIC_GUARDIAN) {
                    return Localization.text(
                        language,
                        "يتطلب مظهر ${req.nameAr}",
                        "Requires the ${req.nameEn} alignment"
                    )
                }
            }
            item.purchased = true
            player.prestige.blueprintKept.add(item.blueprintKey)
            soundEngine?.playPickup()
            return Localization.text(
                language,
                "اشتريت ${item.nameAr} بنقاط السمعة — مخطط محفوظ للأبد",
                "Purchased ${item.nameEn} with reputation — blueprint kept forever"
            )
        }
    }

    /** (#871) Codex completion per category. */
    fun ensureCodex() {
        synchronized(stateLock) {
            if (player.codexCategories.isNotEmpty()) return
            player.codexCategories.addAll(
                listOf(
                    CodexCategory("cx_stars", "أنواع النجوم", "Star Classes", 24),
                    CodexCategory("cx_planets", "أنواع الكواكب", "Planet Classes", 11),
                    CodexCategory("cx_phenomena", "الظواهر", "Phenomena", 40),
                    CodexCategory("cx_biology", "الأحياء الفضائية", "Xenobiology", 32),
                    CodexCategory("cx_stations", "المحطات", "Stations", 16),
                    CodexCategory("cx_relics", "الآثار", "Relics", 20)
                )
            )
        }
    }

    /** (#871) Register a codex discovery. */
    fun discoverCodexEntry(categoryId: String): String {
        synchronized(stateLock) {
            ensureCodex()
            val cat = player.codexCategories.firstOrNull { it.id == categoryId }
                ?: return Localization.text(language, "فئة غير معروفة", "Unknown category")
            if (cat.discoveredEntries < cat.totalEntries) cat.discoveredEntries++
            player.codexEntriesDiscovered += 1
            soundEngine?.playScanComplete()
            val overall = player.codexCategories.map { it.pct }.average()
            return Localization.text(
                language,
                "الموسوعة: ${cat.nameAr} ${cat.discoveredEntries}/${cat.totalEntries} · الإكمال الكلي ${overall.toInt()}%",
                "Codex: ${cat.nameEn} ${cat.discoveredEntries}/${cat.totalEntries} · overall ${overall.toInt()}%"
            )
        }
    }

    /** (#871) Overall codex completion. */
    fun codexCompletionPct(): Float {
        if (player.codexCategories.isEmpty()) return 0f
        return player.codexCategories.map { it.pct }.average().toFloat()
    }

    /** (#864) Research points from surveying. */
    fun gainResearchPoints(amount: Int): String {
        synchronized(stateLock) {
            player.research.points += amount
            player.research.totalEarned += amount
            return Localization.text(
                language,
                "+$amount نقطة بحث (المجموع ${player.research.points})",
                "+$amount research points (${player.research.points} total)"
            )
        }
    }

    /** (#864) Spend research points to unlock a lab tech. */
    fun unlockResearchTech(techId: String, nameAr: String, nameEn: String, cost: Int): String {
        synchronized(stateLock) {
            if (player.research.unlockedTechs.contains(techId)) {
                return Localization.text(language, "التقنية مفتوحة بالفعل", "Tech already unlocked")
            }
            if (player.research.points < cost) {
                return Localization.text(
                    language,
                    "نقاط بحث غير كافية (تحتاج $cost)",
                    "Not enough research points (need $cost)"
                )
            }
            player.research.points -= cost
            player.research.unlockedTechs.add(techId)
            player.research.labLevel += 1
            soundEngine?.playScanComplete()
            return Localization.text(
                language,
                "فتحت تقنية $nameAr — مستوى المختبر ${player.research.labLevel}",
                "Unlocked $nameEn — lab level ${player.research.labLevel}"
            )
        }
    }

    /** (#863) Ship mastery XP and cosmetic unlocks. */
    fun awardShipMastery(xp: Int): String {
        synchronized(stateLock) {
            val hull = player.hullType
            var m = player.shipMasteries.firstOrNull { it.hull == hull }
            if (m == null) {
                m = ShipMastery(hull)
                player.shipMasteries.add(m)
            }
            m.masteryXp += xp
            m.missionsInHull += 1
            val newRank = (m.masteryXp / 1_000).coerceAtMost(5)
            var unlockedText = ""
            if (newRank > m.rank) {
                m.rank = newRank
                when (newRank) {
                    2 -> { m.decalUnlocked = true; unlockedText = Localization.text(language, " · شعار السفينة", " · hull decal") }
                    3 -> { m.paintUnlocked = true; unlockedText = Localization.text(language, " · طلاء حصري", " · exclusive paint") }
                    4 -> { m.engineTintUnlocked = true; unlockedText = Localization.text(language, " · تلوين المحرك", " · engine tint") }
                }
            }
            return Localization.text(
                language,
                "إتقان ${hull.nameAr}: رتبة ${m.rank}/5 (${m.masteryXp} خبرة)$unlockedText",
                "${hull.nameEn} mastery: rank ${m.rank}/5 (${m.masteryXp} xp)$unlockedText"
            )
        }
    }

    /** (#862) Prestige / New Game+ deep core. */
    fun startNewGamePlus(): String {
        synchronized(stateLock) {
            player.prestige.prestigeLevel += 1
            player.prestige.dangerMultiplier = 1f + player.prestige.prestigeLevel * 0.35f
            player.prestige.lastPrestigeDay = player.campaignDay
            player.progressionMode = ProgressionMode.NEW_GAME_PLUS
            player.campaignDay = 1
            player.credits = 5_000 * player.prestige.prestigeLevel
            player.campaignDay = 1
            reportAchievement("ach_prestige", 1)
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "بدأت Deep Core+ (برستيج ${player.prestige.prestigeLevel}) — خطر ×${String.format("%.2f", player.prestige.dangerMultiplier)} مع احتفاظ المخططات والتحف",
                "Started Deep Core+ (prestige ${player.prestige.prestigeLevel}) — danger ×${String.format("%.2f", player.prestige.dangerMultiplier)}, blueprints and relics retained"
            )
        }
    }

    /** (#858, #859) Switch progression mode. */
    fun setProgressionMode(mode: ProgressionMode): String {
        synchronized(stateLock) {
            player.progressionMode = mode
            player.sandboxUnlimited = mode == ProgressionMode.SANDBOX
            if (mode == ProgressionMode.SANDBOX) {
                player.credits = 999_999_999
                player.fuel = player.maxFuelCapacity()
                player.hull = player.maxHull()
                player.shield = player.maxShield()
            }
            if (mode == ProgressionMode.IRONMAN) player.ironmanLives = 1
            reportAchievement("ach_sandbox", if (mode == ProgressionMode.SANDBOX) 1 else 0)
            return Localization.text(
                language,
                "نمط التقدّم: ${mode.nameAr}${if (mode == ProgressionMode.IRONMAN) " — حياة واحدة فقط" else ""}",
                "Progression mode: ${mode.nameEn}${if (mode == ProgressionMode.IRONMAN) " — a single life only" else ""}"
            )
        }
    }

    /** (#858) Handle a death under the active ruleset. */
    fun handleProgressionDeath(): String {
        synchronized(stateLock) {
            return when (player.progressionMode) {
                ProgressionMode.IRONMAN -> {
                    player.ironmanDeaths += 1
                    player.ironmanLives = 0
                    soundEngine?.playAlert()
                    Localization.text(
                        language,
                        "انتهت رحلة Ironman — السجل محفوظ كأسطورة (${player.ironmanDeaths} وفاة)",
                        "Ironman run over — the record stands as legend (${player.ironmanDeaths} deaths)"
                    )
                }
                else -> Localization.text(language, "أُعيد إنعاشك في المحطة الأخيرة", "Rebuilt at the last station")
            }
        }
    }

    /** (#878) Dynamic threat scaling from combat rank. */
    fun updateThreatScaling(): String {
        synchronized(stateLock) {
            val t = player.threatScaling
            t.scaledPirateLevel = t.basePirateLevel + player.combatRankIndex
            t.mineDensityMult = 1f + player.combatRankIndex * 0.18f
            t.eliteSpawnChancePct = 8f + player.combatRankIndex * 6f
            t.lastScaledDay = player.campaignDay
            return Localization.text(
                language,
                "تصعيد التهديد: مستوى القراصنة ${t.scaledPirateLevel} · كثافة الألغام ×${String.format("%.2f", t.mineDensityMult)} · فرصة النخبة ${t.eliteSpawnChancePct.toInt()}%",
                "Threat scaling: pirate level ${t.scaledPirateLevel} · mine density ×${String.format("%.2f", t.mineDensityMult)} · elite chance ${t.eliteSpawnChancePct.toInt()}%"
            )
        }
    }

    /** (#879) Secret organisation permits. */
    fun ensureSecretPermits() {
        synchronized(stateLock) {
            if (player.secretPermits.isNotEmpty()) return
            player.secretPermits.addAll(
                listOf(
                    SecretPermit("perm_dark", "منظمة الظل", "The Shadow Syndicate", "حجاب الظلام", "Veil of Shadow", "كارما -300", "-300 karma"),
                    SecretPermit("perm_light", "مجلس الفجر", "Dawn Council", "قلب المجرة", "Galactic Heart", "كارما +300", "+300 karma"),
                    SecretPermit("perm_codex", "أوصياء الكوديكس", "Codex Wardens", "أرشيف الأقدمين", "Ancients Archive", "50 مدخل كوديكس", "50 codex entries"),
                    SecretPermit("perm_iron", "حرس الحديد", "Iron Guard", "ثكنة الحدود", "Frontier Barracks", "رتبة قتالية Elite", "Elite combat rank")
                )
            )
        }
    }

    /** (#879) Request a secret permit. */
    fun requestSecretPermit(id: String): String {
        synchronized(stateLock) {
            ensureSecretPermits()
            val permit = player.secretPermits.firstOrNull { it.id == id }
                ?: return Localization.text(language, "تصريح غير معروف", "Unknown permit")
            if (permit.granted) return Localization.text(language, "لديك هذا التصريح", "You already hold this permit")
            val qualifies = when (id) {
                "perm_dark" -> player.karma <= -300
                "perm_light" -> player.karma >= 300
                "perm_codex" -> player.codexEntriesDiscovered >= 50
                "perm_iron" -> player.combatRankIndex >= 8
                else -> false
            }
            if (!qualifies) {
                return Localization.text(
                    language,
                    "مرفوض — ${permit.requirementAr}",
                    "Refused — ${permit.requirementEn}"
                )
            }
            permit.granted = true
            permit.grantedDay = player.campaignDay
            reportAchievement("ach_permit", 1)
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "${permit.orgAr} منحتك تصريح دخول ${permit.systemAr}",
                "${permit.orgEn} granted you entry to ${permit.systemEn}"
            )
        }
    }

    /** (#880) Grade a completed mission. */
    fun gradeMission(missionId: String, accuracyPct: Float, timeSec: Float, parTimeSec: Float): String {
        synchronized(stateLock) {
            val grade = when {
                accuracyPct >= 90f && timeSec <= parTimeSec * 0.7f -> PerformanceGrade.S
                accuracyPct >= 75f && timeSec <= parTimeSec -> PerformanceGrade.A
                accuracyPct >= 55f -> PerformanceGrade.B
                accuracyPct >= 30f -> PerformanceGrade.C
                else -> PerformanceGrade.D
            }
            val bonus = (25_000 * grade.multiplier).toInt()
            player.credits += bonus
            player.missionGrades.add(MissionGradeRecord(missionId, grade, accuracyPct, timeSec, bonus, player.campaignDay))
            while (player.missionGrades.size > 40) player.missionGrades.removeAt(0)
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "تقييم المهمة: ${grade.nameEn} (دقة ${accuracyPct.toInt()}٪ · وقت ${timeSec.toInt()} ث) — مكافأة $bonus CR",
                "Mission grade: ${grade.nameEn} (accuracy ${accuracyPct.toInt()}% · ${timeSec.toInt()}s) — bonus $bonus CR"
            )
        }
    }

    /** (#881) Ship name and registration plate. */
    fun setShipRegistration(name: String, registration: String): String {
        synchronized(stateLock) {
            val reg = player.shipRegistration
            reg.shipName = name.ifBlank { reg.shipName }
            reg.registrationId = registration.ifBlank { reg.registrationId }
            reg.renameCount += 1
            reg.showOnHull = true
            return Localization.text(
                language,
                "سفينتك: «${reg.shipName}» · تسجيل ${reg.registrationId} — محفور على الهيكل",
                "Your ship: \"${reg.shipName}\" · registration ${reg.registrationId} — painted on the hull"
            )
        }
    }

    /** (#882) Donate to frontier station construction. */
    fun donateToStation(credits: Int): String {
        synchronized(stateLock) {
            if (player.credits < credits) {
                return Localization.text(language, "رصيد غير كافٍ", "Not enough credits")
            }
            player.credits -= credits
            player.stationFunding.creditsDonated += credits
            if (player.stationFunding.creditsDonated >= 250_000 && !player.stationFunding.founderTitleEarned) {
                player.stationFunding.founderTitleEarned = true
                player.stationFunding.stationsFunded += 1
                soundEngine?.playLevelUpFanfare()
                grantTitle("title_founder")
                return Localization.text(
                    language,
                    "🏗 اكتمل تمويل المحطة! لقب «مؤسس المحطة» ممنوح",
                    "🏗 Station funding complete! The \"Station Founder\" title is yours"
                )
            }
            return Localization.text(
                language,
                "تبرعت بـ$credits CR (${player.stationFunding.creditsDonated}/250,000)",
                "Donated $credits CR (${player.stationFunding.creditsDonated}/250,000)"
            )
        }
    }

    /** (#854) Title catalogue. */
    fun ensureTitles() {
        synchronized(stateLock) {
            if (player.honorTitles.isNotEmpty()) return
            player.honorTitles.addAll(
                listOf(
                    HonorTitle("title_founder", "مؤسس المحطة", "Station Founder", "موّل بناء محطة", "Fund a station build", "paint_gold"),
                    HonorTitle("title_ace", "الآس", "The Ace", "25 انتصاراً قتالياً", "25 combat victories", "decal_ace"),
                    HonorTitle("title_pioneer", "الرائد", "The Pioneer", "100 نظام مكتشَف", "100 systems visited", "paint_nebula"),
                    HonorTitle("title_guardian", "حامي المجرة", "Galactic Guardian", "كارما +500", "+500 karma", "decal_guardian"),
                    HonorTitle("title_pirate", "قرصان أسطوري", "Legendary Pirate", "كارما -500", "-500 karma", "paint_blood"),
                    HonorTitle("title_elite", "أفق النخبة", "Elite Horizon", "Elite في كل المسارات", "Elite on every track", "paint_elite"),
                    HonorTitle("title_biologist", "عالم أحياء", "Xenobiologist", "30 كائناً فضائياً", "30 alien species", "decal_bio"),
                    HonorTitle("title_century", "نادي المائة ألف", "100k Club", "زيارة أطراف المجرة الأربعة", "Visit all four galactic corners", "paint_void")
                )
            )
        }
    }

    /** (#854) Grant a title. */
    fun grantTitle(id: String): String {
        synchronized(stateLock) {
            ensureTitles()
            val t = player.honorTitles.firstOrNull { it.id == id }
                ?: return Localization.text(language, "لقب غير معروف", "Unknown title")
            if (t.earned) return Localization.text(language, "اللقب ممنوح بالفعل", "Title already earned")
            t.earned = true
            if (t.cosmeticUnlock.isNotBlank()) player.prestige.relicsKept.add(t.cosmeticUnlock)
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "🎖 لقب جديد: ${t.nameAr} (فتح ${t.cosmeticUnlock})",
                "🎖 New title: ${t.nameEn} (unlocked ${t.cosmeticUnlock})"
            )
        }
    }

    /** (#854) Equip a title shown beside the pilot name. */
    fun equipTitle(id: String): String {
        synchronized(stateLock) {
            ensureTitles()
            val t = player.honorTitles.firstOrNull { it.id == id }
                ?: return Localization.text(language, "لقب غير معروف", "Unknown title")
            if (!t.earned) return Localization.text(language, "لم تحصل على هذا اللقب بعد", "You have not earned this title")
            for (o in player.honorTitles) o.equipped = o.id == id
            player.equippedTitleId = id
            return Localization.text(language, "اللقب الظاهر: ${t.nameAr}", "Displayed title: ${t.nameEn}")
        }
    }

    /** (#875) Milestones. */
    fun ensureMilestones() {
        synchronized(stateLock) {
            if (player.milestones.isNotEmpty()) return
            player.milestones.addAll(
                listOf(
                    Milestone("ms_million", "أول مليون", "First Million", 1_000_000L),
                    Milestone("ms_systems", "100 نظام مكتشَف", "100 Systems Discovered", 100L),
                    Milestone("ms_pirates", "50 قرصاناً", "50 Pirates Downed", 50L),
                    Milestone("ms_ly", "10,000 سنة ضوئية", "10,000 Light Years", 10_000L),
                    Milestone("ms_elite", "رتبة Elite", "Elite Rank", 1L)
                )
            )
        }
    }

    /** (#875) Update milestones against live counters. */
    fun updateMilestones(): String {
        synchronized(stateLock) {
            ensureMilestones()
            for (m in player.milestones) {
                m.currentValue = when (m.id) {
                    "ms_million" -> player.credits.toLong()
                    "ms_systems" -> player.historicTrail.size.toLong()
                    "ms_pirates" -> player.careerStats.shipsDestroyed.toLong()
                    "ms_ly" -> player.careerStats.distanceLy.toLong()
                    "ms_elite" -> if (player.combatRankIndex >= 8) 1L else 0L
                    else -> m.currentValue
                }
                if (!m.reached && m.currentValue >= m.targetValue) {
                    m.reached = true
                    m.reachedDay = player.campaignDay
                    player.credits += 25_000
                    soundEngine?.playLevelUpFanfare()
                }
            }
            val reached = player.milestones.count { it.reached }
            return Localization.text(
                language,
                "المحطات البارزة: $reached/${player.milestones.size}",
                "Milestones: $reached/${player.milestones.size}"
            )
        }
    }

    /** (#876, #877) Personal station and hangar showroom. */
    fun buildPersonalStation(): String {
        synchronized(stateLock) {
            if (player.fleetHangar.stationBuilt) {
                return Localization.text(language, "مقرك قائم بالفعل", "Your headquarters already stands")
            }
            val cost = 500_000
            if (player.credits < cost) {
                return Localization.text(language, "تحتاج $cost CR لبناء المقر", "You need $cost CR to build headquarters")
            }
            player.credits -= cost
            player.fleetHangar.stationBuilt = true
            player.fleetHangar.storedTreasures = player.prestige.relicsKept.size
            grantTitle("title_founder")
            return Localization.text(
                language,
                "🏗 بُني ${player.fleetHangar.stationNameAr} — مخزن كنوز ومرآب أسطول",
                "🏗 ${player.fleetHangar.stationNameEn} built — treasure vault and fleet hangar"
            )
        }
    }

    /** (#877) Open the hangar showroom and orbit the fleet. */
    fun openHangarShowroom(rotateDeg: Float = 30f): String {
        synchronized(stateLock) {
            val h = player.fleetHangar
            if (!h.stationBuilt) {
                return Localization.text(language, "ابنِ المقر أولاً", "Build headquarters first")
            }
            h.showroomOpen = true
            h.showroomRotationDeg = (h.showroomRotationDeg + rotateDeg) % 360f
            if (!h.shipsOwned.contains(player.hullType)) h.shipsOwned.add(player.hullType)
            return Localization.text(
                language,
                "قاعة العرض: ${h.shipsOwned.size} سفينة تحوم جنباً إلى جنب (دوران ${h.showroomRotationDeg.toInt()}°)",
                "Showroom: ${h.shipsOwned.size} ships floating side by side (${h.showroomRotationDeg.toInt()}° rotation)"
            )
        }
    }

    /** (#873) Skill challenges: time trials and gauntlet waves. */
    fun ensureChallenges() {
        synchronized(stateLock) {
            if (player.skillChallenges.isNotEmpty()) return
            player.skillChallenges.addAll(
                listOf(
                    SkillChallenge("ch_trial", "تحدي الزمن: دائرة المحطة", "Time Trial: Station Circuit", "TIME_TRIAL"),
                    SkillChallenge("ch_gauntlet", "موجات الساحة القتالية", "Combat Gauntlet Waves", "GAUNTLET"),
                    SkillChallenge("ch_austerity_v", "تحدي التقشف: Vanguard إلى القلب", "Austerity: Vanguard to the Core", "AUSTERITY", "بدون ترقيات محرك", "no engine upgrades"),
                    SkillChallenge("ch_austerity_r", "سباق Racer إلى Sagittarius A*", "Racer Dash to Sagittarius A*", "AUSTERITY", "سفينة Racer فقط", "Racer hull only"),
                    SkillChallenge("ch_mine", "تحدي التعدين العميق", "Deep Mining Sprint", "MINING")
                )
            )
        }
    }

    /** (#873) Run a skill challenge. */
    fun runSkillChallenge(id: String, score: Int = 0): String {
        synchronized(stateLock) {
            ensureChallenges()
            val ch = player.skillChallenges.firstOrNull { it.id == id }
                ?: return Localization.text(language, "تحدي غير معروف", "Unknown challenge")
            val finalScore = if (score > 0) score else (1_200 + player.level * 180)
            ch.attempts += 1
            ch.lastScore = finalScore
            if (finalScore > ch.bestScore) ch.bestScore = finalScore
            if (!ch.completed) {
                ch.completed = true
                player.credits += ch.rewardCredits
                soundEngine?.playLevelUpFanfare()
            }
            return Localization.text(
                language,
                "${ch.nameAr}: نتيجة $finalScore (أفضل ${ch.bestScore})${if (ch.restrictionAr.isNotBlank()) " — قيد: ${ch.restrictionAr}" else ""}",
                "${ch.nameEn}: score $finalScore (best ${ch.bestScore})${if (ch.restrictionEn.isNotBlank()) " — ${ch.restrictionEn}" else ""}"
            )
        }
    }

    /** (#874) Austerity run validation. */
    fun validateAusterityRun(hull: ShipHullType, engineUpgrades: Int): String {
        synchronized(stateLock) {
            ensureChallenges()
            val ok = (hull == ShipHullType.VANGUARD || hull == ShipHullType.RACER) && engineUpgrades == 0
            return Localization.text(
                language,
                if (ok) "✔ تحدي التقشف مؤكد: ${hull.nameAr} بلا ترقيات محرك"
                else "✘ التحدي غير مؤهل — يلزم Vanguard/Racer بلا ترقيات محرك",
                if (ok) "✔ Austerity challenge confirmed: ${hull.nameEn} with no engine upgrades"
                else "✘ Not eligible — Vanguard/Racer with zero engine upgrades required"
            )
        }
    }

    /** (#885) Legendary challenge systems gated behind codex riddles. */
    fun ensureLegendaryChallenges() {
        synchronized(stateLock) {
            if (player.legendaryChallenges.isNotEmpty()) return
            player.legendaryChallenges.addAll(
                listOf(
                    LegendaryChallenge(
                        "lg_void", "قبر الأقدمين", "Tomb of the Ancients",
                        "حيث يقبّل الظل جناح المجرة", "Where shadow kisses the galactic arm",
                        requiredCodexEntries = 20
                    ),
                    LegendaryChallenge(
                        "lg_siren", "نداء الحورية", "Siren's Call",
                        "خلف السديم الذي لا ينام", "Behind the nebula that never sleeps",
                        requiredCodexEntries = 40
                    ),
                    LegendaryChallenge(
                        "lg_crown", "تاج النواة", "Crown of the Core",
                        "حيث تنحني النجوم لثقب أسود", "Where stars bow to a black hole",
                        requiredCodexEntries = 60
                    )
                )
            )
        }
    }

    /** (#885) Solve the codex riddle to unlock a legendary challenge. */
    fun solveLegendaryRiddle(id: String): String {
        synchronized(stateLock) {
            ensureLegendaryChallenges()
            val lg = player.legendaryChallenges.firstOrNull { it.id == id }
                ?: return Localization.text(language, "تحدٍ غير معروف", "Unknown challenge")
            if (lg.unlocked) return Localization.text(language, "مفتوح بالفعل", "Already unlocked")
            if (player.codexEntriesDiscovered < lg.requiredCodexEntries) {
                return Localization.text(
                    language,
                    "اللغز مازال مغلقاً — تحتاج ${lg.requiredCodexEntries} مدخل كوديكس",
                    "The riddle stays sealed — ${lg.requiredCodexEntries} codex entries required"
                )
            }
            lg.unlocked = true
            soundEngine?.playSupercharge()
            return Localization.text(
                language,
                "🗝 انحلّ اللغز: ${lg.nameAr} ظهرت على الخريطة",
                "🗝 Riddle solved: ${lg.nameEn} appeared on the map"
            )
        }
    }

    /** (#886) Iron-streak bonus. */
    fun registerSurvivalStreak(): String {
        synchronized(stateLock) {
            player.ironStreak.currentStreak += 1
            if (player.ironStreak.currentStreak > player.ironStreak.bestStreak) {
                player.ironStreak.bestStreak = player.ironStreak.currentStreak
            }
            val bonus = 2_500 * player.ironStreak.currentStreak
            player.ironStreak.totalBonusCredits += bonus
            player.credits += bonus
            return Localization.text(
                language,
                "سلسلة بلا خسارة: ${player.ironStreak.currentStreak} (+$bonus CR)",
                "Iron streak: ${player.ironStreak.currentStreak} (+$bonus CR)"
            )
        }
    }

    /** (#887) Deep-space rescuer specialisation. */
    fun unlockRescuerSpecialisation(): String {
        synchronized(stateLock) {
            if (player.rescuer.unlocked) {
                return Localization.text(language, "التخصص مفتوح بالفعل", "Specialisation already unlocked")
            }
            player.rescuer.unlocked = true
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "🚑 تخصص «منقذ الفضاء العميق» مفتوح — إشارات طوارئ حصرية بجوائز خرافية",
                "🚑 Deep-space rescuer unlocked — exclusive emergency signals with colossal rewards"
            )
        }
    }

    /** (#887) Answer an exclusive rescue signal. */
    fun answerRescueSignal(): String {
        synchronized(stateLock) {
            if (!player.rescuer.unlocked) {
                return Localization.text(language, "التخصص غير مفتوح", "Specialisation not unlocked")
            }
            player.rescuer.rescueSignalsCompleted += 1
            player.rescuer.exclusiveSignalsSeen += 1
            val pay = 40_000 + player.level * 900
            player.rescuer.hazardPayEarned += pay
            player.credits += pay
            adjustKarma(12, "إنقاذ أرواح", "Lives saved")
            return Localization.text(
                language,
                "أُنقذ الطاقم المفقود — أجر مخاطر $pay CR (${player.rescuer.rescueSignalsCompleted} إنقاذ)",
                "Lost crew rescued — $pay CR hazard pay (${player.rescuer.rescueSignalsCompleted} rescues)"
            )
        }
    }

    /** (#888) Negotiation: warehouse capacity and allied discounts. */
    fun negotiateDeal(faction: MajorFaction): String {
        synchronized(stateLock) {
            val rep = player.factionReputation[faction] ?: 0
            val discount = (rep / 40f).coerceIn(0f, 25f)
            player.negotiation.dealsBrokered += 1
            player.negotiation.alliedDiscountPct = maxOf(player.negotiation.alliedDiscountPct, discount)
            player.negotiation.bestDiscountPct = maxOf(player.negotiation.bestDiscountPct, discount)
            player.negotiation.warehouseCapacityBonusPct = (player.negotiation.warehouseCapacityBonusPct + 3f).coerceAtMost(40f)
            return Localization.text(
                language,
                "وساطة مع ${faction.nameAr}: خصم ${String.format("%.1f", discount)}% · سعة مستودع +${player.negotiation.warehouseCapacityBonusPct.toInt()}%",
                "Brokered with ${faction.nameEn}: ${String.format("%.1f", discount)}% discount · +${player.negotiation.warehouseCapacityBonusPct.toInt()}% warehouse capacity"
            )
        }
    }

    /** (#889) Deeper galactic analysis tools unlocked by level. */
    fun galacticAnalysisReport(): String {
        synchronized(stateLock) {
            val unlocked = player.level >= 5
            return if (!unlocked) {
                Localization.text(language, "أدوات التحليل تفتح عند المستوى 5", "Analysis tools unlock at level 5")
            } else {
                val next = storySystems.firstOrNull { it.index == (currentSystem().index + 1) % storySystems.size }
                Localization.text(
                    language,
                    "تحليل مجري (مستوى ${player.level}): الظاهرة القادمة — ${if (next != null && next.starKind == StarKind.MAGNETAR) "نجم نيوتروني" else "تحوّل طيفي"} في ${next?.nameAr ?: "النظام التالي"}",
                    "Galactic analysis (lv ${player.level}): next phenomenon — ${if (next != null && next.starKind == StarKind.MAGNETAR) "a neutron star" else "a spectral shift"} in ${next?.nameEn ?: "the next system"}"
                )
            }
        }
    }

    /** (#890) Self-run science harvest race. */
    fun startScienceRace(): String {
        synchronized(stateLock) {
            player.scienceRace.active = true
            player.scienceRace.samplesThisTrip = 0
            player.scienceRace.totalRaces += 1
            return Localization.text(
                language,
                "بدأ سباق البيانات العلمية — لا رسو حتى تجمع أكبر عدد من العينات",
                "Science harvest race started — no docking until you bank the most samples"
            )
        }
    }

    /** (#890) Log a science sample during the race. */
    fun logScienceSample(): String {
        synchronized(stateLock) {
            val race = player.scienceRace
            race.samplesThisTrip += 1
            race.bestSingleTripSamples = maxOf(race.bestSingleTripSamples, race.samplesThisTrip)
            return Localization.text(
                language,
                "عينة ${race.samplesThisTrip} في هذه الرحلة (أفضل رحلة ${race.bestSingleTripSamples})",
                "Sample ${race.samplesThisTrip} this trip (best trip ${race.bestSingleTripSamples})"
            )
        }
    }

    /** (#891) Save a loadout preset. */
    fun saveLoadoutPreset(nameAr: String, nameEn: String, weapon: String, utility: String, cargo: String): String {
        synchronized(stateLock) {
            val preset = LoadoutPreset(
                id = "load_${player.loadoutPresets.size}",
                nameAr = nameAr.ifBlank { "تجهيز ${player.loadoutPresets.size + 1}" },
                nameEn = nameEn.ifBlank { "Loadout ${player.loadoutPresets.size + 1}" },
                hull = player.hullType,
                weaponProfile = weapon,
                utilityProfile = utility,
                cargoProfile = cargo
            )
            player.loadoutPresets.add(preset)
            return Localization.text(
                language,
                "حُفظ تجهيز «${preset.nameAr}» (${weapon}/${utility}/${cargo})",
                "Saved loadout \"${preset.nameEn}\" (${weapon}/${utility}/${cargo})"
            )
        }
    }

    /** (#891) Apply a loadout preset. */
    fun applyLoadoutPreset(id: String): String {
        synchronized(stateLock) {
            val p = player.loadoutPresets.firstOrNull { it.id == id }
                ?: return Localization.text(language, "تجهيز غير موجود", "Loadout not found")
            p.appliedCount += 1
            return Localization.text(
                language,
                "طُبّق تجهيز ${p.nameAr} على ${p.hull.nameAr}",
                "Applied ${p.nameEn} to ${p.hull.nameEn}"
            )
        }
    }

    /** (#892) Compare your ship to class reference figures. */
    fun compareToClassReference(): String {
        synchronized(stateLock) {
            val hull = player.hullType
            val refTopSpeed = hull.baseMaxSpeed
            val ratio = (player.vel.length() / refTopSpeed.coerceAtLeast(1.0) * 100.0).coerceIn(0.0, 200.0)
            return Localization.text(
                language,
                "الكفاءة مقابل مرجع ${hull.nameAr}: ${ratio.toInt()}% من السرعة القياسية · هيكل ${(player.hull / player.maxHull() * 100).toInt()}% · درع ${(player.shield / player.maxShield() * 100).toInt()}%",
                "Efficiency vs ${hull.nameEn} benchmarks: ${ratio.toInt()}% of reference speed · hull ${(player.hull / player.maxHull() * 100).toInt()}% · shield ${(player.shield / player.maxShield() * 100).toInt()}%"
            )
        }
    }

    /** (#893) Historical fault and repair log. */
    fun logHullFault(faultAr: String, faultEn: String, repaired: Boolean, cost: Int, causeAr: String = "", causeEn: String = ""): String {
        synchronized(stateLock) {
            player.hullFaultLog.add(
                HullFaultRecord(
                    id = "fault_${player.hullFaultLog.size}",
                    faultAr = faultAr,
                    faultEn = faultEn,
                    day = player.campaignDay,
                    repaired = repaired,
                    costCredits = cost,
                    causeAr = causeAr,
                    causeEn = causeEn
                )
            )
            while (player.hullFaultLog.size > 50) player.hullFaultLog.removeAt(0)
            return Localization.text(
                language,
                "سجل الهيكل: $faultAr (يوم ${player.campaignDay})${if (repaired) " — أُصلح" else ""}",
                "Hull log: $faultEn (day ${player.campaignDay})${if (repaired) " — repaired" else ""}"
            )
        }
    }

    /** (#894) Dynamic menu theme based on last system. */
    fun updateMenuTheme(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val themeId = "menu_${sys.starKind.name.lowercase()}"
            val themeAr = when (sys.starKind) {
                StarKind.BLACK_HOLE -> "أفق الحدث"
                StarKind.MAGNETAR -> "وميض النيوترون"
                StarKind.PULSAR -> "نبض الراديو"
                StarKind.RED_SUPERGIANT -> "لهب العملاق الأحمر"
                StarKind.QUASAR -> "وهج الكوازار"
                else -> "الفضاء العميق"
            }
            val themeEn = when (sys.starKind) {
                StarKind.BLACK_HOLE -> "Event Horizon"
                StarKind.MAGNETAR -> "Neutron Glimmer"
                StarKind.PULSAR -> "Radio Pulse"
                StarKind.RED_SUPERGIANT -> "Red Giant Blaze"
                StarKind.QUASAR -> "Quasar Glow"
                else -> "Deep Space"
            }
            if (player.menuTheme.currentThemeId != themeId) {
                player.menuTheme.changes += 1
                if (!player.menuTheme.themesUnlocked.contains(themeId)) player.menuTheme.themesUnlocked.add(themeId)
                player.menuTheme.currentThemeId = themeId
                player.menuTheme.currentThemeAr = themeAr
                player.menuTheme.currentThemeEn = themeEn
                player.menuTheme.lastSystemSeed = sys.seed
            }
            return Localization.text(
                language,
                "خلفية القائمة: $themeAr (${player.menuTheme.themesUnlocked.size} نمطاً مفتوحاً)",
                "Menu backdrop: $themeEn (${player.menuTheme.themesUnlocked.size} themes unlocked)"
            )
        }
    }

    /** (#895) Rare discovery honorifics. */
    fun ensureRareDiscoveries() {
        synchronized(stateLock) {
            if (player.rareDiscoveries.isNotEmpty()) return
            player.rareDiscoveries.addAll(
                listOf(
                    RareDiscovery(
                        "rd_ringed_moon", "قمر حيوي حول عملاق غازي", "Living Moon of a Gas Giant",
                        "قمر يدور حول عملاق غازي قرب ثقب أسود", "A moon orbiting a gas giant near a black hole",
                        titleAr = "صائد الأقمار", titleEn = "Moon Hunter"
                    ),
                    RareDiscovery(
                        "rd_diamond", "كوكب ألماسي", "Diamond World",
                        "كوكب كربوني متبلور", "A crystalline carbon world",
                        titleAr = "صائغ النجوم", titleEn = "Star Jeweller"
                    ),
                    RareDiscovery(
                        "rd_rogue", "عالم مارق", "Rogue World",
                        "كوكب بلا نجم", "A planet with no star",
                        titleAr = "تائه بين النجوم", titleEn = "Stellar Wanderer"
                    )
                )
            )
        }
    }

    /** (#895) Register a rare discovery. */
    fun registerRareDiscovery(id: String): String {
        synchronized(stateLock) {
            ensureRareDiscoveries()
            val rd = player.rareDiscoveries.firstOrNull { it.id == id }
                ?: return Localization.text(language, "اكتشاف غير معروف", "Unknown discovery")
            if (rd.found) return Localization.text(language, "مسجّل مسبقاً", "Already logged")
            rd.found = true
            player.rareUniquesFound.add(id)
            player.credits += 80_000
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "✨ اكتشاف نادر: ${rd.nameAr}! لقب «${rd.titleAr}» (+80,000 CR)",
                "✨ Rare discovery: ${rd.nameEn}! Title \"${rd.titleEn}\" (+80,000 CR)"
            )
        }
    }

    /** (#872) Hidden unique relic in a far-arm system. */
    fun recoverHiddenRelic(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val farArm = sys.galPosLy.length() > 12_000.0
            if (!farArm) {
                return Localization.text(
                    language,
                    "لا تذكارات فريدة هنا — ابحث في أطراف أذرع المجرة البعيدة",
                    "No unique relics here — search the far edges of the galactic arms"
                )
            }
            val relic = "relic_${sys.index}_${player.prestige.relicsKept.size}"
            player.prestige.relicsKept.add(relic)
            player.credits += 120_000
            return Localization.text(
                language,
                "🪙 تذكار فريد من ${sys.nameAr}: $relic (+120,000 CR)",
                "🪙 Unique relic recovered from ${sys.nameEn}: $relic (+120,000 CR)"
            )
        }
    }

    /** (#896) Weapon diversity rewards. */
    fun recordWeaponUse(weaponId: String, manoeuvre: Boolean = false): String {
        synchronized(stateLock) {
            val w = player.weaponDiversity
            w.weaponUseCounts[weaponId] = (w.weaponUseCounts[weaponId] ?: 0) + 1
            if (manoeuvre) w.manoeuvresUsed += 1
            val distinct = w.weaponUseCounts.count { it.value >= 5 }
            w.diversityBonusPct = (distinct * 4f).coerceAtMost(20f)
            if (distinct >= 3 && (player.weaponDiversity.lastBonusDay != player.campaignDay)) {
                player.weaponDiversity.lastBonusDay = player.campaignDay
                player.credits += 15_000
                return Localization.text(
                    language,
                    "تنوّع الأسلحة: $distinct أنواع — مكافأة 15,000 CR (+${w.diversityBonusPct.toInt()}% ضرر)",
                    "Weapon diversity: $distinct types — 15,000 CR bonus (+${w.diversityBonusPct.toInt()}% damage)"
                )
            }
            return Localization.text(
                language,
                "استخدام $weaponId: ${w.weaponUseCounts[weaponId]} (أنواع متنوعة ${w.weaponUseCounts.size})",
                "$weaponId used: ${w.weaponUseCounts[weaponId]} (${w.weaponUseCounts.size} weapon types)"
            )
        }
    }

    /** (#897) Achievement/exploration stats bundle for the pause menu. */
    fun progressionSummary(): String {
        synchronized(stateLock) {
            ensureAchievements()
            val done = player.achievements.count { it.unlocked }
            return Localization.text(
                language,
                "التقدّم: مستوى ${player.level} · نقاط مهارة ${player.skillPoints} · إنجازات $done/${player.achievements.size} · كوديكس ${codexCompletionPct().toInt()}% · كارما ${player.karma} (${player.alignment.nameAr})",
                "Progression: level ${player.level} · ${player.skillPoints} skill points · $done/${player.achievements.size} achievements · codex ${codexCompletionPct().toInt()}% · karma ${player.karma} (${player.alignment.nameEn})"
            )
        }
    }

    /** (#898) Apply a starter pack to a fresh save. */
    fun applyStarterPack(pack: StarterPack): String {
        synchronized(stateLock) {
            player.starterPack = pack
            when (pack) {
                StarterPack.TRADER -> {
                    player.credits += 40_000
                    player.cargo[ResourceType.RARE_METALS] = (player.cargo[ResourceType.RARE_METALS] ?: 0) + 30
                    player.negotiation.alliedDiscountPct = 4f
                }
                StarterPack.PIRATE -> {
                    player.credits += 8_000
                    player.karma -= 120
                    player.missiles = player.maxMissiles()
                    player.weaponHeats.firstOrNull()?.let { it.heatPct = 0f }
                }
                StarterPack.SOLDIER -> {
                    player.credits += 15_000
                    player.upgrades[UpgradeType.HULL] = 2
                }
                StarterPack.EXPLORER -> {
                    player.credits += 12_000
                    player.research.points += 15
                    player.fuel = player.maxFuelCapacity()
                }
            }
            reportAchievement("ach_sandbox", 0)
            return Localization.text(
                language,
                "حزمة البداية: ${pack.nameAr} — جاهز للانطلاق",
                "Starter pack: ${pack.nameEn} — ready to launch"
            )
        }
    }

    /** (#899) Generate a shareable pilot identity card. */
    fun generatePilotIdCard(): String {
        synchronized(stateLock) {
            val card = player.pilotIdCard
            val best = player.shipMasteries.maxByOrNull { it.masteryXp }?.hull ?: player.hullType
            val shareAr = "🚀 ${player.dossier.callsign} · المستوى ${player.level} · رتبة قتالية ${combatRanks[player.combatRankIndex]}\n" +
                "أفضل سفينة: ${best.nameAr} · إنجازات: ${player.achievements.count { it.unlocked }} · سنوات ضوئية: ${player.careerStats.distanceLy.toInt()}"
            val shareEn = "🚀 ${player.dossier.callsign} · Level ${player.level} · Combat rank ${combatRanks[player.combatRankIndex]}\n" +
                "Favourite ship: ${best.nameEn} · Achievements: ${player.achievements.count { it.unlocked }} · Light years: ${player.careerStats.distanceLy.toInt()}"
            card.generated = true
            card.shareTextAr = shareAr
            card.shareTextEn = shareEn
            card.shares += 1
            card.lastGeneratedDay = player.campaignDay
            return shareAr
        }
    }

    /** (#860) Update the pilot dossier. */
    fun updateDossier(callsign: String, bioAr: String = "", bioEn: String = ""): String {
        synchronized(stateLock) {
            player.dossier.callsign = callsign.ifBlank { player.dossier.callsign }
            if (bioAr.isNotBlank()) player.dossier.bioAr = bioAr
            if (bioEn.isNotBlank()) player.dossier.bioEn = bioEn
            player.dossier.favouriteShipId = player.hullType.name
            player.dossier.favouriteShipName = player.hullType.nameEn
            player.dossier.lastUpdatedDay = player.campaignDay
            return Localization.text(
                language,
                "ملف الطيار: ${player.dossier.callsign} · ${player.hullType.nameAr}",
                "Pilot dossier: ${player.dossier.callsign} · ${player.hullType.nameEn}"
            )
        }
    }

    /** (#883) Physiology upgrades scale with level. */
    fun applyPhysiologyUpgrades(): String {
        synchronized(stateLock) {
            val p = player.physiology
            p.highGravityToleranceG = 4.5f + player.level * 0.25f
            p.coolingResponsePct = 100f + player.level * 1.5f
            p.staminaPct = 100f + player.level * 2f
            p.neuralReflexPct = 100f + player.level * 1.2f
            return Localization.text(
                language,
                "فسيولوجيا الطيار: تحمل ${String.format("%.1f", p.highGravityToleranceG)}g · تبريد ${p.coolingResponsePct.toInt()}% · تحمّل ${p.staminaPct.toInt()}%",
                "Pilot physiology: ${String.format("%.1f", p.highGravityToleranceG)}g tolerance · cooling ${p.coolingResponsePct.toInt()}% · stamina ${p.staminaPct.toInt()}%"
            )
        }
    }

    /** (#884) Callsign recognition at station security. */
    fun transmitCallsign(): String {
        synchronized(stateLock) {
            val cs = player.callsignState
            val sys = currentSystem()
            if (!cs.knownSystems.contains(sys.seed)) cs.knownSystems.add(sys.seed)
            cs.scansRecognised += 1
            cs.lastTransmitDay = player.campaignDay
            cs.callsign = player.dossier.callsign
            val trust = cs.scansRecognised >= 5
            return Localization.text(
                language,
                "بُث النداء ${cs.callsign} — ${if (trust) "الحواسيب الأمنية تعرفك فوراً" else "تعرّف جزئي"} (${cs.knownSystems.size} نظاماً)",
                "Callsign ${cs.callsign} transmitted — ${if (trust) "station security recognises you instantly" else "partial recognition"} (${cs.knownSystems.size} systems)"
            )
        }
    }

    /** (#900) Elite Horizon fireworks at the station. */
    fun celebrateEliteHorizon(): String {
        synchronized(stateLock) {
            if (!player.eliteHorizonCelebrated) {
                checkEliteHorizon()
            }
            if (!player.eliteHorizonCelebrated) {
                return Localization.text(language, "لم تصل لأعلى رتبة بعد", "You have not reached the top rank yet")
            }
            player.fireworksShown += 1
            soundEngine?.playLevelUpFanfare()
            return Localization.text(
                language,
                "🎆 ألعاب نارية فضائية فوق المحطة احتفالاً بـ Elite Horizon (${player.fireworksShown})",
                "🎆 Space fireworks over the station celebrating Elite Horizon (${player.fireworksShown})"
            )
        }
    }

    /** Section 18 per-frame progression director. */
    private fun updateSection18Progression(dt: Float) {
        ensureAchievements()
        ensureTitles()
        ensureMilestones()
        ensureAbilities()
        ensureOrnaments()
        for (ab in player.abilities) {
            if (ab.cooldownRemaining > 0f) ab.cooldownRemaining = (ab.cooldownRemaining - dt).coerceAtLeast(0f)
            if (ab.activeRemaining > 0f) ab.activeRemaining = (ab.activeRemaining - dt).coerceAtLeast(0f)
        }
        // Rank XP from live activity
        s18MilestoneTick += dt
        if (s18MilestoneTick >= 2f) {
            s18MilestoneTick = 0f
            updateMilestones()
        }
        // Daily directive rotation
        examineDirective(dt)
        // Auto physiology upgrade on level changes (#883)
        applyPhysiologyAuto()
        // Elite Horizon sweep (#900)
        if (!player.eliteHorizonCelebrated) checkEliteHorizon()
        // Ironman life bookkeeping (#858)
        if (player.progressionMode == ProgressionMode.IRONMAN && player.hull <= 0f) {
            player.ironmanLives = 0
        }
        // Crew upkeep: wages and loyalty (#855, #856)
        updateCrewUpkeepTick(dt)
        // Codex total follows categories when nobody has logged anything yet (#871)
        if (player.codexEntriesDiscovered == 0 && player.codexCategories.isNotEmpty()) {
            player.codexEntriesDiscovered = player.codexCategories.sumOf { it.discoveredEntries }
        }
        // Ship registration follows the hull (#881)
        if (player.shipRegistration.showOnHull && player.shipRegistration.registrationId.startsWith("SO-")) {
            player.shipRegistration.registrationId = "SO-${(player.hullType.name.hashCode() and 0xFFFF).toString(16).uppercase()}"
        }
    }

    private fun examineDirective(dt: Float) {
        if (dt < 0f) return
        if (player.directives.isNotEmpty()) return
        if (player.directiveWeek != player.campaignDay / 7) ensureDirective()
    }

    /** Section 18 crew upkeep: daily salary bite and loyalty erosion when unpaid. */
    private fun updateCrewUpkeepTick(dt: Float) {
        if (player.crew.isEmpty()) return
        s18CrewTick += dt
        if (s18CrewTick < 60f) return
        s18CrewTick = 0f
        val salary = crewSalaryTotal()
        if (salary <= 0) return
        if (player.credits >= salary) {
            player.credits -= salary
            for (m in player.crew) {
                if (!m.lost) m.loyaltyPct = (m.loyaltyPct + 1.5f).coerceAtMost(100f)
            }
        } else {
            for (m in player.crew) {
                if (!m.lost) m.loyaltyPct -= 6f
            }
            val mutineer = player.crew.firstOrNull { !it.lost && it.loyaltyPct <= 0f }
            if (mutineer != null) {
                mutineer.lost = true
                mutineer.aboard = false
                player.crewLost += 1
                player.karma -= 15
                pushToast(
                    "${mutineer.nameAr} هجر السفينة — لم يُدفع الراتب",
                    "${mutineer.nameEn} abandoned ship — the payroll went unpaid",
                    "WARN", "👥"
                )
            }
        }
    }

    private fun applyPhysiologyAuto() {
        val p = player.physiology
        val target = 4.5f + player.level * 0.25f
        if (kotlin.math.abs(p.highGravityToleranceG - target) > 0.01f) {
            p.highGravityToleranceG = target
        }
    }


    /** (#852) Percentage progress inside the current rank rung. */
    private fun rankPct(xp: Int, index: Int): Float {
        if (index >= rankXpThreshold.size - 1) return 100f
        val floor = rankXpThreshold[index]
        val ceil = rankXpThreshold[index + 1]
        val span = (ceil - floor).coerceAtLeast(1)
        return ((xp - floor).toFloat() / span * 100f).coerceIn(0f, 100f)
    }

    fun createHudSnapshot(): HudSnapshot = synchronized(stateLock) {
        val nearTraffic = nearestTrafficVessel()
        val hostilesIncoming = currentSystem().trafficIncidents.any { !it.resolved && it.kindEn.contains("skirmish") }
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
        // Section 9 (#437, #444): Giant haulers & stranded ships on radar
        for (hg in sys.giantHaulers) if (hg.alive) addBlip(hg.pos, 0xFF34D399.toInt(), 7.0f)
        for (job in sys.refuelJobs) if (!job.rescued) addBlip(job.pos, 0xFFF97316.toInt(), 5.0f)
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
            festivalRaceAvailable = !isOnSurface && sys.festivalRaceActive && !festivalRaceActive && nearStation != null,
            stationSpecialization = sys.stations.firstOrNull()?.specialization ?: StationSpecialization.INDUSTRIAL,
            stationTechTier = sys.stations.firstOrNull()?.techTier ?: 1,
            marketDay = sys.marketDay,
            tradeSkillLevel = player.tradeSkillLevel,
            stolenLotsCount = player.stolenCargoLots.values.sum(),
            volatileCargoActive = player.volatileRuns.isNotEmpty(),
            volatileIntegrityPct = player.volatileRuns.minOfOrNull { it.integrityPct } ?: 100f,
            passengerContractsActive = player.passengerContracts.count { it.accepted && !it.delivered },
            fleetShipCount = player.tradeFleetShips.size,
            fleetLastProfit = player.tradeFleetShips.sumOf { it.lastRunProfit },
            loanDebtTotal = player.loanDebtTotal(),
            stockPortfolioValue = player.stockHoldings.values.sumOf { (it.shares * it.avgPrice).toInt() },
            homeStationLoyalty = player.homeStationLoyaltyPts,
            secondaryCurrency = player.secondaryCurrency,
            wearAlertActive = player.wearComponents.any { it.needsReplacement },
            nearGiantHaulerName = if (isOnSurface) null else sys.giantHaulers
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < 16_000.0 }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            strandedShipNearby = !isOnSurface && strandedShipInRange() != null,
            contrabandAboard = sys.forbiddenResources.any { (player.cargo[it] ?: 0) > 0 } || player.stolenCargoLots.isNotEmpty(),
            dockingFeeDue = if (nearStation != null) 18 + (sys.stations.firstOrNull()?.techTier ?: 1) * 9 else 0,
            // Section 10 HUD: Advanced Mining & Resource Extraction
            miningLaserType = player.equippedMiningLaser,
            miningHeatPct = player.miningHeatPct,
            miningBeamSplits = player.miningBeamSplits,
            asteroidClass = nearestMineableAsteroid()?.let { asteroidClassOf(it) } ?: AsteroidClass.ROCKY,
            asteroidCorePct = nearestMineableAsteroid()?.let { currentSystem().asteroidInteriors[it.id]?.corePurityPct ?: 0 } ?: 0,
            asteroidCoreResource = nearestMineableAsteroid()?.let {
                currentSystem().asteroidInteriors[it.id]?.coreResource ?: it.oreType
            } ?: ResourceType.IRON,
            asteroidHeatPct = (player.miningHeatPct * 0.9f).coerceIn(0f, 100f),
            asteroidFractured = nearestMineableAsteroid()?.let {
                currentSystem().asteroidInteriors[it.id]?.fractured ?: false
            } ?: false,
            interiorScanTarget = nearestMineableAsteroid()?.let {
                if (currentSystem().asteroidInteriors[it.id]?.scanRevealed == true) it.id else null
            },
            extractedOreTons = player.extractedOreTons,
            extractedOreValue = refineryNetValue(),
            refineryRunning = player.refineryRunning,
            refineryHeatPct = player.refineryHeatPct,
            refineryEfficiencyPct = player.refineryEfficiencyPct,
            refineryQueueCount = player.refineryBins.size,
            collectorDronesActive = player.collectorDrones.size,
            miningPlatformCount = player.miningPlatforms.size,
            rivalMinerNearby = if (isOnSurface) null else sys.rivalMiners
                .filter { it.alive }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < 4_000.0 }
                ?.let { Localization.text(language, it.callsignAr, it.callsignEn) },
            ringHotspotNearby = if (isOnSurface) null else sys.miningBeacons
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < 60_000.0 }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            extractionSiteTier = sys.extractionSiteTier,
            cometTailNearby = !isOnSurface && sys.comets.any {
                it.pos.distanceTo(player.pos) < it.scanRangeMeters() * 0.55
            },
            salvageWreckNearby = if (isOnSurface) null else sys.salvageWrecks
                .filter { !it.salvaged }
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < player.scanRangeMeters() * 2.0 }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            dustDensityPct = (miningFogDensity * 100f).toInt().coerceIn(0, 100),
            gasScoopActive = !isOnSurface && sys.gasGiantPockets.any { it.pos.distanceTo(player.pos) < 320_000.0 },
            gasScoopGas = sys.gasGiantPockets
                .minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?.takeIf { it.pos.distanceTo(player.pos) < 320_000.0 }
                ?.gas,
            miningSkillLevel = player.miningSkillLevel,
            miningSessionCredits = player.miningSessionCredits,
            limpetsOwned = player.limpetsOwned,
            darkMatterScoopActive = !isOnSurface && sys.neutronDebrisDisks.any {
                player.pos.distanceTo(it.centerPos) < it.outerRadiusMeters * 1.25
            },
            miningWarning = when {
                asteroidCollisionAlarm -> Localization.text(language, "إنذار تصادم كويكب متحرك!", "MOVING ASTEROID COLLISION ALARM!")
                acidCorrosionPct > 25f -> Localization.text(language, "تآكل حمضي على الدرع!", "ACIDIC SHIELD CORROSION!")
                player.miningHeatPct > 92f -> Localization.text(language, "ليزر التعدين محموم!", "MINING LASER OVERHEATING!")
                else -> null
            },
            // Section 11 HUD: Scientific Research, Survey & Astronomy
            activeRadioBand = player.activeRadioBand,
            radioFreqHz = player.fssFrequencyTuned,
            fssLockTarget = if (isOnSurface) null else nearestScannableBody()?.displayName,
            fssTuningPct = (player.scanTuningProgress * 100f).toInt().coerceIn(0, 100),
            scanCoveragePct = nearestScannableBody()?.let { player.mapCoveragePct[it.bodyId] ?: 0 } ?: 0,
            orbitalMapActive = !isOnSurface && player.surfaceMappedBodies.isNotEmpty(),
            earthSimilarityIndex = nearestScannableBody()?.let { scienceProfile(it.bodyId)?.earthSimilarityIndex ?: 0f } ?: 0f,
            bioSignatureLabel = nearestScannableBody()?.let { t ->
                scienceProfile(t.bodyId)?.let { pr ->
                    when {
                        pr.hasBioReefs -> Localization.text(language, "شعاب حيوية فضائية", "Space bio-reefs")
                        pr.hasFungalForests -> Localization.text(language, "غابات فطرية", "Fungal forests")
                        pr.hasCloudMicrobes -> Localization.text(language, "ميكروبات سحابية", "Cloud microbes")
                        pr.hasMicrobialLife -> Localization.text(language, "ميكروبات دقيقة", "Microbial life")
                        else -> null
                    }
                }
            },
            metallicityPct = sys.metallicity * 100f,
            geigerDoseMsv = player.cosmicRadiationDose,
            radiationDanger = player.cosmicRadiationDose > 40f,
            gravitationalWaveNear = sys.gravitationalWaveCount > 0 && player.pos.length() < sys.sunRadiusMeters * 90.0,
            xenoSignalNear = sys.anomalySites.any {
                it.kind == ScienceSignalKind.XENO_TRANSMISSION &&
                    it.pos.distanceTo(player.pos) < player.scanRangeMeters() * 12.0
            },
            derelictObservatoryNear = if (isOnSurface) null else sys.observatoryArchives
                .firstOrNull { !it.recovered && it.pos.distanceTo(player.pos) < player.scanRangeMeters() * 4.0 }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            photoModeActive = player.photoModeActive,
            opticalZoom = player.opticalZoomLevel,
            predictedEventLabel = player.scienceEvents
                .filter { !it.observed }
                .minByOrNull { it.hoursUntil }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            predictedEventHours = player.scienceEvents.filter { !it.observed }.minOfOrNull { it.hoursUntil } ?: 0f,
            goldilocksBodyNear = sys.planets
                .firstOrNull { (it.orbitRadiusMeters / AstronomicalUnits.AU_METERS) in sys.habitableZoneInnerAu..sys.habitableZoneOuterAu }
                ?.let { Localization.text(language, it.nameAr, it.nameEn) },
            constellationName = currentConstellation()?.let { Localization.text(language, it.nameAr, it.nameEn) },
            discoveriesCount = player.discoveries.size,
            furthestDistanceLy = player.furthestDistanceLy,
            labSamplesHeld = player.labSamples.count { !it.analysed },
            scienceCredits = player.scienceCreditsEarned,
            anomalyDetectorPulse = spaceTimeAnomalyDetected(),
            triangulationProgress = player.scienceSignals.firstOrNull { !it.sourceResolved }?.triangulationCount ?: 0,
            // Section 12 HUD: Space Stations & Living Megastructures
            stationHud = StationHudSnapshot(
                nearStationArchitecture = nearestStation()?.architecture,
                stationSpinRpm = nearestStation()?.spinRpm ?: 0f,
                dockingSequenceActive = player.dockingSequence != null,
                assignedPad = player.assignedPadIndex,
                radioGranted = player.dockingSequence?.radioGranted ?: false,
                harborAlignmentPct = player.dockingSequence?.alignedPct ?: 0f,
                dockingCountdownSec = player.dockingSequence?.secondsRemaining ?: 0f,
                mailSlotInRange = !isOnSurface && sys.stations.any {
                    it.hasMailSlot && it.pos.distanceTo(player.pos) < it.radiusMeters * 2.4
                },
                gravityMatchPct = player.dockingSequence?.rotationMatchPct ?: 0f,
                concourseAvailable = !isOnSurface && sys.stations.any { it.hasConcourse && it.pos.distanceTo(player.pos) < it.dockRangeMeters * 2f },
                observationDeckAvailable = !isOnSurface && sys.stations.any { it.hasObservationDeck && it.pos.distanceTo(player.pos) < it.dockRangeMeters * 2f },
                stationPopulationThousands = sys.stationPopulations.minByOrNull { p ->
                    (sys.stations.firstOrNull { it.id == p.stationId }?.pos?.distanceSqTo(player.pos)) ?: Double.MAX_VALUE
                }?.populationThousands ?: 0,
                litWindowsPct = sys.stationPopulations.firstOrNull()?.litWindowsPct ?: 0,
                stationEmergencyActive = sys.emergencies.any { !it.resolved },
                emergencyCrewTrapped = sys.emergencies.filter { !it.resolved }.sumOf { it.crewTrapped - it.rescued },
                nearMegastructureName = if (isOnSurface) null else sys.megastructures
                    .minByOrNull { it.pos.distanceSqTo(player.pos) }
                    ?.takeIf { it.pos.distanceTo(player.pos) < 2_500_000.0 }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                megastructureKind = sys.megastructures
                    .minByOrNull { it.pos.distanceSqTo(player.pos) }
                    ?.takeIf { it.pos.distanceTo(player.pos) < 2_500_000.0 }
                    ?.kind,
                spaceElevatorInRange = !isOnSurface && sys.megastructures.any {
                    it.kind == MegastructureKind.SPACE_ELEVATOR && it.pos.distanceTo(player.pos) < 400_000.0
                },
                orbitalRingNear = !isOnSurface && sys.megastructures.any {
                    it.kind == MegastructureKind.ORBITAL_RING && it.pos.distanceTo(player.pos) < 3_500_000.0
                },
                ringworldNear = !isOnSurface && sys.megastructures.any {
                    it.kind == MegastructureKind.RINGWORLD && it.pos.distanceTo(player.pos) < 40_000_000.0
                },
                hyperlaneRingNear = !isOnSurface && sys.hyperlaneRings.any { it.pos.distanceTo(player.pos) < 24_000.0 },
                graveyardNear = if (isOnSurface) null else sys.graveyards
                    .minByOrNull { it.pos.distanceSqTo(player.pos) }
                    ?.takeIf { it.pos.distanceTo(player.pos) < it.radiusMeters * 6.0 }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                penalColonyNear = if (isOnSurface) null else sys.penalColonies
                    .minByOrNull { it.pos.distanceSqTo(player.pos) }
                    ?.takeIf { it.pos.distanceTo(player.pos) < it.minefieldRadiusMeters * 3.0 }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                fuelDepotNear = !isOnSurface && sys.fuelDepots.any { it.pos.distanceTo(player.pos) < 30_000.0 },
                shipyardNear = if (isOnSurface) null else sys.orbitalShipyards
                    .firstOrNull { it.pos.distanceTo(player.pos) < 90_000.0 }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                radioArrayNear = !isOnSurface && sys.radioArrays.any { it.pos.distanceTo(player.pos) < 900_000.0 },
                biohazardLabNear = !isOnSurface && sys.bioHazardLabs.any { it.pos.distanceTo(player.pos) < 400_000.0 },
                vonNeumannNear = !isOnSurface && sys.vonNeumannFoundries.any { it.pos.distanceTo(player.pos) < 120_000.0 },
                derelictGeneratorNear = !isOnSurface && sys.derelictGenerators.any { it.pos.distanceTo(player.pos) < 25_000.0 },
                gasTankFarmNear = !isOnSurface && sys.gasTankFarms.any { it.pos.distanceTo(player.pos) < it.blastRadiusMeters * 3.0 },
                cargoArmCount = sys.cargoArms.size,
                defenceTowerCount = sys.defenceTowers.size,
                constructionProjectActive = sys.constructionProjects.any { !it.completed },
                constructionProgressPct = sys.constructionProjects.firstOrNull { !it.completed }?.progressPct?.toInt() ?: 0,
                playerStationModules = player.stationModulePlans.count { it.built },
                raceCourseActive = sys.raceCourses.any { it.active },
                raceGatesPassed = sys.raceCourses.firstOrNull()?.gatesPassed ?: 0,
                tugAvailable = nearestStation() != null,
                trafficViolation = dockingTrafficViolation,
                stationTrafficWarning = when {
                    player.dockingSequence != null && (player.dockingSequence?.secondsRemaining ?: 99f) < 25f ->
                        Localization.text(language, "مهلة الإرساء تنفد!", "DOCKING WINDOW CLOSING!")
                    dockingTrafficViolation -> Localization.text(language, "غرامة مرورية", "Traffic fine issued")
                    sys.emergencies.any { !it.resolved } -> Localization.text(language, "طوارئ في محطة!", "STATION EMERGENCY!")
                    else -> null
                },
            ),
            // Section 13 HUD: Navigation AI & Living Space Traffic (601-650)
            trafficHud = TrafficHudSnapshot(
                vesselsInSystem = sys.trafficVessels.size,
                freightersDocked = sys.stations.firstOrNull()?.dockedShipsHere ?: 0,
                gateQueueSize = sys.gateQueueSize,
                passengerBusesActive = sys.trafficVessels.count { it.role == CivilianVesselRole.PASSENGER_BUS },
                miningFleetsActive = sys.trafficVessels.count { it.role == CivilianVesselRole.MINING_FLEET },
                policeVessels = sys.trafficVessels.count { it.role == CivilianVesselRole.SYSTEM_AUTHORITY },
                rivalHuntersNear = sys.trafficVessels.count {
                    it.role == CivilianVesselRole.RIVAL_BOUNTY_HUNTER && it.pos.distanceTo(player.pos) < 90_000.0
                },
                militaryConvoys = sys.trafficVessels.count { it.role == CivilianVesselRole.MILITARY_CONVOY },
                maintenanceShuttles = sys.trafficVessels.count { it.role == CivilianVesselRole.MAINTENANCE_SHUTTLE },
                scienceVessels = sys.trafficVessels.count { it.role == CivilianVesselRole.SCIENCE_VESSEL },
                luxuryCruisers = sys.trafficVessels.count { it.role == CivilianVesselRole.LUXURY_CRUISER },
                smugglingShipsNear = sys.trafficVessels.count {
                    it.role == CivilianVesselRole.SMUGGLER && it.pos.distanceTo(player.pos) < 80_000.0
                },
                debrisLootAvailable = sys.lootDebrisCount,
                wakesInSpace = sys.wakeClouds.size,
                highWakeNear = sys.wakeClouds.any { it.pos.distanceTo(player.pos) < 30_000.0 && it.isHighWake },
                nearVesselName = nearTraffic?.let { Localization.text(language, it.nameAr, it.nameEn) },
                nearVesselRole = nearTraffic?.let { Localization.text(language, it.role.nameAr, it.role.nameEn) },
                nearVesselIff = nearTraffic?.let { iffFor(it) } ?: IffStatus.NEUTRAL,
                nearVesselHostile = nearTraffic?.hostileToPlayer ?: false,
                nearVesselSpeedMps = nearTraffic?.vel?.length()?.toFloat() ?: 0f,
                weaponDrawnWarning = sys.trafficVessels.any { it.demandedHalt && it.pos.distanceTo(player.pos) < 15_000.0 },
                policeScanWarning = sys.trafficVessels.any {
                    it.role == CivilianVesselRole.SYSTEM_AUTHORITY && it.pos.distanceTo(player.pos) < 25_000.0
                },
                friendlyFireWarning = player.friendlyFireWarnings > 0,
                trafficIncidentActive = sys.trafficIncidents.any { !it.resolved },
                incidentDescription = sys.trafficIncidents.firstOrNull { !it.resolved }
                    ?.let { Localization.text(language, it.kindAr, it.kindEn) },
                gateQueueWarning = sys.gateQueueSize >= 3,
                chatterLine = sys.radioChatters.lastOrNull()?.let { Localization.text(language, it.lineAr, it.lineEn) },
                chatterSpeaker = sys.radioChatters.lastOrNull()?.let { Localization.text(language, it.speakerAr, it.speakerEn) },
                ghostContactNear = sys.ghostContacts.any { !it.vanished && it.pos.distanceTo(player.pos) < 70_000.0 },
                alienScoutNear = sys.ghostContacts.any {
                    !it.vanished && it.ghostKind == "ALIEN" && it.pos.distanceTo(player.pos) < 70_000.0
                },
                ancientDroneNear = sys.ghostContacts.any {
                    !it.vanished && it.ghostKind == "ANCIENT" && it.pos.distanceTo(player.pos) < 70_000.0
                },
                distressBeaconAvailable = player.fuel < 25f,
                wingmanComment = if (player.wingmanTactics.bodyguardMode)
                    Localization.text(language, "الرفيق يحميك", "Wingman is covering you") else null,
                wingmanBodyguard = player.wingmanTactics.bodyguardMode,
                focusTargetLocked = player.wingmanTactics.focusTargetId != null,
                enemySkillPct = sys.aiSkill.aimAccuracyPct,
                bossEnraged = sys.enemies.any { it.alive && it.isBoss && it.bossPhase > 1 },
                reinforcementsIncoming = hostilesIncoming,
                celebrationLightsActive = sys.fleetCelebrationActive,
                orbitalLaneBusy = sys.orbitalLaneDayHour < 6f || sys.orbitalLaneDayHour > 19f,
                lightsOnFlag = player.headlightsOn,
                logEntriesCount = player.trafficLogEntries.size,
                shipsScannedTotal = player.shipsScannedTotal,
                trafficScanMode = player.civilianScansMade > 0
            ),
            // Section 14 HUD: Story, Narrative & Branching Missions (651-700)
            storyHud = StoryHudSnapshot(
                chapterIndex = activeChapter()?.index ?: player.storyChaptersCompleted,
                chapterTitle = activeChapter()?.let { Localization.text(language, it.titleAr, it.titleEn) },
                chaptersCompleted = player.storyChaptersCompleted,
                storyPath = player.storyPath,
                storyPathLabel = Localization.text(language, player.storyPath.nameAr, player.storyPath.nameEn),
                decisionPending = activeChapter()?.let { ch ->
                    player.storyDecisions.none { it.chapterIndex == ch.index }
                } ?: false,
                decisionPrompt = activeChapter()?.let { ch ->
                    Localization.text(language, storyDecisionOptions(ch.index).first().promptAr, storyDecisionOptions(ch.index).first().promptEn)
                },
                contractsAvailable = player.storyContracts.count { !it.accepted && !it.completed && !it.failed },
                contractActive = player.storyContracts.any { it.accepted && !it.completed && !it.failed },
                activeContractTitle = player.storyContracts
                    .firstOrNull { it.accepted && !it.completed && !it.failed }
                    ?.let { Localization.text(language, it.titleAr, it.titleEn) },
                activeContractTimerSec = player.storyContracts
                    .firstOrNull { it.accepted && !it.completed && !it.failed && it.timerTotalSeconds > 0f }
                    ?.timerSeconds ?: 0f,
                contractNeedsStealth = player.storyContracts
                    .firstOrNull { it.accepted && !it.completed && !it.failed }
                    ?.requiresStealth ?: false,
                inboxUnread = player.inboxMessages.count { !it.read },
                rumorAvailable = sys.cantinaRumors.any { !it.investigated },
                blackBoxNear = sys.blackBoxLogs.any { !it.recovered && it.pos.distanceTo(player.pos) < 40_000.0 },
                encounterActive = sys.storyEncounters.any { !it.resolved && it.pos.distanceTo(player.pos) < 140_000.0 },
                encounterTitle = sys.storyEncounters
                    .firstOrNull { !it.resolved && it.pos.distanceTo(player.pos) < 140_000.0 }
                    ?.let { Localization.text(language, it.titleAr, it.titleEn) },
                cinematicPlaying = sys.cinematics.any { it.playing },
                cinematicTitle = sys.cinematics.firstOrNull { it.playing }
                    ?.let { Localization.text(language, it.titleAr, it.titleEn) },
                companionAboard = player.companions.firstOrNull { it.aboardShip }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                companionLoyalty = player.companions.maxOfOrNull { it.loyaltyLevel } ?: 0,
                shipAiRemark = player.shipAi.lastRemarkEn.ifBlank { null }?.let {
                    Localization.text(language, player.shipAi.lastRemarkAr, player.shipAi.lastRemarkEn)
                },
                shipAiTrust = player.shipAi.trustLevel,
                crisisActive = player.crisisState.active,
                crisisName = if (player.crisisState.active)
                    Localization.text(language, player.crisisState.kind.nameAr, player.crisisState.kind.nameEn) else null,
                crisisDaysLeft = player.crisisState.daysRemaining,
                betrayalOffered = player.betrayalOffers.any { !it.accepted && !it.declined },
                ancientKeysFound = player.ancientKeys.keysFound,
                ancientGlyphsDecoded = player.ancientKeys.glyphsDecoded,
                generationShipNear = sys.historicRelics.any {
                    it.yearLaunched >= 2100 && !it.scanned && it.pos.distanceTo(player.pos) < 60_000.0
                },
                relicsScanned = player.historicRelicsScanned.size,
                logEntriesToday = todaysCaptainLog().size,
                endlessModeUnlocked = player.endlessModeUnlocked
            ),
            graphicsHud = GraphicsHudSnapshot(
                qualityTier = player.renderQuality,
                pbrEnabled = player.pbrEnabled,
                shadowsEnabled = player.shadowsEnabled,
                bloomStrength = player.postProcess.bloomStrength,
                lensFlareIntensity = player.postProcess.lensFlareIntensity,
                exposure = player.toneMapping.exposure,
                autoExposureActive = player.toneMapping.autoExposureEnabled,
                hdrEnabled = player.toneMapping.hdr10Enabled,
                laserColour = player.laserColour,
                frostPct = player.cockpitGlass.frostPct,
                crackPct = player.cockpitGlass.crackPct,
                chromaticAberration = player.postProcess.chromaticAberration,
                motionBlur = player.postProcess.motionBlurRadial,
                hyperspaceActive = player.visualEffects.any { it.kind == VisualEffectKind.HYPERSPACE_TUNNEL && it.alive },
                insideNebula = player.volumetric.insideNebula,
                nebulaDensityPct = player.volumetric.nebulaDensityPct,
                godRayStrengthPct = player.volumetric.godRayStrengthPct,
                activeEffects = player.visualEffects.count { it.alive },
                floatingDebris = player.floatingDebris.size,
                decalsActive = player.surfaceDecals.count { it.opacity > 0.02f },
                frameTimeMs = player.frameTimeMsEma,
                gpuBudgetPct = player.gpuBudgetPct,
                diegeticHudEnabled = player.cockpitPresentation.diegeticHudEnabled,
                pilotVisible = player.cockpitPresentation.pilotVisible,
                starNameOnGlass = player.cockpitPresentation.diegeticStarName.ifBlank { null },
                shockwaveAlert = player.visualEffects.any { it.kind == VisualEffectKind.SHOCKWAVE_RING && it.alive }
            ),
            audioHud = AudioHudSnapshot(
                masterVolume = player.masterVolumePct,
                musicVolume = player.musicVolumePct,
                sfxVolume = player.sfxVolumePct,
                shipAiVolume = player.shipAiVolumePct,
                ambienceVolume = player.ambienceVolumePct,
                radioVolume = player.radioVolumePct,
                muted = soundEngine?.muted ?: player.audioMuted,
                outputMode = player.audioOutputMode,
                musicMood = player.musicDirector.targetMood,
                musicMoodLabel = Localization.text(
                    language,
                    player.musicDirector.targetMood.nameAr,
                    player.musicDirector.targetMood.nameEn
                ),
                musicIntensityPct = player.musicDirector.intensityPct,
                crossfadePct = player.musicDirector.crossfadePct,
                bpm = player.musicDirector.bpm,
                radioStationName = if (player.radioPlayerOpen) Localization.text(language, currentRadioStation().nameAr, currentRadioStation().nameEn) else null,
                radioTrackTitle = if (player.radioPlaying) {
                    val tracks = currentRadioTracks()
                    val tr = tracks[player.currentRadioTrackIndex % tracks.size]
                    Localization.text(language, tr.titleAr, tr.titleEn)
                } else null,
                radioProgressPct = if (player.radioPlaying) {
                    val tracks = currentRadioTracks()
                    tracks[player.currentRadioTrackIndex % tracks.size].progressPct
                } else 0f,
                radioPlaying = player.radioPlaying,
                signalStrengthPct = player.radioSignalStrengthPct,
                signalKind = if (player.morseBurstsHeard > 0) RadioSignalKind.MORSE else RadioSignalKind.SILENT,
                vacuumMuffled = player.vacuumMuffledActive,
                vacuumRealism = player.vacuumRealismEnabled,
                nightMode = player.nightModeAudio,
                voicesActive = soundEngine?.mixer?.voicesPlayed?.get() ?: 0,
                voicesStolen = soundEngine?.mixer?.voicesStolen?.get() ?: 0,
                latencyMs = player.audioSync.latencyMs,
                audioInSync = player.audioSync.inSync,
                engineVoice = Localization.text(language, hullAudioProfile().nameAr, hullAudioProfile().nameEn),
                hullCreaksEnabled = player.hullCreaksEnabled,
                proximityAlert = player.lastProximityAlertPct > 55f
            ),
            uiHud = UiHudSnapshot(
                controlScheme = player.controlScheme,
                controlProfileName = player.controlProfiles
                    .firstOrNull { it.id == player.activeControlProfileId }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                throttlePct = throttle * 100f,
                timeWarpFactor = player.timeWarpFactor,
                timeWarpAllowed = !player.timeWarpDangerBlocked,
                fovDegrees = player.fovDegrees,
                cameraRig = player.cameraRigMode,
                orbitCameraActive = player.cameraRigMode == CameraRigMode.ORBIT,
                missileCamActive = player.missileCamActive,
                etaSeconds = player.lastEtaSeconds,
                etaLabel = if (player.lastEtaSeconds >= 0) String.format("%02d:%02d", player.lastEtaSeconds / 60, player.lastEtaSeconds % 60) else null,
                cleanHudActive = player.cleanHudActive,
                colorblindMode = player.colorblindMode,
                textScale = player.textScalePreset,
                reduceFlicker = player.reduceFlicker,
                hudOpacityPct = player.hudOpacityPct,
                nearestHostileName = player.targetHologram.targetName.ifBlank { null },
                targetingMode = player.targetingMode,
                targetInLaserRange = player.targetHologram.inLaserRange,
                targetInMissileRange = player.targetHologram.inMissileRange,
                cargoFillPct = player.usedCargo().toFloat() / player.maxCargo().coerceAtLeast(1) * 100f,
                cargoWarning = player.cargoFillAlert.lastWarned,
                missilesLeft = player.missiles,
                missilesLow = player.missiles <= (player.maxMissiles() * 0.25f).toInt(),
                weaponHeatCritical = player.weaponHeats.any { it.overheatLatched || it.heatPct > 90f },
                hottestWeapon = player.weaponHeats.maxByOrNull { it.heatPct }
                    ?.takeIf { it.heatPct > 5f }
                    ?.let { Localization.text(language, it.nameAr, it.nameEn) },
                toasts = player.toasts.filter { it.alive }
                    .map { Localization.text(language, it.textAr, it.textEn) },
                offScreenArrows = player.offScreenArrows.size,
                mapFilterLabel = if (player.mapFilter.starKindFilter != "ALL" || player.mapFilter.unexploredOnly)
                    "${player.mapFilter.starKindFilter}/${player.mapFilter.economyFilter}" else null,
                routeHops = player.jumpRoute.hopCount,
                routeFuelPct = player.jumpRoute.fuelNeededPct,
                academyStepLabel = if (player.academyActive) {
                    player.academySteps.getOrNull(player.academyIndex)
                        ?.let { Localization.text(language, it.titleAr, it.titleEn) }
                } else null,
                academyProgressPct = if (player.academySteps.isEmpty()) 0f
                    else player.academySteps.count { it.completed }.toFloat() / player.academySteps.size * 100f,
                gamepadConnected = player.gamepadConnected,
                foldableLayout = player.foldableLayoutEnabled,
                powerPreset = player.powerPreset,
                lootTimersVisible = player.lootTimerVisible,
                helpVisible = player.helpOverlayOpen
            ),
            progressionHud = ProgressionHudSnapshot(
                pilotLevel = player.level,
                skillPoints = player.skillPoints,
                skillPointsSpent = player.skillPointsSpent,
                combatRank = combatRanks.getOrElse(player.combatRankIndex) { combatRanks.last() },
                tradeRank = tradeRanks.getOrElse(player.tradeRankIndex) { tradeRanks.last() },
                explorerRank = explorerRanks.getOrElse(player.explorerRankIndex) { explorerRanks.last() },
                combatRankPct = rankPct(player.combatRankXp, player.combatRankIndex),
                tradeRankPct = rankPct(player.tradeRankXp, player.tradeRankIndex),
                explorerRankPct = rankPct(player.explorerRankXp, player.explorerRankIndex),
                eliteReached = player.combatRankIndex >= 8 || player.tradeRankIndex >= 8 || player.explorerRankIndex >= 8,
                alignment = player.alignment,
                karma = player.karma,
                achievementsUnlocked = player.achievements.count { it.unlocked },
                achievementsTotal = player.achievements.size,
                latestAchievement = player.achievements.lastOrNull { it.unlocked }?.nameEn,
                equippedTitle = player.honorTitles.firstOrNull { it.equipped }?.nameEn,
                titlesEarned = player.honorTitles.count { it.earned },
                progressionMode = player.progressionMode,
                ironmanLives = player.ironmanLives,
                crewAboard = player.crew.count { it.aboard && !it.lost },
                crewAvgSkill = player.crew.filter { !it.lost }.map { it.overallSkill }.average().let { if (it.isNaN()) 0 else it.toInt() },
                crewSalaryPerDay = crewSalaryTotal(),
                researchPoints = player.research.points,
                codexCompletionPct = codexCompletionPct(),
                directiveName = player.directives.firstOrNull()?.let { if (language == Language.AR) it.titleAr else it.titleEn },
                directivePct = player.directives.firstOrNull()?.pct ?: 0f,
                activeAbility = player.abilities.firstOrNull { it.ready }?.nameEn,
                abilityReady = player.abilities.any { it.ready },
                abilityCooldownPct = player.abilities.maxOfOrNull { it.cooldownPct } ?: 100f,
                shipMasteryPct = player.shipMasteries.firstOrNull { it.hull == player.hullType }?.pctToNext ?: 0f,
                shipMasteryRank = player.shipMasteries.firstOrNull { it.hull == player.hullType }?.rank ?: 0,
                shipName = player.shipRegistration.shipName,
                shipRegistration = player.shipRegistration.registrationId,
                trophyCount = player.cockpitTrophies.size,
                ornamentEquipped = player.ornaments.firstOrNull { it.equipped }?.nameEn,
                prestigeLevel = player.prestige.prestigeLevel,
                ironStreak = player.ironStreak.currentStreak,
                rescuersUnlocked = player.rescuer.unlocked,
                trustedCallsign = player.callsignState.scansRecognised >= 5,
                threatLevel = player.threatScaling.scaledPirateLevel,
                milestonesReached = player.milestones.count { it.reached },
                challengeUnlocked = player.legendaryChallenges.count { it.unlocked },
                identityShareReady = player.pilotIdCard.generated
            )
        )
    }

    /** (#510) Sell discovery data at a station astronomy bureau — value scales with distance. */
    fun sellDiscoveryData(): String {
        synchronized(stateLock) {
            if (player.discoveries.isEmpty()) {
                return Localization.text(language, "لا توجد بيانات اكتشاف للبيع", "No discovery data to sell")
            }
            val dist = distanceFromStartLyLy().toFloat()
            val multiplier = (1f + (dist / 4_000f)).coerceIn(1f, 3.4f)
            var total = 0
            for (d in player.discoveries) {
                total += (d.valueCredits * multiplier).toInt()
            }
            player.credits += total
            player.scienceCreditsEarned += total
            val count = player.discoveries.size
            player.discoveries.clear()
            player.scienceCreditsEarned += 0
            gainXp(count * 20)
            soundEngine?.playScanComplete()
            val msg = Localization.text(
                language,
                "بِعت بيانات $count اكتشاف في مكتب علم الفلك: +$total CR (معامل المسافة ×${String.format("%.2f", multiplier)})",
                "Sold $count discovery records to the astronomy bureau: +$total CR (distance ×${String.format("%.2f", multiplier)})"
            )
            showBanner(msg, 3.4f)
            return msg
        }
    }

    /** Nearest asteroid within mining reach — drives the Section 10 HUD cards. */
    fun nearestMineableAsteroid(): Asteroid? {
        val sys = currentSystem()
        return sys.asteroids
            .filter { it.alive }
            .minByOrNull { it.pos.distanceSqTo(player.pos) }
            ?.takeIf { it.pos.distanceTo(player.pos) <= player.scanRangeMeters() * 1.2 }
    }

    /** (#485) Hail a mining truck to buy its ore load or sell yours. */
    fun hailMiningTruck(): String {
        synchronized(stateLock) {
            val sys = currentSystem()
            val truck = sys.miningTrucks.minByOrNull { it.pos.distanceSqTo(player.pos) }
                ?: return Localization.text(language, "لا توجد شاحنة تعدين في هذا النظام", "No mining truck in this system")
            if (truck.pos.distanceTo(player.pos) > 1_200.0) {
                return Localization.text(language, "اقترب من الشاحنة (1.2 كم)", "Approach the truck within 1.2 km")
            }
            if (truck.storedTons <= 0) {
                return Localization.text(language, "خزان الشاحنة فارغ حالياً", "The truck's hopper is currently empty")
            }
            val offload = minOf(truck.storedTons, 40)
            val taken = player.addCargo(truck.oreType, offload)
            if (taken <= 0) {
                return Localization.text(language, "المخزن ممتلئ!", "Cargo hold is full!")
            }
            truck.storedTons -= taken
            val cost = taken * (miningUnitPrice(truck.oreType) * 0.72f).toInt()
            player.credits = (player.credits - cost).coerceAtLeast(0)
            player.totalTonsMined += taken
            soundEngine?.playScanComplete()
            val truckName = Localization.text(language, truck.nameAr, truck.nameEn)
            val oreName = Localization.text(language, truck.oreType.nameAr, truck.oreType.nameEn)
            val msg = Localization.text(
                language,
                "اشتريت $taken طن $oreName من $truckName مقابل $cost CR",
                "Bought $taken t of $oreName from $truckName for $cost CR"
            )
            showBanner(msg, 3.0f)
            return msg
        }
    }
}

package com.lotm.spaceodyssey.engine

import android.content.res.AssetManager
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.lotm.spaceodyssey.game.ActiveComet
import com.lotm.spaceodyssey.game.CameraMode
import com.lotm.spaceodyssey.game.DesignConstants
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.CompanionStar
import com.lotm.spaceodyssey.game.EnemyFaction
import com.lotm.spaceodyssey.game.EnvoyKind
import com.lotm.spaceodyssey.game.FireGroup
import com.lotm.spaceodyssey.game.FlightDomain
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.LocalNebulaCloud
import com.lotm.spaceodyssey.game.CivilianVesselRole
import com.lotm.spaceodyssey.game.MegastructureKind
import com.lotm.spaceodyssey.game.MajorFaction
import com.lotm.spaceodyssey.game.Moon
import com.lotm.spaceodyssey.game.NaturalWormhole
import com.lotm.spaceodyssey.game.NebulaCloudKind
import com.lotm.spaceodyssey.game.Planet
import com.lotm.spaceodyssey.game.PlanetSurfaceState
import com.lotm.spaceodyssey.game.PlanetType
import com.lotm.spaceodyssey.game.PlanetaryTerrain
import com.lotm.spaceodyssey.game.PlayerState
import com.lotm.spaceodyssey.game.RenderQualityTier
import com.lotm.spaceodyssey.game.VisualEffectKind
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.SpaceEntityKind
import com.lotm.spaceodyssey.game.StarKind
import com.lotm.spaceodyssey.game.StarMegastructureType
import com.lotm.spaceodyssey.game.StarSystem
import com.lotm.spaceodyssey.game.SupernovaShellType
import com.lotm.spaceodyssey.game.SurfacePoiType
import com.lotm.spaceodyssey.game.SurfaceSimulation
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

class SpaceRenderer(
    private val engine: GameEngine,
    private val assets: AssetManager? = null
) : GLSurfaceView.Renderer {

    private var skyboxShader: ShaderProgram? = null
    private var litShader: ShaderProgram? = null
    private var planetShader: ShaderProgram? = null
    private var starShader: ShaderProgram? = null
    private var fxShader: ShaderProgram? = null

    private var skyboxMesh: GpuMesh? = null
    private var sphereMesh: GpuMesh? = null
    private var ringMesh: GpuMesh? = null
    private var unitBoxMesh: GpuMesh? = null
    private var octaMesh: GpuMesh? = null

    // Ready-made glTF 2.0 (.glb) 3D models from internet assets (54 models)
    private var vanguardModel: ModelGpuMesh? = null
    private var racerModel: ModelGpuMesh? = null
    private var cargoTugModel: ModelGpuMesh? = null
    private var dispatcherModel: ModelGpuMesh? = null
    private var valkyrieModel: ModelGpuMesh? = null
    private var titanModel: ModelGpuMesh? = null
    private var courierModel: ModelGpuMesh? = null
    private var challengerModel: ModelGpuMesh? = null
    private var phantomModel: ModelGpuMesh? = null
    private var omenModel: ModelGpuMesh? = null
    private var saucerModel: ModelGpuMesh? = null
    private var zenithModel: ModelGpuMesh? = null

    private var pirateModel: ModelGpuMesh? = null
    private var pirateScoutModel: ModelGpuMesh? = null
    private var pirateRaiderModel: ModelGpuMesh? = null
    private var pirateSpeederModel: ModelGpuMesh? = null
    private var pirateMinerModel: ModelGpuMesh? = null
    private var pirateBossModel: ModelGpuMesh? = null
    private var wingmanModel: ModelGpuMesh? = null

    private var stationModels: Array<ModelGpuMesh?> = arrayOfNulls(7)
    private var warpGateModel: ModelGpuMesh? = null
    private var warpGateRingModel: ModelGpuMesh? = null
    private var wreckModels: Array<ModelGpuMesh?> = arrayOfNulls(9)
    private var asteroidModels: Array<ModelGpuMesh?> = arrayOfNulls(9)
    private var missileModel: ModelGpuMesh? = null
    private var missileHeavyModel: ModelGpuMesh? = null
    private var lootCrateModel: ModelGpuMesh? = null
    private var lootSphereModel: ModelGpuMesh? = null

    // Section-1 Astronomical 3D Models (NASA Supernovas + CC0 Comets & Dwarf Planetoids)
    private var supernovaCygnusModel: ModelGpuMesh? = null
    private var supernovaG292Model: ModelGpuMesh? = null
    private var cometNucleusModel: ModelGpuMesh? = null
    private var dwarfMoltenModel: ModelGpuMesh? = null

    // Procedural fallbacks if an asset fails to open
    private var vanguardMesh: GpuMesh? = null
    private var titanMesh: GpuMesh? = null
    private var phantomMesh: GpuMesh? = null
    private var pirateMesh: GpuMesh? = null
    private var wingmanMesh: GpuMesh? = null
    private var wreckMesh: GpuMesh? = null
    private var stationMesh: GpuMesh? = null
    private var warpGateMesh: GpuMesh? = null
    private var asteroidMeshes: Array<GpuMesh?> = arrayOfNulls(3)

    // Section 3: Planetary Surface Meshes (Rover, EVA Suit, Starport Pad, Dynamic Terrain)
    private var roverMesh: GpuMesh? = null
    private var evaMesh: GpuMesh? = null
    private var landingPadMesh: GpuMesh? = null
    private var terrainMesh: GpuMesh? = null
    private var lastTerrainCenterX: Float = 999_999f
    private var lastTerrainCenterZ: Float = 999_999f
    private var lastTerrainPlanetId: String? = null
    /** (#279) Last terrain density actually built, so quality changes are tracked. */
    private var lastSurfaceSubdivisions: Int = 0
    private var smoothSurfaceCamPos: Vec3 = Vec3(0f, 1380f, 1100f)

    private var lastFrameNs = System.nanoTime()

    /**
     * (#55, #56, #57, #58) The renderer now reads the player's graphics settings.
     *
     * Before this the engine happily changed `graphicsSettings`, `frameRate` and
     * `renderQuality` while the renderer ignored all three — which is why the
     * quality presets felt like they did nothing. These fields are refreshed once
     * per frame from the (already locked) engine state.
     */
    private var activeQuality: RenderQualityTier = RenderQualityTier.HIGH

    /**
     * §3 — the single per-frame graphics decision. Every draw path reads this instead of
     * re-deriving booleans from `GraphicsSettings` in the middle of the frame.
     */
    private var policy: GraphicsPolicy = GraphicsPolicy.from(
        RenderQualityTier.HIGH,
        com.lotm.spaceodyssey.game.GraphicsSettings(),
        targetFps = 60,
        measuredFps = 60f,
        batterySaver = false,
        adaptiveEnabled = true
    )
    private var shadowsEnabled: Boolean = true
    private var particleBudget: Int = 6_000
    private var postProcessingEnabled: Boolean = true

    /** (#297-#299) True while the scene is intentionally not being drawn. */
    private var suspensionAnnounced = false
    var suspendedFrames: Long = 0L
        private set

    /** (#55) Rolling frame governor: skip a frame when the target rate is below device rate. */
    private var lastPresentedNs = 0L
    private var skippedFrames: Long = 0L

    /** (#961) Effective target refresh rate, 0 means "uncapped". */
    private fun targetFrameIntervalNs(): Long {
        val p = engine.player
        val fps = if (p.frameRate.batterySaver) p.frameRate.batterySaverFps else p.frameRate.targetFps
        val clamped = fps.coerceIn(FramePolicy.MIN_TARGET_FPS, FramePolicy.MAX_TARGET_FPS)
        return 1_000_000_000L / clamped
    }

    /** (#57) Pulls the active quality tier and its dependent switches out of player state. */
    private fun refreshGraphicsPolicy() {
        val g = engine.player.graphicsSettings
        policy = GraphicsPolicy.from(
            quality = g.quality,
            settings = g,
            targetFps = engine.player.frameRate.effectiveFps,
            measuredFps = engine.player.perfTelemetry.fps,
            batterySaver = engine.player.frameRate.batterySaver,
            adaptiveEnabled = engine.player.frameRate.adaptiveEnabled
        )
        activeQuality = g.quality
        shadowsEnabled = policy.shadowsEnabled
        particleBudget = policy.particleBudget.coerceAtLeast(128)
        postProcessingEnabled = policy.postProcessing
        // (#207) Anisotropic filtering is pushed to the sampler state, not just stored.
        engine.player.graphicsSettings.anisotropicFiltering = policy.anisotropy
        // (#206, #207) Bloom and motion blur were settings with no consumer. The renderer
        // is the only thing that knows whether the tier can afford them, so it publishes
        // the resolved answer and the post stack reads it.
        engine.player.postProcess.bloomEnabled = policy.bloomEnabled
        engine.player.postProcess.bloomActive = policy.bloomEnabled
        engine.player.postProcess.bloomStrength = policy.bloomStrength
        engine.player.postProcess.motionBlurActive =
            policy.motionBlurEnabled &&
                (engine.player.supercruiseActive || engine.warpTimer > 0f || engine.boostHeld)
        engine.player.postProcess.motionBlurRadial =
            if (engine.player.postProcess.motionBlurActive) 0.35f else 0f
    }

    /** (#58) True when the current tier permits the expensive effect passes. */
    private fun effectsAllowed(): Boolean =
        postProcessingEnabled && activeQuality != RenderQualityTier.LOW

    /** (#961) Number of live particles the current tier permits. */
    internal fun effectiveParticleBudget(): Int = particleBudget

    /**
     * (#58) Pushes the tier's particle budget into the particle system.
     *
     * The budget is expressed as a spawn allowance (capacity / budget) rather than a
     * hard cap, so lowering quality actually thins effects out immediately without
     * having to reallocate the pool mid-flight.
     */
    private fun applyParticleBudget() {
        val capacity = engine.particles.particles.size.coerceAtLeast(1)
        val scale = (particleBudget.toFloat() / capacity.toFloat()).coerceIn(0.05f, 1f)
        engine.particles.emissionScale = scale
    }
    private var smoothCamPos = Vec3d.ZERO
    private var smoothCamUp = Vec3.UP
    private var smoothFov = 62f

    private val projFarMat = FloatArray(16)
    private val projNearMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val viewProjFarMat = FloatArray(16)
    private val viewProjNearMat = FloatArray(16)
    private val modelMat = FloatArray(16)

    private var aspect = 16f / 9f

    private data class CelestialRenderItem(
        val isSun: Boolean = false,
        val companion: CompanionStar? = null,
        val planet: Planet? = null,
        val moon: Moon? = null,
        val comet: ActiveComet? = null,
        val wormhole: NaturalWormhole? = null,
        val nebulaCloud: LocalNebulaCloud? = null,
        val distanceMeters: Double
    )

    /**
     * (#180, #181, #182) Real context-loss recovery.
     *
     * `onSurfaceCreated` is called again every time the EGL context is destroyed — an
     * app backgrounded under memory pressure, a GPU driver reset, a display handoff. The
     * previous code kept the stale program and buffer handles and rebuilt on top of
     * them, which leaks GPU memory on every occurrence and is the classic cause of a
     * crash on the *second* resume. Every handle is released first, the rebuild is
     * counted honestly, and a failed rebuild degrades instead of throwing.
     */
    var contextRebuilds: Int = 0
        private set
    var contextRebuildFailures: Int = 0
        private set

    private fun releaseGpuResources(tag: String) {
        try {
            for (shader in listOfNotNull(skyboxShader, litShader, planetShader, starShader, fxShader)) {
                shader.release()
            }
        } catch (e: Exception) {
            contextRebuildFailures += 1
            EngineLog.warn("Renderer", "shader release failed during $tag", e)
        }
        skyboxShader = null
        litShader = null
        planetShader = null
        starShader = null
        fxShader = null

        val meshes = listOf(skyboxMesh, sphereMesh, ringMesh, unitBoxMesh, octaMesh, roverMesh, evaMesh, landingPadMesh)
        for (mesh in meshes) {
            try {
                mesh?.release()
            } catch (e: Exception) {
                contextRebuildFailures += 1
                EngineLog.warn("Renderer", "mesh release failed during $tag", e)
            }
        }
        skyboxMesh = null
        sphereMesh = null
        ringMesh = null
        unitBoxMesh = null
        octaMesh = null
        roverMesh = null
        evaMesh = null
        landingPadMesh = null
        // The glTF models own their own buffers; drop the references so the next
        // onSurfaceCreated reloads them against the new context instead of drawing
        // through dead handles.
        vanguardModel = null
        racerModel = null
        cargoTugModel = null
        dispatcherModel = null
        valkyrieModel = null
        titanModel = null
        courierModel = null
        challengerModel = null
        phantomModel = null
        omenModel = null
        saucerModel = null
        zenithModel = null
        pirateModel = null
        pirateScoutModel = null
        pirateRaiderModel = null
        pirateSpeederModel = null
        pirateMinerModel = null
        pirateBossModel = null
        wingmanModel = null
        stationModels = arrayOfNulls(7)
        warpGateModel = null
        warpGateRingModel = null
        wreckModels = arrayOfNulls(9)
        asteroidModels = arrayOfNulls(9)
        supernovaCygnusModel = null
        supernovaG292Model = null
        cometNucleusModel = null
        dwarfMoltenModel = null
        missileModel = null
        missileHeavyModel = null
        lootCrateModel = null
        lootSphereModel = null
    }

    /** (#181) Explicit hook so the Activity can drop GPU state before a known teardown. */
    fun onContextLost() {
        releaseGpuResources("context-lost")
        EngineLog.info("Renderer", "GL context lost — releasing GPU resources")
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // A second call means the context was recreated; everything must be rebuilt.
        if (contextRebuilds > 0 || skyboxShader != null) {
            releaseGpuResources("rebuild")
        }
        contextRebuilds += 1
        GLES30.glClearColor(0.01f, 0.015f, 0.035f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        skyboxShader = ShaderProgram(ShaderProgram.SKYBOX_VS, ShaderProgram.SKYBOX_FS, "skybox")
        litShader = ShaderProgram(ShaderProgram.LIT_VS, ShaderProgram.LIT_FS, "lit")
        planetShader = ShaderProgram(ShaderProgram.PLANET_VS, ShaderProgram.PLANET_FS, "planet")
        starShader = ShaderProgram(ShaderProgram.STAR_VS, ShaderProgram.STAR_FS, "star")
        fxShader = ShaderProgram(ShaderProgram.FX_VS, ShaderProgram.FX_FS, "fx")

        skyboxMesh = GpuMesh(MeshFactory.createSkyboxCube())
        sphereMesh = GpuMesh(MeshFactory.createSphere(28, 44))
        ringMesh = GpuMesh(MeshFactory.createRing(0.42f, 1.0f, 72))
        unitBoxMesh = GpuMesh(MeshFactory.createUnitBox(1f, 1f, 1f))
        octaMesh = GpuMesh(MeshFactory.createOctahedron(1f, 0.88f, 0.25f))
        roverMesh = GpuMesh(MeshFactory.createSurfaceRover())
        evaMesh = GpuMesh(MeshFactory.createEvaAstronaut())
        landingPadMesh = GpuMesh(MeshFactory.createLandingPad())

        // Load 47 real-world CC0 / NASA Public Domain glTF (.glb) 3D assets
        vanguardModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_vanguard.glb", targetHalfExtent = 3.8f, rotateY180 = true)
        racerModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_racer.glb", targetHalfExtent = 3.5f, rotateY180 = true)
        cargoTugModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_cargo.glb", targetHalfExtent = 4.2f, rotateY180 = true)
        dispatcherModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_dispatcher.glb", targetHalfExtent = 3.7f, rotateY180 = true)
        valkyrieModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_quat_a.glb", targetHalfExtent = 3.8f, rotateY180 = true)
        titanModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_titan.glb", targetHalfExtent = 4.5f, rotateY180 = true)
        courierModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_bob.glb", targetHalfExtent = 4.0f, rotateY180 = true)
        challengerModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_challenger.glb", targetHalfExtent = 4.0f, rotateY180 = true)
        phantomModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_phantom.glb", targetHalfExtent = 3.8f, rotateY180 = true)
        omenModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_omen.glb", targetHalfExtent = 4.1f, rotateY180 = true)
        saucerModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pancake.glb", targetHalfExtent = 4.4f, rotateY180 = true)
        zenithModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_zenith.glb", targetHalfExtent = 4.2f, rotateY180 = true)

        pirateModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pirate.glb", targetHalfExtent = 3.7f, rotateY180 = true)
        pirateScoutModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pirate_scout.glb", targetHalfExtent = 3.2f, rotateY180 = true)
        pirateRaiderModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pirate_raider.glb", targetHalfExtent = 3.4f, rotateY180 = true)
        pirateSpeederModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_speeder.glb", targetHalfExtent = 3.1f, rotateY180 = true)
        pirateMinerModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pirate_miner.glb", targetHalfExtent = 3.6f, rotateY180 = true)
        pirateBossModel = ModelGpuMesh.loadFromAssets(assets, "models/ship_pirate_boss.glb", targetHalfExtent = 4.6f, rotateY180 = true)
        wingmanModel = ModelGpuMesh.loadFromAssets(assets, "models/wingman_drone.glb", targetHalfExtent = 2.6f, rotateY180 = true)

        stationModels = arrayOf(
            ModelGpuMesh.loadFromAssets(assets, "models/space_station.glb", targetHalfExtent = 3.2f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_depot.glb", targetHalfExtent = 2.6f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_outpost.glb", targetHalfExtent = 2.6f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_mir.glb", targetHalfExtent = 3.1f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_skylab.glb", targetHalfExtent = 3.0f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_dome.glb", targetHalfExtent = 2.6f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/space_station_hangar_lg.glb", targetHalfExtent = 2.6f, rotateY180 = false)
        )
        warpGateModel = ModelGpuMesh.loadFromAssets(assets, "models/warp_gate.glb", targetHalfExtent = 2.6f, rotateY180 = false)
        warpGateRingModel = ModelGpuMesh.loadFromAssets(assets, "models/warp_gate_ring.glb", targetHalfExtent = 2.6f, rotateY180 = false)
        wreckModels = arrayOf(
            ModelGpuMesh.loadFromAssets(assets, "models/derelict_wreck.glb", targetHalfExtent = 2.2f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_satellite.glb", targetHalfExtent = 2.2f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_lander.glb", targetHalfExtent = 2.0f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_cargo.glb", targetHalfExtent = 2.0f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_hubble.glb", targetHalfExtent = 2.4f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_shuttle.glb", targetHalfExtent = 2.5f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_solarsail.glb", targetHalfExtent = 2.6f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_kepler.glb", targetHalfExtent = 2.2f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/wreck_mer.glb", targetHalfExtent = 2.1f, rotateY180 = false)
        )
        asteroidModels = arrayOf(
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid.glb", targetHalfExtent = 1.0f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid_eros.glb", targetHalfExtent = 1.15f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid_itokawa.glb", targetHalfExtent = 1.12f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid_rock.glb", targetHalfExtent = 1.08f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid_debris.glb", targetHalfExtent = 1.10f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/asteroid_natural_f.glb", targetHalfExtent = 1.06f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/meteoroid_c.glb", targetHalfExtent = 1.08f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/meteoroid_d.glb", targetHalfExtent = 1.05f, rotateY180 = false),
            ModelGpuMesh.loadFromAssets(assets, "models/crystal_spiked.glb", targetHalfExtent = 1.15f, rotateY180 = false)
        )
        supernovaCygnusModel = ModelGpuMesh.loadFromAssets(assets, "models/supernova_cygnus.glb", targetHalfExtent = 1.0f, rotateY180 = false)
        supernovaG292Model = ModelGpuMesh.loadFromAssets(assets, "models/supernova_g292.glb", targetHalfExtent = 1.0f, rotateY180 = false)
        cometNucleusModel = ModelGpuMesh.loadFromAssets(assets, "models/comet_ice_spiky.glb", targetHalfExtent = 1.0f, rotateY180 = false)
        dwarfMoltenModel = ModelGpuMesh.loadFromAssets(assets, "models/dwarf_molten.glb", targetHalfExtent = 1.15f, rotateY180 = false)
        missileModel = ModelGpuMesh.loadFromAssets(
            assets, "models/missile.glb", targetHalfExtent = 1.0f, rotateY180 = false, rotateXNeg90 = true
        )
        missileHeavyModel = ModelGpuMesh.loadFromAssets(
            assets, "models/missile_heavy.glb", targetHalfExtent = 1.15f, rotateY180 = false, rotateXNeg90 = true
        )
        lootCrateModel = ModelGpuMesh.loadFromAssets(assets, "models/loot_crate.glb", targetHalfExtent = 1.0f, rotateY180 = false)
        lootSphereModel = ModelGpuMesh.loadFromAssets(assets, "models/loot_sphere.glb", targetHalfExtent = 1.05f, rotateY180 = false)

        if (vanguardModel == null) vanguardMesh = GpuMesh(MeshFactory.createPlayerShipVanguard())
        if (titanModel == null) titanMesh = GpuMesh(MeshFactory.createPlayerShipTitan())
        if (phantomModel == null) phantomMesh = GpuMesh(MeshFactory.createPlayerShipPhantom())
        if (pirateModel == null) pirateMesh = GpuMesh(MeshFactory.createPirateShip())
        if (wingmanModel == null) wingmanMesh = GpuMesh(MeshFactory.createWingmanDrone())
        if (wreckModels.any { it == null }) wreckMesh = GpuMesh(MeshFactory.createDerelictWreck())
        if (stationModels.any { it == null }) stationMesh = GpuMesh(MeshFactory.createSpaceStation())
        if (warpGateModel == null) warpGateMesh = GpuMesh(MeshFactory.createWarpGate())
        if (asteroidModels.any { it == null }) {
            asteroidMeshes = Array(3) { idx ->
                GpuMesh(MeshFactory.createAsteroid(seed = 101 + idx * 37))
            }
        }

        lastFrameNs = System.nanoTime()
        smoothCamPos = engine.player.pos + Vec3d(0.0, 18.0, 68.0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, w, h)
        aspect = w.toFloat() / h.toFloat()
        engine.viewportW = w.toFloat()
        engine.viewportH = h.toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        var now = System.nanoTime()
        // Returning early still swaps a surface in GLSurfaceView continuous mode.
        // Pace outside engine locks rather than busy-submitting skipped frames.
        val delay = FramePolicy.pacingDelayNs(now, lastPresentedNs, targetFrameIntervalNs())
        if (delay > 0L) {
            try {
                Thread.sleep(delay / 1_000_000L, (delay % 1_000_000L).toInt())
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            now = System.nanoTime()
        }
        lastPresentedNs = now

        val rawDt = (now - lastFrameNs) / 1_000_000_000f
        val dt = FramePolicy.clampDt(rawDt)
        lastFrameNs = now

        // (#57, #58) Quality policy is read before the scene is built, not after.
        refreshGraphicsPolicy()
        applyParticleBudget()

        // (#297, #298, #299) Do not burn battery drawing a scene nobody can see: while the
        // app is backgrounded, paused, or a large dialog is over the viewport, the world is
        // frozen but the frame is still presented so the UI underneath stays responsive.
        val suspended = engine.paused || engine.uiModalOpen
        if (suspended) {
            if (!suspensionAnnounced) {
                suspensionAnnounced = true
                suspendedFrames = 0L
            }
            suspendedFrames += 1
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }
        suspensionAnnounced = false

        val cpuStartNs = System.nanoTime()
        engine.update(dt)

        RenderStats.beginFrame()
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        synchronized(engine.stateLock) {
            renderSceneLocked(dt)
        }

        // (#219, #221, #300) Publish measured numbers, not modelled ones.
        val cpuMs = (System.nanoTime() - cpuStartNs) / 1_000_000f
        engine.publishRenderFrame(
            drawCalls = RenderStats.drawCallsThisFrame,
            triangles = RenderStats.trianglesThisFrame,
            cpuMs = cpuMs,
            frameMs = dt * 1_000f
        )
        RenderStats.endFrame()
    }

    private fun isOccludedByPlanet(objPos: Vec3d, camPos: Vec3d, planets: List<Planet>): Boolean {
        val toObj = objPos - camPos
        val objDist = toObj.length()
        if (objDist < 1.0) return false
        val dir = toObj / objDist
        for (p in planets) {
            val toP = p.pos - camPos
            val pDist = toP.length()
            if (pDist < objDist) {
                val proj = toP.dot(dir)
                if (proj > 0.0) {
                    val perpSq = toP.lengthSq() - proj * proj
                    if (perpSq < p.radiusMeters * p.radiusMeters * 0.96) return true
                }
            }
            for (m in p.moons) {
                val toM = m.pos - camPos
                val mDist = toM.length()
                if (mDist < objDist) {
                    val proj = toM.dot(dir)
                    if (proj > 0.0) {
                        val perpSq = toM.lengthSq() - proj * proj
                        if (perpSq < m.radiusMeters * m.radiusMeters * 0.96) return true
                    }
                }
            }
        }
        return false
    }

    private fun renderSceneLocked(dt: Float) {
        val sys = engine.currentSystem()
        val player = engine.player
        val surface = engine.activeSurface
        // Section 11 (#516): free photo mode narrows the FOV for cinematic framing.
        val photoZoom = if (player.photoModeActive) (1f / player.opticalZoomLevel).coerceIn(0.08f, 1f) else 1f
        if (player.flightDomain != FlightDomain.SPACE && surface != null) {
            renderPlanetarySurface(dt, surface)
            return
        }

        val shipFwdD = player.orientation.forwardDouble()
        val shipUpD = player.orientation.upDouble()
        val shipUp = shipUpD.toVec3()

        val targetFov = (when {
            engine.warpTimer > 0f -> 88f
            player.supercruiseActive -> 78f
            engine.boostHeld && player.fuel > 0.5f -> 72f
            else -> 62f
        } * photoZoom).coerceIn(4f, 92f)
        smoothFov += (targetFov - smoothFov) * (dt * 6f).coerceIn(0f, 1f)
        // (#215) The far plane follows the quality tier, so a low tier genuinely draws
        // less instead of rendering the same scene and discarding it.
        Mat4.perspective(smoothFov, aspect, 20f, policy.drawDistanceMeters, projFarMat)
        Mat4.perspective(smoothFov, aspect, 1.5f, 650_000f, projNearMat)

        val desiredCamPos: Vec3d
        val desiredLookTarget: Vec3d
        val desiredUp: Vec3
        when {
            player.inShipInterior -> {
                val roomOffsetZ = when (player.interiorRoomIdx) {
                    0 -> 0.0
                    1 -> -14.0
                    else -> -28.0
                } + player.interiorWalkZ.toDouble()
                desiredCamPos = player.pos + shipFwdD * roomOffsetZ + shipUpD * 2.2
                desiredLookTarget = desiredCamPos + shipFwdD * 14.0
                desiredUp = shipUp
            }
            engine.cameraMode == CameraMode.CHASE -> {
                desiredCamPos = player.pos - shipFwdD * 68.0 + shipUpD * 19.0
                desiredLookTarget = player.pos + shipFwdD * 140.0
                desiredUp = shipUp
            }
            engine.cameraMode == CameraMode.COCKPIT -> {
                desiredCamPos = player.pos + shipFwdD * 6.0 + shipUpD * 3.0
                desiredLookTarget = desiredCamPos + shipFwdD * 180.0
                desiredUp = shipUp
            }
            else -> {
                val a = engine.totalTime * 0.45
                desiredCamPos = player.pos + Vec3d(cos(a) * 95.0, 26.0, sin(a) * 95.0)
                desiredLookTarget = player.pos
                desiredUp = Vec3.UP
            }
        }

        if (engine.cameraMode == CameraMode.COCKPIT || player.supercruiseActive) {
            smoothCamPos = desiredCamPos
            smoothCamUp = desiredUp
        } else {
            smoothCamPos = smoothCamPos.lerp(desiredCamPos, (dt * 14.0).coerceIn(0.0, 1.0))
            smoothCamUp = smoothCamUp.lerp(desiredUp, (dt * 10f).coerceIn(0f, 1f)).normalized()
        }

        val lookRel = (desiredLookTarget - smoothCamPos).toVec3()
        Mat4.lookAt(Vec3.ZERO, lookRel, smoothCamUp, viewMat)
        Mat4.multiply(projFarMat, viewMat, viewProjFarMat)
        Mat4.multiply(projNearMat, viewMat, viewProjNearMat)

        System.arraycopy(viewMat, 0, engine.lastViewRotMatrix, 0, 16)
        System.arraycopy(projNearMat, 0, engine.lastProjMatrix, 0, 16)
        engine.lastCameraPos = smoothCamPos

        val relSunDir = (sys.sunPos - smoothCamPos).normalized().toVec3()

        // -----------------------------------------------------------------
        // PASS 1: PROCEDURAL SKYBOX
        // -----------------------------------------------------------------
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        skyboxShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjNearMat)
            s.setFloat("uTime", engine.totalTime)
            s.setFloat("uWarpFactor", if (engine.warpTimer > 0f) 1.0f else if (player.supercruiseActive) 0.55f else 0f)
            val beta = when {
                engine.warpTimer > 0f -> 0.68f
                player.supercruiseActive -> (0.20f + (player.vel.length() / AstronomicalUnits.SPEED_OF_LIGHT).toFloat() * 0.008f).coerceIn(0.20f, 0.58f)
                else -> (player.vel.length() / 50_000.0).toFloat().coerceIn(0f, 0.14f)
            }
            s.setFloat("uRelativisticBeta", beta)
            s.setFloat("uSurfaceSkyMix", 0f)
            s.setFloat("uDustStormMix", 0f)
            s.setVec3("uSurfaceAtmoColor", Vec3(0.25f, 0.55f, 0.92f))
            s.setVec3("uNebulaA", sys.nebulaA)
            s.setVec3("uNebulaB", sys.nebulaB)
            s.setVec3("uSunDir", (sys.sunPos - player.pos).normalized().toVec3())
            s.setVec3("uShipForward", shipFwdD.toVec3())
            // (#209, #290, #291, #295) The skybox finally obeys the quality tier.
            s.setFloat("uSkyDetail", policy.skyboxDetail.toFloat())
            s.setFloat("uHighContrast", if (policy.highContrastStars) 1f else 0f)
            skyboxMesh?.draw()
        }
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // -----------------------------------------------------------------
        // PASS 2: FAR ASTRONOMICAL PASS (Suns, Pulsars, Magnetars, Quasars,
        //         Black Holes, NASA Supernova Shells, Planets, Moons, Comets & Wormholes)
        // -----------------------------------------------------------------
        val celestials = ArrayList<CelestialRenderItem>(
            sys.planets.size * 2 + sys.comets.size + sys.wormholes.size + sys.nebulaClouds.size + 4
        )
        celestials.add(CelestialRenderItem(isSun = true, distanceMeters = (sys.sunPos - smoothCamPos).length()))
        sys.companionStar?.let { comp ->
            celestials.add(CelestialRenderItem(companion = comp, distanceMeters = (comp.pos - smoothCamPos).length()))
        }
        for (p in sys.planets) {
            celestials.add(CelestialRenderItem(planet = p, distanceMeters = (p.pos - smoothCamPos).length()))
            for (m in p.moons) {
                celestials.add(CelestialRenderItem(moon = m, distanceMeters = (m.pos - smoothCamPos).length()))
            }
        }
        for (c in sys.comets) {
            celestials.add(CelestialRenderItem(comet = c, distanceMeters = (c.pos - smoothCamPos).length()))
        }
        for (wh in sys.wormholes) {
            celestials.add(CelestialRenderItem(wormhole = wh, distanceMeters = (wh.pos - smoothCamPos).length()))
        }
        for (nc in sys.nebulaClouds) {
            celestials.add(CelestialRenderItem(nebulaCloud = nc, distanceMeters = (nc.pos - smoothCamPos).length()))
        }
        celestials.sortByDescending { it.distanceMeters }

        // Helper compute star far position for Contact Binary bridges
        val sunDist = (sys.sunPos - smoothCamPos).length().coerceAtLeast(1_000.0)
        val sunScaledD = (25_000.0 + log10(sunDist) * 6_000.0).toFloat()
        val sunVPos = ((sys.sunPos - smoothCamPos) / sunDist).toVec3() * sunScaledD

        for (item in celestials) {
            val d = item.distanceMeters.coerceAtLeast(1_000.0)
            val scaledD = (25_000.0 + log10(d) * 6_000.0).toFloat()
            val scaleFactor = scaledD.toDouble() / d

            if (item.isSun) {
                val vPos = sunVPos
                val cepheidMult = if (sys.cepheidPeriodSec > 0f) {
                    1f + sys.cepheidAmplitude * sin(engine.totalTime * (2f * PI.toFloat()) / sys.cepheidPeriodSec)
                } else 1f
                val vRad = ((sys.sunRadiusMeters * scaleFactor).toFloat() * cepheidMult).coerceAtLeast(18f)

                starShader?.let { s ->
                    s.use()
                    val rotSpeed = when (sys.starKind) {
                        StarKind.PULSAR -> 2.5f
                        StarKind.MAGNETAR -> 3.6f
                        else -> 0.03f
                    }
                    // Stellar Oblateness (#94): rapid rotators flatten along poles and bulge at equator
                    val isRapidRotator = sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR || sys.starKind == StarKind.WOLF_RAYET
                    val eqScale = if (isRapidRotator) vRad * 1.12f else vRad
                    val poleScale = if (isRapidRotator) vRad * 0.78f else vRad
                    Mat4.composeTRS(
                        vPos,
                        Quat.fromAxisAngle(Vec3.UP, engine.totalTime * rotSpeed),
                        Vec3(eqScale, poleScale, eqScale),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setMat4("uViewProj", viewProjFarMat)
                    s.setFloat("uTime", engine.totalTime)
                    s.setInt("uStarMode", sys.starKind.shaderMode)
                    s.setVec3("uCoreColor", sys.starCoreColor * cepheidMult)
                    s.setVec3("uEdgeColor", sys.starEdgeColor * cepheidMult)
                    sphereMesh?.draw()
                }

                // NASA Supernova Remnant 3D Filament Shell surrounding the star
                if (sys.supernovaShell != SupernovaShellType.NONE) {
                    val snModel = if (sys.supernovaShell == SupernovaShellType.CYGNUS_LOOP) {
                        supernovaCygnusModel ?: supernovaG292Model
                    } else {
                        supernovaG292Model ?: supernovaCygnusModel
                    }
                    snModel?.let { sn ->
                        litShader?.let { ls ->
                            ls.use()
                            ls.setMat4("uViewProj", viewProjFarMat)
                            ls.setVec3("uSunDir", Vec3(0f, 1f, 0f))
                            ls.setVec3("uSunColor", 0.9f, 0.95f, 1f)
                            ls.setVec3("uCompanionDir", Vec3.UP)
                            ls.setVec3("uCompanionColor", Vec3.ZERO)
                            ls.setVec3("uAmbientColor", 0.8f, 0.9f, 1f)
                            ls.setFloat("uFlash", 0f)
                            ls.setFloat("uEmissive", 1.35f)
                            if (sys.supernovaShell == SupernovaShellType.CHANDRA_G292) {
                                ls.setVec3("uTintColor", 3.2f, 4.0f, 4.4f)
                            } else {
                                ls.setVec3("uTintColor", 1.1f, 1.65f, 1.95f)
                            }
                            val snRad = (vRad * 6.8f).coerceAtLeast(180f)
                            Mat4.composeTRS(
                                vPos,
                                Quat.fromAxisAngle(Vec3(0.15f, 1f, 0.1f), engine.totalTime * 0.015f),
                                Vec3(snRad, snRad, snRad),
                                modelMat
                            )
                            ls.setMat4("uModel", modelMat)
                            GLES30.glDepthMask(false)
                            GLES30.glEnable(GLES30.GL_BLEND)
                            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
                            sn.draw(ls, 0.15f)
                            GLES30.glDisable(GLES30.GL_BLEND)
                            GLES30.glDepthMask(true)
                        }
                    }
                }

                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uRingGap", 0)
                    fx.setVec3("uRingSunDir", Vec3.ZERO)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    val proxSat = (AstronomicalUnits.AU_METERS / d.coerceAtLeast(sys.sunRadiusMeters)).toFloat().coerceIn(0.4f, 1.35f)

                    when (sys.starKind) {
                        StarKind.BLACK_HOLE -> {
                            val diskQ = Quat.fromAxisAngle(Vec3(0.22f, 0f, 1f), 0.36f)
                            val diskScale = vRad * 3.6f
                            Mat4.composeTRS(vPos, diskQ, Vec3(diskScale, 1f, diskScale), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 3)
                            fx.setVec4("uFxColor", 1.0f, 0.45f, 0.12f, 0.94f)
                            ringMesh?.draw()

                            // Einstein Gravitational Lensing Ring (#215, #249)
                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.95f, vRad * 1.95f, vRad * 1.95f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 6)
                            fx.setInt("uRingGap", 1)
                            fx.setVec4("uFxColor", 0.72f, 0.88f, 1.0f, 0.68f)
                            sphereMesh?.draw()
                            fx.setInt("uRingGap", 0)

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.45f, vRad * 1.45f, vRad * 1.45f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", 1.0f, 0.55f, 0.22f, 0.65f)
                            sphereMesh?.draw()
                        }
                        StarKind.QUASAR -> {
                            // Huge Swirling Quasar Accretion Disk + Blazing Relativistic Polar Jets + Einstein Ring!
                            val diskQ = Quat.fromAxisAngle(Vec3(0.18f, 0f, 1f), 0.28f)
                            val diskScale = vRad * 4.5f
                            Mat4.composeTRS(vPos, diskQ, Vec3(diskScale, 1f, diskScale), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 3)
                            fx.setVec4("uFxColor", 0.45f, 0.78f, 1.0f, 0.96f)
                            ringMesh?.draw()

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 2.15f, vRad * 2.15f, vRad * 2.15f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 6)
                            fx.setInt("uRingGap", 1)
                            fx.setVec4("uFxColor", 0.68f, 0.92f, 1.0f, 0.78f)
                            sphereMesh?.draw()
                            fx.setInt("uRingGap", 0)

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 0.36f, vRad * 13.5f, vRad * 0.36f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 0)
                            fx.setVec4("uFxColor", 0.62f, 0.88f, 1.0f, 0.88f)
                            unitBoxMesh?.draw()

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.6f, vRad * 1.6f, vRad * 1.6f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", 0.55f, 0.82f, 1.0f, 0.72f)
                            sphereMesh?.draw()
                        }
                        StarKind.PULSAR, StarKind.MAGNETAR -> {
                            val jetColor = if (sys.starKind == StarKind.MAGNETAR) Vec3(0.32f, 1.0f, 0.96f) else Vec3(0.55f, 0.85f, 1.0f)
                            // Rotating Lighthouse Radiation Beams (#211)
                            val beamRot = Quat.fromAxisAngle(Vec3.UP, sys.pulsarBeamAngle) * Quat.fromAxisAngle(Vec3.RIGHT, 0.36f)
                            Mat4.composeTRS(vPos, beamRot, Vec3(vRad * 0.32f, vRad * 10.5f, vRad * 0.32f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 0)
                            fx.setVec4("uFxColor", jetColor.x, jetColor.y, jetColor.z, 0.84f)
                            unitBoxMesh?.draw()

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.55f, vRad * 1.55f, vRad * 1.55f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", sys.starEdgeColor.x, sys.starEdgeColor.y, sys.starEdgeColor.z, 0.72f)
                            sphereMesh?.draw()
                        }
                        StarKind.BLACK_DWARF -> {
                            // Subtle crystalline cold rim
                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.15f, vRad * 1.15f, vRad * 1.15f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", 0.35f, 0.50f, 0.82f, 0.28f)
                            sphereMesh?.draw()
                        }
                        else -> {
                            // 3D Magnetic Solar Prominences (#207)
                            Mat4.composeTRS(
                                vPos,
                                Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.14f),
                                Vec3(vRad * 1.16f, vRad * 1.16f, vRad * 1.16f),
                                modelMat
                            )
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 5)
                            fx.setInt("uRingGap", 3)
                            fx.setVec4("uFxColor", sys.starEdgeColor.x, sys.starEdgeColor.y, sys.starEdgeColor.z, 0.68f)
                            sphereMesh?.draw()
                            fx.setInt("uRingGap", 0)

                            // Multi-layer Solar Corona + UV/Violet Corona Halo (#209, #238, #240)
                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.30f, vRad * 1.30f, vRad * 1.30f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", sys.starEdgeColor.x, sys.starEdgeColor.y, sys.starEdgeColor.z, (0.54f * proxSat).coerceIn(0.32f, 0.82f))
                            sphereMesh?.draw()

                            Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad * 1.56f, vRad * 1.56f, vRad * 1.56f), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 1)
                            fx.setVec4("uFxColor", 0.56f, 0.34f, 1.0f, (0.28f * proxSat).coerceIn(0.16f, 0.52f))
                            sphereMesh?.draw()

                            // (#286, #287) A graded corona: three progressively thinner,
                            // fainter shells instead of one flat halo, and its brightness
                            // is tied to the same inverse-square flux the hazard model
                            // uses, so a star that feels hot also looks hot.
                            if (policy.postProcessing) {
                                val flux = PhysicsModel.stellarFluxFactor(
                                    distanceMeters = d,
                                    starRadiusMeters = sys.sunRadiusMeters
                                ).toFloat().coerceIn(0.02f, 1f)
                                val glowBoost = (0.55f + flux * 0.75f).coerceIn(0.55f, 1.3f)
                                var shell = 1.84f
                                var shellAlpha = 0.20f
                                repeat(3) {
                                    Mat4.composeTRS(
                                        vPos, Quat.IDENTITY,
                                        Vec3(vRad * shell, vRad * shell, vRad * shell),
                                        modelMat
                                    )
                                    fx.setMat4("uModel", modelMat)
                                    fx.setInt("uFxMode", 1)
                                    fx.setVec4(
                                        "uFxColor",
                                        sys.starEdgeColor.x * glowBoost,
                                        sys.starEdgeColor.y * glowBoost,
                                        sys.starEdgeColor.z * glowBoost,
                                        (shellAlpha * proxSat).coerceIn(0.05f, 0.72f)
                                    )
                                    sphereMesh?.draw()
                                    shell += 0.26f
                                    shellAlpha *= 0.62f
                                }
                            }
                        }
                    }

                    // Exclusion Zone Red Warning Ring (#236)
                    if (d < sys.sunRadiusMeters * 12.0) {
                        val exclR = vRad * 1.72f
                        Mat4.composeTRS(vPos, Quat.fromAxisAngle(Vec3.RIGHT, 0.12f), Vec3(exclR, 1f, exclR), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 6)
                        fx.setVec4("uFxColor", 1.0f, 0.22f, 0.18f, if (engine.player.inExclusionZone) 0.85f else 0.35f)
                        ringMesh?.draw()
                    }

                    // Zodiacal Ecliptic Reflective Dust Halo (#246)
                    if (sys.hasZodiacalDust) {
                        val zodR = vRad * 6.5f
                        Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(zodR, 1f, zodR), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 2)
                        fx.setVec4("uFxColor", 0.88f, 0.74f, 0.52f, 0.12f)
                        ringMesh?.draw()
                    }

                    // Dyson Sphere / Dyson Swarm / Starlifter Megastructure (#218, #219, #220)
                    if (sys.megaType != StarMegastructureType.NONE || sys.hasDysonStructure) {
                        val dysonR = vRad * 1.80f
                        Mat4.composeTRS(
                            vPos,
                            Quat.fromAxisAngle(Vec3(0.3f, 1f, 0.1f), engine.totalTime * 0.08f),
                            Vec3(dysonR, dysonR, dysonR),
                            modelMat
                        )
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 5)
                        fx.setInt(
                            "uRingGap",
                            when (sys.megaType) {
                                StarMegastructureType.DYSON_SWARM -> 1
                                StarMegastructureType.STARLIFTER -> 2
                                else -> 0
                            }
                        )
                        fx.setVec4("uFxColor", 1.0f, 0.82f, 0.30f, 0.85f)
                        sphereMesh?.draw()
                        fx.setInt("uRingGap", 0)
                    }

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            } else if (item.companion != null) {
                val comp = item.companion
                val dir = ((comp.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val vRad = (comp.radiusMeters * scaleFactor).toFloat().coerceAtLeast(14f)

                starShader?.let { s ->
                    s.use()
                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad, vRad, vRad), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setMat4("uViewProj", viewProjFarMat)
                    s.setFloat("uTime", engine.totalTime)
                    s.setInt("uStarMode", comp.kind.shaderMode)
                    s.setVec3("uCoreColor", comp.coreColor)
                    s.setVec3("uEdgeColor", comp.edgeColor)
                    sphereMesh?.draw()
                }

                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uRingGap", 0)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    if (comp.kind == StarKind.BLACK_HOLE) {
                        val diskQ = Quat.fromAxisAngle(Vec3(0.25f, 0f, 1f), -0.32f)
                        val diskScale = vRad * 3.2f
                        Mat4.composeTRS(vPos, diskQ, Vec3(diskScale, 1f, diskScale), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 3)
                        fx.setVec4("uFxColor", 1.0f, 0.48f, 0.14f, 0.88f)
                        ringMesh?.draw()
                    }
                    if (comp.isContactBinary) {
                        val bridgeDiff = sunVPos - vPos
                        val bridgeLen = bridgeDiff.length()
                        if (bridgeLen > 2f) {
                            val mid = (sunVPos + vPos) * 0.5f
                            val qBridge = Quat.lookRotation(bridgeDiff / bridgeLen, Vec3.UP)
                            Mat4.composeTRS(mid, qBridge, Vec3(vRad * 0.48f, vRad * 0.48f, bridgeLen), modelMat)
                            fx.setMat4("uModel", modelMat)
                            fx.setInt("uFxMode", 0)
                            fx.setVec4("uFxColor", 1.0f, 0.65f, 0.35f, 0.62f)
                            unitBoxMesh?.draw()
                        }
                    }

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            } else if (item.planet != null) {
                val p = item.planet
                val dir = ((p.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val vRad = (p.radiusMeters * scaleFactor).toFloat().coerceAtLeast(10f)
                val sunDirFromPlanet = (sys.sunPos - p.pos).normalized().toVec3()
                val tiltRad = Math.toRadians(p.axialTiltDeg.toDouble()).toFloat()
                val planetTiltQ = Quat.fromAxisAngle(Vec3.FORWARD, tiltRad)
                val planetRotQ = planetTiltQ * Quat.fromAxisAngle(Vec3.UP, p.axialSpin)

                // Compute Solar Eclipse Moon Shadow alignment (#190)
                var eclipseStrength = 0f
                var eclipseLocalDir = Vec3(0f, 1f, 0f)
                for (m in p.moons) {
                    val mToPlanet = (m.pos - p.pos)
                    val mDist = mToPlanet.length()
                    if (mDist > 100.0) {
                        val mDir = (mToPlanet / mDist).toVec3()
                        val align = mDir.dot(sunDirFromPlanet)
                        if (align > 0.90f) {
                            eclipseStrength = ((align - 0.90f) / 0.10f).coerceIn(0f, 1f)
                            eclipseLocalDir = planetRotQ.conjugate().rotate(mDir)
                            break
                        }
                    }
                }

                planetShader?.let { s ->
                    s.use()
                    s.setMat4("uViewProj", viewProjFarMat)
                    s.setFloat("uTime", engine.totalTime)
                    s.setVec3("uSunColor", sys.sunLightColor)
                    val comp = sys.companionStar
                    if (comp != null && comp.kind != StarKind.BLACK_HOLE) {
                        s.setVec3("uCompanionDir", (comp.pos - p.pos).normalized().toVec3())
                        s.setVec3("uCompanionColor", comp.coreColor * 0.68f)
                    } else {
                        s.setVec3("uCompanionDir", Vec3.UP)
                        s.setVec3("uCompanionColor", Vec3.ZERO)
                    }
                    Mat4.composeTRS(
                        vPos,
                        planetRotQ,
                        Vec3(vRad, vRad, vRad),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setInt("uPlanetType", p.type.shaderId)
                    s.setFloat("uSeed", p.seed)
                    s.setVec3("uColorA", p.colorA)
                    s.setVec3("uColorB", p.colorB)
                    s.setVec3("uAtmoColor", p.atmoColor)
                    s.setVec3("uSunDir", sunDirFromPlanet)
                    s.setInt("uTidallyLocked", if (p.isTidallyLocked) 1 else 0)
                    val hasAurora = p.type == PlanetType.TERRAN || p.type == PlanetType.GAS_GIANT || p.type == PlanetType.OCEAN
                    s.setInt("uPolarAurora", if (hasAurora) 1 else 0)
                    s.setInt("uSpecialClass", p.specialClass.shaderId)
                    s.setInt("uOceanChem", p.oceanChemistry.shaderId)
                    s.setInt("uMineralCrust", p.mineralCrust.shaderId)
                    s.setFloat("uAxialTiltRad", tiltRad)
                    s.setInt("uHasRingsShadow", if (p.hasRings && !p.verticalRings) 1 else 0)
                    s.setInt("uCraterArc", if (p.hasCraterArc) 1 else 0)
                    s.setInt("uThermalIR", if (engine.player.thermalScannerActive) 1 else 0)
                    s.setFloat("uEclipseStrength", eclipseStrength)
                    s.setVec3("uEclipseDir", eclipseLocalDir)
                    sphereMesh?.draw()
                }

                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setVec3("uRingSunDir", Vec3.ZERO)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    if (p.hasRings) {
                        val ringTilt = if (p.verticalRings) 1.57f else tiltRad
                        val ringQ = Quat.fromAxisAngle(Vec3(0.25f, 0f, 1f).normalized(), ringTilt)
                        val ringScale = vRad * 2.25f
                        Mat4.composeTRS(vPos, ringQ, Vec3(ringScale, 1f, ringScale), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 2)
                        fx.setInt("uRingGap", if (p.hasRingGap) 1 else 0)
                        fx.setVec3("uRingSunDir", ringQ.conjugate().rotate(sunDirFromPlanet))
                        fx.setVec4("uFxColor", p.ringColor.x, p.ringColor.y, p.ringColor.z, 0.78f)
                        ringMesh?.draw()
                        fx.setVec3("uRingSunDir", Vec3.ZERO)
                    }
                    if (p.hasRadiationBelt) {
                        val beltQ = Quat.fromAxisAngle(Vec3(0.18f, 0f, 1f), -0.22f)
                        val beltScale = vRad * 2.75f
                        Mat4.composeTRS(vPos, beltQ, Vec3(beltScale, 1f, beltScale), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 2)
                        fx.setInt("uRingGap", 0)
                        fx.setVec4("uFxColor", 0.52f, 0.35f, 1.0f, 0.34f)
                        ringMesh?.draw()
                    }
                    // Orbital Volcanic Plumes extending into low orbit (#192)
                    if (p.type == PlanetType.VOLCANIC || p.type == PlanetType.SHATTERED) {
                        val plumeDir = planetRotQ.rotate(Vec3(0.45f, 0.78f, 0.42f).normalized())
                        Mat4.composeTRS(
                            vPos + plumeDir * (vRad * 1.12f),
                            Quat.IDENTITY,
                            Vec3(vRad * 0.25f, vRad * 0.45f, vRad * 0.25f),
                            modelMat
                        )
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 1)
                        fx.setVec4("uFxColor", 0.95f, 0.48f, 0.20f, 0.56f)
                        sphereMesh?.draw()
                    }
                    // Pegasus Planet Evaporating Comet-Like Atmospheric Tail (#228)
                    if (p.isPegasusEvaporating) {
                        val awaySun = (-sunDirFromPlanet).normalized()
                        val qTail = Quat.lookRotation(awaySun, Vec3.UP)
                        val tailL = vRad * 4.2f
                        Mat4.composeTRS(
                            vPos + awaySun * (tailL * 0.55f),
                            qTail,
                            Vec3(vRad * 0.75f, vRad * 0.75f, tailL),
                            modelMat
                        )
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 0)
                        fx.setVec4("uFxColor", 0.55f, 0.85f, 1.0f, 0.42f)
                        unitBoxMesh?.draw()
                    }
                    val haloScale = vRad * 1.045f
                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(haloScale, haloScale, haloScale), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setInt("uRingGap", 0)
                    fx.setVec4("uFxColor", p.atmoColor.x, p.atmoColor.y, p.atmoColor.z, 0.44f)
                    sphereMesh?.draw()

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            } else if (item.moon != null) {
                val m = item.moon
                val dir = ((m.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val vRad = (m.radiusMeters * scaleFactor).toFloat().coerceAtLeast(6f)
                val sunDirFromMoon = (sys.sunPos - m.pos).normalized().toVec3()

                planetShader?.let { s ->
                    s.use()
                    s.setMat4("uViewProj", viewProjFarMat)
                    s.setFloat("uTime", engine.totalTime)
                    s.setVec3("uSunColor", sys.sunLightColor)
                    val compM = sys.companionStar
                    if (compM != null && compM.kind != StarKind.BLACK_HOLE) {
                        s.setVec3("uCompanionDir", (compM.pos - m.pos).normalized().toVec3())
                        s.setVec3("uCompanionColor", compM.coreColor * 0.65f)
                    } else {
                        s.setVec3("uCompanionDir", Vec3.UP)
                        s.setVec3("uCompanionColor", Vec3.ZERO)
                    }
                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(vRad, vRad, vRad), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setInt("uPlanetType", m.type.shaderId)
                    s.setFloat("uSeed", m.seed)
                    s.setVec3("uColorA", m.colorA)
                    s.setVec3("uColorB", m.colorB)
                    s.setVec3("uAtmoColor", m.atmoColor)
                    s.setVec3("uSunDir", sunDirFromMoon)
                    s.setInt("uTidallyLocked", 0)
                    s.setInt("uPolarAurora", 0)
                    s.setInt("uSpecialClass", if (m.hasCryoGeysers) 3 else 0)
                    s.setInt("uOceanChem", if (m.hasCryoGeysers) 1 else 4)
                    s.setInt("uMineralCrust", 0)
                    s.setFloat("uAxialTiltRad", 0.08f)
                    s.setInt("uHasRingsShadow", 0)
                    s.setInt("uCraterArc", if (m.isShepherdMoon) 1 else 0)
                    s.setInt("uThermalIR", if (engine.player.thermalScannerActive) 1 else 0)
                    s.setFloat("uEclipseStrength", 0f)
                    s.setVec3("uEclipseDir", Vec3.UP)
                    sphereMesh?.draw()
                }

                if (m.hasCryoGeysers || m.hasVolcanoes) {
                    fxShader?.let { fx ->
                        fx.use()
                        fx.setMat4("uViewProj", viewProjFarMat)
                        fx.setFloat("uTime", engine.totalTime)
                        fx.setInt("uRingGap", 0)
                        GLES30.glDepthMask(false)
                        GLES30.glEnable(GLES30.GL_BLEND)
                        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                        GLES30.glDisable(GLES30.GL_CULL_FACE)
                        val plumeDir = Vec3(0.3f, 0.9f, 0.2f).normalized()
                        Mat4.composeTRS(
                            vPos + plumeDir * (vRad * 1.15f),
                            Quat.IDENTITY,
                            Vec3(vRad * 0.45f, vRad * 0.9f, vRad * 0.45f),
                            modelMat
                        )
                        fx.setMat4("uModel", modelMat)
                        fx.setInt("uFxMode", 1)
                        if (m.hasCryoGeysers) {
                            fx.setVec4("uFxColor", 0.58f, 0.94f, 1.0f, 0.65f)
                        } else {
                            fx.setVec4("uFxColor", 1.0f, 0.45f, 0.12f, 0.68f)
                        }
                        sphereMesh?.draw()
                        GLES30.glEnable(GLES30.GL_CULL_FACE)
                        GLES30.glDisable(GLES30.GL_BLEND)
                        GLES30.glDepthMask(true)
                    }
                }
            } else if (item.comet != null) {
                val c = item.comet
                val dir = ((c.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val awayFromSun = (c.pos - sys.sunPos).normalized().toVec3()
                val comaRad = 28f
                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uRingGap", 0)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    // Bright icy coma
                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(comaRad, comaRad, comaRad), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", 0.58f, 0.92f, 1.0f, 0.82f)
                    sphereMesh?.draw()

                    // Blue Ion Tail (straight away from star)
                    val qIon = Quat.lookRotation(awayFromSun, Vec3.UP)
                    val tailLen = 850f
                    Mat4.composeTRS(vPos + awayFromSun * (tailLen * 0.5f), qIon, Vec3(14f, 14f, tailLen), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", 0.28f, 0.78f, 1.0f, 0.52f)
                    unitBoxMesh?.draw()

                    // Curved Warm Dust Tail
                    val dustDir = (awayFromSun + Vec3(0.18f, 0f, -0.14f)).normalized()
                    val qDust = Quat.lookRotation(dustDir, Vec3.UP)
                    Mat4.composeTRS(vPos + dustDir * (tailLen * 0.38f), qDust, Vec3(26f, 18f, tailLen * 0.76f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", 1.0f, 0.82f, 0.56f, 0.34f)
                    unitBoxMesh?.draw()

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            } else if (item.wormhole != null) {
                val wh = item.wormhole
                val dir = ((wh.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val whRad = (wh.radiusMeters * scaleFactor).toFloat().coerceAtLeast(22f)
                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uRingGap", 0)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    val qWh = Quat.fromAxisAngle(Vec3(0.4f, 1f, 0.2f), engine.totalTime * 0.4f)
                    Mat4.composeTRS(vPos, qWh, Vec3(whRad * 2.2f, 1f, whRad * 2.2f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 4)
                    fx.setVec4("uFxColor", wh.color.x, wh.color.y, wh.color.z, 0.90f)
                    ringMesh?.draw()

                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(whRad * 1.1f, whRad * 1.1f, whRad * 1.1f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", wh.color.x, wh.color.y, wh.color.z, 0.70f)
                    sphereMesh?.draw()

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            } else if (item.nebulaCloud != null) {
                val nc = item.nebulaCloud
                val dir = ((nc.pos - smoothCamPos) / d).toVec3()
                val vPos = dir * scaledD
                val ncRad = (nc.radiusMeters * scaleFactor).toFloat().coerceAtLeast(180f)
                fxShader?.let { fx ->
                    fx.use()
                    fx.setMat4("uViewProj", viewProjFarMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uRingGap", 0)
                    GLES30.glDepthMask(false)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    val blendAlpha = if (nc.kind == NebulaCloudKind.DARK_DUST) {
                        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                        0.42f
                    } else {
                        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                        0.28f * nc.emissiveBoost
                    }
                    GLES30.glDisable(GLES30.GL_CULL_FACE)

                    Mat4.composeTRS(vPos, Quat.IDENTITY, Vec3(ncRad, ncRad * 0.65f, ncRad), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", nc.color.x, nc.color.y, nc.color.z, blendAlpha)
                    sphereMesh?.draw()

                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDepthMask(true)
                }
            }
        }

        // Expanding Solar Flare / CME Shockwaves from primary star
        if (engine.solarFlares.isNotEmpty()) {
            fxShader?.let { fx ->
                fx.use()
                fx.setMat4("uViewProj", viewProjFarMat)
                fx.setFloat("uTime", engine.totalTime)
                fx.setInt("uRingGap", 0)
                GLES30.glDepthMask(false)
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                GLES30.glDisable(GLES30.GL_CULL_FACE)
                for (flare in engine.solarFlares) {
                    val alpha = (flare.life / flare.maxLife).coerceIn(0f, 1f)
                    val waveR = 45f + (1f - alpha) * 4_200f
                    Mat4.composeTRS(sunVPos, Quat.fromAxisAngle(Vec3(0.15f, 0f, 1f), 0.12f), Vec3(waveR, 1f, waveR), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 6)
                    fx.setVec4("uFxColor", flare.color.x, flare.color.y, flare.color.z, alpha * 0.72f)
                    ringMesh?.draw()
                }
                GLES30.glEnable(GLES30.GL_CULL_FACE)
                GLES30.glDisable(GLES30.GL_BLEND)
                GLES30.glDepthMask(true)
            }
        }

        // Commercial Solar Sail Clippers (#225) & Ejected Solar Plasma Blobs (#235)
        if (sys.solarSails.isNotEmpty() || sys.plasmaBlobs.isNotEmpty()) {
            fxShader?.let { fx ->
                fx.use()
                fx.setMat4("uViewProj", viewProjFarMat)
                fx.setFloat("uTime", engine.totalTime)
                fx.setInt("uRingGap", 0)
                fx.setVec3("uRingSunDir", Vec3.ZERO)
                GLES30.glDepthMask(false)
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                GLES30.glDisable(GLES30.GL_CULL_FACE)

                for (sail in sys.solarSails) {
                    val dS = sail.pos.distanceTo(smoothCamPos).coerceAtLeast(1_000.0)
                    val scaledS = (25_000.0 + log10(dS) * 6_000.0).toFloat()
                    val sScale = (scaledS.toDouble() / dS).toFloat()
                    val vPosS = ((sail.pos - smoothCamPos) / dS).toVec3() * scaledS
                    val awaySun = (sail.pos - sys.sunPos).normalized().toVec3()
                    val qSail = Quat.lookRotation(awaySun, Vec3.UP)
                    val sailSize = (sail.sailRadiusMeters * sScale).coerceAtLeast(18f)
                    Mat4.composeTRS(vPosS, qSail, Vec3(sailSize, sailSize, 2.5f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", sail.color.x, sail.color.y, sail.color.z, 0.78f)
                    unitBoxMesh?.draw()
                }
                for (blob in sys.plasmaBlobs) {
                    val dB = blob.pos.distanceTo(smoothCamPos).coerceAtLeast(1_000.0)
                    val scaledB = (25_000.0 + log10(dB) * 6_000.0).toFloat()
                    val bScale = scaledB.toDouble() / dB
                    val vPosB = ((blob.pos - smoothCamPos) / dB).toVec3() * scaledB
                    val bRad = (blob.radiusMeters * bScale).toFloat().coerceAtLeast(14f)
                    Mat4.composeTRS(vPosB, Quat.IDENTITY, Vec3(bRad, bRad, bRad), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", 1.0f, 0.45f, 0.12f, 0.85f)
                    sphereMesh?.draw()
                }

                GLES30.glEnable(GLES30.GL_CULL_FACE)
                GLES30.glDisable(GLES30.GL_BLEND)
                GLES30.glDepthMask(true)
            }
        }

        // -----------------------------------------------------------------
        // PASS 3: NEAR LOCAL PASS (1:1 Real SI Meters around Camera)
        // -----------------------------------------------------------------
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        val localDrawMaxSq = 450_000.0 * 450_000.0

        litShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjNearMat)
            s.setInt("uHasTexture", 0)
            s.setVec4("uBaseColorFactor", 1f, 1f, 1f, 1f)
            s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            s.setVec3("uSunDir", relSunDir)
            s.setVec3("uSunColor", sys.sunLightColor)
            val compN = sys.companionStar
            if (compN != null && compN.kind != StarKind.BLACK_HOLE) {
                s.setVec3("uCompanionDir", (compN.pos - smoothCamPos).normalized().toVec3())
                s.setVec3("uCompanionColor", compN.coreColor * 0.65f)
            } else {
                s.setVec3("uCompanionDir", Vec3.UP)
                s.setVec3("uCompanionColor", Vec3.ZERO)
            }
            s.setVec3("uAmbientColor", 0.34f, 0.38f, 0.48f)
            s.setVec3("uTintColor", 1f, 1f, 1f)
            s.setFloat("uEmissive", 0.14f)
            s.setFloat("uFlash", 0f)
            s.setFloat("uSpecular", 0.48f)
            s.setFloat("uWearFactor", 0f)
            s.setFloat("uCloakFactor", 0f)
            s.setFloat("uHeadlightPower", if (player.headlightsOn) 1.0f else 0.0f)
            s.setVec3("uShipForward", shipFwdD.toVec3())
            // ---- Section 15: PBR material + tone mapping + point light uniforms ----
            applySection15LitUniforms(s, sys, player, relSunDir)

            for ((stOrder, st) in sys.stations.withIndex()) {
                if (st.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                if (isOccludedByPlanet(st.pos, smoothCamPos, sys.planets)) continue
                Mat4.composeTRS(
                    (st.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, st.spinAngle),
                    Vec3(720f, 720f, 720f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                // Section 8 (#386): Station color & faction architectural distinction
                s.setVec3("uTintColor", 0.72f + st.faction.r * 0.42f, 0.72f + st.faction.g * 0.42f, 0.72f + st.faction.b * 0.42f)
                s.setFloat("uEmissive", 0.22f)
                val stIdx = if (sys.index == 0 && stOrder == 0) 0 else abs(st.id.hashCode() + sys.seed.toInt()) % 7
                drawLitObject(s, stationModels[stIdx], stationMesh, 0.60f)
            }

            for (wg in sys.warpGates) {
                if (wg.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                if (isOccludedByPlanet(wg.pos, smoothCamPos, sys.planets)) continue
                val wgIdx = abs(wg.targetSystemIndex + sys.seed.toInt()) % 2
                val gateModel = if (wgIdx == 1 && warpGateRingModel != null) warpGateRingModel else warpGateModel
                val qGate = if (gateModel != null) {
                    Quat.fromAxisAngle(Vec3.UP, wg.spinAngle * 0.35f)
                } else {
                    Quat.fromAxisAngle(Vec3.RIGHT, 1.5708f) * Quat.fromAxisAngle(Vec3.UP, wg.spinAngle)
                }
                Mat4.composeTRS(
                    (wg.pos - smoothCamPos).toVec3(),
                    qGate,
                    Vec3(700f, 700f, 700f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.85f + wg.glowColor.x * 0.28f, 0.85f + wg.glowColor.y * 0.28f, 0.90f + wg.glowColor.z * 0.28f)
                s.setFloat("uEmissive", 0.24f)
                drawLitObject(s, gateModel, warpGateMesh, 0.50f)
            }

            // Salvageable Distress Signal Wrecks (9 Real NASA Spacecraft, Telescopes, Shuttles & Wrecks)
            for (sb in sys.signalBeacons) {
                if (sb.salvaged) continue
                if (sb.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (sb.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.3f, 1f, 0.2f), sb.spinAngle),
                    Vec3(95f, 95f, 95f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 1.0f, 0.94f, 0.82f)
                s.setFloat("uEmissive", 0.18f + 0.14f * sin(engine.totalTime * 6f))
                val sbIdx = abs(sb.id.hashCode() + sys.seed.toInt()) % 9
                drawLitObject(s, wreckModels[sbIdx], wreckMesh, 0.65f)
            }

            // Asteroids, Meteoroids, Crystal Spires & Molten Planetoids (9+ Real 3D Variants)
            s.setFloat("uEmissive", 0.04f)
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                if (ast.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val r = ast.radiusMeters.toFloat()
                val vMod = abs(ast.variant) % 9
                val isCrystal = vMod == 8 || ast.oreType == ResourceType.PLASMA_CRYSTAL
                val isMoltenPlanetoid = r > 265f && ast.oreType == ResourceType.DARK_MATTER && dwarfMoltenModel != null
                when {
                    isMoltenPlanetoid -> {
                        s.setVec3("uTintColor", 1.15f, 0.85f, 0.72f)
                        s.setFloat("uEmissive", 0.34f)
                    }
                    isCrystal -> {
                        s.setVec3("uTintColor", 0.82f, 1.06f, 1.14f)
                        s.setFloat("uEmissive", 0.24f)
                    }
                    vMod % 3 == 0 -> {
                        s.setVec3("uTintColor", 0.96f, 0.90f, 0.84f)
                        s.setFloat("uEmissive", 0.04f)
                    }
                    vMod % 3 == 1 -> {
                        s.setVec3("uTintColor", 0.88f, 0.96f, 1.04f)
                        s.setFloat("uEmissive", 0.04f)
                    }
                    else -> {
                        s.setVec3("uTintColor", 0.84f, 0.78f, 0.98f)
                        s.setFloat("uEmissive", 0.04f)
                    }
                }
                Mat4.composeTRS(
                    (ast.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(ast.rotAxis, ast.rotAngle),
                    Vec3(r, r, r),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setFloat("uFlash", ast.hitFlash)
                val chosenRock = when {
                    isMoltenPlanetoid -> dwarfMoltenModel
                    isCrystal && asteroidModels[8] != null -> asteroidModels[8]
                    else -> asteroidModels[vMod]
                }
                drawLitObject(s, chosenRock, asteroidMeshes[vMod % 3], 0.22f)
            }
            s.setFloat("uFlash", 0f)


            // Section 10 (#466, #469, #485, #489): Mining scene dressing — dust clouds,
            // giant mining trucks and rival prospectors working the belt.
            for (cloud in sys.dustClouds) {
                if (cloud.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val cloudR = (260.0 + cloud.density * 900.0).toFloat()
                Mat4.composeTRS(
                    (cloud.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.1f, 1f, 0.2f), engine.totalTime * 0.08f),
                    Vec3(cloudR, cloudR * 0.6f, cloudR),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", cloud.colorR, cloud.colorG, cloud.colorB)
                s.setFloat("uEmissive", 0.10f + cloud.density * 0.22f)
                drawLitObject(s, dwarfMoltenModel ?: asteroidModels[2], asteroidMeshes[1], 0.18f)
            }

            for (truck in sys.miningTrucks) {
                if (truck.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (truck.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.2f, 1f, 0.1f), truck.spinAngle),
                    Vec3(260f, 260f, 260f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 1.02f, 0.86f, 0.52f)
                s.setFloat("uEmissive", 0.16f + 0.08f * sin(engine.totalTime * 3f))
                drawLitObject(s, cargoTugModel ?: vanguardModel ?: asteroidModels[1], asteroidMeshes[1], 0.4f)
            }

            for (rival in sys.rivalMiners) {
                if (!rival.alive) continue
                if (rival.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (rival.pos - smoothCamPos).toVec3(),
                    rival.orientation,
                    Vec3(72f, 72f, 72f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                if (rival.hostile) s.setVec3("uTintColor", 1.15f, 0.42f, 0.36f) else s.setVec3("uTintColor", 0.72f, 1.05f, 0.66f)
                s.setFloat("uEmissive", 0.08f)
                drawLitObject(s, pirateMinerModel ?: pirateScoutModel, asteroidMeshes[0], 0.3f)
            }

            for (wreck10 in sys.salvageWrecks) {
                if (wreck10.salvaged) continue
                if (wreck10.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val wr = wreck10.radiusMeters.toFloat()
                Mat4.composeTRS(
                    (wreck10.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.4f, 0.8f, 0.3f), engine.totalTime * 0.05f),
                    Vec3(wr, wr, wr),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.68f, 0.62f, 0.58f)
                s.setFloat("uEmissive", 0.06f + wreck10.cutProgress * 0.35f)
                val wreckIdx = abs(wreck10.id.hashCode() + sys.seed.toInt()) % 9
                drawLitObject(s, wreckModels[wreckIdx], wreckMesh, 0.55f)
            }
            s.setFloat("uEmissive", 0.04f)

            // Active Comets (Close-Range 3D Icy Spiky Comet Nucleus!)
            for (c in sys.comets) {
                if (c.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val cRad = c.nucleusRadiusMeters.toFloat()
                Mat4.composeTRS(
                    (c.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.3f, 1f, 0.4f), engine.totalTime * 0.25f),
                    Vec3(cRad, cRad, cRad),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.78f, 0.96f, 1.12f)
                s.setFloat("uEmissive", 0.28f)
                drawLitObject(s, cometNucleusModel ?: asteroidModels[8], asteroidMeshes[0], 0.55f)
            }

            // Enemy Raiders, Snipers, Sentinels, Allied Patrols & Capital Dreadnoughts (#301-#303, #330, #340, #345)
            s.setFloat("uEmissive", 0.16f)
            for (e in sys.enemies) {
                if (!e.alive) continue
                if (e.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val drawOrient = if (e.enginesDisabled) {
                    e.orientation * Quat.fromAxisAngle(Vec3(0.4f, 0.7f, 1.0f).normalized(), e.spinOutAngle)
                } else {
                    e.orientation
                }
                Mat4.composeTRS(
                    (e.pos - smoothCamPos).toVec3(),
                    drawOrient,
                    Vec3(e.scaleMeters, e.scaleMeters, e.scaleMeters),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setFloat("uFlash", e.hitFlash)
                val enemyModel = when {
                    e.faction == EnemyFaction.ALLIED_PATROL || e.faction == EnemyFaction.SECURITY -> {
                        s.setVec3("uTintColor", 0.45f, 0.96f, 1.25f)
                        valkyrieModel ?: wingmanModel ?: pirateScoutModel
                    }
                    e.faction == EnemyFaction.SENTINEL || sys.controllingFaction.isAlien -> {
                        if (sys.controllingFaction == MajorFaction.AURELIAN_CONSORTIUM) {
                            s.setVec3("uTintColor", 0.28f, 1.30f, 1.18f)
                            saucerModel ?: pirateRaiderModel
                        } else {
                            s.setVec3("uTintColor", 0.95f, 0.40f, 1.35f)
                            omenModel ?: saucerModel ?: pirateRaiderModel
                        }
                    }
                    e.isBoss -> {
                        s.setVec3("uTintColor", if (e.isCapitalShip) 1.32f else 1.24f, 0.68f, 0.52f)
                        pirateBossModel ?: pirateModel
                    }
                    else -> {
                        when (abs(e.id.hashCode()) % 5) {
                            0 -> {
                                s.setVec3("uTintColor", 1.06f, 0.92f, 0.92f)
                                pirateScoutModel ?: pirateModel
                            }
                            1 -> {
                                s.setVec3("uTintColor", 1.12f, 0.78f, 0.74f)
                                pirateModel
                            }
                            2 -> {
                                s.setVec3("uTintColor", 1.10f, 0.86f, 0.82f)
                                pirateSpeederModel ?: pirateModel
                            }
                            3 -> {
                                s.setVec3("uTintColor", 1.04f, 0.88f, 0.78f)
                                pirateMinerModel ?: pirateModel
                            }
                            else -> {
                                s.setVec3("uTintColor", 1.08f, 0.84f, 0.84f)
                                pirateRaiderModel ?: pirateModel
                            }
                        }
                    }
                }
                drawLitObject(s, enemyModel, pirateMesh, 0.58f)

                // Section 7 (#326): Glowing Boss/Capital Weakpoints (Reactor Core & Side Turrets)
                if (e.isBoss) {
                    val eRel = (e.pos - smoothCamPos).toVec3()
                    val wpPulse = 0.6f + 0.4f * sin(engine.totalTime * 7f)
                    val wpCol = if (e.weakPointFlash > 0.1f) Vec3(1.5f, 1.2f, 0.4f) else Vec3(1.25f, 0.25f, 0.20f)
                    val wpScale = e.scaleMeters * 0.65f
                    Mat4.composeTRS(eRel - drawOrient.forward() * (e.scaleMeters * 2.2f), drawOrient, Vec3(wpScale, wpScale, wpScale), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", wpCol * wpPulse)
                    s.setFloat("uEmissive", 0.95f)
                    drawLitObject(s, null, octaMesh, 0.8f)
                    s.setFloat("uEmissive", 0.16f)
                }
            }

            // Allied Wingman Escort Squadron (up to 3 Fighters in V-Formation #317)
            if (engine.wingman.owned && engine.wingman.pos.distanceSqTo(smoothCamPos) <= localDrawMaxSq) {
                val sqCount = engine.wingman.squadCount.coerceIn(1, 3)
                val wRight = engine.wingman.orientation.rightDouble()
                val wFwd = engine.wingman.orientation.forwardDouble()
                for (wi in 0 until sqCount) {
                    val vOff = when (wi) {
                        0 -> Vec3d.ZERO
                        1 -> -wRight * 65.0 - wFwd * 55.0
                        else -> wRight * 65.0 - wFwd * 55.0
                    }
                    Mat4.composeTRS(
                        (engine.wingman.pos + vOff - smoothCamPos).toVec3(),
                        engine.wingman.orientation,
                        Vec3(6.2f, 6.2f, 6.2f),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setFloat("uFlash", 0f)
                    s.setVec3("uTintColor", 0.72f, 1.05f, 0.98f)
                    s.setFloat("uEmissive", 0.24f)
                    drawLitObject(s, wingmanModel, wingmanMesh, 0.62f)
                }
            }

            // Section 8 (#372): Living Space Creatures (Void Whales & Bio-Leviathans)
            for (c in sys.spaceCreatures) {
                if (!c.alive || c.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val cRel = (c.pos - smoothCamPos).toVec3()
                val bioGlow = 0.65f + 0.35f * sin(c.swimPhase * 2f)
                val segCol = if (c.isLeviathan) Vec3(1.15f, 0.35f, 0.85f) else Vec3(0.25f, 0.95f, 1.15f)
                val fwd = c.orientation.forward()
                val right = c.orientation.right()
                s.setFloat("uFlash", if (c.provoked) 0.45f else 0f)
                s.setFloat("uEmissive", 0.55f)
                // Articulated undulating spine + sweeping wing-fins
                for (seg in 0..4) {
                    val wave = sin(c.swimPhase - seg * 0.85f) * (c.scaleMeters * 0.45f)
                    val segPos = cRel - fwd * (seg * c.scaleMeters * 1.4f) + right * wave
                    val sRad = c.scaleMeters * (1.15f - seg * 0.18f)
                    Mat4.composeTRS(segPos, c.orientation, Vec3(sRad * 1.35f, sRad * 0.72f, sRad * 1.5f), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", segCol * bioGlow)
                    drawLitObject(s, null, octaMesh, 0.6f)
                }
                for (side in listOf(-1f, 1f)) {
                    val flap = sin(c.swimPhase * 1.5f) * 0.35f * side
                    val finOrient = c.orientation * Quat.fromAxisAngle(Vec3.FORWARD, flap)
                    val finPos = cRel + right * (side * c.scaleMeters * 2.1f) - fwd * (c.scaleMeters * 0.5f)
                    Mat4.composeTRS(finPos, finOrient, Vec3(c.scaleMeters * 2.2f, c.scaleMeters * 0.16f, c.scaleMeters * 1.1f), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", segCol * (bioGlow * 0.9f))
                    drawLitObject(s, null, unitBoxMesh, 0.5f)
                }
            }

            // Section 8 (#361, #353): Alien Crystalline Motherships
            for (ms in sys.motherships) {
                if (!ms.alive || ms.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val mRel = (ms.pos - smoothCamPos).toVec3()
                s.setFloat("uFlash", 0f)
                s.setFloat("uEmissive", 0.48f)
                s.setVec3("uTintColor", if (ms.isHostile) 1.35f else 0.30f, if (ms.isHostile) 0.32f else 1.25f, 1.15f)
                Mat4.composeTRS(mRel, ms.orientation, Vec3(145f, 55f, 145f), modelMat)
                s.setMat4("uModel", modelMat)
                drawLitObject(s, saucerModel ?: pirateBossModel, octaMesh, 0.85f)
                // Rotating crystalline spires around core
                Mat4.composeTRS(mRel, ms.orientation * Quat.fromAxisAngle(Vec3(0.4f, 1f, 0.3f), engine.totalTime * 1.2f), Vec3(85f, 195f, 85f), modelMat)
                s.setMat4("uModel", modelMat)
                drawLitObject(s, null, octaMesh, 0.9f)
            }

            // Section 8 (#392): Hidden Hollowed Asteroid Pirate Bases
            for (ab in sys.asteroidBases) {
                if (ab.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val abRel = (ab.pos - smoothCamPos).toVec3()
                s.setFloat("uFlash", 0f)
                s.setFloat("uEmissive", 0.25f)
                s.setVec3("uTintColor", 1.15f, 0.65f, 0.35f)
                Mat4.composeTRS(abRel, Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.15f), Vec3(460f, 380f, 460f), modelMat)
                s.setMat4("uModel", modelMat)
                drawLitObject(s, asteroidModels[0], asteroidMeshes[0], 0.45f)
            }

            // Section 8 (#373, #371, #379, #387, #396): Space Barnacles & Monuments / Guardian Pillars
            for (barn in sys.spaceBarnacles) {
                if (barn.harvested || barn.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS((barn.pos - smoothCamPos).toVec3(), Quat.IDENTITY, Vec3(42f, 65f, 42f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.25f, 1.35f, 0.85f)
                s.setFloat("uEmissive", 0.72f)
                drawLitObject(s, null, octaMesh, 0.65f)
            }
            for (mon in sys.monuments) {
                if (mon.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val mCol = when (mon.kind) {
                    SpaceEntityKind.GUARDIAN_PILLAR -> Vec3(0.35f, 1.30f, 1.25f)
                    SpaceEntityKind.ANCIENT_BATTLEFIELD -> Vec3(1.15f, 0.65f, 0.25f)
                    SpaceEntityKind.DATA_TRANSMITTER -> Vec3(0.85f, 0.45f, 1.35f)
                    SpaceEntityKind.PIONEER_SHRINE -> Vec3(1.25f, 1.05f, 0.45f)
                }
                Mat4.composeTRS((mon.pos - smoothCamPos).toVec3(), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.6f), Vec3(48f, 180f, 48f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", mCol)
                s.setFloat("uEmissive", 0.85f)
                drawLitObject(s, null, octaMesh, 0.8f)
            }

            // Section 8 (#382, #388, #389, #393): Core Pilgrims, Diplomats, Distress Traders & Named Aces
            for (env in sys.envoyShips) {
                if (!env.alive || env.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val eCol = when (env.kind) {
                    EnvoyKind.PILGRIM -> Vec3(1.25f, 0.92f, 0.25f)
                    EnvoyKind.DIPLOMAT -> Vec3(0.55f, 0.85f, 1.35f)
                    EnvoyKind.TRADER_DISTRESS -> Vec3(1.20f, 0.45f, 0.25f)
                    EnvoyKind.NAMED_ACE -> Vec3(0.35f, 1.25f, 0.75f)
                }
                Mat4.composeTRS((env.pos - smoothCamPos).toVec3(), env.orientation, Vec3(14f, 14f, 14f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", eCol)
                s.setFloat("uEmissive", 0.42f)
                val eModel = if (env.kind == EnvoyKind.TRADER_DISTRESS) cargoTugModel ?: vanguardModel else valkyrieModel ?: vanguardModel
                drawLitObject(s, eModel, vanguardMesh, 0.68f)
            }

            // Section 9 (#437): Giant automated trade haulers with cargo containers
            for (h in sys.giantHaulers) {
                if (!h.alive || h.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val hRel = (h.pos - smoothCamPos).toVec3()
                s.setFloat("uFlash", if (h.sabotaged) 0.6f else 0f)
                s.setFloat("uEmissive", 0.18f)
                s.setVec3("uTintColor", if (h.sabotaged) 1.35f else 0.85f, if (h.sabotaged) 0.35f else 0.92f, 1.05f)
                Mat4.composeTRS(hRel, Quat.fromAxisAngle(Vec3.UP, h.phase), Vec3(58f, 22f, 96f), modelMat)
                s.setMat4("uModel", modelMat)
                drawLitObject(s, cargoTugModel ?: titanModel, titanMesh ?: vanguardMesh, 0.8f)
                // Stacked cargo pods along the spine
                s.setVec3("uTintColor", h.cargoResource.colorR * 1.1f, h.cargoResource.colorG * 1.1f, h.cargoResource.colorB * 1.1f)
                for (pod in 0 until 4) {
                    val podOff = hRel + Vec3(0f, 26f, (pod - 1.5f) * 34f)
                    Mat4.composeTRS(podOff, Quat.fromAxisAngle(Vec3.UP, h.phase), Vec3(26f, 18f, 24f), modelMat)
                    s.setMat4("uModel", modelMat)
                    drawLitObject(s, null, unitBoxMesh, 0.55f)
                }
            }

            // Section 9 (#444): Stranded ships awaiting fuel in open space
            for (job in sys.refuelJobs) {
                if (job.rescued || job.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val jRel = (job.pos - smoothCamPos).toVec3()
                val blink = 0.45f + 0.55f * abs(sin(engine.totalTime * 2.1f))
                s.setFloat("uFlash", blink * 0.8f)
                s.setFloat("uEmissive", 0.35f + blink * 0.35f)
                s.setVec3("uTintColor", 1.25f, 0.55f, 0.25f)
                Mat4.composeTRS(jRel, Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.12f), Vec3(16f, 16f, 22f), modelMat)
                s.setMat4("uModel", modelMat)
                drawLitObject(s, cargoTugModel ?: vanguardModel, vanguardMesh, 0.72f)
            }

            // Homing 3D Torpedo Missiles (Kenney Rocket-A for agile fighters, Heavy Rocket-B for heavy ships & enemies)
            val playerUsesHeavyTorpedo = when (player.hullType) {
                ShipHullType.TITAN, ShipHullType.CHALLENGER, ShipHullType.OMEN, ShipHullType.SAUCER, ShipHullType.ZENITH -> true
                else -> false
            }
            if (missileModel != null || missileHeavyModel != null) {
                s.setFloat("uFlash", 0f)
                s.setFloat("uEmissive", 0.35f)
                s.setVec3("uTintColor", 1.0f, 0.92f, 0.84f)
                for (proj in engine.projectiles) {
                    if (!proj.isMissile) continue
                    if (proj.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                    val q = Quat.lookRotation(proj.vel.normalized().toVec3(), Vec3.UP)
                    val chosenMissile = if ((!proj.isPlayer || playerUsesHeavyTorpedo) && missileHeavyModel != null) {
                        missileHeavyModel
                    } else {
                        missileModel ?: missileHeavyModel
                    }
                    Mat4.composeTRS(
                        (proj.pos - smoothCamPos).toVec3(),
                        q,
                        Vec3(8.5f, 8.5f, 19.0f),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    drawLitObject(s, chosenMissile, unitBoxMesh, 0.72f)
                }
            }

            // Floating 3D Supply Loot Crates & Glowing Plasma Spheres
            s.setFloat("uFlash", 0f)
            s.setFloat("uEmissive", 0.40f)
            for (pod in engine.lootPods) {
                if (pod.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val res = pod.resourceType
                if (res != null) {
                    s.setVec3(
                        "uTintColor",
                        0.45f + res.colorR * 0.65f,
                        0.45f + res.colorG * 0.65f,
                        0.45f + res.colorB * 0.65f
                    )
                } else {
                    s.setVec3("uTintColor", 1.05f, 0.92f, 0.45f)
                }
                val isEnergyOrb = res == null ||
                    res == ResourceType.DARK_MATTER ||
                    res == ResourceType.ALIEN_RELICS ||
                    res == ResourceType.PLASMA_CRYSTAL
                val lootModel = if (isEnergyOrb && lootSphereModel != null) lootSphereModel else lootCrateModel
                Mat4.composeTRS(
                    (pod.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.4f, 1f, 0.2f), pod.spinAngle),
                    Vec3(22f, 22f, 22f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                drawLitObject(s, lootModel, octaMesh, 0.55f)
            }

            // Section 2 (#83): Persistent Rotating Shipwreck Debris Chunks
            s.setFloat("uFlash", 0f)
            s.setFloat("uEmissive", 0.14f)
            for ((dIdx, deb) in engine.debrisChunks.withIndex()) {
                if (deb.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                s.setVec3("uTintColor", deb.colorTint.x, deb.colorTint.y, deb.colorTint.z)
                Mat4.composeTRS(
                    (deb.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(deb.rotAxis, deb.rotAngle),
                    Vec3(deb.scaleMeters, deb.scaleMeters, deb.scaleMeters),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                drawLitObject(s, wreckModels[dIdx % 9] ?: asteroidModels[dIdx % 9], unitBoxMesh, 0.42f)
            }

            // Section 14 (#677, #685, #665): historic relics, generation ships & black boxes.
            for (relic in sys.historicRelics) {
                if (relic.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val relicScale = if (relic.yearLaunched >= 2100) 900f else 320f
                Mat4.composeTRS(
                    (relic.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.3f, 1f, 0.1f), engine.totalTime * 0.08f),
                    Vec3(relicScale, relicScale, relicScale),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                if (relic.donatedToMuseum) s.setVec3("uTintColor", 0.75f, 0.95f, 0.85f)
                else s.setVec3("uTintColor", 0.95f, 0.92f, 0.78f)
                s.setFloat("uEmissive", if (relic.scanned) 0.42f else 0.14f)
                drawLitObject(s, stationModels[(abs(relic.id.hashCode()) % 7)], stationMesh, 0.5f)
            }
            // (#665) Black boxes blinking in the wreckage.
            for (box in sys.blackBoxLogs) {
                if (box.recovered || box.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val blink = 0.3f + 0.7f * abs(sin(engine.totalTime * 4.4f))
                Mat4.composeTRS(
                    (box.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(160f, 160f, 160f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 1.2f, 0.55f, 0.35f)
                s.setFloat("uEmissive", blink)
                drawLitObject(s, null, octaMesh, 0.8f)
            }
            // (#664) Story encounters show as pulsing distress beacons.
            for (enc in sys.storyEncounters) {
                if (enc.resolved || enc.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val pulse = 0.25f + 0.45f * abs(sin(engine.totalTime * 2.1f))
                Mat4.composeTRS(
                    (enc.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(420f, 420f, 420f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 1.05f, 0.92f, 0.35f)
                s.setFloat("uEmissive", pulse)
                drawLitObject(s, null, octaMesh, 0.6f)
            }
            s.setFloat("uEmissive", 0.04f)

            // Section 13 (#601-#650): living civilian traffic, wake clouds & ghost contacts.
            for (tv in sys.trafficVessels) {
                if (tv.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val tScale = when (tv.role) {
                    CivilianVesselRole.HEAVY_FREIGHTER -> 420f
                    CivilianVesselRole.LUXURY_CRUISER -> 460f
                    CivilianVesselRole.MILITARY_CONVOY -> 440f
                    CivilianVesselRole.GHOST_DRONE -> 300f
                    CivilianVesselRole.ALIEN_SCOUT -> 260f
                    else -> 190f
                }
                Mat4.composeTRS(
                    (tv.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, tv.phase),
                    Vec3(tScale, tScale, tScale),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                val c = tv.factionColor
                when {
                    tv.hostileToPlayer -> s.setVec3("uTintColor", 1.15f, 0.42f, 0.38f)
                    tv.role == CivilianVesselRole.SYSTEM_AUTHORITY -> s.setVec3("uTintColor", 0.55f, 0.85f, 1.25f)
                    else -> s.setVec3("uTintColor", c.r * 0.8f + 0.25f, c.g * 0.8f + 0.25f, c.b * 0.8f + 0.25f)
                }
                s.setFloat("uEmissive", if (tv.scannedByPlayer) 0.32f else 0.16f)
                drawLitObject(s, stationModels[(abs(tv.id.hashCode()) % 7)], stationMesh, 0.55f)
                // (#607) Maintenance shuttles show welding spark glints.
                if (tv.role == CivilianVesselRole.MAINTENANCE_SHUTTLE && (engine.totalTime * 2f).toInt() % 3 == 0) {
                    s.setVec3("uTintColor", 0.8f, 1.2f, 1.4f)
                    s.setFloat("uEmissive", 0.85f)
                }
            }
            // (#618) FSD wake clouds expand and fade.
            for (wake in sys.wakeClouds) {
                if (wake.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val fade = (wake.lifeSeconds / 42f).coerceIn(0.05f, 1f)
                val size = 620f * (1.6f - fade)
                Mat4.composeTRS(
                    (wake.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(size, size, size),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                if (wake.isHighWake) s.setVec3("uTintColor", 0.72f, 0.42f, 1.25f) else s.setVec3("uTintColor", 0.35f, 0.85f, 1.2f)
                s.setFloat("uEmissive", 0.30f * fade + 0.08f)
                drawLitObject(s, null, warpGateMesh, 0.2f)
            }
            // (#637, #628, #638) Ghost contacts flicker on sensors.
            for (ghost in sys.ghostContacts) {
                if (ghost.vanished || ghost.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val flick = 0.25f + 0.55f * abs(sin(engine.totalTime * 5.2f))
                Mat4.composeTRS(
                    (ghost.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.2f, 1f, 0.1f), engine.totalTime * 0.4f),
                    Vec3(240f, 240f, 240f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                when (ghost.ghostKind) {
                    "ALIEN" -> s.setVec3("uTintColor", 0.55f, 1.25f, 1.0f)
                    "STEALTH" -> s.setVec3("uTintColor", 0.62f, 0.62f, 0.72f)
                    else -> s.setVec3("uTintColor", 1.1f, 0.95f, 0.55f)
                }
                s.setFloat("uEmissive", flick * 0.8f)
                drawLitObject(s, null, octaMesh, 0.8f)
            }
            // (#611) Incident flares light up skirmish sites.
            for (inc in sys.trafficIncidents) {
                if (inc.resolved || inc.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val flare = 0.35f + 0.6f * abs(sin(engine.totalTime * 6.5f))
                Mat4.composeTRS(
                    (inc.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(900f, 900f, 900f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 1.3f, 0.72f, 0.35f)
                s.setFloat("uEmissive", flare)
                drawLitObject(s, null, octaMesh, 0.7f)
            }
            s.setFloat("uEmissive", 0.04f)

            // Section 12 (#551, #559, #560, #561, #563, #565, #567, #569, #580, #595):
            // living megastructures — rings, elevators, dish arrays, mirror wings, hulks.
            for (mega in sys.megastructures) {
                if (mega.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val scale = when (mega.kind) {
                    MegastructureKind.ORBITAL_RING, MegastructureKind.RINGWORLD -> (mega.radiusMeters * 0.05).toFloat().coerceIn(600f, 60_000f)
                    MegastructureKind.SPACE_ELEVATOR -> 900f
                    else -> 700f
                }
                Mat4.composeTRS(
                    (mega.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.02f),
                    Vec3(scale, scale * if (mega.kind == MegastructureKind.RINGWORLD) 0.06f else 0.35f, scale),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                when (mega.kind) {
                    MegastructureKind.RINGWORLD -> {
                        s.setVec3("uTintColor", 0.72f, 0.86f, 1.18f)
                        s.setFloat("uEmissive", 0.30f)
                    }
                    MegastructureKind.ORBITAL_RING -> {
                        s.setVec3("uTintColor", 0.92f, 0.94f, 0.72f)
                        s.setFloat("uEmissive", 0.18f)
                    }
                    MegastructureKind.CATHEDRAL_HULK -> {
                        s.setVec3("uTintColor", 0.42f, 0.38f, 0.52f)
                        s.setFloat("uEmissive", 0.05f)
                    }
                    else -> {
                        s.setVec3("uTintColor", 0.88f, 0.92f, 1.0f)
                        s.setFloat("uEmissive", 0.22f)
                    }
                }
                val megaIdx = abs(mega.id.hashCode() + sys.seed.toInt()) % 7
                drawLitObject(s, stationModels[megaIdx], stationMesh, 0.4f)
            }

            // (#595) Split derelicts & capital-ship graveyards with flickering emergency lights.
            for (grave in sys.graveyards) {
                if (grave.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val flicker = if (grave.emergencyLightsOn) 0.08f + 0.10f * abs(sin(engine.totalTime * 1.7f)) else 0.02f
                val gR = (grave.radiusMeters * 0.35).toFloat().coerceIn(300f, 8_000f)
                for (half in 0..1) {
                    if (grave.isSplitStation && half == 1 && grave.salvageProgressPct > 60f) continue
                    val offset = if (grave.isSplitStation) Vec3d(half * grave.radiusMeters * 0.9, half * 60.0, 0.0) else Vec3d(half * gR * 1.6, 0.0, 0.0)
                    Mat4.composeTRS(
                        (grave.pos + offset - smoothCamPos).toVec3(),
                        Quat.fromAxisAngle(Vec3(0.3f, 0.9f, 0.2f), engine.totalTime * 0.03f + half),
                        Vec3(gR, gR * 0.8f, gR),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", 0.56f, 0.52f, 0.58f)
                    s.setFloat("uEmissive", flicker)
                    val wreckIdx = abs(grave.id.hashCode() + half * 3) % 9
                    drawLitObject(s, wreckModels[wreckIdx], wreckMesh, 0.5f)
                }
            }

            // (#572) Cargo arms shuttling between station wings.
            for (arm in sys.cargoArms) {
                if (arm.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val armLen = (arm.spanMeters * 0.5).toFloat()
                Mat4.composeTRS(
                    (arm.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, arm.travelFraction * 6.28f),
                    Vec3(armLen, 40f, 40f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.86f, 0.88f, 0.94f)
                s.setFloat("uEmissive", 0.12f)
                drawLitObject(s, null, unitBoxMesh, 0.3f)
            }

            // (#570) Approach corridor beacons blinking toward the mail slot.
            for (b in sys.approachBeacons) {
                if (b.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val pulse = 0.5f + 0.5f * sin(engine.totalTime * 3f + b.pulsePhase)
                Mat4.composeTRS(
                    (b.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(260f, 260f, 260f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.35f, 1.05f, 0.55f)
                s.setFloat("uEmissive", 0.35f + pulse * 0.5f)
                drawLitObject(s, null, octaMesh, 0.9f)
            }

            // (#580) Solar mirror wings glinting with welding arcs.
            for (wing in sys.solarMirrorWings) {
                if (wing.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val span = (wing.spanMeters * 0.5).toFloat()
                Mat4.composeTRS(
                    (wing.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.2f, 0.6f, 0.8f), engine.totalTime * 0.05f),
                    Vec3(span, 60f, span * 0.35f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                val glint = 0.25f + (wing.weldingGlintPct / 100f) * 0.55f
                s.setVec3("uTintColor", 1.05f, 1.0f, 0.72f)
                s.setFloat("uEmissive", if (wing.lampsLit) glint else 0.06f)
                drawLitObject(s, null, unitBoxMesh, 0.25f)
            }

            // (#567) Giant radio dish arrays on long truss arms.
            for (arr in sys.radioArrays) {
                if (arr.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val armLen = (arr.armLengthMeters * 0.5).toFloat()
                Mat4.composeTRS(
                    (arr.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.1f, 1f, 0.2f), engine.totalTime * 0.01f),
                    Vec3(armLen, 90f, 90f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.82f, 0.9f, 1.1f)
                s.setFloat("uEmissive", if (arr.listening) 0.30f else 0.08f)
                drawLitObject(s, stationModels[3] ?: wreckModels[4], stationMesh, 0.45f)
            }

            // (#569) Floating fuel depots & (#563/#590) containment facilities glowing.
            for (depot in sys.fuelDepots) {
                if (depot.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (depot.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.1f),
                    Vec3(520f, 520f, 520f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.98f, 0.78f, 0.42f)
                s.setFloat("uEmissive", 0.20f)
                drawLitObject(s, stationModels[2] ?: wreckModels[5], stationMesh, 0.5f)
            }
            for (fac in sys.containmentFacilities) {
                if (fac.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val r = 1_400f
                Mat4.composeTRS(
                    (fac.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.4f, 0.7f, 0.1f), engine.totalTime * 0.15f),
                    Vec3(r, r, r),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                if (fac.isAntimatter) s.setVec3("uTintColor", 1.15f, 0.55f, 0.95f) else s.setVec3("uTintColor", 0.55f, 0.95f, 1.2f)
                s.setFloat("uEmissive", if (fac.breached) 0.15f else 0.52f + 0.12f * sin(engine.totalTime * 4f))
                drawLitObject(s, stationModels[5] ?: wreckModels[6], stationMesh, 0.6f)
            }

            // (#583) Accelerator rings: glowing torus gates.
            for (ring in sys.hyperlaneRings) {
                if (ring.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (ring.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.3f),
                    Vec3(1_800f, 1_800f, 320f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.45f, 0.95f, 1.25f)
                s.setFloat("uEmissive", if (ring.cooldown > 0f) 0.12f else 0.58f)
                drawLitObject(s, warpGateRingModel ?: warpGateModel, warpGateMesh, 0.7f)
            }
            s.setFloat("uEmissive", 0.04f)

            // Section 11 (#502, #533): Science survey probes & derelict observatory hulks.
            for (sp in player.surveyProbes) {
                val body = sys.planets.firstOrNull { it.id == sp.targetId }
                val anchor = body?.pos ?: sys.planets.firstOrNull()?.pos ?: Vec3d.ZERO
                val orbitPos = anchor + Vec3d(
                    body?.radiusMeters?.times(1.35) ?: 90_000.0,
                    0.0,
                    0.0
                )
                if (orbitPos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (orbitPos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.7f),
                    Vec3(9f, 9f, 9f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                if (sp.isSuicideDive) s.setVec3("uTintColor", 1.20f, 0.55f, 0.42f) else s.setVec3("uTintColor", 0.50f, 0.75f, 1.25f)
                s.setFloat("uEmissive", 0.55f)
                drawLitObject(s, wingmanModel ?: wreckModels[2], octaMesh, 0.8f)
            }
            for (obs in sys.observatoryArchives) {
                if (obs.recovered) continue
                if (obs.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val obR = 260f
                Mat4.composeTRS(
                    (obs.pos - smoothCamPos).toVec3(),
                    Quat.fromAxisAngle(Vec3(0.2f, 0.7f, 0.4f), engine.totalTime * 0.06f),
                    Vec3(obR, obR * 0.4f, obR),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.72f, 0.86f, 1.05f)
                s.setFloat("uEmissive", 0.10f + 0.06f * sin(engine.totalTime * 2f))
                drawLitObject(s, stationModels[1] ?: wreckModels[3], stationMesh, 0.5f)
            }

            // Section 2 (#99): Deployed Staging Reconnaissance Probes
            s.setFloat("uEmissive", 0.36f)
            s.setVec3("uTintColor", 0.55f, 0.98f, 1.08f)
            for (pr in engine.deployedProbes) {
                if (pr.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS(
                    (pr.pos - smoothCamPos).toVec3(),
                    pr.orientation,
                    Vec3(5.5f, 5.5f, 5.5f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                drawLitObject(s, wingmanModel ?: wreckModels[1], octaMesh, 0.75f)
            }

            // Section 6 (#293): Personal Mobile Fleet Carrier Battleship
            if (player.fleetCarrierOwned) {
                val fcPos = engine.fleetCarrierPos
                if (fcPos.distanceSqTo(smoothCamPos) <= localDrawMaxSq) {
                    Mat4.composeTRS(
                        (fcPos - smoothCamPos).toVec3(),
                        Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.04f),
                        Vec3(125f, 125f, 220f),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", 0.90f, 0.96f, 1.05f)
                    s.setFloat("uEmissive", 0.24f)
                    drawLitObject(s, titanModel ?: stationModels[0], titanMesh, 0.72f)
                }
            }

            // Section 6 (#264): Hangar Launched Ship Fighter Drone
            if (engine.fighterDrone.active && engine.fighterDrone.pos.distanceSqTo(smoothCamPos) <= localDrawMaxSq) {
                Mat4.composeTRS(
                    (engine.fighterDrone.pos - smoothCamPos).toVec3(),
                    engine.fighterDrone.orientation,
                    Vec3(4.8f, 4.8f, 4.8f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.55f, 1.05f, 0.85f)
                s.setFloat("uEmissive", 0.28f)
                drawLitObject(s, racerModel ?: vanguardModel, vanguardMesh, 0.72f)
            }

            // Player Starships (12 Real CC0 Starfighters, Freighters & Cruisers) + Paint Jobs & Wear (#260, #261, #291)
            val hullWear = (1f - (player.hull / player.maxHull()).coerceIn(0f, 1f))
            val cloakAmt = if (player.cloakTimer > 0f) 0.86f else 0f
            if (engine.cameraMode != CameraMode.COCKPIT && !player.inShipInterior) {
                s.setVec3("uTintColor", player.paintJob.r, player.paintJob.g, player.paintJob.b)
                s.setFloat("uFlash", player.hitFlash)
                s.setFloat("uEmissive", 0.20f)
                s.setFloat("uWearFactor", hullWear)
                s.setFloat("uCloakFactor", cloakAmt)
                if (cloakAmt > 0.05f) {
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                }
                Mat4.composeTRS(
                    (player.pos - smoothCamPos).toVec3(),
                    player.orientation,
                    Vec3(7.5f, 7.5f, 7.5f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                val (shipModel, shipFallback) = selectPlayerModel(player.hullType)
                drawLitObject(s, shipModel, shipFallback, 0.68f)
                if (cloakAmt > 0.05f) {
                    GLES30.glDisable(GLES30.GL_BLEND)
                }
                s.setFloat("uWearFactor", 0f)
                s.setFloat("uCloakFactor", 0f)
            } else if (player.inShipInterior) {
                // Section 6 (#252): Walkable 3D Ship Interior Rooms (Bridge / Corridor / Reactor Core)
                val rightD = player.orientation.rightDouble()
                for (rIdx in 0..2) {
                    val zCenter = -rIdx * 14.0
                    val roomOrigin = player.pos + shipFwdD * zCenter
                    val rPos = (roomOrigin - smoothCamPos).toVec3()
                    // Floor + Ceiling Ribs
                    Mat4.composeTRS(rPos + (shipUpD * -1.4).toVec3(), player.orientation, Vec3(7.5f, 0.4f, 13.2f), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", 0.30f, 0.36f, 0.44f)
                    s.setFloat("uEmissive", 0.10f)
                    drawLitObject(s, null, unitBoxMesh, 0.35f)
                    Mat4.composeTRS(rPos + (shipUpD * 3.8).toVec3(), player.orientation, Vec3(7.5f, 0.35f, 13.2f), modelMat)
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", 0.22f, 0.26f, 0.34f)
                    drawLitObject(s, null, unitBoxMesh, 0.35f)
                    // Side Bulkheads
                    for (side in listOf(-1.0, 1.0)) {
                        Mat4.composeTRS(
                            rPos + (rightD * (side * 3.7)).toVec3() + (shipUpD * 1.2).toVec3(),
                            player.orientation,
                            Vec3(0.45f, 5.2f, 13.2f),
                            modelMat
                        )
                        s.setMat4("uModel", modelMat)
                        s.setVec3("uTintColor", 0.36f, 0.44f, 0.54f)
                        drawLitObject(s, null, unitBoxMesh, 0.45f)
                    }
                    // Room-specific interactive machinery
                    when (rIdx) {
                        0 -> {
                            // Bridge Holo Desk & Captain Console
                            Mat4.composeTRS(rPos + (shipFwdD * 3.8).toVec3(), player.orientation, Vec3(2.8f, 1.2f, 1.0f), modelMat)
                            s.setMat4("uModel", modelMat)
                            s.setVec3("uTintColor", 0.16f, 0.85f, 1.0f)
                            s.setFloat("uEmissive", 0.65f)
                            drawLitObject(s, null, unitBoxMesh, 0.7f)
                        }
                        1 -> {
                            // Armory / Weapon Racks
                            for (side in listOf(-1.0, 1.0)) {
                                Mat4.composeTRS(rPos + (rightD * (side * 2.5)).toVec3() + (shipUpD * 0.5).toVec3(), player.orientation, Vec3(0.8f, 2.2f, 5.5f), modelMat)
                                s.setMat4("uModel", modelMat)
                                s.setVec3("uTintColor", 0.85f, 0.45f, 0.22f)
                                s.setFloat("uEmissive", 0.35f)
                                drawLitObject(s, null, unitBoxMesh, 0.6f)
                            }
                        }
                        else -> {
                            // Fusion Reactor Core Bay
                            Mat4.composeTRS(rPos + (shipUpD * 1.0).toVec3(), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 1.8f), Vec3(2.2f, 2.2f, 2.2f), modelMat)
                            s.setMat4("uModel", modelMat)
                            val coreCol = if (player.reactorOverclock) Vec3(1.0f, 0.35f, 0.18f) else Vec3(0.25f, 0.92f, 1.0f)
                            s.setVec3("uTintColor", coreCol)
                            s.setFloat("uEmissive", 0.95f)
                            drawLitObject(s, null, octaMesh, 0.85f)
                        }
                    }
                }
            } else {
                // Section 6 (#253, #267): Interactive 3D Cockpit Frame & Weapon Mounts
                val rightD = player.orientation.rightDouble()
                val cockpitOrigin = (player.pos + shipFwdD * 9.5 + shipUpD * 1.9 - smoothCamPos).toVec3()
                s.setFloat("uWearFactor", hullWear * 0.6f)
                // Dashboard Console & 3D Holographic Sub-System MFD
                Mat4.composeTRS(cockpitOrigin + (shipFwdD * 1.4 - shipUpD * 0.65).toVec3(), player.orientation, Vec3(2.8f, 0.55f, 0.9f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.14f, 0.20f, 0.28f)
                s.setFloat("uEmissive", 0.22f)
                drawLitObject(s, null, unitBoxMesh, 0.5f)

                // Canopy Struts Left/Right
                for (side in listOf(-1.0, 1.0)) {
                    Mat4.composeTRS(
                        cockpitOrigin + (rightD * (side * 1.55) + shipFwdD * 1.1 + shipUpD * 0.6).toVec3(),
                        player.orientation,
                        Vec3(0.14f, 1.85f, 2.8f),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    s.setVec3("uTintColor", 0.24f, 0.28f, 0.34f)
                    s.setFloat("uEmissive", 0.08f)
                    drawLitObject(s, null, unitBoxMesh, 0.4f)

                    // Section 6 (#289): Visible Weapon Hardpoints flanking Cockpit
                    Mat4.composeTRS(
                        cockpitOrigin + (rightD * (side * 2.8) + shipFwdD * 2.4 - shipUpD * 0.9).toVec3(),
                        player.orientation,
                        Vec3(0.55f, 0.45f, 2.6f),
                        modelMat
                    )
                    s.setMat4("uModel", modelMat)
                    val wepTint = if (player.fireGroup == FireGroup.GROUP_1) Vec3(0.42f, 0.85f, 1.0f) else Vec3(1.0f, 0.52f, 0.24f)
                    s.setVec3("uTintColor", wepTint)
                    s.setFloat("uEmissive", 0.35f)
                    drawLitObject(s, null, unitBoxMesh, 0.65f)
                }
                s.setFloat("uWearFactor", 0f)
            }
        }

        // -----------------------------------------------------------------
        // PASS 4: NEAR ADDITIVE & SHIELD FX
        // -----------------------------------------------------------------
        fxShader?.let { fx ->
            fx.use()
            fx.setMat4("uViewProj", viewProjNearMat)
            fx.setFloat("uTime", engine.totalTime)
            fx.setInt("uRingGap", 0)

            GLES30.glDepthMask(false)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glDisable(GLES30.GL_CULL_FACE)

            if (engine.cameraMode != CameraMode.COCKPIT && (
                    (player.shield > 0f && (player.hitFlash > 0.05f || engine.boostHeld || player.supercruiseActive)) ||
                    player.aerobrakingActive
                )
            ) {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                Mat4.composeTRS(
                    (player.pos - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(32f, 22f, 34f),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                if (player.aerobrakingActive) {
                    fx.setVec4("uFxColor", 1.0f, 0.45f, 0.14f, 0.72f)
                } else {
                    fx.setVec4("uFxColor", 0.22f, 0.85f, 1.0f, (0.35f + player.hitFlash * 0.5f).coerceAtMost(0.9f))
                }
                sphereMesh?.draw()
            }

            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)

            // Section 2 (#54): 3D Predicted Keplerian Orbit Trajectory Line (Far/Near Scaled)
            val orbitPts = player.orbitPrediction?.trajectoryPoints
            if (orbitPts != null && orbitPts.size >= 2) {
                fx.setInt("uFxMode", 0)
                val segColor = if (player.orbitPrediction?.isBound == true) {
                    Vec3(0.24f, 0.92f, 1.0f)
                } else {
                    Vec3(1.0f, 0.65f, 0.25f)
                }
                for (i in 0 until orbitPts.size - 1) {
                    val pA = orbitPts[i] - smoothCamPos
                    val pB = orbitPts[i + 1] - smoothCamPos
                    val dA = pA.length().coerceAtLeast(10.0)
                    val dB = pB.length().coerceAtLeast(10.0)
                    // Clamp visual trajectory points within near frustum so lines stay crisp around ship and ahead
                    val visA = if (dA > 180_000.0) (pA / dA) * 180_000.0 else pA
                    val visB = if (dB > 180_000.0) (pB / dB) * 180_000.0 else pB
                    val diff = visB - visA
                    val segLen = diff.length()
                    if (segLen > 12.0) {
                        val mid = (visA + visB) * 0.5
                        val qSeg = Quat.lookRotation((diff / segLen).toVec3(), Vec3.UP)
                        val thickness = (segLen.toFloat() * 0.008f).coerceIn(1.8f, 35f)
                        Mat4.composeTRS(mid.toVec3(), qSeg, Vec3(thickness, thickness, segLen.toFloat()), modelMat)
                        fx.setMat4("uModel", modelMat)
                        fx.setVec4("uFxColor", segColor.x, segColor.y, segColor.z, 0.42f * (1f - i.toFloat() / orbitPts.size))
                        unitBoxMesh?.draw()
                    }
                }
            }

            // Section 2 (#81, #82): Nuclear / Reactor Shockwave Expanding Rings
            for (sw in engine.shockwaves) {
                if (sw.origin.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val swR = sw.radiusMeters.toFloat().coerceAtLeast(10f)
                val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
                Mat4.composeTRS(
                    (sw.origin - smoothCamPos).toVec3(),
                    Quat.IDENTITY,
                    Vec3(swR, 1f, swR),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 4)
                fx.setVec4("uFxColor", sw.color.x, sw.color.y, sw.color.z, alpha * 0.88f)
                ringMesh?.draw()
            }

            fx.setInt("uFxMode", 1)
            for (wg in sys.warpGates) {
                if (wg.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val qPortal = if (warpGateModel != null) {
                    Quat.fromAxisAngle(Vec3.UP, wg.spinAngle * 0.35f) * Quat.fromAxisAngle(Vec3.RIGHT, 1.5708f)
                } else {
                    Quat.fromAxisAngle(Vec3.RIGHT, 1.5708f)
                }
                Mat4.composeTRS(
                    (wg.pos - smoothCamPos).toVec3(),
                    qPortal,
                    Vec3(1050f, 120f, 1050f),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", wg.glowColor.x, wg.glowColor.y, wg.glowColor.z, 0.65f)
                sphereMesh?.draw()
            }

            // Close-Range Natural Wormhole Gravitational Vortexes
            for (wh in sys.wormholes) {
                if (wh.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val qWh = Quat.fromAxisAngle(Vec3(0.25f, 1f, 0.1f), engine.totalTime * 0.5f)
                Mat4.composeTRS(
                    (wh.pos - smoothCamPos).toVec3(),
                    qWh,
                    Vec3(2_200f, 120f, 2_200f),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 4)
                fx.setVec4("uFxColor", wh.color.x, wh.color.y, wh.color.z, 0.92f)
                ringMesh?.draw()
            }

            // Close-Range Active Comet Glowing Coma & Ion Jet
            for (c in sys.comets) {
                if (c.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val cPosRel = (c.pos - smoothCamPos).toVec3()
                val awaySun = (c.pos - sys.sunPos).normalized().toVec3()
                val comaR = c.nucleusRadiusMeters.toFloat() * 1.9f
                Mat4.composeTRS(cPosRel, Quat.IDENTITY, Vec3(comaR, comaR, comaR), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                fx.setVec4("uFxColor", 0.55f, 0.92f, 1.0f, 0.72f)
                sphereMesh?.draw()

                val qIon = Quat.lookRotation(awaySun, Vec3.UP)
                Mat4.composeTRS(cPosRel + awaySun * 18_000f, qIon, Vec3(950f, 950f, 36_000f), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 0)
                fx.setVec4("uFxColor", 0.30f, 0.80f, 1.0f, 0.48f)
                unitBoxMesh?.draw()
            }

            // Ambient Meteor Streaks flashing across local orbital space
            fx.setInt("uFxMode", 0)
            for (streak in engine.meteorStreaks) {
                val sDistSq = streak.pos.distanceSqTo(smoothCamPos)
                if (sDistSq > localDrawMaxSq) continue
                val alpha = (streak.life / streak.maxLife).coerceIn(0f, 1f)
                val qM = Quat.lookRotation(streak.vel.normalized().toVec3(), Vec3.UP)
                Mat4.composeTRS(
                    (streak.pos - smoothCamPos).toVec3(),
                    qM,
                    Vec3(6.5f, 6.5f, streak.lengthMeters),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", streak.color.x * 1.5f, streak.color.y * 1.5f, streak.color.z * 1.5f, alpha * 0.90f)
                unitBoxMesh?.draw()
            }

            fx.setInt("uFxMode", 0)
            for (proj in engine.projectiles) {
                if (proj.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val dirD = proj.vel.normalized()
                val dir = dirD.toVec3()
                val q = Quat.lookRotation(dir, Vec3.UP)
                if (proj.isMissile && (missileModel != null || missileHeavyModel != null)) {
                    // Glowing rocket exhaust trail behind the 3D torpedo model
                    Mat4.composeTRS(
                        (proj.pos - dirD * 22.0 - smoothCamPos).toVec3(),
                        q,
                        Vec3(3.6f, 3.6f, 22f),
                        modelMat
                    )
                } else {
                    val sx = when {
                        proj.isTorpedo -> 9.0f
                        proj.isEmp -> 7.5f
                        proj.isMissile -> 5.5f
                        else -> 3.0f
                    }
                    val sz = when {
                        proj.isTorpedo -> 36f
                        proj.isMissile -> 28f
                        else -> 58f
                    }
                    Mat4.composeTRS(
                        (proj.pos - smoothCamPos).toVec3(),
                        q,
                        Vec3(sx, sx, sz),
                        modelMat
                    )
                }
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", proj.color.x * 1.4f, proj.color.y * 1.4f, proj.color.z * 1.4f, 0.95f)
                unitBoxMesh?.draw()
            }

            // Section 7 (#310, #320, #339): Space Mines, Gravity Bombs & High-Wake FSD Anomalies
            for (hz in engine.deployedHazards) {
                if (hz.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val hPos = (hz.pos - smoothCamPos).toVec3()
                if (hz.isGravityBomb) {
                    val gRad = 65f + 12f * sin(engine.totalTime * 5f)
                    Mat4.composeTRS(hPos, Quat.IDENTITY, Vec3(gRad, gRad, gRad), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", 0.55f, 0.25f, 1.0f, 0.45f)
                    sphereMesh?.draw()
                } else {
                    val mPulse = 0.65f + 0.35f * sin(engine.totalTime * 9f)
                    Mat4.composeTRS(hPos, Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 2.5f), Vec3(16f, 16f, 16f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", 1.0f, 0.25f, 0.15f, 0.90f * mPulse)
                    sphereMesh?.draw()
                }
            }
            for (wk in engine.highWakes) {
                if (wk.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                Mat4.composeTRS((wk.pos - smoothCamPos).toVec3(), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 1.4f), Vec3(95f, 1f, 95f), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 4)
                fx.setVec4("uFxColor", 0.72f, 0.35f, 1.0f, 0.85f)
                ringMesh?.draw()
            }
            fx.setInt("uFxMode", 0)

            val beamTarget = engine.miningBeamTarget
            if (beamTarget != null) {
                val start = player.pos + shipFwdD * 14.0
                val diff = beamTarget - start
                val fullLen = diff.length()
                if (fullLen > 1.0) {
                    val clampedLen = fullLen.coerceAtMost(35_000.0)
                    val beamDir = diff / fullLen
                    val end = start + beamDir * clampedLen
                    val mid = (start + end) * 0.5
                    val q = Quat.lookRotation(beamDir.toVec3(), Vec3.UP)
                    val pulse = 3.2f + 1.4f * sin(engine.totalTime * 28f)
                    Mat4.composeTRS(
                        (mid - smoothCamPos).toVec3(),
                        q,
                        Vec3(pulse, pulse, clampedLen.toFloat()),
                        modelMat
                    )
                    fx.setMat4("uModel", modelMat)
                    fx.setVec4("uFxColor", 0.25f, 0.95f, 1.0f, 0.85f)
                    unitBoxMesh?.draw()
                }
            }

            val playerRelCam = (player.pos - smoothCamPos).toVec3()
            for (p in engine.particles.particles) {
                if (!p.active) continue
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val q = if (p.streakLength > 1.5f) {
                    Quat.lookRotation(p.vel.normalized(), Vec3.UP)
                } else {
                    Quat.IDENTITY
                }
                Mat4.composeTRS(
                    playerRelCam + p.pos,
                    q,
                    Vec3(p.size * 4f, p.size * 4f, p.size * 4f * p.streakLength),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", p.r, p.g, p.b, alpha * 0.9f)
                unitBoxMesh?.draw()
            }
            // Section 15 (#713-#750): shockwaves, shield ripples, arcs, grids,
            // heat haze, hyperspace tunnel, lensing, debris field & decals.
            drawSection15Effects(fx, player, smoothCamPos, localDrawMaxSq, dt)
            if (engine.cameraMode == CameraMode.COCKPIT) drawCockpitGlassOverlay(player)

            // Section 6 (#256, #257): Chaff Radar Clouds & Thermal Flare Decoys
            for (dec in engine.decoys) {
                if (dec.pos.distanceSqTo(smoothCamPos) > localDrawMaxSq) continue
                val dAlpha = (dec.life / 6.0f).coerceIn(0f, 1f)
                val sz = if (dec.isFlare) 9.5f else 18.0f
                Mat4.composeTRS((dec.pos - smoothCamPos).toVec3(), Quat.IDENTITY, Vec3(sz, sz, sz), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                if (dec.isFlare) {
                    fx.setVec4("uFxColor", 1.0f, 0.72f, 0.25f, dAlpha * 0.92f)
                } else {
                    fx.setVec4("uFxColor", 0.55f, 0.85f, 1.0f, dAlpha * 0.65f)
                }
                sphereMesh?.draw()
            }

            // Section 6 (#276, #295): Wingtip Strobe & Distress Beacon Flashers
            val strobePulse = if (sin(engine.totalTime * 11f) > 0.6f) 1.0f else 0.15f
            if (engine.cameraMode != CameraMode.COCKPIT && !player.inShipInterior) {
                val rightD = player.orientation.rightDouble()
                for (side in listOf(-1.0, 1.0)) {
                    val tipPos = (player.pos + rightD * (side * 15.0) - smoothCamPos).toVec3()
                    Mat4.composeTRS(tipPos, Quat.IDENTITY, Vec3(2.8f, 2.8f, 2.8f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    if (player.distressBeaconActive) {
                        fx.setVec4("uFxColor", 1.0f, 0.25f, 0.15f, strobePulse * 0.95f)
                    } else if (side < 0.0) {
                        fx.setVec4("uFxColor", 1.0f, 0.20f, 0.20f, strobePulse * 0.80f)
                    } else {
                        fx.setVec4("uFxColor", 0.20f, 1.0f, 0.45f, strobePulse * 0.80f)
                    }
                    sphereMesh?.draw()
                }
            }

            // Section 6 (#297): Auto-Docking Holographic Corridor Guide
            if (player.autoDockingActive) {
                val stNear = sys.stations.minByOrNull { it.pos.distanceSqTo(player.pos) }
                if (stNear != null && stNear.pos.distanceTo(player.pos) < 8_000.0) {
                    val diff = stNear.pos - player.pos
                    val dist = diff.length().coerceAtLeast(10.0)
                    val dirD = diff / dist
                    val mid = (player.pos + stNear.pos) * 0.5
                    val qDock = Quat.lookRotation(dirD.toVec3(), Vec3.UP)
                    Mat4.composeTRS((mid - smoothCamPos).toVec3(), qDock, Vec3(4.5f, 4.5f, dist.toFloat()), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", 0.25f, 1.0f, 0.55f, 0.52f)
                    unitBoxMesh?.draw()
                }
            }

            // Section 6 (#269): Canopy Crack Glass Warning Lines in Cockpit Mode
            if (player.canopyCracked && engine.cameraMode == CameraMode.COCKPIT && !player.inShipInterior) {
                val glassPos = (player.pos + shipFwdD * 9.8 + shipUpD * 2.8 - smoothCamPos).toVec3()
                for (cIdx in 0 until 4) {
                    val ang = -0.6f + cIdx * 0.42f
                    val qCrack = player.orientation * Quat.fromAxisAngle(Vec3.FORWARD, ang)
                    Mat4.composeTRS(glassPos, qCrack, Vec3(0.05f, 2.2f, 0.05f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", 0.88f, 0.96f, 1.0f, 0.85f)
                    unitBoxMesh?.draw()
                }
            }

            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glDepthMask(true)
        }
    }

    private fun renderPlanetarySurface(dt: Float, surface: PlanetSurfaceState) {
        val sys = engine.currentSystem()
        val player = engine.player
        val actPos = SurfaceSimulation.activeEntityPosition(player)
        val actOrient = when (player.flightDomain) {
            FlightDomain.ROVER -> player.roverOrient
            FlightDomain.EVA_FOOT -> player.evaOrient
            else -> player.surfaceShipOrient
        }
        val actFwd = actOrient.forward()
        val actUp = actOrient.up()

        // Rebuild local terrain patch around player when needed
        val terrainMoved = abs(actPos.x - lastTerrainCenterX) > 180f ||
            abs(actPos.z - lastTerrainCenterZ) > 180f ||
            lastTerrainPlanetId != surface.planetId ||
            terrainMesh == null
        if (terrainMoved) {
            terrainMesh?.dispose()
            // (#277, #278, #279) The surface path is a second, untested render path with
            // its own draw distance and density. It now shares the frame's graphics
            // policy instead of hard-coding 2 600 m at 52 subdivisions, and the change of
            // density is recorded so the hitch it causes can be measured rather than
            // felt as an unexplained stutter.
            val surfaceExtent = 1600f + 1000f * policy.resolutionScale
            val subdivisions = when (policy.quality) {
                RenderQualityTier.LOW -> 30
                RenderQualityTier.MEDIUM -> 40
                RenderQualityTier.HIGH -> 52
                RenderQualityTier.ULTRA -> 60
            }
            if (subdivisions != lastSurfaceSubdivisions || lastSurfaceSubdivisions == 0) {
                engine.recordTransitionHitch(0f)
                lastSurfaceSubdivisions = subdivisions
            }
            terrainMesh = GpuMesh(PlanetaryTerrain.buildTerrainMesh(surface, actPos.x, actPos.z, surfaceExtent, subdivisions))
            lastTerrainCenterX = actPos.x
            lastTerrainCenterZ = actPos.z
            lastTerrainPlanetId = surface.planetId
        }

        // Camera setup for Surface Flight / Landed / Rover / EVA
        val desiredCam: Vec3
        val lookAtTarget: Vec3
        val desiredUp: Vec3
        when (player.flightDomain) {
            FlightDomain.EVA_FOOT -> {
                desiredCam = actPos - actFwd * 7.5f + Vec3(0f, 3.2f, 0f)
                lookAtTarget = actPos + actFwd * 24f + Vec3(0f, 1.5f, 0f)
                desiredUp = Vec3.UP
            }
            FlightDomain.ROVER -> {
                desiredCam = actPos - actFwd * 15f + Vec3(0f, 5.8f, 0f)
                lookAtTarget = actPos + actFwd * 35f + Vec3(0f, 1.5f, 0f)
                desiredUp = Vec3.UP
            }
            else -> {
                if (engine.cameraMode == CameraMode.COCKPIT) {
                    desiredCam = actPos + actFwd * 5.2f + actUp * 2.4f
                    lookAtTarget = desiredCam + actFwd * 140f
                    desiredUp = actUp
                } else if (engine.cameraMode == CameraMode.ORBIT) {
                    val a = engine.totalTime * 0.45f
                    desiredCam = actPos + Vec3(cos(a) * 48f, 18f, sin(a) * 48f)
                    lookAtTarget = actPos
                    desiredUp = Vec3.UP
                } else {
                    desiredCam = actPos - actFwd * 42f + actUp * 12f
                    lookAtTarget = actPos + actFwd * 110f
                    desiredUp = if (player.flightDomain == FlightDomain.LANDED_IN_SHIP) Vec3.UP else actUp
                }
            }
        }

        smoothSurfaceCamPos = if (engine.cameraMode == CameraMode.COCKPIT) {
            desiredCam
        } else {
            smoothSurfaceCamPos.lerp(desiredCam, (dt * 11f).coerceIn(0f, 1f))
        }
        val groundCam = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, smoothSurfaceCamPos.x, smoothSurfaceCamPos.z)
        if (smoothSurfaceCamPos.y < groundCam + 1.8f) {
            smoothSurfaceCamPos = smoothSurfaceCamPos.copy(y = groundCam + 1.8f)
        }

        val targetFov = if (player.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT && engine.boostHeld) 74f else 62f
        smoothFov += (targetFov - smoothFov) * (dt * 6f).coerceIn(0f, 1f)
        Mat4.perspective(smoothFov, aspect, 0.8f, 35_000f, projNearMat)
        Mat4.lookAt(Vec3.ZERO, (lookAtTarget - smoothSurfaceCamPos), desiredUp, viewMat)
        Mat4.multiply(projNearMat, viewMat, viewProjNearMat)

        System.arraycopy(viewMat, 0, engine.lastViewRotMatrix, 0, 16)
        System.arraycopy(projNearMat, 0, engine.lastProjMatrix, 0, 16)
        engine.lastCameraPos = Vec3d(smoothSurfaceCamPos.x.toDouble(), smoothSurfaceCamPos.y.toDouble(), smoothSurfaceCamPos.z.toDouble())

        val sunDirSurf = Vec3(0.42f, 0.72f, -0.55f).normalized()
        val atmoColor = when (surface.planetType) {
            PlanetType.TERRAN, PlanetType.OCEAN -> Vec3(0.24f, 0.56f, 0.94f)
            PlanetType.DESERT -> Vec3(0.86f, 0.56f, 0.34f)
            PlanetType.VOLCANIC, PlanetType.SHATTERED -> Vec3(0.72f, 0.24f, 0.14f)
            PlanetType.ICE -> Vec3(0.45f, 0.78f, 0.98f)
            else -> Vec3(0.16f, 0.20f, 0.30f)
        }
        val altNorm = (1.0f - (player.altitudeMeters / 4600f)).coerceIn(0f, 1f)
        val skyMix = if (surface.hasAtmosphere) (0.94f * altNorm) else (0.18f * altNorm)

        // PASS 1: Day-to-Space Sky Gradient & Dust Storm Skybox
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        skyboxShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjNearMat)
            s.setFloat("uTime", engine.totalTime)
            s.setFloat("uWarpFactor", 0f)
            s.setFloat("uRelativisticBeta", 0f)
            s.setFloat("uSurfaceSkyMix", skyMix)
            s.setFloat("uDustStormMix", if (surface.dustStormActive) 0.72f else 0f)
            s.setVec3("uSurfaceAtmoColor", atmoColor)
            s.setVec3("uNebulaA", sys.nebulaA)
            s.setVec3("uNebulaB", sys.nebulaB)
            s.setVec3("uSunDir", sunDirSurf)
            s.setVec3("uShipForward", actFwd)
            skyboxMesh?.draw()
        }

        // Giant Parent Planet + Rings in Moon Sky (#140)
        if (surface.parentPlanetColor != null) {
            planetShader?.let { ps ->
                ps.use()
                ps.setMat4("uViewProj", viewProjNearMat)
                val parentRel = Vec3(-6500f, 5200f, -9500f)
                Mat4.composeTRS(parentRel, Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.02f), Vec3(2400f, 2400f, 2400f), modelMat)
                ps.setMat4("uModel", modelMat)
                ps.setVec3("uSunDir", sunDirSurf)
                ps.setVec3("uSunColor", sys.sunLightColor)
                ps.setVec3("uCompanionDir", Vec3.UP)
                ps.setVec3("uCompanionColor", Vec3.ZERO)
                ps.setVec3("uColorA", surface.parentPlanetColor)
                ps.setVec3("uColorB", surface.parentPlanetColor * 0.45f)
                ps.setVec3("uAtmoColor", Vec3(0.45f, 0.80f, 1.0f))
                ps.setFloat("uSeed", surface.planetSeed + 17f)
                ps.setInt("uPlanetType", 1)
                ps.setFloat("uTime", engine.totalTime)
                ps.setInt("uTidallyLocked", 0)
                ps.setInt("uPolarAurora", 1)
                ps.setInt("uSpecialClass", 0)
                ps.setInt("uOceanChem", 1)
                ps.setInt("uMineralCrust", 0)
                ps.setFloat("uAxialTiltRad", 0.45f)
                ps.setInt("uHasRingsShadow", if (surface.parentHasRings) 1 else 0)
                ps.setInt("uCraterArc", 0)
                ps.setInt("uThermalIR", if (engine.player.thermalScannerActive) 1 else 0)
                ps.setFloat("uEclipseStrength", 0f)
                ps.setVec3("uEclipseDir", Vec3.UP)
                sphereMesh?.draw()
            }
            if (surface.parentHasRings) {
                fxShader?.let { fx ->
                    fx.use()
                    GLES30.glEnable(GLES30.GL_BLEND)
                    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                    fx.setMat4("uViewProj", viewProjNearMat)
                    fx.setFloat("uTime", engine.totalTime)
                    fx.setInt("uFxMode", 2)
                    fx.setInt("uRingGap", 1)
                    val pRingQ = Quat.fromAxisAngle(Vec3(0.4f, 0f, 0.8f).normalized(), 0.55f)
                    fx.setVec3("uRingSunDir", pRingQ.conjugate().rotate(sunDirSurf))
                    Mat4.composeTRS(Vec3(-6500f, 5200f, -9500f), pRingQ, Vec3(4800f, 1f, 4800f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setVec4("uFxColor", 0.88f, 0.82f, 0.70f, 0.55f)
                    ringMesh?.draw()
                    fx.setVec3("uRingSunDir", Vec3.ZERO)
                    GLES30.glDisable(GLES30.GL_BLEND)
                }
            }
        }
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // PASS 2: Procedural Terrain + Starport + POIs + Player Ship / Rover / EVA
        litShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjNearMat)
            s.setVec3("uSunDir", sunDirSurf)
            s.setVec3("uSunColor", sys.sunLightColor)
            s.setVec3("uCompanionDir", Vec3.UP)
            s.setVec3("uCompanionColor", Vec3.ZERO)
            s.setVec3("uAmbientColor", atmoColor * 0.42f + Vec3(0.18f, 0.20f, 0.24f))
            s.setFloat("uFlash", 0f)
            s.setFloat("uEmissive", 0f)
            s.setVec3("uTintColor", Vec3.ONE)

            // 1. Dynamic Heightmap Terrain
            Mat4.composeTRS(-smoothSurfaceCamPos, Quat.IDENTITY, Vec3.ONE, modelMat)
            s.setMat4("uModel", modelMat)
            s.setInt("uHasTexture", 0)
            s.setVec4("uBaseColorFactor", 1f, 1f, 1f, 1f)
            s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            s.setFloat("uSpecular", 0.14f)
            GLES30.glVertexAttrib2f(3, 0f, 0f)
            terrainMesh?.draw()

            // 2. Ocean / Lava Lake Plane (y = 0) (#114, #115)
            if (surface.hasOceanOrLava) {
                Mat4.composeTRS(Vec3(actPos.x - smoothSurfaceCamPos.x, -smoothSurfaceCamPos.y, actPos.z - smoothSurfaceCamPos.z), Quat.IDENTITY, Vec3(2800f, 0.4f, 2800f), modelMat)
                s.setMat4("uModel", modelMat)
                if (surface.isLavaWorld) {
                    s.setVec3("uTintColor", Vec3(1.0f, 0.34f, 0.08f))
                    s.setVec3("uEmissiveColor", 0.85f, 0.22f, 0.04f)
                } else {
                    s.setVec3("uTintColor", Vec3(0.08f, 0.44f, 0.72f))
                    s.setVec3("uEmissiveColor", 0.02f, 0.12f, 0.24f)
                }
                unitBoxMesh?.draw()
                s.setVec3("uTintColor", Vec3.ONE)
                s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            }

            // 3. Starport Landing Pad, Dome, Rotating Wind Turbine & Civilian Rockets (#107, #108, #146, #148)
            val padY = PlanetaryTerrain.sampleHeight(surface.planetSeed, surface.planetType, 0f, 0f)
            Mat4.composeTRS(Vec3(0f, padY, 0f) - smoothSurfaceCamPos, Quat.IDENTITY, Vec3.ONE, modelMat)
            s.setMat4("uModel", modelMat)
            drawLitObject(s, null, landingPadMesh, 0.55f)

            stationModels[1]?.let { dome ->
                Mat4.composeTRS(Vec3(-70f, padY + 4f, -72f) - smoothSurfaceCamPos, Quat.IDENTITY, Vec3(8f, 8f, 8f), modelMat)
                s.setMat4("uModel", modelMat)
                dome.draw(s, 0.6f)
            }

            // Wind Turbine Tower (#146)
            val windPos = Vec3(74f, padY + 18f, 44f) - smoothSurfaceCamPos
            Mat4.composeTRS(windPos - Vec3(0f, 9f, 0f), Quat.IDENTITY, Vec3(1.2f, 18f, 1.2f), modelMat)
            s.setMat4("uModel", modelMat)
            s.setVec3("uTintColor", Vec3(0.88f, 0.92f, 0.96f))
            drawLitObject(s, null, unitBoxMesh, 0.45f)
            Mat4.composeTRS(windPos + Vec3(0f, 9f, 1.5f), Quat.fromAxisAngle(Vec3.FORWARD, engine.totalTime * 2.4f), Vec3(15f, 1.1f, 0.5f), modelMat)
            s.setMat4("uModel", modelMat)
            drawLitObject(s, null, unitBoxMesh, 0.45f)
            s.setVec3("uTintColor", Vec3.ONE)

            for (rocket in surface.rockets) {
                Mat4.composeTRS(rocket.pos - smoothSurfaceCamPos, Quat.IDENTITY, Vec3(2.2f, 11f, 2.2f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", Vec3(0.95f, 0.95f, 0.98f))
                s.setVec3("uEmissiveColor", 0.9f, 0.45f, 0.1f)
                unitBoxMesh?.draw()
            }
            s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            s.setVec3("uTintColor", Vec3.ONE)

            // 4. Surface POIs (Crystals, Exobiology, Alien Ruins, Pirate AA Outposts, Player Beacons/Outposts)
            for (poi in surface.pois) {
                if (poi.type == SurfacePoiType.STARPORT_PAD || poi.type == SurfacePoiType.CANYON_RING) continue
                val relPos = poi.pos - smoothSurfaceCamPos
                if (relPos.lengthSq() > 2600f * 2600f) continue
                when (poi.type) {
                    SurfacePoiType.PIRATE_OUTPOST -> {
                        if (!poi.completed) {
                            Mat4.composeTRS(relPos + Vec3(0f, 6f, 0f), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.5f), Vec3(5.2f, 5.2f, 5.2f), modelMat)
                            s.setMat4("uModel", modelMat)
                            s.setVec3("uTintColor", Vec3(1.0f, 0.45f, 0.40f))
                            drawLitObject(s, stationModels[0], stationMesh, 0.6f)
                        }
                    }
                    SurfacePoiType.ESCAPE_POD -> {
                        Mat4.composeTRS(relPos + Vec3(0f, 2.5f, 0f), Quat.fromAxisAngle(Vec3.FORWARD, 0.35f), Vec3(4.5f, 4.5f, 4.5f), modelMat)
                        s.setMat4("uModel", modelMat)
                        drawLitObject(s, wreckModels[0], wreckMesh, 0.5f)
                    }
                    SurfacePoiType.ALIEN_RUIN -> {
                        Mat4.composeTRS(relPos + Vec3(0f, 14f, 0f), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.35f), Vec3(4.2f, 26f, 4.2f), modelMat)
                        s.setMat4("uModel", modelMat)
                        s.setVec3("uTintColor", Vec3(0.55f, 0.35f, 0.95f))
                        s.setVec3("uEmissiveColor", if (poi.completed) 0.1f else 0.55f, 0.25f, 0.90f)
                        octaMesh?.draw()
                    }
                    SurfacePoiType.PLAYER_BEACON, SurfacePoiType.PLAYER_OUTPOST -> {
                        val h = if (poi.type == SurfacePoiType.PLAYER_OUTPOST) 14f else 9f
                        val w = if (poi.type == SurfacePoiType.PLAYER_OUTPOST) 10f else 2.2f
                        Mat4.composeTRS(relPos + Vec3(0f, h * 0.5f, 0f), Quat.IDENTITY, Vec3(w, h, w), modelMat)
                        s.setMat4("uModel", modelMat)
                        s.setVec3("uTintColor", Vec3(0.25f, 0.92f, 0.85f))
                        s.setVec3("uEmissiveColor", 0.15f, 0.55f, 0.65f)
                        unitBoxMesh?.draw()
                    }
                    else -> {
                        if (!poi.completed) {
                            val col = when (poi.type) {
                                SurfacePoiType.EXOBIOLOGY -> Vec3(0.25f, 0.98f, 0.55f)
                                SurfacePoiType.ICE_DEPOSIT -> Vec3(0.55f, 0.90f, 1.0f)
                                SurfacePoiType.GEYSER -> Vec3(0.95f, 0.65f, 0.25f)
                                else -> Vec3(0.95f, 0.78f, 0.20f)
                            }
                            Mat4.composeTRS(relPos + Vec3(0f, 4.5f, 0f), Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.8f), Vec3(3.2f, 7.5f, 3.2f), modelMat)
                            s.setMat4("uModel", modelMat)
                            s.setVec3("uTintColor", col)
                            s.setVec3("uEmissiveColor", col.x * 0.45f, col.y * 0.45f, col.z * 0.45f)
                            octaMesh?.draw()
                        }
                    }
                }
                s.setVec3("uTintColor", Vec3.ONE)
                s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            }

            // 5. Tire Tracks & Footprints (#137)
            for (tr in surface.tracks) {
                val sz = if (tr.isFootprint) 0.55f else 1.4f
                Mat4.composeTRS(tr.pos - smoothSurfaceCamPos, Quat.IDENTITY, Vec3(sz, 0.15f, sz), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", Vec3(0.18f, 0.16f, 0.14f))
                unitBoxMesh?.draw()
            }
            s.setVec3("uTintColor", Vec3.ONE)

            // 6. Player Ship (always visible on surface!)
            if (engine.cameraMode != CameraMode.COCKPIT || (player.flightDomain != FlightDomain.ATMOSPHERIC_FLIGHT && player.flightDomain != FlightDomain.LANDED_IN_SHIP)) {
                val shipRel = player.surfaceShipPos - smoothSurfaceCamPos
                Mat4.composeTRS(shipRel, player.surfaceShipOrient, Vec3(2.6f, 2.6f, 2.6f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", Vec3.ONE)
                val shipPair = selectPlayerModel(player.hullType)
                drawLitObject(s, shipPair.first, shipPair.second, 0.8f)
            }

            // 7. Surface Rover (#110)
            if (player.roverDeployed) {
                Mat4.composeTRS(player.roverPos - smoothSurfaceCamPos, player.roverOrient, Vec3(1.6f, 1.6f, 1.6f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", Vec3.ONE)
                drawLitObject(s, null, roverMesh, 0.55f)
            }

            // 8. EVA Astronaut (#135)
            if (player.flightDomain == FlightDomain.EVA_FOOT) {
                Mat4.composeTRS(player.evaPos - smoothSurfaceCamPos, player.evaOrient, Vec3(1.4f, 1.4f, 1.4f), modelMat)
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", Vec3.ONE)
                drawLitObject(s, null, evaMesh, 0.55f)
            }
        }

        // PASS 3: Canyon Race Rings, Reentry Plasma, Geyser Plumes & Weather Particles
        fxShader?.let { fx ->
            fx.use()
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            fx.setMat4("uViewProj", viewProjNearMat)
            fx.setFloat("uTime", engine.totalTime)
            fx.setInt("uRingGap", 0)
            fx.setVec3("uRingSunDir", Vec3.ZERO)
            fx.setInt("uFxMode", 2)

            for (poi in surface.pois) {
                if (poi.type == SurfacePoiType.CANYON_RING) {
                    val activeGate = poi.ringOrder == player.canyonRingsCleared
                    Mat4.composeTRS(poi.pos - smoothSurfaceCamPos, Quat.fromAxisAngle(Vec3.RIGHT, 1.57f), Vec3(52f, 1f, 52f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 2)
                    if (poi.completed) {
                        fx.setVec4("uFxColor", 0.25f, 0.95f, 0.55f, 0.25f)
                    } else if (activeGate) {
                        fx.setVec4("uFxColor", 0.20f, 0.90f, 1.0f, 0.82f)
                    } else {
                        fx.setVec4("uFxColor", 0.95f, 0.65f, 0.20f, 0.35f)
                    }
                    ringMesh?.draw()
                } else if (poi.type == SurfacePoiType.GEYSER && surface.geyserBlastTimer < 2.2f) {
                    val hPlume = 65f * sin(surface.geyserBlastTimer * 1.4f).coerceAtLeast(0.1f)
                    Mat4.composeTRS((poi.pos + Vec3(0f, hPlume * 0.5f, 0f)) - smoothSurfaceCamPos, Quat.IDENTITY, Vec3(6f, hPlume, 6f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 0)
                    fx.setVec4("uFxColor", 0.55f, 0.92f, 1.0f, 0.65f)
                    unitBoxMesh?.draw()
                }
            }

            // Reentry Heat Plasma Shield (#102)
            if (player.reentryHeat > 15f && player.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT) {
                val pAlpha = ((player.reentryHeat - 15f) / 85f).coerceIn(0.1f, 0.75f)
                Mat4.composeTRS((player.surfaceShipPos + player.surfaceShipOrient.forward() * 6f) - smoothSurfaceCamPos, player.surfaceShipOrient, Vec3(14f, 14f, 16f), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                fx.setVec4("uFxColor", 1.0f, 0.44f, 0.10f, pAlpha)
                sphereMesh?.draw()
            }

            // Surface Weather & Thruster Particles
            fx.setInt("uFxMode", 0)
            for (p in engine.particles.particles) {
                if (!p.active) continue
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                Mat4.composeTRS(p.pos - smoothSurfaceCamPos, Quat.IDENTITY, Vec3(p.size * 1.2f, p.size * 1.2f, p.size * 1.2f), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", p.r, p.g, p.b, alpha * 0.78f)
                unitBoxMesh?.draw()
            }
            // Section 15: the same effect stack runs on planetary surfaces.
            drawSection15Effects(fx, player, smoothSurfaceCamPos.toVec3d(), 900_000.0 * 900_000.0, dt)

            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glDepthMask(true)
        }
    }

    private fun selectPlayerModel(hull: ShipHullType): Pair<ModelGpuMesh?, GpuMesh?> = when (hull) {
        ShipHullType.VANGUARD -> vanguardModel to vanguardMesh
        ShipHullType.RACER -> (racerModel ?: vanguardModel) to vanguardMesh
        ShipHullType.CARGO_TUG -> (cargoTugModel ?: titanModel) to titanMesh
        ShipHullType.DISPATCHER -> (dispatcherModel ?: phantomModel) to phantomMesh
        ShipHullType.VALKYRIE -> (valkyrieModel ?: vanguardModel) to vanguardMesh
        ShipHullType.TITAN -> titanModel to titanMesh
        ShipHullType.COURIER -> (courierModel ?: titanModel) to titanMesh
        ShipHullType.CHALLENGER -> (challengerModel ?: vanguardModel) to vanguardMesh
        ShipHullType.PHANTOM -> phantomModel to phantomMesh
        ShipHullType.OMEN -> (omenModel ?: phantomModel) to phantomMesh
        ShipHullType.SAUCER -> (saucerModel ?: titanModel) to titanMesh
        ShipHullType.ZENITH -> (zenithModel ?: titanModel) to titanMesh
    }

    /**
     * Section 15 (#701-#744): feeds the PBR metallic/roughness lobes, AO/emissive
     * maps, ACES tone mapping, dual-sun shadows and the four dynamic point lights
     * into the lit shader for the whole scene.
     */
    private fun applySection15LitUniforms(
        s: ShaderProgram,
        sys: StarSystem,
        player: PlayerState,
        relSunDir: Vec3
    ) {
        val t = player.toneMapping
        // PBR channels (#701, #702, #703)
        s.setFloat("uMetallic", if (player.pbrEnabled) player.metallicPct / 100f else 0f)
        s.setFloat("uRoughness", if (player.pbrEnabled) (player.roughnessPct / 100f).coerceIn(0.05f, 1f) else 0.45f)
        s.setFloat("uAoStrength", if (player.pbrEnabled) player.ambientOcclusionPct / 100f else 0f)
        s.setInt("uHasNormalMap", if (player.pbrEnabled && player.normalMapsEnabled) 1 else 0)
        s.setInt("uHasAoMap", if (player.pbrEnabled && player.ambientOcclusionPct > 1f) 1 else 0)
        s.setInt("uHasEmissiveMap", if (player.emissiveThrustersPct > 1f) 1 else 0)
        s.setVec3("uEmissiveMapColor", player.laserColour.r * 0.6f, player.laserColour.g * 0.7f, player.laserColour.b * 0.8f)
        s.setFloat("uEmissiveMapPower", (player.emissiveThrustersPct / 100f) * 0.9f)

        // Reflection probe & gold foil (#707, #744)
        val probe = player.reflectionProbe
        s.setVec3("uProbeColor", probe.metalTintR, probe.metalTintG, probe.metalTintB)
        s.setFloat("uProbeIntensity", probe.intensity * 0.45f)
        s.setFloat("uFoilBoost", probe.goldFoilBoost)

        // Tone mapping & exposure (#730, #721, #738)
        // (#293) Tone mapping is now gated by the tier as well as the setting: the low
        // tier skips ACES entirely instead of paying for it every pixel.
        val acesAllowed = t.acesEnabled && policy.toneMappingEnabled
        // (#296) Auto-dimming: a long session at high exposure causes eye strain, so the
        // exposure eases down after the first ten minutes of continuous play.
        val sessionMinutes = engine.totalTime / 60f
        val eyeStrainRelief = if (policy.autoDimming && sessionMinutes > 10f) {
            (1f - ((sessionMinutes - 10f) / 60f).coerceIn(0f, 0.22f))
        } else 1f
        s.setFloat("uExposure", t.exposure * eyeStrainRelief)
        s.setInt("uAcesEnabled", if (acesAllowed) 1 else 0)
        s.setFloat("uTonemapWhite", t.whitePoint)

        // Shadows (#703, #718)
        s.setInt("uShadowEnabled", if (player.shadowsEnabled) 1 else 0)
        s.setFloat("uShadowStrength", if (player.shadowsEnabled) 0.85f else 0f)
        s.setVec3("uShadowDirA", relSunDir)
        val comp = sys.companionStar
        if (comp != null) {
            s.setVec3("uShadowDirB", (comp.pos - smoothCamPos).normalized().toVec3())
            s.setVec3("uShadowColorB", comp.coreColor * 0.7f)
        } else {
            s.setVec3("uShadowDirB", Vec3.UP)
            s.setVec3("uShadowColorB", Vec3.ONE)
        }
        s.setFloat("uDepthBias", if (player.reverseZEnabled) 0.02f else 0.06f)

        // Four dynamic point lights: mining beam, player lasers, explosions, station lamps (#717)
        val camPos = smoothCamPos
        var idx = 0
        fun pushLight(worldPos: Vec3d, cr: Float, cg: Float, cb: Float, range: Float) {
            if (idx >= 4) return
            s.setVec3("uPointLightPos[$idx]", (worldPos - camPos).toVec3())
            s.setVec3("uPointLightColor[$idx]", cr, cg, cb)
            s.setFloat("uPointLightRange[$idx]", range)
            idx++
        }
        engine.miningBeamTarget?.let { pushLight(it, 0.35f, 0.95f, 1.0f, 2_400f) }
        // Fill remaining slots with the active world-space effects
        for (fx in player.visualEffects) {
            if (idx >= 4) break
            if (!fx.alive) continue
            val range = fx.radiusMeters.toFloat().coerceIn(120f, 6_000f)
            pushLight(fx.pos, fx.r * fx.intensity, fx.g * fx.intensity, fx.b * fx.intensity, range)
        }
        while (idx < 4) {
            s.setVec3("uPointLightPos[$idx]", Vec3.ZERO)
            s.setVec3("uPointLightColor[$idx]", Vec3.ZERO)
            s.setFloat("uPointLightRange[$idx]", 0f)
            idx++
        }
    }

    /**
     * Section 15 (#713-#750): draws every live world-space visual effect, the
     * floating debris field and the decal layer. Called from both the space pass
     * and the planetary-surface pass so the FX look identical in either domain.
     *
     * @param relCam camera position in the pass' own space (world or surface-local)
     */
    private fun drawSection15Effects(
        fx: ShaderProgram,
        player: PlayerState,
        relCam: Vec3d,
        maxDistSq: Double,
        dt: Float
    ) {
        val t = engine.totalTime
        for (eff in player.visualEffects) {
            if (!eff.alive) continue
            if (eff.pos.distanceSqTo(relCam) > maxDistSq) continue
            val rel = (eff.pos - relCam).toVec3()
            val pct = eff.lifePct
            when (eff.kind) {
                VisualEffectKind.SHOCKWAVE_RING -> {
                    val grown = eff.radiusMeters * (0.25 + (1.0 - pct) * 0.75)
                    Mat4.composeTRS(rel, Quat.fromAxisAngle(Vec3.UP, t * 0.4f), Vec3(grown.toFloat(), 1f, grown.toFloat()), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 7)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.85f)
                    ringMesh?.draw()
                }
                VisualEffectKind.SHIELD_RIPPLE -> {
                    val s2 = (eff.radiusMeters * (1.1 - pct * 0.5)).toFloat()
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s2, s2, s2), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 8)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.9f)
                    sphereMesh?.draw()
                }
                VisualEffectKind.LIGHTNING_ARC -> {
                    val len = (eff.radiusMeters * 0.6).toFloat()
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(18f, len, 18f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 9)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct)
                    unitBoxMesh?.draw()
                }
                VisualEffectKind.SCAN_GRID -> {
                    val s3 = (eff.radiusMeters * 0.5).toFloat()
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s3, s3 * 0.35f, s3), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 10)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.8f)
                    sphereMesh?.draw()
                }
                VisualEffectKind.HEAT_HAZE -> {
                    val s4 = (eff.radiusMeters * 0.5).toFloat()
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s4, s4, s4), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 11)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * eff.intensity)
                    sphereMesh?.draw()
                }
                VisualEffectKind.HYPERSPACE_TUNNEL -> {
                    val s5 = (eff.radiusMeters * (0.6 + (1.0 - pct) * 0.9)).toFloat()
                    Mat4.composeTRS(Vec3(0f, 0f, 0f), Quat.fromAxisAngle(Vec3.FORWARD, t * 0.15f), Vec3(s5, s5, s5), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 12)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct)
                    sphereMesh?.draw()
                }
                VisualEffectKind.GRAVITY_LENS -> {
                    val s6 = (eff.radiusMeters * 0.02).toFloat().coerceAtMost(60_000f)
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s6, s6, s6), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 6)
                    fx.setInt("uRingGap", 1)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.55f)
                    sphereMesh?.draw()
                    fx.setInt("uRingGap", 0)
                }
                VisualEffectKind.VOLUMETRIC_RAY -> {
                    val s7 = eff.radiusMeters.toFloat()
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s7 * 0.12f, s7, s7 * 0.12f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.35f)
                    sphereMesh?.draw()
                }
                VisualEffectKind.THRUSTER_BLOOM, VisualEffectKind.DEBRIS_PUFF -> {
                    val s8 = eff.radiusMeters.toFloat() * (1.2f - pct * 0.6f)
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s8, s8, s8), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 1)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.8f * eff.intensity)
                    sphereMesh?.draw()
                }
                VisualEffectKind.WAKE_RIPPLE -> {
                    val s9 = eff.radiusMeters.toFloat() * (0.5f + (1f - pct))
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(s9, s9 * 0.2f, s9), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 4)
                    fx.setVec4("uFxColor", eff.r, eff.g, eff.b, pct * 0.7f)
                    ringMesh?.draw()
                }
                VisualEffectKind.SCORCH_DECAL -> {
                    // Scorch marks are drawn as small dark additive rings on the hull
                    Mat4.composeTRS(rel, Quat.IDENTITY, Vec3(4f, 0.4f, 4f), modelMat)
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 7)
                    fx.setVec4("uFxColor", 0.16f, 0.10f, 0.07f, pct * 0.7f)
                    ringMesh?.draw()
                }
            }
        }

        // Floating debris: slowly tumbling chunks drifting through local space (#728)
        for (deb in player.floatingDebris) {
            if (deb.pos.distanceSqTo(relCam) > maxDistSq) continue
            deb.spinAngle = (deb.spinAngle + dt * 0.6f) % 6.2832f
            val rel = (deb.pos - relCam).toVec3()
            val q = Quat.fromAxisAngle(deb.spinAxis, deb.spinAngle)
            Mat4.composeTRS(rel, q, Vec3(deb.sizeMeters, deb.sizeMeters * 0.78f, deb.sizeMeters * 1.12f), modelMat)
            fx.setMat4("uModel", modelMat)
            fx.setInt("uFxMode", 1)
            if (deb.isGlowing) {
                fx.setVec4("uFxColor", 1.0f, 0.55f, 0.22f, 0.55f)
            } else {
                fx.setVec4("uFxColor", 0.34f, 0.31f, 0.28f, 0.72f)
            }
            unitBoxMesh?.draw()
        }
        // ---- Billboard glow sprites: sun bloom + lens flare + station lamps (#705, #731) ----
        val sysCur = engine.currentSystem()
        val pp = player.postProcess
        if (pp.lensFlareEnabled && pp.lensFlareIntensity > 0.02f) {
            val sunRel = (sysCur.sunPos - relCam)
            if (sunRel.length() < 400_000_000.0) {
                val toSun = sunRel.toVec3().normalized()
                val flarePos = relCam.toVec3() + toSun * 40_000f
                val glow = 9_000f * pp.lensFlareIntensity * (0.85f + 0.15f * kotlin.math.sin(t * 3.1f))
                Mat4.composeTRS(flarePos, Quat.IDENTITY, Vec3(glow, glow, glow), modelMat)
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                fx.setVec4("uFxColor", sysCur.sunLightColor.x, sysCur.sunLightColor.y, sysCur.sunLightColor.z, 0.30f * pp.lensFlareIntensity)
                sphereMesh?.draw()
                // Anamorphic horizontal streak (#705)
                if (pp.anamorphicStreak > 0.02f) {
                    Mat4.composeTRS(
                        flarePos,
                        Quat.fromAxisAngle(Vec3.FORWARD, 0f),
                        Vec3(glow * 6.5f * pp.anamorphicStreak, glow * 0.12f, glow * 0.12f),
                        modelMat
                    )
                    fx.setMat4("uModel", modelMat)
                    fx.setVec4("uFxColor", 0.65f, 0.82f, 1.0f, 0.22f * pp.anamorphicStreak)
                    sphereMesh?.draw()
                }
            }
        }
        // Thruster bloom halo around the player's tail (#731)
        if (pp.bloomEnabled && pp.bloomStrength > 0.02f) {
            val tail = (player.pos - relCam).toVec3() + player.orientation.forward().let { it * -14f }
            val halo = 26f * pp.bloomStrength
            Mat4.composeTRS(tail, Quat.IDENTITY, Vec3(halo, halo, halo), modelMat)
            fx.setMat4("uModel", modelMat)
            fx.setInt("uFxMode", 1)
            val e = player.emissiveThrustersPct / 100f
            fx.setVec4("uFxColor", 0.35f + e * 0.35f, 0.70f, 1.0f, 0.30f * pp.bloomStrength)
            sphereMesh?.draw()
        }
        fx.setInt("uFxMode", 0)
    }

    /**
     * Section 15 (#724, #747, #723, #737): full-screen cockpit glass overlay drawn in
     * cockpit view: frost, condensation, refraction cracks and chromatic fringes.
     */
    private fun drawCockpitGlassOverlay(player: PlayerState) {
        val fx = fxShader ?: return
        val glass = player.cockpitGlass
        val pp = player.postProcess
        val frost = glass.frostPct + glass.condensationPct * 0.6f + glass.iceBuildUpPct * 0.5f
        if (frost < 1f && glass.crackPct < 1f && pp.chromaticAberration < 0.02f) return
        fx.use()
        fx.setMat4("uViewProj", viewProjNearMat)
        fx.setFloat("uTime", engine.totalTime)
        fx.setInt("uRingGap", 0)
        fx.setVec3("uRingSunDir", Vec3.ZERO)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        // Camera sits at the origin of its own space, so the shell wraps the view.
        Mat4.composeTRS(Vec3(0f, 0f, 0f), Quat.fromAxisAngle(Vec3.FORWARD, engine.totalTime * 0.02f), Vec3(1.2f, 1.2f, 1.2f), modelMat)
        fx.setMat4("uModel", modelMat)
        fx.setInt("uFxMode", 13)
        fx.setVec4(
            "uFxColor",
            0.82f, 0.92f, 1.0f,
            ((frost * 0.006f) + (glass.crackPct / 100f) * 0.7f + pp.chromaticAberration * 0.4f).coerceIn(0f, 0.85f)
        )
        sphereMesh?.draw()
        fx.setInt("uFxMode", 0)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawLitObject(
        s: ShaderProgram,
        model: ModelGpuMesh?,
        fallback: GpuMesh?,
        spec: Float
    ) {
        if (model != null) {
            model.draw(s, spec)
        } else if (fallback != null) {
            s.setInt("uHasTexture", 0)
            s.setVec4("uBaseColorFactor", 1f, 1f, 1f, 1f)
            s.setVec3("uEmissiveColor", 0f, 0f, 0f)
            s.setFloat("uSpecular", spec)
            GLES30.glVertexAttrib2f(3, 0f, 0f)
            fallback.draw()
        }
    }
}

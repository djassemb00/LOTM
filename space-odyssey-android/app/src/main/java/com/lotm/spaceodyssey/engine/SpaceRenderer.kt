package com.lotm.spaceodyssey.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.lotm.spaceodyssey.game.CameraMode
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.ShipHullType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class SpaceRenderer(
    private val engine: GameEngine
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
    private var vanguardMesh: GpuMesh? = null
    private var titanMesh: GpuMesh? = null
    private var phantomMesh: GpuMesh? = null
    private var pirateMesh: GpuMesh? = null
    private var stationMesh: GpuMesh? = null
    private var warpGateMesh: GpuMesh? = null
    private var asteroidMeshes: Array<GpuMesh?> = arrayOfNulls(3)

    private var lastFrameNs = System.nanoTime()
    private var smoothCamPos = Vec3(0f, 40f, 1865f)
    private var smoothCamUp = Vec3.UP
    private var smoothFov = 62f

    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val viewProjMat = FloatArray(16)
    private val modelMat = FloatArray(16)

    private var aspect = 16f / 9f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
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
        sphereMesh = GpuMesh(MeshFactory.createSphere(26, 40))
        ringMesh = GpuMesh(MeshFactory.createRing(0.56f, 1.0f, 64))
        unitBoxMesh = GpuMesh(MeshFactory.createUnitBox(1f, 1f, 1f))
        octaMesh = GpuMesh(MeshFactory.createOctahedron(1f, 0.88f, 0.25f))
        vanguardMesh = GpuMesh(MeshFactory.createPlayerShipVanguard())
        titanMesh = GpuMesh(MeshFactory.createPlayerShipTitan())
        phantomMesh = GpuMesh(MeshFactory.createPlayerShipPhantom())
        pirateMesh = GpuMesh(MeshFactory.createPirateShip())
        stationMesh = GpuMesh(MeshFactory.createSpaceStation())
        warpGateMesh = GpuMesh(MeshFactory.createWarpGate())
        asteroidMeshes = Array(3) { idx ->
            GpuMesh(MeshFactory.createAsteroid(seed = 101 + idx * 37))
        }

        lastFrameNs = System.nanoTime()
        smoothCamPos = engine.player.pos + Vec3(0f, 5f, 16f)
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
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        engine.update(dt)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        synchronized(engine.stateLock) {
            renderSceneLocked(dt)
        }
    }

    private fun renderSceneLocked(dt: Float) {
        val sys = engine.currentSystem()
        val player = engine.player
        val shipFwd = player.orientation.forward()
        val shipUp = player.orientation.up()

        // Dynamic FOV during boost / warp
        val targetFov = when {
            engine.warpTimer > 0f -> 88f
            engine.boostHeld && player.fuel > 0.5f -> 74f
            else -> 62f
        }
        smoothFov += (targetFov - smoothFov) * (dt * 6f).coerceIn(0f, 1f)
        Mat4.perspective(smoothFov, aspect, 0.4f, 16000f, projMat)

        // Compute Camera Pose
        val desiredCamPos: Vec3
        val desiredLookTarget: Vec3
        val desiredUp: Vec3
        when (engine.cameraMode) {
            CameraMode.CHASE -> {
                desiredCamPos = player.pos - shipFwd * 13.5f + shipUp * 4.0f
                desiredLookTarget = player.pos + shipFwd * 24f
                desiredUp = shipUp
            }
            CameraMode.COCKPIT -> {
                desiredCamPos = player.pos + shipFwd * 1.1f + shipUp * 0.55f
                desiredLookTarget = desiredCamPos + shipFwd * 30f
                desiredUp = shipUp
            }
            CameraMode.ORBIT -> {
                val a = engine.totalTime * 0.45f
                desiredCamPos = player.pos + Vec3(cos(a) * 18f, 5.5f, sin(a) * 18f)
                desiredLookTarget = player.pos
                desiredUp = Vec3.UP
            }
        }

        if (engine.cameraMode == CameraMode.COCKPIT) {
            smoothCamPos = desiredCamPos
            smoothCamUp = desiredUp
        } else {
            smoothCamPos = smoothCamPos.lerp(desiredCamPos, (dt * 12f).coerceIn(0f, 1f))
            smoothCamUp = smoothCamUp.lerp(desiredUp, (dt * 10f).coerceIn(0f, 1f)).normalized()
        }

        val lookRel = desiredLookTarget - smoothCamPos
        Mat4.lookAt(Vec3.ZERO, lookRel, smoothCamUp, viewMat)
        Mat4.multiply(projMat, viewMat, viewProjMat)

        // Publish camera state for 3D HUD marker projection
        System.arraycopy(viewMat, 0, engine.lastViewRotMatrix, 0, 16)
        System.arraycopy(projMat, 0, engine.lastProjMatrix, 0, 16)
        engine.lastCameraPos = smoothCamPos

        val relSunDir = (sys.sunPos - smoothCamPos).normalized()

        // -----------------------------------------------------------------
        // PASS 1: SKYBOX (Procedural 3D Stars + Nebula)
        // -----------------------------------------------------------------
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        skyboxShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjMat)
            s.setFloat("uTime", engine.totalTime)
            s.setFloat("uWarpFactor", if (engine.warpTimer > 0f) 1f else 0f)
            s.setVec3("uNebulaA", sys.nebulaA)
            s.setVec3("uNebulaB", sys.nebulaB)
            s.setVec3("uSunDir", (sys.sunPos - player.pos).normalized())
            skyboxMesh?.draw()
        }
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // -----------------------------------------------------------------
        // PASS 2: SUN / STAR
        // -----------------------------------------------------------------
        starShader?.let { s ->
            s.use()
            Mat4.composeTRS(
                sys.sunPos - smoothCamPos,
                Quat.fromAxisAngle(Vec3.UP, engine.totalTime * 0.03f),
                Vec3(sys.sunRadius, sys.sunRadius, sys.sunRadius),
                modelMat
            )
            s.setMat4("uModel", modelMat)
            s.setMat4("uViewProj", viewProjMat)
            s.setFloat("uTime", engine.totalTime)
            s.setVec3("uCoreColor", sys.starCoreColor)
            s.setVec3("uEdgeColor", sys.starEdgeColor)
            sphereMesh?.draw()
        }

        // -----------------------------------------------------------------
        // PASS 3: PROCEDURAL 3D PLANETS
        // -----------------------------------------------------------------
        planetShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjMat)
            s.setFloat("uTime", engine.totalTime)
            s.setVec3("uSunColor", sys.sunLightColor)

            for (p in sys.planets) {
                val sunDirFromPlanet = (sys.sunPos - p.pos).normalized()
                Mat4.composeTRS(
                    p.pos - smoothCamPos,
                    Quat.fromAxisAngle(Vec3.UP, p.axialSpin),
                    Vec3(p.radius, p.radius, p.radius),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setInt("uPlanetType", p.type.shaderId)
                s.setFloat("uSeed", p.seed)
                s.setVec3("uColorA", p.colorA)
                s.setVec3("uColorB", p.colorB)
                s.setVec3("uAtmoColor", p.atmoColor)
                s.setVec3("uSunDir", sunDirFromPlanet)
                sphereMesh?.draw()
            }
        }

        // -----------------------------------------------------------------
        // PASS 4: LIT 3D MESHES (Stations, Gates, Asteroids, Ships, Loot)
        // -----------------------------------------------------------------
        litShader?.let { s ->
            s.use()
            s.setMat4("uViewProj", viewProjMat)
            s.setVec3("uSunDir", relSunDir)
            s.setVec3("uSunColor", sys.sunLightColor)
            s.setVec3("uAmbientColor", 0.24f, 0.28f, 0.38f)
            s.setVec3("uTintColor", 1f, 1f, 1f)
            s.setFloat("uEmissive", 0.12f)
            s.setFloat("uFlash", 0f)
            s.setFloat("uSpecular", 0.45f)

            // Space Stations
            for (st in sys.stations) {
                Mat4.composeTRS(
                    st.pos - smoothCamPos,
                    Quat.fromAxisAngle(Vec3.UP, st.spinAngle),
                    Vec3(26f, 26f, 26f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setFloat("uEmissive", 0.22f)
                stationMesh?.draw()
            }

            // Warp Gates
            for (wg in sys.warpGates) {
                val qTilt = Quat.fromAxisAngle(Vec3.RIGHT, 1.5708f) * Quat.fromAxisAngle(Vec3.UP, wg.spinAngle)
                Mat4.composeTRS(
                    wg.pos - smoothCamPos,
                    qTilt,
                    Vec3(24f, 24f, 24f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setVec3("uTintColor", 0.85f + wg.glowColor.x * 0.3f, 0.85f + wg.glowColor.y * 0.3f, 0.9f + wg.glowColor.z * 0.3f)
                s.setFloat("uEmissive", 0.30f)
                warpGateMesh?.draw()
            }

            // Asteroids
            s.setVec3("uTintColor", 1f, 1f, 1f)
            s.setFloat("uEmissive", 0.04f)
            s.setFloat("uSpecular", 0.14f)
            for (ast in sys.asteroids) {
                if (!ast.alive) continue
                if (ast.pos.distanceSqTo(smoothCamPos) > 6500f * 6500f) continue
                Mat4.composeTRS(
                    ast.pos - smoothCamPos,
                    Quat.fromAxisAngle(ast.rotAxis, ast.rotAngle),
                    Vec3(ast.radius, ast.radius, ast.radius),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setFloat("uFlash", ast.hitFlash)
                asteroidMeshes[ast.variant % 3]?.draw()
            }

            // Enemies
            s.setFloat("uSpecular", 0.55f)
            s.setFloat("uEmissive", 0.18f)
            for (e in sys.enemies) {
                if (!e.alive) continue
                Mat4.composeTRS(
                    e.pos - smoothCamPos,
                    e.orientation,
                    Vec3(e.scale, e.scale, e.scale),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                s.setFloat("uFlash", e.hitFlash)
                s.setVec3("uTintColor", if (e.isBoss) Vec3(1.15f, 0.82f, 0.82f) else Vec3.ONE)
                pirateMesh?.draw()
            }

            // Loot Pods
            s.setFloat("uFlash", 0f)
            s.setFloat("uEmissive", 0.55f)
            for (pod in engine.lootPods) {
                val res = pod.resourceType
                if (res != null) {
                    s.setVec3("uTintColor", res.colorR, res.colorG, res.colorB)
                } else {
                    s.setVec3("uTintColor", 1f, 0.85f, 0.25f)
                }
                Mat4.composeTRS(
                    pod.pos - smoothCamPos,
                    Quat.fromAxisAngle(Vec3(0.4f, 1f, 0.2f), pod.spinAngle),
                    Vec3(2.8f, 2.8f, 2.8f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                octaMesh?.draw()
            }

            // Player Ship
            if (engine.cameraMode != CameraMode.COCKPIT) {
                s.setVec3("uTintColor", 1f, 1f, 1f)
                s.setFloat("uFlash", player.hitFlash)
                s.setFloat("uEmissive", 0.22f)
                s.setFloat("uSpecular", 0.65f)
                Mat4.composeTRS(
                    player.pos - smoothCamPos,
                    player.orientation,
                    Vec3(1.2f, 1.2f, 1.2f),
                    modelMat
                )
                s.setMat4("uModel", modelMat)
                val shipMesh = when (player.hullType) {
                    ShipHullType.VANGUARD -> vanguardMesh
                    ShipHullType.TITAN -> titanMesh
                    ShipHullType.PHANTOM -> phantomMesh
                }
                shipMesh?.draw()
            }
        }

        // -----------------------------------------------------------------
        // PASS 5: TRANSLUCENT RINGS, ATMOSPHERES, SHIELDS (Alpha Blend)
        // -----------------------------------------------------------------
        fxShader?.let { fx ->
            fx.use()
            fx.setMat4("uViewProj", viewProjMat)
            fx.setFloat("uTime", engine.totalTime)

            GLES30.glDepthMask(false)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDisable(GLES30.GL_CULL_FACE)

            // Planetary Rings & Atmospheric Halos
            for (p in sys.planets) {
                if (p.hasRings) {
                    val ringQ = Quat.fromAxisAngle(Vec3(0.25f, 0f, 1f), 0.34f)
                    val ringScale = p.radius * 2.25f
                    Mat4.composeTRS(
                        p.pos - smoothCamPos,
                        ringQ,
                        Vec3(ringScale, 1f, ringScale),
                        modelMat
                    )
                    fx.setMat4("uModel", modelMat)
                    fx.setInt("uFxMode", 2)
                    fx.setVec4("uFxColor", p.ringColor.x, p.ringColor.y, p.ringColor.z, 0.72f)
                    ringMesh?.draw()
                }
                // Subtle Fresnel Halo shell
                val haloScale = p.radius * 1.045f
                Mat4.composeTRS(
                    p.pos - smoothCamPos,
                    Quat.IDENTITY,
                    Vec3(haloScale, haloScale, haloScale),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                fx.setVec4("uFxColor", p.atmoColor.x, p.atmoColor.y, p.atmoColor.z, 0.42f)
                sphereMesh?.draw()
            }

            // Player Shield Bubble (visible when hit or boosting)
            if (engine.cameraMode != CameraMode.COCKPIT && player.shield > 0f && (player.hitFlash > 0.05f || engine.boostHeld)) {
                Mat4.composeTRS(
                    player.pos - smoothCamPos,
                    Quat.IDENTITY,
                    Vec3(4.3f, 3.2f, 4.8f),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setInt("uFxMode", 1)
                fx.setVec4("uFxColor", 0.22f, 0.85f, 1.0f, (0.35f + player.hitFlash * 0.5f).coerceAtMost(0.9f))
                sphereMesh?.draw()
            }

            // -----------------------------------------------------------------
            // PASS 6: ADDITIVE FX (Sun Corona, Lasers, Mining Beam, Particles)
            // -----------------------------------------------------------------
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)

            // Sun Corona Halo
            val coronaScale = sys.sunRadius * 1.24f
            Mat4.composeTRS(
                sys.sunPos - smoothCamPos,
                Quat.IDENTITY,
                Vec3(coronaScale, coronaScale, coronaScale),
                modelMat
            )
            fx.setMat4("uModel", modelMat)
            fx.setInt("uFxMode", 1)
            fx.setVec4("uFxColor", sys.starEdgeColor.x, sys.starEdgeColor.y, sys.starEdgeColor.z, 0.55f)
            sphereMesh?.draw()

            // Warp Gate Glowing Portal Core
            fx.setInt("uFxMode", 1)
            for (wg in sys.warpGates) {
                val qTilt = Quat.fromAxisAngle(Vec3.RIGHT, 1.5708f)
                Mat4.composeTRS(
                    wg.pos - smoothCamPos,
                    qTilt,
                    Vec3(35f, 4f, 35f),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", wg.glowColor.x, wg.glowColor.y, wg.glowColor.z, 0.65f)
                sphereMesh?.draw()
            }

            // Laser Bolts & Missiles
            fx.setInt("uFxMode", 0)
            for (proj in engine.projectiles) {
                val dir = proj.vel.normalized()
                val q = Quat.lookRotation(dir, Vec3.UP)
                val sx = if (proj.isMissile) 0.85f else 0.36f
                val sz = if (proj.isMissile) 4.2f else 6.8f
                Mat4.composeTRS(
                    proj.pos - smoothCamPos,
                    q,
                    Vec3(sx, sx, sz),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", proj.color.x * 1.4f, proj.color.y * 1.4f, proj.color.z * 1.4f, 0.95f)
                unitBoxMesh?.draw()
            }

            // Live Mining / Orbital Scan Beam
            val beamTarget = engine.miningBeamTarget
            if (beamTarget != null) {
                val start = player.pos + shipFwd * 2.2f
                val diff = beamTarget - start
                val len = diff.length()
                if (len > 1f) {
                    val mid = (start + beamTarget) * 0.5f
                    val q = Quat.lookRotation(diff.normalized(), Vec3.UP)
                    val pulse = 0.55f + 0.25f * sin(engine.totalTime * 28f)
                    Mat4.composeTRS(
                        mid - smoothCamPos,
                        q,
                        Vec3(pulse, pulse, len),
                        modelMat
                    )
                    fx.setMat4("uModel", modelMat)
                    fx.setVec4("uFxColor", 0.25f, 0.95f, 1.0f, 0.82f)
                    unitBoxMesh?.draw()
                }
            }

            // Particles (Thrusters, Explosions, Sparks, Warp Streaks)
            for (p in engine.particles.particles) {
                if (!p.active) continue
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val q = if (p.streakLength > 1.5f) {
                    Quat.lookRotation(p.vel.normalized(), Vec3.UP)
                } else {
                    Quat.IDENTITY
                }
                Mat4.composeTRS(
                    p.pos - smoothCamPos,
                    q,
                    Vec3(p.size, p.size, p.size * p.streakLength),
                    modelMat
                )
                fx.setMat4("uModel", modelMat)
                fx.setVec4("uFxColor", p.r, p.g, p.b, alpha * 0.9f)
                unitBoxMesh?.draw()
            }

            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glDepthMask(true)
        }
    }
}

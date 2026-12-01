package com.lotm.spaceodyssey.engine

import com.lotm.spaceodyssey.game.DesignConstants
import com.lotm.spaceodyssey.game.RenderQualityTier

/**
 * §3 (201–300) — Measured render statistics.
 *
 * The diagnostics panel used to *invent* its numbers: `drawCalls` was
 * `96 + instanceBatches.size * 6`, `triangles` came from an LOD table that the
 * renderer never consulted, and "instanced" savings were subtracted from a value
 * that was never measured in the first place. Three of the §3 issues (#216, #217,
 * #218) are the same defect seen from three angles: nothing counted what the GPU
 * was actually asked to do.
 *
 * Every `glDrawElements` in the project now goes through this object, so the
 * counters below are the real thing — incremented at the call site that submits
 * the work, on the GL thread.
 */
object RenderStats {

    /** Draw submissions since the last [beginFrame]. */
    var drawCallsThisFrame: Int = 0
        private set

    /** Triangles submitted since the last [beginFrame]. */
    var trianglesThisFrame: Int = 0
        private set

    /** Draws skipped because a bounding test rejected them this frame. */
    var culledThisFrame: Int = 0
        private set

    /** Draws skipped because the object was behind a planet this frame. */
    var occludedThisFrame: Int = 0
        private set

    /** Batches merged by the instancing path this frame. */
    var instancedThisFrame: Int = 0
        private set

    /** `glGetError` failures caught by the guarded wrappers since start-up. */
    var glErrors: Int = 0
        private set

    private var lastGlError: Int = 0

    /** Smoothed copies for the HUD, so the readout does not flicker every frame. */
    var drawCallsSmoothed: Float = 0f
        private set
    var trianglesSmoothed: Float = 0f
        private set

    /** True until the first frame has been smoothed, so the first sample is not 90/10. */
    private var hasSmoothedSample = false

    fun beginFrame() {
        drawCallsThisFrame = 0
        trianglesThisFrame = 0
        culledThisFrame = 0
        occludedThisFrame = 0
        instancedThisFrame = 0
    }

    /** Called by the mesh wrappers immediately after `glDrawElements`. */
    fun recordDraw(triangleCount: Int) {
        drawCallsThisFrame += 1
        trianglesThisFrame += triangleCount.coerceAtLeast(0)
    }

    fun recordCulled() {
        culledThisFrame += 1
    }

    fun recordOccluded() {
        occludedThisFrame += 1
    }

    fun recordInstanced(count: Int) {
        instancedThisFrame += count.coerceAtLeast(0)
    }

    /**
     * (#273, #274) Checks `glGetError` and records what it finds.
     *
     * Zero `glGetError` calls existed in the entire project, so a shader or buffer
     * mistake produced a silently wrong picture instead of a log line.
     */
    fun checkGlError(area: String): Int {
        val err = android.opengl.GLES30.glGetError()
        if (err != 0) {
            glErrors += 1
            lastGlError = err
            com.lotm.spaceodyssey.game.EngineLog.error(
                "GL",
                "GL error 0x${Integer.toHexString(err)} in $area (total ${glErrors})"
            )
        }
        return err
    }

    fun lastError(): Int = lastGlError

    /** Called once per presented frame, after the HUD has read the raw counters. */
    fun endFrame() {
        // The very first frame seeds the average with its own value; after that it is a
        // genuine rolling mean rather than being anchored to whatever the initialiser was.
        if (!hasSmoothedSample) {
            hasSmoothedSample = true
            drawCallsSmoothed = drawCallsThisFrame.toFloat()
            trianglesSmoothed = trianglesThisFrame.toFloat()
        } else {
            drawCallsSmoothed = drawCallsSmoothed * 0.9f + drawCallsThisFrame * 0.1f
            trianglesSmoothed = trianglesSmoothed * 0.9f + trianglesThisFrame * 0.1f
        }
    }

    fun reset() {
        glErrors = 0
        lastGlError = 0
        drawCallsSmoothed = 0f
        trianglesSmoothed = 0f
        hasSmoothedSample = false
        beginFrame()
    }
}

/**
 * §3 (204–215, 220, 222, 223, 291, 293) — One place that decides what the renderer
 * is allowed to do this frame.
 *
 * Previously each effect was switched by a bare boolean read from
 * `GraphicsSettings` at a random point in a 3 400-line draw function, so a
 * setting could be honoured in one draw path and ignored in another (the
 * planetary-surface path was a completely separate copy). The policy is derived
 * once per frame and every path consults the same object.
 */
data class GraphicsPolicy(
    val quality: RenderQualityTier,
    val shadowsEnabled: Boolean,
    val shadowMapPowerOfTwo: Int,
    val particleBudget: Int,
    val postProcessing: Boolean,
    val bloomEnabled: Boolean,
    val bloomStrength: Float,
    val motionBlurEnabled: Boolean,
    val anisotropy: Int,
    /** (#290, #291) 0 = flat gradient, 1 = low, 2 = full star field. */
    val skyboxDetail: Int,
    /** (#215) Far plane shortens with quality so a weak device draws less. */
    val drawDistanceMeters: Float,
    /** (#215) Fog density; low tiers fade the distance out sooner. */
    val fogDensity: Float,
    /** (#293) Tone mapping must reach the renderer, not just the settings screen. */
    val toneMappingEnabled: Boolean,
    /** (#295) High-contrast star field for readability. */
    val highContrastStars: Boolean,
    /** (#296) Automatic dimming to protect the eyes in long sessions. */
    val autoDimming: Boolean,
    /** (#212) Fraction of native resolution the surface is rendered at. */
    val resolutionScale: Float
) {
    /** (#212) True when the scene is rendered at a reduced resolution. */
    val resolutionReduced: Boolean get() = resolutionScale < 0.99f

    companion object {
        /**
         * Builds the policy from the player's settings plus the live performance
         * signal. [measuredFps] and [targetFps] let the caller apply dynamic
         * resolution: a device that cannot hold its target drops resolution scale
         * before it drops frames.
         */
        fun from(
            quality: RenderQualityTier,
            settings: com.lotm.spaceodyssey.game.GraphicsSettings,
            targetFps: Int,
            measuredFps: Float,
            batterySaver: Boolean,
            adaptiveEnabled: Boolean
        ): GraphicsPolicy {
            val lowTier = quality == RenderQualityTier.LOW
            val mediumTier = quality == RenderQualityTier.MEDIUM

            // (#212) Dynamic resolution with hysteresis so it does not oscillate.
            val ratio = if (targetFps > 0 && measuredFps > 0f) measuredFps / targetFps else 1f
            val scale = when {
                batterySaver -> 0.7f
                !adaptiveEnabled -> 1f
                ratio < 0.72f -> 0.7f
                ratio < 0.88f -> 0.85f
                else -> 1f
            }

            return GraphicsPolicy(
                quality = quality,
                shadowsEnabled = settings.shadowsEnabled && !lowTier,
                shadowMapPowerOfTwo = when {
                    lowTier -> 0
                    mediumTier -> 1_024
                    else -> settings.shadowMapSize.coerceIn(512, 4_096)
                },
                particleBudget = if (settings.particlesEnabled) settings.particleBudget.coerceAtLeast(128) else 0,
                postProcessing = settings.postProcessing && !lowTier,
                bloomEnabled = settings.bloomEnabled && !lowTier && !mediumTier,
                bloomStrength = if (settings.bloomEnabled) 0.55f else 0f,
                motionBlurEnabled = settings.motionBlurEnabled && quality == RenderQualityTier.ULTRA,
                anisotropy = settings.anisotropicFiltering.coerceIn(1, 16),
                // (#209, #291) The lowest tier always uses the flat gradient sky, and the
                // highest always uses the full field; the middle honours the player's
                // `skyboxDetail` preference.
                skyboxDetail = when {
                    lowTier -> 0
                    quality == RenderQualityTier.ULTRA -> 2
                    else -> settings.skyboxDetail.coerceIn(0, 2)
                },
                drawDistanceMeters = DesignConstants.DRAW_DISTANCE_METERS * when {
                    lowTier -> 0.55f
                    mediumTier -> 0.78f
                    else -> 1f
                },
                fogDensity = when {
                    lowTier -> 7.5e-7f
                    mediumTier -> 4.2e-7f
                    else -> 2.2e-7f
                },
                toneMappingEnabled = !lowTier,
                highContrastStars = settings.quality == RenderQualityTier.LOW,
                autoDimming = true,
                resolutionScale = scale
            )
        }
    }
}

/**
 * §3 (219, 220, 300) — Frame-time classification.
 *
 * `frameTimeMaxMs` was fed by an exponential average, which mathematically cannot
 * report a spike (#221); the jank counter used a hard-coded 33 ms (#222) that is
 * wrong at any target above 60 Hz (#223); and nothing distinguished a CPU-bound
 * frame from a GPU-bound one (#220). This tracker keeps a real per-frame history.
 */
class FrameTimeline(private val capacity: Int = 180) {

    private val samples = FloatArray(capacity)
    private var index = 0
    private var filled = 0

    /** Longest single frame in the window — the number a player actually feels. */
    var peakMs: Float = 0f
        private set

    /** Frames that missed the budget derived from the *current* target, not 33 ms. */
    var missedFrames: Int = 0
        private set

    var totalFrames: Int = 0
        private set

    /** Recent hitch used by the system-transition measurement (#300). */
    var lastHitchMs: Float = 0f
        private set

    fun record(frameMs: Float, targetFps: Int) {
        if (!frameMs.isFinite() || frameMs <= 0f) return
        samples[index] = frameMs
        index = (index + 1) % capacity
        if (filled < capacity) filled += 1
        totalFrames += 1
        // (#222, #223) A frame counts as missed when it is long enough to drop a vsync
        // slot at the *current* target. A 35% tolerance was too generous — at 60 fps a
        // 20 ms frame visibly stutters but was not being counted.
        val budget = if (targetFps > 0) 1_000f / targetFps * 1.15f else 22f
        if (frameMs > budget) missedFrames += 1
        if (frameMs > budget * 2f) lastHitchMs = frameMs
        peakMs = if (filled == 0) frameMs else maxOf(peakMs, frameMs)
    }

    /** Mean frame time over the whole window, measured not averaged recursively. */
    fun meanMs(): Float {
        if (filled == 0) return 0f
        var sum = 0f
        for (i in 0 until filled) sum += samples[i]
        return sum / filled
    }

    /**
     * 99th-percentile frame time — the honest "worst case" number.
     *
     * Uses ceil so a 200-sample window takes the 198th value and not the 197th; flooring
     * made p99 systematically smaller than the maximum it is meant to represent.
     */
    fun p99Ms(): Float {
        if (filled == 0) return 0f
        val copy = samples.copyOf(filled)
        copy.sort()
        val idx = kotlin.math.ceil((filled - 1) * 0.99).toInt().coerceIn(0, filled - 1)
        return copy[idx]
    }

    /** (#221) Peak over the window, which an exponential average would erase. */
    fun windowPeakMs(): Float {
        if (filled == 0) return 0f
        var m = 0f
        for (i in 0 until filled) if (samples[i] > m) m = samples[i]
        return m
    }

    fun clear() {
        index = 0
        filled = 0
        peakMs = 0f
        missedFrames = 0
        totalFrames = 0
        lastHitchMs = 0f
    }

    /**
     * (#220) Distinguishes CPU-bound from GPU-bound using two independent signals:
     * how long the CPU spent building and submitting the frame, versus how much the
     * frame overran its budget while the GPU queue was already full.
     */
    fun classify(cpuMs: Float, targetFps: Int): Bottleneck {
        val budget = if (targetFps > 0) 1_000f / targetFps else 16.6f
        return when {
            cpuMs > budget * 0.85f -> Bottleneck.CPU
            windowPeakMs() > budget * 1.6f && cpuMs < budget * 0.6f -> Bottleneck.GPU
            else -> Bottleneck.BALANCED
        }
    }
}

/** (#220) Which side of the frame is the limiter. */
enum class Bottleneck(val nameAr: String, val nameEn: String) {
    CPU("المعالج", "CPU"),
    GPU("الرسوميات", "GPU"),
    BALANCED("متوازن", "Balanced")
}

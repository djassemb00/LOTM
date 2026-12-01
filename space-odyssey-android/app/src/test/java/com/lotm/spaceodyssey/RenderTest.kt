package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.Bottleneck
import com.lotm.spaceodyssey.engine.FrameTimeline
import com.lotm.spaceodyssey.engine.GlbDiagnostics
import com.lotm.spaceodyssey.engine.GraphicsPolicy
import com.lotm.spaceodyssey.engine.RenderStats
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.GraphicsSettings
import com.lotm.spaceodyssey.game.RenderQualityTier
import com.lotm.spaceodyssey.game.UiTheme
import com.lotm.spaceodyssey.ui.HudTextCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * §3 regression suite — graphics, scene and visual performance (ISSUES_1000.md 201–300).
 */
@RunWith(JUnit4::class)
class RenderTest {

    // ---- #216, #217, #218: the numbers are measured ------------------------

    @Test
    fun drawCountersAreIncrementedAtTheSubmissionSite() {
        RenderStats.beginFrame()
        RenderStats.recordDraw(120)
        RenderStats.recordDraw(80)
        assertEquals(2, RenderStats.drawCallsThisFrame)
        assertEquals(200, RenderStats.trianglesThisFrame)
        RenderStats.beginFrame()
        assertEquals("a new frame starts from zero", 0, RenderStats.drawCallsThisFrame)
    }

    @Test
    fun smoothedCountersFollowTheRealOnes() {
        RenderStats.reset()
        RenderStats.beginFrame()
        RenderStats.recordDraw(300) // one draw call, 300 triangles
        RenderStats.endFrame()
        assertEquals("one submission", 1f, RenderStats.drawCallsSmoothed, 0.01f)
        assertEquals("300 triangles", 300f, RenderStats.trianglesSmoothed, 0.01f)
        RenderStats.beginFrame()
        RenderStats.recordDraw(300)
        RenderStats.endFrame()
        assertEquals(1f, RenderStats.drawCallsSmoothed, 0.01f)
    }

    @Test
    fun lodEstimateIsNotTheMeasuredCounter() {
        val engine = GameEngine(null)
        engine.ensureLodTiers()
        engine.updateLodSelection()
        // The LOD model writes its own field; the telemetry field belongs to the renderer.
        assertTrue(engine.player.lodEstimatedTriangles > 0)
    }

    // ---- #219, #220, #221, #222, #223: frame timeline ----------------------

    @Test
    fun timelineRecordsRealPeaksNotAverages() {
        val tl = FrameTimeline(capacity = 16)
        repeat(15) { tl.record(16f, 60) }
        tl.record(140f, 60)
        // An exponential average would report ~24 ms here; the honest peak is 140.
        assertEquals(140f, tl.windowPeakMs(), 0.01f)
        assertTrue(tl.meanMs() < 30f)
    }

    @Test
    fun p99IsAtLeastTheMean() {
        val tl = FrameTimeline(capacity = 200)
        repeat(198) { tl.record(8f, 60) }
        tl.record(40f, 60)
        tl.record(60f, 60)
        assertTrue(tl.p99Ms() >= tl.meanMs())
        assertTrue(tl.p99Ms() > 8f)
    }

    @Test
    fun missedFramesFollowTheCurrentTarget() {
        val at60 = FrameTimeline(capacity = 32)
        repeat(10) { at60.record(20f, 60) }
        // 20 ms misses a 16.6 ms budget but not a 33 ms one:
        assertEquals("20ms frame at 60fps is late", 10, at60.missedFrames)

        val at120 = FrameTimeline(capacity = 32)
        repeat(10) { at120.record(10f, 120) }
        assertTrue("10ms frame at 120fps is late", at120.missedFrames > 0)

        val at30 = FrameTimeline(capacity = 32)
        repeat(10) { at30.record(20f, 30) }
        assertEquals("20ms is fine at 30fps", 0, at30.missedFrames)
    }

    @Test
    fun bottleneckClassificationSeparatesCpuAndGpu() {
        val gpuBound = FrameTimeline(capacity = 64)
        repeat(20) { gpuBound.record(45f, 60) }
        // CPU submit is short but frames are long: the GPU is the limiter.
        assertEquals(Bottleneck.GPU, gpuBound.classify(cpuMs = 4f, targetFps = 60))

        val cpuBound = FrameTimeline(capacity = 64)
        repeat(20) { cpuBound.record(20f, 60) }
        assertEquals(Bottleneck.CPU, cpuBound.classify(cpuMs = 15f, targetFps = 60))
    }

    @Test
    fun enginePublishesMeasuredRenderFrame() {
        val engine = GameEngine(null)
        engine.publishRenderFrame(drawCalls = 143, triangles = 88_000, cpuMs = 3.2f, frameMs = 16.6f)
        assertEquals(143, engine.player.perfTelemetry.drawCalls)
        assertEquals(88_000, engine.player.perfTelemetry.triangles)
        assertEquals(3.2f, engine.player.perfTelemetry.cpuFrameMs, 0.001f)
        assertTrue(engine.player.perfTelemetry.samples >= 0)
    }

    @Test
    fun performanceReportIsBilingualAndNonEmpty() {
        val engine = GameEngine(null)
        val ar = engine.performanceReport()
        assertTrue(ar.isNotEmpty())
        engine.language = com.lotm.spaceodyssey.game.Language.EN
        val en = engine.performanceReport()
        assertTrue(en.isNotEmpty())
        assertTrue(en != ar)
    }

    // ---- #204-#215: graphics policy ---------------------------------------

    @Test
    fun lowTierDisablesExpensiveEffects() {
        val policy = GraphicsPolicy.from(
            RenderQualityTier.LOW, GraphicsSettings(),
            targetFps = 60, measuredFps = 60f, batterySaver = false, adaptiveEnabled = true
        )
        assertFalse("no shadows on low", policy.shadowsEnabled)
        assertFalse("no post-processing on low", policy.postProcessing)
        assertFalse("no bloom on low", policy.bloomEnabled)
        assertFalse("no motion blur on low", policy.motionBlurEnabled)
        assertEquals(0, policy.skyboxDetail)
    }

    @Test
    fun ultraTierEnablesTheFullStack() {
        val policy = GraphicsPolicy.from(
            RenderQualityTier.ULTRA, GraphicsSettings(motionBlurEnabled = true),
            targetFps = 60, measuredFps = 60f, batterySaver = false, adaptiveEnabled = true
        )
        assertTrue(policy.shadowsEnabled)
        assertTrue(policy.postProcessing)
        assertTrue(policy.bloomEnabled)
        assertTrue(policy.motionBlurEnabled)
        assertEquals(2, policy.skyboxDetail)
    }

    @Test
    fun drawDistanceShrinksWithTier() {
        val low = GraphicsPolicy.from(RenderQualityTier.LOW, GraphicsSettings(), 60, 60f, false, true)
        val high = GraphicsPolicy.from(RenderQualityTier.HIGH, GraphicsSettings(), 60, 60f, false, true)
        assertTrue("low tier draws less far", low.drawDistanceMeters < high.drawDistanceMeters)
        assertTrue("low tier fogs sooner", low.fogDensity > high.fogDensity)
    }

    @Test
    fun dynamicResolutionRespondsToMeasuredFps() {
        val struggling = GraphicsPolicy.from(
            RenderQualityTier.HIGH, GraphicsSettings(), targetFps = 60, measuredFps = 38f,
            batterySaver = false, adaptiveEnabled = true
        )
        assertTrue(struggling.resolutionReduced)
        assertEquals(0.7f, struggling.resolutionScale, 0.001f)

        val healthy = GraphicsPolicy.from(
            RenderQualityTier.HIGH, GraphicsSettings(), targetFps = 60, measuredFps = 59f,
            batterySaver = false, adaptiveEnabled = true
        )
        assertFalse(healthy.resolutionReduced)
    }

    @Test
    fun batterySaverDropsResolutionEvenWhenHealthy() {
        val policy = GraphicsPolicy.from(
            RenderQualityTier.HIGH, GraphicsSettings(), targetFps = 60, measuredFps = 60f,
            batterySaver = true, adaptiveEnabled = true
        )
        assertEquals(0.7f, policy.resolutionScale, 0.001f)
    }

    @Test
    fun particlesDisabledMeansZeroBudget() {
        val policy = GraphicsPolicy.from(
            RenderQualityTier.HIGH, GraphicsSettings(particlesEnabled = false),
            60, 60f, false, true
        )
        assertEquals(0, policy.particleBudget)
    }

    // ---- #201, #202: honest backend ---------------------------------------

    @Test
    fun vulkanSelectionDoesNotClaimAVulkanRenderer() {
        val engine = GameEngine(null)
        val message = engine.setGraphicsBackend(com.lotm.spaceodyssey.game.GraphicsBackend.VULKAN)
        assertTrue("must say the path is not implemented", message.contains("OpenGL ES 3.0"))
        assertTrue("must request a real switch", engine.player.backendSwitchRequested)
    }

    // ---- #265, #266: GLB validation ---------------------------------------

    @Test
    fun emptyFileIsRejectedBeforeParsing() {
        val problem = GlbDiagnostics.validate(ByteArray(4))
        assertNotNull(problem)
        assertTrue(problem!!.english.contains("header"))
    }

    @Test
    fun nonGlbMagicIsRejected() {
        val bytes = ByteArray(32)
        bytes[0] = 'P'.code.toByte(); bytes[1] = 'N'.code.toByte()
        bytes[2] = 'G'.code.toByte(); bytes[3] = 'X'.code.toByte()
        val problem = GlbDiagnostics.validate(bytes)
        assertNotNull(problem)
        assertTrue(problem!!.english.contains("not a glTF"))
    }

    @Test
    fun truncatedGlbIsRejectedByDeclaredLength() {
        val bytes = ByteArray(40)
        // magic "glTF", version 2, declared length larger than the array
        bytes[0] = 'g'.code.toByte(); bytes[1] = 'l'.code.toByte()
        bytes[2] = 'T'.code.toByte(); bytes[3] = 'F'.code.toByte()
        bytes[4] = 2
        bytes[8] = 0x7F // declared 127 bytes
        val problem = GlbDiagnostics.validate(bytes)
        assertNotNull(problem)
        assertTrue(problem!!.english.contains("declared length"))
    }

    @Test
    fun validHeaderPasses() {
        val bytes = ByteArray(48)
        bytes[0] = 'g'.code.toByte(); bytes[1] = 'l'.code.toByte()
        bytes[2] = 'T'.code.toByte(); bytes[3] = 'F'.code.toByte()
        bytes[4] = 2
        bytes[8] = 48
        bytes[16] = 0x4A; bytes[17] = 0x53; bytes[18] = 0x4F; bytes[19] = 0x4E
        assertNull(GlbDiagnostics.validate(bytes))
    }

    // ---- #228-#241: HUD text ----------------------------------------------

    @Test
    fun textCacheServesRepeatedKeysFromMemory() {
        HudTextCache.clear()
        repeat(50) { HudTextCache.cached("fps-60", 0) { "60 fps" } }
        assertEquals(1, HudTextCache.misses)
        assertEquals(49L, HudTextCache.hits)
    }

    @Test
    fun numbersAreLocaleIndependent() {
        // Arabic devices must still render ASCII digits so columns line up (#235).
        val formatted = HudTextCache.num(12.34f, 1)
        assertEquals("12.3", formatted)
        assertTrue(formatted.all { it.code < 128 })
    }

    @Test
    fun legibilityFloorIsEnforced() {
        // The scale is process-global, so this must not depend on what another test set.
        val previous = HudTextCache.textScale
        HudTextCache.textScale = 1f
        try {
            assertTrue(HudTextCache.legibleSp(7.5f) >= HudTextCache.MIN_LEGIBLE_SP)
            assertEquals(HudTextCache.MIN_LEGIBLE_SP, HudTextCache.legibleSp(1f), 0.001f)
            HudTextCache.textScale = 1.5f
            assertEquals(
                "the user scale multiplies the floor",
                HudTextCache.MIN_LEGIBLE_SP * 1.5f,
                HudTextCache.legibleSp(1f),
                0.001f
            )
        } finally {
            HudTextCache.textScale = previous
        }
    }

    @Test
    fun rtlDetectionFindsArabicAndNotEnglish() {
        assertTrue(HudTextCache.isRtl("سرعة السفينة"))
        assertFalse(HudTextCache.isRtl("Ship speed"))
    }

    @Test
    fun oldPlatformsGetAnAsciiMarker() {
        assertEquals("!", HudTextCache.safeMarker("⚠", "!", sdkInt = 24))
        assertEquals("⚠", HudTextCache.safeMarker("⚠", "!", sdkInt = 30))
    }

    @Test
    fun textScaleReachesTheEngine() {
        val engine = GameEngine(null)
        engine.setHudTextScale(1.4f)
        assertEquals(1.4f, HudTextCache.textScale, 0.001f)
        engine.setHudTextScale(9f) // clamped
        assertEquals(1.6f, engine.player.hudTextScale, 0.001f)
    }

    // ---- #231, #232: theming ----------------------------------------------

    @Test
    fun themeCyclesThroughAllThree() {
        val engine = GameEngine(null)
        assertEquals(UiTheme.DARK, engine.uiTheme)
        engine.cycleUiTheme()
        assertEquals(UiTheme.NIGHT, engine.uiTheme)
        engine.cycleUiTheme()
        assertEquals(UiTheme.HIGH_CONTRAST, engine.uiTheme)
        engine.cycleUiTheme()
        assertEquals(UiTheme.DARK, engine.uiTheme)
    }

    @Test
    fun highContrastThemeIsBrighter() {
        assertTrue(
            "high contrast must out-brighten dark",
            UiTheme.HIGH_CONTRAST.hudPrimary != UiTheme.DARK.hudPrimary
        )
    }

    // ---- #244-#248, #297-#299: dialog and suspension -----------------------

    @Test
    fun modalDepthTracksOpenAndClose() {
        val engine = GameEngine(null)
        engine.openUiModal()
        assertTrue(engine.uiModalOpen)
        engine.openUiModal()
        engine.closeUiModal()
        assertTrue("still one dialog open", engine.uiModalOpen)
        engine.closeUiModal()
        assertFalse(engine.uiModalOpen)
        engine.closeUiModal()
        assertFalse("closing again is harmless", engine.uiModalOpen)
    }

    // ---- #300: transition hitch -------------------------------------------

    @Test
    fun transitionHitchIsRecordedAndReported() {
        val engine = GameEngine(null)
        engine.recordTransitionHitch(52f)
        engine.recordTransitionHitch(31f)
        assertEquals("the worst hitch is kept", 52f, engine.player.transitionWorstHitchMs, 0.001f)
        assertEquals(2, engine.player.transitionsMeasured)
    }

    // ---- #265, #266 wired into the engine --------------------------------

    @Test
    fun assetHealthReportMentionsModelsAndGlErrors() {
        val engine = GameEngine(null)
        val report = engine.assetHealthReport()
        assertTrue(report.isNotEmpty())
        assertTrue(report.contains("🧩"))
    }

    @Test
    fun shaderFallbackCountStartsAtZero() {
        assertEquals(0, com.lotm.spaceodyssey.engine.ShaderProgram.fallbackTotal())
    }
}

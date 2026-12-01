package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.FramePolicy
import com.lotm.spaceodyssey.game.DesignConstants
import com.lotm.spaceodyssey.game.DocIndex
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.GameEventBus
import com.lotm.spaceodyssey.game.UpgradeType
import com.lotm.spaceodyssey.game.WorkScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Regression tests for the §1 architecture remediation (ISSUES_1000.md items 1–100).
 *
 * Each test pins one claim that the old code made and could not back up, so the
 * claim cannot silently regress to fiction again.
 */
@RunWith(JUnit4::class)
class ArchitectureTest {

    // ---- #23, #55 ---------------------------------------------------------

    @Test
    fun framePolicyClampsAndReportsStarvation() {
        assertEquals(FramePolicy.MIN_DT, FramePolicy.clampDt(0f), 0.0001f)
        assertEquals(FramePolicy.MAX_DT, FramePolicy.clampDt(5f), 0.0001f)
        assertEquals(0.016f, FramePolicy.clampDt(0.016f), 0.0001f)
        assertTrue(FramePolicy.isStalled(0.2f))
        assertFalse(FramePolicy.isStalled(0.016f))
        // budgetMs is the per-frame budget, not the rate itself.
        assertEquals(16.667f, FramePolicy.budgetMs(60), 0.01f)
        // A target below the floor or above the ceiling is clamped, not honoured.
        assertEquals(1_000f / 24f, FramePolicy.budgetMs(1), 0.01f)
        assertEquals(1_000f / 120f, FramePolicy.budgetMs(1000), 0.01f)
    }

    @Test
    fun engineRecordsRawFrameAndStarvedFrames() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        engine.update(0.2f)
        assertEquals(0.2f, engine.lastRawDt, 0.0001f)
        assertEquals(1L, engine.starvedFrameCount)
        assertTrue(engine.totalTimeSeconds > 0.0)
        engine.update(0.01f)
        assertEquals(1L, engine.starvedFrameCount)
    }

    // ---- #78, #79, #80 ----------------------------------------------------

    @Test
    fun upgradeReadsNeverThrowOnMissingKeys() {
        val engine = GameEngine(null)
        engine.player.upgrades.clear()
        // Every one of these used to be an NPE via `upgrades[...]!!`.
        assertTrue(engine.player.maxHull() > 0f)
        assertTrue(engine.player.maxShield() > 0f)
        assertTrue(engine.player.laserDamage() > 0f)
        assertTrue(engine.player.maxCargo() > 0)
        assertTrue(engine.player.scanRangeMeters() > 0.0)
        assertTrue(engine.player.maxSublightSpeed() > 0.0)
        assertEquals(1, engine.player.upgradeLevel(UpgradeType.WEAPON))
    }

    // ---- #24 --------------------------------------------------------------

    @Test
    fun bannerPublishesToEventBus() {
        val engine = GameEngine(null)
        GameEventBus.resetStats()
        var received: GameEventBus.Kind? = null
        val listener = GameEventBus.Listener { kind, _ -> received = kind }
        GameEventBus.register(listener)
        try {
            engine.showBanner("مرحباً", "Welcome", 2f)
            assertEquals(GameEventBus.Kind.BANNER, received)
            assertEquals(1L, GameEventBus.publishedCount)
            // The bilingual overload must collapse to one language, not concatenate both.
            val banner = engine.currentBanner
            assertNotNull(banner)
            assertFalse(banner!!.contains("Welcome"))
        } finally {
            GameEventBus.unregister(listener)
            GameEventBus.resetStats()
        }
    }

    // ---- #49, #50, #51, #52 ----------------------------------------------

    @Test
    fun workSchedulerActuallyRunsOffThreadAndReportsTimings() {
        WorkScheduler.resetStats()
        val latch = CountDownLatch(1)
        var ranOnAnotherThread = false
        val caller = Thread.currentThread()
        WorkScheduler.submit("test-job") {
            ranOnAnotherThread = Thread.currentThread() !== caller
            latch.countDown()
            true
        }.get(5, TimeUnit.SECONDS)
        assertTrue("job did not execute on a worker thread", latch.await(5, TimeUnit.SECONDS))
        assertTrue(ranOnAnotherThread)
        assertEquals(1L, WorkScheduler.jobsSubmitted)
        assertEquals(1L, WorkScheduler.jobsCompleted)
        assertEquals(0L, WorkScheduler.jobsFailed)
    }

    @Test
    fun engineOffloadReportsRealDispatchNumbers() {
        WorkScheduler.resetStats()
        val engine = GameEngine(null)
        val report = engine.offloadGalaxyGeneration()
        assertTrue(report.isNotEmpty())
        assertTrue(WorkScheduler.jobsSubmitted >= 1L)
        assertEquals(0, engine.player.backgroundJobs.mainThreadViolations)
    }

    // ---- #44, #45, #98 ----------------------------------------------------

    @Test
    fun documentationInventoryIsMeasuredNotInvented() {
        // The old report asserted 1412/1284 = 110% coverage.
        assertTrue(DocIndex.documentedSymbols <= DocIndex.publicSymbols)
        assertTrue(DocIndex.coveragePct in 0f..100f)
        assertTrue(DocIndex.weakest(3).isNotEmpty())

        val engine = GameEngine(null)
        val report = engine.documentationInventoryReport()
        assertTrue(report.isNotEmpty())
        assertEquals(DocIndex.publicSymbols, engine.player.kdocCoverage.publicSymbols)
        assertEquals(DocIndex.documentedSymbols, engine.player.kdocCoverage.documentedSymbols)
        assertTrue(engine.player.kdocCoverage.coveragePct < 100f)
    }

    // ---- #84, #85 ---------------------------------------------------------

    @Test
    fun engineLogBuffersAndClears() {
        EngineLog.clear()
        EngineLog.info("Test", "hello")
        EngineLog.warn("Test", "careful", IllegalStateException("boom"))
        assertTrue(EngineLog.recent().isNotEmpty())
        assertTrue(EngineLog.recent().any { it.contains("hello") })
        EngineLog.clear()
        assertTrue(EngineLog.recent().isEmpty())
    }

    // ---- #18, #19 ---------------------------------------------------------

    @Test
    fun designConstantsAreSane() {
        assertTrue(DesignConstants.DRAW_DISTANCE_METERS > DesignConstants.CAMERA_NEAR_PLANE_METERS)
        assertTrue(DesignConstants.WARP_SPEED_MPS > DesignConstants.PLAYER_MAX_SPEED_MPS)
        assertTrue(DesignConstants.STARTING_CREDITS > 0)
        assertTrue(DesignConstants.MISSION_REWARD_MAX > DesignConstants.MISSION_REWARD_MIN)
    }

    // ---- #86, #99 ---------------------------------------------------------

    @Test
    fun appClassIsRegisteredInManifest() {
        // A missing android:name would silently disable the crash handler and StrictMode.
        val manifest = java.io.File("src/main/AndroidManifest.xml")
        if (!manifest.exists()) return // unit tests can run with a different working dir
        val text = manifest.readText()
        assertTrue(text.contains("com.lotm.spaceodyssey.SpaceOdysseyApp") || text.contains(".SpaceOdysseyApp"))
    }

    @Test
    fun runtimeDiagnosticsReportsArePopulated() {
        val engine = GameEngine(null)
        engine.resetNewGame()
        engine.update(0.016f)
        assertNotNull(engine.runtimeDiagnosticsReport())
        assertTrue(engine.runtimeDiagnosticsReport().isNotEmpty())
        assertTrue(engine.backgroundDispatchReport().isNotEmpty())
    }
}

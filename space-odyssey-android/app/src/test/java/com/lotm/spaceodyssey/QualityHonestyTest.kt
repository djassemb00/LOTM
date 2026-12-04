package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

class QualityHonestyTest {
    private fun engine() = GameEngine(soundEngine = null).apply { language = Language.EN }

    @Test fun inAppButtonCannotAttestCiOrDeviceTestCounts() {
        val e = engine()
        e.player.testSuites.add(TestSuiteState("old", "قديم", "Old", "UNIT", tests = 42, passed = 42))
        val report = e.runAutomatedTests()
        assertTrue(report.contains("no tests executed"))
        assertTrue(report.contains("not measured"))
        assertFalse(report.contains("42"))
        assertTrue(e.player.testSuites.isEmpty())
    }

    @Test fun soakRequestNeverCompletesWorkOrInventsMetrics() {
        val e = engine()
        e.player.stressTest.apply { passed = true; completedRuns = 4; simulatedHours = 10f }
        repeat(2) {
            assertTrue(e.runStressTest(10f).contains("no hours or frames executed"))
            val s = e.player.stressTest
            assertFalse(s.running)
            assertFalse(s.passed)
            assertEquals(0, s.completedRuns)
            assertEquals(0f, s.simulatedHours, 0f)
            assertEquals(0L, s.framesSimulated)
            assertEquals(-1.0, s.numericDrift, 0.0)
            assertEquals(-1f, s.memoryGrowthMb, 0f)
            assertEquals(-1, s.resourceLeaks)
        }
    }

    @Test fun nonfiniteDurationsDoNotPoisonTarget() {
        val e = engine()
        for (hours in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -5f, 100f)) {
            e.runStressTest(hours)
            assertTrue(e.player.stressTest.targetHours.isFinite())
            assertTrue(e.player.stressTest.targetHours in 1f..10f)
        }
    }

    @Test fun importedProgressCannotRestoreExecutionEvidence() {
        val e = engine()
        e.player.stressTest.passed = true
        e.player.testSuites.add(TestSuiteState("old", "", "", "UNIT", tests = 42, passed = 42))
        SaveManager.deserializeState("""{"perfStressRuns":100,"perfStressHours":10,"perfTestSuites":[{"tests":42,"passed":42}]}""", e)
        assertTrue(e.player.testSuites.isEmpty())
        assertEquals(0, e.player.stressTest.completedRuns)
        assertEquals(0f, e.player.stressTest.simulatedHours, 0f)
        assertFalse(e.player.stressTest.passed)
    }
}

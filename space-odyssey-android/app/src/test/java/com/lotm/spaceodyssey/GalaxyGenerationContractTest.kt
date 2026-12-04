package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.game.*
import org.junit.Assert.*
import org.junit.Test

/** Bounded deterministic sample, not a proof over all seeds or a rendering test. */
class GalaxyGenerationContractTest {
    private val sectors = listOf(Triple(0, 0, 0), Triple(1, 0, 2), Triple(-2, 0, 1),
        Triple(3, -1, -4), Triple(-5, 1, 7), Triple(8, 0, -3))

    private fun summaryFingerprint(s: StarSummary): List<Any> = listOf(
        s.seed, s.nameAr, s.nameEn, s.spectralClass, s.starKind,
        s.galPosLy.x, s.galPosLy.y, s.galPosLy.z, s.sunRadiusMeters,
        s.massSolar, s.tempKelvin, s.luminositySolar, s.ageBillionYears)

    private fun systemFingerprint(s: StarSystem): List<Any> = listOf(
        s.seed, s.id, s.nameAr, s.nameEn, s.starKind, s.sunRadiusMeters,
        s.planets.map { listOf(it.id, it.radiusMeters, it.orbitRadiusMeters) },
        s.stations.map { it.id })

    @Test fun sectorSummariesRepeatRegardlessOfInterleavedRequests() {
        val first = sectors.map { (x, y, z) -> ProceduralGalaxy.generateSectorStars(x, y, z).map(::summaryFingerprint) }
        sectors.reversed().forEach { (x, y, z) -> ProceduralGalaxy.generateSectorStars(x, y, z) }
        val second = sectors.map { (x, y, z) -> ProceduralGalaxy.generateSectorStars(x, y, z).map(::summaryFingerprint) }
        assertEquals(first, second)
        assertTrue(first.all { it.isNotEmpty() }) // No vacuous determinism check.
    }

    @Test fun sampledStarsStayWithinSectorAndHaveFinitePositiveStarProperties() {
        val size = AstronomicalUnits.SECTOR_SIZE_LY
        for ((x, y, z) in sectors) {
            val stars = ProceduralGalaxy.generateSectorStars(x, y, z)
            assertTrue(stars.size in 1..16)
            assertEquals(stars.size, stars.map { it.seed }.toSet().size)
            for (s in stars) {
                assertTrue(s.galPosLy.x >= x * size && s.galPosLy.x < (x + 1) * size)
                assertTrue(s.galPosLy.y >= y * size && s.galPosLy.y < (y + 1) * size)
                assertTrue(s.galPosLy.z >= z * size && s.galPosLy.z < (z + 1) * size)
                assertTrue(s.sunRadiusMeters.isFinite() && s.sunRadiusMeters > 0)
                assertTrue(s.massSolar.isFinite() && s.massSolar > 0)
                assertTrue(s.tempKelvin > 0)
                assertTrue(s.nameEn.isNotBlank() && s.nameAr.isNotBlank())
            }
        }
    }

    @Test fun emptyOutsideGalaxyIsIntentionalNotAStarlessSystem() {
        assertEquals(0.0, ProceduralGalaxy.sampleGalaxyDensity(100_000.0, 0.0, 0.0), 0.0)
        assertTrue(ProceduralGalaxy.generateSectorStars(1_000_000, 0, 1_000_000).isEmpty())
    }

    @Test fun builtSystemsRepeatStructuralFieldsAndHaveValidBodies() {
        var checked = 0
        for ((x, y, z) in sectors) {
            for (summary in ProceduralGalaxy.generateSectorStars(x, y, z).take(2)) {
                val a = ProceduralGalaxy.buildSystemFromSummary(summary, emptyList())
                val b = ProceduralGalaxy.buildSystemFromSummary(summary, emptyList())
                assertEquals(systemFingerprint(a), systemFingerprint(b))
                assertEquals(summary.seed, a.seed)
                assertTrue(a.sunRadiusMeters.isFinite() && a.sunRadiusMeters > 0)
                assertTrue(a.planets.size in 2..6)
                assertEquals(a.planets.size, a.planets.map { it.id }.toSet().size)
                assertTrue(a.stations.isNotEmpty())
                for (p in a.planets) {
                    assertTrue(p.radiusMeters.isFinite() && p.radiusMeters > 0)
                    assertTrue(p.orbitRadiusMeters.isFinite() && p.orbitRadiusMeters > 0)
                }
                checked++
            }
        }
        assertEquals(12, checked)
    }

    @Test fun repeatedBuildsDoNotShareMutablePlanetLists() {
        val s = ProceduralGalaxy.generateSectorStars(0, 0, 0).first()
        val a = ProceduralGalaxy.buildSystemFromSummary(s, emptyList())
        val b = ProceduralGalaxy.buildSystemFromSummary(s, emptyList())
        val count = b.planets.size
        a.planets.clear()
        assertEquals(count, b.planets.size)
        assertEquals(count, ProceduralGalaxy.buildSystemFromSummary(s, emptyList()).planets.size)
    }
}

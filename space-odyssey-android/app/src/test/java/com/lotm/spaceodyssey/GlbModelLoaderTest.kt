package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.GlbParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class GlbModelLoaderTest {

    private fun resolveAsset(relPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath"),
            File("space-odyssey-android/app/src/main/assets/$relPath")
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate asset '$relPath' from cwd=${File(".").absolutePath}")
    }

    @Test
    fun testAllTwentyThreeInternetGlbModelsParseCleanly() {
        data class Spec(
            val path: String,
            val halfExtent: Float,
            val rotateY180: Boolean,
            val rotateXNeg90: Boolean = false,
            val expectTexture: Boolean,
            val minTris: Int
        )

        val specs = listOf(
            Spec("models/ship_vanguard.glb", 3.8f, rotateY180 = true, expectTexture = true, minTris = 2000),
            Spec("models/ship_dispatcher.glb", 3.7f, rotateY180 = true, expectTexture = true, minTris = 500),
            Spec("models/ship_titan.glb", 4.5f, rotateY180 = true, expectTexture = true, minTris = 2000),
            Spec("models/ship_challenger.glb", 4.0f, rotateY180 = true, expectTexture = true, minTris = 1500),
            Spec("models/ship_phantom.glb", 3.8f, rotateY180 = true, expectTexture = true, minTris = 2500),
            Spec("models/ship_zenith.glb", 4.2f, rotateY180 = true, expectTexture = true, minTris = 1800),
            Spec("models/ship_pirate.glb", 3.7f, rotateY180 = true, expectTexture = true, minTris = 2500),
            Spec("models/ship_pirate_scout.glb", 3.2f, rotateY180 = true, expectTexture = true, minTris = 1000),
            Spec("models/ship_pirate_boss.glb", 4.6f, rotateY180 = true, expectTexture = true, minTris = 5000),
            Spec("models/wingman_drone.glb", 2.6f, rotateY180 = true, expectTexture = true, minTris = 1500),
            Spec("models/space_station.glb", 3.2f, rotateY180 = false, expectTexture = false, minTris = 4000),
            Spec("models/space_station_depot.glb", 2.6f, rotateY180 = false, expectTexture = true, minTris = 1000),
            Spec("models/space_station_outpost.glb", 2.6f, rotateY180 = false, expectTexture = true, minTris = 1500),
            Spec("models/warp_gate.glb", 2.6f, rotateY180 = false, expectTexture = true, minTris = 300),
            Spec("models/derelict_wreck.glb", 2.2f, rotateY180 = false, expectTexture = false, minTris = 1000),
            Spec("models/wreck_satellite.glb", 2.2f, rotateY180 = false, expectTexture = true, minTris = 500),
            Spec("models/wreck_lander.glb", 2.0f, rotateY180 = false, expectTexture = true, minTris = 1000),
            Spec("models/wreck_cargo.glb", 2.0f, rotateY180 = false, expectTexture = true, minTris = 500),
            Spec("models/asteroid.glb", 1.0f, rotateY180 = false, expectTexture = false, minTris = 1500),
            Spec("models/asteroid_eros.glb", 1.15f, rotateY180 = false, expectTexture = true, minTris = 200),
            Spec("models/asteroid_itokawa.glb", 1.12f, rotateY180 = false, expectTexture = true, minTris = 300),
            Spec("models/missile.glb", 1.0f, rotateY180 = false, rotateXNeg90 = true, expectTexture = true, minTris = 500),
            Spec("models/loot_crate.glb", 1.0f, rotateY180 = false, expectTexture = true, minTris = 800)
        )
        assertEquals(23, specs.size)

        for (spec in specs) {
            val bytes = resolveAsset(spec.path).readBytes()
            val model = GlbParser.parseGlb(
                glbBytes = bytes,
                targetHalfExtent = spec.halfExtent,
                rotateY180 = spec.rotateY180,
                rotateXNeg90 = spec.rotateXNeg90
            )

            assertTrue("${spec.path} should have primitives", model.primitives.isNotEmpty())
            assertTrue(
                "${spec.path} triangles=${model.totalTriangles} < ${spec.minTris}",
                model.totalTriangles >= spec.minTris
            )

            // Verify centered bounding box & normalized extent
            val cx = (model.boundsMin.x + model.boundsMax.x) * 0.5f
            val cy = (model.boundsMin.y + model.boundsMax.y) * 0.5f
            val cz = (model.boundsMin.z + model.boundsMax.z) * 0.5f
            assertTrue("${spec.path} center x=$cx", abs(cx) < 1e-3f)
            assertTrue("${spec.path} center y=$cy", abs(cy) < 1e-3f)
            assertTrue("${spec.path} center z=$cz", abs(cz) < 1e-3f)

            val maxHalf = max(
                max((model.boundsMax.x - model.boundsMin.x) * 0.5f, (model.boundsMax.y - model.boundsMin.y) * 0.5f),
                (model.boundsMax.z - model.boundsMin.z) * 0.5f
            )
            assertEquals("${spec.path} normalized extent", spec.halfExtent, maxHalf, 0.02f)

            // Check embedded PNG header when textured
            if (spec.expectTexture) {
                assertTrue("${spec.path} should contain embedded image", model.images.isNotEmpty())
                val img = model.images[0]
                assertTrue("${spec.path} image non-empty", img.size > 100)
                assertEquals(0x89.toByte(), img[0])
                assertEquals('P'.code.toByte(), img[1])
                assertEquals('N'.code.toByte(), img[2])
                assertEquals('G'.code.toByte(), img[3])
            }

            // Validate vertex stride (11 floats), finite unit normals, and valid indices
            for (prim in model.primitives) {
                assertEquals(0, prim.vertices.size % 11)
                val vCount = prim.vertices.size / 11
                for (idx in prim.indices) {
                    assertTrue("${spec.path} index $idx out of bounds ($vCount)", idx in 0 until vCount)
                }
                for (i in 0 until vCount) {
                    val b = i * 11
                    val nx = prim.vertices[b + 3]
                    val ny = prim.vertices[b + 4]
                    val nz = prim.vertices[b + 5]
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                    assertTrue("${spec.path} invalid normal length $nLen", nLen in 0.9f..1.1f)
                }
            }
        }
    }

    @Test
    fun testRotateXNeg90AlignsMissileLengthAlongZ() {
        val bytes = resolveAsset("models/missile.glb").readBytes()
        val raw = GlbParser.parseGlb(bytes, targetHalfExtent = 1.0f, rotateXNeg90 = false)
        val aligned = GlbParser.parseGlb(bytes, targetHalfExtent = 1.0f, rotateXNeg90 = true)

        val rawHeightY = raw.boundsMax.y - raw.boundsMin.y
        val alignedLenZ = aligned.boundsMax.z - aligned.boundsMin.z
        assertEquals(rawHeightY, alignedLenZ, 1e-3f)
        assertTrue("Aligned missile must be longest along Z", alignedLenZ > (aligned.boundsMax.y - aligned.boundsMin.y) * 1.5f)
    }

    @Test
    fun testRotateY180FlipsShipNoseAndPreservesBounds() {
        val bytes = resolveAsset("models/ship_vanguard.glb").readBytes()
        val unflipped = GlbParser.parseGlb(bytes, targetHalfExtent = 3.8f, rotateY180 = false)
        val flipped = GlbParser.parseGlb(bytes, targetHalfExtent = 3.8f, rotateY180 = true)

        assertEquals(unflipped.totalTriangles, flipped.totalTriangles)
        assertEquals(unflipped.primitives[0].vertices[0], -flipped.primitives[0].vertices[0], 1e-4f)
        assertEquals(unflipped.primitives[0].vertices[1], flipped.primitives[0].vertices[1], 1e-4f)
        assertEquals(unflipped.primitives[0].vertices[2], -flipped.primitives[0].vertices[2], 1e-4f)
    }
}

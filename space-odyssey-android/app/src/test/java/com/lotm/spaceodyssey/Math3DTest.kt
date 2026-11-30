package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.Mat4
import com.lotm.spaceodyssey.engine.MeshFactory
import com.lotm.spaceodyssey.engine.Noise3D
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class Math3DTest {

    @Test
    fun testQuaternionForwardAndRotation() {
        val id = Quat.IDENTITY
        val fwd = id.forward()
        assertEquals(0f, fwd.x, 1e-4f)
        assertEquals(0f, fwd.y, 1e-4f)
        assertEquals(-1f, fwd.z, 1e-4f)

        // Yaw +90 deg around +Y maps -Z forward to -X
        val yaw90 = Quat.fromAxisAngle(Vec3.UP, (PI / 2.0).toFloat())
        val turned = yaw90.forward()
        assertEquals(-1f, turned.x, 1e-4f)
        assertEquals(0f, turned.y, 1e-4f)
        assertEquals(0f, turned.z, 1e-4f)

        val turnedD = yaw90.forwardDouble()
        assertEquals(-1.0, turnedD.x, 1e-5)
        assertEquals(0.0, turnedD.y, 1e-5)
        assertEquals(0.0, turnedD.z, 1e-5)
    }

    @Test
    fun testRealScaleDoublePrecisionProjectionAt100AU() {
        val view = Mat4.lookAt(Vec3.ZERO, Vec3.FORWARD, Vec3.UP)
        val proj = Mat4.perspective(60f, 16f / 9f, 1.5f, 650_000f)

        // Camera at 100 AU (~1.496e13 m), object 1000 m in front of camera
        val camPos = Vec3d(0.0, 0.0, 100.0 * AstronomicalUnits.AU_METERS)
        val objInFront = camPos + Vec3d(0.0, 0.0, -1000.0)
        val pFront = Mat4.projectRelativeDouble(objInFront - camPos, view, proj, 1280f, 720f)
        assertTrue(pFront.inFront)
        assertTrue(pFront.onScreen)
        assertEquals(640f, pFront.x, 1.5f)
        assertEquals(360f, pFront.y, 1.5f)

        // Object 10 AU directly in front of camera should still project accurately to screen center!
        val sunFar = camPos + Vec3d(0.0, 0.0, -10.0 * AstronomicalUnits.AU_METERS)
        val pSun = Mat4.projectRelativeDouble(sunFar - camPos, view, proj, 1280f, 720f)
        assertTrue(pSun.inFront)
        assertTrue(pSun.onScreen)
        assertEquals(640f, pSun.x, 1.5f)
        assertEquals(360f, pSun.y, 1.5f)

        // Object behind camera
        val behind = camPos + Vec3d(0.0, 0.0, 500.0)
        val pBehind = Mat4.projectRelativeDouble(behind - camPos, view, proj, 1280f, 720f)
        assertFalse(pBehind.inFront)
        assertFalse(pBehind.onScreen)
    }

    @Test
    fun testAstronomicalConstantsAndFormatters() {
        assertEquals(149_597_870_700.0, AstronomicalUnits.AU_METERS, 1.0)
        assertEquals(100_000.0, AstronomicalUnits.GALAXY_DIAMETER_LY, 0.1)
        assertTrue(AstronomicalUnits.formatDistance(1.0 * AstronomicalUnits.AU_METERS).contains("AU"))
        assertTrue(AstronomicalUnits.formatDistance(6_371_000.0).contains("km"))
        assertTrue(AstronomicalUnits.formatSpeed(2.0 * AstronomicalUnits.SPEED_OF_LIGHT).contains("c"))
    }

    @Test
    fun testAllProceduralMeshesValid() {
        val meshes = listOf(
            MeshFactory.createSkyboxCube(),
            MeshFactory.createSphere(12, 16),
            MeshFactory.createRing(),
            MeshFactory.createAsteroid(101),
            MeshFactory.createOctahedron(1f, 1f, 1f),
            MeshFactory.createPlayerShipVanguard(),
            MeshFactory.createPlayerShipTitan(),
            MeshFactory.createPlayerShipPhantom(),
            MeshFactory.createPirateShip(),
            MeshFactory.createWingmanDrone(),
            MeshFactory.createDerelictWreck(),
            MeshFactory.createSpaceStation(),
            MeshFactory.createWarpGate(),
            MeshFactory.createUnitBox()
        )
        for (m in meshes) {
            assertTrue(m.vertexCount > 0)
            assertTrue(m.indexCount > 0)
            assertEquals(0, m.indexCount % 3)
            for (v in m.vertices) {
                assertFalse("NaN vertex found", v.isNaN())
                assertFalse("Infinite vertex found", v.isInfinite())
            }
            for (idx in m.indices) {
                assertTrue("Index out of bounds: $idx >= ${m.vertexCount}", idx in 0 until m.vertexCount)
            }
        }
    }

    @Test
    fun testNoiseRange() {
        for (i in 0..20) {
            val v = Noise3D.fbm(i * 0.3f, i * 0.7f, i * 1.1f, 42)
            assertTrue(v in 0f..1f)
        }
    }
}

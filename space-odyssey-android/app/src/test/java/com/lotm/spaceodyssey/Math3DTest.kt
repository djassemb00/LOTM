package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.engine.Mat4
import com.lotm.spaceodyssey.engine.MeshFactory
import com.lotm.spaceodyssey.engine.Noise3D
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.Vec3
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
    }

    @Test
    fun testProjectionInFrontAndBehind() {
        val view = Mat4.lookAt(Vec3.ZERO, Vec3.FORWARD, Vec3.UP)
        val proj = Mat4.perspective(60f, 16f / 9f, 0.5f, 5000f)

        val front = Mat4.projectRelative(Vec3(0f, 0f, -100f), view, proj, 1280f, 720f)
        assertTrue(front.inFront)
        assertTrue(front.onScreen)
        assertEquals(640f, front.x, 1.5f)
        assertEquals(360f, front.y, 1.5f)

        val behind = Mat4.projectRelative(Vec3(0f, 0f, 100f), view, proj, 1280f, 720f)
        assertFalse(behind.inFront)
        assertFalse(behind.onScreen)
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

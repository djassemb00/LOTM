package com.lotm.spaceodyssey.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MeshFactory {

    private class MeshBuilder {
        private val verts = ArrayList<Float>(1024)
        private val inds = ArrayList<Int>(1024)

        fun addVertex(p: Vec3, n: Vec3, r: Float, g: Float, b: Float): Int {
            val idx = verts.size / MeshData.FLOATS_PER_VERTEX
            val nn = n.normalized()
            verts.add(p.x); verts.add(p.y); verts.add(p.z)
            verts.add(nn.x); verts.add(nn.y); verts.add(nn.z)
            verts.add(r); verts.add(g); verts.add(b)
            return idx
        }

        fun addTriangle(a: Vec3, b: Vec3, c: Vec3, cr: Float, cg: Float, cb: Float) {
            val ab = b - a
            val ac = c - a
            var n = ab.cross(ac)
            if (n.lengthSq() < 1e-8f) n = Vec3.UP else n = n.normalized()
            val i0 = addVertex(a, n, cr, cg, cb)
            val i1 = addVertex(b, n, cr, cg, cb)
            val i2 = addVertex(c, n, cr, cg, cb)
            inds.add(i0); inds.add(i1); inds.add(i2)
        }

        fun addQuad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, cr: Float, cg: Float, cb: Float) {
            addTriangle(a, b, c, cr, cg, cb)
            addTriangle(a, c, d, cr, cg, cb)
        }

        fun addBox(
            cx: Float, cy: Float, cz: Float,
            hx: Float, hy: Float, hz: Float,
            r: Float, g: Float, b: Float
        ) {
            val p000 = Vec3(cx - hx, cy - hy, cz - hz)
            val p100 = Vec3(cx + hx, cy - hy, cz - hz)
            val p110 = Vec3(cx + hx, cy + hy, cz - hz)
            val p010 = Vec3(cx - hx, cy + hy, cz - hz)
            val p001 = Vec3(cx - hx, cy - hy, cz + hz)
            val p101 = Vec3(cx + hx, cy - hy, cz + hz)
            val p111 = Vec3(cx + hx, cy + hy, cz + hz)
            val p011 = Vec3(cx - hx, cy + hy, cz + hz)

            // Front (-Z)
            addQuad(p100, p000, p010, p110, r, g, b)
            // Back (+Z)
            addQuad(p001, p101, p111, p011, r, g, b)
            // Left (-X)
            addQuad(p000, p001, p011, p010, r * 0.92f, g * 0.92f, b * 0.92f)
            // Right (+X)
            addQuad(p101, p100, p110, p111, r * 0.92f, g * 0.92f, b * 0.92f)
            // Top (+Y)
            addQuad(p010, p011, p111, p110, r * 1.08f, g * 1.08f, b * 1.08f)
            // Bottom (-Y)
            addQuad(p001, p000, p100, p101, r * 0.78f, g * 0.78f, b * 0.78f)
        }

        fun addTaperedHull(
            zFront: Float, frontW: Float, frontH: Float,
            zBack: Float, backW: Float, backH: Float,
            yOffset: Float,
            r: Float, g: Float, b: Float
        ) {
            val flb = Vec3(-frontW, yOffset - frontH, zFront)
            val frb = Vec3(frontW, yOffset - frontH, zFront)
            val frt = Vec3(frontW * 0.75f, yOffset + frontH, zFront)
            val flt = Vec3(-frontW * 0.75f, yOffset + frontH, zFront)

            val blb = Vec3(-backW, yOffset - backH, zBack)
            val brb = Vec3(backW, yOffset - backH, zBack)
            val brt = Vec3(backW * 0.8f, yOffset + backH, zBack)
            val blt = Vec3(-backW * 0.8f, yOffset + backH, zBack)

            addQuad(frb, flb, flt, frt, r * 0.9f, g * 0.9f, b * 0.9f)
            addQuad(blb, brb, brt, blt, r * 0.7f, g * 0.7f, b * 0.7f)
            addQuad(flt, blt, brt, frt, r * 1.05f, g * 1.05f, b * 1.05f)
            addQuad(blb, flb, frb, brb, r * 0.75f, g * 0.75f, b * 0.75f)
            addQuad(flb, blb, blt, flt, r * 0.92f, g * 0.92f, b * 0.92f)
            addQuad(brb, frb, frt, brt, r * 0.92f, g * 0.92f, b * 0.92f)
        }

        fun addTorus(
            majorR: Float,
            minorR: Float,
            majorSegs: Int,
            minorSegs: Int,
            yOffset: Float,
            r: Float, g: Float, b: Float,
            accentWindowEvery: Int = 0
        ) {
            val baseIdx = verts.size / MeshData.FLOATS_PER_VERTEX
            for (i in 0..majorSegs) {
                val u = (i.toFloat() / majorSegs) * (2f * PI.toFloat())
                val cu = cos(u)
                val su = sin(u)
                val isWindow = accentWindowEvery > 0 && (i % accentWindowEvery == 0)
                for (j in 0..minorSegs) {
                    val v = (j.toFloat() / minorSegs) * (2f * PI.toFloat())
                    val cv = cos(v)
                    val sv = sin(v)

                    val px = (majorR + minorR * cv) * cu
                    val py = yOffset + minorR * sv
                    val pz = (majorR + minorR * cv) * su

                    val nx = cv * cu
                    val ny = sv
                    val nz = cv * su

                    val vr = if (isWindow && j in 2..(minorSegs - 2)) 0.3f else r
                    val vg = if (isWindow && j in 2..(minorSegs - 2)) 0.92f else g
                    val vb = if (isWindow && j in 2..(minorSegs - 2)) 1.0f else b
                    addVertex(Vec3(px, py, pz), Vec3(nx, ny, nz), vr, vg, vb)
                }
            }
            val stride = minorSegs + 1
            for (i in 0 until majorSegs) {
                for (j in 0 until minorSegs) {
                    val a = baseIdx + i * stride + j
                    val bIdx = baseIdx + (i + 1) * stride + j
                    val c = baseIdx + (i + 1) * stride + (j + 1)
                    val d = baseIdx + i * stride + (j + 1)
                    inds.add(a); inds.add(bIdx); inds.add(c)
                    inds.add(a); inds.add(c); inds.add(d)
                }
            }
        }

        fun addIndexTri(i0: Int, i1: Int, i2: Int) {
            inds.add(i0); inds.add(i1); inds.add(i2)
        }

        fun build(): MeshData = MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun createSkyboxCube(): MeshData {
        val mb = MeshBuilder()
        val s = 1f
        val p000 = Vec3(-s, -s, -s); val p100 = Vec3(s, -s, -s)
        val p110 = Vec3(s, s, -s);   val p010 = Vec3(-s, s, -s)
        val p001 = Vec3(-s, -s, s);  val p101 = Vec3(s, -s, s)
        val p111 = Vec3(s, s, s);    val p011 = Vec3(-s, s, s)
        // Inward facing triangles
        mb.addQuad(p000, p100, p110, p010, 1f, 1f, 1f)
        mb.addQuad(p101, p001, p011, p111, 1f, 1f, 1f)
        mb.addQuad(p001, p000, p010, p011, 1f, 1f, 1f)
        mb.addQuad(p100, p101, p111, p110, 1f, 1f, 1f)
        mb.addQuad(p010, p110, p111, p011, 1f, 1f, 1f)
        mb.addQuad(p001, p101, p100, p000, 1f, 1f, 1f)
        return mb.build()
    }

    fun createUnitBox(r: Float = 1f, g: Float = 1f, b: Float = 1f): MeshData {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, r, g, b)
        return mb.build()
    }

    fun createSphere(stacks: Int = 24, slices: Int = 36, r: Float = 1f, g: Float = 1f, b: Float = 1f): MeshData {
        val mb = MeshBuilder()
        for (i in 0..stacks) {
            val phi = (i.toFloat() / stacks) * PI.toFloat()
            val y = cos(phi)
            val sinPhi = sin(phi)
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * (2f * PI.toFloat())
                val x = sinPhi * cos(theta)
                val z = sinPhi * sin(theta)
                val v = Vec3(x, y, z)
                mb.addVertex(v, v, r, g, b)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * stride + j
                val bIdx = (i + 1) * stride + j
                val c = (i + 1) * stride + (j + 1)
                val d = i * stride + (j + 1)
                mb.addIndexTri(a, c, bIdx)
                mb.addIndexTri(a, d, c)
            }
        }
        return mb.build()
    }

    fun createRing(innerR: Float = 0.58f, outerR: Float = 1.0f, segments: Int = 64): MeshData {
        val mb = MeshBuilder()
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val ca = cos(a)
            val sa = sin(a)
            mb.addVertex(Vec3(ca * innerR, 0f, sa * innerR), Vec3.UP, 1f, 1f, 1f)
            mb.addVertex(Vec3(ca * outerR, 0f, sa * outerR), Vec3.UP, 1f, 1f, 1f)
        }
        for (i in 0 until segments) {
            val i0 = i * 2
            val i1 = i0 + 1
            val i2 = i0 + 2
            val i3 = i0 + 3
            // Top and bottom winding
            mb.addIndexTri(i0, i2, i1)
            mb.addIndexTri(i1, i2, i3)
            mb.addIndexTri(i0, i1, i2)
            mb.addIndexTri(i1, i3, i2)
        }
        return mb.build()
    }

    fun createAsteroid(seed: Int, baseR: Float = 0.56f, baseG: Float = 0.53f, baseB: Float = 0.50f): MeshData {
        val mb = MeshBuilder()
        val stacks = 9
        val slices = 12
        val grid = Array(stacks + 1) { Array(slices + 1) { Vec3.ZERO } }

        for (i in 0..stacks) {
            val phi = (i.toFloat() / stacks) * PI.toFloat()
            val y = cos(phi)
            val sinPhi = sin(phi)
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * (2f * PI.toFloat())
                val dir = Vec3(sinPhi * cos(theta), y, sinPhi * sin(theta)).normalized()
                val n = Noise3D.fbm(dir.x * 2.2f, dir.y * 2.2f, dir.z * 2.2f, seed, 3)
                val crater = Noise3D.smoothValueNoise(dir.x * 5.0f, dir.y * 5.0f, dir.z * 5.0f, seed + 77)
                val radius = 0.68f + n * 0.48f - (if (crater > 0.72f) 0.14f else 0f)
                grid[i][j] = dir * radius
            }
        }

        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = grid[i][j]
                val b = grid[i + 1][j]
                val c = grid[i + 1][j + 1]
                val d = grid[i][j + 1]
                val tint = 0.78f + Noise3D.hash(i, j, seed, seed) * 0.36f
                mb.addTriangle(a, c, b, baseR * tint, baseG * tint, baseB * tint)
                mb.addTriangle(a, d, c, baseR * tint, baseG * tint, baseB * tint)
            }
        }
        return mb.build()
    }

    fun createOctahedron(r: Float, g: Float, b: Float): MeshData {
        val mb = MeshBuilder()
        val top = Vec3(0f, 1.15f, 0f)
        val bot = Vec3(0f, -1.15f, 0f)
        val px = Vec3(0.8f, 0f, 0f)
        val nx = Vec3(-0.8f, 0f, 0f)
        val pz = Vec3(0f, 0f, 0.8f)
        val nz = Vec3(0f, 0f, -0.8f)

        mb.addTriangle(top, pz, px, r, g, b)
        mb.addTriangle(top, px, nz, r * 0.9f, g * 0.9f, b * 0.9f)
        mb.addTriangle(top, nz, nx, r * 0.85f, g * 0.85f, b * 0.85f)
        mb.addTriangle(top, nx, pz, r * 0.95f, g * 0.95f, b * 0.95f)

        mb.addTriangle(bot, px, pz, r * 0.75f, g * 0.75f, b * 0.75f)
        mb.addTriangle(bot, nz, px, r * 0.7f, g * 0.7f, b * 0.7f)
        mb.addTriangle(bot, nx, nz, r * 0.65f, g * 0.65f, b * 0.65f)
        mb.addTriangle(bot, pz, nx, r * 0.72f, g * 0.72f, b * 0.72f)
        return mb.build()
    }

    /**
     * Vanguard Scout Fighter (nose at -Z, wings on X, engines at +Z)
     */
    fun createPlayerShipVanguard(): MeshData {
        val mb = MeshBuilder()
        // Main fuselage
        mb.addTaperedHull(-2.6f, 0.18f, 0.15f, -0.5f, 0.58f, 0.36f, 0f, 0.84f, 0.88f, 0.94f)
        mb.addTaperedHull(-0.5f, 0.58f, 0.36f, 1.85f, 0.72f, 0.42f, 0f, 0.72f, 0.78f, 0.86f)
        // Cyan cockpit canopy
        mb.addTaperedHull(-1.2f, 0.24f, 0.16f, 0.3f, 0.32f, 0.22f, 0.34f, 0.18f, 0.82f, 1.0f)
        // Swept left & right wings
        val lw0 = Vec3(-0.55f, 0.04f, -0.4f); val lw1 = Vec3(-2.65f, -0.10f, 1.25f)
        val lw2 = Vec3(-2.55f, -0.10f, 1.75f); val lw3 = Vec3(-0.68f, 0.04f, 1.55f)
        mb.addQuad(lw0, lw1, lw2, lw3, 0.22f, 0.68f, 0.92f)
        mb.addQuad(lw3, lw2, lw1, lw0, 0.16f, 0.45f, 0.68f)

        val rw0 = Vec3(0.55f, 0.04f, -0.4f); val rw1 = Vec3(0.68f, 0.04f, 1.55f)
        val rw2 = Vec3(2.55f, -0.10f, 1.75f); val rw3 = Vec3(2.65f, -0.10f, 1.25f)
        mb.addQuad(rw0, rw1, rw2, rw3, 0.22f, 0.68f, 0.92f)
        mb.addQuad(rw3, rw2, rw1, rw0, 0.16f, 0.45f, 0.68f)

        // Vertical tail stabilizers
        mb.addBox(-0.65f, 0.46f, 1.25f, 0.06f, 0.42f, 0.45f, 0.95f, 0.62f, 0.15f)
        mb.addBox(0.65f, 0.46f, 1.25f, 0.06f, 0.42f, 0.45f, 0.95f, 0.62f, 0.15f)

        // Wingtip laser pods
        mb.addBox(-2.55f, -0.05f, 0.95f, 0.11f, 0.10f, 0.72f, 0.95f, 0.75f, 0.2f)
        mb.addBox(2.55f, -0.05f, 0.95f, 0.11f, 0.10f, 0.72f, 0.95f, 0.75f, 0.2f)

        // Twin rear engine nacelles + glowing core
        mb.addBox(-0.55f, 0f, 1.75f, 0.25f, 0.24f, 0.48f, 0.30f, 0.35f, 0.44f)
        mb.addBox(0.55f, 0f, 1.75f, 0.25f, 0.24f, 0.48f, 0.30f, 0.35f, 0.44f)
        mb.addBox(-0.55f, 0f, 2.25f, 0.16f, 0.15f, 0.08f, 0.2f, 0.9f, 1.0f)
        mb.addBox(0.55f, 0f, 2.25f, 0.16f, 0.15f, 0.08f, 0.2f, 0.9f, 1.0f)

        return mb.build()
    }

    /**
     * Titan Heavy Hauler / Corvette
     */
    fun createPlayerShipTitan(): MeshData {
        val mb = MeshBuilder()
        // Armored bow + command bridge
        mb.addTaperedHull(-2.4f, 0.55f, 0.40f, 2.2f, 0.95f, 0.62f, 0f, 0.85f, 0.64f, 0.28f)
        mb.addBox(0f, 0.68f, -0.7f, 0.46f, 0.26f, 0.75f, 0.22f, 0.86f, 0.95f)
        // Side cargo containers
        mb.addBox(-1.42f, -0.05f, 0.25f, 0.48f, 0.42f, 1.45f, 0.58f, 0.64f, 0.72f)
        mb.addBox(1.42f, -0.05f, 0.25f, 0.48f, 0.42f, 1.45f, 0.58f, 0.64f, 0.72f)
        // Heavy wing struts
        mb.addBox(-1.2f, 0f, 0.3f, 0.9f, 0.12f, 0.85f, 0.95f, 0.55f, 0.15f)
        mb.addBox(1.2f, 0f, 0.3f, 0.9f, 0.12f, 0.85f, 0.95f, 0.55f, 0.15f)
        // Quad thrusters
        for (sx in listOf(-1.35f, -0.52f, 0.52f, 1.35f)) {
            mb.addBox(sx, 0f, 2.15f, 0.24f, 0.24f, 0.38f, 0.28f, 0.32f, 0.38f)
            mb.addBox(sx, 0f, 2.52f, 0.16f, 0.16f, 0.06f, 1.0f, 0.7f, 0.2f)
        }
        return mb.build()
    }

    /**
     * Phantom Stealth Interceptor
     */
    fun createPlayerShipPhantom(): MeshData {
        val mb = MeshBuilder()
        mb.addTaperedHull(-3.1f, 0.10f, 0.08f, 1.7f, 0.52f, 0.26f, 0f, 0.22f, 0.24f, 0.34f)
        mb.addTaperedHull(-1.5f, 0.20f, 0.14f, 0.3f, 0.28f, 0.20f, 0.24f, 0.72f, 0.32f, 1.0f)
        // Forward-swept sleek blades
        mb.addQuad(
            Vec3(-0.4f, 0f, 0.5f), Vec3(-2.7f, -0.05f, -1.15f),
            Vec3(-2.4f, -0.05f, -0.45f), Vec3(-0.55f, 0f, 1.55f),
            0.52f, 0.24f, 0.95f
        )
        mb.addQuad(
            Vec3(0.4f, 0f, 0.5f), Vec3(0.55f, 0f, 1.55f),
            Vec3(2.4f, -0.05f, -0.45f), Vec3(2.7f, -0.05f, -1.15f),
            0.52f, 0.24f, 0.95f
        )
        mb.addBox(-0.45f, 0f, 1.85f, 0.18f, 0.14f, 0.35f, 0.35f, 0.92f, 1.0f)
        mb.addBox(0.45f, 0f, 1.85f, 0.18f, 0.14f, 0.35f, 0.35f, 0.92f, 1.0f)
        return mb.build()
    }

    /**
     * Pirate Raider & Dreadnought Hull
     */
    fun createPirateShip(): MeshData {
        val mb = MeshBuilder()
        // Angular crimson/obsidian body
        mb.addTaperedHull(-2.4f, 0.20f, 0.16f, 1.6f, 0.70f, 0.38f, 0f, 0.24f, 0.22f, 0.26f)
        mb.addTaperedHull(-0.9f, 0.28f, 0.18f, 0.3f, 0.34f, 0.22f, 0.32f, 0.95f, 0.18f, 0.22f)
        // Forward prongs
        mb.addBox(-1.1f, 0f, -1.2f, 0.16f, 0.12f, 1.25f, 0.88f, 0.15f, 0.20f)
        mb.addBox(1.1f, 0f, -1.2f, 0.16f, 0.12f, 1.25f, 0.88f, 0.15f, 0.20f)
        // Aggressive side wings
        mb.addBox(-1.6f, 0.05f, 0.4f, 1.15f, 0.08f, 0.75f, 0.75f, 0.14f, 0.18f)
        mb.addBox(1.6f, 0.05f, 0.4f, 1.15f, 0.08f, 0.75f, 0.75f, 0.14f, 0.18f)
        // Red thrusters
        mb.addBox(-0.55f, 0f, 1.72f, 0.22f, 0.20f, 0.25f, 1.0f, 0.35f, 0.1f)
        mb.addBox(0.55f, 0f, 1.72f, 0.22f, 0.20f, 0.25f, 1.0f, 0.35f, 0.1f)
        return mb.build()
    }

    /**
     * Rotating Orbital Space Station (Ring + Central Core + Docking Hub + Solar Arrays)
     */
    fun createSpaceStation(): MeshData {
        val mb = MeshBuilder()
        // Central vertical spine
        mb.addTaperedHull(-0.45f, 0.45f, 1.2f, 0.45f, 0.45f, 1.2f, 0f, 0.72f, 0.78f, 0.86f)
        mb.addBox(0f, 0f, 0f, 0.6f, 1.35f, 0.6f, 0.65f, 0.72f, 0.82f)
        // Top & bottom beacon domes
        mb.addBox(0f, 1.55f, 0f, 0.32f, 0.32f, 0.32f, 0.2f, 0.95f, 0.85f)
        mb.addBox(0f, -1.55f, 0f, 0.32f, 0.32f, 0.32f, 0.2f, 0.95f, 0.85f)

        // Outer habitat ring with glowing windows
        mb.addTorus(2.2f, 0.30f, 36, 10, 0f, 0.78f, 0.84f, 0.90f, accentWindowEvery = 3)
        // Lower docking bay ring
        mb.addTorus(1.1f, 0.16f, 24, 8, -0.75f, 0.28f, 0.82f, 0.95f, accentWindowEvery = 4)

        // 4 Radial spokes
        mb.addBox(1.1f, 0f, 0f, 1.1f, 0.14f, 0.18f, 0.50f, 0.58f, 0.68f)
        mb.addBox(-1.1f, 0f, 0f, 1.1f, 0.14f, 0.18f, 0.50f, 0.58f, 0.68f)
        mb.addBox(0f, 0f, 1.1f, 0.18f, 0.14f, 1.1f, 0.50f, 0.58f, 0.68f)
        mb.addBox(0f, 0f, -1.1f, 0.18f, 0.14f, 1.1f, 0.50f, 0.58f, 0.68f)

        // Solar wing arrays
        mb.addBox(0f, 1.1f, 1.6f, 0.85f, 0.05f, 0.55f, 0.15f, 0.35f, 0.78f)
        mb.addBox(0f, 1.1f, -1.6f, 0.85f, 0.05f, 0.55f, 0.15f, 0.35f, 0.78f)
        return mb.build()
    }

    /**
     * Warp Gate Megastructure (Vertical Stargate Ring + Glowing Core Trim)
     */
    fun createWarpGate(): MeshData {
        val mb = MeshBuilder()
        // Outer structural ring in X-Z then we add pylons (renderer can orient)
        mb.addTorus(2.0f, 0.24f, 36, 10, 0f, 0.42f, 0.48f, 0.62f, accentWindowEvery = 3)
        mb.addTorus(1.62f, 0.08f, 32, 8, 0f, 0.68f, 0.35f, 1.0f, accentWindowEvery = 2)
        // 4 stabilizer pylons
        mb.addBox(2.25f, 0f, 0f, 0.35f, 0.65f, 0.35f, 0.22f, 0.82f, 0.98f)
        mb.addBox(-2.25f, 0f, 0f, 0.35f, 0.65f, 0.35f, 0.22f, 0.82f, 0.98f)
        mb.addBox(0f, 0f, 2.25f, 0.35f, 0.65f, 0.35f, 0.22f, 0.82f, 0.98f)
        mb.addBox(0f, 0f, -2.25f, 0.35f, 0.65f, 0.35f, 0.22f, 0.82f, 0.98f)
        return mb.build()
    }

    /**
     * Autonomous Allied Wingman Escort Drone
     */
    fun createWingmanDrone(): MeshData {
        val mb = MeshBuilder()
        mb.addTaperedHull(-1.9f, 0.14f, 0.12f, 1.3f, 0.44f, 0.24f, 0f, 0.20f, 0.78f, 0.96f)
        mb.addBox(0f, 0.22f, -0.2f, 0.22f, 0.14f, 0.55f, 0.96f, 0.82f, 0.22f)
        mb.addBox(-1.2f, 0f, 0.3f, 0.85f, 0.06f, 0.55f, 0.28f, 0.85f, 0.98f)
        mb.addBox(1.2f, 0f, 0.3f, 0.85f, 0.06f, 0.55f, 0.28f, 0.85f, 0.98f)
        mb.addBox(0f, 0f, 1.45f, 0.22f, 0.18f, 0.20f, 0.25f, 0.95f, 1.0f)
        return mb.build()
    }

    /**
     * Salvageable Deep-Space Derelict Wreck & Distress Beacon
     */
    fun createDerelictWreck(): MeshData {
        val mb = MeshBuilder()
        mb.addTaperedHull(-2.6f, 0.50f, 0.38f, 0.6f, 0.90f, 0.55f, 0f, 0.46f, 0.50f, 0.56f)
        mb.addBox(0.4f, 0.25f, 1.2f, 0.75f, 0.45f, 1.0f, 0.38f, 0.40f, 0.44f)
        mb.addBox(-1.35f, -0.15f, -0.4f, 0.7f, 0.12f, 0.8f, 0.55f, 0.42f, 0.28f)
        // Blinking distress mast
        mb.addBox(0f, 1.0f, 0f, 0.10f, 0.65f, 0.10f, 0.75f, 0.78f, 0.82f)
        mb.addBox(0f, 1.72f, 0f, 0.20f, 0.20f, 0.20f, 1.0f, 0.72f, 0.15f)
        return mb.build()
    }

    /**
     * 6-Wheel Planetary Surface Exploration Rover (#110, #111)
     */
    fun createSurfaceRover(): MeshData {
        val mb = MeshBuilder()
        // Chassis & Armored Cab
        mb.addTaperedHull(-1.45f, 0.52f, 0.36f, 1.25f, 0.72f, 0.44f, 0.62f, 0.88f, 0.90f, 0.94f)
        mb.addBox(0f, 0.98f, -0.45f, 0.52f, 0.28f, 0.62f, 0.14f, 0.78f, 0.98f)
        // Roof Solar Array & Scanner Mast
        mb.addBox(0f, 1.14f, 0.58f, 0.62f, 0.05f, 0.55f, 0.12f, 0.28f, 0.65f)
        mb.addBox(0.32f, 1.48f, 0.85f, 0.06f, 0.42f, 0.06f, 0.82f, 0.86f, 0.90f)
        mb.addBox(0.32f, 1.92f, 0.85f, 0.16f, 0.12f, 0.16f, 0.22f, 0.95f, 0.85f)
        // 6 Rugged All-Terrain Wheels
        val wheelZ = floatArrayOf(-1.0f, 0.0f, 1.0f)
        for (wz in wheelZ) {
            mb.addBox(-0.88f, 0.32f, wz, 0.22f, 0.32f, 0.32f, 0.18f, 0.20f, 0.24f)
            mb.addBox(0.88f, 0.32f, wz, 0.22f, 0.32f, 0.32f, 0.18f, 0.20f, 0.24f)
        }
        return mb.build()
    }

    /**
     * EVA Astronaut Suit with Gold Visor & Jetpack (#135)
     */
    fun createEvaAstronaut(): MeshData {
        val mb = MeshBuilder()
        // Legs & Boots
        mb.addBox(-0.22f, 0.42f, 0f, 0.14f, 0.42f, 0.16f, 0.88f, 0.90f, 0.94f)
        mb.addBox(0.22f, 0.42f, 0f, 0.14f, 0.42f, 0.16f, 0.88f, 0.90f, 0.94f)
        // Torso & Backpack Jetpack
        mb.addBox(0f, 1.15f, 0f, 0.34f, 0.38f, 0.22f, 0.94f, 0.96f, 1.0f)
        mb.addBox(0f, 1.22f, 0.28f, 0.28f, 0.34f, 0.15f, 0.62f, 0.72f, 0.84f)
        // Arms
        mb.addBox(-0.46f, 1.12f, 0f, 0.12f, 0.34f, 0.12f, 0.90f, 0.92f, 0.96f)
        mb.addBox(0.46f, 1.12f, 0f, 0.12f, 0.34f, 0.12f, 0.90f, 0.92f, 0.96f)
        // Helmet + Gold Visor
        mb.addBox(0f, 1.72f, 0f, 0.24f, 0.24f, 0.24f, 0.95f, 0.96f, 0.98f)
        mb.addBox(0f, 1.74f, -0.20f, 0.19f, 0.15f, 0.08f, 1.0f, 0.76f, 0.18f)
        return mb.build()
    }

    /**
     * Illuminated Planetary Starport Landing Pad (#107, #108)
     */
    fun createLandingPad(): MeshData {
        val mb = MeshBuilder()
        // Main Octagonal Deck
        mb.addBox(0f, 0.3f, 0f, 36f, 0.6f, 36f, 0.28f, 0.32f, 0.38f)
        mb.addBox(0f, 0.95f, 0f, 22f, 0.08f, 22f, 0.18f, 0.22f, 0.28f)
        // Illuminated Cross & Perimeter Beacon Pylons
        mb.addBox(0f, 1.05f, 0f, 16f, 0.06f, 1.8f, 0.98f, 0.76f, 0.14f)
        mb.addBox(0f, 1.05f, 0f, 1.8f, 0.06f, 16f, 0.98f, 0.76f, 0.14f)
        val corners = floatArrayOf(-33f, 33f)
        for (cx in corners) {
            for (cz in corners) {
                mb.addBox(cx, 3.2f, cz, 1.6f, 3.2f, 1.6f, 0.42f, 0.48f, 0.56f)
                mb.addBox(cx, 6.8f, cz, 1.4f, 0.7f, 1.4f, 0.22f, 0.95f, 0.85f)
            }
        }
        return mb.build()
    }
}

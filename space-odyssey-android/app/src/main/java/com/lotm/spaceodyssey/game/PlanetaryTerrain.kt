package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.MeshData
import com.lotm.spaceodyssey.engine.Noise3D
import com.lotm.spaceodyssey.engine.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object PlanetaryTerrain {

    private fun craterRing(x: Float, z: Float, cx: Float, cz: Float, rad: Float, depth: Float): Float {
        val dx = x - cx
        val dz = z - cz
        val d = sqrt(dx * dx + dz * dz)
        if (d > rad * 1.45f) return 0f
        val u = d / rad
        val bowl = if (u < 1.0f) -depth * (1.0f - u * u) else 0f
        val rim = depth * 0.42f * exp(-((u - 1.0f) * (u - 1.0f)) / 0.045f)
        val centralPeak = if (u < 0.28f) depth * 0.36f * (1.0f - u / 0.28f) else 0f
        return bowl + rim + centralPeak
    }

    /**
     * Deterministic procedural heightmap (in meters) supporting:
     * - Multi-octave mountains & valleys (#105)
     * - Terraced impact craters with central peaks (#106)
     * - Deep winding canyon for Canyon Running & Rings (#144, #145)
     * - Flat starport landing basin at origin (0, 0) (#107, #108)
     */
    fun sampleHeight(seed: Float, type: PlanetType, x: Float, z: Float): Float {
        val sInt = seed.toInt()
        val scale1 = 0.0014f
        val scale2 = 0.0058f
        val nLow = Noise3D.fbm(x * scale1 + seed, 0.5f, z * scale1 - seed, sInt, 3) - 0.46f
        val nDetail = Noise3D.fbm(x * scale2, 1.3f, z * scale2, sInt + 73, 2) - 0.5f

        var h = when (type) {
            PlanetType.TERRAN -> nLow * 165f + nDetail * 32f + 12f
            PlanetType.OCEAN -> nLow * 115f + nDetail * 24f - 28f
            PlanetType.DESERT -> nLow * 135f + sin(x * 0.032f + nDetail * 3f) * 8f + 16f
            PlanetType.VOLCANIC -> nLow * 220f + abs(nDetail) * 75f + 18f
            PlanetType.ICE -> nLow * 150f + abs(nDetail) * 48f + 8f
            PlanetType.ANCIENT_RUINS -> nLow * 120f + nDetail * 25f + 14f
            PlanetType.CARBON_DIAMOND -> nLow * 260f + abs(nDetail) * 90f + 22f
            PlanetType.ROGUE -> nLow * 145f + nDetail * 40f + 10f
            PlanetType.SHATTERED -> nLow * 285f + nDetail * 65f + 15f
            PlanetType.MOON -> nLow * 95f + nDetail * 28f + 10f
            PlanetType.GAS_GIANT -> -400f
        }

        // Terraced Impact Craters with Central Peaks (#106)
        if (type == PlanetType.MOON || type == PlanetType.SHATTERED || type == PlanetType.ROGUE || type == PlanetType.DESERT) {
            h += craterRing(x, z, -360f, -240f, 165f, 48f)
            h += craterRing(x, z, 480f, -520f, 220f, 64f)
            h += craterRing(x, z, -590f, 440f, 185f, 52f)
            h += craterRing(x, z, 280f, 620f, 140f, 40f)
        }

        // Carve Canyon Corridor along Z = -400..-2200 around X = 260 + 80*sin(z) (#144)
        if (z < -260f && z > -2400f) {
            val canyonCenterX = 280f + sin(z * 0.0045f) * 110f
            val distToAxis = abs(x - canyonCenterX)
            if (distToAxis < 160f) {
                val t = (distToAxis / 160f)
                val canyonDepth = (1f - t * t) * 82f
                h -= canyonDepth
                if (distToAxis > 95f) h += 38f * ((distToAxis - 95f) / 65f)
            }
        }

        // Flatten Starport Pad landing basin around (0, 0)
        val distOrigin = sqrt(x * x + z * z)
        if (distOrigin < 170f) {
            val blend = ((distOrigin - 90f) / 80f).coerceIn(0f, 1f)
            val smooth = blend * blend * (3f - 2f * blend)
            h = 4f * (1f - smooth) + h * smooth
        }
        return h
    }

    fun sampleNormal(seed: Float, type: PlanetType, x: Float, z: Float): Vec3 {
        val eps = 4.0f
        val hL = sampleHeight(seed, type, x - eps, z)
        val hR = sampleHeight(seed, type, x + eps, z)
        val hD = sampleHeight(seed, type, x, z - eps)
        val hU = sampleHeight(seed, type, x, z + eps)
        return Vec3(hL - hR, 2f * eps, hD - hU).normalized()
    }

    fun buildTerrainMesh(
        surface: PlanetSurfaceState,
        centerX: Float,
        centerZ: Float,
        sizeMeters: Float = 2400f,
        steps: Int = 52
    ): MeshData {
        val snapStep = sizeMeters / steps
        val baseX = kotlin.math.floor((centerX - sizeMeters * 0.5f) / snapStep) * snapStep
        val baseZ = kotlin.math.floor((centerZ - sizeMeters * 0.5f) / snapStep) * snapStep

        val vertsPerSide = steps + 1
        val verts = FloatArray(vertsPerSide * vertsPerSide * MeshData.FLOATS_PER_VERTEX)
        val inds = IntArray(steps * steps * 6)

        val (lowCol, midCol, highCol) = when (surface.planetType) {
            PlanetType.TERRAN -> Triple(Vec3(0.18f, 0.45f, 0.22f), Vec3(0.42f, 0.44f, 0.34f), Vec3(0.86f, 0.90f, 0.96f))
            PlanetType.OCEAN -> Triple(Vec3(0.16f, 0.48f, 0.42f), Vec3(0.32f, 0.52f, 0.38f), Vec3(0.75f, 0.80f, 0.85f))
            PlanetType.DESERT -> Triple(Vec3(0.68f, 0.42f, 0.22f), Vec3(0.82f, 0.58f, 0.32f), Vec3(0.92f, 0.74f, 0.50f))
            PlanetType.VOLCANIC -> Triple(Vec3(0.24f, 0.12f, 0.10f), Vec3(0.14f, 0.12f, 0.14f), Vec3(0.46f, 0.22f, 0.18f))
            PlanetType.ICE -> Triple(Vec3(0.45f, 0.72f, 0.88f), Vec3(0.70f, 0.88f, 0.96f), Vec3(0.94f, 0.98f, 1.0f))
            PlanetType.ANCIENT_RUINS -> Triple(Vec3(0.42f, 0.38f, 0.32f), Vec3(0.58f, 0.50f, 0.38f), Vec3(0.32f, 0.72f, 0.78f))
            PlanetType.CARBON_DIAMOND -> Triple(Vec3(0.12f, 0.14f, 0.20f), Vec3(0.24f, 0.28f, 0.38f), Vec3(0.65f, 0.92f, 1.0f))
            PlanetType.ROGUE -> Triple(Vec3(0.18f, 0.22f, 0.28f), Vec3(0.32f, 0.36f, 0.44f), Vec3(0.58f, 0.65f, 0.72f))
            PlanetType.SHATTERED -> Triple(Vec3(0.28f, 0.16f, 0.18f), Vec3(0.36f, 0.30f, 0.35f), Vec3(0.88f, 0.42f, 0.22f))
            else -> Triple(Vec3(0.42f, 0.43f, 0.46f), Vec3(0.56f, 0.57f, 0.60f), Vec3(0.75f, 0.77f, 0.80f))
        }

        var vPtr = 0
        for (iz in 0..steps) {
            val wz = baseZ + iz * snapStep
            for (ix in 0..steps) {
                val wx = baseX + ix * snapStep
                val wy = sampleHeight(surface.planetSeed, surface.planetType, wx, wz)
                val n = sampleNormal(surface.planetSeed, surface.planetType, wx, wz)

                val t = ((wy + 40f) / 170f).coerceIn(0f, 1f)
                val c = if (t < 0.5f) {
                    lowCol.lerp(midCol, t * 2f)
                } else {
                    midCol.lerp(highCol, (t - 0.5f) * 2f)
                }

                verts[vPtr++] = wx
                verts[vPtr++] = wy
                verts[vPtr++] = wz
                verts[vPtr++] = n.x
                verts[vPtr++] = n.y
                verts[vPtr++] = n.z
                verts[vPtr++] = c.x
                verts[vPtr++] = c.y
                verts[vPtr++] = c.z
            }
        }

        var iPtr = 0
        for (iz in 0 until steps) {
            for (ix in 0 until steps) {
                val a = iz * vertsPerSide + ix
                val b = a + 1
                val c = a + vertsPerSide
                val d = c + 1
                inds[iPtr++] = a; inds[iPtr++] = c; inds[iPtr++] = b
                inds[iPtr++] = b; inds[iPtr++] = c; inds[iPtr++] = d
            }
        }
        return MeshData(verts, inds)
    }

    fun generateSurfaceForPlanet(planet: Planet, dangerLevel: Int): PlanetSurfaceState {
        return generateSurfaceCommon(
            id = planet.id,
            seed = planet.seed,
            type = planet.type,
            nameAr = planet.nameAr,
            nameEn = planet.nameEn,
            gravityG = planet.surfaceGravityG(),
            hasAtmo = planet.hasAtmosphere(),
            dangerLevel = dangerLevel,
            parentPlanetName = null,
            parentColor = null,
            parentHasRings = false
        )
    }

    fun generateSurfaceForMoon(moon: Moon, parent: Planet, dangerLevel: Int): PlanetSurfaceState {
        return generateSurfaceCommon(
            id = moon.id,
            seed = moon.seed,
            type = moon.type,
            nameAr = moon.nameAr,
            nameEn = moon.nameEn,
            gravityG = 0.18f,
            hasAtmo = false,
            dangerLevel = dangerLevel,
            parentPlanetName = parent.nameEn,
            parentColor = parent.colorA,
            parentHasRings = parent.hasRings
        )
    }

    private fun generateSurfaceCommon(
        id: String,
        seed: Float,
        type: PlanetType,
        nameAr: String,
        nameEn: String,
        gravityG: Float,
        hasAtmo: Boolean,
        dangerLevel: Int,
        parentPlanetName: String?,
        parentColor: Vec3?,
        parentHasRings: Boolean
    ): PlanetSurfaceState {
        val rng = Random(seed.toInt() * 7919 + id.hashCode())
        val isLava = type == PlanetType.VOLCANIC || type == PlanetType.SHATTERED
        val hasFluid = isLava || type == PlanetType.TERRAN || type == PlanetType.OCEAN || type == PlanetType.ICE

        val pois = mutableListOf<SurfacePoi>()
        fun placePoi(
            poiId: String,
            pType: SurfacePoiType,
            nAr: String,
            nEn: String,
            x: Float,
            z: Float,
            rad: Float = 28f,
            order: Int = -1,
            credits: Int = 280,
            res: ResourceType? = null,
            yOffset: Float = 0f
        ) {
            val groundY = sampleHeight(seed, type, x, z)
            val y = max(groundY, 0f) + yOffset
            pois.add(SurfacePoi(poiId, pType, nAr, nEn, Vec3(x, y, z), rad, ringOrder = order, rewardCredits = credits, rewardResource = res))
        }

        // 1. Starport Landing Pad (#107, #108)
        placePoi("pad_$id", SurfacePoiType.STARPORT_PAD, "ميناء الهبوط الرئيسي", "Planetary Starport Pad", 0f, 0f, rad = 52f, credits = 0)

        // 2. Geology Crystals (#120, #121)
        repeat(3) { idx ->
            val ang = rng.nextDouble() * 6.283
            val dist = 160f + idx * 140f + rng.nextFloat() * 80f
            placePoi(
                "geo_${id}_$idx",
                SurfacePoiType.GEOLOGY_CRYSTAL,
                "تكوين بلوري معدني #${idx + 1}",
                "Rare Mineral Vein #${idx + 1}",
                (cos(ang) * dist).toFloat(),
                (sin(ang) * dist).toFloat(),
                credits = 320,
                res = if (type == PlanetType.CARBON_DIAMOND) ResourceType.DARK_MATTER else ResourceType.PLASMA_CRYSTAL
            )
        }

        // 3. Exobiology (#122) on life-bearing / oceanic / ice worlds
        if (type == PlanetType.TERRAN || type == PlanetType.OCEAN || type == PlanetType.ICE) {
            repeat(2) { idx ->
                val ang = 1.2 + idx * 2.4
                val dist = 240f + idx * 160f
                placePoi(
                    "exo_${id}_$idx",
                    SurfacePoiType.EXOBIOLOGY,
                    "عينة أحياء فضائية ضوئية",
                    "Bioluminescent Exobiology Sample",
                    (cos(ang) * dist).toFloat(),
                    (sin(ang) * dist).toFloat(),
                    credits = 480,
                    res = ResourceType.MED_SUPPLIES
                )
            }
        }

        // 4. Ancient Alien Obelisk / Ruin Puzzle (#118, #119)
        placePoi(
            "ruin_$id",
            SurfacePoiType.ALIEN_RUIN,
            "مسلة أجنبية قديمة",
            "Ancient Alien Obelisk",
            -340f, 290f,
            rad = 34f,
            credits = 650 + dangerLevel * 120,
            res = ResourceType.ALIEN_RELICS
        )

        // 5. Abandoned Mine & Escape Pod (#117, #131)
        placePoi("mine_$id", SurfacePoiType.ABANDONED_MINE, "منشأة تعدين مهجورة", "Abandoned Mining Outpost", 320f, 260f, rad = 36f, credits = 440, res = ResourceType.TITANIUM)
        placePoi("pod_$id", SurfacePoiType.ESCAPE_POD, "كبسولة نجاة ساقطة", "Downed Escape Pod", -250f, -290f, rad = 28f, credits = 520, res = ResourceType.QUANTUM_CHIPS)

        // 6. Lava Tube Cave & Geyser & Ice Deposit (#113, #126, #132)
        placePoi("cave_$id", SurfacePoiType.LAVA_TUBE, "كهف أنبوب حمم", "Subsurface Lava Tube Entrance", 440f, -150f, rad = 32f, credits = 390, res = ResourceType.DARK_MATTER)
        placePoi("geyser_$id", SurfacePoiType.GEYSER, if (isLava) "فوهة بركانية ساخنة" else "ينبوع جليدي قاذف", if (isLava) "Thermal Magma Geyser" else "Cryo-Plume Geyser", -180f, 380f, rad = 26f, credits = 260)
        placePoi("ice_$id", SurfacePoiType.ICE_DEPOSIT, "خزان وقود جليدي سطحي", "Hydrogen Ice Condenser Vein", 190f, -240f, rad = 28f, credits = 180)

        // 7. Pirate AA Ground Base (#129, #130)
        placePoi(
            "pirbase_$id",
            SurfacePoiType.PIRATE_OUTPOST,
            "قاعدة قراصنة مضادة للطيران",
            "Hostile Pirate AA Outpost",
            -560f, -520f,
            rad = 45f,
            credits = 900 + dangerLevel * 250,
            res = ResourceType.QUANTUM_CHIPS
        )

        // 8. Canyon Running Checkpoints (#144, #145)
        for (ri in 0 until 5) {
            val zPos = -450f - ri * 320f
            val xPos = 280f + sin(zPos * 0.0045f) * 110f
            placePoi(
                "ring_${id}_$ri",
                SurfacePoiType.CANYON_RING,
                "حلقة سباق الأخدود #${ri + 1}",
                "Canyon Checkpoint #${ri + 1}",
                xPos, zPos,
                rad = 55f,
                order = ri,
                credits = 180,
                yOffset = 46f
            )
        }

        val rockets = mutableListOf(
            CivilianRocket(Vec3(85f, 18f, -65f), speedY = 75f, active = true)
        )

        return PlanetSurfaceState(
            planetId = id,
            planetSeed = seed,
            planetType = type,
            planetNameAr = nameAr,
            planetNameEn = nameEn,
            gravityG = gravityG,
            hasAtmosphere = hasAtmo,
            hasOceanOrLava = hasFluid,
            isLavaWorld = isLava,
            parentPlanetName = parentPlanetName,
            parentPlanetColor = parentColor,
            parentHasRings = parentHasRings,
            pois = pois,
            rockets = rockets
        )
    }
}

package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object ProceduralGalaxy {

    private fun mix64(zInput: Long): Long {
        var z = zInput
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun sectorSeed(sx: Int, sy: Int, sz: Int): Long {
        val a = sx.toLong() * 73856093L
        val b = sy.toLong() * 19349663L
        val c = sz.toLong() * 83492791L
        return mix64(a xor b xor c xor 0x5A17_C0DEL)
    }

    /**
     * 4-arm barred spiral Milky Way density [0.0..1.0] across 100,000 ly diameter (radius = 50,000 ly)
     */
    fun sampleGalaxyDensity(xLy: Double, yLy: Double, zLy: Double): Double {
        val r = sqrt(xLy * xLy + zLy * zLy)
        if (r > AstronomicalUnits.GALAXY_RADIUS_LY) return 0.0
        val vertical = exp(-abs(yLy) / (if (r < 8_000.0) 2_800.0 else 850.0))
        val core = exp(-(r * r) / (7_500.0 * 7_500.0)) * 1.15
        val disk = exp(-r / 18_500.0) * 0.55

        val theta = atan2(zLy, xLy)
        val armPhase = ln((r / 3_500.0).coerceAtLeast(1.0)) * 2.4
        var armBoost = 0.0
        for (arm in 0 until 4) {
            val delta = cos(theta - armPhase - arm * (PI * 0.5))
            val bump = ((delta + 1.0) * 0.5)
            armBoost = maxOf(armBoost, bump * bump * bump)
        }
        val radialFade = (1.0 - (r / AstronomicalUnits.GALAXY_RADIUS_LY)).coerceIn(0.0, 1.0)
        return ((core + disk * (0.35 + 0.65 * armBoost)) * vertical * (0.25 + 0.75 * radialFade)).coerceIn(0.0, 1.0)
    }

    fun generateSectorStars(sx: Int, sy: Int, sz: Int): List<StarSummary> {
        val sSize = AstronomicalUnits.SECTOR_SIZE_LY
        val cx = (sx + 0.5) * sSize
        val cy = (sy + 0.5) * sSize
        val cz = (sz + 0.5) * sSize
        val density = sampleGalaxyDensity(cx, cy, cz)
        if (density < 0.02) return emptyList()

        val sSeed = sectorSeed(sx, sy, sz)
        val rng = Random(sSeed)
        val count = ((density * 14.0) + rng.nextDouble() * 3.0).toInt().coerceIn(1, 16)
        val out = ArrayList<StarSummary>(count)

        val sectorPrefixes = arrayOf("ORION", "CYGNUS", "PERSEUS", "SAGITTARIUS", "CARINA", "CENTAURI", "DRACO", "LYRA")
        for (i in 0 until count) {
            val starSeed = mix64(sSeed + i * 9973L)
            val sr = Random(starSeed)
            val px = (sx + sr.nextDouble()) * sSize
            val py = (sy + sr.nextDouble()) * sSize
            val pz = (sz + sr.nextDouble()) * sSize
            val rGal = sqrt(px * px + pz * pz)
            if (rGal > AstronomicalUnits.GALAXY_RADIUS_LY) continue

            val specRoll = sr.nextDouble()
            val spectral: String
            val sunRad: Double
            val core: Vec3
            val edge: Vec3
            val light: Vec3
            when {
                specRoll < 0.42 -> {
                    spectral = "M${sr.nextInt(9)}V"
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.35 + sr.nextDouble() * 0.35)
                    core = Vec3(1.0f, 0.72f, 0.48f)
                    edge = Vec3(0.95f, 0.24f, 0.08f)
                    light = Vec3(1.0f, 0.78f, 0.65f)
                }
                specRoll < 0.72 -> {
                    spectral = "K${sr.nextInt(9)}V"
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.72 + sr.nextDouble() * 0.22)
                    core = Vec3(1.0f, 0.88f, 0.65f)
                    edge = Vec3(1.0f, 0.45f, 0.14f)
                    light = Vec3(1.0f, 0.90f, 0.76f)
                }
                specRoll < 0.88 -> {
                    spectral = "G${sr.nextInt(9)}V"
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.92 + sr.nextDouble() * 0.25)
                    core = Vec3(1.0f, 0.97f, 0.76f)
                    edge = Vec3(1.0f, 0.58f, 0.15f)
                    light = Vec3(1.0f, 0.96f, 0.88f)
                }
                specRoll < 0.96 -> {
                    spectral = "A${sr.nextInt(9)}V"
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (1.5 + sr.nextDouble() * 0.9)
                    core = Vec3(0.88f, 0.96f, 1.0f)
                    edge = Vec3(0.32f, 0.65f, 1.0f)
                    light = Vec3(0.88f, 0.94f, 1.0f)
                }
                else -> {
                    spectral = "B${sr.nextInt(9)}III"
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (3.2 + sr.nextDouble() * 4.5)
                    core = Vec3(0.80f, 0.90f, 1.0f)
                    edge = Vec3(0.45f, 0.25f, 1.0f)
                    light = Vec3(0.86f, 0.90f, 1.0f)
                }
            }

            val prefix = sectorPrefixes[abs((sx + sz + i)) % sectorPrefixes.size]
            val code = abs(starSeed % 9999L)
            val nameEn = "$prefix-$code $spectral"
            val nameAr = "نجم $prefix-$code ($spectral)"

            val danger = when {
                rGal < 8_000.0 -> 5
                rGal > 38_000.0 -> 4
                sr.nextDouble() < 0.35 -> 3
                else -> 2
            }

            val nebA = Vec3(0.05f + sr.nextFloat() * 0.28f, 0.05f + sr.nextFloat() * 0.22f, 0.18f + sr.nextFloat() * 0.40f)
            val nebB = Vec3(0.10f + sr.nextFloat() * 0.55f, 0.20f + sr.nextFloat() * 0.50f, 0.30f + sr.nextFloat() * 0.60f)

            out.add(
                StarSummary(
                    seed = starSeed,
                    storyIndex = -1,
                    nameAr = nameAr,
                    nameEn = nameEn,
                    descAr = "نظام نجمي إجرائي على بُعد ${rGal.toInt()} سنة ضوئية من نواة المجرة",
                    descEn = "Procedural star system ${rGal.toInt()} ly from Galactic Core",
                    spectralClass = spectral,
                    dangerLevel = danger,
                    galPosLy = Vec3d(px, py, pz),
                    sunRadiusMeters = sunRad,
                    starCoreColor = core,
                    starEdgeColor = edge,
                    sunLightColor = light,
                    nebulaA = nebA,
                    nebulaB = nebB
                )
            )
        }
        return out
    }

    fun findStarsNear(centerLy: Vec3d, sectorRadius: Int = 1, maxCount: Int = 16): List<StarSummary> {
        val sSize = AstronomicalUnits.SECTOR_SIZE_LY
        val csx = floor(centerLy.x / sSize).toInt()
        val csy = floor(centerLy.y / sSize).toInt()
        val csz = floor(centerLy.z / sSize).toInt()
        val found = ArrayList<StarSummary>()
        for (dx in -sectorRadius..sectorRadius) {
            for (dz in -sectorRadius..sectorRadius) {
                found.addAll(generateSectorStars(csx + dx, csy, csz + dz))
            }
        }
        return found.sortedBy { it.galPosLy.distanceSqTo(centerLy) }.take(maxCount)
    }

    fun buildSystemFromSummary(summary: StarSummary, storySystems: List<StarSystem>): StarSystem {
        if (summary.storyIndex in storySystems.indices) {
            return storySystems[summary.storyIndex]
        }
        val rng = Random(summary.seed)
        val planetCount = 2 + rng.nextInt(5) // 2..6 real-scale planets
        val planets = ArrayList<Planet>(planetCount)
        val au = AstronomicalUnits.AU_METERS
        var curAu = 0.38 + rng.nextDouble() * 0.25

        for (i in 0 until planetCount) {
            val typeRoll = rng.nextInt(5)
            val pType = PlanetType.entries[typeRoll]
            val radiusM = when (pType) {
                PlanetType.TERRAN -> 5_400_000.0 + rng.nextDouble() * 2_600_000.0
                PlanetType.GAS_GIANT -> 45_000_000.0 + rng.nextDouble() * 35_000_000.0
                PlanetType.VOLCANIC -> 2_400_000.0 + rng.nextDouble() * 2_400_000.0
                PlanetType.ICE -> 3_200_000.0 + rng.nextDouble() * 19_000_000.0
                PlanetType.RUINS -> 4_200_000.0 + rng.nextDouble() * 3_500_000.0
            }
            val (cA, cB, atmo) = when (pType) {
                PlanetType.TERRAN -> Triple(Vec3(0.08f, 0.35f, 0.72f), Vec3(0.20f, 0.60f, 0.28f), Vec3(0.35f, 0.75f, 1.0f))
                PlanetType.GAS_GIANT -> Triple(Vec3(0.84f, 0.62f, 0.36f), Vec3(0.45f, 0.28f, 0.18f), Vec3(0.92f, 0.72f, 0.45f))
                PlanetType.VOLCANIC -> Triple(Vec3(0.14f, 0.08f, 0.09f), Vec3(1.0f, 0.30f, 0.06f), Vec3(1.0f, 0.35f, 0.12f))
                PlanetType.ICE -> Triple(Vec3(0.65f, 0.85f, 0.98f), Vec3(0.24f, 0.54f, 0.82f), Vec3(0.48f, 0.88f, 1.0f))
                PlanetType.RUINS -> Triple(Vec3(0.42f, 0.34f, 0.28f), Vec3(0.24f, 0.22f, 0.34f), Vec3(0.32f, 0.92f, 1.0f))
            }
            val orbitRadiusM = curAu * au
            val angle = rng.nextDouble() * 2.0 * PI
            val hasRings = (pType == PlanetType.GAS_GIANT && rng.nextDouble() < 0.75) || rng.nextDouble() < 0.15
            val resPool = ResourceType.entries
            val p = Planet(
                id = "proc_${summary.seed}_p$i",
                nameAr = "${summary.nameEn} - كوكب ${i + 1}",
                nameEn = "${summary.nameEn} ${roman(i + 1)}",
                descAr = "كوكب بنصف قطر حقيقي ${(radiusM / 1000.0).toInt()} كم في مدار ${String.format("%.2f", curAu)} AU",
                descEn = "Real-scale world (${(radiusM / 1000.0).toInt()} km radius) at ${String.format("%.2f", curAu)} AU",
                type = pType,
                seed = (abs(summary.seed % 1000L) + i * 29).toFloat(),
                orbitRadiusMeters = orbitRadiusM,
                orbitSpeed = 0.00018 / sqrt(curAu),
                orbitAngle = angle,
                radiusMeters = radiusM,
                colorA = cA,
                colorB = cB,
                atmoColor = atmo,
                hasRings = hasRings,
                ringColor = Vec3(0.75f + rng.nextFloat() * 0.2f, 0.72f + rng.nextFloat() * 0.2f, 0.65f + rng.nextFloat() * 0.2f),
                anomalyResource = resPool[rng.nextInt(resPool.size)]
            )
            p.pos = Vec3d(cos(angle) * orbitRadiusM, 0.0, sin(angle) * orbitRadiusM)
            planets.add(p)
            curAu *= (1.45 + rng.nextDouble() * 0.55)
        }

        // Orbital Space Station around the first planet
        val anchorPlanet = planets.first()
        val stationOffset = Vec3d(anchorPlanet.radiusMeters + 5_500_000.0, 220_000.0, 0.0)
        val stationPos = anchorPlanet.pos + stationOffset
        val market = HashMap<ResourceType, Float>()
        for (r in ResourceType.entries) {
            market[r] = (0.75f + rng.nextFloat() * 0.75f).coerceIn(0.65f, 1.85f)
        }
        val station = SpaceStation(
            id = "st_${summary.seed}",
            nameAr = "محطة ${summary.nameEn}",
            nameEn = "${summary.nameEn} Outpost",
            pos = stationPos,
            marketMultipliers = market
        )

        // Return Warp Gate to Solis Prime near station
        val returnSeed = storySystems.firstOrNull()?.seed ?: 1001L
        val gate = WarpGate(
            id = "gate_${summary.seed}",
            nameAr = "بوابة العودة -> سوليس برايم",
            nameEn = "Gate -> Solis Prime",
            pos = stationPos + Vec3d(-22_000.0, 2_500.0, -32_000.0),
            targetSystemSeed = returnSeed,
            targetSystemIndex = 0,
            glowColor = Vec3(0.3f, 0.85f, 1.0f)
        )

        val asteroids = GalaxyGenerator.generateLocalAsteroidCluster(
            prefix = "proc_${summary.seed}",
            center = stationPos + Vec3d(18_000.0, 0.0, -15_000.0),
            count = 36,
            orePool = listOf(ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER),
            danger = summary.dangerLevel,
            rng = rng
        )
        val enemies = GalaxyGenerator.generateLocalPirates(
            prefix = "proc_${summary.seed}",
            center = stationPos + Vec3d(34_000.0, 0.0, -28_000.0),
            count = 2 + summary.dangerLevel,
            danger = summary.dangerLevel,
            hasBoss = summary.dangerLevel >= 4,
            bossNameAr = "حارس القطاع الشارد",
            bossNameEn = "Sector Rogue Dreadnought",
            rng = rng
        )

        return StarSystem(
            index = -1,
            seed = summary.seed,
            id = "sys_${summary.seed}",
            nameAr = summary.nameAr,
            nameEn = summary.nameEn,
            descAr = summary.descAr,
            descEn = summary.descEn,
            spectralClass = summary.spectralClass,
            dangerLevel = summary.dangerLevel,
            galPosLy = summary.galPosLy,
            starCoreColor = summary.starCoreColor,
            starEdgeColor = summary.starEdgeColor,
            sunLightColor = summary.sunLightColor,
            sunRadiusMeters = summary.sunRadiusMeters,
            nebulaA = summary.nebulaA,
            nebulaB = summary.nebulaB,
            planets = planets,
            stations = mutableListOf(station),
            warpGates = mutableListOf(gate),
            asteroids = asteroids,
            enemies = enemies
        )
    }

    private fun roman(n: Int): String = when (n) {
        1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; 5 -> "V"; else -> "VI"
    }
}

object GalaxyGenerator {

    fun generateGalaxy(seed: Long = 2026L): List<StarSystem> {
        val rng = Random(seed)
        val systems = ArrayList<StarSystem>(5)
        val au = AstronomicalUnits.AU_METERS

        // 0: Solis Prime (Real Earth-Sun Astronomical Dimensions!)
        systems.add(
            buildStorySystem(
                index = 0,
                sysSeed = 1001L,
                id = "solis",
                nameAr = "سوليس برايم (نظام شمسي حقيقي)",
                nameEn = "Solis Prime (1:1 Solar Scale)",
                descAr = "النظام المركزي بأبعاد فلكية حقيقية (1 AU = 149.6M km)",
                descEn = "Central system at true astronomical scale (1 AU = 149.6M km)",
                spectral = "G2V",
                danger = 1,
                galPosLy = Vec3d(0.0, 22.0, 26_000.0),
                starCore = Vec3(1.0f, 0.96f, 0.72f),
                starEdge = Vec3(1.0f, 0.52f, 0.12f),
                sunLight = Vec3(1.0f, 0.96f, 0.88f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS, // 696,340 km!
                nebulaA = Vec3(0.05f, 0.16f, 0.42f),
                nebulaB = Vec3(0.12f, 0.45f, 0.65f),
                planets = mutableListOf(
                    Planet(
                        "solis_cinder", "بايرا I (بركاني)", "Pyra I",
                        "كوكب داخلي عند 0.39 AU بنصف قطر 2,440 كم",
                        "Inner scorched world at 0.39 AU (radius 2,440 km)",
                        PlanetType.VOLCANIC, 11f, 0.39 * au, 0.0002, 2.3, 2_440_000.0,
                        Vec3(0.18f, 0.09f, 0.08f), Vec3(1.0f, 0.38f, 0.08f), Vec3(1.0f, 0.35f, 0.12f),
                        anomalyResource = ResourceType.TITANIUM
                    ),
                    Planet(
                        "solis_terra", "تيرا نوفا (أبعاد الأرض)", "Terra Nova",
                        "عالم حيوي عند 1.00 AU بنصف قطر حقيقي 6,371 كم",
                        "Earth-sized world at 1.00 AU (exact 6,371 km radius)",
                        PlanetType.TERRAN, 42f, 1.00 * au, 0.00005, PI * 0.5, AstronomicalUnits.EARTH_RADIUS_METERS,
                        Vec3(0.10f, 0.34f, 0.72f), Vec3(0.20f, 0.58f, 0.28f), Vec3(0.32f, 0.72f, 1.0f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS
                    ),
                    Planet(
                        "solis_aurelia", "أوريليا (عملاق غازي)", "Aurelia Major",
                        "عملاق غازي عند 5.20 AU بنصف قطر 69,911 كم وحلقات ضخمة",
                        "Jupiter-scale gas giant at 5.20 AU (69,911 km radius)",
                        PlanetType.GAS_GIANT, 89f, 5.20 * au, 0.00001, 0.85, AstronomicalUnits.JUPITER_RADIUS_METERS,
                        Vec3(0.86f, 0.64f, 0.34f), Vec3(0.55f, 0.32f, 0.18f), Vec3(0.95f, 0.75f, 0.45f),
                        hasRings = true, ringColor = Vec3(0.92f, 0.82f, 0.64f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL
                    )
                ),
                primaryPlanetIdx = 1,
                stationNameAr = "محطة قلعة ألفا",
                stationNameEn = "Citadel Alpha",
                gateSpecs = listOf(
                    GateSpec("gate_sol_vega", "بوابة حدود فيغا (25 ly)", "Gate -> Vega Frontier (25 ly)", 1002L, 1, Vec3(0.2f, 0.85f, 1.0f)),
                    GateSpec("gate_sol_aether", "بوابة نواة الأثير (26k ly)", "Gate -> Aether Core (26k ly)", 1005L, 4, Vec3(1.0f, 0.78f, 0.25f))
                ),
                pirateCount = 3,
                hasBoss = false,
                rng = rng
            )
        )

        // 1: Vega Frontier (25.04 ly away!)
        systems.add(
            buildStorySystem(
                index = 1,
                sysSeed = 1002L,
                id = "vega",
                nameAr = "حدود فيغا",
                nameEn = "Vega Frontier",
                descAr = "قطاع التعدين الحدودي على بُعد 25 سنة ضوئية",
                descEn = "Mineral-rich mining sector 25.04 light-years from Solis",
                spectral = "A0V",
                danger = 2,
                galPosLy = Vec3d(14.2, 18.0, 25_975.0),
                starCore = Vec3(0.85f, 0.95f, 1.0f),
                starEdge = Vec3(0.30f, 0.62f, 1.0f),
                sunLight = Vec3(0.86f, 0.93f, 1.0f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 2.36,
                nebulaA = Vec3(0.04f, 0.24f, 0.38f),
                nebulaB = Vec3(0.15f, 0.68f, 0.78f),
                planets = mutableListOf(
                    Planet(
                        "vega_ignis", "إغنيس الملتهب", "Ignis Prime",
                        "عالم بركاني عند 0.62 AU (نصف قطر 4,800 كم)",
                        "Magma world at 0.62 AU (4,800 km radius)",
                        PlanetType.VOLCANIC, 19f, 0.62 * au, 0.00012, 1.1, 4_800_000.0,
                        Vec3(0.14f, 0.08f, 0.09f), Vec3(1.0f, 0.32f, 0.05f), Vec3(1.0f, 0.42f, 0.14f),
                        anomalyResource = ResourceType.FUSION_CELLS
                    ),
                    Planet(
                        "vega_cryos", "كرايوس الجليدي", "Cryos IV",
                        "عملاق جليدي عند 2.40 AU بحلقات بلورية (24,700 كم)",
                        "Ice giant at 2.40 AU with crystal rings (24,700 km radius)",
                        PlanetType.ICE, 53f, 2.40 * au, 0.00004, PI * 0.5, 24_700_000.0,
                        Vec3(0.68f, 0.88f, 0.98f), Vec3(0.25f, 0.56f, 0.82f), Vec3(0.45f, 0.90f, 1.0f),
                        hasRings = true, ringColor = Vec3(0.62f, 0.88f, 1.0f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL
                    ),
                    Planet(
                        "vega_verdant", "فيردانت الحدودي", "Verdant Outpost",
                        "أرض عملاقة عند 4.10 AU (نصف قطر 8,900 كم)",
                        "Super-Earth colony at 4.10 AU (8,900 km radius)",
                        PlanetType.TERRAN, 71f, 4.10 * au, 0.00002, 4.4, 8_900_000.0,
                        Vec3(0.12f, 0.42f, 0.66f), Vec3(0.26f, 0.65f, 0.38f), Vec3(0.36f, 0.82f, 0.95f),
                        anomalyResource = ResourceType.MED_SUPPLIES
                    )
                ),
                primaryPlanetIdx = 1,
                stationNameAr = "قاعدة تعدين فيغا",
                stationNameEn = "Vega Mining Outpost",
                gateSpecs = listOf(
                    GateSpec("gate_vega_sol", "بوابة سوليس برايم", "Gate -> Solis Prime", 1001L, 0, Vec3(1.0f, 0.78f, 0.3f)),
                    GateSpec("gate_vega_neb", "بوابة سديم X-9", "Gate -> Nebula X-9", 1003L, 2, Vec3(0.75f, 0.35f, 1.0f))
                ),
                pirateCount = 5,
                hasBoss = false,
                rng = rng
            )
        )

        // 2: Nebula X-9
        systems.add(
            buildStorySystem(
                index = 2,
                sysSeed = 1003L,
                id = "nebula",
                nameAr = "سديم X-9",
                nameEn = "Nebula X-9",
                descAr = "سديم أرجواني على بُعد 3,600 سنة ضوئية يحتضن أطلال زينوس",
                descEn = "Violet nebula 3,600 ly away hiding Xenos Ringworld",
                spectral = "PSR",
                danger = 3,
                galPosLy = Vec3d(-420.0, -140.0, 22_400.0),
                starCore = Vec3(0.95f, 0.78f, 1.0f),
                starEdge = Vec3(0.68f, 0.22f, 1.0f),
                sunLight = Vec3(0.92f, 0.84f, 1.0f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 0.55,
                nebulaA = Vec3(0.26f, 0.06f, 0.44f),
                nebulaB = Vec3(0.08f, 0.62f, 0.74f),
                planets = mutableListOf(
                    Planet(
                        "neb_xenos", "أطلال زينوس", "Xenos Ringworld",
                        "عالم أثري عند 1.25 AU (نصف قطر 9,400 كم)",
                        "Ancient alien world at 1.25 AU (9,400 km radius)",
                        PlanetType.RUINS, 108f, 1.25 * au, 0.00005, PI * 0.5, 9_400_000.0,
                        Vec3(0.45f, 0.34f, 0.28f), Vec3(0.26f, 0.22f, 0.32f), Vec3(0.32f, 0.92f, 1.0f),
                        hasRings = true, ringColor = Vec3(0.55f, 0.42f, 1.0f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    ),
                    Planet(
                        "neb_glacier", "صدى الجليد", "Echo Glacier",
                        "كوكب متجمد عند 3.60 AU (نصف قطر 14,200 كم)",
                        "Frozen world at 3.60 AU (14,200 km radius)",
                        PlanetType.ICE, 134f, 3.60 * au, 0.00002, 3.6, 14_200_000.0,
                        Vec3(0.58f, 0.72f, 0.95f), Vec3(0.32f, 0.24f, 0.62f), Vec3(0.70f, 0.45f, 1.0f),
                        anomalyResource = ResourceType.DARK_MATTER
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "مركز أبحاث الأعماق",
                stationNameEn = "Deep Space Nexus",
                gateSpecs = listOf(
                    GateSpec("gate_neb_vega", "بوابة حدود فيغا", "Gate -> Vega Frontier", 1002L, 1, Vec3(0.25f, 0.85f, 1.0f)),
                    GateSpec("gate_neb_crim", "بوابة الفراغ القرمزي", "Gate -> Crimson Void", 1004L, 3, Vec3(1.0f, 0.25f, 0.28f))
                ),
                pirateCount = 6,
                hasBoss = false,
                rng = rng
            )
        )

        // 3: Crimson Void
        systems.add(
            buildStorySystem(
                index = 3,
                sysSeed = 1004L,
                id = "crimson",
                nameAr = "الفراغ القرمزي",
                nameEn = "Crimson Void",
                descAr = "قطاع عملاق أحمر في الذراع الداخلي للمجرة (13,500 ly)",
                descEn = "Red Giant sector in the inner spiral arm (13,500 ly)",
                spectral = "M1III",
                danger = 5,
                galPosLy = Vec3d(4_200.0, -90.0, 12_800.0),
                starCore = Vec3(1.0f, 0.62f, 0.35f),
                starEdge = Vec3(0.95f, 0.12f, 0.08f),
                sunLight = Vec3(1.0f, 0.72f, 0.60f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 18.0, // Red Giant!
                nebulaA = Vec3(0.38f, 0.04f, 0.08f),
                nebulaB = Vec3(0.72f, 0.18f, 0.12f),
                planets = mutableListOf(
                    Planet(
                        "crim_hades", "نواة هاديس", "Hades Core",
                        "عالم منصهر عند 2.10 AU (نصف قطر 7,600 كم)",
                        "Molten planet at 2.10 AU (7,600 km radius)",
                        PlanetType.VOLCANIC, 203f, 2.10 * au, 0.00004, PI * 0.5, 7_600_000.0,
                        Vec3(0.12f, 0.05f, 0.06f), Vec3(1.0f, 0.20f, 0.06f), Vec3(1.0f, 0.26f, 0.16f),
                        anomalyResource = ResourceType.DARK_MATTER
                    ),
                    Planet(
                        "crim_obsidian", "قمر الأوبسيديان", "Obsidian Bastion",
                        "حصن مهجور عند 4.80 AU (نصف قطر 5,900 كم)",
                        "Abandoned fortress world at 4.80 AU (5,900 km radius)",
                        PlanetType.RUINS, 241f, 4.80 * au, 0.00001, 4.9, 5_900_000.0,
                        Vec3(0.24f, 0.20f, 0.24f), Vec3(0.45f, 0.18f, 0.18f), Vec3(1.0f, 0.32f, 0.35f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "ميناء القراصنة الحر",
                stationNameEn = "Freeport Corsair",
                gateSpecs = listOf(
                    GateSpec("gate_crim_neb", "بوابة سديم X-9", "Gate -> Nebula X-9", 1003L, 2, Vec3(0.75f, 0.35f, 1.0f)),
                    GateSpec("gate_crim_aeth", "بوابة نواة الأثير", "Gate -> Aether Core", 1005L, 4, Vec3(1.0f, 0.80f, 0.25f))
                ),
                pirateCount = 6,
                hasBoss = true,
                bossNameAr = "المدمرة القرمزية",
                bossNameEn = "Crimson Dreadnought",
                rng = rng
            )
        )

        // 4: Aether Core (Galactic Core!)
        systems.add(
            buildStorySystem(
                index = 4,
                sysSeed = 1005L,
                id = "aether",
                nameAr = "نواة الأثير (مركز المجرة)",
                nameEn = "Aether Core (Galactic Center)",
                descAr = "قلب المجرة الذهبي على بُعد 300 سنة ضوئية من الثقب الأسود المركزي",
                descEn = "Galactic heart 300 ly from Sagittarius A* central core",
                spectral = "O9V",
                danger = 4,
                galPosLy = Vec3d(120.0, 45.0, 280.0),
                starCore = Vec3(1.0f, 0.98f, 0.85f),
                starEdge = Vec3(0.96f, 0.75f, 0.22f),
                sunLight = Vec3(1.0f, 0.95f, 0.82f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 5.2,
                nebulaA = Vec3(0.24f, 0.16f, 0.04f),
                nebulaB = Vec3(0.16f, 0.62f, 0.75f),
                planets = mutableListOf(
                    Planet(
                        "aeth_elysium", "إليزيوم", "Elysium Prime",
                        "جنة مدارية عند 1.65 AU (نصف قطر 8,100 كم)",
                        "Paradise mega-city world at 1.65 AU (8,100 km radius)",
                        PlanetType.TERRAN, 311f, 1.65 * au, 0.00004, PI * 0.5, 8_100_000.0,
                        Vec3(0.08f, 0.45f, 0.68f), Vec3(0.24f, 0.72f, 0.42f), Vec3(0.45f, 0.95f, 0.92f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS
                    ),
                    Planet(
                        "aeth_sanctum", "سانكتوم دايسون", "Sanctum Dyson",
                        "عالم دايسون عند 3.90 AU محاط بحلقات ذهبية (42,000 كم)",
                        "Dyson megastructure world at 3.90 AU (42,000 km radius)",
                        PlanetType.RUINS, 355f, 3.90 * au, 0.00002, 3.9, 42_000_000.0,
                        Vec3(0.62f, 0.48f, 0.25f), Vec3(0.28f, 0.24f, 0.30f), Vec3(1.0f, 0.84f, 0.30f),
                        hasRings = true, ringColor = Vec3(1.0f, 0.86f, 0.38f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "ترسانة الأثير العظمى",
                stationNameEn = "Aether Grand Shipyard",
                gateSpecs = listOf(
                    GateSpec("gate_aeth_sol", "بوابة سوليس برايم", "Gate -> Solis Prime", 1001L, 0, Vec3(0.3f, 0.85f, 1.0f)),
                    GateSpec("gate_aeth_crim", "بوابة الفراغ القرمزي", "Gate -> Crimson Void", 1004L, 3, Vec3(1.0f, 0.28f, 0.25f))
                ),
                pirateCount = 4,
                hasBoss = true,
                bossNameAr = "الحارس الأثيري الشارد",
                bossNameEn = "Rogue Aether Guardian",
                rng = rng
            )
        )

        return systems
    }

    private data class GateSpec(val id: String, val nameAr: String, val nameEn: String, val targetSeed: Long, val targetIdx: Int, val color: Vec3)

    private fun buildStorySystem(
        index: Int,
        sysSeed: Long,
        id: String,
        nameAr: String,
        nameEn: String,
        descAr: String,
        descEn: String,
        spectral: String,
        danger: Int,
        galPosLy: Vec3d,
        starCore: Vec3,
        starEdge: Vec3,
        sunLight: Vec3,
        sunRadiusM: Double,
        nebulaA: Vec3,
        nebulaB: Vec3,
        planets: MutableList<Planet>,
        primaryPlanetIdx: Int,
        stationNameAr: String,
        stationNameEn: String,
        gateSpecs: List<GateSpec>,
        pirateCount: Int,
        hasBoss: Boolean,
        bossNameAr: String = "المدمرة",
        bossNameEn: String = "Dreadnought",
        rng: Random
    ): StarSystem {
        for (p in planets) {
            p.pos = Vec3d(cos(p.orbitAngle) * p.orbitRadiusMeters, 0.0, sin(p.orbitAngle) * p.orbitRadiusMeters)
        }

        val host = planets[primaryPlanetIdx]
        val orbitOffsetDist = host.radiusMeters + (host.radiusMeters * 0.95).coerceAtLeast(5_200_000.0)
        // Station sits in orbit towards the +Z side relative to host planet
        val stationPos = host.pos + Vec3d(0.0, 250_000.0, orbitOffsetDist)

        val market = HashMap<ResourceType, Float>()
        for (res in ResourceType.entries) {
            val baseMult = 0.78f + rng.nextFloat() * 0.55f
            val dangerBonus = if (res.isOre) 1f + danger * 0.08f else 1f + (5 - danger) * 0.04f
            val specialized = when {
                index == 0 && res == ResourceType.MED_SUPPLIES -> 0.72f
                index == 1 && res == ResourceType.IRON -> 1.25f
                index == 2 && res == ResourceType.QUANTUM_CHIPS -> 1.35f
                index == 3 && res == ResourceType.ALIEN_RELICS -> 1.55f
                index == 4 && res == ResourceType.DARK_MATTER -> 1.48f
                else -> 1f
            }
            market[res] = (baseMult * dangerBonus * specialized).coerceIn(0.60f, 1.95f)
        }

        val station = SpaceStation(
            id = "st_$id",
            nameAr = stationNameAr,
            nameEn = stationNameEn,
            pos = stationPos,
            marketMultipliers = market
        )

        val gates = gateSpecs.mapIndexed { idx, g ->
            val gOffset = Vec3d((idx * 2 - 1) * 26_000.0, 2_500.0, -34_000.0)
            WarpGate(g.id, g.nameAr, g.nameEn, stationPos + gOffset, g.targetSeed, g.targetIdx, g.color)
        }.toMutableList()

        val asteroids = generateLocalAsteroidCluster(
            prefix = id,
            center = stationPos + Vec3d(24_000.0, 0.0, -18_000.0),
            count = 45,
            orePool = when (index) {
                0 -> listOf(ResourceType.IRON, ResourceType.IRON, ResourceType.TITANIUM)
                1 -> listOf(ResourceType.IRON, ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL)
                2 -> listOf(ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER)
                else -> listOf(ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER, ResourceType.DARK_MATTER)
            },
            danger = danger,
            rng = rng
        )

        val enemies = generateLocalPirates(
            prefix = id,
            center = stationPos + Vec3d(-32_000.0, 2_000.0, -45_000.0),
            count = pirateCount,
            danger = danger,
            hasBoss = hasBoss,
            bossNameAr = bossNameAr,
            bossNameEn = bossNameEn,
            rng = rng
        )

        return StarSystem(
            index = index,
            seed = sysSeed,
            id = id,
            nameAr = nameAr,
            nameEn = nameEn,
            descAr = descAr,
            descEn = descEn,
            spectralClass = spectral,
            dangerLevel = danger,
            galPosLy = galPosLy,
            starCoreColor = starCore,
            starEdgeColor = starEdge,
            sunLightColor = sunLight,
            sunRadiusMeters = sunRadiusM,
            nebulaA = nebulaA,
            nebulaB = nebulaB,
            planets = planets,
            stations = mutableListOf(station),
            warpGates = gates,
            asteroids = asteroids,
            enemies = enemies
        )
    }

    fun generateLocalAsteroidCluster(
        prefix: String,
        center: Vec3d,
        count: Int,
        orePool: List<ResourceType>,
        danger: Int,
        rng: Random
    ): MutableList<Asteroid> {
        val list = ArrayList<Asteroid>(count)
        for (i in 0 until count) {
            val angle = (i.toDouble() / count) * (2.0 * PI) + rng.nextDouble() * 0.4
            val dist = 6_000.0 + rng.nextDouble() * 38_000.0
            val yOff = (rng.nextDouble() - 0.5) * 9_000.0
            val pos = center + Vec3d(cos(angle) * dist, yOff, sin(angle) * dist)
            val rad = 85.0 + rng.nextDouble() * 210.0
            val ore = orePool[rng.nextInt(orePool.size)]
            val hp = 50f + (rad.toFloat() * 0.25f) + danger * 14f
            val axis = Vec3(rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f).normalized()
            list.add(
                Asteroid(
                    id = "${prefix}_ast_$i",
                    pos = pos,
                    radiusMeters = rad,
                    variant = i % 3,
                    oreType = ore,
                    hp = hp,
                    maxHp = hp,
                    rotAxis = axis,
                    rotSpeed = 0.22f + rng.nextFloat() * 0.5f
                )
            )
        }
        return list
    }

    fun generateLocalPirates(
        prefix: String,
        center: Vec3d,
        count: Int,
        danger: Int,
        hasBoss: Boolean,
        bossNameAr: String,
        bossNameEn: String,
        rng: Random
    ): MutableList<EnemyShip> {
        val enemies = ArrayList<EnemyShip>(count + 1)
        for (i in 0 until count) {
            val a = rng.nextDouble() * (2.0 * PI)
            val d = 8_000.0 + rng.nextDouble() * 32_000.0
            val anchor = center + Vec3d(cos(a) * d, (rng.nextDouble() - 0.5) * 6_000.0, sin(a) * d)
            val maxHp = 80f + danger * 35f
            val maxSh = 45f + danger * 28f
            enemies.add(
                EnemyShip(
                    id = "${prefix}_pirate_$i",
                    nameAr = "قرصان فضائي #${i + 1}",
                    nameEn = "Space Raider #${i + 1}",
                    pos = anchor,
                    hp = maxHp,
                    maxHp = maxHp,
                    shield = maxSh,
                    maxShield = maxSh,
                    scaleMeters = 14f,
                    isBoss = false,
                    bountyCredits = 220 + danger * 110,
                    homeAnchor = anchor,
                    patrolAngle = rng.nextFloat() * 6.28f
                )
            )
        }
        if (hasBoss) {
            val bossPos = center + Vec3d(0.0, 2_500.0, -24_000.0)
            val hp = 520f + danger * 95f
            val sh = 320f + danger * 75f
            enemies.add(
                EnemyShip(
                    id = "${prefix}_boss",
                    nameAr = bossNameAr,
                    nameEn = bossNameEn,
                    pos = bossPos,
                    hp = hp,
                    maxHp = hp,
                    shield = sh,
                    maxShield = sh,
                    scaleMeters = 38f,
                    isBoss = true,
                    bountyCredits = 1800 + danger * 400,
                    homeAnchor = bossPos
                )
            )
        }
        return enemies
    }

    fun defaultMissions(): MutableList<Mission> = mutableListOf(
        Mission(
            id = "m_first_scan",
            type = MissionType.SCAN_PLANET,
            titleAr = "مسح كوكب تيرا نوفا (6,371 كم)",
            titleEn = "Scan Planet Terra Nova (6,371 km)",
            descAr = "اقترب من مدار أي كوكب بالسرعة الضوئية واضغط تعدين/مسح لجمع البيانات",
            descEn = "Supercruise into any planet's orbital zone and hold MINE/SCAN",
            targetSystemIndex = 0,
            targetCount = 1,
            rewardCredits = 650,
            rewardXp = 120,
            accepted = true
        ),
        Mission(
            id = "m_mine_asteroids",
            type = MissionType.MINE,
            titleAr = "تعدين الكويكبات المدارية",
            titleEn = "Mine Orbital Asteroids",
            descAr = "استخرج 6 وحدات من خامات الفضاء عبر تدمير الكويكبات",
            descEn = "Harvest 6 units of space ore by mining asteroids",
            targetSystemIndex = 0,
            targetCount = 6,
            rewardCredits = 800,
            rewardXp = 150,
            accepted = true
        ),
        Mission(
            id = "m_pirate_bounty",
            type = MissionType.BOUNTY,
            titleAr = "تطهير القراصنة",
            titleEn = "Clear Pirate Raiders",
            descAr = "دمّر 3 سفن قراصنة في أي نظام نجمي بالمجرة",
            descEn = "Destroy 3 pirate raiders in any star system",
            targetSystemIndex = 1,
            targetCount = 3,
            rewardCredits = 1400,
            rewardXp = 250,
            accepted = true
        ),
        Mission(
            id = "m_explore_nebula",
            type = MissionType.SCAN_PLANET,
            titleAr = "استكشاف سديم X-9",
            titleEn = "Explore Nebula X-9",
            descAr = "اقفز إلى سديم X-9 (3,600 سنة ضوئية) وامسح كوكبين جديدين",
            descEn = "Hyperjump to Nebula X-9 (3,600 ly) and scan 2 planets",
            targetSystemIndex = 2,
            targetCount = 2,
            rewardCredits = 2200,
            rewardXp = 400,
            accepted = false
        ),
        Mission(
            id = "m_crimson_boss",
            type = MissionType.BOUNTY,
            titleAr = "صيد المدمرة القرمزية",
            titleEn = "Hunt Crimson Dreadnought",
            descAr = "ادخل الفراغ القرمزي وأسقط 5 سفن معادية",
            descEn = "Enter Crimson Void and defeat 5 hostile pirate ships",
            targetSystemIndex = 3,
            targetCount = 5,
            rewardCredits = 4500,
            rewardXp = 850,
            accepted = false
        )
    )
}

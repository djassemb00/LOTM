package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.OrbitalMechanics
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
            val starKind: StarKind
            val sunRad: Double
            val core: Vec3
            val edge: Vec3
            val light: Vec3
            val tempK: Int
            val massSol: Double
            val lumSol: Double
            val ageGyr: Double
            when {
                specRoll < 0.30 -> {
                    spectral = "M${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.35 + sr.nextDouble() * 0.32)
                    core = Vec3(1.0f, 0.72f, 0.48f)
                    edge = Vec3(0.95f, 0.24f, 0.08f)
                    light = Vec3(1.0f, 0.78f, 0.65f)
                    tempK = 2800 + sr.nextInt(1000)
                    massSol = 0.22 + sr.nextDouble() * 0.32
                    lumSol = 0.015 + sr.nextDouble() * 0.04
                    ageGyr = 6.0 + sr.nextDouble() * 6.5
                }
                specRoll < 0.48 -> {
                    spectral = "K${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.72 + sr.nextDouble() * 0.22)
                    core = Vec3(1.0f, 0.88f, 0.65f)
                    edge = Vec3(1.0f, 0.45f, 0.14f)
                    light = Vec3(1.0f, 0.90f, 0.76f)
                    tempK = 4100 + sr.nextInt(1000)
                    massSol = 0.62 + sr.nextDouble() * 0.24
                    lumSol = 0.20 + sr.nextDouble() * 0.30
                    ageGyr = 4.0 + sr.nextDouble() * 5.0
                }
                specRoll < 0.61 -> {
                    spectral = "G${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (0.92 + sr.nextDouble() * 0.25)
                    core = Vec3(1.0f, 0.97f, 0.76f)
                    edge = Vec3(1.0f, 0.58f, 0.15f)
                    light = Vec3(1.0f, 0.96f, 0.88f)
                    tempK = 5400 + sr.nextInt(600)
                    massSol = 0.90 + sr.nextDouble() * 0.20
                    lumSol = 0.8 + sr.nextDouble() * 0.6
                    ageGyr = 2.0 + sr.nextDouble() * 5.0
                }
                specRoll < 0.68 -> {
                    spectral = "F${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (1.20 + sr.nextDouble() * 0.35)
                    core = Vec3(0.98f, 0.98f, 0.92f)
                    edge = Vec3(0.85f, 0.88f, 1.0f)
                    light = Vec3(0.98f, 0.98f, 1.0f)
                    tempK = 6200 + sr.nextInt(1100)
                    massSol = 1.15 + sr.nextDouble() * 0.42
                    lumSol = 2.2 + sr.nextDouble() * 3.5
                    ageGyr = 1.2 + sr.nextDouble() * 2.8
                }
                specRoll < 0.74 -> {
                    spectral = "A${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (1.5 + sr.nextDouble() * 0.9)
                    core = Vec3(0.88f, 0.96f, 1.0f)
                    edge = Vec3(0.32f, 0.65f, 1.0f)
                    light = Vec3(0.88f, 0.94f, 1.0f)
                    tempK = 7800 + sr.nextInt(2100)
                    massSol = 1.65 + sr.nextDouble() * 0.8
                    lumSol = 12.0 + sr.nextDouble() * 28.0
                    ageGyr = 0.4 + sr.nextDouble() * 0.9
                }
                specRoll < 0.785 -> {
                    spectral = "B${sr.nextInt(9)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (3.0 + sr.nextDouble() * 2.5)
                    core = Vec3(0.76f, 0.88f, 1.0f)
                    edge = Vec3(0.36f, 0.52f, 1.0f)
                    light = Vec3(0.80f, 0.88f, 1.0f)
                    tempK = 14000 + sr.nextInt(12000)
                    massSol = 4.5 + sr.nextDouble() * 8.0
                    lumSol = 450.0 + sr.nextDouble() * 4500.0
                    ageGyr = 0.05 + sr.nextDouble() * 0.15
                }
                specRoll < 0.808 -> {
                    spectral = "O${3 + sr.nextInt(6)}V"
                    starKind = StarKind.NORMAL
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (6.5 + sr.nextDouble() * 3.5)
                    core = Vec3(0.78f, 0.76f, 1.0f)
                    edge = Vec3(0.46f, 0.30f, 1.0f)
                    light = Vec3(0.82f, 0.84f, 1.0f)
                    tempK = 32000 + sr.nextInt(12000)
                    massSol = 18.0 + sr.nextDouble() * 28.0
                    lumSol = 40000.0 + sr.nextDouble() * 120000.0
                    ageGyr = 0.005 + sr.nextDouble() * 0.015
                }
                specRoll < 0.845 -> {
                    spectral = "L${sr.nextInt(9)}V"
                    starKind = StarKind.BROWN_DWARF
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 0.16
                    core = Vec3(0.72f, 0.20f, 0.18f)
                    edge = Vec3(0.42f, 0.06f, 0.10f)
                    light = Vec3(0.86f, 0.48f, 0.42f)
                    tempK = 1400 + sr.nextInt(700)
                    massSol = 0.05 + sr.nextDouble() * 0.03
                    lumSol = 0.0004
                    ageGyr = 5.5 + sr.nextDouble() * 4.5
                }
                specRoll < 0.885 -> {
                    spectral = "DA${1 + sr.nextInt(7)}"
                    starKind = StarKind.WHITE_DWARF
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 0.18
                    core = Vec3(0.96f, 0.99f, 1.0f)
                    edge = Vec3(0.48f, 0.82f, 1.0f)
                    light = Vec3(0.90f, 0.96f, 1.0f)
                    tempK = 16000 + sr.nextInt(18000)
                    massSol = 0.65 + sr.nextDouble() * 0.55
                    lumSol = 0.02 + sr.nextDouble() * 0.08
                    ageGyr = 4.2 + sr.nextDouble() * 6.0
                }
                specRoll < 0.910 -> {
                    spectral = "C${2 + sr.nextInt(6)}"
                    starKind = StarKind.CARBON_STAR
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (5.5 + sr.nextDouble() * 3.0)
                    core = Vec3(0.86f, 0.18f, 0.12f)
                    edge = Vec3(0.38f, 0.05f, 0.06f)
                    light = Vec3(0.94f, 0.46f, 0.36f)
                    tempK = 2400 + sr.nextInt(700)
                    massSol = 2.1 + sr.nextDouble() * 2.5
                    lumSol = 3800.0 + sr.nextDouble() * 4200.0
                    ageGyr = 2.8 + sr.nextDouble() * 3.5
                }
                specRoll < 0.935 -> {
                    spectral = "M${sr.nextInt(4)}Ia"
                    starKind = StarKind.RED_SUPERGIANT
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * (12.0 + sr.nextDouble() * 8.0)
                    core = Vec3(1.0f, 0.62f, 0.30f)
                    edge = Vec3(0.96f, 0.16f, 0.06f)
                    light = Vec3(1.0f, 0.74f, 0.56f)
                    tempK = 3100 + sr.nextInt(600)
                    massSol = 14.0 + sr.nextDouble() * 12.0
                    lumSol = 65000.0 + sr.nextDouble() * 90000.0
                    ageGyr = 0.012 + sr.nextDouble() * 0.02
                }
                specRoll < 0.952 -> {
                    spectral = "WN${2 + sr.nextInt(6)}"
                    starKind = StarKind.WOLF_RAYET
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 4.5
                    core = Vec3(0.82f, 0.98f, 1.0f)
                    edge = Vec3(0.62f, 0.30f, 1.0f)
                    light = Vec3(0.84f, 0.95f, 1.0f)
                    tempK = 42000 + sr.nextInt(15000)
                    massSol = 22.0 + sr.nextDouble() * 20.0
                    lumSol = 220000.0
                    ageGyr = 0.004
                }
                specRoll < 0.964 -> {
                    spectral = "NOV-${sr.nextInt(99)}"
                    starKind = StarKind.NOVA_REMNANT
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 2.8
                    core = Vec3(0.95f, 0.62f, 1.0f)
                    edge = Vec3(0.95f, 0.25f, 0.45f)
                    light = Vec3(0.98f, 0.72f, 0.96f)
                    tempK = 19000 + sr.nextInt(11000)
                    massSol = 1.38
                    lumSol = 18000.0
                    ageGyr = 3.1
                }
                specRoll < 0.974 -> {
                    spectral = "BD-0"
                    starKind = StarKind.BLACK_DWARF
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 0.22
                    core = Vec3(0.18f, 0.26f, 0.44f)
                    edge = Vec3(0.08f, 0.12f, 0.22f)
                    light = Vec3(0.36f, 0.46f, 0.68f)
                    tempK = 520
                    massSol = 0.85
                    lumSol = 0.00001
                    ageGyr = 13.7
                }
                specRoll < 0.983 -> {
                    spectral = "PSR-${sr.nextInt(99)}"
                    starKind = StarKind.PULSAR
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 0.42
                    core = Vec3(0.82f, 0.94f, 1.0f)
                    edge = Vec3(0.38f, 0.65f, 1.0f)
                    light = Vec3(0.75f, 0.90f, 1.0f)
                    tempK = 650000
                    massSol = 1.44
                    lumSol = 85.0
                    ageGyr = 0.08
                }
                specRoll < 0.990 -> {
                    spectral = "SGR-${sr.nextInt(99)}"
                    starKind = StarKind.MAGNETAR
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 0.46
                    core = Vec3(0.86f, 1.0f, 0.98f)
                    edge = Vec3(0.20f, 0.88f, 1.0f)
                    light = Vec3(0.78f, 0.98f, 1.0f)
                    tempK = 900000
                    massSol = 1.82
                    lumSol = 240.0
                    ageGyr = 0.01
                }
                specRoll < 0.996 -> {
                    spectral = "BH-${sr.nextInt(99)}"
                    starKind = StarKind.BLACK_HOLE
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 2.4
                    core = Vec3(0.02f, 0.01f, 0.04f)
                    edge = Vec3(1.0f, 0.55f, 0.18f)
                    light = Vec3(0.95f, 0.72f, 0.55f)
                    tempK = 0
                    massSol = 14.5 + sr.nextDouble() * 40.0
                    lumSol = 0.01
                    ageGyr = 7.5
                }
                else -> {
                    spectral = "QSO-${sr.nextInt(99)}"
                    starKind = StarKind.QUASAR
                    sunRad = AstronomicalUnits.SUN_RADIUS_METERS * 3.8
                    core = Vec3(0.06f, 0.04f, 0.14f)
                    edge = Vec3(0.58f, 0.78f, 1.0f)
                    light = Vec3(0.88f, 0.92f, 1.0f)
                    tempK = 120000
                    massSol = 1200000.0
                    lumSol = 900000.0
                    ageGyr = 1.8
                }
            }

            val prefix = sectorPrefixes[abs((sx + sz + i)) % sectorPrefixes.size]
            val code = abs(starSeed % 9999L)
            val nameEn = "$prefix-$code $spectral"
            val nameAr = when (starKind) {
                StarKind.BLACK_HOLE -> "ثقب أسود $prefix-$code"
                StarKind.QUASAR -> "كوازار نشط $prefix-$code"
                StarKind.MAGNETAR -> "مغناطير $prefix-$code"
                StarKind.PULSAR -> "نجم نابض $prefix-$code"
                StarKind.WHITE_DWARF -> "قزم أبيض $prefix-$code"
                StarKind.BROWN_DWARF -> "قزم بني $prefix-$code"
                StarKind.RED_SUPERGIANT -> "عملاق أحمر فائق $prefix-$code"
                StarKind.WOLF_RAYET -> "نجم وولف-رايت $prefix-$code"
                StarKind.CARBON_STAR -> "نجم كربوني $prefix-$code"
                StarKind.BLACK_DWARF -> "قزم أسود متبلور $prefix-$code"
                StarKind.NOVA_REMNANT -> "نجم مستعر مهدد $prefix-$code"
                StarKind.NORMAL -> "نجم $prefix-$code ($spectral)"
            }

            val danger = when {
                starKind == StarKind.BLACK_HOLE || starKind == StarKind.QUASAR || starKind == StarKind.MAGNETAR || starKind == StarKind.NOVA_REMNANT -> 5
                starKind == StarKind.WOLF_RAYET || starKind == StarKind.RED_SUPERGIANT -> 4
                rGal < 8_000.0 -> 5
                rGal > 38_000.0 -> 4
                sr.nextDouble() < 0.35 -> 3
                else -> 2
            }

            val nebA = Vec3(0.05f + sr.nextFloat() * 0.28f, 0.05f + sr.nextFloat() * 0.22f, 0.18f + sr.nextFloat() * 0.40f)
            val nebB = Vec3(0.10f + sr.nextFloat() * 0.55f, 0.20f + sr.nextFloat() * 0.50f, 0.30f + sr.nextFloat() * 0.60f)

            val sectorFaction = when {
                rGal < 7_500.0 -> MajorFaction.VOID_CULT
                rGal > 41_000.0 -> MajorFaction.ROGUE_AI_COLLECTIVE
                starKind == StarKind.PULSAR || starKind == StarKind.WOLF_RAYET -> MajorFaction.AURELIAN_CONSORTIUM
                px > 8_000.0 && pz > 8_000.0 -> MajorFaction.FRONTIER_EMPIRE
                danger >= 4 && sr.nextDouble() < 0.5 -> MajorFaction.CORSAIR_CLANS
                sr.nextDouble() < 0.24 -> MajorFaction.EXPLORERS_GUILD
                sr.nextDouble() < 0.36 -> MajorFaction.MINING_SYNDICATE
                sr.nextDouble() < 0.58 -> MajorFaction.INDEPENDENT_TRADERS
                else -> MajorFaction.TERRAN_ALLIANCE
            }
            val econState = SystemEconState.entries[sr.nextInt(SystemEconState.entries.size)]
            val lawLevel = when {
                sectorFaction.isOutlaw || danger >= 5 -> SystemLawLevel.ANARCHY
                sectorFaction == MajorFaction.FRONTIER_EMPIRE || sectorFaction == MajorFaction.TERRAN_ALLIANCE -> SystemLawLevel.HIGH_SECURITY
                else -> SystemLawLevel.STANDARD
            }
            val needsPermit = (sectorFaction == MajorFaction.FRONTIER_EMPIRE || sectorFaction == MajorFaction.AURELIAN_CONSORTIUM) && danger >= 4 && sr.nextDouble() < 0.22

            out.add(
                StarSummary(
                    seed = starSeed,
                    storyIndex = -1,
                    nameAr = nameAr,
                    nameEn = nameEn,
                    descAr = "نظام نجمي إجرائي على بُعد ${rGal.toInt()} سنة ضوئية من نواة المجرة",
                    descEn = "Procedural star system ${rGal.toInt()} ly from Galactic Core",
                    spectralClass = spectral,
                    starKind = starKind,
                    dangerLevel = danger,
                    galPosLy = Vec3d(px, py, pz),
                    sunRadiusMeters = sunRad,
                    starCoreColor = core,
                    starEdgeColor = edge,
                    sunLightColor = light,
                    nebulaA = nebA,
                    nebulaB = nebB,
                    tempKelvin = tempK,
                    massSolar = massSol,
                    luminositySolar = lumSol,
                    ageBillionYears = ageGyr,
                    controllingFaction = sectorFaction,
                    econState = econState,
                    lawLevel = lawLevel,
                    requiresPermit = needsPermit,
                    permitFaction = if (needsPermit) sectorFaction else null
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

    fun buildSystemFromSummary(
        summary: StarSummary,
        storySystems: List<StarSystem>,
        /** (§5, #403) Player combat rank, so a veteran meets a veteran. */
        combatRankIndex: Int = 0
    ): StarSystem {
        if (summary.storyIndex in storySystems.indices) {
            return storySystems[summary.storyIndex]
        }
        val rng = Random(summary.seed)
        val planetCount = 2 + rng.nextInt(5)
        val planets = ArrayList<Planet>(planetCount)
        val au = AstronomicalUnits.AU_METERS
        var curAu = if (summary.starKind == StarKind.BLACK_HOLE) 1.4 else 0.38 + rng.nextDouble() * 0.25

        val worldTypes = listOf(
            PlanetType.TERRAN,
            PlanetType.GAS_GIANT,
            PlanetType.VOLCANIC,
            PlanetType.ICE,
            PlanetType.RUINS,
            PlanetType.OCEAN,
            PlanetType.DESERT,
            PlanetType.CARBON_DIAMOND,
            PlanetType.SHATTERED
        )

        for (i in 0 until planetCount) {
            val isRogueOuter = i == planetCount - 1 && rng.nextDouble() < 0.25
            val pType = if (isRogueOuter) PlanetType.ROGUE else worldTypes[rng.nextInt(worldTypes.size)]
            val radiusM = when (pType) {
                PlanetType.TERRAN -> 5_400_000.0 + rng.nextDouble() * 2_600_000.0
                PlanetType.GAS_GIANT -> 45_000_000.0 + rng.nextDouble() * 35_000_000.0
                PlanetType.VOLCANIC -> 2_400_000.0 + rng.nextDouble() * 2_400_000.0
                PlanetType.ICE -> 3_200_000.0 + rng.nextDouble() * 19_000_000.0
                PlanetType.RUINS -> 4_200_000.0 + rng.nextDouble() * 3_500_000.0
                PlanetType.OCEAN -> 6_200_000.0 + rng.nextDouble() * 3_800_000.0
                PlanetType.DESERT -> 4_400_000.0 + rng.nextDouble() * 2_900_000.0
                PlanetType.CARBON_DIAMOND -> 4_800_000.0 + rng.nextDouble() * 3_100_000.0
                PlanetType.ROGUE -> 3_800_000.0 + rng.nextDouble() * 4_200_000.0
                PlanetType.SHATTERED -> 2_600_000.0 + rng.nextDouble() * 2_200_000.0
                PlanetType.MOON -> 1_800_000.0
            }
            val (cA, cB, atmo) = when (pType) {
                PlanetType.TERRAN -> Triple(Vec3(0.08f, 0.35f, 0.72f), Vec3(0.20f, 0.60f, 0.28f), Vec3(0.35f, 0.75f, 1.0f))
                PlanetType.GAS_GIANT -> Triple(Vec3(0.84f, 0.62f, 0.36f), Vec3(0.45f, 0.28f, 0.18f), Vec3(0.92f, 0.72f, 0.45f))
                PlanetType.VOLCANIC -> Triple(Vec3(0.14f, 0.08f, 0.09f), Vec3(1.0f, 0.30f, 0.06f), Vec3(1.0f, 0.35f, 0.12f))
                PlanetType.ICE -> Triple(Vec3(0.65f, 0.85f, 0.98f), Vec3(0.24f, 0.54f, 0.82f), Vec3(0.48f, 0.88f, 1.0f))
                PlanetType.OCEAN -> Triple(Vec3(0.04f, 0.28f, 0.66f), Vec3(0.08f, 0.65f, 0.78f), Vec3(0.35f, 0.85f, 1.0f))
                PlanetType.DESERT -> Triple(Vec3(0.86f, 0.64f, 0.34f), Vec3(0.65f, 0.38f, 0.18f), Vec3(0.95f, 0.72f, 0.40f))
                PlanetType.CARBON_DIAMOND -> Triple(Vec3(0.08f, 0.08f, 0.12f), Vec3(0.75f, 0.92f, 1.0f), Vec3(0.62f, 0.80f, 1.0f))
                PlanetType.ROGUE -> Triple(Vec3(0.10f, 0.14f, 0.26f), Vec3(0.26f, 0.32f, 0.54f), Vec3(0.28f, 0.42f, 0.72f))
                PlanetType.SHATTERED -> Triple(Vec3(0.16f, 0.12f, 0.14f), Vec3(1.0f, 0.42f, 0.08f), Vec3(1.0f, 0.45f, 0.12f))
                else -> Triple(Vec3(0.42f, 0.34f, 0.28f), Vec3(0.24f, 0.22f, 0.34f), Vec3(0.32f, 0.92f, 1.0f))
            }
            if (isRogueOuter) curAu = 14.0 + rng.nextDouble() * 8.0
            val orbitRadiusM = curAu * au
            val angle = rng.nextDouble() * 2.0 * PI
            val hasRings = (pType == PlanetType.GAS_GIANT && rng.nextDouble() < 0.78) || rng.nextDouble() < 0.18
            val hasGap = hasRings && (pType == PlanetType.GAS_GIANT || rng.nextDouble() < 0.5)
            val tidallyLocked = (curAu < 0.65 && pType != PlanetType.GAS_GIANT)
            val hasRadBelt = pType == PlanetType.GAS_GIANT && rng.nextDouble() < 0.65
            val resPool = ResourceType.entries

            val moons = mutableListOf<Moon>()
            val moonCount = if (pType == PlanetType.GAS_GIANT) 1 + rng.nextInt(3) else if (rng.nextDouble() < 0.48) 1 else 0
            for (mIdx in 0 until moonCount) {
                val isShepherd = hasGap && mIdx == moonCount - 1
                val mOrbit = if (isShepherd) radiusM * 1.66 else radiusM * (3.5 + mIdx * 2.2) + 180_000_000.0
                val mRad = if (isShepherd) 550_000.0 else 1_100_000.0 + rng.nextDouble() * 1_600_000.0
                val mAng = rng.nextDouble() * 2.0 * PI
                val isCryo = pType == PlanetType.ICE || (pType == PlanetType.GAS_GIANT && mIdx == 0)
                moons.add(
                    Moon(
                        id = "proc_${summary.seed}_p${i}_m$mIdx",
                        nameAr = if (isShepherd) "قمر راعٍ ${summary.nameEn}" else "قمر ${summary.nameEn} ${i + 1}-${mIdx + 1}",
                        nameEn = if (isShepherd) "${summary.nameEn} Shepherd" else "${summary.nameEn} ${roman(i + 1)}${('a' + mIdx)}",
                        seed = (i * 19 + mIdx * 7).toFloat(),
                        type = if (isCryo) PlanetType.ICE else PlanetType.MOON,
                        orbitRadiusFromParentMeters = mOrbit,
                        orbitSpeed = 0.0028 / (1.0 + mIdx),
                        orbitAngle = mAng,
                        radiusMeters = mRad,
                        colorA = Vec3(0.55f, 0.56f, 0.60f),
                        colorB = Vec3(0.34f, 0.35f, 0.40f),
                        atmoColor = Vec3(0.4f, 0.55f, 0.75f),
                        hasCryoGeysers = isCryo && rng.nextDouble() < 0.6,
                        isShepherdMoon = isShepherd,
                        hasVolcanoes = pType == PlanetType.GAS_GIANT && mIdx == 1,
                        eccentricity = if (isShepherd) 0.01 else 0.03 + rng.nextDouble() * 0.14,
                        orbitalInclination = (rng.nextDouble() - 0.5) * 0.10
                    )
                )
            }

            val pEcc = if (pType == PlanetType.ROGUE || i == 0) 0.14 + rng.nextDouble() * 0.20 else rng.nextDouble() * 0.08
            val pInc = (rng.nextDouble() - 0.5) * 0.14
            val tilt = when {
                hasRings && rng.nextDouble() < 0.16 -> 86f + rng.nextFloat() * 12f
                else -> 4f + rng.nextFloat() * 34f
            }
            val isVertRing = hasRings && tilt > 70f
            val isRetro = rng.nextDouble() < 0.18
            val spinSpd = 0.010f + rng.nextFloat() * 0.075f
            val specClass = when {
                pType == PlanetType.RUINS -> PlanetSpecialClass.ECUMENOPOLIS
                pType == PlanetType.TERRAN && rng.nextDouble() < 0.35 -> PlanetSpecialClass.TERRAFORMED
                pType == PlanetType.ICE && rng.nextDouble() < 0.40 -> PlanetSpecialClass.CRACKED_ICE_OCEAN
                else -> PlanetSpecialClass.STANDARD
            }
            val oceanChem = when {
                pType == PlanetType.TERRAN || pType == PlanetType.OCEAN -> if (rng.nextDouble() < 0.8) OceanChemistry.WATER else OceanChemistry.AMMONIA
                pType == PlanetType.ICE || pType == PlanetType.ROGUE -> OceanChemistry.AMMONIA
                pType == PlanetType.VOLCANIC || pType == PlanetType.SHATTERED -> OceanChemistry.SILICATE_LAVA
                pType == PlanetType.DESERT && rng.nextDouble() < 0.4 -> OceanChemistry.SULFUR
                else -> OceanChemistry.NONE
            }
            val crustMat = MineralCrust.entries[rng.nextInt(MineralCrust.entries.size)]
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
                anomalyResource = resPool[rng.nextInt(resPool.size)],
                isTidallyLocked = tidallyLocked,
                hasRadiationBelt = hasRadBelt,
                hasRingGap = hasGap,
                eccentricity = pEcc,
                orbitalInclination = pInc,
                moons = moons,
                axialTiltDeg = tilt,
                spinRateRadPerSec = spinSpd,
                retrogradeSpin = isRetro,
                verticalRings = isVertRing,
                specialClass = specClass,
                oceanChemistry = oceanChem,
                mineralCrust = crustMat,
                hasCraterArc = rng.nextDouble() < 0.25
            )
            p.pos = OrbitalMechanics.computeKeplerPosition(orbitRadiusM, pEcc, pInc, angle)
            for (m in moons) {
                m.pos = p.pos + OrbitalMechanics.computeKeplerPosition(m.orbitRadiusFromParentMeters, m.eccentricity, m.orbitalInclination, m.orbitAngle)
            }
            planets.add(p)
            curAu *= (1.45 + rng.nextDouble() * 0.55)
        }

        val companion = if ((summary.starKind == StarKind.NORMAL || summary.starKind == StarKind.BLACK_HOLE || summary.starKind == StarKind.WHITE_DWARF) && rng.nextDouble() < 0.28) {
            val compAngle = rng.nextDouble() * 2.0 * PI
            val compOrbit = 0.16 * au
            val compKind = when {
                summary.starKind == StarKind.BLACK_HOLE -> StarKind.BLACK_HOLE
                rng.nextDouble() < 0.30 -> StarKind.WHITE_DWARF
                else -> StarKind.NORMAL
            }
            CompanionStar(
                nameAr = "النجم المرافق ${summary.nameEn} B",
                nameEn = "${summary.nameEn} B",
                orbitRadiusMeters = compOrbit,
                orbitSpeed = 0.0012,
                orbitAngle = compAngle,
                radiusMeters = summary.sunRadiusMeters * 0.45,
                coreColor = if (compKind == StarKind.BLACK_HOLE) Vec3(0.02f, 0.01f, 0.04f) else Vec3(1.0f, 0.86f, 0.65f),
                edgeColor = if (compKind == StarKind.WHITE_DWARF) Vec3(0.45f, 0.82f, 1.0f) else Vec3(1.0f, 0.36f, 0.12f),
                kind = compKind,
                isContactBinary = compKind != StarKind.BLACK_HOLE && rng.nextDouble() < 0.45
            ).apply {
                pos = Vec3d(cos(compAngle) * orbitRadiusMeters, 0.0, sin(compAngle) * orbitRadiusMeters)
            }
        } else null

        // (#80) A seed that yields no planets must not crash the generator with first().
        val anchorPlanet = planets.firstOrNull()
        val stationOffset = Vec3d((anchorPlanet?.radiusMeters ?: 6_000_000.0) + 5_500_000.0, 220_000.0, 0.0)
        val stationPos = (anchorPlanet?.pos ?: Vec3d(0.0, 0.0, 0.0)) + stationOffset
        val market = HashMap<ResourceType, Float>()
        for (r in ResourceType.entries) {
            market[r] = (0.75f + rng.nextFloat() * 0.75f).coerceIn(0.65f, 1.85f)
        }
        val govType = when {
            summary.controllingFaction.isOutlaw -> GovernmentType.ANARCHY
            summary.controllingFaction == MajorFaction.FRONTIER_EMPIRE -> GovernmentType.MILITARY
            summary.controllingFaction == MajorFaction.INDEPENDENT_TRADERS || summary.controllingFaction == MajorFaction.MINING_SYNDICATE -> GovernmentType.CORPORATE
            else -> GovernmentType.DEMOCRACY
        }
        val station = SpaceStation(
            id = "st_${summary.seed}",
            nameAr = "محطة ${summary.nameEn}",
            nameEn = "${summary.nameEn} Outpost",
            pos = stationPos,
            marketMultipliers = market,
            faction = summary.controllingFaction,
            hasBlackMarket = summary.lawLevel == SystemLawLevel.ANARCHY || summary.dangerLevel >= 3,
            government = govType,
            specialization = GalaxyGenerator.specializationFor(summary.storyIndex, summary.controllingFaction),
            techTier = (2 + (summary.dangerLevel / 2)).coerceIn(1, 4)
        )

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

        val beacons = mutableListOf(
            SignalBeacon(
                id = "sig_${summary.seed}_0",
                nameAr = "إشارة استغاثة — حطام شحن",
                nameEn = "Distress Signal — Cargo Wreck",
                pos = stationPos + Vec3d(38_000.0, -3_200.0, 26_000.0),
                rewardCredits = 550 + summary.dangerLevel * 220,
                rewardResource = ResourceType.QUANTUM_CHIPS,
                rewardAmount = 2
            )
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
            rng = rng,
            // (§5, #403) The generator reads the player's combat rank instead of always
            // assuming a novice.
            combatRankIndex = combatRankIndex
        )

        val comets = mutableListOf<ActiveComet>()
        if (rng.nextDouble() < 0.72) {
            val cCount = 1 + if (rng.nextDouble() < 0.35) 1 else 0
            for (ci in 0 until cCount) {
                val cAngle = rng.nextDouble() * 2.0 * PI
                val cA = (1.6 + ci * 1.4 + rng.nextDouble() * 2.2) * au
                val cE = 0.52 + rng.nextDouble() * 0.26
                val comet = ActiveComet(
                    id = "proc_comet_${summary.seed}_$ci",
                    nameAr = "مذنب ${summary.nameEn}-${ci + 1}",
                    nameEn = "Comet C/${summary.seed % 999}-${ci + 1}",
                    semiMajorAxisMeters = cA,
                    eccentricity = cE,
                    orbitInclination = (rng.nextDouble() - 0.5) * 0.45,
                    orbitSpeed = 0.00000045 / sqrt(cA / au),
                    orbitAngle = cAngle,
                    nucleusRadiusMeters = 850.0 + rng.nextDouble() * 1_400.0
                )
                comet.pos = GalaxyGenerator.computeCometPosition(comet)
                comets.add(comet)
            }
        }

        val wormholes = mutableListOf<NaturalWormhole>()
        if (summary.dangerLevel >= 3 && rng.nextDouble() < 0.32) {
            val targetSeed = summary.seed + 137L
            val wAngle = rng.nextDouble() * 2.0 * PI
            val wDist = (1.8 + rng.nextDouble() * 2.5) * au
            wormholes.add(
                NaturalWormhole(
                    id = "wh_${summary.seed}",
                    nameAr = "ثقب دودي طبيعي #${summary.seed % 99}",
                    nameEn = "Einstein-Rosen Bridge #${summary.seed % 99}",
                    pos = Vec3d(cos(wAngle) * wDist, (rng.nextDouble() - 0.5) * 0.1 * au, sin(wAngle) * wDist),
                    targetSystemSeed = targetSeed,
                    targetSystemIndex = -1,
                    radiusMeters = 2_400_000.0,
                    color = if (rng.nextBoolean()) Vec3(0.28f, 0.78f, 1.0f) else Vec3(0.72f, 0.35f, 1.0f)
                )
            )
        }

        val nebulaClouds = mutableListOf<LocalNebulaCloud>()
        val nCloudCount = 2 + rng.nextInt(3)
        for (ni in 0 until nCloudCount) {
            val nAngle = rng.nextDouble() * 2.0 * PI
            val nDist = (0.75 + ni * 0.85 + rng.nextDouble() * 0.6) * au
            val kind = NebulaCloudKind.entries[rng.nextInt(NebulaCloudKind.entries.size)]
            val (cColor, cEmissive) = when (kind) {
                NebulaCloudKind.IONIZED -> summary.nebulaB to 0.75f
                NebulaCloudKind.DARK_DUST -> Vec3(0.08f, 0.06f, 0.10f) to 0.08f
                NebulaCloudKind.MOLECULAR -> summary.nebulaA to 0.42f
                NebulaCloudKind.PULSAR_WIND -> Vec3(0.45f, 0.78f, 1.0f) to 0.90f
            }
            nebulaClouds.add(
                LocalNebulaCloud(
                    id = "neb_${summary.seed}_$ni",
                    nameAr = when (kind) {
                        NebulaCloudKind.IONIZED -> "سحابة أيونية متأينة"
                        NebulaCloudKind.DARK_DUST -> "سديم غبار مظلم"
                        NebulaCloudKind.MOLECULAR -> "سحابة جزيئية كثيفة"
                        NebulaCloudKind.PULSAR_WIND -> "سديم رياح نابضة"
                    },
                    nameEn = when (kind) {
                        NebulaCloudKind.IONIZED -> "Ionized H-II Cloud"
                        NebulaCloudKind.DARK_DUST -> "Dark Molecular Dust"
                        NebulaCloudKind.MOLECULAR -> "Dense Molecular Cloud"
                        NebulaCloudKind.PULSAR_WIND -> "Pulsar Wind Nebula"
                    },
                    pos = Vec3d(cos(nAngle) * nDist, (rng.nextDouble() - 0.5) * 0.12 * au, sin(nAngle) * nDist),
                    radiusMeters = (0.28 + rng.nextDouble() * 0.34) * au,
                    color = cColor,
                    kind = kind,
                    emissiveBoost = cEmissive
                )
            )
        }

        val supernovaShell = when {
            summary.starKind == StarKind.WOLF_RAYET -> SupernovaShellType.CYGNUS_LOOP
            summary.starKind == StarKind.MAGNETAR -> SupernovaShellType.CHANDRA_G292
            summary.starKind == StarKind.PULSAR && rng.nextDouble() < 0.45 -> SupernovaShellType.CHANDRA_G292
            summary.starKind == StarKind.BLACK_HOLE && rng.nextDouble() < 0.25 -> SupernovaShellType.CYGNUS_LOOP
            else -> SupernovaShellType.NONE
        }
        val cepheidPeriod = if (summary.starKind == StarKind.RED_SUPERGIANT || (summary.starKind == StarKind.NORMAL && rng.nextDouble() < 0.12)) {
            10f + rng.nextFloat() * 14f
        } else 0f
        val cepheidAmp = if (cepheidPeriod > 0f) 0.16f + rng.nextFloat() * 0.12f else 0f
        val megaType = when {
            summary.starKind == StarKind.WOLF_RAYET -> StarMegastructureType.STARLIFTER
            summary.dangerLevel >= 4 && rng.nextDouble() < 0.10 -> StarMegastructureType.DYSON_SPHERE
            rng.nextDouble() < 0.14 -> StarMegastructureType.DYSON_SWARM
            else -> StarMegastructureType.NONE
        }
        val hasDyson = megaType != StarMegastructureType.NONE

        val solarSails = mutableListOf<SolarSailShip>()
        if (summary.starKind != StarKind.BLACK_HOLE && rng.nextDouble() < 0.45) {
            solarSails.add(
                SolarSailShip(
                    id = "sail_${summary.seed}_0",
                    nameAr = "سفينة الشراع الشمسي ${summary.nameEn}",
                    nameEn = "Solar Sailer ${summary.nameEn}",
                    orbitRadiusMeters = 0.65 * au + rng.nextDouble() * 0.6 * au,
                    orbitSpeed = 0.00015,
                    orbitAngle = rng.nextDouble() * 6.28
                )
            )
        }
        // Galactic Beacon in dark nebulae (#229)
        if (nebulaClouds.any { it.kind == NebulaCloudKind.DARK_DUST || it.kind == NebulaCloudKind.MOLECULAR }) {
            beacons.add(
                SignalBeacon(
                    id = "gbeacon_${summary.seed}",
                    nameAr = "منارة إرشاد مجرية #229",
                    nameEn = "Galactic Navigation Beacon",
                    pos = (anchorPlanet?.pos ?: Vec3d.ZERO) + Vec3d(-35_000.0, 4_500.0, 28_000.0),
                    rewardCredits = 550,
                    rewardResource = ResourceType.QUANTUM_CHIPS,
                    rewardAmount = 2
                )
            )
        }
        // High-Value Hot Accretion Dust Asteroids near Black Holes (#242)
        if (summary.starKind == StarKind.BLACK_HOLE || summary.starKind == StarKind.QUASAR) {
            asteroids.addAll(
                GalaxyGenerator.generateLocalAsteroidCluster(
                    prefix = "bh_dust_${summary.seed}",
                    center = Vec3d(summary.sunRadiusMeters * 4.5, 0.0, summary.sunRadiusMeters * 3.8),
                    count = 16,
                    orePool = listOf(ResourceType.DARK_MATTER, ResourceType.PLASMA_CRYSTAL),
                    danger = 5,
                    rng = rng
                )
            )
        }

        // (#79) A planetless seed yields no Lagrange points rather than a null dereference.
        val lagranges = anchorPlanet?.let { anchor ->
            OrbitalMechanics.computeLagrangePoints(Vec3d.ZERO, anchor.pos, anchor.radiusMeters)
                .map { (lbl, lPos) ->
                    LagrangePoint(
                        id = "lag_${summary.seed}_$lbl",
                        label = "${anchor.nameEn} $lbl",
                        planetId = anchor.id,
                        pos = lPos
                    )
                }.toMutableList()
        } ?: mutableListOf()

        val radioFreq = when (summary.starKind) {
            StarKind.PULSAR -> 520f + rng.nextFloat() * 180f
            StarKind.MAGNETAR -> 680f + rng.nextFloat() * 120f
            StarKind.BLACK_HOLE, StarKind.QUASAR -> 72f + rng.nextFloat() * 35f
            StarKind.WHITE_DWARF -> 390f + rng.nextFloat() * 90f
            else -> 160f + rng.nextFloat() * 110f
        }

        val sys = StarSystem(
            index = -1,
            seed = summary.seed,
            id = "sys_${summary.seed}",
            nameAr = summary.nameAr,
            nameEn = summary.nameEn,
            descAr = summary.descAr,
            descEn = summary.descEn,
            spectralClass = summary.spectralClass,
            starKind = summary.starKind,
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
            enemies = enemies,
            companionStar = companion,
            signalBeacons = beacons,
            comets = comets,
            wormholes = wormholes,
            nebulaClouds = nebulaClouds,
            supernovaShell = supernovaShell,
            supernovaRadiusMeters = if (supernovaShell != SupernovaShellType.NONE) 18.0 * au else 0.0,
            cepheidPeriodSec = cepheidPeriod,
            cepheidAmplitude = cepheidAmp,
            hasDysonStructure = hasDyson,
            lagrangePoints = lagranges,
            tempKelvin = summary.tempKelvin,
            massSolar = summary.massSolar,
            luminositySolar = summary.luminositySolar,
            ageBillionYears = summary.ageBillionYears,
            megaType = megaType,
            solarSails = solarSails,
            novaThreatActive = summary.starKind == StarKind.NOVA_REMNANT || (summary.starKind == StarKind.RED_SUPERGIANT && rng.nextDouble() < 0.35),
            binaryPulsarPartner = summary.starKind == StarKind.PULSAR && companion != null,
            hasZodiacalDust = true,
            starRadioFreqHz = radioFreq,
            controllingFaction = summary.controllingFaction,
            econState = summary.econState,
            lawLevel = summary.lawLevel,
            government = govType,
            requiresPermit = summary.requiresPermit,
            permitFaction = summary.permitFaction
        )
        GalaxyGenerator.populateSection8Ecosystem(sys, rng)
        return sys
    }

    private fun roman(n: Int): String = when (n) {
        1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; 5 -> "V"; else -> "VI"
    }
}

object GalaxyGenerator {

    fun computeCometPosition(comet: ActiveComet): Vec3d =
        OrbitalMechanics.computeKeplerPosition(
            semiMajorAxisMeters = comet.semiMajorAxisMeters,
            eccentricity = comet.eccentricity.coerceIn(0.05, 0.92),
            inclinationRad = comet.orbitInclination,
            trueAnomalyRad = comet.orbitAngle
        )

    fun generateGalaxy(seed: Long = 2026L): List<StarSystem> {
        val rng = Random(seed)
        val systems = ArrayList<StarSystem>(8)
        val au = AstronomicalUnits.AU_METERS

        // 0: Solis Prime (Real Earth-Sun-Moon Astronomical Dimensions!)
        val luna = Moon(
            id = "solis_luna",
            nameAr = "القمر (لونا)",
            nameEn = "Luna (Moon)",
            seed = 77f,
            type = PlanetType.MOON,
            orbitRadiusFromParentMeters = 384_400_000.0, // Real 384,400 km!
            orbitSpeed = 0.0022,
            orbitAngle = 0.6,
            radiusMeters = 1_737_400.0, // Real 1,737.4 km!
            colorA = Vec3(0.68f, 0.69f, 0.72f),
            colorB = Vec3(0.42f, 0.43f, 0.46f),
            atmoColor = Vec3(0.55f, 0.62f, 0.72f)
        )
        val aureliaMoons = mutableListOf(
            Moon(
                id = "solis_io",
                nameAr = "قمر أيو البركاني",
                nameEn = "Io Prime",
                seed = 33f,
                type = PlanetType.VOLCANIC,
                orbitRadiusFromParentMeters = 421_700_000.0,
                orbitSpeed = 0.0035,
                orbitAngle = 1.2,
                radiusMeters = 1_821_600.0,
                colorA = Vec3(0.88f, 0.74f, 0.25f),
                colorB = Vec3(1.0f, 0.35f, 0.08f),
                atmoColor = Vec3(1.0f, 0.65f, 0.22f),
                hasVolcanoes = true
            ),
            Moon(
                id = "solis_titanis",
                nameAr = "قمر تيتانيس (ينابيع جليدية)",
                nameEn = "Titanis (Cryo-Geysers)",
                seed = 55f,
                type = PlanetType.ICE,
                orbitRadiusFromParentMeters = 1_221_870_000.0,
                orbitSpeed = 0.0014,
                orbitAngle = 3.8,
                radiusMeters = 2_575_000.0,
                colorA = Vec3(0.75f, 0.85f, 0.96f),
                colorB = Vec3(0.32f, 0.60f, 0.82f),
                atmoColor = Vec3(0.55f, 0.85f, 1.0f),
                hasCryoGeysers = true
            ),
            Moon(
                id = "solis_shepherd",
                nameAr = "القمر الراعي (أوريليا)",
                nameEn = "Aurelia Shepherd Moon",
                seed = 91f,
                type = PlanetType.MOON,
                orbitRadiusFromParentMeters = AstronomicalUnits.JUPITER_RADIUS_METERS * 1.66,
                orbitSpeed = 0.006,
                orbitAngle = 2.1,
                radiusMeters = 580_000.0,
                colorA = Vec3(0.80f, 0.82f, 0.86f),
                colorB = Vec3(0.52f, 0.54f, 0.58f),
                atmoColor = Vec3(0.70f, 0.82f, 0.95f),
                isShepherdMoon = true
            )
        )

        systems.add(
            buildStorySystem(
                index = 0,
                sysSeed = 1001L,
                id = "solis",
                nameAr = "سوليس برايم (نظام شمسي حقيقي)",
                nameEn = "Solis Prime (1:1 Solar Scale)",
                descAr = "النظام المركزي بأبعاد فلكية حقيقية (1 AU = 149.6M km) ومذنب دوري وكوكب مارق",
                descEn = "Central system at true astronomical scale (1 AU = 149.6M km) with comet & Kuiper dwarf",
                spectral = "G2V",
                starKind = StarKind.NORMAL,
                danger = 1,
                galPosLy = Vec3d(0.0, 22.0, 26_000.0),
                starCore = Vec3(1.0f, 0.96f, 0.72f),
                starEdge = Vec3(1.0f, 0.52f, 0.12f),
                sunLight = Vec3(1.0f, 0.96f, 0.88f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS,
                nebulaA = Vec3(0.05f, 0.16f, 0.42f),
                nebulaB = Vec3(0.12f, 0.45f, 0.65f),
                planets = mutableListOf(
                    Planet(
                        "solis_cinder", "بايرا I (مقفل مدياً)", "Pyra I (Tidally Locked)",
                        "كوكب داخلي مقفل مدياً عند 0.39 AU بنصف قطر 2,440 كم ودوران معاكس",
                        "Tidally locked world at 0.39 AU (radius 2,440 km) with retrograde spin",
                        PlanetType.VOLCANIC, 11f, 0.39 * au, 0.0002, 2.3, 2_440_000.0,
                        Vec3(0.18f, 0.09f, 0.08f), Vec3(1.0f, 0.38f, 0.08f), Vec3(1.0f, 0.35f, 0.12f),
                        anomalyResource = ResourceType.TITANIUM,
                        isTidallyLocked = true,
                        axialTiltDeg = 6.5f,
                        spinRateRadPerSec = 0.009f,
                        retrogradeSpin = true,
                        oceanChemistry = OceanChemistry.SILICATE_LAVA,
                        mineralCrust = MineralCrust.IRON_RED,
                        hasCraterArc = true,
                        isPegasusEvaporating = true
                    ),
                    Planet(
                        "solis_terra", "تيرا نوفا (أبعاد الأرض)", "Terra Nova",
                        "عالم حيوي مهندس جزئياً عند 1.00 AU بنصف قطر حقيقي 6,371 كم وقمر لونا",
                        "Earth-sized world at 1.00 AU (6,371 km radius) with Luna & canals",
                        PlanetType.TERRAN, 42f, 1.00 * au, 0.00005, PI * 0.5, AstronomicalUnits.EARTH_RADIUS_METERS,
                        Vec3(0.10f, 0.34f, 0.72f), Vec3(0.20f, 0.58f, 0.28f), Vec3(0.32f, 0.72f, 1.0f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS,
                        moons = mutableListOf(luna),
                        axialTiltDeg = 23.4f,
                        spinRateRadPerSec = 0.028f,
                        specialClass = PlanetSpecialClass.TERRAFORMED,
                        oceanChemistry = OceanChemistry.WATER,
                        mineralCrust = MineralCrust.SILICATE
                    ),
                    Planet(
                        "solis_aquaris", "أكواريس المحيطي", "Aquaris Oceanus",
                        "كوكب محيطي عميق عند 1.52 AU بنصف قطر 7,100 كم",
                        "Deep global ocean world at 1.52 AU (7,100 km radius)",
                        PlanetType.OCEAN, 64f, 1.52 * au, 0.00003, 2.7, 7_100_000.0,
                        Vec3(0.03f, 0.25f, 0.65f), Vec3(0.08f, 0.68f, 0.80f), Vec3(0.36f, 0.88f, 1.0f),
                        anomalyResource = ResourceType.MED_SUPPLIES,
                        axialTiltDeg = 12.2f,
                        spinRateRadPerSec = 0.052f,
                        oceanChemistry = OceanChemistry.WATER,
                        mineralCrust = MineralCrust.COPPER_GREEN
                    ),
                    Planet(
                        "solis_aurelia", "أوريليا (عملاق غازي)", "Aurelia Major",
                        "عملاق غازي عند 5.20 AU بحزام إشعاعي وفجوة كاسيني والقمر الراعي",
                        "Jupiter-scale gas giant at 5.20 AU with radiation belt, ring gap & shepherd moon",
                        PlanetType.GAS_GIANT, 89f, 5.20 * au, 0.00001, 0.85, AstronomicalUnits.JUPITER_RADIUS_METERS,
                        Vec3(0.86f, 0.64f, 0.34f), Vec3(0.55f, 0.32f, 0.18f), Vec3(0.95f, 0.75f, 0.45f),
                        hasRings = true, ringColor = Vec3(0.92f, 0.82f, 0.64f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL,
                        hasRadiationBelt = true, hasRingGap = true,
                        moons = aureliaMoons,
                        axialTiltDeg = 26.7f,
                        spinRateRadPerSec = 0.085f,
                        oceanChemistry = OceanChemistry.AMMONIA
                    ),
                    Planet(
                        "solis_rogue", "نيرو (كوكب متصدع عمودي الحلقات)", "Nero (Tilted 96° Ice-Ocean World)",
                        "كوكب مائل 96° بحلقات عمودية وقشرة جليدية متصدعة تكشف محيطاً متوهجاً عند 14.5 AU",
                        "96°-tilted world with vertical rings & glowing cracked subsurface ocean at 14.5 AU",
                        PlanetType.ROGUE, 144f, 14.5 * au, 0.000004, 4.1, 4_200_000.0,
                        Vec3(0.08f, 0.12f, 0.24f), Vec3(0.24f, 0.32f, 0.56f), Vec3(0.28f, 0.45f, 0.78f),
                        hasRings = true, ringColor = Vec3(0.75f, 0.88f, 0.98f),
                        anomalyResource = ResourceType.DARK_MATTER,
                        axialTiltDeg = 96.0f,
                        spinRateRadPerSec = 0.042f,
                        retrogradeSpin = true,
                        verticalRings = true,
                        specialClass = PlanetSpecialClass.CRACKED_ICE_OCEAN,
                        oceanChemistry = OceanChemistry.AMMONIA,
                        mineralCrust = MineralCrust.CARBON_BLACK
                    )
                ),
                primaryPlanetIdx = 1,
                stationNameAr = "محطة قلعة ألفا",
                stationNameEn = "Citadel Alpha",
                gateSpecs = listOf(
                    GateSpec("gate_sol_vega", "بوابة حدود فيغا (25 ly)", "Gate -> Vega Frontier (25 ly)", 1002L, 1, Vec3(0.2f, 0.85f, 1.0f)),
                    GateSpec("gate_sol_sgr", "بوابة الرامي A* (مركز المجرة)", "Gate -> Sagittarius A* (Core)", 1006L, 5, Vec3(1.0f, 0.55f, 0.15f))
                ),
                pirateCount = 3,
                hasBoss = false,
                comets = mutableListOf(
                    ActiveComet(
                        id = "comet_halley_solis",
                        nameAr = "مذنب سوليس الدوري C/2026",
                        nameEn = "Comet C/2026 Solis",
                        semiMajorAxisMeters = 1.65 * au,
                        eccentricity = 0.68,
                        orbitInclination = 0.22,
                        orbitSpeed = 0.00000035,
                        orbitAngle = 0.9,
                        nucleusRadiusMeters = 1_650.0
                    )
                ),
                nebulaClouds = mutableListOf(
                    LocalNebulaCloud(
                        id = "solis_ion_cloud",
                        nameAr = "سحابة الأيونات المدارية",
                        nameEn = "Solar Ionization Cloud",
                        pos = Vec3d(1.0 * au + 35_000_000.0, 4_000_000.0, -28_000_000.0),
                        radiusMeters = 0.28 * au,
                        color = Vec3(0.18f, 0.64f, 0.96f),
                        kind = NebulaCloudKind.IONIZED,
                        emissiveBoost = 0.65f
                    )
                ),
                rng = rng
            )
        )

        // 1: Vega Frontier
        systems.add(
            buildStorySystem(
                index = 1,
                sysSeed = 1002L,
                id = "vega",
                nameAr = "حدود فيغا",
                nameEn = "Vega Frontier",
                descAr = "قطاع التعدين الحدودي على بُعد 25 سنة ضوئية بحزام كويكبات ومذنب",
                descEn = "Mineral-rich mining sector 25.04 ly away with asteroid belt & comet",
                spectral = "A0V",
                starKind = StarKind.NORMAL,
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
                        "vega_ignis", "إغنيس الملتهب (مقفل مدياً)", "Ignis Prime",
                        "عالم بركاني مقفل مدياً عند 0.62 AU (نصف قطر 4,800 كم)",
                        "Tidally locked magma world at 0.62 AU (4,800 km radius)",
                        PlanetType.VOLCANIC, 19f, 0.62 * au, 0.00012, 1.1, 4_800_000.0,
                        Vec3(0.14f, 0.08f, 0.09f), Vec3(1.0f, 0.32f, 0.05f), Vec3(1.0f, 0.42f, 0.14f),
                        anomalyResource = ResourceType.FUSION_CELLS,
                        isTidallyLocked = true
                    ),
                    Planet(
                        "vega_cryos", "كرايوس الجليدي", "Cryos IV",
                        "عملاق جليدي عند 2.40 AU بحلقات بلورية وفجوة (24,700 كم)",
                        "Ice giant at 2.40 AU with crystal rings & gap (24,700 km radius)",
                        PlanetType.ICE, 53f, 2.40 * au, 0.00004, PI * 0.5, 24_700_000.0,
                        Vec3(0.68f, 0.88f, 0.98f), Vec3(0.25f, 0.56f, 0.82f), Vec3(0.45f, 0.90f, 1.0f),
                        hasRings = true, ringColor = Vec3(0.62f, 0.88f, 1.0f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL,
                        hasRingGap = true
                    ),
                    Planet(
                        "vega_arrakis", "ساحارا IV (كوكب صحراوي)", "Sahara IV (Desert)",
                        "عالم صحراوي بكثبان رمليه عند 3.25 AU (نصف قطر 6,100 كم)",
                        "Arid dune desert world at 3.25 AU (6,100 km radius)",
                        PlanetType.DESERT, 61f, 3.25 * au, 0.00003, 2.8, 6_100_000.0,
                        Vec3(0.88f, 0.66f, 0.36f), Vec3(0.64f, 0.38f, 0.16f), Vec3(0.95f, 0.72f, 0.40f),
                        anomalyResource = ResourceType.TITANIUM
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
                comets = mutableListOf(
                    ActiveComet(
                        id = "comet_vega_1",
                        nameAr = "مذنب فيغا الزمردي",
                        nameEn = "Comet Vega-II",
                        semiMajorAxisMeters = 2.8 * au,
                        eccentricity = 0.62,
                        orbitInclination = -0.18,
                        orbitSpeed = 0.00000028,
                        orbitAngle = 2.2,
                        nucleusRadiusMeters = 1_250.0
                    )
                ),
                nebulaClouds = mutableListOf(
                    LocalNebulaCloud(
                        id = "vega_mol_cloud",
                        nameAr = "سحابة غبار جزيئي",
                        nameEn = "Vega Molecular Cloud",
                        pos = Vec3d(2.40 * au - 40_000_000.0, -5_000_000.0, 26_000_000.0),
                        radiusMeters = 0.32 * au,
                        color = Vec3(0.15f, 0.68f, 0.78f),
                        kind = NebulaCloudKind.MOLECULAR,
                        emissiveBoost = 0.48f
                    )
                ),
                rng = rng
            )
        )

        // 2: Nebula X-9 (Pulsar System + Chandra G292 Supernova Shell!)
        systems.add(
            buildStorySystem(
                index = 2,
                sysSeed = 1003L,
                id = "nebula",
                nameAr = "سديم X-9 (نجم نابض وبقايا سوبرنوفا)",
                nameEn = "Nebula X-9 (Pulsar & SNR)",
                descAr = "سديم أرجواني وبقايا مستعر أعظم G292 ونجم نابض سريع الدوران على بُعد 3,600 ly",
                descEn = "Violet nebula with Chandra G292 supernova remnant & Pulsar 3,600 ly away",
                spectral = "PSR",
                starKind = StarKind.PULSAR,
                danger = 3,
                galPosLy = Vec3d(-420.0, -140.0, 22_400.0),
                starCore = Vec3(0.92f, 0.96f, 1.0f),
                starEdge = Vec3(0.55f, 0.30f, 1.0f),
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
                    GateSpec("gate_neb_crim", "بوابة الفراغ القرمزي", "Gate -> Crimson Void", 1004L, 3, Vec3(1.0f, 0.25f, 0.28f)),
                    GateSpec("gate_neb_cyg", "بوابة قوس الدجاجة (Cygnus)", "Gate -> Cygnus Remnant", 1007L, 6, Vec3(0.22f, 0.94f, 0.82f))
                ),
                pirateCount = 6,
                hasBoss = false,
                supernovaShell = SupernovaShellType.CHANDRA_G292,
                wormholes = mutableListOf(
                    NaturalWormhole(
                        id = "wh_neb_cyg",
                        nameAr = "ثقب دودي مستقر -> قوس الدجاجة",
                        nameEn = "Natural Wormhole -> Cygnus Remnant",
                        pos = Vec3d(1.25 * au + 46_000_000.0, 2_000_000.0, 32_000_000.0),
                        targetSystemSeed = 1007L,
                        targetSystemIndex = 6,
                        radiusMeters = 2_400_000.0,
                        color = Vec3(0.35f, 0.82f, 1.0f)
                    )
                ),
                nebulaClouds = mutableListOf(
                    LocalNebulaCloud(
                        id = "neb_pulsar_wind",
                        nameAr = "سديم الرياح النابضة",
                        nameEn = "Pulsar Wind Nebula",
                        pos = Vec3d(1.25 * au - 28_000_000.0, 3_000_000.0, -34_000_000.0),
                        radiusMeters = 0.35 * au,
                        color = Vec3(0.45f, 0.78f, 1.0f),
                        kind = NebulaCloudKind.PULSAR_WIND,
                        emissiveBoost = 0.88f
                    )
                ),
                rng = rng
            )
        )

        // 3: Crimson Void (Cepheid Red Supergiant + Contact Binary + Shattered World!)
        systems.add(
            buildStorySystem(
                index = 3,
                sysSeed = 1004L,
                id = "crimson",
                nameAr = "الفراغ القرمزي (ثنائي متلامس)",
                nameEn = "Crimson Void (Contact Binary)",
                descAr = "عملاق أحمر فائق متغير سيفيدي مع نجم مرافق متلامس وكوكب متشقق",
                descEn = "Cepheid Red Supergiant contact binary with shattered magma planet",
                spectral = "M1Ia",
                starKind = StarKind.RED_SUPERGIANT,
                danger = 5,
                galPosLy = Vec3d(4_200.0, -90.0, 12_800.0),
                starCore = Vec3(1.0f, 0.62f, 0.35f),
                starEdge = Vec3(0.95f, 0.12f, 0.08f),
                sunLight = Vec3(1.0f, 0.72f, 0.60f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 18.0,
                nebulaA = Vec3(0.38f, 0.04f, 0.08f),
                nebulaB = Vec3(0.72f, 0.18f, 0.12f),
                planets = mutableListOf(
                    Planet(
                        "crim_hades", "نواة هاديس (كوكب متشقق)", "Hades Core (Shattered)",
                        "عالم منصهر متشقق عند 2.10 AU (نصف قطر 7,600 كم)",
                        "Shattered molten world at 2.10 AU (7,600 km radius)",
                        PlanetType.SHATTERED, 203f, 2.10 * au, 0.00004, PI * 0.5, 7_600_000.0,
                        Vec3(0.14f, 0.08f, 0.10f), Vec3(1.0f, 0.34f, 0.06f), Vec3(1.0f, 0.42f, 0.12f),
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
                companionStar = CompanionStar(
                    nameAr = "النجم المرافق القرمزي B (متلامس)",
                    nameEn = "Crimson B (Contact Binary)",
                    orbitRadiusMeters = 0.22 * au,
                    orbitSpeed = 0.001,
                    orbitAngle = 0.4,
                    radiusMeters = AstronomicalUnits.SUN_RADIUS_METERS * 3.2,
                    coreColor = Vec3(0.85f, 0.95f, 1.0f),
                    edgeColor = Vec3(0.32f, 0.68f, 1.0f),
                    kind = StarKind.NORMAL,
                    isContactBinary = true
                ).apply { pos = Vec3d(cos(0.4) * orbitRadiusMeters, 0.0, sin(0.4) * orbitRadiusMeters) },
                cepheidPeriodSec = 14f,
                cepheidAmplitude = 0.20f,
                rng = rng
            )
        )

        // 4: Aether Core (Dyson Sphere + Carbon Diamond Planet!)
        systems.add(
            buildStorySystem(
                index = 4,
                sysSeed = 1005L,
                id = "aether",
                nameAr = "نواة الأثير (كرة دايسون)",
                nameEn = "Aether Core (Dyson Sphere)",
                descAr = "قلب المجرة الذهبي مع كرة دايسون نجمية وكوكب ألماس على بُعد 300 ly من Sgr A*",
                descEn = "Galactic heart with stellar Dyson sphere & diamond world 300 ly from Sgr A*",
                spectral = "O9V",
                starKind = StarKind.NORMAL,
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
                        "aeth_carbon", "جوهريا (كوكب الألماس)", "Kohinoor (Carbon/Diamond)",
                        "كوكب كربوني بلوري متلألئ عند 2.60 AU (نصف قطر 6,400 كم)",
                        "Crystalline diamond-rich carbon world at 2.60 AU (6,400 km radius)",
                        PlanetType.CARBON_DIAMOND, 332f, 2.60 * au, 0.00003, 1.9, 6_400_000.0,
                        Vec3(0.08f, 0.09f, 0.14f), Vec3(0.75f, 0.94f, 1.0f), Vec3(0.62f, 0.82f, 1.0f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL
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
                    GateSpec("gate_aeth_sgr", "بوابة الثقب الأسود Sgr A*", "Gate -> Sagittarius A*", 1006L, 5, Vec3(1.0f, 0.55f, 0.12f)),
                    GateSpec("gate_aeth_sir", "بوابة كوازار الشعرى", "Gate -> Sirius Quasar", 1008L, 7, Vec3(0.55f, 0.78f, 1.0f))
                ),
                pirateCount = 4,
                hasBoss = true,
                bossNameAr = "الحارس الأثيري الشارد",
                bossNameEn = "Rogue Aether Guardian",
                hasDysonStructure = true,
                rng = rng
            )
        )

        // 5: Sagittarius A* (Binary Supermassive Black Hole at exact Milky Way Center (0, 0, 0) ly!)
        systems.add(
            buildStorySystem(
                index = 5,
                sysSeed = 1006L,
                id = "sgra",
                nameAr = "الرامي A* (ثنائي الثقوب السوداء)",
                nameEn = "Sagittarius A* (Binary Black Hole)",
                descAr = "الثقب الأسود العملاق في مركز مجرة درب التبانة مع ثقب أسود مرافق Sgr B2",
                descEn = "Supermassive Black Hole at exact Milky Way center paired with companion black hole Sgr B2",
                spectral = "SMBH",
                starKind = StarKind.BLACK_HOLE,
                danger = 5,
                galPosLy = Vec3d(0.0, 0.0, 0.0),
                starCore = Vec3(0.01f, 0.01f, 0.02f),
                starEdge = Vec3(1.0f, 0.52f, 0.14f),
                sunLight = Vec3(1.0f, 0.82f, 0.58f),
                sunRadiusM = 12_000_000_000.0, // Real 12M km Schwarzschild Event Horizon!
                nebulaA = Vec3(0.28f, 0.10f, 0.04f),
                nebulaB = Vec3(0.85f, 0.42f, 0.15f),
                planets = mutableListOf(
                    Planet(
                        "sgra_horizon", "أفق الحدث X", "Horizon Vault",
                        "محطة رصد وحطام نجمي يدور عند 1.85 AU حول الثقب الأسود",
                        "Relativistic research world orbiting Sgr A* at 1.85 AU",
                        PlanetType.RUINS, 777f, 1.85 * au, 0.00008, PI * 0.5, 6_800_000.0,
                        Vec3(0.22f, 0.18f, 0.25f), Vec3(0.65f, 0.35f, 0.18f), Vec3(1.0f, 0.62f, 0.22f),
                        anomalyResource = ResourceType.DARK_MATTER
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "مرصد أفق الحدث",
                stationNameEn = "Event Horizon Observatory",
                gateSpecs = listOf(
                    GateSpec("gate_sgr_aeth", "بوابة نواة الأثير", "Gate -> Aether Core", 1005L, 4, Vec3(1.0f, 0.82f, 0.30f)),
                    GateSpec("gate_sgr_sol", "بوابة العودة -> سوليس", "Gate -> Solis Prime", 1001L, 0, Vec3(0.35f, 0.88f, 1.0f))
                ),
                pirateCount = 5,
                hasBoss = true,
                bossNameAr = "سيد الفراغ المظلم",
                bossNameEn = "Void Leviathan",
                companionStar = CompanionStar(
                    nameAr = "الثقب الأسود المرافق Sgr B2",
                    nameEn = "Sagittarius B2 (Companion BH)",
                    orbitRadiusMeters = 0.35 * au,
                    orbitSpeed = 0.0009,
                    orbitAngle = 1.9,
                    radiusMeters = 3_800_000_000.0,
                    coreColor = Vec3(0.01f, 0.01f, 0.03f),
                    edgeColor = Vec3(1.0f, 0.48f, 0.12f),
                    kind = StarKind.BLACK_HOLE
                ).apply { pos = Vec3d(cos(1.9) * orbitRadiusMeters, 0.0, sin(1.9) * orbitRadiusMeters) },
                comets = mutableListOf(
                    ActiveComet(
                        id = "comet_sgra_rel",
                        nameAr = "مذنب أفق الحدث النسبي",
                        nameEn = "Relativistic Comet S2",
                        semiMajorAxisMeters = 1.25 * au,
                        eccentricity = 0.78,
                        orbitInclination = 0.35,
                        orbitSpeed = 0.00000055,
                        orbitAngle = 1.1,
                        nucleusRadiusMeters = 1_900.0
                    )
                ),
                rng = rng
            )
        )

        // 6: Cygnus Remnant (Wolf-Rayet + Magnetar + NASA Cygnus Loop Supernova Shell!)
        systems.add(
            buildStorySystem(
                index = 6,
                sysSeed = 1007L,
                id = "cygnus",
                nameAr = "قوس الدجاجة (بقايا مستعر أعظم ومغناطير)",
                nameEn = "Cygnus Remnant (Supernova & Magnetar)",
                descAr = "مغناطير شديد المجال وقوقعة سوبرنوفا حلقة الدجاجة (Cygnus Loop) على بُعد 2,400 ly",
                descEn = "Extreme Magnetar inside the NASA Cygnus Loop supernova shell 2,400 ly away",
                spectral = "SGR-WN",
                starKind = StarKind.MAGNETAR,
                danger = 5,
                galPosLy = Vec3d(-1_450.0, 110.0, 24_100.0),
                starCore = Vec3(0.84f, 1.0f, 0.98f),
                starEdge = Vec3(0.18f, 0.88f, 1.0f),
                sunLight = Vec3(0.78f, 0.96f, 1.0f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 0.52,
                nebulaA = Vec3(0.05f, 0.25f, 0.42f),
                nebulaB = Vec3(0.18f, 0.84f, 0.78f),
                planets = mutableListOf(
                    Planet(
                        "cyg_diamond", "سيرين الكربوني (ألماس)", "Cygnus Diamond IV",
                        "عالم ألماس مضغوط من المستعر الأعظم عند 1.40 AU (5,200 كم)",
                        "Supernova-forged carbon diamond world at 1.40 AU (5,200 km)",
                        PlanetType.CARBON_DIAMOND, 412f, 1.40 * au, 0.00006, PI * 0.5, 5_200_000.0,
                        Vec3(0.06f, 0.08f, 0.14f), Vec3(0.76f, 0.96f, 1.0f), Vec3(0.42f, 0.92f, 1.0f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    ),
                    Planet(
                        "cyg_shattered", "شظايا فيجا-9 (متشقق)", "Shattered Veil IX",
                        "بقايا كوكب متحطم بحرارة الانفجار النجمي عند 3.10 AU",
                        "Fractured planetary remnant glowing with mantle fissures at 3.10 AU",
                        PlanetType.SHATTERED, 488f, 3.10 * au, 0.00002, 3.4, 4_100_000.0,
                        Vec3(0.14f, 0.10f, 0.14f), Vec3(1.0f, 0.42f, 0.10f), Vec3(1.0f, 0.52f, 0.18f),
                        anomalyResource = ResourceType.DARK_MATTER
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "مرصد الدجاجة العلمي",
                stationNameEn = "Cygnus Loop Observatory",
                gateSpecs = listOf(
                    GateSpec("gate_cyg_neb", "بوابة سديم X-9", "Gate -> Nebula X-9", 1003L, 2, Vec3(0.75f, 0.35f, 1.0f)),
                    GateSpec("gate_cyg_sir", "بوابة كوازار الشعرى", "Gate -> Sirius Quasar", 1008L, 7, Vec3(0.55f, 0.85f, 1.0f))
                ),
                pirateCount = 5,
                hasBoss = true,
                bossNameAr = "حارس المغناطير",
                bossNameEn = "Magnetar Revenant",
                supernovaShell = SupernovaShellType.CYGNUS_LOOP,
                wormholes = mutableListOf(
                    NaturalWormhole(
                        id = "wh_cyg_neb",
                        nameAr = "ثقب دودي مستقر -> سديم X-9",
                        nameEn = "Natural Wormhole -> Nebula X-9",
                        pos = Vec3d(1.40 * au - 42_000_000.0, -3_000_000.0, 28_000_000.0),
                        targetSystemSeed = 1003L,
                        targetSystemIndex = 2,
                        radiusMeters = 2_400_000.0,
                        color = Vec3(0.28f, 0.92f, 0.85f)
                    )
                ),
                nebulaClouds = mutableListOf(
                    LocalNebulaCloud(
                        id = "cyg_ion_veil",
                        nameAr = "وشاح الدجاجة المتأين",
                        nameEn = "Cygnus Ionized Filament",
                        pos = Vec3d(1.40 * au + 32_000_000.0, 2_000_000.0, -24_000_000.0),
                        radiusMeters = 0.34 * au,
                        color = Vec3(0.18f, 0.86f, 0.82f),
                        kind = NebulaCloudKind.IONIZED,
                        emissiveBoost = 0.82f
                    )
                ),
                rng = rng
            )
        )

        // 7: Sirius Quasar Binary (Active Quasar + White Dwarf Companion + Brown Dwarf!)
        systems.add(
            buildStorySystem(
                index = 7,
                sysSeed = 1008L,
                id = "sirius_qso",
                nameAr = "كوازار الشعرى (نفاثة نسبية وقزم أبيض)",
                nameEn = "Sirius Quasar (Active Jets & White Dwarf)",
                descAr = "كوازار فائق اللمعان بنفاثات نسبية مع قزم أبيض مرافق وقزم بني خارجي",
                descEn = "Luminous Quasar with relativistic jets, White Dwarf companion & outer Brown Dwarf",
                spectral = "QSO-DA2",
                starKind = StarKind.QUASAR,
                danger = 5,
                galPosLy = Vec3d(2_850.0, 260.0, 18_400.0),
                starCore = Vec3(0.06f, 0.04f, 0.14f),
                starEdge = Vec3(0.58f, 0.78f, 1.0f),
                sunLight = Vec3(0.88f, 0.94f, 1.0f),
                sunRadiusM = AstronomicalUnits.SUN_RADIUS_METERS * 4.2,
                nebulaA = Vec3(0.14f, 0.06f, 0.34f),
                nebulaB = Vec3(0.32f, 0.68f, 1.0f),
                planets = mutableListOf(
                    Planet(
                        "qso_thalassa", "ثالاسا المحيطي (مقفل مدياً)", "Thalassa Ocean (Tidally Locked)",
                        "كوكب محيطي دافئ عند 1.75 AU محاط ببخار أزرق",
                        "Tidally locked global ocean world at 1.75 AU",
                        PlanetType.OCEAN, 515f, 1.75 * au, 0.00004, PI * 0.5, 7_400_000.0,
                        Vec3(0.04f, 0.28f, 0.68f), Vec3(0.12f, 0.74f, 0.86f), Vec3(0.45f, 0.90f, 1.0f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS,
                        isTidallyLocked = true
                    ),
                    Planet(
                        "qso_dune", "آراكيس الصحراوي", "QSO Dune III",
                        "كوكب صحراوي قاحل بعواصف رملية عند 3.40 AU",
                        "Scorched sandstone desert world at 3.40 AU",
                        PlanetType.DESERT, 560f, 3.40 * au, 0.00002, 2.5, 6_200_000.0,
                        Vec3(0.88f, 0.62f, 0.32f), Vec3(0.58f, 0.32f, 0.16f), Vec3(0.96f, 0.72f, 0.38f),
                        anomalyResource = ResourceType.TITANIUM
                    ),
                    Planet(
                        "qso_rogue", "نيميسيس (عالم مارق)", "Nemesis Rogue",
                        "عالم مارق جليدي عند 12.2 AU",
                        "Rogue deep-orbit world at 12.2 AU",
                        PlanetType.ROGUE, 599f, 12.2 * au, 0.000005, 5.2, 4_800_000.0,
                        Vec3(0.10f, 0.14f, 0.28f), Vec3(0.26f, 0.36f, 0.62f), Vec3(0.32f, 0.48f, 0.84f),
                        anomalyResource = ResourceType.DARK_MATTER
                    )
                ),
                primaryPlanetIdx = 0,
                stationNameAr = "قلعة النفاثة النسبية",
                stationNameEn = "Relativistic Jet Bastion",
                gateSpecs = listOf(
                    GateSpec("gate_sir_aeth", "بوابة نواة الأثير", "Gate -> Aether Core", 1005L, 4, Vec3(1.0f, 0.82f, 0.30f)),
                    GateSpec("gate_sir_cyg", "بوابة قوس الدجاجة", "Gate -> Cygnus Remnant", 1007L, 6, Vec3(0.22f, 0.94f, 0.82f))
                ),
                pirateCount = 5,
                hasBoss = true,
                bossNameAr = "فانوس الكوازار",
                bossNameEn = "Quasar Archon",
                companionStar = CompanionStar(
                    nameAr = "القزم الأبيض المرافق DA2",
                    nameEn = "Sirius DA2 (White Dwarf)",
                    orbitRadiusMeters = 0.28 * au,
                    orbitSpeed = 0.0014,
                    orbitAngle = 0.7,
                    radiusMeters = AstronomicalUnits.SUN_RADIUS_METERS * 0.26,
                    coreColor = Vec3(0.96f, 0.99f, 1.0f),
                    edgeColor = Vec3(0.48f, 0.84f, 1.0f),
                    kind = StarKind.WHITE_DWARF
                ).apply { pos = Vec3d(cos(0.7) * orbitRadiusMeters, 0.0, sin(0.7) * orbitRadiusMeters) },
                wormholes = mutableListOf(
                    NaturalWormhole(
                        id = "wh_sir_solis",
                        nameAr = "ثقب دودي طبيعي -> سوليس برايم",
                        nameEn = "Natural Wormhole -> Solis Prime",
                        pos = Vec3d(1.75 * au + 38_000_000.0, 1_500_000.0, -34_000_000.0),
                        targetSystemSeed = 1001L,
                        targetSystemIndex = 0,
                        radiusMeters = 2_400_000.0,
                        color = Vec3(0.62f, 0.45f, 1.0f)
                    )
                ),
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
        starKind: StarKind,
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
        companionStar: CompanionStar? = null,
        comets: MutableList<ActiveComet> = mutableListOf(),
        wormholes: MutableList<NaturalWormhole> = mutableListOf(),
        nebulaClouds: MutableList<LocalNebulaCloud> = mutableListOf(),
        supernovaShell: SupernovaShellType = SupernovaShellType.NONE,
        cepheidPeriodSec: Float = 0f,
        cepheidAmplitude: Float = 0f,
        hasDysonStructure: Boolean = false,
        rng: Random
    ): StarSystem {
        for (p in planets) {
            p.pos = OrbitalMechanics.computeKeplerPosition(p.orbitRadiusMeters, p.eccentricity, p.orbitalInclination, p.orbitAngle)
            for (m in p.moons) {
                m.pos = p.pos + OrbitalMechanics.computeKeplerPosition(m.orbitRadiusFromParentMeters, m.eccentricity, m.orbitalInclination, m.orbitAngle)
            }
        }
        for (c in comets) {
            c.pos = computeCometPosition(c)
        }

        val host = planets[primaryPlanetIdx]
        val lagranges = OrbitalMechanics.computeLagrangePoints(Vec3d.ZERO, host.pos, host.radiusMeters)
            .map { (lbl, lPos) ->
                LagrangePoint(
                    id = "lag_${id}_$lbl",
                    label = "${host.nameEn} $lbl",
                    planetId = host.id,
                    pos = lPos
                )
            }.toMutableList()
        val orbitOffsetDist = host.radiusMeters + (host.radiusMeters * 0.95).coerceAtLeast(5_200_000.0)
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
                index >= 4 && res == ResourceType.DARK_MATTER -> 1.65f
                else -> 1f
            }
            market[res] = (baseMult * dangerBonus * specialized).coerceIn(0.60f, 1.95f)
        }

        val storyFaction = when (index) {
            0 -> MajorFaction.TERRAN_ALLIANCE
            1 -> MajorFaction.INDEPENDENT_TRADERS
            2 -> MajorFaction.AURELIAN_CONSORTIUM
            3 -> MajorFaction.CORSAIR_CLANS
            4 -> MajorFaction.FRONTIER_EMPIRE
            5 -> MajorFaction.VOID_CULT
            6 -> MajorFaction.ROGUE_AI_COLLECTIVE
            else -> MajorFaction.EXPLORERS_GUILD
        }
        val storyEcon = when (index) {
            0 -> SystemEconState.BOOM
            1 -> SystemEconState.OUTBREAK
            2 -> SystemEconState.PEACE_TREATY
            3 -> SystemEconState.PIRATE_ATTACK
            4 -> SystemEconState.WAR
            5 -> SystemEconState.LOCKDOWN
            6 -> SystemEconState.WAR
            else -> SystemEconState.QUARANTINE
        }
        val storyLaw = when {
            storyFaction.isOutlaw -> SystemLawLevel.ANARCHY
            index == 0 || index == 4 || index == 7 -> SystemLawLevel.HIGH_SECURITY
            else -> SystemLawLevel.STANDARD
        }
        val storyGov = when {
            storyFaction.isOutlaw -> GovernmentType.ANARCHY
            index == 4 || index == 6 -> GovernmentType.MILITARY
            index == 1 -> GovernmentType.CORPORATE
            else -> GovernmentType.DEMOCRACY
        }

        val station = SpaceStation(
            id = "st_$id",
            nameAr = stationNameAr,
            nameEn = stationNameEn,
            pos = stationPos,
            marketMultipliers = market,
            faction = storyFaction,
            hasBlackMarket = index >= 1,
            government = storyGov,
            specialization = specializationFor(index, storyFaction),
            techTier = (2 + (danger / 2)).coerceIn(1, 4)
        )

        val gates = gateSpecs.mapIndexed { idx, g ->
            val gOffset = Vec3d((idx * 2 - 1) * 26_000.0, 2_500.0, -34_000.0)
            WarpGate(g.id, g.nameAr, g.nameEn, stationPos + gOffset, g.targetSeed, g.targetIdx, g.color)
        }.toMutableList()

        val beacons = mutableListOf(
            SignalBeacon(
                id = "sig_${id}_0",
                nameAr = "حطام سفينة تجارية — إشارة استغاثة",
                nameEn = "Distress Signal — Derelict Freighter",
                pos = stationPos + Vec3d(42_000.0, -4_000.0, 22_000.0),
                rewardCredits = 480 + danger * 240,
                rewardResource = if (danger >= 4) ResourceType.ALIEN_RELICS else ResourceType.QUANTUM_CHIPS,
                rewardAmount = 2
            )
        )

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

        val sailFleet = mutableListOf<SolarSailShip>()
        if (starKind != StarKind.BLACK_HOLE) {
            sailFleet.add(
                SolarSailShip(
                    id = "sail_${id}_0",
                    nameAr = "قافلة الشراع الشمسي التجارية",
                    nameEn = "Commercial Solar Sail Clipper",
                    orbitRadiusMeters = 0.72 * AstronomicalUnits.AU_METERS,
                    orbitSpeed = 0.00018,
                    orbitAngle = 0.45
                )
            )
        }
        val (tempK, massSol, lumSol, ageGyr) = when (starKind) {
            StarKind.BLACK_HOLE -> listOf(0.0, 4_150_000.0, 0.02, 11.2)
            StarKind.QUASAR -> listOf(120_000.0, 2_800_000.0, 950_000.0, 2.4)
            StarKind.PULSAR -> listOf(650_000.0, 1.44, 92.0, 0.05)
            StarKind.MAGNETAR -> listOf(920_000.0, 1.85, 280.0, 0.01)
            StarKind.RED_SUPERGIANT -> listOf(3_400.0, 18.0, 115_000.0, 0.014)
            else -> if (spectral.startsWith("O")) listOf(32_000.0, 22.0, 85_000.0, 0.01)
            else if (spectral.startsWith("A")) listOf(9_600.0, 2.15, 40.0, 0.45)
            else listOf(5_778.0, 1.0, 1.0, 4.6)
        }
        val megaType = when {
            hasDysonStructure -> StarMegastructureType.DYSON_SPHERE
            starKind == StarKind.RED_SUPERGIANT -> StarMegastructureType.STARLIFTER
            index == 1 -> StarMegastructureType.DYSON_SWARM
            else -> StarMegastructureType.NONE
        }
        val radioHz = when (starKind) {
            StarKind.PULSAR -> 580f
            StarKind.MAGNETAR -> 740f
            StarKind.BLACK_HOLE, StarKind.QUASAR -> 78f
            else -> 240f
        }

        val sys = StarSystem(
            index = index,
            seed = sysSeed,
            id = id,
            nameAr = nameAr,
            nameEn = nameEn,
            descAr = descAr,
            descEn = descEn,
            spectralClass = spectral,
            starKind = starKind,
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
            enemies = enemies,
            companionStar = companionStar,
            signalBeacons = beacons,
            comets = comets,
            wormholes = wormholes,
            nebulaClouds = nebulaClouds,
            supernovaShell = supernovaShell,
            supernovaRadiusMeters = if (supernovaShell != SupernovaShellType.NONE) 18.0 * AstronomicalUnits.AU_METERS else 0.0,
            cepheidPeriodSec = cepheidPeriodSec,
            cepheidAmplitude = cepheidAmplitude,
            hasDysonStructure = hasDysonStructure || megaType != StarMegastructureType.NONE,
            lagrangePoints = lagranges,
            tempKelvin = tempK.toInt(),
            massSolar = massSol,
            luminositySolar = lumSol,
            ageBillionYears = ageGyr,
            megaType = megaType,
            solarSails = sailFleet,
            novaThreatActive = starKind == StarKind.RED_SUPERGIANT || starKind == StarKind.NOVA_REMNANT,
            binaryPulsarPartner = starKind == StarKind.PULSAR,
            hasZodiacalDust = true,
            starRadioFreqHz = radioHz,
            controllingFaction = storyFaction,
            econState = storyEcon,
            lawLevel = storyLaw,
            government = storyGov,
            requiresPermit = index == 4,
            permitFaction = if (index == 4) MajorFaction.FRONTIER_EMPIRE else null,
            atBorderWarWith = when (index) {
                1 -> MajorFaction.CORSAIR_CLANS
                4 -> MajorFaction.TERRAN_ALLIANCE
                6 -> MajorFaction.AURELIAN_CONSORTIUM
                else -> null
            },
            festivalRaceActive = index == 0 || index == 2
        )
        populateSection8Ecosystem(sys, rng)
        return sys
    }

    fun populateSection8Ecosystem(sys: StarSystem, rng: Random) {
        val anchor = sys.stations.firstOrNull()?.pos ?: Vec3d(1.0 * AstronomicalUnits.AU_METERS, 0.0, 0.0)
        // Forbidden goods by jurisdiction (#390)
        val forbidden = when (sys.lawLevel) {
            SystemLawLevel.HIGH_SECURITY -> listOf(ResourceType.ALIEN_RELICS, ResourceType.DARK_MATTER)
            SystemLawLevel.STANDARD -> listOf(ResourceType.ALIEN_RELICS)
            SystemLawLevel.ANARCHY -> emptyList()
        }
        // 1. Living Space Creatures: Void Whales & Deep-Void Leviathans (#372)
        if (sys.nebulaClouds.isNotEmpty() || sys.index % 2 == 0) {
            val wPos = anchor + Vec3d(14_500.0, 2_200.0, 18_500.0)
            sys.spaceCreatures.add(
                SpaceCreature(
                    id = "whale_${sys.id}",
                    nameAr = "حوت الفراغ السديمي (مسالم)",
                    nameEn = "Nebula Void Whale (Peaceful)",
                    pos = wPos,
                    vel = Vec3d(180.0, 0.0, 120.0),
                    isLeviathan = false,
                    hp = 600f,
                    maxHp = 600f,
                    scaleMeters = 64f
                )
            )
            if (sys.dangerLevel >= 2 || sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR) {
                sys.spaceCreatures.add(
                    SpaceCreature(
                        id = "lev_${sys.id}",
                        nameAr = "لوياثان الأعماق الفضائي (دفاعي)",
                        nameEn = "Deep-Void Leviathan (Defensive)",
                        pos = anchor + Vec3d(-24_000.0, -3_200.0, 26_000.0),
                        vel = Vec3d(-220.0, 40.0, -180.0),
                        isLeviathan = true,
                        hp = 1_400f,
                        maxHp = 1_400f,
                        scaleMeters = 96f
                    )
                )
            }
        }

        // 2. Space Barnacles on Asteroids (#373)
        for (bi in 0 until 2) {
            val hostAst = sys.asteroids.getOrNull(bi * 4)
            val bPos = hostAst?.pos?.plus(Vec3d(0.0, hostAst.radiusMeters + 60.0, 0.0))
                ?: (anchor + Vec3d(20_000.0 + bi * 2500.0, 500.0, -15_000.0))
            sys.spaceBarnacles.add(
                SpaceBarnacle(
                    id = "barnacle_${sys.id}_$bi",
                    pos = bPos,
                    radiusMeters = 120.0,
                    bioResource = if (bi == 0) ResourceType.ALIEN_RELICS else ResourceType.PLASMA_CRYSTAL
                )
            )
        }

        // 3. Alien Motherships in Deep Sectors / Black Holes / Aurelian & Rogue AI Systems (#361, #353, #380)
        if (sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR || sys.dangerLevel >= 4 ||
            sys.controllingFaction == MajorFaction.AURELIAN_CONSORTIUM || sys.controllingFaction == MajorFaction.ROGUE_AI_COLLECTIVE
        ) {
            val hostile = sys.controllingFaction == MajorFaction.ROGUE_AI_COLLECTIVE || sys.controllingFaction == MajorFaction.VOID_CULT
            sys.motherships.add(
                AlienMothership(
                    id = "mother_${sys.id}",
                    nameAr = if (hostile) "السفينة الأم للذكاء المتمرد" else "السفينة الأم البلورية لأوريليا",
                    nameEn = if (hostile) "Rogue AI Dread-Nexus Mothership" else "Aurelian Crystal Mothership",
                    pos = anchor + Vec3d(-46_000.0, 6_000.0, -48_000.0),
                    hp = 1_800f,
                    maxHp = 1_800f,
                    shield = 1_100f,
                    maxShield = 1_100f,
                    isHostile = hostile
                )
            )
        }

        // 4. Hidden Hollowed Asteroid Pirate Base (#392)
        val baseAst = sys.asteroids.firstOrNull()
        val aBasePos = baseAst?.pos?.plus(Vec3d(1_500.0, -350.0, 1_500.0)) ?: (anchor + Vec3d(28_000.0, -800.0, -21_000.0))
        sys.asteroidBases.add(
            AsteroidBase(
                id = "abase_${sys.id}",
                nameAr = "قاعدة الكويكب السرية (${sys.pirateClanNameAr})",
                nameEn = "Hollow Asteroid Base (${sys.pirateClanNameEn})",
                pos = aBasePos,
                faction = MajorFaction.CORSAIR_CLANS
            )
        )

        // 5. Pioneer Shrines, Ancient Battlefields, Story Data Transmitters & Old Guardian Pillars (#371, #379, #387, #396)
        sys.monuments.add(
            SpaceMonument(
                id = "mon_shrine_${sys.id}",
                kind = SpaceEntityKind.PIONEER_SHRINE,
                nameAr = "ضريح رواد الفضاء الأوائل",
                nameEn = "First Pioneers Memorial Shrine",
                storyAr = "تكريم لرواد البعثة السابحة الأولى التي رسمت خرائط هذا القطاع قبل قرن.",
                storyEn = "Monument honoring the 2180 Pioneer Expedition that charted this sector.",
                pos = anchor + Vec3d(9_200.0, 1_400.0, -11_800.0),
                lexiconWordsGain = 2
            )
        )
        sys.monuments.add(
            SpaceMonument(
                id = "mon_tx_${sys.id}",
                kind = SpaceEntityKind.DATA_TRANSMITTER,
                nameAr = "مرسل بيانات قصصي فضائي",
                nameEn = "Deep-Space Story Data Beacon",
                storyAr = "بث مشفّر يروي تفاصيل صراع الحدود واختفاء القافلة السابعة في سديم X-9.",
                storyEn = "Encrypted audio log detailing border skirmishes and lost Colony Convoy 7.",
                pos = anchor + Vec3d(-13_500.0, -1_200.0, 14_200.0),
                lexiconWordsGain = 4
            )
        )
        if (sys.dangerLevel >= 3 || sys.planets.any { it.type == PlanetType.RUINS }) {
            sys.monuments.add(
                SpaceMonument(
                    id = "mon_battle_${sys.id}",
                    kind = SpaceEntityKind.ANCIENT_BATTLEFIELD,
                    nameAr = "حطام معركة حضارتين منقرضتين",
                    nameEn = "Ancient Twin-Civilization Battlefield",
                    storyAr = "أشلاء بوارج بلورية وسبائك فائقة من حرب دامت ألف عام.",
                    storyEn = "Shattered crystalline hulls from a forgotten galactic war.",
                    pos = anchor + Vec3d(31_000.0, 3_500.0, 29_000.0),
                    lexiconWordsGain = 6
                )
            )
        }
        val ruinsPlanet = sys.planets.firstOrNull { it.type == PlanetType.RUINS }
        val gPos = ruinsPlanet?.let { it.pos + Vec3d(it.radiusMeters + 4_500_000.0, 0.0, 0.0) }
            ?: (anchor + Vec3d(-18_000.0, 2_800.0, -24_000.0))
        sys.monuments.add(
            SpaceMonument(
                id = "mon_guard_${sys.id}",
                kind = SpaceEntityKind.GUARDIAN_PILLAR,
                nameAr = "مسلّة الحارس القديم (قطعة أثرية)",
                nameEn = "Ancient Guardian Obelisk (Artifact)",
                storyAr = "مخطوطة ضوئية للحارس القديم — اجمع 5 قطع لفتح الخزينة المجرية!",
                storyEn = "Guardian Obelisk containing ciphered glyphs — collect 5 artifacts to unlock the Vault!",
                pos = gPos,
                lexiconWordsGain = 8
            )
        )

        // 6. Envoys: Core Pilgrims, Diplomatic Vessels, Distress Traders & Named NPC Aces (#382, #388, #389, #393)
        sys.envoyShips.addAll(
            listOf(
                NpcEnvoyShip(
                    id = "env_pil_${sys.id}",
                    kind = EnvoyKind.PILGRIM,
                    nameAr = "قافلة حجاج المركز (احتفالية)",
                    nameEn = "Galactic Core Pilgrim Liner",
                    pos = anchor + Vec3d(7_800.0, 900.0, 9_500.0),
                    faction = MajorFaction.EXPLORERS_GUILD
                ),
                NpcEnvoyShip(
                    id = "env_dip_${sys.id}",
                    kind = EnvoyKind.DIPLOMAT,
                    nameAr = "سفينة السفير الدبلوماسي",
                    nameEn = "Imperial Diplomatic Envoy",
                    pos = anchor + Vec3d(-8_500.0, 400.0, -7_200.0),
                    faction = sys.controllingFaction
                ),
                NpcEnvoyShip(
                    id = "env_trd_${sys.id}",
                    kind = EnvoyKind.TRADER_DISTRESS,
                    nameAr = "ناقلة التاجر (نداء استغاثة!)",
                    nameEn = "Merchant Hauler (SOS Distress!)",
                    pos = anchor + Vec3d(16_000.0, -900.0, -14_000.0),
                    faction = MajorFaction.INDEPENDENT_TRADERS
                ),
                NpcEnvoyShip(
                    id = "env_ace_${sys.id}",
                    kind = EnvoyKind.NAMED_ACE,
                    nameAr = "القبطان زين (رحّالة أسطوري)",
                    nameEn = "Capt. Zain (Galactic Nomad Ace)",
                    pos = anchor + Vec3d(-14_000.0, 1_800.0, 12_000.0),
                    faction = MajorFaction.EXPLORERS_GUILD
                )
            )
        )
        sys.forbiddenResources = forbidden
        populateSection9Economy(sys, rng)
        populateSection10Mining(sys, rng)
        populateSection11Science(sys, rng)
        populateSection12Stations(sys, rng)
        populateSection13Traffic(sys, rng)
        populateSection14StorySites(sys, rng)
    }

    // =========================================================================
    // Section 12 (#551-#600): Space Stations & Living Megastructures
    // =========================================================================
    /** Section 14 (#651-#700): story chapters, contracts, companions, rumors & relics. */
    /** Small local helper record for the relic table. */
    fun populateSection14StorySites(sys: StarSystem, rng: Random) {
        if (sys.historicRelics.isNotEmpty()) return
        // (#664) Random encounters positioned along the supercruise lanes.
        val planetA = sys.planets.firstOrNull()?.pos ?: Vec3d(40_000.0, 0.0, 0.0)
        for (i in 0 until 3) {
            sys.storyEncounters.add(
                SpaceEncounter(
                    id = "enc_${sys.id}_$i",
                    titleAr = "لقاء عابر ${i + 1}",
                    titleEn = "Chance Encounter ${i + 1}",
                    descriptionAr = "سفينة تائهة تطلب مساعدة أو تجارة…",
                    descriptionEn = "A stranded vessel asks for help or trade…",
                    pos = planetA + Vec3d(180_000.0 * (i + 1), 3_000.0, 90_000.0),
                    optionAr = listOf("ساعد", "تاجر", "غادر"),
                    optionEn = listOf("Help", "Trade", "Leave")
                )
            )
        }
        // (#665) Black box logs from wrecked ships.
        for (i in 0 until 2) {
            sys.blackBoxLogs.add(
                BlackBoxLog(
                    id = "blackbox_${sys.id}_$i",
                    shipNameAr = "ناقلة ${sys.nameAr} ${i + 1}",
                    shipNameEn = "${sys.nameEn} Hauler ${i + 1}",
                    linesAr = listOf(
                        "المحرك يفقد الضغط… كيف حدث هذا؟",
                        "الإشارة قادمة من البوابة، ليس من النجم.",
                        "إن سمعت هذا… لا تفتح البوابة."
                    ),
                    linesEn = listOf(
                        "Engine losing pressure… how did this happen?",
                        "The signal comes from the gate, not the star.",
                        "If you hear this… do not open the gate."
                    ),
                    pos = planetA + Vec3d(-140_000.0, 900.0, 60_000.0 + i * 30_000.0)
                )
            )
        }
        // (#672) Cantina rumours that lead to real treasure.
        for (i in 0 until 2) {
            sys.cantinaRumors.add(
                CantinaRumor(
                    id = "rumor_${sys.id}_$i",
                    tellerAr = if (i == 0) "عجوز الحانة" else "مهرب ثمل",
                    tellerEn = if (i == 0) "The Cantina Elder" else "Drunken Smuggler",
                    rumorAr = "يقولون إن حطاماً يحمل خريطة قديمة يدور خلف الكوكب الثالث.",
                    rumorEn = "They say a wreck circling the third planet carries an old map.",
                    treasureSystemIndex = sys.index,
                    treasurePos = planetA + Vec3d(320_000.0, -2_000.0, -180_000.0)
                )
            )
        }
        // (#677, #685) Historic relics: real NASA probes and generation ships.
        val relics = listOf(
            Quint("hubble", "تلسكوب هابل", "Hubble Space Telescope", "مسبار تاريخي", "Historic Probe", 1990),
            Quint("shuttle", "مكوك الفضاء", "Space Shuttle Orbiter", "مركبة تاريخية", "Historic Orbiter", 1981),
            Quint("iss", "محطة الفضاء الدولية", "International Space Station", "محطة تاريخية", "Historic Station", 1998),
            Quint("tdrs", "قمر TDRS", "TDRS Relay Satellite", "قمر اتصالات", "Comms Satellite", 1983),
            Quint("generation", "سفينة جيلية مفقودة", "Lost Generation Ship", "سفينة جيلية", "Generation Ship", 2140)
        )
        for ((i, r) in relics.withIndex()) {
            sys.historicRelics.add(
                HistoricRelic(
                    id = "relic_${sys.id}_${r.a}",
                    nameAr = r.b,
                    nameEn = r.c,
                    kindAr = r.d,
                    kindEn = r.e,
                    pos = planetA + Vec3d(-260_000.0 - i * 40_000.0, 8_000.0, 210_000.0 - i * 25_000.0),
                    yearLaunched = r.f,
                    memoryAr = listOf(
                        "أُطلق في عام ${r.f} ليحمل صوت البشرية إلى الفراغ.",
                        "سجلاته تقول إن أول إشارة غريبة وصلت قبل أن يولد جدّك."
                    ),
                    memoryEn = listOf(
                        "Launched in ${r.f} to carry humanity's voice into the void.",
                        "Its logs claim the first alien signal arrived before your grandfather was born."
                    )
                )
            )
        }
        // (#679) Inbox messages from faction leaders.
        sys.inboxMessages.addAll(
            listOf(
                InboxMessage(
                    id = "mail_leader_1",
                    senderAr = "أميرال تحالف الأرض",
                    senderEn = "Terran Alliance Admiral",
                    subjectAr = "طلب مباشر: بوابة القمر",
                    subjectEn = "Direct Request: The Lunar Gate",
                    bodyAr = "نحتاج طياراً لا يخشى الفراغ. البوابة تفتح من تلقاء نفسها، ونحن لا نعرف لماذا.",
                    bodyEn = "We need a pilot unafraid of the void. The gate opens on its own, and we don't know why.",
                    day = 1
                ),
                InboxMessage(
                    id = "mail_broker_1",
                    senderAr = "وسيط الظلال",
                    senderEn = "Shadow Broker",
                    subjectAr = "عرض لا يُرفض",
                    subjectEn = "An Offer You Won't Refuse",
                    bodyAr = "خريطة بوابة مقابل صمتك عن شحنة معينة. فكّر جيداً.",
                    bodyEn = "A gate map for your silence about a certain shipment. Think carefully.",
                    day = 1
                )
            )
        )
    }

    private data class Quint(
        val a: String,
        val b: String,
        val c: String,
        val d: String,
        val e: String,
        val f: Int
    )

    /** Section 13 (#601-#650): living civilian traffic, wakes, rivals & skill profiles. */
    fun populateSection13Traffic(sys: StarSystem, rng: Random) {
        val anchor = sys.stations.firstOrNull()?.pos ?: Vec3d(60_000.0, 0.0, 0.0)
        val gate = sys.warpGates.firstOrNull()?.pos ?: anchor
        val danger = sys.dangerLevel.coerceIn(1, 5)

        fun vessel(
            role: CivilianVesselRole,
            idx: Int,
            arName: String,
            enName: String,
            base: Vec3d,
            radius: Double,
            phase: Float
        ): TrafficVessel {
            val transponder = when (role) {
                CivilianVesselRole.SYSTEM_AUTHORITY -> "AUTH"
                CivilianVesselRole.RIVAL_BOUNTY_HUNTER -> "BOUNTY"
                CivilianVesselRole.MILITARY_CONVOY, CivilianVesselRole.MILITARY_ESCORT -> "MIL"
                CivilianVesselRole.SMUGGLER, CivilianVesselRole.PIRATE_DECOY -> "?????"
                CivilianVesselRole.ALIEN_SCOUT, CivilianVesselRole.GHOST_DRONE -> "UNKNOWN"
                else -> "CIV"
            }
            val baseSpeed = when (role) {
                CivilianVesselRole.HEAVY_FREIGHTER -> 90.0
                CivilianVesselRole.PASSENGER_BUS -> 260.0
                CivilianVesselRole.MINING_FLEET -> 70.0
                CivilianVesselRole.SYSTEM_AUTHORITY -> 380.0
                CivilianVesselRole.RIVAL_BOUNTY_HUNTER -> 420.0
                CivilianVesselRole.MILITARY_CONVOY -> 140.0
                CivilianVesselRole.MAINTENANCE_SHUTTLE -> 110.0
                CivilianVesselRole.SCIENCE_VESSEL -> 180.0
                CivilianVesselRole.FUEL_RATTLER -> 300.0
                CivilianVesselRole.LUXURY_CRUISER -> 120.0
                CivilianVesselRole.SMUGGLER -> 520.0
                CivilianVesselRole.PIRATE_DECOY -> 240.0
                CivilianVesselRole.GAS_HARVESTER -> 80.0
                CivilianVesselRole.RACING_SKIPPER -> 620.0
                CivilianVesselRole.GHOST_DRONE -> 150.0
                CivilianVesselRole.ALIEN_SCOUT -> 700.0
                CivilianVesselRole.HIDDEN_SURVEYOR -> 210.0
                CivilianVesselRole.MILITARY_ESCORT -> 200.0
            } * (0.85 + rng.nextFloat() * 0.3)
            val hostiles = role == CivilianVesselRole.SMUGGLER || role == CivilianVesselRole.PIRATE_DECOY ||
                role == CivilianVesselRole.ALIEN_SCOUT || role == CivilianVesselRole.GHOST_DRONE
            return TrafficVessel(
                id = "traffic_${sys.id}_${role.name}_$idx",
                role = role,
                nameAr = arName,
                nameEn = enName,
                pos = base + Vec3d(cos(phase.toDouble()) * radius, (rng.nextFloat() - 0.3f) * 2_800.0, sin(phase.toDouble()) * radius),
                routeAnchor = base,
                routeRadiusMeters = radius,
                phase = phase,
                speedMps = baseSpeed,
                transponder = transponder,
                factionColor = when (role) {
                    CivilianVesselRole.MILITARY_CONVOY, CivilianVesselRole.MILITARY_ESCORT -> MajorFaction.FRONTIER_EMPIRE
                    CivilianVesselRole.PIRATE_DECOY, CivilianVesselRole.SMUGGLER -> MajorFaction.CORSAIR_CLANS
                    CivilianVesselRole.MINING_FLEET -> MajorFaction.MINING_SYNDICATE
                    CivilianVesselRole.LUXURY_CRUISER, CivilianVesselRole.PASSENGER_BUS -> MajorFaction.INDEPENDENT_TRADERS
                    CivilianVesselRole.ALIEN_SCOUT, CivilianVesselRole.GHOST_DRONE -> MajorFaction.AURELIAN_CONSORTIUM
                    else -> sys.controllingFaction
                },
                hostileToPlayer = hostiles,
                cargoLoot = when (role) {
                    CivilianVesselRole.HEAVY_FREIGHTER -> ResourceType.entries[(rng.nextInt(ResourceType.entries.size))]
                    CivilianVesselRole.SMUGGLER -> ResourceType.entries[(rng.nextInt(ResourceType.entries.size))]
                    CivilianVesselRole.MINING_FLEET -> ResourceType.entries[(rng.nextInt(ResourceType.entries.size))]
                    CivilianVesselRole.GAS_HARVESTER -> ResourceType.HYDROGEN_FUEL
                    else -> null
                },
                cargoTons = role.cargoTons / 4 + rng.nextInt(24),
                escortedBy = when (role) {
                    CivilianVesselRole.HEAVY_FREIGHTER -> 1 + rng.nextInt(2)
                    CivilianVesselRole.MILITARY_CONVOY -> 3 + rng.nextInt(3)
                    CivilianVesselRole.LUXURY_CRUISER -> 2
                    else -> 0
                },
                shipHullName = when (role) {
                    CivilianVesselRole.HEAVY_FREIGHTER -> "Type-9 Heavy"
                    CivilianVesselRole.PASSENGER_BUS -> "Orca Liner"
                    CivilianVesselRole.SYSTEM_AUTHORITY -> "Viper MkIV"
                    CivilianVesselRole.MILITARY_CONVOY -> "Imperial Cutter"
                    CivilianVesselRole.SMUGGLER -> "Krait Phantom"
                    CivilianVesselRole.LUXURY_CRUISER -> "Beluga Liner"
                    CivilianVesselRole.GHOST_DRONE -> "Guardian Sentinel"
                    else -> "Cobra MkIII"
                }
            )
        }

        // (#601) Heavy freighters arriving/departing the main station.
        val freighterCount = 2 + rng.nextInt(2) + (if (danger <= 2) 1 else 0)
        for (i in 0 until freighterCount) {
            val names = listOf(
                "ناقلة الحمولة الثقيلة" to "Heavy Hauler",
                "شاحنة الخام المدارية" to "Orbital Ore Truck",
                "سفينة الإمداد الكبرى" to "Bulk Supply Ship",
                "ناقلة الحاويات" to "Container Carrier"
            )
            val n = names[i % names.size]
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.HEAVY_FREIGHTER, i,
                    "${n.first} ${i + 1}", "${n.second} ${i + 1}",
                    anchor, 34_000.0 + i * 4_000.0, i * 1.7f + rng.nextFloat()
                )
            )
        }
        // (#602) Passenger shuttles between stations, bases and inhabited moons.
        for (i in 0 until 2 + rng.nextInt(2)) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.PASSENGER_BUS, i,
                    "حافلة ركاب ${sys.nameAr} #${i + 1}", "${sys.nameEn} Shuttle #${i + 1}",
                    anchor, 22_000.0 + i * 3_000.0, 2.1f * i + rng.nextFloat()
                )
            )
        }
        // (#603) Friendly mining fleets working the belts with escorts.
        val rockAnchor = sys.asteroids.firstOrNull()?.pos
            ?: anchor + Vec3d(90_000.0, 0.0, 40_000.0)
        if (rockAnchor != null && rng.nextFloat() < 0.75f) {
            for (i in 0 until 2 + rng.nextInt(3)) {
                sys.trafficVessels.add(
                    vessel(
                        CivilianVesselRole.MINING_FLEET, i,
                        "سفينة تعدين صديقة #${i + 1}", "Friendly Miner #${i + 1}",
                        rockAnchor, 12_000.0 + i * 2_500.0, rng.nextFloat() * 6.28f
                    )
                )
            }
        }
        // (#604) System Authority vessels performing scans.
        for (i in 0 until 1 + (if (danger >= 3) 1 else 0)) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.SYSTEM_AUTHORITY, i,
                    "دورية سلطة ${sys.nameAr} #${i + 1}", "${sys.nameEn} Authority #${i + 1}",
                    anchor, 30_000.0, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#605) Rival bounty hunters chasing the same prey.
        if (sys.enemies.any { it.alive && it.isHostileToPlayer } && rng.nextFloat() < 0.5f) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.RIVAL_BOUNTY_HUNTER, 0,
                    "صائد جوائز منافس ${sys.nameAr}", "Rival Bounty Hunter ${sys.nameEn}",
                    anchor, 40_000.0, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#606) Military supply convoys in tight formation.
        if (danger >= 3 || sys.atBorderWarWith != null) {
            for (i in 0 until 3) {
                sys.trafficVessels.add(
                    vessel(
                        CivilianVesselRole.MILITARY_CONVOY, i,
                        "قافلة إمداد عسكرية #${i + 1}", "Military Supply Convoy #${i + 1}",
                        anchor, 26_000.0 + i * 900.0, 0.4f + i * 0.22f
                    )
                )
            }
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.MILITARY_ESCORT, 0,
                    "مركبة مرافقة الأسطول", "Fleet Escort Wing",
                    anchor, 26_000.0, 1.1f
                )
            )
        }
        // (#607) Maintenance shuttles welding station panels.
        for (i in 0 until 1 + rng.nextInt(2)) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.MAINTENANCE_SHUTTLE, i,
                    "مكوك صيانة #${i + 1}", "Maintenance Shuttle #${i + 1}",
                    anchor, 9_000.0 + i * 1_200.0, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#608) Science survey vessels studying anomalies.
        val anomaly = sys.anomalySites.firstOrNull()?.pos ?: sys.planets.firstOrNull()?.pos
        if (anomaly != null) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.SCIENCE_VESSEL, 0,
                    "سفينة مسح علمية", "Science Survey Vessel",
                    anomaly, 42_000.0, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#609) Fuel rats / rescue ships loitering near lanes.
        sys.trafficVessels.add(
            vessel(
                CivilianVesselRole.FUEL_RATTLER, 0,
                "سفينة نجدة ووقود", "Fuel Rat Rescue Ship",
                anchor, 48_000.0, rng.nextFloat() * 6.28f
            )
        )
        // (#610) Luxury cruisers orbiting gas giants / nebulae.
        val gas = sys.planets.firstOrNull { it.type == PlanetType.GAS_GIANT } ?: sys.planets.firstOrNull()
        if (gas != null && rng.nextFloat() < 0.6f) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.LUXURY_CRUISER, 0,
                    "سفينة سياحية فاخرة", "Luxury Cruise Liner",
                    gas.pos, gas.radiusMeters * 3.5, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#621) Fast smugglers that bolt when scanned.
        if (danger >= 2) {
            for (i in 0 until 1 + rng.nextInt(2)) {
                sys.trafficVessels.add(
                    vessel(
                        CivilianVesselRole.SMUGGLER, i,
                        "سفينة تهريب سريعة #${i + 1}", "Fast Smuggler #${i + 1}",
                        gate, 46_000.0, rng.nextFloat() * 6.28f
                    )
                )
            }
        }
        // (#620) Pirate decoys pretending to be rescue ships.
        if (rng.nextFloat() < 0.3f) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.PIRATE_DECOY, 0,
                    "سفينة إنقاذ مشبوهة", "Suspicious Rescue Ship",
                    anchor, 36_000.0, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#631) Gas harvesters skimming gas giants.
        if (gas != null) {
            sys.trafficVessels.add(
                vessel(
                    CivilianVesselRole.GAS_HARVESTER, 0,
                    "سفينة حصاد غاز", "Gas Harvester",
                    gas.pos, gas.radiusMeters * 1.6, rng.nextFloat() * 6.28f
                )
            )
        }
        // (#642) Unarmed racing skippers practising near moons.
        val moonAnchor = sys.planets.firstOrNull { it.moons.isNotEmpty() }?.moons?.firstOrNull()?.pos
        if (moonAnchor != null) {
            for (i in 0 until 2) {
                sys.trafficVessels.add(
                    vessel(
                        CivilianVesselRole.RACING_SKIPPER, i,
                        "مركبة سباق #${i + 1}", "Racing Skipper #${i + 1}",
                        moonAnchor, 7_500.0 + i * 1_400.0, rng.nextFloat() * 6.28f
                    )
                )
            }
        }
        // (#637) Ancient wandering drones still running their patrol.
        if (rng.nextFloat() < 0.35f) {
            sys.ghostContacts.add(
                GhostContact(
                    id = "ghost_${sys.id}_drone",
                    nameAr = "مركبة قديمة تائهة",
                    nameEn = "Ancient Wandering Drone",
                    pos = anchor + Vec3d(110_000.0, 4_000.0, -60_000.0),
                    ghostKind = "ANCIENT",
                    sensorTimeLeft = 26f
                )
            )
        }
        // (#628, #638) Stealth surveyors & alien scouts.
        if (danger >= 3 && rng.nextFloat() < 0.45f) {
            sys.ghostContacts.add(
                GhostContact(
                    id = "ghost_${sys.id}_stealth",
                    nameAr = "سفينة مسح خفية",
                    nameEn = "Stealth Surveyor",
                    pos = anchor + Vec3d(-80_000.0, -2_000.0, 70_000.0),
                    ghostKind = "STEALTH",
                    sensorTimeLeft = 14f
                )
            )
        }
        if (rng.nextFloat() < 0.28f) {
            sys.ghostContacts.add(
                GhostContact(
                    id = "ghost_${sys.id}_alien",
                    nameAr = "كشّاف فضائي غريب",
                    nameEn = "Alien Scout",
                    pos = gate + Vec3d(24_000.0, 1_200.0, 12_000.0),
                    ghostKind = "ALIEN",
                    sensorTimeLeft = 18f
                )
            )
        }
        // (#627) Recurring named rival captains with grudges.
        val titles = listOf(
            Triple("الصقر الأحمر", "Red Falcon", "قرصان مخضرم"),
            Triple("أرملة النيازك", "Meteor Widow", "قائدة سرب"),
            Triple("جزار أوران", "Butcher of Oran", "زعيم عشيرة")
        )
        for ((i, t) in titles.withIndex()) {
            sys.rivalCaptains.add(
                RivalCaptain(
                    id = "rival_${sys.id}_$i",
                    nameAr = t.first,
                    nameEn = t.second,
                    titleAr = t.third,
                    titleEn = "Veteran Raider",
                    grudgeLevel = 1 + rng.nextInt(3),
                    bountyOnPlayer = 400 * (i + 1)
                )
            )
        }
        // (#646) Skill profile scales with danger — tactics, not just HP.
        sys.aiSkill = AiSkillProfile(
            systemDanger = danger,
            aimAccuracyPct = (38 + danger * 10).coerceAtMost(92),
            manoeuvreSkillPct = (30 + danger * 12).coerceAtMost(95),
            focusFirePct = (20 + danger * 12).coerceAtMost(88),
            reactionSeconds = (1.6f - danger * 0.22f).coerceAtLeast(0.28f),
            bossEscalationPct = (10 + danger * 5).coerceAtMost(45)
        )
        // (#633) Sector war celebration lighting.
        sys.sectorWarWinner = sys.atBorderWarWith?.let { sys.controllingFaction }
        sys.fleetCelebrationActive = sys.atBorderWarWith == null && rng.nextFloat() < 0.12f
        sys.orbitalLaneDayHour = (rng.nextFloat() * 24f)
        sys.gateQueueSize = rng.nextInt(4)
    }

    fun populateSection12Stations(sys: StarSystem, rng: Random) {
        for ((si, st) in sys.stations.withIndex()) {
            // (#551, #556, #557, #560, #561) Architecture drives spin, mail slot and interiors.
            st.architecture = when (st.specialization) {
                StationSpecialization.MINING_OUTPOST -> if (si % 2 == 0) StationArchitecture.ASTEROID else StationArchitecture.CYLINDER
                StationSpecialization.EXTRACTION -> StationArchitecture.CLOUD_CITY
                StationSpecialization.HIGH_TECH -> StationArchitecture.CORIOLIS
                StationSpecialization.MILITARY -> StationArchitecture.PENAL
                StationSpecialization.INDUSTRIAL -> StationArchitecture.SHIPYARD
                StationSpecialization.TOURISM -> StationArchitecture.RESORT
                StationSpecialization.AGRICULTURAL -> StationArchitecture.CYLINDER
            }
            if (sys.index == 0) st.architecture = StationArchitecture.CORIOLIS
            st.spinRpm = st.architecture.spinRpm
            st.hasMailSlot = st.architecture.hasMailSlot
            st.hasConcourse = true
            st.hasObservationDeck = true
            st.casinoAvailable = st.architecture == StationArchitecture.RESORT
            // (#552, #576, #589) Landing pads with entry/exit light corridors.
            val padCount = 6 + rng.nextInt(8)
            val pads = mutableListOf<LandingPad>()
            for (pi in 1..padCount) {
                pads.add(
                    LandingPad(
                        index = pi,
                        nameAr = "منصة هبوط #${pi.toString().padStart(2, '0')}",
                        nameEn = "Landing Pad #${pi.toString().padStart(2, '0')}",
                        isEntryCorridor = pi % 2 == 1,
                        occupied = rng.nextFloat() < 0.35f
                    )
                )
            }
            sys.stationPads[st.id] = pads
            // (#599) Population & lit windows track the system economy.
            val pop = (18 + rng.nextInt(420)) * (if (st.techTier >= 3) 3 else 1)
            sys.stationPopulations.add(
                StationPopulationState(
                    stationId = st.id,
                    populationThousands = pop,
                    litWindowsPct = (45 + rng.nextInt(55)).coerceAtMost(100),
                    boomFactorPct = when (sys.econState) {
                        SystemEconState.BOOM -> 25
                        SystemEconState.LOCKDOWN -> -30
                        else -> 0
                    }
                )
            )
            // (#570) Approach corridor beacons pulsing toward the mail slot.
            for (bi in 0 until 5) {
                val frac = (bi + 1) / 5.0
                sys.approachBeacons.add(
                    ApproachBeacon(
                        id = "beacon_${st.id}_$bi",
                        stationId = st.id,
                        pos = st.pos + Vec3d(0.0, 0.0, (1.0 - frac) * st.radiusMeters * 9.0),
                        pulsePhase = bi * 0.7f,
                        rangeIndex = bi
                    )
                )
            }
            // (#571) Defence towers track and fire on hostiles.
            val towers = if (st.specialization == StationSpecialization.MILITARY || sys.dangerLevel >= 4) 4 else 1 + rng.nextInt(2)
            for (ti in 0 until towers) {
                val ang = ti * 2.0 * Math.PI / towers.coerceAtLeast(1)
                sys.defenceTowers.add(
                    DefenceTower(
                        id = "tower_${st.id}_$ti",
                        stationId = st.id,
                        pos = st.pos + Vec3d(
                            Math.cos(ang) * st.radiusMeters * 0.9,
                            st.radiusMeters * 0.35,
                            Math.sin(ang) * st.radiusMeters * 0.9
                        )
                    )
                )
            }
            // (#572) Cargo arms shuttling between station wings.
            for (ci in 0 until 2 + rng.nextInt(3)) {
                sys.cargoArms.add(
                    CargoArm(
                        id = "arm_${st.id}_$ci",
                        pos = st.pos + Vec3d(st.radiusMeters * (0.5 + ci * 0.3), 0.0, 0.0),
                        stationId = st.id,
                        travelFraction = rng.nextFloat(),
                        direction = if (rng.nextBoolean()) 1 else -1,
                        spanMeters = 600.0 + rng.nextDouble() * 900.0
                    )
                )
            }
            // (#573) Occasional emergencies requiring evacuation.
            if (rng.nextFloat() < 0.3f) {
                val kinds = listOf(
                    Triple("حريق في وحدة الدعم الحيوي", "Fire in the life-support module", 2),
                    Triple("تسرب وقود في الحظيرة", "Fuel leak in the hangar", 1),
                    Triple("انهيار حاجز الحرارة في المحرك", "Reactor thermal barrier collapse", 3)
                )
                val k = kinds.random(rng)
                sys.emergencies.add(
                    StationEmergency(
                        stationId = st.id,
                        nameAr = st.nameAr,
                        nameEn = st.nameEn,
                        kindAr = k.first,
                        kindEn = k.second,
                        crewTrapped = 4 + rng.nextInt(18),
                        heatLevelPct = 70f + rng.nextFloat() * 28f
                    )
                )
            }
            // (#580, #587) Solar mirror wings & periodic lamp maintenance.
            if (st.specialization == StationSpecialization.AGRICULTURAL || rng.nextFloat() < 0.4f) {
                for (wi in 0 until 2 + rng.nextInt(3)) {
                    sys.solarMirrorWings.add(
                        SolarMirrorWing(
                            id = "mirror_${st.id}_$wi",
                            stationId = st.id,
                            pos = st.pos + Vec3d(st.radiusMeters * (1.6 + wi * 0.5), st.radiusMeters * 0.2, 0.0),
                            spanMeters = 3_000.0 + rng.nextDouble() * 9_000.0,
                            alignmentPct = 55f + rng.nextFloat() * 45f,
                            lampsLit = rng.nextFloat() < 0.75f,
                            weldingGlintPct = rng.nextFloat() * 100f
                        )
                    )
                }
            }
            // (#591) Subspace relays on developed stations.
            if (st.techTier >= 3) {
                sys.subspaceRelays.add(
                    SubspaceRelay(
                        id = "relay_${st.id}",
                        pos = st.pos + Vec3d(0.0, st.radiusMeters * 2.2, 0.0),
                        signalStrengthPct = 60f + rng.nextFloat() * 40f,
                        systemsLinked = 3 + rng.nextInt(6)
                    )
                )
            }
            // (#569) Floating fast-refuel depots.
            if (st.specialization == StationSpecialization.EXTRACTION || rng.nextFloat() < 0.3f) {
                sys.fuelDepots.add(
                    FuelDepot(
                        id = "depot_${st.id}",
                        nameAr = "مستودع الوقود العائم ${st.nameAr}",
                        nameEn = "Floating Fuel Depot ${st.nameEn}",
                        pos = st.pos + Vec3d(0.0, st.radiusMeters * 1.4, 0.0),
                        fuelStockTons = 4_000 + rng.nextInt(16_000),
                        busyShips = rng.nextInt(6)
                    )
                )
            }
            // (#588, #595) Derelict hulks with restartable generators.
            if (rng.nextFloat() < 0.22f) {
                val split = rng.nextBoolean()
                sys.graveyards.add(
                    GraveyardSite(
                        id = "grave_${st.id}",
                        nameAr = if (split) "حطام محطة منقسمة ${st.nameAr}" else "مقبرة سفن حربية قرب ${st.nameAr}",
                        nameEn = if (split) "Split Derelict ${st.nameEn}" else "Capital Ship Graveyard near ${st.nameEn}",
                        pos = st.pos + Vec3d(st.radiusMeters * 2.4, 0.0, st.radiusMeters * 1.2),
                        radiusMeters = st.radiusMeters * 1.5,
                        wreckCount = 3 + rng.nextInt(9),
                        isSplitStation = split,
                        emergencyLightsOn = true
                    )
                )
                sys.derelictGenerators.add(
                    DerelictGenerator(
                        id = "gen_${st.id}",
                        stationId = st.id,
                        pos = st.pos + Vec3d(0.0, -st.radiusMeters * 0.6, 0.0),
                        fuelCellsNeeded = 3
                    )
                )
            }
        }

        // (#558, #593) Frontier station construction projects with part convoys.
        if (sys.index > 0 && rng.nextFloat() < 0.45f) {
            sys.constructionProjects.add(
                StationConstructionProject(
                    id = "proj_${sys.id}",
                    systemSeed = sys.seed,
                    nameAr = "محطة ${sys.nameAr} الجديدة",
                    nameEn = "New ${sys.nameEn} Station",
                    stage = rng.nextInt(3),
                    progressPct = rng.nextFloat() * 60f,
                    convoyShips = 1 + rng.nextInt(4)
                )
            )
        }

        // (#559, #560, #561, #580) Megastructures anchored to planets.
        for (p in sys.planets) {
            val kind = when {
                p.type == PlanetType.GAS_GIANT && rng.nextFloat() < 0.5f -> MegastructureKind.HABITAT_BIODOME
                p.type == PlanetType.TERRAN && rng.nextFloat() < 0.55f -> MegastructureKind.SPACE_ELEVATOR
                p.type == PlanetType.ICE && rng.nextFloat() < 0.35f -> MegastructureKind.SOLAR_MIRROR_FARM
                p.hasRings && rng.nextFloat() < 0.4f -> MegastructureKind.ORBITAL_RING
                else -> null
            } ?: continue
            val alt = when (kind) {
                MegastructureKind.SPACE_ELEVATOR -> 35_786_000.0
                MegastructureKind.ORBITAL_RING -> p.radiusMeters * 1.36 + 900_000.0
                MegastructureKind.SOLAR_MIRROR_FARM -> p.radiusMeters * 1.9
                else -> p.radiusMeters * 1.22
            }
            val nameAr = when (kind) {
                MegastructureKind.SPACE_ELEVATOR -> "مصعد ${p.nameAr} المداري"
                MegastructureKind.ORBITAL_RING -> "الحلقة المدارية حول ${p.nameAr}"
                MegastructureKind.SOLAR_MIRROR_FARM -> "مزرعة المرايا الشمسية عند ${p.nameAr}"
                else -> "القبة الحيوية الزجاجية عند ${p.nameAr}"
            }
            val nameEn = when (kind) {
                MegastructureKind.SPACE_ELEVATOR -> "${p.nameEn} Orbital Elevator"
                MegastructureKind.ORBITAL_RING -> "Orbital Ring of ${p.nameEn}"
                MegastructureKind.SOLAR_MIRROR_FARM -> "Solar Mirror Farm at ${p.nameEn}"
                else -> "Glass Biodome at ${p.nameEn}"
            }
            sys.megastructures.add(
                Megastructure(
                    id = "mega_${p.id}_${kind.name}",
                    kind = kind,
                    nameAr = nameAr,
                    nameEn = nameEn,
                    anchorId = p.id,
                    pos = p.pos + Vec3d(alt, 0.0, 0.0),
                    radiusMeters = when (kind) {
                        MegastructureKind.ORBITAL_RING -> p.radiusMeters * 1.36 + 900_000.0
                        MegastructureKind.SPACE_ELEVATOR -> 120_000.0
                        else -> 180_000.0
                    },
                    altitudeMeters = alt,
                    populationMillions = 2 + rng.nextInt(340)
                )
            )
        }
        // (#561) Rare legendary Ringworld.
        if (sys.index == 0 || rng.nextFloat() < 0.12f) {
            sys.megastructures.add(
                Megastructure(
                    id = "ringworld_${sys.id}",
                    kind = MegastructureKind.RINGWORLD,
                    nameAr = "العالم الحلقي الأسطوري في ${sys.nameAr}",
                    nameEn = "Legendary Ringworld of ${sys.nameEn}",
                    anchorId = sys.id,
                    pos = Vec3d(AstronomicalUnits.AU_METERS * 1.1, 0.0, 0.0),
                    radiusMeters = AstronomicalUnits.AU_METERS * 0.98,
                    altitudeMeters = AstronomicalUnits.AU_METERS * 0.35,
                    populationMillions = 4_200 + rng.nextInt(9_000)
                )
            )
        }
        // (#583) Intra-system accelerator rings.
        repeat(1 + rng.nextInt(2)) { hi ->
            sys.hyperlaneRings.add(
                HyperlaneRing(
                    id = "hyper_${sys.id}_$hi",
                    nameAr = "حلقة تسريع فضائي #${hi + 1}",
                    nameEn = "Accelerator Ring #${hi + 1}",
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0
                    ),
                    targetPos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0
                    ),
                    boostSpeedMps = 24_000.0 + rng.nextDouble() * 40_000.0
                )
            )
        }
        // (#563, #567, #581, #582, #585, #590, #592) Specialised outliers.
        sys.radioArrays.add(
            RadioDishArray(
                id = "array_${sys.id}",
                nameAr = "مصفوفة ${sys.nameAr} الراديوية العملاقة",
                nameEn = "Giant Radio Array of ${sys.nameEn}",
                pos = Vec3d(AstronomicalUnits.AU_METERS * (2.2 + rng.nextDouble()), 0.0, AstronomicalUnits.AU_METERS * 0.6),
                dishCount = 24 + rng.nextInt(60),
                armLengthMeters = 4_000.0 + rng.nextDouble() * 12_000.0
            )
        )
        sys.orbitalShipyards.add(
            OrbitalShipyard(
                id = "yard_${sys.id}",
                nameAr = "حوض بناء السفن المداري ${sys.nameAr}",
                nameEn = "Orbital Shipyard of ${sys.nameEn}",
                pos = sys.stations.firstOrNull()?.pos?.plus(Vec3d(0.0, 60_000.0, 0.0)) ?: Vec3d(0.0, 60_000.0, 0.0),
                slipways = 2 + rng.nextInt(5),
                hullUnderConstruction = ShipHullType.entries.filter { it.price > 0 }.randomOrNull(rng),
                buildProgressPct = rng.nextFloat() * 100f
            )
        )
        if (sys.dangerLevel >= 3) {
            sys.penalColonies.add(
                PenalColony(
                    id = "penal_${sys.id}",
                    nameAr = "سجن ${sys.nameAr} الفضائي عالي الحراسة",
                    nameEn = "High-Security Penal Colony of ${sys.nameEn}",
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.3,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0
                    ),
                    minefieldRadiusMeters = 18_000.0,
                    patrolCount = 3 + rng.nextInt(6),
                    prisonersHeld = 12 + rng.nextInt(90),
                    securityLevel = 3 + rng.nextInt(3)
                )
            )
            sys.bioHazardLabs.add(
                BioHazardLab(
                    id = "bio_${sys.id}",
                    nameAr = "مختبر الحجر البيولوجي في ${sys.nameAr}",
                    nameEn = "Biohazard Quarantine Lab of ${sys.nameEn}",
                    pos = Vec3d(AstronomicalUnits.AU_METERS * 4.6, 0.0, AstronomicalUnits.AU_METERS * 1.4),
                    containmentPct = 88f + rng.nextFloat() * 11f,
                    hazardLevel = 4 + rng.nextInt(2)
                )
            )
            sys.vonNeumannFoundries.add(
                VonNeumannFoundry(
                    id = "vonn_${sys.id}",
                    nameAr = "مصنع فون نويمان ذاتي التكرار",
                    nameEn = "Self-Replicating Von Neumann Foundry",
                    pos = sys.asteroids.firstOrNull()?.pos?.plus(Vec3d(0.0, 40_000.0, 0.0)) ?: Vec3d(0.0, 40_000.0, 0.0),
                    dronesActive = 8 + rng.nextInt(40),
                    partsStockpile = rng.nextInt(200)
                )
            )
            sys.gasTankFarms.add(
                GasTankFarm(
                    id = "tanks_${sys.id}",
                    nameAr = "مستودع خزانات الغاز الكروية",
                    nameEn = "Spherical Gas Tank Farm",
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.0
                    ),
                    tankCount = 4 + rng.nextInt(8)
                )
            )
        }
        if (sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR) {
            // (#563) Research stations above the glowing polar jets.
            sys.containmentFacilities.add(
                ContainmentFacility(
                    id = "polar_${sys.id}",
                    nameAr = "محطة البحث القطبية فوق ${sys.nameAr}",
                    nameEn = "Polar Research Station above ${sys.nameEn}",
                    pos = Vec3d(0.0, sys.sunRadiusMeters * 4.4, 0.0),
                    isAntimatter = false,
                    outputPct = 100f,
                    dangerLevel = 5
                )
            )
            // (#590) Glowing antimatter containment plants.
            sys.containmentFacilities.add(
                ContainmentFacility(
                    id = "antimatter_${sys.id}",
                    nameAr = "منشأة احتواء المادة المضادة",
                    nameEn = "Antimatter Containment Facility",
                    pos = Vec3d(sys.sunRadiusMeters * 6.0, 0.0, 0.0),
                    isAntimatter = true,
                    outputPct = 92f + rng.nextFloat() * 8f,
                    dangerLevel = 5
                )
            )
        }
        // (#582) Planet-scale dead megaliths.
        if (rng.nextFloat() < 0.18f) {
            sys.megastructures.add(
                Megastructure(
                    id = "megalith_${sys.id}",
                    kind = MegastructureKind.CATHEDRAL_HULK,
                    nameAr = "بناء أثري ميت بمقياس كوكبي",
                    nameEn = "Planet-Scale Dead Megalith",
                    anchorId = sys.id,
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 4.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.4,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 4.0
                    ),
                    radiusMeters = 460_000.0,
                    built = false,
                    populationMillions = 0
                )
            )
        }
        // (#568) Hollow asteroid settlements with carved maw doors.
        for (ast in sys.asteroids.take(6)) {
            if (ast.radiusMeters < 150.0) continue
            if (rng.nextFloat() > 0.35f) continue
            sys.asteroidSettlements.add(
                AsteroidSettlement(
                    id = "settle_${ast.id}",
                    nameAr = "مستوطنة ${ast.id} الكويكبية",
                    nameEn = "Asteroid Settlement ${ast.id}",
                    asteroidId = ast.id,
                    pos = ast.pos,
                    populationThousands = 2 + rng.nextInt(60),
                    mawRadiusMeters = ast.radiusMeters * 0.32
                )
            )
        }
        // (#596) Magnetic flexible docking wings for capital ships.
        sys.stations.firstOrNull()?.let { st ->
            sys.magneticDockWings.add(
                MagneticDockWing(
                    id = "magdock_${st.id}",
                    pos = st.pos + Vec3d(0.0, -st.radiusMeters * 1.1, 0.0),
                    berths = 4 + rng.nextInt(8),
                    maxHullTonnage = 1_800.0
                )
            )
            // (#598) Skill-racing course around the station rings.
            sys.raceCourses.add(
                StationRaceCourse(
                    id = "race_${st.id}",
                    nameAr = "سباق الحلقات حول ${st.nameAr}",
                    nameEn = "Ring Sprint around ${st.nameEn}",
                    stationId = st.id,
                    gateCount = 8
                )
            )
        }
        // (#584) Fortified pirate bases hidden behind dark moons.
        if (sys.dangerLevel >= 2 && rng.nextFloat() < 0.5f) {
            val hideOut = sys.planets.firstOrNull { p -> p.moons.any { it.type == PlanetType.ICE } }
                ?.moons?.firstOrNull()
            val anchor = hideOut?.pos
                ?: sys.stations.firstOrNull()?.pos?.plus(Vec3d(220_000.0, 0.0, 60_000.0))
                ?: Vec3d(220_000.0, 0.0, 0.0)
            sys.megastructures.add(
                Megastructure(
                    id = "pirate_base_${sys.id}",
                    kind = MegastructureKind.PIRATE_STRONGHOLD,
                    nameAr = "قاعدة قراصنة محصنة",
                    nameEn = "Fortified Pirate Base",
                    anchorId = sys.id,
                    pos = anchor + Vec3d(90_000.0, 0.0, 0.0),
                    radiusMeters = 14_000.0,
                    populationMillions = 0,
                    built = true
                )
            )
        }
    }

    // =========================================================================
    // Section 11 (#501-#550): Scientific Research, Survey & Astronomy
    // =========================================================================
    val CONSTELLATION_NAMES: List<Triple<String, String, String>> = listOf(
        Triple("الجبار العظيم", "The Great Hunter", "Al-Jabbar"),
        Triple("الثريا السبعة", "The Seven Sisters", "Al-Thurayya"),
        Triple("الدب الأكبر", "Great Bear", "Ursa Major"),
        Triple("سديم الجبار", "Orion Nebula", "M42"),
        Triple("الأخوات الغزال", "The Gazelle Sisters", "Al-Ghazal"),
        Triple("مرزم النسر", "Eagle's Mark", "Al-Mirzam"),
        Triple("نجم البحر", "Star of the Sea", "Al-Najm"),
        Triple("الفرس المجنح", "The Winged Horse", "Al-Faras")
    )

    fun populateSection11Science(sys: StarSystem, rng: Random) {
        // (#515) Stellar metallicity — old halo systems are metal-poor.
        sys.metallicity = (0.004f + rng.nextFloat() * 0.045f).coerceIn(0.001f, 0.06f)
        if (sys.ageBillionYears > 8.0) sys.metallicity *= 0.55f
        if (sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.PULSAR) sys.metallicity *= 1.35f

        // (#540) Habitable zone derived from stellar luminosity.
        val luv = sys.luminositySolar.coerceIn(0.02, 40.0)
        sys.habitableZoneInnerAu = Math.sqrt(luv / 1.10)
        sys.habitableZoneOuterAu = Math.sqrt(luv / 0.53)

        // (#524, #550) Constellations as seen from this galactic coordinate.
        val baseAz = ((sys.galPosLy.z % 360.0) + 360.0) % 360.0
        val constellationStart = ((sys.index % CONSTELLATION_NAMES.size) * 3 + CONSTELLATION_NAMES.size) % CONSTELLATION_NAMES.size
        for (i in 0 until 4) {
            val cn = CONSTELLATION_NAMES[(constellationStart + i) % CONSTELLATION_NAMES.size]
            sys.constellations.add(
                ConstellationView(
                    id = "con_${sys.id}_$i",
                    nameAr = cn.first,
                    nameEn = cn.second,
                    starCount = 5 + rng.nextInt(12),
                    brightestStar = cn.third,
                    visibilityAzimuthDeg = ((baseAz + i * 41.0) % 360.0).toFloat(),
                    visibilityAltDeg = 14f + rng.nextFloat() * 66f
                )
            )
        }

        // (#506, #514, #527, #531) Deep-space signals & spacetime anomalies.
        val signalKinds = listOf(
            ScienceSignalKind.GRAVITATIONAL_WAVE,
            ScienceSignalKind.XENO_TRANSMISSION,
            ScienceSignalKind.RADIO_ECHO,
            ScienceSignalKind.SPACETIME_ANOMALY
        )
        repeat(1 + rng.nextInt(3)) { si ->
            val kind = signalKinds.random(rng)
            val band = when (kind) {
                ScienceSignalKind.GRAVITATIONAL_WAVE -> RadioBand.MICROWAVE
                ScienceSignalKind.XENO_TRANSMISSION -> RadioBand.RADIO_XENO
                ScienceSignalKind.RADIO_ECHO -> RadioBand.UHF
                else -> RadioBand.INFRARED
            }
            sys.anomalySites.add(
                ScienceSignal(
                    id = "sig_${sys.id}_$si",
                    kind = kind,
                    nameAr = "إشارة ${kind.nameAr} #${si + 1}",
                    nameEn = "${kind.nameEn} #${si + 1}",
                    band = band,
                    freqHz = band.baseFreqHz * (0.85f + rng.nextFloat() * 0.3f),
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 5.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.6,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 5.0
                    ),
                    strengthPct = 30f + rng.nextFloat() * 70f
                )
            )
        }
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR || sys.starKind == StarKind.BLACK_HOLE) {
            sys.gravitationalWaveCount = 1 + rng.nextInt(4)
        }

        // (#533) Derelict observatory hulks carrying lost scientific archives.
        if (rng.nextFloat() < 0.45f) {
            val legacyNames = listOf(
                "مرصد هابل القديم" to "Derelict Hubble Array",
                "مرصد كيبلر المحطم" to "Wrecked Kepler Platform",
                "منظومة تيس الراديوية" to "TESS Radio Array",
                "مصفوفة غايا البائدة" to "Lost Gaia Interferometer"
            )
            val ln = legacyNames.random(rng)
            val tgt = sys.planets.randomOrNull(rng)
            sys.observatoryArchives.add(
                ObservatoryArchive(
                    id = "obs_${sys.id}",
                    nameAr = ln.first,
                    nameEn = ln.second,
                    pos = Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.25,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0
                    ),
                    lostDataPct = 45 + rng.nextInt(55),
                    rewardCredits = 2_400 + rng.nextInt(3_600),
                    targetBodyAr = tgt?.nameAr ?: "جرم مجهول",
                    targetBodyEn = tgt?.nameEn ?: "Unknown Body"
                )
            )
        }

        // (#504, #505, #511, #513, #520, #535, #544, #546) Science profile for every body.
        for (p in sys.planets) {
            val distAu = p.orbitRadiusMeters / AstronomicalUnits.AU_METERS
            val inHz = distAu in sys.habitableZoneInnerAu..sys.habitableZoneOuterAu
            val radiusEarths = (p.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).toFloat()
            val gravity = p.surfaceGravityG()
            val tempFactor = if (inHz) 0.85f + rng.nextFloat() * 0.15f else 0.30f + rng.nextFloat() * 0.30f
            val esi = AstroScience.earthSimilarityIndex(radiusEarths, gravity, p.pressureAtm, inHz, tempFactor)
            val dayHours = (6f + rng.nextFloat() * 60f)
            val yearDays = AstroScience.orbitalPeriodDays(distAu, sys.massSolar)
            val profile = BodyScienceProfile(
                bodyId = p.id,
                isMoon = false,
                nitrogenPct = if (p.type == PlanetType.DESERT) 2f else 55f + rng.nextFloat() * 30f,
                oxygenPct = if (p.type == PlanetType.TERRAN || p.type == PlanetType.OCEAN) 18f + rng.nextFloat() * 8f else rng.nextFloat() * 2f,
                methanePct = if (p.type == PlanetType.GAS_GIANT || p.type == PlanetType.ICE) 1f + rng.nextFloat() * 6f else rng.nextFloat() * 0.6f,
                co2Pct = if (p.type == PlanetType.VOLCANIC || p.type == PlanetType.DESERT) 60f + rng.nextFloat() * 35f else rng.nextFloat() * 4f,
                earthSimilarityIndex = esi,
                hasMicrobialLife = inHz && rng.nextFloat() < 0.35f,
                hasCloudMicrobes = p.type == PlanetType.GAS_GIANT && rng.nextFloat() < 0.22f,
                hasFungalForests = p.type == PlanetType.TERRAN && rng.nextFloat() < 0.28f,
                hasBioReefs = p.type == PlanetType.OCEAN && rng.nextFloat() < 0.4f,
                metallicity = sys.metallicity * (0.8f + rng.nextFloat() * 0.4f),
                magneticFieldGauss = 0.05f + rng.nextFloat() * 1.6f,
                magneticPoleOffsetDeg = 3f + rng.nextFloat() * 22f,
                escapeVelocityMps = AstroScience.escapeVelocity(gravity, radiusEarths),
                equatorialSpinMps = AstroScience.equatorialSpin(radiusEarths, dayHours),
                surfacePressureAtm = p.pressureAtm,
                dayLengthHours = dayHours,
                yearLengthDays = yearDays.toFloat(),
                windSpeedMps = if (p.type == PlanetType.GAS_GIANT) 180f + rng.nextFloat() * 1_300f else rng.nextFloat() * 120f,
                pressureAtAltitude = String.format(
                    "0 km: %.2f atm · 10 km: %.2f atm · 30 km: %.2f atm",
                    p.pressureAtm,
                    p.pressureAtm * 0.32f,
                    p.pressureAtm * 0.04f
                ),
                inHabitableZone = inHz,
                hasGravitationalAnomaly = rng.nextFloat() < 0.16f,
                hasWobbleDetected = p.moons.isEmpty() && rng.nextFloat() < 0.20f,
                ringWaterPct = if (p.hasRings && p.type == PlanetType.ICE) 40f + rng.nextFloat() * 40f else 0f,
                ringIronPct = if (p.hasRings) 15f + rng.nextFloat() * 45f else 0f,
                ringCrystalPct = if (p.hasRings) rng.nextFloat() * 30f else 0f
            )
            sys.bodyScienceProfiles[p.id] = profile
            // (#519) Orrery entry with the real orbital period.
            sys.orreryBodies.add(
                OrreryBody(
                    bodyId = p.id,
                    nameAr = p.nameAr,
                    nameEn = p.nameEn,
                    auFromStar = distAu,
                    radiusEarths = radiusEarths.toDouble(),
                    orbitalPeriodDays = yearDays,
                    phaseRad = p.orbitAngle,
                    color = p.colorA
                )
            )
            for (m in p.moons) {
                val mRadiusEarths = (m.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).toFloat()
                val mGravity = (m.radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).toFloat() * 0.55f
                sys.bodyScienceProfiles[m.id] = BodyScienceProfile(
                    bodyId = m.id,
                    isMoon = true,
                    nitrogenPct = 12f + rng.nextFloat() * 20f,
                    oxygenPct = rng.nextFloat() * 3f,
                    methanePct = if (m.type == PlanetType.ICE) 5f + rng.nextFloat() * 20f else rng.nextFloat(),
                    co2Pct = rng.nextFloat() * 12f,
                    earthSimilarityIndex = AstroScience.earthSimilarityIndex(mRadiusEarths, mGravity, 0.0001f, false, 0.25f + rng.nextFloat() * 0.2f),
                    metallicity = sys.metallicity,
                    magneticFieldGauss = rng.nextFloat() * 0.2f,
                    magneticPoleOffsetDeg = rng.nextFloat() * 30f,
                    escapeVelocityMps = AstroScience.escapeVelocity(mGravity, mRadiusEarths),
                    equatorialSpinMps = AstroScience.equatorialSpin(mRadiusEarths, 12f + rng.nextFloat() * 80f),
                    surfacePressureAtm = 0.0001f,
                    dayLengthHours = 12f + rng.nextFloat() * 80f,
                    yearLengthDays = AstroScience.orbitalPeriodDays(m.orbitRadiusFromParentMeters / AstronomicalUnits.AU_METERS, sys.massSolar).toFloat(),
                    windSpeedMps = 0f,
                    pressureAtAltitude = "0 km: ~0 atm (exosphere)",
                    inHabitableZone = false,
                    hasWobbleDetected = rng.nextFloat() < 0.1f
                )
                sys.orreryBodies.add(
                    OrreryBody(
                        bodyId = m.id,
                        nameAr = m.nameAr,
                        nameEn = m.nameEn,
                        auFromStar = (m.orbitRadiusFromParentMeters / AstronomicalUnits.AU_METERS) + distAu,
                        radiusEarths = mRadiusEarths.toDouble(),
                        orbitalPeriodDays = m.orbitRadiusFromParentMeters / 1_000_000.0,
                        phaseRad = m.orbitAngle,
                        isMoon = true,
                        parentId = p.id,
                        color = m.colorA
                    )
                )
            }
        }
    }

    // =========================================================================
    // Section 10 (#451-#500): Advanced Mining & Resource Extraction
    // =========================================================================
    val MINING_ONLY_RESOURCES: List<ResourceType> = listOf(
        ResourceType.PLATINUM, ResourceType.PAINITE, ResourceType.OPAL, ResourceType.LOW_TEMP_DIAMOND,
        ResourceType.OSMIUM, ResourceType.PALLADIUM, ResourceType.BERTRANDITE, ResourceType.MONAZITE,
        ResourceType.HELIUM3, ResourceType.DEUTERIUM, ResourceType.TRITIUM, ResourceType.METHANE_CLATHRATE,
        ResourceType.NEUTRONIUM, ResourceType.WAR_SALVAGE
    )

    fun populateSection10Mining(sys: StarSystem, rng: Random) {
        // (#464, #465) Belt density tier — richer sites also attract far deadlier pirates.
        sys.extractionSiteTier = when {
            sys.index == 0 -> ExtractionSiteTier.LOW
            sys.dangerLevel >= 5 -> ExtractionSiteTier.HAZARDOUS
            sys.dangerLevel >= 3 -> ExtractionSiteTier.HIGH
            else -> ExtractionSiteTier.LOW
        }
        sys.asteroids.clear()
        val tier = sys.extractionSiteTier
        val fieldCount = (22 * tier.yieldMult).toInt() + rng.nextInt(10)
        // (#481) Mining-only commodities are distributed through the belt.
        val beltResource = MINING_ONLY_RESOURCES.random(rng)
        val secondary = MINING_ONLY_RESOURCES.random(rng)
        val beltCenter = Vec3d(
            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.4,
            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.35,
            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 2.4
        )
        for (i in 0 until fieldCount) {
            val cls = when (rng.nextInt(10)) {
                0, 1 -> AsteroidClass.ICY
                2, 3, 4 -> AsteroidClass.ROCKY
                5, 6, 7 -> AsteroidClass.METALLIC
                else -> AsteroidClass.CRYSTALLINE
            }
            val radius = 45.0 + rng.nextDouble() * 210.0 * tier.yieldMult
            val ore = when {
                rng.nextFloat() < 0.16f -> secondary
                rng.nextFloat() < 0.50f -> beltResource
                else -> listOf(
                    ResourceType.IRON, ResourceType.TITANIUM, ResourceType.SILVER, ResourceType.GOLD,
                    ResourceType.GEMSTONES, ResourceType.RARE_METALS, ResourceType.PLATINUM
                ).random(rng)
            }
            val id = "ast10_${sys.id}_$i"
            val hp = (radius * cls.hardnessMult * 2.4).toFloat().coerceAtLeast(40f)
            sys.asteroids.add(
                Asteroid(
                    id = id,
                    pos = beltCenter + Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 1.15,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.10,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 1.15
                    ),
                    radiusMeters = radius,
                    variant = rng.nextInt(9),
                    oreType = ore,
                    hp = hp,
                    maxHp = hp,
                    // (#467) High-detail asteroids spin irregularly and fast.
                    rotAxis = Vec3(
                        (rng.nextFloat() - 0.5f).coerceAtLeast(0.05f),
                        (rng.nextFloat() - 0.5f),
                        (rng.nextFloat() - 0.5f)
                    ).normalized(),
                    rotSpeed = 0.04f + rng.nextFloat() * 0.30f,
                    rotAngle = rng.nextFloat() * 6.28f
                )
            )
            sys.extractionClassByAsteroid[id] = cls
            // (#451, #463, #471, #477, #480, #493) Interior composition model.
            sys.asteroidInteriors[id] = AsteroidInterior(
                asteroidId = id,
                coreResource = ore,
                corePurityPct = 35 + rng.nextInt(65),
                hasDiamondCore = radius > 180.0 && rng.nextFloat() < 0.22f,
                hasGasPocket = rng.nextFloat() < 0.18f,
                hasIronCore = rng.nextFloat() < 0.14f,
                hasLatentOrganism = rng.nextFloat() < 0.08f,
                surfaceDeposits = 2 + rng.nextInt(4)
            )
            // (#452, #482) Buried pockets ready for displacement missiles.
            repeat(1 + rng.nextInt(2)) { pi ->
                sys.subsurfacePockets.add(
                    SubsurfacePocket(
                        id = "pocket_${id}_$pi",
                        asteroidId = id,
                        resource = MINING_ONLY_RESOURCES.random(rng),
                        amount = 2 + rng.nextInt(6),
                        offsetDir = Vec3d(
                            rng.nextDouble() - 0.5,
                            rng.nextDouble() - 0.5,
                            rng.nextDouble() - 0.5
                        ).normalized(),
                        depthMeters = 60.0 + rng.nextDouble() * 140.0,
                        requireMs = 0.9f + rng.nextFloat() * 0.9f
                    )
                )
            }
        }

        // (#458) Gas giant harvesting pockets.
        for (p in sys.planets) {
            if (p.type == PlanetType.GAS_GIANT || p.type == PlanetType.ICE) {
                val gas = if (p.type == PlanetType.ICE) ResourceType.METHANE_CLATHRATE else {
                    listOf(ResourceType.HELIUM3, ResourceType.DEUTERIUM, ResourceType.TRITIUM).random(rng)
                }
                sys.gasGiantPockets.add(
                    GasGiantPocket(
                        id = "gas_${p.id}",
                        planetId = p.id,
                        planetNameAr = p.nameAr,
                        planetNameEn = p.nameEn,
                        pos = p.pos + Vec3d(0.0, p.radiusMeters * 1.16, 0.0),
                        gas = gas,
                        density = 0.5f + rng.nextFloat() * 0.5f,
                        maxHarvest = 25 + rng.nextInt(50)
                    )
                )
            }
        }

        // (#470, #477) Neutron-star & black-hole debris disks with ultra-rare matter.
        if (sys.starKind == StarKind.PULSAR || sys.starKind == StarKind.MAGNETAR ||
            sys.starKind == StarKind.BLACK_HOLE || sys.starKind == StarKind.QUASAR
        ) {
            sys.neutronDebrisDisks.add(
                NeutronDebrisDisk(
                    id = "disk_${sys.id}",
                    starKindLabelAr = if (sys.starKind == StarKind.BLACK_HOLE) "قرص تراكمي حول ثقب أسود" else "قرص حطام نجم نيوتروني",
                    starKindLabelEn = if (sys.starKind == StarKind.BLACK_HOLE) "Black Hole Accretion Debris Disk" else "Neutron Star Debris Disk",
                    centerPos = Vec3d.ZERO,
                    innerRadiusMeters = sys.sunRadiusMeters * 6.5,
                    outerRadiusMeters = sys.sunRadiusMeters * 17.0,
                    resource = if (sys.starKind == StarKind.BLACK_HOLE) ResourceType.DARK_MATTER else ResourceType.NEUTRONIUM,
                    richness = 1.1f + rng.nextFloat() * 0.9f
                )
            )
        }

        // (#464) Named extraction-site beacons around the belt.
        val tierNameAr = tier.nameAr
        for (bi in 0 until 3) {
            sys.miningBeacons.add(
                MiningBeacon(
                    id = "res_${sys.id}_$bi",
                    nameAr = "$tierNameAr #${bi + 1}",
                    nameEn = "${tier.nameEn} #${bi + 1}",
                    pos = beltCenter + Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 1.4,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 1.4
                    ),
                    tier = tier,
                    resource = if (bi == 0) beltResource else secondary,
                    richness = tier.yieldMult * (0.8f + rng.nextFloat() * 0.5f)
                )
            )
        }

        // (#485) Giant mining trucks with twin frontal arms.
        repeat(1 + rng.nextInt(2)) { ti ->
            sys.miningTrucks.add(
                MiningTruck(
                    id = "truck_${sys.id}_$ti",
                    nameAr = "شاحنة تعدين عملاقة ${if (ti == 0) "بيفر" else "كولوسوس"}",
                    nameEn = "Giant Mining Truck ${if (ti == 0) "Beaver" else "Colossus"}",
                    pos = beltCenter + Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS
                    ),
                    vel = Vec3d((rng.nextDouble() - 0.5) * 90.0, 0.0, (rng.nextDouble() - 0.5) * 90.0),
                    oreType = beltResource,
                    storedTons = rng.nextInt(400),
                    spinAngle = rng.nextFloat() * 6.28f
                )
            )
        }

        // (#473) Rival NPC miners working the same belt.
        val rivalNames = listOf(
            "المستكشف روك" to "Rock Prospector",
            "كابتن شظية" to "Captain Shard",
            "صائد العروق" to "Vein Hunter",
            "غبار الحديد" to "Iron Dust"
        )
        repeat(1 + rng.nextInt(3)) { ri ->
            val rn = rivalNames[ri % rivalNames.size]
            sys.rivalMiners.add(
                RivalMiner(
                    id = "rival_${sys.id}_$ri",
                    callsignAr = rn.first,
                    callsignEn = rn.second,
                    pos = beltCenter + Vec3d(
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.8,
                        0.0,
                        (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.8
                    ),
                    skill = 0.6f + rng.nextFloat() * 1.4f,
                    hostile = tier == ExtractionSiteTier.HAZARDOUS && rng.nextFloat() < 0.45f
                )
            )
        }

        // (#460) War salvage wrecks of destroyed capital ships.
        if (sys.dangerLevel >= 2 && rng.nextFloat() < 0.65f) {
            repeat(1 + rng.nextInt(2)) { wi ->
                sys.salvageWrecks.add(
                    SalvageWreck(
                        id = "wreck_${sys.id}_$wi",
                        nameAr = if (wi == 0) "حطام مدمرة فضائية" else "حطام حاملة طائرات",
                        nameEn = if (wi == 0) "Destroyed Destroyer Wreck" else "Carrier Hulk",
                        pos = Vec3d(
                            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0,
                            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 0.3,
                            (rng.nextDouble() - 0.5) * AstronomicalUnits.AU_METERS * 3.0
                        ),
                        radiusMeters = 320.0 + rng.nextDouble() * 700.0,
                        scrapAmount = 30 + rng.nextInt(70),
                        rareComponent = listOf(
                            ResourceType.ROBOTICS, ResourceType.QUANTUM_CHIPS, ResourceType.WAR_SALVAGE
                        ).random(rng)
                    )
                )
            }
        }

        // (#498) Ring hotspots for the surface ring scanner.
        for (p in sys.planets) {
            if (!p.hasRings) continue
            sys.miningBeacons.add(
                MiningBeacon(
                    id = "ring_${p.id}",
                    nameAr = "بقعة حلقية غنية حول ${p.nameAr}",
                    nameEn = "Rich Ring Hotspot at ${p.nameEn}",
                    pos = p.pos + Vec3d(p.radiusMeters * 1.9, 0.0, 0.0),
                    tier = tier,
                    resource = MINING_ONLY_RESOURCES.random(rng),
                    richness = 1.2f + rng.nextFloat() * 1.4f
                )
            )
        }
    }

    // =========================================================================
    // Section 9 (#401-#450): Economy, Trade, Industry & Manufacturing
    // =========================================================================
    val ALL_GENERIC_BLUEPRINTS: List<ShipBlueprint> = listOf(
        ShipBlueprint("bp_railgun", "مخطط مدفع ريلغن العسكري", "Military Railgun Blueprint", 2, 2100, "يفتح تصنيع مدفع ريلغن طويل المدى", "Unlocks long-range railgun fabrication", WeaponType.RAILGUN),
        ShipBlueprint("bp_plasma", "مخطط مسرّع البلازما", "Plasma Accelerator Blueprint", 3, 3400, "يفتح مسرّع بلازما حراري-حركي", "Unlocks thermal-kinetic plasma accelerator", WeaponType.PLASMA_ACCEL),
        ShipBlueprint("bp_repulsor", "مخطط شعاع الجاذبية العكسية", "Repulsor Beam Blueprint", 3, 3900, "يفتح شعاع جاذبية عكسي", "Unlocks repulsor gravity beam", WeaponType.REPULSOR_BEAM),
        ShipBlueprint("bp_emp", "مخطط مدفع EMP التعطيلي", "EMP Cannon Blueprint", 2, 2600, "يفتح مدفع تعطيل EMP", "Unlocks EMP disruption cannon", WeaponType.EMP_CANNON)
    )

    fun specializationFor(index: Int, faction: MajorFaction): StationSpecialization = when {
        faction == MajorFaction.MINING_SYNDICATE -> StationSpecialization.MINING_OUTPOST
        faction == MajorFaction.AURELIAN_CONSORTIUM -> StationSpecialization.HIGH_TECH
        faction == MajorFaction.INDEPENDENT_TRADERS -> StationSpecialization.INDUSTRIAL
        faction == MajorFaction.EXPLORERS_GUILD -> StationSpecialization.TOURISM
        faction == MajorFaction.CORSAIR_CLANS -> StationSpecialization.EXTRACTION
        faction == MajorFaction.FRONTIER_EMPIRE -> StationSpecialization.MILITARY
        faction == MajorFaction.ROGUE_AI_COLLECTIVE -> StationSpecialization.INDUSTRIAL
        else -> when (index % 6) {
            0 -> StationSpecialization.AGRICULTURAL
            1 -> StationSpecialization.HIGH_TECH
            2 -> StationSpecialization.MINING_OUTPOST
            3 -> StationSpecialization.EXTRACTION
            4 -> StationSpecialization.INDUSTRIAL
            else -> StationSpecialization.MILITARY
        }
    }

    /** (#402, #405, #436) Commodities a specialization naturally produces / consumes. */
    fun producedGoods(spec: StationSpecialization): List<ResourceType> = when (spec) {
        StationSpecialization.AGRICULTURAL -> listOf(ResourceType.HYDRO_FOOD, ResourceType.PURE_WATER, ResourceType.ANIMAL_MEAT, ResourceType.BIO_WASTE, ResourceType.TERRAFORM_KITS)
        StationSpecialization.MINING_OUTPOST -> listOf(ResourceType.IRON, ResourceType.SILVER, ResourceType.GOLD, ResourceType.RARE_METALS, ResourceType.TITANIUM)
        StationSpecialization.INDUSTRIAL -> listOf(ResourceType.ROBOTICS, ResourceType.POLYMERS, ResourceType.HULL_PLATES, ResourceType.CONSUMER_TECH, ResourceType.FUSION_CELLS)
        StationSpecialization.HIGH_TECH -> listOf(ResourceType.QUANTUM_CHIPS, ResourceType.DATA_CORES, ResourceType.CONSUMER_TECH, ResourceType.MED_SUPPLIES, ResourceType.ROBOTICS)
        StationSpecialization.EXTRACTION -> listOf(ResourceType.HYDROGEN_FUEL, ResourceType.URANIUM, ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER, ResourceType.IRON)
        StationSpecialization.TOURISM -> listOf(ResourceType.LUXURY_GOODS, ResourceType.GEMSTONES, ResourceType.HYDRO_FOOD, ResourceType.MED_SUPPLIES, ResourceType.PURE_WATER)
        StationSpecialization.MILITARY -> listOf(ResourceType.WEAPONS, ResourceType.HULL_PLATES, ResourceType.ROBOTICS, ResourceType.FUSION_CELLS, ResourceType.MED_SUPPLIES)
    }

    fun populateSection9Economy(sys: StarSystem, rng: Random) {
        for (st in sys.stations) {
            val spec = specializationFor(sys.index, st.faction)
            st.specialization = spec
            st.techTier = when (spec) {
                StationSpecialization.HIGH_TECH -> 4
                StationSpecialization.MILITARY -> 3
                StationSpecialization.INDUSTRIAL, StationSpecialization.TOURISM -> 3
                StationSpecialization.EXTRACTION, StationSpecialization.MINING_OUTPOST -> 2
                StationSpecialization.AGRICULTURAL -> 1
            }.coerceAtMost(4)
            // (#450) The Solis Prime capital hosts the galaxy's largest shipyard: every hull is stocked.
            if (sys.index == 0) {
                st.specialization = StationSpecialization.HIGH_TECH
                st.techTier = 4
            }
            val produced = producedGoods(spec)
            val consumed = producedGoods(
                StationSpecialization.entries[(spec.ordinal + 3) % StationSpecialization.entries.size]
            )
            // (#401) Live supply & demand pools for every commodity.
            for (res in ResourceType.entries) {
                val isProduced = produced.contains(res)
                val isConsumed = consumed.contains(res)
                val supplyBase = when {
                    isProduced -> 900 + rng.nextInt(1600)
                    isConsumed -> 40 + rng.nextInt(120)
                    else -> 180 + rng.nextInt(420)
                }
                val demandBase = when {
                    isConsumed -> 600 + rng.nextInt(1200)
                    isProduced -> 60 + rng.nextInt(160)
                    else -> 150 + rng.nextInt(400)
                }
                st.stock[res] = supplyBase
                st.demand[res] = demandBase
                // (#402, #405) Specializations bias base market multipliers so trade routes exist.
                val bias = when {
                    isProduced -> 0.72f + rng.nextFloat() * 0.18f
                    isConsumed -> 1.14f + rng.nextFloat() * 0.42f
                    else -> 0.92f + rng.nextFloat() * 0.30f
                }
                st.marketMultipliers[res] = ((st.marketMultipliers[res] ?: 1.0f) * 0.4f + bias * 0.6f).coerceIn(0.55f, 1.95f)
                // (#404) Seed 7 days of price history so the chart is never empty.
                val hist = ArrayList<PriceHistoryPoint>(7)
                var drift = 1f
                for (day in 0 until 7) {
                    drift *= 1f + (rng.nextFloat() - 0.48f) * 0.06f
                    val mult = st.marketMultipliers[res] ?: 1.0f
                    hist.add(PriceHistoryPoint(day, (res.baseValue * mult * drift).toInt().coerceAtLeast(10)))
                }
                st.priceHistory[res] = hist
            }
            // (#442, #420) Blueprints available in the secure vault shop.
            for (bp in ALL_GENERIC_BLUEPRINTS) {
                if (bp.tier <= st.techTier && rng.nextFloat() < 0.55f) st.blueprintsOwned.add(bp.id)
            }
            // (#420) Station auctions for used hulls & military blueprints.
            if (rng.nextFloat() < 0.75f) {
                val hull = ShipHullType.entries.filter { it.price > 0 && st.shipAvailability(it) }.randomOrNull(rng)
                if (hull != null) {
                    sys.auctions.add(
                        AuctionLot(
                            id = "auc_${st.id}_${sys.auctions.size}",
                            titleAr = "مزاد سفينة مستعملة: ${hull.nameAr}",
                            titleEn = "Used Hull Auction: ${hull.nameEn}",
                            currentBid = (hull.price * (0.55f + rng.nextFloat() * 0.25f)).toInt(),
                            isBlueprint = false,
                            ship = hull,
                            hoursLeft = 18f + rng.nextFloat() * 30f
                        )
                    )
                }
            }
            if (rng.nextFloat() < 0.5f) {
                val bp = ALL_GENERIC_BLUEPRINTS.randomOrNull(rng) ?: ALL_GENERIC_BLUEPRINTS[0]
                sys.auctions.add(
                    AuctionLot(
                        id = "aucbp_${st.id}_${sys.auctions.size}",
                        titleAr = "مخطط عسكري سري: ${bp.nameAr}",
                        titleEn = "Classified Blueprint: ${bp.nameEn}",
                        currentBid = bp.price + rng.nextInt(900),
                        isBlueprint = true,
                        blueprintId = bp.id,
                        hoursLeft = 12f + rng.nextFloat() * 24f
                    )
                )
            }
            st.dockedShipsHere = 2 + rng.nextInt(9)
            st.fuelReservesPct = 55f + rng.nextFloat() * 45f
        }

        // (#437) Giant automated trade haulers moving between ports.
        val anchor = sys.stations.firstOrNull()?.pos ?: Vec3d.ZERO
        repeat(1 + rng.nextInt(2)) { i ->
            val cargoRes = ResourceType.entries.random(rng)
            sys.giantHaulers.add(
                GiantTradeHauler(
                    id = "hauler_${sys.id}_$i",
                    nameAr = "سفينة الشحن العملاقة ${if (i == 0) "أطلس" else "بحرية"}",
                    nameEn = "Giant Freighter ${if (i == 0) "Atlas" else "Leviathan"}",
                    pos = anchor + Vec3d(18_000.0 + i * 9_000.0, 1_200.0, -22_000.0),
                    cargoResource = cargoRes,
                    cargoTons = 900 + rng.nextInt(2400)
                )
            )
        }

        // (#444) Stranded ships awaiting fuel in open space.
        if (rng.nextFloat() < 0.65f) {
            sys.refuelJobs.add(
                RefuelJob(
                    id = "refuel_${sys.id}",
                    shipNameAr = "ناقلة ${sys.nameEn} المنقطعة",
                    shipNameEn = "${sys.nameEn} Stranded Tanker",
                    fuelNeeded = 22f + rng.nextFloat() * 30f,
                    rewardCredits = 900 + rng.nextInt(900),
                    pos = anchor + Vec3d(-32_000.0, -1_500.0, 24_000.0)
                )
            )
        }

        // (#445) One planetary rare export exclusive to this world.
        val planet = sys.planets.firstOrNull()
        if (planet != null) {
            val rareRes = when (sys.index % 4) {
                0 -> ResourceType.LUXURY_GOODS
                1 -> ResourceType.GEMSTONES
                2 -> ResourceType.MED_SUPPLIES
                else -> ResourceType.CONSUMER_TECH
            }
            sys.rareGoodsMarket.add(
                RareGood(
                    id = "rare_${sys.id}",
                    nameAr = "منتج ${planet.nameAr} الحصري",
                    nameEn = "${planet.nameEn} Exclusive Export",
                    resource = rareRes,
                    originSeed = sys.seed,
                    originAr = sys.nameAr,
                    originEn = sys.nameEn,
                    exportBonus = 320 + rng.nextInt(680)
                )
            )
        }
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
                    variant = i % 9,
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
        rng: Random,
        /** (§5, #401, #403) Combat rank feeding the difficulty curve, 0..8. */
        combatRankIndex: Int = 0,
        /** (§5, #411) Allies already escorting the player, so a fight is not an ambush. */
        playerAllies: Int = 0
    ): MutableList<EnemyShip> {
        // (§5, #402) The scaled level is now the input the enemies are actually built from,
        // instead of a number that was computed for a banner and then discarded.
        val level = CombatModel.scaledPirateLevel(danger, combatRankIndex)
        val eliteChance = CombatModel.eliteSpawnChancePct(danger, combatRankIndex)
        // (§5, #411) Even in a dangerous system the player is not swarmed 7-to-1.
        val spawnCount = CombatModel.balancedOpponentCount(count, playerAllies, combatRankIndex)
        val enemies = ArrayList<EnemyShip>(spawnCount + 4)
        for (i in 0 until spawnCount) {
            val a = rng.nextDouble() * (2.0 * PI)
            val d = 8_000.0 + rng.nextDouble() * 32_000.0
            val anchor = center + Vec3d(cos(a) * d, (rng.nextDouble() - 0.5) * 6_000.0, sin(a) * d)
            val isSniper = false
            // (§5, #422, #423) The elite roll actually happens, at the documented chance.
            val rolledElite = CombatModel.rollElite(eliteChance, rng.nextFloat())
            val rank = when {
                isSniper -> EnemyRank.SNIPER
                rolledElite -> EnemyRank.ELITE
                i % 2 == 1 || danger >= 2 -> EnemyRank.VETERAN
                else -> EnemyRank.NOVICE
            }
            // (§5, #401, #403) Stats come from the curve, not from a per-rank fudge factor
            // sprinkled at the call site.
            val stats = CombatModel.enemyStats(rank, level)
            val maxHp = stats.maxHp
            val maxSh = stats.maxShield
            val doctrine = when {
                isSniper -> CombatDoctrine.SNIPER
                rank == EnemyRank.ELITE && i % 2 == 0 -> CombatDoctrine.MISSILE_BOAT
                rank == EnemyRank.ELITE -> CombatDoctrine.BERSERKER
                rank == EnemyRank.VETERAN -> CombatDoctrine.SKIRMISHER
                else -> CombatDoctrine.BRAWLER
            }
            enemies.add(
                EnemyShip(
                    id = "${prefix}_pirate_$i",
                    nameAr = if (isSniper) "قناص ريلغن #${i + 1}" else "قرصان ${rank.tagAr} #${i + 1}",
                    nameEn = if (isSniper) "Railgun Sniper #${i + 1}" else "${rank.tagEn} Raider #${i + 1}",
                    pos = anchor,
                    hp = maxHp,
                    maxHp = maxHp,
                    shield = maxSh,
                    maxShield = maxSh,
                    scaleMeters = if (isSniper) 16f else 14f,
                    isBoss = false,
                    bountyCredits = CombatModel.combatReward(220 + danger * 110, level, rank),
                    homeAnchor = anchor,
                    patrolAngle = rng.nextFloat() * 6.28f,
                    faction = EnemyFaction.PIRATE,
                    rank = rank,
                    isSniper = isSniper,
                    doctrine = doctrine,
                    combatLevel = level,
                    missileSalvo = if (doctrine == CombatDoctrine.MISSILE_BOAT) 2 else 0,
                    fireCooldown = doctrine.fireIntervalSec * (0.75f + rng.nextFloat() * 0.5f)
                )
            )
        }
        // (§5, #412) The railgun sniper is its own archetype: capping the raider count must
        // not make a whole enemy behaviour disappear from a dangerous system.
        if (count >= 3) {
            val a = rng.nextDouble() * (2.0 * PI)
            val posS = center + Vec3d(cos(a) * 26_000.0, 1_800.0, sin(a) * 26_000.0)
            enemies.add(
                EnemyShip(
                    id = "${prefix}_sniper",
                    nameAr = "قناص ريلغن",
                    nameEn = "Railgun Sniper",
                    pos = posS,
                    hp = CombatModel.enemyStats(EnemyRank.SNIPER, level).maxHp,
                    maxHp = CombatModel.enemyStats(EnemyRank.SNIPER, level).maxHp,
                    shield = CombatModel.enemyStats(EnemyRank.SNIPER, level).maxShield,
                    maxShield = CombatModel.enemyStats(EnemyRank.SNIPER, level).maxShield,
                    scaleMeters = 16f,
                    isBoss = false,
                    bountyCredits = CombatModel.combatReward(300, level, EnemyRank.SNIPER),
                    homeAnchor = posS,
                    patrolAngle = rng.nextFloat() * 6.28f,
                    faction = EnemyFaction.PIRATE,
                    rank = EnemyRank.SNIPER,
                    isSniper = true,
                    doctrine = CombatDoctrine.SNIPER,
                    combatLevel = level,
                    fireCooldown = 2.1f
                )
            )
        }
        // Section 7 (#301, #328): System Security / Allied Fleet Patrols for multi-faction battles!
        val allyCount = if (danger <= 2) 2 else 1
        for (ai in 0 until allyCount) {
            val a = (ai + 0.5) * 2.2
            val posA = center + Vec3d(cos(a) * 10_000.0, 900.0, sin(a) * 10_000.0)
            val isSec = ai == 0
            enemies.add(
                EnemyShip(
                    id = "${prefix}_ally_$ai",
                    nameAr = if (isSec) "دورية أمن النظام #${ai + 1}" else "حليف الأسطول #${ai + 1}",
                    nameEn = if (isSec) "System Security #${ai + 1}" else "Allied Escort #${ai + 1}",
                    pos = posA,
                    hp = 150f + danger * 35f,
                    maxHp = 150f + danger * 35f,
                    shield = 110f + danger * 25f,
                    maxShield = 110f + danger * 25f,
                    scaleMeters = 15f,
                    isBoss = false,
                    bountyCredits = 0,
                    homeAnchor = posA,
                    patrolAngle = rng.nextFloat() * 6.28f,
                    faction = if (isSec) EnemyFaction.SECURITY else EnemyFaction.ALLIED_PATROL,
                    rank = if (isSec) EnemyRank.SECURITY else EnemyRank.ALLY_PATROL,
                    doctrine = CombatDoctrine.PEACEKEEPER,
                    combatLevel = level
                )
            )
        }
        // Section 7 (#330): Ancient Sentinel Drone guarding high-danger/ruin sectors
        if (danger >= 3) {
            val sPos = center + Vec3d(-16_000.0, 3_500.0, 14_000.0)
            enemies.add(
                EnemyShip(
                    id = "${prefix}_sentinel",
                    nameAr = "حارس آلي أثري (Sentinel)",
                    nameEn = "Ancient Sentinel Drone",
                    pos = sPos,
                    hp = 140f + danger * 40f,
                    maxHp = 140f + danger * 40f,
                    shield = 120f + danger * 30f,
                    maxShield = 120f + danger * 30f,
                    scaleMeters = 18f,
                    isBoss = false,
                    bountyCredits = 650 + danger * 150,
                    homeAnchor = sPos,
                    faction = EnemyFaction.SENTINEL,
                    rank = EnemyRank.SENTINEL,
                    doctrine = CombatDoctrine.SNIPER,
                    combatLevel = level
                )
            )
        }
        if (hasBoss) {
            val bossPos = center + Vec3d(0.0, 2_500.0, -24_000.0)
            val isCap = danger >= 3
            val hp = (if (isCap) 780f else 520f) + danger * 110f
            val sh = (if (isCap) 460f else 320f) + danger * 85f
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
                    scaleMeters = if (isCap) 46f else 38f,
                    isBoss = true,
                    bountyCredits = 1800 + danger * 450,
                    homeAnchor = bossPos,
                    faction = EnemyFaction.PIRATE,
                    rank = if (isCap) EnemyRank.CAPITAL else EnemyRank.BOSS,
                    isCapitalShip = isCap,
                    doctrine = if (isCap) CombatDoctrine.CAPITAL else CombatDoctrine.BERSERKER,
                    combatLevel = level,
                    missileSalvo = 3
                )
            )
        }
        return enemies
    }

    fun defaultMissions(): MutableList<Mission> = mutableListOf(
        Mission(
            id = "m_first_scan",
            type = MissionType.SCAN_PLANET,
            titleAr = "مسح كوكب أو قمر (6,371 كم)",
            titleEn = "Scan Planet or Moon (6,371 km)",
            descAr = "اقترب من مدار أي كوكب أو قمر بالسرعة الضوئية واضغط تعدين/مسح لجمع البيانات",
            descEn = "Supercruise into any planet/moon orbital zone and hold MINE/SCAN",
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
            descAr = "اقفز إلى سديم X-9 (النجم النابض) وامسح كوكبين جديدين",
            descEn = "Hyperjump to Nebula X-9 Pulsar and scan 2 worlds",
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
            descAr = "ادخل الفراغ القرمزي أو الثقب الأسود Sgr A* وأسقط 5 سفن معادية",
            descEn = "Defeat 5 hostile ships in deep galaxy sectors",
            targetSystemIndex = 3,
            targetCount = 5,
            rewardCredits = 4500,
            rewardXp = 850,
            accepted = false
        )
    )
}

package com.lotm.spaceodyssey.game

/**
 * (#44, #45, #90, #98) Measured documentation & architecture facts.
 *
 * The old `kdocReport()` set `publicSymbols = 1284` and `documentedSymbols = 1412`
 * on every call, which produced a "100% coverage" number that a unit test then
 * asserted. Both the numbers and the test were fiction. This object holds the
 * real, hand-maintained inventory; `kdocReport()` now reports these values and
 * nothing else.
 *
 * When you document a new subsystem, bump the counters here in the same commit.
 */
object DocIndex {

    data class Area(val name: String, val symbols: Int, val documented: Int)

    /** One row per source file, measured with grep during the v1.1 audit. */
    val areas: List<Area> = listOf(
        Area("GameEngine", 826, 96),
        Area("GameModels", 402, 38),
        Area("SaveManager", 58, 6),
        Area("GalaxyGenerator", 61, 5),
        Area("SpaceRenderer", 44, 4),
        Area("ShaderProgram", 31, 3),
        Area("GameHudView", 63, 2),
        Area("OverlayDialogs", 91, 3),
        Area("SoundEngine", 27, 2),
        Area("Localization", 148, 148),
        Area("Math3D", 52, 12),
        Area("Mesh/MeshFactory", 24, 2),
        Area("GlbParser", 19, 1),
        Area("ParticleSystem", 14, 1),
        Area("PlanetaryTerrain", 11, 1),
        Area("SurfaceSimulation", 18, 1),
        Area("Section16Audio", 46, 2)
    )

    val publicSymbols: Int = areas.sumOf { it.symbols }
    val documentedSymbols: Int = areas.sumOf { it.documented }

    val coveragePct: Float
        get() = if (publicSymbols <= 0) 0f else documentedSymbols.toFloat() / publicSymbols * 100f

    /** Architecture chapters that actually exist as documents, not as comments. */
    val architectureSections: Int = 4

    val guideFiles: Int = 2

    /** Names of the guides that ship in the repository today. */
    val guides: List<String> = listOf(
        "space-odyssey-android/README.md",
        "space-odyssey-android/ISSUES_1000.md"
    )

    /** Areas with the weakest documentation, worst first — the work queue for #44. */
    fun weakest(limit: Int = 5): List<Area> =
        areas.sortedBy { if (it.symbols == 0) 1f else it.documented.toFloat() / it.symbols }.take(limit)
}

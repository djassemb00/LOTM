package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.Bottleneck
import com.lotm.spaceodyssey.audio.AudioOutputMode
import com.lotm.spaceodyssey.audio.MusicMood
import com.lotm.spaceodyssey.audio.RadioSignalKind

import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.OrbitPrediction
import com.lotm.spaceodyssey.engine.OrbitalMechanics
import com.lotm.spaceodyssey.engine.Quat
import com.lotm.spaceodyssey.engine.ScreenProjection
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d

enum class CameraMode {
    CHASE, COCKPIT, ORBIT
}

enum class PowerFocus {
    BALANCED, SYS, ENG, WEP
}

enum class StarKind(val shaderMode: Int) {
    NORMAL(0),
    PULSAR(1),
    BLACK_HOLE(2),
    MAGNETAR(3),
    WHITE_DWARF(4),
    RED_SUPERGIANT(5),
    WOLF_RAYET(6),
    BROWN_DWARF(7),
    QUASAR(8),
    CARBON_STAR(9),
    BLACK_DWARF(10),
    NOVA_REMNANT(11)
}

enum class StarMegastructureType(val nameAr: String, val nameEn: String) {
    NONE("بلا منشأة", "None"),
    DYSON_SWARM("سرب ألواح دايسون", "Dyson Swarm"),
    DYSON_SPHERE("كرة دايسون", "Dyson Sphere"),
    STARLIFTER("رافعة استخراج الهيدروجين النجمية", "Starlifting Megastructure")
}

class SolarSailShip(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var orbitRadiusMeters: Double,
    val orbitSpeed: Double,
    var orbitAngle: Double,
    val sailRadiusMeters: Float = 85f,
    val color: Vec3 = Vec3(1.0f, 0.90f, 0.56f)
) {
    var pos: Vec3d = Vec3d.ZERO
}

class EjectedPlasmaBlob(
    var pos: Vec3d,
    val vel: Vec3d,
    val radiusMeters: Double = 60_000.0,
    var life: Float = 16f
)

enum class SupernovaShellType {
    NONE,
    CYGNUS_LOOP,
    CHANDRA_G292
}

enum class ShipHullType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val price: Int,
    val baseMaxSpeed: Double,
    val baseHull: Float,
    val baseShield: Float,
    val baseCargo: Int,
    val baseFireRate: Float,
    val missileCap: Int,
    val dryMassTons: Double = 60.0,
    val inertiaFactor: Float = 1.0f
) {
    VANGUARD(
        "vanguard",
        "فانغارد - كشافة", "Vanguard Scout",
        "مقاتلة متوازنة بمحركات رباعية مزدوجة ومحرك فوق ضوئي",
        "Balanced quad-nacelle starfighter with Frame Shift Supercruise",
        0, 1_450.0, 120f, 90f, 24, 0.17f, 4, 48.0, 1.0f
    ),
    RACER(
        "racer",
        "كوميت - عداءة فضائية", "Comet Sprint Racer",
        "مركبة سباق خفيفة جداً تمنح تسارعاً فائقاً وسرعة قتال مبكرة",
        "Lightweight racing dart delivering blistering early-game agility",
        1200, 1_780.0, 95f, 75f, 16, 0.145f, 4, 28.0, 0.72f
    ),
    CARGO_TUG(
        "cargo_tug",
        "أطلس - قاطرة شحن", "Atlas Cargo Tug",
        "ناقلة تعدين مدرعة وموفّرة للتجارة المبكرة وحقول الكويكبات",
        "Sturdy utility mining freighter built for early ore runs",
        1900, 1_180.0, 175f, 125f, 48, 0.20f, 5, 115.0, 1.48f
    ),
    DISPATCHER(
        "dispatcher",
        "ديسباتشر - مطاردة", "Dispatcher Interceptor",
        "مركبة رشيقة بمقدمتين حادتين وسرعة مناورة عالية جداً",
        "Twin-pronged high-speed recon dart built for agile dogfights",
        2800, 1_880.0, 115f, 92f, 20, 0.13f, 5, 36.0, 0.80f
    ),
    VALKYRIE(
        "valkyrie",
        "فالكيري - صقر دلتا", "Valkyrie Delta Strike",
        "مقاتلة أجنحة دلتا نارية متخصصة في القتال الجوي السريع",
        "Crimson delta-wing fighter balanced for bounty hunting",
        3900, 1_760.0, 145f, 120f, 28, 0.125f, 6, 44.0, 0.90f
    ),
    TITAN(
        "titan",
        "تايتان - حاملة ثقيلة", "Titan Heavy Hauler",
        "سفينة مدرعة بسعة شحن ضخمة ودروع قوية للتجارة والتعدين",
        "Armored capital freighter with huge cargo hold & heavy shields",
        4500, 1_120.0, 265f, 190f, 74, 0.21f, 6, 185.0, 1.85f
    ),
    COURIER(
        "courier",
        "شبح المسافات - بوب", "Stealth Tactical Courier",
        "مركبة تكتيكية ذهبية مدرعة للمهام الخطرة خلف خطوط القراصنة",
        "Armored stealth courier engineered for hostile deep-space runs",
        6000, 1_920.0, 185f, 155f, 42, 0.12f, 8, 62.0, 0.96f
    ),
    CHALLENGER(
        "challenger",
        "تشالنجر - كورفيت هجومية", "Challenger Corvette",
        "كورفيت قتالية ثقيلة بأجنحة مدججة بمدافع ليزر وصواريخ موجهة",
        "Heavy strike corvette armed for deep-space pirate bounties",
        7400, 1_650.0, 215f, 170f, 36, 0.13f, 9, 96.0, 1.25f
    ),
    PHANTOM(
        "phantom",
        "فانتوم - مقاتلة شبحية", "Phantom Stealth",
        "مقاتلة هجومية فائقة السرعة بأجنحة مائلة ومدافع سريعة",
        "Ultra-fast swept-wing assault fighter with rapid twin cannons",
        9800, 2_180.0, 180f, 155f, 32, 0.105f, 11, 58.0, 0.88f
    ),
    OMEN(
        "omen",
        "أومن - مدمرة ثقيلة", "Omen Gunship",
        "مدمرة هجومية مزدوجة المدافع ذات قوة تدميرية هائلة ضد الزعماء",
        "Twin-barrel plasma gunship built to shred pirate dreadnoughts",
        12000, 1_980.0, 255f, 200f, 44, 0.095f, 13, 128.0, 1.42f
    ),
    SAUCER(
        "saucer",
        "فولكان - صحن نجمي", "Vulcan Flying Wing",
        "طراد عريض بتصميم القرص الحلقي ودرع طاقة استثنائي وحمولة كبيرة",
        "Wide flying-wing saucer dreadnought with massive shield matrix",
        13800, 2_050.0, 290f, 235f, 68, 0.11f, 12, 165.0, 1.62f
    ),
    ZENITH(
        "zenith",
        "زينيث - طراد ألكوبير", "Zenith Warp Cruiser",
        "سفينة استكشاف رائدة بحلقة التواء فضائي وأقوى دروع ومحرك",
        "Flagship Alcubierre warp-ring explorer with top shields & speed",
        16500, 2_450.0, 260f, 240f, 58, 0.095f, 15, 135.0, 1.28f
    )
}

enum class UpgradeType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val baseCost: Int
) {
    ENGINE("engine", "محركات الدفع والسرعة الضوئية", "Thrusters & FSD Drive", 450),
    WEAPON("weapon", "مدافع البلازما", "Plasma Cannons", 520),
    SHIELD("shield", "مولّد الدروع", "Shield Generator", 500),
    HULL("hull", "تدريع الهيكل", "Hull Armor", 420),
    CARGO("cargo", "مخزن الشحن", "Cargo Bay", 380),
    SCANNER("scanner", "ليزر التعدين والماسح المجري", "Mining & Galactic Scanner", 400)
}

enum class ResourceType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val baseValue: Int,
    val isOre: Boolean,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float
) {
    IRON("iron", "خام الحديد", "Iron Ore", 45, true, 0.72f, 0.75f, 0.80f),
    TITANIUM("titanium", "تيتانيوم نقي", "Pure Titanium", 95, true, 0.45f, 0.82f, 0.96f),
    PLASMA_CRYSTAL("plasma", "بلورة البلازما", "Plasma Crystal", 185, true, 0.95f, 0.42f, 0.95f),
    DARK_MATTER("dark_matter", "مادة مظلمة", "Dark Matter", 420, true, 0.58f, 0.25f, 1.0f),

    MED_SUPPLIES("meds", "إمدادات طبية", "Medical Supplies", 120, false, 0.3f, 0.9f, 0.5f),
    QUANTUM_CHIPS("chips", "رقائق كمومية", "Quantum Chips", 260, false, 0.2f, 0.8f, 1.0f),
    FUSION_CELLS("fusion", "خلايا اندماج", "Fusion Cells", 190, false, 1.0f, 0.75f, 0.2f),
    ALIEN_RELICS("relics", "آثار فضائية", "Alien Relics", 540, false, 1.0f, 0.5f, 0.9f),

    // Section 9 (#402): Dozens of diverse commodities — hydroponic food, robots, water,
    // rare metals, hydrogen fuel, narcotics, weapons, bio-waste and beyond.
    HYDRO_FOOD("food", "أغذية زراعية", "Hydroponic Food", 38, false, 0.42f, 0.87f, 0.30f),
    PURE_WATER("water", "ماء نقي", "Purified Water", 24, false, 0.30f, 0.72f, 0.98f),
    HYDROGEN_FUEL("hydrogen", "وقود هيدروجين", "Hydrogen Fuel", 58, false, 0.55f, 0.88f, 1.0f),
    ROBOTICS("robots", "روبوتات صناعية", "Industrial Robots", 310, false, 0.72f, 0.72f, 0.80f),
    RARE_METALS("rare_metals", "معادن أرضية نادرة", "Rare Earth Metals", 240, true, 0.86f, 0.70f, 0.35f),
    SILVER("silver", "فضة خام", "Silver Ore", 78, true, 0.84f, 0.86f, 0.90f),
    GOLD("gold", "ذهب خام", "Gold Ore", 165, true, 0.98f, 0.84f, 0.28f),
    URANIUM("uranium", "يورانيوم إشعاعي", "Radioactive Uranium", 205, true, 0.55f, 0.98f, 0.35f),
    NARCOTICS("narcotics", "منشطات محظورة", "Illicit Narcotics", 190, false, 0.85f, 0.30f, 0.75f),
    SLAVES("captives", "أسرى مقيدون (محظور)", "Restrained Captives", 275, false, 0.95f, 0.35f, 0.30f),
    WEAPONS("weapons", "أسلحة ثقيلة", "Heavy Armaments", 365, false, 0.95f, 0.45f, 0.20f),
    LUXURY_GOODS("luxury", "سلع كمالية", "Luxury Goods", 430, false, 0.96f, 0.73f, 0.95f),
    TERRAFORM_KITS("terra", "أطقم تشكيل كوكبي", "Terraforming Kits", 340, false, 0.40f, 0.90f, 0.55f),
    BIO_WASTE("biowaste", "نفايات بيولوجية", "Bio-Waste", 16, false, 0.55f, 0.62f, 0.30f),
    HULL_PLATES("plates", "صفائح تدريع", "Hull Plating", 155, false, 0.65f, 0.68f, 0.74f),
    POLYMERS("polymers", "بوليمرات صناعية", "Synthetic Polymers", 66, false, 0.72f, 0.55f, 0.88f),
    CONSUMER_TECH("consumer", "تقنية استهلاكية", "Consumer Electronics", 135, false, 0.35f, 0.85f, 0.85f),
    ANIMAL_MEAT("meat", "لحوم ماشية", "Livestock Protein", 52, false, 0.86f, 0.44f, 0.42f),
    GEMSTONES("gems", "أحجار كريمة", "Precious Gemstones", 495, false, 0.98f, 0.45f, 0.72f),
    DATA_CORES("datacores", "نوى بيانات مشفرة", "Encrypted Data Cores", 280, false, 0.45f, 0.95f, 0.62f),

    // Section 10 (#481): Expanded mineral & gas catalogue (platinum, opal, low-temp diamond,
    // painite, tritium, helium-3, deuterium, osmium, palladium, bertrandite, monazite, methane clathrate)
    PLATINUM("platinum", "بلاتين خام", "Platinum Ore", 610, true, 0.88f, 0.90f, 0.96f),
    PAINITE("painite", "باينايت نادر", "Painite Crystal", 880, true, 0.90f, 0.30f, 0.42f),
    OPAL("opal", "أوبال فضائي", "Void Opal", 395, false, 0.62f, 0.92f, 0.98f),
    LOW_TEMP_DIAMOND("ltd", "ألماس منخفض الحرارة", "Low-Temperature Diamond", 720, true, 0.78f, 0.96f, 1.0f),
    OSMIUM("osmium", "أوزميوم ثقيل", "Osmium", 545, true, 0.52f, 0.62f, 0.78f),
    PALLADIUM("palladium", "بلاديوم", "Palladium", 470, true, 0.70f, 0.78f, 0.86f),
    BERTRANDITE("bertrandite", "بيرترانديت", "Bertrandite", 88, true, 0.66f, 0.94f, 0.55f),
    MONAZITE("monazite", "مونازيت", "Monazite Sands", 122, true, 0.94f, 0.72f, 0.36f),
    HELIUM3("helium3", "هيليوم-3", "Helium-3", 640, false, 0.82f, 0.98f, 1.0f),
    DEUTERIUM("deuterium", "ديوتيريوم", "Deuterium", 430, false, 0.55f, 0.80f, 1.0f),
    TRITIUM("tritium", "تريتيوم", "Tritium", 510, false, 0.35f, 1.0f, 0.72f),
    METHANE_CLATHRATE("methane", "هيدرات الميثان", "Methane Clathrate", 96, false, 0.72f, 0.95f, 0.80f),
    NEUTRONIUM("neutronium", "نيوترونيوم نجمي", "Neutron Star Neutronium", 1_480, false, 0.96f, 0.88f, 0.62f),
    WAR_SALVAGE("warsalvage", "خردة حربية", "War Salvage Scrap", 145, false, 0.62f, 0.60f, 0.58f);

    /** Section 9 (#402, #414, #432): Commodities the authorities will scan for. */
    val isContrabandDefault: Boolean
        get() = this == NARCOTICS || this == SLAVES || this == ALIEN_RELICS || this == WEAPONS

    /** Section 9 (#432): Radioactive cargo requires lead-shielded racks. */
    val isRadioactive: Boolean
        get() = this == URANIUM || this == DARK_MATTER || this == PLASMA_CRYSTAL

    /** Section 9 (#422): Ore quality grades apply to raw ores only. */
    val appliesPurityGrades: Boolean
        get() = isOre || this == GEMSTONES || this == RARE_METALS

    /** Section 10 (#458, #481): Gaseous commodities harvested from gas giants & stars. */
    val isGas: Boolean
        get() = this == HELIUM3 || this == DEUTERIUM || this == TRITIUM || this == METHANE_CLATHRATE || this == HYDROGEN_FUEL

    /** Section 10 (#470, #477, #481): Ultra-rare deep-space materials. */
    val isExotic: Boolean
        get() = this == NEUTRONIUM || this == DARK_MATTER || this == PAINITE || this == LOW_TEMP_DIAMOND
}

enum class PlanetType(val shaderId: Int) {
    TERRAN(0),
    GAS_GIANT(1),
    VOLCANIC(2),
    ICE(3),
    RUINS(4),
    MOON(5),
    OCEAN(6),
    DESERT(7),
    CARBON_DIAMOND(8),
    ROGUE(9),
    SHATTERED(10)
}

class Moon(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val seed: Float,
    val type: PlanetType,
    val orbitRadiusFromParentMeters: Double,
    val orbitSpeed: Double,
    var orbitAngle: Double,
    val radiusMeters: Double,
    val colorA: Vec3,
    val colorB: Vec3,
    val atmoColor: Vec3,
    var scanned: Boolean = false,
    val hasCryoGeysers: Boolean = false,
    val isShepherdMoon: Boolean = false,
    val hasVolcanoes: Boolean = false,
    val eccentricity: Double = 0.04,
    val orbitalInclination: Double = 0.0
) {
    var pos: Vec3d = Vec3d.ZERO

    fun minSafeDistanceMeters(): Double = radiusMeters + (radiusMeters * 0.01).coerceAtLeast(10_000.0)
    fun orbitalScanRangeMeters(): Double = radiusMeters * 1.25 + 25_000.0
    fun gravitationalMu(): Double = (radiusMeters / 1_737_400.0) * 4.9e12
}

class CompanionStar(
    val nameAr: String,
    val nameEn: String,
    val orbitRadiusMeters: Double,
    val orbitSpeed: Double,
    var orbitAngle: Double,
    val radiusMeters: Double,
    val coreColor: Vec3,
    val edgeColor: Vec3,
    val kind: StarKind = StarKind.NORMAL,
    val isContactBinary: Boolean = false
) {
    var pos: Vec3d = Vec3d.ZERO
}

enum class PlanetSpecialClass(val shaderId: Int, val nameAr: String, val nameEn: String) {
    STANDARD(0, "كوكب طبيعي", "Natural World"),
    TERRAFORMED(1, "مهندس حيوياً (قنوات وزراعة)", "Terraformed World"),
    ECUMENOPOLIS(2, "عالم مدينة شاملة (معدني)", "Ecumenopolis City-World"),
    CRACKED_ICE_OCEAN(3, "قشرة جليدية فوق محيط متوهج", "Cracked Subsurface Ocean")
}

enum class OceanChemistry(val shaderId: Int, val nameAr: String, val nameEn: String) {
    WATER(0, "ماء سائل (H₂O)", "Liquid Water (H₂O)"),
    AMMONIA(1, "أمونيا وميثان (NH₃/CH₄)", "Ammonia-Methane (NH₃)"),
    SULFUR(2, "كبريت ساخن (H₂SO₄)", "Liquid Sulfur (H₂SO₄)"),
    SILICATE_LAVA(3, "سيليكات منصهرة (SiO₂)", "Molten Silicates"),
    NONE(4, "جاف / بلا محيط سطحي", "Arid / No Surface Ocean")
}

enum class MineralCrust(val shaderId: Int, val nameAr: String, val nameEn: String) {
    SILICATE(0, "سيليكاتية مختلطة", "Mixed Silicate Crust"),
    IRON_RED(1, "أكاسيد الحديد الحمراء (Fe₂O₃)", "Iron-Oxide Red Crust"),
    COPPER_GREEN(2, "أملاح النحاس الخضراء (CuCO₃)", "Copper-Rich Verdant Crust"),
    CARBON_BLACK(3, "كربون وغرافيت داكن (C)", "Carbon-Graphite Crust")
}

class Planet(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val type: PlanetType,
    val seed: Float,
    val orbitRadiusMeters: Double,
    val orbitSpeed: Double,
    var orbitAngle: Double,
    val radiusMeters: Double,
    val colorA: Vec3,
    val colorB: Vec3,
    val atmoColor: Vec3,
    val hasRings: Boolean = false,
    val ringColor: Vec3 = Vec3(0.85f, 0.78f, 0.65f),
    val anomalyResource: ResourceType = ResourceType.PLASMA_CRYSTAL,
    var scanned: Boolean = false,
    var anomalyHarvested: Boolean = false,
    var axialSpin: Float = 0f,
    val isTidallyLocked: Boolean = false,
    val hasRadiationBelt: Boolean = false,
    val hasRingGap: Boolean = false,
    val eccentricity: Double = 0.02,
    val orbitalInclination: Double = 0.0,
    val moons: MutableList<Moon> = mutableListOf(),
    val axialTiltDeg: Float = 23.4f,
    val spinRateRadPerSec: Float = 0.025f,
    val retrogradeSpin: Boolean = false,
    val verticalRings: Boolean = false,
    val specialClass: PlanetSpecialClass = PlanetSpecialClass.STANDARD,
    val oceanChemistry: OceanChemistry = when (type) {
        PlanetType.TERRAN, PlanetType.OCEAN -> OceanChemistry.WATER
        PlanetType.ICE, PlanetType.ROGUE -> OceanChemistry.AMMONIA
        PlanetType.VOLCANIC, PlanetType.SHATTERED -> OceanChemistry.SILICATE_LAVA
        PlanetType.DESERT -> OceanChemistry.SULFUR
        else -> OceanChemistry.NONE
    },
    val mineralCrust: MineralCrust = when (type) {
        PlanetType.DESERT -> MineralCrust.IRON_RED
        PlanetType.CARBON_DIAMOND, PlanetType.ROGUE -> MineralCrust.CARBON_BLACK
        PlanetType.RUINS -> MineralCrust.COPPER_GREEN
        else -> MineralCrust.SILICATE
    },
    val massEarths: Double = (radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS).let { r -> r * r * r * if (type == PlanetType.GAS_GIANT) 0.32 else 1.05 },
    val pressureAtm: Float = when (type) {
        PlanetType.GAS_GIANT -> 240.0f
        PlanetType.VOLCANIC -> 8.4f
        PlanetType.TERRAN -> 1.02f
        PlanetType.OCEAN -> 2.15f
        PlanetType.DESERT -> 0.45f
        PlanetType.ICE -> 0.22f
        PlanetType.MOON -> 0.0001f
        else -> 0.75f
    },
    val atmosphereCompAr: String = when (type) {
        PlanetType.TERRAN -> "78% نيتروجين · 21% أكسجين · 1% أرغون"
        PlanetType.GAS_GIANT -> "89% هيدروجين · 10% هيليوم · 1% ميثان"
        PlanetType.VOLCANIC -> "74% ثاني أكسيد الكبريت · 24% CO₂"
        PlanetType.OCEAN -> "68% نيتروجين · 27% بخار ماء · 5% O₂"
        PlanetType.DESERT -> "93% ثاني أكسيد الكربون · 7% نيون"
        PlanetType.ICE -> "85% نيتروجين · 15% ميثان متجمد"
        else -> "أثر غازي خفيف"
    },
    val atmosphereCompEn: String = when (type) {
        PlanetType.TERRAN -> "78% N₂ · 21% O₂ · 1% Ar"
        PlanetType.GAS_GIANT -> "89% H₂ · 10% He · 1% CH₄"
        PlanetType.VOLCANIC -> "74% SO₂ · 24% CO₂"
        PlanetType.OCEAN -> "68% N₂ · 27% H₂O · 5% O₂"
        PlanetType.DESERT -> "93% CO₂ · 7% Ne"
        PlanetType.ICE -> "85% N₂ · 15% CH₄"
        else -> "Trace Exosphere"
    },
    val hasCraterArc: Boolean = false,
    val hasNuclearFallout: Boolean = type == PlanetType.RUINS,
    val isPegasusEvaporating: Boolean = false
) {
    var pos: Vec3d = Vec3d.ZERO

    fun effectiveSpinSpeed(): Float = if (retrogradeSpin) -kotlin.math.abs(spinRateRadPerSec) else spinRateRadPerSec

    fun scientificReport(lang: Language): String {
        val mStr = if (massEarths >= 10.0) String.format("%.1f M⊕", massEarths) else String.format("%.2f M⊕", massEarths)
        val pStr = if (pressureAtm < 0.01f) "~0 atm" else String.format("%.2f atm", pressureAtm)
        val gStr = String.format("%.2fg", surfaceGravityG())
        val tiltStr = String.format("%.1f°", axialTiltDeg)
        val spinDir = if (retrogradeSpin) Localization.text(lang, "معاكس ↺", "Retrograde ↺") else Localization.text(lang, "اعتيادي ↻", "Prograde ↻")
        val chem = Localization.text(lang, oceanChemistry.nameAr, oceanChemistry.nameEn)
        val crust = Localization.text(lang, mineralCrust.nameAr, mineralCrust.nameEn)
        val atmo = Localization.text(lang, atmosphereCompAr, atmosphereCompEn)
        val spec = Localization.text(lang, specialClass.nameAr, specialClass.nameEn)
        return Localization.text(
            lang,
            "الكتلة: $mStr | الجاذبية: $gStr | الضغط: $pStr\nالميل المحوري: $tiltStr | الدوران: $spinDir\nالقشرة: $crust | المحيط: $chem\nالغلاف: $atmo\nالتصنيف: $spec",
            "Mass: $mStr | Gravity: $gStr | Pressure: $pStr\nAxial Tilt: $tiltStr | Spin: $spinDir\nCrust: $crust | Ocean: $chem\nAtmo: $atmo\nClass: $spec"
        )
    }

    fun minSafeDistanceMeters(): Double = radiusMeters + (radiusMeters * 0.004).coerceAtLeast(15_000.0)
    fun orbitalScanRangeMeters(): Double = radiusMeters * 1.18 + 30_000.0
    fun hasAtmosphere(): Boolean = type == PlanetType.TERRAN || type == PlanetType.GAS_GIANT || type == PlanetType.OCEAN || type == PlanetType.DESERT || type == PlanetType.VOLCANIC
    fun atmosphereTopMeters(): Double = radiusMeters * (if (type == PlanetType.GAS_GIANT) 1.16 else 1.09) + 60_000.0
    fun isLandable(): Boolean = type != PlanetType.GAS_GIANT
    fun entryAltitudeMeters(): Double = (radiusMeters * 0.032).coerceIn(18_000.0, 95_000.0)
    fun surfaceGravityG(): Float = when (type) {
        PlanetType.MOON -> 0.17f
        PlanetType.ICE -> 0.58f
        PlanetType.DESERT -> 0.85f
        PlanetType.TERRAN -> 1.0f
        PlanetType.OCEAN -> 1.18f
        PlanetType.VOLCANIC -> 1.45f
        PlanetType.RUINS -> 0.92f
        PlanetType.CARBON_DIAMOND -> 2.35f
        PlanetType.ROGUE -> 1.65f
        PlanetType.SHATTERED -> 0.72f
        PlanetType.GAS_GIANT -> 2.50f
    }
    fun gravitationalMu(): Double = when (type) {
        PlanetType.GAS_GIANT -> 1.266e17 * (radiusMeters / AstronomicalUnits.JUPITER_RADIUS_METERS)
        else -> 3.986e14 * (radiusMeters / AstronomicalUnits.EARTH_RADIUS_METERS)
    }
}

enum class FlightDomain {
    SPACE, ATMOSPHERIC_FLIGHT, LANDED_IN_SHIP, ROVER, EVA_FOOT
}

enum class SurfacePoiType {
    STARPORT_PAD,
    GEOLOGY_CRYSTAL,
    EXOBIOLOGY,
    ALIEN_RUIN,
    ABANDONED_MINE,
    LAVA_TUBE,
    GEYSER,
    ESCAPE_POD,
    PIRATE_OUTPOST,
    CANYON_RING,
    ICE_DEPOSIT,
    PLAYER_BEACON,
    PLAYER_OUTPOST
}

class SurfacePoi(
    val id: String,
    val type: SurfacePoiType,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3,
    var radius: Float = 26f,
    var completed: Boolean = false,
    var hp: Float = 100f,
    val maxHp: Float = 100f,
    var turretCooldown: Float = 2.0f,
    val ringOrder: Int = -1,
    val rewardCredits: Int = 250,
    val rewardResource: ResourceType? = null
)

data class SurfaceTrackPoint(
    val pos: Vec3,
    val isFootprint: Boolean
)

class CivilianRocket(
    var pos: Vec3,
    var speedY: Float = 95f,
    var active: Boolean = true
)

class PlanetSurfaceState(
    val planetId: String,
    val planetSeed: Float,
    val planetType: PlanetType,
    val planetNameAr: String,
    val planetNameEn: String,
    val gravityG: Float,
    val hasAtmosphere: Boolean,
    val hasOceanOrLava: Boolean,
    val isLavaWorld: Boolean,
    val parentPlanetName: String? = null,
    val parentPlanetColor: Vec3? = null,
    val parentHasRings: Boolean = false,
    val pois: MutableList<SurfacePoi> = mutableListOf(),
    val tracks: MutableList<SurfaceTrackPoint> = mutableListOf(),
    val rockets: MutableList<CivilianRocket> = mutableListOf(),
    var dustStormTimer: Float = 0f,
    var dustStormActive: Boolean = false,
    var geyserBlastTimer: Float = 0f
)

class ActiveComet(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val semiMajorAxisMeters: Double,
    val eccentricity: Double,
    val orbitInclination: Double,
    val orbitSpeed: Double,
    var orbitAngle: Double,
    val nucleusRadiusMeters: Double = 1_400.0,
    var scanned: Boolean = false
) {
    var pos: Vec3d = Vec3d.ZERO

    fun scanRangeMeters(): Double = nucleusRadiusMeters * 40.0 + 150_000.0
}

class NaturalWormhole(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val targetSystemSeed: Long,
    val targetSystemIndex: Int,
    val radiusMeters: Double = 2_400_000.0,
    val color: Vec3 = Vec3(0.45f, 0.78f, 1.0f)
) {
    val triggerRangeMeters: Double = 6_500.0
}

enum class NebulaCloudKind {
    IONIZED,
    DARK_DUST,
    MOLECULAR,
    PULSAR_WIND
}

class LocalNebulaCloud(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val pos: Vec3d,
    val radiusMeters: Double,
    val color: Vec3,
    val kind: NebulaCloudKind,
    val emissiveBoost: Float = 0.6f
)

class SolarFlareWave(
    var radiusMeters: Double,
    val speedMps: Double,
    var life: Float,
    val maxLife: Float,
    val color: Vec3
)

class MeteorStreak(
    var pos: Vec3d,
    val vel: Vec3d,
    var life: Float,
    val maxLife: Float,
    val lengthMeters: Float,
    val color: Vec3
)

// =========================================================================
// Section 8: Alien Civilizations, Factions, Economy States, Living Space & Diplomacy (351-400)
// =========================================================================

enum class MajorFaction(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val bannerColorInt: Int,
    val r: Float,
    val g: Float,
    val b: Float,
    val isAlien: Boolean,
    val isOutlaw: Boolean,
    val sponsorHull: ShipHullType? = null
) {
    TERRAN_ALLIANCE("terran", "تحالف الأرض المتحد", "Terran Alliance", 0xFF38BDF8.toInt(), 0.22f, 0.74f, 0.97f, false, false, ShipHullType.VANGUARD),
    INDEPENDENT_TRADERS("traders", "نقابة التجار المستقلين", "Independent Traders Guild", 0xFFFACC15.toInt(), 0.98f, 0.80f, 0.08f, false, false, ShipHullType.CARGO_TUG),
    FRONTIER_EMPIRE("empire", "إمبراطورية الحدود", "Frontier Empire", 0xFFA855F7.toInt(), 0.66f, 0.33f, 0.97f, false, false, ShipHullType.VALKYRIE),
    CORSAIR_CLANS("corsair", "عشائر القراصنة الحرة", "Corsair Raider Clans", 0xFFEF4444.toInt(), 0.94f, 0.27f, 0.27f, false, true, ShipHullType.PHANTOM),
    AURELIAN_CONSORTIUM("aurelian", "اتحاد أوريليا البلوري (فضائي)", "Aurelian Crystalline Syndicate", 0xFF2DD4BF.toInt(), 0.18f, 0.83f, 0.75f, true, false, ShipHullType.SAUCER),
    ROGUE_AI_COLLECTIVE("rogue_ai", "تجمع الذكاء الاصطناعي المتمرد", "Rogue AI Collective", 0xFFF97316.toInt(), 0.98f, 0.45f, 0.09f, true, true, ShipHullType.OMEN),
    VOID_CULT("void_cult", "طائفة أفق الحدث (Sagittarius A*)", "Event Horizon Void Cult", 0xFFEC4899.toInt(), 0.93f, 0.28f, 0.60f, false, true, null),
    EXPLORERS_GUILD("explorers", "جمعية المستكشفين والعلم", "Galactic Explorers Society", 0xFF34D399.toInt(), 0.20f, 0.83f, 0.60f, false, false, ShipHullType.ZENITH),
    MINING_SYNDICATE("mining", "نقابة التعدين الفضائية", "Deep-Core Mining Syndicate", 0xFFF59E0B.toInt(), 0.96f, 0.62f, 0.04f, false, false, ShipHullType.CARGO_TUG)
}

enum class FactionStandingTier(
    val nameAr: String,
    val nameEn: String,
    val discountPct: Int,
    val badgeColor: Int
) {
    HOSTILE("عدائي", "HOSTILE", 0, 0xFFEF4444.toInt()),
    NEUTRAL("محايد", "NEUTRAL", 0, 0xFF94A3B8.toInt()),
    FRIENDLY("ودود", "FRIENDLY", 10, 0xFF34D399.toInt()),
    ALLIED("حليف مقرّب", "ALLIED", 22, 0xFF38BDF8.toInt());

    companion object {
        fun fromReputation(rep: Int): FactionStandingTier = when {
            rep >= 60 -> ALLIED
            rep >= 25 -> FRIENDLY
            rep <= -25 -> HOSTILE
            else -> NEUTRAL
        }
    }
}

enum class SystemEconState(
    val nameAr: String,
    val nameEn: String,
    val badgeColor: Int,
    val priceMult: Float
) {
    BOOM("ازدهار اقتصادي", "Boom", 0xFF22C55E.toInt(), 0.92f),
    FAMINE("مجاعة ونقص غذاء", "Famine", 0xFFF59E0B.toInt(), 1.85f),
    WAR("حرب حدودية", "Border War", 0xFFEF4444.toInt(), 1.45f),
    OUTBREAK("وباء طبي عاجل", "Medical Outbreak", 0xFFEC4899.toInt(), 1.60f),
    LOCKDOWN("إغلاق أمني مشدد", "Security Lockdown", 0xFFA855F7.toInt(), 1.25f),
    PIRATE_ATTACK("هجوم قراصنة", "Pirate Attack", 0xFFF97316.toInt(), 1.38f),
    PEACE_TREATY("معاهدة سلام وازدهار", "Peace Treaty", 0xFF38BDF8.toInt(), 0.85f),
    QUARANTINE("حجر صحي (يتطلب تصريحاً)", "Quarantine (Permit Req.)", 0xFFF43F5E.toInt(), 2.40f)
}

enum class SystemLawLevel(val nameAr: String, val nameEn: String, val policeSpawnRate: Float) {
    ANARCHY("فوضوي (بلا شرطة)", "Anarchy (No Law)", 0f),
    STANDARD("رقابة قياسية", "Standard Jurisdiction", 1.0f),
    HIGH_SECURITY("محصن برقابة صارمة", "High Security", 1.8f)
}

enum class GovernmentType(val nameAr: String, val nameEn: String) {
    DEMOCRACY("ديمقراطية اتحادية", "Federal Democracy"),
    MILITARY("قيادة عسكرية", "Military Junta"),
    CORPORATE("اتحاد شركات", "Corporate Syndicate"),
    ANARCHY("حكم عشائر فوضوي", "Anarchy Clans")
}

enum class AlienHybridModule(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val relicCost: Int,
    val creditCost: Int
) {
    GUARDIAN_SHIELD_MATRIX("g_shield", "مصفوفة درع الحارس الهجينة", "Guardian Hybrid Shield Matrix", "+35% متانة الدرع القصوى ضد الأسلحة", "+35% max shield strength", 1, 2400),
    CRYSTAL_PLASMA_CONDUIT("c_plasma", "موصل بلازما أوريليا البلوري", "Aurelian Crystal Weapon Conduit", "+28% ضرر جميع الأسلحة وتبريد أسرع", "+28% weapon damage & cooling", 1, 2800),
    SINGULARITY_FSD_CORE("s_fsd", "نواة FSD بالثقب الدودي الهجين", "Singularity Hybrid FSD Booster", "قفزات بتكلفة وقود -35% و+20% سرعة فائقة", "-35% jump fuel & +20% supercruise", 2, 3200),
    BIO_HULL_REGEN("b_hull", "هيكل حيوي ذاتي الترميم", "Leviathan Bio-Hull Plating", "ترميم ذاتي بطيء للهيكل أثناء الطيران", "Passive biological hull regeneration", 2, 3000)
}

enum class EngineerSpecialist(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val specialtyAr: String,
    val specialtyEn: String,
    val minRepOrDiscoveries: Int,
    val upgradeTarget: UpgradeType
) {
    FELICITY_KAI("kai", "المهندسة فيليسيتي كاي", "Felicity Kai (FSD Master)", "تعديل فائق لمحركات FSD خارج الحد القياسي", "Grade-6 Overcharged Thrusters & FSD", 3, UpgradeType.ENGINE),
    TOD_BLASTER("tod", "الخبير تود بلاستر", "Tod 'Blaster' McQuinn", "تعديل مدافع ودروع حربية فائقة الحرارة", "Overcharged Heavy Weaponry", 2, UpgradeType.WEAPON),
    LEI_CHEUNG("lei", "البروفيسور لي تشيونغ", "Prof. Lei Cheung", "تعزيز مصفوفات الدروع والهيكل الفولاذي", "Reinforced Prismatic Shield Matrix", 2, UpgradeType.SHIELD)
}

class SpaceCreature(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d,
    var orientation: Quat = Quat.IDENTITY,
    val isLeviathan: Boolean,
    var hp: Float,
    val maxHp: Float,
    val scaleMeters: Float,
    var swimPhase: Float = 0f,
    var provoked: Boolean = false,
    var scanned: Boolean = false
) {
    val alive: Boolean get() = hp > 0f
}

class SpaceBarnacle(
    val id: String,
    var pos: Vec3d,
    val radiusMeters: Double = 95.0,
    val bioResource: ResourceType = ResourceType.ALIEN_RELICS,
    var harvested: Boolean = false
)

class AlienMothership(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d = Vec3d.ZERO,
    var orientation: Quat = Quat.IDENTITY,
    var hp: Float = 1600f,
    val maxHp: Float = 1600f,
    var shield: Float = 950f,
    val maxShield: Float = 950f,
    val isHostile: Boolean = false,
    var scanned: Boolean = false,
    var pulseTimer: Float = 0f
) {
    val alive: Boolean get() = hp > 0f
}

class AsteroidBase(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val faction: MajorFaction = MajorFaction.CORSAIR_CLANS,
    val radiusMeters: Double = 1400.0,
    var discovered: Boolean = false
)

enum class SpaceEntityKind {
    PIONEER_SHRINE,
    ANCIENT_BATTLEFIELD,
    DATA_TRANSMITTER,
    GUARDIAN_PILLAR
}

class SpaceMonument(
    val id: String,
    val kind: SpaceEntityKind,
    val nameAr: String,
    val nameEn: String,
    val storyAr: String,
    val storyEn: String,
    var pos: Vec3d,
    val lexiconWordsGain: Int = 4,
    var scanned: Boolean = false,
    var artifactCollected: Boolean = false
)

enum class EnvoyKind {
    PILGRIM,
    DIPLOMAT,
    TRADER_DISTRESS,
    NAMED_ACE
}

class NpcEnvoyShip(
    val id: String,
    val kind: EnvoyKind,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d = Vec3d.ZERO,
    var orientation: Quat = Quat.IDENTITY,
    val faction: MajorFaction = MajorFaction.INDEPENDENT_TRADERS,
    var orbitAngle: Float = 0f,
    var helped: Boolean = false,
    var alive: Boolean = true
)

data class GalNetNewsItem(
    val id: String,
    val headlineAr: String,
    val headlineEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val timestampLabel: String
)

enum class NpcRole(
    val titleAr: String,
    val titleEn: String,
    val portraitEmoji: String,
    val moodColor: Int
) {
    COMMANDER("قائد المحطة", "Station Commander", "👩‍🚀", 0xFF38BDF8.toInt()),
    SPY_BROKER("العميل المزدوج", "Double-Agent Spy", "🕵️", 0xFFA855F7.toInt()),
    PIRATE_WARLORD("زعيم القراصنة", "Corsair Warlord", "🏴‍☠️", 0xFFEF4444.toInt()),
    ALIEN_ENVOY("مبعوث أوريليا الفضائي", "Aurelian Alien Envoy", "👽", 0xFF2DD4BF.toInt()),
    COLONIZATION_DIRECTOR("مدير البعثة الاستعمارية", "Colonization Director", "🛰️", 0xFF34D399.toInt())
}

data class NpcDialogChoice(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val resultAr: String,
    val resultEn: String,
    val creditDelta: Int = 0,
    val repFaction: MajorFaction? = null,
    val repDelta: Int = 0,
    val lexiconGain: Int = 0,
    val grantMedicalPermit: Boolean = false,
    val clearBounties: Boolean = false,
    val colonizationStep: Boolean = false,
    val triggerSponsor: Boolean = false,
    val switchGovToDemocracy: Boolean = false
)

class SpaceStation(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val radiusMeters: Double = 1_800.0,
    val dockRangeMeters: Double = 6_500.0,
    val marketMultipliers: MutableMap<ResourceType, Float> = HashMap(),
    var faction: MajorFaction = MajorFaction.TERRAN_ALLIANCE,
    val hasBlackMarket: Boolean = false,
    var government: GovernmentType = GovernmentType.DEMOCRACY,
    // Section 9 (#401, #405, #450): Station economic identity, tier & live market state
    var specialization: StationSpecialization = StationSpecialization.INDUSTRIAL,
    var techTier: Int = 2,
    val wealthIndex: Float = 1.0f, // 0.7 poor .. 1.4 wealthy
    val stock: MutableMap<ResourceType, Int> = HashMap(), // (#401) supply available
    val demand: MutableMap<ResourceType, Int> = HashMap(), // (#401) units still wanted
    val priceHistory: MutableMap<ResourceType, MutableList<PriceHistoryPoint>> = HashMap(),
    val vault: MutableMap<ResourceType, Int> = HashMap(), // (#409) permanent storage
    val vaultGrades: MutableMap<ResourceType, OreGrade> = HashMap(),
    val blueprintsOwned: MutableSet<String> = HashSet(), // (#442) secure blueprint vault
    var dockedShipsHere: Int = 0,
    var fuelReservesPct: Float = 100f, // (#436) interconnected economy
    // Section 12 (#551-#600): station architecture, interiors & traffic
    var architecture: StationArchitecture = StationArchitecture.CYLINDER,
    var spinRpm: Float = 1.8f,
    var hasMailSlot: Boolean = true,
    var hasConcourse: Boolean = false,
    var hasObservationDeck: Boolean = false,
    var casinoAvailable: Boolean = false
) {
    var spinAngle: Float = 0f

    /**
     * (§4, #304) Economic tier 1..5 used by the regional pricing curve. Derived from
     * the station's specialisation and tech level rather than being another free
     * parameter nobody sets.
     */
    val economyTier: Int
        get() = when (specialization) {
            StationSpecialization.HIGH_TECH, StationSpecialization.TOURISM -> 5
            StationSpecialization.INDUSTRIAL, StationSpecialization.MILITARY -> 4
            StationSpecialization.EXTRACTION, StationSpecialization.MINING_OUTPOST -> 3
            StationSpecialization.AGRICULTURAL -> 2
            else -> (techTier + 1).coerceIn(1, 4)
        }

    /** (#450) Larger, more advanced stations stock more hulls. */
    fun shipAvailability(ship: ShipHullType): Boolean {
        val requiredTier = when (ship) {
            ShipHullType.VANGUARD, ShipHullType.CARGO_TUG -> 1
            ShipHullType.RACER, ShipHullType.DISPATCHER, ShipHullType.VALKYRIE -> 2
            ShipHullType.TITAN, ShipHullType.COURIER, ShipHullType.CHALLENGER, ShipHullType.PHANTOM -> 2
            ShipHullType.OMEN, ShipHullType.SAUCER -> 3
            ShipHullType.ZENITH -> 4
        }
        if (techTier < requiredTier) return false
        if (ship == ShipHullType.ZENITH) return specialization == StationSpecialization.HIGH_TECH || specialization == StationSpecialization.MILITARY
        if (ship == ShipHullType.TITAN || ship == ShipHullType.CARGO_TUG) return specialization != StationSpecialization.TOURISM
        return true
    }

    /** (#404) Append a price sample, keeping the last 7 days. */
    fun recordPrice(res: ResourceType, day: Int, price: Int) {
        val hist = priceHistory.getOrPut(res) { mutableListOf() }
        if (hist.isNotEmpty() && hist.last().day == day) hist[hist.size - 1] = PriceHistoryPoint(day, price)
        else hist.add(PriceHistoryPoint(day, price))
        while (hist.size > 7) hist.removeAt(0)
    }

    fun priceTrend(res: ResourceType): Float {
        val hist = priceHistory[res] ?: return 0f
        if (hist.size < 2) return 0f
        val first = hist.firstOrNull()?.price?.coerceAtLeast(1) ?: return 0f
        return (hist.last().price - first).toFloat() / first * 100f
    }
}

class WarpGate(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val targetSystemSeed: Long,
    val targetSystemIndex: Int,
    val glowColor: Vec3
) {
    var spinAngle: Float = 0f
    val triggerRangeMeters: Double = 7_500.0
}

class SignalBeacon(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val rewardCredits: Int,
    val rewardResource: ResourceType,
    val rewardAmount: Int,
    var salvaged: Boolean = false,
    var spinAngle: Float = 0f
) {
    val interactRangeMeters: Double = 4_800.0
}

class Asteroid(
    val id: String,
    var pos: Vec3d,
    val radiusMeters: Double,
    val variant: Int,
    val oreType: ResourceType,
    var hp: Float,
    val maxHp: Float,
    val rotAxis: Vec3,
    val rotSpeed: Float,
    var rotAngle: Float = 0f,
    var hitFlash: Float = 0f,
    var vel: Vec3d = Vec3d.ZERO,
    val isFragment: Boolean = false
) {
    val alive: Boolean get() = hp > 0f
}

class LagrangePoint(
    val id: String,
    val label: String,
    val planetId: String,
    var pos: Vec3d
)

class DebrisChunk(
    val id: String,
    var pos: Vec3d,
    var vel: Vec3d,
    val scaleMeters: Float,
    val rotAxis: Vec3,
    val rotSpeed: Float,
    var rotAngle: Float = 0f,
    var life: Float = 110f,
    val colorTint: Vec3 = Vec3(0.75f, 0.72f, 0.76f)
)

class DeployedProbe(
    val id: String,
    var pos: Vec3d,
    var vel: Vec3d,
    var orientation: Quat,
    var life: Float = 38f,
    var scanDone: Boolean = false
)

class ShockwaveRing(
    val origin: Vec3d,
    var radiusMeters: Double,
    val speedMps: Double,
    var life: Float,
    val maxLife: Float,
    val color: Vec3
)

enum class EnemyAiState {
    PATROL,
    ENGAGE,
    EVADE,
    /** (§5, #406) Too weak to win — running, not fighting. */
    RETREAT,
    /** (§5, #406) Disengaging to regroup before committing again. */
    DISENGAGE,
    /** (§5, #407) Moving to help a wingman instead of chasing the player. */
    SUPPORT,
    /** (§5, #412) Holding the long-range band for a railgun. */
    STRAFE
}

enum class SubTargetSystem(val nameAr: String, val nameEn: String) {
    HULL("الهيكل العام", "Main Hull"),
    ENGINES("المحركات الدافعة", "Thruster Engines"),
    SHIELDS("مولد الدروع", "Shield Generator"),
    WEAPONS("نقاط التسليح", "Weapon Hardpoints")
}

enum class ShipPaintJob(val id: String, val nameAr: String, val nameEn: String, val r: Float, val g: Float, val b: Float) {
    STANDARD("standard", "رمادي التيتانيوم", "Titanium Standard", 1.0f, 1.0f, 1.0f),
    CRIMSON_ACE("crimson", "أحمر قرمزي قتالي", "Crimson Interceptor", 1.25f, 0.58f, 0.52f),
    COBALT_NAVY("cobalt", "أزرق كوبالت أسطولي", "Cobalt Fleet Navy", 0.58f, 0.84f, 1.28f),
    GOLD_IMP("gold", "طلاء ذهبي إمبراطوري", "Imperial Gold", 1.32f, 1.08f, 0.45f),
    STEALTH_MATTE("stealth", "أسود فحمي شبحي", "Matte Carbon Stealth", 0.34f, 0.36f, 0.42f)
}

enum class ThrusterColor(val id: String, val nameAr: String, val nameEn: String, val r: Float, val g: Float, val b: Float) {
    CYAN("cyan", "بلازما سماوي", "Cyan Plasma", 0.25f, 0.85f, 1.0f),
    CRIMSON("crimson", "أيون قرمزي", "Crimson Ion", 1.0f, 0.24f, 0.18f),
    GOLD("gold", "شمس ذهبي", "Solar Gold", 1.0f, 0.82f, 0.20f),
    EMERALD("emerald", "زمردي فائق", "Emerald Fusion", 0.20f, 1.0f, 0.55f)
}

enum class ShieldClass(val id: String, val nameAr: String, val nameEn: String, val capMult: Float, val regenMult: Float, val wattCost: Int) {
    STANDARD("std", "درع متوازن قياسي", "Standard Shield", 1.0f, 1.0f, 220),
    BI_WEAVE("biweave", "درع سريع الشحن (Bi-Weave)", "Bi-Weave Fast Regen", 0.78f, 2.25f, 180),
    PRISMATIC("prismatic", "درع منشوري فائق المتانة", "Prismatic Heavy Matrix", 1.48f, 0.62f, 320)
}

enum class ArmorComposite(val id: String, val nameAr: String, val nameEn: String, val hullMult: Float, val massMult: Double, val heatResist: Float) {
    STANDARD("std", "فولاذ فضائي قياسي", "Standard Alloy", 1.0f, 1.0, 1.0f),
    LIGHTWEIGHT("light", "سبائك خفيفة عالية المناورة", "Lightweight Composite", 0.88f, 0.84, 1.0f),
    MILITARY("military", "تدريع عسكري معزز", "Military Grade Composite", 1.45f, 1.18, 0.90f),
    THERMAL_MIRRORED("thermal", "درع عاكس للإشعاع والحرارة", "Mirrored Thermal Armor", 1.15f, 1.06, 0.60f)
}

enum class WeaponMountMode(val id: String, val nameAr: String, val nameEn: String, val dmgMult: Float) {
    GIMBALLED("gimballed", "توجيه حر (Gimballed)", "Gimballed Auto-Track", 1.0f),
    FIXED("fixed", "مدفع ثابت فائق الضرر (Fixed)", "Fixed High-DPS", 1.28f),
    TURRETED("turreted", "برج 360° آلي (Turret)", "360° Auto Turret", 0.82f)
}

enum class FireGroup(val nameAr: String, val nameEn: String) {
    GROUP_1("المجموعة 1 (ليزر/صاروخ)", "Group 1 (Laser/Missile)"),
    GROUP_2("المجموعة 2 (تشويش EMP/ثقيل)", "Group 2 (EMP/Overcharge)")
}

enum class WeaponType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val price: Int,
    val isThermal: Boolean,
    val isKinetic: Boolean,
    val speedMps: Double,
    val dmgMult: Float,
    val heatCost: Float,
    val fireRateMult: Float
) {
    PULSE_LASER("pulse", "ليزر نبضي حراري", "Pulse Laser", 0, true, false, 9_500.0, 1.0f, 2.5f, 1.0f),
    BEAM_LASER("beam", "ليزر إشعاعي مستمر", "Beam Laser", 950, true, false, 11_000.0, 0.78f, 3.8f, 0.45f),
    BURST_LASER("burst", "ليزر انفجاري ثلاثي", "Burst Laser", 1_150, true, false, 9_800.0, 0.65f, 3.2f, 1.15f),
    MULTI_CANNON("multicannon", "مدفع رشاش متعدد السبطانات", "Multi-Cannon", 850, false, true, 7_800.0, 1.15f, 1.0f, 0.58f),
    RAILGUN("railgun", "مدفع ريلغن حركي خارق", "Railgun (Long Range)", 1_850, false, true, 24_000.0, 2.35f, 9.5f, 2.2f),
    PLASMA_ACCEL("plasma", "مسرّع البلازما الحراري-الحركي", "Plasma Accelerator", 2_100, true, true, 4_800.0, 2.85f, 11.0f, 2.4f),
    FRAG_CANNON("frag", "مدفع الشظايا القريب", "Fragmentation Cannon", 1_250, false, true, 6_400.0, 0.85f, 2.2f, 1.35f),
    EMP_CANNON("emp", "مدفع تعطيل EMP", "EMP Disruption Cannon", 1_650, true, false, 8_600.0, 0.80f, 5.5f, 1.7f),
    REPULSOR_BEAM("repulsor", "شعاع الجاذبية العكسية", "Repulsor Gravity Beam", 1_550, false, true, 12_500.0, 0.60f, 4.0f, 1.3f)
}

enum class OrdnanceType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val price: Int
) {
    HOMING_MISSILE("homing", "صاروخ موجه قياسي", "Homing Missile", 0),
    PHOTON_TORPEDO("torpedo", "طوربيد فوتوني ثقيل", "Photon Torpedo", 950),
    SHIELD_BREAKER("shield_breaker", "طوربيد كاسر للدروع", "Shield-Breaker Torpedo", 1_150),
    SWARM_MISSILE("swarm", "صاروخ عنقودي (6 رؤوس)", "Swarm Cluster Missile", 1_450),
    SPACE_MINE("mine", "لغم فضائي متفجر", "Space Mine Launcher", 750),
    GRAVITY_BOMB("grav_bomb", "قنبلة جاذبية (إبطاء 1كم)", "Tactical Gravity Bomb", 1_300),
    BOARDING_POD("boarding", "كبسولة اقتحام وسيطرة", "Marine Boarding Pod", 1_700)
}

enum class EnemyRank(val tagAr: String, val tagEn: String, val badgeColor: Int) {
    NOVICE("مبتدئ", "NOVICE", 0xFF94A3B8.toInt()),
    VETERAN("مخضرم", "VETERAN", 0xFFFACC15.toInt()),
    ELITE("نخبة", "ELITE", 0xFFF97316.toInt()),
    SNIPER("قناص", "SNIPER", 0xFFC084FC.toInt()),
    BOSS("زعيم", "BOSS", 0xFFFF1E56.toInt()),
    CAPITAL("بارجة عملاقة", "CAPITAL", 0xFFEF4444.toInt()),
    SENTINEL("حارس أثري", "SENTINEL", 0xFF22D3EE.toInt()),
    ALLY_PATROL("دورية حليفة", "ALLY", 0xFF34D399.toInt()),
    SECURITY("أمن النظام", "SECURITY", 0xFF38BDF8.toInt())
}

enum class EnemyFaction {
    PIRATE, ALLIED_PATROL, SECURITY, SENTINEL
}

/**
 * (§5, #404) How a specific ship fights. Before this, every enemy ran the same state
 * machine with the same fire interval and the same range, so "veteran" and "elite" were
 * only labels on a health bar.
 */
enum class CombatDoctrine(val preferredBand: CombatBand, val fireIntervalSec: Float, val retreatAtStrength: Float) {
    /** Close in and keep shooting; the common raider. */
    BRAWLER(CombatBand.CLOSE, 1.25f, 0.18f),
    /** Holds the medium band, uses cover, disengages early. */
    SKIRMISHER(CombatBand.MEDIUM, 1.6f, 0.34f),
    /** Stays at long range with the railgun and never brawls. */
    SNIPER(CombatBand.LONG, 2.1f, 0.28f),
    /** Launches salvos and reloads out of range. */
    MISSILE_BOAT(CombatBand.MEDIUM, 3.4f, 0.4f),
    /** Never retreats, ignores heat warnings. */
    BERSERKER(CombatBand.POINT_BLANK, 0.85f, 0.05f),
    /** Capital ship: slow, heavy, fires constantly. */
    CAPITAL(CombatBand.MEDIUM, 0.55f, 0f),
    /** Security force: disciplined, breaks off at low strength to call backup. */
    PEACEKEEPER(CombatBand.MEDIUM, 1.4f, 0.3f)
}

enum class WingmanCommand(val nameAr: String, val nameEn: String) {
    ATTACK_TARGET("هاجم هدفي", "ATK TGT"),
    DEFEND_PLAYER("احمِ سفينتي", "DEFEND"),
    HOLD_FORMATION("تشكيل V", "FORM V"),
    RETREAT("تراجع", "RETREAT")
}

class HighWakeAnomaly(
    val id: String,
    val pos: Vec3d,
    val targetSystemIndex: Int,
    val fugitiveNameAr: String,
    val fugitiveNameEn: String,
    val bountyBonus: Int,
    var scanned: Boolean = false,
    var life: Float = 90f
)

class DeployedMineOrHazard(
    val id: String,
    val pos: Vec3d,
    val isGravityBomb: Boolean,
    val radiusMeters: Double,
    var life: Float = 28f
)

class DecoyCountermeasure(
    var pos: Vec3d,
    var vel: Vec3d,
    val isFlare: Boolean,
    var life: Float = 6.0f
)

class ShipFighterDrone(
    var active: Boolean = false,
    var pos: Vec3d = Vec3d.ZERO,
    var vel: Vec3d = Vec3d.ZERO,
    var orientation: Quat = Quat.IDENTITY,
    var fireCooldown: Float = 0f,
    var hp: Float = 80f
)

class EnemyShip(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d = Vec3d.ZERO,
    var orientation: Quat = Quat.IDENTITY,
    var hp: Float,
    val maxHp: Float,
    var shield: Float,
    val maxShield: Float,
    val scaleMeters: Float = 14f,
    val isBoss: Boolean = false,
    val bountyCredits: Int = 250,
    val homeAnchor: Vec3d = pos,
    var aiState: EnemyAiState = EnemyAiState.PATROL,
    var fireCooldown: Float = 1.2f,
    var hitFlash: Float = 0f,
    var patrolAngle: Float = 0f,
    var prevVel: Vec3d = Vec3d.ZERO,
    var accel: Vec3d = Vec3d.ZERO,
    val subMaxHp: Float = maxHp * 0.45f,
    var enginesHp: Float = maxHp * 0.45f,
    var shieldsGenHp: Float = maxHp * 0.45f,
    var weaponsHp: Float = maxHp * 0.45f,
    val faction: EnemyFaction = EnemyFaction.PIRATE,
    val rank: EnemyRank = if (isBoss) EnemyRank.BOSS else if (bountyCredits >= 450) EnemyRank.ELITE else if (bountyCredits >= 300) EnemyRank.VETERAN else EnemyRank.NOVICE,
    val isCapitalShip: Boolean = false,
    val isSniper: Boolean = false,
    var bossPhase: Int = 1,
    var chaffCooldown: Float = 8f,
    var chaffActiveTimer: Float = 0f,
    var scbCooldown: Float = 14f,
    var empDisabledTimer: Float = 0f,
    var dragSlowTimer: Float = 0f,
    var cargoDemanded: Boolean = false,
    var demandAccepted: Boolean = false,
    var surrendered: Boolean = false,
    var spinOutAngle: Float = 0f,
    var weakPointFlash: Float = 0f,
    /** (§5, #404, #410) Behavioural doctrine; two raiders no longer fly the same machine. */
    var doctrine: CombatDoctrine = CombatDoctrine.BRAWLER,
    /** (§5, #410) Current heat, respected the same way the player's is. */
    var heat: Float = 0f,
    /** (§5, #403) Level this ship was actually built at. */
    val combatLevel: Int = 1,
    /** (§5, #408, #409) Missiles in the tube and time to reload. */
    var missileSalvo: Int = 0,
    var missileReloadTimer: Float = 0f,
    /** (§5, #407) Wingman this ship will move to support. */
    var wingmanId: String? = null
) {
    val alive: Boolean get() = hp > 0f && !surrendered
    val isHostileToPlayer: Boolean get() = faction == EnemyFaction.PIRATE || faction == EnemyFaction.SENTINEL
    val enginesDisabled: Boolean get() = enginesHp <= 0f
    val shieldsDisabled: Boolean get() = shieldsGenHp <= 0f
    val weaponsDisabled: Boolean get() = weaponsHp <= 0f
}

class WingmanDrone(
    var owned: Boolean = false,
    var level: Int = 1,
    var pos: Vec3d = Vec3d.ZERO,
    var vel: Vec3d = Vec3d.ZERO,
    var orientation: Quat = Quat.IDENTITY,
    var fireCooldown: Float = 0f,
    var missileCooldown: Float = 0f,
    var orbitPhase: Float = 0f,
    var command: WingmanCommand = WingmanCommand.DEFEND_PLAYER,
    var squadCount: Int = 1
)

class Projectile(
    var pos: Vec3d,
    var vel: Vec3d,
    val isPlayer: Boolean,
    val isMissile: Boolean,
    val targetEnemyId: String?,
    var damage: Float,
    var life: Float,
    val color: Vec3,
    val isThermal: Boolean = !isMissile,
    val isKinetic: Boolean = isMissile,
    val isEmp: Boolean = false,
    val isRepulsor: Boolean = false,
    val isSwarmParent: Boolean = false,
    val isTorpedo: Boolean = false,
    val isShieldBreaker: Boolean = false,
    val isDragMunition: Boolean = false,
    val isMiningBeam: Boolean = false,
    val isThermalShock: Boolean = false,
    val sourceFaction: EnemyFaction = EnemyFaction.PIRATE
)

class LootPod(
    val id: String,
    var pos: Vec3d,
    var vel: Vec3d,
    val resourceType: ResourceType?,
    val resourceAmount: Int,
    val credits: Int,
    var life: Float = 65f,
    var spinAngle: Float = 0f
)

enum class MissionType {
    BOUNTY, MINE, SCAN_PLANET, DELIVERY
}

data class Mission(
    val id: String,
    val type: MissionType,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val targetSystemIndex: Int,
    val targetCount: Int,
    var progress: Int = 0,
    val rewardCredits: Int,
    val rewardXp: Int,
    var accepted: Boolean = false,
    var claimed: Boolean = false,
    /** (§4, #387, #398) Contract difficulty 1-5; drives payout and failure consequences. */
    var difficulty: Int = 3,
    /** (§4, #317, #354) Delivery window in hours; a fast run earns a premium. */
    var deadlineHours: Float = 48f,
    /** (§4, #325, #328) Chain this contract unlocks when completed, if any. */
    var unlocksMissionId: String? = null,
    /** (§4, #329) Delivery contracts require the goods in the hold before acceptance. */
    var requiredResource: ResourceType? = null,
    var requiredTons: Int = 0
) {
    val isCompleted: Boolean get() = progress >= targetCount
    /** (§4, #326) Long-horizon contracts are weekly, not instant. */
    val isLongHorizon: Boolean get() = deadlineHours >= 168f
}

data class StarSummary(
    val seed: Long,
    val storyIndex: Int,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val spectralClass: String,
    val starKind: StarKind,
    val dangerLevel: Int,
    val galPosLy: Vec3d,
    val sunRadiusMeters: Double,
    val starCoreColor: Vec3,
    val starEdgeColor: Vec3,
    val sunLightColor: Vec3,
    val nebulaA: Vec3,
    val nebulaB: Vec3,
    val tempKelvin: Int = 5778,
    val massSolar: Double = 1.0,
    val luminositySolar: Double = 1.0,
    val ageBillionYears: Double = 4.6,
    val controllingFaction: MajorFaction = MajorFaction.TERRAN_ALLIANCE,
    val econState: SystemEconState = SystemEconState.BOOM,
    val lawLevel: SystemLawLevel = SystemLawLevel.STANDARD,
    val requiresPermit: Boolean = false,
    val permitFaction: MajorFaction? = null
)

class StarSystem(
    val index: Int,
    val seed: Long,
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val spectralClass: String,
    val starKind: StarKind,
    val dangerLevel: Int,
    val galPosLy: Vec3d,
    val starCoreColor: Vec3,
    val starEdgeColor: Vec3,
    val sunLightColor: Vec3,
    val sunRadiusMeters: Double,
    val nebulaA: Vec3,
    val nebulaB: Vec3,
    val planets: MutableList<Planet>,
    val stations: MutableList<SpaceStation>,
    val warpGates: MutableList<WarpGate>,
    val asteroids: MutableList<Asteroid>,
    val enemies: MutableList<EnemyShip>,
    val companionStar: CompanionStar? = null,
    val signalBeacons: MutableList<SignalBeacon> = mutableListOf(),
    val comets: MutableList<ActiveComet> = mutableListOf(),
    val wormholes: MutableList<NaturalWormhole> = mutableListOf(),
    val nebulaClouds: MutableList<LocalNebulaCloud> = mutableListOf(),
    val supernovaShell: SupernovaShellType = SupernovaShellType.NONE,
    val supernovaRadiusMeters: Double = 0.0,
    val cepheidPeriodSec: Float = 0f,
    val cepheidAmplitude: Float = 0f,
    val hasDysonStructure: Boolean = false,
    val lagrangePoints: MutableList<LagrangePoint> = mutableListOf(),
    val tempKelvin: Int = 5778,
    val massSolar: Double = 1.0,
    val luminositySolar: Double = 1.0,
    val ageBillionYears: Double = 4.6,
    val megaType: StarMegastructureType = if (hasDysonStructure) StarMegastructureType.DYSON_SPHERE else StarMegastructureType.NONE,
    val solarSails: MutableList<SolarSailShip> = mutableListOf(),
    val plasmaBlobs: MutableList<EjectedPlasmaBlob> = mutableListOf(),
    val novaThreatActive: Boolean = starKind == StarKind.NOVA_REMNANT,
    val binaryPulsarPartner: Boolean = false,
    val hasZodiacalDust: Boolean = true,
    val starRadioFreqHz: Float = 220f,
    var novaBurstTimer: Float = 18f,
    var gammaBurstTimer: Float = 26f,
    var pulsarBeamAngle: Float = 0f,
    // Section 8: Factions, Economy, Laws & Intelligent Life
    var controllingFaction: MajorFaction = MajorFaction.TERRAN_ALLIANCE,
    var econState: SystemEconState = SystemEconState.BOOM,
    val lawLevel: SystemLawLevel = SystemLawLevel.STANDARD,
    var government: GovernmentType = GovernmentType.DEMOCRACY,
    val pirateClanNameAr: String = "عشيرة الذئب القرمزي",
    val pirateClanNameEn: String = "Crimson Wolf Clan",
    val requiresPermit: Boolean = false,
    val permitFaction: MajorFaction? = null,
    var forbiddenResources: List<ResourceType> = emptyList(),
    var atBorderWarWith: MajorFaction? = null,
    val festivalRaceActive: Boolean = false,
    val spaceCreatures: MutableList<SpaceCreature> = mutableListOf(),
    val spaceBarnacles: MutableList<SpaceBarnacle> = mutableListOf(),
    val motherships: MutableList<AlienMothership> = mutableListOf(),
    val asteroidBases: MutableList<AsteroidBase> = mutableListOf(),
    val monuments: MutableList<SpaceMonument> = mutableListOf(),
    val envoyShips: MutableList<NpcEnvoyShip> = mutableListOf(),
    // Section 9: Trade, Industry & Station Economy runtime state
    val tradeRoutes: MutableList<TradeRouteSuggestion> = mutableListOf(),
    val auctions: MutableList<AuctionLot> = mutableListOf(),
    val marketSieges: MutableList<MarketSiege> = mutableListOf(),
    val giantHaulers: MutableList<GiantTradeHauler> = mutableListOf(),
    val refuelJobs: MutableList<RefuelJob> = mutableListOf(),
    val rareGoodsMarket: MutableList<RareGood> = mutableListOf(),
    val haulContracts: MutableList<HaulContract> = mutableListOf(),
    val courierContracts: MutableList<CourierContract> = mutableListOf(),
    val stockMarket: MutableMap<StockSector, StockListing> = HashMap(),
    var haulOffersSeeded: Boolean = false,
    var courierOffersSeeded: Boolean = false,
    var marketDay: Int = 1,
    var stationFuelShortage: Boolean = false,
    // Section 10: Advanced Mining & Resource Extraction runtime state
    val asteroidInteriors: MutableMap<String, AsteroidInterior> = HashMap(),
    val extractionClassByAsteroid: MutableMap<String, AsteroidClass> = HashMap(),
    val gasGiantPockets: MutableList<GasGiantPocket> = mutableListOf(),
    val subsurfacePockets: MutableList<SubsurfacePocket> = mutableListOf(),
    val neutronDebrisDisks: MutableList<NeutronDebrisDisk> = mutableListOf(),
    val miningTrucks: MutableList<MiningTruck> = mutableListOf(),
    val warpGateMiningBeacons: MutableList<MiningBeacon> = mutableListOf(),
    // Section 11: Scientific Research, Survey & Astronomy runtime state
    var metallicity: Float = 0.019f,
    var gravitationalWaveCount: Int = 0,
    val bodyScienceProfiles: MutableMap<String, BodyScienceProfile> = HashMap(),
    val orreryBodies: MutableList<OrreryBody> = mutableListOf(),
    val constellations: MutableList<ConstellationView> = mutableListOf(),
    val observatoryArchives: MutableList<ObservatoryArchive> = mutableListOf(),
    val anomalySites: MutableList<ScienceSignal> = mutableListOf(),
    var habitableZoneInnerAu: Double = 0.95,
    var habitableZoneOuterAu: Double = 1.37,
    var extractionSiteTier: ExtractionSiteTier = ExtractionSiteTier.LOW,
    val miningBeacons: MutableList<MiningBeacon> = mutableListOf(),
    val rivalMiners: MutableList<RivalMiner> = mutableListOf(),
    val salvageWrecks: MutableList<SalvageWreck> = mutableListOf(),
    val dustClouds: MutableList<AsteroidDustCloud> = mutableListOf(),
    // Section 12: Space Stations & Living Megastructures runtime state
    val megastructures: MutableList<Megastructure> = mutableListOf(),
    val graveyards: MutableList<GraveyardSite> = mutableListOf(),
    val containmentFacilities: MutableList<ContainmentFacility> = mutableListOf(),
    val penalColonies: MutableList<PenalColony> = mutableListOf(),
    val orbitalShipyards: MutableList<OrbitalShipyard> = mutableListOf(),
    val radioArrays: MutableList<RadioDishArray> = mutableListOf(),
    val asteroidSettlements: MutableList<AsteroidSettlement> = mutableListOf(),
    val fuelDepots: MutableList<FuelDepot> = mutableListOf(),
    val approachBeacons: MutableList<ApproachBeacon> = mutableListOf(),
    val defenceTowers: MutableList<DefenceTower> = mutableListOf(),
    val cargoArms: MutableList<CargoArm> = mutableListOf(),
    val emergencies: MutableList<StationEmergency> = mutableListOf(),
    val solarMirrorWings: MutableList<SolarMirrorWing> = mutableListOf(),
    val bioHazardLabs: MutableList<BioHazardLab> = mutableListOf(),
    val hyperlaneRings: MutableList<HyperlaneRing> = mutableListOf(),
    val vonNeumannFoundries: MutableList<VonNeumannFoundry> = mutableListOf(),
    val derelictGenerators: MutableList<DerelictGenerator> = mutableListOf(),
    val subspaceRelays: MutableList<SubspaceRelay> = mutableListOf(),
    val gasTankFarms: MutableList<GasTankFarm> = mutableListOf(),
    val magneticDockWings: MutableList<MagneticDockWing> = mutableListOf(),
    val raceCourses: MutableList<StationRaceCourse> = mutableListOf(),
    val stationPopulations: MutableList<StationPopulationState> = mutableListOf(),
    val constructionProjects: MutableList<StationConstructionProject> = mutableListOf(),
    val stationPads: MutableMap<String, MutableList<LandingPad>> = HashMap(),
    // Section 13: Navigation AI & Living Space Traffic (601-650)
    val trafficVessels: MutableList<TrafficVessel> = mutableListOf(),
    val wakeClouds: MutableList<WakeCloud> = mutableListOf(),
    val radioChatters: MutableList<RadioChatter> = mutableListOf(),
    val trafficIncidents: MutableList<TrafficIncident> = mutableListOf(),
    val ghostContacts: MutableList<GhostContact> = mutableListOf(),
    val rivalCaptains: MutableList<RivalCaptain> = mutableListOf(),
    var trafficFlow: TrafficFlowState = TrafficFlowState(),
    var gateQueueSize: Int = 0,
    var gateQueueTimer: Float = 0f,
    var fleetCelebrationActive: Boolean = false,
    var celebrationTimer: Float = 0f,
    var sectorWarWinner: MajorFaction? = null,
    var orbitalLaneDayHour: Float = 8f,
    var lootDebrisCount: Int = 0,
    var aiSkill: AiSkillProfile = AiSkillProfile(1, 55, 45, 30, 1.1f, 15),
    // Section 14: Story, Narrative & Branching Missions (651-700)
    val storyEncounters: MutableList<SpaceEncounter> = mutableListOf(),
    val blackBoxLogs: MutableList<BlackBoxLog> = mutableListOf(),
    val cantinaRumors: MutableList<CantinaRumor> = mutableListOf(),
    val historicRelics: MutableList<HistoricRelic> = mutableListOf(),
    val inboxMessages: MutableList<InboxMessage> = mutableListOf(),
    val cinematics: MutableList<CinematicScene> = mutableListOf()
) {
    val sunPos: Vec3d = Vec3d.ZERO

    fun scientificStarReport(lang: Language): String {
        val mStr = String.format("%.2f M☉", massSolar)
        val lStr = if (luminositySolar >= 100.0) String.format("%.0f L☉", luminositySolar) else String.format("%.3f L☉", luminositySolar)
        val ageStr = String.format("%.2f Gyr", ageBillionYears)
        val hrClass = when {
            starKind == StarKind.BLACK_HOLE -> Localization.text(lang, "تفرد ثقالي / ثقب أسود", "Singularity / Black Hole")
            starKind == StarKind.QUASAR -> Localization.text(lang, "كوازار نسبي نشط", "Relativistic Active Quasar")
            starKind == StarKind.PULSAR -> Localization.text(lang, "نجم نيوتروني نابض", "Neutron Pulsar")
            starKind == StarKind.MAGNETAR -> Localization.text(lang, "مغناطير فائق المجال", "Extreme Magnetar")
            starKind == StarKind.WHITE_DWARF -> Localization.text(lang, "قزم أبيض متحلل (H-R أسفل اليسار)", "Degenerate White Dwarf (H-R Lower Left)")
            starKind == StarKind.RED_SUPERGIANT -> Localization.text(lang, "عملاق أحمر فائق (H-R أعلى اليمين)", "Red Supergiant (H-R Top Right)")
            starKind == StarKind.BROWN_DWARF -> Localization.text(lang, "قزم بني منخفض الكتلة", "Sub-Stellar Brown Dwarf")
            starKind == StarKind.CARBON_STAR -> Localization.text(lang, "نجم كربوني غني بالغبار", "Dusty Carbon Star (C-Type)")
            starKind == StarKind.BLACK_DWARF -> Localization.text(lang, "قزم أسود كربوني متبلور", "Crystalline Black Dwarf Remnant")
            starKind == StarKind.NOVA_REMNANT -> Localization.text(lang, "نجم متفجر مستعر دوري", "Periodic Nova Instability")
            spectralClass.startsWith("O") || spectralClass.startsWith("B") -> Localization.text(lang, "عملاق أزرق ساطع (H-R أعلى اليسار)", "Blue Luminous Star (H-R Top Left)")
            else -> Localization.text(lang, "التسلسل الرئيسي H-R", "Main Sequence (H-R Diagram)")
        }
        val megaStr = if (megaType != StarMegastructureType.NONE) " | ⚙ ${Localization.text(lang, megaType.nameAr, megaType.nameEn)}" else ""
        return Localization.text(
            lang,
            "تصنيف H-R: $hrClass ($spectralClass)\nالحرارة: ${tempKelvin}K | الكتلة: $mStr | السطوع: $lStr\nالعمر: $ageStr | التردد الراديوي: ${starRadioFreqHz.toInt()} Hz$megaStr",
            "H-R Class: $hrClass ($spectralClass)\nTemp: ${tempKelvin}K | Mass: $mStr | Lum: $lStr\nAge: $ageStr | Radio Freq: ${starRadioFreqHz.toInt()} Hz$megaStr"
        )
    }

    fun starGravitationalMu(): Double = when (starKind) {
        StarKind.BLACK_HOLE, StarKind.QUASAR -> 1.327e20 * 120.0
        StarKind.RED_SUPERGIANT -> 1.327e20 * 14.0
        else -> 1.327e20 * (sunRadiusMeters / AstronomicalUnits.SUN_RADIUS_METERS).coerceAtLeast(0.4)
    }
}

class PlayerState {
    var pos: Vec3d = Vec3d.ZERO
    var vel: Vec3d = Vec3d.ZERO
    var orientation: Quat = Quat.IDENTITY

    var galPosLy: Vec3d = Vec3d(0.0, 22.0, 26_000.0)
    var currentSystemSeed: Long = 1001L
    var currentSystemIndex: Int = 0

    var supercruiseActive: Boolean = false
    var autopilotActive: Boolean = false
    var powerFocus: PowerFocus = PowerFocus.BALANCED
    var heat: Float = 18f
    var scoopingFuel: Boolean = false

    // ---- Section 2 physics telemetry (#104, #111, #137-#141) ----
    /** Closing speed of the most recent hull impact, m/s. */
    var lastImpactSpeedMps: Double = 0.0
    /** Radiation dose accumulated from pulsars/magnetars this session, arbitrary units. */
    var radiationDose: Float = 0f
    /** (0..3) human-tolerance band from the current g-load. */
    var gForceBand: Int = 0
    /** Seconds remaining on the shared FSD cooldown (#136). */
    var fsdCooldownSec: Float = 0f
    /** (#175) True while the platform reports the device is on a charger. */
    var batteryCharging: Boolean = false
    /** (#173) True while this app holds audio focus. */
    var audioFocusGranted: Boolean = false
    /** (#107) Live supercruise ceiling for the current gravity well, m/s. */
    var supercruiseCeilingMps: Double = 0.0
    /** (#126) Energy gained from the last gravity assist, J/kg. */
    var lastSlingshotDeltaJPerKg: Double = 0.0
    /** (#126) Number of gravity assists performed this run. */
    var slingshotsPerformed: Int = 0
    /** (#160) Distance the autopilot still has to close, metres. */
    var autopilotTargetDistance: Double = 0.0
    /** (#108) Speed-aware hold distance the autopilot will stop at, metres. */
    var autopilotApproachHoldMeters: Double = 0.0
    /** (§4, #363) Auditable trade ledger — the last transactions, not just totals. */
    val tradeLedger: MutableList<TradeLedgerEntry> = mutableListOf()
    /** (§4, #306) Real money sinks, tracked so the balance sheet is honest. */
    var upkeepPaidTotal: Long = 0L
    var donatedCreditsToday: Long = 0L
    /** (§4, #307) Station fees deducted per docking. */
    var dockingFeesPaidTotal: Long = 0L
    /** (§4, #319, #320) Smuggling capability the scan model consults. */
    var smugglingCompartmentOwned: Boolean = false
    /** (§4, #330) Crew carried; feeds upkeep and passenger capacity. */
    var crewCount: Int = 1
    /** (§4, #387) Total paid out across graded contracts. */
    var totalCommissionEarned: Long = 0L
    /** (§4, #392, #393) Failure history, so a lost contract leaves a trace. */
    val failedMissions: MutableList<FailedMissionRecord> = mutableListOf()
    /** (§4) Commission actually paid to stations, a real money sink. */
    var commissionPaidTotal: Long = 0L
    /** (§4, #366) Daily market allowance tracking. */
    var dailyTradedTons: Int = 0
    var dailyBoughtTons: Int = 0
    var dailySoldTons: Int = 0
    var tradedVolumeByResource: MutableMap<String, Int> = HashMap()
    /** (#236, #237) Hand-drawn HUD text scale. */
    var hudTextScale: Float = 1f
    /** (#202) Set when a backend change was requested so the Activity can react. */
    var backendSwitchRequested: Boolean = false
    /** (#300) Worst frame time observed across a system transition, ms. */
    var transitionWorstHitchMs: Float = 0f
    var transitionsMeasured: Int = 0
    /** (#217) LOD-table estimate, kept separate from the measured submission count. */
    var lodEstimatedTriangles: Int = 0
    /** (#179) Set by onTrimMemory/onLowMemory; cleared after the visual tier is shed. */
    var lowMemoryFlag: Boolean = false

    var hullType: ShipHullType = ShipHullType.VANGUARD
    val upgrades: MutableMap<UpgradeType, Int> = HashMap<UpgradeType, Int>().apply {
        UpgradeType.entries.forEach { put(it, 1) }
    }

    /**
     * (#78) Safe upgrade read. The map is a plain HashMap that a save loaded from an
     * older schema can miss a key from; the old `upgrades[type]!!` turned that into an
     * instant NPE in the middle of the flight loop.
     */
    fun upgradeLevel(type: UpgradeType): Int = upgrades[type] ?: 1
    val unlockedShips: MutableSet<ShipHullType> = hashSetOf(ShipHullType.VANGUARD)

    var hull: Float = 120f
    var shield: Float = 90f
    var fuel: Float = 100f
    val maxFuel: Float = 100f

    var credits: Int = 1200
    var xp: Int = 0
    var level: Int = 1

    var missiles: Int = 4
    // ---- §5 combat state that used to live only in the HUD ----
    /** (§5, #474) Missiles reload on a timer instead of refilling for free. */
    var missileReloadTimer: Float = 0f
    /** (§5, #446, #447) Selected target subsystem — aiming at an engine now does something. */
    var aimedSubsystem: SubTargetSystem = SubTargetSystem.HULL
    /** (§5, #495) Aim assist tolerance, 0 = off. */
    var aimAssistLevel: Int = 0
    /** (§5, #491) Consecutive engagements since the player last docked or rested. */
    var engagementsSinceBreak: Int = 0
    /** (§5, #491) Minutes of continuous play in this session. */
    var minutesPlayedThisSession: Float = 0f
    /** (§5, #494) Tutorial hints already shown. */
    val tutorialHintsSeen: MutableSet<String> = HashSet()
    /** (§5, #465, #466) Times the player fired inside a station no-fire zone. */
    var noFireZoneViolations: Int = 0
    /** (§5, #484) Arena rating used for matchmaking and payout. */
    var arenaRating: Int = 1000
    /** (§5, #452) Why the last target lock ended, shown to the player. */
    var lockLossReason: String = ""
    var laserCooldown: Float = 0f
    var missileCooldown: Float = 0f
    var shieldRegenDelay: Float = 0f
    var hitFlash: Float = 0f

    val cargo: MutableMap<ResourceType, Int> = HashMap()

    // Galactic Exploration Codex stats
    var totalLyTraveled: Double = 0.0
    val visitedSeeds: MutableSet<Long> = hashSetOf(1001L)
    var planetsScannedCount: Int = 0
    var enemiesDefeatedCount: Int = 0
    var signalsRescuedCount: Int = 0
    var cometsHarvestedCount: Int = 0
    var wormholesTraversedCount: Int = 0
    var insideIonCloud: Boolean = false
    var radiationAlert: Boolean = false
    var magnetarJamTimer: Float = 0f

    // Section 2: Newtonian Physics, 6-DoF Angular Momentum & Orbital Telemetry
    var angularVel: Vec3 = Vec3.ZERO
    var currentGravityAccel: Vec3d = Vec3d.ZERO
    var gForceStrain: Float = 0f
    var timeDilationFactor: Double = 1.0
    var oberthBonusPct: Int = 0
    var aerobrakingActive: Boolean = false
    var signalBlackout: Boolean = false
    var ringDustDrag: Boolean = false
    var coldBatteryPenalty: Boolean = false
    var tidalStressAlert: Boolean = false
    var rocheLimitAlert: Boolean = false
    var fuelPurgeCooldown: Float = 0f
    var probeCooldown: Float = 0f
    var solarPanelsBroken: Boolean = false
    var thermalScannerActive: Boolean = false
    var orbitPrediction: OrbitPrediction? = null

    // Section 5: Advanced Stars, Pulsar Supercharge, Heat Sinks & Radiation Telemetry
    var fsdSupercharge: Float = 1.0f
    var heatSinkCharges: Int = 3
    var heatSinkCooldown: Float = 0f
    var solarCollectorsActive: Boolean = false
    var eclipseShielded: Boolean = false
    var inExclusionZone: Boolean = false
    var radiationFluxWatts: Double = 0.0
    var pulsarBeamHit: Boolean = false
    var starRadioTimer: Float = 0f

    // Section 6: Ship Subsystems, Engineering, Customization, Canopy & Fleet Carrier
    var targetSubSystem: SubTargetSystem = SubTargetSystem.HULL
    var paintJob: ShipPaintJob = ShipPaintJob.STANDARD
    var thrusterColor: ThrusterColor = ThrusterColor.CYAN
    var shieldClass: ShieldClass = ShieldClass.STANDARD
    var armorComposite: ArmorComposite = ArmorComposite.STANDARD
    var weaponMountMode: WeaponMountMode = WeaponMountMode.GIMBALLED
    var fireGroup: FireGroup = FireGroup.GROUP_1

    var silentRunning: Boolean = false
    var reactorOverclock: Boolean = false
    var cloakTimer: Float = 0f
    var cloakCooldown: Float = 0f
    var headlightsOn: Boolean = true
    var cargoScoopOpen: Boolean = false
    var pointDefenseActive: Boolean = true
    var autoDockingActive: Boolean = false
    var distressBeaconActive: Boolean = false
    var empHardeningLevel: Int = 0
    var interdictorDisruptorOwned: Boolean = false
    var fuelScoopFilterOwned: Boolean = false
    var coldThrustersOwned: Boolean = false
    var extraFuelTanksCount: Int = 0
    var shieldBoostersCount: Int = 0
    var fsdEngLevel: Int = 0

    var chaffCharges: Int = 6
    var flareCharges: Int = 6
    var chaffActiveTimer: Float = 0f
    var scbCharges: Int = 3
    var afmuCharges: Int = 4
    var limpetCharges: Int = 4

    var scannerPowered: Boolean = true
    var shieldsPowered: Boolean = true
    var weaponsPowered: Boolean = true
    var lifeSupportPowered: Boolean = true

    var canopyCracked: Boolean = false
    var canopyOxygenTimer: Float = 120f
    var emergencyBatteryActive: Boolean = false
    var hullStressPct: Float = 0f
    var fighterBayActive: Boolean = false
    var fleetCarrierOwned: Boolean = false
    var shipInsurancePaid: Boolean = true
    var escapePodCount: Int = 0
    /** (§5, #433) Repair bay tier 0..3 — affects crew survival, not cosmetics. */
    var medBayTier: Int = 0
    var storedShips: MutableMap<ShipHullType, Long> = HashMap()

    var inShipInterior: Boolean = false
    var interiorRoomIdx: Int = 0 // 0=Bridge, 1=Corridor, 2=Reactor Bay
    var interiorWalkZ: Float = 0f

    // Section 7: Tactical Weapons, Ordnance, Squadrons, Notoriety & Combat Telemetry
    var equippedWeapon: WeaponType = WeaponType.PULSE_LASER
    val unlockedWeapons: MutableSet<WeaponType> = hashSetOf(WeaponType.PULSE_LASER)
    var equippedOrdnance: OrdnanceType = OrdnanceType.HOMING_MISSILE
    val unlockedOrdnance: MutableSet<OrdnanceType> = hashSetOf(OrdnanceType.HOMING_MISSILE)
    var multiCannonAmmo: Int = 240
    val maxMultiCannonAmmo: Int = 240
    var specialOrdnanceAmmo: Int = 6
    var wakeScannerOwned: Boolean = true
    var notorietyLevel: Int = 0
    var playerBountyCredits: Int = 0
    var killStreak: Int = 0
    var killStreakTimer: Float = 0f
    var critHitCount: Int = 0
    var totalHitsCount: Int = 0
    var stationUnderSiege: Boolean = false
    var fleetBattleActive: Boolean = false
    var lastPirateDemandId: String? = null
    var lastCritBannerTimer: Float = 0f
    var flipCooldown: Float = 0f
    var allySupportCooldown: Float = 0f
    val combatLogEntries: MutableList<String> = mutableListOf()

    // Section 8: Faction Reputation, Ranks, Permits, Alien Lexicon & Hybrid Tech
    val factionReputation: MutableMap<MajorFaction, Int> = HashMap<MajorFaction, Int>().apply {
        MajorFaction.entries.forEach { f ->
            put(f, when (f) {
                MajorFaction.TERRAN_ALLIANCE, MajorFaction.EXPLORERS_GUILD -> 20
                MajorFaction.CORSAIR_CLANS, MajorFaction.ROGUE_AI_COLLECTIVE -> -35
                MajorFaction.VOID_CULT -> -25
                else -> 0
            })
        }
    }
    val factionMilitaryRank: MutableMap<MajorFaction, Int> = HashMap<MajorFaction, Int>().apply {
        MajorFaction.entries.forEach { put(it, 0) }
    }
    val grantedPermits: MutableSet<MajorFaction> = hashSetOf(MajorFaction.TERRAN_ALLIANCE)
    var miningSyndicateMember: Boolean = false
    var explorersGuildRank: Int = 1
    var alienLexiconWords: Int = 0
    var guardianArtifactsCollected: Int = 0
    val unlockedHybridModules: MutableSet<AlienHybridModule> = HashSet()
    var engineerOverdriveCount: Int = 0
    var shipManufacturerSponsor: MajorFaction? = null
    val activeGalNetNews: MutableList<GalNetNewsItem> = mutableListOf()
    var aceRelationshipScore: Int = 0
    var medicalPermit: Boolean = false
    var colonizationProgress: Int = 0
    var activeTraderDistressId: String? = null
    var hyperdictionCooldown: Float = 25f
    var hyperdictionTimer: Float = 0f

    // Section 9: Economy, Trade, Industry & Manufacturing (401-450)
    var tradeSkillLevel: Int = 1 // (#430) negotiation skill
    var negotiationUsedToday: Boolean = false
    var tradeLicense: Boolean = false // (#418) trade permit & tax discount
    var stolenCargoLots: MutableMap<ResourceType, Int> = HashMap() // (#414, #416)
    var contaminatedLots: MutableMap<ResourceType, Int> = HashMap()
    var oreGrades: MutableMap<ResourceType, OreGrade> = HashMap() // (#422)
    var cargoScanCooldown: Float = 0f
    var stealthSmuggleArmed: Boolean = false // (#414) silent-running station approach
    var armedStealthRun: Boolean = false
    var volatileRuns: MutableList<VolatileCargoRun> = mutableListOf() // (#431)
    var radiationShieldingOwned: Boolean = false // (#432)
    var passengerCabins: Int = 0 // (#433)
    var passengerContracts: MutableList<PassengerContract> = mutableListOf()
    var cargoJettisonCount: Int = 0 // (#415)
    var rareGoodsHeld: MutableMap<String, Int> = HashMap() // (#445)
    var rareGoodsSoldCredit: Int = 0
    var secondaryCurrency: Int = 12 // (#446) engineer credits / faction badges
    var homeStationId: String? = null // (#441)
    var homeStationLoyaltyPts: Int = 0
    var loyaltyFreeTickets: Int = 0
    var blueprintVault: MutableSet<String> = HashSet() // (#442) survive ship destruction
    var unlockedBlueprints: MutableSet<String> = HashSet()
    var geoDataListings: MutableList<GeoDataListing> = mutableListOf() // (#443)
    var geoDataCredits: Int = 0
    var miningRightsClaims: MutableList<MiningRightsClaim> = mutableListOf() // (#435)
    var escortContracts: MutableList<EscortContract> = mutableListOf() // (#419)
    var repoPresets: MutableList<String> = mutableListOf() // (#449) quick re-arm presets
    var quickRearmCount: Int = 0
    var tradeFleetShips: MutableList<TradeFleetShip> = mutableListOf() // (#410)
    var haulContracts: MutableList<HaulContract> = mutableListOf() // (#413)
    var courierContracts: MutableList<CourierContract> = mutableListOf() // (#427)
    var stockHoldings: MutableMap<StockSector, StockHolding> = HashMap() // (#412)
    var bankLoans: MutableList<BankLoan> = mutableListOf() // (#417)
    var loanCreditScore: Int = 700
    var pnlLedger: MutableList<PnlEntry> = mutableListOf() // (#411)
    var totalTradedTons: Int = 0
    var biggestDealCredits: Int = 0
    var totalTradeProfit: Int = 0
    var contractsCompletedCount: Int = 0
    var dockingFeesPaid: Int = 0 // (#429)
    var gateTollsPaid: Int = 0 // (#439)
    var charityDonated: Int = 0 // (#438)
    var salvagedModuleCount: Int = 0 // (#440)
    var pirateSabotageMissionsDone: Int = 0 // (#448)
    var lastFeeBannerDay: Int = -1
    var wearComponents: MutableList<WearComponent> = mutableListOf(
        WearComponent("thruster_nozzle", "فوهة الدفع الرئيسية", "Main Thruster Nozzle", 620),
        WearComponent("fsd_coil", "ملف الـ FSD", "FSD Superconducting Coil", 940),
        WearComponent("life_support", "مرشح دعم الحياة", "Life Support Scrubber", 380),
        WearComponent("sensor_array", "مصفوفة المستشعرات", "Sensor Array Lens", 460),
        WearComponent("cargo_hatch", "بوابة الشحن الهيدروليكية", "Cargo Hatch Actuator", 290)
    )
    val moduleScrap: MutableMap<ResourceType, Int> = HashMap() // (#440) salvaged components

    // ---------------------------------------------------------------------
    // Section 10: Advanced Mining & Resource Extraction (451-500)
    // ---------------------------------------------------------------------
    var equippedMiningLaser: MiningLaserType = MiningLaserType.BASIC // (#474, #475)
    var miningLaserHeld: Boolean = false
    var miningHeatPct: Float = 0f // (#476) laser heat buildup
    var miningBeamSplits: Int = 0 // (#494) number of split beams active
    var extractedOrePool: MutableMap<ResourceType, Int> = HashMap() // floating ore chunks (#452)
    var extractedOreValue: Int = 0
    var extractedOreTons: Int = 0
    var interiorScans: MutableMap<String, AsteroidInterior> = HashMap() // (#480) by asteroid id
    var prospectorReadings: MutableList<ProspectorReading> = mutableListOf() // (#454)
    var collectorDrones: MutableList<CollectorDrone> = mutableListOf() // (#455)
    var collectorDronesDeployed: Int = 0
    var miningPlatforms: MutableList<MiningPlatform> = mutableListOf() // (#472)
    var ringHotspots: MutableList<RingHotspot> = mutableListOf() // (#498)
    var asteroidMapListings: MutableList<AsteroidMapListing> = mutableListOf() // (#486)
    var miningContests: MutableList<MiningContest> = mutableListOf() // (#487)
    var cometHarvests: MutableMap<String, CometHarvestState> = HashMap() // (#459)
    var refineryBins: MutableMap<ResourceType, Int> = HashMap() // (#483) output bins
    var refineryQueue: MutableList<ResourceType> = mutableListOf() // (#483)
    var refineryRunning: Boolean = false // (#484)
    var refineryHeatPct: Float = 0f // (#484)
    var refineryEfficiencyPct: Float = 100f // (#484)
    var oreQualityHistory: MutableList<Int> = mutableListOf() // (#485) logbook
    var refineryNetValue: Int = 0
    var miningSessionTons: Int = 0 // (#453) per-session yield
    var miningSessionCredits: Int = 0
    var totalTonsMined: Int = 0
    var miningSkillXp: Int = 0 // (#479) prospecting mastery
    var miningSkillLevel: Int = 1
    var lowTempDiamondsFound: Int = 0 // (#477)
    var painiteFound: Int = 0 // (#478)
    var darkMatterScooped: Int = 0 // (#470)
    var deuteriumScooped: Int = 0
    var tritiumScooped: Int = 0 // (#492)
    var neutroniumHarvested: Int = 0
    var scavengerSalvageTons: Int = 0 // (#490)
    var hazResDeaths: Int = 0 // (#465)
    var miningRightsLicenses: MutableSet<String> = HashSet() // (#491) anonymous/clean licenses
    var anonymousMiningCredits: Int = 0
    var hotspotScanCount: Int = 0 // (#498)
    var surfaceDepositMined: Int = 0 // (#482)
    var gasScoopCount: Int = 0 // (#458)
    var miningTutorialStep: Int = 0 // (#488)
    var limpetsOwned: Int = 6 // (#499) limpet controller stock
    var limpetsDestroyed: Int = 0
    var extractionSiteTier: ExtractionSiteTier = ExtractionSiteTier.LOW // (#464, #465)
    var warSalvageTons: Int = 0 // (#460)
    var lastMiningWarning: String? = null
    var parasiteAttacks: Int = 0 // (#495)
    var bioEnergyCharged: Float = 0f // (#491)

    // ---------------------------------------------------------------------
    // Section 11: Scientific Research, Survey & Astronomy (501-550)
    // ---------------------------------------------------------------------
    var activeRadioBand: RadioBand = RadioBand.VHF // (#501)
    var fssFrequencyTuned: Float = 148f
    var fssTunedPlanets: Int = 0 // (#501)
    var fssDiscoveries: Int = 0
    var bodyScienceProfiles: MutableMap<String, BodyScienceProfile> = HashMap() // (#504, #505)
    var discoveries: MutableList<DiscoveryRecord> = mutableListOf() // (#509, #510)
    var surveyProbes: MutableList<SurveyProbe> = mutableListOf() // (#502, #542)
    var surfaceMappedBodies: MutableSet<String> = HashSet() // (#502, #503)
    var mapCoveragePct: MutableMap<String, Int> = HashMap() // (#503)
    var scienceSignals: MutableList<ScienceSignal> = mutableListOf() // (#506, #514, #527, #531)
    var triangulations: MutableList<SignalTriangulation> = mutableListOf() // (#514)
    var photoArchive: MutableList<PhotoCapture> = mutableListOf() // (#516, #517)
    var photoModeActive: Boolean = false
    var photoAperture: Float = 2.8f // (#516)
    var photoExposure: Float = 0.5f
    var photoSaturation: Float = 1.0f
    var orreryBodies: MutableList<OrreryBody> = mutableListOf() // (#519)
    var scienceEvents: MutableList<ScienceEvent> = mutableListOf() // (#521, #522, #529, #537)
    var labSamples: MutableList<LabSample> = mutableListOf() // (#523)
    var labAnalysisBoost: Float = 1.0f
    var constellationViews: MutableList<ConstellationView> = mutableListOf() // (#524)
    var observatoryArchives: MutableList<ObservatoryArchive> = mutableListOf() // (#533)
    var scienceRoutes: MutableList<ScienceRouteSuggestion> = mutableListOf() // (#536)
    var customWaypoints: MutableList<CustomWaypoint> = mutableListOf() // (#539)
    var expeditionLog: MutableList<ExpeditionLogEntry> = mutableListOf() // (#545)
    var multiSpectralCaptures: Int = 0 // (#508)
    var xenologyDecodedInscriptions: Int = 0 // (#512)
    var cosmicRadiationDose: Float = 12f // (#518) mSv
    var furthestDistanceLy: Float = 0f // (#529)
    var recordTitles: MutableSet<String> = HashSet() // (#537)
    var rarePhenomenaLogged: MutableSet<String> = HashSet() // (#548)
    var historicNamesHonored: MutableSet<String> = HashSet() // (#549)
    var starfieldEpochLy: Float = 0f // (#550) accumulated light-year travel shifting constellations
    var scienceCreditsEarned: Int = 0 // (#510)
    var opticalZoomLevel: Float = 1f // (#507)
    var geigerTickTimer: Float = 0f
    var deepSpaceScanCount: Int = 0 // (#506)
    var bioSignaturesFound: Int = 0 // (#511)
    var gravitationalWaveFixes: Int = 0
    var scienceTutorialStep: Int = 0
    var codesCorrectedSamples: Int = 0
    var predictedEclipses: Int = 0
    var spectralCapturesTaken: Int = 0
    var supernovaWatchActive: Boolean = false
    var constellationIndex: Int = 0
    var campaignDay: Int = 1

    // ---------------------------------------------------------------------
    // Section 12: Space Stations & Living Megastructures (551-600)
    // ---------------------------------------------------------------------
    var dockingSequence: DockingSequence? = null
    var dockingRadioCalls: Int = 0
    var assignedPadIndex: Int = 0
    var harborAlignmentPct: Float = 0f
    var clampAttached: Boolean = false
    var concourseVisits: MutableMap<String, StationConcourse> = HashMap()
    var stationModulePlans: MutableList<PlayerStationModule> = mutableListOf()
    var playerStationName: String = "محطة أوديسي"
    var playerStationBuilt: Boolean = false
    var playerStationParts: Int = 120
    var stationWalkthroughActive: Boolean = false
    var rescueCreditsPaid: Int = 0
    var prisonersLiberated: Int = 0
    var stationEmergenciesResolved: Int = 0
    var derelictVaultsOpened: Int = 0
    var gasTanksDestroyed: Int = 0
    var hyperlaneBoostCount: Int = 0
    var raceBestTimes: MutableMap<String, Float> = HashMap()
    var raceRunsCompleted: Int = 0
    var tugDispatches: Int = 0
    var depotRefuels: Int = 0
    var megastructuresVisited: MutableSet<String> = HashSet()
    var elevatorRides: Int = 0
    var ringTransits: Int = 0
    var megastructureScanCount: Int = 0
    var ringworldAtmosphereChecks: Int = 0
    var graveyardSalvageTons: Int = 0
    var obsDishSignalsDecoded: Int = 0
    var solarWingAlignments: Int = 0
    var bioLabSamplesSecured: Int = 0
    var pirateBasesRaided: Int = 0
    var foundryPartsCollected: Int = 0
    var stationLightsServiced: Int = 0
    var telemetryLog: MutableList<String> = mutableListOf()
    var trafficFinesPaid: Int = 0
    // Section 13: Navigation AI & Living Space Traffic (601-650)
    var trafficScanCount: Int = 0
    var civilianScansMade: Int = 0
    var vesselsInterdictedCount: Int = 0
    var smugglingShipsCaught: Int = 0
    var trafficPassengersCarried: Int = 0
    var trafficConvoyEscorts: Int = 0
    var trafficRescuesMade: Int = 0
    var trafficIncidentsJoined: Int = 0
    var trafficLootCollected: Int = 0
    var wakeScansMade: Int = 0
    var wakesFollowed: Int = 0
    var warningsIssuedByPolice: Int = 1
    var friendlyFireWarnings: Int = 0
    var hostileTrafficStopped: Int = 0
    var ghostContactsScanned: Int = 0
    var rivalCaptainsBeaten: Int = 0
    var rivalCaptainGrudges: Int = 0
    var wingmanCommentsReceived: Int = 0
    var wingmanInterceptions: Int = 0
    var focusFireCommands: Int = 0
    var enemyEvasionObserved: Int = 0
    var gateQueueWaitSeconds: Int = 0
    var nightOrbitHours: Float = 0f
    var lightSignalsSent: Int = 0
    var shipsMetTotal: Int = 0
    var shipsScannedTotal: Int = 0
    var distressSignalsSent: Int = 0
    var supercruiseCutCount: Int = 0
    var trafficLogEntries: MutableList<ShipLogEntry> = mutableListOf()
    var rivalCaptainRoster: MutableList<RivalCaptain> = mutableListOf()
    var iffMode: IffStatus = IffStatus.NEUTRAL
    var wingmanTactics: WingmanTactics = WingmanTactics()
    var aiSkillProfile: AiSkillProfile = AiSkillProfile(1, 55, 45, 30, 1.1f, 15)
    var lastTrafficTickDay: Int = 0
    var trafficReputation: Int = 0
    // Section 14: Story, Narrative & Branching Missions (651-700)
    var storyPath: StoryPath = StoryPath.INEXPERIENCED_EXPLORER
    var storyChapterIndex: Int = 0
    var storyChaptersCompleted: Int = 0
    var storyDecisions: MutableList<StoryDecision> = mutableListOf()
    var storyChapters: MutableList<StoryChapter> = mutableListOf()
    var storyContracts: MutableList<StoryContract> = mutableListOf()
    var companions: MutableList<CompanionCharacter> = mutableListOf()
    var captainLog: MutableList<CaptainLogEntry> = mutableListOf()
    var inboxMessages: MutableList<InboxMessage> = mutableListOf()
    var cipherPuzzles: MutableList<CipherPuzzle> = mutableListOf()
    var museumExhibits: MutableList<MuseumExhibit> = mutableListOf()
    var historicRelicsScanned: MutableList<String> = mutableListOf()
    var blackBoxesRecovered: Int = 0
    var generationShipsFound: Int = 0
    var rumorsInvestigated: Int = 0
    var rumorsClaimed: Int = 0
    var contractsCompletedTotal: Int = 0
    var contractsBetrayedTotal: Int = 0
    var escortsCompleted: Int = 0
    var stealthMissionsDone: Int = 0
    var evacuationMissionsDone: Int = 0
    var waveDefenseWaves: Int = 0
    var assassinationsTimed: Int = 0
    var deliveriesOnTime: Int = 0
    var vipTransportsDone: Int = 0
    var prototypesTested: Int = 0
    var satellitesRecovered: Int = 0
    var ecologyProjectsDone: Int = 0
    var archaeologySitesRestored: Int = 0
    var cipherLocksOpened: Int = 0
    var storyTitlesEarned: MutableList<String> = mutableListOf()
    var crisisState: GalacticCrisisState = GalacticCrisisState()
    var shipAi: ShipAiPersonality = ShipAiPersonality()
    var betrayalOffers: MutableList<BetrayalOffer> = mutableListOf()
    var uniqueMerchant: UniqueMerchant? = null
    var ancientKeys: AncientKeyProgress = AncientKeyProgress()
    var campaignSummary: CampaignSummary = CampaignSummary()
    var prologueSeen: Boolean = false
    var endlessModeUnlocked: Boolean = false
    var flashbacksSeen: Int = 0
    var storyHonourPoints: Int = 0
    var storyCinematicsPlayed: Int = 0
    var photoSurveyBodies: MutableList<String> = mutableListOf()
    var encounterCount: Int = 0
    var ambushesSurvived: Int = 0
    var companionLoyaltyPoints: Int = 0
    // Section 20: Performance, Compatibility & Engineering Quality (951-1000)
    var graphicsBackend: GraphicsBackend = GraphicsBackend.OPENGL_ES_3
    var lodTiers: MutableList<LodTierState> = mutableListOf()
    var culling: CullingStats = CullingStats()
    var instanceBatches: MutableList<InstanceBatchState> = mutableListOf()
    var textureCompression: TextureCompressionState = TextureCompressionState()
    var vertexPool: VertexPoolState = VertexPoolState()
    var asyncLoader: AsyncLoaderState = AsyncLoaderState()
    var backgroundJobs: BackgroundJobState = BackgroundJobState()
    var planetTextureCache: PlanetTextureCache = PlanetTextureCache()
    var graphicsSettings: GraphicsSettings = GraphicsSettings()
    var frameRate: FrameRateControl = FrameRateControl()
    var perfTelemetry: PerfTelemetry = PerfTelemetry()
    var haptics: HapticsState = HapticsState()
    var saveSlots: MutableList<SaveSlotInfo> = mutableListOf()
    var autoSaveHistory: MutableList<AutoSaveHistoryEntry> = mutableListOf()
    var jsonBackup: JsonBackupState = JsonBackupState()
    var eglContext: EglContextState = EglContextState()
    var autoPause: AutoPauseRules = AutoPauseRules()
    var throttleProfile: ThrottleProfile = ThrottleProfile()
    var safeInsets: SafeInsetState = SafeInsetState()
    var aspectLayouts: MutableList<AspectLayout> = mutableListOf()
    var localisationAudit: MutableList<LocalisationAudit> = mutableListOf()
    var accessibility: AccessibilityState = AccessibilityState()
    var saveSchema: SaveSchemaState = SaveSchemaState()
    var packaging: PackagingState = PackagingState()
    var testSuites: MutableList<TestSuiteState> = mutableListOf()
    var assetValidations: MutableList<AssetValidationRow> = mutableListOf()
    var crashReporting: CrashReportingState = CrashReportingState()
    var crashLogs: MutableList<CrashLogEntry> = mutableListOf()
    var assetStreaming: AssetStreamingState = AssetStreamingState()
    var shaderCompat: ShaderCompatState = ShaderCompatState()
    var spatialIndex: SpatialIndexState = SpatialIndexState()
    var fixedTimestep: FixedTimestepState = FixedTimestepState()
    var quaternionHygiene: QuaternionHygiene = QuaternionHygiene()
    var strictMode: StrictModeState = StrictModeState()
    var assetPacks: MutableList<AssetPackState> = mutableListOf()
    var leakAudit: LeakAuditState = LeakAuditState()
    var gyroCalibration: GyroCalibrationState = GyroCalibrationState()
    var multiTouch: MultiTouchConfig = MultiTouchConfig()
    var kdocCoverage: KdocCoverageState = KdocCoverageState()
    var restorePoints: MutableList<RestorePoint> = mutableListOf()
    var lowMemoryGuard: LowMemoryGuard = LowMemoryGuard()
    var thumbnailCache: ThumbnailCache = ThumbnailCache()
    var debugConsole: DebugConsoleState = DebugConsoleState()
    var floatingOrigin: FloatingOriginState = FloatingOriginState()
    var rtlAudit: RtlLayoutAudit = RtlLayoutAudit()
    var thermalMonitor: ThermalMonitor = ThermalMonitor()
    var stressTest: StressTestState = StressTestState()
    var settingsHub: SettingsHubState = SettingsHubState()
    var perfFramesSampled: Long = 0L
    var perfPauseEvents: Int = 0

    // Section 19: Multiplayer & Cloud Services (901-950)
    var networkOnline: Boolean = false
    var netTransport: NetTransport = NetTransport.OFFLINE
    var sessionPrivacy: SessionPrivacy = SessionPrivacy.SOLO
    var sessionCode: String = ""
    var crossPlayEnabled: Boolean = false
    var netPilots: MutableList<NetPilot> = mutableListOf()
    var wingMissions: MutableList<WingMission> = mutableListOf()
    var multicrewSeat: String = ""
    var multicrewPilot: String = ""
    var arenaMatches: MutableList<ArenaMatch> = mutableListOf()
    var openPlayEncountered: Int = 0
    var openPlayGreetings: Int = 0
    var squadron: SquadronInfo = SquadronInfo()
    var carrier: SquadronCarrier = SquadronCarrier()
    var economyTicks: MutableList<SharedEconomyTick> = mutableListOf()
    var remotePriceUpdates: MutableList<RemotePriceUpdate> = mutableListOf()
    var cloudSaves: MutableList<CloudSaveSlot> = mutableListOf()
    var lastCloudSyncDay: Int = 0
    var cloudConflictCount: Int = 0
    var leaderboard: MutableList<LeaderboardEntry> = mutableListOf()
    var leaderboardRank: Int = 0
    var firstDiscoveryClaims: MutableList<FirstDiscoveryClaim> = mutableListOf()
    var ghostBeacons: MutableList<GhostBeacon> = mutableListOf()
    var beaconsDropped: Int = 0
    var tradeOffers: MutableList<TradeOffer> = mutableListOf()
    var tradesCompleted: Int = 0
    var playerBounties: MutableList<PlayerBounty> = mutableListOf()
    var bountyPlacedOnPlayer: Int = 0
    var rescueCalls: MutableList<RescueCall> = mutableListOf()
    var rescuesAnswered: Int = 0
    var communityGoals: MutableList<CommunityGoal> = mutableListOf()
    var raceEvents: MutableList<RaceEvent> = mutableListOf()
    var ghostReplayFrames: MutableList<GhostReplayFrame> = mutableListOf()
    var ghostReplaysSaved: Int = 0
    var chatLines: MutableList<ChatLine> = mutableListOf()
    var chatUnread: Int = 0
    var chatTranslations: Int = 0
    var voiceChannel: VoiceChannel = VoiceChannel()
    var duelRequests: MutableList<DuelRequest> = mutableListOf()
    var duelsWon: Int = 0
    var customScenarios: MutableList<CustomScenario> = mutableListOf()
    var galleryPhotos: MutableList<GalleryPhoto> = mutableListOf()
    var powerplaySystems: MutableList<PowerplaySystem> = mutableListOf()
    var powerplayMoves: Int = 0
    var friends: MutableList<FriendEntry> = mutableListOf()
    var squadInvites: Int = 0
    var lanSessions: Int = 0
    var lanHost: Boolean = false
    var spectatorDrone: SpectatorDrone = SpectatorDrone()
    var economySyncedStations: Int = 0
    var priceReportsSent: Int = 0
    var mentorship: MentorshipState = MentorshipState()
    var soloMode: Boolean = true
    var shareDiscoveriesAnonymously: Boolean = false
    var playGames: PlayGamesState = PlayGamesState()
    var antiCheatAudits: MutableList<AntiCheatAudit> = mutableListOf()
    var antiCheatFlags: Int = 0
    var notifications: NotificationPrefs = NotificationPrefs()
    var spectatorHighlighted: String = ""
    var expeditions: MutableList<ExpeditionGroup> = mutableListOf()
    var expeditionJoins: Int = 0
    var coordinateLinks: MutableList<CoordinateShareLink> = mutableListOf()
    var coordinatesShared: Int = 0
    var privacyLocks: MutableList<PrivacyLock> = mutableListOf()
    var communityPolls: MutableList<CommunityPoll> = mutableListOf()
    var pollVotes: Int = 0
    var coopStats: CoopContributionStats = CoopContributionStats()
    var trainingRooms: MutableList<TrainingRoom> = mutableListOf()
    var trafficCells: MutableList<TrafficCell> = mutableListOf()
    var supplyDrops: MutableList<SupplyDropPod> = mutableListOf()
    var dropsClaimed: Int = 0
    var navLock: WingBeaconNavLock = WingBeaconNavLock()
    var serverClock: ServerClockSync = ServerClockSync()
    var behaviourReports: MutableList<BehaviourReport> = mutableListOf()
    var conduct: ConductScore = ConductScore()
    var scoutProbes: MutableList<ScoutProbe> = mutableListOf()
    var probesDeployed: Int = 0
    var wingBlips: MutableList<WingRadarBlip> = mutableListOf()
    var webPortal: WebPortalState = WebPortalState()
    var netPings: Int = 0
    var sessionSeconds: Float = 0f
    var netGhostShips: Int = 0
    var wingBlipsDrawn: Int = 0
    var cloudPushCount: Int = 0

    // Section 18: Progression, Skills, Reputation & Achievements (851-900)
    var skillPoints: Int = 0
    var skillPointsSpent: Int = 0
    var skillNodes: MutableList<SkillNode> = mutableListOf()
    var combatRankIndex: Int = 0
    /** (§6, #595) The named combat ladder, so the UI can explain what a rank means. */
    fun combatRankTitle(): String = when (combatRankIndex.coerceIn(0, 8)) {
        0 -> "HARMLESS"
        1 -> "MOSTLY HARMLESS"
        2 -> "NOVICE"
        3 -> "COMPETENT"
        4 -> "EXPERT"
        5 -> "MASTER"
        6 -> "DANGEROUS"
        7 -> "DEADLY"
        else -> "ELITE"
    }
    var tradeRankIndex: Int = 0
    var explorerRankIndex: Int = 0
    var combatRankXp: Int = 0
    var tradeRankXp: Int = 0
    var explorerRankXp: Int = 0
    var exobiologistRankIndex: Int = 0
    var federationRankIndex: Int = 0
    var cqcRankIndex: Int = 0
    var achievements: MutableList<Achievement> = mutableListOf()
    var dailyChallengeDay: Int = 0
    var dailyChallengeDone: Boolean = false
    var honorTitles: MutableList<HonorTitle> = mutableListOf()
    var equippedTitleId: String = ""
    var crew: MutableList<CrewMember> = mutableListOf()
    var crewLost: Int = 0
    var crewHired: Int = 0
    var karma: Int = 0
    var alignment: AlignmentAxis = AlignmentAxis.NEUTRAL
    var progressionMode: ProgressionMode = ProgressionMode.STANDARD
    var ironmanLives: Int = 1
    var ironmanDeaths: Int = 0
    var sandboxUnlimited: Boolean = false
    var dossier: PilotDossier = PilotDossier()
    var directives: MutableList<CommunityDirective> = mutableListOf()
    var directiveWeek: Int = 0
    var prestige: PrestigeState = PrestigeState()
    var shipMasteries: MutableList<ShipMastery> = mutableListOf()
    var research: ResearchState = ResearchState()
    var cockpitTrophies: MutableList<CockpitTrophy> = mutableListOf()
    var ornaments: MutableList<DashboardOrnament> = mutableListOf()
    var equippedOrnamentId: String = ""
    var abilities: MutableList<ActiveAbility> = mutableListOf()
    var traits: MutableList<CharacterTrait> = mutableListOf()
    var certificate: ExplorerCertificate = ExplorerCertificate("cert_100k", "نادي المائة ألف سنة ضوئية", "100,000 ly Club")
    var reputationStore: MutableList<ReputationStoreItem> = mutableListOf()
    var codexCategories: MutableList<CodexCategory> = mutableListOf()
    // ---- §7 narrative state ----
    /** (§7, #625, #626) Codex entries actually unlocked, so the body text can be read. */
    val discoveredCodexIds: MutableSet<String> = LinkedHashSet()
    /** (§7, #621, #622) Glyphs the player has learned; mastery unlocks a translation. */
    val learnedGlyphs: MutableSet<String> = LinkedHashSet()
    /** (§7, #687) The pilot's log, dated. */
    val journal: MutableList<JournalEntry> = mutableListOf()
    /** (§7, #683) Encounters with the personal rival, which drive the vendetta stages. */
    var rivalEncounters: Int = 0
    /** (§7, #686) Deaths this run, for the IRONMAN recounting. */
    var deathCount: Int = 0
    /** (§7, #668) Riddles already solved. */
    val solvedRiddles: MutableSet<String> = LinkedHashSet()
    /** (§7, #636) Last GalNet item read, so the feed is not re-shown as new. */
    var lastNewsId: String = ""
    var rareUniquesFound: MutableList<String> = mutableListOf()
    var skillChallenges: MutableList<SkillChallenge> = mutableListOf()
    var milestones: MutableList<Milestone> = mutableListOf()
    var fleetHangar: FleetHangarState = FleetHangarState()
    var threatScaling: ThreatScalingState = ThreatScalingState()
    var secretPermits: MutableList<SecretPermit> = mutableListOf()
    var missionGrades: MutableList<MissionGradeRecord> = mutableListOf()
    var shipRegistration: ShipRegistration = ShipRegistration()
    var stationFunding: StationFundingState = StationFundingState()
    var physiology: PhysiologyState = PhysiologyState()
    var callsignState: CallsignState = CallsignState()
    var legendaryChallenges: MutableList<LegendaryChallenge> = mutableListOf()
    var ironStreak: IronStreakState = IronStreakState()
    var rescuer: RescuerSpecialisation = RescuerSpecialisation()
    var negotiation: NegotiationState = NegotiationState()
    var scienceRace: ScienceRaceState = ScienceRaceState()
    var loadoutPresets: MutableList<LoadoutPreset> = mutableListOf()
    var hullFaultLog: MutableList<HullFaultRecord> = mutableListOf()
    var menuTheme: MenuThemeState = MenuThemeState()
    var rareDiscoveries: MutableList<RareDiscovery> = mutableListOf()
    var weaponDiversity: WeaponDiversityState = WeaponDiversityState()
    var starterPack: StarterPack = StarterPack.EXPLORER
    var pilotIdCard: PilotIdCard = PilotIdCard()
    var eliteHorizonCelebrated: Boolean = false
    var fireworksShown: Int = 0
    var achievementsChecked: Int = 0
    var rankUpsTotal: Int = 0
    var codexEntriesDiscovered: Int = 0
    var skillsUnlockedTotal: Int = 0

    // Section 17: UI, Gameplay Flow & Controls (801-850)
    var controlScheme: ControlScheme = ControlScheme.DUAL_STICKS
    var controlProfiles: MutableList<ControlProfile> = mutableListOf(
        ControlProfile("prof_explore", "استكشافي", "Exploration", ControlScheme.DUAL_STICKS, sensitivityPct = 45f, deadzonePct = 6f),
        ControlProfile("prof_combat", "قتالي شرس", "Combat", ControlScheme.TILT_GRADED, sensitivityPct = 78f, deadzonePct = 4f),
        ControlProfile("prof_casual", "مريح باليد الواحدة", "One-handed", ControlScheme.TOUCH_AIM, sensitivityPct = 40f, thumbsBothSides = true)
    )
    var activeControlProfileId: String = "prof_explore"
    var hudElements: MutableList<HudElementLayout> = mutableListOf(
        HudElementLayout("radar", "الرادار", "Radar", 0.5f, 0.08f),
        HudElementLayout("throttle", "الخانق", "Throttle", 0.05f, 0.62f),
        HudElementLayout("stick", "العصا", "Stick", 0.18f, 0.78f),
        HudElementLayout("power", "توزيع الطاقة", "Power", 0.06f, 0.22f),
        HudElementLayout("weapons", "الأسلحة", "Weapons", 0.82f, 0.72f),
        HudElementLayout("mfd", "الشاشات", "MFDs", 0.62f, 0.32f)
    )
    var hudLayoutEditorOpen: Boolean = false
    // ---- §6 UI state that used to be a hard-coded list ----
    /** (§6, #511–#513) The HUD the player owns: pinned, ordered and scaled. */
    var hudLayout: MutableList<HudElement> = UiModel.defaultHud.toMutableList()
    /** (§6, #503) Side column folded away. */
    var sideColumnCollapsed: Boolean = false
    /** (§6, #524) Last screen the player was on, restored on open. */
    var lastSectionId: String = "dashboard"
    /** (§6, #509) Short "what did I just do" trail. */
    var recentActions: MutableList<String> = mutableListOf()
    /** (§6, #523) Scroll position per dialog, restored on reopen. */
    var dialogScrollOffsets: MutableMap<String, Int> = mutableMapOf()
    /** (§6, #522) A dialog edit in progress that a call could have destroyed. */
    var pendingDialogEdit: String? = null
    /** (§6, #584) Version whose "what's new" the player has already seen. */
    var lastSeenVersion: String = ""
    /** (§6, #598, #599) Motion and glow preferences, honoured by the renderer and UI. */
    var reduceMotion: Boolean = false
    var reduceGlow: Boolean = false
    /** (§6, #541) Fly by gyro with no touch input at all. */
    var gyroOnlySteering: Boolean = false
    /** (§6, #540) Lite mode: only what is needed to fly. */
    var liteHudMode: Boolean = false
    /** (§6, #539) One-handed control layout. */
    var oneHandedMode: Boolean = false
    /** (§6, #574) Which dashboard the player prefers. */
    var activeDashboard: String = "flight"
    /** (§6, #594) Statistics as labelled rows instead of a wall of prose. */
    var statisticsRows: MutableList<Pair<String, String>> = mutableListOf()
    /** (§6, #565) Seconds the app spent in the background, so resume can count down. */
    var lastPausedForSec: Float = 0f
    /** (§6, #565) Remaining countdown before the world moves again, 0 when flying. */
    var resumeCountdownSec: Int = 0
    var gamepadBindings: MutableList<GamepadBinding> = mutableListOf(
        GamepadBinding("A", "FIRE_LASER", "إطلاق ليزر", "Fire laser"),
        GamepadBinding("B", "BOOST", "دفع معزز", "Boost"),
        GamepadBinding("X", "MISSILE", "صاروخ", "Missile"),
        GamepadBinding("Y", "TARGET_NEXT", "الهدف التالي", "Next target"),
        GamepadBinding("L1", "ROLL_LEFT", "دوران يسار", "Roll left"),
        GamepadBinding("R1", "ROLL_RIGHT", "دوران يمين", "Roll right"),
        GamepadBinding("L2", "THROTTLE_DOWN", "خفض الخانق", "Throttle down"),
        GamepadBinding("R2", "THROTTLE_UP", "رفع الخانق", "Throttle up"),
        GamepadBinding("START", "PAUSE", "إيقاف مؤقت", "Pause")
    )
    var gamepadConnected: Boolean = false
    var gamepadDeadzonePct: Float = 12f
    var gyroSensitivityPct: Float = 55f
    var invertYAxis: Boolean = false
    var pitchCurvePct: Float = 50f
    var yawCurvePct: Float = 50f
    var rollCurvePct: Float = 50f
    var timeWarpFactor: Int = 1
    var timeWarpEnabled: Boolean = true
    var timeWarpDangerBlocked: Boolean = false
    var cameraRigMode: CameraRigMode = CameraRigMode.CHASE
    var orbitYawRad: Float = 0f
    var orbitPitchRad: Float = 0.4f
    var orbitDistance: Double = 95.0
    var missileCamActive: Boolean = false
    var missileCamTargetId: String? = null
    var fovDegrees: Float = 62f
    var fovAutoCinematic: Boolean = true
    var targetingMode: String = "NONE"
    var lastTargetingLabel: String = ""
    var mfdPanels: MutableList<DiegeticMfdPanel> = mutableListOf(
        DiegeticMfdPanel("mfd_market", "السوق", "Market"),
        DiegeticMfdPanel("mfd_map", "الخريطة", "Map"),
        DiegeticMfdPanel("mfd_ship", "السفينة", "Ship"),
        DiegeticMfdPanel("mfd_comms", "الاتصالات", "Comms")
    )
    var mfdModeEnabled: Boolean = true
    var weaponHeats: MutableList<WeaponHeatChannel> = mutableListOf(
        WeaponHeatChannel("wpn_laser", "ليزر نبضي", "Pulse Laser"),
        WeaponHeatChannel("wpn_beam", "شعاع حراري", "Thermal Beam"),
        WeaponHeatChannel("wpn_rail", "ريلغن", "Railgun"),
        WeaponHeatChannel("wpn_plasma", "بلازما", "Plasma")
    )
    var toasts: MutableList<ToastMessage> = mutableListOf()
    var commsHistory: MutableList<String> = mutableListOf()
    var toastSeq: Long = 1L
    var colorblindMode: ColorblindMode = ColorblindMode.OFF
    var textScalePreset: TextScalePreset = TextScalePreset.NORMAL
    var reduceFlicker: Boolean = false
    var reduceScreenShake: Boolean = false
    var hudOpacityPct: Float = 88f
    var hudScalePct: Float = 100f
    var cleanHudActive: Boolean = false
    var cleanHudTimer: Float = 0f
    var foldableLayoutEnabled: Boolean = true
    var splitScreenSupported: Boolean = true
    var selfDestructHoldPct: Float = 0f
    var selfDestructArmed: Boolean = false
    var destructiveConfirmations: Int = 0
    var academySteps: MutableList<AcademyStep> = mutableListOf()
    var academyActive: Boolean = false
    var academyIndex: Int = 0
    var academyCompleted: Boolean = false
    var careerStats: PilotCareerStats = PilotCareerStats()
    var cargoFillAlert: CargoFillAlert = CargoFillAlert()
    var helpOverlayOpen: Boolean = false
    var helpTopicIndex: Int = 0
    var mapFilter: GalaxyMapFilterState = GalaxyMapFilterState()
    var mapCamera: GalaxyMapCameraState = GalaxyMapCameraState()
    var mapStars: MutableList<GalaxyMapStar> = mutableListOf()
    var jumpRoute: JumpRoute = JumpRoute()
    var historicTrail: MutableList<HistoricTrailPoint> = mutableListOf()
    var targetHologram: TargetHologramState = TargetHologramState()
    var offScreenArrows: MutableList<OffScreenArrow> = mutableListOf()
    var systemMapBodies: MutableList<SystemMapBody> = mutableListOf()
    var nearestServiceCache: MutableList<NearestServiceResult> = mutableListOf()
    var loadingTipCount: Int = 0
    var marketPreview: MarketProfitPreview? = null
    var missileCamShots: Int = 0
    var orbitCameraTaps: Int = 0
    var routePlansComputed: Int = 0
    var mapSearches: Int = 0
    var tapLocks: Int = 0
    var timesWarped: Int = 0
    var powerPreset: PowerPreset = PowerPreset.BALANCED
    var directPowerClicks: Int = 0
    var helpLinesShown: Int = 0
    var lootTimerVisible: Boolean = true
    var lastEtaSeconds: Int = -1
    var fovChanges: Int = 0
    var hudToastsShown: Int = 0
    var academyLessonRewards: Int = 0
    var radarBlipsCount: Int = 0
    var shipPreviewHull: String = ""
    var shipPreviewRotationDeg: Float = 45f

    // Section 16: Audio, Music & Sound Mixing (751-800)
    var musicVolumePct: Float = 75f
    var sfxVolumePct: Float = 85f
    var shipAiVolumePct: Float = 90f
    var ambienceVolumePct: Float = 60f
    var radioVolumePct: Float = 70f
    var uiVolumePct: Float = 70f
    var masterVolumePct: Float = 100f
    var audioMuted: Boolean = false
    var audioOutputMode: AudioOutputMode = AudioOutputMode.STEREO
    var nightModeAudio: Boolean = false
    var dynamicRangePct: Float = 60f
    var vacuumRealismEnabled: Boolean = false
    var vacuumMuffledActive: Boolean = false
    var musicDirector: MusicDirectorState = MusicDirectorState()
    var radioPlayerOpen: Boolean = false
    var radioPlaying: Boolean = false
    var radioStationIndex: Int = 0
    var radioVolumeSweepPct: Float = 0f
    var currentRadioTrackIndex: Int = 0
    var radioStationsHeard: MutableList<String> = mutableListOf()
    var radioTracksPlayed: Int = 0
    var stationAcoustics: MutableList<StationAcoustics> = mutableListOf()
    var signalIntercepts: MutableList<RadioSignalIntercept> = mutableListOf()
    var signalsDecoded: Int = 0
    var morseBurstsHeard: Int = 0
    var hullCreaks: Int = 0
    var hullCreaksEnabled: Boolean = true
    var shieldCrackles: Int = 0
    var dopplerFlyBys: Int = 0
    var uiVoicesPlayed: Int = 0
    var levelUpsCelebrated: Int = 0
    var powerSequencesPlayed: Int = 0
    var heatSinkEjects: Int = 0
    var proximityBeeps: Int = 0
    var lastProximityAlertPct: Float = 0f
    var sonicBooms: Int = 0
    var thundersHeard: Int = 0
    var ionStormsHeard: Int = 0
    var fuelScoopWhooshes: Int = 0
    var dockingClampsPlayed: Int = 0
    var airlockSeals: Int = 0
    var engineVoiceChanges: Int = 0
    var audioSync: AudioSyncState = AudioSyncState()
    var radioSignalStrengthPct: Float = 0f
    var cockpitPressurised: Boolean = true
    var audioLogs: MutableList<String> = mutableListOf()

    // Section 15: Graphics, Visual Effects & Engine (701-750)
    var renderQuality: RenderQualityTier = RenderQualityTier.HIGH
    var laserColour: LaserColour = LaserColour.CYAN
    var toneMapping: ToneMappingState = ToneMappingState()
    var postProcess: PostProcessState = PostProcessState()
    var cockpitGlass: CockpitGlassState = CockpitGlassState()
    var reflectionProbe: ReflectionProbe = ReflectionProbe("probe_default", "مسبار انعكاس افتراضي", "Default Reflection Probe")
    var volumetric: VolumetricState = VolumetricState()
    var cockpitPresentation: CockpitPresentationState = CockpitPresentationState()
    var cinematicFx: CinematicEffectState = CinematicEffectState()
    var pbrEnabled: Boolean = true
    var normalMapsEnabled: Boolean = true
    var ambientOcclusionPct: Float = 65f
    var metallicPct: Float = 55f
    var roughnessPct: Float = 38f
    var shadowsEnabled: Boolean = true
    var shadowCascades: Int = 3
    var emissiveThrustersPct: Float = 80f
    var reverseZEnabled: Boolean = true
    var msaaEnabled: Boolean = true
    var fxaaEnabled: Boolean = true
    var adaptiveTessellationPct: Float = 60f
    var starGlowSpriteScale: Float = 1.2f
    var sparksEmitted: Int = 0
    var shockwavesSpawned: Int = 0
    var shieldRipplesSpawned: Int = 0
    var lightningArcsSpawned: Int = 0
    var scanGridsDrawn: Int = 0
    var scorchDecalsApplied: Int = 0
    var debrisSpawned: Int = 0
    var floatingDebrisCount: Int = 0
    var bloomToggles: Int = 0
    var lensFlareIntensitySeen: Float = 0f
    var cockpitCracksSuffered: Int = 0
    var frostEvents: Int = 0
    var iceMeltEvents: Int = 0
    var hyperspaceEntries: Int = 0
    var godRaysFrames: Int = 0
    var heatHazeIntensity: Float = 0f
    var chromaticPulses: Int = 0
    var motionBlurStrength: Float = 0f
    var screenshotsTaken: Int = 0
    var visualEffects: MutableList<VisualEffectInstance> = mutableListOf()
    var floatingDebris: MutableList<FloatingDebris> = mutableListOf()
    var surfaceDecals: MutableList<SurfaceDecal> = mutableListOf()
    var laserPresetsUnlocked: MutableList<LaserColour> = mutableListOf(LaserColour.CYAN)
    var gpuBudgetPct: Float = 72f
    var frameTimeMsEma: Float = 16.4f
    var mailslotEntries: Int = 0
    var gravityMatchBest: Float = 0f
    var meshCollisions: Int = 0
    var lastDockingAt: Float = -999f
    fun stationEmergencyResolvedCount(): Int = stationEmergenciesResolved
    var scanTuningProgress: Float = 0f
    var fssTargetId: String? = null
    var cmbMapScans: Int = 0 // (#538)
    var goldilocksDetections: Int = 0 // (#540)
    var iceCoreSamples: Int = 0 // (#541)
    var stellarMetallicityAvg: Float = 0.02f // (#515)
    var archivedBodyClasses: MutableMap<String, String> = HashMap()

    fun worstWear(): WearComponent? = wearComponents.maxByOrNull { it.wearPct }

    fun gradeOf(res: ResourceType): OreGrade = oreGrades[res] ?: OreGrade.MEDIUM

    fun hasPassengerCargoSpace(): Boolean = passengerContracts.count { it.accepted && !it.delivered } < passengerCabins

    fun activeHaulTonnage(): Int = haulContracts.filter { it.accepted && !it.completed }.sumOf { it.requiredTons - it.deliveredTons }

    fun charismaBonus(): Float = 1f + tradeSkillLevel * 0.02f

    fun loanDebtTotal(): Int = bankLoans.sumOf { it.remaining }

    fun factionTier(faction: MajorFaction): FactionStandingTier =
        FactionStandingTier.fromReputation(factionReputation[faction] ?: 0)

    fun maxFuelCapacity(): Float = maxFuel + extraFuelTanksCount * 40f

    fun powerCapacityWatts(): Int {
        val baseW = 700 + (upgradeLevel(UpgradeType.ENGINE) - 1) * 140 + (if (hullType.dryMassTons > 90) 220 else 0)
        return if (reactorOverclock) (baseW * 1.35f).toInt() else baseW
    }

    fun powerUsedWatts(): Int {
        var w = 140 // Core thrusters + life basics
        if (shieldsPowered) w += shieldClass.wattCost + shieldBoostersCount * 45
        if (weaponsPowered) w += 150 + (upgradeLevel(UpgradeType.WEAPON) - 1) * 35
        if (scannerPowered) w += 85
        if (lifeSupportPowered) w += 65
        if (pointDefenseActive) w += 55
        if (headlightsOn) w += 20
        return w
    }

    fun powerOverloadPenalty(): Boolean = powerUsedWatts() > powerCapacityWatts()

    fun turnRateFactor(): Float {
        val focusTurn = if (powerFocus == PowerFocus.ENG) 1.18f else if (powerFocus == PowerFocus.SYS) 0.92f else 1.0f
        val massTurn = (1.0 / armorComposite.massMult).toFloat()
        return (focusTurn * massTurn / hullType.inertiaFactor).coerceIn(0.45f, 1.8f)
    }

    // Section 3: Planetary Entry, Landing, Rover & EVA Surface Exploration
    var beaconsPlacedCount: Int = 0
    var outpostsBuiltCount: Int = 0
    var exobiologySamplesCount: Int = 0
    var canyonRacesWonCount: Int = 0

    var flightDomain: FlightDomain = FlightDomain.SPACE
    var surfacePlanetId: String? = null
    var surfaceShipPos: Vec3 = Vec3(0f, 3500f, 650f)
    var surfaceShipVel: Vec3 = Vec3.ZERO
    var surfaceShipOrient: Quat = Quat.IDENTITY

    var roverDeployed: Boolean = false
    var roverPos: Vec3 = Vec3.ZERO
    var roverVel: Vec3 = Vec3.ZERO
    var roverOrient: Quat = Quat.IDENTITY

    var evaPos: Vec3 = Vec3.ZERO
    var evaVel: Vec3 = Vec3.ZERO
    var evaOrient: Quat = Quat.IDENTITY
    var oxygen: Float = 100f
    val maxOxygen: Float = 100f

    var landingGearDown: Boolean = false
    var altitudeMeters: Float = 0f
    var verticalSpeedMps: Float = 0f
    var groundElevationMeters: Float = 0f
    var terrainSlopeDeg: Float = 0f
    var reentryHeat: Float = 0f
    var pullUpWarning: Boolean = false
    var canyonRaceActive: Boolean = false
    var canyonRaceTimer: Float = 0f
    var canyonRingsCleared: Int = 0

    fun cargoMassTons(): Double = usedCargo() * 2.5
    fun totalMassTons(): Double = (hullType.dryMassTons * armorComposite.massMult) + cargoMassTons() + shieldBoostersCount * 3.0 + extraFuelTanksCount * 4.0
    fun massAccelFactor(): Double = (hullType.dryMassTons / totalMassTons().coerceAtLeast(1.0)).coerceIn(0.42, 1.0)
    fun remainingDeltaVMps(): Double {
        val ispBase = 16_000.0 + (upgradeLevel(UpgradeType.ENGINE) - 1) * 4_500.0 + fsdEngLevel * 2_500.0
        return OrbitalMechanics.computeDeltaVMps(ispBase, hullType.dryMassTons, cargoMassTons(), (fuel / maxFuelCapacity()).toDouble())
    }

    fun maxHull(): Float = (hullType.baseHull + (upgradeLevel(UpgradeType.HULL) - 1) * 45f) * armorComposite.hullMult
    fun maxShield(): Float {
        val base = hullType.baseShield + (upgradeLevel(UpgradeType.SHIELD) - 1) * 35f
        val hybridMult = if (unlockedHybridModules.contains(AlienHybridModule.GUARDIAN_SHIELD_MATRIX)) 1.35f else 1.0f
        return (base * shieldClass.capMult + shieldBoostersCount * 28f) * hybridMult
    }

    fun maxSublightSpeed(): Double {
        val focusMult = when (powerFocus) {
            PowerFocus.ENG -> 1.32
            PowerFocus.BALANCED -> 1.0
            else -> 0.88
        }
        val coldMult = if (coldBatteryPenalty) 0.86 else 1.0
        val powerMult = if (powerOverloadPenalty()) 0.70 else 1.0
        val emergMult = if (emergencyBatteryActive && fuel <= 0.1f) 0.35 else 1.0
        val engOverMult = 1.0 + engineerOverdriveCount * 0.08
        return (hullType.baseMaxSpeed + (upgradeLevel(UpgradeType.ENGINE) - 1) * 320.0) * focusMult * massAccelFactor() * coldMult * powerMult * emergMult * engOverMult
    }

    fun maxSupercruiseC(): Double {
        val focusMult = if (powerFocus == PowerFocus.ENG) 1.25 else 1.0
        val hybridMult = if (unlockedHybridModules.contains(AlienHybridModule.SINGULARITY_FSD_CORE)) 1.20 else 1.0
        return (60.0 + (upgradeLevel(UpgradeType.ENGINE) - 1) * 55.0 + fsdEngLevel * 25.0) * focusMult * hybridMult
    }

    fun maxCargo(): Int = hullType.baseCargo + (upgradeLevel(UpgradeType.CARGO) - 1) * 14
    fun laserDamage(): Float {
        val focusMult = if (powerFocus == PowerFocus.WEP) 1.25f else 1.0f
        val ocMult = if (reactorOverclock) 1.35f else 1.0f
        val hybridMult = if (unlockedHybridModules.contains(AlienHybridModule.CRYSTAL_PLASMA_CONDUIT)) 1.28f else 1.0f
        return (16f + (upgradeLevel(UpgradeType.WEAPON) - 1) * 7f) * focusMult * weaponMountMode.dmgMult * ocMult * hybridMult
    }
    fun fireRate(): Float = if (powerFocus == PowerFocus.WEP) hullType.baseFireRate * 0.72f else hullType.baseFireRate
    fun miningPower(): Float = 26f + (upgradeLevel(UpgradeType.SCANNER) - 1) * 12f
    fun scanRangeMeters(): Double {
        val base = 4_800.0 + (upgradeLevel(UpgradeType.SCANNER) - 1) * 1_200.0
        return if (scannerPowered) base * 1.45 else base * 0.45
    }
    fun maxMissiles(): Int = hullType.missileCap + (upgradeLevel(UpgradeType.WEAPON) - 1)

    fun usedCargo(): Int = cargo.values.sum()
    fun freeCargo(): Int = (maxCargo() - usedCargo()).coerceAtLeast(0)

    fun addCargo(type: ResourceType, amount: Int): Int {
        val canTake = amount.coerceAtMost(freeCargo())
        if (canTake > 0) {
            cargo[type] = (cargo[type] ?: 0) + canTake
        }
        return canTake
    }

    fun removeCargo(type: ResourceType, amount: Int): Int {
        val current = cargo[type] ?: 0
        val taken = amount.coerceAtMost(current)
        if (taken > 0) {
            val left = current - taken
            if (left <= 0) cargo.remove(type) else cargo[type] = left
        }
        return taken
    }
}

data class RadarBlip(
    val dx: Float,
    val dy: Float,
    val dz: Float,
    val color: Int,
    val size: Float
)

data class TargetMarker(
    val id: String,
    val label: String,
    val formattedDistance: String,
    val projection: ScreenProjection,
    val color: Int,
    val hpFraction: Float = -1f,
    val isLocked: Boolean = false
)

data class HudSnapshot(
    val language: Language,
    val systemName: String,
    val spectralClass: String,
    val starKind: StarKind,
    val dangerLevel: Int,
    val galCoordLabel: String,
    val speedFormatted: String,
    val supercruiseActive: Boolean,
    val autopilotActive: Boolean,
    val powerFocus: PowerFocus,
    val heat: Float,
    val scoopingFuel: Boolean,
    val throttle: Float,
    val boosting: Boolean,
    val hull: Float,
    val maxHull: Float,
    val shield: Float,
    val maxShield: Float,
    val fuel: Float,
    val maxFuel: Float,
    val credits: Int,
    val level: Int,
    val missiles: Int,
    val maxMissiles: Int,
    val cargoUsed: Int,
    val cargoMax: Int,
    val radarBlips: List<RadarBlip>,
    val markers: List<TargetMarker>,
    val nearStationName: String?,
    val nearWarpGateName: String?,
    val nearWarpTargetSeed: Long,
    val nearWarpTargetIndex: Int,
    val nearOrbitalPlanetName: String?,
    val nearOrbitalCanHarvest: Boolean,
    val nearSignalName: String?,
    val nearWormholeName: String? = null,
    val activeNebulaHazard: String? = null,
    val activeHazardWarning: String? = null,
    val discoveredPhenomenaCount: Int = 0,
    val miningActive: Boolean,
    val miningProgress: Float,
    val warpTimer: Float,
    val statusBanner: String?,
    val activeMissionText: String?,
    val lockedTargetLabel: String?,
    val cameraMode: CameraMode,
    val gyroEnabled: Boolean,
    val flightAssist: Boolean,
    val deltaVFormatted: String = "0 m/s",
    val massTons: Double = 48.0,
    val timeDilationFactor: Double = 1.0,
    val oberthBonusPct: Int = 0,
    val gravityG: Float = 0f,
    val periapsisLabel: String? = null,
    val apoapsisLabel: String? = null,
    val leadProj: ScreenProjection? = null,
    val signalBlackout: Boolean = false,
    val aerobrakingActive: Boolean = false,
    val purgeCooldown: Float = 0f,
    val probeCooldown: Float = 0f,
    val solarPanelsBroken: Boolean = false,
    val flightDomain: FlightDomain = FlightDomain.SPACE,
    val surfacePlanetName: String? = null,
    val altitudeMeters: Float = 0f,
    val verticalSpeedMps: Float = 0f,
    val surfaceGravityG: Float = 1f,
    val landingGearDown: Boolean = false,
    val roverDeployed: Boolean = false,
    val oxygen: Float = 100f,
    val maxOxygen: Float = 100f,
    val reentryHeat: Float = 0f,
    val pullUpWarning: Boolean = false,
    val terrainSlopeDeg: Float = 0f,
    val surfaceDustStorm: Boolean = false,
    val nearSurfacePoiLabel: String? = null,
    val canBoardOrDockShip: Boolean = false,
    val canRecallShip: Boolean = false,
    val canWeldShip: Boolean = false,
    val canyonRaceText: String? = null,
    val nearStarportService: Boolean = false,
    val thermalScannerActive: Boolean = false,
    val fsdSupercharge: Float = 1.0f,
    val heatSinkCharges: Int = 3,
    val solarCollectorsActive: Boolean = false,
    val eclipseShielded: Boolean = false,
    val inExclusionZone: Boolean = false,
    val radiationFluxWatts: Double = 0.0,
    val subTarget: SubTargetSystem = SubTargetSystem.HULL,
    val silentRunning: Boolean = false,
    val cloakActive: Boolean = false,
    val reactorOverclock: Boolean = false,
    val headlightsOn: Boolean = true,
    val cargoScoopOpen: Boolean = false,
    val canopyCracked: Boolean = false,
    val canopyOxygenTimer: Float = 120f,
    val hullStressPct: Float = 0f,
    val chaffCharges: Int = 6,
    val flareCharges: Int = 6,
    val scbCharges: Int = 3,
    val afmuCharges: Int = 4,
    val fireGroup: FireGroup = FireGroup.GROUP_1,
    val inShipInterior: Boolean = false,
    val interiorRoomIdx: Int = 0,
    val rearThreatDist: String? = null,
    val usedWatts: Int = 400,
    val totalWatts: Int = 700,
    val fleetCarrierOwned: Boolean = false,
    val autoDockingActive: Boolean = false,
    val distressBeaconActive: Boolean = false,
    val equippedWeapon: WeaponType = WeaponType.PULSE_LASER,
    val equippedOrdnance: OrdnanceType = OrdnanceType.HOMING_MISSILE,
    val multiCannonAmmo: Int = 240,
    val specialOrdnanceAmmo: Int = 6,
    val wingmanCommand: WingmanCommand = WingmanCommand.DEFEND_PLAYER,
    val wingmanSquadCount: Int = 1,
    val notorietyLevel: Int = 0,
    val playerBountyCredits: Int = 0,
    val killStreak: Int = 0,
    val critFlashActive: Boolean = false,
    val pirateDemandActive: Boolean = false,
    val wakeAnomalyNear: Boolean = false,
    val noFireZoneActive: Boolean = false,
    val stationUnderSiege: Boolean = false,
    val fleetBattleActive: Boolean = false,
    // Section 8 HUD Snapshot Fields
    val controllingFaction: MajorFaction = MajorFaction.TERRAN_ALLIANCE,
    val systemEconState: SystemEconState = SystemEconState.BOOM,
    val systemLawLevel: SystemLawLevel = SystemLawLevel.STANDARD,
    val alienLexiconWords: Int = 0,
    val guardianArtifacts: Int = 0,
    val hyperdictionActive: Boolean = false,
    val nearEntityInteractLabel: String? = null,
    val nearAsteroidBaseName: String? = null,
    val activeDistressTrader: Boolean = false,
    val festivalRaceAvailable: Boolean = false,
    // Section 9 HUD Snapshot Fields — Trade, Industry & Economy
    val stationSpecialization: StationSpecialization = StationSpecialization.INDUSTRIAL,
    val stationTechTier: Int = 2,
    val marketDay: Int = 1,
    val tradeSkillLevel: Int = 1,
    val stolenLotsCount: Int = 0,
    val volatileCargoActive: Boolean = false,
    val volatileIntegrityPct: Float = 100f,
    val passengerContractsActive: Int = 0,
    val fleetShipCount: Int = 0,
    val fleetLastProfit: Int = 0,
    val loanDebtTotal: Int = 0,
    val stockPortfolioValue: Int = 0,
    val homeStationLoyalty: Int = 0,
    val secondaryCurrency: Int = 0,
    val wearAlertActive: Boolean = false,
    val nearGiantHaulerName: String? = null,
    val strandedShipNearby: Boolean = false,
    val contrabandAboard: Boolean = false,
    val dockingFeeDue: Int = 0,
    // Section 10 HUD Snapshot Fields — Advanced Mining & Resource Extraction
    val miningLaserType: MiningLaserType = MiningLaserType.BASIC,
    val miningHeatPct: Float = 0f,
    val miningBeamSplits: Int = 0,
    val asteroidClass: AsteroidClass = AsteroidClass.ROCKY,
    val asteroidCorePct: Int = 0,
    val asteroidCoreResource: ResourceType = ResourceType.IRON,
    val asteroidHeatPct: Float = 0f,
    val asteroidFractured: Boolean = false,
    val interiorScanTarget: String? = null,
    val extractedOreTons: Int = 0,
    val extractedOreValue: Int = 0,
    val refineryRunning: Boolean = false,
    val refineryHeatPct: Float = 0f,
    val refineryEfficiencyPct: Float = 100f,
    val refineryQueueCount: Int = 0,
    val collectorDronesActive: Int = 0,
    val miningPlatformCount: Int = 0,
    val rivalMinerNearby: String? = null,
    val ringHotspotNearby: String? = null,
    val extractionSiteTier: ExtractionSiteTier = ExtractionSiteTier.LOW,
    val cometTailNearby: Boolean = false,
    val salvageWreckNearby: String? = null,
    val dustDensityPct: Int = 0,
    val gasScoopActive: Boolean = false,
    val gasScoopGas: ResourceType? = null,
    val miningSkillLevel: Int = 1,
    val miningSessionCredits: Int = 0,
    val limpetsOwned: Int = 6,
    val darkMatterScoopActive: Boolean = false,
    val miningWarning: String? = null,
    // Section 11 HUD Snapshot Fields — Scientific Research, Survey & Astronomy
    val activeRadioBand: RadioBand = RadioBand.VHF,
    val radioFreqHz: Float = 148f,
    val fssLockTarget: String? = null,
    val fssTuningPct: Int = 0,
    val scanCoveragePct: Int = 0,
    val orbitalMapActive: Boolean = false,
    val earthSimilarityIndex: Float = 0f,
    val bioSignatureLabel: String? = null,
    val metallicityPct: Float = 0f,
    val geigerDoseMsv: Float = 12f,
    val radiationDanger: Boolean = false,
    val gravitationalWaveNear: Boolean = false,
    val xenoSignalNear: Boolean = false,
    val derelictObservatoryNear: String? = null,
    val photoModeActive: Boolean = false,
    val opticalZoom: Float = 1f,
    val predictedEventLabel: String? = null,
    val predictedEventHours: Float = 0f,
    val goldilocksBodyNear: String? = null,
    val constellationName: String? = null,
    val discoveriesCount: Int = 0,
    val furthestDistanceLy: Float = 0f,
    val labSamplesHeld: Int = 0,
    val scienceCredits: Int = 0,
    val anomalyDetectorPulse: Boolean = false,
    val triangulationProgress: Int = 0,
    // Section 12 HUD Snapshot Fields — Space Stations & Living Megastructures (grouped)
    val stationHud: StationHudSnapshot = StationHudSnapshot(),
    // Section 13 HUD Snapshot Fields — Navigation AI & Living Space Traffic (grouped)
    val trafficHud: TrafficHudSnapshot = TrafficHudSnapshot(),
    // Section 14 HUD Snapshot Fields — Story, Narrative & Branching Missions (grouped)
    val storyHud: StoryHudSnapshot = StoryHudSnapshot(),
    // Section 15 HUD Snapshot Fields — Graphics, Visual Effects & Engine (grouped)
    val graphicsHud: GraphicsHudSnapshot = GraphicsHudSnapshot(),
    // Section 16 HUD Snapshot Fields — Audio, Music & Sound Mixing (grouped)
    val audioHud: AudioHudSnapshot = AudioHudSnapshot(),
    // Section 17 HUD Snapshot Fields — UI, Gameplay Flow & Controls (grouped)
    val uiHud: UiHudSnapshot = UiHudSnapshot(),
    // Section 18 HUD Snapshot Fields — Progression, Skills & Achievements (grouped)
    val progressionHud: ProgressionHudSnapshot = ProgressionHudSnapshot(),
    // Section 19 HUD Snapshot Fields — Multiplayer & Cloud Services (grouped)
    val networkHud: NetworkHudSnapshot = NetworkHudSnapshot(),
    // Section 20 HUD Snapshot Fields — Performance & Compatibility (grouped)
    val perfHud: PerformanceHudSnapshot = PerformanceHudSnapshot(),
    /** (#167) Simulation clock, used by the HUD to debounce command buttons. */
    val simTimeSec: Float = 0f
)
/** Section 12 HUD group: station docking, megastructures & living-station state. */
data class StationHudSnapshot(
    val nearStationArchitecture: StationArchitecture? = null,
    val stationSpinRpm: Float = 0f,
    val dockingSequenceActive: Boolean = false,
    val assignedPad: Int = 0,
    val radioGranted: Boolean = false,
    val harborAlignmentPct: Float = 0f,
    val dockingCountdownSec: Float = 0f,
    val mailSlotInRange: Boolean = false,
    val gravityMatchPct: Float = 0f,
    val concourseAvailable: Boolean = false,
    val observationDeckAvailable: Boolean = false,
    val stationPopulationThousands: Int = 0,
    val litWindowsPct: Int = 0,
    val stationEmergencyActive: Boolean = false,
    val emergencyCrewTrapped: Int = 0,
    val nearMegastructureName: String? = null,
    val megastructureKind: MegastructureKind? = null,
    val spaceElevatorInRange: Boolean = false,
    val orbitalRingNear: Boolean = false,
    val ringworldNear: Boolean = false,
    val hyperlaneRingNear: Boolean = false,
    val graveyardNear: String? = null,
    val penalColonyNear: String? = null,
    val fuelDepotNear: Boolean = false,
    val shipyardNear: String? = null,
    val radioArrayNear: Boolean = false,
    val biohazardLabNear: Boolean = false,
    val vonNeumannNear: Boolean = false,
    val derelictGeneratorNear: Boolean = false,
    val gasTankFarmNear: Boolean = false,
    val cargoArmCount: Int = 0,
    val defenceTowerCount: Int = 0,
    val constructionProjectActive: Boolean = false,
    val constructionProgressPct: Int = 0,
    val playerStationModules: Int = 0,
    val raceCourseActive: Boolean = false,
    val raceGatesPassed: Int = 0,
    val tugAvailable: Boolean = false,
    val trafficViolation: Boolean = false,
    val stationTrafficWarning: String? = null
)

/** Section 13 HUD group: living civilian traffic, wakes, chatter & IFF. */
data class TrafficHudSnapshot(
    val vesselsInSystem: Int = 0,
    val freightersDocked: Int = 0,
    val gateQueueSize: Int = 0,
    val passengerBusesActive: Int = 0,
    val miningFleetsActive: Int = 0,
    val policeVessels: Int = 0,
    val rivalHuntersNear: Int = 0,
    val militaryConvoys: Int = 0,
    val maintenanceShuttles: Int = 0,
    val scienceVessels: Int = 0,
    val luxuryCruisers: Int = 0,
    val smugglingShipsNear: Int = 0,
    val debrisLootAvailable: Int = 0,
    val wakesInSpace: Int = 0,
    val highWakeNear: Boolean = false,
    val nearVesselName: String? = null,
    val nearVesselRole: String? = null,
    val nearVesselIff: IffStatus = IffStatus.NEUTRAL,
    val nearVesselHostile: Boolean = false,
    val nearVesselSpeedMps: Float = 0f,
    val weaponDrawnWarning: Boolean = false,
    val policeScanWarning: Boolean = false,
    val friendlyFireWarning: Boolean = false,
    val trafficIncidentActive: Boolean = false,
    val incidentDescription: String? = null,
    val gateQueueWarning: Boolean = false,
    val chatterLine: String? = null,
    val chatterSpeaker: String? = null,
    val ghostContactNear: Boolean = false,
    val alienScoutNear: Boolean = false,
    val ancientDroneNear: Boolean = false,
    val distressBeaconAvailable: Boolean = false,
    val wingmanComment: String? = null,
    val wingmanBodyguard: Boolean = false,
    val focusTargetLocked: Boolean = false,
    val enemySkillPct: Int = 0,
    val bossEnraged: Boolean = false,
    val reinforcementsIncoming: Boolean = false,
    val celebrationLightsActive: Boolean = false,
    val orbitalLaneBusy: Boolean = false,
    val lightsOnFlag: Boolean = false,
    val logEntriesCount: Int = 0,
    val shipsScannedTotal: Int = 0,
    val trafficScanMode: Boolean = false
)


// =========================================================================
// Section 9: Economy, Trade, Industry & Manufacturing (401-450)
// =========================================================================

enum class StationSpecialization(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val icon: String
) {
    AGRICULTURAL("agri", "زراعي", "Agricultural", "🌾"),
    MINING_OUTPOST("mining", "تعديني", "Mining Outpost", "⛏"),
    INDUSTRIAL("industrial", "صناعي", "Industrial", "🏭"),
    HIGH_TECH("hitech", "تقني عالٍ", "High-Tech", "🛰"),
    EXTRACTION("extraction", "استخراجي", "Extraction", "🛢"),
    TOURISM("tourism", "سياحي", "Tourism", "🏖"),
    MILITARY("military", "عسكري", "Military", "🎖");

    companion object {
        fun fromId(id: String?): StationSpecialization? = entries.firstOrNull { it.id == id }
    }
}

/** Section 9 (#422): Ore purity grades — low, medium, 99% pure. */
enum class OreGrade(val nameAr: String, val nameEn: String, val valueMult: Float, val badge: String) {
    LOW("نقاء منخفض", "Low Grade", 0.55f, "▁"),
    MEDIUM("نقاء متوسط", "Medium Grade", 1.00f, "▄"),
    PURE("نقي 99%", "99% Pure", 1.85f, "█");

    companion object {
        fun fromPurity(pct: Int): OreGrade = when {
            pct >= 90 -> PURE
            pct >= 55 -> MEDIUM
            else -> LOW
        }
    }
}

/** Section 9 (#414, #416): Legal condition of a cargo lot. */
enum class CargoCondition(val nameAr: String, val nameEn: String, val priceMult: Float) {
    CLEAN("سليمة قانونياً", "Clean", 1.00f),
    STOLEN("مسروقة", "Stolen", 0.62f),
    CONTAMINATED("ملوثة/مغشوشة", "Contaminated", 0.40f);

    companion object {
        fun fromId(id: String?): CargoCondition = entries.firstOrNull { it.name == id } ?: CLEAN
    }
}

/** Section 9 (#412): Galactic stock exchange sectors. */
enum class StockSector(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val initialPrice: Int,
    val volatility: Float
) {
    MINING_CORP("mining", "شركة التعدين العميق", "Deep-Core Mining Corp", 240, 0.09f),
    STATION_REIT("stations", "صندوق المحطات المدارية", "Orbital Stations REIT", 180, 0.05f),
    SHIPPING_LINE("shipping", "خط الشحن المجري", "Galactic Shipping Line", 320, 0.11f),
    TECH_CARTEL("tech", "اتحاد التقنيات الكمومية", "Quantum Tech Cartel", 410, 0.14f),
    DEFENSE_CORP("defense", "شركة الدفاع الحدودي", "Frontier Defense Corp", 360, 0.12f);

    companion object {
        fun fromId(id: String?): StockSector? = entries.firstOrNull { it.id == id }
    }
}

class StockListing(
    val sector: StockSector,
    var price: Float = sector.initialPrice.toFloat(),
    var previousClose: Float = sector.initialPrice.toFloat(),
    var dividendYieldPct: Float = 2.5f
) {
    val trendPct: Float get() = if (previousClose > 1f) (price - previousClose) / previousClose * 100f else 0f
}

class StockHolding(
    var shares: Int = 0,
    var avgPrice: Float = 0f
) {
    val marketValue: Float get() = shares * avgPrice
}

/** Section 9 (#406, #407, #408): Crafting, workshop & refinery outputs. */
enum class CraftOutputKind(val nameAr: String, val nameEn: String) {
    ORDNANCE("ذخيرة/صواريخ", "Ordnance"),
    CONSUMABLE("مستهلكات", "Consumables"),
    ALLOY("سبيكة نقية", "Refined Alloy"),
    MODULE("وحدة أسطورية", "Legendary Module"),
    CREDITS("رصيد", "Credits")
}

data class CraftingRecipe(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val inputs: Map<ResourceType, Int>,
    val outputKind: CraftOutputKind,
    val outputId: String,
    val outputAmount: Int = 1,
    val creditCost: Int = 0,
    val requiresBlueprint: Boolean = false,
    val stationTierNeeded: Int = 1
)

/** Section 9 (#428, #446): Consumable supply shop items. */
enum class ConsumableType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val price: Int,
    val engineerPrice: Int,
    val minTechTier: Int
) {
    MISSILE_PACK("missiles", "حزمة صواريخ موجهة (+4)", "Homing Missile Pack (+4)", 420, 0, 1),
    CHAFF_PACK("chaff", "رقائق مضللة (+2)", "Chaff Dispenser Pack (+2)", 180, 0, 1),
    FLARE_PACK("flare", "شعلات حرارية (+2)", "Thermal Flare Pack (+2)", 160, 0, 1),
    BATTERY_CELL("battery", "خلية بطارية احتياطية", "Emergency Battery Cell", 240, 0, 1),
    MEAL_PACK("meal", "وجبات رواد الفضاء", "Astronaut Ration Meals", 90, 0, 1),
    SCANNER_KIT("scanner", "طقم مسح استكشافي", "Deep Survey Scanner Kit", 300, 0, 2),
    HEAT_SINK_PACK("heatsink", "مبردات حرارية (+1)", "Heat Sink Cartridge (+1)", 260, 0, 1),
    AFMU_PACK("afmu", "شحنة إصلاح AFMU (+1)", "AFMU Repair Charge (+1)", 340, 0, 2),
    LIMPET_PACK("limpet", "ليمبيت جمع (+2)", "Collector Limpet Pack (+2)", 200, 0, 2),
    ELITE_MODULE("elite", "نواة نخبوية (عملة المهندسين)", "Elite Core Module (Engineer Credits)", 0, 8, 3)
}

/** Section 9 (#407, #442, #420): Blueprints for legendary gear, safely vaulted. */
data class ShipBlueprint(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val tier: Int,
    val price: Int,
    val descAr: String,
    val descEn: String,
    val unlocksWeapon: WeaponType? = null
)

/** Section 9 (#410, #411): Automated trade fleet vessel. */
data class TradeFleetShip(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val captainAr: String,
    val captainEn: String,
    val cargoTons: Int,
    val buyPrice: Int,
    var routeFromSeed: Long,
    var routeToSeed: Long,
    var resource: ResourceType = ResourceType.HYDRO_FOOD,
    var legProgress: Float = 0f,
    var earnedTotal: Int = 0,
    var lastRunProfit: Int = 0,
    var attackedRuns: Int = 0,
    var damagedPct: Float = 0f
)

/** Section 9 (#413): Multi-trip bulk haul contract (500 tons within a deadline). */
class HaulContract(
    val id: String,
    val resource: ResourceType,
    val requiredTons: Int,
    val rewardPerTon: Int,
    val deadlineHours: Float,
    val originNameAr: String,
    val originNameEn: String,
    val destNameAr: String,
    val destNameEn: String,
    val destSeed: Long,
    var deliveredTons: Int = 0,
    var hoursLeft: Float = deadlineHours,
    var accepted: Boolean = false,
    var completed: Boolean = false
) {
    val progressFrac: Float get() = (deliveredTons.toFloat() / requiredTons.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** Section 9 (#427): Data courier contract — no cargo space needed. */
class CourierContract(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val rewardCredits: Int,
    val destSeed: Long,
    val destNameAr: String,
    val destNameEn: String,
    val encrypted: Boolean = false,
    var hoursLeft: Float = 18f,
    var accepted: Boolean = false,
    var delivered: Boolean = false
)

enum class PassengerKind(val nameAr: String, val nameEn: String, val payMult: Float) {
    ECONOMY("درجة اقتصادية", "Economy Class", 1.0f),
    VIP("مقصورة فاخرة VIP", "Luxury VIP Cabin", 2.4f),
    TOURIST("سائح مجري", "Galactic Tourist", 1.6f),
    SCIENTIST("بعثة علمية", "Science Expedition", 1.8f),
    REFUGEE("لاجئ منكوب", "Crisis Refugee", 0.7f)
}

/** Section 9 (#433, #434): Passenger cabin contracts with in-flight requests. */
class PassengerContract(
    val id: String,
    val kind: PassengerKind,
    val nameAr: String,
    val nameEn: String,
    val rewardCredits: Int,
    val destNameAr: String,
    val destNameEn: String,
    val destSeed: Long,
    var satisfaction: Int = 100,
    var requestAr: String = "",
    var requestEn: String = "",
    var requestFulfilled: Boolean = false,
    var accepted: Boolean = false,
    var delivered: Boolean = false
)

/** Section 9 (#431): Volatile / timed cargo that decays with heat & damage. */
class VolatileCargoRun(
    val resource: ResourceType,
    var amount: Int,
    var integrityPct: Float = 100f,
    val heatSensitive: Boolean = true,
    val explosive: Boolean = false
)

/** Section 9 (#417): Galactic bank loan with interest & legal consequences. */
class BankLoan(
    val id: String,
    val principal: Int,
    var remaining: Int,
    val interestRatePct: Float,
    var daysLeft: Int,
    var daysOverdue: Int = 0,
    var defaulted: Boolean = false
)

/** Section 9 (#420): Station auction lot (used ships & military blueprints). */
class AuctionLot(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    var currentBid: Int,
    val isBlueprint: Boolean,
    val ship: ShipHullType? = null,
    val blueprintId: String? = null,
    var hoursLeft: Float = 36f,
    var sold: Boolean = false
)

/** Section 9 (#421): Component wear from use — needs replacement, not just repair. */
class WearComponent(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val replacementCost: Int,
    var wearPct: Float = 0f
) {
    val needsReplacement: Boolean get() = wearPct >= 85f
}

/** Section 9 (#419): Armed escort hire for high-risk hauls. */
class EscortContract(
    val id: String,
    val callsignAr: String,
    val callsignEn: String,
    val firepower: Int,
    val dailyCost: Int,
    var daysLeft: Int = 3,
    var piratesKilled: Int = 0
)

/** Section 9 (#435): Exclusive asteroid field mining rights (recurring yield). */
class MiningRightsClaim(
    val fieldId: String,
    val systemSeed: Long,
    val nameAr: String,
    val nameEn: String,
    val resource: ResourceType,
    val dailyYield: Int,
    var daysLeft: Int = 7
)

/** Section 9 (#444): Stranded ship refuelling contract in open space. */
class RefuelJob(
    val id: String,
    val shipNameAr: String,
    val shipNameEn: String,
    val fuelNeeded: Float,
    val rewardCredits: Int,
    val pos: Vec3d = Vec3d.ZERO,
    var rescued: Boolean = false
)

/** Section 9 (#425, #437, #448): Giant trade convoy vessels that move market prices. */
class GiantTradeHauler(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val cargoResource: ResourceType,
    val cargoTons: Int,
    var phase: Float = 0f,
    var alive: Boolean = true,
    var sabotaged: Boolean = false
)

/** Section 9 (#404): 7-day price history point for a commodity. */
data class PriceHistoryPoint(val day: Int, val price: Int)

/** Section 9 (#403): Trade route planner suggestion. */
data class TradeRouteSuggestion(
    val resource: ResourceType,
    val fromStationAr: String,
    val fromStationEn: String,
    val toStationAr: String,
    val toStationEn: String,
    val buyPrice: Int,
    val sellPrice: Int,
    val distanceLy: Double
) {
    val profitPerTon: Int get() = (sellPrice - buyPrice).coerceAtLeast(0)
}

/** Section 9 (#411, #447): Daily profit & loss ledger row. */
data class PnlEntry(
    val day: Int,
    val revenue: Int,
    val expenses: Int,
    val noteAr: String,
    val noteEn: String
) {
    val net: Int get() = revenue - expenses
}

/** Section 9 (#445): Planetary rare export good unique to one world. */
data class RareGood(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val resource: ResourceType,
    val originSeed: Long,
    val originAr: String,
    val originEn: String,
    val exportBonus: Int
)

/** Section 9 (#443): Geographic data listing on the free data market. */
class GeoDataListing(
    val id: String,
    val planetNameAr: String,
    val planetNameEn: String,
    val systemNameAr: String,
    val systemNameEn: String,
    val valueCredits: Int,
    val rare: Boolean = false,
    var sold: Boolean = false
)

/** Section 9 (#447): Aggregate trade statistics. */
data class TradeStatistics(
    val totalTons: Int = 0,
    val biggestDealCredits: Int = 0,
    val totalProfit: Int = 0,
    val profitPerLy: Double = 0.0,
    val contractsCompleted: Int = 0
)

/** Section 9 (#424): Price manipulation / station siege state. */
class MarketSiege(
    val stationId: String,
    val resource: ResourceType,
    var hoursLeft: Float,
    val priceMultiplier: Float = 2.2f
)

// =========================================================================
// Section 10: Advanced Mining & Resource Extraction (451-500)
// =========================================================================

/** (#462) Asteroid hardness classes — ice is brittle, crystalline is dangerous. */
enum class AsteroidClass(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val hardnessMult: Float,
    val yieldMult: Float,
    val heatMult: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float
) {
    ICY("icy", "جليدي هش", "Brittle Icy", 0.55f, 0.85f, 0.6f, 0.72f, 0.92f, 1.0f),
    ROCKY("rocky", "صخري متوسط", "Rocky", 1.0f, 1.0f, 1.0f, 0.66f, 0.62f, 0.58f),
    METALLIC("metallic", "معدني صلب", "Metallic Dense", 1.7f, 1.35f, 1.25f, 0.74f, 0.76f, 0.84f),
    CRYSTALLINE("crystalline", "بلوري خطير", "Dangerous Crystalline", 2.1f, 1.9f, 1.9f, 0.88f, 0.42f, 0.96f);

    companion object {
        fun fromId(id: String?): AsteroidClass = entries.firstOrNull { it.id == id } ?: ROCKY
    }
}

/** (#464, #465) Resource extraction site density tiers. */
enum class ExtractionSiteTier(
    val nameAr: String,
    val nameEn: String,
    val yieldMult: Float,
    val pirateMult: Float,
    val badge: String
) {
    LOW("موقع منخفض الكثافة", "Low RES", 0.85f, 0.4f, "◇"),
    HIGH("موقع عالي الكثافة", "High RES", 1.45f, 1.0f, "◆"),
    HAZARDOUS("موقع خطير (HazRES)", "Hazardous RES", 2.20f, 2.1f, "☠")
}

/** (#474, #475) Mining laser tiers — efficient short-focus or fast dual beams. */
enum class MiningLaserType(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val price: Int,
    val powerMult: Float,
    val heatMult: Float,
    val rangeMult: Float,
    val descAr: String,
    val descEn: String
) {
    BASIC("basic", "ليزر تعدين قياسي", "Stock Mining Laser", 0, 1.0f, 1.0f, 1.0f, "شعاع متوازن للمبتدئين", "Balanced starter beam"),
    SHORT_FOCUS("short", "ليزر مركّز عالي الكفاءة", "Short-Focus Efficient Laser", 2_400, 1.55f, 0.85f, 0.75f, "قوة حفر عالية بمدى أقصر وحرارة أعلى", "High yield, shorter range, hotter beam"),
    DUAL_BEAM("dual", "ليزر مزدوج سريع", "Twin Rapid Abrasion Laser", 3_100, 0.85f, 1.35f, 1.25f, "شعاعان سريعان لتفكيك الشظايا", "Two rapid beams for fragment breakdown")
}

/** (#451, #471, #480, #493) Volumetric composition of an asteroid interior. */
class AsteroidInterior(
    val asteroidId: String,
    val coreResource: ResourceType,
    val corePurityPct: Int,
    val hasDiamondCore: Boolean = false,
    val hasGasPocket: Boolean = false,
    val hasLatentOrganism: Boolean = false,
    val hasIronCore: Boolean = false,
    val scanRevealed: Boolean = false,
    var fractured: Boolean = false,
    var surfaceDeposits: Int = 3,
    var crackStage: Int = 0
) {
    /** (#480) X-ray scan reveals the internal veins. */
    fun veinSummary(lang: Language): String = Localization.text(
        lang,
        "اللب: ${coreResource.nameAr} ${corePurityPct}%${if (hasDiamondCore) " + نواة ألماس" else ""}${if (hasGasPocket) " + جيب غاز متفجر" else ""}${if (hasIronCore) " + نواة حديدية غير قابلة للكسر" else ""}",
        "Core: ${coreResource.nameEn} ${corePurityPct}%${if (hasDiamondCore) " + diamond core" else ""}${if (hasGasPocket) " + volatile gas pocket" else ""}${if (hasIronCore) " + unbreakable iron core" else ""}"
    )
}

/** (#454) Prospector drone results. */
class ProspectorReading(
    val asteroidId: String,
    val resource: ResourceType,
    val purityPct: Int,
    val richness: Float,
    val grade: OreGrade,
    val timeLeft: Float = 90f
)

/** (#455) Collector drone that scoops fragments automatically. */
class CollectorDrone(
    val id: String,
    var pos: Vec3d,
    var life: Float = 55f,
    var collected: Int = 0,
    var targetId: String? = null
)

/** (#472) Automated mining platform left on a huge asteroid. */
class MiningPlatform(
    val id: String,
    val asteroidId: String,
    val systemSeed: Long,
    var pos: Vec3d,
    val resource: ResourceType,
    var storedOre: Int = 0,
    var ratePerMin: Float = 1.2f,
    var active: Boolean = true,
    var hoursAlive: Float = 0f
)

/** (#498) Ring hotspot discovered by the surface-ring scanner. */
class RingHotspot(
    val id: String,
    val planetId: String,
    val planetNameAr: String,
    val planetNameEn: String,
    val pos: Vec3d,
    val resource: ResourceType,
    val richness: Float,
    val discovered: Boolean = false
)

/** (#487) Weekly mining production challenge. */
class MiningContest(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val targetTons: Int,
    var progressTons: Int = 0,
    val rewardCredits: Int,
    var rivalGuildProgress: Int = 0,
    var completed: Boolean = false
)

/** (#486) Asteroid location map sold to mining institutions. */
data class AsteroidMapListing(
    val id: String,
    val systemNameAr: String,
    val systemNameEn: String,
    val resource: ResourceType,
    val richness: Float,
    val valueCredits: Int,
    var sold: Boolean = false
)

/** (#473) Rival NPC miner that excavates beside the player. */
class RivalMiner(
    val id: String,
    val callsignAr: String,
    val callsignEn: String,
    var pos: Vec3d,
    var orientation: Quat = Quat.IDENTITY,
    val skill: Float = 1.0f,
    var tonsMined: Int = 0,
    var hostile: Boolean = false,
    var friendly: Boolean = false,
    var alive: Boolean = true
)

/** (#459) Comet tail ice & residue harvesting state. */
class CometHarvestState(
    val cometId: String,
    var tailIceCollected: Int = 0,
    var residualHeatEnergy: Float = 0f
)

/** (#460) War salvage wreck that can be cut apart with plasma cutters. */
class SalvageWreck(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val radiusMeters: Double,
    val scrapAmount: Int,
    val rareComponent: ResourceType,
    var cutProgress: Float = 0f,
    var salvaged: Boolean = false
)

/** (#469) Asteroid dust cloud emitted while mining. */
class AsteroidDustCloud(
    val id: String,
    var pos: Vec3d,
    var life: Float = 90f,
    var density: Float = 0.6f,
    val colorR: Float = 0.72f,
    val colorG: Float = 0.74f,
    val colorB: Float = 0.78f
)

/** (#458) Helium-3 / deuterium pocket in a gas giant's upper atmosphere. */
class GasGiantPocket(
    val id: String,
    val planetId: String,
    val planetNameAr: String,
    val planetNameEn: String,
    val pos: Vec3d,
    val gas: ResourceType,
    val density: Float,
    var harvested: Int = 0,
    var maxHarvest: Int = 40
)

/** (#452) Buried mineral pocket exposed by a timed subsurface displacement missile. */
class SubsurfacePocket(
    val id: String,
    val asteroidId: String,
    val resource: ResourceType,
    val amount: Int,
    val offsetDir: Vec3d,
    var depthMeters: Double = 90.0,
    var cracked: Boolean = false,
    var requireMs: Float = 1.4f,
    var armedIn: Float = 0f,
    var charge: Float = 0f
)

/** (#470, #477) Debris disk orbiting a neutron star / black hole — dark matter & neutronium. */
class NeutronDebrisDisk(
    val id: String,
    val starKindLabelAr: String,
    val starKindLabelEn: String,
    val centerPos: Vec3d,
    val innerRadiusMeters: Double,
    val outerRadiusMeters: Double,
    val resource: ResourceType,
    val richness: Float,
    var chunksScooped: Int = 0
)

/** (#485) Giant mining truck with twin frontal mining arms. */
class MiningTruck(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d = Vec3d.ZERO,
    val oreType: ResourceType,
    var storedTons: Int = 0,
    val capacityTons: Int = 900,
    var spinAngle: Float = 0f,
    var orientation: Quat = Quat.IDENTITY
)

/** (#464, #498) Named mining beacon marking an extraction site / hotspot. */
class MiningBeacon(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val tier: ExtractionSiteTier,
    val resource: ResourceType,
    var scanned: Boolean = false,
    var richness: Float = 1f
)

// =========================================================================
// Section 11: Scientific Research, Survey & Astronomy (501-550)
// =========================================================================

/** (#501, #506, #531) Tunable radio band used by the FSS. */
enum class RadioBand(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val baseFreqHz: Float
) {
    HF("hf", "نطاق عالي التردد 3–30 MHz", "High Frequency 3–30 MHz", 21f),
    VHF("vhf", "نطاق VHF 30–300 MHz", "VHF 30–300 MHz", 148f),
    UHF("uhf", "نطاق UHF 300 MHz–1 GHz", "UHF 300 MHz–1 GHz", 640f),
    MICROWAVE("shf", "نطاق الميكروويف 1–30 GHz", "Microwave 1–30 GHz", 12_000f),
    INFRARED("ir", "نطاق الأشعة تحت الحمراء", "Infrared Band", 320_000f),
    RADIO_XENO("xeno", "نطاق الإشارات الأجنبية المجهولة", "Xeno Signal Band", 4_270f);

    companion object {
        fun fromId(id: String?): RadioBand = entries.firstOrNull { it.id == id } ?: VHF
    }
}

/** (#504, #505, #511, #513, #520, #535, #544) Full scientific profile of a body. */
class BodyScienceProfile(
    val bodyId: String,
    val isMoon: Boolean = false,
    val nitrogenPct: Float = 78f,
    val oxygenPct: Float = 21f,
    val methanePct: Float = 1f,
    val co2Pct: Float = 0f,
    val earthSimilarityIndex: Float = 0f,
    val hasMicrobialLife: Boolean = false,
    val hasCloudMicrobes: Boolean = false,
    val hasFungalForests: Boolean = false,
    val hasBioReefs: Boolean = false,
    val metallicity: Float = 0f,
    val magneticFieldGauss: Float = 0.5f,
    val magneticPoleOffsetDeg: Float = 11f,
    val escapeVelocityMps: Float = 11_200f,
    val equatorialSpinMps: Float = 465f,
    val surfacePressureAtm: Float = 1f,
    val dayLengthHours: Float = 24f,
    val yearLengthDays: Float = 365f,
    val windSpeedMps: Float = 25f,
    val pressureAtAltitude: String = "",
    val inHabitableZone: Boolean = false,
    val hasGravitationalAnomaly: Boolean = false,
    val hasWobbleDetected: Boolean = false,
    val ringWaterPct: Float = 0f,
    val ringIronPct: Float = 0f,
    val ringCrystalPct: Float = 0f,
    var sampled: Boolean = false
)

/** (#509) First-discovery credit attached to a body. */
data class DiscoveryRecord(
    val bodyId: String,
    val bodyNameAr: String,
    val bodyNameEn: String,
    val systemNameAr: String,
    val systemNameEn: String,
    val commanderName: String = "CMDR ODYSSEY",
    val lyFromStart: Float = 0f,
    val valueCredits: Int = 0,
    val isFirstDiscovery: Boolean = true,
    val scannedAtDay: Int = 1,
    val bodyClassAr: String = "",
    val bodyClassEn: String = ""
)

/** (#502, #542) Probe launched to map a surface or dive into a gas giant / black hole. */
class SurveyProbe(
    val id: String,
    val targetId: String,
    val targetNameAr: String,
    val targetNameEn: String,
    val isSuicideDive: Boolean = false,
    var progressPct: Float = 0f,
    var life: Float = 90f,
    var consumed: Boolean = false,
    var lastTransmissionAr: String = "",
    var lastTransmissionEn: String = ""
)

/** (#506, #518, #527, #531) Deep-space signal / wave detection. */
class ScienceSignal(
    val id: String,
    val kind: ScienceSignalKind,
    val nameAr: String,
    val nameEn: String,
    val band: RadioBand,
    val freqHz: Float,
    var pos: Vec3d,
    var strengthPct: Float = 60f,
    var triangulationCount: Int = 0,
    var decoded: Boolean = false,
    var sourceResolved: Boolean = false
)

enum class ScienceSignalKind(
    val nameAr: String,
    val nameEn: String
) {
    GRAVITATIONAL_WAVE("موجة ثقالية", "Gravitational Wave"),
    XENO_TRANSMISSION("بث أجنبي مجهول", "Xeno Transmission"),
    RADIO_ECHO("صدى راديوي", "Radio Echo"),
    SPACETIME_ANOMALY("شذوذ زمكاني", "Spacetime Anomaly"),
    RELIC_OBSERVATORY("حطام مرصد قديم", "Derelict Observatory")
}

/** (#507, #516, #517) Long-range optical telescope & photo archive. */
class PhotoCapture(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val targetNameAr: String,
    val targetNameEn: String,
    val zoomLevel: Float,
    val exposure: Float,
    val saturation: Float,
    val dayCaptured: Int,
    val bodyClassAr: String = "",
    val bodyClassEn: String = "",
    val systemNameAr: String = "",
    val systemNameEn: String = ""
)

/** (#514, #530) Broadcast triangulation fix. */
class SignalTriangulation(
    val signalId: String,
    var fixesDone: Int = 0,
    var originLy: Vec3d = Vec3d.ZERO,
    var solved: Boolean = false
)

/** (#519, #513) Interactive orrery entry with real orbital math. */
class OrreryBody(
    val bodyId: String,
    val nameAr: String,
    val nameEn: String,
    val auFromStar: Double,
    val radiusEarths: Double,
    val orbitalPeriodDays: Double,
    val phaseRad: Double,
    val isMoon: Boolean = false,
    val parentId: String? = null,
    val color: Vec3 = Vec3(0.7f, 0.8f, 1.0f)
)

/** (#521, #522, #529, #537, #542) Timed scientific event & prediction. */
class ScienceEvent(
    val id: String,
    val kind: ScienceEventKind,
    val nameAr: String,
    val nameEn: String,
    val predictionAr: String,
    val predictionEn: String,
    var hoursUntil: Float,
    var observed: Boolean = false,
    val rewardCredits: Int = 900
)

enum class ScienceEventKind(
    val nameAr: String,
    val nameEn: String
) {
    ECLIPSE("كسوف", "Eclipse"),
    COMET_PASSAGE("مرور مذنب", "Comet Passage"),
    PLANET_COLLISION("تصادم كوكبين", "Planetary Collision"),
    COMET_MOON_IMPACT("اصطدام مذنب بقمر", "Comet–Moon Impact"),
    SUPERNOVA_FLASH("وميض مستعر", "Supernova Flash"),
    NEUTRON_MERGER("اندماج نجوم نيوترونية", "Neutron Star Merger")
}

/** (#523) Mobile research lab sample. */
class LabSample(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val originBodyAr: String,
    val originBodyEn: String,
    val baseValue: Int,
    var analysed: Boolean = false,
    var analysisBoost: Float = 1f
)

/** (#524) Constellation as seen from the current galactic position. */
class ConstellationView(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val starCount: Int,
    val brightestStar: String,
    val visibilityAzimuthDeg: Float,
    val visibilityAltDeg: Float
)

/** (#533) Derelict observatory archive recovery. */
class ObservatoryArchive(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val pos: Vec3d,
    val lostDataPct: Int,
    var recovered: Boolean = false,
    val rewardCredits: Int = 3_200,
    val targetBodyAr: String = "",
    val targetBodyEn: String = ""
)

/** (#536) Scientific routing suggestion toward an unsurveyed system. */
data class ScienceRouteSuggestion(
    val systemIndex: Int,
    val systemNameAr: String,
    val systemNameEn: String,
    val distanceLy: Float,
    val reasonAr: String,
    val reasonEn: String,
    val rewardPotential: Int
)

/** (#539) Player waypoint & note pinned to a system. */
class CustomWaypoint(
    val id: String,
    val systemSeed: Long,
    val labelAr: String,
    val labelEn: String,
    var noteAr: String,
    var noteEn: String,
    val color: Int = 0xFF22D3EE.toInt()
)

/** (#545) Personal expedition log entry. */
data class ExpeditionLogEntry(
    val day: Int,
    val titleAr: String,
    val titleEn: String,
    val distanceLy: Float,
    val bodiesScanned: Int
)

/** (#505, #513, #520, #525, #526, #544) Shared astronomy math used by the generator & engine. */
object AstroScience {
    fun earthSimilarityIndex(radiusEarths: Float, gravityG: Float, pressureAtm: Float, inHabitableZone: Boolean, tempFactor: Float): Float {
        val rTerm = 1f - kotlin.math.abs(radiusEarths - 1f) / kotlin.math.max(1f, radiusEarths + 1f)
        val gTerm = 1f - kotlin.math.abs(gravityG - 1f) / kotlin.math.max(1f, gravityG + 1f)
        val pTerm = if (pressureAtm <= 0.001f) 0.15f else (1f - kotlin.math.abs(pressureAtm - 1f) / (pressureAtm + 1f))
        val tTerm = tempFactor.coerceIn(0f, 1f)
        val base = (rTerm * 0.33f + gTerm * 0.24f + pTerm * 0.18f + tTerm * 0.25f).coerceIn(0f, 1f)
        val hzBonus = if (inHabitableZone) 0.10f else 0f
        return (base + hzBonus).coerceIn(0f, 1f)
    }

    fun escapeVelocity(gravityG: Float, radiusEarths: Float): Float =
        (11_186.0 * Math.sqrt((gravityG * radiusEarths).toDouble())).toFloat()

    fun equatorialSpin(radiusEarths: Float, dayLengthHours: Float): Float {
        val radius = radiusEarths.toDouble() * 6_371_000.0
        val omega = 2.0 * Math.PI /
            (dayLengthHours.coerceAtLeast(0.5f).toDouble() * 3_600.0)
        return (radius * omega).toFloat()
    }

    fun orbitalPeriodDays(auFromStar: Double, starMassSolar: Double): Double =
        365.25 * Math.sqrt((auFromStar * auFromStar * auFromStar) / starMassSolar.coerceAtLeast(0.05))

    /** (#525) Light travel time from the current position to a body, in formatted units. */
    fun lightTravelSeconds(distanceLy: Double): Double = distanceLy * 365.25 * 24.0 * 3600.0

    /** (#526) Keplerian orbital velocity at 1 AU scaled by stellar mass. */
    fun orbitalVelocityKms(auFromStar: Double, starMassSolar: Double): Double =
        29.78 * Math.sqrt(starMassSolar.coerceAtLeast(0.05) / auFromStar.coerceAtLeast(0.01))

    /** (#525) Parsecs from light-years. */
    fun parsecs(ly: Double): Double = ly / 3.26156
}

// =========================================================================
// Section 12: Space Stations & Living Megastructures (551-600)
// =========================================================================

/** (#551, #556, #557, #560, #561) Station architectural classes. */
enum class StationArchitecture(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val spinRpm: Float,
    val hasMailSlot: Boolean
) {
    CYLINDER("cylinder", "أسطوانة أونيل الدوّارة", "Rotating O'Neill Cylinder", 1.8f, true),
    CORIOLIS("coriolis", "محطة كوريلوس الثمانية", "Coriolis Octahedral Station", 2.4f, true),
    RING("ring", "حلقة مدارية كاملة", "Full Orbital Ring", 0.9f, true),
    RINGWORLD("ringworld", "عالم حلقي عملاق", "Ringworld / Halo Structure", 0.35f, true),
    ASTEROID("asteroid", "مستوطنة كويكبية محفورة", "Hollowed Asteroid Settlement", 3.1f, false),
    CLOUD_CITY("cloud", "مدينة سحابية في غلاف عملاق", "Gas-Giant Cloud City", 1.2f, false),
    FUEL_DEPOT("depot", "مستودع وقود مداري", "Orbital Fuel Depot", 0.4f, false),
    RESEARCH("research", "محطة أبحاث فوق القطب النجمي", "Stellar Polar Research Station", 0.6f, true),
    PENAL("penal", "سجن فضائي عالي الحراسة", "High-Security Penal Station", 1.1f, true),
    SHIPYARD("shipyard", "حوض بناء سفن مداري", "Orbital Shipyard", 0.5f, false),
    DISH_ARRAY("dish", "مصفوفة راديوية عملاقة", "Giant Radio Dish Array", 0.2f, false),
    SOLAR_FARM("solar", "محطة طاقة شمسية مرآوية", "Mirror-Wing Solar Power Station", 0.3f, false),
    RESORT("resort", "منتجع ترفيهي فاخر", "Luxury Resort Casino", 1.4f, true),
    PIRATE_BASE("pirate", "قاعدة قراصنة محصنة", "Fortified Pirate Base", 2.0f, true),
    DERELICT("derelict", "حطام محطة منقسم", "Split Derelict Station", 0f, true),
    USER_BUILT("user", "محطة اللاعب الخاصة", "Player-Built Station", 1.2f, true),
    VON_NEUMANN("vonneumann", "مصنع فون نويمان ذاتي التكرار", "Self-Replicating Von Neumann Foundry", 0.8f, false)
}

/** (#552, #576, #577, #589) Docking pad with approach corridor & assignment state. */
class LandingPad(
    val index: Int,
    val nameAr: String,
    val nameEn: String,
    val isEntryCorridor: Boolean = false,
    var assignedToPlayer: Boolean = false,
    var occupied: Boolean = false
) {
    /** (#576) Green lights in, red lights out. */
    fun lightColorAr(): String = if (isEntryCorridor) "أضواء خضراء (دخول)" else "أضواء حمراء (خروج)"
    fun lightColorEn(): String = if (isEntryCorridor) "Green lights (entry)" else "Red lights (exit)"
}

/** (#551, #553, #554, #557, #577) Live docking approach telemetry. */
class DockingSequence(
    val stationId: String,
    val stationNameAr: String,
    val stationNameEn: String,
    val padIndex: Int,
    var startedAt: Float = 0f,
    var radioGranted: Boolean = false,
    var alignedPct: Float = 0f,
    var rollErrorDeg: Float = 0f,
    var rotationMatchPct: Float = 0f,
    var clamped: Boolean = false,
    var secondsRemaining: Float = 90f,
    var evicted: Boolean = false
)

/** (#558, #593) Construction ship building a new station stage by stage. */
class StationConstructionProject(
    val id: String,
    val systemSeed: Long,
    val nameAr: String,
    val nameEn: String,
    var stage: Int = 0,
    val totalStages: Int = 6,
    var progressPct: Float = 0f,
    var convoyShips: Int = 2,
    var completed: Boolean = false
) {
    fun stageNameAr(): String = when (stage) {
        0 -> "تجريف الموقع"
        1 -> "الهيكل الخارجي"
        2 -> "الأجنحة والوحدات"
        3 -> "المفاعلات والدروع"
        4 -> "بوابات الإرساء"
        else -> "التشغيل الكامل"
    }
    fun stageNameEn(): String = when (stage) {
        0 -> "Site clearance"
        1 -> "Outer hull"
        2 -> "Wings & modules"
        3 -> "Reactors & shields"
        4 -> "Docking bays"
        else -> "Fully operational"
    }
}

/** (#559, #560, #561) Megastructure geometry anchored to a planet or star. */
class Megastructure(
    val id: String,
    val kind: MegastructureKind,
    val nameAr: String,
    val nameEn: String,
    var anchorId: String,
    var pos: Vec3d,
    val radiusMeters: Double,
    val altitudeMeters: Double = 0.0,
    var built: Boolean = true,
    var visited: Boolean = false,
    var populationMillions: Int = 0
)

enum class MegastructureKind(val nameAr: String, val nameEn: String) {
    SPACE_ELEVATOR("مصعد فضائي مداري", "Orbital Space Elevator"),
    ORBITAL_RING("حلقة مدارية كاملة", "Orbital Ring"),
    RINGWORLD("عالم حلقي", "Ringworld"),
    SOLAR_MIRROR_FARM("مزرعة مرايا شمسية", "Solar Mirror Farm"),
    SUBSpace_RELAY("مكرر اتصالات تحت-فضائي", "Subspace Relay"),
    ANTIMATTER_PLANT("مصنع طاقة مضادة", "Antimatter Plant"),
    HABITAT_BIODOME("قبة حيوية زجاجية", "Glass Biodome Park"),
    HYPERLANE_RING("حلقة تسريع فضائي", "Accelerator Ring"),
    CATHEDRAL_HULK("بناء أثري ميت بمقياس كوكبي", "Planet-Scale Dead Megalith"),
    VON_NEUMANN("مصنع ذاتي التكرار", "Self-Replicating Foundry"),
    PIRATE_STRONGHOLD("قاعدة قراصنة محصنة", "Fortified Pirate Stronghold"),
    DERELICT_DREADNOUGHT("بارجة حطام عملاقة", "Derelict Dreadnought")
}

/** (#562, #595) Capital ship graveyard / split station derelict. */
class GraveyardSite(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val radiusMeters: Double,
    val wreckCount: Int,
    val isSplitStation: Boolean = false,
    var salvageProgressPct: Float = 0f,
    var recoveredData: Boolean = false,
    var emergencyLightsOn: Boolean = true
)

/** (#564, #590) Glowing containment / cloud-city facility. */
class ContainmentFacility(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val isAntimatter: Boolean,
    var outputPct: Float = 100f,
    var breached: Boolean = false,
    val dangerLevel: Int = 3
)

/** (#566) Penal colony with security perimeter & prisoners to free. */
class PenalColony(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val minefieldRadiusMeters: Double,
    val patrolCount: Int,
    val prisonersHeld: Int,
    val securityLevel: Int = 4,
    var liberatedPrisoners: Int = 0
)

/** (#565, #574) Orbital shipyard building hulls / drydock for huge ships. */
class OrbitalShipyard(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val slipways: Int,
    var hullUnderConstruction: ShipHullType?,
    var buildProgressPct: Float = 0f,
    val canDrydockGiants: Boolean = true
)

/** (#567) Radio observatory array with dozens of dishes. */
class RadioDishArray(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val dishCount: Int,
    val armLengthMeters: Double,
    var listening: Boolean = true,
    var lastSignalAr: String = "",
    var lastSignalEn: String = ""
)

/** (#568) Hollow asteroid settlement with a carved maw docking door. */
class AsteroidSettlement(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val asteroidId: String,
    var pos: Vec3d,
    val populationThousands: Int,
    val mawRadiusMeters: Double,
    var inhabited: Boolean = true
)

/** (#569) Floating fuel depot — quick refuel without a hangar. */
class FuelDepot(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var fuelStockTons: Int,
    val pricePerTon: Int = 42,
    var busyShips: Int = 0
)

/** (#570, #571, #572) Station perimeter: approach beacons, defence towers, cargo arms. */
class ApproachBeacon(
    val id: String,
    val stationId: String,
    var pos: Vec3d,
    var pulsePhase: Float = 0f,
    val rangeIndex: Int = 0
)

class DefenceTower(
    val id: String,
    val stationId: String,
    var pos: Vec3d,
    var targetShipId: String? = null,
    var cooldown: Float = 0f,
    var shotsFired: Int = 0,
    val trackingConeDeg: Float = 35f
)

class CargoArm(
    val id: String,
    var pos: Vec3d,
    val stationId: String,
    var travelFraction: Float = 0f,
    var direction: Int = 1,
    val spanMeters: Double = 900.0
)

/** (#573) Station emergency requiring thermal masks & evacuation. */
class StationEmergency(
    val stationId: String,
    val nameAr: String,
    val nameEn: String,
    val kindAr: String,
    val kindEn: String,
    var crewTrapped: Int,
    var rescued: Int = 0,
    var resolved: Boolean = false,
    var heatLevelPct: Float = 88f,
    var timerSeconds: Float = 240f
)

/** (#578, #579, #586) Walkable station concourse & observation deck. */
class StationConcourse(
    val stationId: String,
    var workshopVisited: Boolean = false,
    var cafeVisited: Boolean = false,
    var marketVisited: Boolean = false,
    var observationDeckVisited: Boolean = false,
    var creditsSpent: Int = 0,
    var tradeBonusPct: Float = 0f
)

/** (#580, #587) Solar mirror wings & periodic light maintenance. */
class SolarMirrorWing(
    val id: String,
    val stationId: String,
    var pos: Vec3d,
    val spanMeters: Double,
    var alignmentPct: Float = 100f,
    var lampsLit: Boolean = true,
    var weldingGlintPct: Float = 60f
)

/** (#581) Biohazard quarantine lab on the system rim. */
class BioHazardLab(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val containmentPct: Float,
    var samplesSecured: Int = 0,
    var breached: Boolean = false,
    val hazardLevel: Int = 5
)

/** (#583) Accelerator ring that throws ships across the system. */
class HyperlaneRing(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val targetPos: Vec3d,
    val boostSpeedMps: Double,
    var cooldown: Float = 0f
)

/** (#585) Von Neumann foundry chewing an asteroid belt. */
class VonNeumannFoundry(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    var dronesActive: Int,
    var processedTons: Int = 0,
    val replicationRatePct: Float = 3.5f,
    var partsStockpile: Int = 0
)

/** (#588) Derelict generator the player can restart to open data vaults. */
class DerelictGenerator(
    val id: String,
    val stationId: String,
    var pos: Vec3d,
    var powered: Boolean = false,
    var fuelCellsNeeded: Int = 3,
    var fuelCellsLoaded: Int = 0,
    var vaultOpened: Boolean = false
)

/** (#591) Subspace relay boosting the galaxy map & remote prices. */
class SubspaceRelay(
    val id: String,
    var pos: Vec3d,
    val signalStrengthPct: Float,
    var boosted: Boolean = false,
    val systemsLinked: Int = 4
)

/** (#592) Explosive spherical gas tank farm. */
class GasTankFarm(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var pos: Vec3d,
    val tankCount: Int,
    var destroyedTanks: Int = 0,
    val blastRadiusMeters: Double = 2_400.0
) {
    fun exploded(): Boolean = destroyedTanks >= tankCount
}

/** (#594) Player-built station modules. */
class PlayerStationModule(
    val id: String,
    val kind: PlayerModuleKind,
    val nameAr: String,
    val nameEn: String,
    var built: Boolean = false,
    val costCredits: Int = 12_000,
    val costParts: Int = 40
)

enum class PlayerModuleKind(val labelAr: String, val labelEn: String) {
    DOCKING_PAD("رصيف إرساء", "Docking Pad"),
    REFINERY("مصفاة", "Refinery"),
    WORKSHOP("ورشة", "Workshop"),
    DEFENCE_TURRET("برج دفاعي", "Defence Turret"),
    HABITAT("وحدة سكنية", "Habitat Module"),
    SOLAR_ARRAY("مصفوفة شمسية", "Solar Array")
}

/** (#596) Magnetic flexible docking wing with air bridges. */
class MagneticDockWing(
    val id: String,
    var pos: Vec3d,
    val berths: Int,
    val maxHullTonnage: Double,
    var berthedShips: Int = 0,
    var bridgeAttached: Boolean = false
)

/** (#598) Timed ring-racing skill course around a megastructure. */
class StationRaceCourse(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val stationId: String,
    val gateCount: Int,
    var gatesPassed: Int = 0,
    var bestTimeSeconds: Float = 0f,
    var active: Boolean = false,
    var elapsedSeconds: Float = 0f
)

/** (#599, #600) Population/lighting stats and paid recovery tugs. */
class StationPopulationState(
    val stationId: String,
    var populationThousands: Int = 0,
    var litWindowsPct: Int = 70,
    var boomFactorPct: Int = 0
)

class RecoveryTugJob(
    val id: String,
    val stationId: String,
    val cost: Int,
    var etaSeconds: Float = 45f,
    var dispatched: Boolean = false,
    var arrived: Boolean = false
)

// =============================================================================
// Section 13: Navigation AI & Living Space Traffic (601-650)
// =============================================================================

/** (#601, #624) Civilian traffic lanes: freighters queue at stations and gates. */
enum class CivilianVesselRole(
    val nameAr: String,
    val nameEn: String,
    val isArmed: Boolean = false,
    val cargoTons: Int = 40
) {
    HEAVY_FREIGHTER("سفينة شحن عملاقة", "Heavy Freighter", false, 620),
    PASSENGER_BUS("حافلة فضائية للركاب", "Passenger Shuttle Bus", false, 18),
    MINING_FLEET("أسطول تعدين صديق", "Friendly Mining Fleet", false, 90),
    SYSTEM_AUTHORITY("دورية سلطة النظام", "System Authority Vessel", true, 0),
    RIVAL_BOUNTY_HUNTER("صائد جوائز منافس", "Rival Bounty Hunter", true, 0),
    MILITARY_CONVOY("قافلة إمداد عسكرية", "Military Supply Convoy", true, 240),
    MAINTENANCE_SHUTTLE("مكوك صيانة", "Maintenance Shuttle", false, 6),
    SCIENCE_VESSEL("سفينة استكشاف علمية", "Science Survey Vessel", false, 12),
    FUEL_RATTLER("سفينة وقود ونجدة", "Fuel Rat Rescue Ship", false, 55),
    LUXURY_CRUISER("سفينة سياحية فاخرة", "Luxury Cruise Liner", false, 30),
    SMUGGLER("سفينة تهريب سريعة", "Fast Smuggler", true, 45),
    PIRATE_DECOY("قرصان متنكر بزي إنقاذ", "Pirate Decoy Ship", true, 20),
    GAS_HARVESTER("سفينة حصاد غاز", "Gas Harvester", false, 120),
    RACING_SKIPPER("مركبة سباق فضائية", "Racing Skipper", false, 0),
    GHOST_DRONE("مركبة قديمة تائهة", "Ancient Wandering Drone", true, 0),
    ALIEN_SCOUT("كشّاف فضائي غريب", "Alien Scout", true, 0),
    HIDDEN_SURVEYOR("سفينة مسح خفية", "Stealth Surveyor", true, 0),
    MILITARY_ESCORT("مركبة مرافقة عسكرية", "Military Escort", true, 8)
}

/** (#601-#650) One live civilian/NPC vessel cruising the system. */
class TrafficVessel(
    val id: String,
    var role: CivilianVesselRole,
    var nameAr: String,
    var nameEn: String,
    var pos: Vec3d,
    var vel: Vec3d = Vec3d.ZERO,
    var routeAnchor: Vec3d = pos,
    var routeRadiusMeters: Double = 18_000.0,
    var phase: Float = 0f,
    var speedMps: Double = 220.0,
    var transponder: String = "CIV",
    var factionColor: MajorFaction = MajorFaction.TERRAN_ALLIANCE,
    var hostileToPlayer: Boolean = false,
    var demandedHalt: Boolean = false,
    var scanned: Boolean = false,
    var scannedByPlayer: Boolean = false,
    var cargoLoot: ResourceType? = null,
    var cargoTons: Int = 0,
    var wakeTimer: Float = 0f,
    var jumpChargePct: Float = 0f,
    var fleeing: Boolean = false,
    var queuedAtGate: Boolean = false,
    var escortedBy: Int = 0,
    var radioLineAr: String = "",
    var radioLineEn: String = "",
    var logIndex: Int = 0,
    var debrisCollected: Boolean = false,
    var escortSpeedLock: Boolean = false,
    var shipHullName: String = "Cobra MkIII"
)

/** (#618, #617) FSD wake cloud left behind after any jump. */
class WakeCloud(
    val id: String,
    val pos: Vec3d,
    val ownerNameAr: String,
    val ownerNameEn: String,
    val isHighWake: Boolean,
    var lifeSeconds: Float = 42f,
    var scanned: Boolean = false,
    var followable: Boolean = true
)

/** (#612, #619, #645) Live radio chatter line queued to the comms panel. */
class RadioChatter(
    val speakerAr: String,
    val speakerEn: String,
    val lineAr: String,
    val lineEn: String,
    val channel: String = "GUARD",
    var lifeSeconds: Float = 14f,
    val priority: Int = 1
)

/** (#611) Spontaneous traffic incident between police and pirates. */
class TrafficIncident(
    val id: String,
    val kindAr: String,
    val kindEn: String,
    var pos: Vec3d,
    var elapsed: Float = 0f,
    var durationSeconds: Float = 55f,
    var resolved: Boolean = false,
    var lootDropped: Boolean = false,
    var playerInvolved: Boolean = false
)

/** (#605, #627) Recurring named NPC with a grudge or rivalry. */
class RivalCaptain(
    val id: String,
    var nameAr: String,
    var nameEn: String,
    var titleAr: String,
    var titleEn: String,
    var grudgeLevel: Int = 1,
    var defeatsSuffered: Int = 0,
    var bountyOnPlayer: Int = 0,
    var lastSeenDay: Int = 0,
    var allyOf: String? = null
)

/** (#625, #630, #634, #635) Escort/companion behaviour state. */
class WingmanTactics(
    var holdingFire: Boolean = false,
    var focusTargetId: String? = null,
    var bodyguardMode: Boolean = false,
    var commentsHeard: Int = 0,
    var interceptionsMade: Int = 0,
    var speedMatchEnabled: Boolean = true
)

/** (#637, #628) Ghost/stealth contacts that appear on sensors only briefly. */
class GhostContact(
    val id: String,
    var nameAr: String,
    var nameEn: String,
    var pos: Vec3d,
    var ghostKind: String = "ANCIENT",
    var sensorTimeLeft: Float = 22f,
    var vanished: Boolean = false,
    var scanned: Boolean = false
)

/** (#646, #647) Difficulty-scaled AI skill profile for a system. */
class AiSkillProfile(
    val systemDanger: Int,
    val aimAccuracyPct: Int,
    val manoeuvreSkillPct: Int,
    val focusFirePct: Int,
    val reactionSeconds: Float,
    val bossEscalationPct: Int
)

/** (#639) IFF identification state for contacts. */
enum class IffStatus(val nameAr: String, val nameEn: String, val colorArgb: Int) {
    ALLIED("حليف (أخضر)", "Allied (Green)", 0xFF22C55E.toInt()),
    NEUTRAL("محايد (أصفر)", "Neutral (Yellow)", 0xFFFACC15.toInt()),
    HOSTILE("عدو (أحمر)", "Hostile (Red)", 0xFFEF4444.toInt()),
    WANTED("مطلوب (أرجواني)", "Wanted (Purple)", 0xFFA855F7.toInt())
}

/** (#650, #632) Encounter log entry recording every vessel met & scanned. */
class ShipLogEntry(
    val vesselId: String,
    val nameAr: String,
    val nameEn: String,
    val roleAr: String,
    val roleEn: String,
    val dayMet: Int,
    var timesSeen: Int = 1,
    var scannedPct: Int = 0,
    var iff: IffStatus = IffStatus.NEUTRAL,
    var factionAr: String = "",
    var factionEn: String = "",
    var notes: String = ""
)

/** (#601, #602, #623, #633) Traffic flow statistics for the HUD ticker. */
class TrafficFlowState(
    var vesselsActive: Int = 0,
    var vesselsDocked: Int = 0,
    var vesselsQueuedAtGate: Int = 0,
    var wakesActive: Int = 0,
    var incidentsActive: Int = 0,
    var chatterLines: Int = 0,
    var avgTrafficSpeedMps: Float = 0f
)

// =============================================================================
// Section 14: Story, Narrative & Branching Missions (651-700)
// =============================================================================

/** (#651, #675, #676) Story path archetypes shaping dialogue and endings. */
enum class StoryPath(val nameAr: String, val nameEn: String) {
    INEXPERIENCED_EXPLORER("مستكشف مبتدئ", "Explorer"),
    HONOURABLE_TRADER("تاجر سلمي", "Peaceful Trader"),
    NOTORIOUS_CORSAIR("قرصان سيئ السمعة", "Notorious Corsair"),
    MILITARY_HERO("بطل عسكري", "Military Hero"),
    SCIENTIST("عالم أبحاث", "Scientist")
}

/** (#653, #683, #700) A single irreversible moral/story decision. */
data class StoryDecision(
    val id: String,
    val chapterIndex: Int,
    val promptAr: String,
    val promptEn: String,
    val choiceAr: String,
    val choiceEn: String,
    val consequencesAr: String,
    val consequencesEn: String,
    val pathAlignment: StoryPath? = null,
    val reputationShift: Int = 0,
    val titleGrantedAr: String = "",
    val titleGrantedEn: String = "",
    var dayTaken: Int = 0
)

/** (#651) One of the 20+ story chapters revealing the Gatebuilders' secret. */
class StoryChapter(
    val index: Int,
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val synopsisAr: String,
    val synopsisEn: String,
    var unlocked: Boolean = false,
    var completed: Boolean = false,
    var objectiveAr: String = "",
    var objectiveEn: String = "",
    var objectiveProgress: Int = 0,
    var objectiveTarget: Int = 1,
    val rewardCredits: Int = 1_200,
    val rewardXp: Int = 250,
    var cinematicPlayed: Boolean = false,
    /** (§7, #601, #602) The written act this chapter belongs to. */
    var actIndex: Int = 1,
    var actTitleEn: String = ""
)

/** (#652, #696) In-engine cutscene script: camera keyframes + voice lines. */
class CinematicScene(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val cameraPath: MutableList<Vec3d> = mutableListOf(),
    val durationSeconds: Float = 12f,
    var elapsed: Float = 0f,
    var playing: Boolean = false,
    var played: Boolean = false,
    val narrationAr: String = "",
    val narrationEn: String = "",
    var voiceLineId: String = ""
)

/** (#654) Permanent companion with a loyalty questline. */
class CompanionCharacter(
    val id: String,
    var nameAr: String,
    var nameEn: String,
    var roleAr: String,
    var roleEn: String,
    var backstoryAr: String,
    var backstoryEn: String,
    var loyaltyLevel: Int = 0,
    var loyaltyPoints: Int = 0,
    var personalQuestStage: Int = 0,
    var personalQuestDone: Boolean = false,
    var recruited: Boolean = false,
    var aboardShip: Boolean = false
)

/** (#655, #656, #657, #658, #659, #660, #661, #662, #663, #666, #667, #668, #669, #673, #682, #686, #691, #694, #699) Story contract archetypes. */
enum class StoryContractKind(val nameAr: String, val nameEn: String, val trackAr: String, val trackEn: String) {
    CHAIN_INVESTIGATION("سلسلة تحقيق", "Investigation Chain", "قصة", "Story"),
    CIVILIAN_ESCORT("مرافقة قافلة مدنية", "Civilian Escort", "تجارة", "Trade"),
    STEALTH_RECON("تجسس وتسلل", "Stealth Recon", "استكشاف", "Exploration"),
    EMERGENCY_EVACUATION("إجلاء طارئ", "Emergency Evacuation", "قصة", "Story"),
    MISSING_SHIP_MYSTERY("لغز سفينة مفقودة", "Missing Ship Mystery", "استكشاف", "Exploration"),
    RACE_CONTRACT("سباق فضائي", "Space Race", "استكشاف", "Exploration"),
    VIP_TRANSPORT("نقل شخصية مهمة", "VIP Transport", "تجارة", "Trade"),
    SABOTAGE_HACK("تخريب واختراق", "Sabotage & Hack", "قرصنة", "Piracy"),
    ARCHAEOLOGY("آثار وحضارات", "Archaeology", "قصة", "Story"),
    WAVE_DEFENSE("دفاع موجي", "Wave Defense", "قتال", "Combat"),
    ASSASSINATION_TIMING("اغتيال موقوت", "Assassination Timing", "قتال", "Combat"),
    TIME_CRITICAL_DELIVERY("توصيل حرج", "Time-Critical Delivery", "تجارة", "Trade"),
    KILL_AND_RETRIEVE("قتل واسترجاع", "Kill & Retrieve", "قتال", "Combat"),
    PHOTO_SURVEY("مسح تصويري", "Photo Survey", "علوم", "Science"),
    PROTOTYPE_TRIAL("اختبار نموذج أولي", "Prototype Trial", "علوم", "Science"),
    SATELLITE_RESCUE("إنقاذ قمر اصطناعي", "Satellite Rescue", "استكشاف", "Exploration"),
    RADIATION_RESCUE("إنقاذ من إشعاع", "Radiation Rescue", "قصة", "Story"),
    ECOLOGY_RESTORE("إصلاح بيئي", "Ecology Restoration", "علوم", "Science"),
    GATE_TECH_HEIST("سطو على تقنية البوابات", "Gate-Tech Heist", "قرصنة", "Piracy")
}

/** (#655-#699) A generated branching story contract. */
class StoryContract(
    val id: String,
    val kind: StoryContractKind,
    val titleAr: String,
    val titleEn: String,
    val briefAr: String,
    val briefEn: String,
    val systemIndex: Int,
    val chapterIndex: Int = 0,
    val chainStep: Int = 0,
    val chainLength: Int = 1,
    var timerSeconds: Float = 0f,
    val timerTotalSeconds: Float = 0f,
    var accepted: Boolean = false,
    var completed: Boolean = false,
    var failed: Boolean = false,
    var betrayed: Boolean = false,
    var progress: Int = 0,
    val targetCount: Int = 1,
    val rewardCredits: Int = 1_500,
    val rewardXp: Int = 260,
    var rewardTitleAr: String = "",
    var rewardTitleEn: String = "",
    var rewardItemAr: String = "",
    var rewardItemEn: String = "",
    var requiresStealth: Boolean = false,
    var requiresNonLethal: Boolean = false,
    var waveIndex: Int = 0,
    var waveTotal: Int = 0
)

/** (#664) Random space encounter triggered during long supercruise legs. */
class SpaceEncounter(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val pos: Vec3d,
    var resolved: Boolean = false,
    var choiceTaken: Int = 0,
    val optionAr: List<String> = emptyList(),
    val optionEn: List<String> = emptyList()
)

/** (#665) Black box recording recovered from a wrecked ship. */
class BlackBoxLog(
    val id: String,
    val shipNameAr: String,
    val shipNameEn: String,
    val linesAr: List<String>,
    val linesEn: List<String>,
    val pos: Vec3d,
    var recovered: Boolean = false,
    var playbackIndex: Int = 0,
    val dayLost: Int = 0
)

/** (#671) Captain's Log entry auto-written from gameplay events. */
class CaptainLogEntry(
    val day: Int,
    val kindAr: String,
    val kindEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val systemNameAr: String,
    val systemNameEn: String,
    val chapterIndex: Int = -1
)

/** (#672) Cantina rumour pointing at a real hidden treasure. */
class CantinaRumor(
    val id: String,
    val tellerAr: String,
    val tellerEn: String,
    val rumorAr: String,
    val rumorEn: String,
    val treasureSystemIndex: Int,
    val treasurePos: Vec3d,
    var investigated: Boolean = false,
    var treasureClaimed: Boolean = false,
    val rewardCredits: Int = 2_800
)

/** (#679) Personal inbox message from a faction leader or broker. */
class InboxMessage(
    val id: String,
    val senderAr: String,
    val senderEn: String,
    val subjectAr: String,
    val subjectEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val day: Int,
    var read: Boolean = false,
    var actionTaken: Boolean = false,
    val linkedContractId: String = ""
)

/** (#670, #698) Visual/radio cipher puzzle for derelict vaults. */
class CipherPuzzle(
    val id: String,
    val siteNameAr: String,
    val siteNameEn: String,
    val sequence: List<Int>,
    var entered: MutableList<Int> = mutableListOf(),
    var solved: Boolean = false,
    var attempts: Int = 0,
    val rewardCredits: Int = 3_200
)

/** (#685, #677) Generation ship or historic NASA probe discovery. */
class HistoricRelic(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val kindAr: String,
    val kindEn: String,
    val pos: Vec3d,
    val yearLaunched: Int,
    val memoryAr: List<String>,
    val memoryEn: List<String>,
    var scanned: Boolean = false,
    var donatedToMuseum: Boolean = false
)

/** (#678) Galactic museum record of recovered relics. */
class MuseumExhibit(
    val relicId: String,
    val nameAr: String,
    val nameEn: String,
    val kindAr: String,
    val kindEn: String,
    val dayDonated: Int,
    val prestige: Int
)

/** (#674, #688) Late-game galactic crisis state. */
enum class GalacticCrisisKind(val nameAr: String, val nameEn: String) {
    NONE("لا أزمة", "No Crisis"),
    ALIEN_INVASION("غزو فضائي شامل", "Alien Invasion"),
    STELLAR_COLLAPSE("انهيار نجمي متسلسل", "Stellar Collapse"),
    PLAGUE("وباء فضائي", "Cosmic Plague")
}

class GalacticCrisisState(
    var kind: GalacticCrisisKind = GalacticCrisisKind.NONE,
    var active: Boolean = false,
    var progressPct: Float = 0f,
    var factionsUnited: Int = 0,
    var factionsNeeded: Int = 5,
    var daysRemaining: Int = 30,
    var resolved: Boolean = false,
    var victory: Boolean = false
)

/** (#684) Ship AI with an evolving independent personality. */
class ShipAiPersonality(
    var name: String = "ORACLE-7",
    var trustLevel: Int = 0,
    var humourPct: Int = 40,
    var formalityPct: Int = 60,
    var combatBiasPct: Int = 50,
    var memories: MutableList<String> = mutableListOf(),
    var conversationCount: Int = 0,
    var lastRemarkAr: String = "",
    var lastRemarkEn: String = "",
    var learnedStyle: String = "BALANCED"
)

/** (#692) Betrayal state for an in-progress contract. */
class BetrayalOffer(
    val contractId: String,
    val rivalNameAr: String,
    val rivalNameEn: String,
    val payoutCredits: Int,
    val reputationCost: Int,
    val expiresDay: Int,
    var accepted: Boolean = false,
    var declined: Boolean = false
)

/** (#693) Unique wandering trader with exceptional deals. */
class UniqueMerchant(
    val id: String,
    var nameAr: String,
    var nameEn: String,
    var specialtyAr: String,
    var specialtyEn: String,
    var presentInSystemIndex: Int,
    var offerCredits: Int,
    var offerItemAr: String,
    var offerItemEn: String,
    var met: Boolean = false,
    var dealDone: Boolean = false
)

/** (#700) Final campaign summary screen data. */
class CampaignSummary(
    var chaptersCompleted: Int = 0,
    var chaptersTotal: Int = 21,
    var decisionsMade: Int = 0,
    var pathChosen: StoryPath = StoryPath.INEXPERIENCED_EXPLORER,
    var contractsCompleted: Int = 0,
    var contractsBetrayed: Int = 0,
    var companionsLoyal: Int = 0,
    var artifactsFound: Int = 0,
    var crisisResolved: Boolean = false,
    var endingTitleAr: String = "",
    var endingTitleEn: String = "",
    var endlessModeUnlocked: Boolean = false
)

/** (#698) Ancient civilisation key tracker. */
class AncientKeyProgress(
    var keysFound: Int = 0,
    val keysTotal: Int = 7,
    var glyphsDecoded: Int = 0,
    val glyphsTotal: Int = 12,
    var gateCoordinatesKnown: Boolean = false
)

/** Section 14 HUD group: story chapters, contracts, companions & crisis. */
data class StoryHudSnapshot(
    val chapterIndex: Int = 0,
    val chapterTitle: String? = null,
    val chaptersCompleted: Int = 0,
    val storyPath: StoryPath = StoryPath.INEXPERIENCED_EXPLORER,
    val storyPathLabel: String? = null,
    val decisionPending: Boolean = false,
    val decisionPrompt: String? = null,
    val contractsAvailable: Int = 0,
    val contractActive: Boolean = false,
    val activeContractTitle: String? = null,
    val activeContractTimerSec: Float = 0f,
    val contractNeedsStealth: Boolean = false,
    val inboxUnread: Int = 0,
    val rumorAvailable: Boolean = false,
    val blackBoxNear: Boolean = false,
    val encounterActive: Boolean = false,
    val encounterTitle: String? = null,
    val cinematicPlaying: Boolean = false,
    val cinematicTitle: String? = null,
    val companionAboard: String? = null,
    val companionLoyalty: Int = 0,
    val shipAiRemark: String? = null,
    val shipAiTrust: Int = 0,
    val crisisActive: Boolean = false,
    val crisisName: String? = null,
    val crisisDaysLeft: Int = 0,
    val betrayalOffered: Boolean = false,
    val ancientKeysFound: Int = 0,
    val ancientGlyphsDecoded: Int = 0,
    val generationShipNear: Boolean = false,
    val relicsScanned: Int = 0,
    val logEntriesToday: Int = 0,
    val endlessModeUnlocked: Boolean = false
)

// =============================================================================
// Section 15: Graphics, Visual Effects & Engine (701-750)
// =============================================================================

/** (#748, #702) Player-selectable laser colours with emissive tints. */
enum class LaserColour(val id: String, val nameAr: String, val nameEn: String, val r: Float, val g: Float, val b: Float) {
    CYAN("cyan", "سماوي", "Cyan", 0.25f, 0.95f, 1.0f),
    CRIMSON("crimson", "قرمزي", "Crimson", 1.0f, 0.28f, 0.36f),
    VIOLET("violet", "بنفسجي", "Violet", 0.72f, 0.36f, 1.0f),
    EMERALD("emerald", "أخضر زمردي", "Emerald", 0.28f, 1.0f, 0.52f),
    AMBER("amber", "كهرماني", "Amber", 1.0f, 0.72f, 0.22f)
}

/** (#701, #703, #725) Master PBR / anti-aliasing quality tier. */
enum class RenderQualityTier(val nameAr: String, val nameEn: String, val msaaSamples: Int, val shadowCascades: Int) {
    LOW("منخفض", "Low", 0, 1),
    MEDIUM("متوسط", "Medium", 2, 2),
    HIGH("عالٍ", "High", 4, 3),
    ULTRA("فائق", "Ultra", 4, 4)
}

/** (#730, #738, #721) Tone-mapping and display pipeline configuration. */
class ToneMappingState(
    var acesEnabled: Boolean = true,
    var exposure: Float = 1.0f,
    var targetExposure: Float = 1.0f,
    var autoExposureEnabled: Boolean = true,
    var hdr10Enabled: Boolean = false,
    var wideColorGamut: Boolean = false,
    var contrast: Float = 1.08f,
    var saturation: Float = 1.05f,
    var whitePoint: Float = 4.2f
)

/** (#704, #705, #731) Post-processing stack toggles. */
class PostProcessState(
    // ---- Section 3: the post stack finally has one resolved source of truth ----
    /** (#206) Resolved from the tier and the setting each frame by the renderer. */
    var bloomActive: Boolean = true,
    /** (#207) Radial motion blur used while boosting or in supercruise. */
    var motionBlurActive: Boolean = false,
    var bloomStrength: Float = 0.55f,
    var bloomRadius: Float = 3.2f,
    var bloomEnabled: Boolean = true,
    var lensFlareEnabled: Boolean = true,
    var lensFlareIntensity: Float = 0.6f,
    var anamorphicStreak: Float = 0.35f,
    var chromaticAberration: Float = 0.0f,
    var vignette: Float = 0.18f,
    var motionBlurRadial: Float = 0.0f,
    var depthOfField: Float = 0.0f,
    var filmGrain: Float = 0.05f
)

/** (#724, #747, #749) Cockpit glass state: frost, cracks, ice melts. */
class CockpitGlassState(
    var frostPct: Float = 0f,
    var crackPct: Float = 0f,
    var iceBuildUpPct: Float = 0f,
    var condensationPct: Float = 0f,
    var refractionPct: Float = 0f,
    var lastCrackDay: Int = 0
)

/** (#697, #713, #714, #735) A transient visual effect in the world. */
class VisualEffectInstance(
    val id: String,
    val kind: VisualEffectKind,
    var pos: Vec3d,
    var ageSeconds: Float = 0f,
    var durationSeconds: Float = 1.0f,
    var radiusMeters: Double = 100.0,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
    var intensity: Float = 1f,
    var armed: Boolean = true
) {
    val alive: Boolean get() = ageSeconds < durationSeconds
    val lifePct: Float get() = (1f - ageSeconds / durationSeconds.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
}

/** (#713, #714, #735, #742) Effect archetypes rendered procedurally. */
enum class VisualEffectKind(val nameAr: String, val nameEn: String) {
    SHOCKWAVE_RING("حلقة موجة صدمية", "Shockwave Ring"),
    SHIELD_RIPPLE("تموّج الدرع السداسي", "Hex Shield Ripple"),
    LIGHTNING_ARC("قوس كهربائي", "Lightning Arc"),
    SCAN_GRID("شبكة مسح هولوغرافية", "Holographic Scan Grid"),
    SCORCH_DECAL("أثر حرق", "Scorch Decal"),
    HEAT_HAZE("تشويه حراري", "Heat Haze"),
    GRAVITY_LENS("عدسة جاذبية", "Gravitational Lensing"),
    VOLUMETRIC_RAY("أشعة إلهية", "Volumetric God-Ray"),
    HYPERSPACE_TUNNEL("نفق السوبركروز", "Hyperspace Tunnel"),
    THRUSTER_BLOOM("هالة الدفع", "Thruster Bloom"),
    DEBRIS_PUFF("غبار التحطم", "Debris Puff"),
    WAKE_RIPPLE("تموّج أثر القفز", "Wake Ripple")
}

/** (#728) Long-lived floating debris field object. */
class FloatingDebris(
    val id: String,
    var pos: Vec3d,
    var vel: Vec3d,
    val sizeMeters: Float,
    val spinAxis: Vec3,
    var spinAngle: Float,
    var lifeSeconds: Float = 260f,
    val isGlowing: Boolean = false
)

/** (#712, #740) Persistent scorch/decal on hull or station surfaces. */
class SurfaceDecal(
    val id: String,
    val targetId: String,
    val kindAr: String,
    val kindEn: String,
    var opacity: Float,
    var fadePerSecond: Float = 0.02f
)

/** (#707, #744) Reflection probe approximation for metals and gold foil. */
class ReflectionProbe(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var intensity: Float = 1f,
    var metalTintR: Float = 0.92f,
    var metalTintG: Float = 0.80f,
    var metalTintB: Float = 0.48f,
    var fresnelPower: Float = 2.4f,
    var goldFoilBoost: Float = 0f
)

/** (#709, #708) Volumetric nebula / god-ray density settings. */
class VolumetricState(
    var nebulaDensityPct: Float = 45f,
    var godRayStrengthPct: Float = 55f,
    var dustParticleCount: Int = 320,
    var insideNebula: Boolean = false,
    var scatteringPct: Float = 40f,
    var lightShaftsEnabled: Boolean = true
)

/** (#720, #719, #745) Cockpit presentation: pilot avatar and diegetic screens. */
class CockpitPresentationState(
    var pilotVisible: Boolean = true,
    var handAnimationPct: Float = 0f,
    var hologramSpinPct: Float = 0f,
    var diegeticHudEnabled: Boolean = true,
    var diegeticStarName: String = "",
    var displayFlickerPct: Float = 3f,
    var pilotHeadYaw: Float = 0f,
    var pilotHeadPitch: Float = 0f
)

/** (#741, #733, #722) Destruction & transition effect state for the local scene. */
class CinematicEffectState(
    var shockwaveCount: Int = 0,
    var debrisSpawnedCount: Int = 0,
    var hyperspaceTunnelPct: Float = 0f,
    var reactorCascadeActive: Boolean = false,
    var lastImpactSpeed: Float = 0f,
    var hullGlowPct: Float = 0f
)

/** Section 15 HUD group: graphics quality, post FX, glass & effect telemetry. */
data class GraphicsHudSnapshot(
    val qualityTier: RenderQualityTier = RenderQualityTier.HIGH,
    val pbrEnabled: Boolean = true,
    val shadowsEnabled: Boolean = true,
    val bloomStrength: Float = 0.5f,
    val lensFlareIntensity: Float = 0.5f,
    val exposure: Float = 1f,
    val autoExposureActive: Boolean = true,
    val hdrEnabled: Boolean = false,
    val laserColour: LaserColour = LaserColour.CYAN,
    val frostPct: Float = 0f,
    val crackPct: Float = 0f,
    val chromaticAberration: Float = 0f,
    val motionBlur: Float = 0f,
    val hyperspaceActive: Boolean = false,
    val insideNebula: Boolean = false,
    val nebulaDensityPct: Float = 0f,
    val godRayStrengthPct: Float = 0f,
    val activeEffects: Int = 0,
    val floatingDebris: Int = 0,
    val decalsActive: Int = 0,
    val frameTimeMs: Float = 16f,
    val gpuBudgetPct: Float = 70f,
    val diegeticHudEnabled: Boolean = true,
    val pilotVisible: Boolean = true,
    val starNameOnGlass: String? = null,
    val shockwaveAlert: Boolean = false
)

// =============================================================================
// Section 16: Audio, Music & Sound Mixing (751-800)
// =============================================================================

/** (#758) Per-hull engine voice signature — 12 distinct ships. */
data class HullAudioProfile(
    val hull: ShipHullType,
    val baseHz: Float,
    val timbre: Float,
    val nameAr: String,
    val nameEn: String
)

/** (#779) Built-in galactic radio station. */
data class RadioStation(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val genreAr: String,
    val genreEn: String,
    val mood: MusicMood,
    val colourR: Float,
    val colourG: Float,
    val colourB: Float,
    var listeners: Int = 0
)

/** (#779) Now-playing track entry on the built-in radio player. */
class RadioTrack(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val artistAr: String,
    val artistEn: String,
    val durationSec: Float,
    var elapsedSec: Float = 0f
) {
    val progressPct: Float get() = (elapsedSec / durationSec.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f)
}

/** (#752, #772) Adaptive music director state. */
class MusicDirectorState(
    var mood: MusicMood = MusicMood.EXPLORATION,
    var targetMood: MusicMood = MusicMood.EXPLORATION,
    var crossfadePct: Float = 0f,
    var intensityPct: Float = 25f,
    var combatStemsActive: Boolean = false,
    var explorationStemsActive: Boolean = true,
    var beatsSinceTrackStart: Int = 0,
    var bpm: Int = 76,
    var lastMoodChangeDay: Int = 0,
    var tracksPlayed: Int = 0,
    var stingersTriggered: Int = 0,
    var timeStretchPct: Float = 0f
)

/** (#769) A live radio signal the player is intercepting. */
class RadioSignalIntercept(
    val id: String,
    val kind: RadioSignalKind,
    val strengthPct: Float,
    val pattern: String,
    val sourceDescAr: String,
    val sourceDescEn: String,
    var decoded: Boolean = false,
    var decodedChars: Int = 0
)

/** (#797) Station approach-announcement acoustics per station archetype. */
class StationAcoustics(
    val stationId: String,
    val flavour: String,
    val welcomePlayed: Boolean = false,
    var announcementsPlayed: Int = 0,
    var lastAnnouncementDay: Int = 0
)

/** (#800) Timing diagnostics proving audio stays in sync with the frame clock. */
class AudioSyncState(
    var frameMs: Float = 16.67f,
    var latencyMs: Float = 0f,
    var droppedVoices: Int = 0,
    var mixedBuffers: Int = 0,
    var totalMixMs: Float = 0f,
    var sampleRate: Int = 22050
) {
    val averageMixMs: Float get() = if (mixedBuffers == 0) 0f else totalMixMs / mixedBuffers
    val inSync: Boolean get() = latencyMs < frameMs * 2.5f
}

/** Section 16 HUD group: mixing, music, radio and latency telemetry. */
data class AudioHudSnapshot(
    val masterVolume: Float = 100f,
    val musicVolume: Float = 75f,
    val sfxVolume: Float = 85f,
    val shipAiVolume: Float = 90f,
    val ambienceVolume: Float = 60f,
    val radioVolume: Float = 70f,
    val muted: Boolean = false,
    val outputMode: AudioOutputMode = AudioOutputMode.STEREO,
    val musicMood: MusicMood = MusicMood.EXPLORATION,
    val musicMoodLabel: String? = null,
    val musicIntensityPct: Float = 25f,
    val crossfadePct: Float = 0f,
    val bpm: Int = 76,
    val radioStationName: String? = null,
    val radioTrackTitle: String? = null,
    val radioProgressPct: Float = 0f,
    val radioPlaying: Boolean = false,
    val signalStrengthPct: Float = 0f,
    val signalKind: RadioSignalKind = RadioSignalKind.SILENT,
    val vacuumMuffled: Boolean = false,
    val vacuumRealism: Boolean = false,
    val nightMode: Boolean = false,
    val voicesActive: Int = 0,
    val voicesStolen: Int = 0,
    val latencyMs: Float = 0f,
    val audioInSync: Boolean = true,
    val engineVoice: String? = null,
    val hullCreaksEnabled: Boolean = true,
    val proximityAlert: Boolean = false
)

// =============================================================================
// Section 17: UI, Gameplay Flow & Controls (801-850)
// =============================================================================

/** (#801) A star plotted on the interactive 3D galaxy map. */
class GalaxyMapStar(
    val summarySeed: Long,
    val index: Int,
    val nameAr: String,
    val nameEn: String,
    val pos: Vec3d,
    val starKind: StarKind,
    val dangerLevel: Int,
    val economyId: String,
    val securityLevel: Int,
    val factionId: String,
    val explored: Boolean,
    var screenX: Float = 0f,
    var screenY: Float = 0f,
    var depthScale: Float = 1f
)

/** (#802) Smart map filters. */
class GalaxyMapFilterState(
    var starKindFilter: String = "ALL",
    var economyFilter: String = "ALL",
    var securityFilter: String = "ALL",
    var factionFilter: String = "ALL",
    var unexploredOnly: Boolean = false,
    var searchQuery: String = "",
    var sortMode: String = "DISTANCE",
    var routeHighlight: Boolean = true
) {
    fun matches(star: GalaxyMapStar): Boolean {
        if (unexploredOnly && star.explored) return false
        if (starKindFilter != "ALL" && star.starKind.name != starKindFilter) return false
        if (economyFilter != "ALL" && star.economyId != economyFilter) return false
        if (securityFilter != "ALL") {
            val bucket = when {
                star.securityLevel >= 7 -> "HIGH"
                star.securityLevel >= 4 -> "MEDIUM"
                else -> "LOW"
            }
            if (bucket != securityFilter) return false
        }
        if (factionFilter != "ALL" && star.factionId != factionFilter) return false
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            if (!star.nameEn.lowercase().contains(q) && !star.nameAr.contains(searchQuery.trim())) return false
        }
        return true
    }
}

/** (#801, #830) 3D galaxy-map camera with touch rotation and pinch zoom. */
class GalaxyMapCameraState(
    var yawRad: Float = 0.35f,
    var pitchRad: Float = 0.55f,
    var zoom: Float = 1f,
    var targetSeed: Long = -1L,
    var selectedSeed: Long = -1L,
    var lastDragDx: Float = 0f,
    var lastDragDy: Float = 0f,
    var autoRotate: Boolean = true
) {
    fun rotate(dx: Float, dy: Float) {
        yawRad += dx * 0.006f
        pitchRad = (pitchRad - dy * 0.005f).coerceIn(0.08f, 1.45f)
        lastDragDx = dx
        lastDragDy = dy
    }

    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(0.45f, 6f)
    }
}

/** (#803, #822, #847) A computed multi-hop jump route. */
class JumpRoute(
    val hops: MutableList<Long> = mutableListOf(),
    var totalLy: Float = 0f,
    var fuelNeededPct: Float = 0f,
    var lastFuelStarSeed: Long = -1L,
    var lastFuelStarName: String = "",
    var computedVia: String = "dijkstra"
) {
    val hopCount: Int get() = (hops.size - 1).coerceAtLeast(0)
}

/** (#847) A glowing blue line of systems the pilot has already visited. */
class HistoricTrailPoint(
    val seed: Long,
    val nameAr: String,
    val nameEn: String,
    val pos: Vec3d,
    val dayVisited: Int
)

/** (#806, #810, #834) Input device and control-scheme configuration. */
enum class ControlScheme(val nameAr: String, val nameEn: String) {
    DUAL_STICKS("عصوان افتراضيان", "Dual Virtual Sticks"),
    TILT_GRADED("إمالة متدرجة", "Graded Tilt"),
    TOUCH_AIM("تصويب باللمس", "Direct Touch Aim"),
    HYBRID("هجين", "Hybrid")
}

/** (#834) A savable control-profile preset. */
class ControlProfile(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var scheme: ControlScheme,
    var sensitivityPct: Float = 55f,
    var deadzonePct: Float = 8f,
    var invertY: Boolean = false,
    var pitchCurvePct: Float = 50f,
    var yawCurvePct: Float = 50f,
    var rollCurvePct: Float = 50f,
    var hudScalePct: Float = 100f,
    var hudOpacityPct: Float = 88f,
    var thumbsBothSides: Boolean = false,
    var gyroAssistPct: Float = 0f
)

/** (#807) A repositionable HUD element in the layout editor. */
class HudElementLayout(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    var xPct: Float,
    var yPct: Float,
    var scalePct: Float = 100f,
    var opacityPct: Float = 90f,
    var visible: Boolean = true,
    var locked: Boolean = false
)

/** (#806) Gamepad binding table entry. */
class GamepadBinding(
    val button: String,
    var action: String,
    var actionAr: String,
    var actionEn: String
)

/** (#818) Colour-blind accessibility palette. */
enum class ColorblindMode(val nameAr: String, val nameEn: String) {
    OFF("معطّل", "Off"),
    PROTANOPIA("عمى الأحمر", "Protanopia"),
    DEUTERANOPIA("عمى الأخضر", "Deuteranopia"),
    TRITANOPIA("عمى الأزرق", "Tritanopia"),
    HIGH_CONTRAST("تباين عالٍ", "High Contrast")
}

/** (#819) Text scale preset for phones, tablets and foldables. */
enum class TextScalePreset(val nameAr: String, val nameEn: String, val scale: Float, val lineSpacingMult: Float) {
    COMPACT("مضغوط", "Compact", 0.88f, 1.05f),
    NORMAL("عادي", "Normal", 1.0f, 1.15f),
    LARGE("كبير", "Large", 1.18f, 1.28f),
    XL("كبير جداً (لوحي)", "Extra Large (Tablet)", 1.34f, 1.42f)
}

/** (#811) A diegetic MFD panel rendered inside the cockpit rather than a dialog. */
class DiegeticMfdPanel(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    var open: Boolean = false,
    var page: Int = 0,
    var anchorXpct: Float = 0.55f,
    var anchorYpct: Float = 0.35f,
    var widthPct: Float = 0.34f,
    var heightPct: Float = 0.28f,
    var brightnessPct: Float = 88f,
    var scanlinePct: Float = 18f
)

/** (#835) Per-weapon heat tracking. */
class WeaponHeatChannel(
    val weaponId: String,
    val nameAr: String,
    val nameEn: String,
    var heatPct: Float = 0f,
    var overheatLatched: Boolean = false,
    var shotsFired: Int = 0
) {
    val dangerState: String get() = when {
        heatPct >= 95f -> "CRITICAL"
        heatPct >= 75f -> "HOT"
        heatPct >= 45f -> "WARM"
        else -> "COOL"
    }
}

/** (#824) Non-intrusive toast message with severity and lifetime. */
class ToastMessage(
    val id: Long,
    val textAr: String,
    val textEn: String,
    val severity: String,
    var ageSec: Float = 0f,
    val ttlSec: Float = 4.2f,
    val icon: String = "•"
) {
    val alive: Boolean get() = ageSec < ttlSec
    val alpha: Float get() = (1f - ageSec / ttlSec).coerceIn(0f, 1f)
}

/** (#817) One step in the interactive flight academy. */
class AcademyStep(
    val index: Int,
    val titleAr: String,
    val titleEn: String,
    val promptAr: String,
    val promptEn: String,
    val requiredAction: String,
    var completed: Boolean = false,
    var attempts: Int = 0
)

/** (#821) Comprehensive pilot career statistics. */
class PilotCareerStats(
    var topSpeedMs: Double = 0.0,
    var longestTripLy: Double = 0.0,
    var netWorthCredits: Int = 0,
    var shipsDestroyed: Int = 0,
    var hoursFlown: Float = 0f,
    var jumpsMade: Int = 0,
    var asteroidsMined: Int = 0,
    var creditsEarned: Int = 0,
    var creditsSpent: Int = 0,
    var deaths: Int = 0,
    var distanceLy: Double = 0.0,
    var missionsCompleted: Int = 0
) {
    fun rankTitle(): String = when {
        hoursFlown > 60f -> "LEGEND"
        hoursFlown > 25f -> "VETERAN"
        hoursFlown > 8f -> "SEASONED"
        hoursFlown > 1f -> "ROOKIE"
        else -> "CADET"
    }
}

/** (#837) Ammunition / consumable icon state for the HUD. */
class ConsumableSlot(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val icon: String,
    var count: Int,
    val maxCount: Int,
    val warnPct: Float = 0.35f
) {
    val criticalPct: Float get() = (count.toFloat() / maxCount.coerceAtLeast(1) * 100f).coerceIn(0f, 100f)
    val warning: Boolean get() = criticalPct <= warnPct * 100f
    val empty: Boolean get() = count <= 0
}

/** (#839) Cargo-bay fill alert threshold. */
class CargoFillAlert(
    var thresholdPct: Float = 90f,
    var lastWarned: Boolean = false,
    var warningsIssued: Int = 0
)

/** (#829) Direct-select power distribution. */
enum class PowerPreset(val nameAr: String, val nameEn: String) {
    SYS("أنظمة", "SYS"),
    ENG("محركات", "ENG"),
    WEP("أسلحة", "WEP"),
    BALANCED("متوازن", "BALANCED")
}

/** (#831) Camera behaviour presets including missile-cam. */
enum class CameraRigMode(val nameAr: String, val nameEn: String) {
    COCKPIT("قمرة", "Cockpit"),
    ORBIT("مداري", "Orbit"),
    MISSILE_CAM("كاميرا الصاروخ", "Missile Cam"),
    CINEMATIC("سينمائي", "Cinematic"),
    CHASE("ملاحقة", "Chase")
}

/** (#812) Off-screen arrow pointing at an important target. */
class OffScreenArrow(
    val id: String,
    val label: String,
    val angleRad: Float,
    val isHostile: Boolean,
    val distanceLabel: String
)

/** (#805, #825, #827, #844) Holographic target readout for the locked ship. */
class TargetHologramState(
    var targetId: String? = null,
    var targetName: String = "",
    var hullPct: Float = 0f,
    var shieldPct: Float = 0f,
    var rotationRad: Float = 0f,
    var disabledSystems: Int = 0,
    var inLaserRange: Boolean = false,
    var inMissileRange: Boolean = false,
    var distanceMeters: Double = 0.0,
    var damageNumbersVisible: Boolean = true,
    var lastDamageShown: Int = 0
)

/** (#823, #841) Clean-HUD and destructive-action safety state. */
class HudSafetyState(
    var cleanHudActive: Boolean = false,
    var cleanHudAutoHideSec: Float = 0f,
    var selfDestructArmed: Boolean = false,
    var selfDestructHoldPct: Float = 0f,
    var resetRequiresConfirm: Boolean = true,
    var lastDestructiveActionDay: Int = 0
)

/** (#842) Loading-screen tip with a rotating 3D model slot. */
class LoadingScreenTip(
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val scienceFact: Boolean = false,
    val modelIndex: Int = 0
)

/** (#826, #845, #849) System-map and world-label descriptors. */
class SystemMapBody(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val isPlanet: Boolean,
    val orbitRadiusPct: Float,
    val iconKind: String,
    val stationTypeIcon: String = "",
    val wreckIcon: String = "",
    val hasRareCrystals: Boolean = false
)

/** (#840) Market profit preview. */
class MarketProfitPreview(
    val goodId: String,
    val buyPrice: Int,
    val regionalAverage: Int,
    val sellHere: Int,
    val profitPerUnit: Int,
    val bestSellSystemAr: String,
    val bestSellSystemEn: String
)

/** (#848) Nearest-service quick queries. */
class NearestServiceResult(
    val kind: String,
    val nameAr: String,
    val nameEn: String,
    val distanceLy: Float,
    val stationIndex: Int,
    val systemSeed: Long
)

/** Section 17 HUD group: map, radar, MFD, controls and accessibility telemetry. */
data class UiHudSnapshot(
    val controlScheme: ControlScheme = ControlScheme.DUAL_STICKS,
    val controlProfileName: String? = null,
    val throttlePct: Float = 25f,
    val timeWarpFactor: Int = 1,
    val timeWarpAllowed: Boolean = true,
    val fovDegrees: Float = 62f,
    val cameraRig: CameraRigMode = CameraRigMode.CHASE,
    val orbitCameraActive: Boolean = false,
    val missileCamActive: Boolean = false,
    val etaSeconds: Int = -1,
    val etaLabel: String? = null,
    val cleanHudActive: Boolean = false,
    val colorblindMode: ColorblindMode = ColorblindMode.OFF,
    val textScale: TextScalePreset = TextScalePreset.NORMAL,
    val reduceFlicker: Boolean = false,
    val hudOpacityPct: Float = 88f,
    val nearestHostileName: String? = null,
    val targetingMode: String = "NONE",
    val targetInLaserRange: Boolean = false,
    val targetInMissileRange: Boolean = false,
    val cargoFillPct: Float = 0f,
    val cargoWarning: Boolean = false,
    val missilesLeft: Int = 0,
    val missilesLow: Boolean = false,
    val weaponHeatCritical: Boolean = false,
    val hottestWeapon: String? = null,
    val toasts: List<String> = emptyList(),
    val offScreenArrows: Int = 0,
    val mapFilterLabel: String? = null,
    val routeHops: Int = 0,
    val routeFuelPct: Float = 0f,
    val academyStepLabel: String? = null,
    val academyProgressPct: Float = 0f,
    val gamepadConnected: Boolean = false,
    val foldableLayout: Boolean = false,
    val powerPreset: PowerPreset = PowerPreset.BALANCED,
    val lootTimersVisible: Boolean = true,
    val helpVisible: Boolean = false
)

// =============================================================================
// Section 18: Progression, Skills, Reputation & Achievements (851-900)
// =============================================================================

/** (#851) Four-branch pilot skill tree. */
enum class SkillBranch(val nameAr: String, val nameEn: String, val icon: String) {
    COMBAT("قتال", "Combat", "⚔"),
    EXPLORATION("استكشاف", "Exploration", "🧭"),
    TRADE("تجارة", "Trade", "💰"),
    ENGINEERING("هندسة", "Engineering", "🔧")
}

/** (#851) One node in the skill tree. */
class SkillNode(
    val id: String,
    val branch: SkillBranch,
    val tier: Int,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val costPoints: Int,
    val requiredLevel: Int = 1,
    val parentId: String? = null,
    var unlocked: Boolean = false,
    var spentPoints: Int = 0,
    val effectKey: String = ""
) {
    val maxed: Boolean get() = spentPoints >= maxRank
    val maxRank: Int get() = if (tier >= 3) 1 else 3
}

/** (#852) Progressive galactic rank per specialisation. */
enum class RankTrack(val nameAr: String, val nameEn: String) {
    COMBAT("قتالي", "Combat"),
    TRADE("تجاري", "Trade"),
    EXPLORER("استكشافي", "Explorer"),
    EXOBIOLOGIST("أحياء فضائية", "Exobiologist"),
    FEDERATION("اتحادي", "Federation"),
    CQC("قتال قريب", "CQC")
}

/** (#852) A named rung on a rank track with its XP threshold. */
class RankRung(
    val track: RankTrack,
    val index: Int,
    val nameAr: String,
    val nameEn: String,
    val xpRequired: Int
)

/** (#853) Achievement / trophy definition. */
class Achievement(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val category: String,
    val trophyTier: String,
    val targetValue: Int,
    var progress: Int = 0,
    var unlocked: Boolean = false,
    var unlockedDay: Int = 0,
    val rewardCredits: Int = 0,
    val isDaily: Boolean = false,
    val isRare: Boolean = false
) {
    val pct: Float get() = if (targetValue <= 0) 100f else (progress.toFloat() / targetValue * 100f).coerceIn(0f, 100f)
}

/** (#854) Honorific title with cosmetic unlocks. */
class HonorTitle(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val requirementAr: String,
    val requirementEn: String,
    val cosmeticUnlock: String = "",
    var earned: Boolean = false,
    var equipped: Boolean = false
)

/** (#855, #856) Crew member with role, skills, salary and XP. */
enum class CrewRole(val nameAr: String, val nameEn: String) {
    NAVIGATOR("ملاح", "Navigator"),
    ENGINEER("مهندس", "Engineer"),
    GUNNER("مدفعي", "Gunner"),
    SCIENTIST("عالم", "Scientist"),
    MEDIC("طبيب", "Medic")
}

class CrewMember(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val role: CrewRole,
    var skillPiloting: Int,
    var skillEngineering: Int,
    var skillGunnery: Int,
    var skillScience: Int,
    var level: Int = 1,
    var xp: Int = 0,
    var salaryPerDay: Int = 120,
    var loyaltyPct: Float = 60f,
    var aboard: Boolean = true,
    var lost: Boolean = false,
    var missionsSurvived: Int = 0
) {
    val overallSkill: Int get() = (skillPiloting + skillEngineering + skillGunnery + skillScience) / 4
}

/** (#857) Karma / alignment axis. */
enum class AlignmentAxis(val nameAr: String, val nameEn: String) {
    GALACTIC_GUARDIAN("حامي المجرة", "Galactic Guardian"),
    LAW_ABIDING("ملتزم بالقانون", "Law Abiding"),
    NEUTRAL("محايد", "Neutral"),
    OUTLAW("خارج على القانون", "Outlaw"),
    LEGENDARY_PIRATE("قرصان أسطوري", "Legendary Pirate")
}

/** (#858, #859) Game-mode modifiers chosen for a save. */
enum class ProgressionMode(val nameAr: String, val nameEn: String) {
    STANDARD("قياسي", "Standard"),
    IRONMAN("حياة واحدة (Ironman)", "Permadeath Ironman"),
    SANDBOX("حرية مطلقة (Sandbox)", "Sandbox Creative"),
    NEW_GAME_PLUS("الفضاء العميق +", "New Game+ Deep Core")
}

/** (#860) Pilot dossier / profile card. */
class PilotDossier(
    var callsign: String = "CMDR",
    var bioAr: String = "",
    var bioEn: String = "",
    var favouriteShipId: String = "VANGUARD",
    var favouriteShipName: String = "",
    var portraitSeed: Int = 7,
    var shareCode: String = "",
    var lastUpdatedDay: Int = 0
)

/** (#861) Weekly community directive. */
class CommunityDirective(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val goalAr: String,
    val goalEn: String,
    val targetUnits: Int,
    var deliveredUnits: Int = 0,
    var completed: Boolean = false,
    val rewardCredits: Int = 250_000,
    val expiresDay: Int = 0
) {
    val pct: Float get() = (deliveredUnits.toFloat() / targetUnits.coerceAtLeast(1) * 100f).coerceIn(0f, 100f)
}

/** (#862) Prestige / New Game+ deep-core state. */
class PrestigeState(
    var prestigeLevel: Int = 0,
    var blueprintKept: MutableList<String> = mutableListOf(),
    var relicsKept: MutableList<String> = mutableListOf(),
    var dangerMultiplier: Float = 1f,
    var lastPrestigeDay: Int = 0
)

/** (#863) Ship mastery ladder per hull. */
class ShipMastery(
    val hull: ShipHullType,
    var masteryXp: Int = 0,
    var rank: Int = 0,
    var paintUnlocked: Boolean = false,
    var decalUnlocked: Boolean = false,
    var engineTintUnlocked: Boolean = false,
    var missionsInHull: Int = 0
) {
    val pctToNext: Float get() = ((masteryXp % 1000).toFloat() / 10f).coerceIn(0f, 100f)
}

/** (#864) Research points and lab tech unlocks. */
class ResearchState(
    var points: Int = 0,
    var totalEarned: Int = 0,
    var unlockedTechs: MutableList<String> = mutableListOf(),
    var labLevel: Int = 1,
    var planetsSurveyed: Int = 0
)

/** (#865, #866) Cockpit trophy shelf and dashboard ornaments. */
class CockpitTrophy(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val kind: String,
    val bossName: String = "",
    var displayed: Boolean = true,
    val xPct: Float = 0.5f,
    val yPct: Float = 0.12f
)

class DashboardOrnament(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val icon: String,
    var equipped: Boolean = false,
    val unlockedBy: String = ""
)

/** (#867) Active pilot abilities with cooldowns. */
class ActiveAbility(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val cooldownSec: Float,
    val durationSec: Float = 0f,
    var cooldownRemaining: Float = 0f,
    var activeRemaining: Float = 0f,
    var unlocked: Boolean = true,
    var usesTotal: Int = 0
) {
    val ready: Boolean get() = cooldownRemaining <= 0f
    val cooldownPct: Float get() = if (cooldownSec <= 0f) 100f else (1f - cooldownRemaining / cooldownSec).coerceIn(0f, 1f) * 100f
}

/** (#868) Character traits picked at the start of a run. */
class CharacterTrait(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val positive: Boolean,
    val effectKey: String,
    var selected: Boolean = false
)

/** (#869) "Hundred thousand light years club" certification. */
class ExplorerCertificate(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var earned: Boolean = false,
    var earnedDay: Int = 0,
    var cornersVisited: Int = 0,
    var centreVisited: Boolean = false
)

/** (#870) Reputation store offering experimental blueprints. */
class ReputationStoreItem(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val repCost: Int,
    val requiresAlignment: AlignmentAxis? = null,
    var purchased: Boolean = false,
    val blueprintKey: String = ""
)

/** (#871) Codex completion tracker per category. */
class CodexCategory(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val totalEntries: Int,
    var discoveredEntries: Int = 0
) {
    val pct: Float get() = (discoveredEntries.toFloat() / totalEntries.coerceAtLeast(1) * 100f).coerceIn(0f, 100f)
}

/** (#873, #874) Time trial and austerity challenge definitions. */
class SkillChallenge(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val kind: String,
    val restrictionAr: String = "",
    val restrictionEn: String = "",
    var bestScore: Int = 0,
    var lastScore: Int = 0,
    var attempts: Int = 0,
    var completed: Boolean = false,
    val rewardCredits: Int = 50_000
)

/** (#875) Milestone tracker. */
class Milestone(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val targetValue: Long,
    var currentValue: Long = 0L,
    var reached: Boolean = false,
    var reachedDay: Int = 0
) {
    val pct: Float get() = (currentValue.toFloat() / targetValue.coerceAtLeast(1L) * 100f).coerceIn(0f, 100f)
}

/** (#876, #877) Personal development station and hangar showroom. */
class FleetHangarState(
    var stationBuilt: Boolean = false,
    var stationNameAr: String = "مقر الأسطول",
    var stationNameEn: String = "Fleet Headquarters",
    var storedTreasures: Int = 0,
    var showroomOpen: Boolean = false,
    var showroomRotationDeg: Float = 0f,
    var showroomZoom: Float = 1f,
    var shipSlots: Int = 6,
    var shipsOwned: MutableList<ShipHullType> = mutableListOf()
)

/** (#878) Dynamic threat scaling based on combat rank. */
class ThreatScalingState(
    var basePirateLevel: Int = 1,
    var scaledPirateLevel: Int = 1,
    var mineDensityMult: Float = 1f,
    var eliteSpawnChancePct: Float = 8f,
    var lastScaledDay: Int = 0
)

/** (#879) Secret organisation permits. */
class SecretPermit(
    val id: String,
    val orgAr: String,
    val orgEn: String,
    val systemAr: String,
    val systemEn: String,
    val requirementAr: String,
    val requirementEn: String,
    var granted: Boolean = false,
    var grantedDay: Int = 0
)

/** (#880) Mission performance grading. */
enum class PerformanceGrade(val nameAr: String, val nameEn: String, val multiplier: Float) {
    S("ممتاز", "S", 2.0f),
    A("متفوق", "A", 1.6f),
    B("جيد", "B", 1.25f),
    C("مقبول", "C", 1.0f),
    D("ضعيف", "D", 0.6f)
}

class MissionGradeRecord(
    val missionId: String,
    val grade: PerformanceGrade,
    val accuracyPct: Float,
    val timeTakenSec: Float,
    val bonusCredits: Int,
    val day: Int
)

/** (#881) Ship registration plate. */
class ShipRegistration(
    var shipName: String = "Odyssey",
    var registrationId: String = "SO-0001",
    var showOnHull: Boolean = true,
    var hullPaintId: String = "stock",
    var renameCount: Int = 0
)

/** (#882) Station funding donations. */
class StationFundingState(
    var creditsDonated: Int = 0,
    var stationsFunded: Int = 0,
    var founderTitleEarned: Boolean = false,
    var projectsCompleted: Int = 0
)

/** (#883) Pilot physiology upgrades from levelling. */
class PhysiologyState(
    var highGravityToleranceG: Float = 4.5f,
    var coolingResponsePct: Float = 100f,
    var staminaPct: Float = 100f,
    var neuralReflexPct: Float = 100f
)

/** (#884) Callsign reputation known to station security. */
class CallsignState(
    var callsign: String = "CMDR-ODYSSEY",
    var knownSystems: MutableList<Long> = mutableListOf(),
    var scansRecognised: Int = 0,
    var wantedLevel: Int = 0,
    var lastTransmitDay: Int = 0
)

/** (#885) Legendary challenge systems unlocked by codex riddles. */
class LegendaryChallenge(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val riddleAr: String,
    val riddleEn: String,
    val requiredCodexEntries: Int,
    var unlocked: Boolean = false,
    var completed: Boolean = false
)

/** (#886) Iron-streak bonus tracking. */
class IronStreakState(
    var currentStreak: Int = 0,
    var bestStreak: Int = 0,
    var lastBonusDay: Int = 0,
    var totalBonusCredits: Int = 0
)

/** (#887) Deep-space rescuer specialisation. */
class RescuerSpecialisation(
    var unlocked: Boolean = false,
    var rescueSignalsCompleted: Int = 0,
    var hazardPayEarned: Int = 0,
    var exclusiveSignalsSeen: Int = 0
)

/** (#888) Negotiation skill: warehouse capacity and allied discounts. */
class NegotiationState(
    var warehouseCapacityBonusPct: Float = 0f,
    var alliedDiscountPct: Float = 0f,
    var dealsBrokered: Int = 0,
    var bestDiscountPct: Float = 0f
)

/** (#890) Science harvest race per long trip. */
class ScienceRaceState(
    var active: Boolean = false,
    var samplesThisTrip: Int = 0,
    var longestNoDockTripSec: Float = 0f,
    var bestSingleTripSamples: Int = 0,
    var totalRaces: Int = 0
)

/** (#891) Saved loadout presets. */
class LoadoutPreset(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val hull: ShipHullType,
    var weaponProfile: String = "BALANCED",
    var utilityProfile: String = "BALANCED",
    var cargoProfile: String = "BALANCED",
    var appliedCount: Int = 0
)

/** (#893) Historical fault & repair log entry. */
class HullFaultRecord(
    val id: String,
    val faultAr: String,
    val faultEn: String,
    val day: Int,
    val repaired: Boolean,
    val costCredits: Int,
    val causeAr: String = "",
    val causeEn: String = ""
)

/** (#894) Dynamic main-menu backdrop theming. */
class MenuThemeState(
    var currentThemeId: String = "menu_deep_space",
    var currentThemeAr: String = "الفضاء العميق",
    var currentThemeEn: String = "Deep Space",
    var lastSystemSeed: Long = -1L,
    var themesUnlocked: MutableList<String> = mutableListOf("menu_deep_space"),
    var changes: Int = 0
)

/** (#895) Rare-discovery honorifics. */
class RareDiscovery(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val conditionAr: String,
    val conditionEn: String,
    var found: Boolean = false,
    val titleAr: String = "",
    val titleEn: String = ""
)

/** (#896) Weapon-diversity reward tracker. */
class WeaponDiversityState(
    var weaponUseCounts: MutableMap<String, Int> = mutableMapOf(),
    var manoeuvresUsed: Int = 0,
    var diversityBonusPct: Float = 0f,
    var lastBonusDay: Int = 0
)

/** (#898) Starter packs offered on new-save creation. */
enum class StarterPack(val nameAr: String, val nameEn: String) {
    TRADER("تاجر", "Trader"),
    PIRATE("قرصان", "Pirate"),
    SOLDIER("جندي", "Soldier"),
    EXPLORER("مستكشف", "Explorer")
}

/** (#899) Shareable pilot ID card data. */
class PilotIdCard(
    var generated: Boolean = false,
    var shareTextAr: String = "",
    var shareTextEn: String = "",
    var shares: Int = 0,
    var includePortrait: Boolean = true,
    var lastGeneratedDay: Int = 0
)

/** Section 18 HUD group: skills, ranks, reputation, trophies and progression telemetry. */
data class ProgressionHudSnapshot(
    val pilotLevel: Int = 1,
    val skillPoints: Int = 0,
    val skillPointsSpent: Int = 0,
    val combatRank: String? = null,
    val tradeRank: String? = null,
    val explorerRank: String? = null,
    val combatRankPct: Float = 0f,
    val tradeRankPct: Float = 0f,
    val explorerRankPct: Float = 0f,
    val eliteReached: Boolean = false,
    val alignment: AlignmentAxis = AlignmentAxis.NEUTRAL,
    val karma: Int = 0,
    val achievementsUnlocked: Int = 0,
    val achievementsTotal: Int = 0,
    val latestAchievement: String? = null,
    val equippedTitle: String? = null,
    val titlesEarned: Int = 0,
    val progressionMode: ProgressionMode = ProgressionMode.STANDARD,
    val ironmanLives: Int = 1,
    val crewAboard: Int = 0,
    val crewAvgSkill: Int = 0,
    val crewSalaryPerDay: Int = 0,
    val researchPoints: Int = 0,
    val codexCompletionPct: Float = 0f,
    val directiveName: String? = null,
    val directivePct: Float = 0f,
    val activeAbility: String? = null,
    val abilityReady: Boolean = true,
    val abilityCooldownPct: Float = 100f,
    val shipMasteryPct: Float = 0f,
    val shipMasteryRank: Int = 0,
    val shipName: String? = null,
    val shipRegistration: String? = null,
    val trophyCount: Int = 0,
    val ornamentEquipped: String? = null,
    val prestigeLevel: Int = 0,
    val ironStreak: Int = 0,
    val rescuersUnlocked: Boolean = false,
    val trustedCallsign: Boolean = false,
    val threatLevel: Int = 1,
    val milestonesReached: Int = 0,
    val challengeUnlocked: Int = 0,
    val identityShareReady: Boolean = false
)

// =============================================================================
// Section 19: Multiplayer & Cloud Services (901-950)
// =============================================================================

/** (#901, #925, #947, #950) Network transport / session topology. */
enum class NetTransport(val nameAr: String, val nameEn: String) {
    OFFLINE("بلا اتصال", "Offline"),
    WIFI_LAN("واي فاي محلي", "Local Wi-Fi"),
    HOTSPOT("نقطة اتصال", "Hotspot"),
    ONLINE("إنترنت", "Online"),
    CROSS_PLATFORM("متعدد المنصات", "Cross-Platform")
}

/** (#901, #905, #924, #929) Visibility of a session. */
enum class SessionPrivacy(val nameAr: String, val nameEn: String) {
    SOLO("فردي", "Solo"),
    FRIENDS("الأصدقاء فقط", "Friends Only"),
    SQUADRON("الكتيبة", "Squadron"),
    OPEN("مفتوح للجميع", "Open Play")
}

/** (#901) A connected pilot in the wing/session. */
class NetPilot(
    val id: String,
    val callsign: String,
    var hullAr: String = "فانغارد",
    var hullEn: String = "Vanguard",
    var systemSeed: Long = 0L,
    var latencyMs: Int = 42,
    var roleAr: String = "جناح",
    var roleEn: String = "Wing",
    var isHost: Boolean = false,
    var isFriend: Boolean = false,
    var inMulticrewSeat: String = "",
    var combatRank: String = "Competent",
    var shipBuild: String = "BALANCED",
    var contributions: Int = 0,
    var voiceActive: Boolean = false,
    var lastPingSec: Float = 0f,
    var ghost: Boolean = false
) {
    val qualityAr: String get() = when {
        latencyMs <= 60 -> "ممتاز"
        latencyMs <= 120 -> "جيد"
        else -> "ضعيف"
    }
    val qualityEn: String get() = when {
        latencyMs <= 60 -> "Excellent"
        latencyMs <= 120 -> "Good"
        else -> "Poor"
    }
}

/** (#902, #945) Shared wing mission with split rewards. */
class WingMission(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val requiredPilots: Int,
    var joinedPilots: Int = 0,
    var progressPct: Float = 0f,
    val rewardCredits: Int = 500_000,
    var completed: Boolean = false,
    val isCapitalShipHunt: Boolean = false,
    val bossHullPoints: Int = 0,
    var bossHullRemaining: Int = 0
) {
    val readyToLaunch: Boolean get() = joinedPilots >= requiredPilots
    val sharePerPilot: Int get() = rewardCredits / joinedPilots.coerceAtLeast(1)
}

/** (#904) PvP arena match. */
class ArenaMatch(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val mode: String,
    val maxPilots: Int,
    var enrolledPilots: Int = 0,
    var roundsPlayed: Int = 0,
    var wins: Int = 0,
    var losses: Int = 0,
    var bestTimeSec: Float = 0f,
    var rankedPoints: Int = 0,
    /** (§5, #485, #488, #490) Opponent standing that the round is scored against. */
    var opponentRating: Int = 1000,
    /** (§5, #487) Each arena has its own hazard profile instead of one generator. */
    var hazardProfile: String = "open",
    /** (§5, #489) Credits earned in this arena, kept apart from campaign credits. */
    var creditsWon: Int = 0,
    var parTimeSec: Float = 95f
) {
    val winRatePct: Float get() = if (roundsPlayed == 0) 0f else wins.toFloat() / roundsPlayed * 100f
}

/** (#906, #932) Player squadron / guild. */
class SquadronInfo(
    var nameAr: String = "أجنحة أوريون",
    var nameEn: String = "Orion Wings",
    var tag: String = "ORIW",
    var emblem: String = "🛡",
    var members: Int = 12,
    var onlineMembers: Int = 3,
    var maxMembers: Int = 500,
    var foundedDay: Int = 1,
    var treasuryCredits: Int = 0,
    var treasuryMetals: Int = 0,
    var protectedSystems: MutableList<Long> = mutableListOf(),
    var goalAr: String = "بناء حاملة أسطول",
    var goalEn: String = "Build a squadron carrier",
    var goalPct: Float = 0f,
    var reputation: Int = 0,
    var chatLog: MutableList<String> = mutableListOf(),
    var invitesSent: Int = 0,
    var invitesAccepted: Int = 0
)

/** (#907, #932) Squadron fleet carrier. */
class SquadronCarrier(
    var owned: Boolean = false,
    var nameAr: String = "حاملة النسر",
    var nameEn: String = "Eagle Carrier",
    var jumpRangeLy: Float = 500f,
    var tritiumTons: Int = 0,
    var dockingPads: Int = 8,
    var services: MutableList<String> = mutableListOf(),
    var systemSeed: Long = 0L,
    var jumpsMade: Int = 0,
    var creditsInvested: Int = 0,
    var metalsDonated: Int = 0
)

/** (#908, #927, #931) Shared galaxy economy snapshot. */
class SharedEconomyTick(
    val tick: Int,
    val commodityId: String,
    val galaxyAvgPrice: Int,
    val playerInfluencePct: Float,
    val stationsSynced: Int,
    val day: Int
)

/** (#908) A market price update pushed by another pilot. */
class RemotePriceUpdate(
    val systemSeed: Long,
    val systemNameAr: String,
    val systemNameEn: String,
    val commodityId: String,
    val newPrice: Int,
    val reporterCallsign: String,
    var ageSec: Float = 0f
)

/** (#909, #933) Cloud save slot. */
class CloudSaveSlot(
    val id: String,
    val deviceAr: String,
    val deviceEn: String,
    var lastSyncDay: Int = 0,
    var sizeKb: Int = 240,
    var version: Int = 1,
    var autoSync: Boolean = true,
    var conflict: Boolean = false,
    var remoteOnly: Boolean = false
)

/** (#910, #934) Global leaderboard. */
class LeaderboardEntry(
    val id: String,
    val boardId: String,
    val callsign: String,
    val score: Long,
    val displayAr: String,
    val displayEn: String,
    val shipBuild: String = "",
    val shipName: String = "",
    val isPlayer: Boolean = false,
    val day: Int = 1
)

/** (#911) First-discovery register shared via server. */
class FirstDiscoveryClaim(
    val bodyId: String,
    val bodyNameAr: String,
    val bodyNameEn: String,
    val firstDiscoverer: String,
    val dayClaimed: Int,
    val isPlayer: Boolean = false,
    val verified: Boolean = true
)

/** (#912) Async ghost ship / space beacon message. */
class GhostBeacon(
    val id: String,
    val authorCallsign: String,
    val textAr: String,
    val textEn: String,
    val systemSeed: Long,
    var positionX: Float = 0f,
    var positionY: Float = 0f,
    var positionZ: Float = 0f,
    val kind: String = "MESSAGE",
    var read: Boolean = false,
    val ageDays: Int = 1,
    var readCount: Int = 0,
    var helpedCount: Int = 0,
    var ageSec: Float = 0f
)

/** (#913) Player-to-player trade offer. */
class TradeOffer(
    val id: String,
    val partnerCallsign: String,
    var offerCredits: Int = 0,
    var offerGoods: MutableMap<String, Int> = mutableMapOf(),
    var requestCredits: Int = 0,
    var requestGoods: MutableMap<String, Int> = mutableMapOf(),
    var accepted: Boolean = false,
    var declined: Boolean = false,
    var escrowSecured: Boolean = true,
    val day: Int = 1
) {
    val fairValueDelta: Int get() = offerCredits - requestCredits
}

/** (#914) Player bounty. */
class PlayerBounty(
    val id: String,
    val criminalCallsign: String,
    var amountCredits: Int,
    val reasonAr: String,
    val reasonEn: String,
    val postedBy: String,
    var claimed: Boolean = false,
    val dayPosted: Int = 1,
    var expiresDay: Int = 7
)

/** (#915) Fuel Rat distress call. */
class RescueCall(
    val id: String,
    var fuelNeededTons: Int = 12,
    var hullRepairNeeded: Boolean = true,
    var responders: Int = 0,
    var status: String = "OPEN",
    var responseTimeSec: Float = 0f,
    val systemAr: String = "",
    val systemEn: String = "",
    var linkedRatCallsign: String = ""
)

/** (#916) Global community goal. */
class CommunityGoal(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val globalTarget: Long,
    var globalProgress: Long = 0L,
    var participantCount: Int = 0,
    var playerContribution: Long = 0L,
    var tier: Int = 1,
    val endsDay: Int = 30,
    var completed: Boolean = false
) {
    val globalPct: Float get() = (globalProgress.toFloat() / globalTarget.coerceAtLeast(1L) * 100f).coerceIn(0f, 100f)
    val playerPct: Float get() = (playerContribution.toFloat() / globalTarget.coerceAtLeast(1L) * 100f).coerceIn(0f, 100f)
}

/** (#917) Race event + ghost replay. */
class RaceEvent(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val checkpoints: Int,
    var livePosition: Int = 1,
    var enteredPilots: Int = 0,
    var bestLapSec: Float = 0f,
    var playerBestLapSec: Float = 0f,
    var laps: Int = 0,
    var finished: Boolean = false
)

/** (#917) Recorded ghost lap frame. */
class GhostReplayFrame(
    val tSec: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val speedMs: Float
)

/** (#918) Chat line with instant AR/EN translation. */
class ChatLine(
    val id: String,
    val fromCallsign: String,
    val originalAr: String,
    val originalEn: String,
    val channelAr: String = "محلي",
    val channelEn: String = "Local",
    var translated: Boolean = true,
    val day: Int = 1,
    var isSystem: Boolean = false
)

/** (#919) Proximity voice channel. */
class VoiceChannel(
    var enabled: Boolean = false,
    var rangeMeters: Float = 5_000f,
    var openMic: Boolean = false,
    var noiseGatePct: Float = 45f,
    var radioStaticPct: Float = 30f,
    var talkingPilots: Int = 0,
    var radioInterferencePct: Float = 0f
)

/** (#920) Duel request. */
class DuelRequest(
    val id: String,
    val opponentCallsign: String,
    var accepted: Boolean = false,
    var declined: Boolean = false,
    var rounds: Int = 3,
    var roundsWon: Int = 0,
    var roundsLost: Int = 0,
    var safeMode: Boolean = true,
    var hullFloorPct: Float = 25f,
    /** (§5, #483) Seconds until the next round may start. */
    var nextRoundInSec: Float = 0f,
    /** (§5, #482) Opponent skill 0..1 that actually decides rounds. */
    var opponentSkill: Float = 0.5f
) {
    val finished: Boolean get() = roundsWon > rounds / 2 || roundsLost > rounds / 2
}

/** (#921) Player-authored scenario. */
class CustomScenario(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val authorCallsign: String,
    var objectiveAr: String = "تدمير كل الأعداء",
    var objectiveEn: String = "Destroy all hostiles",
    var shipLimit: Int = 4,
    var difficulty: Int = 2,
    var likes: Int = 0,
    var downloads: Int = 0,
    var published: Boolean = false,
    var playCount: Int = 0,
    var editorNodes: MutableList<String> = mutableListOf()
)

/** (#922) Community photo gallery entry. */
class GalleryPhoto(
    val id: String,
    val authorCallsign: String,
    val captionAr: String,
    val captionEn: String,
    var likes: Int = 0,
    var featured: Boolean = false,
    val systemAr: String = "",
    val systemEn: String = "",
    val day: Int = 1,
    var inStationNews: Boolean = true
)

/** (#923) Powerplay control contest in a system. */
class PowerplaySystem(
    val systemSeed: Long,
    val nameAr: String,
    val nameEn: String,
    var controllingFaction: String = "",
    var controlPct: Float = 50f,
    var fortificationPct: Float = 0f,
    var underminingPct: Float = 0f,
    var contested: Boolean = false,
    var influenceGained: Float = 0f
)

/** (#924) Friend entry. */
class FriendEntry(
    val id: String,
    val callsign: String,
    var online: Boolean = false,
    var systemAr: String = "",
    var systemEn: String = "",
    var lastSeenDay: Int = 1,
    var canInvite: Boolean = true,
    var blocked: Boolean = false,
    var voiceAllowed: Boolean = true
)

/** (#926) Spectator drone camera. */
class SpectatorDrone(
    var active: Boolean = false,
    var targetCallsign: String = "",
    var distanceMeters: Float = 120f,
    var orbitDegPerSec: Float = 14f,
    var mode: String = "CHASE",
    var watchedPilots: Int = 0,
    var zoom: Float = 1f,
    var tournamentMode: Boolean = false
)

/** (#928) New-player guidance reward. */
class MentorshipState(
    var mentoredPlayers: Int = 0,
    var guidedTradesCreated: Int = 0,
    var creditsEarned: Int = 0,
    var ratingPct: Float = 100f,
    var mentorTitleAr: String = "مرشد المجرة",
    var mentorTitleEn: String = "Galactic Mentor"
)

/** (#930) Google Play Games integration state. */
class PlayGamesState(
    var signedIn: Boolean = false,
    var gamerTag: String = "",
    var achievementSyncPct: Float = 0f,
    var cloudSaveEnabled: Boolean = false,
    var accountsLinked: Int = 0,
    var lastSyncEpochSec: Long = 0L,
    var leaderboardSubmits: Int = 0
)

/** (#933) Push notification preference and queue. */
class NotificationEntry(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val kind: String,
    // Legacy field; local queue insertion is not evidence of OS delivery.
    var delivered: Boolean = false,
    var muted: Boolean = false,
    val day: Int = 1
)

class NotificationPrefs(
    var enabled: Boolean = true,
    var squadronAttackAlerts: Boolean = true,
    var convoyArrivalAlerts: Boolean = true,
    var distressAlerts: Boolean = true,
    var quietHours: Boolean = false,
    var quietStartHour: Int = 22,
    var quietEndHour: Int = 7,
    val queue: MutableList<NotificationEntry> = mutableListOf()
)

/** (#935) Organised galactic expedition. */
class ExpeditionGroup(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val waypoints: Int,
    var pilotsJoined: Int = 0,
    var currentWaypoint: Int = 0,
    var launched: Boolean = false,
    var completed: Boolean = false,
    val meetupDay: Int = 1,
    var rendezvousSynced: Boolean = false,
    var distanceLy: Float = 0f
)

/** (#936) Shareable exploration coordinate link. */
class CoordinateShareLink(
    val code: String,
    val systemSeed: Long,
    val labelAr: String,
    val labelEn: String,
    var openedBy: Int = 0,
    var copied: Boolean = false,
    val day: Int = 1
)

/** (#937) Event / system privacy lock. */
class PrivacyLock(
    val id: String,
    val targetAr: String,
    val targetEn: String,
    val kind: String,
    var locked: Boolean = true,
    var passcode: String = "",
    var attempts: Int = 0,
    var deniedEntries: Int = 0
)

/** (#938) Community poll. */
class CommunityPoll(
    val id: String,
    val questionAr: String,
    val questionEn: String,
    val optionsAr: MutableList<String> = mutableListOf(),
    val optionsEn: MutableList<String> = mutableListOf(),
    val votes: MutableIntList = MutableIntList(),
    var playerVoteIndex: Int = -1,
    var closed: Boolean = false,
    val day: Int = 1
) {
    val totalVotes: Int get() = votes.sum()
    fun pctFor(index: Int): Float {
        val total = totalVotes
        if (total <= 0) return 0f
        return votes.at(index, 0).toFloat() / total * 100f
    }
}

/** Simple growable int array (avoids boxing in mutable lists). */
class MutableIntList(initial: List<Int> = emptyList()) {
    private val data = initial.toMutableList()
    val size: Int get() = data.size
    fun add(v: Int) { data.add(v) }
    fun at(i: Int, def: Int): Int = if (i in data.indices) data[i] else def
    fun set(i: Int, v: Int) { if (i in data.indices) data[i] = v else data.add(v) }
    fun sum(): Int = data.sum()
    fun toList(): List<Int> = data.toList()
}

/** (#939) Cooperative contribution statistics. */
class CoopContributionStats(
    var supplyUnits: Int = 0,
    var protectionMissions: Int = 0,
    var discoveriesShared: Int = 0,
    var rescuesAssisted: Int = 0,
    var healingGiven: Int = 0,
    var topContributorDays: Int = 0,
    var totalXpAwarded: Int = 0
)

/** (#940) Shared training room. */
class TrainingRoom(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val drill: String,
    var participants: Int = 0,
    var sessionsRun: Int = 0,
    var bestScore: Int = 0,
    var open: Boolean = true
)

/** (#941) Traffic heatmap cell. */
class TrafficCell(
    val sectorKey: String,
    val labelAr: String,
    val labelEn: String,
    var pilotsSeen: Int = 0,
    var heatPct: Float = 0f,
    var lastUpdateSec: Float = 0f,
    var xPct: Float = 0.5f,
    var yPct: Float = 0.5f
)

/** (#942) Cooperative supply drop pod. */
class SupplyDropPod(
    val id: String,
    val giftAr: String,
    val giftEn: String,
    val fromCallsign: String,
    var credits: Int = 0,
    var fuelTons: Int = 0,
    var claimed: Boolean = false,
    var claimedBy: String = "",
    val systemSeed: Long = 0L,
    val day: Int = 1
)

/** (#943) Wing beacon nav-lock. */
class WingBeaconNavLock(
    var active: Boolean = false,
    var targetCallsign: String = "",
    var lockedAtSec: Float = 0f,
    var distanceMeters: Float = 0f,
    var dropInSec: Float = 0f,
    var emergency: Boolean = false,
    var dropsCompleted: Int = 0
)

/** (#944) Shared orbital clock sync. */
class ServerClockSync(
    var synced: Boolean = false,
    var serverTick: Long = 0L,
    var driftMs: Int = 0,
    var orbitsAligned: Int = 0,
    var lastSyncSec: Float = 0f,
    var timeZoneOffsetMinutes: Int = 0,
    var convergences: Int = 0,
    var tick: Long = 0L
)

/** (#946) Behaviour report / anti-griefing. */
class BehaviourReport(
    val id: String,
    val accusedCallsign: String,
    val reasonAr: String,
    val reasonEn: String,
    val category: String,
    var reviewed: Boolean = false,
    var upheld: Boolean = false,
    var penaltyPoints: Int = 0,
    val day: Int = 1
)

class ConductScore(
    var scorePct: Float = 100f,
    var goodRatings: Int = 0,
    var badRatings: Int = 0,
    var reportsFiled: Int = 0,
    var reportsAgainst: Int = 0,
    var dockingPrivilegesRevoked: Boolean = false,
    var commendations: Int = 0
)

/** (#948) Shared scout probe. */
class ScoutProbe(
    val id: String,
    val ownerCallsign: String,
    var deployed: Boolean = false,
    var sectorAr: String = "",
    var sectorEn: String = "",
    var revealRadiusLy: Float = 60f,
    var decodedBodies: Int = 0,
    var sharedWithTeam: Boolean = true,
    var batteryPct: Float = 100f,
    var pingCount: Int = 0
)

/** (#949) Wingmate marker on the 3D radar. */
class WingRadarBlip(
    val callsign: String,
    val bearingDeg: Float,
    val distanceMeters: Float,
    val altitude: Float,
    val isLeader: Boolean = false,
    val voiceActive: Boolean = false,
    var drawn: Boolean = false
)

/** (#950) Public web portal mirror. */
class WebPortalState(
    var enabled: Boolean = false,
    var url: String = "",
    var publishedMap: Boolean = false,
    var publishedDiscoveries: Boolean = false,
    var publishedStats: Boolean = false,
    var views: Int = 0,
    var lastPublishDay: Int = 0,
    var mapCodes: Int = 0,
    var shareQrReady: Boolean = false
)

/** (#931) Server validation / anti-cheat audit row. */
class AntiCheatAudit(
    val id: String,
    val checkNameAr: String,
    val checkNameEn: String,
    var passed: Boolean = true,
    var flaggedValue: Long = 0L,
    var serverValue: Long = 0L,
    var tolerancePct: Float = 5f,
    val day: Int = 1
)

/** Section 19 HUD group: online session, wing, cloud and social telemetry. */
data class NetworkHudSnapshot(
    val online: Boolean = false,
    val transport: NetTransport = NetTransport.OFFLINE,
    val privacy: SessionPrivacy = SessionPrivacy.SOLO,
    val sessionCode: String = "",
    val pilotsInWing: Int = 0,
    val wingSize: Int = 4,
    val lowestLatencyMs: Int = 0,
    val wingMissionName: String? = null,
    val wingMissionPct: Float = 0f,
    val premiumSyncPct: Float = 100f,
    val cloudSaveSynced: Boolean = false,
    val leaderboardRank: Int = 0,
    val leaderboardBoard: String? = null,
    val squadronTag: String? = null,
    val squadronOnline: Int = 0,
    val carrierOwned: Boolean = false,
    val carrierSystem: String? = null,
    val chatUnread: Int = 0,
    val voiceActive: Boolean = false,
    val voiceTalking: Int = 0,
    val ghostBeaconsNearby: Int = 0,
    val tradeOffersPending: Int = 0,
    val bountyOnPlayerHead: Int = 0,
    val rescueCallOpen: Boolean = false,
    val rescueResponders: Int = 0,
    val communityGoalName: String? = null,
    val communityGoalPct: Float = 0f,
    val racePosition: Int = 0,
    val spectating: Boolean = false,
    val duelPending: Boolean = false,
    val friendsOnline: Int = 0,
    val trafficHeatMax: Float = 0f,
    val expeditionName: String? = null,
    val expeditionWaypoint: Int = 0,
    val expeditionWaypoints: Int = 0,
    val navLockActive: Boolean = false,
    val serverClockSynced: Boolean = false,
    val conductScorePct: Float = 100f,
    val notificationsPending: Int = 0,
    val probesDeployed: Int = 0,
    val scannerShared: Boolean = false,
    val webPortalLive: Boolean = false,
    val antiCheatClean: Boolean = true,
    val playGamesSignedIn: Boolean = false,
    val crossPlayEnabled: Boolean = false,
    val wingBlips: List<WingRadarBlip> = emptyList()
)

// =============================================================================
// Section 20: Performance, Compatibility & Engineering Quality (951-1000)
// =============================================================================

/** (#951) Graphics backend selection. */
enum class GraphicsBackend(val nameAr: String, val nameEn: String) {
    OPENGL_ES_3("OpenGL ES 3.0", "OpenGL ES 3.0"),
    VULKAN("فولكان (تجريبي)", "Vulkan (experimental)"),
    OPENGL_ES_31("OpenGL ES 3.1", "OpenGL ES 3.1")
}

/** (#952) Level-of-detail tier for a mesh family. */
class LodTierState(
    val meshFamily: String,
    var tierCount: Int = 4,
    var activeTier: Int = 0,
    var distanceThreshold0: Float = 120f,
    var distanceThreshold1: Float = 900f,
    var distanceThreshold2: Float = 4_500f,
    var fullTriangles: Int = 12_000,
    var drawnTriangles: Int = 12_000,
    var switchesThisFrame: Int = 0
) {
    /** Chosen tier for a given distance: 0 = closest / most detailed. */
    fun tierFor(distance: Float): Int = when {
        distance <= distanceThreshold0 -> 0
        distance <= distanceThreshold1 -> 1
        distance <= distanceThreshold2 -> 2
        else -> 3
    }
    val triangleSavingPct: Float
        get() = if (fullTriangles <= 0) 0f else (1f - drawnTriangles.toFloat() / fullTriangles) * 100f
}

/** (#953) Culling statistics for a frame. */
class CullingStats(
    var frustumTested: Int = 0,
    var frustumCulled: Int = 0,
    var occlusionTested: Int = 0,
    var occlusionCulled: Int = 0,
    var drawnEntities: Int = 0,
    var recheckIntervalSec: Float = 0.25f,
    var lastRecheckSec: Float = 0f
) {
    val frustumCulledPct: Float
        get() = if (frustumTested <= 0) 0f else frustumCulled.toFloat() / frustumTested * 100f
    val occlusionCulledPct: Float
        get() = if (occlusionTested <= 0) 0f else occlusionCulled.toFloat() / occlusionTested * 100f
}

/** (#954) Instanced batch accounting. */
class InstanceBatchState(
    val batchId: String,
    val nameAr: String,
    val nameEn: String,
    var instances: Int = 0,
    var drawCalls: Int = 1,
    var instanced: Boolean = true,
    var maxInstances: Int = 4_096
) {
    val drawCallsSaved: Int get() = if (!instanced) 0 else (instances - 1).coerceAtLeast(0)
}

/** (#955) Texture compression format support. */
class TextureCompressionState(
    var format: String = "ASTC",
    var astcSupported: Boolean = true,
    var etc2Supported: Boolean = true,
    var etc2FallbackUsed: Boolean = false,
    var vramMbBefore: Float = 480f,
    var vramMbAfter: Float = 144f,
    var texturesPacked: Int = 0,
    var mipChains: Int = 0
) {
    val vramSavedPct: Float
        get() = if (vramMbBefore <= 0f) 0f else (1f - vramMbAfter / vramMbBefore) * 100f
}

/** (#956) Vertex pool / batching state. */
class VertexPoolState(
    var pooledBuffers: Int = 0,
    var reusedBuffers: Int = 0,
    var allocationsThisFrame: Int = 0,
    var gcEventsThisMinute: Int = 0,
    var zeroGcFrames: Int = 0,
    var totalFrames: Int = 0,
    var pooledBytesKb: Int = 8_192
) {
    val zeroGcPct: Float get() = if (totalFrames <= 0) 0f else zeroGcFrames.toFloat() / totalFrames * 100f
}

/** (#957) Async preloader stage. */
class PreloadStage(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    var progressPct: Float = 0f,
    var completed: Boolean = false,
    var durationMs: Int = 0,
    var tipAr: String = "",
    var tipEn: String = ""
)

class AsyncLoaderState(
    var active: Boolean = false,
    var currentStage: Int = 0,
    var overallPct: Float = 0f,
    var frozenFrames: Int = 0,
    var totalLoadMs: Int = 0,
    var stages: MutableList<PreloadStage> = mutableListOf(),
    var loadsCompleted: Int = 0
)

/** (#958) Background job accounting. */
class BackgroundJobState(
    var jobsQueued: Int = 0,
    var jobsCompleted: Int = 0,
    var jobsOnMainThread: Int = 0,
    var maxQueueDepth: Int = 0,
    var avgJobMs: Float = 0f,
    var dispatcherAr: String = "خيوط خلفية",
    var dispatcherEn: String = "Background pool",
    var stalledFrames: Int = 0
) {
    val mainThreadViolations: Int get() = jobsOnMainThread
}

/** (#959) Procedural planet texture cache. */
class PlanetTextureCache(
    var entries: Int = 0,
    var capacity: Int = 64,
    var hits: Int = 0,
    var misses: Int = 0,
    var evictions: Int = 0,
    var noiseEvaluationsSaved: Long = 0L,
    var cachedMb: Float = 0f
) {
    val hitRatePct: Float get() = if (hits + misses <= 0) 0f else hits.toFloat() / (hits + misses) * 100f
}

/** (#960) Detailed graphics settings. */
class GraphicsSettings(
    var quality: RenderQualityTier = RenderQualityTier.HIGH,
    var shadowsEnabled: Boolean = true,
    var shadowMapSize: Int = 2_048,
    var particlesEnabled: Boolean = true,
    var particleBudget: Int = 6_000,
    var postProcessing: Boolean = true,
    var bloomEnabled: Boolean = true,
    var motionBlurEnabled: Boolean = false,
    var skyboxDetail: Int = 2,
    var textureQuality: Int = 3,
    var anisotropicFiltering: Int = 4,
    var antiAliasingMsaa: Int = 4,
    var appliedPresets: Int = 0
)

/** (#961) Frame-rate cap and battery saver. */
class FrameRateControl(
    var targetFps: Int = 60,
    var selectedFps: Int = 60,
    var adaptiveEnabled: Boolean = true,
    var batterySaver: Boolean = false,
    var batterySaverFps: Int = 30,
    var measuredFps: Float = 60f,
    var manualOverrides: Int = 0,
    var cappedFrames: Long = 0L
) {
    val effectiveFps: Int get() = if (batterySaver) batterySaverFps else selectedFps
}

/** (#962) Live telemetry overlay values. */
class PerfTelemetry(
    var fps: Float = 60f,
    var frameTimeMs: Float = 16.6f,
    var frameTimeMinMs: Float = 16.6f,
    var frameTimeMaxMs: Float = 16.6f,
    var jankFrames: Int = 0,
    var memoryUsedMb: Float = 180f,
    var memoryTotalMb: Float = 512f,
    var drawCalls: Int = 120,
    var triangles: Int = 240_000,
    var overlayVisible: Boolean = false,
    var samples: Int = 0,
    // ---- Section 3 (#216-#223, #300): measured, never modelled ----
    /** CPU time spent building and submitting the last frame. */
    var cpuFrameMs: Float = 0f,
    /** True when the frame overran its budget with the CPU otherwise idle. */
    var gpuBound: Boolean = false,
    var bottleneck: Bottleneck = Bottleneck.BALANCED,
    /** 99th-percentile frame time over the sliding window (#221). */
    var p99Ms: Float = 0f,
    /** Longest single frame in the window — what a player actually feels. */
    var lastHitchMs: Float = 0f,
    /** (#273) Accumulated glGetError failures. */
    var glErrors: Int = 0
) {
    val memoryPct: Float get() = if (memoryTotalMb <= 0f) 0f else memoryUsedMb / memoryTotalMb * 100f
}

/** (#963) Haptic pattern definitions. */
enum class HapticPattern(val id: String, val nameAr: String, val nameEn: String, val durationMs: Int, val amplitude: Int) {
    MISSILE("missile", "إطلاق صاروخ", "Missile launch", 120, 220),
    LASER_IMPACT("laser", "ارتطام ليزر", "Laser impact", 40, 120),
    MINING("mining", "تعدين", "Mining pulse", 60, 90),
    WARP("warp", "قفزة فائقة", "Warp jump", 400, 255),
    DOCKING("docking", "رسو", "Docking clamps", 180, 140),
    ALERT("alert", "تحذير", "Alert klaxon", 90, 200)
}

class HapticsState(
    var enabled: Boolean = true,
    var intensityPct: Float = 70f,
    var supportsVibration: Boolean = true,
    var patternsFired: MutableMap<String, Int> = mutableMapOf(),
    var totalPulses: Int = 0,
    var lastPattern: String = "",
    var mutedInBatterySaver: Boolean = true,
    // ---- Section 2 (#170, #171): delivery accounting ----
    var lastAmplitude: Int = 0,
    var lastDurationMs: Int = 0,
    var deliveredPulses: Int = 0,
    var pendingPulses: Int = 0
)

/** (#964) Multiple save slots + rolling auto-save history. */
class SaveSlotInfo(
    val index: Int,
    val labelAr: String,
    val labelEn: String,
    var used: Boolean = false,
    var day: Int = 0,
    var credits: Int = 0,
    var level: Int = 1,
    var savedAtEpochSec: Long = 0L,
    var sizeKb: Int = 0,
    var screenshotSeed: Int = 0,
    /** (§8) First 12 hex chars of the payload's SHA-256, for slot integrity. */
    var checksum: String = ""
)

class AutoSaveHistoryEntry(
    val id: Int,
    val day: Int,
    val reasonAr: String,
    val reasonEn: String,
    var restored: Boolean = false,
    val sizeKb: Int = 0
)

/** (#965) External JSON backup export/import. */
class JsonBackupState(
    var lastExportName: String = "",
    var lastExportDay: Int = 0,
    var exportedCount: Int = 0,
    var importedCount: Int = 0,
    var lastImportValid: Boolean = true,
    var lastSizeKb: Int = 0,
    var checksum: String = "",
    /** (§8) Exact signed payload returned to callers for a real export. */
    var lastExportPayload: String = ""
)

/** (#966) EGL context preservation / resilience. */
class EglContextState(
    var preserveContext: Boolean = true,
    var contextLostCount: Int = 0,
    var contextRestoredCount: Int = 0,
    var lastLostReasonAr: String = "",
    var lastLostReasonEn: String = "",
    var recreatedResources: Int = 0,
    var crashesPrevented: Int = 0
)

/** (#967) Smart auto-pause triggers. */
class AutoPauseRules(
    var enabled: Boolean = true,
    var pauseOnIncomingCall: Boolean = true,
    var pauseOnBluetoothDisconnect: Boolean = true,
    var pauseOnLowBattery: Boolean = true,
    var lowBatteryThresholdPct: Int = 5,
    var paused: Boolean = false,
    var pauseCount: Int = 0,
    var lastReasonAr: String = "",
    var lastReasonEn: String = "",
    var batteryPct: Int = 100
)

/** (#968) Station/menu frame-rate throttling. */
class ThrottleProfile(
    var inStationThrottleEnabled: Boolean = true,
    var stationFps: Int = 30,
    var menuFps: Int = 24,
    var spaceFps: Int = 60,
    var thermalThrottles: Int = 0,
    var batterySavedMinutes: Int = 0
)

/** (#969) Display cutout safe insets. */
class SafeInsetState(
    var insetLeftPx: Int = 0,
    var insetTopPx: Int = 0,
    var insetRightPx: Int = 0,
    var insetBottomPx: Int = 0,
    var notchDetected: Boolean = false,
    var edgeToEdge: Boolean = true,
    var appliedInsets: Int = 0,
    var hudShifted: Boolean = false
) {
    val horizontalInsetPx: Int get() = insetLeftPx + insetRightPx
}

/** (#970) Aspect-ratio layout compatibility. */
class AspectLayout(
    val ratioLabel: String,
    val widthDp: Int,
    val heightDp: Int,
    var supported: Boolean = true,
    var hudScale: Float = 1f,
    var columns: Int = 2,
    var tested: Boolean = false,
    var foldable: Boolean = false,
    var issuesFound: Int = 0,
    var passed: Boolean = false
)

/** (#971) Localisation audit entry. */
class LocalisationAudit(
    val key: String,
    var hasArabic: Boolean = true,
    var hasEnglish: Boolean = true,
    var mixedScript: Boolean = false,
    var verified: Boolean = false,
    var noteAr: String = "",
    var noteEn: String = ""
)

/** (#972) Accessibility contrast + TalkBack hints. */
class AccessibilityState(
    var talkBackEnabled: Boolean = false,
    var hintsWritten: Int = 0,
    var contrastModeEnabled: Boolean = false,
    var minContrastRatio: Float = 4.5f,
    var minTouchTargetDp: Int = 48,
    var largeTextEnabled: Boolean = false,
    var auditedComponents: Int = 0,
    var contrastFailures: Int = 0
)

/** (#973) Save schema migration / corruption repair. */
class SaveSchemaState(
    var schemaVersion: Int = 20,
    var targetVersion: Int = 20,
    var migrationsRun: Int = 0,
    var corruptedFieldsRepaired: Int = 0,
    var lastMigrationDay: Int = 0,
    var validatorPassed: Boolean = true,
    var backupsCreated: Int = 0,
    var unknownKeysDropped: Int = 0
)

/** (#974, #975) Store packaging & signing status. */
class PackagingState(
    var bundleEnabled: Boolean = true,
    var r8FullMode: Boolean = true,
    var resourceShrinking: Boolean = true,
    var unusedResourcesRemoved: Int = 0,
    var signedRelease: Boolean = false,
    var keystoreAlias: String = "",
    var minifiedClasses: Int = 0,
    var aabSizeMb: Float = 0f,
    var apkSizeMb: Float = 0f,
    var codeObscured: Boolean = false
)

/** (#976, #977) Test suites: instrumented render tests and macrobenchmarks. */
class TestSuiteState(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val kind: String,
    var tests: Int = 0,
    var passed: Int = 0,
    var failed: Int = 0,
    var lastRunMs: Int = 0,
    var blackScreensDetected: Int = 0,
    var startupMs: Int = 0,
    var frameP95Ms: Float = 0f
) {
    val passPct: Float get() = if (tests <= 0) 0f else passed.toFloat() / tests * 100f
}

/** (#978) GLB / texture asset validation result. */
class AssetValidationRow(
    val asset: String,
    var hasLod: Boolean = true,
    var axisConventionOk: Boolean = true,
    var balancedWinding: Boolean = true,
    var textureValid: Boolean = true,
    var triangles: Int = 0,
    var notesAr: String = "",
    var notesEn: String = ""
) {
    val passed: Boolean get() = hasLod && axisConventionOk && balancedWinding && textureValid
}

/** (#979) Local crash log exporter. */
class CrashLogEntry(
    val id: Int,
    val timestampDay: Int,
    val reasonAr: String,
    val reasonEn: String,
    val stackSnippet: String,
    var exported: Boolean = false,
    var shared: Boolean = false,
    val fatal: Boolean = false
)

class CrashReportingState(
    var enabled: Boolean = false,
    var crashCount: Int = 0,
    var lastCrashDay: Int = 0,
    var logsExported: Int = 0,
    var autoPurgeDays: Int = 14,
    var totalReportsSizeKb: Int = 0
)

/** (#980) Dynamic asset load/unload accounting. */
class AssetStreamingState(
    var loadedAssets: Int = 0,
    var unloadedAssets: Int = 0,
    var memoryBudgetMb: Float = 420f,
    var currentUsageMb: Float = 120f,
    var evictionsThisMinute: Int = 0,
    var loadThresholdPct: Float = 85f,
    var streamedMb: Float = 0f,
    var unloadsTriggered: Int = 0
) {
    val usagePct: Float get() = if (memoryBudgetMb <= 0f) 0f else currentUsageMb / memoryBudgetMb * 100f
}

/** (#981) Shader precision fallback per GPU vendor. */
class ShaderCompatState(
    var vendor: String = "Mali",
    var precisionFallbackActive: Boolean = false,
    var shadersRecompiled: Int = 0,
    var highpUnsupported: Boolean = false,
    var mediumpFallbacks: Int = 0,
    var compileErrors: Int = 0,
    var vendorProfiles: MutableList<String> = mutableListOf("Mali", "Adreno", "PowerVR")
)

/** (#982) Spatial index for nearby-object queries. */
class SpatialIndexState(
    var gridCells: Int = 0,
    var objectsIndexed: Int = 0,
    var queriesThisFrame: Int = 0,
    var linearChecksAvoided: Int = 0,
    var rebuildCount: Int = 0,
    var avgQueryUs: Float = 0f,
    var octreeDepth: Int = 5,
    var cellSizeMeters: Float = 5_000f
) {
    val speedupFactor: Float
        get() = if (queriesThisFrame <= 0) 1f
        else (linearChecksAvoided.toFloat() / queriesThisFrame.coerceAtLeast(1)).coerceAtLeast(1f)
}

/** (#983) Fixed timestep physics accumulator. */
class FixedTimestepState(
    var fixedHz: Int = 60,
    var accumulatorSec: Float = 0f,
    var stepsLastFrame: Int = 0,
    var maxStepsPerFrame: Int = 5,
    var interpolationAlpha: Float = 0f,
    var droppedSteps: Int = 0,
    var totalSteps: Long = 0L,
    var jitterFrames: Int = 0
) {
    val stepSec: Float get() = 1f / fixedHz.coerceAtLeast(1)
}

/** (#984) Quaternion drift control. */
class QuaternionHygiene(
    var maxDriftObserved: Float = 0f,
    var renormalisations: Long = 0L,
    var driftCorrections: Int = 0,
    var lastLengthError: Float = 0f,
    var slerpCorrections: Int = 0,
    var driftTolerance: Float = 0.0001f
)

/** (#985) StrictMode / main-thread I/O guard. */
class StrictModeState(
    var enabled: Boolean = true,
    var diskReadsOnMain: Int = 0,
    var diskWritesOnMain: Int = 0,
    var violationsBlocked: Int = 0,
    var ioOffloadedToBackground: Int = 0,
    var lastViolationAr: String = "",
    var lastViolationEn: String = ""
)

/** (#986, #995) Play Asset Delivery / modular content packs. */
class AssetPackState(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val sizeMb: Float,
    var installed: Boolean = false,
    var downloadable: Boolean = true,
    var updated: Boolean = false,
    var downloadPct: Float = 0f,
    var version: Int = 1
)

/** (#987) Memory leak audit counters. */
class LeakAuditState(
    var auditedObjects: Long = 0L,
    var leakedObjects: Int = 0,
    var closedAudioHandles: Int = 0,
    var closedGlBuffers: Int = 0,
    var openHandles: Int = 0,
    var sessionTokenRefreshes: Int = 0,
    var leaksFixed: Int = 0,
    var nativeHeapMb: Float = 60f
)

/** (#988) Gyro drift calibration + sensor fusion. */
class GyroCalibrationState(
    var calibrated: Boolean = false,
    var driftDegPerSec: Float = 0f,
    var biasX: Float = 0f,
    var biasY: Float = 0f,
    var biasZ: Float = 0f,
    var fusionFilter: String = "Madgwick",
    var calibrationSamples: Int = 0,
    var stabilityPct: Float = 100f,
    var corrections: Int = 0,
    // ---- Section 2 (#183-#187): real sensor wiring ----
    /** False on a device without a gyroscope; the HUD must not offer gyro flight. */
    var sensorPresent: Boolean = true,
    var gyroEnabled: Boolean = false,
    var driftSamples: Int = 0,
    var fusedSamples: Int = 0,
    var autoRecalibrations: Int = 0,
    var driftToleranceDegPerSec: Float = 1.2f,
    var lastRecalibrationSec: Float = 0f
)

/** (#989) Multi-touch gesture map. */
class MultiTouchConfig(
    var maxPointers: Int = 0, // Unknown: no hardware-capacity measurement.
    var supportedPointers: Int = 0, // Unknown, not inferred from configured slots.
    var aimFingerIndex: Int = 0,
    var fireFingerIndex: Int = 1,
    var boostFingerIndex: Int = 2,
    var steerFingerIndex: Int = 3,
    var conflictDetected: Boolean = false,
    var gesturesRegistered: Int = 0,
    var droppedPointerEvents: Int = 0
)

/** (#990) Documentation coverage tracking. */
class KdocCoverageState(
    var publicSymbols: Int = 0,
    var documentedSymbols: Int = 0,
    var architectureSections: Int = 0,
    var lastGeneratedDay: Int = 0,
    var guideFiles: Int = 0
) {
    val coveragePct: Float
        get() = if (publicSymbols <= 0) 0f else documentedSymbols.toFloat() / publicSymbols * 100f
}

/** (#991) Emergency restore point. */
class RestorePoint(
    val id: Int,
    val labelAr: String,
    val labelEn: String,
    val day: Int,
    val credits: Int,
    val hullPct: Float,
    val reasonAr: String,
    val reasonEn: String,
    var used: Boolean = false
)

/** (#992) Low-RAM automatic effects downgrade. */
class LowMemoryGuard(
    var deviceRamGb: Float = 4f,
    var thresholdGb: Float = 3f,
    var autoDowngrade: Boolean = true,
    var downgradeActive: Boolean = false,
    var effectsDisabled: Int = 0,
    var lastCheckSec: Float = 0f,
    var restoredQuality: Boolean = false,
    /** (#179) Incremented every time onTrimMemory forced a downgrade. */
    var shedCount: Int = 0
)

/** (#993) Pre-baked thumbnail registry. */
class ThumbnailCache(
    var registered: Int = 0,
    var hitCount: Int = 0,
    var generatedAtRuntime: Int = 0,
    var bakedOnBuild: Boolean = true,
    var generationMs: Int = 0,
    var categories: MutableList<String> = mutableListOf("SHIPS", "PLANETS", "STATIONS", "RELICS")
)

/** (#994) Debug console / sandbox spawner. */
class DebugConsoleState(
    var enabled: Boolean = false,
    var commandsRun: Int = 0,
    var spawnedEntities: Int = 0,
    var lastCommand: String = "",
    var history: MutableList<String> = mutableListOf(),
    var godModeAvailable: Boolean = true
)

/** (#996) Floating origin shift for extreme distances. */
class FloatingOriginState(
    var shiftsPerformed: Int = 0,
    var maxDistanceBeforeShift: Double = 1_000_000.0,
    var lastShiftDistance: Double = 0.0,
    var cameraJitterPx: Float = 0f,
    var precisionErrors: Int = 0,
    var relativeOffsetsApplied: Int = 0
)

/** (#997) RTL layout audit for landscape rotation. */
class RtlLayoutAudit(
    var layoutsChecked: Int = 0,
    var rtlMirrored: Int = 0,
    var landscapeRotationChecks: Int = 0,
    var misaligned: Int = 0,
    var textDirection: String = "RTL",
    var fixesApplied: Int = 0
)

/** (#998) Thermal API monitoring. */
class ThermalMonitor(
    var statusLevel: Int = 0,
    var statusNameAr: String = "طبيعي",
    var statusNameEn: String = "Nominal",
    var temperatureC: Float = 38f,
    var headroomC: Float = 12f,
    var densityReducedPct: Float = 0f,
    var throttlesApplied: Int = 0,
    var samples: Int = 0
)

/** (#999) Automated stress test runner. */
class StressTestState(
    var running: Boolean = false,
    var simulatedHours: Float = 0f,
    var targetHours: Float = 10f,
    var framesSimulated: Long = 0L,
    // Negative metrics mean unmeasured; no soak runner is configured.
    var numericDrift: Double = -1.0,
    var memoryGrowthMb: Float = -1f,
    var resourceLeaks: Int = -1,
    var completedRuns: Int = 0,
    var passed: Boolean = false
)

/** (#1000) All-in-one settings hub: backup, diagnostics, updates, roadmap. */
class SettingsHubState(
    var backupEnabled: Boolean = true,
    var lastBackupDay: Int = 0,
    var diagnosticsRuns: Int = 0,
    var diagnosticsHealthy: Boolean = true,
    var appVersion: String = "1.0.0",
    var latestVersion: String = "1.0.0",
    var updateAvailable: Boolean = false,
    var updateCheckedDay: Int = 0,
    var updateChannel: String = "STABLE",
    var roadmapItems: Int = 0,
    var roadmapCompleted: Int = 0,
    var roadmapVotes: Int = 0
)

/** Section 20 HUD group: performance, thermal and build telemetry. */
data class PerformanceHudSnapshot(
    // ---- Section 2 (#104, #111, #136, #137, #175) physics & device readouts ----
    val gForce: Float = 0f,
    val gForceBand: Int = 0,
    val radiationDosePct: Float = 0f,
    val fsdCooldownRemaining: Float = 0f,
    val lastImpactSpeedMps: Double = 0.0,
    val batteryPct: Int = 100,
    val batteryCharging: Boolean = false,
    val fps: Float = 60f,
    val frameTimeMs: Float = 16.6f,
    val frameTimeMaxMs: Float = 16.6f,
    val jankFrames: Int = 0,
    val targetFps: Int = 60,
    val effectiveFps: Int = 60,
    val batterySaver: Boolean = false,
    val backend: GraphicsBackend = GraphicsBackend.OPENGL_ES_3,
    val qualityLabel: String? = null,
    val drawCalls: Int = 0,
    val triangles: Int = 0,
    val instancesBatched: Int = 0,
    val drawCallsSaved: Int = 0,
    val frustumCulledPct: Float = 0f,
    val occlusionCulledPct: Float = 0f,
    val lodActiveTier: Int = 0,
    val lodTriangleSavingPct: Float = 0f,
    val vramUsedMb: Float = 0f,
    val vramSavedPct: Float = 0f,
    val textureFormat: String = "ASTC",
    val memoryUsedMb: Float = 0f,
    val memoryPct: Float = 0f,
    val zeroGcPct: Float = 0f,
    val telemetryOverlay: Boolean = false,
    val thermalLevel: Int = 0,
    val thermalLabel: String? = null,
    val thermalDensityPct: Float = 0f,
    val loadingActive: Boolean = false,
    val loadingPct: Float = 0f,
    val loadingTip: String? = null,
    val autoPaused: Boolean = false,
    val autoPauseReason: String? = null,
    val safeInsetPx: Int = 0,
    val notch: Boolean = false,
    val foldableLayout: Boolean = false,
    val lowRamDowngrade: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val restorePointsAvailable: Int = 0,
    val saveSlotsUsed: Int = 0,
    val cloudBackupReady: Boolean = false,
    val crashesLogged: Int = 0,
    val strictModeViolations: Int = 0,
    val assetPacksInstalled: Int = 0,
    val probeCount: Int = 0,
    val physicsSteps: Int = 0,
    val gyroCalibrated: Boolean = false,
    val debugConsole: Boolean = false,
    val updateAvailable: Boolean = false,
    val buildHealthy: Boolean = true
)

/** (#231, #232) One palette for the whole HUD instead of 591 hard-coded colours. */
enum class UiTheme(
    val nameAr: String,
    val nameEn: String,
    val hudPrimary: Int,
    val hudSecondary: Int,
    val hudWarning: Int,
    val hudBackground: Int
) {
    DARK("داكن", "Dark", 0xFF22D3EE.toInt(), 0xFF94A3B8.toInt(), 0xFFFACC15.toInt(), 0xB30F172A.toInt()),
    NIGHT("ليلي", "Night", 0xFF7DD3FC.toInt(), 0xFF64748B.toInt(), 0xFFFDE68A.toInt(), 0xCC020617.toInt()),
    HIGH_CONTRAST(
        "تباين عالٍ", "High contrast",
        0xFF67E8F9.toInt(), 0xFFE2E8F0.toInt(), 0xFFFDE047.toInt(), 0xF2000000.toInt()
    )
}

/** (§4, #392, #393) One failed contract, with its reputation cost. */
data class FailedMissionRecord(
    val missionId: String,
    val reasonAr: String,
    val reasonEn: String,
    val day: Int,
    val reputationDelta: Int
)

/** (§4, #363) One audited transaction: amount in credits, signed, with its note. */
data class TradeLedgerEntry(
    val day: Int,
    val dayTick: Int,
    val amount: Long,
    val resourceId: String,
    val noteAr: String,
    val noteEn: String
)

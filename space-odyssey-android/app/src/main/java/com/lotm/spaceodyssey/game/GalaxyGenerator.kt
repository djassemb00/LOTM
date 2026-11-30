package com.lotm.spaceodyssey.game

import com.lotm.spaceodyssey.engine.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object GalaxyGenerator {

    fun generateGalaxy(seed: Long = 2026L): List<StarSystem> {
        val rng = Random(seed)
        val systems = ArrayList<StarSystem>(5)

        // 0: Solis Prime
        systems.add(
            buildSystem(
                index = 0,
                id = "solis",
                nameAr = "سوليس برايم",
                nameEn = "Solis Prime",
                descAr = "النظام المركزي الآمن وموطن قلعة ألفا",
                descEn = "Central hub system and home of Citadel Alpha",
                danger = 1,
                mapX = 0.20f, mapY = 0.55f,
                starCore = Vec3(1.0f, 0.96f, 0.72f),
                starEdge = Vec3(1.0f, 0.52f, 0.12f),
                sunLight = Vec3(1.0f, 0.96f, 0.88f),
                sunRadius = 460f,
                nebulaA = Vec3(0.05f, 0.16f, 0.42f),
                nebulaB = Vec3(0.12f, 0.45f, 0.65f),
                planets = mutableListOf(
                    Planet(
                        "solis_cinder", "صخرة الرماد", "Pyra I",
                        "كوكب بركاني قريب من النجم غني بالتيتانيوم",
                        "Scorched inner volcanic world rich in titanium",
                        PlanetType.VOLCANIC, 11f, 1150f, 0.012f, 2.3f, 115f,
                        Vec3(0.18f, 0.09f, 0.08f), Vec3(1.0f, 0.38f, 0.08f), Vec3(1.0f, 0.35f, 0.12f),
                        anomalyResource = ResourceType.TITANIUM
                    ),
                    Planet(
                        "solis_terra", "تيرا نوفا", "Terra Nova",
                        "كوكب حيوي بأمواج زرقاء وغلاف جوي داعم للحياة",
                        "Thriving ocean-continent planet with breathable atmosphere",
                        PlanetType.TERRAN, 42f, 1950f, 0.006f, 1.57f, 185f,
                        Vec3(0.10f, 0.34f, 0.72f), Vec3(0.20f, 0.58f, 0.28f), Vec3(0.32f, 0.72f, 1.0f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS
                    ),
                    Planet(
                        "solis_aurelia", "أوريليا العملاق", "Aurelia Major",
                        "عملاق غازي ذهبي محاط بحلقات جليدية مبهرة",
                        "Golden gas giant encircled by shimmering ice rings",
                        PlanetType.GAS_GIANT, 89f, 3450f, 0.003f, 0.45f, 275f,
                        Vec3(0.86f, 0.64f, 0.34f), Vec3(0.55f, 0.32f, 0.18f), Vec3(0.95f, 0.75f, 0.45f),
                        hasRings = true, ringColor = Vec3(0.92f, 0.82f, 0.64f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL
                    )
                ),
                stationSpec = StationSpec("st_citadel", "محطة قلعة ألفا", "Citadel Alpha", Vec3(240f, 55f, 1620f)),
                gateSpecs = listOf(
                    GateSpec("gate_sol_vega", "بوابة حدود فيغا", "Gate -> Vega Frontier", Vec3(-1400f, 120f, 2400f), 1, Vec3(0.2f, 0.85f, 1.0f)),
                    GateSpec("gate_sol_aether", "بوابة نواة الأثير", "Gate -> Aether Core", Vec3(1850f, -90f, 2900f), 4, Vec3(1.0f, 0.78f, 0.25f))
                ),
                asteroidCount = 48,
                beltRadius = 2650f,
                orePool = listOf(ResourceType.IRON, ResourceType.IRON, ResourceType.TITANIUM),
                pirateCount = 3,
                hasBoss = false,
                rng = rng
            )
        )

        // 1: Vega Frontier
        systems.add(
            buildSystem(
                index = 1,
                id = "vega",
                nameAr = "حدود فيغا",
                nameEn = "Vega Frontier",
                descAr = "قطاع تعدين حدودي غني بالمعادن وتنشط فيه دوريات القراصنة",
                descEn = "Mineral-rich mining frontier patrolled by pirate raiders",
                danger = 2,
                mapX = 0.36f, mapY = 0.24f,
                starCore = Vec3(0.85f, 0.95f, 1.0f),
                starEdge = Vec3(0.30f, 0.62f, 1.0f),
                sunLight = Vec3(0.86f, 0.93f, 1.0f),
                sunRadius = 420f,
                nebulaA = Vec3(0.04f, 0.24f, 0.38f),
                nebulaB = Vec3(0.15f, 0.68f, 0.78f),
                planets = mutableListOf(
                    Planet(
                        "vega_ignis", "إغنيس الملتهب", "Ignis Prime",
                        "قشرة بركانية متشققة وأنهار من الصهارة",
                        "Fractured basalt crust glowing with rivers of magma",
                        PlanetType.VOLCANIC, 19f, 1450f, 0.008f, 0.9f, 160f,
                        Vec3(0.14f, 0.08f, 0.09f), Vec3(1.0f, 0.32f, 0.05f), Vec3(1.0f, 0.42f, 0.14f),
                        anomalyResource = ResourceType.FUSION_CELLS
                    ),
                    Planet(
                        "vega_cryos", "كرايوس الجليدي", "Cryos IV",
                        "عالم متجمد مليء بالبلورات السماوية",
                        "Crystalline frozen planet containing rare plasma veins",
                        PlanetType.ICE, 53f, 2550f, 0.005f, 2.7f, 195f,
                        Vec3(0.68f, 0.88f, 0.98f), Vec3(0.25f, 0.56f, 0.82f), Vec3(0.45f, 0.90f, 1.0f),
                        hasRings = true, ringColor = Vec3(0.62f, 0.88f, 1.0f),
                        anomalyResource = ResourceType.PLASMA_CRYSTAL
                    ),
                    Planet(
                        "vega_verdant", "فيردانت الحدودي", "Verdant Outpost",
                        "كوكب خصب على حافة حزام الكويكبات",
                        "Frontier terrestrial colony world near the mining belt",
                        PlanetType.TERRAN, 71f, 3850f, 0.003f, 4.4f, 170f,
                        Vec3(0.12f, 0.42f, 0.66f), Vec3(0.26f, 0.65f, 0.38f), Vec3(0.36f, 0.82f, 0.95f),
                        anomalyResource = ResourceType.MED_SUPPLIES
                    )
                ),
                stationSpec = StationSpec("st_vega", "قاعدة تعدين فيغا", "Vega Mining Outpost", Vec3(-420f, 70f, 1920f)),
                gateSpecs = listOf(
                    GateSpec("gate_vega_sol", "بوابة سوليس برايم", "Gate -> Solis Prime", Vec3(-1250f, -60f, 1650f), 0, Vec3(1.0f, 0.78f, 0.3f)),
                    GateSpec("gate_vega_neb", "بوابة سديم X-9", "Gate -> Nebula X-9", Vec3(1850f, 140f, 2850f), 2, Vec3(0.75f, 0.35f, 1.0f))
                ),
                asteroidCount = 60,
                beltRadius = 3100f,
                orePool = listOf(ResourceType.IRON, ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL),
                pirateCount = 5,
                hasBoss = false,
                rng = rng
            )
        )

        // 2: Nebula X-9
        systems.add(
            buildSystem(
                index = 2,
                id = "nebula",
                nameAr = "سديم X-9",
                nameEn = "Nebula X-9",
                descAr = "سديم غامض يحتضن أطلال حضارة قديمة وبلورات الطاقة",
                descEn = "Mysterious purple nebula hiding ancient ruins and plasma shards",
                danger = 3,
                mapX = 0.62f, mapY = 0.28f,
                starCore = Vec3(0.95f, 0.78f, 1.0f),
                starEdge = Vec3(0.68f, 0.22f, 1.0f),
                sunLight = Vec3(0.92f, 0.84f, 1.0f),
                sunRadius = 390f,
                nebulaA = Vec3(0.26f, 0.06f, 0.44f),
                nebulaB = Vec3(0.08f, 0.62f, 0.74f),
                planets = mutableListOf(
                    Planet(
                        "neb_xenos", "أطلال زينوس", "Xenos Ringworld",
                        "كوكب أثري تغطيه شبكات طاقة مضيئة لحضارة منقرضة",
                        "Ancient alien world etched with glowing orbital circuits",
                        PlanetType.RUINS, 108f, 1800f, 0.006f, 1.2f, 195f,
                        Vec3(0.45f, 0.34f, 0.28f), Vec3(0.26f, 0.22f, 0.32f), Vec3(0.32f, 0.92f, 1.0f),
                        hasRings = true, ringColor = Vec3(0.55f, 0.42f, 1.0f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    ),
                    Planet(
                        "neb_glacier", "صدى الجليد", "Echo Glacier",
                        "قمر جليدي متصدع يسبح في سحب السديم",
                        "Drifting frozen world bathed in violet pulsar light",
                        PlanetType.ICE, 134f, 3250f, 0.004f, 3.6f, 175f,
                        Vec3(0.58f, 0.72f, 0.95f), Vec3(0.32f, 0.24f, 0.62f), Vec3(0.70f, 0.45f, 1.0f),
                        anomalyResource = ResourceType.DARK_MATTER
                    )
                ),
                stationSpec = StationSpec("st_nexus", "مركز أبحاث الأعماق", "Deep Space Nexus", Vec3(380f, -50f, 1700f)),
                gateSpecs = listOf(
                    GateSpec("gate_neb_vega", "بوابة حدود فيغا", "Gate -> Vega Frontier", Vec3(-1500f, 90f, 1900f), 1, Vec3(0.25f, 0.85f, 1.0f)),
                    GateSpec("gate_neb_crim", "بوابة الفراغ القرمزي", "Gate -> Crimson Void", Vec3(2100f, -110f, 2900f), 3, Vec3(1.0f, 0.25f, 0.28f))
                ),
                asteroidCount = 65,
                beltRadius = 2500f,
                orePool = listOf(ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER),
                pirateCount = 6,
                hasBoss = false,
                rng = rng
            )
        )

        // 3: Crimson Void
        systems.add(
            buildSystem(
                index = 3,
                id = "crimson",
                nameAr = "الفراغ القرمزي",
                nameEn = "Crimson Void",
                descAr = "قطاع خطير يحكمه أسطول المدمرة القرمزية وغني بالمادة المظلمة",
                descEn = "Lawless red-giant sector ruled by pirates, rich in Dark Matter",
                danger = 5,
                mapX = 0.82f, mapY = 0.56f,
                starCore = Vec3(1.0f, 0.62f, 0.35f),
                starEdge = Vec3(0.95f, 0.12f, 0.08f),
                sunLight = Vec3(1.0f, 0.72f, 0.60f),
                sunRadius = 560f,
                nebulaA = Vec3(0.38f, 0.04f, 0.08f),
                nebulaB = Vec3(0.72f, 0.18f, 0.12f),
                planets = mutableListOf(
                    Planet(
                        "crim_hades", "نواة هاديس", "Hades Core",
                        "عالم منصهر تتفجر منه البراكين العملاقة",
                        "Molten super-volcanic planet torn by tidal forces",
                        PlanetType.VOLCANIC, 203f, 2100f, 0.007f, 1.7f, 210f,
                        Vec3(0.12f, 0.05f, 0.06f), Vec3(1.0f, 0.20f, 0.06f), Vec3(1.0f, 0.26f, 0.16f),
                        anomalyResource = ResourceType.DARK_MATTER
                    ),
                    Planet(
                        "crim_obsidian", "قمر الأوبسيديان", "Obsidian Bastion",
                        "حصن قديم مهجور يخفي كنوز القراصنة",
                        "Abandoned fortress world hiding syndicate relics",
                        PlanetType.RUINS, 241f, 3600f, 0.003f, 4.9f, 185f,
                        Vec3(0.24f, 0.20f, 0.24f), Vec3(0.45f, 0.18f, 0.18f), Vec3(1.0f, 0.32f, 0.35f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    )
                ),
                stationSpec = StationSpec("st_corsair", "ميناء القراصنة الحر", "Freeport Corsair", Vec3(-620f, 85f, 1850f)),
                gateSpecs = listOf(
                    GateSpec("gate_crim_neb", "بوابة سديم X-9", "Gate -> Nebula X-9", Vec3(-1800f, 80f, 2200f), 2, Vec3(0.75f, 0.35f, 1.0f)),
                    GateSpec("gate_crim_aeth", "بوابة نواة الأثير", "Gate -> Aether Core", Vec3(1450f, -80f, 3200f), 4, Vec3(1.0f, 0.80f, 0.25f))
                ),
                asteroidCount = 70,
                beltRadius = 2900f,
                orePool = listOf(ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER, ResourceType.DARK_MATTER),
                pirateCount = 6,
                hasBoss = true,
                bossNameAr = "المدمرة القرمزية",
                bossNameEn = "Crimson Dreadnought",
                rng = rng
            )
        )

        // 4: Aether Core
        systems.add(
            buildSystem(
                index = 4,
                id = "aether",
                nameAr = "نواة الأثير",
                nameEn = "Aether Core",
                descAr = "قلب المجرة الذهبي وموطن التكنولوجيا المتقدمة وترسانة الأثير",
                descEn = "Radiant galactic core housing elite shipyards and Dyson megastructures",
                danger = 4,
                mapX = 0.52f, mapY = 0.78f,
                starCore = Vec3(1.0f, 0.98f, 0.85f),
                starEdge = Vec3(0.96f, 0.75f, 0.22f),
                sunLight = Vec3(1.0f, 0.95f, 0.82f),
                sunRadius = 500f,
                nebulaA = Vec3(0.24f, 0.16f, 0.04f),
                nebulaB = Vec3(0.16f, 0.62f, 0.75f),
                planets = mutableListOf(
                    Planet(
                        "aeth_elysium", "إليزيوم", "Elysium Prime",
                        "جنة مدارية بمحيطات زمردية ومدن مضيئة",
                        "Golden-era paradise planet with glowing mega-cities",
                        PlanetType.TERRAN, 311f, 2000f, 0.005f, 1.4f, 205f,
                        Vec3(0.08f, 0.45f, 0.68f), Vec3(0.24f, 0.72f, 0.42f), Vec3(0.45f, 0.95f, 0.92f),
                        anomalyResource = ResourceType.QUANTUM_CHIPS
                    ),
                    Planet(
                        "aeth_sanctum", "سانكتوم دايسون", "Sanctum Dyson",
                        "عالم هندسي قديم محاط بحلقات طاقة ذهبية عملاقة",
                        "Ancient engineered world ringed by golden energy halos",
                        PlanetType.RUINS, 355f, 3400f, 0.004f, 3.9f, 240f,
                        Vec3(0.62f, 0.48f, 0.25f), Vec3(0.28f, 0.24f, 0.30f), Vec3(1.0f, 0.84f, 0.30f),
                        hasRings = true, ringColor = Vec3(1.0f, 0.86f, 0.38f),
                        anomalyResource = ResourceType.ALIEN_RELICS
                    )
                ),
                stationSpec = StationSpec("st_aether", "ترسانة الأثير العظمى", "Aether Grand Shipyard", Vec3(310f, 95f, 1650f)),
                gateSpecs = listOf(
                    GateSpec("gate_aeth_sol", "بوابة سوليس برايم", "Gate -> Solis Prime", Vec3(-1400f, 50f, 2100f), 0, Vec3(0.3f, 0.85f, 1.0f)),
                    GateSpec("gate_aeth_crim", "بوابة الفراغ القرمزي", "Gate -> Crimson Void", Vec3(1900f, -75f, 2700f), 3, Vec3(1.0f, 0.28f, 0.25f))
                ),
                asteroidCount = 55,
                beltRadius = 2750f,
                orePool = listOf(ResourceType.TITANIUM, ResourceType.PLASMA_CRYSTAL, ResourceType.DARK_MATTER),
                pirateCount = 4,
                hasBoss = true,
                bossNameAr = "الحارس الأثيري الشارد",
                bossNameEn = "Rogue Aether Guardian",
                rng = rng
            )
        )

        // Update initial planet positions
        for (sys in systems) {
            for (p in sys.planets) {
                p.pos = Vec3(
                    cos(p.orbitAngle) * p.orbitRadius,
                    0f,
                    sin(p.orbitAngle) * p.orbitRadius
                )
            }
        }
        return systems
    }

    private data class StationSpec(val id: String, val nameAr: String, val nameEn: String, val pos: Vec3)
    private data class GateSpec(val id: String, val nameAr: String, val nameEn: String, val pos: Vec3, val target: Int, val color: Vec3)

    private fun buildSystem(
        index: Int,
        id: String,
        nameAr: String,
        nameEn: String,
        descAr: String,
        descEn: String,
        danger: Int,
        mapX: Float,
        mapY: Float,
        starCore: Vec3,
        starEdge: Vec3,
        sunLight: Vec3,
        sunRadius: Float,
        nebulaA: Vec3,
        nebulaB: Vec3,
        planets: MutableList<Planet>,
        stationSpec: StationSpec,
        gateSpecs: List<GateSpec>,
        asteroidCount: Int,
        beltRadius: Float,
        orePool: List<ResourceType>,
        pirateCount: Int,
        hasBoss: Boolean,
        bossNameAr: String = "المدمرة",
        bossNameEn: String = "Dreadnought",
        rng: Random
    ): StarSystem {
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
            id = stationSpec.id,
            nameAr = stationSpec.nameAr,
            nameEn = stationSpec.nameEn,
            pos = stationSpec.pos,
            marketMultipliers = market
        )

        val gates = gateSpecs.map {
            WarpGate(it.id, it.nameAr, it.nameEn, it.pos, it.target, it.color)
        }.toMutableList()

        val asteroids = ArrayList<Asteroid>(asteroidCount)
        for (i in 0 until asteroidCount) {
            val angle = (i.toFloat() / asteroidCount) * (2f * PI.toFloat()) + rng.nextFloat() * 0.25f
            val dist = beltRadius + (rng.nextFloat() - 0.5f) * 850f
            val yOff = (rng.nextFloat() - 0.5f) * 380f
            val pos = Vec3(cos(angle) * dist, yOff, sin(angle) * dist)
            val rad = 16f + rng.nextFloat() * 28f
            val ore = orePool[rng.nextInt(orePool.size)]
            val hp = 45f + rad * 1.5f + danger * 14f
            val axis = Vec3(rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f).normalized()
            asteroids.add(
                Asteroid(
                    id = "${id}_ast_$i",
                    pos = pos,
                    radius = rad,
                    variant = i % 3,
                    oreType = ore,
                    hp = hp,
                    maxHp = hp,
                    rotAxis = axis,
                    rotSpeed = 0.25f + rng.nextFloat() * 0.55f
                )
            )
        }

        val enemies = ArrayList<EnemyShip>()
        for (i in 0 until pirateCount) {
            val a = rng.nextFloat() * (2f * PI.toFloat())
            val d = 1400f + rng.nextFloat() * 2200f
            val anchor = Vec3(cos(a) * d, (rng.nextFloat() - 0.5f) * 420f, sin(a) * d)
            val maxHp = 75f + danger * 35f
            val maxSh = 45f + danger * 28f
            enemies.add(
                EnemyShip(
                    id = "${id}_pirate_$i",
                    nameAr = "قرصان فضائي #${i + 1}",
                    nameEn = "Space Raider #${i + 1}",
                    pos = anchor,
                    hp = maxHp,
                    maxHp = maxHp,
                    shield = maxSh,
                    maxShield = maxSh,
                    scale = 1.65f,
                    isBoss = false,
                    bountyCredits = 220 + danger * 110,
                    homeAnchor = anchor,
                    patrolAngle = rng.nextFloat() * 6.28f
                )
            )
        }

        if (hasBoss) {
            val bossPos = Vec3(0f, 180f, 3250f)
            val hp = 520f + danger * 95f
            val sh = 320f + danger * 75f
            enemies.add(
                EnemyShip(
                    id = "${id}_boss",
                    nameAr = bossNameAr,
                    nameEn = bossNameEn,
                    pos = bossPos,
                    hp = hp,
                    maxHp = hp,
                    shield = sh,
                    maxShield = sh,
                    scale = 4.2f,
                    isBoss = true,
                    bountyCredits = 1800 + danger * 400,
                    homeAnchor = bossPos
                )
            )
        }

        return StarSystem(
            index = index,
            id = id,
            nameAr = nameAr,
            nameEn = nameEn,
            descAr = descAr,
            descEn = descEn,
            dangerLevel = danger,
            mapX = mapX,
            mapY = mapY,
            starCoreColor = starCore,
            starEdgeColor = starEdge,
            sunLightColor = sunLight,
            sunRadius = sunRadius,
            nebulaA = nebulaA,
            nebulaB = nebulaB,
            planets = planets,
            stations = mutableListOf(station),
            warpGates = gates,
            asteroids = asteroids,
            enemies = enemies
        )
    }

    fun defaultMissions(): MutableList<Mission> = mutableListOf(
        Mission(
            id = "m_first_scan",
            type = MissionType.SCAN_PLANET,
            titleAr = "مسح كوكب تيرا نوفا",
            titleEn = "Scan Planet Terra Nova",
            descAr = "اقترب من أي كوكب واستخدم زر التعدين/المسح لجمع بيانات المدار",
            descEn = "Approach any planet and hold MINE/SCAN to scan its orbital anomalies",
            targetSystemIndex = 0,
            targetCount = 1,
            rewardCredits = 650,
            rewardXp = 120,
            accepted = true
        ),
        Mission(
            id = "m_mine_asteroids",
            type = MissionType.MINE,
            titleAr = "تعدين حزام الكويكبات",
            titleEn = "Mine Asteroid Belt",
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
            descAr = "دمّر 3 سفن قراصنة في أي نظام نجمي",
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
            descAr = "اقفز إلى سديم X-9 وقم بمسح كوكبين جديدين",
            descEn = "Warp to Nebula X-9 and scan 2 new planets",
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
            descAr = "واجه قراصنة الفراغ القرمزي وأسقط 5 سفن معادية",
            descEn = "Enter Crimson Void and defeat 5 hostile pirate ships",
            targetSystemIndex = 3,
            targetCount = 5,
            rewardCredits = 4500,
            rewardXp = 850,
            accepted = false
        )
    )
}

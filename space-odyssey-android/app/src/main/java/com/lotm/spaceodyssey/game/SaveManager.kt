package com.lotm.spaceodyssey.game

import android.content.Context
import com.lotm.spaceodyssey.engine.Vec3d
import org.json.JSONArray
import org.json.JSONObject

data class LoadedSettings(
    val language: Language = Language.AR,
    val gyroEnabled: Boolean = false,
    val flightAssist: Boolean = true,
    val muted: Boolean = false
)

object SaveManager {

    private const val PREF_NAME = "space_odyssey_save_v2"
    private const val KEY_JSON = "game_state_json"

    fun serializeState(
        player: PlayerState,
        missions: List<Mission>,
        storySystems: List<StarSystem>,
        activeSystem: StarSystem,
        wingman: WingmanDrone,
        settings: LoadedSettings
    ): String {
        val root = JSONObject()
        root.put("lang", settings.language.name)
        root.put("gyro", settings.gyroEnabled)
        root.put("assist", settings.flightAssist)
        root.put("muted", settings.muted)

        root.put("sysIndex", player.currentSystemIndex)
        root.put("sysSeed", player.currentSystemSeed)
        root.put("gx", player.galPosLy.x)
        root.put("gy", player.galPosLy.y)
        root.put("gz", player.galPosLy.z)

        root.put("px", player.pos.x)
        root.put("py", player.pos.y)
        root.put("pz", player.pos.z)

        root.put("hullType", player.hullType.id)
        root.put("hull", player.hull.toDouble())
        root.put("shield", player.shield.toDouble())
        root.put("fuel", player.fuel.toDouble())
        root.put("credits", player.credits)
        root.put("xp", player.xp)
        root.put("level", player.level)
        root.put("missiles", player.missiles)
        root.put("powerFocus", player.powerFocus.name)

        // Wingman & Codex
        root.put("wingmanOwned", wingman.owned)
        root.put("wingmanLevel", wingman.level)
        root.put("totalLy", player.totalLyTraveled)
        root.put("scannedCount", player.planetsScannedCount)
        root.put("enemiesDefeated", player.enemiesDefeatedCount)
        root.put("signalsRescued", player.signalsRescuedCount)
        root.put("cometsHarvested", player.cometsHarvestedCount)
        root.put("wormholesTraversed", player.wormholesTraversedCount)
        root.put("solarBroken", player.solarPanelsBroken)
        root.put("beaconsPlaced", player.beaconsPlacedCount)
        root.put("outpostsBuilt", player.outpostsBuiltCount)
        root.put("exobiologySamples", player.exobiologySamplesCount)
        root.put("canyonRacesWon", player.canyonRacesWonCount)
        root.put("fsdSupercharge", player.fsdSupercharge.toDouble())
        root.put("heatSinks", player.heatSinkCharges)

        // Section 6: Ship Subsystems & Engineering Persistence
        root.put("paintJob", player.paintJob.id)
        root.put("thrusterColor", player.thrusterColor.id)
        root.put("shieldClass", player.shieldClass.id)
        root.put("armorComposite", player.armorComposite.id)
        root.put("weaponMountMode", player.weaponMountMode.id)
        root.put("fleetCarrierOwned", player.fleetCarrierOwned)
        root.put("shieldBoosters", player.shieldBoostersCount)
        root.put("extraFuelTanks", player.extraFuelTanksCount)
        root.put("fsdEngLevel", player.fsdEngLevel)
        root.put("empHardening", player.empHardeningLevel)
        root.put("fuelScoopFilter", player.fuelScoopFilterOwned)
        root.put("coldThrusters", player.coldThrustersOwned)
        root.put("shipInsurance", player.shipInsurancePaid)
        root.put("escapePods", player.escapePodCount)
        root.put("headlightsOn", player.headlightsOn)
        root.put("chaffCharges", player.chaffCharges)
        root.put("flareCharges", player.flareCharges)
        root.put("scbCharges", player.scbCharges)
        root.put("afmuCharges", player.afmuCharges)

        // Section 7: Combat Weapons, Ordnance, Wingman Squad & Bounty
        root.put("equippedWeapon", player.equippedWeapon.id)
        root.put("equippedOrdnance", player.equippedOrdnance.id)
        root.put("multiCannonAmmo", player.multiCannonAmmo)
        root.put("specialOrdnanceAmmo", player.specialOrdnanceAmmo)
        root.put("notorietyLevel", player.notorietyLevel)
        root.put("playerBountyCredits", player.playerBountyCredits)
        root.put("wingmanSquadCount", wingman.squadCount)
        root.put("wingmanCommand", wingman.command.name)

        val visitedArr = JSONArray()
        for (vs in player.visitedSeeds) visitedArr.put(vs)
        root.put("visitedSeeds", visitedArr)

        val upgObj = JSONObject()
        for ((k, v) in player.upgrades) {
            upgObj.put(k.id, v)
        }
        root.put("upgrades", upgObj)

        val shipsArr = JSONArray()
        for (s in player.unlockedShips) shipsArr.put(s.id)
        root.put("unlockedShips", shipsArr)

        val cargoObj = JSONObject()
        for ((k, v) in player.cargo) {
            cargoObj.put(k.id, v)
        }
        root.put("cargo", cargoObj)

        val scannedArr = JSONArray()
        val harvestedArr = JSONArray()
        val cometArr = JSONArray()
        val allToSave = (storySystems + activeSystem).distinctBy { it.seed }
        for (sys in allToSave) {
            for (p in sys.planets) {
                if (p.scanned) scannedArr.put(p.id)
                if (p.anomalyHarvested) harvestedArr.put(p.id)
            }
            for (c in sys.comets) {
                if (c.scanned) cometArr.put(c.id)
            }
        }
        root.put("scannedPlanets", scannedArr)
        root.put("harvestedPlanets", harvestedArr)
        root.put("scannedComets", cometArr)

        val missArr = JSONArray()
        for (m in missions) {
            val mo = JSONObject()
            mo.put("id", m.id)
            mo.put("progress", m.progress)
            mo.put("accepted", m.accepted)
            mo.put("claimed", m.claimed)
            missArr.put(mo)
        }
        root.put("missions", missArr)

        // Section 8: Factions, Ranks, Permits, Alien Lexicon & Hybrid Tech
        val facRepObj = JSONObject()
        val facRankObj = JSONObject()
        for (f in MajorFaction.entries) {
            facRepObj.put(f.id, player.factionReputation[f] ?: 0)
            facRankObj.put(f.id, player.factionMilitaryRank[f] ?: 0)
        }
        root.put("factionReputation", facRepObj)
        root.put("factionMilitaryRank", facRankObj)
        val permArr = JSONArray()
        for (pf in player.grantedPermits) permArr.put(pf.id)
        root.put("grantedPermits", permArr)
        root.put("miningSyndicateMember", player.miningSyndicateMember)
        root.put("explorersGuildRank", player.explorersGuildRank)
        root.put("alienLexiconWords", player.alienLexiconWords)
        root.put("guardianArtifactsCollected", player.guardianArtifactsCollected)
        val hybArr = JSONArray()
        for (hm in player.unlockedHybridModules) hybArr.put(hm.id)
        root.put("unlockedHybridModules", hybArr)
        root.put("engineerOverdriveCount", player.engineerOverdriveCount)
        root.put("shipManufacturerSponsor", player.shipManufacturerSponsor?.id ?: "")
        root.put("aceRelationshipScore", player.aceRelationshipScore)
        root.put("medicalPermit", player.medicalPermit)
        root.put("colonizationProgress", player.colonizationProgress)

        return root.toString()
    }

    fun deserializeState(
        json: String,
        engine: GameEngine
    ): LoadedSettings {
        val root = JSONObject(json)
        val player = engine.player
        val missions = engine.missions
        val systems = engine.storySystems

        val lang = if (root.optString("lang", "AR") == "EN") Language.EN else Language.AR
        val gyro = root.optBoolean("gyro", false)
        val assist = root.optBoolean("assist", true)
        val muted = root.optBoolean("muted", false)

        val sysIndex = root.optInt("sysIndex", 0)
        val sysSeed = root.optLong("sysSeed", systems[0].seed)
        val gx = root.optDouble("gx", systems[0].galPosLy.x)
        val gy = root.optDouble("gy", systems[0].galPosLy.y)
        val gz = root.optDouble("gz", systems[0].galPosLy.z)

        if (sysIndex in systems.indices) {
            engine.setActiveSystemDirect(systems[sysIndex])
        } else {
            val summary = ProceduralGalaxy.findStarsNear(Vec3d(gx, gy, gz), 1, 24)
                .firstOrNull { it.seed == sysSeed }
            if (summary != null) {
                engine.setActiveSystemDirect(ProceduralGalaxy.buildSystemFromSummary(summary, systems))
            } else {
                engine.setActiveSystemDirect(systems[0])
            }
        }

        val defaultPos = engine.initialSpawnPos(engine.currentSystem())
        player.pos = Vec3d(
            root.optDouble("px", defaultPos.x),
            root.optDouble("py", defaultPos.y),
            root.optDouble("pz", defaultPos.z)
        )

        val hullId = root.optString("hullType", ShipHullType.VANGUARD.id)
        player.hullType = ShipHullType.entries.firstOrNull { it.id == hullId } ?: ShipHullType.VANGUARD

        val pfStr = root.optString("powerFocus", PowerFocus.BALANCED.name)
        player.powerFocus = PowerFocus.entries.firstOrNull { it.name == pfStr } ?: PowerFocus.BALANCED

        engine.wingman.owned = root.optBoolean("wingmanOwned", false)
        engine.wingman.level = root.optInt("wingmanLevel", 1).coerceIn(1, 5)
        if (engine.wingman.owned) {
            engine.wingman.pos = player.pos + Vec3d(120.0, 25.0, 60.0)
        }

        player.totalLyTraveled = root.optDouble("totalLy", 0.0).coerceAtLeast(0.0)
        player.planetsScannedCount = root.optInt("scannedCount", 0).coerceAtLeast(0)
        player.enemiesDefeatedCount = root.optInt("enemiesDefeated", 0).coerceAtLeast(0)
        player.signalsRescuedCount = root.optInt("signalsRescued", 0).coerceAtLeast(0)
        player.cometsHarvestedCount = root.optInt("cometsHarvested", 0).coerceAtLeast(0)
        player.wormholesTraversedCount = root.optInt("wormholesTraversed", 0).coerceAtLeast(0)
        player.solarPanelsBroken = root.optBoolean("solarBroken", false)
        player.beaconsPlacedCount = root.optInt("beaconsPlaced", 0).coerceAtLeast(0)
        player.outpostsBuiltCount = root.optInt("outpostsBuilt", 0).coerceAtLeast(0)
        player.exobiologySamplesCount = root.optInt("exobiologySamples", 0).coerceAtLeast(0)
        player.canyonRacesWonCount = root.optInt("canyonRacesWon", 0).coerceAtLeast(0)
        player.fsdSupercharge = root.optDouble("fsdSupercharge", 1.0).toFloat().coerceIn(1.0f, 4.0f)
        player.heatSinkCharges = root.optInt("heatSinks", 3).coerceIn(0, 6)

        // Section 6: Restore Engineering & Subsystems
        val paintId = root.optString("paintJob", ShipPaintJob.STANDARD.id)
        player.paintJob = ShipPaintJob.entries.firstOrNull { it.id == paintId } ?: ShipPaintJob.STANDARD
        val thrustId = root.optString("thrusterColor", ThrusterColor.CYAN.id)
        player.thrusterColor = ThrusterColor.entries.firstOrNull { it.id == thrustId } ?: ThrusterColor.CYAN
        val shdId = root.optString("shieldClass", ShieldClass.STANDARD.id)
        player.shieldClass = ShieldClass.entries.firstOrNull { it.id == shdId } ?: ShieldClass.STANDARD
        val armId = root.optString("armorComposite", ArmorComposite.STANDARD.id)
        player.armorComposite = ArmorComposite.entries.firstOrNull { it.id == armId } ?: ArmorComposite.STANDARD
        val wepId = root.optString("weaponMountMode", WeaponMountMode.GIMBALLED.id)
        player.weaponMountMode = WeaponMountMode.entries.firstOrNull { it.id == wepId } ?: WeaponMountMode.GIMBALLED

        player.fleetCarrierOwned = root.optBoolean("fleetCarrierOwned", false)
        player.shieldBoostersCount = root.optInt("shieldBoosters", 0).coerceIn(0, 4)
        player.extraFuelTanksCount = root.optInt("extraFuelTanks", 0).coerceIn(0, 3)
        player.fsdEngLevel = root.optInt("fsdEngLevel", 0).coerceIn(0, 4)
        player.empHardeningLevel = root.optInt("empHardening", 0).coerceIn(0, 3)
        player.fuelScoopFilterOwned = root.optBoolean("fuelScoopFilter", false)
        player.coldThrustersOwned = root.optBoolean("coldThrusters", false)
        player.shipInsurancePaid = root.optBoolean("shipInsurance", true)
        player.escapePodCount = root.optInt("escapePods", 0).coerceAtLeast(0)
        player.headlightsOn = root.optBoolean("headlightsOn", true)
        player.chaffCharges = root.optInt("chaffCharges", 6).coerceIn(0, 6)
        player.flareCharges = root.optInt("flareCharges", 6).coerceIn(0, 6)
        player.scbCharges = root.optInt("scbCharges", 3).coerceIn(0, 3)
        player.afmuCharges = root.optInt("afmuCharges", 4).coerceIn(0, 4)

        val primId = root.optString("equippedWeapon", WeaponType.PULSE_LASER.id)
        player.equippedWeapon = WeaponType.entries.firstOrNull { it.id == primId } ?: WeaponType.PULSE_LASER
        val ordId = root.optString("equippedOrdnance", OrdnanceType.HOMING_MISSILE.id)
        player.equippedOrdnance = OrdnanceType.entries.firstOrNull { it.id == ordId } ?: OrdnanceType.HOMING_MISSILE
        player.multiCannonAmmo = root.optInt("multiCannonAmmo", player.maxMultiCannonAmmo).coerceIn(0, player.maxMultiCannonAmmo)
        player.specialOrdnanceAmmo = root.optInt("specialOrdnanceAmmo", 6).coerceIn(0, 12)
        player.notorietyLevel = root.optInt("notorietyLevel", 0).coerceIn(0, 5)
        player.playerBountyCredits = root.optInt("playerBountyCredits", 0).coerceAtLeast(0)
        engine.wingman.squadCount = root.optInt("wingmanSquadCount", 1).coerceIn(1, 3)
        val cmdStr = root.optString("wingmanCommand", WingmanCommand.DEFEND_PLAYER.name)
        engine.wingman.command = WingmanCommand.entries.firstOrNull { it.name == cmdStr } ?: WingmanCommand.DEFEND_PLAYER

        val visitedArr = root.optJSONArray("visitedSeeds")
        if (visitedArr != null) {
            for (i in 0 until visitedArr.length()) {
                player.visitedSeeds.add(visitedArr.optLong(i))
            }
        }

        val upgObj = root.optJSONObject("upgrades")
        if (upgObj != null) {
            for (u in UpgradeType.entries) {
                player.upgrades[u] = upgObj.optInt(u.id, 1).coerceIn(1, 6)
            }
        }

        val shipsArr = root.optJSONArray("unlockedShips")
        if (shipsArr != null && shipsArr.length() > 0) {
            player.unlockedShips.clear()
            for (i in 0 until shipsArr.length()) {
                val id = shipsArr.optString(i)
                ShipHullType.entries.firstOrNull { it.id == id }?.let { player.unlockedShips.add(it) }
            }
            if (player.unlockedShips.isEmpty()) player.unlockedShips.add(ShipHullType.VANGUARD)
        }

        player.hull = root.optDouble("hull", player.maxHull().toDouble()).toFloat().coerceIn(10f, player.maxHull())
        player.shield = root.optDouble("shield", player.maxShield().toDouble()).toFloat().coerceIn(0f, player.maxShield())
        player.fuel = root.optDouble("fuel", 100.0).toFloat().coerceIn(0f, player.maxFuel)
        player.credits = root.optInt("credits", 1200).coerceAtLeast(0)
        player.xp = root.optInt("xp", 0).coerceAtLeast(0)
        player.level = root.optInt("level", 1).coerceAtLeast(1)
        player.missiles = root.optInt("missiles", player.maxMissiles()).coerceIn(0, player.maxMissiles())

        player.cargo.clear()
        val cargoObj = root.optJSONObject("cargo")
        if (cargoObj != null) {
            for (res in ResourceType.entries) {
                val qty = cargoObj.optInt(res.id, 0)
                if (qty > 0) player.cargo[res] = qty
            }
        }

        val scannedSet = HashSet<String>()
        val scannedArr = root.optJSONArray("scannedPlanets")
        if (scannedArr != null) {
            for (i in 0 until scannedArr.length()) scannedSet.add(scannedArr.optString(i))
        }
        val harvestedSet = HashSet<String>()
        val harvestedArr = root.optJSONArray("harvestedPlanets")
        if (harvestedArr != null) {
            for (i in 0 until harvestedArr.length()) harvestedSet.add(harvestedArr.optString(i))
        }
        val cometSet = HashSet<String>()
        val cometArr = root.optJSONArray("scannedComets")
        if (cometArr != null) {
            for (i in 0 until cometArr.length()) cometSet.add(cometArr.optString(i))
        }
        for (sys in (systems + engine.currentSystem()).distinctBy { it.seed }) {
            for (p in sys.planets) {
                p.scanned = scannedSet.contains(p.id)
                p.anomalyHarvested = harvestedSet.contains(p.id)
            }
            for (c in sys.comets) {
                c.scanned = cometSet.contains(c.id)
            }
        }

        val missArr = root.optJSONArray("missions")
        if (missArr != null) {
            for (i in 0 until missArr.length()) {
                val mo = missArr.optJSONObject(i) ?: continue
                val id = mo.optString("id")
                val m = missions.firstOrNull { it.id == id } ?: continue
                m.progress = mo.optInt("progress", 0)
                m.accepted = mo.optBoolean("accepted", m.accepted)
                m.claimed = mo.optBoolean("claimed", false)
            }
        }

        // Section 8 Restore
        val facRepObj = root.optJSONObject("factionReputation")
        val facRankObj = root.optJSONObject("factionMilitaryRank")
        if (facRepObj != null) {
            for (f in MajorFaction.entries) {
                if (facRepObj.has(f.id)) player.factionReputation[f] = facRepObj.optInt(f.id, 0).coerceIn(-100, 100)
                if (facRankObj != null && facRankObj.has(f.id)) player.factionMilitaryRank[f] = facRankObj.optInt(f.id, 0).coerceIn(0, 5)
            }
        }
        val permArr = root.optJSONArray("grantedPermits")
        if (permArr != null) {
            player.grantedPermits.clear()
            for (i in 0 until permArr.length()) {
                val id = permArr.optString(i)
                MajorFaction.entries.firstOrNull { it.id == id }?.let { player.grantedPermits.add(it) }
            }
            if (player.grantedPermits.isEmpty()) player.grantedPermits.add(MajorFaction.TERRAN_ALLIANCE)
        }
        player.miningSyndicateMember = root.optBoolean("miningSyndicateMember", false)
        player.explorersGuildRank = root.optInt("explorersGuildRank", 1).coerceIn(1, 10)
        player.alienLexiconWords = root.optInt("alienLexiconWords", 0).coerceAtLeast(0)
        player.guardianArtifactsCollected = root.optInt("guardianArtifactsCollected", 0).coerceIn(0, 5)
        val hybArr = root.optJSONArray("unlockedHybridModules")
        player.unlockedHybridModules.clear()
        if (hybArr != null) {
            for (i in 0 until hybArr.length()) {
                val id = hybArr.optString(i)
                AlienHybridModule.entries.firstOrNull { it.id == id }?.let { player.unlockedHybridModules.add(it) }
            }
        }
        player.engineerOverdriveCount = root.optInt("engineerOverdriveCount", 0).coerceAtLeast(0)
        val spId = root.optString("shipManufacturerSponsor", "")
        player.shipManufacturerSponsor = MajorFaction.entries.firstOrNull { it.id == spId }
        player.aceRelationshipScore = root.optInt("aceRelationshipScore", 0).coerceAtLeast(0)
        player.medicalPermit = root.optBoolean("medicalPermit", false)
        player.colonizationProgress = root.optInt("colonizationProgress", 0).coerceIn(0, 100)

        return LoadedSettings(lang, gyro, assist, muted)
    }

    fun saveToPrefs(context: Context, engine: GameEngine, settings: LoadedSettings) {
        try {
            val json = serializeState(
                engine.player,
                engine.missions,
                engine.storySystems,
                engine.currentSystem(),
                engine.wingman,
                settings
            )
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_JSON, json)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun loadFromPrefs(context: Context, engine: GameEngine): LoadedSettings? {
        return try {
            val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_JSON, null) ?: return null
            deserializeState(raw, engine)
        } catch (_: Throwable) {
            null
        }
    }

    fun clearPrefs(context: Context) {
        try {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        } catch (_: Throwable) {
        }
    }
}

package com.lotm.spaceodyssey.game

import android.content.Context
import com.lotm.spaceodyssey.engine.Vec3
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.audio.AudioOutputMode
import com.lotm.spaceodyssey.audio.MusicMood
import com.lotm.spaceodyssey.audio.RadioSignalKind
import com.lotm.spaceodyssey.game.AsteroidInterior
import com.lotm.spaceodyssey.game.ColorblindMode
import com.lotm.spaceodyssey.game.ControlProfile
import com.lotm.spaceodyssey.game.ControlScheme
import com.lotm.spaceodyssey.game.CameraRigMode
import com.lotm.spaceodyssey.game.HistoricTrailPoint
import com.lotm.spaceodyssey.game.PowerPreset
import com.lotm.spaceodyssey.game.TextScalePreset
import com.lotm.spaceodyssey.game.RadioSignalIntercept
import com.lotm.spaceodyssey.game.FloatingDebris
import com.lotm.spaceodyssey.game.LaserColour
import com.lotm.spaceodyssey.game.RenderQualityTier
import com.lotm.spaceodyssey.game.SurfaceDecal
import com.lotm.spaceodyssey.game.CustomWaypoint
import com.lotm.spaceodyssey.game.DiscoveryRecord
import com.lotm.spaceodyssey.game.ExpeditionLogEntry
import com.lotm.spaceodyssey.game.LabSample
import com.lotm.spaceodyssey.game.ObservatoryArchive
import com.lotm.spaceodyssey.game.PhotoCapture
import com.lotm.spaceodyssey.game.RadioBand
import com.lotm.spaceodyssey.game.ScienceEvent
import com.lotm.spaceodyssey.game.ScienceEventKind
import com.lotm.spaceodyssey.game.ScienceSignal
import com.lotm.spaceodyssey.game.ScienceSignalKind
import com.lotm.spaceodyssey.game.SurveyProbe
import com.lotm.spaceodyssey.game.PlayerModuleKind
import com.lotm.spaceodyssey.game.PlayerStationModule
import com.lotm.spaceodyssey.game.StationConcourse
import com.lotm.spaceodyssey.game.IffStatus
import com.lotm.spaceodyssey.game.ShipLogEntry
import com.lotm.spaceodyssey.game.RivalCaptain
import com.lotm.spaceodyssey.game.StoryPath
import com.lotm.spaceodyssey.game.StoryDecision
import com.lotm.spaceodyssey.game.GalacticCrisisKind
import com.lotm.spaceodyssey.game.CaptainLogEntry
import com.lotm.spaceodyssey.game.MuseumExhibit
import com.lotm.spaceodyssey.game.AsteroidMapListing
import com.lotm.spaceodyssey.game.CometHarvestState
import com.lotm.spaceodyssey.game.MiningContest
import com.lotm.spaceodyssey.game.MiningLaserType
import com.lotm.spaceodyssey.game.MiningPlatform
import com.lotm.spaceodyssey.game.RingHotspot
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
    private const val KEY_JSON_TMP = "game_state_json_tmp"
    private const val SLOT_PREF_NAME = "space_odyssey_slots_v1"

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

        // Section 9: Economy, Trade, Industry & Manufacturing (401-450)
        root.put("tradeSkillLevel", player.tradeSkillLevel)
        root.put("tradeLicense", player.tradeLicense)
        root.put("radiationShielding", player.radiationShieldingOwned)
        root.put("passengerCabins", player.passengerCabins)
        root.put("secondaryCurrency", player.secondaryCurrency)
        root.put("homeStationId", player.homeStationId ?: "")
        root.put("homeStationLoyalty", player.homeStationLoyaltyPts)
        root.put("loyaltyTickets", player.loyaltyFreeTickets)
        root.put("loanCreditScore", player.loanCreditScore)
        root.put("totalTradedTons", player.totalTradedTons)
        root.put("biggestDeal", player.biggestDealCredits)
        root.put("totalTradeProfit", player.totalTradeProfit)
        root.put("contractsCompleted", player.contractsCompletedCount)
        root.put("dockingFeesPaid", player.dockingFeesPaid)
        root.put("gateTollsPaid", player.gateTollsPaid)
        root.put("charityDonated", player.charityDonated)
        root.put("salvagedModules", player.salvagedModuleCount)
        root.put("sabotageMissions", player.pirateSabotageMissionsDone)
        root.put("jettisonCount", player.cargoJettisonCount)
        root.put("rareGoodsCredit", player.rareGoodsSoldCredit)
        root.put("geoDataCredits", player.geoDataCredits)
        root.put("quickRearmCount", player.quickRearmCount)

        val stolenObj = JSONObject()
        for ((k, v) in player.stolenCargoLots) stolenObj.put(k.id, v)
        root.put("stolenLots", stolenObj)
        val contamObj = JSONObject()
        for ((k, v) in player.contaminatedLots) contamObj.put(k.id, v)
        root.put("contaminatedLots", contamObj)
        val gradeObj = JSONObject()
        for ((k, v) in player.oreGrades) gradeObj.put(k.id, v.name)
        root.put("oreGrades", gradeObj)
        val rareObj = JSONObject()
        for ((k, v) in player.rareGoodsHeld) rareObj.put(k, v)
        root.put("rareGoods", rareObj)
        val bpArr = JSONArray()
        for (bp in player.unlockedBlueprints) bpArr.put(bp)
        root.put("blueprints", bpArr)

        val wearArr = JSONArray()
        for (w in player.wearComponents) {
            val wo = JSONObject()
            wo.put("id", w.id)
            wo.put("wear", w.wearPct.toDouble())
            wearArr.put(wo)
        }
        root.put("wear", wearArr)

        val fleetArr = JSONArray()
        for (f in player.tradeFleetShips) {
            val fo = JSONObject()
            fo.put("id", f.id)
            fo.put("nameAr", f.nameAr)
            fo.put("nameEn", f.nameEn)
            fo.put("captainAr", f.captainAr)
            fo.put("captainEn", f.captainEn)
            fo.put("cargoTons", f.cargoTons)
            fo.put("buyPrice", f.buyPrice)
            fo.put("from", f.routeFromSeed)
            fo.put("to", f.routeToSeed)
            fo.put("resource", f.resource.id)
            fo.put("earned", f.earnedTotal)
            fo.put("lastProfit", f.lastRunProfit)
            fo.put("attacked", f.attackedRuns)
            fo.put("damaged", f.damagedPct.toDouble())
            fleetArr.put(fo)
        }
        root.put("tradeFleet", fleetArr)

        val stockArr = JSONArray()
        for ((sector, holding) in player.stockHoldings) {
            if (holding.shares <= 0) continue
            val so = JSONObject()
            so.put("sector", sector.id)
            so.put("shares", holding.shares)
            so.put("avg", holding.avgPrice.toDouble())
            stockArr.put(so)
        }
        root.put("stocks", stockArr)

        val loanArr = JSONArray()
        for (loan in player.bankLoans) {
            val lo = JSONObject()
            lo.put("id", loan.id)
            lo.put("principal", loan.principal)
            lo.put("remaining", loan.remaining)
            lo.put("rate", loan.interestRatePct.toDouble())
            lo.put("daysLeft", loan.daysLeft)
            lo.put("overdue", loan.daysOverdue)
            lo.put("defaulted", loan.defaulted)
            loanArr.put(lo)
        }
        root.put("bankLoans", loanArr)

        val pnlArr = JSONArray()
        for (e in player.pnlLedger) {
            val eo = JSONObject()
            eo.put("day", e.day)
            eo.put("rev", e.revenue)
            eo.put("exp", e.expenses)
            eo.put("noteAr", e.noteAr)
            eo.put("noteEn", e.noteEn)
            pnlArr.put(eo)
        }
        root.put("pnlLedger", pnlArr)

        val paxArr = JSONArray()
        for (p in player.passengerContracts) {
            if (p.delivered) continue
            val po = JSONObject()
            po.put("id", p.id)
            po.put("kind", p.kind.name)
            po.put("nameAr", p.nameAr)
            po.put("nameEn", p.nameEn)
            po.put("reward", p.rewardCredits)
            po.put("destAr", p.destNameAr)
            po.put("destEn", p.destNameEn)
            po.put("destSeed", p.destSeed)
            po.put("satisfaction", p.satisfaction)
            po.put("requestAr", p.requestAr)
            po.put("requestEn", p.requestEn)
            po.put("requestFulfilled", p.requestFulfilled)
            po.put("accepted", p.accepted)
            paxArr.put(po)
        }
        root.put("passengers", paxArr)

        val haulArr = JSONArray()
        for (c in player.haulContracts) {
            if (c.completed) continue
            val co = JSONObject()
            co.put("id", c.id)
            co.put("resource", c.resource.id)
            co.put("required", c.requiredTons)
            co.put("rewardPerTon", c.rewardPerTon)
            co.put("deadline", c.deadlineHours.toDouble())
            co.put("originAr", c.originNameAr)
            co.put("originEn", c.originNameEn)
            co.put("destAr", c.destNameAr)
            co.put("destEn", c.destNameEn)
            co.put("destSeed", c.destSeed)
            co.put("delivered", c.deliveredTons)
            co.put("hoursLeft", c.hoursLeft.toDouble())
            co.put("accepted", c.accepted)
            haulArr.put(co)
        }
        root.put("haulContracts", haulArr)

        val courArr = JSONArray()
        for (c in player.courierContracts) {
            if (c.delivered) continue
            val co = JSONObject()
            co.put("id", c.id)
            co.put("titleAr", c.titleAr)
            co.put("titleEn", c.titleEn)
            co.put("reward", c.rewardCredits)
            co.put("destSeed", c.destSeed)
            co.put("destAr", c.destNameAr)
            co.put("destEn", c.destNameEn)
            co.put("encrypted", c.encrypted)
            co.put("hoursLeft", c.hoursLeft.toDouble())
            co.put("accepted", c.accepted)
            courArr.put(co)
        }
        root.put("courierContracts", courArr)

        val volArr = JSONArray()
        for (v in player.volatileRuns) {
            val vo = JSONObject()
            vo.put("resource", v.resource.id)
            vo.put("amount", v.amount)
            vo.put("integrity", v.integrityPct.toDouble())
            vo.put("heatSensitive", v.heatSensitive)
            vo.put("explosive", v.explosive)
            volArr.put(vo)
        }
        root.put("volatileRuns", volArr)

        val rightsArr = JSONArray()
        for (r in player.miningRightsClaims) {
            val ro = JSONObject()
            ro.put("fieldId", r.fieldId)
            ro.put("systemSeed", r.systemSeed)
            ro.put("nameAr", r.nameAr)
            ro.put("nameEn", r.nameEn)
            ro.put("resource", r.resource.id)
            ro.put("yield", r.dailyYield)
            ro.put("daysLeft", r.daysLeft)
            rightsArr.put(ro)
        }
        root.put("miningRights", rightsArr)

        // ------------------------------------------------------------------
        // Section 10: Advanced Mining & Resource Extraction (451-500)
        // ------------------------------------------------------------------
        root.put("mineLaser", player.equippedMiningLaser.id)
        root.put("mineHeat", player.miningHeatPct.toDouble())
        root.put("mineSkillXp", player.miningSkillXp)
        root.put("mineSkillLevel", player.miningSkillLevel)
        root.put("mineTons", player.totalTonsMined)
        root.put("mineSessionTons", player.miningSessionTons)
        root.put("mineSessionCredits", player.miningSessionCredits)
        root.put("mineExtractedValue", player.extractedOreValue)
        root.put("mineLimpets", player.limpetsOwned)
        root.put("mineLimpetsLost", player.limpetsDestroyed)
        root.put("mineGasScoops", player.gasScoopCount)
        root.put("mineDarkMatter", player.darkMatterScooped)
        root.put("mineTritium", player.tritiumScooped)
        root.put("mineNeutronium", player.neutroniumHarvested)
        root.put("mineDiamonds", player.lowTempDiamondsFound)
        root.put("minePainite", player.painiteFound)
        root.put("mineScavTons", player.scavengerSalvageTons)
        root.put("mineWarSalvage", player.warSalvageTons)
        root.put("mineHazDeaths", player.hazResDeaths)
        root.put("mineHotspots", player.hotspotScanCount)
        root.put("mineSurfaceMined", player.surfaceDepositMined)
        root.put("mineTutorialStep", player.miningTutorialStep)
        root.put("mineParasites", player.parasiteAttacks)
        root.put("mineRefineryRunning", player.refineryRunning)
        root.put("mineRefineryHeat", player.refineryHeatPct.toDouble())
        root.put("mineRefineryEff", player.refineryEfficiencyPct.toDouble())
        root.put("mineAnonymousCredits", player.anonymousMiningCredits)

        val sec10PoolArr = JSONArray()
        for ((res, amt) in player.extractedOrePool) {
            val o = JSONObject()
            o.put("resource", res.id)
            o.put("amount", amt)
            sec10PoolArr.put(o)
        }
        root.put("mineOrePool", sec10PoolArr)

        val sec10BinArr = JSONArray()
        for ((res, amt) in player.refineryBins) {
            val o = JSONObject()
            o.put("resource", res.id)
            o.put("amount", amt)
            sec10BinArr.put(o)
        }
        root.put("mineRefineryBins", sec10BinArr)

        val sec10PlatformArr = JSONArray()
        for (pl in player.miningPlatforms) {
            val o = JSONObject()
            o.put("id", pl.id)
            o.put("asteroidId", pl.asteroidId)
            o.put("systemSeed", pl.systemSeed)
            o.put("resource", pl.resource.id)
            o.put("storedOre", pl.storedOre)
            o.put("ratePerMin", pl.ratePerMin.toDouble())
            o.put("active", pl.active)
            o.put("hoursAlive", pl.hoursAlive.toDouble())
            sec10PlatformArr.put(o)
        }
        root.put("minePlatforms", sec10PlatformArr)

        val sec10HotspotArr = JSONArray()
        for (hs in player.ringHotspots) {
            val o = JSONObject()
            o.put("id", hs.id)
            o.put("planetId", hs.planetId)
            o.put("planetNameAr", hs.planetNameAr)
            o.put("planetNameEn", hs.planetNameEn)
            o.put("resource", hs.resource.id)
            o.put("richness", hs.richness.toDouble())
            o.put("discovered", hs.discovered)
            sec10HotspotArr.put(o)
        }
        root.put("mineHotspotList", sec10HotspotArr)

        val sec10ContestArr = JSONArray()
        for (c in player.miningContests) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("nameAr", c.nameAr)
            o.put("nameEn", c.nameEn)
            o.put("targetTons", c.targetTons)
            o.put("progressTons", c.progressTons)
            o.put("rewardCredits", c.rewardCredits)
            o.put("rivalGuildProgress", c.rivalGuildProgress)
            o.put("completed", c.completed)
            sec10ContestArr.put(o)
        }
        root.put("mineContests", sec10ContestArr)

        val sec10MapArr = JSONArray()
        for (m in player.asteroidMapListings) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("systemNameAr", m.systemNameAr)
            o.put("systemNameEn", m.systemNameEn)
            o.put("resource", m.resource.id)
            o.put("richness", m.richness.toDouble())
            o.put("valueCredits", m.valueCredits)
            o.put("sold", m.sold)
            sec10MapArr.put(o)
        }
        root.put("mineAsteroidMaps", sec10MapArr)

        val sec10QualityArr = JSONArray()
        for (q in player.oreQualityHistory) sec10QualityArr.put(q)
        root.put("mineOreQuality", sec10QualityArr)

        val sec10InteriorArr = JSONArray()
        for (it0 in player.interiorScans.values) {
            val o = JSONObject()
            o.put("asteroidId", it0.asteroidId)
            o.put("coreResource", it0.coreResource.id)
            o.put("corePurityPct", it0.corePurityPct)
            o.put("diamond", it0.hasDiamondCore)
            o.put("gasPocket", it0.hasGasPocket)
            o.put("organism", it0.hasLatentOrganism)
            o.put("ironCore", it0.hasIronCore)
            o.put("surfaceDeposits", it0.surfaceDeposits)
            o.put("fractured", it0.fractured)
            o.put("crackStage", it0.crackStage)
            sec10InteriorArr.put(o)
        }
        root.put("mineInteriors", sec10InteriorArr)

        val sec10CometArr = JSONArray()
        for (cs in player.cometHarvests.values) {
            val o = JSONObject()
            o.put("cometId", cs.cometId)
            o.put("ice", cs.tailIceCollected)
            o.put("energy", cs.residualHeatEnergy.toDouble())
            sec10CometArr.put(o)
        }
        root.put("mineComets", sec10CometArr)

        // ------------------------------------------------------------------
        // Section 11: Scientific Research, Survey & Astronomy (501-550)
        // ------------------------------------------------------------------
        root.put("sciBand", player.activeRadioBand.id)
        root.put("sciFreq", player.fssFrequencyTuned.toDouble())
        root.put("sciTuneProgress", player.scanTuningProgress.toDouble())
        root.put("sciTunedPlanets", player.fssTunedPlanets)
        root.put("sciDiscoveries", player.fssDiscoveries)
        root.put("sciDeepScans", player.deepSpaceScanCount)
        root.put("sciBioFound", player.bioSignaturesFound)
        root.put("sciGwFixes", player.gravitationalWaveFixes)
        root.put("sciMultiSpectral", player.multiSpectralCaptures)
        root.put("sciXenoDecoded", player.xenologyDecodedInscriptions)
        root.put("sciRadiation", player.cosmicRadiationDose.toDouble())
        root.put("sciFurthestLy", player.furthestDistanceLy.toDouble())
        root.put("sciScienceCredits", player.scienceCreditsEarned)
        root.put("sciZoom", player.opticalZoomLevel.toDouble())
        root.put("sciPhotoMode", player.photoModeActive)
        root.put("sciAperture", player.photoAperture.toDouble())
        root.put("sciExposure", player.photoExposure.toDouble())
        root.put("sciSaturation", player.photoSaturation.toDouble())
        root.put("sciCmb", player.cmbMapScans)
        root.put("sciGoldilocks", player.goldilocksDetections)
        root.put("sciIceCores", player.iceCoreSamples)
        root.put("sciMetallicity", player.stellarMetallicityAvg.toDouble())
        root.put("sciCampaignDay", player.campaignDay)
        root.put("sciLabBoost", player.labAnalysisBoost.toFloat().toDouble())
        root.put("sciTutorialStep", player.scienceTutorialStep)
        root.put("sciConstellationIdx", player.constellationIndex)
        root.put("sciStarfieldEpoch", player.starfieldEpochLy.toDouble())
        root.put("sciPredictedEclipses", player.predictedEclipses)
        root.put("sciSpectralTaken", player.spectralCapturesTaken)
        root.put("sciSamplesCorrected", player.codesCorrectedSamples)

        val sciDiscArr = JSONArray()
        for (d in player.discoveries) {
            val o = JSONObject()
            o.put("bodyId", d.bodyId)
            o.put("nameAr", d.bodyNameAr)
            o.put("nameEn", d.bodyNameEn)
            o.put("sysAr", d.systemNameAr)
            o.put("sysEn", d.systemNameEn)
            o.put("ly", d.lyFromStart.toDouble())
            o.put("value", d.valueCredits)
            o.put("day", d.scannedAtDay)
            o.put("classAr", d.bodyClassAr)
            o.put("classEn", d.bodyClassEn)
            sciDiscArr.put(o)
        }
        root.put("sciDiscoveryList", sciDiscArr)

        val sciProbeArr = JSONArray()
        for (pr in player.surveyProbes) {
            val o = JSONObject()
            o.put("id", pr.id)
            o.put("targetId", pr.targetId)
            o.put("nameAr", pr.targetNameAr)
            o.put("nameEn", pr.targetNameEn)
            o.put("suicide", pr.isSuicideDive)
            o.put("progress", pr.progressPct.toDouble())
            o.put("life", pr.life.toDouble())
            o.put("consumed", pr.consumed)
            o.put("txAr", pr.lastTransmissionAr)
            o.put("txEn", pr.lastTransmissionEn)
            sciProbeArr.put(o)
        }
        root.put("sciProbes", sciProbeArr)

        val sciMapArr = JSONArray()
        for (id in player.surfaceMappedBodies) sciMapArr.put(id)
        root.put("sciMappedBodies", sciMapArr)

        val sciCoverArr = JSONArray()
        for ((id, pct) in player.mapCoveragePct) {
            val o = JSONObject()
            o.put("bodyId", id)
            o.put("pct", pct)
            sciCoverArr.put(o)
        }
        root.put("sciCoverage", sciCoverArr)

        val sciSignalArr = JSONArray()
        for (s in player.scienceSignals) {
            val o = JSONObject()
            o.put("id", s.id)
            o.put("kind", s.kind.name)
            o.put("nameAr", s.nameAr)
            o.put("nameEn", s.nameEn)
            o.put("band", s.band.id)
            o.put("freq", s.freqHz.toDouble())
            o.put("strength", s.strengthPct.toDouble())
            o.put("tri", s.triangulationCount)
            o.put("decoded", s.decoded)
            o.put("resolved", s.sourceResolved)
            sciSignalArr.put(o)
        }
        root.put("sciSignals", sciSignalArr)

        val sciPhotoArr = JSONArray()
        for (ph in player.photoArchive) {
            val o = JSONObject()
            o.put("id", ph.id)
            o.put("titleAr", ph.titleAr)
            o.put("titleEn", ph.titleEn)
            o.put("targetAr", ph.targetNameAr)
            o.put("targetEn", ph.targetNameEn)
            o.put("zoom", ph.zoomLevel.toDouble())
            o.put("exposure", ph.exposure.toDouble())
            o.put("saturation", ph.saturation.toDouble())
            o.put("day", ph.dayCaptured)
            o.put("sysAr", ph.systemNameAr)
            o.put("sysEn", ph.systemNameEn)
            o.put("classAr", ph.bodyClassAr)
            o.put("classEn", ph.bodyClassEn)
            sciPhotoArr.put(o)
        }
        root.put("sciPhotos", sciPhotoArr)

        val sciEventArr = JSONArray()
        for (ev in player.scienceEvents) {
            val o = JSONObject()
            o.put("id", ev.id)
            o.put("kind", ev.kind.name)
            o.put("nameAr", ev.nameAr)
            o.put("nameEn", ev.nameEn)
            o.put("predAr", ev.predictionAr)
            o.put("predEn", ev.predictionEn)
            o.put("hours", ev.hoursUntil.toDouble())
            o.put("observed", ev.observed)
            o.put("reward", ev.rewardCredits)
            sciEventArr.put(o)
        }
        root.put("sciEvents", sciEventArr)

        val sciSampleArr = JSONArray()
        for (s in player.labSamples) {
            val o = JSONObject()
            o.put("id", s.id)
            o.put("nameAr", s.nameAr)
            o.put("nameEn", s.nameEn)
            o.put("originAr", s.originBodyAr)
            o.put("originEn", s.originBodyEn)
            o.put("base", s.baseValue)
            o.put("analysed", s.analysed)
            o.put("boost", s.analysisBoost.toDouble())
            sciSampleArr.put(o)
        }
        root.put("sciLabSamples", sciSampleArr)

        val sciWaypointArr = JSONArray()
        for (w in player.customWaypoints) {
            val o = JSONObject()
            o.put("id", w.id)
            o.put("seed", w.systemSeed)
            o.put("labelAr", w.labelAr)
            o.put("labelEn", w.labelEn)
            o.put("noteAr", w.noteAr)
            o.put("noteEn", w.noteEn)
            sciWaypointArr.put(o)
        }
        root.put("sciWaypoints", sciWaypointArr)

        val sciLogArr = JSONArray()
        for (e in player.expeditionLog) {
            val o = JSONObject()
            o.put("day", e.day)
            o.put("titleAr", e.titleAr)
            o.put("titleEn", e.titleEn)
            o.put("ly", e.distanceLy.toDouble())
            o.put("scanned", e.bodiesScanned)
            sciLogArr.put(o)
        }
        root.put("sciExpeditionLog", sciLogArr)

        val sciRecordsArr = JSONArray()
        for (r in player.recordTitles) sciRecordsArr.put(r)
        root.put("sciRecords", sciRecordsArr)

        val sciPhenomenaArr = JSONArray()
        for (r in player.rarePhenomenaLogged) sciPhenomenaArr.put(r)
        root.put("sciPhenomena", sciPhenomenaArr)

        val sciHonorArr = JSONArray()
        for (r in player.historicNamesHonored) sciHonorArr.put(r)
        root.put("sciHonored", sciHonorArr)

        val sciArchiveArr = JSONArray()
        for (a in player.observatoryArchives) {
            val o = JSONObject()
            o.put("id", a.id)
            o.put("nameAr", a.nameAr)
            o.put("nameEn", a.nameEn)
            o.put("lostPct", a.lostDataPct)
            o.put("reward", a.rewardCredits)
            o.put("targetAr", a.targetBodyAr)
            o.put("targetEn", a.targetBodyEn)
            sciArchiveArr.put(o)
        }
        root.put("sciObservatoryArchives", sciArchiveArr)

        // ------------------------------------------------------------------
        // Section 12: Space Stations & Living Megastructures (551-600)
        // ------------------------------------------------------------------
        root.put("stnDockCalls", player.dockingRadioCalls)
        root.put("stnPad", player.assignedPadIndex)
        root.put("stnHarborAlign", player.harborAlignmentPct.toDouble())
        root.put("stnClamp", player.clampAttached)
        root.put("stnStationName", player.playerStationName)
        root.put("stnStationBuilt", player.playerStationBuilt)
        root.put("stnParts", player.playerStationParts)
        root.put("stnWalk", player.stationWalkthroughActive)
        root.put("stnRescueCredits", player.rescueCreditsPaid)
        root.put("stnPrisoners", player.prisonersLiberated)
        root.put("stnEmergencies", player.stationEmergenciesResolved)
        root.put("stnVaults", player.derelictVaultsOpened)
        root.put("stnTanks", player.gasTanksDestroyed)
        root.put("stnHyperBoosts", player.hyperlaneBoostCount)
        root.put("stnRaceRuns", player.raceRunsCompleted)
        root.put("stnTugs", player.tugDispatches)
        root.put("stnDepotRefuels", player.depotRefuels)
        root.put("stnElevator", player.elevatorRides)
        root.put("stnRingTransits", player.ringTransits)
        root.put("stnMegaScans", player.megastructureScanCount)
        root.put("stnRingAtmo", player.ringworldAtmosphereChecks)
        root.put("stnGraveTons", player.graveyardSalvageTons)
        root.put("stnDishSignals", player.obsDishSignalsDecoded)
        root.put("stnSolarAlign", player.solarWingAlignments)
        root.put("stnBioSamples", player.bioLabSamplesSecured)
        root.put("stnPirateRaids", player.pirateBasesRaided)
        root.put("stnFoundryParts", player.foundryPartsCollected)
        root.put("stnLights", player.stationLightsServiced)
        root.put("stnFines", player.trafficFinesPaid)
        root.put("stnMailslots", player.mailslotEntries)
        root.put("stnGravityBest", player.gravityMatchBest.toDouble())
        root.put("stnMeshHits", player.meshCollisions)
        root.put("stnLastDock", player.lastDockingAt.toDouble())

        val stnMegaVisited = JSONArray()
        for (id in player.megastructuresVisited) stnMegaVisited.put(id)
        root.put("stnMegavisited", stnMegaVisited)

        val stnRaceArr = JSONArray()
        for ((id, t) in player.raceBestTimes) {
            val o = JSONObject()
            o.put("id", id)
            o.put("time", t.toDouble())
            stnRaceArr.put(o)
        }
        root.put("stnRaceBest", stnRaceArr)

        val stnConcourseArr = JSONArray()
        for (c in player.concourseVisits.values) {
            val o = JSONObject()
            o.put("stationId", c.stationId)
            o.put("workshop", c.workshopVisited)
            o.put("cafe", c.cafeVisited)
            o.put("market", c.marketVisited)
            o.put("observation", c.observationDeckVisited)
            o.put("spent", c.creditsSpent)
            o.put("bonus", c.tradeBonusPct.toDouble())
            stnConcourseArr.put(o)
        }
        root.put("stnConcourses", stnConcourseArr)

        val stnModuleArr = JSONArray()
        for (m in player.stationModulePlans) {
            val o = JSONObject()
            o.put("kind", m.kind.name)
            o.put("built", m.built)
            stnModuleArr.put(o)
        }
        root.put("stnModules", stnModuleArr)

        // ------------------------------------------------------------------
        // Section 13: Navigation AI & Living Space Traffic (601-650)
        // ------------------------------------------------------------------
        root.put("trfScans", player.trafficScanCount)
        root.put("trfCivScans", player.civilianScansMade)
        root.put("trfInterdicts", player.vesselsInterdictedCount)
        root.put("trfSmugglers", player.smugglingShipsCaught)
        root.put("trfPassengers", player.trafficPassengersCarried)
        root.put("trfConvoyEscorts", player.trafficConvoyEscorts)
        root.put("trfRescues", player.trafficRescuesMade)
        root.put("trfIncidents", player.trafficIncidentsJoined)
        root.put("trfLoot", player.trafficLootCollected)
        root.put("trfWakeScans", player.wakeScansMade)
        root.put("trfWakesFollowed", player.wakesFollowed)
        root.put("trfWarnings", player.warningsIssuedByPolice)
        root.put("trfFriendlyFire", player.friendlyFireWarnings)
        root.put("trfStopped", player.hostileTrafficStopped)
        root.put("trfGhosts", player.ghostContactsScanned)
        root.put("trfRivalsBeaten", player.rivalCaptainsBeaten)
        root.put("trfGrudges", player.rivalCaptainGrudges)
        root.put("trfWingComments", player.wingmanCommentsReceived)
        root.put("trfWingIntercepts", player.wingmanInterceptions)
        root.put("trfFocusCmds", player.focusFireCommands)
        root.put("trfEvasion", player.enemyEvasionObserved)
        root.put("trfGateWait", player.gateQueueWaitSeconds)
        root.put("trfNightHours", player.nightOrbitHours.toDouble())
        root.put("trfLightSignals", player.lightSignalsSent)
        root.put("trfShipsMet", player.shipsMetTotal)
        root.put("trfShipsScanned", player.shipsScannedTotal)
        root.put("trfDistress", player.distressSignalsSent)
        root.put("trfScCut", player.supercruiseCutCount)
        root.put("trfRep", player.trafficReputation)
        root.put("trfBodyguard", player.wingmanTactics.bodyguardMode)
        root.put("trfFocusTarget", player.wingmanTactics.focusTargetId ?: "")
        root.put("trfIff", player.iffMode.name)

        val trfLogArr = JSONArray()
        for (e in player.trafficLogEntries) {
            val o = JSONObject()
            o.put("id", e.vesselId)
            o.put("nameAr", e.nameAr)
            o.put("nameEn", e.nameEn)
            o.put("roleAr", e.roleAr)
            o.put("roleEn", e.roleEn)
            o.put("day", e.dayMet)
            o.put("seen", e.timesSeen)
            o.put("scanned", e.scannedPct)
            o.put("iff", e.iff.name)
            o.put("facAr", e.factionAr)
            o.put("facEn", e.factionEn)
            trfLogArr.put(o)
        }
        root.put("trfLog", trfLogArr)

        val trfRivalArr = JSONArray()
        for (r in player.rivalCaptainRoster) {
            val o = JSONObject()
            o.put("id", r.id)
            o.put("nameAr", r.nameAr)
            o.put("nameEn", r.nameEn)
            o.put("titleAr", r.titleAr)
            o.put("titleEn", r.titleEn)
            o.put("grudge", r.grudgeLevel)
            o.put("defeats", r.defeatsSuffered)
            o.put("bounty", r.bountyOnPlayer)
            trfRivalArr.put(o)
        }
        root.put("trfRivals", trfRivalArr)

        // ------------------------------------------------------------------
        // Section 20: Performance, Compatibility & Engineering Quality (951-1000)
        // ------------------------------------------------------------------
        root.put("perfBackend", player.graphicsBackend.name)
        root.put("perfTextureFormat", player.textureCompression.format)
        root.put("perfVramBefore", player.textureCompression.vramMbBefore.toDouble())
        root.put("perfVramAfter", player.textureCompression.vramMbAfter.toDouble())
        root.put("perfHaptics", player.haptics.enabled)
        root.put("perfHapticsIntensity", player.haptics.intensityPct.toDouble())
        root.put("perfHapticPulses", player.haptics.totalPulses)
        root.put("perfTargetFps", player.frameRate.targetFps)
        root.put("perfBatterySaver", player.frameRate.batterySaver)
        root.put("perfCappedFrames", player.frameRate.cappedFrames)
        root.put("perfTelemetryOverlay", player.perfTelemetry.overlayVisible)
        root.put("perfCloudBackupExports", player.jsonBackup.exportedCount)
        root.put("perfCloudBackupImports", player.jsonBackup.importedCount)
        root.put("perfBackupName", player.jsonBackup.lastExportName)
        root.put("perfBackupDay", player.jsonBackup.lastExportDay)
        root.put("perfPreserveEgl", player.eglContext.preserveContext)
        root.put("perfContextLost", player.eglContext.contextLostCount)
        root.put("perfContextRestored", player.eglContext.contextRestoredCount)
        root.put("perfAutoPauseEnabled", player.autoPause.enabled)
        root.put("perfAutoPauseCount", player.autoPause.pauseCount)
        root.put("perfAutoPauseBattery", player.autoPause.lowBatteryThresholdPct)
        root.put("perfThrottleEnabled", player.throttleProfile.inStationThrottleEnabled)
        root.put("perfStationFps", player.throttleProfile.stationFps)
        root.put("perfMenuFps", player.throttleProfile.menuFps)
        root.put("perfSpaceFps", player.throttleProfile.spaceFps)
        root.put("perfInsetLeft", player.safeInsets.insetLeftPx)
        root.put("perfInsetTop", player.safeInsets.insetTopPx)
        root.put("perfInsetRight", player.safeInsets.insetRightPx)
        root.put("perfInsetBottom", player.safeInsets.insetBottomPx)
        root.put("perfNotch", player.safeInsets.notchDetected)
        root.put("perfTalkBack", player.accessibility.talkBackEnabled)
        root.put("perfContrastMode", player.accessibility.contrastModeEnabled)
        root.put("perfLargeText", player.accessibility.largeTextEnabled)
        root.put("perfSchemaVersion", player.saveSchema.schemaVersion)
        root.put("perfSchemaMigrations", player.saveSchema.migrationsRun)
        root.put("perfSchemaRepaired", player.saveSchema.corruptedFieldsRepaired)
        root.put("perfBundleEnabled", player.packaging.bundleEnabled)
        root.put("perfR8Full", player.packaging.r8FullMode)
        root.put("perfSignedRelease", player.packaging.signedRelease)
        root.put("perfKeystoreAlias", player.packaging.keystoreAlias)
        root.put("perfCrashReporting", player.crashReporting.enabled)
        root.put("perfCrashCount", player.crashReporting.crashCount)
        root.put("perfCrashExported", player.crashReporting.logsExported)
        root.put("perfStreamUsageMb", player.assetStreaming.currentUsageMb.toDouble())
        root.put("perfStreamBudgetMb", player.assetStreaming.memoryBudgetMb.toDouble())
        root.put("perfShaderVendor", player.shaderCompat.vendor)
        root.put("perfShaderFallback", player.shaderCompat.precisionFallbackActive)
        root.put("perfSpatialGrid", player.spatialIndex.gridCells)
        root.put("perfSpatialObjects", player.spatialIndex.objectsIndexed)
        root.put("perfFixedHz", player.fixedTimestep.fixedHz)
        root.put("perfTotalPhysicsSteps", player.fixedTimestep.totalSteps)
        root.put("perfQuatRenormalisations", player.quaternionHygiene.renormalisations)
        // (#136, #137) Shared FSD cooldown and accumulated radiation survive a save, so
        // reloading cannot be used to skip a cooldown or clear a dose.
        root.put("physFsdCooldown", player.fsdCooldownSec.toDouble())
        root.put("physRadiationDose", player.radiationDose.toDouble())
        root.put("physLastImpact", player.lastImpactSpeedMps)
        root.put("perfStrictMode", player.strictMode.enabled)
        root.put("perfStrictBlocked", player.strictMode.violationsBlocked)
        root.put("perfLeakOpenHandles", player.leakAudit.openHandles)
        root.put("perfLeakFixed", player.leakAudit.leaksFixed)
        root.put("perfGyroCalibrated", player.gyroCalibration.calibrated)
        root.put("perfGyroDrift", player.gyroCalibration.driftDegPerSec.toDouble())
        root.put("perfMultiTouchMax", player.multiTouch.maxPointers)
        root.put("perfKdocCoverage", player.kdocCoverage.documentedSymbols)
        root.put("perfLowRam", player.lowMemoryGuard.deviceRamGb.toDouble())
        root.put("perfLowRamDowngrade", player.lowMemoryGuard.downgradeActive)
        root.put("perfThumbnails", player.thumbnailCache.registered)
        root.put("perfDebugConsole", player.debugConsole.enabled)
        root.put("perfFloatingShifts", player.floatingOrigin.shiftsPerformed)
        root.put("perfRtlChecks", player.rtlAudit.layoutsChecked)
        root.put("perfThermalLevel", player.thermalMonitor.statusLevel)
        root.put("perfThermalTemp", player.thermalMonitor.temperatureC.toDouble())
        root.put("perfStressRuns", player.stressTest.completedRuns)
        root.put("perfStressHours", player.stressTest.simulatedHours.toDouble())
        root.put("perfAppVersion", player.settingsHub.appVersion)
        root.put("perfUpdateChannel", player.settingsHub.updateChannel)
        root.put("perfDiagnosticsRuns", player.settingsHub.diagnosticsRuns)
        root.put("perfFramesSampled", player.perfFramesSampled)
        root.put("perfPauseEvents", player.perfPauseEvents)

        val perfGraphics = JSONObject().apply {
            put("quality", player.graphicsSettings.quality.name)
            put("shadows", player.graphicsSettings.shadowsEnabled)
            put("shadowSize", player.graphicsSettings.shadowMapSize)
            put("particles", player.graphicsSettings.particlesEnabled)
            put("particleBudget", player.graphicsSettings.particleBudget)
            put("postFx", player.graphicsSettings.postProcessing)
            put("bloom", player.graphicsSettings.bloomEnabled)
            put("motionBlur", player.graphicsSettings.motionBlurEnabled)
            put("skybox", player.graphicsSettings.skyboxDetail)
            put("texQuality", player.graphicsSettings.textureQuality)
            put("aniso", player.graphicsSettings.anisotropicFiltering)
            put("msaa", player.graphicsSettings.antiAliasingMsaa)
        }
        root.put("perfGraphics", perfGraphics)

        val perfSlotsArr = JSONArray()
        for (s in player.saveSlots) {
            perfSlotsArr.put(JSONObject().apply {
                put("index", s.index)
                put("labelAr", s.labelAr)
                put("labelEn", s.labelEn)
                put("used", s.used)
                put("day", s.day)
                put("credits", s.credits)
                put("level", s.level)
                put("sizeKb", s.sizeKb)
                put("savedAt", s.savedAtEpochSec)
            })
        }
        root.put("perfSaveSlots", perfSlotsArr)

        val perfHistoryArr = JSONArray()
        for (h in player.autoSaveHistory) {
            perfHistoryArr.put(JSONObject().apply {
                put("id", h.id)
                put("day", h.day)
                put("reasonAr", h.reasonAr)
                put("reasonEn", h.reasonEn)
                put("restored", h.restored)
                put("sizeKb", h.sizeKb)
            })
        }
        root.put("perfAutoSaveHistory", perfHistoryArr)

        val perfRestoreArr = JSONArray()
        for (r in player.restorePoints) {
            perfRestoreArr.put(JSONObject().apply {
                put("id", r.id)
                put("labelAr", r.labelAr)
                put("labelEn", r.labelEn)
                put("day", r.day)
                put("credits", r.credits)
                put("hull", r.hullPct.toDouble())
                put("reasonAr", r.reasonAr)
                put("reasonEn", r.reasonEn)
                put("used", r.used)
            })
        }
        root.put("perfRestorePoints", perfRestoreArr)

        val perfCrashArr = JSONArray()
        for (c in player.crashLogs) {
            perfCrashArr.put(JSONObject().apply {
                put("id", c.id)
                put("day", c.timestampDay)
                put("reasonAr", c.reasonAr)
                put("reasonEn", c.reasonEn)
                put("stack", c.stackSnippet)
                put("fatal", c.fatal)
                put("exported", c.exported)
            })
        }
        root.put("perfCrashLogs", perfCrashArr)

        val perfPacksArr = JSONArray()
        for (p in player.assetPacks) {
            perfPacksArr.put(JSONObject().apply {
                put("id", p.id)
                put("nameAr", p.nameAr)
                put("nameEn", p.nameEn)
                put("sizeMb", p.sizeMb.toDouble())
                put("installed", p.installed)
                put("downloadable", p.downloadable)
                put("pct", p.downloadPct.toDouble())
                put("version", p.version)
            })
        }
        root.put("perfAssetPacks", perfPacksArr)

        val perfTestsArr = JSONArray()
        for (t in player.testSuites) {
            perfTestsArr.put(JSONObject().apply {
                put("id", t.id)
                put("nameAr", t.nameAr)
                put("nameEn", t.nameEn)
                put("kind", t.kind)
                put("tests", t.tests)
                put("passed", t.passed)
                put("failed", t.failed)
            })
        }
        root.put("perfTestSuites", perfTestsArr)

        val perfAssetsArr = JSONArray()
        for (a in player.assetValidations) {
            perfAssetsArr.put(JSONObject().apply {
                put("asset", a.asset)
                put("lod", a.hasLod)
                put("axis", a.axisConventionOk)
                put("winding", a.balancedWinding)
                put("triangles", a.triangles)
            })
        }
        root.put("perfAssetValidations", perfAssetsArr)

        val perfLodArr = JSONArray()
        for (l in player.lodTiers) {
            perfLodArr.put(JSONObject().apply {
                put("family", l.meshFamily)
                put("tiers", l.tierCount)
                put("active", l.activeTier)
                put("full", l.fullTriangles)
                put("drawn", l.drawnTriangles)
            })
        }
        root.put("perfLod", perfLodArr)

        val perfLayoutArr = JSONArray()
        for (l in player.aspectLayouts) {
            perfLayoutArr.put(JSONObject().apply {
                put("ratio", l.ratioLabel)
                put("width", l.widthDp)
                put("height", l.heightDp)
                put("hudScale", l.hudScale.toDouble())
                put("columns", l.columns)
                put("foldable", l.foldable)
                put("passed", l.passed)
            })
        }
        root.put("perfAspectLayouts", perfLayoutArr)

        val perfLocaleArr = JSONArray()
        for (l in player.localisationAudit) {
            perfLocaleArr.put(JSONObject().apply {
                put("key", l.key)
                put("ar", l.hasArabic)
                put("en", l.hasEnglish)
                put("mixed", l.mixedScript)
                put("verified", l.verified)
            })
        }
        root.put("perfLocaleAudit", perfLocaleArr)

        // ------------------------------------------------------------------
        // Section 19: Multiplayer & Cloud Services (901-950)
        // ------------------------------------------------------------------
        root.put("netOnline", player.networkOnline)
        root.put("netTransport", player.netTransport.name)
        root.put("netPrivacy", player.sessionPrivacy.name)
        root.put("netSessionCode", player.sessionCode)
        root.put("netCrossPlay", player.crossPlayEnabled)
        root.put("netSolo", player.soloMode)
        root.put("netShareDisc", player.shareDiscoveriesAnonymously)
        root.put("netBeaconsDropped", player.beaconsDropped)
        root.put("netTradesCompleted", player.tradesCompleted)
        root.put("netRescuesAnswered", player.rescuesAnswered)
        root.put("netChatUnread", player.chatUnread)
        root.put("netChatTranslations", player.chatTranslations)
        root.put("netDuelsWon", player.duelsWon)
        root.put("netLanSessions", player.lanSessions)
        root.put("netLanHost", player.lanHost)
        root.put("netEconomyStations", player.economySyncedStations)
        root.put("netPriceReports", player.priceReportsSent)
        root.put("netExpeditionJoins", player.expeditionJoins)
        root.put("netCoordinatesShared", player.coordinatesShared)
        root.put("netPollVotes", player.pollVotes)
        root.put("netDropsClaimed", player.dropsClaimed)
        root.put("netProbesDeployed", player.probesDeployed)
        root.put("netSquadInvites", player.squadInvites)
        root.put("netOpenPlayCount", player.openPlayEncountered)
        root.put("netOpenPlayGreetings", player.openPlayGreetings)
        root.put("netGhostShips", player.netGhostShips)
        root.put("netGhostReplays", player.ghostReplaysSaved)
        root.put("netPowerplayMoves", player.powerplayMoves)
        root.put("netCloudPush", player.cloudPushCount)
        root.put("netCloudLastSync", player.lastCloudSyncDay)
        root.put("netCloudConflicts", player.cloudConflictCount)
        root.put("netLeaderboardRank", player.leaderboardRank)
        root.put("netSessionSeconds", player.sessionSeconds.toDouble())
        root.put("netAntiCheatFlags", player.antiCheatFlags)
        root.put("netMulticrewSeat", player.multicrewSeat)
        root.put("netMulticrewPilot", player.multicrewPilot)

        val netSquad = JSONObject().apply {
            put("nameAr", player.squadron.nameAr)
            put("nameEn", player.squadron.nameEn)
            put("tag", player.squadron.tag)
            put("emblem", player.squadron.emblem)
            put("members", player.squadron.members)
            put("online", player.squadron.onlineMembers)
            put("foundedDay", player.squadron.foundedDay)
            put("treasury", player.squadron.treasuryCredits)
            put("treasuryMetals", player.squadron.treasuryMetals)
            put("goalAr", player.squadron.goalAr)
            put("goalEn", player.squadron.goalEn)
            put("goalPct", player.squadron.goalPct.toDouble())
            put("reputation", player.squadron.reputation)
            put("invitesSent", player.squadron.invitesSent)
            put("invitesAccepted", player.squadron.invitesAccepted)
        }
        root.put("netSquadron", netSquad)

        val netSquadSystems = JSONArray()
        for (s in player.squadron.protectedSystems) netSquadSystems.put(s)
        root.put("netProtectedSystems", netSquadSystems)

        root.put("netCarrierOwned", player.carrier.owned)
        root.put("netCarrierNameAr", player.carrier.nameAr)
        root.put("netCarrierNameEn", player.carrier.nameEn)
        root.put("netCarrierTritium", player.carrier.tritiumTons)
        root.put("netCarrierJumps", player.carrier.jumpsMade)
        root.put("netCarrierCredits", player.carrier.creditsInvested)
        root.put("netCarrierMetals", player.carrier.metalsDonated)

        val netPilotsArr = JSONArray()
        for (p in player.netPilots) {
            netPilotsArr.put(JSONObject().apply {
                put("id", p.id)
                put("callsign", p.callsign)
                put("hullAr", p.hullAr)
                put("hullEn", p.hullEn)
                put("latency", p.latencyMs)
                put("roleAr", p.roleAr)
                put("roleEn", p.roleEn)
                put("host", p.isHost)
                put("friend", p.isFriend)
                put("seat", p.inMulticrewSeat)
            })
        }
        root.put("netPilots", netPilotsArr)

        val netFriendsArr = JSONArray()
        for (f in player.friends) {
            netFriendsArr.put(JSONObject().apply {
                put("id", f.id)
                put("callsign", f.callsign)
                put("online", f.online)
                put("blocked", f.blocked)
                put("lastSeen", f.lastSeenDay)
            })
        }
        root.put("netFriends", netFriendsArr)

        val netWingMissionsArr = JSONArray()
        for (m in player.wingMissions) {
            netWingMissionsArr.put(JSONObject().apply {
                put("id", m.id)
                put("titleAr", m.titleAr)
                put("titleEn", m.titleEn)
                put("required", m.requiredPilots)
                put("joined", m.joinedPilots)
                put("progress", m.progressPct.toDouble())
                put("reward", m.rewardCredits)
                put("completed", m.completed)
                put("capital", m.isCapitalShipHunt)
                put("bossHull", m.bossHullRemaining)
            })
        }
        root.put("netWingMissions", netWingMissionsArr)

        val netArenaArr = JSONArray()
        for (a in player.arenaMatches) {
            netArenaArr.put(JSONObject().apply {
                put("id", a.id)
                put("nameAr", a.nameAr)
                put("nameEn", a.nameEn)
                put("mode", a.mode)
                put("max", a.maxPilots)
                put("rounds", a.roundsPlayed)
                put("wins", a.wins)
                put("losses", a.losses)
                put("best", a.bestTimeSec.toDouble())
                put("points", a.rankedPoints)
            })
        }
        root.put("netArena", netArenaArr)

        val netCloudArr = JSONArray()
        for (c in player.cloudSaves) {
            netCloudArr.put(JSONObject().apply {
                put("id", c.id)
                put("deviceAr", c.deviceAr)
                put("deviceEn", c.deviceEn)
                put("day", c.lastSyncDay)
                put("size", c.sizeKb)
                put("version", c.version)
                put("auto", c.autoSync)
                put("conflict", c.conflict)
                put("remote", c.remoteOnly)
            })
        }
        root.put("netCloudSaves", netCloudArr)

        val netLeaderboardArr = JSONArray()
        for (e in player.leaderboard) {
            netLeaderboardArr.put(JSONObject().apply {
                put("id", e.id)
                put("board", e.boardId)
                put("callsign", e.callsign)
                put("score", e.score)
                put("displayAr", e.displayAr)
                put("displayEn", e.displayEn)
                put("build", e.shipBuild)
                put("ship", e.shipName)
                put("player", e.isPlayer)
                put("day", e.day)
            })
        }
        root.put("netLeaderboard", netLeaderboardArr)

        val netClaimsArr = JSONArray()
        for (c in player.firstDiscoveryClaims) {
            netClaimsArr.put(JSONObject().apply {
                put("bodyId", c.bodyId)
                put("bodyAr", c.bodyNameAr)
                put("bodyEn", c.bodyNameEn)
                put("discoverer", c.firstDiscoverer)
                put("day", c.dayClaimed)
                put("player", c.isPlayer)
            })
        }
        root.put("netClaims", netClaimsArr)

        val netBeaconsArr = JSONArray()
        for (b in player.ghostBeacons) {
            netBeaconsArr.put(JSONObject().apply {
                put("id", b.id)
                put("author", b.authorCallsign)
                put("textAr", b.textAr)
                put("textEn", b.textEn)
                put("seed", b.systemSeed)
                put("kind", b.kind)
                put("read", b.read)
                put("age", b.ageDays)
            })
        }
        root.put("netBeacons", netBeaconsArr)

        val netTradesArr = JSONArray()
        for (t in player.tradeOffers) {
            netTradesArr.put(JSONObject().apply {
                put("id", t.id)
                put("partner", t.partnerCallsign)
                put("offer", t.offerCredits)
                put("request", t.requestCredits)
                put("accepted", t.accepted)
                put("declined", t.declined)
                put("day", t.day)
            })
        }
        root.put("netTrades", netTradesArr)

        val netBountiesArr = JSONArray()
        for (b in player.playerBounties) {
            netBountiesArr.put(JSONObject().apply {
                put("id", b.id)
                put("criminal", b.criminalCallsign)
                put("amount", b.amountCredits)
                put("reasonAr", b.reasonAr)
                put("reasonEn", b.reasonEn)
                put("postedBy", b.postedBy)
                put("claimed", b.claimed)
                put("day", b.dayPosted)
                put("expires", b.expiresDay)
            })
        }
        root.put("netBounties", netBountiesArr)

        val netGoalsArr = JSONArray()
        for (g in player.communityGoals) {
            netGoalsArr.put(JSONObject().apply {
                put("id", g.id)
                put("titleAr", g.titleAr)
                put("titleEn", g.titleEn)
                put("target", g.globalTarget)
                put("progress", g.globalProgress)
                put("participants", g.participantCount)
                put("mine", g.playerContribution)
                put("tier", g.tier)
                put("completed", g.completed)
            })
        }
        root.put("netGoals", netGoalsArr)

        val netExpeditionsArr = JSONArray()
        for (e in player.expeditions) {
            netExpeditionsArr.put(JSONObject().apply {
                put("id", e.id)
                put("nameAr", e.nameAr)
                put("nameEn", e.nameEn)
                put("waypoints", e.waypoints)
                put("joined", e.pilotsJoined)
                put("current", e.currentWaypoint)
                put("launched", e.launched)
                put("completed", e.completed)
                put("distance", e.distanceLy.toDouble())
            })
        }
        root.put("netExpeditions", netExpeditionsArr)

        val netProbesArr = JSONArray()
        for (p in player.scoutProbes) {
            netProbesArr.put(JSONObject().apply {
                put("id", p.id)
                put("owner", p.ownerCallsign)
                put("deployed", p.deployed)
                put("sectorAr", p.sectorAr)
                put("sectorEn", p.sectorEn)
                put("decoded", p.decodedBodies)
                put("battery", p.batteryPct.toDouble())
                put("shared", p.sharedWithTeam)
            })
        }
        root.put("netProbes", netProbesArr)

        val netScenariosArr = JSONArray()
        for (c in player.customScenarios) {
            netScenariosArr.put(JSONObject().apply {
                put("id", c.id)
                put("nameAr", c.nameAr)
                put("nameEn", c.nameEn)
                put("author", c.authorCallsign)
                put("difficulty", c.difficulty)
                put("likes", c.likes)
                put("downloads", c.downloads)
                put("published", c.published)
                put("plays", c.playCount)
            })
        }
        root.put("netScenarios", netScenariosArr)

        val netCoop = JSONObject().apply {
            put("supply", player.coopStats.supplyUnits)
            put("protection", player.coopStats.protectionMissions)
            put("discovery", player.coopStats.discoveriesShared)
            put("rescue", player.coopStats.rescuesAssisted)
            put("healing", player.coopStats.healingGiven)
            put("xp", player.coopStats.totalXpAwarded)
        }
        root.put("netCoop", netCoop)

        val netConduct = JSONObject().apply {
            put("score", player.conduct.scorePct.toDouble())
            put("good", player.conduct.goodRatings)
            put("bad", player.conduct.badRatings)
            put("filed", player.conduct.reportsFiled)
            put("against", player.conduct.reportsAgainst)
            put("revoked", player.conduct.dockingPrivilegesRevoked)
            put("commendations", player.conduct.commendations)
        }
        root.put("netConduct", netConduct)

        root.put("netNotifyEnabled", player.notifications.enabled)
        root.put("netNotifyQuiet", player.notifications.quietHours)
        root.put("netVoiceEnabled", player.voiceChannel.enabled)
        root.put("netVoiceRange", player.voiceChannel.rangeMeters.toDouble())
        root.put("netVoiceGate", player.voiceChannel.noiseGatePct.toDouble())
        root.put("netPortalEnabled", player.webPortal.enabled)
        root.put("netPortalUrl", player.webPortal.url)
        root.put("netPortalViews", player.webPortal.views)
        root.put("netPlayGamesSigned", player.playGames.signedIn)
        root.put("netPlayGamesTag", player.playGames.gamerTag)
        root.put("netPlayGamesSync", player.playGames.achievementSyncPct.toDouble())
        root.put("netSpectatorActive", player.spectatorDrone.active)
        root.put("netSpectatorTarget", player.spectatorDrone.targetCallsign)
        root.put("netSpectatorMode", player.spectatorDrone.mode)

        // ------------------------------------------------------------------
        // Section 18: Progression, Skills, Reputation & Achievements (851-900)
        // ------------------------------------------------------------------
        root.put("prgSkillPoints", player.skillPoints)
        root.put("prgSkillSpent", player.skillPointsSpent)
        root.put("prgKarma", player.karma)
        root.put("prgAlignment", player.alignment.name)
        root.put("prgMode", player.progressionMode.name)
        root.put("prgIronLives", player.ironmanLives)
        root.put("prgIronDeaths", player.ironmanDeaths)
        root.put("prgCombatRank", player.combatRankIndex)
        root.put("prgTradeRank", player.tradeRankIndex)
        root.put("prgExplorerRank", player.explorerRankIndex)
        root.put("prgCombatXp", player.combatRankXp)
        root.put("prgTradeXp", player.tradeRankXp)
        root.put("prgExplorerXp", player.explorerRankXp)
        root.put("prgRankUps", player.rankUpsTotal)
        root.put("prgEliteHorizon", player.eliteHorizonCelebrated)
        root.put("prgSkillsTotal", player.skillsUnlockedTotal)
        root.put("prgCodexCount", player.codexEntriesDiscovered)
        root.put("prgStarterPack", player.starterPack.name)
        root.put("prgEquippedTitle", player.equippedTitleId)
        root.put("prgOrnament", player.equippedOrnamentId)
        root.put("prgResearchPts", player.research.points)
        root.put("prgResearchTotal", player.research.totalEarned)
        root.put("prgLabLevel", player.research.labLevel)
        root.put("prgCrewHired", player.crewHired)
        root.put("prgCrewLost", player.crewLost)
        root.put("prgDailyDay", player.dailyChallengeDay)
        root.put("prgDailyDone", player.dailyChallengeDone)
        root.put("prgDirectiveWeek", player.directiveWeek)
        root.put("prgPrestigeLv", player.prestige.prestigeLevel)
        root.put("prgPrestigeDanger", player.prestige.dangerMultiplier.toDouble())
        root.put("prgFireworks", player.fireworksShown)
        root.put("prgAchChecked", player.achievementsChecked)
        root.put("prgCallsign", player.callsignState.callsign)
        root.put("prgCallsignScans", player.callsignState.scansRecognised)
        root.put("prgIronStreak", player.ironStreak.currentStreak)
        root.put("prgIronBest", player.ironStreak.bestStreak)
        root.put("prgDossierSign", player.dossier.callsign)
        root.put("prgDossierBioAr", player.dossier.bioAr)
        root.put("prgDossierBioEn", player.dossier.bioEn)
        root.put("prgShipName", player.shipRegistration.shipName)
        root.put("prgShipReg", player.shipRegistration.registrationId)
        root.put("prgShipRenames", player.shipRegistration.renameCount)
        root.put("prgMenuTheme", player.menuTheme.currentThemeId)
        root.put("prgStationBuilt", player.fleetHangar.stationBuilt)
        root.put("prgStationDonated", player.stationFunding.creditsDonated)
        root.put("prgStationFunded", player.stationFunding.stationsFunded)
        root.put("prgCertEarned", player.certificate.earned)
        root.put("prgCertCorners", player.certificate.cornersVisited)
        root.put("prgCertCentre", player.certificate.centreVisited)
        root.put("prgThreatBase", player.threatScaling.basePirateLevel)

        val prgSkillArr = JSONArray()
        for (n in player.skillNodes) {
            prgSkillArr.put(JSONObject().apply {
                put("id", n.id)
                put("spent", n.spentPoints)
                put("unlocked", n.unlocked)
            })
        }
        root.put("prgSkills", prgSkillArr)

        val prgAchArr = JSONArray()
        for (a in player.achievements) {
            prgAchArr.put(JSONObject().apply {
                put("id", a.id)
                put("prog", a.progress)
                put("unlocked", a.unlocked)
                put("day", a.unlockedDay)
            })
        }
        root.put("prgAchievements", prgAchArr)

        val prgTitleArr = JSONArray()
        for (t in player.honorTitles) {
            prgTitleArr.put(JSONObject().apply {
                put("id", t.id)
                put("earned", t.earned)
            })
        }
        root.put("prgTitles", prgTitleArr)

        val prgCrewArr = JSONArray()
        for (c in player.crew) {
            prgCrewArr.put(JSONObject().apply {
                put("id", c.id)
                put("nameAr", c.nameAr)
                put("nameEn", c.nameEn)
                put("role", c.role.name)
                put("pilot", c.skillPiloting)
                put("eng", c.skillEngineering)
                put("gun", c.skillGunnery)
                put("sci", c.skillScience)
                put("lvl", c.level)
                put("xp", c.xp)
                put("salary", c.salaryPerDay)
                put("loyalty", c.loyaltyPct.toDouble())
                put("lost", c.lost)
            })
        }
        root.put("prgCrew", prgCrewArr)

        val prgMasteryArr = JSONArray()
        for (m in player.shipMasteries) {
            prgMasteryArr.put(JSONObject().apply {
                put("hull", m.hull.name)
                put("xp", m.masteryXp)
                put("rank", m.rank)
                put("decal", m.decalUnlocked)
                put("paint", m.paintUnlocked)
                put("engine", m.engineTintUnlocked)
            })
        }
        root.put("prgMasteries", prgMasteryArr)

        val prgCodexArr = JSONArray()
        for (c in player.codexCategories) {
            prgCodexArr.put(JSONObject().apply {
                put("id", c.id)
                put("found", c.discoveredEntries)
            })
        }
        root.put("prgCodex", prgCodexArr)

        // (§7, #625, #626) Which codex pages were unlocked, so the text is still readable
        // after a reload instead of reverting to a bare counter.
        val codexIdsArr = JSONArray()
        for (id in player.discoveredCodexIds) codexIdsArr.put(id)
        root.put("s7CodexIds", codexIdsArr)

        // (§7, #621, #687, #668) Glyphs, the journal and solved riddles are progress too.
        val glyphsArr = JSONArray()
        for (id in player.learnedGlyphs) glyphsArr.put(id)
        root.put("s7Glyphs", glyphsArr)
        val solvedArr = JSONArray()
        for (id in player.solvedRiddles) solvedArr.put(id)
        root.put("s7Riddles", solvedArr)
        val journalArr = JSONArray()
        for (e in player.journal) {
            journalArr.put(JSONObject().apply {
                put("day", e.day)
                put("kind", e.kind.name)
                put("ar", e.textAr)
                put("en", e.textEn)
            })
        }
        root.put("s7Journal", journalArr)
        root.put("s7Rival", player.rivalEncounters)
        root.put("s7Deaths", player.deathCount)
        root.put("s7News", player.lastNewsId)

        val prgMilestoneArr = JSONArray()
        for (m in player.milestones) {
            prgMilestoneArr.put(JSONObject().apply {
                put("id", m.id)
                put("cur", m.currentValue)
                put("reached", m.reached)
            })
        }
        root.put("prgMilestones", prgMilestoneArr)

        val prgPresetArr = JSONArray()
        for (p in player.loadoutPresets) {
            prgPresetArr.put(JSONObject().apply {
                put("id", p.id)
                put("nameAr", p.nameAr)
                put("nameEn", p.nameEn)
                put("hull", p.hull.name)
                put("weapon", p.weaponProfile)
                put("utility", p.utilityProfile)
                put("cargo", p.cargoProfile)
            })
        }
        root.put("prgPresets", prgPresetArr)

        val prgRelicArr = JSONArray()
        for (r in player.prestige.relicsKept) prgRelicArr.put(r)
        root.put("prgRelics", prgRelicArr)

        val prgTrophyArr = JSONArray()
        for (t in player.cockpitTrophies) {
            prgTrophyArr.put(JSONObject().apply {
                put("id", t.id)
                put("nameAr", t.nameAr)
                put("nameEn", t.nameEn)
                put("boss", t.bossName)
            })
        }
        root.put("prgTrophies", prgTrophyArr)

        val prgWeaponArr = JSONArray()
        for ((k, v) in player.weaponDiversity.weaponUseCounts) {
            prgWeaponArr.put(JSONObject().apply {
                put("id", k)
                put("uses", v)
            })
        }
        root.put("prgWeapons", prgWeaponArr)

        // ------------------------------------------------------------------
        // Section 17: UI, Gameplay Flow & Controls (801-850)
        // ------------------------------------------------------------------
        root.put("uiScheme", player.controlScheme.name)
        root.put("uiProfileId", player.activeControlProfileId)
        root.put("uiGyroSens", player.gyroSensitivityPct)
        root.put("uiInvertY", player.invertYAxis)
        root.put("uiPitchCurve", player.pitchCurvePct)
        root.put("uiYawCurve", player.yawCurvePct)
        root.put("uiRollCurve", player.rollCurvePct)
        root.put("uiDeadzone", player.gamepadDeadzonePct)
        root.put("uiGamepad", player.gamepadConnected)
        root.put("uiTimeWarp", player.timeWarpFactor)
        root.put("uiFov", player.fovDegrees)
        root.put("uiCameraRig", player.cameraRigMode.name)
        root.put("uiOrbitYaw", player.orbitYawRad)
        root.put("uiOrbitPitch", player.orbitPitchRad)
        root.put("uiOrbitDist", player.orbitDistance)
        root.put("uiColorblind", player.colorblindMode.name)
        root.put("uiTextScale", player.textScalePreset.name)
        root.put("uiReduceFlicker", player.reduceFlicker)
        root.put("uiReduceShake", player.reduceScreenShake)
        root.put("uiHudOpacity", player.hudOpacityPct)
        root.put("uiHudScale", player.hudScalePct)
        root.put("uiCleanHud", player.cleanHudActive)
        root.put("uiFoldable", player.foldableLayoutEnabled)
        root.put("uiPowerPreset", player.powerPreset.name)
        root.put("uiAcademyActive", player.academyActive)
        root.put("uiAcademyIndex", player.academyIndex)
        root.put("uiAcademyDone", player.academyCompleted)
        root.put("uiTapLocks", player.tapLocks)
        root.put("uiRoutes", player.routePlansComputed)
        root.put("uiWarped", player.timesWarped)
        root.put("uiToastsShown", player.hudToastsShown)
        root.put("uiTips", player.loadingTipCount)
        root.put("uiMissileCams", player.missileCamShots)
        root.put("uiKills", player.careerStats.shipsDestroyed)
        root.put("uiJumps", player.careerStats.jumpsMade)
        root.put("uiMined", player.careerStats.asteroidsMined)
        root.put("uiTopSpeed", player.careerStats.topSpeedMs)
        root.put("uiDistanceLy", player.careerStats.distanceLy)
        root.put("uiMissionsDone", player.careerStats.missionsCompleted)
        root.put("uiMapStarKind", player.mapFilter.starKindFilter)
        root.put("uiMapEconomy", player.mapFilter.economyFilter)
        root.put("uiMapSecurity", player.mapFilter.securityFilter)
        root.put("uiMapUnexplored", player.mapFilter.unexploredOnly)
        root.put("uiMapZoom", player.mapCamera.zoom)
        root.put("uiMapYaw", player.mapCamera.yawRad)
        root.put("uiMapPitch", player.mapCamera.pitchRad)
        val uiProfileArr = JSONArray()
        for (prof in player.controlProfiles) {
            val o = JSONObject()
            o.put("id", prof.id)
            o.put("nameAr", prof.nameAr)
            o.put("nameEn", prof.nameEn)
            o.put("scheme", prof.scheme.name)
            o.put("sens", prof.sensitivityPct)
            o.put("deadzone", prof.deadzonePct)
            o.put("invertY", prof.invertY)
            o.put("pitch", prof.pitchCurvePct)
            o.put("yaw", prof.yawCurvePct)
            o.put("roll", prof.rollCurvePct)
            o.put("hudScale", prof.hudScalePct)
            o.put("hudOpacity", prof.hudOpacityPct)
            o.put("thumbs", prof.thumbsBothSides)
            uiProfileArr.put(o)
        }
        root.put("uiProfiles", uiProfileArr)
        val uiHudArr = JSONArray()
        for (el in player.hudElements) {
            val o = JSONObject()
            o.put("id", el.id)
            o.put("x", el.xPct)
            o.put("y", el.yPct)
            o.put("scale", el.scalePct)
            o.put("opacity", el.opacityPct)
            o.put("visible", el.visible)
            uiHudArr.put(o)
        }
        root.put("uiHudElements", uiHudArr)
        val uiTrailArr = JSONArray()
        for (t in player.historicTrail.take(60)) {
            val o = JSONObject()
            o.put("seed", t.seed)
            o.put("nameAr", t.nameAr)
            o.put("nameEn", t.nameEn)
            o.put("x", t.pos.x)
            o.put("y", t.pos.y)
            o.put("z", t.pos.z)
            o.put("day", t.dayVisited)
            uiTrailArr.put(o)
        }
        root.put("uiTrail", uiTrailArr)

        // ------------------------------------------------------------------
        // Section 16: Audio, Music & Sound Mixing (751-800)
        // ------------------------------------------------------------------
        root.put("audMaster", player.masterVolumePct)
        root.put("audMusic", player.musicVolumePct)
        root.put("audSfx", player.sfxVolumePct)
        root.put("audAi", player.shipAiVolumePct)
        root.put("audAmb", player.ambienceVolumePct)
        root.put("audRadio", player.radioVolumePct)
        root.put("audUi", player.uiVolumePct)
        root.put("audMuted", player.audioMuted)
        root.put("audOutput", player.audioOutputMode.name)
        root.put("audNight", player.nightModeAudio)
        root.put("audDynRange", player.dynamicRangePct)
        root.put("audVacuumRealism", player.vacuumRealismEnabled)
        root.put("audMuffled", player.vacuumMuffledActive)
        root.put("audMood", player.musicDirector.mood.name)
        root.put("audMoodTarget", player.musicDirector.targetMood.name)
        root.put("audIntensity", player.musicDirector.intensityPct)
        root.put("audBpm", player.musicDirector.bpm)
        root.put("audTracks", player.musicDirector.tracksPlayed)
        root.put("audStingers", player.musicDirector.stingersTriggered)
        root.put("audRadioPlaying", player.radioPlaying)
        root.put("audRadioOpen", player.radioPlayerOpen)
        root.put("audRadioStation", player.radioStationIndex)
        root.put("audRadioTrack", player.currentRadioTrackIndex)
        root.put("audRadioPlayed", player.radioTracksPlayed)
        root.put("audStationsHeard", player.radioStationsHeard.joinToString(","))
        root.put("audSignalsDecoded", player.signalsDecoded)
        root.put("audMorseHeard", player.morseBurstsHeard)
        root.put("audCreaks", player.hullCreaks)
        root.put("audCreaksOn", player.hullCreaksEnabled)
        root.put("audShieldCrackles", player.shieldCrackles)
        root.put("audDoppler", player.dopplerFlyBys)
        root.put("audUiVoices", player.uiVoicesPlayed)
        root.put("audLevelUps", player.levelUpsCelebrated)
        root.put("audPowerSeqs", player.powerSequencesPlayed)
        root.put("audHeatSinks", player.heatSinkEjects)
        root.put("audProximityBeeps", player.proximityBeeps)
        root.put("audSonicBooms", player.sonicBooms)
        root.put("audThunders", player.thundersHeard)
        root.put("audIonStorms", player.ionStormsHeard)
        root.put("audScoops", player.fuelScoopWhooshes)
        root.put("audClamps", player.dockingClampsPlayed)
        root.put("audAirlocks", player.airlockSeals)
        root.put("audEngineChanges", player.engineVoiceChanges)
        root.put("audPressurised", player.cockpitPressurised)
        val audSignalArr = JSONArray()
        for (sig in player.signalIntercepts.take(30)) {
            val o = JSONObject()
            o.put("id", sig.id)
            o.put("kind", sig.kind.name)
            o.put("strength", sig.strengthPct)
            o.put("pattern", sig.pattern)
            o.put("srcAr", sig.sourceDescAr)
            o.put("srcEn", sig.sourceDescEn)
            o.put("decoded", sig.decoded)
            audSignalArr.put(o)
        }
        root.put("audSignalList", audSignalArr)

        // ------------------------------------------------------------------
        // Section 15: Graphics, Visual Effects & Engine (701-750)
        // ------------------------------------------------------------------
        root.put("gfxQuality", player.renderQuality.name)
        root.put("gfxLaser", player.laserColour.name)
        root.put("gfxPbr", player.pbrEnabled)
        root.put("gfxNormal", player.normalMapsEnabled)
        root.put("gfxAo", player.ambientOcclusionPct)
        root.put("gfxMetallic", player.metallicPct)
        root.put("gfxRoughness", player.roughnessPct)
        root.put("gfxShadows", player.shadowsEnabled)
        root.put("gfxCascades", player.shadowCascades)
        root.put("gfxEmissive", player.emissiveThrustersPct)
        root.put("gfxReverseZ", player.reverseZEnabled)
        root.put("gfxMsaa", player.msaaEnabled)
        root.put("gfxFxaa", player.fxaaEnabled)
        root.put("gfxTess", player.adaptiveTessellationPct)
        root.put("gfxBloom", player.postProcess.bloomStrength)
        root.put("gfxFlare", player.postProcess.lensFlareIntensity)
        root.put("gfxAnamorphic", player.postProcess.anamorphicStreak)
        root.put("gfxVignette", player.postProcess.vignette)
        root.put("gfxGrain", player.postProcess.filmGrain)
        root.put("gfxChromatic", player.postProcess.chromaticAberration)
        root.put("gfxDof", player.postProcess.depthOfField)
        root.put("gfxAces", player.toneMapping.acesEnabled)
        root.put("gfxExposure", player.toneMapping.exposure)
        root.put("gfxAutoExposure", player.toneMapping.autoExposureEnabled)
        root.put("gfxHdr", player.toneMapping.hdr10Enabled)
        root.put("gfxWide", player.toneMapping.wideColorGamut)
        root.put("gfxFrost", player.cockpitGlass.frostPct)
        root.put("gfxCrack", player.cockpitGlass.crackPct)
        root.put("gfxIce", player.cockpitGlass.iceBuildUpPct)
        root.put("gfxCondensation", player.cockpitGlass.condensationPct)
        root.put("gfxProbeIntensity", player.reflectionProbe.intensity)
        root.put("gfxFoil", player.reflectionProbe.goldFoilBoost)
        root.put("gfxNebulaDensity", player.volumetric.nebulaDensityPct)
        root.put("gfxGodRays", player.volumetric.godRayStrengthPct)
        root.put("gfxShafts", player.volumetric.lightShaftsEnabled)
        root.put("gfxPilotVisible", player.cockpitPresentation.pilotVisible)
        root.put("gfxDiegetic", player.cockpitPresentation.diegeticHudEnabled)
        root.put("gfxFlicker", player.cockpitPresentation.displayFlickerPct)
        root.put("gfxShockwaves", player.shockwavesSpawned)
        root.put("gfxRipples", player.shieldRipplesSpawned)
        root.put("gfxArcs", player.lightningArcsSpawned)
        root.put("gfxGrids", player.scanGridsDrawn)
        root.put("gfxDecals", player.scorchDecalsApplied)
        root.put("gfxDebris", player.debrisSpawned)
        root.put("gfxSparks", player.sparksEmitted)
        root.put("gfxHyperspace", player.hyperspaceEntries)
        root.put("gfxCracks", player.cockpitCracksSuffered)
        root.put("gfxFrostEvents", player.frostEvents)
        root.put("gfxIceMelts", player.iceMeltEvents)
        root.put("gfxChromPulses", player.chromaticPulses)
        root.put("gfxScreenshots", player.screenshotsTaken)
        root.put("gfxLasers", player.laserPresetsUnlocked.joinToString(",") { it.name })
        val gfxDebrisArr = JSONArray()
        for (d in player.floatingDebris.take(120)) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("x", d.pos.x)
            o.put("y", d.pos.y)
            o.put("z", d.pos.z)
            o.put("vx", d.vel.x)
            o.put("vy", d.vel.y)
            o.put("vz", d.vel.z)
            o.put("size", d.sizeMeters)
            o.put("life", d.lifeSeconds)
            o.put("glow", d.isGlowing)
            gfxDebrisArr.put(o)
        }
        root.put("gfxDebrisList", gfxDebrisArr)
        val gfxDecalArr = JSONArray()
        for (d in player.surfaceDecals.take(60)) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("target", d.targetId)
            o.put("kindAr", d.kindAr)
            o.put("kindEn", d.kindEn)
            o.put("opacity", d.opacity)
            o.put("fade", d.fadePerSecond)
            gfxDecalArr.put(o)
        }
        root.put("gfxDecalList", gfxDecalArr)

        // ------------------------------------------------------------------
        // Section 14: Story, Narrative & Branching Missions (651-700)
        // ------------------------------------------------------------------
        root.put("styPath", player.storyPath.name)
        root.put("styChapter", player.storyChapterIndex)
        root.put("styCompleted", player.storyChaptersCompleted)
        root.put("styHonour", player.storyHonourPoints)
        root.put("styCinematics", player.storyCinematicsPlayed)
        root.put("styPrologue", player.prologueSeen)
        root.put("styEndless", player.endlessModeUnlocked)
        root.put("styFlashbacks", player.flashbacksSeen)
        root.put("styBlackBoxes", player.blackBoxesRecovered)
        root.put("styGenShips", player.generationShipsFound)
        root.put("styRumorsInv", player.rumorsInvestigated)
        root.put("styRumorsClaimed", player.rumorsClaimed)
        root.put("styContracts", player.contractsCompletedTotal)
        root.put("styBetrayals", player.contractsBetrayedTotal)
        root.put("styEscorts", player.escortsCompleted)
        root.put("styStealth", player.stealthMissionsDone)
        root.put("styEvac", player.evacuationMissionsDone)
        root.put("styWaves", player.waveDefenseWaves)
        root.put("styAssassinations", player.assassinationsTimed)
        root.put("styDeliveries", player.deliveriesOnTime)
        root.put("styVip", player.vipTransportsDone)
        root.put("styPrototypes", player.prototypesTested)
        root.put("stySatellites", player.satellitesRecovered)
        root.put("styEcology", player.ecologyProjectsDone)
        root.put("styArchaeology", player.archaeologySitesRestored)
        root.put("styCiphers", player.cipherLocksOpened)
        root.put("styEncounters", player.encounterCount)
        root.put("styAmbushes", player.ambushesSurvived)
        root.put("styCompanionPts", player.companionLoyaltyPoints)
        root.put("styKeysFound", player.ancientKeys.keysFound)
        root.put("styGlyphs", player.ancientKeys.glyphsDecoded)
        root.put("styGateCoords", player.ancientKeys.gateCoordinatesKnown)
        root.put("styCrisisKind", player.crisisState.kind.name)
        root.put("styCrisisActive", player.crisisState.active)
        root.put("styCrisisResolved", player.crisisState.resolved)
        root.put("styCrisisVictory", player.crisisState.victory)
        root.put("styCrisisUnited", player.crisisState.factionsUnited)
        root.put("styCrisisDays", player.crisisState.daysRemaining)
        root.put("styAiName", player.shipAi.name)
        root.put("styAiTrust", player.shipAi.trustLevel)
        root.put("styAiHumour", player.shipAi.humourPct)
        root.put("styAiFormality", player.shipAi.formalityPct)
        root.put("styAiCombat", player.shipAi.combatBiasPct)
        root.put("styAiTalks", player.shipAi.conversationCount)
        root.put("styAiStyle", player.shipAi.learnedStyle)
        root.put("styEndlessUnlocked", player.campaignSummary.endlessModeUnlocked)
        root.put("styEndingAr", player.campaignSummary.endingTitleAr)
        root.put("styEndingEn", player.campaignSummary.endingTitleEn)

        val styChapters = JSONArray()
        for (c in player.storyChapters) {
            val o = JSONObject()
            o.put("idx", c.index)
            o.put("unlocked", c.unlocked)
            o.put("completed", c.completed)
            o.put("progress", c.objectiveProgress)
            styChapters.put(o)
        }
        root.put("styChaptersArr", styChapters)

        val styDecisions = JSONArray()
        for (d in player.storyDecisions) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("chapter", d.chapterIndex)
            o.put("choice", d.choiceEn)
            o.put("path", d.pathAlignment?.name ?: "")
            styDecisions.put(o)
        }
        root.put("styDecisionsArr", styDecisions)

        val styContracts = JSONArray()
        for (c in player.storyContracts) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("accepted", c.accepted)
            o.put("completed", c.completed)
            o.put("failed", c.failed)
            o.put("progress", c.progress)
            o.put("timer", c.timerSeconds.toDouble())
            styContracts.put(o)
        }
        root.put("styContractsArr", styContracts)

        val styCompanions = JSONArray()
        for (c in player.companions) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("loyalty", c.loyaltyLevel)
            o.put("points", c.loyaltyPoints)
            o.put("stage", c.personalQuestStage)
            o.put("done", c.personalQuestDone)
            styCompanions.put(o)
        }
        root.put("styCompanionsArr", styCompanions)

        val styLog = JSONArray()
        for (e in player.captainLog.takeLast(120)) {
            val o = JSONObject()
            o.put("day", e.day)
            o.put("kAr", e.kindAr)
            o.put("kEn", e.kindEn)
            o.put("bAr", e.bodyAr)
            o.put("bEn", e.bodyEn)
            o.put("sysAr", e.systemNameAr)
            o.put("sysEn", e.systemNameEn)
            styLog.put(o)
        }
        root.put("styLogArr", styLog)

        val styInbox = JSONArray()
        for (m in player.inboxMessages) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("read", m.read)
            styInbox.put(o)
        }
        root.put("styInboxArr", styInbox)

        val styMuseum = JSONArray()
        for (e in player.museumExhibits) {
            val o = JSONObject()
            o.put("id", e.relicId)
            o.put("ar", e.nameAr)
            o.put("en", e.nameEn)
            o.put("day", e.dayDonated)
            o.put("prestige", e.prestige)
            styMuseum.put(o)
        }
        root.put("styMuseumArr", styMuseum)

        val styKeys = JSONArray()
        for (k in player.historicRelicsScanned) styKeys.put(k)
        root.put("styRelicsArr", styKeys)

        val escortArr = JSONArray()
        for (e in player.escortContracts) {
            val eo = JSONObject()
            eo.put("id", e.id)
            eo.put("callsignAr", e.callsignAr)
            eo.put("callsignEn", e.callsignEn)
            eo.put("firepower", e.firepower)
            eo.put("dailyCost", e.dailyCost)
            eo.put("daysLeft", e.daysLeft)
            eo.put("kills", e.piratesKilled)
            escortArr.put(eo)
        }
        root.put("escorts", escortArr)

        val geoArr = JSONArray()
        for (g in player.geoDataListings) {
            val go = JSONObject()
            go.put("id", g.id)
            go.put("planetAr", g.planetNameAr)
            go.put("planetEn", g.planetNameEn)
            go.put("sysAr", g.systemNameAr)
            go.put("sysEn", g.systemNameEn)
            go.put("value", g.valueCredits)
            go.put("rare", g.rare)
            geoArr.put(go)
        }
        root.put("geoListings", geoArr)

        val marketArr = JSONArray()
        for (sys in allToSave) {
            for (st in sys.stations) {
                val so = JSONObject()
                so.put("id", st.id)
                so.put("spec", st.specialization.id)
                so.put("tier", st.techTier)
                so.put("fuel", st.fuelReservesPct.toDouble())
                so.put("day", sys.marketDay)
                val stockObj = JSONObject()
                val demandObj = JSONObject()
                val vaultObj = JSONObject()
                for (res in ResourceType.entries) {
                    stockObj.put(res.id, st.stock[res] ?: 0)
                    demandObj.put(res.id, st.demand[res] ?: 0)
                    val v = st.vault[res] ?: 0
                    if (v > 0) vaultObj.put(res.id, v)
                }
                so.put("stock", stockObj)
                so.put("demand", demandObj)
                so.put("vault", vaultObj)
                marketArr.put(so)
            }
        }
        root.put("stationMarkets", marketArr)

        // Section 9: station-level auction lots, sieges & rare goods state
        val aucArr = JSONArray()
        val siegesArr = JSONArray()
        val rareMarketArr = JSONArray()
        for (sys in allToSave) {
            for (lot in sys.auctions) {
                if (lot.sold) continue
                val lo = JSONObject()
                lo.put("sysSeed", sys.seed)
                lo.put("id", lot.id)
                lo.put("titleAr", lot.titleAr)
                lo.put("titleEn", lot.titleEn)
                lo.put("bid", lot.currentBid)
                lo.put("isBlueprint", lot.isBlueprint)
                lo.put("ship", lot.ship?.id ?: "")
                lo.put("blueprintId", lot.blueprintId ?: "")
                lo.put("hoursLeft", lot.hoursLeft.toDouble())
                aucArr.put(lo)
            }
            for (siege in sys.marketSieges) {
                val so = JSONObject()
                so.put("sysSeed", sys.seed)
                so.put("stationId", siege.stationId)
                so.put("resource", siege.resource.id)
                so.put("hoursLeft", siege.hoursLeft.toDouble())
                so.put("mult", siege.priceMultiplier.toDouble())
                siegesArr.put(so)
            }
            for (rg in sys.rareGoodsMarket) {
                val ro = JSONObject()
                ro.put("sysSeed", sys.seed)
                ro.put("id", rg.id)
                ro.put("nameAr", rg.nameAr)
                ro.put("nameEn", rg.nameEn)
                ro.put("resource", rg.resource.id)
                ro.put("originAr", rg.originAr)
                ro.put("originEn", rg.originEn)
                ro.put("bonus", rg.exportBonus)
                rareMarketArr.put(ro)
            }
        }
        root.put("auctions", aucArr)
        root.put("marketSieges", siegesArr)
        root.put("rareGoodsMarket", rareMarketArr)

        // (§8, #704) Slot / auto-save / restore-point / cloud METADATA persists
        // with the main save so the slots screen is correct after a restart.
        // The payloads themselves live in the slot store (SLOT_PREF_NAME),
        // keyed slot_<i> / autosave_<id> / restore_<id> / cloud_<slotId>.
        val slotsArr = JSONArray()
        for (s in player.saveSlots) {
            val o = JSONObject()
            o.put("index", s.index)
            o.put("used", s.used)
            o.put("day", s.day)
            o.put("credits", s.credits)
            o.put("level", s.level)
            o.put("savedAtEpochSec", s.savedAtEpochSec)
            o.put("sizeKb", s.sizeKb)
            o.put("checksum", s.checksum)
            o.put("screenshotSeed", s.screenshotSeed)
            slotsArr.put(o)
        }
        root.put("saveSlots", slotsArr)

        val autoArr = JSONArray()
        for (e in player.autoSaveHistory) {
            val o = JSONObject()
            o.put("id", e.id)
            o.put("day", e.day)
            o.put("reasonAr", e.reasonAr)
            o.put("reasonEn", e.reasonEn)
            o.put("restored", e.restored)
            o.put("sizeKb", e.sizeKb)
            autoArr.put(o)
        }
        root.put("autoSaveHistory", autoArr)

        val restoreArr = JSONArray()
        for (p in player.restorePoints) {
            val o = JSONObject()
            o.put("id", p.id)
            o.put("labelAr", p.labelAr)
            o.put("labelEn", p.labelEn)
            o.put("day", p.day)
            o.put("credits", p.credits)
            o.put("hullPct", p.hullPct.toDouble())
            o.put("reasonAr", p.reasonAr)
            o.put("reasonEn", p.reasonEn)
            o.put("used", p.used)
            restoreArr.put(o)
        }
        root.put("restorePoints", restoreArr)

        val cloudArr = JSONArray()
        for (c in player.cloudSaves) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("deviceAr", c.deviceAr)
            o.put("deviceEn", c.deviceEn)
            o.put("lastSyncDay", c.lastSyncDay)
            o.put("sizeKb", c.sizeKb)
            o.put("version", c.version)
            o.put("autoSync", c.autoSync)
            o.put("conflict", c.conflict)
            o.put("remoteOnly", c.remoteOnly)
            cloudArr.put(o)
        }
        root.put("cloudSaves", cloudArr)

        return root.toString()
    }

    fun deserializeState(
        json: String,
        engine: GameEngine
    ): LoadedSettings {
        // (§8, #719, #720, #723, #762, #763) Every load runs the real migration
        // ladder and the range validator before a single field is applied, and
        // records what they actually did into the save-schema counters.
        val migration = SaveSchemaMigrations.migrate(JSONObject(json))
        val validation = SaveValidator.validateAndRepair(migration.root)
        val root = validation.root
        val player = engine.player
        val schema = player.saveSchema
        if (migration.fromVersion < SaveSchemaMigrations.CURRENT_SCHEMA) {
            schema.migrationsRun += migration.steps.size
            schema.lastMigrationDay = player.campaignDay
        }
        schema.corruptedFieldsRepaired += validation.repairs.size
        schema.unknownKeysDropped += migration.droppedKeys.size
        schema.validatorPassed = validation.repairs.isEmpty() && !migration.downgradeBlocked
        if (validation.repairs.isNotEmpty()) {
            EngineLog.warn(
                "SaveManager",
                "repaired ${validation.repairs.size} field(s): " +
                    validation.repairs.joinToString(",") { it.field }
            )
        }
        val correlations = SaveValidator.validateCorrelations(root, engine.storySystems.size)
        if (correlations.isNotEmpty()) {
            EngineLog.warn(
                "SaveManager",
                "correlation issues: " + correlations.joinToString(";") { it.detail }
            )
        }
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

        // Section 9 Restore
        player.tradeSkillLevel = root.optInt("tradeSkillLevel", 1).coerceIn(1, 6)
        player.tradeLicense = root.optBoolean("tradeLicense", false)
        player.radiationShieldingOwned = root.optBoolean("radiationShielding", false)
        player.passengerCabins = root.optInt("passengerCabins", 0).coerceIn(0, 3)
        player.secondaryCurrency = root.optInt("secondaryCurrency", 12).coerceAtLeast(0)
        val homeId = root.optString("homeStationId", "")
        player.homeStationId = if (homeId.isEmpty()) null else homeId
        player.homeStationLoyaltyPts = root.optInt("homeStationLoyalty", 0).coerceAtLeast(0)
        player.loyaltyFreeTickets = root.optInt("loyaltyTickets", 0).coerceIn(0, 5)
        player.loanCreditScore = root.optInt("loanCreditScore", 700).coerceIn(300, 850)
        player.totalTradedTons = root.optInt("totalTradedTons", 0).coerceAtLeast(0)
        player.biggestDealCredits = root.optInt("biggestDeal", 0).coerceAtLeast(0)
        player.totalTradeProfit = root.optInt("totalTradeProfit", 0)
        player.contractsCompletedCount = root.optInt("contractsCompleted", 0).coerceAtLeast(0)
        player.dockingFeesPaid = root.optInt("dockingFeesPaid", 0).coerceAtLeast(0)
        player.gateTollsPaid = root.optInt("gateTollsPaid", 0).coerceAtLeast(0)
        player.charityDonated = root.optInt("charityDonated", 0).coerceAtLeast(0)
        player.salvagedModuleCount = root.optInt("salvagedModules", 0).coerceAtLeast(0)
        player.pirateSabotageMissionsDone = root.optInt("sabotageMissions", 0).coerceAtLeast(0)
        player.cargoJettisonCount = root.optInt("jettisonCount", 0).coerceAtLeast(0)
        player.rareGoodsSoldCredit = root.optInt("rareGoodsCredit", 0).coerceAtLeast(0)
        player.geoDataCredits = root.optInt("geoDataCredits", 0).coerceAtLeast(0)
        player.quickRearmCount = root.optInt("quickRearmCount", 0).coerceAtLeast(0)

        player.stolenCargoLots.clear()
        root.optJSONObject("stolenLots")?.let { obj ->
            for (res in ResourceType.entries) {
                val qty = obj.optInt(res.id, 0)
                if (qty > 0) player.stolenCargoLots[res] = qty
            }
        }
        player.contaminatedLots.clear()
        root.optJSONObject("contaminatedLots")?.let { obj ->
            for (res in ResourceType.entries) {
                val qty = obj.optInt(res.id, 0)
                if (qty > 0) player.contaminatedLots[res] = qty
            }
        }
        player.oreGrades.clear()
        root.optJSONObject("oreGrades")?.let { obj ->
            for (res in ResourceType.entries) {
                val g = OreGrade.entries.firstOrNull { it.name == obj.optString(res.id, "") }
                if (g != null) player.oreGrades[res] = g
            }
        }
        player.rareGoodsHeld.clear()
        root.optJSONObject("rareGoods")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                player.rareGoodsHeld[k] = obj.optInt(k, 0)
            }
        }
        player.unlockedBlueprints.clear()
        root.optJSONArray("blueprints")?.let { arr ->
            for (i in 0 until arr.length()) player.unlockedBlueprints.add(arr.optString(i))
        }
        player.blueprintVault.clear()
        player.blueprintVault.addAll(player.unlockedBlueprints)

        root.optJSONArray("wear")?.let { arr ->
            for (i in 0 until arr.length()) {
                val wo = arr.optJSONObject(i) ?: continue
                val id = wo.optString("id")
                player.wearComponents.firstOrNull { it.id == id }?.wearPct =
                    wo.optDouble("wear", 0.0).toFloat().coerceIn(0f, 100f)
            }
        }

        player.tradeFleetShips.clear()
        root.optJSONArray("tradeFleet")?.let { arr ->
            for (i in 0 until arr.length()) {
                val fo = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == fo.optString("resource") } ?: ResourceType.HYDRO_FOOD
                player.tradeFleetShips.add(
                    TradeFleetShip(
                        id = fo.optString("id"),
                        nameAr = fo.optString("nameAr"),
                        nameEn = fo.optString("nameEn"),
                        captainAr = fo.optString("captainAr"),
                        captainEn = fo.optString("captainEn"),
                        cargoTons = fo.optInt("cargoTons", 120),
                        buyPrice = fo.optInt("buyPrice", 5_200),
                        routeFromSeed = fo.optLong("from", player.currentSystemSeed),
                        routeToSeed = fo.optLong("to", player.currentSystemSeed),
                        resource = res,
                        earnedTotal = fo.optInt("earned", 0),
                        lastRunProfit = fo.optInt("lastProfit", 0),
                        attackedRuns = fo.optInt("attacked", 0),
                        damagedPct = fo.optDouble("damaged", 0.0).toFloat().coerceIn(0f, 100f)
                    )
                )
            }
        }

        player.stockHoldings.clear()
        root.optJSONArray("stocks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val sector = StockSector.fromId(so.optString("sector")) ?: continue
                player.stockHoldings[sector] = StockHolding(
                    shares = so.optInt("shares", 0).coerceAtLeast(0),
                    avgPrice = so.optDouble("avg", 0.0).toFloat()
                )
            }
        }

        player.bankLoans.clear()
        root.optJSONArray("bankLoans")?.let { arr ->
            for (i in 0 until arr.length()) {
                val lo = arr.optJSONObject(i) ?: continue
                player.bankLoans.add(
                    BankLoan(
                        id = lo.optString("id"),
                        principal = lo.optInt("principal", 0),
                        remaining = lo.optInt("remaining", 0),
                        interestRatePct = lo.optDouble("rate", 12.0).toFloat(),
                        daysLeft = lo.optInt("daysLeft", 12),
                        daysOverdue = lo.optInt("overdue", 0),
                        defaulted = lo.optBoolean("defaulted", false)
                    )
                )
            }
        }

        player.pnlLedger.clear()
        root.optJSONArray("pnlLedger")?.let { arr ->
            for (i in 0 until arr.length()) {
                val eo = arr.optJSONObject(i) ?: continue
                player.pnlLedger.add(
                    PnlEntry(
                        day = eo.optInt("day", 1),
                        revenue = eo.optInt("rev", 0),
                        expenses = eo.optInt("exp", 0),
                        noteAr = eo.optString("noteAr", ""),
                        noteEn = eo.optString("noteEn", "")
                    )
                )
            }
        }

        player.passengerContracts.clear()
        root.optJSONArray("passengers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val po = arr.optJSONObject(i) ?: continue
                val kind = PassengerKind.entries.firstOrNull { it.name == po.optString("kind") } ?: PassengerKind.ECONOMY
                player.passengerContracts.add(
                    PassengerContract(
                        id = po.optString("id"),
                        kind = kind,
                        nameAr = po.optString("nameAr"),
                        nameEn = po.optString("nameEn"),
                        rewardCredits = po.optInt("reward", 0),
                        destNameAr = po.optString("destAr"),
                        destNameEn = po.optString("destEn"),
                        destSeed = po.optLong("destSeed", 0L),
                        satisfaction = po.optInt("satisfaction", 100).coerceIn(0, 130),
                        requestAr = po.optString("requestAr"),
                        requestEn = po.optString("requestEn"),
                        requestFulfilled = po.optBoolean("requestFulfilled", false),
                        accepted = po.optBoolean("accepted", true)
                    )
                )
            }
        }

        player.haulContracts.clear()
        root.optJSONArray("haulContracts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val co = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == co.optString("resource") } ?: ResourceType.IRON
                player.haulContracts.add(
                    HaulContract(
                        id = co.optString("id"),
                        resource = res,
                        requiredTons = co.optInt("required", 100),
                        rewardPerTon = co.optInt("rewardPerTon", 20),
                        deadlineHours = co.optDouble("deadline", 24.0).toFloat(),
                        originNameAr = co.optString("originAr"),
                        originNameEn = co.optString("originEn"),
                        destNameAr = co.optString("destAr"),
                        destNameEn = co.optString("destEn"),
                        destSeed = co.optLong("destSeed", 0L),
                        deliveredTons = co.optInt("delivered", 0),
                        hoursLeft = co.optDouble("hoursLeft", 24.0).toFloat(),
                        accepted = co.optBoolean("accepted", true)
                    )
                )
            }
        }

        player.courierContracts.clear()
        root.optJSONArray("courierContracts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val co = arr.optJSONObject(i) ?: continue
                player.courierContracts.add(
                    CourierContract(
                        id = co.optString("id"),
                        titleAr = co.optString("titleAr"),
                        titleEn = co.optString("titleEn"),
                        rewardCredits = co.optInt("reward", 0),
                        destSeed = co.optLong("destSeed", 0L),
                        destNameAr = co.optString("destAr"),
                        destNameEn = co.optString("destEn"),
                        encrypted = co.optBoolean("encrypted", false),
                        hoursLeft = co.optDouble("hoursLeft", 18.0).toFloat(),
                        accepted = co.optBoolean("accepted", true)
                    )
                )
            }
        }

        player.volatileRuns.clear()
        root.optJSONArray("volatileRuns")?.let { arr ->
            for (i in 0 until arr.length()) {
                val vo = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == vo.optString("resource") } ?: ResourceType.HYDROGEN_FUEL
                player.volatileRuns.add(
                    VolatileCargoRun(
                        resource = res,
                        amount = vo.optInt("amount", 1),
                        integrityPct = vo.optDouble("integrity", 100.0).toFloat().coerceIn(0f, 100f),
                        heatSensitive = vo.optBoolean("heatSensitive", true),
                        explosive = vo.optBoolean("explosive", false)
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 10: Advanced Mining & Resource Extraction (451-500)
        // ------------------------------------------------------------------
        player.equippedMiningLaser = MiningLaserType.entries
            .firstOrNull { it.id == root.optString("mineLaser", "basic") } ?: MiningLaserType.BASIC
        player.miningHeatPct = root.optDouble("mineHeat", 0.0).toFloat().coerceIn(0f, 115f)
        player.miningSkillXp = root.optInt("mineSkillXp", 0).coerceAtLeast(0)
        player.miningSkillLevel = root.optInt("mineSkillLevel", 1).coerceIn(1, 12)
        player.totalTonsMined = root.optInt("mineTons", 0).coerceAtLeast(0)
        player.miningSessionTons = root.optInt("mineSessionTons", 0).coerceAtLeast(0)
        player.miningSessionCredits = root.optInt("mineSessionCredits", 0).coerceAtLeast(0)
        player.extractedOreValue = root.optInt("mineExtractedValue", 0).coerceAtLeast(0)
        player.limpetsOwned = root.optInt("mineLimpets", player.limpetsOwned).coerceAtLeast(0)
        player.limpetsDestroyed = root.optInt("mineLimpetsLost", 0).coerceAtLeast(0)
        player.gasScoopCount = root.optInt("mineGasScoops", 0).coerceAtLeast(0)
        player.darkMatterScooped = root.optInt("mineDarkMatter", 0).coerceAtLeast(0)
        player.tritiumScooped = root.optInt("mineTritium", 0).coerceAtLeast(0)
        player.neutroniumHarvested = root.optInt("mineNeutronium", 0).coerceAtLeast(0)
        player.lowTempDiamondsFound = root.optInt("mineDiamonds", 0).coerceAtLeast(0)
        player.painiteFound = root.optInt("minePainite", 0).coerceAtLeast(0)
        player.scavengerSalvageTons = root.optInt("mineScavTons", 0).coerceAtLeast(0)
        player.warSalvageTons = root.optInt("mineWarSalvage", 0).coerceAtLeast(0)
        player.hazResDeaths = root.optInt("mineHazDeaths", 0).coerceAtLeast(0)
        player.hotspotScanCount = root.optInt("mineHotspots", 0).coerceAtLeast(0)
        player.surfaceDepositMined = root.optInt("mineSurfaceMined", 0).coerceAtLeast(0)
        player.miningTutorialStep = root.optInt("mineTutorialStep", 0).coerceIn(0, 5)
        player.parasiteAttacks = root.optInt("mineParasites", 0).coerceAtLeast(0)
        player.refineryRunning = root.optBoolean("mineRefineryRunning", false)
        player.refineryHeatPct = root.optDouble("mineRefineryHeat", 0.0).toFloat().coerceIn(0f, 120f)
        player.refineryEfficiencyPct = root.optDouble("mineRefineryEff", 100.0).toFloat().coerceIn(45f, 100f)
        player.anonymousMiningCredits = root.optInt("mineAnonymousCredits", 0).coerceAtLeast(0)

        player.extractedOrePool.clear()
        root.optJSONArray("mineOrePool")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("resource") } ?: continue
                val amt = o.optInt("amount", 0)
                if (amt > 0) player.extractedOrePool[res] = amt
            }
        }

        player.refineryBins.clear()
        root.optJSONArray("mineRefineryBins")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("resource") } ?: continue
                val amt = o.optInt("amount", 0)
                if (amt > 0) player.refineryBins[res] = amt
            }
        }

        player.miningPlatforms.clear()
        root.optJSONArray("minePlatforms")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("resource") } ?: ResourceType.IRON
                player.miningPlatforms.add(
                    MiningPlatform(
                        id = o.optString("id"),
                        asteroidId = o.optString("asteroidId"),
                        systemSeed = o.optLong("systemSeed", 0L),
                        pos = Vec3d.ZERO,
                        resource = res,
                        storedOre = o.optInt("storedOre", 0),
                        ratePerMin = o.optDouble("ratePerMin", 1.2).toFloat(),
                        active = o.optBoolean("active", true),
                        hoursAlive = o.optDouble("hoursAlive", 0.0).toFloat()
                    )
                )
            }
        }

        player.ringHotspots.clear()
        root.optJSONArray("mineHotspotList")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("resource") } ?: ResourceType.IRON
                player.ringHotspots.add(
                    RingHotspot(
                        id = o.optString("id"),
                        planetId = o.optString("planetId"),
                        planetNameAr = o.optString("planetNameAr"),
                        planetNameEn = o.optString("planetNameEn"),
                        pos = Vec3d.ZERO,
                        resource = res,
                        richness = o.optDouble("richness", 1.0).toFloat(),
                        discovered = o.optBoolean("discovered", true)
                    )
                )
            }
        }

        player.miningContests.clear()
        root.optJSONArray("mineContests")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.miningContests.add(
                    MiningContest(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        targetTons = o.optInt("targetTons", 50),
                        progressTons = o.optInt("progressTons", 0),
                        rewardCredits = o.optInt("rewardCredits", 5000),
                        rivalGuildProgress = o.optInt("rivalGuildProgress", 0),
                        completed = o.optBoolean("completed", false)
                    )
                )
            }
        }

        player.asteroidMapListings.clear()
        root.optJSONArray("mineAsteroidMaps")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("resource") } ?: ResourceType.IRON
                player.asteroidMapListings.add(
                    AsteroidMapListing(
                        id = o.optString("id"),
                        systemNameAr = o.optString("systemNameAr"),
                        systemNameEn = o.optString("systemNameEn"),
                        resource = res,
                        richness = o.optDouble("richness", 1.0).toFloat(),
                        valueCredits = o.optInt("valueCredits", 1000),
                        sold = o.optBoolean("sold", false)
                    )
                )
            }
        }

        player.oreQualityHistory.clear()
        root.optJSONArray("mineOreQuality")?.let { arr ->
            for (i in 0 until arr.length()) player.oreQualityHistory.add(arr.optInt(i, 50))
        }

        player.interiorScans.clear()
        root.optJSONArray("mineInteriors")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == o.optString("coreResource") } ?: ResourceType.IRON
                val interior = AsteroidInterior(
                    asteroidId = o.optString("asteroidId"),
                    coreResource = res,
                    corePurityPct = o.optInt("corePurityPct", 50),
                    hasDiamondCore = o.optBoolean("diamond", false),
                    hasGasPocket = o.optBoolean("gasPocket", false),
                    hasLatentOrganism = o.optBoolean("organism", false),
                    hasIronCore = o.optBoolean("ironCore", false),
                    scanRevealed = true,
                    fractured = o.optBoolean("fractured", false),
                    surfaceDeposits = o.optInt("surfaceDeposits", 3),
                    crackStage = o.optInt("crackStage", 0)
                )
                player.interiorScans[interior.asteroidId] = interior
            }
        }

        player.cometHarvests.clear()
        root.optJSONArray("mineComets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cid = o.optString("cometId")
                if (cid.isEmpty()) continue
                player.cometHarvests[cid] = CometHarvestState(
                    cometId = cid,
                    tailIceCollected = o.optInt("ice", 0),
                    residualHeatEnergy = o.optDouble("energy", 0.0).toFloat()
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 11: Scientific Research, Survey & Astronomy (501-550)
        // ------------------------------------------------------------------
        player.activeRadioBand = RadioBand.fromId(root.optString("sciBand", "vhf"))
        player.fssFrequencyTuned = root.optDouble("sciFreq", player.activeRadioBand.baseFreqHz.toDouble()).toFloat()
        player.scanTuningProgress = root.optDouble("sciTuneProgress", 0.0).toFloat().coerceIn(0f, 1f)
        player.fssTunedPlanets = root.optInt("sciTunedPlanets", 0).coerceAtLeast(0)
        player.fssDiscoveries = root.optInt("sciDiscoveries", 0).coerceAtLeast(0)
        player.deepSpaceScanCount = root.optInt("sciDeepScans", 0).coerceAtLeast(0)
        player.bioSignaturesFound = root.optInt("sciBioFound", 0).coerceAtLeast(0)
        player.gravitationalWaveFixes = root.optInt("sciGwFixes", 0).coerceAtLeast(0)
        player.multiSpectralCaptures = root.optInt("sciMultiSpectral", 0).coerceAtLeast(0)
        player.xenologyDecodedInscriptions = root.optInt("sciXenoDecoded", 0).coerceAtLeast(0)
        player.cosmicRadiationDose = root.optDouble("sciRadiation", 12.0).toFloat().coerceAtLeast(0f)
        player.furthestDistanceLy = root.optDouble("sciFurthestLy", 0.0).toFloat().coerceAtLeast(0f)
        player.scienceCreditsEarned = root.optInt("sciScienceCredits", 0).coerceAtLeast(0)
        player.opticalZoomLevel = root.optDouble("sciZoom", 1.0).toFloat().coerceIn(1f, 40f)
        player.photoModeActive = root.optBoolean("sciPhotoMode", false)
        player.photoAperture = root.optDouble("sciAperture", 2.8).toFloat().coerceIn(1.2f, 22f)
        player.photoExposure = root.optDouble("sciExposure", 0.5).toFloat().coerceIn(0.05f, 8f)
        player.photoSaturation = root.optDouble("sciSaturation", 1.0).toFloat().coerceIn(0f, 2f)
        player.cmbMapScans = root.optInt("sciCmb", 0).coerceAtLeast(0)
        player.goldilocksDetections = root.optInt("sciGoldilocks", 0).coerceAtLeast(0)
        player.iceCoreSamples = root.optInt("sciIceCores", 0).coerceAtLeast(0)
        player.stellarMetallicityAvg = root.optDouble("sciMetallicity", 0.02).toFloat()
        player.campaignDay = root.optInt("sciCampaignDay", 1).coerceAtLeast(1)
        player.labAnalysisBoost = root.optDouble("sciLabBoost", 1.0).toFloat()
        player.scienceTutorialStep = root.optInt("sciTutorialStep", 0).coerceAtLeast(0)
        player.constellationIndex = root.optInt("sciConstellationIdx", 0).coerceAtLeast(0)
        player.starfieldEpochLy = root.optDouble("sciStarfieldEpoch", 0.0).toFloat()
        player.predictedEclipses = root.optInt("sciPredictedEclipses", 0).coerceAtLeast(0)
        player.spectralCapturesTaken = root.optInt("sciSpectralTaken", 0).coerceAtLeast(0)
        player.codesCorrectedSamples = root.optInt("sciSamplesCorrected", 0).coerceAtLeast(0)

        player.discoveries.clear()
        root.optJSONArray("sciDiscoveryList")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.discoveries.add(
                    DiscoveryRecord(
                        bodyId = o.optString("bodyId"),
                        bodyNameAr = o.optString("nameAr"),
                        bodyNameEn = o.optString("nameEn"),
                        systemNameAr = o.optString("sysAr"),
                        systemNameEn = o.optString("sysEn"),
                        lyFromStart = o.optDouble("ly", 0.0).toFloat(),
                        valueCredits = o.optInt("value", 0),
                        scannedAtDay = o.optInt("day", 1),
                        bodyClassAr = o.optString("classAr"),
                        bodyClassEn = o.optString("classEn")
                    )
                )
            }
        }

        player.surveyProbes.clear()
        root.optJSONArray("sciProbes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.surveyProbes.add(
                    SurveyProbe(
                        id = o.optString("id"),
                        targetId = o.optString("targetId"),
                        targetNameAr = o.optString("nameAr"),
                        targetNameEn = o.optString("nameEn"),
                        isSuicideDive = o.optBoolean("suicide", false),
                        progressPct = o.optDouble("progress", 0.0).toFloat(),
                        life = o.optDouble("life", 90.0).toFloat(),
                        consumed = o.optBoolean("consumed", false),
                        lastTransmissionAr = o.optString("txAr"),
                        lastTransmissionEn = o.optString("txEn")
                    )
                )
            }
        }

        player.surfaceMappedBodies.clear()
        root.optJSONArray("sciMappedBodies")?.let { arr ->
            for (i in 0 until arr.length()) player.surfaceMappedBodies.add(arr.optString(i))
        }

        player.mapCoveragePct.clear()
        root.optJSONArray("sciCoverage")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.mapCoveragePct[o.optString("bodyId")] = o.optInt("pct", 0).coerceIn(0, 100)
            }
        }

        player.scienceSignals.clear()
        root.optJSONArray("sciSignals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = ScienceSignalKind.entries.firstOrNull { it.name == o.optString("kind") }
                    ?: ScienceSignalKind.RADIO_ECHO
                player.scienceSignals.add(
                    ScienceSignal(
                        id = o.optString("id"),
                        kind = kind,
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        band = RadioBand.fromId(o.optString("band")),
                        freqHz = o.optDouble("freq", 148.0).toFloat(),
                        pos = Vec3d.ZERO,
                        strengthPct = o.optDouble("strength", 50.0).toFloat(),
                        triangulationCount = o.optInt("tri", 0),
                        decoded = o.optBoolean("decoded", false),
                        sourceResolved = o.optBoolean("resolved", false)
                    )
                )
            }
        }

        player.photoArchive.clear()
        root.optJSONArray("sciPhotos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.photoArchive.add(
                    PhotoCapture(
                        id = o.optString("id"),
                        titleAr = o.optString("titleAr"),
                        titleEn = o.optString("titleEn"),
                        targetNameAr = o.optString("targetAr"),
                        targetNameEn = o.optString("targetEn"),
                        zoomLevel = o.optDouble("zoom", 1.0).toFloat(),
                        exposure = o.optDouble("exposure", 0.5).toFloat(),
                        saturation = o.optDouble("saturation", 1.0).toFloat(),
                        dayCaptured = o.optInt("day", 1),
                        systemNameAr = o.optString("sysAr"),
                        systemNameEn = o.optString("sysEn"),
                        bodyClassAr = o.optString("classAr"),
                        bodyClassEn = o.optString("classEn")
                    )
                )
            }
        }

        player.scienceEvents.clear()
        root.optJSONArray("sciEvents")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = ScienceEventKind.entries.firstOrNull { it.name == o.optString("kind") }
                    ?: ScienceEventKind.ECLIPSE
                player.scienceEvents.add(
                    ScienceEvent(
                        id = o.optString("id"),
                        kind = kind,
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        predictionAr = o.optString("predAr"),
                        predictionEn = o.optString("predEn"),
                        hoursUntil = o.optDouble("hours", 6.0).toFloat(),
                        observed = o.optBoolean("observed", false),
                        rewardCredits = o.optInt("reward", 900)
                    )
                )
            }
        }

        player.labSamples.clear()
        root.optJSONArray("sciLabSamples")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.labSamples.add(
                    LabSample(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        originBodyAr = o.optString("originAr"),
                        originBodyEn = o.optString("originEn"),
                        baseValue = o.optInt("base", 300),
                        analysed = o.optBoolean("analysed", false),
                        analysisBoost = o.optDouble("boost", 1.0).toFloat()
                    )
                )
            }
        }

        player.customWaypoints.clear()
        root.optJSONArray("sciWaypoints")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.customWaypoints.add(
                    CustomWaypoint(
                        id = o.optString("id"),
                        systemSeed = o.optLong("seed", 0L),
                        labelAr = o.optString("labelAr"),
                        labelEn = o.optString("labelEn"),
                        noteAr = o.optString("noteAr"),
                        noteEn = o.optString("noteEn")
                    )
                )
            }
        }

        player.expeditionLog.clear()
        root.optJSONArray("sciExpeditionLog")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.expeditionLog.add(
                    ExpeditionLogEntry(
                        day = o.optInt("day", 1),
                        titleAr = o.optString("titleAr"),
                        titleEn = o.optString("titleEn"),
                        distanceLy = o.optDouble("ly", 0.0).toFloat(),
                        bodiesScanned = o.optInt("scanned", 0)
                    )
                )
            }
        }

        player.recordTitles.clear()
        root.optJSONArray("sciRecords")?.let { arr ->
            for (i in 0 until arr.length()) player.recordTitles.add(arr.optString(i))
        }
        player.rarePhenomenaLogged.clear()
        root.optJSONArray("sciPhenomena")?.let { arr ->
            for (i in 0 until arr.length()) player.rarePhenomenaLogged.add(arr.optString(i))
        }
        player.historicNamesHonored.clear()
        root.optJSONArray("sciHonored")?.let { arr ->
            for (i in 0 until arr.length()) player.historicNamesHonored.add(arr.optString(i))
        }
        player.observatoryArchives.clear()
        root.optJSONArray("sciObservatoryArchives")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.observatoryArchives.add(
                    ObservatoryArchive(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        pos = Vec3d.ZERO,
                        lostDataPct = o.optInt("lostPct", 50),
                        recovered = true,
                        rewardCredits = o.optInt("reward", 2400),
                        targetBodyAr = o.optString("targetAr"),
                        targetBodyEn = o.optString("targetEn")
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 12: Space Stations & Living Megastructures (551-600)
        // ------------------------------------------------------------------
        player.dockingRadioCalls = root.optInt("stnDockCalls", 0).coerceAtLeast(0)
        player.assignedPadIndex = root.optInt("stnPad", 0).coerceAtLeast(0)
        player.harborAlignmentPct = root.optDouble("stnHarborAlign", 0.0).toFloat()
        player.clampAttached = root.optBoolean("stnClamp", false)
        player.playerStationName = root.optString("stnStationName", player.playerStationName)
        player.playerStationBuilt = root.optBoolean("stnStationBuilt", false)
        player.playerStationParts = root.optInt("stnParts", player.playerStationParts).coerceAtLeast(0)
        player.stationWalkthroughActive = root.optBoolean("stnWalk", false)
        player.rescueCreditsPaid = root.optInt("stnRescueCredits", 0).coerceAtLeast(0)
        player.prisonersLiberated = root.optInt("stnPrisoners", 0).coerceAtLeast(0)
        player.stationEmergenciesResolved = root.optInt("stnEmergencies", 0).coerceAtLeast(0)
        player.derelictVaultsOpened = root.optInt("stnVaults", 0).coerceAtLeast(0)
        player.gasTanksDestroyed = root.optInt("stnTanks", 0).coerceAtLeast(0)
        player.hyperlaneBoostCount = root.optInt("stnHyperBoosts", 0).coerceAtLeast(0)
        player.raceRunsCompleted = root.optInt("stnRaceRuns", 0).coerceAtLeast(0)
        player.tugDispatches = root.optInt("stnTugs", 0).coerceAtLeast(0)
        player.depotRefuels = root.optInt("stnDepotRefuels", 0).coerceAtLeast(0)
        player.elevatorRides = root.optInt("stnElevator", 0).coerceAtLeast(0)
        player.ringTransits = root.optInt("stnRingTransits", 0).coerceAtLeast(0)
        player.megastructureScanCount = root.optInt("stnMegaScans", 0).coerceAtLeast(0)
        player.ringworldAtmosphereChecks = root.optInt("stnRingAtmo", 0).coerceAtLeast(0)
        player.graveyardSalvageTons = root.optInt("stnGraveTons", 0).coerceAtLeast(0)
        player.obsDishSignalsDecoded = root.optInt("stnDishSignals", 0).coerceAtLeast(0)
        player.solarWingAlignments = root.optInt("stnSolarAlign", 0).coerceAtLeast(0)
        player.bioLabSamplesSecured = root.optInt("stnBioSamples", 0).coerceAtLeast(0)
        player.pirateBasesRaided = root.optInt("stnPirateRaids", 0).coerceAtLeast(0)
        player.foundryPartsCollected = root.optInt("stnFoundryParts", 0).coerceAtLeast(0)
        player.stationLightsServiced = root.optInt("stnLights", 0).coerceAtLeast(0)
        player.trafficFinesPaid = root.optInt("stnFines", 0).coerceAtLeast(0)
        player.mailslotEntries = root.optInt("stnMailslots", 0).coerceAtLeast(0)
        player.gravityMatchBest = root.optDouble("stnGravityBest", 0.0).toFloat()
        player.meshCollisions = root.optInt("stnMeshHits", 0).coerceAtLeast(0)
        player.lastDockingAt = root.optDouble("stnLastDock", -999.0).toFloat()

        player.megastructuresVisited.clear()
        root.optJSONArray("stnMegavisited")?.let { arr ->
            for (i in 0 until arr.length()) player.megastructuresVisited.add(arr.optString(i))
        }
        player.raceBestTimes.clear()
        root.optJSONArray("stnRaceBest")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.raceBestTimes[o.optString("id")] = o.optDouble("time", 0.0).toFloat()
            }
        }
        player.concourseVisits.clear()
        root.optJSONArray("stnConcourses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("stationId")
                player.concourseVisits[id] = StationConcourse(
                    stationId = id,
                    workshopVisited = o.optBoolean("workshop", false),
                    cafeVisited = o.optBoolean("cafe", false),
                    marketVisited = o.optBoolean("market", false),
                    observationDeckVisited = o.optBoolean("observation", false),
                    creditsSpent = o.optInt("spent", 0),
                    tradeBonusPct = o.optDouble("bonus", 0.0).toFloat()
                )
            }
        }
        player.stationModulePlans.clear()
        root.optJSONArray("stnModules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = PlayerModuleKind.entries.firstOrNull { it.name == o.optString("kind") } ?: continue
                player.stationModulePlans.add(
                    PlayerStationModule(
                        id = "module_${kind.name}",
                        kind = kind,
                        nameAr = kind.labelAr,
                        nameEn = kind.labelEn,
                        built = o.optBoolean("built", false)
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 13: Navigation AI & Living Space Traffic (601-650)
        // ------------------------------------------------------------------
        player.trafficScanCount = root.optInt("trfScans", 0).coerceAtLeast(0)
        player.civilianScansMade = root.optInt("trfCivScans", 0).coerceAtLeast(0)
        player.vesselsInterdictedCount = root.optInt("trfInterdicts", 0).coerceAtLeast(0)
        player.smugglingShipsCaught = root.optInt("trfSmugglers", 0).coerceAtLeast(0)
        player.trafficPassengersCarried = root.optInt("trfPassengers", 0).coerceAtLeast(0)
        player.trafficConvoyEscorts = root.optInt("trfConvoyEscorts", 0).coerceAtLeast(0)
        player.trafficRescuesMade = root.optInt("trfRescues", 0).coerceAtLeast(0)
        player.trafficIncidentsJoined = root.optInt("trfIncidents", 0).coerceAtLeast(0)
        player.trafficLootCollected = root.optInt("trfLoot", 0).coerceAtLeast(0)
        player.wakeScansMade = root.optInt("trfWakeScans", 0).coerceAtLeast(0)
        player.wakesFollowed = root.optInt("trfWakesFollowed", 0).coerceAtLeast(0)
        player.warningsIssuedByPolice = root.optInt("trfWarnings", 1).coerceAtLeast(0)
        player.friendlyFireWarnings = root.optInt("trfFriendlyFire", 0).coerceAtLeast(0)
        player.hostileTrafficStopped = root.optInt("trfStopped", 0).coerceAtLeast(0)
        player.ghostContactsScanned = root.optInt("trfGhosts", 0).coerceAtLeast(0)
        player.rivalCaptainsBeaten = root.optInt("trfRivalsBeaten", 0).coerceAtLeast(0)
        player.rivalCaptainGrudges = root.optInt("trfGrudges", 0).coerceAtLeast(0)
        player.wingmanCommentsReceived = root.optInt("trfWingComments", 0).coerceAtLeast(0)
        player.wingmanInterceptions = root.optInt("trfWingIntercepts", 0).coerceAtLeast(0)
        player.focusFireCommands = root.optInt("trfFocusCmds", 0).coerceAtLeast(0)
        player.enemyEvasionObserved = root.optInt("trfEvasion", 0).coerceAtLeast(0)
        player.gateQueueWaitSeconds = root.optInt("trfGateWait", 0).coerceAtLeast(0)
        player.nightOrbitHours = root.optDouble("trfNightHours", 0.0).toFloat()
        player.lightSignalsSent = root.optInt("trfLightSignals", 0).coerceAtLeast(0)
        player.shipsMetTotal = root.optInt("trfShipsMet", 0).coerceAtLeast(0)
        player.shipsScannedTotal = root.optInt("trfShipsScanned", 0).coerceAtLeast(0)
        player.distressSignalsSent = root.optInt("trfDistress", 0).coerceAtLeast(0)
        player.supercruiseCutCount = root.optInt("trfScCut", 0).coerceAtLeast(0)
        player.trafficReputation = root.optInt("trfRep", 0)
        player.wingmanTactics.bodyguardMode = root.optBoolean("trfBodyguard", false)
        player.wingmanTactics.focusTargetId = root.optString("trfFocusTarget", "").ifBlank { null }
        player.iffMode = IffStatus.entries.firstOrNull { it.name == root.optString("trfIff", "NEUTRAL") } ?: IffStatus.NEUTRAL

        player.trafficLogEntries.clear()
        root.optJSONArray("trfLog")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.trafficLogEntries.add(
                    ShipLogEntry(
                        vesselId = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        roleAr = o.optString("roleAr"),
                        roleEn = o.optString("roleEn"),
                        dayMet = o.optInt("day", 1),
                        timesSeen = o.optInt("seen", 1),
                        scannedPct = o.optInt("scanned", 0),
                        iff = IffStatus.entries.firstOrNull { it.name == o.optString("iff") } ?: IffStatus.NEUTRAL,
                        factionAr = o.optString("facAr"),
                        factionEn = o.optString("facEn")
                    )
                )
            }
        }
        player.rivalCaptainRoster.clear()
        root.optJSONArray("trfRivals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.rivalCaptainRoster.add(
                    RivalCaptain(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        titleAr = o.optString("titleAr"),
                        titleEn = o.optString("titleEn"),
                        grudgeLevel = o.optInt("grudge", 1),
                        defeatsSuffered = o.optInt("defeats", 0),
                        bountyOnPlayer = o.optInt("bounty", 0)
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 20: Performance, Compatibility & Engineering Quality (951-1000)
        // ------------------------------------------------------------------
        player.graphicsBackend = GraphicsBackend.entries
            .firstOrNull { it.name == root.optString("perfBackend", "OPENGL_ES_3") } ?: GraphicsBackend.OPENGL_ES_3
        player.textureCompression.format = root.optString("perfTextureFormat", "ASTC")
        player.textureCompression.vramMbBefore = root.optDouble("perfVramBefore", 480.0).toFloat()
        player.textureCompression.vramMbAfter = root.optDouble("perfVramAfter", 144.0).toFloat()
        player.haptics.enabled = root.optBoolean("perfHaptics", true)
        player.haptics.intensityPct = root.optDouble("perfHapticsIntensity", 70.0).toFloat()
        player.haptics.totalPulses = root.optInt("perfHapticPulses", 0)
        player.frameRate.targetFps = root.optInt("perfTargetFps", 60)
        player.frameRate.selectedFps = player.frameRate.targetFps
        player.frameRate.batterySaver = root.optBoolean("perfBatterySaver", false)
        player.frameRate.cappedFrames = root.optLong("perfCappedFrames", 0L)
        player.perfTelemetry.overlayVisible = root.optBoolean("perfTelemetryOverlay", false)
        player.jsonBackup.exportedCount = root.optInt("perfCloudBackupExports", 0)
        player.jsonBackup.importedCount = root.optInt("perfCloudBackupImports", 0)
        player.jsonBackup.lastExportName = root.optString("perfBackupName", "")
        player.jsonBackup.lastExportDay = root.optInt("perfBackupDay", 0)
        player.eglContext.preserveContext = root.optBoolean("perfPreserveEgl", true)
        player.eglContext.contextLostCount = root.optInt("perfContextLost", 0)
        player.eglContext.contextRestoredCount = root.optInt("perfContextRestored", 0)
        player.autoPause.enabled = root.optBoolean("perfAutoPauseEnabled", true)
        player.autoPause.pauseCount = root.optInt("perfAutoPauseCount", 0)
        player.autoPause.lowBatteryThresholdPct = root.optInt("perfAutoPauseBattery", 5)
        player.throttleProfile.inStationThrottleEnabled = root.optBoolean("perfThrottleEnabled", true)
        player.throttleProfile.stationFps = root.optInt("perfStationFps", 30)
        player.throttleProfile.menuFps = root.optInt("perfMenuFps", 24)
        player.throttleProfile.spaceFps = root.optInt("perfSpaceFps", 60)
        player.safeInsets.insetLeftPx = root.optInt("perfInsetLeft", 0)
        player.safeInsets.insetTopPx = root.optInt("perfInsetTop", 0)
        player.safeInsets.insetRightPx = root.optInt("perfInsetRight", 0)
        player.safeInsets.insetBottomPx = root.optInt("perfInsetBottom", 0)
        player.safeInsets.notchDetected = root.optBoolean("perfNotch", false)
        player.accessibility.talkBackEnabled = root.optBoolean("perfTalkBack", false)
        player.accessibility.contrastModeEnabled = root.optBoolean("perfContrastMode", false)
        player.accessibility.largeTextEnabled = root.optBoolean("perfLargeText", false)
        player.saveSchema.schemaVersion = root.optInt("perfSchemaVersion", 20)
        // Do not erase migration/repair work recorded above when a legacy
        // save predates these counters; otherwise the load path's telemetry
        // would be overwritten by the missing-key default of zero.
        player.saveSchema.migrationsRun = maxOf(
            player.saveSchema.migrationsRun,
            root.optInt("perfSchemaMigrations", 0)
        )
        player.saveSchema.corruptedFieldsRepaired = maxOf(
            player.saveSchema.corruptedFieldsRepaired,
            root.optInt("perfSchemaRepaired", 0)
        )
        player.packaging.bundleEnabled = root.optBoolean("perfBundleEnabled", true)
        player.packaging.r8FullMode = root.optBoolean("perfR8Full", true)
        player.packaging.signedRelease = root.optBoolean("perfSignedRelease", false)
        player.packaging.keystoreAlias = root.optString("perfKeystoreAlias", "")
        player.crashReporting.enabled = false // Consent comes from local privacy settings, never imported saves.
        player.crashReporting.crashCount = root.optInt("perfCrashCount", 0)
        player.crashReporting.logsExported = root.optInt("perfCrashExported", 0)
        player.assetStreaming.currentUsageMb = root.optDouble("perfStreamUsageMb", 120.0).toFloat()
        player.assetStreaming.memoryBudgetMb = root.optDouble("perfStreamBudgetMb", 420.0).toFloat()
        player.shaderCompat.vendor = root.optString("perfShaderVendor", "Mali")
        player.shaderCompat.precisionFallbackActive = root.optBoolean("perfShaderFallback", false)
        player.spatialIndex.gridCells = root.optInt("perfSpatialGrid", 0)
        player.spatialIndex.objectsIndexed = root.optInt("perfSpatialObjects", 0)
        player.fixedTimestep.fixedHz = root.optInt("perfFixedHz", 60)
        player.fixedTimestep.totalSteps = root.optLong("perfTotalPhysicsSteps", 0L)
        player.quaternionHygiene.renormalisations = root.optLong("perfQuatRenormalisations", 0L)
        player.fsdCooldownSec = root.optDouble("physFsdCooldown", 0.0).toFloat().coerceIn(0f, 60f)
        player.radiationDose = root.optDouble("physRadiationDose", 0.0).toFloat().coerceIn(0f, 140f)
        player.lastImpactSpeedMps = root.optDouble("physLastImpact", 0.0)
        player.strictMode.enabled = root.optBoolean("perfStrictMode", true)
        player.strictMode.violationsBlocked = root.optInt("perfStrictBlocked", 0)
        player.leakAudit.openHandles = root.optInt("perfLeakOpenHandles", 0)
        player.leakAudit.leaksFixed = root.optInt("perfLeakFixed", 0)
        player.gyroCalibration.calibrated = root.optBoolean("perfGyroCalibrated", false)
        player.gyroCalibration.driftDegPerSec = root.optDouble("perfGyroDrift", 0.0).toFloat()
        player.multiTouch.maxPointers = 0 // Saved configuration cannot establish device capacity.
        player.multiTouch.supportedPointers = 0
        player.kdocCoverage.documentedSymbols = root.optInt("perfKdocCoverage", 0)
        player.lowMemoryGuard.deviceRamGb = root.optDouble("perfLowRam", 4.0).toFloat()
        player.lowMemoryGuard.downgradeActive = root.optBoolean("perfLowRamDowngrade", false)
        player.thumbnailCache.registered = root.optInt("perfThumbnails", 0)
        player.debugConsole.enabled = false // Session-only; never enable developer tools from a save.
        player.floatingOrigin.shiftsPerformed = root.optInt("perfFloatingShifts", 0)
        player.rtlAudit.layoutsChecked = root.optInt("perfRtlChecks", 0)
        player.thermalMonitor.statusLevel = root.optInt("perfThermalLevel", 0)
        player.thermalMonitor.temperatureC = root.optDouble("perfThermalTemp", 38.0).toFloat()
        player.stressTest.completedRuns = root.optInt("perfStressRuns", 0)
        player.stressTest.simulatedHours = root.optDouble("perfStressHours", 0.0).toFloat()
        player.settingsHub.appVersion = root.optString("perfAppVersion", "1.0.0")
        player.settingsHub.updateChannel = root.optString("perfUpdateChannel", "STABLE")
        player.settingsHub.diagnosticsRuns = root.optInt("perfDiagnosticsRuns", 0)
        player.perfFramesSampled = root.optLong("perfFramesSampled", 0L)
        player.perfPauseEvents = root.optInt("perfPauseEvents", 0)

        root.optJSONObject("perfGraphics")?.let { o ->
            player.graphicsSettings.quality = RenderQualityTier.entries
                .firstOrNull { it.name == o.optString("quality", "HIGH") } ?: RenderQualityTier.HIGH
            player.renderQuality = player.graphicsSettings.quality
            player.graphicsSettings.shadowsEnabled = o.optBoolean("shadows", true)
            player.graphicsSettings.shadowMapSize = o.optInt("shadowSize", 2_048)
            player.graphicsSettings.particlesEnabled = o.optBoolean("particles", true)
            player.graphicsSettings.particleBudget = o.optInt("particleBudget", 6_000)
            player.graphicsSettings.postProcessing = o.optBoolean("postFx", true)
            player.graphicsSettings.bloomEnabled = o.optBoolean("bloom", true)
            player.graphicsSettings.motionBlurEnabled = o.optBoolean("motionBlur", false)
            player.graphicsSettings.skyboxDetail = o.optInt("skybox", 2)
            player.graphicsSettings.textureQuality = o.optInt("texQuality", 3)
            player.graphicsSettings.anisotropicFiltering = o.optInt("aniso", 4)
            player.graphicsSettings.antiAliasingMsaa = o.optInt("msaa", 4)
        }
        root.optJSONArray("perfSaveSlots")?.let { arr ->
            player.saveSlots.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.saveSlots.add(
                    SaveSlotInfo(
                        index = o.optInt("index", i + 1),
                        labelAr = o.optString("labelAr"),
                        labelEn = o.optString("labelEn"),
                        used = o.optBoolean("used", false),
                        day = o.optInt("day", 0),
                        credits = o.optInt("credits", 0),
                        level = o.optInt("level", 1),
                        savedAtEpochSec = o.optLong("savedAt", 0L),
                        sizeKb = o.optInt("sizeKb", 0)
                    )
                )
            }
        }
        root.optJSONArray("perfAutoSaveHistory")?.let { arr ->
            player.autoSaveHistory.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.autoSaveHistory.add(
                    AutoSaveHistoryEntry(
                        id = o.optInt("id", i),
                        day = o.optInt("day", 1),
                        reasonAr = o.optString("reasonAr"),
                        reasonEn = o.optString("reasonEn"),
                        restored = o.optBoolean("restored", false),
                        sizeKb = o.optInt("sizeKb", 240)
                    )
                )
            }
        }
        root.optJSONArray("perfRestorePoints")?.let { arr ->
            player.restorePoints.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.restorePoints.add(
                    RestorePoint(
                        id = o.optInt("id", i),
                        labelAr = o.optString("labelAr"),
                        labelEn = o.optString("labelEn"),
                        day = o.optInt("day", 1),
                        credits = o.optInt("credits", 0),
                        hullPct = o.optDouble("hull", 100.0).toFloat(),
                        reasonAr = o.optString("reasonAr"),
                        reasonEn = o.optString("reasonEn"),
                        used = o.optBoolean("used", false)
                    )
                )
            }
        }
        root.optJSONArray("perfCrashLogs")?.let { arr ->
            player.crashLogs.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.crashLogs.add(
                    CrashLogEntry(
                        id = o.optInt("id", i),
                        timestampDay = o.optInt("day", 1),
                        reasonAr = o.optString("reasonAr"),
                        reasonEn = o.optString("reasonEn"),
                        stackSnippet = o.optString("stack"),
                        fatal = o.optBoolean("fatal", false),
                        exported = o.optBoolean("exported", false)
                    )
                )
            }
        }
        root.optJSONArray("perfAssetPacks")?.let { arr ->
            player.assetPacks.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.assetPacks.add(
                    AssetPackState(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        sizeMb = o.optDouble("sizeMb", 100.0).toFloat(),
                        installed = o.optBoolean("installed", false),
                        downloadable = o.optBoolean("downloadable", true),
                        downloadPct = o.optDouble("pct", 0.0).toFloat(),
                        version = o.optInt("version", 1)
                    )
                )
            }
        }
        root.optJSONArray("perfTestSuites")?.let { arr ->
            player.testSuites.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.testSuites.add(
                    TestSuiteState(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        kind = o.optString("kind"),
                        tests = o.optInt("tests", 0),
                        passed = o.optInt("passed", 0),
                        failed = o.optInt("failed", 0)
                    )
                )
            }
        }
        root.optJSONArray("perfAssetValidations")?.let { arr ->
            player.assetValidations.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.assetValidations.add(
                    AssetValidationRow(
                        asset = o.optString("asset"),
                        hasLod = o.optBoolean("lod", true),
                        axisConventionOk = o.optBoolean("axis", true),
                        balancedWinding = o.optBoolean("winding", true),
                        triangles = o.optInt("triangles", 0)
                    )
                )
            }
        }
        root.optJSONArray("perfLod")?.let { arr ->
            player.lodTiers.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.lodTiers.add(
                    LodTierState(
                        meshFamily = o.optString("family"),
                        tierCount = o.optInt("tiers", 4),
                        activeTier = o.optInt("active", 0),
                        fullTriangles = o.optInt("full", 12_000),
                        drawnTriangles = o.optInt("drawn", 12_000)
                    )
                )
            }
        }
        root.optJSONArray("perfAspectLayouts")?.let { arr ->
            player.aspectLayouts.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.aspectLayouts.add(
                    AspectLayout(
                        ratioLabel = o.optString("ratio"),
                        widthDp = o.optInt("width", 2_340),
                        heightDp = o.optInt("height", 1_080),
                        hudScale = o.optDouble("hudScale", 1.0).toFloat(),
                        columns = o.optInt("columns", 2),
                        foldable = o.optBoolean("foldable", false),
                        passed = o.optBoolean("passed", false),
                        tested = o.optBoolean("passed", false)
                    )
                )
            }
        }
        root.optJSONArray("perfLocaleAudit")?.let { arr ->
            player.localisationAudit.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.localisationAudit.add(
                    LocalisationAudit(
                        key = o.optString("key"),
                        hasArabic = o.optBoolean("ar", true),
                        hasEnglish = o.optBoolean("en", true),
                        mixedScript = o.optBoolean("mixed", false),
                        verified = o.optBoolean("verified", false)
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // Section 19: Multiplayer & Cloud Services (901-950)
        // ------------------------------------------------------------------
        engine.ensureCloudSaves()
        engine.ensureLeaderboards()
        engine.ensureCommunityGoals()
        player.networkOnline = false // Connectivity cannot be restored from a save.
        player.netTransport = NetTransport.entries.firstOrNull { it.name == root.optString("netTransport", "OFFLINE") }
            ?: NetTransport.OFFLINE
        player.sessionPrivacy = SessionPrivacy.entries.firstOrNull { it.name == root.optString("netPrivacy", "SOLO") }
            ?: SessionPrivacy.SOLO
        player.sessionCode = root.optString("netSessionCode", "")
        player.crossPlayEnabled = false // No cross-platform transport.
        player.soloMode = root.optBoolean("netSolo", true)
        player.shareDiscoveriesAnonymously = root.optBoolean("netShareDisc", false)
        player.beaconsDropped = root.optInt("netBeaconsDropped", 0)
        player.tradesCompleted = root.optInt("netTradesCompleted", 0)
        player.rescuesAnswered = root.optInt("netRescuesAnswered", 0)
        player.chatUnread = root.optInt("netChatUnread", 0)
        player.chatTranslations = root.optInt("netChatTranslations", 0)
        player.duelsWon = root.optInt("netDuelsWon", 0)
        player.lanSessions = root.optInt("netLanSessions", 0)
        player.lanHost = false // Hosting requires a live transport, never a saved flag.
        player.economySyncedStations = root.optInt("netEconomyStations", 0)
        player.priceReportsSent = root.optInt("netPriceReports", 0)
        player.expeditionJoins = root.optInt("netExpeditionJoins", 0)
        player.coordinatesShared = root.optInt("netCoordinatesShared", 0)
        player.pollVotes = root.optInt("netPollVotes", 0)
        player.dropsClaimed = root.optInt("netDropsClaimed", 0)
        player.probesDeployed = root.optInt("netProbesDeployed", 0)
        player.squadInvites = root.optInt("netSquadInvites", 0)
        player.openPlayEncountered = root.optInt("netOpenPlayCount", 0)
        player.openPlayGreetings = root.optInt("netOpenPlayGreetings", 0)
        player.netGhostShips = root.optInt("netGhostShips", 0)
        player.ghostReplaysSaved = root.optInt("netGhostReplays", 0)
        player.powerplayMoves = root.optInt("netPowerplayMoves", 0)
        player.cloudPushCount = root.optInt("netCloudPush", 0)
        player.lastCloudSyncDay = root.optInt("netCloudLastSync", 0)
        player.cloudConflictCount = root.optInt("netCloudConflicts", 0)
        player.leaderboardRank = root.optInt("netLeaderboardRank", 0)
        player.sessionSeconds = root.optDouble("netSessionSeconds", 0.0).toFloat()
        player.antiCheatFlags = root.optInt("netAntiCheatFlags", 0)
        player.multicrewSeat = root.optString("netMulticrewSeat", "")
        player.multicrewPilot = root.optString("netMulticrewPilot", "")

        root.optJSONObject("netSquadron")?.let { o ->
            player.squadron.nameAr = o.optString("nameAr", player.squadron.nameAr)
            player.squadron.nameEn = o.optString("nameEn", player.squadron.nameEn)
            player.squadron.tag = o.optString("tag", player.squadron.tag)
            player.squadron.emblem = o.optString("emblem", player.squadron.emblem)
            player.squadron.members = o.optInt("members", player.squadron.members)
            player.squadron.onlineMembers = o.optInt("online", player.squadron.onlineMembers)
            player.squadron.foundedDay = o.optInt("foundedDay", player.squadron.foundedDay)
            player.squadron.treasuryCredits = o.optInt("treasury", 0)
            player.squadron.treasuryMetals = o.optInt("treasuryMetals", 0)
            player.squadron.goalAr = o.optString("goalAr", player.squadron.goalAr)
            player.squadron.goalEn = o.optString("goalEn", player.squadron.goalEn)
            player.squadron.goalPct = o.optDouble("goalPct", 0.0).toFloat()
            player.squadron.reputation = o.optInt("reputation", 0)
            player.squadron.invitesSent = o.optInt("invitesSent", 0)
            player.squadron.invitesAccepted = o.optInt("invitesAccepted", 0)
        }
        root.optJSONArray("netProtectedSystems")?.let { arr ->
            player.squadron.protectedSystems.clear()
            for (i in 0 until arr.length()) player.squadron.protectedSystems.add(arr.optLong(i))
        }
        player.carrier.owned = root.optBoolean("netCarrierOwned", false)
        player.carrier.nameAr = root.optString("netCarrierNameAr", player.carrier.nameAr)
        player.carrier.nameEn = root.optString("netCarrierNameEn", player.carrier.nameEn)
        player.carrier.tritiumTons = root.optInt("netCarrierTritium", 0)
        player.carrier.jumpsMade = root.optInt("netCarrierJumps", 0)
        player.carrier.creditsInvested = root.optInt("netCarrierCredits", 0)
        player.carrier.metalsDonated = root.optInt("netCarrierMetals", 0)

        root.optJSONArray("netPilots")?.let { arr ->
            player.netPilots.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.netPilots.add(
                    NetPilot(
                        id = o.optString("id"),
                        callsign = o.optString("callsign"),
                        hullAr = o.optString("hullAr"),
                        hullEn = o.optString("hullEn"),
                        latencyMs = o.optInt("latency", 50),
                        roleAr = o.optString("roleAr"),
                        roleEn = o.optString("roleEn"),
                        isHost = o.optBoolean("host", false),
                        isFriend = o.optBoolean("friend", false),
                        inMulticrewSeat = o.optString("seat", "")
                    )
                )
            }
        }
        root.optJSONArray("netFriends")?.let { arr ->
            player.friends.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.friends.add(
                    FriendEntry(
                        id = o.optString("id"),
                        callsign = o.optString("callsign"),
                        online = false, // Saved contacts cannot establish current online presence.
                        blocked = o.optBoolean("blocked", false),
                        lastSeenDay = o.optInt("lastSeen", 1)
                    )
                )
            }
        }
        root.optJSONArray("netWingMissions")?.let { arr ->
            player.wingMissions.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.wingMissions.add(
                    WingMission(
                        id = o.optString("id"),
                        titleAr = o.optString("titleAr"),
                        titleEn = o.optString("titleEn"),
                        requiredPilots = o.optInt("required", 2),
                        joinedPilots = o.optInt("joined", 0),
                        progressPct = o.optDouble("progress", 0.0).toFloat(),
                        rewardCredits = o.optInt("reward", 100_000),
                        completed = o.optBoolean("completed", false),
                        isCapitalShipHunt = o.optBoolean("capital", false),
                        bossHullPoints = o.optInt("bossHull", 0),
                        bossHullRemaining = o.optInt("bossHull", 0)
                    )
                )
            }
        }
        root.optJSONArray("netArena")?.let { arr ->
            player.arenaMatches.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.arenaMatches.add(
                    ArenaMatch(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        mode = o.optString("mode"),
                        maxPilots = o.optInt("max", 8),
                        roundsPlayed = o.optInt("rounds", 0),
                        wins = o.optInt("wins", 0),
                        losses = o.optInt("losses", 0),
                        bestTimeSec = o.optDouble("best", 0.0).toFloat(),
                        rankedPoints = o.optInt("points", 0)
                    )
                )
            }
        }
        root.optJSONArray("netCloudSaves")?.let { arr ->
            player.cloudSaves.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.cloudSaves.add(
                    CloudSaveSlot(
                        id = o.optString("id"),
                        deviceAr = o.optString("deviceAr"),
                        deviceEn = o.optString("deviceEn"),
                        lastSyncDay = o.optInt("day", 0),
                        sizeKb = o.optInt("size", 240),
                        version = o.optInt("version", 1),
                        autoSync = o.optBoolean("auto", true),
                        conflict = o.optBoolean("conflict", false),
                        remoteOnly = o.optBoolean("remote", false)
                    )
                )
            }
        }
        root.optJSONArray("netLeaderboard")?.let { arr ->
            player.leaderboard.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.leaderboard.add(
                    LeaderboardEntry(
                        id = o.optString("id"),
                        boardId = o.optString("board"),
                        callsign = o.optString("callsign"),
                        score = o.optLong("score", 0L),
                        displayAr = o.optString("displayAr"),
                        displayEn = o.optString("displayEn"),
                        shipBuild = o.optString("build"),
                        shipName = o.optString("ship"),
                        isPlayer = o.optBoolean("player", false),
                        day = o.optInt("day", 1)
                    )
                )
            }
        }
        root.optJSONArray("netClaims")?.let { arr ->
            player.firstDiscoveryClaims.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.firstDiscoveryClaims.add(
                    FirstDiscoveryClaim(
                        bodyId = o.optString("bodyId"),
                        bodyNameAr = o.optString("bodyAr"),
                        bodyNameEn = o.optString("bodyEn"),
                        firstDiscoverer = o.optString("discoverer"),
                        dayClaimed = o.optInt("day", 1),
                        isPlayer = o.optBoolean("player", false)
                    )
                )
            }
        }
        root.optJSONArray("netBeacons")?.let { arr ->
            player.ghostBeacons.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.ghostBeacons.add(
                    GhostBeacon(
                        id = o.optString("id"),
                        authorCallsign = o.optString("author"),
                        textAr = o.optString("textAr"),
                        textEn = o.optString("textEn"),
                        systemSeed = o.optLong("seed", 0L),
                        kind = o.optString("kind", "MESSAGE"),
                        read = o.optBoolean("read", false),
                        ageDays = o.optInt("age", 1)
                    )
                )
            }
        }
        root.optJSONArray("netTrades")?.let { arr ->
            player.tradeOffers.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.tradeOffers.add(
                    TradeOffer(
                        id = o.optString("id"),
                        partnerCallsign = o.optString("partner"),
                        offerCredits = o.optInt("offer", 0),
                        requestCredits = o.optInt("request", 0),
                        accepted = o.optBoolean("accepted", false),
                        declined = o.optBoolean("declined", false),
                        day = o.optInt("day", 1)
                    )
                )
            }
        }
        root.optJSONArray("netBounties")?.let { arr ->
            player.playerBounties.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.playerBounties.add(
                    PlayerBounty(
                        id = o.optString("id"),
                        criminalCallsign = o.optString("criminal"),
                        amountCredits = o.optInt("amount", 0),
                        reasonAr = o.optString("reasonAr"),
                        reasonEn = o.optString("reasonEn"),
                        postedBy = o.optString("postedBy"),
                        claimed = o.optBoolean("claimed", false),
                        dayPosted = o.optInt("day", 1),
                        expiresDay = o.optInt("expires", 7)
                    )
                )
            }
        }
        root.optJSONArray("netGoals")?.let { arr ->
            player.communityGoals.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.communityGoals.add(
                    CommunityGoal(
                        id = o.optString("id"),
                        titleAr = o.optString("titleAr"),
                        titleEn = o.optString("titleEn"),
                        descriptionAr = "",
                        descriptionEn = "",
                        globalTarget = o.optLong("target", 1L),
                        globalProgress = o.optLong("progress", 0L),
                        participantCount = o.optInt("participants", 0),
                        playerContribution = o.optLong("mine", 0L),
                        tier = o.optInt("tier", 1),
                        completed = o.optBoolean("completed", false)
                    )
                )
            }
        }
        root.optJSONArray("netExpeditions")?.let { arr ->
            player.expeditions.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.expeditions.add(
                    ExpeditionGroup(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        waypoints = o.optInt("waypoints", 8),
                        pilotsJoined = o.optInt("joined", 0),
                        currentWaypoint = o.optInt("current", 0),
                        launched = o.optBoolean("launched", false),
                        completed = o.optBoolean("completed", false),
                        distanceLy = o.optDouble("distance", 0.0).toFloat()
                    )
                )
            }
        }
        root.optJSONArray("netProbes")?.let { arr ->
            player.scoutProbes.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.scoutProbes.add(
                    ScoutProbe(
                        id = o.optString("id"),
                        ownerCallsign = o.optString("owner"),
                        deployed = o.optBoolean("deployed", false),
                        sectorAr = o.optString("sectorAr"),
                        sectorEn = o.optString("sectorEn"),
                        decodedBodies = o.optInt("decoded", 0),
                        sharedWithTeam = o.optBoolean("shared", true),
                        batteryPct = o.optDouble("battery", 100.0).toFloat()
                    )
                )
            }
        }
        root.optJSONArray("netScenarios")?.let { arr ->
            player.customScenarios.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.customScenarios.add(
                    CustomScenario(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        authorCallsign = o.optString("author"),
                        difficulty = o.optInt("difficulty", 2),
                        likes = o.optInt("likes", 0),
                        downloads = o.optInt("downloads", 0),
                        published = o.optBoolean("published", false),
                        playCount = o.optInt("plays", 0)
                    )
                )
            }
        }
        root.optJSONObject("netCoop")?.let { o ->
            player.coopStats.supplyUnits = o.optInt("supply", 0)
            player.coopStats.protectionMissions = o.optInt("protection", 0)
            player.coopStats.discoveriesShared = o.optInt("discovery", 0)
            player.coopStats.rescuesAssisted = o.optInt("rescue", 0)
            player.coopStats.healingGiven = o.optInt("healing", 0)
            player.coopStats.totalXpAwarded = o.optInt("xp", 0)
        }
        root.optJSONObject("netConduct")?.let { o ->
            player.conduct.scorePct = o.optDouble("score", 100.0).toFloat()
            player.conduct.goodRatings = o.optInt("good", 0)
            player.conduct.badRatings = o.optInt("bad", 0)
            player.conduct.reportsFiled = o.optInt("filed", 0)
            player.conduct.reportsAgainst = o.optInt("against", 0)
            player.conduct.dockingPrivilegesRevoked = o.optBoolean("revoked", false)
            player.conduct.commendations = o.optInt("commendations", 0)
        }
        player.notifications.enabled = root.optBoolean("netNotifyEnabled", true)
        player.notifications.quietHours = root.optBoolean("netNotifyQuiet", false)
        player.voiceChannel.enabled = false
        player.voiceChannel.talkingPilots = 0
        player.netPilots.forEach { it.voiceActive = false }
        player.voiceChannel.rangeMeters = root.optDouble("netVoiceRange", 5_000.0).toFloat()
        player.voiceChannel.noiseGatePct = root.optDouble("netVoiceGate", 45.0).toFloat()
        player.webPortal.enabled = false
        player.webPortal.publishedMap = false
        player.webPortal.publishedDiscoveries = false
        player.webPortal.publishedStats = false
        player.webPortal.shareQrReady = false
        player.webPortal.url = "" // Never revive a fabricated or stale public endpoint.
        player.webPortal.views = root.optInt("netPortalViews", 0)
        player.playGames.signedIn = false
        player.playGames.accountsLinked = 0
        player.playGames.lastSyncEpochSec = 0L
        player.playGames.cloudSaveEnabled = false
        player.playGames.gamerTag = root.optString("netPlayGamesTag", "")
        player.playGames.achievementSyncPct = 0f
        player.spectatorDrone.active = root.optBoolean("netSpectatorActive", false)
        player.spectatorDrone.targetCallsign = root.optString("netSpectatorTarget", "")
        player.spectatorDrone.mode = root.optString("netSpectatorMode", "CHASE")

        // ------------------------------------------------------------------
        // Section 18: Progression, Skills, Reputation & Achievements (851-900)
        // ------------------------------------------------------------------
        engine.ensureSkillTree()
        engine.ensureAchievements()
        engine.ensureTitles()
        engine.ensureMilestones()
        engine.ensureAbilities()
        engine.ensureOrnaments()
        engine.ensureCodex()
        engine.ensureTraits()
        engine.ensureChallenges()
        engine.ensureLegendaryChallenges()
        engine.ensureSecretPermits()
        engine.ensureRareDiscoveries()
        engine.ensureReputationStore()
        player.skillPoints = root.optInt("prgSkillPoints", player.skillPoints)
        player.skillPointsSpent = root.optInt("prgSkillSpent", 0)
        player.karma = root.optInt("prgKarma", 0)
        player.alignment = AlignmentAxis.entries.firstOrNull { it.name == root.optString("prgAlignment", "NEUTRAL") }
            ?: AlignmentAxis.NEUTRAL
        player.progressionMode = ProgressionMode.entries.firstOrNull { it.name == root.optString("prgMode", "STANDARD") }
            ?: ProgressionMode.STANDARD
        player.sandboxUnlimited = player.progressionMode == ProgressionMode.SANDBOX
        player.ironmanLives = root.optInt("prgIronLives", 1)
        player.ironmanDeaths = root.optInt("prgIronDeaths", 0)
        player.combatRankIndex = root.optInt("prgCombatRank", 0).coerceIn(0, 9)
        player.tradeRankIndex = root.optInt("prgTradeRank", 0).coerceIn(0, 9)
        player.explorerRankIndex = root.optInt("prgExplorerRank", 0).coerceIn(0, 9)
        player.combatRankXp = root.optInt("prgCombatXp", 0)
        player.tradeRankXp = root.optInt("prgTradeXp", 0)
        player.explorerRankXp = root.optInt("prgExplorerXp", 0)
        player.rankUpsTotal = root.optInt("prgRankUps", 0)
        player.eliteHorizonCelebrated = root.optBoolean("prgEliteHorizon", false)
        player.skillsUnlockedTotal = root.optInt("prgSkillsTotal", 0)
        player.codexEntriesDiscovered = root.optInt("prgCodexCount", 0)
        player.starterPack = StarterPack.entries.firstOrNull { it.name == root.optString("prgStarterPack", "EXPLORER") }
            ?: StarterPack.EXPLORER
        player.equippedTitleId = root.optString("prgEquippedTitle", "")
        player.equippedOrnamentId = root.optString("prgOrnament", "orn_planet")
        player.research.points = root.optInt("prgResearchPts", 0)
        player.research.totalEarned = root.optInt("prgResearchTotal", 0)
        player.research.labLevel = root.optInt("prgLabLevel", 1)
        player.crewHired = root.optInt("prgCrewHired", 0)
        player.crewLost = root.optInt("prgCrewLost", 0)
        player.dailyChallengeDay = root.optInt("prgDailyDay", 0)
        player.dailyChallengeDone = root.optBoolean("prgDailyDone", false)
        player.directiveWeek = root.optInt("prgDirectiveWeek", -1)
        player.prestige.prestigeLevel = root.optInt("prgPrestigeLv", 0)
        player.prestige.dangerMultiplier = root.optDouble("prgPrestigeDanger", 1.0).toFloat()
        player.fireworksShown = root.optInt("prgFireworks", 0)
        player.achievementsChecked = root.optInt("prgAchChecked", 0)
        player.callsignState.callsign = root.optString("prgCallsign", "CMDR-ODYSSEY")
        player.callsignState.scansRecognised = root.optInt("prgCallsignScans", 0)
        player.ironStreak.currentStreak = root.optInt("prgIronStreak", 0)
        player.ironStreak.bestStreak = root.optInt("prgIronBest", 0)
        player.dossier.callsign = root.optString("prgDossierSign", player.callsignState.callsign)
        player.dossier.bioAr = root.optString("prgDossierBioAr", "")
        player.dossier.bioEn = root.optString("prgDossierBioEn", "")
        player.shipRegistration.shipName = root.optString("prgShipName", "Odyssey")
        player.shipRegistration.registrationId = root.optString("prgShipReg", "SO-0001")
        player.shipRegistration.renameCount = root.optInt("prgShipRenames", 0)
        player.menuTheme.currentThemeId = root.optString("prgMenuTheme", "menu_deep_space")
        player.fleetHangar.stationBuilt = root.optBoolean("prgStationBuilt", false)
        player.stationFunding.creditsDonated = root.optInt("prgStationDonated", 0)
        player.stationFunding.stationsFunded = root.optInt("prgStationFunded", 0)
        player.stationFunding.founderTitleEarned = player.stationFunding.creditsDonated >= 250_000
        player.certificate.earned = root.optBoolean("prgCertEarned", false)
        player.certificate.cornersVisited = root.optInt("prgCertCorners", 0)
        player.certificate.centreVisited = root.optBoolean("prgCertCentre", false)
        player.threatScaling.basePirateLevel = root.optInt("prgThreatBase", 1)

        root.optJSONArray("prgSkills")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val node = player.skillNodes.firstOrNull { it.id == o.optString("id") } ?: continue
                node.spentPoints = o.optInt("spent", 0)
                node.unlocked = o.optBoolean("unlocked", node.spentPoints > 0)
            }
        }
        root.optJSONArray("prgAchievements")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val a = player.achievements.firstOrNull { it.id == o.optString("id") } ?: continue
                a.progress = o.optInt("prog", 0)
                a.unlocked = o.optBoolean("unlocked", false)
                a.unlockedDay = o.optInt("day", 0)
            }
        }
        root.optJSONArray("prgTitles")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = player.honorTitles.firstOrNull { it.id == o.optString("id") } ?: continue
                t.earned = o.optBoolean("earned", false)
                t.equipped = t.id == player.equippedTitleId
            }
        }
        root.optJSONArray("prgCrew")?.let { arr ->
            player.crew.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.crew.add(
                    CrewMember(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        role = CrewRole.entries.firstOrNull { it.name == o.optString("role") } ?: CrewRole.NAVIGATOR,
                        skillPiloting = o.optInt("pilot", 2),
                        skillEngineering = o.optInt("eng", 2),
                        skillGunnery = o.optInt("gun", 2),
                        skillScience = o.optInt("sci", 2),
                        level = o.optInt("lvl", 1),
                        xp = o.optInt("xp", 0),
                        salaryPerDay = o.optInt("salary", 120),
                        loyaltyPct = o.optDouble("loyalty", 60.0).toFloat(),
                        aboard = !o.optBoolean("lost", false),
                        lost = o.optBoolean("lost", false)
                    )
                )
            }
        }
        root.optJSONArray("prgMasteries")?.let { arr ->
            player.shipMasteries.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val hull = ShipHullType.entries.firstOrNull { it.name == o.optString("hull") } ?: continue
                player.shipMasteries.add(
                    ShipMastery(
                        hull = hull,
                        masteryXp = o.optInt("xp", 0),
                        rank = o.optInt("rank", 0),
                        decalUnlocked = o.optBoolean("decal", false),
                        paintUnlocked = o.optBoolean("paint", false),
                        engineTintUnlocked = o.optBoolean("engine", false)
                    )
                )
            }
        }
        root.optJSONArray("prgCodex")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val c = player.codexCategories.firstOrNull { it.id == o.optString("id") } ?: continue
                c.discoveredEntries = o.optInt("found", 0).coerceIn(0, c.totalEntries)
            }
        }
        root.optJSONArray("s7CodexIds")?.let { arr ->
            player.discoveredCodexIds.clear()
            for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let { player.discoveredCodexIds.add(it) }
        }
        root.optJSONArray("s7Glyphs")?.let { arr ->
            player.learnedGlyphs.clear()
            for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let { player.learnedGlyphs.add(it) }
        }
        root.optJSONArray("s7Riddles")?.let { arr ->
            player.solvedRiddles.clear()
            for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let { player.solvedRiddles.add(it) }
        }
        root.optJSONArray("s7Journal")?.let { arr ->
            player.journal.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = runCatching { JournalKind.valueOf(o.optString("kind")) }.getOrDefault(JournalKind.STORY)
                player.journal.add(
                    JournalEntry(
                        id = "j_${o.optInt("day", 0)}_${kind.name}_$i",
                        day = o.optInt("day", 0),
                        kind = kind,
                        textAr = o.optString("ar"),
                        textEn = o.optString("en")
                    )
                )
            }
        }
        player.rivalEncounters = root.optInt("s7Rival", 0)
        player.deathCount = root.optInt("s7Deaths", 0)
        player.lastNewsId = root.optString("s7News", "")
        root.optJSONArray("prgMilestones")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val m = player.milestones.firstOrNull { it.id == o.optString("id") } ?: continue
                m.currentValue = o.optLong("cur", 0L)
                m.reached = o.optBoolean("reached", false)
            }
        }
        root.optJSONArray("prgPresets")?.let { arr ->
            player.loadoutPresets.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val hull = ShipHullType.entries.firstOrNull { it.name == o.optString("hull") } ?: player.hullType
                player.loadoutPresets.add(
                    LoadoutPreset(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        hull = hull,
                        weaponProfile = o.optString("weapon", "BALANCED"),
                        utilityProfile = o.optString("utility", "BALANCED"),
                        cargoProfile = o.optString("cargo", "BALANCED")
                    )
                )
            }
        }
        root.optJSONArray("prgRelics")?.let { arr ->
            player.prestige.relicsKept.clear()
            for (i in 0 until arr.length()) player.prestige.relicsKept.add(arr.optString(i))
        }
        root.optJSONArray("prgTrophies")?.let { arr ->
            player.cockpitTrophies.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.cockpitTrophies.add(
                    CockpitTrophy(
                        id = o.optString("id"),
                        nameAr = o.optString("nameAr"),
                        nameEn = o.optString("nameEn"),
                        kind = "BOSS",
                        bossName = o.optString("boss")
                    )
                )
            }
        }
        root.optJSONArray("prgWeapons")?.let { arr ->
            player.weaponDiversity.weaponUseCounts.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.weaponDiversity.weaponUseCounts[o.optString("id")] = o.optInt("uses", 0)
            }
        }
        for (o in player.ornaments) o.equipped = o.id == player.equippedOrnamentId
        for (t in player.honorTitles) t.equipped = t.id == player.equippedTitleId
        engine.updateThreatScaling()

        // ------------------------------------------------------------------
        // Section 17: UI, Gameplay Flow & Controls (801-850)
        // ------------------------------------------------------------------
        player.controlScheme = ControlScheme.entries
            .firstOrNull { it.name == root.optString("uiScheme", "DUAL_STICKS") } ?: ControlScheme.DUAL_STICKS
        player.activeControlProfileId = root.optString("uiProfileId", "prof_explore")
        player.gyroSensitivityPct = root.optDouble("uiGyroSens", 55.0).toFloat()
        player.invertYAxis = root.optBoolean("uiInvertY", false)
        player.pitchCurvePct = root.optDouble("uiPitchCurve", 50.0).toFloat()
        player.yawCurvePct = root.optDouble("uiYawCurve", 50.0).toFloat()
        player.rollCurvePct = root.optDouble("uiRollCurve", 50.0).toFloat()
        player.gamepadDeadzonePct = root.optDouble("uiDeadzone", 12.0).toFloat()
        player.gamepadConnected = root.optBoolean("uiGamepad", false)
        player.timeWarpFactor = root.optInt("uiTimeWarp", 1).coerceIn(1, 4)
        player.fovDegrees = root.optDouble("uiFov", 62.0).toFloat()
        player.cameraRigMode = CameraRigMode.entries
            .firstOrNull { it.name == root.optString("uiCameraRig", "CHASE") } ?: CameraRigMode.CHASE
        player.orbitYawRad = root.optDouble("uiOrbitYaw", 0.0).toFloat()
        player.orbitPitchRad = root.optDouble("uiOrbitPitch", 0.4).toFloat()
        player.orbitDistance = root.optDouble("uiOrbitDist", 95.0)
        player.colorblindMode = ColorblindMode.entries
            .firstOrNull { it.name == root.optString("uiColorblind", "OFF") } ?: ColorblindMode.OFF
        player.textScalePreset = TextScalePreset.entries
            .firstOrNull { it.name == root.optString("uiTextScale", "NORMAL") } ?: TextScalePreset.NORMAL
        player.reduceFlicker = root.optBoolean("uiReduceFlicker", false)
        player.reduceScreenShake = root.optBoolean("uiReduceShake", false)
        player.hudOpacityPct = root.optDouble("uiHudOpacity", 88.0).toFloat()
        player.hudScalePct = root.optDouble("uiHudScale", 100.0).toFloat()
        player.cleanHudActive = root.optBoolean("uiCleanHud", false)
        player.foldableLayoutEnabled = root.optBoolean("uiFoldable", true)
        player.powerPreset = PowerPreset.entries
            .firstOrNull { it.name == root.optString("uiPowerPreset", "BALANCED") } ?: PowerPreset.BALANCED
        player.academyActive = root.optBoolean("uiAcademyActive", false)
        player.academyIndex = root.optInt("uiAcademyIndex", 0)
        player.academyCompleted = root.optBoolean("uiAcademyDone", false)
        player.tapLocks = root.optInt("uiTapLocks", 0)
        player.routePlansComputed = root.optInt("uiRoutes", 0)
        player.timesWarped = root.optInt("uiWarped", 0)
        player.hudToastsShown = root.optInt("uiToastsShown", 0)
        player.loadingTipCount = root.optInt("uiTips", 0)
        player.missileCamShots = root.optInt("uiMissileCams", 0)
        player.careerStats.shipsDestroyed = root.optInt("uiKills", 0)
        player.careerStats.jumpsMade = root.optInt("uiJumps", 0)
        player.careerStats.asteroidsMined = root.optInt("uiMined", 0)
        player.careerStats.topSpeedMs = root.optDouble("uiTopSpeed", 0.0)
        player.careerStats.distanceLy = root.optDouble("uiDistanceLy", 0.0)
        player.careerStats.missionsCompleted = root.optInt("uiMissionsDone", 0)
        player.mapFilter.starKindFilter = root.optString("uiMapStarKind", "ALL")
        player.mapFilter.economyFilter = root.optString("uiMapEconomy", "ALL")
        player.mapFilter.securityFilter = root.optString("uiMapSecurity", "ALL")
        player.mapFilter.unexploredOnly = root.optBoolean("uiMapUnexplored", false)
        player.mapCamera.zoom = root.optDouble("uiMapZoom", 1.0).toFloat()
        player.mapCamera.yawRad = root.optDouble("uiMapYaw", 0.35).toFloat()
        player.mapCamera.pitchRad = root.optDouble("uiMapPitch", 0.55).toFloat()
        root.optJSONArray("uiProfiles")?.let { arr ->
            if (arr.length() > 0) player.controlProfiles.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.controlProfiles.add(
                    ControlProfile(
                        id = o.optString("id", "prof_$i"),
                        nameAr = o.optString("nameAr", "ملف"),
                        nameEn = o.optString("nameEn", "Profile"),
                        scheme = ControlScheme.entries
                            .firstOrNull { it.name == o.optString("scheme", "DUAL_STICKS") } ?: ControlScheme.DUAL_STICKS,
                        sensitivityPct = o.optDouble("sens", 55.0).toFloat(),
                        deadzonePct = o.optDouble("deadzone", 8.0).toFloat(),
                        invertY = o.optBoolean("invertY", false),
                        pitchCurvePct = o.optDouble("pitch", 50.0).toFloat(),
                        yawCurvePct = o.optDouble("yaw", 50.0).toFloat(),
                        rollCurvePct = o.optDouble("roll", 50.0).toFloat(),
                        hudScalePct = o.optDouble("hudScale", 100.0).toFloat(),
                        hudOpacityPct = o.optDouble("hudOpacity", 88.0).toFloat(),
                        thumbsBothSides = o.optBoolean("thumbs", false)
                    )
                )
            }
        }
        root.optJSONArray("uiHudElements")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val el = player.hudElements.firstOrNull { it.id == o.optString("id", "") } ?: continue
                el.xPct = o.optDouble("x", el.xPct.toDouble()).toFloat()
                el.yPct = o.optDouble("y", el.yPct.toDouble()).toFloat()
                el.scalePct = o.optDouble("scale", el.scalePct.toDouble()).toFloat()
                el.opacityPct = o.optDouble("opacity", el.opacityPct.toDouble()).toFloat()
                el.visible = o.optBoolean("visible", true)
            }
        }
        player.historicTrail.clear()
        root.optJSONArray("uiTrail")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.historicTrail.add(
                    HistoricTrailPoint(
                        seed = o.optLong("seed", 0L),
                        nameAr = o.optString("nameAr", ""),
                        nameEn = o.optString("nameEn", ""),
                        pos = Vec3d(o.optDouble("x", 0.0), o.optDouble("y", 0.0), o.optDouble("z", 0.0)),
                        dayVisited = o.optInt("day", 0)
                    )
                )
            }
        }
        player.toasts.clear()

        // ------------------------------------------------------------------
        // Section 16: Audio, Music & Sound Mixing (751-800)
        // ------------------------------------------------------------------
        player.masterVolumePct = root.optDouble("audMaster", 100.0).toFloat()
        player.musicVolumePct = root.optDouble("audMusic", 75.0).toFloat()
        player.sfxVolumePct = root.optDouble("audSfx", 85.0).toFloat()
        player.shipAiVolumePct = root.optDouble("audAi", 90.0).toFloat()
        player.ambienceVolumePct = root.optDouble("audAmb", 60.0).toFloat()
        player.radioVolumePct = root.optDouble("audRadio", 70.0).toFloat()
        player.uiVolumePct = root.optDouble("audUi", 70.0).toFloat()
        player.audioMuted = root.optBoolean("audMuted", false)
        engine.soundEngine?.muted = player.audioMuted
        player.audioOutputMode = AudioOutputMode.entries
            .firstOrNull { it.name == root.optString("audOutput", "STEREO") } ?: AudioOutputMode.STEREO
        player.nightModeAudio = root.optBoolean("audNight", false)
        player.dynamicRangePct = root.optDouble("audDynRange", 60.0).toFloat()
        player.vacuumRealismEnabled = root.optBoolean("audVacuumRealism", false)
        player.vacuumMuffledActive = root.optBoolean("audMuffled", false)
        player.musicDirector.mood = MusicMood.entries
            .firstOrNull { it.name == root.optString("audMood", "EXPLORATION") } ?: MusicMood.EXPLORATION
        player.musicDirector.targetMood = MusicMood.entries
            .firstOrNull { it.name == root.optString("audMoodTarget", "EXPLORATION") } ?: MusicMood.EXPLORATION
        player.musicDirector.intensityPct = root.optDouble("audIntensity", 25.0).toFloat()
        player.musicDirector.bpm = root.optInt("audBpm", 76)
        player.musicDirector.tracksPlayed = root.optInt("audTracks", 0)
        player.musicDirector.stingersTriggered = root.optInt("audStingers", 0)
        player.radioPlaying = root.optBoolean("audRadioPlaying", false)
        player.radioPlayerOpen = root.optBoolean("audRadioOpen", false)
        player.radioStationIndex = root.optInt("audRadioStation", 0).coerceIn(0, engine.radioStations.size - 1)
        player.currentRadioTrackIndex = root.optInt("audRadioTrack", 0)
        player.radioTracksPlayed = root.optInt("audRadioPlayed", 0)
        player.radioStationsHeard = root.optString("audStationsHeard", "")
            .split(",")
            .filter { it.isNotBlank() }
            .toMutableList()
        player.signalsDecoded = root.optInt("audSignalsDecoded", 0)
        player.morseBurstsHeard = root.optInt("audMorseHeard", 0)
        player.hullCreaks = root.optInt("audCreaks", 0)
        player.hullCreaksEnabled = root.optBoolean("audCreaksOn", true)
        player.shieldCrackles = root.optInt("audShieldCrackles", 0)
        player.dopplerFlyBys = root.optInt("audDoppler", 0)
        player.uiVoicesPlayed = root.optInt("audUiVoices", 0)
        player.levelUpsCelebrated = root.optInt("audLevelUps", 0)
        player.powerSequencesPlayed = root.optInt("audPowerSeqs", 0)
        player.heatSinkEjects = root.optInt("audHeatSinks", 0)
        player.proximityBeeps = root.optInt("audProximityBeeps", 0)
        player.sonicBooms = root.optInt("audSonicBooms", 0)
        player.thundersHeard = root.optInt("audThunders", 0)
        player.ionStormsHeard = root.optInt("audIonStorms", 0)
        player.fuelScoopWhooshes = root.optInt("audScoops", 0)
        player.dockingClampsPlayed = root.optInt("audClamps", 0)
        player.airlockSeals = root.optInt("audAirlocks", 0)
        player.engineVoiceChanges = root.optInt("audEngineChanges", 0)
        player.cockpitPressurised = root.optBoolean("audPressurised", true)
        player.signalIntercepts.clear()
        root.optJSONArray("audSignalList")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.signalIntercepts.add(
                    RadioSignalIntercept(
                        id = o.optString("id", "sig_$i"),
                        kind = RadioSignalKind.entries
                            .firstOrNull { it.name == o.optString("kind", "MORSE") } ?: RadioSignalKind.MORSE,
                        strengthPct = o.optDouble("strength", 40.0).toFloat(),
                        pattern = o.optString("pattern", ".-"),
                        sourceDescAr = o.optString("srcAr", "بث مجهول"),
                        sourceDescEn = o.optString("srcEn", "Unknown broadcast"),
                        decoded = o.optBoolean("decoded", false),
                        decodedChars = o.optString("pattern", ".-").length * 2
                    )
                )
            }
        }
        engine.soundEngine?.mixer?.vacuumMuffled = player.vacuumMuffledActive
        engine.soundEngine?.mixer?.nightMode = player.nightModeAudio
        engine.soundEngine?.mixer?.dynamicRangePct = player.dynamicRangePct
        engine.soundEngine?.vacuumRealism = player.vacuumRealismEnabled

        // ------------------------------------------------------------------
        // Section 15: Graphics, Visual Effects & Engine (701-750)
        // ------------------------------------------------------------------
        player.renderQuality = RenderQualityTier.entries.firstOrNull { it.name == root.optString("gfxQuality", "HIGH") }
            ?: RenderQualityTier.HIGH
        player.laserColour = LaserColour.entries.firstOrNull { it.name == root.optString("gfxLaser", "CYAN") }
            ?: LaserColour.CYAN
        player.pbrEnabled = root.optBoolean("gfxPbr", true)
        player.normalMapsEnabled = root.optBoolean("gfxNormal", true)
        player.ambientOcclusionPct = root.optDouble("gfxAo", 65.0).toFloat()
        player.metallicPct = root.optDouble("gfxMetallic", 55.0).toFloat()
        player.roughnessPct = root.optDouble("gfxRoughness", 38.0).toFloat()
        player.shadowsEnabled = root.optBoolean("gfxShadows", true)
        player.shadowCascades = root.optInt("gfxCascades", 3)
        player.emissiveThrustersPct = root.optDouble("gfxEmissive", 80.0).toFloat()
        player.reverseZEnabled = root.optBoolean("gfxReverseZ", true)
        player.msaaEnabled = root.optBoolean("gfxMsaa", true)
        player.fxaaEnabled = root.optBoolean("gfxFxaa", true)
        player.adaptiveTessellationPct = root.optDouble("gfxTess", 60.0).toFloat()
        player.postProcess.bloomStrength = root.optDouble("gfxBloom", 0.55).toFloat()
        player.postProcess.lensFlareIntensity = root.optDouble("gfxFlare", 0.6).toFloat()
        player.postProcess.anamorphicStreak = root.optDouble("gfxAnamorphic", 0.35).toFloat()
        player.postProcess.vignette = root.optDouble("gfxVignette", 0.18).toFloat()
        player.postProcess.filmGrain = root.optDouble("gfxGrain", 0.05).toFloat()
        player.postProcess.chromaticAberration = root.optDouble("gfxChromatic", 0.0).toFloat()
        player.postProcess.depthOfField = root.optDouble("gfxDof", 0.0).toFloat()
        player.toneMapping.acesEnabled = root.optBoolean("gfxAces", true)
        player.toneMapping.exposure = root.optDouble("gfxExposure", 1.0).toFloat()
        player.toneMapping.targetExposure = player.toneMapping.exposure
        player.toneMapping.autoExposureEnabled = root.optBoolean("gfxAutoExposure", true)
        player.toneMapping.hdr10Enabled = root.optBoolean("gfxHdr", false)
        player.toneMapping.wideColorGamut = root.optBoolean("gfxWide", false)
        player.cockpitGlass.frostPct = root.optDouble("gfxFrost", 0.0).toFloat()
        player.cockpitGlass.crackPct = root.optDouble("gfxCrack", 0.0).toFloat()
        player.cockpitGlass.iceBuildUpPct = root.optDouble("gfxIce", 0.0).toFloat()
        player.cockpitGlass.condensationPct = root.optDouble("gfxCondensation", 0.0).toFloat()
        player.cockpitGlass.refractionPct = player.cockpitGlass.crackPct * 0.8f
        player.reflectionProbe.intensity = root.optDouble("gfxProbeIntensity", 1.0).toFloat()
        player.reflectionProbe.goldFoilBoost = root.optDouble("gfxFoil", 0.0).toFloat()
        player.volumetric.nebulaDensityPct = root.optDouble("gfxNebulaDensity", 45.0).toFloat()
        player.volumetric.godRayStrengthPct = root.optDouble("gfxGodRays", 55.0).toFloat()
        player.volumetric.lightShaftsEnabled = root.optBoolean("gfxShafts", true)
        player.cockpitPresentation.pilotVisible = root.optBoolean("gfxPilotVisible", true)
        player.cockpitPresentation.diegeticHudEnabled = root.optBoolean("gfxDiegetic", true)
        player.cockpitPresentation.displayFlickerPct = root.optDouble("gfxFlicker", 3.0).toFloat()
        player.shockwavesSpawned = root.optInt("gfxShockwaves", 0)
        player.shieldRipplesSpawned = root.optInt("gfxRipples", 0)
        player.lightningArcsSpawned = root.optInt("gfxArcs", 0)
        player.scanGridsDrawn = root.optInt("gfxGrids", 0)
        player.scorchDecalsApplied = root.optInt("gfxDecals", 0)
        player.debrisSpawned = root.optInt("gfxDebris", 0)
        player.sparksEmitted = root.optInt("gfxSparks", 0)
        player.hyperspaceEntries = root.optInt("gfxHyperspace", 0)
        player.cockpitCracksSuffered = root.optInt("gfxCracks", 0)
        player.frostEvents = root.optInt("gfxFrostEvents", 0)
        player.iceMeltEvents = root.optInt("gfxIceMelts", 0)
        player.chromaticPulses = root.optInt("gfxChromPulses", 0)
        player.screenshotsTaken = root.optInt("gfxScreenshots", 0)
        player.laserPresetsUnlocked = root.optString("gfxLasers", "CYAN")
            .split(",")
            .mapNotNull { name -> LaserColour.entries.firstOrNull { it.name == name.trim() } }
            .toMutableList()
        if (player.laserPresetsUnlocked.isEmpty()) player.laserPresetsUnlocked.add(LaserColour.CYAN)
        player.floatingDebris.clear()
        root.optJSONArray("gfxDebrisList")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.floatingDebris.add(
                    FloatingDebris(
                        id = o.optString("id", "debris_$i"),
                        pos = Vec3d(o.optDouble("x", 0.0), o.optDouble("y", 0.0), o.optDouble("z", 0.0)),
                        vel = Vec3d(o.optDouble("vx", 0.0), o.optDouble("vy", 0.0), o.optDouble("vz", 0.0)),
                        sizeMeters = o.optDouble("size", 10.0).toFloat(),
                        spinAxis = Vec3(0.3f, 1f, 0.2f).normalized(),
                        spinAngle = 0f,
                        lifeSeconds = o.optDouble("life", 200.0).toFloat(),
                        isGlowing = o.optBoolean("glow", false)
                    )
                )
            }
        }
        player.floatingDebrisCount = player.floatingDebris.size
        player.surfaceDecals.clear()
        root.optJSONArray("gfxDecalList")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.surfaceDecals.add(
                    SurfaceDecal(
                        id = o.optString("id", "decal_$i"),
                        targetId = o.optString("target", "player_hull"),
                        kindAr = o.optString("kindAr", "أثر حرق"),
                        kindEn = o.optString("kindEn", "Scorch"),
                        opacity = o.optDouble("opacity", 0.5).toFloat(),
                        fadePerSecond = o.optDouble("fade", 0.02).toFloat()
                    )
                )
            }
        }
        player.visualEffects.clear()

        // ------------------------------------------------------------------
        // Section 14: Story, Narrative & Branching Missions (651-700)
        // ------------------------------------------------------------------
        engine.ensureSection14Story()
        player.storyPath = StoryPath.entries.firstOrNull { it.name == root.optString("styPath", "INEXPERIENCED_EXPLORER") }
            ?: StoryPath.INEXPERIENCED_EXPLORER
        player.storyChapterIndex = root.optInt("styChapter", 0)
        player.storyChaptersCompleted = root.optInt("styCompleted", 0)
        player.storyHonourPoints = root.optInt("styHonour", 0)
        player.storyCinematicsPlayed = root.optInt("styCinematics", 0)
        player.prologueSeen = root.optBoolean("styPrologue", false)
        player.endlessModeUnlocked = root.optBoolean("styEndless", false)
        player.flashbacksSeen = root.optInt("styFlashbacks", 0)
        player.blackBoxesRecovered = root.optInt("styBlackBoxes", 0)
        player.generationShipsFound = root.optInt("styGenShips", 0)
        player.rumorsInvestigated = root.optInt("styRumorsInv", 0)
        player.rumorsClaimed = root.optInt("styRumorsClaimed", 0)
        player.contractsCompletedTotal = root.optInt("styContracts", 0)
        player.contractsBetrayedTotal = root.optInt("styBetrayals", 0)
        player.escortsCompleted = root.optInt("styEscorts", 0)
        player.stealthMissionsDone = root.optInt("styStealth", 0)
        player.evacuationMissionsDone = root.optInt("styEvac", 0)
        player.waveDefenseWaves = root.optInt("styWaves", 0)
        player.assassinationsTimed = root.optInt("styAssassinations", 0)
        player.deliveriesOnTime = root.optInt("styDeliveries", 0)
        player.vipTransportsDone = root.optInt("styVip", 0)
        player.prototypesTested = root.optInt("styPrototypes", 0)
        player.satellitesRecovered = root.optInt("stySatellites", 0)
        player.ecologyProjectsDone = root.optInt("styEcology", 0)
        player.archaeologySitesRestored = root.optInt("styArchaeology", 0)
        player.cipherLocksOpened = root.optInt("styCiphers", 0)
        player.encounterCount = root.optInt("styEncounters", 0)
        player.ambushesSurvived = root.optInt("styAmbushes", 0)
        player.companionLoyaltyPoints = root.optInt("styCompanionPts", 0)
        player.ancientKeys.keysFound = root.optInt("styKeysFound", 0).coerceIn(0, player.ancientKeys.keysTotal)
        player.ancientKeys.glyphsDecoded = root.optInt("styGlyphs", 0).coerceIn(0, player.ancientKeys.glyphsTotal)
        player.ancientKeys.gateCoordinatesKnown = root.optBoolean("styGateCoords", false)
        player.crisisState.kind = GalacticCrisisKind.entries
            .firstOrNull { it.name == root.optString("styCrisisKind", "NONE") } ?: GalacticCrisisKind.NONE
        player.crisisState.active = root.optBoolean("styCrisisActive", false)
        player.crisisState.resolved = root.optBoolean("styCrisisResolved", false)
        player.crisisState.victory = root.optBoolean("styCrisisVictory", false)
        player.crisisState.factionsUnited = root.optInt("styCrisisUnited", 0)
        player.crisisState.daysRemaining = root.optInt("styCrisisDays", 30)
        player.shipAi.name = root.optString("styAiName", player.shipAi.name)
        player.shipAi.trustLevel = root.optInt("styAiTrust", 0)
        player.shipAi.humourPct = root.optInt("styAiHumour", 40)
        player.shipAi.formalityPct = root.optInt("styAiFormality", 60)
        player.shipAi.combatBiasPct = root.optInt("styAiCombat", 50)
        player.shipAi.conversationCount = root.optInt("styAiTalks", 0)
        player.shipAi.learnedStyle = root.optString("styAiStyle", "BALANCED")
        player.campaignSummary.endlessModeUnlocked = root.optBoolean("styEndlessUnlocked", false)
        player.campaignSummary.endingTitleAr = root.optString("styEndingAr", "")
        player.campaignSummary.endingTitleEn = root.optString("styEndingEn", "")

        root.optJSONArray("styChaptersArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ch = player.storyChapters.getOrNull(o.optInt("idx", i)) ?: continue
                ch.unlocked = o.optBoolean("unlocked", ch.unlocked)
                ch.completed = o.optBoolean("completed", ch.completed)
                ch.objectiveProgress = o.optInt("progress", ch.objectiveProgress)
            }
        }
        root.optJSONArray("styDecisionsArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.storyDecisions.add(
                    StoryDecision(
                        id = o.optString("id"),
                        chapterIndex = o.optInt("chapter", 0),
                        promptAr = "قرار", promptEn = "Decision",
                        choiceAr = o.optString("choice"), choiceEn = o.optString("choice"),
                        consequencesAr = "", consequencesEn = "",
                        pathAlignment = StoryPath.entries.firstOrNull { it.name == o.optString("path") }
                    )
                )
            }
        }
        root.optJSONArray("styContractsArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val c = player.storyContracts.firstOrNull { it.id == o.optString("id") } ?: continue
                c.accepted = o.optBoolean("accepted", c.accepted)
                c.completed = o.optBoolean("completed", c.completed)
                c.failed = o.optBoolean("failed", c.failed)
                c.progress = o.optInt("progress", c.progress)
                c.timerSeconds = o.optDouble("timer", c.timerSeconds.toDouble()).toFloat()
            }
        }
        root.optJSONArray("styCompanionsArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val c = player.companions.firstOrNull { it.id == o.optString("id") } ?: continue
                c.loyaltyLevel = o.optInt("loyalty", c.loyaltyLevel)
                c.loyaltyPoints = o.optInt("points", c.loyaltyPoints)
                c.personalQuestStage = o.optInt("stage", c.personalQuestStage)
                c.personalQuestDone = o.optBoolean("done", c.personalQuestDone)
            }
        }
        player.captainLog.clear()
        root.optJSONArray("styLogArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.captainLog.add(
                    CaptainLogEntry(
                        day = o.optInt("day", 1),
                        kindAr = o.optString("kAr"),
                        kindEn = o.optString("kEn"),
                        bodyAr = o.optString("bAr"),
                        bodyEn = o.optString("bEn"),
                        systemNameAr = o.optString("sysAr"),
                        systemNameEn = o.optString("sysEn")
                    )
                )
            }
        }
        root.optJSONArray("styInboxArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.inboxMessages.firstOrNull { it.id == o.optString("id") }?.read = o.optBoolean("read", false)
            }
        }
        player.museumExhibits.clear()
        root.optJSONArray("styMuseumArr")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                player.museumExhibits.add(
                    MuseumExhibit(
                        relicId = o.optString("id"),
                        nameAr = o.optString("ar"),
                        nameEn = o.optString("en"),
                        kindAr = "",
                        kindEn = "",
                        dayDonated = o.optInt("day", 1),
                        prestige = o.optInt("prestige", 0)
                    )
                )
            }
        }
        player.historicRelicsScanned.clear()
        root.optJSONArray("styRelicsArr")?.let { arr ->
            for (i in 0 until arr.length()) player.historicRelicsScanned.add(arr.optString(i))
        }

        player.miningRightsClaims.clear()
        root.optJSONArray("miningRights")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ro = arr.optJSONObject(i) ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == ro.optString("resource") } ?: ResourceType.IRON
                player.miningRightsClaims.add(
                    MiningRightsClaim(
                        fieldId = ro.optString("fieldId"),
                        systemSeed = ro.optLong("systemSeed", 0L),
                        nameAr = ro.optString("nameAr"),
                        nameEn = ro.optString("nameEn"),
                        resource = res,
                        dailyYield = ro.optInt("yield", 3),
                        daysLeft = ro.optInt("daysLeft", 7)
                    )
                )
            }
        }

        player.escortContracts.clear()
        root.optJSONArray("escorts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val eo = arr.optJSONObject(i) ?: continue
                player.escortContracts.add(
                    EscortContract(
                        id = eo.optString("id"),
                        callsignAr = eo.optString("callsignAr"),
                        callsignEn = eo.optString("callsignEn"),
                        firepower = eo.optInt("firepower", 55),
                        dailyCost = eo.optInt("dailyCost", 240),
                        daysLeft = eo.optInt("daysLeft", 3),
                        piratesKilled = eo.optInt("kills", 0)
                    )
                )
            }
        }

        player.geoDataListings.clear()
        root.optJSONArray("geoListings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val go = arr.optJSONObject(i) ?: continue
                player.geoDataListings.add(
                    GeoDataListing(
                        id = go.optString("id"),
                        planetNameAr = go.optString("planetAr"),
                        planetNameEn = go.optString("planetEn"),
                        systemNameAr = go.optString("sysAr"),
                        systemNameEn = go.optString("sysEn"),
                        valueCredits = go.optInt("value", 0),
                        rare = go.optBoolean("rare", false)
                    )
                )
            }
        }

        root.optJSONArray("stationMarkets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val stId = so.optString("id")
                val st = (systems + engine.currentSystem()).flatMap { it.stations }.firstOrNull { it.id == stId } ?: continue
                StationSpecialization.fromId(so.optString("spec"))?.let { st.specialization = it }
                st.techTier = so.optInt("tier", st.techTier).coerceIn(1, 4)
                st.fuelReservesPct = so.optDouble("fuel", 100.0).toFloat().coerceIn(0f, 100f)
                so.optJSONObject("stock")?.let { stockObj ->
                    for (res in ResourceType.entries) st.stock[res] = stockObj.optInt(res.id, st.stock[res] ?: 0)
                }
                so.optJSONObject("demand")?.let { demandObj ->
                    for (res in ResourceType.entries) st.demand[res] = demandObj.optInt(res.id, st.demand[res] ?: 0)
                }
                st.vault.clear()
                so.optJSONObject("vault")?.let { vaultObj ->
                    for (res in ResourceType.entries) {
                        val qty = vaultObj.optInt(res.id, 0)
                        if (qty > 0) st.vault[res] = qty
                    }
                }
            }
        }

        // Section 9 station auctions, sieges & rare goods restore. The galaxy
        // generator already supplies defaults; replace them when saved arrays
        // are present rather than appending duplicate copies on every load.
        root.optJSONArray("auctions")?.let { arr ->
            (systems + engine.currentSystem()).forEach { it.auctions.clear() }
            for (i in 0 until arr.length()) {
                val lo = arr.optJSONObject(i) ?: continue
                val host = (systems + engine.currentSystem()).firstOrNull { it.seed == lo.optLong("sysSeed", 0L) } ?: continue
                val shipId = lo.optString("ship", "")
                host.auctions.add(
                    AuctionLot(
                        id = lo.optString("id"),
                        titleAr = lo.optString("titleAr"),
                        titleEn = lo.optString("titleEn"),
                        currentBid = lo.optInt("bid", 0),
                        isBlueprint = lo.optBoolean("isBlueprint", false),
                        ship = ShipHullType.entries.firstOrNull { it.id == shipId },
                        blueprintId = lo.optString("blueprintId", "").takeIf { it.isNotEmpty() },
                        hoursLeft = lo.optDouble("hoursLeft", 24.0).toFloat()
                    )
                )
            }
        }
        root.optJSONArray("marketSieges")?.let { arr ->
            (systems + engine.currentSystem()).forEach { it.marketSieges.clear() }
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val host = (systems + engine.currentSystem()).firstOrNull { it.seed == so.optLong("sysSeed", 0L) } ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == so.optString("resource") } ?: continue
                host.marketSieges.add(
                    MarketSiege(
                        stationId = so.optString("stationId"),
                        resource = res,
                        hoursLeft = so.optDouble("hoursLeft", 4.0).toFloat(),
                        priceMultiplier = so.optDouble("mult", 2.2).toFloat()
                    )
                )
            }
        }
        root.optJSONArray("rareGoodsMarket")?.let { arr ->
            (systems + engine.currentSystem()).forEach { it.rareGoodsMarket.clear() }
            for (i in 0 until arr.length()) {
                val ro = arr.optJSONObject(i) ?: continue
                val host = (systems + engine.currentSystem()).firstOrNull { it.seed == ro.optLong("sysSeed", 0L) } ?: continue
                val res = ResourceType.entries.firstOrNull { it.id == ro.optString("resource") } ?: ResourceType.LUXURY_GOODS
                if (host.rareGoodsMarket.none { it.id == ro.optString("id") }) {
                    host.rareGoodsMarket.add(
                        RareGood(
                            id = ro.optString("id"),
                            nameAr = ro.optString("nameAr"),
                            nameEn = ro.optString("nameEn"),
                            resource = res,
                            originSeed = host.seed,
                            originAr = ro.optString("originAr"),
                            originEn = ro.optString("originEn"),
                            exportBonus = ro.optInt("bonus", 420)
                        )
                    )
                }
            }
        }

        // (#109, #110) Post-load numeric hygiene. A saved quaternion, if it drifted or was
        // hand-edited, produced a subtly wrong camera basis after loading. Position and
        // velocity are also validated so a corrupted save cannot teleport the ship to
        // infinity or NaN (which made every subsequent physics step NaN as well).
        val orientationBeforeHygiene = player.orientation
        val normalizedOrientation = orientationBeforeHygiene.normalized()
        if (normalizedOrientation != orientationBeforeHygiene) {
            player.quaternionHygiene.renormalisations += 1
            player.quaternionHygiene.driftCorrections += 1
        }
        player.orientation = normalizedOrientation
        if (!player.pos.x.isFinite() || !player.pos.y.isFinite() || !player.pos.z.isFinite()) {
            player.pos = engine.initialSpawnPos(engine.currentSystem())
        }
        if (!player.vel.x.isFinite() || !player.vel.y.isFinite() || !player.vel.z.isFinite()) {
            player.vel = Vec3d.ZERO
        }
        if (!player.hull.isFinite() || player.hull <= 0f) player.hull = player.maxHull() * 0.5f
        if (!player.fuel.isFinite() || player.fuel < 0f) player.fuel = 0f

        // (§8, #704) Restore slot / auto-save / restore-point / cloud metadata.
        // Payloads stay in the slot store; without this block a restart would
        // show empty slots even though their payloads are still on disk.
        root.optJSONArray("saveSlots")?.let { arr ->
            player.saveSlots.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val index = o.optInt("index", i + 1)
                val slot = SaveSlotInfo(
                    index = index,
                    labelAr = "الخانة $index",
                    labelEn = "Slot $index",
                    used = o.optBoolean("used", false),
                    day = o.optInt("day", 0),
                    credits = o.optInt("credits", 0),
                    level = o.optInt("level", 1),
                    savedAtEpochSec = o.optLong("savedAtEpochSec", 0L),
                    sizeKb = o.optInt("sizeKb", 0),
                    screenshotSeed = o.optInt("screenshotSeed", 0)
                )
                slot.checksum = o.optString("checksum", "")
                player.saveSlots.add(slot)
            }
        }
        root.optJSONArray("autoSaveHistory")?.let { arr ->
            player.autoSaveHistory.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val entry = AutoSaveHistoryEntry(
                    id = o.optInt("id", i),
                    day = o.optInt("day", 0),
                    reasonAr = o.optString("reasonAr", ""),
                    reasonEn = o.optString("reasonEn", ""),
                    sizeKb = o.optInt("sizeKb", 0)
                )
                entry.restored = o.optBoolean("restored", false)
                player.autoSaveHistory.add(entry)
            }
        }
        root.optJSONArray("restorePoints")?.let { arr ->
            player.restorePoints.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val point = RestorePoint(
                    id = o.optInt("id", i),
                    labelAr = o.optString("labelAr", ""),
                    labelEn = o.optString("labelEn", ""),
                    day = o.optInt("day", 0),
                    credits = o.optInt("credits", 0),
                    hullPct = o.optDouble("hullPct", 100.0).toFloat(),
                    reasonAr = o.optString("reasonAr", ""),
                    reasonEn = o.optString("reasonEn", "")
                )
                point.used = o.optBoolean("used", false)
                player.restorePoints.add(point)
            }
        }
        root.optJSONArray("cloudSaves")?.let { arr ->
            player.cloudSaves.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val slot = CloudSaveSlot(
                    id = o.optString("id", "cloud_$i"),
                    deviceAr = o.optString("deviceAr", ""),
                    deviceEn = o.optString("deviceEn", ""),
                    lastSyncDay = o.optInt("lastSyncDay", 0),
                    sizeKb = o.optInt("sizeKb", 240),
                    version = o.optInt("version", 1),
                    autoSync = o.optBoolean("autoSync", true),
                    conflict = o.optBoolean("conflict", false),
                    remoteOnly = o.optBoolean("remoteOnly", false)
                )
                player.cloudSaves.add(slot)
            }
        }

        // (§8, #779) Cargo that no longer fits after a hull change is reported,
        // not silently kept.
        val cargoIssue = SaveValidator.checkCargoCapacity(player.usedCargo(), player.maxCargo())
        if (cargoIssue != null) {
            EngineLog.warn("SaveManager", cargoIssue.detail)
            player.saveSchema.corruptedFieldsRepaired += 1
        }

        return LoadedSettings(lang, gyro, assist, muted)
    }

    /**
     * (#81, #82, #86) Persists the run and reports failure instead of swallowing it.
     *
     * The old version wrapped everything in an empty `catch (_: Throwable)`; a
     * serialization bug therefore deleted the player's progress at the next
     * launch with no trace anywhere. It now returns whether the write succeeded,
     * and any failure is logged with its cause.
     */
    fun saveToPrefs(context: Context, engine: GameEngine, settings: LoadedSettings): Boolean {
        return try {
            val json = serializeState(
                engine.player,
                engine.missions,
                engine.storySystems,
                engine.currentSystem(),
                engine.wingman,
                settings
            )
            // (§8, #746, #747) Refuse to write a save that cannot fit, instead
            // of failing silently on a full device.
            val bytes = json.toByteArray(Charsets.UTF_8).size
            when (SaveSizeCap.check(bytes)) {
                SaveSizeCap.Verdict.REJECT -> {
                    saveAttempts += 1
                    saveFailures += 1
                    lastSaveSucceeded = false
                    EngineLog.error("SaveManager", "save rejected: $bytes bytes over cap")
                    logSaveCrash(engine, "save over size cap ($bytes bytes)")
                    return false
                }
                SaveSizeCap.Verdict.WARN ->
                    EngineLog.warn("SaveManager", "save $bytes bytes over warn threshold")
                SaveSizeCap.Verdict.OK -> Unit
            }
            // (§8, #732, #800) Sign the payload; Ironman runs are marked so a
            // forged save is detectable.
            val envelope = SaveIntegrity.sign(
                json,
                ironman = engine.player.progressionMode == ProgressionMode.IRONMAN
            )
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            // (§8, #713, #714) Write-then-rename: the tmp copy lands first, so
            // a crash mid-save leaves the previous good save in place.
            val tmpOk = prefs.edit().putString(KEY_JSON_TMP, envelope).commit()
            val ok = prefs.edit().putString(KEY_JSON, envelope).remove(KEY_JSON_TMP).commit()
            lastSaveBytes = json.length
            lastSaveAtEpochSec = System.currentTimeMillis() / 1000
            lastSaveSucceeded = ok && tmpOk
            lastIntegrityStatus = "signed"
            saveAttempts += 1
            if (lastSaveSucceeded) saveSuccesses += 1
            else {
                EngineLog.warn("SaveManager", "SharedPreferences.commit() returned false")
                logSaveCrash(engine, "commit returned false")
            }
            lastSaveSucceeded
        } catch (e: Exception) {
            // (#82) No longer silent: a save failure is the single most damaging event in the game.
            lastSaveSucceeded = false
            saveFailures += 1
            EngineLog.error("SaveManager", "save failed", e)
            logSaveCrash(engine, "exception: ${e.message}")
            false
        }
    }

    /**
     * (#81, #83) Loads the run, distinguishing "no save yet" from "corrupt save".
     *
     * Returning null for both used to look identical to the caller: a corrupted
     * save silently started a fresh game over the player's progress. A parse
     * failure is now logged and counted so the UI can offer recovery.
     */
    fun loadFromPrefs(context: Context, engine: GameEngine): LoadedSettings? {
        return try {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_JSON, null) ?: return null
            loadAttempts += 1
            lastSaveBytes = raw.length
            // (§8, #715, #732) Verify the signature before trusting the payload.
            // A tampered or truncated main save falls back to the tmp copy left
            // by an interrupted write-then-rename (#718).
            val payload = when (val v = SaveIntegrity.verify(raw)) {
                is SaveIntegrity.VerifyResult.Ok -> {
                    lastIntegrityStatus = "signed"
                    v.payload
                }
                is SaveIntegrity.VerifyResult.LegacyUnsigned -> {
                    lastIntegrityStatus = "legacy-unsigned"
                    v.payload
                }
                is SaveIntegrity.VerifyResult.Tampered,
                is SaveIntegrity.VerifyResult.Malformed -> {
                    val tmp = prefs.getString(KEY_JSON_TMP, null)
                    val recovered = tmp?.let { SaveIntegrity.verify(it) }
                    when (recovered) {
                        is SaveIntegrity.VerifyResult.Ok -> {
                            tmpRecoveries += 1
                            lastIntegrityStatus = "recovered-from-tmp"
                            recovered.payload
                        }
                        is SaveIntegrity.VerifyResult.LegacyUnsigned -> {
                            tmpRecoveries += 1
                            lastIntegrityStatus = "recovered-from-tmp"
                            recovered.payload
                        }
                        else -> throw IllegalStateException("save failed integrity check")
                    }
                }
            }
            val settings = deserializeState(payload, engine)
            loadSuccesses += 1
            lastLoadWasCorrupt = false
            settings
        } catch (e: Exception) {
            corruptLoadCount += 1
            lastLoadWasCorrupt = true
            EngineLog.error("SaveManager", "save payload is unreadable (${lastSaveBytes} chars)", e)
            null
        }
    }

    /** (#81) True when the last load found data it could not parse. */
    @Volatile
    var lastLoadWasCorrupt: Boolean = false
        private set

    // ---- (#81, #83, #84) Save-health counters surfaced in the diagnostics panel ----
    @Volatile
    var saveAttempts: Long = 0L
        private set
    @Volatile
    var saveSuccesses: Long = 0L
        private set
    @Volatile
    var saveFailures: Long = 0L
        private set
    @Volatile
    var loadAttempts: Long = 0L
        private set
    @Volatile
    var loadSuccesses: Long = 0L
        private set
    @Volatile
    var corruptLoadCount: Long = 0L
        private set
    @Volatile
    var lastSaveBytes: Int = 0
        private set
    @Volatile
    var lastSaveSucceeded: Boolean = true
        private set

    /** (§8, #750) Epoch seconds of the last successful save. */
    @Volatile
    var lastSaveAtEpochSec: Long = 0L
        private set

    /** (§8) signed | legacy-unsigned | recovered-from-tmp. */
    @Volatile
    var lastIntegrityStatus: String = "none"
        private set

    /** (§8, #718) Loads that recovered from the write-then-rename tmp copy. */
    @Volatile
    var tmpRecoveries: Long = 0L
        private set

    /**
     * (§8, #701, #704) Installs the engine's slot-payload hooks backed by a
     * dedicated SharedPreferences file, so slots, auto-saves, restore points
     * and cloud saves are real files on disk while the engine stays
     * Android-free for JVM tests.
     */
    fun installSlotStore(context: Context, engine: GameEngine) {
        val prefs = context.getSharedPreferences(SLOT_PREF_NAME, Context.MODE_PRIVATE)
        engine.slotPayloadSink = { key, value -> prefs.edit().putString(key, value).commit() }
        engine.slotPayloadSource = { key -> prefs.getString(key, null) }
    }

    /** (§8, #748) Save failures land in the crash log, not just Logcat. */
    private fun logSaveCrash(engine: GameEngine, reason: String) {
        val logs = engine.player.crashLogs
        logs.add(
            CrashLogEntry(
                id = logs.size,
                timestampDay = engine.player.campaignDay,
                reasonAr = "فشل الحفظ: $reason",
                reasonEn = "Save failed: $reason",
                stackSnippet = reason.take(200)
            )
        )
        while (logs.size > 20) logs.removeAt(0)
    }

    fun clearPrefs(context: Context) {
        try {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        } catch (e: Exception) {
            // (#82) Logged rather than swallowed: a failed wipe breaks "new game".
            EngineLog.error("SaveManager", "clearPrefs failed", e)
        }
    }
}

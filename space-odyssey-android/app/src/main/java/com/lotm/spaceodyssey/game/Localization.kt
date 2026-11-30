package com.lotm.spaceodyssey.game

enum class Language {
    AR, EN
}

object Localization {

    fun text(lang: Language, ar: String, en: String): String =
        if (lang == Language.AR) ar else en

    fun title(lang: Language) = text(lang, "رحلة الفضاء: الأفق اللانهائي", "Space Odyssey: Infinite Horizon")
    fun creditsLabel(lang: Language) = text(lang, "الرصيد", "Credits")
    fun shieldLabel(lang: Language) = text(lang, "الدرع", "Shield")
    fun hullLabel(lang: Language) = text(lang, "الهيكل", "Hull")
    fun fuelLabel(lang: Language) = text(lang, "الوقود", "Fuel")
    fun heatLabel(lang: Language) = text(lang, "الحرارة", "Heat")
    fun speedLabel(lang: Language) = text(lang, "السرعة", "Speed")
    fun cargoLabel(lang: Language) = text(lang, "الحمولة", "Cargo")
    fun levelLabel(lang: Language) = text(lang, "المستوى", "Level")
    fun systemLabel(lang: Language) = text(lang, "النظام", "System")
    fun dangerLabel(lang: Language) = text(lang, "الخطورة", "Danger")

    fun btnFireLaser(lang: Language) = text(lang, "ليزر", "LASER")
    fun btnMissile(lang: Language) = text(lang, "صاروخ", "MISSILE")
    fun btnMineScan(lang: Language) = text(lang, "تعدين/مسح", "MINE/SCAN")
    fun btnBoost(lang: Language) = text(lang, "توربو", "BOOST")
    fun btnSupercruise(lang: Language, active: Boolean) = if (active) {
        text(lang, "ضوئية ✓", "FSD ON")
    } else {
        text(lang, "سرعة ضوئية", "FSD")
    }
    fun btnAutopilot(lang: Language, active: Boolean) = if (active) {
        text(lang, "طيار آلي ✓", "AUTO ✓")
    } else {
        text(lang, "طيار آلي", "AUTO")
    }
    fun btnPowerFocus(lang: Language, focus: PowerFocus): String = when (focus) {
        PowerFocus.BALANCED -> text(lang, "طاقة: توازن", "PWR: BAL")
        PowerFocus.SYS -> text(lang, "طاقة: دروع", "PWR: SYS")
        PowerFocus.ENG -> text(lang, "طاقة: محرك", "PWR: ENG")
        PowerFocus.WEP -> text(lang, "طاقة: سلاح", "PWR: WEP")
    }

    fun btnDock(lang: Language) = text(lang, "رسو بالمحطة", "DOCK STATION")
    fun btnWarp(lang: Language) = text(lang, "قفز عبر البوابة", "WARP GATE")
    fun btnWormhole(lang: Language) = text(lang, "عبور الثقب الدودي", "ENTER WORMHOLE")
    fun btnOrbitalHarvest(lang: Language) = text(lang, "جمع شذوذ الكوكب", "HARVEST ANOMALY")
    fun btnSalvageSignal(lang: Language) = text(lang, "إنقاذ/تفكيك الحطام", "SALVAGE BEACON")
    fun btnLockTarget(lang: Language) = text(lang, "تثبيت هدف", "LOCK")

    fun starKindLabel(lang: Language, kind: StarKind): String = when (kind) {
        StarKind.NORMAL -> text(lang, "☀ نجم تسلسل رئيسي", "☀ Main-Sequence Star")
        StarKind.PULSAR -> text(lang, "⚡ نجم نابض", "⚡ Pulsar")
        StarKind.BLACK_HOLE -> text(lang, "⚫ ثقب أسود", "⚫ Black Hole")
        StarKind.MAGNETAR -> text(lang, "✦ مغناطير", "✦ Magnetar")
        StarKind.WHITE_DWARF -> text(lang, "◇ قزم أبيض", "◇ White Dwarf")
        StarKind.RED_SUPERGIANT -> text(lang, "🔴 عملاق أحمر فائق", "🔴 Red Supergiant")
        StarKind.WOLF_RAYET -> text(lang, "💠 وولف-رايت", "💠 Wolf-Rayet")
        StarKind.BROWN_DWARF -> text(lang, "🟤 قزم بني", "🟤 Brown Dwarf")
        StarKind.QUASAR -> text(lang, "◈ كوازار نشط", "◈ Active Quasar")
        StarKind.CARBON_STAR -> text(lang, "♦ نجم كربوني", "♦ Carbon Star (C-Type)")
        StarKind.BLACK_DWARF -> text(lang, "◆ قزم أسود متبلور", "◆ Crystalline Black Dwarf")
        StarKind.NOVA_REMNANT -> text(lang, "💥 مستعر مهدد", "💥 Periodic Nova")
    }

    fun planetTypeLabel(lang: Language, type: PlanetType): String = when (type) {
        PlanetType.TERRAN -> text(lang, "أرضي", "Terran")
        PlanetType.GAS_GIANT -> text(lang, "عملاق غازي", "Gas Giant")
        PlanetType.VOLCANIC -> text(lang, "بركاني", "Volcanic")
        PlanetType.ICE -> text(lang, "جليدي", "Ice World")
        PlanetType.RUINS -> text(lang, "أطلال قديمة", "Ancient Ruins")
        PlanetType.MOON -> text(lang, "قمر صخري", "Rocky Moon")
        PlanetType.OCEAN -> text(lang, "محيطي", "Ocean World")
        PlanetType.DESERT -> text(lang, "صحراوي", "Desert World")
        PlanetType.CARBON_DIAMOND -> text(lang, "كربوني / ألماس", "Carbon Diamond")
        PlanetType.ROGUE -> text(lang, "كوكب مارق", "Rogue World")
        PlanetType.SHATTERED -> text(lang, "متشقق منصهر", "Shattered World")
    }
    fun btnCamera(lang: Language) = text(lang, "كاميرا", "CAM")
    fun btnMap(lang: Language) = text(lang, "المجرة", "GALAXY")
    fun btnNav(lang: Language) = text(lang, "الكواكب", "NAV")
    fun btnMissions(lang: Language) = text(lang, "المهام", "QUESTS")
    fun btnPause(lang: Language) = text(lang, "القائمة", "MENU")

    fun stationTitle(lang: Language) = text(lang, "محطة الفضاء — الحظيرة والسوق", "Space Station — Hangar & Market")
    fun tabMarket(lang: Language) = text(lang, "السوق", "Market")
    fun tabUpgrades(lang: Language) = text(lang, "التطوير", "Upgrades")
    fun tabShipyard(lang: Language) = text(lang, "السفن", "Shipyard")
    fun tabService(lang: Language) = text(lang, "الصيانة والرفيق", "Service & Wingman")

    fun buy(lang: Language) = text(lang, "شراء", "Buy")
    fun sell(lang: Language) = text(lang, "بيع", "Sell")
    fun sellAll(lang: Language) = text(lang, "بيع الكل", "Sell All")
    fun upgrade(lang: Language) = text(lang, "ترقية", "Upgrade")
    fun maxLevel(lang: Language) = text(lang, "الحد الأقصى", "MAX")
    fun equip(lang: Language) = text(lang, "تجهيز", "Equip")
    fun equipped(lang: Language) = text(lang, "مُجهّزة", "Equipped")
    fun close(lang: Language) = text(lang, "إغلاق", "Close")
    fun repairHull(lang: Language) = text(lang, "إصلاح الهيكل بالكامل", "Full Hull Repair")
    fun refuelShip(lang: Language) = text(lang, "تعبئة الوقود", "Refuel Hyperdrive")
    fun wingmanHire(lang: Language) = text(lang, "تجنيد رفيق قتالي آلي", "Hire Autonomous Wingman")
    fun wingmanUpgrade(lang: Language) = text(lang, "ترقية الرفيق القتالي", "Upgrade Wingman Escort")

    fun galaxyMapTitle(lang: Language) = text(
        lang,
        "مجرة درب التبانة — 100,000 سنة ضوئية (~100 مليار نجم)",
        "Milky Way Galaxy — 100,000 Light-Years (~100B Stars)"
    )
    fun systemNavTitle(lang: Language) = text(
        lang,
        "ملاحة النظام النجمي (أبعاد فلكية حقيقية)",
        "System Navigation (Real Astronomical Scale)"
    )
    fun lockDestination(lang: Language) = text(lang, "توجيه الهدف", "Lock Nav")
    fun jumpToSystem(lang: Language) = text(lang, "قفز فائق", "Hyperjump")
    fun currentHere(lang: Language) = text(lang, "موقعك الحالي", "Current Location")

    fun missionsTitle(lang: Language) = text(lang, "لوحة المهام والعقود", "Missions & Bounty Contracts")
    fun activeQuest(lang: Language) = text(lang, "المهمة النشطة", "Active Mission")
    fun claimReward(lang: Language) = text(lang, "استلام المكافأة", "Claim Reward")
    fun acceptQuest(lang: Language) = text(lang, "قبول المهمة", "Accept")

    fun pauseTitle(lang: Language) = text(lang, "إعدادات اللعبة وسجل الاستكشاف", "Game Menu & Galactic Codex")
    fun resume(lang: Language) = text(lang, "متابعة الطيران", "Resume Flight")
    fun toggleLang(lang: Language) = text(lang, "تغيير اللغة: العربية ⇄ English", "Language: English ⇄ العربية")
    fun toggleGyro(lang: Language, on: Boolean) = if (on) {
        text(lang, "التحكم بالجيروسكوب: مفعّل", "Gyroscope Steering: ON")
    } else {
        text(lang, "التحكم بالجيروسكوب: معطّل", "Gyroscope Steering: OFF")
    }
    fun toggleFlightAssist(lang: Language, on: Boolean) = if (on) {
        text(lang, "مساعد الاستقرار التلقائي: مفعّل", "Flight Assist (Auto-Damp): ON")
    } else {
        text(lang, "مساعد الاستقرار (انجراف حر): معطّل", "Flight Assist (Free Drift): OFF")
    }
    fun toggleSound(lang: Language, muted: Boolean) = if (muted) {
        text(lang, "الصوت: مكتوم", "Audio SFX: MUTED")
    } else {
        text(lang, "الصوت: مفعّل", "Audio SFX: ON")
    }
    fun resetSave(lang: Language) = text(lang, "بدء رحلة جديدة (إعادة تعيين)", "New Game (Reset Progress)")

    fun orbitalZoneMsg(lang: Language, planetName: String) = text(
        lang,
        "دخول المدار الحقيقي للكوكب: $planetName",
        "ENTERING ORBITAL ZONE: $planetName"
    )

    fun fuelScoopMsg(lang: Language) = text(
        lang,
        "☀ تجميع وقود الهيدروجين من النجم...",
        "☀ SOLAR FUEL SCOOP ACTIVE"
    )

    fun overheatMsg(lang: Language) = text(
        lang,
        "⚠ تحذير: حرارة السفينة مرتفعة!",
        "⚠ WARNING: THERMAL OVERHEAT!"
    )

    fun shipDestroyedMsg(lang: Language) = text(
        lang,
        "تم تدمير السفينة! تم السحب لآخر محطة آمنة",
        "SHIP DESTROYED! Emergency tow to nearest station"
    )

    fun warpStartingMsg(lang: Language, dest: String) = text(
        lang,
        "تفعيل محرك القفز الفائق نحو $dest...",
        "HYPERDRIVE ENGAGED -> $dest..."
    )

    fun btnFlightAssist(lang: Language, on: Boolean) = if (on) {
        text(lang, "مساعد:✓", "FA:ON")
    } else {
        text(lang, "مساعد:✕", "FA:OFF")
    }
    fun btnPurge(lang: Language) = text(lang, "تفريغ", "PURGE")
    fun btnProbe(lang: Language) = text(lang, "مسبار", "PROBE")
    fun btnRcsUp() = "▲"
    fun btnRcsDown() = "▼"
    fun deltaVLabel(lang: Language) = text(lang, "دلتا-في", "Δv")
    fun massLabel(lang: Language) = text(lang, "الكتلة", "Mass")
    fun blackoutTag(lang: Language) = text(lang, "انقطاع إشارة!", "BLACKOUT")
    fun hohmannHint(lang: Language, deg: Double) = text(
        lang,
        "انتقال هوهمان: ${String.format("%.0f", deg)}°",
        "Hohmann Phase: ${String.format("%.0f", deg)}°"
    )

    // Section 3: Planetary Landing & Surface Exploration Labels
    fun btnLandPlanet(lang: Language) = text(lang, "⬇ هبوط على الكوكب", "⬇ LAND ON PLANET")
    fun btnGear(lang: Language, down: Boolean) = if (down) text(lang, "قوائم:✓", "GEAR:DN") else text(lang, "قوائم:✕", "GEAR:UP")
    fun btnOrbitEscape(lang: Language) = text(lang, "مدار", "ORBIT")
    fun btnRover(lang: Language, deployed: Boolean) = if (deployed) text(lang, "التحام", "DOCK RVR") else text(lang, "Rover", "ROVER")
    fun btnEva(lang: Language, onFoot: Boolean) = if (onFoot) text(lang, "دخول", "BOARD") else text(lang, "EVA", "EVA")
    fun btnBeacon(lang: Language) = text(lang, "منارة", "BEACON")
    fun btnOutpost(lang: Language) = text(lang, "محطة", "OUTPOST")
    fun btnRecallShip(lang: Language) = text(lang, "استدعاء", "RECALL")
    fun btnWeldShip(lang: Language) = text(lang, "🔧 لحام هيكل السفينة", "🔧 WELD SHIP HULL")
    fun btnSurfaceInteract(lang: Language) = text(lang, "مسح / تفاعل", "SCAN / INTERACT")
    fun btnStarportService(lang: Language) = text(lang, "🛠 صيانة وتزويد بالميناء", "🛠 STARPORT REFUEL & REPAIR")
    fun altLabel(lang: Language) = text(lang, "ارتفاع", "ALT")
    fun o2Label(lang: Language) = text(lang, "أكسجين", "O2")
    fun btnThermalIr(lang: Language, on: Boolean) = if (on) text(lang, "حراري:✓", "IR:ON") else text(lang, "حراري", "IR")
    fun btnHeatSink(lang: Language, charges: Int) = text(lang, "مبرد:$charges", "HS:$charges")
    fun btnSolarArray(lang: Language, active: Boolean) = if (active) text(lang, "ألواح:✓", "SOLAR:ON") else text(lang, "ألواح شمسية", "SOLAR ARRAY")

    // Section 6: Ship Subsystems, Engineering, Interior & Countermeasures
    fun btnSubTarget(lang: Language, sub: SubTargetSystem) = when (sub) {
        SubTargetSystem.HULL -> text(lang, "هدف:هيكل", "SUB:HULL")
        SubTargetSystem.ENGINES -> text(lang, "هدف:محرك", "SUB:ENG")
        SubTargetSystem.SHIELDS -> text(lang, "هدف:درع", "SUB:SHD")
        SubTargetSystem.WEAPONS -> text(lang, "هدف:سلاح", "SUB:WEP")
    }
    fun btnSilent(lang: Language, on: Boolean) = if (on) text(lang, "صامت:✓", "SILENT") else text(lang, "تخفٍ", "STEALTH")
    fun btnChaff(lang: Language, c: Int) = text(lang, "رقائق:$c", "CHF:$c")
    fun btnFlare(lang: Language, f: Int) = text(lang, "شعلات:$f", "FLR:$f")
    fun btnScb(lang: Language, s: Int) = text(lang, "خلية:$s", "SCB:$s")
    fun btnAfmu(lang: Language, a: Int) = text(lang, "إصلاح:$a", "AFMU:$a")
    fun btnCloak(lang: Language, on: Boolean) = if (on) text(lang, "مخفي:✓", "CLOAKED") else text(lang, "إخفاء", "CLOAK")
    fun btnLights(lang: Language, on: Boolean) = if (on) text(lang, "كشاف:✓", "LGT:ON") else text(lang, "كشاف", "LIGHTS")
    fun btnScoop(lang: Language, on: Boolean) = if (on) text(lang, "شفط:✓", "SCOOP") else text(lang, "شفط", "SCOOP")
    fun btnInterior(lang: Language, inside: Boolean) = if (inside) text(lang, "خروج", "PILOT") else text(lang, "مقصورة", "CABIN")
    fun btnAutoDock(lang: Language, on: Boolean) = if (on) text(lang, "آلي:✓", "DOCKING") else text(lang, "التحام آلي", "AUTO-DOCK")
    fun btnDistress(lang: Language, on: Boolean) = if (on) text(lang, "استغاثة!", "SOS:ON") else text(lang, "استغاثة", "SOS")
    fun btnFireGroup(fg: FireGroup) = if (fg == FireGroup.GROUP_1) "G1" else "G2"
    fun tabShipyardEngineering(lang: Language) = text(lang, "هندسة وتخصيص", "Engineering & Mods")

    // Section 7: Space Combat, Weapons, Ordnance, Wingman Squad & Tactical Maneuvers
    fun btnWeaponType(lang: Language, w: WeaponType) = text(lang, w.nameAr, w.nameEn)
    fun btnOrdnanceType(lang: Language, o: OrdnanceType, snap: HudSnapshot): String = when (o) {
        OrdnanceType.HOMING_MISSILE -> text(lang, "صاروخ:${snap.missiles}", "MSL:${snap.missiles}")
        OrdnanceType.PHOTON_TORPEDO -> text(lang, "طوربيد:${snap.specialOrdnanceAmmo}", "TORP:${snap.specialOrdnanceAmmo}")
        OrdnanceType.SHIELD_BREAKER -> text(lang, "كاسر درع:${snap.specialOrdnanceAmmo}", "BRK:${snap.specialOrdnanceAmmo}")
        OrdnanceType.SWARM_MISSILE -> text(lang, "عنقودي:${snap.specialOrdnanceAmmo}", "SWM:${snap.specialOrdnanceAmmo}")
        OrdnanceType.SPACE_MINE -> text(lang, "لغم:${snap.specialOrdnanceAmmo}", "MINE:${snap.specialOrdnanceAmmo}")
        OrdnanceType.GRAVITY_BOMB -> text(lang, "جاذبية:${snap.specialOrdnanceAmmo}", "GRAV:${snap.specialOrdnanceAmmo}")
        OrdnanceType.BOARDING_POD -> text(lang, "اقتحام", "BOARD")
    }
    fun btnWingCmd(lang: Language, cmd: WingmanCommand, count: Int): String = if (count <= 0) {
        text(lang, "سرب:0", "SQD:0")
    } else when (cmd) {
        WingmanCommand.HOLD_FORMATION -> text(lang, "تشكيل V($count)", "FORM($count)")
        WingmanCommand.ATTACK_TARGET -> text(lang, "هجوم($count)", "ATK($count)")
        WingmanCommand.DEFEND_PLAYER -> text(lang, "دفاع($count)", "DEF($count)")
        WingmanCommand.RETREAT -> text(lang, "تراجع($count)", "RET($count)")
    }
    fun btnFlip180(lang: Language) = text(lang, "التفاف180", "FLIP180")
    fun btnBoarding(lang: Language) = text(lang, "اقتحام", "BOARD")
    fun btnScanWake(lang: Language) = text(lang, "مسح قفز", "WAKE")
    fun btnRansom(lang: Language) = text(lang, "قبول فدية الاستسلام!", "ACCEPT PIRATE RANSOM!")

    // Section 8: Factions, GalNet, Diplomacy & Living Civilizations
    fun tabGalNetDiplomacy(lang: Language) = text(lang, "الفصائل والدبلوماسية", "Factions & GalNet")
    fun btnFestivalRace(lang: Language) = text(lang, "سباق المهرجان المجري!", "START FESTIVAL RACE!")
    fun btnQuarantineLocked(lang: Language) = text(lang, "محطة بحجر صحي (تحتاج تصريح/دواء)", "QUARANTINE (NEED PERMIT/MEDS)")
}

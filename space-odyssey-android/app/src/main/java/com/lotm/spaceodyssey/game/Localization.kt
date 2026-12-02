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

    // Section 9: Economy, Trade, Industry & Manufacturing (401-450)
    fun tabEconomy(lang: Language) = text(lang, "الاقتصاد والصناعة", "Economy & Industry")
    fun marketTitle(lang: Language) = text(lang, "سوق حيّ — عرض وطلب لحظي", "Live Market — Real Supply & Demand")
    fun tradeRoutesTitle(lang: Language) = text(lang, "حاسبة مسارات التجارة", "Trade Route Planner")
    fun stockMarketTitle(lang: Language) = text(lang, "البورصة المجرية", "Galactic Stock Exchange")
    fun bankTitle(lang: Language) = text(lang, "البنك المجري والقروض", "Galactic Bank & Loans")
    fun contractBoardTitle(lang: Language) = text(lang, "لوحة العقود التجارية", "Trade Contract Board")
    fun industryTitle(lang: Language) = text(lang, "التصنيع والمصفاة والورشة", "Crafting, Refinery & Workshop")
    fun fleetTitle(lang: Language) = text(lang, "أسطول الشحن الآلي", "Automated Trade Fleet")
    fun pnlTitle(lang: Language) = text(lang, "تقرير الأرباح والخسائر", "Profit & Loss Report")
    fun vaultTitle(lang: Language) = text(lang, "مستودع المحطة الدائم", "Station Cargo Vault")
    fun auctionTitle(lang: Language) = text(lang, "مزادات المحطة", "Station Auctions")
    fun shopTitle(lang: Language) = text(lang, "متجر الإمدادات الاستهلاكية", "Consumable Supply Shop")
    fun maintenanceTitle(lang: Language) = text(lang, "صيانة المكونات المستهلكة", "Consumable Component Wear")
    fun priceHistoryLabel(lang: Language) = text(lang, "تاريخ الأسعار (7 أيام)", "7-Day Price History")
    fun neighborsLabel(lang: Language) = text(lang, "مقارنة المحطات المجاورة", "Neighbouring Station Prices")
    fun supplyLabel(lang: Language) = text(lang, "العرض", "Supply")
    fun demandLabel(lang: Language) = text(lang, "الطلب", "Demand")
    fun gradeLabel(lang: Language) = text(lang, "النقاء", "Grade")
    fun specLabel(lang: Language) = text(lang, "التخصص", "Specialization")
    fun tierLabel(lang: Language) = text(lang, "المستوى التقني", "Tech Tier")
    fun tradeSkillLabel(lang: Language) = text(lang, "مهارة التجارة والتفاوض", "Trade & Negotiation Skill")
    fun trainSkillLabel(lang: Language) = text(lang, "تدريب التفاوض", "Train Negotiation")
    fun licenseLabel(lang: Language) = text(lang, "ترخيص تجاري (-45% رسوم)", "Trade License (-45% fees)")
    fun sellStolenLabel(lang: Language) = text(lang, "سوق سوداء (مسروق/ملوث)", "Black Market (Stolen/Foul)")
    fun jumpBtn(lang: Language) = text(lang, "قفز", "Jump")
    fun craftBtn(lang: Language) = text(lang, "تصنيع", "Craft")
    fun refineBtn(lang: Language) = text(lang, "تكرير", "Refine")
    fun buyBtn(lang: Language) = text(lang, "شراء", "Buy")
    fun donateBtn(lang: Language) = text(lang, "تبرع 500 CR", "Donate 500 CR")
    fun depositBtn(lang: Language) = text(lang, "إيداع", "Deposit")
    fun withdrawBtn(lang: Language) = text(lang, "سحب", "Withdraw")
    fun bidBtn(lang: Language) = text(lang, "مزايدة", "Bid")
    fun acceptBtn(lang: Language) = text(lang, "قبول", "Accept")
    fun deliverBtn(lang: Language) = text(lang, "تسليم", "Deliver")
    fun sellSharesBtn(lang: Language) = text(lang, "بيع أسهم", "Sell Shares")
    fun takeLoanBtn(lang: Language) = text(lang, "اقتراض", "Borrow")
    fun repayLoanBtn(lang: Language) = text(lang, "سداد", "Repay")
    fun quickRearmBtn(lang: Language) = text(lang, "إعادة تسليح سريع", "Quick Re-arm")
    fun emergencyFuelBtn(lang: Language) = text(lang, "تصنيع وقود طارئ", "Emergency Fuel")
    fun jettisonBtn(lang: Language) = text(lang, "إسقاط الحمولة", "Jettison Cargo")
    fun smugglerBtn(lang: Language) = text(lang, "تسليح التهريب بالتخفي", "Arm Stealth Smuggling")
    fun homeStationBtn(lang: Language) = text(lang, "تعيين محطة أم", "Set Home Station")
    fun charitiesTitle(lang: Language) = text(lang, "الإغاثة والتبرعات", "Relief & Charity")
    fun passengerTitle(lang: Language) = text(lang, "عقود الركاب والمقصورات", "Passengers & Cabins")
    fun courierTitle(lang: Language) = text(lang, "توصيل البيانات والبريد", "Data Courier & Mail")
    fun geoDataTitle(lang: Language) = text(lang, "سوق البيانات الجغرافية", "Geographic Data Market")
    fun rareGoodsTitle(lang: Language) = text(lang, "سلع نادرة حصرية", "Exclusive Rare Goods")
    fun miningRightsTitle(lang: Language) = text(lang, "حقوق التنقيب الحصرية", "Exclusive Mining Rights")
    fun salvageTitle(lang: Language) = text(lang, "تدوير الوحدات القديمة", "Module Salvage & Recycling")
    fun escrowTitle(lang: Language) = text(lang, "حراسة القوافل المسلحة", "Armed Convoy Escort")
    fun siegeTitle(lang: Language) = text(lang, "حصار السوق والمضاربة", "Market Siege & Speculation")
    fun sabotageTitle(lang: Language) = text(lang, "تخريب قوافل المنافسين", "Rival Convoy Sabotage")
    fun blueprintVaultTitle(lang: Language) = text(lang, "خزنة المخططات الآمنة", "Secure Blueprint Vault")
    fun eliteCreditsLabel(lang: Language) = text(lang, "رصيد المهندسين", "Engineer Credits")
    fun statsTitle(lang: Language) = text(lang, "إحصائيات التجارة", "Trade Statistics")
    fun tradeHaulerNear(lang: Language) = text(lang, "قافلة تجارية عملاقة قريبة", "Giant convoy nearby")
    fun strandedShipNear(lang: Language) = text(lang, "سفينة منقطعة تحتاج وقوداً", "Stranded ship needs fuel")
    fun seizeStationBtn(lang: Language) = text(lang, "إغلاق/حصار السوق", "Blockade Market")
    fun contrabandWarn(lang: Language) = text(lang, "⚠ بضائع ممنوعة على متنك — استخدم التخفي!", "⚠ Contraband aboard — use stealth!")

    // -----------------------------------------------------------------------
    // Section 10: Advanced Mining & Resource Extraction (451-500)
    // -----------------------------------------------------------------------
    fun btnMiningDialog(lang: Language) = text(lang, "التعدين المتقدم", "ADV. MINING")
    fun miningDialogTitle(lang: Language) = text(lang, "التعدين المتقدم واستخراج الموارد", "Advanced Mining & Resource Extraction")
    fun mineTabCore(lang: Language) = text(lang, "اللب والشظايا", "Core & Fragments")
    fun mineTabDrones(lang: Language) = text(lang, "المسابر والليزر", "Drones & Lasers")
    fun mineTabRefinery(lang: Language) = text(lang, "المصفاة", "Refinery")
    fun mineTabField(lang: Language) = text(lang, "الحقل والمواقع", "Field & Sites")
    fun mineTabSalvage(lang: Language) = text(lang, "الحطام والغاز", "Salvage & Gas")
    fun mineTabCareer(lang: Language) = text(lang, "المهنة والتحديات", "Career & Contests")
    fun btnSeismicCharge(lang: Language) = text(lang, "شحنة زلزالية", "Seismic Charge")
    fun btnDisplacementMissile(lang: Language) = text(lang, "صواريخ إزاحة باطنية", "Displacement Missile")
    fun btnAbrasionBlaster(lang: Language) = text(lang, "مدفع كشط سطحي", "Abrasion Blaster")
    fun btnXrayScan(lang: Language) = text(lang, "مسح صدع ثلاثي الأبعاد", "X-Ray Fracture Scan")
    fun btnHammerStrike(lang: Language) = text(lang, "ضربة مطرقة فضائية", "Space Hammer Strike")
    fun btnPulseAnalyzer(lang: Language) = text(lang, "ماسح النبضات التعديني", "Pulse Wave Analyzer")
    fun btnProspectorDrone(lang: Language) = text(lang, "إطلاق مسبار تحليل", "Launch Prospector")
    fun btnCollectorDrone(lang: Language) = text(lang, "إطلاق مسبار جمع", "Deploy Collector")
    fun btnCycleLaser(lang: Language) = text(lang, "تبديل نوع الليزر", "Cycle Mining Laser")
    fun btnTractorBeam(lang: Language) = text(lang, "حزمة الجر الفيزيائية", "Physical Tractor Beam")
    fun btnRunRefinery(lang: Language) = text(lang, "تشغيل المصفاة", "Run Refinery")
    fun btnDumpRefinery(lang: Language) = text(lang, "تفريغ الشظايا في المصفاة", "Dump Fragments to Refinery")
    fun btnGasHarvest(lang: Language) = text(lang, "حصاد الغاز", "Harvest Gas")
    fun btnCometHarvest(lang: Language) = text(lang, "حصاد ذيل المذنب", "Harvest Comet Tail")
    fun btnSalvageCut(lang: Language) = text(lang, "أشعة قطع الحطام", "Salvage Plasma Cutter")
    fun btnDarkMatterScoop(lang: Language) = text(lang, "التقاط المادة المظلمة", "Dark Matter Scoop")
    fun btnDeployPlatform(lang: Language) = text(lang, "تركيب منصة تعدين", "Deploy Mining Platform")
    fun btnCollectPlatform(lang: Language) = text(lang, "جني إنتاج المنصات", "Collect Platform Yield")
    fun btnRingHotspotScan(lang: Language) = text(lang, "مسح البقع الحلقية", "Ring Hotspot Scan")
    fun btnSellAsteroidMap(lang: Language) = text(lang, "بيع خرائط الكويكبات", "Sell Asteroid Maps")
    fun btnJoinContest(lang: Language) = text(lang, "الانضمام لتحدي الإنتاج", "Join Production Contest")
    fun btnMiningTutorial(lang: Language) = text(lang, "دليل التعدين", "Mining Tutorial")
    fun btnFabricateField(lang: Language) = text(lang, "تصنيع ميداني من خامك", "Field-Fabricate from Ore")
    fun btnHailMiningTruck(lang: Language) = text(lang, "مخاطبة شاحنة التعدين", "Hail Mining Truck")
    fun miningHudTitle(lang: Language) = text(lang, "تعدين", "MINING")
    fun miningBarTitle(lang: Language) = text(lang, "معدات التعدين", "MINING GEAR")
    fun moduleScrapCount(lang: Language, n: Int) = text(lang, "أعضاء مُستعادة: $n", "Recovered modules: $n")
    fun refineryTitle(lang: Language) = text(lang, "مصفاة فصل المعادن", "Mineral Separation Refinery")
    fun miningCareerTitle(lang: Language) = text(lang, "رتبة التعدين", "Mining Rank")
    fun codexMiningTitle(lang: Language) = text(lang, "دليل المعادن النادرة", "Rare Minerals Codex")
    fun refineryNetValueLabel(lang: Language, v: Int) = text(lang, "صافي قيمة الحظيرة: $v CR", "Net hopper value: $v CR")
    fun miningTonsLabel(lang: Language, t: Int) = text(lang, "أطنان مستخرجة: $t", "Tons extracted: $t")
    fun lasersTitle(lang: Language) = text(lang, "أنواع ليزر التعدين", "Mining Laser Tiers")
    fun asteroidClassLabel(lang: Language, nameAr: String, nameEn: String) =
        text(lang, "تصنيف الكويكب: $nameAr", "Asteroid class: $nameEn")
    fun laserOverheatWarn(lang: Language) = text(lang, "⚠ حرارة الليزر حرجة", "⚠ Laser critical heat")
    fun collisionWarn(lang: Language) = text(lang, "⚠ إنذار تصادم كويكب", "⚠ Asteroid collision")
    fun acidCorrosionWarn(lang: Language) = text(lang, "⚠ تآكل حمضي", "⚠ Acid corrosion")
    fun gasScoopReady(lang: Language) = text(lang, "طبقات غازية في المدى", "Gas layers in range")
    fun darkMatterReady(lang: Language) = text(lang, "قرص حطام نجمي في المدى", "Stellar debris disk in range")

    // -----------------------------------------------------------------------
    // Section 11: Scientific Research, Survey & Astronomy (501-550)
    // -----------------------------------------------------------------------
    fun btnScienceDialog(lang: Language) = text(lang, "البحث العلمي", "SCIENCE")
    fun scienceDialogTitle(lang: Language) = text(lang, "البحث العلمي والمسح والعلوم الفلكية", "Scientific Research, Survey & Astronomy")
    fun sciTabScanner(lang: Language) = text(lang, "الماسح الطيفي", "Spectrum Scanner")
    fun sciTabSurvey(lang: Language) = text(lang, "المسح والخرائط", "Survey & Maps")
    fun sciTabSignals(lang: Language) = text(lang, "الإشارات والشذوذ", "Signals & Anomalies")
    fun sciTabLab(lang: Language) = text(lang, "المختبر والعينات", "Lab & Samples")
    fun sciTabArchive(lang: Language) = text(lang, "الأرشيف والصور", "Archive & Photos")
    fun sciTabCareer(lang: Language) = text(lang, "السجل والاكتشافات", "Log & Records")
    fun btnCycleBand(lang: Language) = text(lang, "تبديل النطاق الراديوي", "Cycle Radio Band")
    fun btnFssScan(lang: Language) = text(lang, "المسح الطيفي الكامل FSS", "Full Spectrum Scan (FSS)")
    fun btnFssTune(lang: Language) = text(lang, "معايرة التردد الدقيقة", "Fine-Tune Frequency")
    fun btnMapProbe(lang: Language) = text(lang, "إطلاق مسبار رسم الخرائط", "Launch Mapping Probe")
    fun btnSuicideProbe(lang: Language) = text(lang, "مسبار علمي انتحاري", "Suicide Science Probe")
    fun btnTrackSample(lang: Language) = text(lang, "تثبيت الحزمة وأخذ عينة", "Track & Sample Beam")
    fun btnDeepScan(lang: Language) = text(lang, "مسح الإشارات العميقة", "Deep-Space Signal Scan")
    fun btnTriangulate(lang: Language) = text(lang, "تثليث مصدر الإشارة", "Triangulate Signal")
    fun btnXenoDecode(lang: Language) = text(lang, "فك نقش أجنبي", "Decode Xeno Inscription")
    fun btnGeiger(lang: Language) = text(lang, "قياس الإشعاع الكوني", "Measure Cosmic Radiation")
    fun btnCmbScan(lang: Language) = text(lang, "معايرة خلفية الكون CMB", "CMB Calibration Scan")
    fun btnLabCollect(lang: Language) = text(lang, "أخذ عينة ميدانية", "Collect Field Sample")
    fun btnLabAnalyse(lang: Language) = text(lang, "تحليل العينات (×3)", "Analyse Samples (×3)")
    fun btnDeploySatellites(lang: Language) = text(lang, "نشر 3 أقمار رصد", "Deploy 3 Observation Sats")
    fun btnPredictEvent(lang: Language) = text(lang, "توقع الحدث القادم", "Predict Next Event")
    fun btnObserveEvent(lang: Language) = text(lang, "رصد الحدث الآن", "Observe Event Now")
    fun btnBioSurvey(lang: Language) = text(lang, "مسح التوقيع البيولوجي", "Biosignature Survey")
    fun btnIceCore(lang: Language) = text(lang, "استخراج نواة جليدية", "Extract Ice Core")
    fun btnGoldilocks(lang: Language) = text(lang, "كشف المنطقة الصالحة للسكن", "Detect Goldilocks Zone")
    fun btnWobble(lang: Language) = text(lang, "كشف التذبذب (أقمار خفية)", "Wobble Detection (Hidden Moons)")
    fun btnObservatory(lang: Language) = text(lang, "استعادة أرشيف المرصد", "Recover Observatory Archive")
    fun btnPhotoCapture(lang: Language) = text(lang, "التقاط صورة", "Capture Photo")
    fun btnPhotoMode(lang: Language) = text(lang, "وضع التصوير الحر", "Free Photo Mode")
    fun btnMultiSpectral(lang: Language) = text(lang, "تصوير طيفي IR/UV/X", "Multi-Spectral Imaging")
    fun btnZoom(lang: Language) = text(lang, "تكبير التلسكوب", "Telescope Zoom")
    fun btnAperture(lang: Language) = text(lang, "ضبط فتحة العدسة", "Adjust Aperture")
    fun btnRecords(lang: Language) = text(lang, "أرقام قياسية فلكية", "Astronomy Records")
    fun btnRarePhenomena(lang: Language) = text(lang, "توثيق ظاهرة نادرة", "Log Rare Phenomenon")
    fun btnHonorName(lang: Language) = text(lang, "تكريم عالم فلكي", "Honor a Historic Astronomer")
    fun btnExportLog(lang: Language) = text(lang, "تصدير سجل الرحلة", "Export Expedition Log")
    fun btnSellDiscoveryData(lang: Language) = text(lang, "بيع بيانات الاكتشاف", "Sell Discovery Data")
    fun btnThermalCompare(lang: Language) = text(lang, "مقارنة حرارية للنجوم", "Star Thermal Comparison")
    fun sciOrreryTitle(lang: Language) = text(lang, "مخطط المدارات ثلاثي الأبعاد (Orrery)", "Interactive 3D Orrery")
    fun sciCodexTitle(lang: Language) = text(lang, "الكوديكس التفاعلي", "Interactive Codex")
    fun sciPhotoArchiveTitle(lang: Language) = text(lang, "أرشيف الصور الكوكبية", "Planetary Photo Archive")
    fun sciExpeditionTitle(lang: Language) = text(lang, "سجل البعثة العلمية", "Science Expedition Log")
    fun sciSignalTitle(lang: Language) = text(lang, "الإشارات المرصودة", "Detected Signals")
    fun sciWaypointTitle(lang: Language) = text(lang, "علامات الخرائط والملاحظات", "Waypoints & Notes")
    fun sciRoutesTitle(lang: Language) = text(lang, "التوجيه العلمي المقترح", "Suggested Science Routes")
    fun sciConstellationLabel(lang: Language, name: String) = text(lang, "كوكبة مرئية: $name", "Constellation overhead: $name")
    fun sciEsiLabel(lang: Language, v: Float) = text(lang, "مؤشر قابلية السكن ESI: ${String.format("%.3f", v)}", "Earth Similarity Index: ${String.format("%.3f", v)}")
    fun sciRadiationWarn(lang: Language) = text(lang, "⚠ جرعة إشعاعية حرجة", "⚠ Critical radiation dose")
    fun sciAnomalyWarn(lang: Language) = text(lang, "⚠ شذوذ زمكاني قريب", "⚠ Spacetime anomaly nearby")
    fun sciDiscoveriesLabel(lang: Language, n: Int) = text(lang, "اكتشافات مسجّلة: $n", "Discovery records: $n")
    fun sciDistanceLabel(lang: Language, ly: Float) = text(lang, "أبعد مسافة: ${String.format("%.1f", ly)} سنة ضوئية", "Furthest travelled: ${String.format("%.1f", ly)} ly")
    fun planetTypeLabelAr(t: PlanetType): String = when (t) {
        PlanetType.TERRAN -> "عالم صالح للسكن"
        PlanetType.GAS_GIANT -> "عملاق غازي"
        PlanetType.VOLCANIC -> "عالم بركاني"
        PlanetType.ICE -> "عالم جليدي"
        PlanetType.RUINS -> "عالم آثار"
        PlanetType.MOON -> "قمر"
        PlanetType.OCEAN -> "عالم محيطي"
        PlanetType.DESERT -> "عالم صحراوي"
        else -> "جرم فلكي"
    }
    fun planetTypeLabelEn(t: PlanetType): String = when (t) {
        PlanetType.TERRAN -> "Terran World"
        PlanetType.GAS_GIANT -> "Gas Giant"
        PlanetType.VOLCANIC -> "Volcanic World"
        PlanetType.ICE -> "Ice World"
        PlanetType.RUINS -> "Ruins World"
        PlanetType.MOON -> "Moon"
        PlanetType.OCEAN -> "Ocean World"
        PlanetType.DESERT -> "Desert World"
        else -> "Astronomical Body"
    }
    fun sciMetallicityLabel(lang: Language, v: Float) = text(lang, "معدنية النجم: ${String.format("%.3f", v)}", "Stellar metallicity: ${String.format("%.3f", v)}")

    // -----------------------------------------------------------------------
    // Section 12: Space Stations & Living Megastructures (551-600)
    // -----------------------------------------------------------------------
    fun btnStationDialog(lang: Language) = text(lang, "المحطات والهياكل", "STATIONS")
    fun stationDialogTitle(lang: Language) = text(lang, "المحطات الفضائية والهياكل العملاقة الحية", "Space Stations & Living Megastructures")
    fun stnTabDocking(lang: Language) = text(lang, "الإرساء والمدخل", "Docking & Mail Slot")
    fun stnTabInterior(lang: Language) = text(lang, "داخل المحطة", "Station Interior")
    fun stnTabMega(lang: Language) = text(lang, "الهياكل العملاقة", "Megastructures")
    fun stnTabIndustry(lang: Language) = text(lang, "الصناعة والخدمات", "Industry & Services")
    fun stnTabSpecial(lang: Language) = text(lang, "مواقع خاصة", "Special Sites")
    fun stnTabBuild(lang: Language) = text(lang, "البناء والسباقات", "Build & Races")
    fun btnRequestDocking(lang: Language) = text(lang, "طلب الإذن بالرسو (راديو)", "Request Docking Clearance")
    fun btnMailSlotEntry(lang: Language) = text(lang, "التحليق داخل بوابة الإرساء", "Fly Through the Mail Slot")
    fun btnHangarGuide(lang: Language) = text(lang, "إرشاد الحظيرة ثلاثي الأبعاد", "3D Hangar Guidance")
    fun btnBillboard(lang: Language) = text(lang, "الإعلان الهولوغرافي", "Holographic Billboard")
    fun btnWalkStation(lang: Language, venue: String) = text(lang, "المشي إلى: $venue", "Walk to: $venue")
    fun venueWorkshop(lang: Language) = text(lang, "الورشة", "Workshop")
    fun venueCafe(lang: Language) = text(lang, "المقهى", "Café")
    fun venueMarket(lang: Language) = text(lang, "السوق الداخلي", "Inner Market")
    fun venueObservation(lang: Language) = text(lang, "نافذة المراقبة", "Observation Deck")
    fun btnCasino(lang: Language) = text(lang, "المقامرة في الكازينو", "Play the Casino")
    fun btnSupplyProject(lang: Language) = text(lang, "توريد قطع لبناء المحطة", "Supply Station Construction")
    fun btnRideElevator(lang: Language) = text(lang, "صعود المصعد المداري", "Ride the Orbital Elevator")
    fun btnTransitRing(lang: Language) = text(lang, "عبور الحلقة المدارية", "Transit the Orbital Ring")
    fun btnSalvageGraveyard(lang: Language) = text(lang, "سلب مقبرة السفن", "Salvage the Graveyard")
    fun btnPolarStation(lang: Language) = text(lang, "زيارة المحطة القطبية", "Visit Polar Station")
    fun btnCloudCity(lang: Language) = text(lang, "التكرير في المدينة السحابية", "Cloud City Refining")
    fun btnShipyard(lang: Language) = text(lang, "استخدام حوض البناء", "Use Orbital Shipyard")
    fun btnPenalColony(lang: Language) = text(lang, "تحرير الأسرى", "Liberate Prisoners")
    fun btnDishArray(lang: Language) = text(lang, "توجيه مصفوفة الأطباق", "Tune the Dish Array")
    fun btnAsteroidSettlement(lang: Language) = text(lang, "الرسو في المستوطنة الكويكبية", "Dock at Asteroid Settlement")
    fun btnQuickRefuel(lang: Language) = text(lang, "تزود سريع من المستودع", "Quick Refuel at Depot")
    fun btnEmergency(lang: Language) = text(lang, "إخلاء الطاقم المحاصر", "Evacuate Trapped Crew")
    fun btnSolarMirrors(lang: Language) = text(lang, "محاذاة المرايا وصيانة الأضواء", "Align Mirrors & Service Lamps")
    fun btnBioLab(lang: Language) = text(lang, "تأمين العينات الخطرة", "Secure Biohazard Samples")
    fun btnMegalith(lang: Language) = text(lang, "مسح البناء الأثري", "Scan the Megalith")
    fun btnHyperlane(lang: Language) = text(lang, "استخدام حلقة التسريع", "Use Accelerator Ring")
    fun btnPirateBase(lang: Language) = text(lang, "اقتحام قاعدة القراصنة", "Raid the Pirate Base")
    fun btnVonNeumann(lang: Language) = text(lang, "سحب قطع المصنع الذاتي", "Harvest Foundry Parts")
    fun btnDerelictGenerator(lang: Language) = text(lang, "تشغيل مولد الحطام", "Restart Derelict Generator")
    fun btnMaintenanceWing(lang: Language) = text(lang, "جناح الصيانة (12 رصيف)", "Maintenance Wing (12 berths)")
    fun btnAntimatter(lang: Language) = text(lang, "خدمة منشأة المادة المضادة", "Service Antimatter Plant")
    fun btnSubspaceRelay(lang: Language) = text(lang, "تقوية مكرر الاتصالات", "Boost Subspace Relay")
    fun btnGasTanks(lang: Language) = text(lang, "تخريب خزانات الغاز", "Sabotage Gas Tanks")
    fun btnBuildModule(lang: Language, name: String) = text(lang, "بناء $name", "Build $name")
    fun btnRunRace(lang: Language) = text(lang, "سباق الحلقات", "Ring Sprint")
    fun btnRecoveryTug(lang: Language) = text(lang, "استدعاء طائرة الاسترداد", "Call Recovery Tug")
    fun stationPopulationTitle(lang: Language) = text(lang, "السكان والنوافذ المضاءة", "Population & Lit Windows")
    fun stationDockingTitle(lang: Language) = text(lang, "تسلسل الإرساء الحي", "Live Docking Telemetry")
    fun stationPadsTitle(lang: Language) = text(lang, "منصات الهبوط والممرات", "Landing Pads & Corridors")
    fun stationModulesTitle(lang: Language) = text(lang, "محطتك الخاصة", "Your Own Station")
    fun stationMegaTitle(lang: Language) = text(lang, "الهياكل في هذا النظام", "Megastructures Here")
    fun stationTrafficWarn(lang: Language) = text(lang, "⚠ إنذار مروري", "⚠ Traffic alert")
    fun stationEmergencyWarn(lang: Language) = text(lang, "⚠ طوارئ في المحطة", "⚠ Station emergency")
    fun stationSpinLabel(lang: Language, rpm: Float) = text(lang, "دوران المحطة: ${String.format("%.2f", rpm)} لفة/دقيقة", "Station spin: ${String.format("%.2f", rpm)} rpm")

    // -----------------------------------------------------------------------
    // Section 13: Navigation AI & Living Space Traffic (601-650)
    // -----------------------------------------------------------------------
    fun btnTrafficDialog(lang: Language) = text(lang, "حركة الفضاء", "TRAFFIC")
    fun trafficDialogTitle(lang: Language) = text(lang, "الذكاء الاصطناعي للملاحة وحركة الفضاء الحية", "Navigation AI & Living Space Traffic")
    fun trfTabContacts(lang: Language) = text(lang, "جهات الاتصال", "Contacts")
    fun trfTabWakes(lang: Language) = text(lang, "آثار القفز", "Wakes")
    fun trfTabIncidents(lang: Language) = text(lang, "الحوادث", "Incidents")
    fun trfTabComms(lang: Language) = text(lang, "الاتصالات", "Comms")
    fun trfTabWingman(lang: Language) = text(lang, "الرفيق", "Wingman")
    fun trfTabLog(lang: Language) = text(lang, "سجل السفن", "Ship Log")
    fun btnHailVessel(lang: Language) = text(lang, "نداء السفينة الأقرب", "Hail Nearest Vessel")
    fun btnScanVessel(lang: Language) = text(lang, "مسح السفينة", "Scan Vessel")
    fun btnBrandish(lang: Language) = text(lang, "إشهار السلاح", "Brandish Weapons")
    fun btnScanWakeCloud(lang: Language) = text(lang, "مسح أثر القفز", "Scan Wake")
    fun btnFollowWake(lang: Language) = text(lang, "تتبع الأثر", "Follow Wake")
    fun btnJoinIncident(lang: Language) = text(lang, "التدخل في الحادث", "Join the Incident")
    fun btnCollectDebris(lang: Language) = text(lang, "جمع الحطام", "Collect Debris")
    fun btnDistress(lang: Language) = text(lang, "إشارة استغاثة مجرية", "Galactic Distress Signal")
    fun btnTraderReward(lang: Language) = text(lang, "استلام مكافأة التاجر", "Claim Trader Reward")
    fun btnGateClearance(lang: Language) = text(lang, "طلب دور العبور", "Request Jump Slot")
    fun btnGhostScan(lang: Language) = text(lang, "تتبع الإشارة الخفية", "Chase Ghost Contact")
    fun btnFocusFire(lang: Language) = text(lang, "ركّز على هدفي", "Focus My Target")
    fun btnBodyguard(lang: Language) = text(lang, "وضع الحماية", "Bodyguard Mode")
    fun btnLowWake(lang: Language) = text(lang, "ترك أثر منخفض", "Emit Low Wake")
    fun btnFlashLights(lang: Language) = text(lang, "إشارة ضوئية", "Flash Lights")
    fun trfTrafficTitle(lang: Language) = text(lang, "حركة المرور المدنية", "Civilian Traffic Flow")
    fun trfChatterTitle(lang: Language) = text(lang, "محادثات الراديو الحية", "Live Radio Chatter")
    fun trfSkillTitle(lang: Language) = text(lang, "مهارة الذكاء الاصطناعي في النظام", "System AI Skill Profile")
    fun trfIffTitle(lang: Language) = text(lang, "تحديد الصديق والعدو", "IFF Identification")
    fun trfQueueLabel(lang: Language, n: Int) = text(lang, "طابور البوابة: $n سفينة", "Gate queue: $n ships")
    fun trfNoTraffic(lang: Language) = text(lang, "لا حركة مرور في المدى", "No traffic in range")
    fun trfWakesNone(lang: Language) = text(lang, "لا آثار قفز مكتشفة", "No wakes detected")
    fun trfLogEmpty(lang: Language) = text(lang, "لم تسجّل أي سفينة بعد", "No vessels logged yet")

    // -----------------------------------------------------------------------
    // Section 14: Story, Narrative & Branching Missions (651-700)
    // -----------------------------------------------------------------------
    fun btnStoryDialog(lang: Language) = text(lang, "القصة", "STORY")
    fun btnGraphicsDialog(lang: Language) = text(lang, "الرسوميات", "GRAPHICS")
    fun btnAudioDialog(lang: Language) = text(lang, "الصوت", "AUDIO")
    fun btnUiDialog(lang: Language) = text(lang, "الواجهة", "INTERFACE")
    fun btnProgressDialog(lang: Language) = text(lang, "التقدم", "PROGRESS")
    fun btnProgressTitle(lang: Language) = text(lang, "التقدّم والمهارات والسمعة", "PROGRESSION, SKILLS & REPUTATION")
    fun btnNetworkDialog(lang: Language) = text(lang, "الشبكة", "NETWORK")
    fun btnNetworkTitle(lang: Language) = text(lang, "مختبر الشبكة — محاكاة محلية فقط", "NETWORK LAB — LOCAL SIMULATION ONLY")
    fun btnPerfDialog(lang: Language) = text(lang, "الأداء", "PERF")
    fun btnPerfTitle(lang: Language) = text(lang, "الأداء والتوافق وجودة التطبيق", "PERFORMANCE, COMPATIBILITY & QUALITY")
    fun storyDialogTitle(lang: Language) = text(lang, "القصة والسرد والمهام المتشعبة", "Story, Narrative & Branching Missions")
    fun storyTabChapters(lang: Language) = text(lang, "الفصول", "Chapters")
    fun storyTabContracts(lang: Language) = text(lang, "العقود", "Contracts")
    fun storyTabCompanions(lang: Language) = text(lang, "الرفاق", "Companions")
    fun storyTabLog(lang: Language) = text(lang, "مجلة القبطان", "Captain's Log")
    fun storyTabInbox(lang: Language) = text(lang, "البريد", "Inbox")
    fun storyTabMysteries(lang: Language) = text(lang, "الأسرار", "Mysteries")
    fun btnPlayCinematic(lang: Language) = text(lang, "تشغيل مشهد سينمائي", "Play Cinematic")
    fun btnAdvanceChapter(lang: Language) = text(lang, "تقديم الفصل", "Advance Chapter")
    fun btnDecisionA(lang: Language) = text(lang, "القرار الأول", "Decision A")
    fun btnDecisionB(lang: Language) = text(lang, "القرار الثاني", "Decision B")
    fun btnDecisionC(lang: Language) = text(lang, "القرار الثالث", "Decision C")
    fun btnAcceptContract(lang: Language, name: String) = text(lang, "قبول: $name", "Accept: $name")
    fun btnBetrayContract(lang: Language) = text(lang, "خيانة جهة العمل", "Betray Employer")
    fun btnConfirmBetrayal(lang: Language) = text(lang, "تأكيد الخيانة", "Confirm Betrayal")
    fun btnCompanionQuest(lang: Language, name: String) = text(lang, "مهمة ولاء: $name", "Loyalty Quest: $name")
    fun btnCantinaRumor(lang: Language) = text(lang, "سماع شائعة الحانة", "Hear a Cantina Rumour")
    fun btnDigTreasure(lang: Language) = text(lang, "الحفر عن الكنز", "Dig the Treasure")
    fun btnRecoverBlackBox(lang: Language) = text(lang, "استرجاع الصندوق الأسود", "Recover Black Box")
    fun btnResolveEncounter(lang: Language) = text(lang, "حل اللقاء", "Resolve Encounter")
    fun btnCipherDigit(lang: Language, d: Int) = text(lang, "رقم $d", "Digit $d")
    fun btnScanRelic(lang: Language) = text(lang, "مسح الأثر التاريخي", "Scan Historic Relic")
    fun btnDonateRelic(lang: Language) = text(lang, "إهداء للمتحف", "Donate to Museum")
    fun btnReadInbox(lang: Language) = text(lang, "قراءة الرسالة التالية", "Read Next Message")
    fun btnTalkAi(lang: Language) = text(lang, "تحدث مع ذكاء السفينة", "Talk to Ship AI")
    fun btnAiJoke(lang: Language) = text(lang, "اطلب نكتة من الذكاء", "Ask AI for a Joke")
    fun btnNegotiate(lang: Language) = text(lang, "تفاوض على الاستسلام", "Negotiate Surrender")
    fun btnPrototype(lang: Language) = text(lang, "اختبار نموذج أولي", "Test Prototype")
    fun btnSatelliteRescue(lang: Language) = text(lang, "إنقاذ قمر اصطناعي", "Recover Satellite")
    fun btnRadiationRescue(lang: Language) = text(lang, "إجلاء طاقم ملوّث", "Rescue Irradiated Crew")
    fun btnEcology(lang: Language) = text(lang, "إصلاح الغلاف الحيوي", "Restore Biosphere")
    fun btnPhotoSurvey(lang: Language) = text(lang, "تصوير جسم للبحث", "Photo-Survey Body")
    fun btnUniqueMerchant(lang: Language) = text(lang, "صفقة التاجر الفريد", "Unique Merchant Deal")
    fun btnCrisisStart(lang: Language) = text(lang, "بدء أزمة المجرة", "Trigger Galactic Crisis")
    fun btnCrisisUnite(lang: Language) = text(lang, "توحيد فصيل", "Unite a Faction")
    fun btnCrisisResolve(lang: Language) = text(lang, "إنهاء الأزمة", "Resolve the Crisis")
    fun storyLogEmpty(lang: Language) = text(lang, "المجلة فارغة اليوم", "The log is empty today")
    fun storyNoContracts(lang: Language) = text(lang, "لا عقود متاحة", "No contracts available")
    fun storyEndlessUnlocked(lang: Language) = text(lang, "أُطلق وضع الأفق اللانهائي!", "Endless Horizon Mode unlocked!")
}

package com.lotm.spaceodyssey.game

import kotlin.math.abs

/**
 * §7 (601–700) — content, story and discovery.
 *
 * The audit's complaint about this section was that the *structure* was all there and the
 * *content* was not: `chaptersTotal` was a declared field, the cinematic scene class held
 * camera keyframes that nothing ever played, `discoverCodexEntry` incremented a counter
 * with no entry behind it, `rareDiscoveries` was three hard-coded ids, `legendaryChallenges`
 * were riddle strings with no path, and GalNet published nothing.
 *
 * This file is the missing substance. It is plain data plus pure functions so it can be
 * asserted without a device, and so the same entries can later be loaded from JSON instead
 * of being compiled in.
 *
 * What it deliberately does not claim:
 *  * **No recorded voice acting (#614).** Lines carry an id for a synthesiser to speak;
 *    no audio performance exists.
 *  * **No native-speaker review (#698) and no cultural sign-off (#699).** The text is
 *    written to be honest about its own placeholders rather than pretending otherwise.
 */
object NarrativeModel {

    // ------------------------------------------------------------------
    // The arc (#601, #602, #603, #610, #617, #618, #666)
    // ------------------------------------------------------------------

    /**
     * (#601, #602) The three-act spine the twenty generated chapters hang off. Each act is
     * a written statement of what the story is about, so `chaptersTotal` finally refers to
     * something a player can read.
     */
    val acts: List<StoryAct> = listOf(
        StoryAct(
            index = 1,
            titleAr = "الفصل الأول: الغبار الذي يتكلم",
            titleEn = "Act I — The Dust That Speaks",
            premiseAr = "قائد صغير يكتشف أن الإشارات القادمة من حافة المجرة ليست ضجيجاً.",
            premiseEn = "A small commander learns the signals from the rim are not noise.",
            climaxAr = "أول ترجمة ناجحة لرسالة عمرها ألف عام.",
            climaxEn = "The first successful translation of a thousand-year-old message.",
            chapterRange = 0..6
        ),
        StoryAct(
            index = 2,
            titleAr = "الفصل الثاني: من يملك الصمت",
            titleEn = "Act II — Who Owns the Silence",
            premiseAr = "خمسة فصائل تريد الاحتفاظ بالبوابة، ولا أحد يريد مشاركتها.",
            premiseEn = "Five factions want the Gate, and none of them want to share it.",
            climaxAr = "اختيار: تسليم البوابة لسلطة واحدة، أو إبقاؤها مفتوحة للجميع.",
            climaxEn = "A choice: hand the Gate to one power, or leave it open to all.",
            chapterRange = 7..14
        ),
        StoryAct(
            index = 3,
            titleAr = "الفصل الثالث: ما وراء البوابة",
            titleEn = "Act III — What Waits Beyond",
            premiseAr = "البوابة تُفتح، والطرف الآخر كان ينتظر منذ زمن طويل.",
            premiseEn = "The Gate opens, and the far side has been waiting a very long time.",
            climaxAr = "قرار نهائي يحدد ما إذا كانت المجرة تُغلق على نفسها أم تنفتح.",
            climaxEn = "A final decision on whether the galaxy closes itself or opens.",
            chapterRange = 15..20
        )
    )

    fun actForChapter(index: Int): StoryAct =
        acts.firstOrNull { index in it.chapterRange } ?: acts.first()

    /** (#603) A dated timeline, so progress reads as history rather than a counter. */
    fun timelineEntry(campaignDay: Int, titleAr: String, titleEn: String): TimelineEntry =
        TimelineEntry(
            day = campaignDay,
            year = 3301 + campaignDay / 365,
            titleAr = titleAr,
            titleEn = titleEn,
            sortKey = campaignDay
        )

    /**
     * (#610, #650, #651, #652) What happens after the last chapter. The audit's point was
     * that `eliteHorizon` was an ending with nothing behind it.
     */
    val postEndingActivities: List<String> = listOf(
        "حملات جامحة في الأنظمة المكتشفة / roaming contracts in discovered systems",
        "أرشيف كامل للموسوعة بشأن الحضارة الأولى / the First Ones codex completion",
        "مطاردة الأسماء السبعة المكافأة / the seven named bounty targets",
        "إعادة بناء المحطة الشخصية / personal station rebuild",
        "وضع لا نهائي بلا حدود سردية / endless mode with no story gate"
    )

    /** (#617, #618) A story path is only real if it changes what content is offered. */
    fun pathContentFocus(path: StoryPath): String = when (path) {
        StoryPath.NOTORIOUS_CORSAIR -> "black markets, named rival duels, protection rackets"
        StoryPath.SCIENTIST -> "survey contracts, glyph translation, archaeology"
        StoryPath.MILITARY_HERO -> "fleet engagements, convoy defence, capital hunts"
        StoryPath.HONOURABLE_TRADER -> "trade runs, escrow disputes, station rebuilding"
        StoryPath.INEXPERIENCED_EXPLORER -> "deep-space discovery, derelicts, anomalies"
    }

    /** (#618) A path also closes doors — otherwise there is no consequence to choosing. */
    fun pathLockedContent(path: StoryPath): List<String> = when (path) {
        StoryPath.NOTORIOUS_CORSAIR -> listOf("navy commissioning", "high-security charity grants")
        StoryPath.SCIENTIST -> listOf("privateer licences")
        StoryPath.MILITARY_HERO -> listOf("contraband brokerage", "piracy contracts")
        StoryPath.HONOURABLE_TRADER -> listOf("slave and narcotics contracts")
        StoryPath.INEXPERIENCED_EXPLORER -> emptyList()
    }

    // ------------------------------------------------------------------
    // Codex with actual text (#624, #625, #626, #627, #628)
    // ------------------------------------------------------------------

    /**
     * (#625, #626) Every codex entry has a readable body. `discoverCodexEntry` used to
     * increment a counter; it now unlocks the *next* entry in the category and can return
     * its text.
     */
    val codex: List<CodexEntry> = listOf(
        CodexEntry(
            id = "codex_first_ones",
            categoryId = "cx_relics",
            titleAr = "الحضارة الأولى",
            titleEn = "The First Ones",
            bodyAr = "بنت الحضارة الأولى بوابات عبور قبل أن تظهر أي فصيلة بشرية بقليل من ألف عام. " +
                "لم تُترك أي كتابات، لكن أساليب اللحام نفسها تتكرر في سبعة مواقع متفرقة على امتداد ثلاثمئة فرسخ فلكي، " +
                "ما يعني ورشة واحدة لا إمبراطورية. هذا التفسير، للأسف، هو ما يقود كل فصيل إلى استنتاج مختلف عن الغرض.",
            bodyEn = "The First Ones built transit gates roughly a thousand years before any human faction " +
                "existed. No writing survives, but identical weld patterns appear at seven sites spread over " +
                "three hundred light years — one workshop, not an empire. That reading is exactly why every " +
                "faction draws a different conclusion about what the Gate was for.",
            discoveryCondition = "اكتشاف بوابة أولى / discover a Gate",
            illustrationId = "illus_gate_weld"
        ),
        CodexEntry(
            id = "codex_gate_language",
            categoryId = "cx_relics",
            titleAr = "لغة البوابة",
            titleEn = "The Gate Language",
            bodyAr = "خمسة رموز أساسية فقط، لكن قواعد تركيبها تولّد مئات المعاني. أكثر ما يربك المترجمين أن الفعل " +
                "يأتي دائماً بعد مفعوله، فتقرأ الجملة من اليمين إلى اليسار عبوراً ومن اليسار إلى اليمين إنذاراً.",
            bodyEn = "Only five core glyphs, but their composition rules generate hundreds of meanings. What " +
                "defeats translators is that the verb always follows its object: the same sentence reads as " +
                "transit right-to-left and as a warning left-to-right.",
            discoveryCondition = "ترجمة ٣ رموز / decode 3 glyphs",
            illustrationId = "illus_glyph_grid"
        ),
        CodexEntry(
            id = "codex_void_cult",
            categoryId = "cx_relics",
            titleAr = "طائفة الفراغ",
            titleEn = "The Void Cult",
            bodyAr = "جماعة تعتقد أن البوابة ليست آلة بل فم، وأن الحضارة الأولى لم تبنِها بل أُكلت بها. طقوسهم " +
                "صامتة بالكامل — لا ترتيل ولا موسيقى، فقط وقوف على مسافة واحدة من أي بوابة، ساعة كل يوم.",
            bodyEn = "They hold that the Gate is not a machine but a mouth, and that the First Ones did not " +
                "build it — they were eaten by it. Their rites are entirely silent: no chant, no music, just " +
                "standing at a fixed distance from any gate, one hour a day.",
            discoveryCondition = "لقاء طائفة الفراغ / meet the Void Cult",
            illustrationId = "illus_cult_stance"
        ),
        CodexEntry(
            id = "codex_derelict_wreck",
            categoryId = "cx_stations",
            titleAr = "حطام «ماريتسا»",
            titleEn = "The Maritsa Wreck",
            bodyAr = "ناقلة غاز فقدت ضغط كبينتها قبل أربعين عاماً. سجلاتها تُظهر محاولة اتصال متكررة بنفس " +
                "العبارة سبعاً وثلاثين مرة، ثم صمتاً. العبارة مترجمة في مدخل «لغة البوابة»: «أوقفوا العدّ».",
            bodyEn = "A gas tanker that lost cabin pressure forty years ago. Its logs show one distress phrase " +
                "repeated thirty-seven times, then silence. The phrase is translated in the Gate Language " +
                "entry: stop the count.",
            discoveryCondition = "فحص حطام في نظام ميت / scan a wreck in a dead system",
            illustrationId = "illus_wreck_maritsa"
        ),
        CodexEntry(
            id = "codex_alien_life_surf",
            categoryId = "cx_biology",
            titleAr = "أحياء السطح الصخري",
            titleEn = "Rock-Surface Life",
            bodyAr = "تتغذى هذه المستعمرات على فرق الجهد بين طبقات الصخر، لا على الضوء. لذلك تنمو في الليل " +
                "أسرع من النهار، وهذا ما يجعل مسوحات الكواكب تبالغ دائماً في تقدير الكتلة الحية عند الظهر.",
            bodyEn = "These colonies feed on the voltage difference between rock strata, not on light — which " +
                "is why they grow faster at night. It is also why planetary surveys systematically overestimate " +
                "living mass at local noon.",
            discoveryCondition = "مسح كوكب صخري / survey a rocky world",
            illustrationId = "illus_rock_colony"
        ),
        CodexEntry(
            id = "codex_station_foundry",
            categoryId = "cx_stations",
            titleAr = "محطة «هالو» للسباكة",
            titleEn = "Halo Foundry Station",
            bodyAr = "بُنيت حول كويكب من الحديد لأن سباكة الهياكل أرخص داخل بئر جاذبية ضحل. المحطة نفسها " +
                "لا تدور، والكويكب يدور حولها — حل هندسي أنقذ ميزانية البناء وأهان ثلاثة أجيال من المهندسين.",
            bodyEn = "Built around an iron asteroid because hull welding is cheaper at the bottom of a shallow " +
                "gravity well. The station does not rotate; the asteroid rotates around it — an engineering " +
                "shortcut that saved the budget and insulted three generations of engineers.",
            discoveryCondition = "الرسو في محطة تعدين / dock at a mining station",
            illustrationId = "illus_hull_ring"
        ),
        CodexEntry(
            id = "codex_faction_concordat",
            categoryId = "cx_stations",
            titleAr = "كونكوردات هيلكس",
            titleEn = "The Helix Concordat",
            bodyAr = "تحالف تجاري انفصل عن الاتحاد بسبب ضريبة عبور واحدة، ثم فرض ضريبة عبور مثليها بعد عشرين " +
                "سنة. يعرف كل طرف أن الآخر محق، وهذا تحديداً سبب استمرار الحرب الباردة.",
            bodyEn = "A trade compact that split from the Alliance over a single transit levy, then imposed " +
                "twice that levy within twenty years. Each side knows the other was right, which is precisely " +
                "why the cold war persists.",
            discoveryCondition = "زيارة نظام تابع للكونكوردات / visit a Concordat system",
            illustrationId = "illus_concordat_seal"
        ),
        CodexEntry(
            id = "codex_named_ace",
            categoryId = "cx_biology",
            titleAr = "«فاركا» الآس",
            titleEn = "Varka the Ace",
            bodyAr = "أربعون انتصاراً موثقاً، ولا انتصار واحد في معركة اختارها بنفسه. طيار تُدفع له الأتعاب " +
                "لكي يكون في المكان الصحيح، وهذا — كما يقول هو — ليس نفس الشيء.",
            bodyEn = "Forty documented victories, not one of them in a fight she chose herself. A pilot paid to " +
                "be in the right place, which — as she puts it — is not the same thing.",
            discoveryCondition = "مواجهة آس مسمّى / face a named ace",
            illustrationId = "illus_varka_silhouette"
        )
    )

    fun codexEntries(categoryId: String): List<CodexEntry> = codex.filter { it.categoryId == categoryId }

    /**
     * (#625) The entry a discovery actually unlocks. Discovery is deterministic per
     * category and index, so the same find always yields the same page.
     */
    fun nextCodexEntry(categoryId: String, alreadyFound: Int): CodexEntry? =
        codexEntries(categoryId).getOrNull(alreadyFound.coerceAtLeast(0))

    /** (#627) An illustration id, so the codex can show a figure instead of a paragraph. */
    fun illustrationFor(entryId: String): String? =
        codex.firstOrNull { it.id == entryId }?.illustrationId

    /** (#628) and back: which entry does a discovery belong to. */
    fun entryForDiscovery(discoveryId: String): CodexEntry? =
        codex.firstOrNull { it.discoveryCondition.contains(discoveryId) }

    // ------------------------------------------------------------------
    // Discovery (#629–#631, #671–#675)
    // ------------------------------------------------------------------

    /**
     * (#629) Real, rideable discoveries instead of three fixed ids. Each has a place, a
     * condition and something to say.
     */
    val discoveries: List<Discovery> = listOf(
        Discovery("disc_monument", "نصب تذكاري عائم", "Floating Monument", DiscoveryKind.MONUMENT, 0.0, "اقترب من النصب / approach the monument", rewardCredits = 2_400),
        Discovery("disc_derelict", "سفينة مهجورة", "Derelict Ship", DiscoveryKind.DERELICT, 0.0, "الرسو والفحص / dock and scan", rewardCredits = 3_100),
        Discovery("disc_signal", "إشارة متكررة", "Repeating Signal", DiscoveryKind.SIGNAL, 0.18, "تتبع الإشارة / follow the signal", rewardCredits = 1_800),
        Discovery("disc_ruin", "أطلال سطحية", "Surface Ruin", DiscoveryKind.RUIN, 0.0, "الهبوط والمسح / land and survey", rewardCredits = 4_200),
        Discovery("disc_biome", "بقعة حياة غريبة", "Alien Biomass", DiscoveryKind.BIOLOGY, 0.0, "مسح بيولوجي / biology scan", rewardCredits = 2_700),
        Discovery("disc_wreckage", "حقل حطام قديم", "Old Wreck Field", DiscoveryKind.DERELICT, 0.0, "جمع القطع / salvage the field", rewardCredits = 1_500)
    )

    /** Discovery only exists where the terrain says it does — not on every planet. */
    fun discoveriesOnPlanet(planetSeed: Long, planetRadiusKm: Double): List<Discovery> {
        val roll = abs(planetSeed % 1_000) / 1_000.0
        return discoveries.filterIndexed { i, _ ->
            val threshold = 0.08 + i * 0.11
            roll < threshold && planetRadiusKm > 2_000.0
        }
    }

    /** (#631) Interacting with life is a risk/reward decision, not a text line. */
    fun biologyContactRisk(aggression: Float, containment: Boolean): Pair<Float, Long> {
        val base = aggression.coerceIn(0f, 1f) * 0.6f
        val risk = if (containment) base * 0.35f else base
        val value = ((1f - aggression.coerceIn(0f, 1f)) * 4_000f + 600f).toLong()
        return risk.coerceIn(0f, 0.6f) to value
    }

    /** (#630, #632) Life forms are not all the same shape, and sampling has a cost. */
    fun biologyImpact(samplesTaken: Int, planetPristine: Boolean): String = when {
        samplesTaken == 0 -> "لم تُؤخذ عينات / no samples taken"
        planetPristine && samplesTaken > 3 -> "تلوث موثّق للموقع / documented site contamination"
        else -> "أثر محدود / limited impact"
    }

    // ------------------------------------------------------------------
    // Station narrative (#633–#635, #693)
    // ------------------------------------------------------------------

    /** (#633, #634) Written station stories, keyed by specialisation. */
    val stationStories: List<StationStory> = listOf(
        StationStory(
            id = "story_hall_of_names",
            specialization = StationSpecialization.MINING_OUTPOST,
            titleAr = "قاعة الأسماء",
            titleEn = "The Hall of Names",
            bodyAr = "على جدار الممر الشرقي أسماء ٢٬١٤٧ عاملاً، آخرها محفور قبل ثلاثة أعوام. لا أحد يعرف من " +
                "يأمر بالنقش، لكن لا أحد يمنعه أيضاً.",
            bodyEn = "The east corridor wall carries 2,147 names, the last cut three years ago. Nobody knows " +
                "who orders the engraving; nobody stops it either.",
            npcNameAr = "حارس القاعة",
            npcNameEn = "The Keeper of the Hall"
        ),
        StationStory(
            id = "story_last_shift",
            specialization = StationSpecialization.INDUSTRIAL,
            titleAr = "الوردية الأخيرة",
            titleEn = "The Last Shift",
            bodyAr = "مصنع الدروع توقف في ١٢ آذار ولم يُفتح. العمال يحضرون كل صباح، يقفون، ويعودون. " +
                "إدارة المحطة تسمّي هذا «الاستعداد».",
            bodyEn = "The shield foundry stopped on 12 March and never reopened. The workers still arrive each " +
                "morning, stand outside, and go home. Station management calls it readiness.",
            npcNameAr = "مشرف الوردية",
            npcNameEn = "The Shift Foreman"
        ),
        StationStory(
            id = "story_trade_ledger",
            specialization = StationSpecialization.HIGH_TECH,
            titleAr = "دفتر لا يُقفل",
            titleEn = "The Ledger That Never Closes",
            bodyAr = "سوق المحطة يعمل بلا توقف منذ تأسيسها، والسبب عادة لا عرف: إذا أُغلق السوق ولو ساعة " +
                "يُعتبر العقد منتهياً ويعود ملك المحطة إلى الكونكوردات.",
            bodyEn = "The market has traded without a break since the station's founding, and the reason is a " +
                "custom, not a law: close it for even an hour and the charter lapses, returning the station " +
                "to the Concordat.",
            npcNameAr = "أمين السوق",
            npcNameEn = "The Market Warden"
        ),
        StationStory(
            id = "story_quiet_dock",
            specialization = StationSpecialization.TOURISM,
            titleAr = "الرصيف الصامت",
            titleEn = "The Quiet Dock",
            bodyAr = "رصيف رقم ٩ لا يُستخدم أبداً رغم أنه الأقرب إلى الشمس. اللوحة تقول «صيانة». " +
                "الصيانة لم تبدأ منذ ١٩ عاماً، والركاب ما زالوا يطلبونه بالاسم.",
            bodyEn = "Dock 9 is never used, though it has the best solar angle on the ring. The board says " +
                "maintenance. The maintenance has not started in 19 years, and passengers still ask for it " +
                "by name.",
            npcNameAr = "مرشد الرصيف",
            npcNameEn = "The Dock Guide"
        )
    )

    fun stationStoryFor(specialization: StationSpecialization): StationStory =
        stationStories.firstOrNull { it.specialization == specialization } ?: stationStories.first()

    // ------------------------------------------------------------------
    // GalNet (#636, #637, #638, #694)
    // ------------------------------------------------------------------

    /**
     * (#636, #637) News that differs by system, and that is generated from something real
     * (economy state, danger, faction) rather than a fixed feed.
     */
    fun newsHeadline(
        systemNameAr: String,
        systemNameEn: String,
        econ: SystemEconState,
        dangerLevel: Int,
        faction: MajorFaction
    ): NewsItem {
        val bodyAr = when (econ) {
            SystemEconState.FAMINE -> "أسعار الغذاء في $systemNameAr تضاعفت ثلاث مرات هذا الأسبوع. الشحنات متوقفة عند الحاجز الجمركي."
            SystemEconState.WAR -> "اشتباكات حدودية متواصلة قرب $systemNameAr. السفن المدنية تُطلب منها مغادرة الممر."
            SystemEconState.OUTBREAK -> "حجر صحي في $systemNameAr: لا رسو بدون تصريح طبي."
            SystemEconState.BOOM -> "ازدهار غير متوقع في $systemNameAr: طلبات بناء تتجاوز قدرة الورش."
            else -> "الأحوال مستقرة نسبياً في $systemNameAr، لكن أعداد القراصنة ترتفع على المسار الخارجي."
        }
        val bodyEn = when (econ) {
            SystemEconState.FAMINE -> "Food prices in $systemNameEn tripled this week. Freight is held at the customs barrier."
            SystemEconState.WAR -> "Border skirmishes continue near $systemNameEn. Civilian traffic is asked to leave the corridor."
            SystemEconState.OUTBREAK -> "Quarantine in $systemNameEn: no docking without a medical clearance."
            SystemEconState.BOOM -> "Unexpected boom in $systemNameEn: construction orders exceed workshop capacity."
            else -> "Conditions are stable in $systemNameEn, though pirate counts are climbing on the outer lane."
        }
        val severity = when {
            dangerLevel >= 4 -> NewsSeverity.CRITICAL
            dangerLevel >= 2 -> NewsSeverity.NOTABLE
            else -> NewsSeverity.ROUTINE
        }
        return NewsItem(
            id = "news_${systemNameEn.lowercase().replace(' ', '_')}_${econ.name}",
            headlineAr = "نشرة $systemNameAr: ${econ.nameAr}",
            headlineEn = "$systemNameEn bulletin: ${econ.nameEn}",
            bodyAr = bodyAr,
            bodyEn = bodyEn,
            faction = faction,
            severity = severity
        )
    }

    /** (#638) A player-authored column is still authored: it has a byline and an opinion. */
    fun playerColumn(callsign: String, systemNameEn: String, goodsPrice: Long): NewsItem = NewsItem(
        id = "column_${callsign.lowercase()}_$systemNameEn",
        headlineAr = "عمود: $callsign عن $systemNameEn",
        headlineEn = "Column: $callsign on $systemNameEn",
        bodyAr = "كتب $callsign أن سعر السلعة عند $goodsPrice CR لا يعكس الندرة بل الخوف. «كل من يبيع هنا " +
            "يبيع لشخص يخشى أن يشتري غداً».",
        bodyEn = "$callsign writes that a price of $goodsPrice CR does not reflect scarcity but fear. \"Everyone " +
            "selling here is selling to someone afraid to buy tomorrow.\"",
        faction = MajorFaction.TERRAN_ALLIANCE,
        severity = NewsSeverity.OPINION
    )

    // ------------------------------------------------------------------
    // Derelicts, monuments, ruins (#671–#675)
    // ------------------------------------------------------------------

    /** (#673, #674, #675) A wreck is a story with a voice, not debris with a count. */
    fun derelictLog(wreckNameEn: String, yearsDrifting: Int, crewLost: Int): DerelictLog = DerelictLog(
        nameEn = wreckNameEn,
        yearsDrifting = yearsDrifting,
        crewLost = crewLost,
        lastTransmissionEn = "This is $wreckNameEn. We are not under attack. We are simply not arriving.",
        lastTransmissionAr = "هذه $wreckNameEn. لسنا تحت هجوم. نحن فقط لا نصل.",
        salvageNoteEn = "The log is forty years old and the airlock is still pressurised. Someone kept it that way.",
        salvageNoteAr = "السجل عمره أربعون عاماً، وباب الهواء ما زال مضغوطاً. أحدهم حافظ على ذلك."
    )

    /** (#672) A monument answers when you approach it — with a condition you can fail. */
    fun monumentResponse(scanStrength: Float, correctGlyphSequence: Boolean): String = when {
        !correctGlyphSequence -> "ينطفئ النقش فوراً / the inscription goes dark"
        scanStrength < 0.6f -> "يهتز النقش بتردد / the inscription flickers uncertainly"
        else -> "يُضاء النقش بالكامل ويُفتح مدخل تحت السطح / the inscription fully lights and a hatch opens"
    }

    // ------------------------------------------------------------------
    // Faction reaction and rivals (#679, #680, #681, #682, #683)
    // ------------------------------------------------------------------

    /** (#679, #680) A standing change is narrated by the faction that made it. */
    fun factionReaction(faction: MajorFaction, delta: Int): FactionReaction {
        val en = when {
            delta >= 25 -> "${faction.name}: your name is spoken with approval in their halls."
            delta > 0 -> "${faction.name}: a small courtesy, noted."
            delta == 0 -> "${faction.name}: no opinion recorded."
            delta > -25 -> "${faction.name}: your clearance has been quietly reduced."
            else -> "${faction.name}: you are named in an internal security brief."
        }
        val ar = when {
            delta >= 25 -> "${faction.nameAr}: يُذكر اسمك بالثناء في قاعاتهم."
            delta > 0 -> "${faction.nameAr}: مجاملة صغيرة، مسجلة."
            delta == 0 -> "${faction.nameAr}: لا رأي مسجل."
            delta > -25 -> "${faction.nameAr}: خُفّض تصريحك بهدوء."
            else -> "${faction.nameAr}: اسمك ورد في تقرير أمني داخلي."
        }
        return FactionReaction(faction, delta, ar, en)
    }

    /** (#682, #683) A rival is a thread with stages, not a name that spawns once. */
    fun rivalStage(encounters: Int): RivalStage = when {
        encounters <= 0 -> RivalStage.UNKNOWN
        encounters <= 1 -> RivalStage.RIVALS
        encounters <= 3 -> RivalStage.HUNTED
        encounters <= 5 -> RivalStage.VENDETTA
        else -> RivalStage.RESOLVED
    }

    fun rivalDialogue(stage: RivalStage, rivalNameEn: String): String = when (stage) {
        RivalStage.UNKNOWN -> "You have not met $rivalNameEn yet."
        RivalStage.RIVALS -> "$rivalNameEn: \"You cost me a contract. That is all this is.\""
        RivalStage.HUNTED -> "$rivalNameEn: \"I asked about you at three stations. People answered.\""
        RivalStage.VENDETTA -> "$rivalNameEn: \"This stopped being business two fights ago.\""
        RivalStage.RESOLVED -> "$rivalNameEn: \"...\" (no transmission)"
    }

    // ------------------------------------------------------------------
    // Death, journal and endings (#684–#687, #689)
    // ------------------------------------------------------------------

    /** (#684, #685) The death screen says what happened and what survives. */
    fun deathEpitaph(causeEn: String, systemsVisited: Int, creditsCarried: Long): DeathScene = DeathScene(
        causeEn = causeEn,
        lineEn = "The carrier's beacon reports one less transponder.",
        summaryEn = "You reached $systemsVisited systems and were carrying $creditsCarried CR that nobody will collect.",
        summaryAr = "وصلت إلى $systemsVisited نظاماً وكنت تحمل $creditsCarried CR لن يستلمها أحد."
    )

    /** (#686) An IRONMAN run ends with a recounting, not a score screen. */
    fun ironmanEpilogue(systemsVisited: Int, deaths: Int, discoveries: Int): String =
        "IRONMAN: $systemsVisited systems, $discoveries discoveries, $deaths deaths. " +
            "The save is closed; the map keeps the names."

    /** (#687) A pilot's log that reads like a log — dated entries, in order. */
    fun journalEntry(day: Int, kind: JournalKind, textAr: String, textEn: String): JournalEntry =
        JournalEntry(id = "j_${day}_${kind.name}_${abs(textEn.hashCode()) % 10_000}", day = day, kind = kind, textAr = textAr, textEn = textEn)

    /** (#689) An expedition log entry that carries a place and a discovery, not bare text. */
    fun expeditionEntry(systemNameEn: String, bodyNameEn: String, discovery: Discovery): ExpeditionEntry =
        ExpeditionEntry(
            systemNameEn = systemNameEn,
            bodyNameEn = bodyNameEn,
            titleEn = discovery.nameEn,
            rewardCredits = discovery.rewardCredits,
            illustrationId = "exp_${discovery.id}"
        )

    // ------------------------------------------------------------------
    // Language learning (#621, #622)
    // ------------------------------------------------------------------

    /**
     * (#621, #622) A glyph vocabulary that can actually be learned, with a real reward for
     * mastery. Previously "alien language" was a set of decorative substitutions.
     */
    val glyphs: List<Glyph> = listOf(
        Glyph("g1", "⏃", "عبور", "transit", phonetic = "ka"),
        Glyph("g2", "⏄", "توقف", "halt", phonetic = "ven"),
        Glyph("g3", "⏅", "ذكرى", "memory", phonetic = "thar"),
        Glyph("g4", "⏆", "خطر", "danger", phonetic = "osu"),
        Glyph("g5", "⏇", "مفتوح", "open", phonetic = "lira")
    )

    fun knownGlyphCount(learned: Set<String>): Int = glyphs.count { learned.contains(it.id) }

    /** Mastery unlocks a translation that is otherwise unreadable, not just a line of text. */
    fun translationUnlocked(learned: Set<String>): Boolean = knownGlyphCount(learned) >= 3

    fun translate(glyphIds: List<String>, learned: Set<String>): String =
        if (!translationUnlocked(learned)) "[غير مقروء / unreadable]"
        else glyphIds.mapNotNull { id -> glyphs.firstOrNull { it.id == id }?.meaningEn }.joinToString(" ")

    // ------------------------------------------------------------------
    // Puzzles with a path (#667–#670)
    // ------------------------------------------------------------------

    /**
     * (#668, #669) A riddle used to be accepted as soon as the codex counter was high
     * enough. A riddle now has an answer and a discoverable clue chain.
     */
    val riddles: List<Riddle> = listOf(
        Riddle(
            id = "riddle_gate",
            questionEn = "I am a door that was never locked, and never opened. What am I?",
            questionAr = "أنا باب لم يُقفل قط، ولم يُفتح قط. ما أنا؟",
            answerEn = "gate",
            answerAr = "بوابة",
            clues = listOf("codex_gate_language", "disc_monument"),
            rewardCredits = 6_500
        ),
        Riddle(
            id = "riddle_wreck",
            questionEn = "Thirty-seven times I said the same thing. What did I say?",
            questionAr = "سبع وثلاثون مرة قلت الشيء نفسه. ماذا قلت؟",
            answerEn = "stop the count",
            answerAr = "أوقفوا العد",
            clues = listOf("codex_derelict_wreck"),
            rewardCredits = 4_200
        )
    )

    /** (#669) The answer is checked, and the clues are checked — not a counter. */
    fun solveRiddle(riddle: Riddle, answer: String, discoveredEntries: Set<String>): RiddleResult {
        val normalised = answer.trim().lowercase()
        val correct = normalised == riddle.answerEn || normalised == riddle.answerAr
        val cluesHeld = riddle.clues.count { discoveredEntries.contains(it) }
        return when {
            !correct -> RiddleResult(false, "إجابة خاطئة / wrong answer", 0)
            cluesHeld < riddle.clues.size ->
                RiddleResult(false, "تحتاج ${riddle.clues.size - cluesHeld} دليلاً آخر / ${riddle.clues.size - cluesHeld} more clues", 0)
            else -> RiddleResult(true, "صحيح / correct", riddle.rewardCredits)
        }
    }

    // ------------------------------------------------------------------
    // Content pipeline and roadmap (#695–#700)
    // ------------------------------------------------------------------

    /**
     * (#696) Content is described as JSON-shaped data so it can be loaded without a
     * rebuild. This is the schema the loader would read; it is not a fake parser.
     */
    fun contentSchema(): List<String> = listOf(
        "codex.json -> [id, categoryId, titleAr, titleEn, bodyAr, bodyEn, discoveryCondition, illustrationId]",
        "stations.json -> [id, specialization, titleAr, titleEn, bodyAr, bodyEn, npcNameAr, npcNameEn]",
        "discoveries.json -> [id, nameAr, nameEn, kind, condition, rewardCredits]",
        "riddles.json -> [id, questionAr, questionEn, answerAr, answerEn, clues[], rewardCredits]"
    )

    /** (#697) Narrative strings are translated per-locale, not machine-mixed. */
    fun localize(entry: CodexEntry, language: Language): String =
        if (language == Language.AR) entry.bodyAr else entry.bodyEn

    /** (#698, #699) Stated honestly rather than claimed. */
    fun translationStatus(): String =
        "لم تُجرَ مراجعة لغوية من ناطق أصلي للعربية، ولم يُوقَّع تدقيق ثقافي للأسماء والرموز / " +
            "no native-speaker review and no cultural sign-off has been completed"

    /** (#700) A written post-launch plan. */
    val roadmap: List<RoadmapItem> = listOf(
        RoadmapItem("7.1", "الأسماء السبعة", "The Seven Names", "قوس مطاردة مكافآت مكتوب يدوياً"),
        RoadmapItem("7.2", "أرشيف الحضارة الأولى", "First Ones Archive", "إدخالات موسوعة قابلة للقراءة مع رسوم"),
        RoadmapItem("7.3", "بعد النهاية", "After the Ending", "أنشطة ما بعد الفصل ٢١"),
        RoadmapItem("7.4", "مراجعة لغوية", "Language review", "ناطق أصلي للعربية + تدقيق ثقافي"),
        RoadmapItem("7.5", "خط أنابيب المحتوى", "Content pipeline", "تحميل JSON بلا إعادة بناء")
    )
}

// ---------------------------------------------------------------------------
// Value types
// ---------------------------------------------------------------------------

/** (#601) A written act of the story. */
data class StoryAct(
    val index: Int,
    val titleAr: String,
    val titleEn: String,
    val premiseAr: String,
    val premiseEn: String,
    val climaxAr: String,
    val climaxEn: String,
    val chapterRange: IntRange
)

/** (#603) A dated event on the story timeline. */
data class TimelineEntry(val day: Int, val year: Int, val titleAr: String, val titleEn: String, val sortKey: Int)

/** (#625) A codex entry with a real body, a condition and an illustration. */
data class CodexEntry(
    val id: String,
    val categoryId: String,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val discoveryCondition: String,
    val illustrationId: String
)

/** (#629) Something out there to actually find. */
data class Discovery(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val kind: DiscoveryKind,
    val chance: Double,
    val conditionEn: String,
    val rewardCredits: Int
)

enum class DiscoveryKind { MONUMENT, DERELICT, SIGNAL, RUIN, BIOLOGY }

/** (#633) A station story with a person attached to it. */
data class StationStory(
    val id: String,
    val specialization: StationSpecialization,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val npcNameAr: String,
    val npcNameEn: String
)

/** (#636) One GalNet item. */
data class NewsItem(
    val id: String,
    val headlineAr: String,
    val headlineEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val faction: MajorFaction,
    val severity: NewsSeverity
)

enum class NewsSeverity { ROUTINE, NOTABLE, CRITICAL, OPINION }

/** (#673) What a wreck says when you hail it. */
data class DerelictLog(
    val nameEn: String,
    val yearsDrifting: Int,
    val crewLost: Int,
    val lastTransmissionEn: String,
    val lastTransmissionAr: String,
    val salvageNoteEn: String,
    val salvageNoteAr: String
)

/** (#680) A faction's reply to something you did. */
data class FactionReaction(val faction: MajorFaction, val delta: Int, val textAr: String, val textEn: String)

/** (#682) The stage of a personal vendetta. */
enum class RivalStage { UNKNOWN, RIVALS, HUNTED, VENDETTA, RESOLVED }

/** (#684) The death scene. */
data class DeathScene(val causeEn: String, val lineEn: String, val summaryEn: String, val summaryAr: String)

/** (#687) One dated log entry. */
data class JournalEntry(val id: String, val day: Int, val kind: JournalKind, val textAr: String, val textEn: String)

enum class JournalKind { DISCOVERY, COMBAT, TRADE, STORY, DEATH }

/** (#689) An expedition log line that carries a place. */
data class ExpeditionEntry(
    val systemNameEn: String,
    val bodyNameEn: String,
    val titleEn: String,
    val rewardCredits: Int,
    val illustrationId: String
)

/** (#621) A learnable glyph. */
data class Glyph(val id: String, val symbol: String, val meaningAr: String, val meaningEn: String, val phonetic: String)

/** (#668) A riddle with a real answer and required clues. */
data class Riddle(
    val id: String,
    val questionEn: String,
    val questionAr: String,
    val answerEn: String,
    val answerAr: String,
    val clues: List<String>,
    val rewardCredits: Int
)

/** (#669) The verdict on a riddle attempt. */
data class RiddleResult(val solved: Boolean, val message: String, val rewardCredits: Int)

/** (#700) One line of the post-launch plan. */
data class RoadmapItem(val version: String, val titleAr: String, val titleEn: String, val noteAr: String)

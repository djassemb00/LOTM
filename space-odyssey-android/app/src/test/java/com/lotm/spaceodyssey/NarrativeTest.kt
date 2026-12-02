package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.CodexEntry
import com.lotm.spaceodyssey.game.Discovery
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.JournalEntry
import com.lotm.spaceodyssey.game.JournalKind
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.MajorFaction
import com.lotm.spaceodyssey.game.NarrativeModel
import com.lotm.spaceodyssey.game.ProgressionMode
import com.lotm.spaceodyssey.game.NewsSeverity
import com.lotm.spaceodyssey.game.RivalStage
import com.lotm.spaceodyssey.game.StationSpecialization
import com.lotm.spaceodyssey.game.StoryPath
import com.lotm.spaceodyssey.game.SystemEconState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Section 7 (issues 601-700) — content, story and discovery.
 *
 * The audit's complaint was that the structure existed and the substance did not: a
 * `chaptersTotal` field with no arc, a cinematic class nothing played, a codex counter
 * with no readable entry, three hard-coded "rare discoveries", riddles accepted on the
 * strength of a counter, and GalNet that published nothing.
 *
 * These tests assert the substance: that a chapter belongs to a written act, that every
 * discovery unlocks a page with text, that a riddle needs its clues, that a rival thread
 * advances, and that the section states what it has *not* validated.
 */
class NarrativeTest {

    // ------------------------------------------------------------------
    // Arc (#601, #602, #603, #610, #617, #618, #666)
    // ------------------------------------------------------------------

    @Test
    fun testSection7ActsCoverEveryChapter() {
        // (#601, #602) chaptersTotal now refers to a spine with written text.
        assertTrue(NarrativeModel.acts.size >= 3)
        val covered = NarrativeModel.acts.flatMap { it.chapterRange.toList() }.toSet()
        for (i in 0..20) {
            assertTrue("chapter $i has no act", covered.contains(i))
        }
        // Acts are contiguous and ordered, not overlapping.
        val ordered = NarrativeModel.acts.sortedBy { it.index }
        ordered.zipWithNext { a, b ->
            assertTrue("act ${a.index} must end before act ${b.index} begins", a.chapterRange.last < b.chapterRange.first)
        }
    }

    @Test
    fun testSection7EveryActHasAPremiseAndAClimax() {
        NarrativeModel.acts.forEach { act ->
            assertTrue(act.titleAr.isNotBlank() && act.titleEn.isNotBlank())
            assertTrue("act ${act.index} needs a premise", act.premiseAr.isNotBlank() && act.premiseEn.isNotBlank())
            assertTrue("act ${act.index} needs a climax", act.climaxAr.isNotBlank() && act.climaxEn.isNotBlank())
        }
        // The lookup clamps instead of returning null for a stray index.
        assertEquals(1, NarrativeModel.actForChapter(0).index)
        assertEquals(3, NarrativeModel.actForChapter(20).index)
        assertNotNull(NarrativeModel.actForChapter(999))
    }

    @Test
    fun testSection7TimelineIsDated() {
        // (#603) Progress reads as history, with a year that advances.
        val early = NarrativeModel.timelineEntry(10, "بداية", "Beginning")
        val late = NarrativeModel.timelineEntry(400, "نهاية", "End")
        assertEquals(10, early.sortKey)
        assertTrue("the year must advance", late.year > early.year)
        assertEquals(3301, early.year)
        assertEquals(400, late.sortKey)
    }

    @Test
    fun testSection7PostEndingHasContent() {
        // (#650, #651, #652) The ending is not a dead end.
        assertTrue(NarrativeModel.postEndingActivities.size >= 3)
        assertTrue(NarrativeModel.postEndingActivities.all { it.isNotBlank() })
    }

    @Test
    fun testSection7StoryPathsOpenAndCloseDifferentContent() {
        // (#617, #618) A path that changes nothing is not a path.
        val focuses = StoryPath.entries.map { NarrativeModel.pathContentFocus(it) }
        assertEquals("every path must have its own content focus", focuses.size, focuses.toSet().size)
        // The corsair path must actually close the navy door.
        val corsairLocks = NarrativeModel.pathLockedContent(StoryPath.NOTORIOUS_CORSAIR)
        assertTrue(corsairLocks.any { it.contains("navy") })
        // And the explorer path locks the least, which is its whole point.
        val explorerLocks = NarrativeModel.pathLockedContent(StoryPath.INEXPERIENCED_EXPLORER)
        assertTrue(explorerLocks.size < corsairLocks.size)
    }

    // ------------------------------------------------------------------
    // Codex (#624–#628)
    // ------------------------------------------------------------------

    @Test
    fun testSection7EveryCodexEntryHasAReadableBody() {
        // (#626) "One hundred words per entry" was the requirement; the real point is that
        // the body exists and says something, in both languages.
        assertTrue(NarrativeModel.codex.size >= 6)
        NarrativeModel.codex.forEach { entry ->
            assertTrue("${entry.id} needs an Arabic body", entry.bodyAr.length > 120)
            assertTrue("${entry.id} needs an English body", entry.bodyEn.length > 120)
            assertTrue(entry.titleAr.isNotBlank() && entry.titleEn.isNotBlank())
            assertTrue("${entry.id} needs an illustration", entry.illustrationId.isNotBlank())
            assertTrue("${entry.id} needs a discovery condition", entry.discoveryCondition.isNotBlank())
        }
        // Ids are unique, or the codex would overwrite itself.
        assertEquals(NarrativeModel.codex.size, NarrativeModel.codex.map { it.id }.toSet().size)
    }

    @Test
    fun testSection7CodexEntriesBelongToRealCategories() {
        // (#624) A codex entry in a category that does not exist is unreadable progress.
        val realCategories = setOf("cx_stars", "cx_planets", "cx_phenomena", "cx_biology", "cx_stations", "cx_relics")
        NarrativeModel.codex.forEach { entry ->
            assertTrue("${entry.id} is in ${entry.categoryId}, which is not a category", realCategories.contains(entry.categoryId))
        }
        // And every populated category can hand out entries in order.
        NarrativeModel.codex.map { it.categoryId }.toSet().forEach { cat ->
            assertNotNull(NarrativeModel.nextCodexEntry(cat, 0))
        }
    }

    @Test
    fun testSection7DiscoveryUnlocksARealPage() {
        // (#625) discoverCodexEntry used to increment a counter; now it unlocks text.
        val first: CodexEntry? = NarrativeModel.nextCodexEntry("cx_relics", 0)
        val second: CodexEntry? = NarrativeModel.nextCodexEntry("cx_relics", 1)
        assertNotNull(first)
        assertNotNull(second)
        // Smart-cast through the local copies the null checks proved.
        assertTrue("the second discovery must not be the same page", first?.id != second?.id)
        // Past the end of a category there is nothing more to unlock, and that is not a crash.
        assertNull(NarrativeModel.nextCodexEntry("cx_relics", 99))
    }

    @Test
    fun testSection7IllustrationsAndBackReferences() {
        // (#627, #628) A page can point at a figure, and a discovery can point back at a page.
        val entry = NarrativeModel.codex.first()
        assertEquals(entry.illustrationId, NarrativeModel.illustrationFor(entry.id))
        assertNull(NarrativeModel.illustrationFor("no-such-entry"))
        // A clue must point at something that exists: a codex page or a discovery.
        NarrativeModel.riddles.forEach { riddle ->
            riddle.clues.forEach { clue ->
                val known = NarrativeModel.codex.any { it.id == clue } ||
                    NarrativeModel.discoveries.any { it.id == clue }
                assertTrue("riddle ${riddle.id} points at $clue, which does not exist", known)
            }
        }
    }

    @Test
    fun testSection7CodexLocalises() {
        // (#697) Narrative strings are translated per locale, not machine-mixed.
        val entry: CodexEntry = NarrativeModel.codex.first()
        assertEquals(entry.bodyAr, NarrativeModel.localize(entry, Language.AR))
        assertEquals(entry.bodyEn, NarrativeModel.localize(entry, Language.EN))
        assertTrue(NarrativeModel.localize(entry, Language.AR) != NarrativeModel.localize(entry, Language.EN))
    }

    // ------------------------------------------------------------------
    // Discovery (#629–#632, #671–#675)
    // ------------------------------------------------------------------

    @Test
    fun testSection7DiscoveriesAreRealAndVaried() {
        // (#629) Not three fixed ids: a set with kinds, conditions and rewards.
        assertTrue(NarrativeModel.discoveries.size >= 5)
        assertEquals(NarrativeModel.discoveries.size, NarrativeModel.discoveries.map { it.id }.toSet().size)
        assertTrue("there must be more than one kind of find", NarrativeModel.discoveries.map { it.kind }.toSet().size >= 3)
        NarrativeModel.discoveries.forEach {
            assertTrue(it.rewardCredits > 0)
            assertTrue(it.conditionEn.isNotBlank())
            assertTrue(it.nameAr.isNotBlank() && it.nameEn.isNotBlank())
        }
    }

    @Test
    fun testSection7DiscoveriesDependOnThePlace() {
        // (#629) A planet either has something or it does not, from its own seed.
        val results = (0 until 200).map { seed ->
            NarrativeModel.discoveriesOnPlanet(seed.toLong() * 7_919L, 6_371.0).size
        }
        assertTrue("some worlds must be empty", results.any { it == 0 })
        assertTrue("some worlds must have something", results.any { it > 0 })
        // A rock too small for a landing has no surface finds.
        assertTrue(NarrativeModel.discoveriesOnPlanet(1_234L, 400.0).isEmpty())
    }

    @Test
    fun testSection7BiologyContactIsADecision() {
        // (#631) Risk and reward, not a text line.
        val (calmRisk, calmValue) = NarrativeModel.biologyContactRisk(aggression = 0f, containment = false)
        val (angryRisk, angryValue) = NarrativeModel.biologyContactRisk(aggression = 1f, containment = false)
        assertTrue("a hostile organism is riskier", angryRisk > calmRisk)
        assertTrue("a hostile organism is worth less", angryValue < calmValue)
        // Containment reduces risk without removing the payoff entirely.
        val (containedRisk, _) = NarrativeModel.biologyContactRisk(0.9f, containment = true)
        assertTrue(containedRisk < angryRisk)
        assertTrue(NarrativeModel.biologyContactRisk(9f, false).first <= 0.6f)
    }

    @Test
    fun testSection7SamplingLeavesAnEnvironmentalMark() {
        // (#632) Taking samples from a pristine world is a documented cost.
        assertTrue(NarrativeModel.biologyImpact(0, true).contains("no") || NarrativeModel.biologyImpact(0, true).contains("لم"))
        val contaminated = NarrativeModel.biologyImpact(5, planetPristine = true)
        assertTrue(contaminated.contains("contamin") || contaminated.contains("تلوث"))
        // A single sample taken from a pristine world is a lighter matter than five.
        assertTrue(NarrativeModel.biologyImpact(5, planetPristine = true).length >
            NarrativeModel.biologyImpact(1, planetPristine = true).length)
        assertTrue(NarrativeModel.biologyImpact(0, planetPristine = false).contains("no") ||
            NarrativeModel.biologyImpact(0, planetPristine = false).contains("لم"))
    }

    @Test
    fun testSection7DerelictHasAVoice() {
        // (#673, #674, #675) A wreck transmits and leaves a note.
        val log = NarrativeModel.derelictLog("Maritsa", yearsDrifting = 40, crewLost = 9)
        assertEquals(40, log.yearsDrifting)
        assertEquals(9, log.crewLost)
        assertTrue(log.lastTransmissionEn.isNotBlank() && log.lastTransmissionAr.isNotBlank())
        assertTrue("the last transmission must name the ship", log.lastTransmissionEn.contains("Maritsa"))
        assertTrue(log.salvageNoteEn.isNotBlank() && log.salvageNoteAr.isNotBlank())
        assertTrue(log.lastTransmissionAr != log.lastTransmissionEn)
    }

    @Test
    fun testSection7MonumentCanBeFailed() {
        // (#672) A monument is not a wall of text; it responds to what you did.
        val dark = NarrativeModel.monumentResponse(1f, correctGlyphSequence = false)
        val weak = NarrativeModel.monumentResponse(0.3f, correctGlyphSequence = true)
        val strong = NarrativeModel.monumentResponse(0.9f, correctGlyphSequence = true)
        assertTrue(dark != weak)
        assertTrue(weak != strong)
        assertTrue(strong.contains("hatch") || strong.contains("مدخل"))
    }

    // ------------------------------------------------------------------
    // Stations and news (#633–#638, #693, #694)
    // ------------------------------------------------------------------

    @Test
    fun testSection7StationStoriesAreWrittenAndBoundToAPlace() {
        // (#633, #693) A station has a story, and a person who tells it.
        assertTrue(NarrativeModel.stationStories.size >= 3)
        NarrativeModel.stationStories.forEach { story ->
            assertTrue("${story.id} body", story.bodyAr.length > 80 && story.bodyEn.length > 80)
            assertTrue("${story.id} needs an NPC", story.npcNameAr.isNotBlank() && story.npcNameEn.isNotBlank())
            assertTrue(story.titleAr.isNotBlank() && story.titleEn.isNotBlank())
        }
        // Every specialisation resolves to a story rather than crashing on a gap.
        StationSpecialization.entries.forEach {
            assertNotNull(NarrativeModel.stationStoryFor(it))
        }
    }

    @Test
    fun testSection7NewsDiffersBySystemState() {
        // (#636, #637) GalNet publishes, and the copy changes with the economy.
        val famine = NarrativeModel.newsHeadline("أوران", "Oran", SystemEconState.FAMINE, 3, MajorFaction.TERRAN_ALLIANCE)
        val war = NarrativeModel.newsHeadline("أوران", "Oran", SystemEconState.WAR, 5, MajorFaction.TERRAN_ALLIANCE)
        assertTrue(famine.bodyEn != war.bodyEn)
        assertTrue(famine.headlineEn.contains("Oran"))
        assertTrue(famine.id != war.id)
        // Severity follows danger, so a safe system is not screaming.
        val quiet = NarrativeModel.newsHeadline("X", "Quiet", SystemEconState.BOOM, 0, MajorFaction.TERRAN_ALLIANCE)
        assertEquals(NewsSeverity.ROUTINE, quiet.severity)
        assertEquals(NewsSeverity.CRITICAL, war.severity)
    }

    @Test
    fun testSection7PlayerColumnIsAuthored() {
        // (#638) A byline, an opinion and a real number.
        val column = NarrativeModel.playerColumn("Varka", "Oran", 1_240L)
        assertTrue(column.bodyEn.contains("Varka"))
        assertTrue("the column must cite the real price", column.bodyEn.contains("1240"))
        assertEquals(NewsSeverity.OPINION, column.severity)
        assertTrue(column.bodyAr.isNotBlank())
    }

    // ------------------------------------------------------------------
    // Language, riddles, rivals (#621, #668–#670, #682, #683)
    // ------------------------------------------------------------------

    @Test
    fun testSection7GlyphsCanBeLearned() {
        // (#621, #622) Mastery is a real gate, not decoration.
        assertTrue(NarrativeModel.glyphs.size >= 5)
        assertEquals(NarrativeModel.glyphs.size, NarrativeModel.glyphs.map { it.id }.toSet().size)
        val none = emptySet<String>()
        val one = setOf(NarrativeModel.glyphs[0].id)
        assertEquals(0, NarrativeModel.knownGlyphCount(none))
        assertEquals(1, NarrativeModel.knownGlyphCount(one))
        assertFalse(NarrativeModel.translationUnlocked(one))
        assertTrue(NarrativeModel.translationUnlocked(setOf("g1", "g2", "g3")))
        NarrativeModel.glyphs.forEach {
            assertTrue(it.symbol.isNotBlank() && it.phonetic.isNotBlank())
            assertTrue(it.meaningAr.isNotBlank() && it.meaningEn.isNotBlank())
        }
    }

    @Test
    fun testSection7TranslationIsGatedByMastery() {
        // A translation is unreadable until enough glyphs are known, then it reads.
        val ids = listOf("g1", "g2")
        assertTrue(NarrativeModel.translate(ids, emptySet()).contains("unreadable") || NarrativeModel.translate(ids, emptySet()).contains("غير مقروء"))
        val learned = setOf("g1", "g2", "g3")
        val text = NarrativeModel.translate(ids, learned)
        assertTrue(text.contains("transit"))
        assertTrue(text.contains("halt"))
    }

    @Test
    fun testSection7RiddlesRequireTheirClues() {
        // (#668, #669) The old code accepted a riddle once the codex counter was high
        // enough. Now the answer must be right AND the clues must be held.
        val riddle = NarrativeModel.riddles.first { it.id == "riddle_wreck" }
        val wrong = NarrativeModel.solveRiddle(riddle, "banana", emptySet())
        assertFalse(wrong.solved)
        assertEquals(0, wrong.rewardCredits)

        val rightNoClues = NarrativeModel.solveRiddle(riddle, "stop the count", emptySet())
        assertFalse("a correct guess without the evidence must not pay", rightNoClues.solved)

        val rightWithClues = NarrativeModel.solveRiddle(riddle, "stop the count", riddle.clues.toSet())
        assertTrue(rightWithClues.solved)
        assertEquals(riddle.rewardCredits, rightWithClues.rewardCredits)
        // The Arabic answer is accepted too, and whitespace/case are forgiven.
        val arabic = NarrativeModel.solveRiddle(riddle, "  أوقفوا العد ", riddle.clues.toSet())
        assertTrue(arabic.solved)
    }

    @Test
    fun testSection7EveryRiddleHasAnAnswerAndReward() {
        // (#670) A riddle with no reward is a dead end; one with no answer is a bug.
        assertTrue(NarrativeModel.riddles.size >= 2)
        NarrativeModel.riddles.forEach {
            assertTrue(it.answerEn.isNotBlank() && it.answerAr.isNotBlank())
            assertTrue(it.questionEn.isNotBlank() && it.questionAr.isNotBlank())
            assertTrue(it.rewardCredits > 0)
            assertTrue("${it.id} must require evidence", it.clues.isNotEmpty())
        }
        assertEquals(NarrativeModel.riddles.size, NarrativeModel.riddles.map { it.id }.toSet().size)
    }

    @Test
    fun testSection7RivalThreadAdvances() {
        // (#682, #683) A named rival is a thread with stages, not a spawn.
        assertEquals(RivalStage.UNKNOWN, NarrativeModel.rivalStage(0))
        assertEquals(RivalStage.RIVALS, NarrativeModel.rivalStage(1))
        assertEquals(RivalStage.HUNTED, NarrativeModel.rivalStage(3))
        assertEquals(RivalStage.VENDETTA, NarrativeModel.rivalStage(5))
        assertEquals(RivalStage.RESOLVED, NarrativeModel.rivalStage(50))
        // And the rival speaks differently at each stage.
        val lines = RivalStage.entries.map { NarrativeModel.rivalDialogue(it, "Varka") }
        assertEquals("every stage must read differently", lines.size, lines.toSet().size)
        assertTrue(NarrativeModel.rivalDialogue(RivalStage.RIVALS, "Varka").contains("Varka"))
    }

    // ------------------------------------------------------------------
    // Faction reaction, death, journal (#679–#689)
    // ------------------------------------------------------------------

    @Test
    fun testSection7FactionReactionIsNarrated() {
        // (#679, #680) A standing change is spoken by the faction, in proportion.
        val praise = NarrativeModel.factionReaction(MajorFaction.TERRAN_ALLIANCE, 40)
        val threat = NarrativeModel.factionReaction(MajorFaction.TERRAN_ALLIANCE, -40)
        assertEquals(40, praise.delta)
        assertTrue(praise.textEn != threat.textEn)
        assertTrue(praise.textAr.isNotBlank() && threat.textAr.isNotBlank())
        val neutral = NarrativeModel.factionReaction(MajorFaction.TERRAN_ALLIANCE, 0)
        assertTrue(neutral.textEn.contains("no opinion"))
        // The severity bands must not all collapse into one string.
        val bands = listOf(50, 10, 0, -10, -50).map { NarrativeModel.factionReaction(MajorFaction.TERRAN_ALLIANCE, it).textEn }
        assertEquals(5, bands.toSet().size)
    }

    @Test
    fun testSection7DeathSceneSaysSomething() {
        // (#684, #685) The death screen is not blank.
        val scene = NarrativeModel.deathEpitaph("hull breach at 04:12", systemsVisited = 12, creditsCarried = 4_200)
        assertTrue(scene.causeEn.contains("hull breach"))
        assertTrue(scene.lineEn.isNotBlank())
        assertTrue(scene.summaryEn.contains("12"))
        assertTrue(scene.summaryAr.contains("12"))
        assertTrue(scene.summaryAr != scene.summaryEn)
    }

    @Test
    fun testSection7IronmanEndsWithARecounting() {
        // (#686) Not a score screen: a summary of the run that closed.
        val epilogue = NarrativeModel.ironmanEpilogue(systemsVisited = 30, deaths = 1, discoveries = 7)
        assertTrue(epilogue.contains("30"))
        assertTrue(epilogue.contains("7"))
        assertTrue(epilogue.contains("IRONMAN"))
    }

    @Test
    fun testSection7JournalIsDatedAndTyped() {
        // (#687) A log reads like a log.
        val entry: JournalEntry = NarrativeModel.journalEntry(12, JournalKind.DISCOVERY, "وجدت أطلالاً", "Found ruins")
        assertEquals(12, entry.day)
        assertEquals(JournalKind.DISCOVERY, entry.kind)
        assertTrue(entry.id.isNotBlank())
        // Two different entries on the same day must not collide.
        val other = NarrativeModel.journalEntry(12, JournalKind.COMBAT, "اشتباك", "Skirmish")
        assertTrue(entry.id != other.id)
    }

    @Test
    fun testSection7ExpeditionEntryCarriesAPlace() {
        // (#689) An expedition log that names where it happened.
        val discovery: Discovery = NarrativeModel.discoveries.first()
        val entry = NarrativeModel.expeditionEntry("Oran", "Oran IV b", discovery)
        assertEquals("Oran", entry.systemNameEn)
        assertEquals("Oran IV b", entry.bodyNameEn)
        assertEquals(discovery.nameEn, entry.titleEn)
        assertTrue(entry.illustrationId.contains(discovery.id))
    }

    // ------------------------------------------------------------------
    // Pipeline, honesty, roadmap (#695–#700)
    // ------------------------------------------------------------------

    @Test
    fun testSection7ContentSchemaIsDeclared() {
        // (#696) The shape a JSON loader would read, stated instead of implied.
        val schema = NarrativeModel.contentSchema()
        assertTrue(schema.size >= 4)
        assertTrue(schema.all { it.isNotBlank() })
        assertTrue(schema.any { it.contains("codex") })
        assertTrue(schema.any { it.contains("riddles") })
    }

    @Test
    fun testSection7LimitationsAreStated() {
        // (#698, #699) No native-speaker review, no cultural sign-off — said out loud.
        val status = NarrativeModel.translationStatus()
        assertTrue(status.isNotBlank())
        assertTrue(status.contains("no") || status.contains("لم"))
    }

    // ------------------------------------------------------------------
    // Engine-facing helpers (#621, #636, #669, #684)
    // ------------------------------------------------------------------

    /**
     * A throwaway engine so the section's verbs can be exercised, not just the model.
     * `resetNewGame` builds the campaign; the narrative hooks are then called explicitly
     * rather than through a frame tick, so the test does not need a GL context.
     */
    private fun engineWithPlayer(): GameEngine {
        val engine = GameEngine(null)
        engine.resetNewGame()
        engine.ensureSection14Story()
        engine.ensureCodex()
        return engine
    }

    @Test
    fun testSection7AChapterKnowsItsAct() {
        // (#601, #602) The engine hangs every generated chapter off a written act.
        val engine = engineWithPlayer()
        val chapters = engine.player.storyChapters
        assertTrue("the campaign must build chapters", chapters.size >= 3)
        chapters.forEach { chapter ->
            val act = NarrativeModel.actForChapter(chapter.index)
            assertEquals(act.index, chapter.actIndex)
            assertEquals(act.titleEn, chapter.actTitleEn)
        }
        // And the report reads the act out loud.
        // The report reads the act out loud, in the campaign's current language.
        val report = engine.currentActReport()
        assertTrue(report.isNotBlank())
        val act = NarrativeModel.actForChapter(chapters.first().index)
        assertTrue(report.contains(act.titleAr) || report.contains(act.titleEn))
    }

    @Test
    fun testSection7CodexDiscoveryUnlocksReadableText() {
        // (#625, #626) The old verb returned a count; it now returns the page.
        val engine = engineWithPlayer()
        // cx_relics is the category that actually has written pages behind it.
        assertTrue(engine.player.codexCategories.any { it.id == "cx_relics" })
        assertFalse("a fresh campaign has found nothing", engine.readCodexEntry("codex_first_ones").contains("First Ones"))
        val text = engine.discoverCodexEntry("cx_relics")
        assertTrue("the discovery must print an entry", text.isNotBlank())
        assertTrue("the entry must be readable afterwards", engine.discoveredCodexReport().isNotBlank())
        assertEquals(1, engine.player.discoveredCodexIds.size)
    }

    @Test
    fun testSection7LearningAllGlyphsUnlocksATranslation() {
        // (#621, #622) Mastery is earned through the engine, then pays out.
        val engine = engineWithPlayer()
        NarrativeModel.glyphs.take(3).forEach { engine.learnGlyph(it.id) }
        assertEquals(3, engine.player.learnedGlyphs.size)
        assertTrue(engine.translationStatusReport().isNotBlank())
        val result = engine.attemptRiddle("riddle_wreck", "stop the count")
        // The right answer without the clue must still be refused.
        assertTrue(result.contains("more clues") || result.contains("دليل"))
        assertTrue(engine.player.solvedRiddles.isEmpty())
    }

    @Test
    fun testSection7GalnetPublishesForTheCurrentSystem() {
        // (#636, #637) The newsroom runs, and remembers what it printed.
        val engine = engineWithPlayer()
        val news = engine.galnetReport()
        assertTrue(news.isNotBlank())
        assertTrue(engine.player.lastNewsId.isNotBlank())
        assertTrue("the bulletin must be about this system", news.contains(engine.currentSystem().nameEn) ||
            news.contains(engine.currentSystem().nameAr))
        assertTrue(engine.stationStoryReport().isNotBlank())
    }

    @Test
    fun testSection7DeathIsRecordedInTheJournal() {
        // (#684, #685, #687) A death writes to the log, so a run can be read back.
        val engine = engineWithPlayer()
        assertEquals(0, engine.player.deathCount)
        // Cause, beacon line and loss are all reported; the cause is in English here, so
        // the Arabic summary carries it verbatim (it is the same string in both branches).
        val scene = engine.deathSceneReport("hull breach at 04:12")
        assertTrue("the report must name the cause", scene.contains("hull breach at 04:12"))
        assertTrue("the beacon line must be there", scene.contains("beacon"))
        assertEquals(1, engine.player.deathCount)
        assertTrue(
            "the death belongs in the journal",
            engine.player.journal.any { it.kind == JournalKind.DEATH && it.textEn.contains("04:12") }
        )
        // And the run can then be recounted as finished.
        val epilogue = engine.ironmanEpilogueReport()
        assertTrue(epilogue.contains("IRONMAN"))
        assertTrue("the reckoning must count the death", epilogue.contains("1 deaths"))
    }

    @Test
    fun testSection7TheRealDeathPathNarrates() {
        // (#684, #685, #686) Not a test-only verb: the death handler itself narrates.
        val engine = engineWithPlayer()
        val message = engine.handleProgressionDeath()
        assertTrue("a death must say something", message.isNotBlank())
        assertEquals(1, engine.player.deathCount)
        assertTrue(
            "the death must reach the journal",
            engine.player.journal.any { it.kind == JournalKind.DEATH }
        )

        // An IRONMAN death ends with the recounting appended, not a bare counter.
        engine.player.progressionMode = ProgressionMode.IRONMAN
        val ironman = engine.handleProgressionDeath()
        assertTrue(ironman.contains("Ironman") || ironman.contains("IRONMAN"))
        assertTrue("the run must be recounted", ironman.contains("IRONMAN:"))
        assertEquals(2, engine.player.deathCount)
    }

    @Test
    fun testSection7RoadmapIsWritten() {
        // (#700) A plan, not an intention.
        assertTrue(NarrativeModel.roadmap.size >= 4)
        NarrativeModel.roadmap.forEach {
            assertTrue(it.version.isNotBlank())
            assertTrue(it.titleAr.isNotBlank() && it.titleEn.isNotBlank())
            assertTrue(it.noteAr.isNotBlank())
        }
        assertEquals("versions must be unique", NarrativeModel.roadmap.size, NarrativeModel.roadmap.map { it.version }.toSet().size)
    }
}

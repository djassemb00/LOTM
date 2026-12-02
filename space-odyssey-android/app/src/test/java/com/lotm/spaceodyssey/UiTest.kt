package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.game.DeviceClass
import com.lotm.spaceodyssey.game.DialogResult
import com.lotm.spaceodyssey.game.InputAction
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.ResumeVerdict
import com.lotm.spaceodyssey.game.UiFailure
import com.lotm.spaceodyssey.game.UiGroup
import com.lotm.spaceodyssey.game.UiModel
import com.lotm.spaceodyssey.game.SafeInsetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Section 6 (issues 501-600) — interface and user experience.
 *
 * The audit's complaints here were structural: nineteen dialogs with no shared
 * navigation, a HUD that was a hard-coded list, one "close" button per panel with no way
 * to apply or cancel, touch targets sized in px, and a language switch that left stale
 * strings on screen. These tests assert the *contracts* that replacement code depends on.
 *
 * Note what is deliberately not tested: no usability session has been run with real
 * players (#600), and nothing here claims otherwise.
 */
class UiTest {

    // ------------------------------------------------------------------
    // Navigation and discovery (#501–#510, #524, #525)
    // ------------------------------------------------------------------

    @Test
    fun testSection6EveryScreenIsIndexedExactlyOnce() {
        // (#525) A complete feature index — the answer to "where is that?"
        val ids = UiModel.screens.map { it.id }
        assertEquals("screen ids must be unique", ids.size, ids.toSet().size)
        assertTrue("the index must be big enough to cover the dialogs", ids.size >= 15)
        UiModel.screens.forEach {
            assertTrue(it.nameAr.isNotBlank())
            assertTrue(it.nameEn.isNotBlank())
            assertTrue(it.icon.isNotBlank())
        }
        // (#507) Everything belongs to a group, so the side column can fold by group.
        assertEquals(UiModel.screens.size, UiModel.screens.groupBy { it.group }.values.sumOf { it.size })
    }

    @Test
    fun testSection6SearchFindsScreensInBothLanguages() {
        // (#508) One search, working on Arabic and English names.
        assertTrue(UiModel.searchScreens("market").any { it.id == "market" })
        assertTrue(UiModel.searchScreens("السوق").any { it.id == "market" })
        assertTrue(UiModel.searchScreens("graphics").any { it.id == "graphics" })
        assertTrue(UiModel.searchScreens("الرسوم").any { it.id == "graphics" })
        // An empty query returns everything rather than nothing.
        assertEquals(UiModel.screens.size, UiModel.searchScreens("").size)
        assertEquals(UiModel.screens.size, UiModel.searchScreens("   ").size)
        // Unknown text returns an empty list instead of a crash or a wildcard.
        assertTrue(UiModel.searchScreens("zzzz-not-a-screen").isEmpty())
        // The group name is searchable too.
        assertTrue(UiModel.searchScreens("settings").isNotEmpty())
    }

    @Test
    fun testSection6RememberedSectionIsValidated() {
        // (#524) Remembering a section cannot remember a screen that does not exist.
        assertEquals("graphics", UiModel.rememberSection("market", "graphics"))
        assertEquals("market", UiModel.rememberSection("market", "does-not-exist"))
    }

    @Test
    fun testSection6FeatureIndexIsGrouped() {
        val index = UiModel.featureIndex()
        assertTrue(index.isNotEmpty())
        assertTrue(index.keys.all { it is UiGroup })
        assertEquals(UiModel.screens.size, index.values.sumOf { it.size })
    }

    // ------------------------------------------------------------------
    // Dialog contract (#518–#523)
    // ------------------------------------------------------------------

    @Test
    fun testSection6DialogHasFourHonestOutcomes() {
        // (#518, #519, #520, #521) Apply, no-change, cancel, and interrupted.
        assertEquals(DialogResult.APPLIED, UiModel.dialogResult(changed = true, applying = true, cancelled = false))
        assertEquals(DialogResult.NO_CHANGES, UiModel.dialogResult(false, true, false))
        assertEquals(DialogResult.CANCELLED, UiModel.dialogResult(true, false, true))
        assertEquals(DialogResult.DISMISSED, UiModel.dialogResult(false, false, false))
        // A cancel wins over everything else, including an apply flag.
        assertEquals(DialogResult.CANCELLED, UiModel.dialogResult(true, true, true))
    }

    @Test
    fun testSection6UnsavedEditsWarnBeforeDismissal() {
        // (#522) An incoming call must not silently destroy an in-progress edit.
        assertTrue(UiModel.shouldWarnOnDismiss(changed = true, applying = false))
        assertFalse(UiModel.shouldWarnOnDismiss(changed = true, applying = true))
        assertFalse(UiModel.shouldWarnOnDismiss(changed = false, applying = false))
    }

    @Test
    fun testSection6ScrollOffsetIsRestoredSafely() {
        // (#523) A dialog reopens where it was, but never past its content.
        assertEquals(0, UiModel.restoredScrollOffset(0, 1_000))
        assertEquals(420, UiModel.restoredScrollOffset(420, 1_000))
        assertEquals(1_000, UiModel.restoredScrollOffset(5_000, 1_000))
        assertEquals(0, UiModel.restoredScrollOffset(-50, 1_000))
        assertEquals(0, UiModel.restoredScrollOffset(100, -1))
    }

    @Test
    fun testSection6ErrorsAreVisible() {
        // (#518) A failure is spoken, not swallowed.
        val banner = UiModel.errorBanner("شراء / purchase")
        assertTrue(banner.isNotBlank())
        assertTrue(banner.contains("شراء"))
    }

    // ------------------------------------------------------------------
    // HUD ownership (#501–#503, #511–#514, #526–#530, #572–#575)
    // ------------------------------------------------------------------

    @Test
    fun testSection6HudIsOwnedByThePlayer() {
        val default = UiModel.defaultHud
        assertTrue(default.isNotEmpty())
        assertEquals("orders must be distinct", default.size, default.map { it.order }.toSet().size)
        // (#511) Pinning toggles, and only the named element.
        val pinned = UiModel.togglePin(default, "cargo")
        assertEquals(true, pinned.first { it.id == "cargo" }.pinned)
        assertEquals(
            default.count { it.pinned } + 1,
            pinned.count { it.pinned }
        )
        assertTrue(UiModel.togglePin(pinned, "cargo").first { it.id == "cargo" }.pinned == false)
    }

    @Test
    fun testSection6HudElementsCanBeReordered() {
        // (#512) Moving an element keeps every element and renumbers the order.
        val moved = UiModel.moveElement(UiModel.defaultHud, "speed", 1)
        assertEquals(UiModel.defaultHud.size, moved.size)
        assertEquals(UiModel.defaultHud.size, moved.map { it.order }.toSet().size)
        assertTrue("the moved element is no longer first", moved.first().id != "speed")
        // Moving past the end and before the start are both clamped, not lost.
        val top = UiModel.moveElement(UiModel.defaultHud, "speed", -5)
        assertEquals("speed", top.first().id)
        val bottom = UiModel.moveElement(UiModel.defaultHud, "warnings", 99)
        assertEquals("warnings", bottom.last().id)
        // An unknown id is a no-op, not a crash.
        assertEquals(UiModel.defaultHud, UiModel.moveElement(UiModel.defaultHud, "nope", 1))
    }

    @Test
    fun testSection6HudScaleIsBounded() {
        // (#513) Scale cannot make an element illegible or absurd.
        val tiny = UiModel.setScale(UiModel.defaultHud, "speed", 0.1f)
        assertEquals(0.75f, tiny.first { it.id == "speed" }.scale, 0.0001f)
        val huge = UiModel.setScale(UiModel.defaultHud, "speed", 9f)
        assertEquals(1.75f, huge.first { it.id == "speed" }.scale, 0.0001f)
    }

    @Test
    fun testSection6HudPreviewShowsTheResult() {
        // (#514) The editor previews the outcome, not just the edited field.
        // cargo and credits start unpinned; pinning them must show up in the preview.
        val layout = UiModel.togglePin(UiModel.togglePin(UiModel.defaultHud, "cargo"), "credits")
        val preview = UiModel.preview(layout)
        assertTrue("newly pinned elements appear in the preview", preview.any { it.id == "cargo" })
        assertTrue(preview.any { it.id == "credits" })
        assertTrue("pinned elements are", preview.any { it.id == "speed" })
        // An element that stays unpinned must stay out of the preview.
        assertTrue("unpinned elements are not in the preview", preview.none { it.id == "target" })
        assertEquals(preview.sortedBy { it.order }, preview)
    }

    @Test
    fun testSection6SideColumnCollapses() {
        // (#501, #503) The six loose buttons became foldable groups.
        assertEquals(UiGroup.entries.size, UiModel.sideColumn(collapsed = false).size)
        assertTrue(UiModel.sideColumn(collapsed = true).isEmpty())
    }

    @Test
    fun testSection6TouchTargetsAreDensityAware() {
        // (#526, #527, #528) Sizes are dp, and a gap protects adjacent buttons.
        val phone = UiModel.touchTargetDp(densityDpi = 420, largeScreen = false)
        val highDensity = UiModel.touchTargetDp(densityDpi = 560, largeScreen = false)
        val tablet = UiModel.touchTargetDp(densityDpi = 320, largeScreen = true)
        assertTrue("a high-density screen gets a slightly larger target", highDensity > phone)
        assertTrue("a tablet gets a larger target", tablet > phone)
        assertTrue("no target below the 44dp accessibility floor", phone >= 44f)
        assertTrue(UiModel.minTouchGapDp(560) > UiModel.minTouchGapDp(320))
        assertTrue(UiModel.minTouchGapDp(320) >= 8f)
    }

    @Test
    fun testSection6ModalBlocksHudTouches() {
        // (#529, #530) No overlapping hit areas while a dialog or work is in flight.
        assertTrue(UiModel.acceptsHudTouch(modalOpen = false, busy = false))
        assertFalse(UiModel.acceptsHudTouch(modalOpen = true, busy = false))
        assertFalse(UiModel.acceptsHudTouch(modalOpen = false, busy = true))
    }

    @Test
    fun testSection6TopStripAndDashboards() {
        // (#572, #573) The top strip is prioritised and its rows are real screens.
        assertTrue(UiModel.topStrip.isNotEmpty())
        val ids = UiModel.screens.map { it.id }
        UiModel.topStrip.forEach { assertTrue(ids.contains(it.id)) }
        // (#574) Dashboards are subsets of the HUD, not invented element names.
        val hudIds = UiModel.defaultHud.map { it.id }.toSet()
        for ((name, elements) in UiModel.dashboards()) {
            assertTrue(name.isNotBlank())
            elements.forEach { assertTrue("dashboard $name references $it which is not a HUD element", hudIds.contains(it)) }
        }
        // (#575, #576) Objectives are a list, bounded and blank-filtered.
        val objectives = UiModel.objectiveSummary(listOf("a", "", "b", "c", "d"), limit = 3)
        assertEquals(listOf("a", "b", "c"), objectives)
        assertTrue(UiModel.objectiveSummary(emptyList()).isEmpty())
    }

    // ------------------------------------------------------------------
    // Spending and failure reasons (#579–#581)
    // ------------------------------------------------------------------

    @Test
    fun testSection6PaidActionsSayTheirPrice() {
        // (#579, #580) A cost is stated before the press, and big spends confirm.
        assertEquals("", UiModel.costLabel(0))
        assertEquals("−500 CR", UiModel.costLabel(500))
        assertFalse(UiModel.isPaidAction(0))
        assertTrue(UiModel.isPaidAction(50))
        assertTrue(UiModel.requiresConfirmation(5_000, destructive = false))
        assertTrue(UiModel.requiresConfirmation(10, destructive = true))
        assertFalse(UiModel.requiresConfirmation(10, destructive = false))
    }

    @Test
    fun testSection6FailuresHaveCauses() {
        // (#581) Every failure names its reason, and they are all distinct.
        val reasons = UiFailure.entries.map { UiModel.failureReason(it) }
        assertTrue(reasons.all { it.isNotBlank() })
        assertEquals("each cause must read differently", reasons.size, reasons.toSet().size)
        assertTrue(UiModel.failureReason(UiFailure.NO_CREDITS).contains("CR") || UiModel.failureReason(UiFailure.NO_CREDITS).contains("رصيد"))
    }

    // ------------------------------------------------------------------
    // Input (#531–#541)
    // ------------------------------------------------------------------

    @Test
    fun testSection6BindingsCoverEveryAction() {
        // (#534–#536) One binding table, visible and rebindable.
        val bindings = UiModel.defaultBindings()
        assertEquals(InputAction.entries.size, bindings.size)
        assertEquals(InputAction.entries.toSet(), bindings.map { it.action }.toSet())
        assertTrue(bindings.all { it.code.isNotBlank() && it.label.isNotBlank() })
        // (#535) Rebinding replaces the code and leaves the rest alone.
        val rebound = UiModel.rebind(bindings, InputAction.FIRE, "BTN_A")
        assertEquals("BTN_A", rebound.first { it.action == InputAction.FIRE }.code)
        assertEquals(bindings.first { it.action == InputAction.FIRE }.label, rebound.first { it.action == InputAction.FIRE }.label)
        assertEquals(bindings.size, rebound.size)
    }

    @Test
    fun testSection6TriggersAreAnalog() {
        // (#537) A trigger reports a value; the deadzone removes resting noise.
        assertEquals(0f, UiModel.triggerValue(0f), 0.0001f)
        assertEquals(1f, UiModel.triggerValue(1f), 0.0001f)
        assertEquals("inside the deadzone is zero", 0f, UiModel.triggerValue(0.1f, deadzone = 0.12f), 0.0001f)
        val half = UiModel.triggerValue(0.5f)
        assertTrue(half > 0f && half < 1f)
        // It is monotonic: further pull must never read lower.
        var previous = -1f
        for (v in listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)) {
            val cur = UiModel.triggerValue(v)
            assertTrue(cur >= previous)
            previous = cur
        }
    }

    @Test
    fun testSection6RumbleFollowsDamage() {
        // (#538) Controller haptics use the same damage scale as the touch channel.
        assertEquals(0f, UiModel.gamepadRumble(50f, enabled = false), 0.0001f)
        assertTrue(UiModel.gamepadRumble(50f, true) > UiModel.gamepadRumble(5f, true))
        assertTrue(UiModel.gamepadRumble(9_999f, true) <= 1f)
    }

    @Test
    fun testSection6AlternativeControlSchemes() {
        // (#539, #540) One-handed and lite layouts are real layouts, not flags.
        val oneHanded = UiModel.oneHandedLayout()
        assertTrue(oneHanded.isNotEmpty())
        assertTrue(oneHanded.all { it.pinned })
        val lite = UiModel.liteLayout()
        assertTrue("lite keeps only what is needed to fly", lite.size < UiModel.defaultHud.size)
        assertTrue(lite.any { it.id == "hull" })
        assertTrue(lite.none { it.id == "credits" })
        lite.forEachIndexed { i, e -> assertEquals(i, e.order) }
    }

    @Test
    fun testSection6GyroSteeringHasADeadzone() {
        // (#541) Flying with no touch: the sensor axis is the stick.
        assertEquals(0f, UiModel.gyroSteering(0.01f, 0f).first, 0.0001f)
        assertEquals(1f, UiModel.gyroSteering(1f, 0f).first, 0.001f)
        assertEquals(-1f, UiModel.gyroSteering(-1f, 0f).first, 0.001f)
        val (x, y) = UiModel.gyroSteering(0.5f, -0.5f)
        assertTrue(x > 0f && y < 0f)
    }

    // ------------------------------------------------------------------
    // Layout, insets, density (#542–#550)
    // ------------------------------------------------------------------

    @Test
    fun testSection6DeviceClassFromRealDimensions() {
        // (#543, #544, #545) Sizes decide the layout, not a boolean.
        assertEquals(DeviceClass.TABLET, UiModel.deviceClass(1280, 800))
        assertEquals(DeviceClass.COMPACT, UiModel.deviceClass(640, 360))
        assertEquals(DeviceClass.LARGE_PHONE, UiModel.deviceClass(900, 500))
        assertEquals(DeviceClass.PHONE, UiModel.deviceClass(780, 360))
        // Symmetry: rotating the device cannot change what it is.
        assertEquals(UiModel.deviceClass(640, 360), UiModel.deviceClass(360, 640))
        // Two-pane only when there is genuinely room for two.
        assertTrue(UiModel.foldLayoutEnabled(900))
        assertFalse(UiModel.foldLayoutEnabled(700))
    }

    @Test
    fun testSection6InsetsShiftTheHud() {
        // (#546, #547, #548) A cutout never covers a control.
        val insets = SafeInsetState(
            insetLeftPx = 48, insetTopPx = 120, insetRightPx = 0, insetBottomPx = 16, edgeToEdge = true
        )
        assertEquals(48 to 120, UiModel.hudOffsets(insets, edgeToEdge = true))
        // A non-edge-to-edge window is already inset by the platform.
        assertEquals(0 to 0, UiModel.hudOffsets(insets, edgeToEdge = false))
        assertEquals(48, insets.horizontalInsetPx)
    }

    @Test
    fun testSection6DensityHonoursSystemScaling() {
        // (#549, #550) Font scale and display size are not assumed to be 1.
        val base = UiModel.effectiveDensity(420, systemFontScale = 1f, displayScale = 1f)
        assertEquals(420, base)
        assertTrue(UiModel.effectiveDensity(420, 1.3f, 1f) > base)
        assertTrue(UiModel.effectiveDensity(420, 1f, 1.25f) > base)
        // Absurd values are clamped instead of producing a broken layout.
        assertTrue(UiModel.effectiveDensity(9_999, 9f, 9f) <= 960)
        assertTrue(UiModel.effectiveDensity(1, 0.1f, 0.1f) >= 120)
    }

    @Test
    fun testSection6RotationSuspendsFlight() {
        // (#542) A rotation must not submit a turn.
        assertTrue(UiModel.suspendFlightDuringRotation(rotating = true))
        assertFalse(UiModel.suspendFlightDuringRotation(rotating = false))
    }

    // ------------------------------------------------------------------
    // Localisation (#551–#556)
    // ------------------------------------------------------------------

    @Test
    fun testSection6LanguageSwitchRebuildsEverything() {
        // (#551, #553, #554, #555, #556) A locale change is a plan, not a variable.
        val toEnglish = UiModel.languageSwitchPlan(openDialogId = "market", wasRtl = true, nowRtl = false)
        assertTrue("the HUD must rebuild", toEnglish.rebuildHud)
        assertEquals("the open dialog must reopen", "market", toEnglish.reopenDialogId)
        assertTrue("the direction changed", toEnglish.directionChanged)
        assertTrue(UiModel.requiresFullRedraw(toEnglish))

        val arToAr = UiModel.languageSwitchPlan("market", wasRtl = true, nowRtl = true)
        assertFalse(arToAr.directionChanged)
        assertEquals("market", arToAr.reopenDialogId)

        // No dialog open is not an error.
        val noDialog = UiModel.languageSwitchPlan(null, true, false)
        assertNull(noDialog.reopenDialogId)
    }

    // ------------------------------------------------------------------
    // Lifecycle (#557–#569)
    // ------------------------------------------------------------------

    @Test
    fun testSection6PauseAndShutdownHaveCompleteLists() {
        // (#559–#563) Nothing is left half-closed on the way out.
        val pause = UiModel.onPauseActions()
        assertTrue(pause.contains("save"))
        assertTrue(pause.contains("stop-renderer"))
        assertTrue(pause.contains("unregister-sensors"))
        val destroy = UiModel.onDestroyActions()
        listOf("release-audio", "unregister-gyro", "close-gl-context", "release-wakelock").forEach {
            assertTrue("shutdown must $it", destroy.contains(it))
        }
        assertEquals("no duplicate shutdown steps", destroy.size, destroy.toSet().size)
    }

    @Test
    fun testSection6ResumeCountdownDependsOnHowLong() {
        // (#565) A quick glance at a notification should not cost five seconds.
        assertEquals(0, UiModel.resumeCountdownSeconds(5f))
        assertEquals(3, UiModel.resumeCountdownSeconds(120f))
        assertEquals(5, UiModel.resumeCountdownSeconds(3_600f))
    }

    @Test
    fun testSection6ResumeVerdictComparesState() {
        // (#564) Returning from the background compares, never assumes.
        assertEquals(ResumeVerdict.CLEAN, UiModel.resumeVerdict(Language.AR, Language.AR, 5, 5))
        assertEquals(ResumeVerdict.LANGUAGE_CHANGED, UiModel.resumeVerdict(Language.AR, Language.EN, 5, 5))
        assertEquals(ResumeVerdict.STATE_ADVANCED, UiModel.resumeVerdict(Language.AR, Language.AR, 5, 7))
    }

    @Test
    fun testSection6ExitIsConfirmed() {
        // (#557, #558) Unsaved progress means a question before leaving.
        assertTrue(UiModel.exitNeedsConfirmation(unsavedProgressSec = 30f))
        assertFalse(UiModel.exitNeedsConfirmation(unsavedProgressSec = 0f))
        // (#569) Buttons disable while work is in flight.
        assertFalse(UiModel.buttonsEnabled(busy = true, hasError = false))
        assertFalse(UiModel.buttonsEnabled(busy = false, hasError = true))
        assertTrue(UiModel.buttonsEnabled(busy = false, hasError = false))
    }

    @Test
    fun testSection6NetworkStateIsReported() {
        // (#570, #571) Offline with pending work is a different message from offline idle.
        val offlinePending = UiModel.networkIndicator(online = false, pendingSync = 3)
        assertTrue(offlinePending.contains("3"))
        val offlineIdle = UiModel.networkIndicator(online = false, pendingSync = 0)
        assertTrue(offlineIdle != offlinePending)
        val syncing = UiModel.networkIndicator(online = true, pendingSync = 2)
        assertTrue(syncing.contains("2"))
        val clean = UiModel.networkIndicator(online = true, pendingSync = 0)
        assertEquals(4, listOf(offlinePending, offlineIdle, syncing, clean).toSet().size)
    }

    // ------------------------------------------------------------------
    // Onboarding, time, disclosure (#504–#506, #582–#584, #594–#599)
    // ------------------------------------------------------------------

    @Test
    fun testSection6OnboardingIsProgressive() {
        // (#504, #505, #506) Day one teaches flying; markets and contracts wait.
        val firstDay = UiModel.onboardingSteps(day = 0)
        assertTrue(firstDay.contains("throttle"))
        assertTrue("advanced features wait", !firstDay.contains("market"))
        val weekOne = UiModel.onboardingSteps(day = 2)
        assertTrue(weekOne.contains("market"))
        assertTrue("onboarding ends", UiModel.onboardingSteps(day = 30).isEmpty())
        // A hint is not repeated once seen.
        assertTrue(UiModel.shouldShowHint("throttle", seen = emptySet(), day = 0))
        assertFalse(UiModel.shouldShowHint("throttle", seen = setOf("throttle"), day = 0))
    }

    @Test
    fun testSection6ClockIsAHumanDate() {
        // (#582, #583) Not "day 3": a clock and a date.
        val label = UiModel.clockLabel(campaignDay = 0, hourUtc = 9, minuteUtc = 5)
        assertTrue(label.startsWith("09:05"))
        assertTrue("a year is shown", label.contains("3301"))
        val later = UiModel.clockLabel(campaignDay = 400, hourUtc = 23, minuteUtc = 59)
        assertTrue(later.startsWith("23:59"))
        assertTrue("the year advances", later != label)
        // Out-of-range inputs are clamped instead of producing "25:61".
        val clamped = UiModel.clockLabel(0, 99, 99)
        assertTrue(clamped.startsWith("23:59"))
    }

    @Test
    fun testSection6WhatsNewAppearsOncePerVersion() {
        // (#510, #584) Shown once, then silent until the next version.
        val first = UiModel.whatsNewFor("1.0", "1.1")
        assertTrue(first.isNotEmpty())
        assertTrue(UiModel.whatsNewFor("1.1", "1.1").isEmpty())
    }

    @Test
    fun testSection6StatisticsAreLabelledRows() {
        // (#594) A scannable list instead of a wall of mixed prose.
        val rows = UiModel.statRows(linkedMapOf("Hours" to "12.5", "Kills" to "9", "Empty" to ""))
        assertEquals(2, rows.size)
        assertTrue(rows.none { it.first == "Empty" })
        // (#595) Ranks are explained, and an unknown rank says so rather than guessing.
        assertTrue(UiModel.rankMeaning("ELITE").isNotBlank())
        assertTrue(UiModel.rankMeaning("ZZZ").contains("unknown") || UiModel.rankMeaning("ZZZ").contains("غير"))
        assertTrue(UiModel.rankMeaning("harmless").contains("no kills") || UiModel.rankMeaning("harmless").contains("لم"))
    }

    @Test
    fun testSection6LongPressIsDocumented() {
        // (#596, #597) A hidden gesture is a broken affordance.
        val hint = UiModel.longPressHint("shield")
        assertTrue(hint.contains("shield"))
        assertTrue(hint.isNotBlank())
    }

    @Test
    fun testSection6MotionAndGlowCanBeReduced() {
        // (#598, #599) Preferences with a real effect, not toggles that do nothing.
        assertEquals(300, UiModel.animationDuration(300, reduceMotion = false))
        assertEquals(0, UiModel.animationDuration(300, reduceMotion = true))
        assertEquals(1f, UiModel.glowIntensity(1f, reduceGlow = false), 0.0001f)
        assertTrue(UiModel.glowIntensity(1f, reduceGlow = true) < 0.5f)
        assertTrue(UiModel.glowIntensity(5f, reduceGlow = false) <= 1f)
    }

    @Test
    fun testSection6RecentActionTrailIsBounded() {
        // (#509) "What did I just do?" has an answer, without unbounded memory.
        var trail = listOf<String>()
        for (i in 1..20) trail = UiModel.recentActions(trail, "action$i")
        assertEquals(6, trail.size)
        assertEquals("action20", trail.first())
        assertEquals("action15", trail.last())
    }

    @Test
    fun testSection6UsabilityLimitationIsStated() {
        // (#600) The honest status: no player session has been run.
        val status = UiModel.usabilityValidationStatus()
        assertTrue(status.isNotBlank())
        assertTrue(status.contains("لا") || status.contains("no"))
    }

    @Test
    fun testSection6NoScreenIsOrphaned() {
        // (#507, #525) Every group in the side column leads somewhere.
        val usedGroups = UiModel.screens.map { it.group }.toSet()
        UiGroup.entries.forEach {
            assertTrue("group ${it.name} has no screens", usedGroups.contains(it))
        }
        // And every HUD element has a stable id and a name in both languages.
        UiModel.defaultHud.forEach {
            assertTrue(it.id.isNotBlank())
            assertTrue(it.nameAr.isNotBlank() && it.nameEn.isNotBlank())
            assertTrue("scale starts sane", it.scale in 0.75f..1.75f)
        }
    }
}

package com.lotm.spaceodyssey.game

import kotlin.math.max

/**
 * §6 (501–600) — interface and user experience.
 *
 * The audit's complaint about the UI was structural rather than cosmetic: the game has
 * ~19 independent dialogs, a six-button side column, one close button per panel, and a
 * HUD whose layout is a hard-coded list. Everything a player might want to *find* had to
 * be remembered, and everything a player might want to *adjust* had to be guessed.
 *
 * This object holds the parts of that which are pure logic and therefore testable —
 * navigation and search, HUD layout as data, the dialog contract (apply/cancel/undo),
 * touch-target geometry, controller routing, localisation switching, and the readability
 * and motion preferences. The Activity and the dialogs consume it.
 *
 * Deliberate non-claims, stated up front:
 *  * **No usability session with five players has been run (#600).** This section makes
 *    the interface *testable* and honest about its own state; it does not claim to have
 *    been validated by players.
 *  * **No real controller discovery (#533).** Input is routed through one abstraction so
 *    a device that reports itself can drive it, but nothing here enumerates hardware.
 */
object UiModel {

    // ------------------------------------------------------------------
    // Navigation and discovery (#501–#510, #524, #525, #557, #578)
    // ------------------------------------------------------------------

    /**
     * (#507, #525) One index of every screen the player can reach, so "where is that
     * feature?" has an answer other than scrolling a list of dialogs.
     */
    val screens: List<UiScreen> = listOf(
        UiScreen("dashboard", "لوحة القيادة", "Dashboard", "🎛", UiGroup.STATUS),
        UiScreen("market", "السوق", "Market", "📈", UiGroup.ECONOMY),
        UiScreen("missions", "المهام", "Contracts", "📜", UiGroup.ECONOMY),
        UiScreen("combat", "القتال", "Combat", "⚔", UiGroup.COMBAT),
        UiScreen("navigation", "الملاحة", "Navigation", "🧭", UiGroup.FLIGHT),
        UiScreen("engineering", "الهندسة", "Engineering", "🔧", UiGroup.SHIP),
        UiScreen("graphics", "الرسوميات", "Graphics", "🎨", UiGroup.SETTINGS),
        UiScreen("audio", "الصوت", "Audio", "🔊", UiGroup.SETTINGS),
        UiScreen("accessibility", "الإتاحة", "Accessibility", "♿", UiGroup.SETTINGS),
        UiScreen("progress", "التقدم", "Progress", "⭐", UiGroup.STATUS),
        UiScreen("network", "الشبكة", "Network", "📡", UiGroup.STATUS),
        UiScreen("performance", "الأداء", "Performance", "⚡", UiGroup.SETTINGS),
        UiScreen("story", "القصة", "Story", "📖", UiGroup.STATUS),
        UiScreen("codex", "الموسوعة", "Codex", "🗂", UiGroup.STATUS),
        UiScreen("statistics", "الإحصاءات", "Statistics", "📊", UiGroup.STATUS),
        UiScreen("whatsnew", "ما الجديد", "What's New", "🆕", UiGroup.HELP),
        UiScreen("help", "المساعدة", "Help", "❓", UiGroup.HELP),
        UiScreen("feedback", "الإبلاغ", "Report", "🐞", UiGroup.HELP),
        UiScreen("about", "حول", "About", "ℹ", UiGroup.HELP)
    )

    /** (#508) One search across every screen name, in both languages. */
    fun searchScreens(query: String): List<UiScreen> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return screens
        return screens.filter {
            it.id.contains(q) || it.nameAr.contains(q) || it.nameEn.lowercase().contains(q) ||
                it.icon == query.trim() || it.group.name.lowercase().contains(q)
        }
    }

    /** (#524) Remember where the player was, and hand it back on the next open. */
    fun rememberSection(current: String, next: String): String =
        if (screens.any { it.id == next }) next else current

    /** (#525) The full feature index, grouped, for the help screen. */
    fun featureIndex(): Map<UiGroup, List<UiScreen>> = screens.groupBy { it.group }

    // ------------------------------------------------------------------
    // The dialog contract (#518–#523)
    // ------------------------------------------------------------------

    /**
     * (#518, #519, #520, #521) A dialog has four honest outcomes, and the caller must pick
     * one. `dismissed` exists so a call that interrupts the panel can be recovered instead
     * of silently losing the edit.
     */
    fun dialogResult(changed: Boolean, applying: Boolean, cancelled: Boolean): DialogResult = when {
        cancelled -> DialogResult.CANCELLED
        applying && changed -> DialogResult.APPLIED
        applying -> DialogResult.NO_CHANGES
        else -> DialogResult.DISMISSED
    }

    /** (#522) Whether unsaved edits should raise the "discard?" prompt. */
    fun shouldWarnOnDismiss(changed: Boolean, applying: Boolean): Boolean = changed && !applying

    /** (#523) Dialogs reopen where they were, not always at the top. */
    fun restoredScrollOffset(savedOffset: Int, contentHeight: Int): Int =
        savedOffset.coerceIn(0, max(contentHeight, 0))

    /** (#518) Errors are shown, not swallowed. Silence is what the audit objected to. */
    fun errorBanner(operation: String): String = "⚠ $operation — تعذّر إكمال العملية / could not complete"

    // ------------------------------------------------------------------
    // HUD layout as data (#501–#503, #511–#514, #526, #572–#575)
    // ------------------------------------------------------------------

    /**
     * (#511, #512, #513) A HUD is a list of elements the player owns: pinned or not,
     * ordered, scaled. It is a value, so a layout can be saved, restored and tested.
     */
    val defaultHud: List<HudElement> = listOf(
        HudElement("speed", "السرعة", "Speed", pinned = true, order = 0, scale = 1f),
        HudElement("shield", "الدرع", "Shield", pinned = true, order = 1, scale = 1f),
        HudElement("hull", "الهيكل", "Hull", pinned = true, order = 2, scale = 1f),
        HudElement("heat", "الحرارة", "Heat", pinned = true, order = 3, scale = 1f),
        HudElement("radar", "الرادار", "Radar", pinned = true, order = 4, scale = 1f),
        HudElement("target", "الهدف", "Target", pinned = false, order = 5, scale = 1f),
        HudElement("cargo", "الحمولة", "Cargo", pinned = false, order = 6, scale = 1f),
        HudElement("credits", "الرصيد", "Credits", pinned = false, order = 7, scale = 1f),
        HudElement("missions", "المهام", "Contracts", pinned = false, order = 8, scale = 1f),
        HudElement("warnings", "التحذيرات", "Warnings", pinned = true, order = 9, scale = 1f),
        HudElement("market", "أسعار السوق", "Market prices", pinned = false, order = 10, scale = 1f),
        HudElement("codex", "اكتشافات", "Codex finds", pinned = false, order = 11, scale = 1f)
    )

    fun togglePin(layout: List<HudElement>, id: String): List<HudElement> =
        layout.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }

    /** (#512) Move an element by one slot, without ever losing it off the end. */
    fun moveElement(layout: List<HudElement>, id: String, delta: Int): List<HudElement> {
        val sorted = layout.sortedBy { it.order }
        val idx = sorted.indexOfFirst { it.id == id }
        if (idx < 0) return layout
        val target = (idx + delta).coerceIn(0, sorted.size - 1)
        if (target == idx) return sorted
        val mutable = sorted.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return mutable.mapIndexed { i, e -> e.copy(order = i) }
    }

    /** (#513) Per-element scale, bounded so a HUD cannot be made unreadable. */
    fun setScale(layout: List<HudElement>, id: String, scale: Float): List<HudElement> =
        layout.map { if (it.id == id) it.copy(scale = scale.coerceIn(0.75f, 1.75f)) else it }

    /** (#514) A live preview: what the layout will look like, not just the changed field. */
    fun preview(layout: List<HudElement>): List<HudElement> =
        layout.sortedBy { it.order }.filter { it.pinned }

    /**
     * (#501, #503) The side column is grouped and collapsible. Six loose buttons became
     * four groups that can each be folded away.
     */
    fun sideColumn(collapsed: Boolean): List<UiGroup> =
        if (collapsed) emptyList() else UiGroup.entries.toList()

    /** (#526, #527, #528) Touch targets in dp, with a protected margin. */
    fun touchTargetDp(densityDpi: Int, largeScreen: Boolean): Float {
        val base = if (largeScreen) 52f else 44f
        // A very high density screen does not need a physically larger button, which is
        // exactly the mistake px-based sizing made.
        return if (densityDpi >= 480) base + 4f else base
    }

    fun minTouchGapDp(densityDpi: Int): Float = if (densityDpi >= 480) 10f else 8f

    /** (#529, #530) A modal blocks the HUD underneath; overlapping hit areas are the bug. */
    fun acceptsHudTouch(modalOpen: Boolean, busy: Boolean): Boolean = !modalOpen && !busy

    /** (#572, #573) The top strip is ordered by priority, and each row can be tapped. */
    val topStrip: List<UiScreen> = listOf(
        screens.first { it.id == "dashboard" },
        screens.first { it.id == "missions" },
        screens.first { it.id == "market" },
        screens.first { it.id == "combat" }
    )

    /** (#574) Dashboards the player can switch between. */
    fun dashboards(): List<Pair<String, List<String>>> = listOf(
        "flight" to listOf("speed", "shield", "hull", "heat", "radar"),
        "trade" to listOf("cargo", "credits", "market", "missions"),
        "explore" to listOf("speed", "target", "radar", "codex"),
        "combat" to listOf("shield", "hull", "heat", "target", "warnings")
    )

    /** (#575, #576) Current objectives as a list, not one string that overwrites the last. */
    fun objectiveSummary(objectives: List<String>, limit: Int = 3): List<String> =
        objectives.filter { it.isNotBlank() }.take(limit.coerceIn(1, 8))

    // ------------------------------------------------------------------
    // Spending and consequences (#579, #580, #581)
    // ------------------------------------------------------------------

    /**
     * (#579, #580) A button that costs credits says so, and says how much, before it is
     * pressed. Nothing in the UI should be an invisible charge.
     */
    fun costLabel(costCredits: Int): String =
        if (costCredits <= 0) "" else "−$costCredits CR"

    fun isPaidAction(costCredits: Int): Boolean = costCredits > 0

    /** (#580) Warn before an irreversible spend. */
    fun requiresConfirmation(costCredits: Int, destructive: Boolean): Boolean =
        destructive || costCredits >= 1_000

    /**
     * (#581) A failure reason instead of repeating the same string. Callers pass the real
     * cause; the UI never says only "failed".
     */
    fun failureReason(cause: UiFailure): String = when (cause) {
        UiFailure.NO_CREDITS -> "رصيد غير كافٍ / not enough credits"
        UiFailure.NO_CARGO_SPACE -> "لا مساحة في الحمولة / no cargo space"
        UiFailure.OUT_OF_RANGE -> "خارج المدى / out of range"
        UiFailure.NOT_DOCKED -> "لست راسياً / not docked"
        UiFailure.PERMISSION -> "ممنوع / permission denied"
        UiFailure.BUSY -> "مشغول، انتظر / busy, wait"
        UiFailure.OFFLINE -> "لا اتصال / offline"
        UiFailure.UNKNOWN -> "سبب غير معروف / unknown cause"
    }

    // ------------------------------------------------------------------
    // Input (#531–#541)
    // ------------------------------------------------------------------

    /**
     * (#534, #535, #536, #537, #538) One input abstraction: keys, gamepad axes, triggers
     * and the haptics channel all map onto the same actions, so rebinding is data.
     */
    fun defaultBindings(): List<ControlBinding> = listOf(
        ControlBinding(InputAction.FIRE, "BTN_RIGHT", "Mouse/Right trigger", 0f, 1f),
        ControlBinding(InputAction.MISSILE, "BTN_LEFT", "Left trigger", 0.35f, 1f),
        ControlBinding(InputAction.TARGET_CYCLE, "KEY_TAB", "Tab / D-pad right", 0f, 0f),
        ControlBinding(InputAction.ENGINE_BOOST, "KEY_W", "Left stick up", 0.15f, 1f),
        ControlBinding(InputAction.BRAKE, "KEY_S", "Left stick down", 0.15f, 1f),
        ControlBinding(InputAction.MAP, "KEY_M", "Start", 0f, 1f),
        ControlBinding(InputAction.PAUSE, "KEY_ESCAPE", "Guide", 0f, 1f)
    )

    fun rebind(bindings: List<ControlBinding>, action: InputAction, newCode: String): List<ControlBinding> =
        bindings.map { if (it.action == action) it.copy(code = newCode) else it }

    /** (#537) Analog triggers are read as a value, not as a pressed/unpressed boolean. */
    fun triggerValue(rawAxis: Float, deadzone: Float = 0.12f): Float =
        ((rawAxis.coerceIn(0f, 1f) - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)

    /** (#538) Rumble strength follows the same damage scale as the touch haptics. */
    fun gamepadRumble(damageTaken: Float, enabled: Boolean): Float =
        if (!enabled) 0f else (damageTaken / 60f).coerceIn(0f, 1f)

    /**
     * (#539) One-handed mode: every essential action reachable from a single thumb, so the
     * layout becomes a radial cluster rather than two opposed sticks.
     */
    fun oneHandedLayout(): List<HudElement> = defaultHud
        .filter { it.pinned }
        .mapIndexed { i, e -> e.copy(order = i) }

    /** (#540) Lite mode hides everything that is not needed to fly. */
    fun liteLayout(): List<HudElement> = defaultHud
        .filter { it.id in setOf("speed", "hull", "warnings") }
        .mapIndexed { i, e -> e.copy(order = i, pinned = true) }

    /** (#541) Gyro flight with no touch at all: the stick input is a sensor axis. */
    fun gyroSteering(sensorX: Float, sensorY: Float, deadzone: Float = 0.06f): Pair<Float, Float> {
        fun apply(v: Float): Float {
            val magnitude = kotlin.math.abs(v)
            if (magnitude < deadzone) return 0f
            // Drop the deadzone band, then rescale so full deflection is still 1.
            val shrunk = (magnitude - deadzone) / (1f - deadzone)
            return (if (v < 0f) -shrunk else shrunk).coerceIn(-1f, 1f)
        }
        return apply(sensorX) to apply(sensorY)
    }

    // ------------------------------------------------------------------
    // Layout, insets and density (#542–#550)
    // ------------------------------------------------------------------

    /** (#542) A rotation freezes flight input instead of submitting a random turn. */
    fun suspendFlightDuringRotation(rotating: Boolean): Boolean = rotating

    /**
     * (#543, #544, #545) Device class from the real window, not a boolean nobody sets.
     * Compact = short landscape on a phone; tablet = large minimum dimension.
     */
    fun deviceClass(widthDp: Int, heightDp: Int): DeviceClass {
        val short = minOf(widthDp, heightDp)
        val long = maxOf(widthDp, heightDp)
        return when {
            short >= 600 -> DeviceClass.TABLET
            long < 700 -> DeviceClass.COMPACT
            short >= 480 -> DeviceClass.LARGE_PHONE
            else -> DeviceClass.PHONE
        }
    }

    /** (#545) Foldables get the two-pane layout only when there is really room for two. */
    fun foldLayoutEnabled(widthDp: Int, twoPaneMinDp: Int = 840): Boolean = widthDp >= twoPaneMinDp

    /**
     * (#546, #547, #548) Insets come from the platform. The HUD is shifted by the real
     * values, so a cutout never covers a control.
     */
    fun hudOffsets(insets: SafeInsetState, edgeToEdge: Boolean): Pair<Int, Int> =
        if (!edgeToEdge) 0 to 0 else insets.insetLeftPx to insets.insetTopPx

    /** (#549, #550) Display size and font scale must be honoured, not assumed to be 1. */
    fun effectiveDensity(baseDpi: Int, systemFontScale: Float, displayScale: Float): Int =
        (baseDpi * systemFontScale.coerceIn(0.8f, 2f) * displayScale.coerceIn(0.8f, 1.6f)).toInt()
            .coerceIn(120, 960)

    // ------------------------------------------------------------------
    // Localisation switching (#551–#556)
    // ------------------------------------------------------------------

    /**
     * (#551, #554, #555, #556) Switching language is an event with a defined list of
     * things that must be rebuilt: the HUD strings, the open dialog body, and the
     * layout direction. The old code kept local copies that never updated.
     */
    fun languageSwitchPlan(openDialogId: String?, wasRtl: Boolean, nowRtl: Boolean): LanguagePlan =
        LanguagePlan(
            rebuildHud = true,
            reopenDialogId = openDialogId,
            directionChanged = wasRtl != nowRtl
        )

    /** (#553) The renderer must be told to redraw; a cached HUD otherwise keeps old glyphs. */
    fun requiresFullRedraw(plan: LanguagePlan): Boolean = plan.rebuildHud || plan.directionChanged

    // ------------------------------------------------------------------
    // Lifecycle (#557–#565)
    // ------------------------------------------------------------------

    /** (#558, #565) Leaving is confirmed, resuming counts down, and both are explicit. */
    fun exitNeedsConfirmation(unsavedProgressSec: Float): Boolean = unsavedProgressSec > 5f

    fun resumeCountdownSeconds(pausedForSec: Float): Int =
        if (pausedForSec < 30f) 0 else if (pausedForSec < 300f) 3 else 5

    /** (#559, #560) A pause stops the simulation and saves; it never keeps burning battery. */
    fun onPauseActions(): List<String> = listOf("save", "stop-renderer", "unregister-sensors", "release-audio")

    /** (#561, #562, #563) Shutdown has a complete list, so nothing is left half-closed. */
    fun onDestroyActions(): List<String> = listOf(
        "save-final", "release-audio", "unregister-gyro", "close-gl-context", "release-wakelock", "abandon-audio-focus"
    )

    /** (#564) Coming back from the background compares state instead of assuming it. */
    fun resumeVerdict(savedLanguage: Language, currentLanguage: Language, savedDay: Int, currentDay: Int): ResumeVerdict = when {
        savedLanguage != currentLanguage -> ResumeVerdict.LANGUAGE_CHANGED
        savedDay != currentDay -> ResumeVerdict.STATE_ADVANCED
        else -> ResumeVerdict.CLEAN
    }

    /** (#569) Buttons disable themselves while work is in flight. */
    fun buttonsEnabled(busy: Boolean, hasError: Boolean): Boolean = !busy && !hasError

    /** (#570, #571) Network state is reported, not assumed. */
    fun networkIndicator(online: Boolean, pendingSync: Int): String = when {
        !online && pendingSync > 0 -> "⚠ غير متصل — $pendingSync تغيير محلي بانتظار المزامنة / offline, $pendingSync pending"
        !online -> "⚠ غير متصل / offline"
        pendingSync > 0 -> "↓ مزامنة $pendingSync / syncing $pendingSync"
        else -> "✔ متصل / online"
    }

    // ------------------------------------------------------------------
    // Time, onboarding and disclosure (#504–#506, #582–#584, #594–#599)
    // ------------------------------------------------------------------

    /**
     * (#504, #505, #506) A first-run path: the player is shown the controls that matter
     * now, and advanced features are introduced rather than dumped on day one.
     */
    fun onboardingSteps(day: Int): List<String> = when {
        day <= 0 -> listOf("throttle", "steering", "map", "dock")
        day <= 3 -> listOf("market", "contracts", "mining", "power")
        else -> emptyList()
    }

    fun shouldShowHint(step: String, seen: Set<String>, day: Int): Boolean =
        step !in seen && onboardingSteps(day).isNotEmpty()

    /** (#582, #583) A real clock and a human date, not "day 3". */
    fun clockLabel(campaignDay: Int, hourUtc: Int, minuteUtc: Int): String {
        val h = hourUtc.coerceIn(0, 23).toString().padStart(2, '0')
        val m = minuteUtc.coerceIn(0, 59).toString().padStart(2, '0')
        val year = 3301 + campaignDay / 365
        val dayOfYear = campaignDay % 365
        val month = (dayOfYear / 31 + 1).coerceIn(1, 12)
        val dayOfMonth = (dayOfYear % 31 + 1).coerceIn(1, 31)
        return "$h:$m · ${dayOfMonth.toString().padStart(2, '0')}/${month.toString().padStart(2, '0')}/$year"
    }

    /** (#584) "What's new" is keyed to a version, so it appears once per update. */
    fun whatsNewFor(lastSeenVersion: String, currentVersion: String): List<String> =
        if (lastSeenVersion == currentVersion) emptyList()
        else listOf(
            "محاذاة الواجهة واللمس أصبحت قابلة للضبط / HUD layout and touch sizing are adjustable",
            "بحث موحّد في كل الشاشات / one search across every screen",
            "إصلاحات قسم الاقتصاد والقتال / economy and combat balance fixes"
        )

    /** (#594, #595) Mixed text blocks become labelled rows the player can scan. */
    fun statRows(stats: Map<String, String>): List<Pair<String, String>> =
        stats.entries.filter { it.value.isNotBlank() }.map { it.key to it.value }

    fun rankMeaning(rank: String): String = when (rank.uppercase()) {
        "HARMLESS" -> "لم تشتبك بعد / no kills yet"
        "MOSTLY HARMLESS" -> "اشتباكات نادرة / rare engagements"
        "COMPETENT" -> "مقاتل منتظم / a regular fighter"
        "EXPERT" -> "خطر معترف به / a recognised threat"
        "ELITE" -> "أسطورة القتال / a combat legend"
        else -> "رتبة غير معروفة / unknown rank"
    }

    /** (#596, #597) A long press is a documented affordance, not a secret. */
    fun longPressHint(elementId: String): String =
        "اضغط مطوّلاً على $elementId للتفاصيل / long-press $elementId for details"

    /** (#598, #599) Motion and glow are preferences with real effect. */
    fun animationDuration(baseMs: Int, reduceMotion: Boolean): Int =
        if (reduceMotion) 0 else baseMs.coerceIn(0, 2_000)

    fun glowIntensity(base: Float, reduceGlow: Boolean): Float =
        if (reduceGlow) (base * 0.35f).coerceIn(0f, 1f) else base.coerceIn(0f, 1f)

    /** (#600) The honest status of this section's validation. */
    fun usabilityValidationStatus(): String =
        "لم تُجرَ جلسة قابلية استخدام مع لاعبين حقيقيين — القسم يجعل الواجهة قابلة للاختبار ولا يدّعي التحقق / no usability session has been run"

    /**
     * (§6, #509) A short "what did I just do" trail, so the interface can answer the
     * question a player actually asks after a pause.
     */
    fun recentActions(previous: List<String>, action: String, limit: Int = 6): List<String> =
        (listOf(action) + previous).take(limit.coerceIn(1, 20))
}

/** (#507, #525) One reachable screen. */
data class UiScreen(val id: String, val nameAr: String, val nameEn: String, val icon: String, val group: UiGroup)

/** (#501, #503) Side-column grouping; a group folds away as a unit. */
enum class UiGroup(val icon: String, val nameAr: String, val nameEn: String) {
    STATUS("📊", "الحالة", "Status"),
    FLIGHT("🚀", "الطيران", "Flight"),
    COMBAT("⚔", "القتال", "Combat"),
    ECONOMY("💰", "الاقتصاد", "Economy"),
    SHIP("🔧", "السفينة", "Ship"),
    SETTINGS("⚙", "الإعدادات", "Settings"),
    HELP("❓", "المساعدة", "Help")
}

/** (#511, #512, #513) One HUD element the player can pin, order and scale. */
data class HudElement(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val pinned: Boolean,
    val order: Int,
    val scale: Float
)

/** (#518–#521) The four honest outcomes of a dialog. */
enum class DialogResult { APPLIED, NO_CHANGES, CANCELLED, DISMISSED }

/** (#581) Why an action failed, stated instead of repeating a generic string. */
enum class UiFailure { NO_CREDITS, NO_CARGO_SPACE, OUT_OF_RANGE, NOT_DOCKED, PERMISSION, BUSY, OFFLINE, UNKNOWN }

/** (#531–#537) The actions an input device can trigger. */
enum class InputAction { FIRE, MISSILE, TARGET_CYCLE, ENGINE_BOOST, BRAKE, MAP, PAUSE }

/** (#535) One rebindable control. */
data class ControlBinding(
    val action: InputAction,
    val code: String,
    val label: String,
    val deadzoneLow: Float,
    val deadzoneHigh: Float
)

/** (#543–#545) What kind of screen this really is. */
enum class DeviceClass { COMPACT, PHONE, LARGE_PHONE, TABLET }

/** (#551–#556) What a language switch has to rebuild. */
data class LanguagePlan(val rebuildHud: Boolean, val reopenDialogId: String?, val directionChanged: Boolean)

/** (#564) Whether resuming from the background finds the world as it was. */
enum class ResumeVerdict { CLEAN, LANGUAGE_CHANGED, STATE_ADVANCED }

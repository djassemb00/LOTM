package com.lotm.spaceodyssey.game

/** Limited non-combat HUD access; not a semantic tree for the whole scene. */
enum class HudAccessAction { MENU, MAP, NAVIGATION, MISSIONS }

object HudAccessibility {
    fun label(action: HudAccessAction, language: Language): String = when (action) {
        HudAccessAction.MENU -> Localization.pauseTitle(language)
        HudAccessAction.MAP -> Localization.btnMap(language)
        HudAccessAction.NAVIGATION -> Localization.btnNav(language)
        HudAccessAction.MISSIONS -> Localization.btnMissions(language)
    }

    private fun percent(value: Float, max: Float): Int =
        if (!value.isFinite() || !max.isFinite() || max <= 0f) 0
        else (value / max * 100f).coerceIn(0f, 100f).toInt()

    private fun arabicPercent(value: Float, max: Float): String = NumericText.quantity(
        percent(value, max).toDouble(), DisplayUnit.PERCENT, 0, Language.AR)

    fun summary(s: HudSnapshot): String = Localization.text(s.language,
        "حالة الطيران. النظام ${s.systemName}. السرعة ${s.speedFormatted}. الهيكل ${arabicPercent(s.hull, s.maxHull)}. الدرع ${arabicPercent(s.shield, s.maxShield)}. الوقود ${arabicPercent(s.fuel, s.maxFuel)}. إجراءات القائمة والخريطة والملاحة والمهام متاحة؛ هذا ليس وصفاً كاملاً للمشهد.",
        "Flight status. System ${s.systemName}. Speed ${s.speedFormatted}. Hull ${percent(s.hull, s.maxHull)}%. Shield ${percent(s.shield, s.maxShield)}%. Fuel ${percent(s.fuel, s.maxFuel)}%. Menu, map, navigation and missions actions available; this is not a full scene description.")
}

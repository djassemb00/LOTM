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

    fun mapOverview(language: Language, currentSystem: String): String = Localization.text(language,
        "خريطة مجرية مرئية. النظام الحالي $currentSystem. استخدم قائمة الأنظمة النصية المجاورة للمراجعة والاختيار. السحب لاختيار القطاعات في الرسم ليس متاحاً هنا كإجراء لقارئ الشاشة؛ القائمة ليست وصفاً لكل نجوم المجرة.",
        "Visual galaxy map. Current system $currentSystem. Use the adjacent text system list to review and select systems. Canvas sector dragging is not exposed here as a screen-reader action; the list does not describe every star in the galaxy.")

    private fun percent(value: Float, max: Float): Int =
        if (!value.isFinite() || !max.isFinite() || max <= 0f) 0
        else (value / max * 100f).coerceIn(0f, 100f).toInt()

    private fun arabicPercent(value: Float, max: Float): String = NumericText.quantity(
        percent(value, max).toDouble(), DisplayUnit.PERCENT, 0, Language.AR)

    fun summary(s: HudSnapshot): String = Localization.text(s.language,
        "حالة الطيران. النظام ${s.systemName}. السرعة ${s.speedFormatted}. الهيكل ${arabicPercent(s.hull, s.maxHull)}. الدرع ${arabicPercent(s.shield, s.maxShield)}. الوقود ${arabicPercent(s.fuel, s.maxFuel)}. إجراءات القائمة والخريطة والملاحة والمهام متاحة؛ هذا ليس وصفاً كاملاً للمشهد.",
        "Flight status. System ${s.systemName}. Speed ${s.speedFormatted}. Hull ${percent(s.hull, s.maxHull)}%. Shield ${percent(s.shield, s.maxShield)}%. Fuel ${percent(s.fuel, s.maxFuel)}%. Menu, map, navigation and missions actions available; this is not a full scene description.")
}

package com.lotm.spaceodyssey.game

/** A saved in-game choice wins; device language is used only when no settings loaded. */
object LanguagePolicy {
    fun startup(saved: Language?, deviceLanguage: String?): Language {
        if (saved != null) return saved
        val primary = deviceLanguage?.trim()?.substringBefore('-')?.substringBefore('_')
        return if (primary.equals("ar", ignoreCase = true)) Language.AR else Language.EN
    }
}

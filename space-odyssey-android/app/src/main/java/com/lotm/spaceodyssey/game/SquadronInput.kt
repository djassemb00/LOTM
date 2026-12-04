package com.lotm.spaceodyssey.game

import java.util.Locale

/** A local label, not a globally reserved or authenticated squadron identifier. */
object SquadronInput {
    fun tag(raw: String): String? {
        // Validate before trim/uppercase; never silently truncate or accept controls.
        if (raw.length > 4 || raw.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in '0'..'9' && it != ' ' }) return null
        val value = raw.trim()
        if (value.isEmpty()) return "ORIW" // Historical blank fallback.
        if (value.any { it == ' ' }) return null
        return value.uppercase(Locale.ROOT)
    }
}

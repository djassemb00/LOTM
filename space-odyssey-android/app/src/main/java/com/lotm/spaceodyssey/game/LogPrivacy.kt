package com.lotm.spaceodyssey.game

/** Release output is a closed marker; do not attempt fragile regex redaction of arbitrary data. */
object LogPrivacy {
    fun line(debugBuild: Boolean, optedIn: Boolean, level: String, area: String, message: String): String? {
        if (debugBuild) return "[$area] $message".take(2000)
        if (!optedIn) return null
        return when (level) {
            "W" -> "Local diagnostic warning (details omitted)"
            "E" -> "Local diagnostic error (details omitted)"
            else -> null
        }
    }
}

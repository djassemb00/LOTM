package com.lotm.spaceodyssey.game

/** Local display metadata, not identity verification or save-file authentication. */
object RegistrationInput {
    const val MAX_NAME_CODE_POINTS = 48
    const val MAX_PLATE_LENGTH = 16

    /** Blank fields retain the existing value. Validate raw text before trimming so
     * leading/trailing controls cannot silently pass. Format characters (including
     * bidi overrides and ZWJ) are intentionally rejected; ordinary Arabic is allowed.
     */
    fun shipName(raw: String): String? = displayName(raw)

    /** Shared display-name policy for ship and local squadron metadata. */
    fun displayName(raw: String): String? {
        if (raw.length > MAX_NAME_CODE_POINTS * 2 || forbidden(raw)) return null
        val value = raw.trim()
        if (value.codePointCount(0, value.length) > MAX_NAME_CODE_POINTS) return null
        return value
    }

    /** Human-readable local plate; ASCII letters, numbers, space and hyphen only. */
    fun plate(raw: String): String? {
        if (raw.length > MAX_PLATE_LENGTH || forbidden(raw)) return null
        val value = raw.trim()
        return value.takeIf { it.all { c -> c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == ' ' } }
    }

    private fun forbidden(raw: String): Boolean {
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            val type = Character.getType(cp)
            if (Character.isISOControl(cp) || type == Character.FORMAT.toInt() ||
                type == Character.SURROGATE.toInt() || type == Character.LINE_SEPARATOR.toInt() ||
                type == Character.PARAGRAPH_SEPARATOR.toInt()) return true
            i += Character.charCount(cp)
        }
        return false
    }
}

package com.lotm.spaceodyssey.ui

import android.graphics.Paint
import android.graphics.Rect
import java.util.Locale

/**
 * §3 (228–241) — HUD text and geometry hygiene.
 *
 * Three separate defects lived here:
 *
 * * **#229** every HUD string was rebuilt with `Localization.text(...)` *inside*
 *   `onDraw`, i.e. a fresh `String` allocation (plus interpolation) 60+ times a
 *   second per label. That is steady garbage pressure on a mobile GC and a
 *   guaranteed source of jank.
 * * **#235** numbers were printed with the device locale, so an Arabic device
 *   rendered "٠" where the layout expected "0" and columns stopped aligning.
 * * **#241** text was drawn at hard-coded offsets with no measurement, so a long
 *   localized string ran straight over the element next to it.
 *
 * This object solves all three: a bounded most-recently-used cache for strings,
 * locale-independent number formatting, and real measurement with ellipsis.
 */
object HudTextCache {

    private const val MAX_ENTRIES = 192

    private val cache = object : LinkedHashMap<Long, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, String>): Boolean =
            size > MAX_ENTRIES
    }

    /** Cache hit/miss counters, so the saving is a measurement rather than a claim. */
    var hits: Long = 0L
        private set
    var misses: Long = 0L
        private set

    /** (#229) Returns a cached string for [key], computing it only on a miss. */
    inline fun cached(key: String, language: Int, produce: () -> String): String {
        val composite = key.hashCode().toLong() * 31L + language
        val existing = cache[composite]
        if (existing != null) {
            hits += 1
            return existing
        }
        misses += 1
        val built = produce()
        cache[composite] = built
        return built
    }

    fun clear() {
        cache.clear()
        hits = 0
        misses = 0
    }

    fun entryCount(): Int = cache.size

    /**
     * (#235) Locale-independent number formatting.
     *
     * `String.format("%.1f", x)` uses the default locale, which turns "12.5" into
     * "١٢٫٥" on an Arabic device and breaks every fixed-width column in the HUD.
     */
    fun num(value: Float, decimals: Int = 1): String =
        String.format(Locale.US, "%.${decimals.coerceIn(0, 3)}f", value)

    fun int(value: Number): String = value.toLong().toString()

    /** (#238) Truncates with an ellipsis so a long label cannot overrun its slot. */
    fun fit(paint: Paint, text: String, maxWidthPx: Float): String {
        if (maxWidthPx <= 0f) return ""
        if (paint.measureText(text) <= maxWidthPx) return text
        val ellipsis = "…"
        val ellipsisWidth = paint.measureText(ellipsis)
        if (ellipsisWidth >= maxWidthPx) return ""
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(text, 0, mid) + ellipsisWidth <= maxWidthPx) lo = mid else hi = mid - 1
        }
        return text.substring(0, lo) + ellipsis
    }

    /** (#241) Bounds of a string, for layout tests that must not overlap. */
    fun boundsOf(paint: Paint, text: String): Rect {
        val out = Rect()
        paint.getTextBounds(text, 0, text.length, out)
        return out
    }

    /** (#236, #237) Text scale applied to every hand-drawn HUD element. */
    @Volatile
    var textScale: Float = 1f

    /** (#233) Smallest legible size in sp; below this the HUD is unreadable outdoors. */
    const val MIN_LEGIBLE_SP: Float = 9.5f

    /** (#233) Clamps an authored size so accessibility minimums are respected. */
    fun legibleSp(desiredSp: Float): Float = maxOf(desiredSp, MIN_LEGIBLE_SP) * textScale

    /**
     * (#234) True when the text needs right-to-left shaping. Canvas.drawText aligns
     * by `Paint.Align`, so an RTL label in a LEFT-aligned slot ends up visually
     * detached from its icon; callers flip the alignment when this returns true.
     */
    fun isRtl(text: String): Boolean {
        for (ch in text) {
            if (ch in '\u0590'..'\u08FF') return true
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9') return false
        }
        return false
    }

    /**
     * (#240) Emoji rendering differs wildly between API levels, and several glyphs
     * used by the HUD have no coverage on Android 7. Degrades to ASCII markers when
     * the caller says the platform is old.
     */
    fun safeMarker(glyph: String, asciiFallback: String, sdkInt: Int): String =
        if (sdkInt >= 26) glyph else asciiFallback

    /** Counters for the diagnostics panel. */
    fun report(): String = "HUD text cache: $hits hits / $misses misses / ${cache.size} entries"
}

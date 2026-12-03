package com.lotm.spaceodyssey.game

import android.util.Log

/**
 * (#84, #85, #86) One logging entry point for the whole game.
 *
 * The project used to call `android.util.Log` from three files with three
 * different tag conventions and no way to keep diagnostics out of a release
 * build. Everything now goes through here, tagged consistently and gated by a
 * single switch so a shipping build can stay quiet.
 */
object EngineLog {

    private const val TAG = "SpaceOdyssey"

    /** Flipped by the debug console (#994); false in a release build by default. */
    @Volatile
    var verbose: Boolean = false

    /** Ring buffer of the most recent messages, surfaced in the debug console. */
    private const val MAX_BUFFERED = 64
    private val buffer = ArrayDeque<String>(MAX_BUFFERED)

    /** Release opt-in permits fixed severity markers only, never raw caller data. */
    @Volatile
    var diagnosticsEnabled: Boolean = false
        set(value) {
            field = value
            if (!value) clear()
        }

    fun debug(area: String, message: String) = write("D", area, message, null)
    fun info(area: String, message: String) = write("I", area, message, null)
    fun warn(area: String, message: String, error: Throwable? = null) = write("W", area, message, error)
    fun error(area: String, message: String, error: Throwable? = null) = write("E", area, message, error)

    private fun write(level: String, area: String, message: String, error: Throwable?) {
        val line = LogPrivacy.line(com.lotm.spaceodyssey.BuildConfig.DEBUG,
            diagnosticsEnabled, level, area, message) ?: return
        val detail = if (com.lotm.spaceodyssey.BuildConfig.DEBUG) error else null
        when (level) {
            "D" -> if (verbose) Log.d(TAG, line)
            "I" -> Log.i(TAG, line)
            "W" -> Log.w(TAG, line, detail)
            else -> Log.e(TAG, line, detail)
        }
        append(level, line)
    }

    /** Snapshot of the recent log lines, newest last. */
    fun recent(): List<String> = synchronized(buffer) { buffer.toList() }

    fun clear() = synchronized(buffer) { buffer.clear() }

    private fun append(level: String, message: String) {
        synchronized(buffer) {
            if (buffer.size >= MAX_BUFFERED) buffer.removeFirst()
            buffer.addLast("$level $message")
        }
    }
}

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

    fun debug(area: String, message: String) {
        if (verbose) Log.d(TAG, "[$area] $message")
        append("D/$area", message)
    }

    fun info(area: String, message: String) {
        Log.i(TAG, "[$area] $message")
        append("I/$area", message)
    }

    /**
     * A recoverable failure. Always logged: a swallowed exception is how the
     * save path silently lost data before v1.0.
     */
    fun warn(area: String, message: String, error: Throwable? = null) {
        Log.w(TAG, "[$area] $message", error)
        append("W/$area", message)
    }

    fun error(area: String, message: String, error: Throwable? = null) {
        Log.e(TAG, "[$area] $message", error)
        append("E/$area", message)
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

package com.lotm.spaceodyssey.game

/** Retention uses real UTC milliseconds, not campaign days. */
object CrashPrivacy {
    const val RETENTION_MS = 14L * 24 * 60 * 60 * 1000

    fun expired(recordedAt: Long, now: Long): Boolean =
        recordedAt <= 0L || recordedAt > now || now - recordedAt >= RETENTION_MS

    /** No exception message, user path, thread name, cause chain or frame payload. */
    fun category(error: Throwable): String = when (error) {
        is OutOfMemoryError -> "OutOfMemoryError"
        is StackOverflowError -> "StackOverflowError"
        is IllegalArgumentException -> "IllegalArgumentException"
        is IllegalStateException -> "IllegalStateException"
        is SecurityException -> "SecurityException"
        is RuntimeException -> "RuntimeException"
        is Error -> "Error"
        else -> "Exception"
    }

    private val categories = setOf("OutOfMemoryError", "StackOverflowError", "IllegalArgumentException",
        "IllegalStateException", "SecurityException", "RuntimeException", "Error", "Exception")

    fun validStoredCategory(value: String?): Boolean = value in categories
}

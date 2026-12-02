package com.lotm.spaceodyssey.game

/** Local bookmark identifier, NOT a URI, clipboard action or cross-device import format. */
object LocalCoordinateCode {
    // Keep all 64 seed bits. Truncating the hex prefix made distinct systems collide.
    fun forSeed(seed: Long): String = "SO-" + java.lang.Long.toHexString(seed).uppercase().padStart(16, '0')
}

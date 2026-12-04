package com.lotm.spaceodyssey.ui

/** Tracks accepted pointer IDs, never Android event indices. No device-capacity claim. */
class TouchPointerTracker {
    private val active = mutableSetOf<Int>()
    fun down(id: Int): Boolean = id >= 0 && active.add(id)
    fun contains(id: Int): Boolean = id in active
    fun up(id: Int): Boolean = active.remove(id)
    fun cancel() { active.clear() }
    val count: Int get() = active.size
}

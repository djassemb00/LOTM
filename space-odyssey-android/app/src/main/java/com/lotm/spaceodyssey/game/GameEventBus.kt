package com.lotm.spaceodyssey.game

/**
 * (#24) Minimal, allocation-conscious event bus.
 *
 * The HUD used to rebuild a 218-field snapshot every single frame just to find
 * out that nothing had changed. Systems now publish discrete events; the view
 * listens for them and only wakes the painter when something actually happened.
 *
 * Design constraints that made a hand-written bus preferable to a library:
 *  - no coroutines in the project (see #49), so delivery must be synchronous;
 *  - events are published while `stateLock` is held, so a listener must never
 *    call back into the engine synchronously — it only marks state dirty.
 */
object GameEventBus {

    /** The kinds of change the UI actually cares about. */
    enum class Kind {
        BANNER,
        CREDITS,
        HULL,
        SHIELD,
        FUEL,
        HEAT,
        MISSION,
        ACHIEVEMENT,
        LEVEL_UP,
        SYSTEM_CHANGE,
        DOCK,
        DAMAGE,
        SAVE,
        NETWORK,
        TOAST
    }

    fun interface Listener {
        fun onEvent(kind: Kind, payload: String?)
    }

    private val listeners = ArrayList<Listener>(4)

    /** Counters make the bus observable in tests and in the perf overlay. */
    @Volatile
    var publishedCount: Long = 0L
        private set
    @Volatile
    var lastKind: Kind? = null
        private set
    @Volatile
    var lastPayload: String? = null
        private set

    fun register(listener: Listener) {
        synchronized(listeners) { if (listeners.none { it === listener }) listeners.add(listener) }
    }

    fun unregister(listener: Listener) {
        synchronized(listeners) { listeners.removeAll { it === listener } }
    }

    fun clearListeners() {
        synchronized(listeners) { listeners.clear() }
    }

    fun publish(kind: Kind, payload: String? = null) {
        publishedCount += 1
        lastKind = kind
        lastPayload = payload
        val snapshot = synchronized(listeners) { listeners.toTypedArray() }
        for (l in snapshot) {
            try {
                l.onEvent(kind, payload)
            } catch (t: Throwable) {
                EngineLog.warn("EventBus", "listener failed for $kind", t)
            }
        }
    }

    /** Test/teardown helper: forget counters without touching registrations. */
    fun resetStats() {
        publishedCount = 0L
        lastKind = null
        lastPayload = null
    }
}

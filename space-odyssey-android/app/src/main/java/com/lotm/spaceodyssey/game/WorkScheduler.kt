package com.lotm.spaceodyssey.game

import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * (#49, #50, #51, #52) The real background dispatcher the async UI claimed to have.
 *
 * `offloadGalaxyGeneration()` used to increment three counters and report "0 jobs
 * on the render thread" without ever submitting a job. This object actually runs
 * work off the main thread and reports measured durations back to the engine.
 */
object WorkScheduler {

    private val threadCount = 2

    private val factory = ThreadFactory { r ->
        val index = counter.incrementAndGet()
        Thread(r, "space-odyssey-worker-$index").apply { isDaemon = true }
    }

    private val counter = AtomicInteger(0)

    private val pool = Executors.newFixedThreadPool(threadCount, factory)

    @Volatile
    var jobsSubmitted: Long = 0L
        private set
    @Volatile
    var jobsCompleted: Long = 0L
        private set
    @Volatile
    var jobsFailed: Long = 0L
        private set
    @Volatile
    var lastJobMs: Float = 0f
        private set

    /** Submits blocking work off the main thread. Returns the future for callers that need it. */
    fun <T> submit(name: String, work: () -> T): Future<T> {
        jobsSubmitted += 1
        val startedNs = System.nanoTime()
        return pool.submit<T> {
            try {
                val result = work()
                lastJobMs = (System.nanoTime() - startedNs) / 1_000_000f
                jobsCompleted += 1
                result
            } catch (t: Throwable) {
                jobsFailed += 1
                EngineLog.error("WorkScheduler", "job '$name' failed", t)
                throw t
            }
        }
    }

    /** Fire-and-forget variant used by non-critical preload work. */
    fun submitDetached(name: String, work: () -> Unit) {
        submit(name) { work() }
    }

    /**
     * Runs [work] on the caller thread but measures it, so a caller that must stay
     * synchronous still reports honest numbers instead of inventing them.
     */
    fun <T> measured(name: String, work: () -> T): T {
        val startedNs = System.nanoTime()
        return try {
            work().also {
                lastJobMs = (System.nanoTime() - startedNs) / 1_000_000f
                jobsCompleted += 1
            }
        } catch (t: Throwable) {
            jobsFailed += 1
            EngineLog.error("WorkScheduler", "measured job '$name' failed", t)
            throw t
        }
    }

    fun pendingApprox(): Long = (jobsSubmitted - jobsCompleted - jobsFailed).coerceAtLeast(0L)

    /** Graceful shutdown for tests and for activity teardown. */
    fun shutdown() {
        pool.shutdown()
        try {
            pool.awaitTermination(1, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    fun resetStats() {
        jobsSubmitted = 0L
        jobsCompleted = 0L
        jobsFailed = 0L
        lastJobMs = 0f
    }
}

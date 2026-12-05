package com.lotm.spaceodyssey.engine

/**
 * (#23, #55, #983) Single source of truth for time-step policy.
 *
 * Before this file existed the engine and the renderer each contained their own
 * literal `coerceIn(0.001f, 0.05f)` clamp. That duplicated the rule, hid device
 * starvation from every diagnostic, and made the fixed-step accumulator disagree
 * with the variable step that fed it. All timing rules now live here.
 */
object FramePolicy {

    /** Smallest step we accept; protects against a zero/negative `nanoTime` delta. */
    const val MIN_DT: Float = 0.001f

    /**
     * Largest step handed to the simulation. A frame longer than this means the
     * device could not keep up; we still *record* the real duration so the
     * performance HUD can report starvation instead of silently faking smoothness.
     */
    const val MAX_DT: Float = 0.100f

    /** Physics sub-step. 120 Hz keeps fast projectile/turret motion stable. */
    const val FIXED_STEP_SEC: Float = 1f / 120f

    /** Hard ceiling on catch-up work per frame so a long stall cannot spiral. */
    const val MAX_FIXED_STEPS: Int = 8

    /** A raw frame longer than this is reported as a dropped frame. */
    const val STALL_THRESHOLD_SEC: Float = 0.050f

    /** Highest supported refresh rate we will target from settings. */
    const val MAX_TARGET_FPS: Int = 120

    /** Lowest sensible target; anything below this is a slideshow. */
    const val MIN_TARGET_FPS: Int = 24

    /** Frame budgets in milliseconds for a target refresh rate. */
    fun budgetMs(targetFps: Int): Float =
        1_000f / targetFps.coerceIn(MIN_TARGET_FPS, MAX_TARGET_FPS)

    /** Bounded pacing delay; first frame and late frames must never sleep. */
    fun pacingDelayNs(now: Long, previous: Long, interval: Long): Long {
        if (previous == 0L || interval <= 0L) return 0L
        val elapsed = now - previous
        if (elapsed < 0L || elapsed >= interval) return 0L
        return interval - elapsed
    }

    /** Clamps a raw frame delta into the simulation-acceptable window. */
    fun clampDt(rawDt: Float): Float = rawDt.coerceIn(MIN_DT, MAX_DT)

    /** True when the frame was long enough to be logged as device starvation. */
    fun isStalled(rawDt: Float): Boolean = rawDt > STALL_THRESHOLD_SEC

    /**
     * How many fixed steps a raw delta should consume, without ever exceeding
     * the catch-up ceiling. Used by the accumulator so a single slow frame can
     * no longer swallow the whole physics budget.
     */
    fun fixedStepsFor(rawDt: Float, stepSec: Float = FIXED_STEP_SEC): Int {
        if (stepSec <= 0f) return 0
        val steps = (rawDt / stepSec).toInt()
        return steps.coerceIn(0, MAX_FIXED_STEPS)
    }

    /** Interpolation weight (0..1) between the last two fixed states. */
    fun interpolationAlpha(accumulatorSec: Float, stepSec: Float): Float =
        if (stepSec <= 0f) 0f else (accumulatorSec / stepSec).coerceIn(0f, 1f)
}

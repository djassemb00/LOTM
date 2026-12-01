package com.lotm.spaceodyssey.game

/**
 * (#18, #19) Every balance number that used to be a literal scattered through
 * `GameEngine` lives here. Two reasons this matters:
 *
 *  1. A designer can retune the game by editing one file.
 *  2. A unit test can assert on the constant instead of on a magic number.
 */
object DesignConstants {

    // ---- Perception / rendering ranges -------------------------------------
    const val DRAW_DISTANCE_METERS: Float = 350_000f
    const val CAMERA_NEAR_PLANE_METERS: Float = 20f
    const val SENSOR_RANGE_CLOSE: Double = 2_200.0
    const val SENSOR_RANGE_MEDIUM: Double = 3_200.0
    const val SENSOR_RANGE_FAR: Double = 4_500.0

    // ---- Flight -------------------------------------------------------------
    const val PLAYER_ACCEL_MPS2: Double = 185.0
    const val PLAYER_MAX_SPEED_MPS: Double = 640.0
    const val SUPERCRUISE_SPEED_MPS: Double = 14_000.0
    const val WARP_SPEED_MPS: Double = 18_000.0
    const val BOOST_ACCEL_MULT: Double = 2.4
    const val DRAG_COEFFICIENT: Double = 0.08

    // ---- Economy ------------------------------------------------------------
    const val STARTING_CREDITS: Int = 1_200
    const val BASE_FUEL_PRICE: Int = 28
    const val MISSION_REWARD_MIN: Int = 850
    const val MISSION_REWARD_MAX: Int = 92_000
    const val REPAIR_PRICE_PER_HULL: Int = 12

    // ---- Combat -------------------------------------------------------------
    const val LASER_COOLDOWN_SEC: Float = 0.24f
    const val MISSILE_COOLDOWN_SEC: Float = 2.6f
    const val SHIELD_REGEN_DELAY_SEC: Float = 6.5f
    const val HULL_REGEN_PER_SEC: Float = 1.8f
    const val CRIT_CHANCE: Float = 0.14f

    // ---- Heat / power -------------------------------------------------------
    const val HEAT_MAX: Float = 155f
    const val HEAT_PASSIVE_DISSIPATION: Float = 11f
    const val CLOAK_HEAT_RATE: Float = 5.2f

    // ---- Progression --------------------------------------------------------
    const val XP_PER_LEVEL_BASE: Int = 400
    const val XP_PER_LEVEL_GROWTH: Float = 1.18f
}

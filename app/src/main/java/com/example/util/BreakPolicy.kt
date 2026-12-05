package com.example.util

/**
 * German statutory minimum break calculation according to ArbZG § 4:
 * - Up to 6 hours (<= 360 min): 0 min
 * - More than 6 hours up to 9 hours (361..540 min): 30 min
 * - More than 9 hours (> 540 min): 45 min
 */
object BreakPolicy {
    /** Stored sentinel for automatic statutory minimum break calculation. */
    const val AUTO_STATUTORY_BREAK = -1

    fun sanitizeSetting(value: Int): Int {
        return if (value == AUTO_STATUTORY_BREAK) {
            AUTO_STATUTORY_BREAK
        } else {
            value.coerceIn(0, 240)
        }
    }

    fun isAutomatic(setting: Int): Boolean = setting == AUTO_STATUTORY_BREAK

    fun statutoryMinimumBreakMinutes(grossMinutes: Int): Int = when {
        grossMinutes <= 360 -> 0
        grossMinutes <= 540 -> 30
        else -> 45
    }

    fun resolveDefaultBreakMinutes(defaultBreakSetting: Int, grossMinutes: Int): Int {
        return if (isAutomatic(defaultBreakSetting)) {
            statutoryMinimumBreakMinutes(grossMinutes)
        } else {
            defaultBreakSetting.coerceIn(0, 240)
        }
    }
}

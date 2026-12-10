package com.example.domain

enum class MultiplierTier(val label: String) {
    LOW_BLUE("< 2.00x"),
    MID_PURPLE("2.00x – 9.99x"),
    HIGH_GOLD("10.00x+");

    companion object {
        fun fromMultiplier(multiplier: Double): MultiplierTier = when {
            multiplier < 2.0 -> LOW_BLUE
            multiplier < 10.0 -> MID_PURPLE
            else -> HIGH_GOLD
        }
    }
}

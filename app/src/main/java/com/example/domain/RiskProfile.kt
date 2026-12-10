package com.example.domain

enum class RiskProfile(
    val displayName: String,
    val bandLabel: String,
    val minTarget: Double,
    val maxTarget: Double,
    val description: String
) {
    CONSERVATIVE(
        displayName = "Low Altitude",
        bandLabel = "1.25x – 1.75x",
        minTarget = 1.25,
        maxTarget = 1.75,
        description = "High survival probability with frequent small exits"
    ),
    BALANCED(
        displayName = "Cruise Vector",
        bandLabel = "1.80x – 3.10x",
        minTarget = 1.80,
        maxTarget = 3.10,
        description = "Balanced risk-reward corridor near the 2x median"
    ),
    HIGH_ALTITUDE(
        displayName = "Stratosphere",
        bandLabel = "3.20x – 9.50x",
        minTarget = 3.20,
        maxTarget = 9.50,
        description = "High-variance tail climb for extended multipliers"
    );

    companion object {
        fun fromName(name: String?): RiskProfile =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

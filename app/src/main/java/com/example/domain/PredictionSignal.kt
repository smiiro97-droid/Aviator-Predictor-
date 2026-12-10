package com.example.domain

data class PredictionSignal(
    val predictedTarget: Double,
    val safeExitFloor: Double,
    val stretchCeiling: Double,
    val floorSurvivalPercent: Int,
    val targetSurvivalPercent: Int,
    val volatilityScore: Int,
    val regimeLabel: String,
    val rationale: String,
    val riskProfile: RiskProfile,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

data class TrendDataPoint(
    val roundNumber: Int,
    val multiplier: Double,
    val rollingAverage: Double,
    val predictedTarget: Double?,
    val hitPrediction: Boolean?
)

data class ProbabilityPoint(
    val threshold: Double,
    val label: String,
    val theoreticalOddsPercent: Int,
    val observedOddsPercent: Int,
    val sampleHits: Int
)

data class CrashBandBucket(
    val label: String,
    val count: Int,
    val observedPercent: Int,
    val expectedPercent: Int
)

data class AnalyticsSummary(
    val totalRounds: Int,
    val averageMultiplier: Double,
    val medianMultiplier: Double,
    val peakMultiplier: Double,
    val lowTierPercent: Int,
    val midTierPercent: Int,
    val highTierPercent: Int,
    val currentLowStreak: Int,
    val roundsSinceTenX: Int,
    val evaluatedPredictions: Int,
    val predictionHitRatePercent: Int,
    val geometricMeanMultiplier: Double = 0.0,
    val last10Average: Double = 0.0,
    val last25Average: Double = 0.0,
    val maxLowStreak: Int = 0,
    val trendPoints: List<TrendDataPoint> = emptyList(),
    val probabilityBuckets: List<ProbabilityPoint> = emptyList(),
    val crashBands: List<CrashBandBucket> = emptyList()
)

data class MonteCarloResult(
    val equityCurve: List<Double>,
    val wins: Int,
    val losses: Int,
    val netChangeUnits: Double,
    val maxDrawdownPercent: Double,
    val peakBalance: Double
)

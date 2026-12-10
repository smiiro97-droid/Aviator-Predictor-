package com.example.domain

import com.example.data.local.RoundRecordEntity
import java.security.MessageDigest
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class ProvablyFairVerification(
    val sha512HexPrefix: String,
    val crashMultiplier: Double
)

object PredictorEngine {

    private const val HOUSE_EDGE_FACTOR = 0.97
    private const val MAX_SIMULATED_MULTIPLIER = 150.0

    /**
     * Generates a realistic heavy-tailed crash multiplier using the classic
     * provably-fair Pareto-style curve: M = max(1.00, floor(97 / (1 - U)) / 100).
     */
    fun generateCrashMultiplier(random: Random = Random.Default): Double {
        val u = random.nextDouble().coerceIn(0.0, 0.999999)
        if (u < 0.03) return 1.00
        val raw = (HOUSE_EDGE_FACTOR * 100.0) / (1.0 - u)
        val rounded = floor(raw) / 100.0
        return rounded.coerceIn(1.00, MAX_SIMULATED_MULTIPLIER)
    }

    /**
     * Standard SHA-512 provably-fair crash calculation:
     * Combines serverSeed + combinedClientSeeds, takes the first 13 hex chars (52 bits),
     * and maps to crash multiplier with ~3% instant 1.00x edge.
     */
    fun verifyProvablyFairSeed(
        serverSeed: String,
        combinedClientSeeds: String
    ): ProvablyFairVerification {
        val payload = "${serverSeed.trim()}${combinedClientSeeds.trim()}"
        val digest = MessageDigest.getInstance("SHA-512")
        val bytes = digest.digest(payload.toByteArray(Charsets.UTF_8))
        val hex = bytes.joinToString("") { "%02x".format(it) }
        val first13Hex = hex.substring(0, 13)
        val h = first13Hex.toLong(16)
        val e = 4503599627370496L // 2^52

        val multiplier = if (h % 33L == 0L) {
            1.00
        } else {
            val raw = ((100.0 * e - h) / (e - h)) / 100.0
            max(1.00, floor(raw * 100.0) / 100.0)
        }

        return ProvablyFairVerification(
            sha512HexPrefix = hex.substring(0, 16),
            crashMultiplier = roundToTwoDecimals(multiplier)
        )
    }

    /**
     * Theoretical survival probability P(M >= target) under the 97% RTP curve.
     */
    fun survivalProbabilityPercent(target: Double): Int {
        if (target <= 1.0) return 97
        val prob = ((HOUSE_EDGE_FACTOR / target) * 100.0).roundToInt()
        return prob.coerceIn(1, 97)
    }

    /**
     * Computes a statistical prediction signal calibrated to the selected RiskProfile
     * and recent observed multiplier telemetry.
     */
    fun computePredictionSignal(
        recentMultipliers: List<Double>,
        profile: RiskProfile,
        signalIndex: Long = 0L
    ): PredictionSignal {
        val window = recentMultipliers.take(15)
        val lowStreak = countLeadingLowStreak(recentMultipliers)
        val volatility = computeVolatilityScore(window)
        val recentMedian = computeMedian(window)

        val bandSpan = profile.maxTarget - profile.minTarget
        val streakFactor = when {
            lowStreak >= 4 -> 0.28
            lowStreak == 0 && recentMedian >= 3.0 -> 0.62
            else -> 0.48
        }
        val volatilityDampener = (volatility / 100.0) * 0.16
        val cycleOffset = ((signalIndex % 5).toDouble() - 2.0) * 0.045
        val normalizedPosition = (streakFactor - volatilityDampener + cycleOffset).coerceIn(0.12, 0.88)

        val target = roundToTwoDecimals(profile.minTarget + bandSpan * normalizedPosition)
        val floor = roundToTwoDecimals(
            max(1.12, target * (if (profile == RiskProfile.HIGH_ALTITUDE) 0.65 else 0.78))
        )
        val ceiling = roundToTwoDecimals(
            min(profile.maxTarget * 1.15, target * (if (profile == RiskProfile.CONSERVATIVE) 1.24 else 1.42))
        )

        val regimeLabel = when {
            recentMultipliers.isEmpty() -> "Baseline Calibration"
            lowStreak >= 4 -> "Low-Tier Cluster ($lowStreak)"
            volatility >= 68 -> "High-Variance Surge"
            recentMedian >= 2.6 -> "Elevated Cruise"
            else -> "Balanced Drift"
        }

        val floorSurvival = survivalProbabilityPercent(floor)
        val targetSurvival = survivalProbabilityPercent(target)

        val rationale = if (recentMultipliers.isEmpty()) {
            "Baseline ${profile.displayName} band (${profile.bandLabel}). Safe exit at ${formatMultiplier(floor)} carries ~$floorSurvival% theoretical survival."
        } else {
            val lowCount = window.count { it < 2.0 }
            "$lowCount of last ${window.size} rounds closed <2.00x (median ${formatMultiplier(recentMedian)}). Safe floor ${formatMultiplier(floor)} retains ~$floorSurvival% base odds."
        }

        return PredictionSignal(
            predictedTarget = target,
            safeExitFloor = floor,
            stretchCeiling = ceiling,
            floorSurvivalPercent = floorSurvival,
            targetSurvivalPercent = targetSurvival,
            volatilityScore = volatility,
            regimeLabel = regimeLabel,
            rationale = rationale,
            riskProfile = profile
        )
    }

    fun computeAnalyticsSummary(rounds: List<RoundRecordEntity>): AnalyticsSummary {
        if (rounds.isEmpty()) {
            return AnalyticsSummary(
                totalRounds = 0,
                averageMultiplier = 0.0,
                medianMultiplier = 0.0,
                peakMultiplier = 0.0,
                lowTierPercent = 0,
                midTierPercent = 0,
                highTierPercent = 0,
                currentLowStreak = 0,
                roundsSinceTenX = 0,
                evaluatedPredictions = 0,
                predictionHitRatePercent = 0
            )
        }

        val multipliers = rounds.map { it.multiplier }
        val total = rounds.size
        val avg = roundToTwoDecimals(multipliers.average())
        val median = computeMedian(multipliers)
        val peak = multipliers.maxOrNull() ?: 0.0
        val geoMean = roundToTwoDecimals(exp(multipliers.map { ln(it.coerceAtLeast(1.0)) }.average()))
        val last10Avg = roundToTwoDecimals(multipliers.take(10).average())
        val last25Avg = roundToTwoDecimals(multipliers.take(25).average())

        val lowCount = multipliers.count { it < 2.0 }
        val midCount = multipliers.count { it >= 2.0 && it < 10.0 }

        val lowPct = ((lowCount * 100.0) / total).roundToInt()
        val midPct = ((midCount * 100.0) / total).roundToInt()
        val highPct = (100 - lowPct - midPct).coerceAtLeast(0)

        val lowStreak = countLeadingLowStreak(multipliers)
        val maxLowStreak = computeMaxLowStreak(multipliers)
        val idxTenX = multipliers.indexOfFirst { it >= 10.0 }
        val roundsSinceTenX = if (idxTenX == -1) total else idxTenX

        val evaluated = rounds.filter { it.hitPrediction != null }
        val hits = evaluated.count { it.hitPrediction == true }
        val hitRate = if (evaluated.isEmpty()) 0 else ((hits * 100.0) / evaluated.size).roundToInt()

        // Chronological order (oldest -> newest) for historical trend & 5-round rolling average crash point
        val chronological = rounds.reversed()
        val trendPoints = chronological.mapIndexed { idx, record ->
            val windowStart = max(0, idx - 4)
            val rollingAvg = chronological.subList(windowStart, idx + 1).map { it.multiplier }.average()
            TrendDataPoint(
                roundNumber = idx + 1,
                multiplier = record.multiplier,
                rollingAverage = roundToTwoDecimals(rollingAvg),
                predictedTarget = record.predictedTarget,
                hitPrediction = record.hitPrediction
            )
        }

        val thresholds = listOf(1.20, 1.50, 2.00, 3.00, 5.00, 10.00)
        val probabilityBuckets = thresholds.map { threshold ->
            val sampleHits = multipliers.count { it >= threshold }
            val observedPct = ((sampleHits * 100.0) / total).roundToInt()
            ProbabilityPoint(
                threshold = threshold,
                label = formatMultiplier(threshold),
                theoreticalOddsPercent = survivalProbabilityPercent(threshold),
                observedOddsPercent = observedPct,
                sampleHits = sampleHits
            )
        }

        val b1 = multipliers.count { it < 1.50 }
        val b2 = multipliers.count { it >= 1.50 && it < 2.00 }
        val b3 = multipliers.count { it >= 2.00 && it < 5.00 }
        val b4 = multipliers.count { it >= 5.00 && it < 10.00 }
        val b5 = multipliers.count { it >= 10.00 }

        val crashBands = listOf(
            CrashBandBucket("1.0–1.49x", b1, ((b1 * 100.0) / total).roundToInt(), 35),
            CrashBandBucket("1.5–1.99x", b2, ((b2 * 100.0) / total).roundToInt(), 16),
            CrashBandBucket("2.0–4.99x", b3, ((b3 * 100.0) / total).roundToInt(), 30),
            CrashBandBucket("5.0–9.99x", b4, ((b4 * 100.0) / total).roundToInt(), 9),
            CrashBandBucket("10.0x+", b5, ((b5 * 100.0) / total).roundToInt(), 10)
        )

        return AnalyticsSummary(
            totalRounds = total,
            averageMultiplier = avg,
            medianMultiplier = median,
            peakMultiplier = roundToTwoDecimals(peak),
            lowTierPercent = lowPct,
            midTierPercent = midPct,
            highTierPercent = highPct,
            currentLowStreak = lowStreak,
            roundsSinceTenX = roundsSinceTenX,
            evaluatedPredictions = evaluated.size,
            predictionHitRatePercent = hitRate,
            geometricMeanMultiplier = geoMean,
            last10Average = last10Avg,
            last25Average = last25Avg,
            maxLowStreak = maxLowStreak,
            trendPoints = trendPoints,
            probabilityBuckets = probabilityBuckets,
            crashBands = crashBands
        )
    }

    fun runMonteCarloSimulation(
        startingBankroll: Double,
        stakePerRound: Double,
        targetMultiplier: Double,
        rounds: Int = 20,
        random: Random = Random.Default
    ): MonteCarloResult {
        var balance = startingBankroll
        var peak = startingBankroll
        var maxDrawdown = 0.0
        var wins = 0
        var losses = 0
        val curve = mutableListOf(roundToTwoDecimals(balance))

        repeat(rounds) {
            if (balance <= 0.0) {
                curve.add(0.0)
                return@repeat
            }
            val wager = min(stakePerRound, balance)
            val crash = generateCrashMultiplier(random)
            if (crash >= targetMultiplier) {
                balance += wager * (targetMultiplier - 1.0)
                wins++
            } else {
                balance -= wager
                losses++
            }
            balance = max(0.0, roundToTwoDecimals(balance))
            if (balance > peak) peak = balance
            if (peak > 0.0) {
                val drawdown = ((peak - balance) / peak) * 100.0
                if (drawdown > maxDrawdown) maxDrawdown = drawdown
            }
            curve.add(balance)
        }

        return MonteCarloResult(
            equityCurve = curve,
            wins = wins,
            losses = losses,
            netChangeUnits = roundToTwoDecimals(balance - startingBankroll),
            maxDrawdownPercent = roundToTwoDecimals(maxDrawdown),
            peakBalance = roundToTwoDecimals(peak)
        )
    }

    fun streakLossProbabilityPercent(target: Double, consecutiveLosses: Int): Double {
        val pWin = (HOUSE_EDGE_FACTOR / max(1.01, target)).coerceIn(0.01, 0.97)
        val pLoss = 1.0 - pWin
        return roundToTwoDecimals(pLoss.pow(consecutiveLosses) * 100.0)
    }

    private fun countLeadingLowStreak(multipliers: List<Double>): Int {
        var count = 0
        for (m in multipliers) {
            if (m < 2.0) count++ else break
        }
        return count
    }

    private fun computeMaxLowStreak(multipliers: List<Double>): Int {
        var maxStreak = 0
        var current = 0
        for (m in multipliers) {
            if (m < 2.0) {
                current++
                if (current > maxStreak) maxStreak = current
            } else {
                current = 0
            }
        }
        return maxStreak
    }

    private fun computeMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 1.85
        val sorted = values.sorted()
        val mid = sorted.size / 2
        val med = if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        } else {
            sorted[mid]
        }
        return roundToTwoDecimals(med)
    }

    private fun computeVolatilityScore(values: List<Double>): Int {
        if (values.size < 2) return 38
        val capped = values.map { min(it, 20.0) }
        val mean = capped.average()
        val variance = capped.map { (it - mean) * (it - mean) }.average()
        val stdDev = sqrt(variance)
        return (15 + (stdDev * 14.0)).roundToInt().coerceIn(12, 98)
    }

    fun roundToTwoDecimals(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0

    fun formatMultiplier(value: Double): String =
        String.format(Locale.US, "%.2fx", value)

    fun formatUgx(amount: Double): String {
        val formatter = NumberFormat.getIntegerInstance(Locale.US)
        val rounded = amount.roundToInt()
        val prefix = if (rounded < 0) "-UGX " else "UGX "
        return "$prefix${formatter.format(kotlin.math.abs(rounded))}"
    }
}

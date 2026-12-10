package com.example

import com.example.data.local.RoundRecordEntity
import com.example.domain.PredictorEngine
import com.example.domain.RiskProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PredictorEngineTest {

    @Test
    fun crashMultiplier_staysWithinValidBounds() {
        val random = Random(42)
        repeat(200) {
            val crash = PredictorEngine.generateCrashMultiplier(random)
            assertTrue("Expected >= 1.00, got $crash", crash >= 1.00)
            assertTrue("Expected <= 150.00, got $crash", crash <= 150.00)
        }
    }

    @Test
    fun computePredictionSignal_respectsRiskProfileCorridor() {
        val recent = listOf(1.15, 1.42, 1.88, 1.05, 2.30, 1.65)
        RiskProfile.entries.forEach { profile ->
            val signal = PredictorEngine.computePredictionSignal(recent, profile, signalIndex = 2L)
            assertTrue(signal.predictedTarget >= profile.minTarget)
            assertTrue(signal.predictedTarget <= profile.maxTarget)
            assertTrue(signal.safeExitFloor <= signal.predictedTarget)
            assertTrue(signal.stretchCeiling >= signal.predictedTarget)
            assertTrue(signal.floorSurvivalPercent in 1..97)
        }
    }

    @Test
    fun verifyProvablyFairSeed_isDeterministicAndValid() {
        val first = PredictorEngine.verifyProvablyFairSeed("server-seed-xyz", "client-abc")
        val second = PredictorEngine.verifyProvablyFairSeed("server-seed-xyz", "client-abc")
        assertEquals(first.sha512HexPrefix, second.sha512HexPrefix)
        assertEquals(first.crashMultiplier, second.crashMultiplier, 0.001)
        assertTrue(first.crashMultiplier >= 1.00)
        assertEquals(16, first.sha512HexPrefix.length)
    }

    @Test
    fun computeAnalyticsSummary_calculatesStreaksAndHitRate() {
        val records = listOf(
            RoundRecordEntity(id = 1, multiplier = 1.30, predictedTarget = 1.80, riskProfile = "BALANCED", hitPrediction = false, source = "MANUAL"),
            RoundRecordEntity(id = 2, multiplier = 1.75, predictedTarget = 1.70, riskProfile = "BALANCED", hitPrediction = true, source = "SIMULATED"),
            RoundRecordEntity(id = 3, multiplier = 12.40, predictedTarget = 2.10, riskProfile = "BALANCED", hitPrediction = true, source = "SIMULATED")
        )
        val summary = PredictorEngine.computeAnalyticsSummary(records)
        assertEquals(3, summary.totalRounds)
        assertEquals(2, summary.currentLowStreak)
        assertEquals(2, summary.roundsSinceTenX)
        assertEquals(67, summary.predictionHitRatePercent)
        assertEquals(12.40, summary.peakMultiplier, 0.001)
    }

    @Test
    fun monteCarloSimulation_producesExpectedCurveLength() {
        val result = PredictorEngine.runMonteCarloSimulation(
            startingBankroll = 50_000.0,
            stakePerRound = 2_000.0,
            targetMultiplier = 2.00,
            rounds = 20,
            random = Random(99)
        )
        assertEquals(21, result.equityCurve.size)
        assertEquals(20, result.wins + result.losses)
    }

    @Test
    fun computeAnalyticsSummary_buildsTrendsAndProbabilityGraph() {
        val records = listOf(
            RoundRecordEntity(id = 4, multiplier = 4.00, predictedTarget = 2.00, riskProfile = "BALANCED", hitPrediction = true, source = "MANUAL"),
            RoundRecordEntity(id = 3, multiplier = 2.00, predictedTarget = 1.80, riskProfile = "BALANCED", hitPrediction = true, source = "MANUAL"),
            RoundRecordEntity(id = 2, multiplier = 1.20, predictedTarget = 1.50, riskProfile = "CONSERVATIVE", hitPrediction = false, source = "SIMULATED"),
            RoundRecordEntity(id = 1, multiplier = 1.60, predictedTarget = 1.60, riskProfile = "BALANCED", hitPrediction = true, source = "SIMULATED")
        )
        val summary = PredictorEngine.computeAnalyticsSummary(records)

        assertEquals(4, summary.trendPoints.size)
        // Oldest first: 1.60 -> 1.20 -> 2.00 -> 4.00
        assertEquals(1.60, summary.trendPoints[0].multiplier, 0.001)
        assertEquals(4.00, summary.trendPoints[3].multiplier, 0.001)
        assertEquals(2.20, summary.trendPoints[3].rollingAverage, 0.001)

        assertEquals(6, summary.probabilityBuckets.size)
        val twoXBucket = summary.probabilityBuckets.first { it.threshold == 2.00 }
        assertEquals(50, twoXBucket.observedOddsPercent) // 2 of 4 rounds >= 2.00x
        assertEquals(49, twoXBucket.theoreticalOddsPercent)

        assertEquals(5, summary.crashBands.size)
        assertEquals(4, summary.crashBands.sumOf { it.count })
        assertTrue(summary.geometricMeanMultiplier in 1.5..2.5)
    }
}

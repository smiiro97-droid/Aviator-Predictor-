package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.CrashBandBucket
import com.example.domain.MultiplierTier
import com.example.domain.PredictorEngine
import com.example.domain.ProbabilityPoint
import com.example.domain.TrendDataPoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import kotlin.math.ln

@Composable
fun HistoricalTrendLineChart(
    points: List<TrendDataPoint>,
    overallAverage: Double,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    val latestPoint = points.lastOrNull()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Legend + Live Head Readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendDot(color = cockpitColors.flightTrail, label = "Crash")
                ChartLegendDot(color = cockpitColors.telemetryCyan, label = "5R Avg")
                ChartLegendDot(color = cockpitColors.highTier, label = "Mean")
            }

            if (latestPoint != null) {
                Text(
                    text = "5R Avg ${PredictorEngine.formatMultiplier(latestPoint.rollingAverage)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = cockpitColors.telemetryCyan
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .testTag("historical_trend_canvas")
            ) {
                if (points.isEmpty()) return@Canvas

                val w = size.width
                val h = size.height
                val leftPad = 4.dp.toPx()
                val rightPad = 4.dp.toPx()
                val topPad = 12.dp.toPx()
                val bottomPad = 12.dp.toPx()
                val plotW = (w - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)

                val maxScale = 25.0
                val maxLog = ln(maxScale)
                fun yForMultiplier(m: Double): Float {
                    val norm = (ln(m.coerceIn(1.0, maxScale)) / maxLog).toFloat()
                    return topPad + plotH * (1f - norm)
                }

                // Reference guide lines (1.5x, 2.0x, 5.0x, 10.0x)
                val guides = listOf(1.5, 2.0, 5.0, 10.0)
                guides.forEach { ref ->
                    val y = yForMultiplier(ref)
                    drawLine(
                        color = if (ref == 2.0) {
                            cockpitColors.telemetryCyan.copy(alpha = 0.35f)
                        } else {
                            cockpitColors.radarGrid.copy(alpha = 0.45f)
                        },
                        start = Offset(leftPad, y),
                        end = Offset(w - rightPad, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                }

                // Overall average crash baseline
                if (overallAverage >= 1.0) {
                    val avgY = yForMultiplier(overallAverage)
                    drawLine(
                        color = cockpitColors.highTier.copy(alpha = 0.7f),
                        start = Offset(leftPad, avgY),
                        end = Offset(w - rightPad, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    )
                }

                val count = points.size
                fun xForIndex(i: Int): Float {
                    return if (count == 1) leftPad + plotW / 2f
                    else leftPad + (i.toFloat() / (count - 1).toFloat()) * plotW
                }

                val crashPath = Path()
                val fillPath = Path()
                val rollingPath = Path()

                points.forEachIndexed { idx, pt ->
                    val x = xForIndex(idx)
                    val y = yForMultiplier(pt.multiplier)
                    val yAvg = yForMultiplier(pt.rollingAverage)

                    if (idx == 0) {
                        crashPath.moveTo(x, y)
                        fillPath.moveTo(x, topPad + plotH)
                        fillPath.lineTo(x, y)
                        rollingPath.moveTo(x, yAvg)
                    } else {
                        crashPath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                        rollingPath.lineTo(x, yAvg)
                    }
                    if (idx == count - 1) {
                        fillPath.lineTo(x, topPad + plotH)
                        fillPath.close()
                    }
                }

                if (count >= 2) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                cockpitColors.flightTrail.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            startY = topPad,
                            endY = topPad + plotH
                        )
                    )
                    drawPath(
                        path = crashPath,
                        color = cockpitColors.flightTrail.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = rollingPath,
                        color = cockpitColors.telemetryCyan,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Round dots color-coded by multiplier tier
                val dotRadius = if (count > 35) 2.5.dp.toPx() else 3.5.dp.toPx()
                points.forEachIndexed { idx, pt ->
                    val cx = xForIndex(idx)
                    val cy = yForMultiplier(pt.multiplier)
                    val tierColor = when (MultiplierTier.fromMultiplier(pt.multiplier)) {
                        MultiplierTier.LOW_BLUE -> cockpitColors.lowTier
                        MultiplierTier.MID_PURPLE -> cockpitColors.midTier
                        MultiplierTier.HIGH_GOLD -> cockpitColors.highTier
                    }
                    drawCircle(
                        color = tierColor,
                        radius = dotRadius,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Right-edge Y-axis guide labels
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .height(180.dp)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "10x+",
                    style = MaterialTheme.typography.labelSmall,
                    color = cockpitColors.highTier.copy(alpha = 0.85f)
                )
                Text(
                    text = "2.0x",
                    style = MaterialTheme.typography.labelSmall,
                    color = cockpitColors.telemetryCyan.copy(alpha = 0.85f)
                )
                Text(
                    text = "1.0x",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
fun StatisticalProbabilityChart(
    buckets: List<ProbabilityPoint>,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = cockpitColors.hitPositive, label = "Observed ≥")
            ChartLegendDot(color = cockpitColors.lowTier, label = "Below Exp.")
            ChartLegendDot(color = cockpitColors.telemetryCyan, label = "Theoretical Curve")
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .testTag("probability_curve_canvas")
        ) {
            if (buckets.isEmpty()) return@Canvas

            val w = size.width
            val h = size.height
            val topPad = 12.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
            val slotW = w / buckets.size.toFloat()
            val barW = (slotW * 0.48f).coerceAtLeast(14.dp.toPx())

            // Horizontal probability gridlines (25%, 50%, 75%, 100%)
            listOf(25, 50, 75, 100).forEach { pct ->
                val y = topPad + plotH * (1f - pct / 100f)
                drawLine(
                    color = cockpitColors.radarGrid.copy(alpha = 0.4f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            // Observed probability bars
            buckets.forEachIndexed { idx, bucket ->
                val obsRatio = (bucket.observedOddsPercent / 100f).coerceIn(0f, 1f)
                val barH = (obsRatio * plotH).coerceAtLeast(4.dp.toPx())
                val x = idx * slotW + (slotW - barW) / 2f
                val y = topPad + plotH - barH

                val barColor = if (bucket.observedOddsPercent >= bucket.theoreticalOddsPercent) {
                    cockpitColors.hitPositive.copy(alpha = 0.85f)
                } else {
                    cockpitColors.lowTier.copy(alpha = 0.8f)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            // Theoretical Pareto survival curve overlaid
            val theoryPath = Path()
            buckets.forEachIndexed { idx, bucket ->
                val cx = idx * slotW + slotW / 2f
                val cy = topPad + plotH * (1f - (bucket.theoreticalOddsPercent / 100f).coerceIn(0f, 1f))
                if (idx == 0) theoryPath.moveTo(cx, cy) else theoryPath.lineTo(cx, cy)
            }

            drawPath(
                path = theoryPath,
                color = cockpitColors.telemetryCyan,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            buckets.forEachIndexed { idx, bucket ->
                val cx = idx * slotW + slotW / 2f
                val cy = topPad + plotH * (1f - (bucket.theoreticalOddsPercent / 100f).coerceIn(0f, 1f))
                drawCircle(
                    color = cockpitColors.radarVoid,
                    radius = 5.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = cockpitColors.telemetryCyan,
                    radius = 3.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        // Labels & Observed vs Theoretical % Readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEach { bucket ->
                val isHot = bucket.observedOddsPercent >= bucket.theoreticalOddsPercent
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${bucket.observedOddsPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (isHot) cockpitColors.hitPositive else cockpitColors.lowTier,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "exp ${bucket.theoreticalOddsPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun CrashBandDistributionCard(
    bands: List<CrashBandBucket>,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Crash-Point Density vs Theoretical Odds",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            bands.forEachIndexed { index, band ->
                val barColor = when (index) {
                    0, 1 -> cockpitColors.lowTier
                    2 -> cockpitColors.midTier
                    3 -> cockpitColors.telemetryCyan
                    else -> cockpitColors.highTier
                }
                val animatedFraction by animateFloatAsState(
                    targetValue = (band.observedPercent / 100f).coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 350),
                    label = "band_$index"
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = band.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${band.observedPercent}% (${band.count}) • exp ${band.expectedPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.MultiplierTier
import com.example.domain.PredictorEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.FlightPhase
import kotlin.math.atan2
import kotlin.math.pow

@Composable
fun FlightRadarDisplay(
    flightPhase: FlightPhase,
    predictedTarget: Double,
    volatilityScore: Int,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current

    val targetProgress = when (flightPhase) {
        is FlightPhase.Standby -> 0.28f
        is FlightPhase.Ascending -> flightPhase.progress.coerceIn(0.05f, 0.94f)
        is FlightPhase.Crashed -> 0.88f
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "flight_progress"
    )

    val isHit = when (flightPhase) {
        is FlightPhase.Ascending -> flightPhase.targetCleared
        is FlightPhase.Crashed -> flightPhase.hitPredictedTarget
        FlightPhase.Standby -> false
    }

    val curveColor by animateColorAsState(
        targetValue = when {
            flightPhase is FlightPhase.Crashed && !flightPhase.hitPredictedTarget -> cockpitColors.flightTrail
            isHit -> cockpitColors.hitPositive
            flightPhase is FlightPhase.Standby -> cockpitColors.telemetryCyan
            else -> cockpitColors.flightTrail
        },
        label = "curve_color"
    )

    val statusText = when (flightPhase) {
        FlightPhase.Standby -> stringResource(R.string.status_standby)
        is FlightPhase.Ascending -> stringResource(R.string.status_in_flight)
        is FlightPhase.Crashed -> stringResource(R.string.status_flew_away)
    }

    val mainReadout = when (flightPhase) {
        FlightPhase.Standby -> PredictorEngine.formatMultiplier(predictedTarget)
        is FlightPhase.Ascending -> PredictorEngine.formatMultiplier(flightPhase.currentMultiplier)
        is FlightPhase.Crashed -> PredictorEngine.formatMultiplier(flightPhase.finalMultiplier)
    }

    val subReadout = when (flightPhase) {
        FlightPhase.Standby -> "Target Radar Lock"
        is FlightPhase.Ascending -> if (flightPhase.targetCleared) "Target Cleared (${PredictorEngine.formatMultiplier(predictedTarget)})" else "Climbing to ${PredictorEngine.formatMultiplier(predictedTarget)}"
        is FlightPhase.Crashed -> if (flightPhase.hitPredictedTarget) "Target ${PredictorEngine.formatMultiplier(predictedTarget)} Hit" else "Closed Under ${PredictorEngine.formatMultiplier(predictedTarget)}"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .testTag("flight_radar_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Generated radar cockpit backdrop blended softly behind canvas telemetry
            Image(
                painter = painterResource(id = R.drawable.img_radar_cockpit_banner),
                contentDescription = stringResource(R.string.cd_cockpit_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.24f)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                cockpitColors.radarVoid.copy(alpha = 0.55f),
                                cockpitColors.radarVoid.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Custom animated exponential trajectory & radar grid
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                val w = size.width
                val h = size.height
                val gridColor = cockpitColors.radarGrid.copy(alpha = 0.4f)

                // Horizontal & vertical radar altitude grid lines
                for (i in 1..3) {
                    val y = h * (i / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                for (i in 1..4) {
                    val x = w * (i / 5f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.25f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Target threshold dashed line
                val targetY = h * 0.36f
                drawLine(
                    color = cockpitColors.telemetryCyan.copy(alpha = 0.65f),
                    start = Offset(0f, targetY),
                    end = Offset(w, targetY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )

                // Flight exponential curve path
                val endX = w * animatedProgress
                val startY = h * 0.92f
                val maxClimb = h * 0.78f
                val curvePath = Path().apply {
                    moveTo(0f, startY)
                    val segments = 36
                    for (s in 1..segments) {
                        val t = s / segments.toFloat()
                        val x = endX * t
                        val y = startY - maxClimb * (t * animatedProgress).pow(1.65f)
                        lineTo(x, y)
                    }
                }

                val endY = startY - maxClimb * animatedProgress.pow(1.65f)
                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(endX, startY)
                    lineTo(0f, startY)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            curveColor.copy(alpha = 0.32f),
                            Color.Transparent
                        ),
                        startY = endY,
                        endY = startY
                    )
                )

                drawPath(
                    path = curvePath,
                    color = curveColor,
                    style = Stroke(
                        width = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Plane nose & radar beacon at curve tip
                val prevT = (animatedProgress - 0.05f).coerceAtLeast(0f)
                val prevX = w * prevT
                val prevY = startY - maxClimb * prevT.pow(1.65f)
                val angleDeg = Math.toDegrees(
                    atan2((endY - prevY).toDouble(), (endX - prevX).coerceAtLeast(1f).toDouble())
                ).toFloat()

                drawCircle(
                    color = curveColor.copy(alpha = 0.28f),
                    radius = 16.dp.toPx(),
                    center = Offset(endX, endY)
                )

                rotate(degrees = angleDeg, pivot = Offset(endX, endY)) {
                    val jetPath = Path().apply {
                        moveTo(endX + 12.dp.toPx(), endY)
                        lineTo(endX - 9.dp.toPx(), endY - 7.dp.toPx())
                        lineTo(endX - 4.dp.toPx(), endY)
                        lineTo(endX - 9.dp.toPx(), endY + 7.dp.toPx())
                        close()
                    }
                    drawPath(path = jetPath, color = Color.White)
                }
            }

            // Top telemetry badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = curveColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, curveColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(curveColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = curveColor
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = "VOL $volatilityScore/100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Center-left large tabular multiplier readout
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp, top = 8.dp)
            ) {
                Text(
                    text = mainReadout,
                    style = MaterialTheme.typography.displayLarge,
                    color = if (flightPhase is FlightPhase.Crashed && !flightPhase.hitPredictedTarget) {
                        cockpitColors.flightTrail
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FlightTakeoff,
                        contentDescription = null,
                        tint = curveColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = subReadout,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MultiplierChip(
    multiplier: Double,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    val tier = MultiplierTier.fromMultiplier(multiplier)
    val (fgColor, bgColor) = when (tier) {
        MultiplierTier.LOW_BLUE -> cockpitColors.lowTier to cockpitColors.lowTierSoft
        MultiplierTier.MID_PURPLE -> cockpitColors.midTier to cockpitColors.midTierSoft
        MultiplierTier.HIGH_GOLD -> cockpitColors.highTier to cockpitColors.highTierSoft
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = PredictorEngine.formatMultiplier(multiplier),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = fgColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun MethodologyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.methodology_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.methodology_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("methodology_dismiss_button")
            ) {
                Text(text = stringResource(R.string.btn_got_it))
            }
        }
    )
}

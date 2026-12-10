package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PredictorEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.AviatorUiState
import kotlin.math.roundToInt

@Composable
fun StrategyCalculatorScreen(
    uiState: AviatorUiState,
    onUpdateStrategy: (Double, Double, Double) -> Unit,
    onRunMonteCarlo: () -> Unit,
    onServerSeedChange: (String) -> Unit,
    onClientSeedChange: (String) -> Unit,
    onLoadSampleSeeds: () -> Unit,
    onVerifySeeds: () -> Unit,
    onNavigateToVip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    val prefs = uiState.preferences
    val scrollState = rememberScrollState()

    val winOdds = PredictorEngine.survivalProbabilityPercent(prefs.customCashoutTarget)
    val fiveLossStreakProb = PredictorEngine.streakLossProbabilityPercent(prefs.customCashoutTarget, 5)
    val grossReturnUgx = prefs.baseStakeUgx * prefs.customCashoutTarget
    val netProfitUgx = grossReturnUgx - prefs.baseStakeUgx

    // Dual-bet split exit (65% covers floor, 35% rides target)
    val floorTarget = uiState.activeSignal.safeExitFloor
    val splitBetOne = (prefs.baseStakeUgx * 0.65).roundToInt().toDouble()
    val splitBetTwo = (prefs.baseStakeUgx - splitBetOne)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.strategy_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Virtual UGX risk sizing, split-exit planner & SHA-512 verifier",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // UGX Risk & Split-Exit Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "UGX Bankroll & Exit Simulator",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    // Virtual Bankroll Slider
                    SliderMetricRow(
                        title = "Virtual Bankroll",
                        valueText = PredictorEngine.formatUgx(prefs.virtualBankrollUgx),
                        value = prefs.virtualBankrollUgx.toFloat(),
                        range = 10_000f..500_000f,
                        onValueChange = { newBankroll ->
                            val snapped = (newBankroll / 5_000f).roundToInt() * 5_000.0
                            onUpdateStrategy(snapped, prefs.baseStakeUgx, prefs.customCashoutTarget)
                        },
                        testTag = "bankroll_slider"
                    )

                    // Base Stake Unit Slider
                    SliderMetricRow(
                        title = "Unit Stake",
                        valueText = PredictorEngine.formatUgx(prefs.baseStakeUgx),
                        value = prefs.baseStakeUgx.toFloat(),
                        range = 500f..50_000f,
                        onValueChange = { newStake ->
                            val snapped = (newStake / 500f).roundToInt() * 500.0
                            onUpdateStrategy(prefs.virtualBankrollUgx, snapped, prefs.customCashoutTarget)
                        },
                        testTag = "stake_slider"
                    )

                    // Target Cashout Multiplier Slider
                    SliderMetricRow(
                        title = "Auto-Exit Target",
                        valueText = PredictorEngine.formatMultiplier(prefs.customCashoutTarget),
                        value = prefs.customCashoutTarget.toFloat(),
                        range = 1.20f..15.00f,
                        onValueChange = { newTarget ->
                            val snapped = PredictorEngine.roundToTwoDecimals(newTarget.toDouble())
                            onUpdateStrategy(prefs.virtualBankrollUgx, prefs.baseStakeUgx, snapped)
                        },
                        testTag = "target_slider"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StrategyStatBox(
                            label = "Hit Odds",
                            value = "$winOdds%",
                            subtext = "5-loss risk: $fiveLossStreakProb%",
                            accent = cockpitColors.telemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                        StrategyStatBox(
                            label = "Net / Hit",
                            value = PredictorEngine.formatUgx(netProfitUgx),
                            subtext = "Return ${PredictorEngine.formatUgx(grossReturnUgx)}",
                            accent = cockpitColors.hitPositive,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Split-Exit Guidance Box
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Dual-Exit Split Allocation",
                                style = MaterialTheme.typography.labelLarge,
                                color = cockpitColors.highTier
                            )
                            Text(
                                text = "Slot 1: ${PredictorEngine.formatUgx(splitBetOne)} @ ${PredictorEngine.formatMultiplier(floorTarget)} (shield)  •  Slot 2: ${PredictorEngine.formatUgx(splitBetTwo)} @ ${PredictorEngine.formatMultiplier(prefs.customCashoutTarget)} (upside)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onRunMonteCarlo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_monte_carlo_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.btn_run_monte_carlo))
                    }

                    uiState.monteCarloResult?.let { result ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("monte_carlo_result_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Net: ${PredictorEngine.formatUgx(result.netChangeUnits)}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (result.netChangeUnits >= 0) cockpitColors.hitPositive else cockpitColors.flightTrail
                                    )
                                    Text(
                                        text = "${result.wins}W / ${result.losses}L • DD ${result.maxDrawdownPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                EquityCurveCanvas(
                                    points = result.equityCurve,
                                    baseline = prefs.virtualBankrollUgx,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Provably-Fair SHA-512 Seed Verifier Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = cockpitColors.telemetryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Provably-Fair SHA-512 Verifier",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (!uiState.isVipActive) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = cockpitColors.highTierSoft,
                            border = BorderStroke(1.dp, cockpitColors.highTier.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verifier_vip_locked_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkspacePremium,
                                        contentDescription = null,
                                        tint = cockpitColors.highTier,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.vip_locked_verifier_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Button(
                                    onClick = onNavigateToVip,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("verifier_unlock_vip_button")
                                ) {
                                    Text(
                                        text = "Unlock VIP (${PredictorEngine.formatUgx(uiState.paymentConfig.monthlyPriceUgx.toDouble())})"
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Inspect past round fairness after a server reveals its seed. Cryptographic seeds are secret prior to crash, which is why future multipliers remain independent.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = uiState.serverSeedInput,
                            onValueChange = onServerSeedChange,
                            label = { Text("Revealed Server Seed") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("server_seed_input")
                        )

                        OutlinedTextField(
                            value = uiState.clientSeedInput,
                            onValueChange = onClientSeedChange,
                            label = { Text("Combined Client Seeds") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("client_seed_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onLoadSampleSeeds,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sample_seed_button")
                            ) {
                                Text(text = stringResource(R.string.btn_sample_seed))
                            }
                            Button(
                                onClick = onVerifySeeds,
                                enabled = uiState.serverSeedInput.isNotBlank(),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("verify_seed_button")
                            ) {
                                Text(text = stringResource(R.string.btn_verify_seed))
                            }
                        }
                    }

                    uiState.seedVerification?.let { verified ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = cockpitColors.telemetryCyanSoft,
                            border = BorderStroke(1.dp, cockpitColors.telemetryCyan.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verified_seed_result")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "SHA-512: ${verified.sha512HexPrefix}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Verified Round Crash",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = PredictorEngine.formatMultiplier(verified.crashMultiplier),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = cockpitColors.telemetryCyan
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SliderMetricRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StrategyStatBox(
    label: String,
    value: String,
    subtext: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EquityCurveCanvas(
    points: List<Double>,
    baseline: Double,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = (points.minOrNull() ?: 0.0).coerceAtMost(baseline * 0.85)
        val maxVal = (points.maxOrNull() ?: baseline).coerceAtLeast(baseline * 1.15)
        val span = (maxVal - minVal).coerceAtLeast(1.0)
        val w = size.width
        val h = size.height

        val baseY = h - (((baseline - minVal) / span).toFloat() * h)
        drawLine(
            color = cockpitColors.radarGrid,
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 1.dp.toPx()
        )

        val path = Path()
        points.forEachIndexed { idx, v ->
            val x = (idx / (points.size - 1).toFloat()) * w
            val y = h - (((v - minVal) / span).toFloat() * h)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val last = points.last()
        val lineColor = if (last >= baseline) cockpitColors.hitPositive else cockpitColors.flightTrail

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

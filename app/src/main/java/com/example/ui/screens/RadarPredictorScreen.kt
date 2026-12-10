package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PredictorEngine
import com.example.domain.RiskProfile
import com.example.ui.components.FlightRadarDisplay
import com.example.ui.components.MultiplierChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.AviatorUiState
import com.example.ui.viewmodel.FlightPhase

@Composable
fun RadarPredictorScreen(
    uiState: AviatorUiState,
    onSelectRiskProfile: (RiskProfile) -> Unit,
    onRefreshSignal: () -> Unit,
    onToggleLivePulse: () -> Unit,
    onToggleFlight: () -> Unit,
    onMultiplierInputChange: (String) -> Unit,
    onLogMultiplier: (Double?) -> Unit,
    onSimulateBatch: () -> Unit,
    onOpenMethodology: () -> Unit,
    onNavigateToVip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    val scrollState = rememberScrollState()
    val isFlying = uiState.flightPhase is FlightPhase.Ascending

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
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val net = uiState.onlineStatus
                    val subtitleText = if (net.isOnline && net.latencyMs != null) {
                        val eat = net.serverTimeEat?.let { " • $it" } ?: ""
                        "ONLINE • ${net.transportLabel} ${net.latencyMs}ms$eat"
                    } else {
                        stringResource(R.string.radar_subtitle)
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = cockpitColors.telemetryCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isVip = uiState.isVipActive
                    val isLive = isVip && uiState.livePulseEnabled
                    val badgeColor = when {
                        !isVip -> cockpitColors.highTier
                        isLive -> cockpitColors.hitPositive
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        onClick = {
                            if (isVip) onToggleLivePulse() else onNavigateToVip()
                        },
                        shape = CircleShape,
                        color = badgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("live_pulse_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!isVip) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                            }
                            Text(
                                text = when {
                                    !isVip -> "VIP LIVE"
                                    isLive -> "${stringResource(R.string.live_badge)} • ${uiState.nextRefreshSeconds}s"
                                    else -> stringResource(R.string.paused_badge)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenMethodology,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("methodology_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_methodology_info),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Live Radar Trajectory Canvas
            FlightRadarDisplay(
                flightPhase = uiState.flightPhase,
                predictedTarget = uiState.activeSignal.predictedTarget,
                volatilityScore = uiState.activeSignal.volatilityScore
            )

            // Recent Flight Vector Strip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_recent_flights),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.rounds.size} logged",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.rounds.isEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Log rounds below or run a quick batch to calibrate trends.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onSimulateBatch,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_seed_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = stringResource(R.string.btn_simulate_batch))
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("recent_multipliers_row")
                    ) {
                        itemsIndexed(uiState.rounds.take(18)) { index, record ->
                            MultiplierChip(
                                multiplier = record.multiplier,
                                modifier = Modifier.testTag("recent_chip_$index")
                            )
                        }
                    }
                }
            }

            // Prediction Signal Card
            val signal = uiState.activeSignal
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prediction_signal_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = cockpitColors.telemetryCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = signal.regimeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = cockpitColors.telemetryCyan
                            )
                        }
                        Text(
                            text = "${signal.targetSurvivalPercent}% base odds",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (uiState.livePulseEnabled) {
                        LinearProgressIndicator(
                            progress = { (7 - uiState.nextRefreshSeconds).coerceIn(1, 6) / 6f },
                            color = cockpitColors.telemetryCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SignalMetricTile(
                            label = stringResource(R.string.label_safe_floor),
                            value = PredictorEngine.formatMultiplier(signal.safeExitFloor),
                            subtext = "${signal.floorSurvivalPercent}% survival",
                            accent = cockpitColors.hitPositive,
                            modifier = Modifier.weight(1f)
                        )
                        SignalMetricTile(
                            label = stringResource(R.string.label_predicted_target),
                            value = PredictorEngine.formatMultiplier(signal.predictedTarget),
                            subtext = signal.riskProfile.displayName,
                            accent = cockpitColors.telemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                        SignalMetricTile(
                            label = stringResource(R.string.label_stretch_ceiling),
                            value = PredictorEngine.formatMultiplier(signal.stretchCeiling),
                            subtext = "Extended",
                            accent = cockpitColors.highTier,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = signal.rationale,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = stringResource(R.string.independent_caption),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }

            // Risk Profile Selector + Primary Flight Actions
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.label_risk_profile),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RiskProfile.entries.forEach { profile ->
                        val isLocked = profile == RiskProfile.HIGH_ALTITUDE && !uiState.isVipActive
                        val selected = uiState.preferences.riskProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (isLocked) onNavigateToVip() else onSelectRiskProfile(profile)
                            },
                            leadingIcon = if (isLocked) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "VIP required",
                                        tint = cockpitColors.highTier,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = profile.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cockpitColors.telemetryCyanSoft,
                                selectedLabelColor = cockpitColors.telemetryCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("risk_chip_${profile.name.lowercase()}")
                        )
                    }
                }

                if (!uiState.isVipActive) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = cockpitColors.highTierSoft,
                        border = BorderStroke(1.dp, cockpitColors.highTier.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radar_vip_upsell_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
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
                                    text = stringResource(R.string.vip_locked_radar_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onNavigateToVip,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("radar_unlock_vip_button")
                            ) {
                                Text("Unlock VIP")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshSignal,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("generate_signal_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.btn_generate_signal))
                    }

                    Button(
                        onClick = onToggleFlight,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFlying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(52.dp)
                            .testTag("simulate_flight_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = if (isFlying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFlying) {
                                stringResource(R.string.btn_stop_flight)
                            } else {
                                stringResource(R.string.btn_simulate_flight)
                            }
                        )
                    }
                }
            }

            // Fast Observed Multiplier Logger
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_log_multiplier),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.multiplierInput,
                            onValueChange = onMultiplierInputChange,
                            placeholder = { Text(text = stringResource(R.string.hint_multiplier_input)) },
                            singleLine = true,
                            isError = uiState.inputError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { onLogMultiplier(null) }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("multiplier_input_field")
                        )

                        Button(
                            onClick = { onLogMultiplier(null) },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("log_round_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.btn_log_round))
                        }
                    }

                    if (uiState.inputError != null) {
                        Text(
                            text = uiState.inputError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Quick 1-Tap Observed Multiplier Presets
                    val presets = listOf(1.15, 1.45, 2.05, 3.40, 10.00)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(presets) { idx, value ->
                            FilledTonalButton(
                                onClick = { onLogMultiplier(value) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_log_preset_$idx")
                            ) {
                                Text(
                                    text = "+${PredictorEngine.formatMultiplier(value)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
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
private fun SignalMetricTile(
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

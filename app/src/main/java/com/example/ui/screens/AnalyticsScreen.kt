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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RoundRecordEntity
import com.example.domain.PredictorEngine
import com.example.ui.components.CrashBandDistributionCard
import com.example.ui.components.HistoricalTrendLineChart
import com.example.ui.components.MultiplierChip
import com.example.ui.components.StatisticalProbabilityChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.AnalyticsSourceFilter
import com.example.ui.viewmodel.AnalyticsWindow
import com.example.ui.viewmodel.AviatorUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsScreen(
    uiState: AviatorUiState,
    onSimulateBatch: () -> Unit,
    onToggleLiveStream: () -> Unit,
    onSelectWindow: (AnalyticsWindow) -> Unit,
    onSelectSourceFilter: (AnalyticsSourceFilter) -> Unit,
    onDeleteRound: (Long) -> Unit,
    onClearAll: () -> Unit,
    onNavigateToVip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.analytics
    val cockpitColors = LocalCockpitColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("analytics_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Real-Time Stream Badge & Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.analytics_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val netText = uiState.onlineStatus.latencyMs?.let { " • ${it}ms" } ?: ""
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.analyticsLiveStream) cockpitColors.hitPositive
                                            else cockpitColors.telemetryCyan
                                        )
                                )
                                Text(
                                    text = "${summary.totalRounds} rounds analyzed$netText",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val streamColor = if (uiState.analyticsLiveStream) {
                                cockpitColors.hitPositive
                            } else {
                                cockpitColors.telemetryCyan
                            }
                            Surface(
                                onClick = onToggleLiveStream,
                                shape = CircleShape,
                                color = streamColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, streamColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("analytics_stream_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.analyticsLiveStream) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = streamColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (uiState.analyticsLiveStream) "Live On" else "Stream",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = streamColor
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = onSimulateBatch,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("analytics_simulate_batch_button")
                            ) {
                                Text(text = stringResource(R.string.btn_simulate_batch))
                            }

                            if (uiState.rounds.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearAll,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("analytics_clear_button")
                                ) {
                                    Text(text = stringResource(R.string.btn_clear_log))
                                }
                            }
                        }
                    }

                    // Window & Source Filter Bar
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(AnalyticsWindow.entries) { window ->
                            val selected = uiState.analyticsWindow == window
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectWindow(window) },
                                label = { Text(window.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cockpitColors.telemetryCyanSoft,
                                    selectedLabelColor = cockpitColors.telemetryCyan
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("window_chip_${window.name.lowercase()}")
                            )
                        }

                        items(AnalyticsSourceFilter.entries) { filter ->
                            val selected = uiState.analyticsSourceFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSourceFilter(filter) },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cockpitColors.highTierSoft,
                                    selectedLabelColor = cockpitColors.highTier
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("source_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (uiState.filteredRounds.isEmpty()) {
                item {
                    EmptyTelemetryCard(
                        hasAnyRounds = uiState.rounds.isNotEmpty(),
                        onSimulateBatch = onSimulateBatch,
                        onStartStream = onToggleLiveStream
                    )
                }
            } else {
                // Average Crash Points & Statistical KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "Mean Crash Point",
                                value = PredictorEngine.formatMultiplier(summary.averageMultiplier),
                                subtext = "Last 10: ${PredictorEngine.formatMultiplier(summary.last10Average)}",
                                accent = cockpitColors.telemetryCyan,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "Median / Geo Mean",
                                value = PredictorEngine.formatMultiplier(summary.medianMultiplier),
                                subtext = "Geo ${PredictorEngine.formatMultiplier(summary.geometricMeanMultiplier)}",
                                accent = cockpitColors.midTier,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "Target Hit Rate",
                                value = "${summary.predictionHitRatePercent}%",
                                subtext = "${summary.evaluatedPredictions} evaluated",
                                accent = cockpitColors.hitPositive,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "Peak / 25R Avg",
                                value = PredictorEngine.formatMultiplier(summary.peakMultiplier),
                                subtext = "25R ${PredictorEngine.formatMultiplier(summary.last25Average)}",
                                accent = cockpitColors.highTier,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "Current <2x Streak",
                                value = "${summary.currentLowStreak}",
                                subtext = "Max streak: ${summary.maxLowStreak}",
                                accent = cockpitColors.lowTier,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "10x+ Distance",
                                value = "${summary.roundsSinceTenX}R",
                                subtext = "10x+ share: ${summary.highTierPercent}%",
                                accent = cockpitColors.flightTrail,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Historical Multiplier Trend & Rolling Average Crash Point Graph
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("historical_trend_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Historical Multiplier Trends",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Chronological crash points vs 5-round rolling average (log scale)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HistoricalTrendLineChart(
                                points = summary.trendPoints,
                                overallAverage = summary.averageMultiplier
                            )
                        }
                    }
                }

                // Statistical Probability Survival Curve (Observed vs Theoretical)
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("statistical_probability_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Statistical Probability Graph",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Observed round survival rate vs theoretical 97% RTP curve",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            StatisticalProbabilityChart(buckets = summary.probabilityBuckets)
                        }
                    }
                }

                // Crash-Point Density Distribution
                item {
                    CrashBandDistributionCard(bands = summary.crashBands)
                }

                if (!uiState.isVipActive) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = cockpitColors.highTierSoft,
                            border = BorderStroke(1.dp, cockpitColors.highTier.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analytics_vip_upsell_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkspacePremium,
                                        contentDescription = null,
                                        tint = cockpitColors.highTier,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Unlock VIP Signals & SHA-512",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = "Stratosphere targets & Auto-Pulse for ${PredictorEngine.formatUgx(uiState.paymentConfig.monthlyPriceUgx.toDouble())}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = onNavigateToVip,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("analytics_unlock_vip_button")
                                ) {
                                    Text("VIP")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Flight Log (${uiState.filteredRounds.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(uiState.filteredRounds.take(50), key = { it.id }) { record ->
                    RoundHistoryItem(
                        record = record,
                        onDelete = { onDeleteRound(record.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTelemetryCard(
    hasAnyRounds: Boolean,
    onSimulateBatch: () -> Unit,
    onStartStream: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Analytics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = if (hasAnyRounds) "No Rounds Match This Filter" else stringResource(R.string.empty_rounds_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.empty_rounds_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onStartStream,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_start_stream_button")
                ) {
                    Text("Live Stream")
                }
                Button(
                    onClick = onSimulateBatch,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_simulate_batch_button")
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.btn_simulate_batch))
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RoundHistoryItem(
    record: RoundRecordEntity,
    onDelete: () -> Unit
) {
    val cockpitColors = LocalCockpitColors.current
    val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val timeText = timeFormatter.format(Date(record.timestampMillis))

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("round_item_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                MultiplierChip(multiplier = record.multiplier)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val targetText = record.predictedTarget?.let {
                        "Target ${PredictorEngine.formatMultiplier(it)}"
                    } ?: "Observed"
                    val statusLabel = when (record.hitPrediction) {
                        true -> "HIT"
                        false -> "MISSED"
                        null -> "LOGGED"
                    }
                    val statusColor = when (record.hitPrediction) {
                        true -> cockpitColors.hitPositive
                        false -> cockpitColors.flightTrail
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                        Text(
                            text = targetText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${record.source} • $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_round_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_round),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

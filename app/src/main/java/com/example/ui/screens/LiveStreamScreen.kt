package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AlertSeverity
import com.example.engine.IdsEngineType
import com.example.engine.SimulatedIdsLog
import com.example.engine.StreamSpeed
import com.example.ui.components.SeverityBadge
import com.example.ui.components.formatTimestampFull
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.severityAccentColor
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataLine
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SeverityHigh
import com.example.ui.theme.SeverityLow
import com.example.ui.theme.SeverityMedium
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryIndigo
import kotlinx.coroutines.launch

@Composable
fun LiveStreamScreen(
    logs: List<SimulatedIdsLog>,
    isRunning: Boolean,
    speed: StreamSpeed,
    notifyOnCritical: Boolean,
    onToggleRunning: () -> Unit,
    onSelectSpeed: (StreamSpeed) -> Unit,
    onInjectBurst: () -> Unit,
    onToggleNotifyOnCritical: () -> Unit,
    onClearLogs: () -> Unit,
    onPromoteToAlerts: (SimulatedIdsLog) -> Unit,
    onDismissLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEngine by remember { mutableStateOf<IdsEngineType?>(null) }
    var selectedSeverity by remember { mutableStateOf<AlertSeverity?>(null) }
    var inspectedLog by remember { mutableStateOf<SimulatedIdsLog?>(null) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val isScrolledDown by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    val filteredLogs = remember(logs, selectedEngine, selectedSeverity) {
        logs.filter { log ->
            val engineOk = selectedEngine == null || log.engine == selectedEngine
            val sevOk = selectedSeverity == null || log.severity == selectedSeverity
            engineOk && sevOk
        }
    }

    val criticalCount = remember(logs) { logs.count { it.severity == AlertSeverity.CRITICAL } }
    val highCount = remember(logs) { logs.count { it.severity == AlertSeverity.HIGH } }
    val mediumCount = remember(logs) { logs.count { it.severity == AlertSeverity.MEDIUM } }
    val lowCount = remember(logs) { logs.count { it.severity == AlertSeverity.LOW } }
    val suricataCount = remember(logs) { logs.count { it.engine == IdsEngineType.SURICATA } }
    val zeekCount = remember(logs) { logs.count { it.engine == IdsEngineType.ZEEK } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.stream_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LivePulseDot(active = isRunning)
                            Text(
                                text = if (isRunning) {
                                    "LIVE • ${speed.label}/evt • ${logs.size} events"
                                } else {
                                    "PAUSED • ${logs.size} events"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRunning) RadarEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = onToggleNotifyOnCritical,
                            modifier = Modifier.testTag("stream_notify_toggle")
                        ) {
                            Icon(
                                imageVector = if (notifyOnCritical) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                contentDescription = "Toggle critical notifications",
                                tint = if (notifyOnCritical) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClearLogs,
                            enabled = logs.isNotEmpty(),
                            modifier = Modifier.testTag("stream_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear_all),
                                tint = if (logs.isNotEmpty()) SeverityCritical else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Transparent Simulation Mode Indicator Banner
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = SeverityMedium.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SeverityMedium.copy(alpha = 0.40f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = SeverityMedium,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.stream_simulation_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Stream Controls + Speed Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleRunning,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRunning) SignalCyan else RadarEmerald,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stream_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRunning) "Pause Stream" else "Resume Stream")
                            }
                            OutlinedButton(
                                onClick = onInjectBurst,
                                border = BorderStroke(1.dp, SeverityHigh.copy(alpha = 0.65f)),
                                modifier = Modifier.testTag("stream_burst_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = SeverityHigh,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Burst +5", color = SeverityHigh)
                            }
                        }

                        // Speed Chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "STREAM CADENCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StreamSpeed.entries.forEach { option ->
                                    FilterChip(
                                        selected = speed == option,
                                        onClick = { onSelectSpeed(option) },
                                        label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = SignalCyan
                                        ),
                                        modifier = Modifier.testTag("stream_speed_${option.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Severity Distribution Bar + Live Event Timeline Canvas
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SEVERITY DISTRIBUTION",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "SURICATA $suricataCount  •  ZEEK $zeekCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCyan
                            )
                        }

                        SeverityDistributionBar(
                            critical = criticalCount,
                            high = highCount,
                            medium = mediumCount,
                            low = lowCount
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SeverityCountPill("CRIT", criticalCount, SeverityCritical)
                            SeverityCountPill("HIGH", highCount, SeverityHigh)
                            SeverityCountPill("MED", mediumCount, SeverityMedium)
                            SeverityCountPill("LOW", lowCount, SeverityLow)
                        }

                        SeverityTimelineCanvas(logs = logs.take(40).reversed())
                    }
                }
            }

            // Engine & Severity Filter Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedEngine == null,
                            onClick = { selectedEngine = null },
                            label = { Text("All Engines (${logs.size})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SignalCyan
                            ),
                            modifier = Modifier.testTag("stream_filter_engine_all")
                        )
                        FilterChip(
                            selected = selectedEngine == IdsEngineType.SURICATA,
                            onClick = {
                                selectedEngine = if (selectedEngine == IdsEngineType.SURICATA) null else IdsEngineType.SURICATA
                            },
                            label = { Text("Suricata ($suricataCount)", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SignalCyan
                            ),
                            modifier = Modifier.testTag("stream_filter_suricata")
                        )
                        FilterChip(
                            selected = selectedEngine == IdsEngineType.ZEEK,
                            onClick = {
                                selectedEngine = if (selectedEngine == IdsEngineType.ZEEK) null else IdsEngineType.ZEEK
                            },
                            label = { Text("Zeek ($zeekCount)", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TelemetryIndigo.copy(alpha = 0.24f),
                                selectedLabelColor = TelemetryIndigo
                            ),
                            modifier = Modifier.testTag("stream_filter_zeek")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedSeverity == null,
                            onClick = { selectedSeverity = null },
                            label = { Text("All Severity", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.16f),
                                selectedLabelColor = SignalCyan
                            )
                        )
                        AlertSeverity.entries.forEach { sev ->
                            val accent = severityAccentColor(sev)
                            FilterChip(
                                selected = selectedSeverity == sev,
                                onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                                label = { Text(sev.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.22f),
                                    selectedLabelColor = accent
                                ),
                                modifier = Modifier.testTag("stream_filter_sev_${sev.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (logs.isEmpty()) "Stream Buffer Cleared" else "No Logs Match Filters",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (logs.isEmpty()) {
                                    "Resume the stream or tap Burst +5 to generate simulated Suricata and Zeek events."
                                } else {
                                    "Clear the engine or severity filter to view all incoming intrusion logs."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(filteredLogs, key = { _, item -> item.id }) { index, log ->
                    AnimatedVisibility(
                        visible = true,
                        enter = if (index == 0) {
                            fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 }
                        } else {
                            fadeIn(tween(0))
                        }
                    ) {
                        IdsLogCard(
                            log = log,
                            onClick = { inspectedLog = log }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        // Jump to Latest floating pill when scrolled down
        AnimatedVisibility(
            visible = isScrolledDown,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Surface(
                color = SignalCyan,
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clickable {
                        coroutineScope.launch { listState.animateScrollToItem(0) }
                    }
                    .testTag("stream_jump_latest_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Latest Logs",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }

    inspectedLog?.let { current ->
        val latestRef = logs.firstOrNull { it.id == current.id } ?: current
        IdsLogForensicsSheet(
            log = latestRef,
            onDismiss = { inspectedLog = null },
            onPromote = {
                onPromoteToAlerts(latestRef)
            },
            onDismissLog = {
                onDismissLog(latestRef.id)
                inspectedLog = null
            }
        )
    }
}

@Composable
private fun LivePulseDot(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "live_dot")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .alpha(if (active) alpha else 0.45f)
            .clip(CircleShape)
            .background(if (active) RadarEmerald else MaterialTheme.colorScheme.onSurfaceVariant)
    )
}

@Composable
private fun SeverityDistributionBar(
    critical: Int,
    high: Int,
    medium: Int,
    low: Int
) {
    val total = (critical + high + medium + low).coerceAtLeast(1).toFloat()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(ObsidianDeep),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (critical > 0) Box(modifier = Modifier.weight(critical / total).fillMaxHeight().background(SeverityCritical))
        if (high > 0) Box(modifier = Modifier.weight(high / total).fillMaxHeight().background(SeverityHigh))
        if (medium > 0) Box(modifier = Modifier.weight(medium / total).fillMaxHeight().background(SeverityMedium))
        if (low > 0) Box(modifier = Modifier.weight(low / total).fillMaxHeight().background(SeverityLow))
    }
}

@Composable
private fun SeverityCountPill(label: String, count: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label $count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SeverityTimelineCanvas(logs: List<SimulatedIdsLog>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianDeep)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        if (logs.isEmpty()) {
            Text(
                text = "Awaiting simulated events…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Canvas(modifier = Modifier.matchParentSize()) {
                val slots = 40
                val gap = 2.dp.toPx()
                val barW = ((size.width - gap * (slots - 1)) / slots).coerceAtLeast(2.dp.toPx())
                val offsetIndex = (slots - logs.size).coerceAtLeast(0)

                logs.forEachIndexed { idx, log ->
                    val fraction = when (log.severity) {
                        AlertSeverity.CRITICAL -> 1.0f
                        AlertSeverity.HIGH -> 0.74f
                        AlertSeverity.MEDIUM -> 0.48f
                        AlertSeverity.LOW -> 0.28f
                    }
                    val barH = size.height * fraction
                    val x = (offsetIndex + idx) * (barW + gap)
                    val y = size.height - barH
                    drawRoundRect(
                        color = severityAccentColor(log.severity),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun IdsLogCard(
    log: SimulatedIdsLog,
    onClick: () -> Unit
) {
    val accent = severityAccentColor(log.severity)
    val engineColor = if (log.engine == IdsEngineType.SURICATA) SignalCyan else TelemetryIndigo

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ids_log_card_${log.id}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (log.severity == AlertSeverity.CRITICAL) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SeverityBadge(severity = log.severity)
                        Surface(
                            color = engineColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, engineColor.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = log.engine.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = engineColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (log.promotedToAlerts) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Saved to Alerts",
                                tint = RadarEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = formatTimestampShort(log.timestampMs),
                        style = MonoDataLine,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = log.signature,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "${log.srcIp}:${log.srcPort} → ${log.dstIp}:${log.dstPort} • ${log.protocol}",
                    style = MonoDataLine,
                    color = SignalCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${log.logChannel} • ${log.ruleId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = log.action.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (log.action == "blocked" || log.action == "dropped") RadarEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdsLogForensicsSheet(
    log: SimulatedIdsLog,
    onDismiss: () -> Unit,
    onPromote: () -> Unit,
    onDismissLog: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val engineColor = if (log.engine == IdsEngineType.SURICATA) SignalCyan else TelemetryIndigo

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeverityBadge(severity = log.severity)
                Surface(
                    color = engineColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${log.engine.label} • ${log.logChannel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = engineColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = SeverityMedium.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "SIMULATED",
                        style = MaterialTheme.typography.labelSmall,
                        color = SeverityMedium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = log.signature,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = log.category,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            LogDetailRow("Timestamp", formatTimestampFull(log.timestampMs))
            LogDetailRow("Signature / ID", log.ruleId)
            LogDetailRow("Action", log.action.uppercase())
            LogDetailRow("Protocol", log.protocol)
            LogDetailRow("Source", "${log.srcIp}:${log.srcPort}")
            LogDetailRow("Destination", "${log.dstIp}:${log.dstPort}")

            Text(
                text = if (log.engine == IdsEngineType.SURICATA) "RAW EVE-JSON EVENT" else "RAW ZEEK JSON RECORD",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianDeep)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = log.rawJson,
                    style = MonoDataLine,
                    color = engineColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPromote,
                    enabled = !log.promotedToAlerts,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (log.promotedToAlerts) RadarEmerald.copy(alpha = 0.25f) else SignalCyan,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("promote_log_button")
                ) {
                    Icon(
                        imageVector = if (log.promotedToAlerts) Icons.Rounded.CheckCircle else Icons.Rounded.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (log.promotedToAlerts) "Saved to Alerts" else "Save to Alerts")
                }
                OutlinedButton(
                    onClick = onDismissLog,
                    border = BorderStroke(1.dp, SeverityCritical.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("dismiss_log_button")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Dismiss log",
                        tint = SeverityCritical,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(116.dp)
        )
        Text(
            text = value,
            style = MonoDataLine,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.local.DetectionRuleEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.NetworkSnapshot
import com.example.data.model.RuleKey
import com.example.ui.components.AlertRowCard
import com.example.ui.components.RadarEmptyState
import com.example.ui.components.ThreatPulseRing
import com.example.ui.components.ThroughputChartCanvas
import com.example.ui.components.formatBytes
import com.example.ui.components.formatRate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataLine
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SeverityMedium
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryIndigo
import java.util.Locale

@Composable
fun MonitorScreen(
    snapshot: NetworkSnapshot,
    history: List<NetworkSnapshot>,
    alerts: List<AlertEntity>,
    rules: List<DetectionRuleEntity>,
    isEngineActive: Boolean,
    hasNotificationPermission: Boolean,
    onToggleMonitoring: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSelfTestAlert: () -> Unit,
    onOpenLiveStream: () -> Unit,
    onViewAllAlerts: () -> Unit,
    onSelectAlert: (AlertEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val unackedCritical = alerts.count {
        !it.acknowledged && AlertSeverity.fromString(it.severity) == AlertSeverity.CRITICAL
    }
    val unackedHigh = alerts.count {
        !it.acknowledged && AlertSeverity.fromString(it.severity) == AlertSeverity.HIGH
    }
    val rxRuleThreshold = rules.firstOrNull { it.ruleKey == RuleKey.RX_SPIKE.code && it.enabled }?.threshold

    val postureAccent: Color
    val postureTitle: String
    when {
        !isEngineActive -> {
            postureAccent = MaterialTheme.colorScheme.onSurfaceVariant
            postureTitle = stringResource(R.string.status_paused)
        }
        unackedCritical > 0 -> {
            postureAccent = SeverityCritical
            postureTitle = stringResource(R.string.status_critical)
        }
        unackedHigh > 0 || snapshot.isCaptivePortal || snapshot.zScore >= 3.0 -> {
            postureAccent = SeverityMedium
            postureTitle = stringResource(R.string.status_elevated)
        }
        else -> {
            postureAccent = RadarEmerald
            postureTitle = stringResource(R.string.status_monitoring)
        }
    }

    val recentAlerts = alerts.take(4)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Top Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.tagline_soc),
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan
                    )
                }
                Surface(
                    color = if (snapshot.isConnected) RadarEmerald.copy(alpha = 0.14f) else SeverityMedium.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (snapshot.isConnected) RadarEmerald.copy(alpha = 0.45f) else SeverityMedium.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (snapshot.isConnected) RadarEmerald else SeverityMedium)
                        )
                        Text(
                            text = snapshot.transportLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapshot.isConnected) RadarEmerald else SeverityMedium
                        )
                    }
                }
            }
        }

        // Permission callout banner (Android 13+ POST_NOTIFICATIONS)
        if (!hasNotificationPermission) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onRequestNotificationPermission)
                        .testTag("permission_banner_card"),
                    color = SeverityMedium.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SeverityMedium.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = SeverityMedium,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.permission_missing_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.permission_grant),
                            style = MaterialTheme.typography.labelSmall,
                            color = SeverityMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Hero Threat Posture Card with generated dark cyber mesh artwork
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_network_hero)
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, postureAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_network_hero,
                    contentDescription = stringResource(R.string.cd_hero_bg),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ObsidianDeep.copy(alpha = 0.90f),
                                    ObsidianCanvas.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ThreatPulseRing(accentColor = postureAccent, isPulsing = isEngineActive)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = postureTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = postureAccent
                            )
                            Text(
                                text = if (unackedCritical + unackedHigh > 0) {
                                    "$unackedCritical critical • $unackedHigh high unacknowledged"
                                } else {
                                    "${rules.count { it.enabled }} active detection rules • Z ${String.format(Locale.US, "%.2f", snapshot.zScore)}σ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Session: ↓ ${formatBytes(snapshot.totalRxBytesSession)}   ↑ ${formatBytes(snapshot.totalTxBytesSession)}",
                                style = MonoDataLine,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onToggleMonitoring,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEngineActive) SignalCyan else RadarEmerald,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_monitoring_button")
                        ) {
                            Icon(
                                imageVector = if (isEngineActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isEngineActive) stringResource(R.string.action_pause) else stringResource(R.string.action_resume)
                            )
                        }
                        OutlinedButton(
                            onClick = onSelfTestAlert,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.testTag("monitor_self_test_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Test Alert",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Live Suricata & Zeek Simulated Stream Quick-Launch Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLiveStream)
                    .testTag("open_live_stream_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Suricata & Zeek Live Stream",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Inspect simulated real-time EVE-JSON & Zeek alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bento Telemetry Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryMetricCard(
                    label = stringResource(R.string.label_ingress_rx),
                    value = formatRate(snapshot.rxKbps),
                    icon = Icons.Rounded.ArrowDownward,
                    accent = SignalCyan,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricCard(
                    label = stringResource(R.string.label_egress_tx),
                    value = formatRate(snapshot.txKbps),
                    icon = Icons.Rounded.ArrowUpward,
                    accent = TelemetryIndigo,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricCard(
                    label = stringResource(R.string.label_packets),
                    value = String.format(Locale.US, "%.0f/s", snapshot.rxPacketsPerSec + snapshot.txPacketsPerSec),
                    icon = Icons.Rounded.Speed,
                    accent = RadarEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Real-Time Throughput Chart Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_throughput_live),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "BASELINE ${formatRate(snapshot.baselineRxKbps)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    ThroughputChartCanvas(
                        history = history,
                        rxThresholdKbps = rxRuleThreshold
                    )
                }
            }
        }

        // Active Interface & DNS Guard Summary
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_active_interface),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GuardChip(
                            icon = Icons.Rounded.Wifi,
                            label = snapshot.interfaceName,
                            ok = snapshot.isValidated,
                            modifier = Modifier.weight(1f)
                        )
                        GuardChip(
                            icon = Icons.Rounded.VpnKey,
                            label = if (snapshot.isVpnActive) "VPN Active" else "Direct Link",
                            ok = snapshot.isVpnActive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (snapshot.isCaptivePortal) Icons.Rounded.WarningAmber else Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = if (snapshot.isCaptivePortal) SeverityMedium else SignalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (snapshot.dnsServers.isNotEmpty()) {
                                "DNS: ${snapshot.dnsServers.joinToString(", ")}"
                            } else {
                                "DNS: none reported"
                            },
                            style = MonoDataLine,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Recent Alerts Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_recent_alerts),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (alerts.isNotEmpty()) {
                    TextButton(
                        onClick = onViewAllAlerts,
                        modifier = Modifier.testTag("view_all_alerts_button")
                    ) {
                        Text(stringResource(R.string.action_view_all), color = SignalCyan)
                    }
                }
            }
        }

        if (recentAlerts.isEmpty()) {
            item {
                RadarEmptyState(
                    title = stringResource(R.string.empty_monitor_title),
                    body = stringResource(R.string.empty_monitor_body)
                )
            }
        } else {
            items(recentAlerts, key = { it.id }) { alert ->
                AlertRowCard(
                    alert = alert,
                    onClick = { onSelectAlert(alert) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun TelemetryMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MonoMetricLarge.copy(fontSize = MonoMetricLarge.fontSize * 0.72f),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuardChip(
    icon: ImageVector,
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (ok) RadarEmerald else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        color = ObsidianDeep,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (ok) RadarEmerald.copy(alpha = 0.35f) else HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MonoDataLine,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

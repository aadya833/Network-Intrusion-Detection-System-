package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AlertSeverity
import com.example.data.model.NetworkSnapshot
import com.example.data.model.SocketEntry
import com.example.data.model.SocketReadResult
import com.example.data.preferences.MonitorSettings
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataLine
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SeverityMedium
import com.example.ui.theme.SignalCyan

@Composable
fun NetworkScreen(
    snapshot: NetworkSnapshot,
    socketState: SocketReadResult,
    settings: MonitorSettings,
    hasNotificationPermission: Boolean,
    onRefreshSockets: () -> Unit,
    onRequestPermission: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onSelectPollInterval: (Int) -> Unit,
    onSelectMinSeverity: (AlertSeverity) -> Unit,
    onSelfTestAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.network_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real Android ConnectivityManager & TrafficStats diagnostics",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Alert Pipeline & Notification Settings
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.label_notif_settings),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (hasNotificationPermission) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (hasNotificationPermission) RadarEmerald else SeverityMedium,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (hasNotificationPermission) {
                                    stringResource(R.string.permission_granted)
                                } else {
                                    "OS permission required"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!hasNotificationPermission) {
                            OutlinedButton(
                                onClick = onRequestPermission,
                                border = BorderStroke(1.dp, SignalCyan),
                                modifier = Modifier.testTag("grant_notification_permission_button")
                            ) {
                                Text(stringResource(R.string.permission_grant), color = SignalCyan)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    SettingSwitchRow(
                        title = "System alert notifications",
                        subtitle = "Dispatch high-priority Android alerts on triggers",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onToggleNotifications
                    )
                    SettingSwitchRow(
                        title = "Haptic intrusion pulse",
                        subtitle = "Vibrate on High and Critical severity detections",
                        checked = settings.vibrationEnabled,
                        onCheckedChange = onToggleVibration
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "MIN NOTIFICATION SEVERITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(AlertSeverity.LOW, AlertSeverity.MEDIUM, AlertSeverity.HIGH, AlertSeverity.CRITICAL).forEach { sev ->
                                FilterChip(
                                    selected = settings.minNotificationSeverity == sev,
                                    onClick = { onSelectMinSeverity(sev) },
                                    label = { Text(sev.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = SignalCyan
                                    )
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "TELEMETRY SAMPLE INTERVAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 5).forEach { sec ->
                                FilterChip(
                                    selected = settings.pollIntervalSeconds == sec,
                                    onClick = { onSelectPollInterval(sec) },
                                    label = { Text("${sec}s", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = SignalCyan
                                    )
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onSelfTestAlert,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_self_test_button")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_self_test))
                    }
                }
            }
        }

        // Active Interface Diagnostics Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Router, contentDescription = null, tint = RadarEmerald, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Active Interface Properties",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    InfoRow("Transport", snapshot.transportLabel)
                    InfoRow("Interface", snapshot.interfaceName)
                    InfoRow("Validated", if (snapshot.isValidated) "YES" else "NO")
                    InfoRow("VPN Tunnel", if (snapshot.isVpnActive) "ACTIVE" else "NONE")
                    InfoRow("Metered", if (snapshot.isMetered) "YES" else "NO")
                    if (snapshot.mtu > 0) InfoRow("MTU", "${snapshot.mtu} bytes")
                    if (snapshot.linkDownstreamKbps > 0) {
                        InfoRow("Link Capacity", "↓ ${snapshot.linkDownstreamKbps} / ↑ ${snapshot.linkUpstreamKbps} Kbps")
                    }
                    snapshot.wifiLinkSpeedMbps?.let { InfoRow("Wi-Fi Link", "$it Mbps") }
                    snapshot.wifiRssiDbm?.let { InfoRow("Wi-Fi Signal", "$it dBm") }
                    snapshot.wifiFrequencyMhz?.let { InfoRow("Frequency", "$it MHz") }
                    InfoRow(
                        "IP Addresses",
                        if (snapshot.ipAddresses.isNotEmpty()) snapshot.ipAddresses.joinToString("\n") else "—"
                    )
                    InfoRow(
                        "DNS Resolvers",
                        if (snapshot.dnsServers.isNotEmpty()) snapshot.dnsServers.joinToString("\n") else "—"
                    )
                }
            }
        }

        // Socket Table Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_connections),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = onRefreshSockets,
                    modifier = Modifier.testTag("refresh_sockets_button")
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = SignalCyan
                    )
                }
            }
        }

        when (socketState) {
            is SocketReadResult.Restricted -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = SeverityMedium,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "OS Kernel Restriction",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = socketState.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            is SocketReadResult.Available -> {
                if (socketState.sockets.isEmpty()) {
                    item {
                        Text(
                            text = "No readable sockets reported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(socketState.sockets) { socket ->
                        SocketRow(socket = socket)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = SignalCyan
            )
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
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

@Composable
private fun SocketRow(socket: SocketEntry) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianDeep)
            .border(
                1.dp,
                if (socket.isRiskyPort) SeverityCritical.copy(alpha = 0.6f) else HairlineBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${socket.protocol} • ${socket.stateLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (socket.isRiskyPort) SeverityCritical else SignalCyan
                )
                if (socket.isRiskyPort) {
                    Text(
                        text = "FLAGGED PORT",
                        style = MaterialTheme.typography.labelSmall,
                        color = SeverityCritical
                    )
                }
            }
            Text(
                text = "${socket.localAddress}:${socket.localPort}  →  ${socket.remoteAddress}:${socket.remotePort}",
                style = MonoDataLine,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertSource
import com.example.data.model.NetworkSnapshot
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataLine
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SeverityCriticalContainer
import com.example.ui.theme.SeverityHigh
import com.example.ui.theme.SeverityHighContainer
import com.example.ui.theme.SeverityLow
import com.example.ui.theme.SeverityLowContainer
import com.example.ui.theme.SeverityMedium
import com.example.ui.theme.SeverityMediumContainer
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryIndigo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

fun severityAccentColor(severity: AlertSeverity): Color = when (severity) {
    AlertSeverity.CRITICAL -> SeverityCritical
    AlertSeverity.HIGH -> SeverityHigh
    AlertSeverity.MEDIUM -> SeverityMedium
    AlertSeverity.LOW -> SeverityLow
}

fun severityContainerColor(severity: AlertSeverity): Color = when (severity) {
    AlertSeverity.CRITICAL -> SeverityCriticalContainer
    AlertSeverity.HIGH -> SeverityHighContainer
    AlertSeverity.MEDIUM -> SeverityMediumContainer
    AlertSeverity.LOW -> SeverityLowContainer
}

fun formatRate(kbps: Double): String {
    return when {
        kbps >= 1024.0 -> String.format(Locale.US, "%.2f MB/s", kbps / 1024.0)
        kbps >= 100.0 -> String.format(Locale.US, "%.0f KB/s", kbps)
        else -> String.format(Locale.US, "%.1f KB/s", kbps)
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
        bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

fun formatTimestampShort(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    return fmt.format(Date(ms))
}

fun formatTimestampFull(ms: Long): String {
    val fmt = SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.US)
    return fmt.format(Date(ms))
}

@Composable
fun SeverityBadge(
    severity: AlertSeverity,
    modifier: Modifier = Modifier
) {
    val accent = severityAccentColor(severity)
    val bg = severityContainerColor(severity)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = severity.label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ThreatPulseRing(
    accentColor: Color,
    isPulsing: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )

    Box(modifier = modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.30f
            val maxR = size.minDimension * 0.49f

            if (isPulsing) {
                val r1 = baseR + (maxR - baseR) * pulse
                val alpha1 = (1f - pulse) * 0.55f
                drawCircle(
                    color = accentColor.copy(alpha = alpha1),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            drawCircle(
                color = accentColor.copy(alpha = 0.16f),
                radius = baseR * 1.15f,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.65f),
                radius = baseR * 1.15f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
fun ThroughputChartCanvas(
    history: List<NetworkSnapshot>,
    rxThresholdKbps: Double?,
    modifier: Modifier = Modifier
) {
    val peakRx = history.maxOfOrNull { it.rxKbps } ?: 0.0
    val peakTx = history.maxOfOrNull { it.txKbps } ?: 0.0
    val observedMax = max(peakRx, peakTx)
    val chartCeiling = max(observedMax * 1.25, 64.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = SignalCyan, label = "Rx")
                LegendDot(color = TelemetryIndigo, label = "Tx")
            }
            Text(
                text = "PEAK ${formatRate(observedMax)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianDeep)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            if (history.size < 2) {
                Text(
                    text = "Sampling TrafficStats telemetry…",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height

                    // Horizontal dashed grid lines
                    val gridSteps = 3
                    for (i in 1..gridSteps) {
                        val y = h * (i.toFloat() / (gridSteps + 1))
                        drawLine(
                            color = HairlineBorder.copy(alpha = 0.7f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }

                    // Threshold line if within visible range
                    if (rxThresholdKbps != null && rxThresholdKbps in 1.0..chartCeiling) {
                        val ty = h - ((rxThresholdKbps / chartCeiling).toFloat() * h)
                        drawLine(
                            color = SeverityHigh.copy(alpha = 0.7f),
                            start = Offset(0f, ty),
                            end = Offset(w, ty),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    }

                    val count = history.size
                    val stepX = w / (count - 1).coerceAtLeast(1)

                    fun drawSeries(values: List<Double>, lineColor: Color, fillAlpha: Float) {
                        val linePath = Path()
                        val fillPath = Path()
                        values.forEachIndexed { idx, value ->
                            val x = idx * stepX
                            val norm = (value / chartCeiling).coerceIn(0.0, 1.0).toFloat()
                            val y = h - (norm * (h - 6.dp.toPx())) - 3.dp.toPx()
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, h)
                                fillPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }
                        fillPath.lineTo((count - 1) * stepX, h)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = fillAlpha), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        val lastX = (count - 1) * stepX
                        val lastNorm = (values.last() / chartCeiling).coerceIn(0.0, 1.0).toFloat()
                        val lastY = h - (lastNorm * (h - 6.dp.toPx())) - 3.dp.toPx()
                        drawCircle(
                            color = lineColor,
                            radius = 3.5.dp.toPx(),
                            center = Offset(lastX, lastY)
                        )
                    }

                    drawSeries(history.map { it.txKbps }, TelemetryIndigo, 0.16f)
                    drawSeries(history.map { it.rxKbps }, SignalCyan, 0.24f)
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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

@Composable
fun AlertRowCard(
    alert: AlertEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val severity = AlertSeverity.fromString(alert.severity)
    val accent = severityAccentColor(severity)
    val source = AlertSource.fromString(alert.source)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("alert_item_card")
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (!alert.acknowledged && severity.rank >= AlertSeverity.HIGH.rank) {
                accent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (alert.acknowledged) accent.copy(alpha = 0.35f) else accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeverityBadge(severity = severity)
                        Text(
                            text = source.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (alert.acknowledged) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Acknowledged",
                                tint = RadarEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = formatTimestampShort(alert.timestampMs),
                        style = MonoDataLine,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = alert.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RadarEmptyState(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_radar_clear)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = R.drawable.img_radar_clear,
            contentDescription = stringResource(R.string.cd_radar_clear),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("empty_state_action_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = SignalCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = actionLabel, color = SignalCyan)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertDetailSheet(
    alert: AlertEntity,
    onDismiss: () -> Unit,
    onAcknowledge: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val severity = AlertSeverity.fromString(alert.severity)
    val source = AlertSource.fromString(alert.source)
    val accent = severityAccentColor(severity)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SeverityBadge(severity = severity)
                Text(
                    text = source.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = alert.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            ForensicRow("Timestamp", formatTimestampFull(alert.timestampMs))
            ForensicRow("Signature ID", alert.signatureId)
            if (alert.protocol.isNotBlank()) ForensicRow("Protocol / Link", alert.protocol)
            if (alert.sourceIp.isNotBlank()) ForensicRow("Source IP", alert.sourceIp)
            if (alert.destIp.isNotBlank()) {
                val dest = if (alert.destPort != null) "${alert.destIp}:${alert.destPort}" else alert.destIp
                ForensicRow("Destination", dest)
            }
            if (alert.metricValue != null) {
                val thresholdText = alert.thresholdValue?.let { " / threshold ${String.format(Locale.US, "%.1f", it)}" }.orEmpty()
                ForensicRow(
                    "Observed Metric",
                    "${String.format(Locale.US, "%.2f", alert.metricValue)} ${alert.metricUnit}$thresholdText"
                )
            }

            if (alert.rawPayload.isNotBlank()) {
                Text(
                    text = "RAW EVENT PAYLOAD",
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
                        text = alert.rawPayload,
                        style = MonoDataLine,
                        color = SignalCyan
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onAcknowledge,
                    enabled = !alert.acknowledged,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (alert.acknowledged) RadarEmerald.copy(alpha = 0.25f) else accent,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_acknowledge_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (alert.acknowledged) "Acknowledged" else stringResource(R.string.action_acknowledge))
                }
                OutlinedButton(
                    onClick = onDelete,
                    border = BorderStroke(1.dp, SeverityCritical.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("sheet_delete_button")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = SeverityCritical,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_delete), color = SeverityCritical)
                }
            }
        }
    }
}

@Composable
private fun ForensicRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MonoMetricMedium.copy(fontSize = MonoDataLine.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

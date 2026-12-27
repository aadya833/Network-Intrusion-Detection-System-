package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.model.AlertSeverity
import com.example.ui.AlertFilter
import com.example.ui.components.AlertRowCard
import com.example.ui.components.RadarEmptyState
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SignalCyan

@Composable
fun AlertsScreen(
    alerts: List<AlertEntity>,
    selectedFilter: AlertFilter,
    query: String,
    onSelectFilter: (AlertFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onAcknowledgeAll: () -> Unit,
    onClearAll: () -> Unit,
    onSelectAlert: (AlertEntity) -> Unit,
    onSelfTestAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(alerts, selectedFilter, query) {
        val q = query.trim().lowercase()
        alerts.filter { alert ->
            val sev = AlertSeverity.fromString(alert.severity)
            val filterMatch = when (selectedFilter) {
                AlertFilter.ALL -> true
                AlertFilter.UNACKED -> !alert.acknowledged
                AlertFilter.CRITICAL -> sev == AlertSeverity.CRITICAL
                AlertFilter.HIGH -> sev == AlertSeverity.HIGH
                AlertFilter.MEDIUM -> sev == AlertSeverity.MEDIUM
                AlertFilter.LOW -> sev == AlertSeverity.LOW
            }
            val queryMatch = q.isEmpty() ||
                alert.title.lowercase().contains(q) ||
                alert.summary.lowercase().contains(q) ||
                alert.sourceIp.lowercase().contains(q) ||
                alert.destIp.lowercase().contains(q) ||
                alert.protocol.lowercase().contains(q)
            filterMatch && queryMatch
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + bulk actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.alerts_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${alerts.count { !it.acknowledged }} unacknowledged • ${alerts.size} total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(
                    onClick = onAcknowledgeAll,
                    enabled = alerts.any { !it.acknowledged },
                    modifier = Modifier.testTag("ack_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = stringResource(R.string.action_ack_all),
                        tint = if (alerts.any { !it.acknowledged }) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { confirmClear = true },
                    enabled = alerts.isNotEmpty(),
                    modifier = Modifier.testTag("clear_alerts_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_all),
                        tint = if (alerts.isNotEmpty()) SeverityCritical else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    stringResource(R.string.alerts_search_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianDeep,
                unfocusedContainerColor = ObsidianDeep,
                focusedBorderColor = SignalCyan,
                unfocusedBorderColor = HairlineBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("alerts_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter chip row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AlertFilter.entries.forEach { filter ->
                val count = when (filter) {
                    AlertFilter.ALL -> alerts.size
                    AlertFilter.UNACKED -> alerts.count { !it.acknowledged }
                    AlertFilter.CRITICAL -> alerts.count { AlertSeverity.fromString(it.severity) == AlertSeverity.CRITICAL }
                    AlertFilter.HIGH -> alerts.count { AlertSeverity.fromString(it.severity) == AlertSeverity.HIGH }
                    AlertFilter.MEDIUM -> alerts.count { AlertSeverity.fromString(it.severity) == AlertSeverity.MEDIUM }
                    AlertFilter.LOW -> alerts.count { AlertSeverity.fromString(it.severity) == AlertSeverity.LOW }
                }
                val isSelected = selectedFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = "${filter.label} ($count)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCyan.copy(alpha = 0.18f),
                        selectedLabelColor = SignalCyan
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 24.dp)
            ) {
                item {
                    if (alerts.isEmpty()) {
                        RadarEmptyState(
                            title = stringResource(R.string.empty_alerts_title),
                            body = stringResource(R.string.empty_alerts_body),
                            actionLabel = stringResource(R.string.action_self_test),
                            onAction = onSelfTestAlert
                        )
                    } else {
                        RadarEmptyState(
                            title = stringResource(R.string.empty_filtered_title),
                            body = stringResource(R.string.empty_filtered_body)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { alert ->
                    AlertRowCard(
                        alert = alert,
                        onClick = { onSelectAlert(alert) }
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Clear all alerts?") },
            text = { Text("This permanently deletes all stored intrusion events from local history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    }
                ) {
                    Text("Clear", color = SeverityCritical)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

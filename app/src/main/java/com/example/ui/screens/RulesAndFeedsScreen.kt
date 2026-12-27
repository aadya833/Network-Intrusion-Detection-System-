package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DetectionRuleEntity
import com.example.data.local.SensorFeedEntity
import com.example.data.model.AlertSeverity
import com.example.ui.components.SeverityBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataLine
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SignalCyan
import java.util.Locale

@Composable
fun RulesAndFeedsScreen(
    rules: List<DetectionRuleEntity>,
    feeds: List<SensorFeedEntity>,
    testingFeedId: Long?,
    onToggleRule: (String, Boolean) -> Unit,
    onUpdateRule: (String, Double, Int) -> Unit,
    onSaveFeed: (SensorFeedEntity) -> Unit,
    onToggleFeed: (SensorFeedEntity, Boolean) -> Unit,
    onDeleteFeed: (SensorFeedEntity) -> Unit,
    onTestFeed: (SensorFeedEntity) -> Unit,
    onPollAllFeeds: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSegment by remember { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<DetectionRuleEntity?>(null) }
    var showFeedDialog by remember { mutableStateOf(false) }
    var editingFeed by remember { mutableStateOf<SensorFeedEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeSegment == 1) {
                FloatingActionButton(
                    onClick = {
                        editingFeed = null
                        showFeedDialog = true
                    },
                    containerColor = SignalCyan,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_feed_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_feed))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.rules_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${rules.count { it.enabled }}/${rules.size} rules active • ${feeds.count { it.enabled }} feeds enabled",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeSegment == 1 && feeds.isNotEmpty()) {
                    IconButton(
                        onClick = onPollAllFeeds,
                        modifier = Modifier.testTag("poll_all_feeds_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = stringResource(R.string.action_poll_now),
                            tint = SignalCyan
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val tabs = listOf(
                    stringResource(R.string.tab_rules),
                    stringResource(R.string.tab_feeds)
                )
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = activeSegment == index,
                        onClick = { activeSegment = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = SignalCyan.copy(alpha = 0.2f),
                            activeContentColor = SignalCyan
                        ),
                        modifier = Modifier.testTag(if (index == 0) "segment_rules" else "segment_feeds")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (activeSegment == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rules, key = { it.ruleKey }) { rule ->
                        RuleCard(
                            rule = rule,
                            onToggle = { enabled -> onToggleRule(rule.ruleKey, enabled) },
                            onEdit = { editingRule = rule }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (feeds.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Http,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_feeds_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_feeds_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            editingFeed = null
                                            showFeedDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SignalCyan,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("empty_add_feed_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_add_feed))
                                    }
                                }
                            }
                        }
                    } else {
                        items(feeds, key = { it.id }) { feed ->
                            FeedCard(
                                feed = feed,
                                isTesting = testingFeedId == feed.id,
                                onToggle = { onToggleFeed(feed, it) },
                                onTest = { onTestFeed(feed) },
                                onEdit = {
                                    editingFeed = feed
                                    showFeedDialog = true
                                },
                                onDelete = { onDeleteFeed(feed) }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    editingRule?.let { rule ->
        EditRuleDialog(
            rule = rule,
            onDismiss = { editingRule = null },
            onSave = { threshold, cooldown ->
                onUpdateRule(rule.ruleKey, threshold, cooldown)
                editingRule = null
            }
        )
    }

    if (showFeedDialog) {
        FeedEditorDialog(
            initial = editingFeed,
            onDismiss = { showFeedDialog = false },
            onSave = { feed ->
                onSaveFeed(feed)
                showFeedDialog = false
            }
        )
    }
}

@Composable
private fun RuleCard(
    rule: DetectionRuleEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val severity = AlertSeverity.fromString(rule.severity)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("rule_card_${rule.ruleKey}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (rule.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SeverityBadge(severity = severity)
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (rule.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = SignalCyan
                    ),
                    modifier = Modifier.testTag("rule_switch_${rule.ruleKey}")
                )
            }
            Text(
                text = rule.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val thresholdLabel = if (rule.isThresholdEditable) {
                    "Threshold: ${String.format(Locale.US, "%.1f", rule.threshold)} ${rule.unit}  •  Cooldown: ${rule.cooldownSeconds}s"
                } else {
                    "Cooldown: ${rule.cooldownSeconds}s"
                }
                Text(
                    text = thresholdLabel,
                    style = MonoDataLine,
                    color = SignalCyan.copy(alpha = if (rule.enabled) 0.9f else 0.45f)
                )
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Tune rule",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedCard(
    feed: SensorFeedEntity,
    isTesting: Boolean,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_card_${feed.id}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = feed.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = feed.url,
                        style = MonoDataLine,
                        color = SignalCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = feed.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = RadarEmerald
                    )
                )
            }

            Text(
                text = "Every ${feed.pollIntervalSec}s • ${feed.lastStatus}" +
                    (feed.lastPollMs?.let { " (${formatTimestampShort(it)})" }.orEmpty()),
                style = MonoDataLine,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onTest,
                    enabled = !isTesting,
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("test_feed_button_${feed.id}")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = SignalCyan
                        )
                    } else {
                        Icon(
                            Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_test_feed), color = SignalCyan)
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = SeverityCritical
                    )
                }
            }
        }
    }
}

@Composable
private fun EditRuleDialog(
    rule: DetectionRuleEntity,
    onDismiss: () -> Unit,
    onSave: (Double, Int) -> Unit
) {
    var thresholdText by remember { mutableStateOf(rule.threshold.toString()) }
    var cooldownText by remember { mutableStateOf(rule.cooldownSeconds.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Configure Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = SignalCyan
                )
                if (rule.isThresholdEditable) {
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Threshold (${rule.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = cooldownText,
                    onValueChange = { cooldownText = it },
                    label = { Text("Alert cooldown (seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val threshold = thresholdText.toDoubleOrNull()?.takeIf { it > 0 } ?: rule.threshold
                    val cooldown = cooldownText.toIntOrNull()?.coerceIn(5, 3600) ?: rule.cooldownSeconds
                    onSave(threshold, cooldown)
                }
            ) {
                Text("Save", color = SignalCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun FeedEditorDialog(
    initial: SensorFeedEntity?,
    onDismiss: () -> Unit,
    onSave: (SensorFeedEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }
    var headerName by remember { mutableStateOf(initial?.apiKeyHeader.orEmpty()) }
    var headerValue by remember { mutableStateOf(initial?.apiKeyValue.orEmpty()) }
    var intervalText by remember { mutableStateOf((initial?.pollIntervalSec ?: 15).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Add External IDS Feed" else "Edit IDS Feed") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Supports Suricata eve.json, Zeek JSON arrays, or generic webhook alert objects over HTTP/HTTPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Sensor name") },
                    placeholder = { Text("Home Suricata Relay") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorMsg = null
                    },
                    label = { Text("JSON endpoint URL") },
                    placeholder = { Text("http://192.168.1.10:8080/alerts.json") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_url_input")
                )
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { intervalText = it },
                    label = { Text("Poll interval (sec)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headerName,
                    onValueChange = { headerName = it },
                    label = { Text("Auth header (optional)") },
                    placeholder = { Text("Authorization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headerValue,
                    onValueChange = { headerValue = it },
                    label = { Text("Auth value (optional)") },
                    placeholder = { Text("Bearer ...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = SeverityCritical
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmedUrl = url.trim()
                    if (name.trim().isEmpty()) {
                        errorMsg = "Please enter a sensor name"
                        return@TextButton
                    }
                    if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                        errorMsg = "URL must begin with http:// or https://"
                        return@TextButton
                    }
                    val interval = intervalText.toIntOrNull()?.coerceIn(5, 300) ?: 15
                    onSave(
                        SensorFeedEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            url = trimmedUrl,
                            apiKeyHeader = headerName.trim(),
                            apiKeyValue = headerValue.trim(),
                            pollIntervalSec = interval,
                            enabled = initial?.enabled ?: true,
                            lastPollMs = initial?.lastPollMs,
                            lastStatus = initial?.lastStatus ?: "Ready to poll",
                            lastAlertCount = initial?.lastAlertCount ?: 0
                        )
                    )
                },
                modifier = Modifier.testTag("save_feed_button")
            ) {
                Text("Save", color = SignalCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

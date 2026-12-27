package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AlertDetailSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.LiveStreamScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.NetworkScreen
import com.example.ui.screens.RulesAndFeedsScreen
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SeverityCritical
import com.example.ui.theme.SignalCyan

private data class NavDestination(
    val tab: SentinelTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = SentinelTab.MONITOR,
        labelRes = R.string.nav_monitor,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_monitor"
    ),
    NavDestination(
        tab = SentinelTab.STREAM,
        labelRes = R.string.nav_stream,
        selectedIcon = Icons.Rounded.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_stream"
    ),
    NavDestination(
        tab = SentinelTab.ALERTS,
        labelRes = R.string.nav_alerts,
        selectedIcon = Icons.Rounded.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_alerts"
    ),
    NavDestination(
        tab = SentinelTab.RULES,
        labelRes = R.string.nav_rules,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_rules"
    ),
    NavDestination(
        tab = SentinelTab.NETWORK,
        labelRes = R.string.nav_network,
        selectedIcon = Icons.Rounded.Router,
        unselectedIcon = Icons.Outlined.Router,
        testTag = "nav_network"
    )
)

@Composable
fun SentinelShell(
    viewModel: SentinelViewModel,
    onRequestNotificationPermission: () -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val unackedCount by viewModel.unackedCount.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveSnapshot by viewModel.liveSnapshot.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val socketState by viewModel.socketState.collectAsStateWithLifecycle()
    val isEngineActive by viewModel.isEngineActive.collectAsStateWithLifecycle()
    val simLogs by viewModel.simLogs.collectAsStateWithLifecycle()
    val simRunning by viewModel.simRunning.collectAsStateWithLifecycle()
    val simSpeed by viewModel.simSpeed.collectAsStateWithLifecycle()
    val simNotifyOnCritical by viewModel.simNotifyOnCritical.collectAsStateWithLifecycle()
    val alertFilter by viewModel.alertFilter.collectAsStateWithLifecycle()
    val alertQuery by viewModel.alertQuery.collectAsStateWithLifecycle()
    val selectedAlert by viewModel.selectedAlert.collectAsStateWithLifecycle()
    val hasNotifPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val testingFeedId by viewModel.testingFeedId.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Custom tab switching -> handle system Back cleanly to return to Monitor
    BackHandler(enabled = selectedTab != SentinelTab.MONITOR) {
        viewModel.selectTab(SentinelTab.MONITOR)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianDeep,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    NavIcon(
                                        dest = dest,
                                        selected = isSelected,
                                        unackedCount = if (dest.tab == SentinelTab.ALERTS) unackedCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianDeep,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    NavIcon(
                                        dest = dest,
                                        selected = isSelected,
                                        unackedCount = if (dest.tab == SentinelTab.ALERTS) unackedCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = selectedTab,
                        label = "tab_transition",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) { tab ->
                        when (tab) {
                            SentinelTab.MONITOR -> MonitorScreen(
                                snapshot = liveSnapshot,
                                history = history,
                                alerts = alerts,
                                rules = rules,
                                isEngineActive = isEngineActive,
                                hasNotificationPermission = hasNotifPermission,
                                onToggleMonitoring = { viewModel.setMonitoringEnabled(!isEngineActive) },
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onSelfTestAlert = { viewModel.triggerSelfTestAlert() },
                                onOpenLiveStream = { viewModel.selectTab(SentinelTab.STREAM) },
                                onViewAllAlerts = { viewModel.selectTab(SentinelTab.ALERTS) },
                                onSelectAlert = { viewModel.openAlertDetail(it) }
                            )

                            SentinelTab.STREAM -> LiveStreamScreen(
                                logs = simLogs,
                                isRunning = simRunning,
                                speed = simSpeed,
                                notifyOnCritical = simNotifyOnCritical,
                                onToggleRunning = { viewModel.toggleSimStream() },
                                onSelectSpeed = { viewModel.setSimSpeed(it) },
                                onInjectBurst = { viewModel.injectSimBurst() },
                                onToggleNotifyOnCritical = { viewModel.toggleSimNotifyOnCritical() },
                                onClearLogs = { viewModel.clearSimLogs() },
                                onPromoteToAlerts = { viewModel.promoteSimLogToAlerts(it) },
                                onDismissLog = { viewModel.dismissSimLog(it) }
                            )

                            SentinelTab.ALERTS -> AlertsScreen(
                                alerts = alerts,
                                selectedFilter = alertFilter,
                                query = alertQuery,
                                onSelectFilter = { viewModel.setAlertFilter(it) },
                                onQueryChange = { viewModel.setAlertQuery(it) },
                                onAcknowledgeAll = { viewModel.acknowledgeAllAlerts() },
                                onClearAll = { viewModel.clearAllAlerts() },
                                onSelectAlert = { viewModel.openAlertDetail(it) },
                                onSelfTestAlert = { viewModel.triggerSelfTestAlert() }
                            )

                            SentinelTab.RULES -> RulesAndFeedsScreen(
                                rules = rules,
                                feeds = feeds,
                                testingFeedId = testingFeedId,
                                onToggleRule = { key, enabled -> viewModel.toggleRule(key, enabled) },
                                onUpdateRule = { key, threshold, cooldown ->
                                    viewModel.updateRuleConfig(key, threshold, cooldown)
                                },
                                onSaveFeed = { viewModel.addOrUpdateFeed(it) },
                                onToggleFeed = { feed, enabled -> viewModel.toggleFeedEnabled(feed, enabled) },
                                onDeleteFeed = { viewModel.deleteFeed(it) },
                                onTestFeed = { viewModel.testFeed(it) },
                                onPollAllFeeds = { viewModel.pollAllFeedsNow() }
                            )

                            SentinelTab.NETWORK -> NetworkScreen(
                                snapshot = liveSnapshot,
                                socketState = socketState,
                                settings = settings,
                                hasNotificationPermission = hasNotifPermission,
                                onRefreshSockets = { viewModel.refreshSockets() },
                                onRequestPermission = onRequestNotificationPermission,
                                onToggleNotifications = { viewModel.setNotificationsEnabled(it) },
                                onToggleVibration = { viewModel.setVibrationEnabled(it) },
                                onSelectPollInterval = { viewModel.setPollIntervalSeconds(it) },
                                onSelectMinSeverity = { viewModel.setMinNotificationSeverity(it) },
                                onSelfTestAlert = { viewModel.triggerSelfTestAlert() }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAlert?.let { alert ->
        AlertDetailSheet(
            alert = alert,
            onDismiss = { viewModel.openAlertDetail(null) },
            onAcknowledge = { viewModel.acknowledgeAlert(alert.id) },
            onDelete = { viewModel.deleteAlert(alert.id) }
        )
    }
}

@Composable
private fun NavIcon(
    dest: NavDestination,
    selected: Boolean,
    unackedCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (unackedCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = SeverityCritical) {
                    Text(
                        text = if (unackedCount > 99) "99+" else unackedCount.toString(),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        ) {
            Icon(icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(icon, contentDescription = stringResource(dest.labelRes))
    }
}

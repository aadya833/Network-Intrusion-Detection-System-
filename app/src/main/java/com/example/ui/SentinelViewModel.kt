package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AlertEntity
import com.example.data.local.DetectionRuleEntity
import com.example.data.local.SensorFeedEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertSource
import com.example.data.model.FeedTestResult
import com.example.data.model.NetworkSnapshot
import com.example.data.model.SocketReadResult
import com.example.data.preferences.MonitorSettings
import com.example.engine.SimulatedIdsLog
import com.example.engine.StreamSpeed
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SentinelTab {
    MONITOR,
    STREAM,
    ALERTS,
    RULES,
    NETWORK
}

enum class AlertFilter(val label: String) {
    ALL("All"),
    UNACKED("Unacked"),
    CRITICAL("Critical"),
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low")
}

class SentinelViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repository = container.repository
    private val preferences = container.preferences
    private val engine = container.intrusionEngine
    private val simStream = container.simulatedLogStream

    val alerts: StateFlow<List<AlertEntity>> = repository.alerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unackedCount: StateFlow<Int> = repository.unacknowledgedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val rules: StateFlow<List<DetectionRuleEntity>> = repository.rules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val feeds: StateFlow<List<SensorFeedEntity>> = repository.feeds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<MonitorSettings> = preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonitorSettings())

    val liveSnapshot: StateFlow<NetworkSnapshot> = engine.liveSnapshot
    val history: StateFlow<List<NetworkSnapshot>> = engine.history
    val socketState: StateFlow<SocketReadResult> = engine.socketState
    val isEngineActive: StateFlow<Boolean> = engine.isEngineActive

    val simLogs: StateFlow<List<SimulatedIdsLog>> = simStream.logs
    val simRunning: StateFlow<Boolean> = simStream.isRunning
    val simSpeed: StateFlow<StreamSpeed> = simStream.speed
    val simNotifyOnCritical: StateFlow<Boolean> = simStream.notifyOnCritical

    private val _selectedTab = MutableStateFlow(SentinelTab.MONITOR)
    val selectedTab: StateFlow<SentinelTab> = _selectedTab.asStateFlow()

    private val _alertFilter = MutableStateFlow(AlertFilter.ALL)
    val alertFilter: StateFlow<AlertFilter> = _alertFilter.asStateFlow()

    private val _alertQuery = MutableStateFlow("")
    val alertQuery: StateFlow<String> = _alertQuery.asStateFlow()

    private val _selectedAlert = MutableStateFlow<AlertEntity?>(null)
    val selectedAlert: StateFlow<AlertEntity?> = _selectedAlert.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(engine.notifier.hasNotificationPermission())
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _feedTestState = MutableStateFlow<Pair<Long, FeedTestResult>?>(null)
    val feedTestState: StateFlow<Pair<Long, FeedTestResult>?> = _feedTestState.asStateFlow()

    private val _testingFeedId = MutableStateFlow<Long?>(null)
    val testingFeedId: StateFlow<Long?> = _testingFeedId.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    fun selectTab(tab: SentinelTab) {
        _selectedTab.value = tab
    }

    fun setAlertFilter(filter: AlertFilter) {
        _alertFilter.value = filter
    }

    fun setAlertQuery(query: String) {
        _alertQuery.value = query
    }

    fun openAlertDetail(alert: AlertEntity?) {
        _selectedAlert.value = alert
    }

    fun openAlertById(alertId: Long) {
        val match = alerts.value.firstOrNull { it.id == alertId }
        if (match != null) {
            _selectedTab.value = SentinelTab.ALERTS
            _selectedAlert.value = match
        }
    }

    fun refreshNotificationPermission() {
        _hasNotificationPermission.value = engine.notifier.hasNotificationPermission()
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setMonitoringEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Real-time monitoring resumed" else "Real-time monitoring paused"
            )
        }
    }

    fun setPollIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            preferences.setPollIntervalSeconds(seconds)
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setVibrationEnabled(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationsEnabled(enabled)
        }
    }

    fun setMinNotificationSeverity(severity: AlertSeverity) {
        viewModelScope.launch {
            preferences.setMinNotificationSeverity(severity)
        }
    }

    fun acknowledgeAlert(id: Long) {
        viewModelScope.launch {
            repository.acknowledgeAlert(id)
            _selectedAlert.value = _selectedAlert.value?.let {
                if (it.id == id) it.copy(acknowledged = true) else it
            }
        }
    }

    fun acknowledgeAllAlerts() {
        viewModelScope.launch {
            repository.acknowledgeAllAlerts()
            _snackbarMessages.tryEmit("All alerts acknowledged")
        }
    }

    fun deleteAlert(id: Long) {
        viewModelScope.launch {
            repository.deleteAlert(id)
            if (_selectedAlert.value?.id == id) _selectedAlert.value = null
            _snackbarMessages.tryEmit("Alert removed")
        }
    }

    fun clearAllAlerts() {
        viewModelScope.launch {
            repository.clearAllAlerts()
            _selectedAlert.value = null
            _snackbarMessages.tryEmit("Alert log cleared")
        }
    }

    fun toggleRule(ruleKey: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setRuleEnabled(ruleKey, enabled)
        }
    }

    fun updateRuleConfig(ruleKey: String, threshold: Double, cooldownSec: Int) {
        viewModelScope.launch {
            repository.updateRuleThreshold(ruleKey, threshold, cooldownSec)
            _snackbarMessages.tryEmit("Rule updated")
        }
    }

    fun addOrUpdateFeed(feed: SensorFeedEntity) {
        viewModelScope.launch {
            if (feed.id == 0L) {
                repository.addFeed(feed)
                _snackbarMessages.tryEmit("External sensor feed added")
            } else {
                repository.updateFeed(feed)
                _snackbarMessages.tryEmit("External sensor feed updated")
            }
        }
    }

    fun toggleFeedEnabled(feed: SensorFeedEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateFeed(feed.copy(enabled = enabled))
        }
    }

    fun deleteFeed(feed: SensorFeedEntity) {
        viewModelScope.launch {
            repository.deleteFeed(feed)
            _snackbarMessages.tryEmit("Sensor feed deleted")
        }
    }

    fun testFeed(feed: SensorFeedEntity) {
        viewModelScope.launch {
            _testingFeedId.value = feed.id
            val result = engine.testExternalFeed(feed)
            _feedTestState.value = feed.id to result
            _testingFeedId.value = null
            repository.updateFeedStatus(
                id = feed.id,
                pollMs = System.currentTimeMillis(),
                status = result.message.take(90),
                alertCount = result.parsedAlertCount
            )
            _snackbarMessages.tryEmit(result.message)
        }
    }

    fun pollAllFeedsNow() {
        engine.pollAllFeedsNow()
        _snackbarMessages.tryEmit("Polling enabled external IDS feeds…")
    }

    fun refreshSockets() {
        engine.refreshSockets()
    }

    fun triggerSelfTestAlert() {
        viewModelScope.launch {
            engine.triggerSelfTestAlert()
            val permitted = engine.notifier.hasNotificationPermission()
            _snackbarMessages.tryEmit(
                if (permitted) "Self-test alert logged & notification dispatched"
                else "Self-test alert logged (grant notification permission for system banner)"
            )
        }
    }

    // Simulated Suricata & Zeek stream controls
    fun toggleSimStream() {
        simStream.toggleRunning()
    }

    fun setSimSpeed(speed: StreamSpeed) {
        simStream.setSpeed(speed)
    }

    fun injectSimBurst() {
        simStream.injectBurst(5)
        _snackbarMessages.tryEmit("Injected 5 high/critical simulated IDS events")
    }

    fun toggleSimNotifyOnCritical() {
        val next = !simStream.notifyOnCritical.value
        simStream.setNotifyOnCritical(next)
        _snackbarMessages.tryEmit(
            if (next) "System notifications enabled for simulated CRITICAL events"
            else "System notifications muted for simulated stream"
        )
    }

    fun clearSimLogs() {
        simStream.clearLogs()
        _snackbarMessages.tryEmit("Simulated log buffer cleared")
    }

    fun dismissSimLog(id: Long) {
        simStream.dismissLog(id)
    }

    fun promoteSimLogToAlerts(log: SimulatedIdsLog) {
        viewModelScope.launch {
            repository.insertAlert(
                AlertEntity(
                    signatureId = "sim_${log.ruleId}_${log.id}",
                    timestampMs = log.timestampMs,
                    severity = log.severity.name,
                    source = AlertSource.EXTERNAL_SENSOR.name,
                    title = "[SIM ${log.engine.label}] ${log.signature}",
                    summary = "${log.category} • ${log.srcIp}:${log.srcPort} → ${log.dstIp}:${log.dstPort} (${log.logChannel})",
                    sourceIp = log.srcIp,
                    destIp = log.dstIp,
                    destPort = log.dstPort,
                    protocol = log.protocol,
                    rawPayload = log.rawJson
                )
            )
            simStream.markPromoted(log.id)
            _snackbarMessages.tryEmit("Saved simulated ${log.engine.label} event to Alert Center")
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SentinelViewModel(container) as T
        }
    }
}

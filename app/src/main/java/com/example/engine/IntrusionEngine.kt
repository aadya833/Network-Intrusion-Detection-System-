package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.local.AlertEntity
import com.example.data.local.DetectionRuleEntity
import com.example.data.local.SensorFeedEntity
import com.example.data.local.TrafficSnapshotEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertSource
import com.example.data.model.FeedTestResult
import com.example.data.model.NetworkSnapshot
import com.example.data.model.RuleKey
import com.example.data.model.SocketReadResult
import com.example.data.preferences.MonitorSettings
import com.example.data.preferences.SentinelPreferences
import com.example.data.repository.SentinelRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class IntrusionEngine(
    private val context: Context,
    private val repository: SentinelRepository,
    private val preferences: SentinelPreferences,
    val notifier: AlertNotifier,
    private val feedClient: ExternalFeedClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _liveSnapshot = MutableStateFlow(NetworkSnapshot())
    val liveSnapshot: StateFlow<NetworkSnapshot> = _liveSnapshot.asStateFlow()

    private val _history = MutableStateFlow<List<NetworkSnapshot>>(emptyList())
    val history: StateFlow<List<NetworkSnapshot>> = _history.asStateFlow()

    private val _socketState = MutableStateFlow<SocketReadResult>(
        SocketReadResult.Restricted("Press Refresh to inspect kernel socket tables.")
    )
    val socketState: StateFlow<SocketReadResult> = _socketState.asStateFlow()

    private val _isEngineActive = MutableStateFlow(false)
    val isEngineActive: StateFlow<Boolean> = _isEngineActive.asStateFlow()

    private val _lastThreatTimestampMs = MutableStateFlow(0L)
    val lastThreatTimestampMs: StateFlow<Long> = _lastThreatTimestampMs.asStateFlow()

    private var monitorJob: Job? = null
    private var feedPollJob: Job? = null
    private var currentSettings = MonitorSettings()

    // Baseline tracking for real statistical anomaly detection
    private val rxBaselineWindow = ArrayDeque<Double>(32)
    private val lastAlertFiredAt = mutableMapOf<String, Long>()
    private val lastFeedPollMap = mutableMapOf<Long, Long>()

    private var prevRxBytes: Long = -1L
    private var prevTxBytes: Long = -1L
    private var prevRxPkts: Long = -1L
    private var prevTxPkts: Long = -1L
    private var prevSampleMs: Long = 0L
    private var sessionRxBytes: Long = 0L
    private var sessionTxBytes: Long = 0L

    private var lastDnsSignature: String? = null
    private var wasVpnActive: Boolean? = null
    private var lastSocketCheckMs: Long = 0L
    private var dbSnapshotTick = 0

    fun start() {
        scope.launch {
            repository.ensureDefaultRulesSeeded()
            preferences.settings.collect { settings ->
                currentSettings = settings
                if (settings.monitoringEnabled) {
                    ensureLoopsRunning()
                } else {
                    stopLoops()
                }
            }
        }
        refreshSockets()
    }

    private fun ensureLoopsRunning() {
        if (monitorJob?.isActive == true) return
        _isEngineActive.value = true
        resetDeltaCounters()

        monitorJob = scope.launch {
            while (isActive) {
                val intervalMs = (currentSettings.pollIntervalSeconds.coerceIn(1, 5)) * 1000L
                val rules = runCatching { repository.getRulesSnapshot() }.getOrDefault(emptyList())
                val snapshot = captureTelemetrySnapshot()
                _liveSnapshot.value = snapshot

                val updatedHistory = (_history.value + snapshot).takeLast(45)
                _history.value = updatedHistory

                // Persist every ~3 ticks so historical graphs survive restarts without excessive IO
                dbSnapshotTick++
                if (dbSnapshotTick % 3 == 0) {
                    runCatching {
                        repository.recordTrafficSnapshot(
                            TrafficSnapshotEntity(
                                timestampMs = snapshot.timestampMs,
                                rxKbps = snapshot.rxKbps,
                                txKbps = snapshot.txKbps,
                                totalPktPerSec = snapshot.rxPacketsPerSec + snapshot.txPacketsPerSec,
                                transportLabel = snapshot.transportLabel
                            )
                        )
                    }
                }

                evaluateRules(snapshot, rules)

                // Periodically inspect /proc/net sockets every 20 seconds when rule is enabled
                val now = System.currentTimeMillis()
                if (now - lastSocketCheckMs > 20_000L) {
                    lastSocketCheckMs = now
                    val socketResult = SocketInspector.readActiveSockets()
                    _socketState.value = socketResult
                    evaluateSocketRule(socketResult, rules)
                }

                delay(intervalMs)
            }
        }

        feedPollJob = scope.launch {
            while (isActive) {
                pollDueFeeds()
                delay(5_000L)
            }
        }
    }

    private fun stopLoops() {
        monitorJob?.cancel()
        monitorJob = null
        feedPollJob?.cancel()
        feedPollJob = null
        _isEngineActive.value = false
    }

    private fun resetDeltaCounters() {
        prevRxBytes = -1L
        prevTxBytes = -1L
        prevRxPkts = -1L
        prevTxPkts = -1L
        prevSampleMs = 0L
    }

    fun refreshSockets() {
        scope.launch {
            _socketState.value = SocketInspector.readActiveSockets()
        }
    }

    suspend fun testExternalFeed(feed: SensorFeedEntity): FeedTestResult =
        feedClient.testFeed(feed)

    fun pollAllFeedsNow() {
        scope.launch {
            val feeds = repository.getEnabledFeedsSnapshot()
            for (feed in feeds) {
                pollSingleFeed(feed)
            }
        }
    }

    private suspend fun pollDueFeeds() {
        val feeds = runCatching { repository.getEnabledFeedsSnapshot() }.getOrDefault(emptyList())
        val now = System.currentTimeMillis()
        for (feed in feeds) {
            val last = lastFeedPollMap[feed.id] ?: 0L
            if (now - last >= feed.pollIntervalSec.coerceAtLeast(5) * 1000L) {
                lastFeedPollMap[feed.id] = now
                pollSingleFeed(feed)
            }
        }
    }

    private suspend fun pollSingleFeed(feed: SensorFeedEntity) {
        val now = System.currentTimeMillis()
        val result = feedClient.fetchAlerts(feed)
        result.fold(
            onSuccess = { alerts ->
                var insertedCount = 0
                for (alert in alerts) {
                    val insertedId = repository.recordAlertIfNew(alert)
                    if (insertedId != null) {
                        insertedCount++
                        maybeNotify(alert.copy(id = insertedId))
                    }
                }
                repository.updateFeedStatus(
                    id = feed.id,
                    pollMs = now,
                    status = "OK • $insertedCount new / ${alerts.size} fetched",
                    alertCount = insertedCount
                )
            },
            onFailure = { error ->
                repository.updateFeedStatus(
                    id = feed.id,
                    pollMs = now,
                    status = "Error: ${error.message ?: error.javaClass.simpleName}".take(90),
                    alertCount = 0
                )
            }
        )
    }

    suspend fun triggerSelfTestAlert(): AlertEntity {
        val now = System.currentTimeMillis()
        val snap = _liveSnapshot.value
        val payload = JSONObject().apply {
            put("event", "pipeline_self_test")
            put("timestamp_ms", now)
            put("transport", snap.transportLabel)
            put("interface", snap.interfaceName)
            put("rx_kbps", String.format(Locale.US, "%.2f", snap.rxKbps))
            put("tx_kbps", String.format(Locale.US, "%.2f", snap.txKbps))
            put("dns_servers", JSONArray(snap.dnsServers))
            put("notifications_permitted", notifier.hasNotificationPermission())
        }.toString(2)

        val alert = AlertEntity(
            signatureId = "self_test_$now",
            timestampMs = now,
            severity = AlertSeverity.HIGH.name,
            source = AlertSource.SELF_TEST.name,
            title = "Real-Time Alert Pipeline Self-Test",
            summary = "Diagnostic verification triggered on ${snap.transportLabel} (${snap.interfaceName}). Database persistence and notification dispatch active.",
            sourceIp = snap.ipAddresses.firstOrNull().orEmpty(),
            destIp = snap.dnsServers.firstOrNull().orEmpty(),
            protocol = "DIAG",
            metricValue = snap.rxKbps,
            metricUnit = "KB/s",
            rawPayload = payload
        )
        val id = repository.insertAlert(alert)
        val saved = alert.copy(id = id)
        _lastThreatTimestampMs.value = now
        val settings = preferences.settings.first()
        if (settings.notificationsEnabled) {
            notifier.dispatch(saved, settings.vibrationEnabled)
        }
        return saved
    }

    private fun captureTelemetrySnapshot(): NetworkSnapshot {
        val now = System.currentTimeMillis()
        val rawRx = TrafficStats.getTotalRxBytes()
        val rawTx = TrafficStats.getTotalTxBytes()
        val rawRxPkts = TrafficStats.getTotalRxPackets()
        val rawTxPkts = TrafficStats.getTotalTxPackets()

        var rxKbps = 0.0
        var txKbps = 0.0
        var rxPps = 0.0
        var txPps = 0.0

        val supported = rawRx != TrafficStats.UNSUPPORTED.toLong() && rawTx != TrafficStats.UNSUPPORTED.toLong()
        if (supported) {
            if (prevRxBytes >= 0 && prevSampleMs > 0 && now > prevSampleMs) {
                val dtSec = (now - prevSampleMs) / 1000.0
                val dRx = max(0L, rawRx - prevRxBytes)
                val dTx = max(0L, rawTx - prevTxBytes)
                val dRxPkt = if (rawRxPkts >= 0 && prevRxPkts >= 0) max(0L, rawRxPkts - prevRxPkts) else 0L
                val dTxPkt = if (rawTxPkts >= 0 && prevTxPkts >= 0) max(0L, rawTxPkts - prevTxPkts) else 0L

                sessionRxBytes += dRx
                sessionTxBytes += dTx
                rxKbps = (dRx / 1024.0) / dtSec
                txKbps = (dTx / 1024.0) / dtSec
                rxPps = dRxPkt / dtSec
                txPps = dTxPkt / dtSec
            }
            prevRxBytes = rawRx
            prevTxBytes = rawTx
            prevRxPkts = rawRxPkts
            prevTxPkts = rawTxPkts
            prevSampleMs = now
        }

        // Compute rolling Z-score against prior real samples
        val (baselineMean, zScore) = computeZScore(rxKbps)
        if (rxBaselineWindow.size >= 30) rxBaselineWindow.removeFirst()
        rxBaselineWindow.addLast(rxKbps)

        // Active network metadata
        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

        val isConnected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isCaptive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val isMetered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

        val transportLabel = when {
            !isConnected -> "OFFLINE"
            isVpn && isWifi -> "WI-FI + VPN"
            isVpn && isCellular -> "CELL + VPN"
            isVpn -> "VPN"
            isWifi -> "WI-FI"
            isCellular -> "CELLULAR"
            isEthernet -> "ETHERNET"
            else -> "ACTIVE"
        }

        // Retrieve Wi-Fi link speed / RSSI / frequency safely
        var wifiSpeed: Int? = null
        var wifiRssi: Int? = null
        var wifiFreq: Int? = null
        if (isWifi) {
            val info: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps?.transportInfo as? WifiInfo
            } else {
                null
            } ?: runCatching {
                @Suppress("DEPRECATION")
                context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo
            }.getOrNull()

            if (info != null) {
                wifiSpeed = info.linkSpeed.takeIf { it > 0 }
                wifiRssi = info.rssi.takeIf { it in -120..-1 }
                wifiFreq = info.frequency.takeIf { it > 0 }
            }
        }

        val ipList = linkProps?.linkAddresses
            ?.mapNotNull { it.address.hostAddress }
            ?.distinct()
            ?: emptyList()
        val dnsList = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()

        return NetworkSnapshot(
            timestampMs = now,
            rxKbps = rxKbps,
            txKbps = txKbps,
            rxPacketsPerSec = rxPps,
            txPacketsPerSec = txPps,
            totalRxBytesSession = sessionRxBytes,
            totalTxBytesSession = sessionTxBytes,
            zScore = zScore,
            baselineRxKbps = baselineMean,
            isConnected = isConnected,
            transportLabel = transportLabel,
            isWifi = isWifi,
            isVpnActive = isVpn,
            isValidated = isValidated,
            isCaptivePortal = isCaptive,
            isMetered = isMetered,
            linkDownstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0,
            linkUpstreamKbps = caps?.linkUpstreamBandwidthKbps ?: 0,
            wifiLinkSpeedMbps = wifiSpeed,
            wifiRssiDbm = wifiRssi,
            wifiFrequencyMhz = wifiFreq,
            interfaceName = linkProps?.interfaceName ?: "—",
            ipAddresses = ipList,
            dnsServers = dnsList,
            mtu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) linkProps?.mtu ?: 0 else 0
        )
    }

    private fun computeZScore(current: Double): Pair<Double, Double> {
        if (rxBaselineWindow.size < 8) return current to 0.0
        val mean = rxBaselineWindow.average()
        var varianceSum = 0.0
        for (v in rxBaselineWindow) {
            val d = v - mean
            varianceSum += d * d
        }
        val stdDev = sqrt(varianceSum / rxBaselineWindow.size)
        if (stdDev < 1.0) return mean to 0.0
        val z = abs(current - mean) / stdDev
        return mean to z.coerceAtMost(15.0)
    }

    private suspend fun evaluateRules(snapshot: NetworkSnapshot, rules: List<DetectionRuleEntity>) {
        val ruleMap = rules.associateBy { it.ruleKey }
        val now = snapshot.timestampMs

        // 1. Inbound Rx Spike
        ruleMap[RuleKey.RX_SPIKE.code]?.takeIf { it.enabled }?.let { rule ->
            if (snapshot.rxKbps >= rule.threshold) {
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.DEVICE_TRAFFIC,
                    title = "Inbound Traffic Surge Detected",
                    summary = "Ingress hit ${formatNum(snapshot.rxKbps)} KB/s (threshold ${formatNum(rule.threshold)} KB/s) on ${snapshot.interfaceName}.",
                    metricValue = snapshot.rxKbps,
                    snapshot = snapshot
                )
            }
        }

        // 2. Outbound Tx Exfiltration Burst
        ruleMap[RuleKey.TX_EXFIL.code]?.takeIf { it.enabled }?.let { rule ->
            if (snapshot.txKbps >= rule.threshold) {
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.DEVICE_TRAFFIC,
                    title = "Outbound Data Burst Detected",
                    summary = "Egress surged to ${formatNum(snapshot.txKbps)} KB/s (threshold ${formatNum(rule.threshold)} KB/s) on ${snapshot.transportLabel}.",
                    metricValue = snapshot.txKbps,
                    snapshot = snapshot
                )
            }
        }

        // 3. Packet Rate Flood
        val totalPps = snapshot.rxPacketsPerSec + snapshot.txPacketsPerSec
        ruleMap[RuleKey.PACKET_FLOOD.code]?.takeIf { it.enabled }?.let { rule ->
            if (totalPps >= rule.threshold) {
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.DEVICE_TRAFFIC,
                    title = "High Packet Rate Storm",
                    summary = "Observed ${formatNum(totalPps)} pkt/s across active interface (threshold ${formatNum(rule.threshold)} pkt/s).",
                    metricValue = totalPps,
                    snapshot = snapshot
                )
            }
        }

        // 4. Statistical Z-Score Anomaly (require noticeable volume > 128 KB/s to avoid idle noise)
        ruleMap[RuleKey.ZSCORE_ANOMALY.code]?.takeIf { it.enabled }?.let { rule ->
            if (rxBaselineWindow.size >= 12 && snapshot.rxKbps > 128.0 && snapshot.zScore >= rule.threshold) {
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.DEVICE_TRAFFIC,
                    title = "Statistical Traffic Anomaly",
                    summary = "Ingress deviated ${formatNum(snapshot.zScore)}σ above rolling baseline (${formatNum(snapshot.baselineRxKbps)} KB/s).",
                    metricValue = snapshot.zScore,
                    snapshot = snapshot
                )
            }
        }

        // 5. DNS Resolver Change
        val currentDnsSig = snapshot.dnsServers.sorted().joinToString(",")
        if (lastDnsSignature != null && currentDnsSig.isNotEmpty() && currentDnsSig != lastDnsSignature) {
            ruleMap[RuleKey.DNS_CHANGE.code]?.takeIf { it.enabled }?.let { rule ->
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.DNS_GUARD,
                    title = "DNS Resolver Configuration Changed",
                    summary = "Resolvers shifted from [$lastDnsSignature] to [$currentDnsSig] on ${snapshot.interfaceName}.",
                    metricValue = snapshot.dnsServers.size.toDouble(),
                    snapshot = snapshot
                )
            }
        }
        if (currentDnsSig.isNotEmpty()) {
            lastDnsSignature = currentDnsSig
        }

        // 6. Captive Portal / Unvalidated Network
        if (snapshot.isConnected && (snapshot.isCaptivePortal || !snapshot.isValidated)) {
            ruleMap[RuleKey.UNVALIDATED_LINK.code]?.takeIf { it.enabled }?.let { rule ->
                val reason = if (snapshot.isCaptivePortal) "captive portal intercept" else "unvalidated internet path"
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.NETWORK_STATE,
                    title = if (snapshot.isCaptivePortal) "Captive Portal Intercept" else "Unvalidated Network Link",
                    summary = "${snapshot.transportLabel} interface (${snapshot.interfaceName}) reported $reason.",
                    metricValue = 1.0,
                    snapshot = snapshot
                )
            }
        }

        // 7. VPN Tunnel Drop
        if (wasVpnActive == true && !snapshot.isVpnActive && snapshot.isConnected) {
            ruleMap[RuleKey.VPN_DROP.code]?.takeIf { it.enabled }?.let { rule ->
                emitRuleAlert(
                    rule = rule,
                    source = AlertSource.NETWORK_STATE,
                    title = "Encrypted VPN Tunnel Dropped",
                    summary = "Device remained online on ${snapshot.transportLabel} after VPN disconnected at ${now}.",
                    metricValue = 1.0,
                    snapshot = snapshot
                )
            }
        }
        wasVpnActive = snapshot.isVpnActive
    }

    private suspend fun evaluateSocketRule(
        socketResult: SocketReadResult,
        rules: List<DetectionRuleEntity>
    ) {
        if (socketResult !is SocketReadResult.Available) return
        val rule = rules.firstOrNull { it.ruleKey == RuleKey.RISKY_PORT.code && it.enabled } ?: return
        val risky = socketResult.sockets.firstOrNull { it.isRiskyPort } ?: return
        val port = if (risky.stateLabel == "LISTEN") risky.localPort else risky.remotePort
        emitRuleAlert(
            rule = rule,
            source = AlertSource.SOCKET_WATCH,
            title = "High-Risk Port Activity (:$port)",
            summary = "${risky.protocol} ${risky.stateLabel} ${risky.localAddress}:${risky.localPort} ↔ ${risky.remoteAddress}:${risky.remotePort}",
            metricValue = port.toDouble(),
            snapshot = _liveSnapshot.value,
            destIpOverride = risky.remoteAddress,
            destPortOverride = port,
            protocolOverride = risky.protocol
        )
    }

    private suspend fun emitRuleAlert(
        rule: DetectionRuleEntity,
        source: AlertSource,
        title: String,
        summary: String,
        metricValue: Double,
        snapshot: NetworkSnapshot,
        destIpOverride: String = "",
        destPortOverride: Int? = null,
        protocolOverride: String = ""
    ) {
        val now = System.currentTimeMillis()
        val lastFired = lastAlertFiredAt[rule.ruleKey] ?: 0L
        if (now - lastFired < rule.cooldownSeconds * 1000L) return
        lastAlertFiredAt[rule.ruleKey] = now

        val payload = JSONObject().apply {
            put("rule_key", rule.ruleKey)
            put("rule_name", rule.name)
            put("metric_value", metricValue)
            put("threshold", rule.threshold)
            put("unit", rule.unit)
            put("transport", snapshot.transportLabel)
            put("interface", snapshot.interfaceName)
            put("rx_kbps", snapshot.rxKbps)
            put("tx_kbps", snapshot.txKbps)
            put("z_score", snapshot.zScore)
            put("dns", JSONArray(snapshot.dnsServers))
        }.toString(2)

        val alert = AlertEntity(
            signatureId = "${rule.ruleKey}_$now",
            timestampMs = now,
            severity = rule.severity,
            source = source.name,
            title = title,
            summary = summary,
            sourceIp = snapshot.ipAddresses.firstOrNull().orEmpty(),
            destIp = destIpOverride.ifBlank { snapshot.dnsServers.firstOrNull().orEmpty() },
            destPort = destPortOverride,
            protocol = protocolOverride.ifBlank { snapshot.transportLabel },
            metricValue = metricValue,
            metricUnit = rule.unit,
            thresholdValue = rule.threshold,
            rawPayload = payload
        )
        val id = repository.insertAlert(alert)
        _lastThreatTimestampMs.value = now
        maybeNotify(alert.copy(id = id))
    }

    private fun maybeNotify(alert: AlertEntity) {
        if (!currentSettings.notificationsEnabled) return
        val severity = AlertSeverity.fromString(alert.severity)
        if (severity.rank >= currentSettings.minNotificationSeverity.rank) {
            notifier.dispatch(alert, currentSettings.vibrationEnabled)
        }
    }

    private fun formatNum(value: Double): String = String.format(Locale.US, "%.1f", value)
}

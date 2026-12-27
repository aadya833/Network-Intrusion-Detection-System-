package com.example

import android.app.Application
import com.example.data.local.SentinelDatabase
import com.example.data.preferences.SentinelPreferences
import com.example.data.repository.SentinelRepository
import com.example.engine.AlertNotifier
import com.example.data.local.AlertEntity
import com.example.data.model.AlertSource
import com.example.engine.ExternalFeedClient
import com.example.engine.IntrusionEngine
import com.example.engine.SimulatedLogStream

class AppContainer(application: Application) {
    val database = SentinelDatabase.getInstance(application)
    val repository = SentinelRepository(
        alertDao = database.alertDao(),
        ruleDao = database.detectionRuleDao(),
        feedDao = database.sensorFeedDao(),
        snapshotDao = database.trafficSnapshotDao()
    )
    val preferences = SentinelPreferences(application)
    val notifier = AlertNotifier(application)
    val feedClient = ExternalFeedClient()
    val intrusionEngine = IntrusionEngine(
        context = application,
        repository = repository,
        preferences = preferences,
        notifier = notifier,
        feedClient = feedClient
    )
    val simulatedLogStream = SimulatedLogStream(
        onCriticalEvent = { log ->
            notifier.dispatch(
                AlertEntity(
                    id = log.id,
                    signatureId = "sim_${log.ruleId}_${log.id}",
                    timestampMs = log.timestampMs,
                    severity = log.severity.name,
                    source = AlertSource.EXTERNAL_SENSOR.name,
                    title = "[SIM ${log.engine.label}] ${log.signature}",
                    summary = "${log.srcIp}:${log.srcPort} → ${log.dstIp}:${log.dstPort} (${log.protocol})",
                    sourceIp = log.srcIp,
                    destIp = log.dstIp,
                    destPort = log.dstPort,
                    protocol = log.protocol,
                    rawPayload = log.rawJson
                ),
                enableVibration = true
            )
        }
    )
}

class SentinelApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.intrusionEngine.start()
    }
}

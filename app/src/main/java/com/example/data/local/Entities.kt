package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val signatureId: String,
    val timestampMs: Long,
    val severity: String,
    val source: String,
    val title: String,
    val summary: String,
    val sourceIp: String = "",
    val destIp: String = "",
    val destPort: Int? = null,
    val protocol: String = "",
    val metricValue: Double? = null,
    val metricUnit: String = "",
    val thresholdValue: Double? = null,
    val rawPayload: String = "",
    val acknowledged: Boolean = false
)

@Entity(tableName = "detection_rules")
data class DetectionRuleEntity(
    @PrimaryKey val ruleKey: String,
    val name: String,
    val description: String,
    val severity: String,
    val enabled: Boolean,
    val threshold: Double,
    val unit: String,
    val cooldownSeconds: Int,
    val isThresholdEditable: Boolean = true
)

@Entity(tableName = "sensor_feeds")
data class SensorFeedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val apiKeyHeader: String = "",
    val apiKeyValue: String = "",
    val pollIntervalSec: Int = 15,
    val enabled: Boolean = true,
    val lastPollMs: Long? = null,
    val lastStatus: String = "Never polled",
    val lastAlertCount: Int = 0
)

@Entity(tableName = "traffic_snapshots")
data class TrafficSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val rxKbps: Double,
    val txKbps: Double,
    val totalPktPerSec: Double,
    val transportLabel: String
)

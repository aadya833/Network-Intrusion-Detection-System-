package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AlertSeverity
import com.example.data.model.RuleKey

@Database(
    entities = [
        AlertEntity::class,
        DetectionRuleEntity::class,
        SensorFeedEntity::class,
        TrafficSnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SentinelDatabase : RoomDatabase() {
    abstract fun alertDao(): AlertDao
    abstract fun detectionRuleDao(): DetectionRuleDao
    abstract fun sensorFeedDao(): SensorFeedDao
    abstract fun trafficSnapshotDao(): TrafficSnapshotDao

    companion object {
        @Volatile
        private var INSTANCE: SentinelDatabase? = null

        fun getInstance(context: Context): SentinelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SentinelDatabase::class.java,
                    "sentinel_watch.db"
                ).build().also { INSTANCE = it }
            }
        }

        val DEFAULT_RULES: List<DetectionRuleEntity> = listOf(
            DetectionRuleEntity(
                ruleKey = RuleKey.RX_SPIKE.code,
                name = "Inbound Flood / Rx Spike",
                description = "Triggers when downstream traffic surges above the configured KB/s ceiling, indicating potential flooding or unsolicited bulk downloads.",
                severity = AlertSeverity.HIGH.name,
                enabled = true,
                threshold = 4096.0,
                unit = "KB/s",
                cooldownSeconds = 45,
                isThresholdEditable = true
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.TX_EXFIL.code,
                name = "Outbound Exfiltration Burst",
                description = "Flags sustained high upstream bandwidth that exceeds the baseline threshold, helping catch unauthorized data uploads.",
                severity = AlertSeverity.CRITICAL.name,
                enabled = true,
                threshold = 2048.0,
                unit = "KB/s",
                cooldownSeconds = 45,
                isThresholdEditable = true
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.PACKET_FLOOD.code,
                name = "Packet Rate Flood",
                description = "Monitors combined Rx/Tx packets per second from Android TrafficStats to catch SYN/UDP storm patterns.",
                severity = AlertSeverity.HIGH.name,
                enabled = true,
                threshold = 1800.0,
                unit = "pkt/s",
                cooldownSeconds = 60,
                isThresholdEditable = true
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.ZSCORE_ANOMALY.code,
                name = "Statistical Baseline Anomaly",
                description = "Uses rolling mean & standard deviation over recent real telemetry samples to detect sudden traffic deviations.",
                severity = AlertSeverity.MEDIUM.name,
                enabled = true,
                threshold = 3.5,
                unit = "σ Z-score",
                cooldownSeconds = 60,
                isThresholdEditable = true
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.DNS_CHANGE.code,
                name = "DNS Hijack / Resolver Shift",
                description = "Alerts whenever the active network's DNS resolver IP list changes unexpectedly during a session.",
                severity = AlertSeverity.MEDIUM.name,
                enabled = true,
                threshold = 1.0,
                unit = "event",
                cooldownSeconds = 20,
                isThresholdEditable = false
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.UNVALIDATED_LINK.code,
                name = "Captive Portal / Unvalidated Link",
                description = "Warns when the active interface lacks internet validation or redirects through a captive portal.",
                severity = AlertSeverity.MEDIUM.name,
                enabled = true,
                threshold = 1.0,
                unit = "event",
                cooldownSeconds = 60,
                isThresholdEditable = false
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.VPN_DROP.code,
                name = "VPN Tunnel Dropped",
                description = "Fires an immediate critical alert if an active encrypted VPN transport disconnects while traffic remains online.",
                severity = AlertSeverity.CRITICAL.name,
                enabled = true,
                threshold = 1.0,
                unit = "event",
                cooldownSeconds = 15,
                isThresholdEditable = false
            ),
            DetectionRuleEntity(
                ruleKey = RuleKey.RISKY_PORT.code,
                name = "High-Risk Socket Port Watch",
                description = "Checks readable active sockets (/proc/net/tcp & udp) for exposed high-risk ports (22, 23, 445, 3389, 4444, 5555).",
                severity = AlertSeverity.HIGH.name,
                enabled = true,
                threshold = 1.0,
                unit = "port",
                cooldownSeconds = 120,
                isThresholdEditable = false
            )
        )
    }
}

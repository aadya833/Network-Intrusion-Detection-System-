package com.example.data.model

enum class AlertSeverity(val label: String, val rank: Int) {
    CRITICAL("CRITICAL", 4),
    HIGH("HIGH", 3),
    MEDIUM("MEDIUM", 2),
    LOW("LOW", 1);

    companion object {
        fun fromString(value: String?): AlertSeverity {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: LOW
        }

        fun fromSuricataSeverity(level: Int?): AlertSeverity = when (level) {
            1 -> CRITICAL
            2 -> HIGH
            3 -> MEDIUM
            else -> LOW
        }
    }
}

enum class AlertSource(val label: String) {
    DEVICE_TRAFFIC("TRAFFIC ENGINE"),
    NETWORK_STATE("LINK GUARD"),
    DNS_GUARD("DNS GUARD"),
    SOCKET_WATCH("SOCKET WATCH"),
    EXTERNAL_SENSOR("EXTERNAL IDS"),
    SELF_TEST("SELF-TEST");

    companion object {
        fun fromString(value: String?): AlertSource {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
                ?: DEVICE_TRAFFIC
        }
    }
}

enum class RuleKey(val code: String) {
    RX_SPIKE("rx_spike"),
    TX_EXFIL("tx_exfil"),
    PACKET_FLOOD("packet_flood"),
    ZSCORE_ANOMALY("zscore_anomaly"),
    DNS_CHANGE("dns_change"),
    UNVALIDATED_LINK("unvalidated_link"),
    VPN_DROP("vpn_drop"),
    RISKY_PORT("risky_port");

    companion object {
        fun fromCode(code: String): RuleKey? = entries.firstOrNull { it.code == code }
    }
}

data class NetworkSnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val rxKbps: Double = 0.0,
    val txKbps: Double = 0.0,
    val rxPacketsPerSec: Double = 0.0,
    val txPacketsPerSec: Double = 0.0,
    val totalRxBytesSession: Long = 0L,
    val totalTxBytesSession: Long = 0L,
    val zScore: Double = 0.0,
    val baselineRxKbps: Double = 0.0,
    val isConnected: Boolean = false,
    val transportLabel: String = "OFFLINE",
    val isWifi: Boolean = false,
    val isVpnActive: Boolean = false,
    val isValidated: Boolean = false,
    val isCaptivePortal: Boolean = false,
    val isMetered: Boolean = false,
    val linkDownstreamKbps: Int = 0,
    val linkUpstreamKbps: Int = 0,
    val wifiLinkSpeedMbps: Int? = null,
    val wifiRssiDbm: Int? = null,
    val wifiFrequencyMhz: Int? = null,
    val interfaceName: String = "—",
    val ipAddresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList(),
    val mtu: Int = 0
)

data class SocketEntry(
    val protocol: String,
    val localAddress: String,
    val localPort: Int,
    val remoteAddress: String,
    val remotePort: Int,
    val stateLabel: String,
    val isRiskyPort: Boolean
)

sealed class SocketReadResult {
    data class Available(val sockets: List<SocketEntry>, val capturedAtMs: Long) : SocketReadResult()
    data class Restricted(val reason: String) : SocketReadResult()
}

data class FeedTestResult(
    val success: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val parsedAlertCount: Int,
    val message: String
)

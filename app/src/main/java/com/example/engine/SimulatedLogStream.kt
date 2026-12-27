package com.example.engine

import com.example.data.model.AlertSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

enum class IdsEngineType(val label: String) {
    SURICATA("SURICATA"),
    ZEEK("ZEEK")
}

enum class StreamSpeed(val label: String, val intervalMs: Long) {
    SLOW("3.0s", 3000L),
    NORMAL("1.6s", 1600L),
    FAST("0.7s", 700L)
}

data class SimulatedIdsLog(
    val id: Long,
    val timestampMs: Long,
    val engine: IdsEngineType,
    val severity: AlertSeverity,
    val signature: String,
    val category: String,
    val logChannel: String,
    val ruleId: String,
    val srcIp: String,
    val srcPort: Int,
    val dstIp: String,
    val dstPort: Int,
    val protocol: String,
    val action: String,
    val rawJson: String,
    val promotedToAlerts: Boolean = false
)

class SimulatedLogStream(
    private val onCriticalEvent: ((SimulatedIdsLog) -> Unit)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val idCounter = AtomicLong(1000L)
    private var streamJob: Job? = null

    private val _logs = MutableStateFlow<List<SimulatedIdsLog>>(emptyList())
    val logs: StateFlow<List<SimulatedIdsLog>> = _logs.asStateFlow()

    private val _isRunning = MutableStateFlow(true)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _speed = MutableStateFlow(StreamSpeed.NORMAL)
    val speed: StateFlow<StreamSpeed> = _speed.asStateFlow()

    private val _notifyOnCritical = MutableStateFlow(false)
    val notifyOnCritical: StateFlow<Boolean> = _notifyOnCritical.asStateFlow()

    private data class Template(
        val engine: IdsEngineType,
        val severity: AlertSeverity,
        val signature: String,
        val category: String,
        val logChannel: String,
        val ruleId: String,
        val protocol: String,
        val dstPort: Int,
        val action: String,
        val inbound: Boolean
    )

    private val templates = listOf(
        // Suricata EVE-JSON templates
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.CRITICAL,
            signature = "ET EXPLOIT Apache Log4j RCE Attempt (JNDI LDAP)",
            category = "Attempted Administrator Privilege Gain",
            logChannel = "eve.alert",
            ruleId = "SID 2034647",
            protocol = "TCP",
            dstPort = 8080,
            action = "blocked",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.CRITICAL,
            signature = "ET MALWARE Cobalt Strike Beacon C2 Check-In",
            category = "A Network Trojan was detected",
            logChannel = "eve.alert",
            ruleId = "SID 2031201",
            protocol = "TCP",
            dstPort = 443,
            action = "allowed",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.CRITICAL,
            signature = "GPL ATTACK_RESPONSE id check returned root",
            category = "Successful Administrator Privilege Gain",
            logChannel = "eve.alert",
            ruleId = "SID 2100498",
            protocol = "TCP",
            dstPort = 4444,
            action = "blocked",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.HIGH,
            signature = "ET SCAN Nmap Scripting Engine User-Agent Detected",
            category = "Web Application Attack",
            logChannel = "eve.alert",
            ruleId = "SID 2009358",
            protocol = "TCP",
            dstPort = 80,
            action = "blocked",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.HIGH,
            signature = "ET POLICY SSH Brute Force Inbound Attempt",
            category = "Attempted User Privilege Gain",
            logChannel = "eve.alert",
            ruleId = "SID 2001219",
            protocol = "TCP",
            dstPort = 22,
            action = "blocked",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.HIGH,
            signature = "ET DOS Potential SYN Flood Burst Detected",
            category = "Attempted Denial of Service",
            logChannel = "eve.alert",
            ruleId = "SID 2014380",
            protocol = "TCP",
            dstPort = 443,
            action = "dropped",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.MEDIUM,
            signature = "ET DNS Query for Suspicious .top Domain",
            category = "Potentially Bad Traffic",
            logChannel = "eve.alert",
            ruleId = "SID 2027391",
            protocol = "UDP",
            dstPort = 53,
            action = "allowed",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.MEDIUM,
            signature = "ET POLICY Cleartext HTTP Basic Auth Header",
            category = "Potential Corporate Privacy Violation",
            logChannel = "eve.alert",
            ruleId = "SID 2001569",
            protocol = "TCP",
            dstPort = 80,
            action = "allowed",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.SURICATA,
            severity = AlertSeverity.LOW,
            signature = "ET INFO TLS Self-Signed Certificate Observed",
            category = "Generic Protocol Command Decode",
            logChannel = "eve.alert",
            ruleId = "SID 2018959",
            protocol = "TCP",
            dstPort = 8443,
            action = "allowed",
            inbound = false
        ),

        // Zeek JSON log templates
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.CRITICAL,
            signature = "SSH::Password_Guessing — 27 failed attempts in 9s",
            category = "Credential Access",
            logChannel = "notice.log",
            ruleId = "ZEEK-SSH-01",
            protocol = "TCP",
            dstPort = 22,
            action = "notice",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.CRITICAL,
            signature = "HTTP::SQL_Injection_Attacker — UNION SELECT in URI",
            category = "Initial Access",
            logChannel = "http.log",
            ruleId = "ZEEK-HTTP-04",
            protocol = "TCP",
            dstPort = 80,
            action = "notice",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.CRITICAL,
            signature = "Conn::Long_Exfiltration_Flow — 142 MB egress anomaly",
            category = "Exfiltration",
            logChannel = "conn.log",
            ruleId = "ZEEK-CONN-09",
            protocol = "TCP",
            dstPort = 443,
            action = "notice",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.HIGH,
            signature = "Scan::Port_Scan — 48 distinct ports probed in 6.2s",
            category = "Discovery",
            logChannel = "notice.log",
            ruleId = "ZEEK-SCAN-02",
            protocol = "TCP",
            dstPort = 445,
            action = "notice",
            inbound = true
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.HIGH,
            signature = "DNS::Suspicious_TXT_Tunneling — High-entropy label",
            category = "Command & Control",
            logChannel = "dns.log",
            ruleId = "ZEEK-DNS-07",
            protocol = "UDP",
            dstPort = 53,
            action = "notice",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.HIGH,
            signature = "Kerberos::AS_REP_Roasting — Pre-auth disabled ticket",
            category = "Credential Access",
            logChannel = "kerberos.log",
            ruleId = "ZEEK-KRB-03",
            protocol = "TCP",
            dstPort = 88,
            action = "notice",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.MEDIUM,
            signature = "SSL::Invalid_Server_Cert — Untrusted root CA chain",
            category = "Defense Evasion",
            logChannel = "ssl.log",
            ruleId = "ZEEK-SSL-05",
            protocol = "TCP",
            dstPort = 443,
            action = "alert",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.MEDIUM,
            signature = "Intel::Notice — Host matched threat intel IOC list",
            category = "Threat Intelligence",
            logChannel = "intel.log",
            ruleId = "ZEEK-INT-12",
            protocol = "TCP",
            dstPort = 8443,
            action = "notice",
            inbound = false
        ),
        Template(
            engine = IdsEngineType.ZEEK,
            severity = AlertSeverity.LOW,
            signature = "Weird::bad_TCP_checksum — Repeated malformed segments",
            category = "Protocol Anomaly",
            logChannel = "weird.log",
            ruleId = "ZEEK-WRD-01",
            protocol = "TCP",
            dstPort = 8080,
            action = "logged",
            inbound = true
        )
    )

    // RFC 5737 documentation IP blocks & private LAN addresses for safe simulation
    private val externalIps = listOf(
        "198.51.100.14", "198.51.100.87", "198.51.100.203",
        "203.0.113.42", "203.0.113.119", "203.0.113.211",
        "192.0.2.31", "192.0.2.76", "192.0.2.154"
    )
    private val internalIps = listOf(
        "10.0.4.18", "10.0.4.25", "10.0.4.104",
        "192.168.10.12", "192.168.10.37", "192.168.10.89"
    )

    init {
        // Seed an immediate realistic snapshot of 8 recent simulated logs so screen opens alive
        val now = System.currentTimeMillis()
        val initial = (0 until 8).map { idx ->
            generateLog(timestampMs = now - (idx * 2400L))
        }.sortedByDescending { it.timestampMs }
        _logs.value = initial
        startLoop()
    }

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        if (running) {
            startLoop()
        } else {
            streamJob?.cancel()
            streamJob = null
        }
    }

    fun toggleRunning() {
        setRunning(!_isRunning.value)
    }

    fun setSpeed(newSpeed: StreamSpeed) {
        _speed.value = newSpeed
    }

    fun setNotifyOnCritical(enabled: Boolean) {
        _notifyOnCritical.value = enabled
    }

    fun injectBurst(count: Int = 5) {
        val now = System.currentTimeMillis()
        val burstTemplates = templates.filter { it.severity.rank >= AlertSeverity.HIGH.rank }
        val generated = (0 until count).map { idx ->
            generateLog(
                timestampMs = now - idx * 80L,
                forcedTemplate = burstTemplates.random()
            )
        }.sortedByDescending { it.timestampMs }
        _logs.value = (generated + _logs.value).take(200)
        if (_notifyOnCritical.value) {
            generated.firstOrNull { it.severity == AlertSeverity.CRITICAL }?.let { crit ->
                onCriticalEvent?.invoke(crit)
            }
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun markPromoted(id: Long) {
        _logs.value = _logs.value.map {
            if (it.id == id) it.copy(promotedToAlerts = true) else it
        }
    }

    fun dismissLog(id: Long) {
        _logs.value = _logs.value.filterNot { it.id == id }
    }

    private fun startLoop() {
        if (streamJob?.isActive == true) return
        streamJob = scope.launch {
            while (isActive && _isRunning.value) {
                delay(_speed.value.intervalMs)
                if (!_isRunning.value) break
                val next = generateLog(System.currentTimeMillis())
                _logs.value = (listOf(next) + _logs.value).take(200)
                if (_notifyOnCritical.value && next.severity == AlertSeverity.CRITICAL) {
                    onCriticalEvent?.invoke(next)
                }
            }
        }
    }

    private fun generateLog(
        timestampMs: Long,
        forcedTemplate: Template? = null
    ): SimulatedIdsLog {
        // Weighted mix so stream feels authentic rather than constant critical spam
        val template = forcedTemplate ?: run {
            val roll = Random.nextInt(100)
            val targetSeverity = when {
                roll < 18 -> AlertSeverity.CRITICAL
                roll < 48 -> AlertSeverity.HIGH
                roll < 80 -> AlertSeverity.MEDIUM
                else -> AlertSeverity.LOW
            }
            templates.filter { it.severity == targetSeverity }.random()
        }

        val srcIp = if (template.inbound) externalIps.random() else internalIps.random()
        val dstIp = if (template.inbound) internalIps.random() else externalIps.random()
        val srcPort = Random.nextInt(32768, 61000)
        val id = idCounter.incrementAndGet()
        val isoTime = formatIsoUtc(timestampMs)

        val rawJson = if (template.engine == IdsEngineType.SURICATA) {
            val sidNumber = template.ruleId.removePrefix("SID ").toIntOrNull() ?: 2000000
            val sevInt = when (template.severity) {
                AlertSeverity.CRITICAL -> 1
                AlertSeverity.HIGH -> 2
                AlertSeverity.MEDIUM -> 3
                AlertSeverity.LOW -> 4
            }
            JSONObject().apply {
                put("timestamp", isoTime)
                put("flow_id", Random.nextLong(100000000000L, 999999999999L))
                put("event_type", "alert")
                put("src_ip", srcIp)
                put("src_port", srcPort)
                put("dest_ip", dstIp)
                put("dest_port", template.dstPort)
                put("proto", template.protocol)
                put("alert", JSONObject().apply {
                    put("action", template.action)
                    put("gid", 1)
                    put("signature_id", sidNumber)
                    put("signature", template.signature)
                    put("category", template.category)
                    put("severity", sevInt)
                })
                put("simulated", true)
            }.toString(2)
        } else {
            JSONObject().apply {
                put("ts", String.format(Locale.US, "%.3f", timestampMs / 1000.0))
                put("uid", "C${id.toString(36).uppercase(Locale.US)}x9kQ")
                put("log_type", template.logChannel)
                put("id.orig_h", srcIp)
                put("id.orig_p", srcPort)
                put("id.resp_h", dstIp)
                put("id.resp_p", template.dstPort)
                put("proto", template.protocol.lowercase(Locale.US))
                put("note", template.ruleId)
                put("msg", template.signature)
                put("sub", template.category)
                put("severity", template.severity.label)
                put("actions", template.action)
                put("simulated", true)
            }.toString(2)
        }

        return SimulatedIdsLog(
            id = id,
            timestampMs = timestampMs,
            engine = template.engine,
            severity = template.severity,
            signature = template.signature,
            category = template.category,
            logChannel = template.logChannel,
            ruleId = template.ruleId,
            srcIp = srcIp,
            srcPort = srcPort,
            dstIp = dstIp,
            dstPort = template.dstPort,
            protocol = template.protocol,
            action = template.action,
            rawJson = rawJson
        )
    }

    private fun formatIsoUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }
}

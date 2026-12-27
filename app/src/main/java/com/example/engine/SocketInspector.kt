package com.example.engine

import com.example.data.model.SocketEntry
import com.example.data.model.SocketReadResult
import java.io.File
import java.net.InetAddress

object SocketInspector {

    val HIGH_RISK_PORTS = setOf(21, 22, 23, 445, 1337, 1433, 3306, 3389, 4444, 5555, 6667)

    private val TCP_STATES = mapOf(
        "01" to "ESTABLISHED",
        "02" to "SYN_SENT",
        "03" to "SYN_RECV",
        "04" to "FIN_WAIT1",
        "05" to "FIN_WAIT2",
        "06" to "TIME_WAIT",
        "07" to "CLOSE",
        "08" to "CLOSE_WAIT",
        "09" to "LAST_ACK",
        "0A" to "LISTEN",
        "0B" to "CLOSING"
    )

    fun readActiveSockets(): SocketReadResult {
        val entries = mutableListOf<SocketEntry>()
        var anyReadable = false
        var lastError: String? = null

        val targets = listOf(
            "/proc/net/tcp" to "TCP",
            "/proc/net/tcp6" to "TCP6",
            "/proc/net/udp" to "UDP",
            "/proc/net/udp6" to "UDP6"
        )

        for ((path, proto) in targets) {
            try {
                val file = File(path)
                if (!file.exists() || !file.canRead()) {
                    lastError = "Android SELinux restricts direct access to $path for non-system apps on this OS build."
                    continue
                }
                val lines = file.readLines()
                anyReadable = true
                lines.drop(1).forEach { line ->
                    parseProcNetLine(line, proto)?.let(entries::add)
                }
            } catch (e: Exception) {
                lastError = "Kernel socket table restricted: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        return if (anyReadable) {
            val sorted = entries.sortedWith(
                compareByDescending<SocketEntry> { it.isRiskyPort }
                    .thenBy { it.stateLabel != "ESTABLISHED" }
                    .thenBy { it.remotePort }
            )
            SocketReadResult.Available(sorted.take(100), System.currentTimeMillis())
        } else {
            SocketReadResult.Restricted(
                lastError ?: "Direct /proc/net socket inspection is restricted by Android 10+ SELinux policy. TrafficStats, ConnectivityManager, and external Suricata/Zeek feeds remain fully active."
            )
        }
    }

    private fun parseProcNetLine(line: String, protocol: String): SocketEntry? {
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 4) return null

        val (localIp, localPort) = parseHexEndpoint(parts[1], protocol.endsWith("6")) ?: return null
        val (remoteIp, remotePort) = parseHexEndpoint(parts[2], protocol.endsWith("6")) ?: return null
        val stateCode = parts[3].uppercase()
        val stateLabel = if (protocol.startsWith("UDP")) "ACTIVE" else TCP_STATES[stateCode] ?: "OTHER"
        val isRisky = remotePort in HIGH_RISK_PORTS || (stateLabel == "LISTEN" && localPort in HIGH_RISK_PORTS)

        return SocketEntry(
            protocol = protocol,
            localAddress = localIp,
            localPort = localPort,
            remoteAddress = remoteIp,
            remotePort = remotePort,
            stateLabel = stateLabel,
            isRiskyPort = isRisky
        )
    }

    private fun parseHexEndpoint(token: String, isIpv6: Boolean): Pair<String, Int>? {
        val pieces = token.split(":")
        if (pieces.size != 2) return null
        val port = pieces[1].toIntOrNull(16) ?: return null
        val ipHex = pieces[0]
        val ip = runCatching {
            if (!isIpv6 && ipHex.length == 8) {
                val bytes = ByteArray(4) { i ->
                    ipHex.substring((3 - i) * 2, (3 - i) * 2 + 2).toInt(16).toByte()
                }
                InetAddress.getByAddress(bytes).hostAddress ?: ipHex
            } else if (isIpv6 && ipHex.length == 32) {
                val bytes = ByteArray(16)
                for (word in 0 until 4) {
                    val base = word * 8
                    for (b in 0 until 4) {
                        val pos = base + (3 - b) * 2
                        bytes[word * 4 + b] = ipHex.substring(pos, pos + 2).toInt(16).toByte()
                    }
                }
                InetAddress.getByAddress(bytes).hostAddress ?: ipHex
            } else {
                ipHex
            }
        }.getOrDefault(ipHex)
        return ip to port
    }
}

package com.example.engine

import com.example.data.local.AlertEntity
import com.example.data.local.SensorFeedEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertSource
import com.example.data.model.FeedTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class ExternalFeedClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun testFeed(feed: SensorFeedEntity): FeedTestResult = withContext(Dispatchers.IO) {
        if (!isValidHttpUrl(feed.url)) {
            return@withContext FeedTestResult(
                success = false,
                httpCode = null,
                latencyMs = 0L,
                parsedAlertCount = 0,
                message = "URL must start with http:// or https://"
            )
        }

        val start = System.currentTimeMillis()
        try {
            val request = buildRequest(feed)
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext FeedTestResult(
                        success = false,
                        httpCode = response.code,
                        latencyMs = latency,
                        parsedAlertCount = 0,
                        message = "HTTP ${response.code} ${response.message}"
                    )
                }
                val parsed = parseAlerts(body, feed.name)
                FeedTestResult(
                    success = true,
                    httpCode = response.code,
                    latencyMs = latency,
                    parsedAlertCount = parsed.size,
                    message = "Connected (${response.code}) • ${latency}ms • ${parsed.size} alert(s) parsed"
                )
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            FeedTestResult(
                success = false,
                httpCode = null,
                latencyMs = latency,
                parsedAlertCount = 0,
                message = e.message ?: e.javaClass.simpleName
            )
        }
    }

    suspend fun fetchAlerts(feed: SensorFeedEntity): Result<List<AlertEntity>> =
        withContext(Dispatchers.IO) {
            if (!isValidHttpUrl(feed.url)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid HTTP/HTTPS URL"))
            }
            try {
                val request = buildRequest(feed)
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("HTTP ${response.code} ${response.message}")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    Result.success(parseAlerts(body, feed.name))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim().lowercase(Locale.US)
        return trimmed.startsWith("http://") || trimmed.startsWith("https://")
    }

    private fun buildRequest(feed: SensorFeedEntity): Request {
        val builder = Request.Builder()
            .url(feed.url.trim())
            .header("Accept", "application/json, application/x-ndjson, text/plain")
            .header("User-Agent", "SentinelWatch-Android-NIDS/1.0")
        val headerName = feed.apiKeyHeader.trim()
        val headerVal = feed.apiKeyValue.trim()
        if (headerName.isNotEmpty() && headerVal.isNotEmpty()) {
            builder.header(headerName, headerVal)
        }
        return builder.build()
    }

    internal fun parseAlerts(rawBody: String, feedName: String): List<AlertEntity> {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return emptyList()

        val objects = mutableListOf<JSONObject>()
        try {
            when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(objects::add)
                    }
                }
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    val nested = obj.optJSONArray("alerts")
                        ?: obj.optJSONArray("events")
                        ?: obj.optJSONArray("data")
                    if (nested != null) {
                        for (i in 0 until nested.length()) {
                            nested.optJSONObject(i)?.let(objects::add)
                        }
                    } else {
                        objects.add(obj)
                    }
                }
                else -> {
                    // Fallback: newline-delimited JSON (Suricata eve.json format)
                    trimmed.lineSequence()
                        .map { it.trim() }
                        .filter { it.startsWith("{") && it.endsWith("}") }
                        .forEach { line ->
                            runCatching { JSONObject(line) }.getOrNull()?.let(objects::add)
                        }
                }
            }
        } catch (_: Exception) {
            // Try NDJSON recovery if multi-object body threw on first JSONObject parse
            trimmed.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("{") && it.endsWith("}") }
                .forEach { line ->
                    runCatching { JSONObject(line) }.getOrNull()?.let(objects::add)
                }
        }

        return objects.mapNotNull { mapJsonToAlert(it, feedName) }
    }

    private fun mapJsonToAlert(json: JSONObject, feedName: String): AlertEntity? {
        val eveAlert = json.optJSONObject("alert")
        val eventType = json.optString("event_type")
        // Ignore pure Suricata stats/flow heartbeats unless alert object or title exists
        if (eveAlert == null && eventType.equals("stats", ignoreCase = true)) return null

        val title = eveAlert?.optString("signature")?.takeIf { it.isNotBlank() }
            ?: json.optString("signature").takeIf { it.isNotBlank() }
            ?: json.optString("title").takeIf { it.isNotBlank() }
            ?: json.optString("message").takeIf { it.isNotBlank() }
            ?: return null

        val severity = when {
            eveAlert != null && eveAlert.has("severity") ->
                AlertSeverity.fromSuricataSeverity(eveAlert.optInt("severity", 3))
            json.has("severity") -> {
                val rawSev = json.opt("severity")
                if (rawSev is Number) AlertSeverity.fromSuricataSeverity(rawSev.toInt())
                else AlertSeverity.fromString(rawSev?.toString())
            }
            else -> AlertSeverity.MEDIUM
        }

        val srcIp = json.optString("src_ip").ifBlank { json.optString("source_ip") }
        val dstIp = json.optString("dest_ip").ifBlank { json.optString("dst_ip") }
        val dstPort = json.optInt("dest_port", -1).takeIf { it > 0 }
            ?: json.optInt("dst_port", -1).takeIf { it > 0 }
        val proto = json.optString("proto").ifBlank { json.optString("protocol") }
        val category = eveAlert?.optString("category").orEmpty().ifBlank { json.optString("category") }
        val sigId = eveAlert?.optString("signature_id").orEmpty()
            .ifBlank { json.optString("id") }
            .ifBlank { "${feedName}_${title.hashCode()}" }

        val timestamp = parseTimestamp(json.optString("timestamp")) ?: System.currentTimeMillis()
        val summaryParts = buildList {
            if (category.isNotBlank()) add(category)
            if (srcIp.isNotBlank() && dstIp.isNotBlank()) {
                val dest = if (dstPort != null) "$dstIp:$dstPort" else dstIp
                add("$srcIp → $dest")
            } else if (srcIp.isNotBlank()) {
                add("Source $srcIp")
            }
            add("via $feedName")
        }

        return AlertEntity(
            signatureId = "ext_${sigId}_$feedName",
            timestampMs = timestamp,
            severity = severity.name,
            source = AlertSource.EXTERNAL_SENSOR.name,
            title = title,
            summary = summaryParts.joinToString(" • "),
            sourceIp = srcIp,
            destIp = dstIp,
            destPort = dstPort,
            protocol = proto.uppercase(Locale.US),
            rawPayload = json.toString(2).take(4000)
        )
    }

    private fun parseTimestamp(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                return fmt.parse(raw)?.time
            }
        }
        return raw.toLongOrNull()
    }
}

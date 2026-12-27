package com.example.data.repository

import com.example.data.local.AlertDao
import com.example.data.local.AlertEntity
import com.example.data.local.DetectionRuleDao
import com.example.data.local.DetectionRuleEntity
import com.example.data.local.SensorFeedDao
import com.example.data.local.SensorFeedEntity
import com.example.data.local.SentinelDatabase
import com.example.data.local.TrafficSnapshotDao
import com.example.data.local.TrafficSnapshotEntity
import kotlinx.coroutines.flow.Flow

class SentinelRepository(
    private val alertDao: AlertDao,
    private val ruleDao: DetectionRuleDao,
    private val feedDao: SensorFeedDao,
    private val snapshotDao: TrafficSnapshotDao
) {
    val alerts: Flow<List<AlertEntity>> = alertDao.observeAlerts()
    val unacknowledgedCount: Flow<Int> = alertDao.observeUnacknowledgedCount()
    val rules: Flow<List<DetectionRuleEntity>> = ruleDao.observeRules()
    val feeds: Flow<List<SensorFeedEntity>> = feedDao.observeFeeds()
    val recentTraffic: Flow<List<TrafficSnapshotEntity>> = snapshotDao.observeRecent(limit = 60)

    suspend fun ensureDefaultRulesSeeded() {
        ruleDao.insertRulesIfAbsent(SentinelDatabase.DEFAULT_RULES)
    }

    suspend fun recordAlertIfNew(alert: AlertEntity): Long? {
        if (alertDao.existsBySignatureAndTime(alert.signatureId, alert.timestampMs)) {
            return null
        }
        return alertDao.insertAlert(alert)
    }

    suspend fun insertAlert(alert: AlertEntity): Long = alertDao.insertAlert(alert)

    suspend fun acknowledgeAlert(id: Long) = alertDao.acknowledgeById(id)

    suspend fun acknowledgeAllAlerts() = alertDao.acknowledgeAll()

    suspend fun deleteAlert(id: Long) = alertDao.deleteById(id)

    suspend fun clearAllAlerts() = alertDao.clearAll()

    suspend fun getRulesSnapshot(): List<DetectionRuleEntity> = ruleDao.getAllRulesSnapshot()

    suspend fun setRuleEnabled(ruleKey: String, enabled: Boolean) =
        ruleDao.setRuleEnabled(ruleKey, enabled)

    suspend fun updateRuleThreshold(ruleKey: String, threshold: Double, cooldownSec: Int) =
        ruleDao.updateThreshold(ruleKey, threshold, cooldownSec)

    suspend fun addFeed(feed: SensorFeedEntity): Long = feedDao.insertFeed(feed)

    suspend fun updateFeed(feed: SensorFeedEntity) = feedDao.updateFeed(feed)

    suspend fun deleteFeed(feed: SensorFeedEntity) = feedDao.deleteFeed(feed)

    suspend fun getEnabledFeedsSnapshot(): List<SensorFeedEntity> =
        feedDao.getEnabledFeedsSnapshot()

    suspend fun updateFeedStatus(id: Long, pollMs: Long, status: String, alertCount: Int) =
        feedDao.updateFeedStatus(id, pollMs, status, alertCount)

    suspend fun recordTrafficSnapshot(snapshot: TrafficSnapshotEntity) {
        snapshotDao.insertSnapshot(snapshot)
        snapshotDao.pruneOld(keep = 120)
    }
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY timestampMs DESC LIMIT 300")
    fun observeAlerts(): Flow<List<AlertEntity>>

    @Query("SELECT COUNT(*) FROM alerts WHERE acknowledged = 0")
    fun observeUnacknowledgedCount(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM alerts WHERE signatureId = :signatureId AND timestampMs = :timestampMs)")
    suspend fun existsBySignatureAndTime(signatureId: String, timestampMs: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity): Long

    @Query("UPDATE alerts SET acknowledged = 1 WHERE id = :id")
    suspend fun acknowledgeById(id: Long)

    @Query("UPDATE alerts SET acknowledged = 1 WHERE acknowledged = 0")
    suspend fun acknowledgeAll()

    @Query("DELETE FROM alerts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM alerts")
    suspend fun clearAll()
}

@Dao
interface DetectionRuleDao {
    @Query("SELECT * FROM detection_rules ORDER BY ruleKey ASC")
    fun observeRules(): Flow<List<DetectionRuleEntity>>

    @Query("SELECT * FROM detection_rules")
    suspend fun getAllRulesSnapshot(): List<DetectionRuleEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRulesIfAbsent(rules: List<DetectionRuleEntity>)

    @Update
    suspend fun updateRule(rule: DetectionRuleEntity)

    @Query("UPDATE detection_rules SET enabled = :enabled WHERE ruleKey = :ruleKey")
    suspend fun setRuleEnabled(ruleKey: String, enabled: Boolean)

    @Query("UPDATE detection_rules SET threshold = :threshold, cooldownSeconds = :cooldownSec WHERE ruleKey = :ruleKey")
    suspend fun updateThreshold(ruleKey: String, threshold: Double, cooldownSec: Int)
}

@Dao
interface SensorFeedDao {
    @Query("SELECT * FROM sensor_feeds ORDER BY id DESC")
    fun observeFeeds(): Flow<List<SensorFeedEntity>>

    @Query("SELECT * FROM sensor_feeds WHERE enabled = 1")
    suspend fun getEnabledFeedsSnapshot(): List<SensorFeedEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeed(feed: SensorFeedEntity): Long

    @Update
    suspend fun updateFeed(feed: SensorFeedEntity)

    @Delete
    suspend fun deleteFeed(feed: SensorFeedEntity)

    @Query("UPDATE sensor_feeds SET lastPollMs = :pollMs, lastStatus = :status, lastAlertCount = :alertCount WHERE id = :id")
    suspend fun updateFeedStatus(id: Long, pollMs: Long, status: String, alertCount: Int)
}

@Dao
interface TrafficSnapshotDao {
    @Query("SELECT * FROM traffic_snapshots ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TrafficSnapshotEntity>>

    @Insert
    suspend fun insertSnapshot(snapshot: TrafficSnapshotEntity)

    @Query("DELETE FROM traffic_snapshots WHERE id NOT IN (SELECT id FROM traffic_snapshots ORDER BY timestampMs DESC LIMIT :keep)")
    suspend fun pruneOld(keep: Int)
}

package com.pulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppLimitEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.AttentionMetricEntity
import com.pulse.app.data.local.entity.HabitLoopEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.data.local.entity.UserFeedbackEntity
import com.pulse.app.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PulseDao {

    // Apps
    @Query("SELECT * FROM apps ORDER BY appName ASC")
    fun getAllAppsFlow(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps")
    suspend fun getAllApps(): List<AppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApps(apps: List<AppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApp(app: AppEntity)

    @Query("DELETE FROM apps WHERE packageName = :packageName")
    suspend fun deleteApp(packageName: String)

    // Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<UsageSessionEntity>)

    @Query("UPDATE usage_sessions SET contextTag = :tag, contextDetail = :detail WHERE id = :sessionId")
    suspend fun updateSessionContext(sessionId: Long, tag: String?, detail: String?)

    @Query("SELECT * FROM usage_sessions WHERE sessionDate = :dateEpochDay ORDER BY startTime ASC")
    fun getSessionsForDateFlow(dateEpochDay: Long): Flow<List<UsageSessionEntity>>

    @Query("SELECT * FROM usage_sessions WHERE sessionDate BETWEEN :startDay AND :endDay ORDER BY startTime ASC")
    fun getSessionsBetweenFlow(startDay: Long, endDay: Long): Flow<List<UsageSessionEntity>>

    @Query("SELECT * FROM usage_sessions WHERE sessionDate BETWEEN :startDay AND :endDay ORDER BY startTime ASC")
    suspend fun getSessionsBetween(startDay: Long, endDay: Long): List<UsageSessionEntity>

    @Query("SELECT * FROM usage_sessions WHERE startTime >= :since ORDER BY startTime ASC")
    suspend fun getSessionsSince(since: Long): List<UsageSessionEntity>

    @Query("SELECT MAX(endTime) FROM usage_sessions")
    suspend fun getLatestSessionEndTime(): Long?

    // Transitions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransitions(transitions: List<AppTransitionEntity>)

    @Query("SELECT * FROM app_transitions WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun getTransitionsSinceFlow(since: Long): Flow<List<AppTransitionEntity>>

    @Query("SELECT * FROM app_transitions WHERE timestamp >= :since ORDER BY timestamp ASC")
    suspend fun getTransitionsSince(since: Long): List<AppTransitionEntity>

    // Attention Metrics
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetric(metric: AttentionMetricEntity)

    @Query("SELECT * FROM attention_metrics WHERE date = :dateEpochDay LIMIT 1")
    fun getMetricForDateFlow(dateEpochDay: Long): Flow<AttentionMetricEntity?>

    @Query("SELECT * FROM attention_metrics WHERE date BETWEEN :startDay AND :endDay ORDER BY date ASC")
    fun getMetricsBetweenFlow(startDay: Long, endDay: Long): Flow<List<AttentionMetricEntity>>

    // Habit Loops
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLoops(loops: List<HabitLoopEntity>)

    @Query("SELECT * FROM habit_loops WHERE dismissed = 0 ORDER BY occurrenceCount DESC")
    fun getActiveHabitLoopsFlow(): Flow<List<HabitLoopEntity>>

    @Query("UPDATE habit_loops SET dismissed = 1 WHERE id = :id")
    suspend fun dismissHabitLoop(id: Long)

    // User Feedback
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(feedback: UserFeedbackEntity)

    @Query("SELECT * FROM user_feedback ORDER BY timestamp DESC LIMIT 50")
    fun getRecentFeedbackFlow(): Flow<List<UserFeedbackEntity>>

    // Limits
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLimit(limit: AppLimitEntity)

    @Query("SELECT * FROM app_limits")
    fun getAllLimitsFlow(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits WHERE enabled = 1")
    suspend fun getEnabledLimits(): List<AppLimitEntity>

    @Query("DELETE FROM app_limits WHERE packageName = :packageName")
    suspend fun deleteLimit(packageName: String)

    // Settings
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    // Clear historical usage data (preserving app list & settings if requested, or wiping all)
    @Query("DELETE FROM usage_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM app_transitions")
    suspend fun clearTransitions()

    @Query("DELETE FROM attention_metrics")
    suspend fun clearMetrics()

    @Query("DELETE FROM habit_loops")
    suspend fun clearHabitLoops()

    @Query("DELETE FROM user_feedback")
    suspend fun clearFeedback()

    @Query("DELETE FROM app_limits")
    suspend fun clearLimits()

    @Query("DELETE FROM apps")
    suspend fun clearApps()

    // Automatic 30-day retention pruning
    @Query("DELETE FROM usage_sessions WHERE sessionDate < :cutoffEpochDay")
    suspend fun deleteSessionsBefore(cutoffEpochDay: Long)

    @Query("DELETE FROM app_transitions WHERE timestamp < :cutoffTimeMs")
    suspend fun deleteTransitionsBefore(cutoffTimeMs: Long)

    @Query("DELETE FROM attention_metrics WHERE date < :cutoffEpochDay")
    suspend fun deleteMetricsBefore(cutoffEpochDay: Long)

    @Query("DELETE FROM habit_loops WHERE lastDetected < :cutoffTimeMs")
    suspend fun deleteHabitLoopsBefore(cutoffTimeMs: Long)

    @Query("DELETE FROM user_feedback WHERE timestamp < :cutoffTimeMs")
    suspend fun deleteFeedbackBefore(cutoffTimeMs: Long)
}

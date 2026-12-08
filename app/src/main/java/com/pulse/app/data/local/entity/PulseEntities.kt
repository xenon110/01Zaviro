package com.pulse.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.FeedbackReason
import com.pulse.app.domain.model.TransitionType

@Entity(tableName = "apps")
data class AppEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val isTracked: Boolean = true,
    val iconRef: String? = null
)

@Entity(
    tableName = "usage_sessions",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["sessionDate"]),
        Index(value = ["startTime"])
    ]
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val startTime: Long,
    val endTime: Long,
    val duration: Long,
    val sessionDate: Long, // Local epochDay
    val previousPackage: String? = null,
    val nextPackage: String? = null,
    val sequenceId: Long = 0,
    val wasUnlockAssociated: Boolean = false,
    val contextTag: String? = null,
    val contextDetail: String? = null
)

@Entity(
    tableName = "app_transitions",
    indices = [Index(value = ["timestamp"]), Index(value = ["previousPackage", "currentPackage"])]
)
data class AppTransitionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val previousPackage: String,
    val currentPackage: String,
    val timestamp: Long,
    val transitionType: TransitionType
)

@Entity(
    tableName = "attention_metrics",
    indices = [Index(value = ["date"], unique = true)]
)
data class AttentionMetricEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long, // Local epochDay
    val attentionScore: Int,
    val focusDepth: Int,
    val attentionSpan: Int,
    val reflexShield: Int,
    val switchingTax: Int,
    val recoveryAbility: Int,
    val dataCoverage: Float
)

@Entity(
    tableName = "habit_loops",
    indices = [Index(value = ["sequence"], unique = true)]
)
data class HabitLoopEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sequence: String, // e.g. "com.whatsapp->com.instagram.android"
    val occurrenceCount: Int,
    val firstDetected: Long,
    val lastDetected: Long,
    val confidence: Float,
    val dismissed: Boolean = false
)

@Entity(
    tableName = "user_feedback",
    indices = [Index(value = ["packageName"]), Index(value = ["timestamp"])]
)
data class UserFeedbackEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val timestamp: Long,
    val feedbackType: FeedbackReason
)

@Entity(
    tableName = "app_limits",
    foreignKeys = [
        ForeignKey(
            entity = AppEntity::class,
            parentColumns = ["packageName"],
            childColumns = ["packageName"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AppLimitEntity(
    @PrimaryKey
    val packageName: String,
    val dailyLimitMinutes: Int,
    val warningThresholdPercent: Int = 80,
    val enabled: Boolean = true
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val focusHoursStart: Int = 9,
    val focusHoursEnd: Int = 18,
    val monitoringEnabled: Boolean = true,
    val dailyInsightsEnabled: Boolean = true,
    val distractionWarningsEnabled: Boolean = true,
    val quietHoursStart: Int = 22,
    val quietHoursEnd: Int = 7,
    val onboardingCompleted: Boolean = false
)

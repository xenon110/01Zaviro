package com.pulse.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.pulse.app.data.local.dao.PulseDao
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppLimitEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.AttentionMetricEntity
import com.pulse.app.data.local.entity.HabitLoopEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.data.local.entity.UserFeedbackEntity
import com.pulse.app.data.local.entity.UserSettingsEntity

@Database(
    entities = [
        AppEntity::class,
        UsageSessionEntity::class,
        AppTransitionEntity::class,
        AttentionMetricEntity::class,
        HabitLoopEntity::class,
        UserFeedbackEntity::class,
        AppLimitEntity::class,
        UserSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(PulseTypeConverters::class)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun pulseDao(): PulseDao
}

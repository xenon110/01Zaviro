package com.pulse.app.data.local

import androidx.room.TypeConverter
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.FeedbackReason
import com.pulse.app.domain.model.TransitionType

class PulseTypeConverters {
    @TypeConverter
    fun fromAppCategory(value: AppCategory): String = value.name

    @TypeConverter
    fun toAppCategory(value: String): AppCategory =
        runCatching { AppCategory.valueOf(value) }.getOrDefault(AppCategory.UTILITY)

    @TypeConverter
    fun fromTransitionType(value: TransitionType): String = value.name

    @TypeConverter
    fun toTransitionType(value: String): TransitionType =
        runCatching { TransitionType.valueOf(value) }.getOrDefault(TransitionType.NORMAL)

    @TypeConverter
    fun fromFeedbackReason(value: FeedbackReason): String = value.name

    @TypeConverter
    fun toFeedbackReason(value: String): FeedbackReason =
        runCatching { FeedbackReason.valueOf(value) }.getOrDefault(FeedbackReason.OTHER)
}

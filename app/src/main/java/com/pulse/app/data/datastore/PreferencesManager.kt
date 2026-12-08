package com.pulse.app.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.pulseDataStore by preferencesDataStore(name = "pulse_preferences")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val WORK_START_HOUR = intPreferencesKey("work_start_hour")
        val WORK_END_HOUR = intPreferencesKey("work_end_hour")
        val DAILY_INSIGHTS_ENABLED = booleanPreferencesKey("daily_insights_enabled")
        val DISTRACTION_WARNINGS_ENABLED = booleanPreferencesKey("distraction_warnings_enabled")
        val STUDY_KEYWORDS = stringPreferencesKey("study_keywords")
        val DISTRACT_KEYWORDS = stringPreferencesKey("distract_keywords")
    }

    val isOnboardingCompleted: Flow<Boolean> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.ONBOARDING_COMPLETED] ?: false }

    val isMonitoringEnabled: Flow<Boolean> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.MONITORING_ENABLED] ?: true }

    val workStartHour: Flow<Int> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.WORK_START_HOUR] ?: 9 }

    val workEndHour: Flow<Int> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.WORK_END_HOUR] ?: 18 }

    val dailyInsightsEnabled: Flow<Boolean> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.DAILY_INSIGHTS_ENABLED] ?: true }

    val distractionWarningsEnabled: Flow<Boolean> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.DISTRACTION_WARNINGS_ENABLED] ?: true }

    val lastSyncMs: Flow<Long> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.LAST_SYNC_MS] ?: 0L }

    val studyKeywordsRaw: Flow<String> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.STUDY_KEYWORDS] ?: "" }

    suspend fun setStudyKeywordsRaw(raw: String) {
        context.pulseDataStore.edit { it[Keys.STUDY_KEYWORDS] = raw }
    }

    val distractKeywordsRaw: Flow<String> = context.pulseDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.DISTRACT_KEYWORDS] ?: "" }

    suspend fun setDistractKeywordsRaw(raw: String) {
        context.pulseDataStore.edit { it[Keys.DISTRACT_KEYWORDS] = raw }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.pulseDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.pulseDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setLastSyncMs(ts: Long) {
        context.pulseDataStore.edit { it[Keys.LAST_SYNC_MS] = ts }
    }

    suspend fun saveRoutineConfig(
        workStart: Int,
        workEnd: Int,
        dailyInsights: Boolean,
        distractionWarnings: Boolean
    ) {
        context.pulseDataStore.edit {
            it[Keys.WORK_START_HOUR] = workStart
            it[Keys.WORK_END_HOUR] = workEnd
            it[Keys.DAILY_INSIGHTS_ENABLED] = dailyInsights
            it[Keys.DISTRACTION_WARNINGS_ENABLED] = distractionWarnings
        }
    }

    suspend fun resetAll() {
        context.pulseDataStore.edit { it.clear() }
    }
}

package com.pulse.app.data.repository

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import androidx.core.app.NotificationCompat
import com.pulse.app.PulseApplication
import com.pulse.app.data.datastore.PreferencesManager
import com.pulse.app.data.local.dao.PulseDao
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppLimitEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.AttentionMetricEntity
import com.pulse.app.data.local.entity.HabitLoopEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.data.local.entity.UserFeedbackEntity
import com.pulse.app.data.local.entity.UserSettingsEntity
import com.pulse.app.domain.algorithm.AttentionAnalyzer
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.domain.algorithm.RawUsageEvent
import com.pulse.app.domain.algorithm.SessionReconstructor
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.FeedbackReason
import com.pulse.app.service.PulseMonitorService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PulseRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: PulseDao,
    private val prefs: PreferencesManager
) {
    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val packageManager = context.packageManager
    private val notifiedLimitToday = mutableSetOf<Pair<Long, String>>()
    private val notifiedSmartToday = mutableSetOf<Pair<Long, String>>()
    private val syncMutex = Mutex()
    private var lastPrunedEpochDay: Long = -1L

    val isOnboardingCompleted: Flow<Boolean> = prefs.isOnboardingCompleted
    val isMonitoringEnabled: Flow<Boolean> = prefs.isMonitoringEnabled
    val workStartHour: Flow<Int> = prefs.workStartHour
    val workEndHour: Flow<Int> = prefs.workEndHour
    val dailyInsightsEnabled: Flow<Boolean> = prefs.dailyInsightsEnabled
    val distractionWarningsEnabled: Flow<Boolean> = prefs.distractionWarningsEnabled
    val lastSyncMs: Flow<Long> = prefs.lastSyncMs

    fun getAllAppsFlow(): Flow<List<AppEntity>> = dao.getAllAppsFlow()
    fun getSessionsForDateFlow(epochDay: Long): Flow<List<UsageSessionEntity>> = dao.getSessionsForDateFlow(epochDay)
    fun getSessionsBetweenFlow(startDay: Long, endDay: Long): Flow<List<UsageSessionEntity>> = dao.getSessionsBetweenFlow(startDay, endDay)
    fun getTransitionsSinceFlow(since: Long): Flow<List<AppTransitionEntity>> = dao.getTransitionsSinceFlow(since)
    fun getMetricForDateFlow(epochDay: Long): Flow<AttentionMetricEntity?> = dao.getMetricForDateFlow(epochDay)
    fun getMetricsBetweenFlow(startDay: Long, endDay: Long): Flow<List<AttentionMetricEntity>> = dao.getMetricsBetweenFlow(startDay, endDay)
    fun getActiveHabitLoopsFlow(): Flow<List<HabitLoopEntity>> = dao.getActiveHabitLoopsFlow()
    fun getRecentFeedbackFlow(): Flow<List<UserFeedbackEntity>> = dao.getRecentFeedbackFlow()
    fun getAllLimitsFlow(): Flow<List<AppLimitEntity>> = dao.getAllLimitsFlow()

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun getHomeLauncherPackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(homeIntent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }

    suspend fun getLaunchableInstalledApps(): List<AppEntity> = withContext(Dispatchers.IO) {
        val existingMap = dao.getAllApps().associateBy { it.packageName }
        val homeLaunchers = getHomeLauncherPackages()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(launcherIntent, 0)

        resolved
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName && it.packageName !in homeLaunchers }
            .map { info ->
                val label = packageManager.getApplicationLabel(info).toString()
                val existing = existingMap[info.packageName]
                existing?.copy(appName = label) ?: AppEntity(
                    packageName = info.packageName,
                    appName = label,
                    category = suggestDefaultCategory(info.packageName, label),
                    isTracked = true
                )
            }
            .sortedBy { it.appName.lowercase() }
    }

    suspend fun saveApps(apps: List<AppEntity>) = withContext(Dispatchers.IO) {
        dao.upsertApps(apps)
    }

    suspend fun upsertApp(app: AppEntity) = withContext(Dispatchers.IO) {
        dao.upsertApp(app)
    }

    suspend fun removeApp(packageName: String) = withContext(Dispatchers.IO) {
        dao.deleteApp(packageName)
    }

    suspend fun registerInstalledApp(packageName: String) = withContext(Dispatchers.IO) {
        if (packageName.isBlank() || packageName == context.packageName) return@withContext
        if (packageManager.getLaunchIntentForPackage(packageName) == null) return@withContext
        val existing = dao.getAllApps().firstOrNull { it.packageName == packageName }
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName.substringAfterLast('.'))
        val entity = existing?.copy(appName = label) ?: AppEntity(
            packageName = packageName,
            appName = label,
            category = suggestDefaultCategory(packageName, label),
            isTracked = true
        )
        dao.upsertApp(entity)
    }

    suspend fun cleanUninstalledApps() = withContext(Dispatchers.IO) {
        val saved = dao.getAllApps()
        for (app in saved) {
            try {
                packageManager.getApplicationInfo(app.packageName, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                dao.deleteApp(app.packageName)
            }
        }
    }

    suspend fun syncTodayAndRecentUsage() = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            if (!prefs.isMonitoringEnabled.first() || !hasUsageAccess() || usageStatsManager == null) return@withContext

            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
            val sevenDaysAgo = now - 7L * 24L * 3600_000L
            val latestEnd = dao.getLatestSessionEndTime()
            val from = if (latestEnd != null) {
                (latestEnd - 30 * 60_000L).coerceAtLeast(sevenDaysAgo)
            } else {
                sevenDaysAgo
            }

            val events = usageStatsManager.queryEvents(from, now) ?: return@withContext
            val ev = UsageEvents.Event()
            val rawList = mutableListOf<RawUsageEvent>()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                rawList.add(RawUsageEvent(ev.packageName ?: "", ev.eventType, ev.timeStamp))
            }

            val homeLaunchers = getHomeLauncherPackages()
            val appMap = dao.getAllApps().associateBy { it.packageName }.toMutableMap()
            // Register any newly encountered launchable apps cleanly with default Utility unless user changes it
            for (raw in rawList) {
                if (raw.packageName.isNotBlank() && raw.packageName != context.packageName &&
                    raw.packageName != "android" && !raw.packageName.startsWith("com.android.systemui") &&
                    raw.packageName !in homeLaunchers && !appMap.containsKey(raw.packageName)
                ) {
                    if (packageManager.getLaunchIntentForPackage(raw.packageName) != null) {
                        val name = runCatching {
                            packageManager.getApplicationLabel(packageManager.getApplicationInfo(raw.packageName, 0)).toString()
                        }.getOrDefault(raw.packageName.substringAfterLast('.'))
                        val newApp = AppEntity(raw.packageName, name, suggestDefaultCategory(raw.packageName, name), true)
                        dao.upsertApp(newApp)
                        appMap[raw.packageName] = newApp
                    }
                }
            }

            val existingKeys = dao.getSessionsSince(from - 60_000L)
                .mapTo(HashSet()) { it.packageName to it.startTime }

            val timeline = SessionReconstructor.reconstruct(
                rawEvents = rawList,
                appMap = appMap,
                existingKeys = existingKeys,
                selfPackage = context.packageName,
                ignoredPackages = homeLaunchers,
                zoneId = zone
            )

            if (timeline.sessions.isNotEmpty()) {
                val workStart = prefs.workStartHour.first()
                val workEnd = prefs.workEndHour.first()
                val customStudy = prefs.studyKeywordsRaw.first()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val customDistract = prefs.distractKeywordsRaw.first()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val keywords = (ContextClassifier.DEFAULT_STUDY_KEYWORDS + customStudy).distinct()
                val baselineHistory = dao.getSessionsSince(now - 14L * 24L * 3600_000L)
                val classifiedSessions = ContextClassifier.classifySessions(
                    sessions = timeline.sessions,
                    appMap = appMap,
                    workStartHour = workStart,
                    workEndHour = workEnd,
                    studyKeywords = keywords,
                    distractKeywords = customDistract,
                    baselineHistory = baselineHistory,
                    zoneId = zone
                )
                dao.insertSessions(classifiedSessions)
            }
            if (timeline.transitions.isNotEmpty()) {
                dao.insertTransitions(timeline.transitions)
            }

            // Recalculate daily metrics for all affected dates + today
            val todayDay = LocalDate.now(zone).toEpochDay()
            val affectedDays = (timeline.sessions.map { it.sessionDate } + todayDay).distinct()
            for (day in affectedDays) {
                val dayStartMs = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()
                val daySessions = dao.getSessionsBetween(day, day)
                val dayTransitions = dao.getTransitionsSince(dayStartMs)
                val metric = AttentionAnalyzer.computeDailyMetric(day, daySessions, dayTransitions, appMap)
                dao.upsertMetric(metric)
            }

            val weekTransitions = dao.getTransitionsSince(sevenDaysAgo)
            val loops = AttentionAnalyzer.detectHabitLoops(weekTransitions)
            if (loops.isNotEmpty()) dao.upsertHabitLoops(loops)

            prefs.setLastSyncMs(now)
            val todaySessions = dao.getSessionsBetween(todayDay, todayDay)
            val ongoingPkg = timeline.ongoingPackage
            val ongoingDurationMs = if (ongoingPkg != null && timeline.ongoingStartTime > 0L) {
                (now - maxOf(timeline.ongoingStartTime, startOfToday)).coerceAtLeast(0L)
            } else 0L
            checkLimitsAndNotify(todayDay, todaySessions, appMap, ongoingPkg, ongoingDurationMs)
            checkSmartBehaviorNotifications(todayDay, todaySessions, appMap, ongoingPkg, ongoingDurationMs, now, zone)

            if (lastPrunedEpochDay != todayDay) {
                pruneOldDataInternal(retentionDays = 30, zone = zone)
                lastPrunedEpochDay = todayDay
            }
        }
    }

    suspend fun pruneOldData(retentionDays: Int = 30) = withContext(Dispatchers.IO) {
        pruneOldDataInternal(retentionDays, ZoneId.systemDefault())
    }

    private suspend fun pruneOldDataInternal(retentionDays: Int, zone: ZoneId) {
        val cutoffDate = LocalDate.now(zone).minusDays(retentionDays.toLong())
        val cutoffEpochDay = cutoffDate.toEpochDay()
        val cutoffMs = cutoffDate.atStartOfDay(zone).toInstant().toEpochMilli()
        dao.deleteSessionsBefore(cutoffEpochDay)
        dao.deleteTransitionsBefore(cutoffMs)
        dao.deleteMetricsBefore(cutoffEpochDay)
        dao.deleteHabitLoopsBefore(cutoffMs)
        dao.deleteFeedbackBefore(cutoffMs)
    }

    private suspend fun checkLimitsAndNotify(
        todayDay: Long,
        todaySessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        ongoingPackage: String? = null,
        ongoingDurationMs: Long = 0L
    ) {
        notifiedLimitToday.removeAll { it.first < todayDay }
        if (!prefs.distractionWarningsEnabled.first()) return
        val limits = dao.getEnabledLimits()
        if (limits.isEmpty()) return

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        for (limit in limits) {
            val savedMs = todaySessions.filter { it.packageName == limit.packageName }.sumOf { it.duration }
            val liveExtraMs = if (limit.packageName == ongoingPackage) ongoingDurationMs else 0L
            val usedMins = ((savedMs + liveExtraMs) / 60_000L).toInt()
            val thresholdMins = (limit.dailyLimitMinutes * limit.warningThresholdPercent) / 100
            val key = todayDay to limit.packageName
            if (usedMins >= thresholdMins && key !in notifiedLimitToday) {
                notifiedLimitToday.add(key)
                val appName = appMap[limit.packageName]?.appName ?: limit.packageName
                val notif = NotificationCompat.Builder(context, PulseApplication.ALERT_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("zaviro Limit Alert")
                    .setContentText("You have used $appName for ${usedMins}m (${limit.warningThresholdPercent}% of your ${limit.dailyLimitMinutes}m daily limit).")
                    .setAutoCancel(true)
                    .build()
                runCatching { mgr.notify(limit.packageName.hashCode(), notif) }
            }
        }
    }

    private suspend fun checkSmartBehaviorNotifications(
        todayDay: Long,
        todaySessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        ongoingPackage: String?,
        ongoingDurationMs: Long,
        nowMs: Long,
        zone: ZoneId
    ) {
        notifiedSmartToday.removeAll { it.first < todayDay }
        if (!prefs.distractionWarningsEnabled.first()) return

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val hour = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).hour

        fun sendSmart(keyTag: String, title: String, body: String) {
            val key = todayDay to keyTag
            if (key in notifiedSmartToday) return
            notifiedSmartToday.add(key)
            val notif = NotificationCompat.Builder(context, PulseApplication.ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .build()
            runCatching { mgr.notify(keyTag.hashCode(), notif) }
        }

        if (ongoingPackage != null && ongoingDurationMs > 0L) {
            val appName = appMap[ongoingPackage]?.appName ?: ongoingPackage.substringAfterLast('.')
            val cat = appMap[ongoingPackage]?.category ?: AppCategory.UTILITY
            val ongoingMins = (ongoingDurationMs / 60_000L).toInt()

            // 1. Focus / Study praise at 30+ continuous minutes
            if (cat == AppCategory.FOCUS && ongoingMins >= 30) {
                sendSmart(
                    "focus30_$ongoingPackage",
                    "30 mins deep in $appName 🔥",
                    "Wow, you are doing great! One more hour like this and you're good to go!"
                )
            }

            // 2. Continuous 20+ min check on Distracting / Utility app
            if (cat != AppCategory.FOCUS && ongoingMins in 20..39) {
                sendSmart(
                    "cont20_$ongoingPackage",
                    "20 mins on $appName already 👀",
                    "Are you doing something productive, or just scrolling into another dimension?"
                )
            }

            // 3. Heavy 40+ min continuous distracting session
            if (cat == AppCategory.DISTRACTING && ongoingMins >= 40) {
                sendSmart(
                    "heavy40_$ongoingPackage",
                    "Still on $appName? 😅",
                    "40+ mins straight! Blink twice if you forgot why you even opened $appName."
                )
            }

            // 4. Midnight / Late-night check (11 PM - 4 AM)
            if (cat == AppCategory.DISTRACTING && (hour >= 23 || hour < 4) && ongoingMins >= 5) {
                sendSmart(
                    "midnight_$ongoingPackage",
                    "Midnight $appName check 🌙",
                    "Even your phone battery wants to sleep right now. Put me down, legend."
                )
            }

            // 5. Early morning distracting check (5 AM - 7 AM)
            if (cat == AppCategory.DISTRACTING && hour in 5..7 && ongoingMins >= 3) {
                sendSmart(
                    "morning_$ongoingPackage",
                    "Morning, straight to $appName? ☀️",
                    "The day just started! Give your brain 15 screen-free minutes before scrolling."
                )
            }
        }

        // 6. Low distracting usage praise after 6 PM
        val distMinsToday = (todaySessions.filter { appMap[it.packageName]?.category == AppCategory.DISTRACTING }
            .sumOf { it.duration } / 60_000L).toInt()
        if (hour >= 18 && todaySessions.size >= 5 && distMinsToday < 30) {
            sendSmart(
                "low_dist_praise",
                "Only ${distMinsToday}m of distractions today ⭐",
                "Look at you being all disciplined today. Pure main-character energy!"
            )
        }
    }

    suspend fun dismissHabitLoop(id: Long) = withContext(Dispatchers.IO) {
        dao.dismissHabitLoop(id)
    }

    suspend fun submitFeedback(packageName: String, reason: FeedbackReason) = withContext(Dispatchers.IO) {
        dao.insertFeedback(UserFeedbackEntity(packageName = packageName, timestamp = System.currentTimeMillis(), feedbackType = reason))
    }

    suspend fun saveLimit(limit: AppLimitEntity) = withContext(Dispatchers.IO) {
        dao.upsertLimit(limit)
    }

    suspend fun deleteLimit(packageName: String) = withContext(Dispatchers.IO) {
        dao.deleteLimit(packageName)
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        prefs.setMonitoringEnabled(enabled)
        if (enabled) PulseMonitorService.start(context) else PulseMonitorService.stop(context)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        prefs.setOnboardingCompleted(completed)
        if (completed) PulseMonitorService.start(context)
    }

    suspend fun saveRoutineConfig(workStart: Int, workEnd: Int, dailyInsights: Boolean, distractionWarnings: Boolean) {
        prefs.saveRoutineConfig(workStart, workEnd, dailyInsights, distractionWarnings)
        dao.upsertSettings(
            UserSettingsEntity(
                focusHoursStart = workStart,
                focusHoursEnd = workEnd,
                monitoringEnabled = prefs.isMonitoringEnabled.first(),
                dailyInsightsEnabled = dailyInsights,
                distractionWarningsEnabled = distractionWarnings,
                onboardingCompleted = prefs.isOnboardingCompleted.first()
            )
        )
    }

    suspend fun exportLocalDataCsv(): String = withContext(Dispatchers.IO) {
        val end = LocalDate.now().toEpochDay()
        val sessions = dao.getSessionsBetween(end - 30, end)
        val apps = dao.getAllApps().associateBy { it.packageName }
        val sb = StringBuilder("DateEpochDay,PackageName,AppName,Category,StartTimeMs,EndTimeMs,DurationMs,UnlockAssociated\n")
        for (s in sessions) {
            val app = apps[s.packageName]
            sb.append("${s.sessionDate},${s.packageName},\"${app?.appName ?: s.packageName}\",${app?.category ?: AppCategory.UTILITY},${s.startTime},${s.endTime},${s.duration},${s.wasUnlockAssociated}\n")
        }
        sb.toString()
    }

    suspend fun deleteHistoricalData() = withContext(Dispatchers.IO) {
        dao.clearSessions()
        dao.clearTransitions()
        dao.clearMetrics()
        dao.clearHabitLoops()
        dao.clearFeedback()
    }

    val studyKeywordsRaw: Flow<String> = prefs.studyKeywordsRaw

    suspend fun saveStudyKeywords(raw: String) {
        prefs.setStudyKeywordsRaw(raw)
    }

    suspend fun updateSessionContext(sessionId: Long, tag: String?, detail: String?) = withContext(Dispatchers.IO) {
        dao.updateSessionContext(sessionId, tag, detail)
        // Self-learning: if session has a detected label/domain/title, remember it for future sessions
        if (tag != null && !detail.isNullOrBlank() && detail != "Manual tag") {
            val token = detail.substringAfter(":", detail).trim().lowercase()
            if (token.length in 3..36) {
                if (tag == "STUDY") {
                    val existing = prefs.studyKeywordsRaw.first().split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                    if (token !in existing) {
                        prefs.setStudyKeywordsRaw((existing + token).joinToString(", "))
                    }
                } else if (tag == "DISTRACTION") {
                    val existing = prefs.distractKeywordsRaw.first().split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                    if (token !in existing) {
                        prefs.setDistractKeywordsRaw((existing + token).joinToString(", "))
                    }
                }
            }
        }
    }

    suspend fun resetAllSettingsAndData() = withContext(Dispatchers.IO) {
        PulseMonitorService.stop(context)
        deleteHistoricalData()
        dao.clearLimits()
        dao.clearApps()
        prefs.resetAll()
    }

    private fun suggestDefaultCategory(packageName: String, name: String): AppCategory {
        val lp = packageName.lowercase()
        val ln = name.lowercase()
        return when {
            lp.contains("docs") || lp.contains("notion") || lp.contains("slack") ||
            lp.contains("github") || lp.contains("keep") || lp.contains("calendar") ||
            lp.contains("classroom") || ln.contains("study") || ln.contains("notes") ||
            ln.contains("code") -> AppCategory.FOCUS

            lp.contains("whatsapp") || lp.contains("telegram") || lp.contains("messaging") ||
            lp.contains("mms") || lp.contains("discord") || lp.contains("gm") ||
            ln.contains("whatsapp") || ln.contains("messages") || ln.contains("mail") -> AppCategory.SOCIAL

            lp.contains("tiktok") || lp.contains("netflix") || lp.contains("twitch") ||
            lp.contains("instagram") || lp.contains("youtube") || lp.contains("facebook") ||
            lp.contains("snapchat") || lp.contains("reddit") || lp.contains("twitter") ||
            lp.contains("pinterest") || ln.contains("game") || ln.contains("reels") -> AppCategory.DISTRACTING

            else -> AppCategory.UTILITY
        }
    }
}

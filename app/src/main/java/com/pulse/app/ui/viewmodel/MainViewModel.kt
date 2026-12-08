package com.pulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppLimitEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.AttentionMetricEntity
import com.pulse.app.data.local.entity.HabitLoopEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.data.local.entity.UserFeedbackEntity
import com.pulse.app.data.repository.PulseRepository
import com.pulse.app.data.update.UpdateInfo
import com.pulse.app.data.update.UpdateManager
import com.pulse.app.domain.algorithm.AttentionAnalyzer
import com.pulse.app.domain.algorithm.AttentionMLEngine
import com.pulse.app.domain.algorithm.MlPatternSummary
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.AppUsageStat
import com.pulse.app.domain.model.ConfidenceLevel
import com.pulse.app.domain.model.FeedbackReason
import com.pulse.app.domain.model.FragmentationSummary
import com.pulse.app.domain.model.OpeningBehaviourSummary
import com.pulse.app.domain.model.PeriodReportSummary
import com.pulse.app.domain.model.RepeatedSequenceStat
import com.pulse.app.domain.model.WellnessRewardSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TodayUiState(
    val hasUsageAccess: Boolean = false,
    val isMonitoringEnabled: Boolean = true,
    val metric: AttentionMetricEntity? = null,
    val confidence: ConfidenceLevel = ConfidenceLevel.INSUFFICIENT,
    val dataCoverage: Float = 0f,
    val totalScreenTimeMillis: Long = 0L,
    val totalOpenings: Int = 0,
    val avgSessionMillis: Long = 0L,
    val longestSessionMillis: Long = 0L,
    val appsUsedCount: Int = 0,
    val weeklyScoreDelta: Int? = null,
    val focusMinutes: Int = 0,
    val utilityMinutes: Int = 0,
    val socialMinutes: Int = 0,
    val distractingMinutes: Int = 0,
    val interruptionsCount: Int = 0,
    val longestFocusMinutes: Int = 0,
    val topDistractionTransition: String? = null,
    val todaySessions: List<UsageSessionEntity> = emptyList(),
    val topUsedApps: List<AppUsageStat> = emptyList(),
    val yesterdayAppMinutes: Map<String, Int> = emptyMap(),
    val appMap: Map<String, AppEntity> = emptyMap(),
    val hourlyMinutes: List<Int> = List(24) { 0 }
)

data class PatternsUiState(
    val fragmentation: FragmentationSummary = FragmentationSummary(0, 0, 0f, 0, 0, 0, null, emptyList()),
    val habitLoops: List<HabitLoopEntity> = emptyList(),
    val repeatedSequences: List<RepeatedSequenceStat> = emptyList(),
    val hourlySwitches: List<Int> = List(24) { 0 },
    val uninterruptedSessions: List<UsageSessionEntity> = emptyList(),
    val dangerMatrix: Array<FloatArray> = Array(7) { FloatArray(24) },
    val weekSessions: List<UsageSessionEntity> = emptyList(),
    val appMap: Map<String, AppEntity> = emptyMap(),
    val recentFeedback: List<UserFeedbackEntity> = emptyList(),
    val mlInsights: MlPatternSummary = MlPatternSummary()
)

data class ReportsUiState(
    val weeklyReport: PeriodReportSummary = PeriodReportSummary(0L, 0, 0, 0L, 0L, null, null, null, null, null, null, emptyList(), emptyList()),
    val monthlyReport: PeriodReportSummary = PeriodReportSummary(0L, 0, 0, 0L, 0L, null, null, null, null, null, null, emptyList(), emptyList())
)

data class UpdateUiState(
    val availableUpdate: UpdateInfo? = null,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val statusMessage: String? = null,
    val dismissed: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: PulseRepository,
    private val updateManager: UpdateManager
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    private val _todayDayFlow = MutableStateFlow(LocalDate.now(zone).toEpochDay())

    val isOnboardingCompleted: StateFlow<Boolean?> = repository.isOnboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isMonitoringEnabled: StateFlow<Boolean> = repository.isMonitoringEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val workStartHour: StateFlow<Int> = repository.workStartHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 9)

    val workEndHour: StateFlow<Int> = repository.workEndHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18)

    val dailyInsightsEnabled: StateFlow<Boolean> = repository.dailyInsightsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val distractionWarningsEnabled: StateFlow<Boolean> = repository.distractionWarningsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val lastSyncMs: StateFlow<Long> = repository.lastSyncMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val allApps: StateFlow<List<AppEntity>> = repository.getAllAppsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLimits: StateFlow<List<AppLimitEntity>> = repository.getAllLimitsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissionRefreshTrigger = MutableStateFlow(0)
    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState

    init {
        checkForUpdates(silent = true)
    }

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isChecking = true,
                statusMessage = if (silent) null else "Checking GitHub Releases..."
            )
            val info = updateManager.checkForUpdate()
            _updateState.value = _updateState.value.copy(
                availableUpdate = info,
                isChecking = false,
                dismissed = if (info != null && !silent) false else _updateState.value.dismissed,
                statusMessage = when {
                    info != null -> "Update v${info.versionName} available"
                    silent -> null
                    else -> "You are on the latest version."
                }
            )
        }
    }

    fun startUpdateInstall() {
        val info = _updateState.value.availableUpdate ?: return
        if (_updateState.value.isDownloading) return
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isDownloading = true,
                downloadProgress = 0f,
                statusMessage = "Downloading v${info.versionName}..."
            )
            val file = updateManager.downloadApk(info.apkDownloadUrl) { p ->
                _updateState.value = _updateState.value.copy(downloadProgress = p)
            }
            if (file == null) {
                _updateState.value = _updateState.value.copy(
                    isDownloading = false,
                    statusMessage = "Download failed. Please try again."
                )
                return@launch
            }
            val started = updateManager.installApk(file)
            _updateState.value = _updateState.value.copy(
                isDownloading = false,
                statusMessage = if (started) {
                    "Installer opened. Confirm to update."
                } else {
                    "Allow 'Install unknown apps' for zaviro, then tap Update Now again."
                }
            )
        }
    }

    fun dismissUpdateBanner() {
        _updateState.value = _updateState.value.copy(dismissed = true)
    }

    val todayState: StateFlow<TodayUiState> = _todayDayFlow.flatMapLatest { todayDay ->
        combine(
            repository.getSessionsBetweenFlow(todayDay - 1, todayDay),
            repository.getAllAppsFlow(),
            repository.getMetricsBetweenFlow(todayDay - 7, todayDay),
            repository.isMonitoringEnabled,
            _permissionRefreshTrigger
        ) { twoDaySessions, apps, weekMetrics, monitoring, _ ->
            val appMap = apps.associateBy { it.packageName }
            val sessions = twoDaySessions.filter { it.sessionDate == todayDay }
            val yesterdaySessions = twoDaySessions.filter { it.sessionDate == todayDay - 1 }
            val yesterdayAppMins = yesterdaySessions
                .groupBy { it.packageName }
                .mapValues { (_, list) -> (list.sumOf { it.duration } / 60_000L).toInt() }

            val metric = weekMetrics.firstOrNull { it.date == todayDay }
            val prevWeekMetric = weekMetrics.filter { it.date < todayDay && it.attentionScore > 0 }.lastOrNull()
            val weeklyDelta = if (metric != null && prevWeekMetric != null && metric.attentionScore > 0) {
                metric.attentionScore - prevWeekMetric.attentionScore
            } else null

            val totalMs = sessions.sumOf { it.duration }
            val (coverage, confidence) = AttentionAnalyzer.computeConfidence(sessions.size, totalMs)
            val totalOpenings = sessions.size
            val avgSessionMs = if (totalOpenings > 0) totalMs / totalOpenings else 0L
            val longestSessionMs = sessions.maxOfOrNull { it.duration } ?: 0L
            val appsUsedCount = sessions.map { it.packageName }.distinct().size

            val focusMins = (sessions.filter { appMap[it.packageName]?.category == AppCategory.FOCUS }.sumOf { it.duration } / 60_000L).toInt()
            val utilMins = (sessions.filter { (appMap[it.packageName]?.category ?: AppCategory.UTILITY) == AppCategory.UTILITY }.sumOf { it.duration } / 60_000L).toInt()
            val socialMins = (sessions.filter { appMap[it.packageName]?.category == AppCategory.SOCIAL }.sumOf { it.duration } / 60_000L).toInt()
            val distMins = (sessions.filter { appMap[it.packageName]?.category == AppCategory.DISTRACTING }.sumOf { it.duration } / 60_000L).toInt()

            val longestFocus = sessions
                .filter { appMap[it.packageName]?.category == AppCategory.FOCUS }
                .maxOfOrNull { (it.duration / 60_000L).toInt() } ?: 0

            val sorted = sessions.sortedBy { it.startTime }
            var interruptions = 0
            val distractTransitions = mutableMapOf<Pair<String, String>, Int>()
            for (i in 0 until sorted.size - 1) {
                val c = sorted[i]
                val n = sorted[i + 1]
                if (c.packageName != n.packageName && (n.startTime - c.endTime) <= 30_000L) {
                    val cCat = appMap[c.packageName]?.category ?: AppCategory.UTILITY
                    val nCat = appMap[n.packageName]?.category ?: AppCategory.UTILITY
                    if (cCat == AppCategory.FOCUS && nCat == AppCategory.DISTRACTING) {
                        interruptions++
                    }
                    if (nCat == AppCategory.DISTRACTING) {
                        val key = c.packageName to n.packageName
                        distractTransitions[key] = (distractTransitions[key] ?: 0) + 1
                    }
                }
            }
            val topTrans = distractTransitions.maxByOrNull { it.value }?.key?.let { (from, to) ->
                val fName = appMap[from]?.appName ?: from.substringAfterLast('.')
                val tName = appMap[to]?.appName ?: to.substringAfterLast('.')
                "$fName → $tName"
            }

            val hourly = IntArray(24)
            for (s in sessions) {
                val hr = Instant.ofEpochMilli(s.startTime).atZone(zone).hour
                hourly[hr] += (s.duration / 60_000L).toInt().coerceAtLeast(1)
            }

            val topUsedApps = AttentionAnalyzer.buildAppUsageStats(sessions, appMap, zone).take(4)

            TodayUiState(
                hasUsageAccess = repository.hasUsageAccess(),
                isMonitoringEnabled = monitoring,
                metric = metric,
                confidence = confidence,
                dataCoverage = coverage,
                totalScreenTimeMillis = totalMs,
                totalOpenings = totalOpenings,
                avgSessionMillis = avgSessionMs,
                longestSessionMillis = longestSessionMs,
                appsUsedCount = appsUsedCount,
                weeklyScoreDelta = weeklyDelta,
                focusMinutes = focusMins,
                utilityMinutes = utilMins,
                socialMinutes = socialMins,
                distractingMinutes = distMins,
                interruptionsCount = interruptions,
                longestFocusMinutes = longestFocus,
                topDistractionTransition = topTrans,
                todaySessions = sorted,
                topUsedApps = topUsedApps,
                yesterdayAppMinutes = yesterdayAppMins,
                appMap = appMap,
                hourlyMinutes = hourly.toList()
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    val openingState: StateFlow<OpeningBehaviourSummary> = _todayDayFlow.flatMapLatest { todayDay ->
        combine(
            repository.getSessionsForDateFlow(todayDay),
            repository.getSessionsBetweenFlow(todayDay - 6, todayDay),
            repository.getAllAppsFlow()
        ) { todaySessions, weekSessions, apps ->
            AttentionAnalyzer.analyzeOpeningBehaviour(
                todaySessions = todaySessions,
                weekSessions = weekSessions,
                appMap = apps.associateBy { it.packageName },
                todayEpochDay = todayDay,
                zoneId = zone
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        OpeningBehaviourSummary(0, 0f, List(24) { 0 }, emptyList(), emptyList(), null, null)
    )

    val patternsState: StateFlow<PatternsUiState> = _todayDayFlow.flatMapLatest { todayDay ->
        val weekAgoMs = System.currentTimeMillis() - 7 * 24 * 3600_000L
        combine(
            repository.getSessionsBetweenFlow(todayDay - 6, todayDay),
            repository.getTransitionsSinceFlow(weekAgoMs),
            repository.getAllAppsFlow(),
            repository.getActiveHabitLoopsFlow(),
            repository.getRecentFeedbackFlow()
        ) { sessions, transitions, apps, loops, feedback ->
            val appMap = apps.associateBy { it.packageName }
            val frag = AttentionAnalyzer.analyzeFragmentation(sessions, transitions, appMap)
            val matrix = AttentionAnalyzer.buildDangerHeatmap(sessions, appMap, zone)
            val repeatedSeqs = AttentionAnalyzer.detectRepeatedSequences(sessions, appMap, zone)
            val hourlySwitches = IntArray(24)
            transitions.filter { it.previousPackage != "UNLOCK" }.forEach { t ->
                val hr = Instant.ofEpochMilli(t.timestamp).atZone(zone).hour
                hourlySwitches[hr]++
            }
            val uninterrupted = sessions
                .filter { it.duration >= 10 * 60_000L }
                .sortedByDescending { it.duration }
                .take(5)
            val mlInsights = AttentionMLEngine.analyze(sessions, transitions, appMap, todayDay, zone)
            PatternsUiState(frag, loops, repeatedSeqs, hourlySwitches.toList(), uninterrupted, matrix, sessions, appMap, feedback, mlInsights)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PatternsUiState())

    val reportsState: StateFlow<ReportsUiState> = _todayDayFlow.flatMapLatest { todayDay ->
        combine(
            repository.getSessionsBetweenFlow(todayDay - 59, todayDay),
            repository.getAllAppsFlow()
        ) { sixtyDaySessions, apps ->
            val appMap = apps.associateBy { it.packageName }
            val weekCurrent = sixtyDaySessions.filter { it.sessionDate in (todayDay - 6)..todayDay }
            val weekPrev = sixtyDaySessions.filter { it.sessionDate in (todayDay - 13)..(todayDay - 7) }
            val monthCurrent = sixtyDaySessions.filter { it.sessionDate in (todayDay - 29)..todayDay }
            val monthPrev = sixtyDaySessions.filter { it.sessionDate in (todayDay - 59)..(todayDay - 30) }

            ReportsUiState(
                weeklyReport = AttentionAnalyzer.buildPeriodReport(weekCurrent, weekPrev, appMap, 7, todayDay, zone),
                monthlyReport = AttentionAnalyzer.buildPeriodReport(monthCurrent, monthPrev, appMap, 30, todayDay, zone)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportsUiState())

    val wellnessRewardsState: StateFlow<WellnessRewardSummary> = _todayDayFlow.flatMapLatest { todayDay ->
        combine(
            repository.getSessionsBetweenFlow(todayDay - 29, todayDay),
            repository.getAllAppsFlow(),
            repository.getMetricForDateFlow(todayDay)
        ) { thirtyDaySessions, apps, todayMetric ->
            AttentionAnalyzer.computeWellnessRewards(
                thirtyDaySessions = thirtyDaySessions,
                appMap = apps.associateBy { it.packageName },
                todayScore = todayMetric?.attentionScore ?: 0,
                todayEpochDay = todayDay,
                zoneId = zone
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        WellnessRewardSummary(0, 0, 0, 0, 120, 0, "Ready to track", "WHO / NIMHANS Guide: Keep recreational use ≤ 2h & rest eyes every 30–45m.", emptyList())
    )

    val appStatsToday: StateFlow<List<AppUsageStat>> = _todayDayFlow.flatMapLatest { todayDay ->
        combine(
            repository.getSessionsForDateFlow(todayDay),
            repository.getAllAppsFlow()
        ) { sessions, apps ->
            buildAppStats(sessions, apps.associateBy { it.packageName })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun buildAppStatsForRange(daysBack: Int): StateFlow<List<AppUsageStat>> = _todayDayFlow.flatMapLatest { todayDay ->
        val startDay = if (daysBack == 1) todayDay - 1 else todayDay - (daysBack - 1).coerceAtLeast(0)
        val endDay = if (daysBack == 1) todayDay - 1 else todayDay
        combine(
            repository.getSessionsBetweenFlow(startDay, endDay),
            repository.getAllAppsFlow()
        ) { sessions, apps ->
            buildAppStats(sessions, apps.associateBy { it.packageName })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun buildAppStats(sessions: List<UsageSessionEntity>, appMap: Map<String, AppEntity>): List<AppUsageStat> {
        return sessions.groupBy { it.packageName }
            .map { (pkg, list) ->
                val sortedDurs = list.map { it.duration }.sorted()
                val total = sortedDurs.sum()
                val median = sortedDurs[sortedDurs.size / 2]
                val longest = sortedDurs.last()
                val avg = total / list.size
                val prev = list.mapNotNull { it.previousPackage }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                val next = list.mapNotNull { it.nextPackage }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                val peakHr = list.groupBy { Instant.ofEpochMilli(it.startTime).atZone(zone).hour }.maxByOrNull { it.value.size }?.key

                AppUsageStat(
                    packageName = pkg,
                    appName = appMap[pkg]?.appName ?: pkg.substringAfterLast('.'),
                    category = appMap[pkg]?.category ?: AppCategory.UTILITY,
                    totalDurationMillis = total,
                    sessionCount = list.size,
                    medianDurationMillis = median,
                    longestDurationMillis = longest,
                    averageDurationMillis = avg,
                    precedingAppName = prev?.let { appMap[it]?.appName ?: it.substringAfterLast('.') },
                    followingAppName = next?.let { appMap[it]?.appName ?: it.substringAfterLast('.') },
                    typicalHour = peakHr
                )
            }
            .sortedByDescending { it.totalDurationMillis }
    }

    fun getSessionsBetween(startDay: Long, endDay: Long) = repository.getSessionsBetweenFlow(startDay, endDay)

    fun refreshUsage() {
        _todayDayFlow.value = LocalDate.now(zone).toEpochDay()
        _permissionRefreshTrigger.value++
        viewModelScope.launch {
            repository.cleanUninstalledApps()
            repository.syncTodayAndRecentUsage()
        }
    }

    suspend fun loadLaunchableApps(): List<AppEntity> = repository.getLaunchableInstalledApps()

    fun saveApps(apps: List<AppEntity>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveApps(apps)
            onDone()
        }
    }

    fun updateAppCategory(app: AppEntity, category: AppCategory) {
        viewModelScope.launch {
            repository.upsertApp(app.copy(category = category))
        }
    }

    fun toggleAppTracked(app: AppEntity) {
        viewModelScope.launch {
            repository.upsertApp(app.copy(isTracked = !app.isTracked))
        }
    }

    fun completeOnboarding(workStart: Int, workEnd: Int, dailyInsights: Boolean, warnings: Boolean) {
        viewModelScope.launch {
            repository.saveRoutineConfig(workStart, workEnd, dailyInsights, warnings)
            repository.setOnboardingCompleted(true)
            repository.syncTodayAndRecentUsage()
        }
    }

    fun saveRoutineConfig(workStart: Int, workEnd: Int, dailyInsights: Boolean, warnings: Boolean) {
        viewModelScope.launch {
            repository.saveRoutineConfig(workStart, workEnd, dailyInsights, warnings)
        }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setMonitoringEnabled(enabled) }
    }

    fun dismissHabitLoop(id: Long) {
        viewModelScope.launch { repository.dismissHabitLoop(id) }
    }

    fun submitFeedback(packageName: String, reason: FeedbackReason) {
        viewModelScope.launch { repository.submitFeedback(packageName, reason) }
    }

    fun saveLimit(packageName: String, limitMinutes: Int, warningPct: Int, enabled: Boolean) {
        viewModelScope.launch {
            repository.saveLimit(AppLimitEntity(packageName, limitMinutes, warningPct, enabled))
        }
    }

    fun deleteLimit(packageName: String) {
        viewModelScope.launch { repository.deleteLimit(packageName) }
    }

    val studyKeywordsRaw: StateFlow<String> = repository.studyKeywordsRaw
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun saveStudyKeywords(raw: String) {
        viewModelScope.launch { repository.saveStudyKeywords(raw) }
    }

    fun updateSessionContext(sessionId: Long, tag: String?, detail: String?) {
        viewModelScope.launch { repository.updateSessionContext(sessionId, tag, detail) }
    }

    suspend fun exportCsv(): String = repository.exportLocalDataCsv()

    fun deleteHistoricalData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteHistoricalData()
            onDone()
        }
    }

    fun resetAllSettings(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.resetAllSettingsAndData()
            onDone()
        }
    }
}

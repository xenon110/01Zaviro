package com.pulse.app.domain.model

enum class AppCategory(val label: String) {
    FOCUS("Productive"),
    UTILITY("Normal"),
    SOCIAL("Social"),
    DISTRACTING("Distraction")
}

enum class TransitionType(val label: String) {
    UNLOCK_TO_DISTRACTION("Unlock-associated opening"),
    FOCUS_TO_DISTRACTION("Focus-to-distraction transition"),
    REPEATED_SWITCH("Repeated app switching"),
    SHORT_SESSION("Repeated short-session behaviour"),
    NORMAL("Normal transition")
}

enum class FeedbackReason(val label: String) {
    NEEDED_IT("Needed it"),
    TAKING_BREAK("Taking a break"),
    HABIT("Habit"),
    AVOIDING_TASK("Avoiding another task"),
    OTHER("Other")
}

enum class ConfidenceLevel(val label: String) {
    INSUFFICIENT("Insufficient data"),
    LOW("Low confidence"),
    MODERATE("Moderate confidence"),
    HIGH("High confidence")
}

data class FragmentationSummary(
    val switchCount: Int,
    val shortSessionCount: Int,
    val avgMinutesBetweenSwitches: Float,
    val focusInterruptionsByDistracting: Int,
    val focusInterruptionsByUtility: Int,
    val interruptedFocusPercent: Int,
    val mostCommonInterruptingApp: String?,
    val topTransitions: List<TransitionPairStat>
)

data class TransitionPairStat(
    val previousPackage: String,
    val previousAppName: String,
    val currentPackage: String,
    val currentAppName: String,
    val count: Int,
    val probabilityPercent: Int
)

data class AttentionCapacitySummary(
    val medianUninterruptedFocusMinutes: Int,
    val longestUninterruptedFocusMinutes: Int,
    val consistencyPercent: Int,
    val focusInterruptionCount: Int,
    val avgRecoveryMinutes: Int,
    val sevenDayFocusMinutes: List<Pair<String, Int>>
)

data class RadarProfile(
    val focusDepth: Int,
    val attentionSpan: Int,
    val reflexShield: Int,
    val switchingTax: Int,
    val recoveryAbility: Int
)

data class AppUsageStat(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val totalDurationMillis: Long,
    val sessionCount: Int,
    val medianDurationMillis: Long,
    val longestDurationMillis: Long,
    val averageDurationMillis: Long,
    val precedingAppName: String?,
    val followingAppName: String?,
    val typicalHour: Int?
)

data class RepeatedSequenceStat(
    val packageNames: List<String>,
    val appNames: List<String>,
    val count: Int,
    val peakWindowLabel: String
)

data class AppOpeningStat(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val openings: Int,
    val totalDurationMillis: Long,
    val averageDurationMillis: Long,
    val shortSessionCount: Int,
    val repeatedOpeningsCount: Int,
    val avgMinutesBetweenOpenings: Float,
    val peakTwoHourStart: Int?,
    val peakTwoHourCount: Int
)

data class OpeningBehaviourSummary(
    val totalOpenings: Int,
    val avgMinutesBetweenOpenings: Float,
    val hourlyOpenings: List<Int>,
    val sevenDayDailyOpenings: List<Pair<String, Int>>,
    val appStats: List<AppOpeningStat>,
    val firstOpenedApp: Pair<String, Long>?,
    val lastOpenedApp: Pair<String, Long>?
)

data class PeriodReportSummary(
    val totalScreenTimeMillis: Long,
    val totalOpenings: Int,
    val totalSessions: Int,
    val avgSessionMillis: Long,
    val longestSessionMillis: Long,
    val mostOpenedApp: AppUsageStat?,
    val mostTimeApp: AppUsageStat?,
    val mostActiveHour: Int?,
    val mostActiveDayLabel: String?,
    val screenTimeDeltaPct: Int?,
    val openingsDeltaPct: Int?,
    val dailyUsageTrend: List<Pair<String, Int>>,
    val appComparisons: List<AppUsageStat>
)

data class RewardBadge(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean
)

data class WellnessRewardSummary(
    val todayPoints: Int,
    val currentStreakDays: Int,
    val totalStarsEarned: Int,
    val recreationalMinutesToday: Int,
    val recreationalTargetMinutes: Int,
    val lateNightDistractingMinutesToday: Int,
    val benchmarkStatusLabel: String,
    val guidelineTip: String,
    val badges: List<RewardBadge>
)

enum class SessionContextTag(val label: String) {
    STUDY("Study"),
    DISTRACTION("Distraction"),
    SOCIAL("Social")
}

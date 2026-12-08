package com.pulse.app.domain.algorithm

import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.AttentionMetricEntity
import com.pulse.app.data.local.entity.HabitLoopEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.AppOpeningStat
import com.pulse.app.domain.model.AppUsageStat
import com.pulse.app.domain.model.AttentionCapacitySummary
import com.pulse.app.domain.model.ConfidenceLevel
import com.pulse.app.domain.model.FragmentationSummary
import com.pulse.app.domain.model.OpeningBehaviourSummary
import com.pulse.app.domain.model.PeriodReportSummary
import com.pulse.app.domain.model.RadarProfile
import com.pulse.app.domain.model.RepeatedSequenceStat
import com.pulse.app.domain.model.RewardBadge
import com.pulse.app.domain.model.TransitionPairStat
import com.pulse.app.domain.model.TransitionType
import com.pulse.app.domain.model.WellnessRewardSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure analytical engine computing all behavioural metrics exclusively from
 * observed UsageSessionEntity and AppTransitionEntity records.
 */
object AttentionAnalyzer {

    private const val SHORT_SESSION_THRESHOLD_MS = 30_000L
    private const val MIN_RELIABLE_SESSIONS = 4

    fun computeConfidence(sessionCount: Int, totalActiveMillis: Long): Pair<Float, ConfidenceLevel> {
        val coverage = ((sessionCount / 12f).coerceIn(0f, 1f) * 0.5f) +
            ((totalActiveMillis / (90 * 60_000f)).coerceIn(0f, 1f) * 0.5f)
        val level = when {
            sessionCount < MIN_RELIABLE_SESSIONS || totalActiveMillis < 5 * 60_000L -> ConfidenceLevel.INSUFFICIENT
            coverage < 0.45f -> ConfidenceLevel.LOW
            coverage < 0.75f -> ConfidenceLevel.MODERATE
            else -> ConfidenceLevel.HIGH
        }
        return coverage.coerceIn(0f, 1f) to level
    }

    fun analyzeFragmentation(
        sessions: List<UsageSessionEntity>,
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>
    ): FragmentationSummary {
        if (sessions.isEmpty()) {
            return FragmentationSummary(0, 0, 0f, 0, 0, 0, null, emptyList())
        }

        val sorted = sessions.sortedBy { it.startTime }
        val shortCount = sorted.count { it.duration < SHORT_SESSION_THRESHOLD_MS }

        val gapsMillis = mutableListOf<Long>()
        var focusSessions = 0
        var interruptedByDistracting = 0
        var interruptedByUtility = 0
        val interruptingCounts = mutableMapOf<String, Int>()

        for (i in 0 until sorted.size) {
            val curr = sorted[i]
            val currCat = appMap[curr.packageName]?.category ?: AppCategory.UTILITY
            if (currCat == AppCategory.FOCUS) {
                focusSessions++
                val next = sorted.getOrNull(i + 1)
                if (next != null && next.packageName != curr.packageName && (next.startTime - curr.endTime) <= 30_000L) {
                    val nextCat = appMap[next.packageName]?.category ?: AppCategory.UTILITY
                    if (nextCat == AppCategory.DISTRACTING) {
                        interruptedByDistracting++
                        interruptingCounts[next.packageName] = (interruptingCounts[next.packageName] ?: 0) + 1
                    } else if (nextCat == AppCategory.UTILITY) {
                        interruptedByUtility++
                    }
                }
            }
            if (i > 0) {
                val gap = (curr.startTime - sorted[i - 1].endTime).coerceAtLeast(0L)
                if (gap <= 10 * 60_000L) gapsMillis.add(gap)
            }
        }

        val avgGapMins = if (gapsMillis.isNotEmpty()) {
            (gapsMillis.average() / 60_000.0).toFloat()
        } else 0f

        val interruptedPct = if (focusSessions > 0) {
            ((interruptedByDistracting.toFloat() / focusSessions) * 100).roundToInt().coerceIn(0, 100)
        } else 0

        val topInterruptPkg = interruptingCounts.maxByOrNull { it.value }?.key
        val topInterruptName = topInterruptPkg?.let { appMap[it]?.appName ?: it }

        // Transition pair stats
        val validTransitions = transitions.filter { it.previousPackage != "UNLOCK" }
        val sourceTotals = validTransitions.groupingBy { it.previousPackage }.eachCount()
        val pairStats = validTransitions
            .groupingBy { it.previousPackage to it.currentPackage }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (pair, count) ->
                val totalFromSrc = (sourceTotals[pair.first] ?: count).coerceAtLeast(1)
                val prob = ((count.toFloat() / totalFromSrc) * 100).roundToInt().coerceIn(1, 100)
                TransitionPairStat(
                    previousPackage = pair.first,
                    previousAppName = appMap[pair.first]?.appName ?: pair.first.substringAfterLast('.'),
                    currentPackage = pair.second,
                    currentAppName = appMap[pair.second]?.appName ?: pair.second.substringAfterLast('.'),
                    count = count,
                    probabilityPercent = prob
                )
            }

        return FragmentationSummary(
            switchCount = validTransitions.size,
            shortSessionCount = shortCount,
            avgMinutesBetweenSwitches = avgGapMins,
            focusInterruptionsByDistracting = interruptedByDistracting,
            focusInterruptionsByUtility = interruptedByUtility,
            interruptedFocusPercent = interruptedPct,
            mostCommonInterruptingApp = topInterruptName,
            topTransitions = pairStats
        )
    }

    fun analyzeAttentionCapacity(
        weekSessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AttentionCapacitySummary {
        val focusSessions = weekSessions.filter {
            (appMap[it.packageName]?.category ?: AppCategory.UTILITY) == AppCategory.FOCUS
        }.sortedBy { it.startTime }

        val durationsMins = focusSessions.map { (it.duration / 60_000L).toInt() }.sorted()
        val medianMins = if (durationsMins.isNotEmpty()) durationsMins[durationsMins.size / 2] else 0
        val longestMins = durationsMins.maxOrNull() ?: 0

        val consistentCount = durationsMins.count { it >= 15 }
        val consistencyPct = if (durationsMins.isNotEmpty()) {
            ((consistentCount.toFloat() / durationsMins.size) * 100).roundToInt()
        } else 0

        // Recovery time: time after a distracting interruption until next Focus session
        val allSorted = weekSessions.sortedBy { it.startTime }
        val recoveryMins = mutableListOf<Int>()
        var interruptionCount = 0
        for (i in 0 until allSorted.size - 1) {
            val s = allSorted[i]
            val cat = appMap[s.packageName]?.category ?: AppCategory.UTILITY
            val next = allSorted[i + 1]
            val nextCat = appMap[next.packageName]?.category ?: AppCategory.UTILITY
            if (cat == AppCategory.FOCUS && nextCat == AppCategory.DISTRACTING && (next.startTime - s.endTime) <= 30_000L) {
                interruptionCount++
                val nextFocus = allSorted.drop(i + 2).firstOrNull {
                    (appMap[it.packageName]?.category ?: AppCategory.UTILITY) == AppCategory.FOCUS
                }
                if (nextFocus != null) {
                    val rec = ((nextFocus.startTime - next.startTime) / 60_000L).toInt().coerceIn(1, 120)
                    recoveryMins.add(rec)
                }
            }
        }
        val avgRecovery = if (recoveryMins.isNotEmpty()) recoveryMins.average().roundToInt() else 0

        val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val sevenDay = (6 downTo 0).map { offset ->
            val d = todayEpochDay - offset
            val label = LocalDate.ofEpochDay(d).format(dayFmt)
            val mins = weekSessions
                .filter { it.sessionDate == d && (appMap[it.packageName]?.category == AppCategory.FOCUS) }
                .sumOf { it.duration / 60_000L }
                .toInt()
            label to mins
        }

        return AttentionCapacitySummary(
            medianUninterruptedFocusMinutes = medianMins,
            longestUninterruptedFocusMinutes = longestMins,
            consistencyPercent = consistencyPct,
            focusInterruptionCount = interruptionCount,
            avgRecoveryMinutes = avgRecovery,
            sevenDayFocusMinutes = sevenDay
        )
    }

    fun computeDailyMetric(
        dateEpochDay: Long,
        daySessions: List<UsageSessionEntity>,
        dayTransitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>
    ): AttentionMetricEntity {
        val totalMs = daySessions.sumOf { it.duration }
        val (coverage, _) = computeConfidence(daySessions.size, totalMs)

        val focusMs = daySessions.filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.FOCUS }.sumOf { it.duration }
        val distractMs = daySessions.filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.DISTRACTING }.sumOf { it.duration }
        val activeTotal = (focusMs + distractMs).coerceAtLeast(1L)

        // 1. Focus Depth (0-100): ratio of focus vs distracting time
        val focusDepth = ((focusMs.toFloat() / activeTotal) * 100f).roundToInt().coerceIn(15, 100)

        // 2. Attention Span (0-100): median focus session vs 30m target
        val focusDurations = daySessions
            .filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.FOCUS }
            .map { it.duration / 60_000f }
            .sorted()
        val medianFocusMin = if (focusDurations.isNotEmpty()) focusDurations[focusDurations.size / 2] else 0f
        val attentionSpan = ((medianFocusMin / 30f) * 100f).roundToInt().coerceIn(15, 100)

        // 3. Reflex Shield (0-100): penalty for unlock-associated distracting opens
        val unlockDistracts = daySessions.count {
            it.wasUnlockAssociated && ContextClassifier.effectiveCategory(it, appMap) == AppCategory.DISTRACTING
        }
        val reflexShield = (100 - unlockDistracts * 10).coerceIn(15, 100)

        // 4. Switching Tax (0-100, higher = lower fragmentation)
        val rapidSwitches = dayTransitions.count {
            it.transitionType == TransitionType.REPEATED_SWITCH || it.transitionType == TransitionType.SHORT_SESSION
        }
        val switchingTax = (100 - rapidSwitches * 7).coerceIn(15, 100)

        // 5. Recovery Ability (0-100): penalty for focus-to-distraction escapes
        val focusEscapes = dayTransitions.count { it.transitionType == TransitionType.FOCUS_TO_DISTRACTION }
        val recoveryAbility = (100 - focusEscapes * 12).coerceIn(15, 100)

        val composite = ((focusDepth * 0.30f) + (attentionSpan * 0.20f) + (reflexShield * 0.20f) +
            (switchingTax * 0.15f) + (recoveryAbility * 0.15f)).roundToInt().coerceIn(0, 100)

        return AttentionMetricEntity(
            date = dateEpochDay,
            attentionScore = composite,
            focusDepth = focusDepth,
            attentionSpan = attentionSpan,
            reflexShield = reflexShield,
            switchingTax = switchingTax,
            recoveryAbility = recoveryAbility,
            dataCoverage = coverage
        )
    }

    fun detectHabitLoops(
        transitions: List<AppTransitionEntity>,
        minOccurrences: Int = 3
    ): List<HabitLoopEntity> {
        val grouped = transitions
            .filter { it.previousPackage != it.currentPackage }
            .groupBy { "${it.previousPackage}->${it.currentPackage}" }

        return grouped
            .filter { it.value.size >= minOccurrences }
            .map { (seq, list) ->
                HabitLoopEntity(
                    sequence = seq,
                    occurrenceCount = list.size,
                    firstDetected = list.minOf { it.timestamp },
                    lastDetected = list.maxOf { it.timestamp },
                    confidence = (list.size / 10f).coerceIn(0.3f, 1.0f),
                    dismissed = false
                )
            }
            .sortedByDescending { it.occurrenceCount }
    }

    /**
     * Builds a 7 (Sun..Sat) x 24 (0..23) intensity matrix of distracting sessions.
     */
    fun buildDangerHeatmap(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Array<FloatArray> {
        val minutesMatrix = Array(7) { FloatArray(24) }
        val hasDistracting = sessions.any { appMap[it.packageName]?.category == AppCategory.DISTRACTING }
        for (s in sessions) {
            val cat = appMap[s.packageName]?.category ?: AppCategory.UTILITY
            if (hasDistracting && cat != AppCategory.DISTRACTING) continue
            val zdt = Instant.ofEpochMilli(s.startTime).atZone(zoneId)
            val dayIdx = zdt.dayOfWeek.value % 7 // Sunday = 0, Monday = 1, ..., Saturday = 6
            val hour = zdt.hour
            minutesMatrix[dayIdx][hour] += (s.duration / 60_000f).coerceAtLeast(0.5f)
        }
        val maxMins = minutesMatrix.maxOfOrNull { row -> row.maxOrNull() ?: 0f }?.coerceAtLeast(10f) ?: 10f
        return Array(7) { d ->
            FloatArray(24) { h -> (minutesMatrix[d][h] / maxMins).coerceIn(0f, 1f) }
        }
    }

    fun generateRecommendations(
        sessions: List<UsageSessionEntity>,
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<String> {
        val recs = mutableListOf<String>()
        if (sessions.size < MIN_RELIABLE_SESSIONS) {
            return listOf("Keep using your phone normally. Pulse needs at least $MIN_RELIABLE_SESSIONS sessions to surface reliable behavioural patterns.")
        }

        // Peak distracting hour
        val distractingByHour = sessions
            .filter { appMap[it.packageName]?.category == AppCategory.DISTRACTING }
            .groupBy { Instant.ofEpochMilli(it.startTime).atZone(zoneId).hour }
        val peakHourEntry = distractingByHour.maxByOrNull { it.value.sumOf { s -> s.duration } }
        if (peakHourEntry != null) {
            val topApp = peakHourEntry.value.groupBy { it.packageName }.maxByOrNull { it.value.size }?.key
            val appName = topApp?.let { appMap[it]?.appName } ?: "distracting apps"
            recs.add("Observed pattern: You frequently open $appName between %02d:00 and %02d:00.".format(peakHourEntry.key, (peakHourEntry.key + 1) % 24))
        }

        // Top transition
        val topTrans = transitions
            .filter { it.previousPackage != "UNLOCK" }
            .groupBy { it.previousPackage to it.currentPackage }
            .maxByOrNull { it.value.size }
        if (topTrans != null && topTrans.value.size >= 2) {
            val fromName = appMap[topTrans.key.first]?.appName ?: topTrans.key.first.substringAfterLast('.')
            val toName = appMap[topTrans.key.second]?.appName ?: topTrans.key.second.substringAfterLast('.')
            recs.add("Repeated transition: $fromName → $toName occurred ${topTrans.value.size} times recently.")
        }

        // Longest focus window time of day
        val focusSessions = sessions.filter { appMap[it.packageName]?.category == AppCategory.FOCUS }
        if (focusSessions.isNotEmpty()) {
            val morningFocus = focusSessions.filter {
                Instant.ofEpochMilli(it.startTime).atZone(zoneId).hour in 5..11
            }.map { it.duration }.average()
            val eveningFocus = focusSessions.filter {
                Instant.ofEpochMilli(it.startTime).atZone(zoneId).hour in 17..23
            }.map { it.duration }.average()
            if (!morningFocus.isNaN() && !eveningFocus.isNaN() && morningFocus > eveningFocus * 1.2) {
                recs.add("Your uninterrupted Focus sessions are longer on mornings than evenings.")
            }
        }

        return recs
    }

    fun buildAppUsageStats(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<AppUsageStat> {
        return sessions.groupBy { it.packageName }
            .map { (pkg, list) ->
                val sortedDurs = list.map { it.duration }.sorted()
                val total = sortedDurs.sum()
                val median = sortedDurs[sortedDurs.size / 2]
                val longest = sortedDurs.last()
                val avg = total / list.size
                val prev = list.mapNotNull { it.previousPackage }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                val next = list.mapNotNull { it.nextPackage }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                val peakHr = list.groupBy { Instant.ofEpochMilli(it.startTime).atZone(zoneId).hour }.maxByOrNull { it.value.size }?.key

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

    fun analyzeOpeningBehaviour(
        todaySessions: List<UsageSessionEntity>,
        weekSessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): OpeningBehaviourSummary {
        val sortedToday = todaySessions.sortedBy { it.startTime }
        val hourlyOpenings = IntArray(24)
        val gapsMins = mutableListOf<Float>()
        for (i in sortedToday.indices) {
            val hr = Instant.ofEpochMilli(sortedToday[i].startTime).atZone(zoneId).hour
            hourlyOpenings[hr]++
            if (i > 0) {
                val gap = ((sortedToday[i].startTime - sortedToday[i - 1].endTime).coerceAtLeast(0L)) / 60_000f
                if (gap <= 120f) gapsMins.add(gap)
            }
        }
        val overallAvgGap = if (gapsMins.isNotEmpty()) gapsMins.average().toFloat() else 0f

        val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val sevenDayOpenings = (6 downTo 0).map { offset ->
            val d = todayEpochDay - offset
            val label = LocalDate.ofEpochDay(d).format(dayFmt)
            val count = weekSessions.count { it.sessionDate == d }
            label to count
        }

        val appStats = sortedToday.groupBy { it.packageName }.map { (pkg, list) ->
            val sorted = list.sortedBy { it.startTime }
            val totalMs = sorted.sumOf { it.duration }
            val avgMs = totalMs / sorted.size
            val shortCount = sorted.count { it.duration < 120_000L }
            var repeatedCount = 0
            val appGaps = mutableListOf<Float>()
            for (i in 1 until sorted.size) {
                val gapMs = (sorted[i].startTime - sorted[i - 1].endTime).coerceAtLeast(0L)
                val gapMin = gapMs / 60_000f
                if (gapMin <= 5f) repeatedCount++
                if (gapMin <= 240f) appGaps.add(gapMin)
            }
            val appAvgGap = if (appGaps.isNotEmpty()) appGaps.average().toFloat() else 0f

            // Peak 2-hour window for this app
            val hrCounts = IntArray(24)
            sorted.forEach { s -> hrCounts[Instant.ofEpochMilli(s.startTime).atZone(zoneId).hour]++ }
            var bestWindowStart: Int? = null
            var bestWindowCount = 0
            for (h in 0..22) {
                val c = hrCounts[h] + hrCounts[h + 1]
                if (c > bestWindowCount) {
                    bestWindowCount = c
                    bestWindowStart = h
                }
            }

            AppOpeningStat(
                packageName = pkg,
                appName = appMap[pkg]?.appName ?: pkg.substringAfterLast('.'),
                category = appMap[pkg]?.category ?: AppCategory.UTILITY,
                openings = sorted.size,
                totalDurationMillis = totalMs,
                averageDurationMillis = avgMs,
                shortSessionCount = shortCount,
                repeatedOpeningsCount = repeatedCount,
                avgMinutesBetweenOpenings = appAvgGap,
                peakTwoHourStart = bestWindowStart,
                peakTwoHourCount = bestWindowCount
            )
        }.sortedByDescending { it.openings }

        val firstOpened = sortedToday.firstOrNull()?.let {
            (appMap[it.packageName]?.appName ?: it.packageName.substringAfterLast('.')) to it.startTime
        }
        val lastOpened = sortedToday.lastOrNull()?.let {
            (appMap[it.packageName]?.appName ?: it.packageName.substringAfterLast('.')) to it.startTime
        }

        return OpeningBehaviourSummary(
            totalOpenings = sortedToday.size,
            avgMinutesBetweenOpenings = overallAvgGap,
            hourlyOpenings = hourlyOpenings.toList(),
            sevenDayDailyOpenings = sevenDayOpenings,
            appStats = appStats,
            firstOpenedApp = firstOpened,
            lastOpenedApp = lastOpened
        )
    }

    fun detectRepeatedSequences(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        minOccurrences: Int = 2
    ): List<RepeatedSequenceStat> {
        val sorted = sessions.sortedBy { it.startTime }
        if (sorted.size < 3) return emptyList()

        // Collapse consecutive identical apps and split on >10m idle gaps
        val chains = mutableListOf<List<UsageSessionEntity>>()
        var current = mutableListOf<UsageSessionEntity>()
        for (s in sorted) {
            val prev = current.lastOrNull()
            if (prev == null) {
                current.add(s)
            } else if ((s.startTime - prev.endTime) > 10 * 60_000L) {
                if (current.size >= 3) chains.add(current)
                current = mutableListOf(s)
            } else if (prev.packageName != s.packageName) {
                current.add(s)
            }
        }
        if (current.size >= 3) chains.add(current)

        val seqOccurrences = mutableMapOf<List<String>, MutableList<Int>>()
        for (chain in chains) {
            for (len in listOf(4, 3)) {
                if (chain.size < len) continue
                for (i in 0..chain.size - len) {
                    val slice = chain.subList(i, i + len)
                    val pkgs = slice.map { it.packageName }
                    if (pkgs.toSet().size >= 2) {
                        val hour = Instant.ofEpochMilli(slice.first().startTime).atZone(zoneId).hour
                        seqOccurrences.getOrPut(pkgs) { mutableListOf() }.add(hour)
                    }
                }
            }
        }

        return seqOccurrences
            .filter { it.value.size >= minOccurrences }
            .entries
            .sortedWith(compareByDescending<Map.Entry<List<String>, MutableList<Int>>> { it.value.size }.thenByDescending { it.key.size })
            .take(5)
            .map { (pkgs, hours) ->
                val peakHr = hours.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 12
                val windowLabel = "%s–%s".format(formatHourShort(peakHr), formatHourShort((peakHr + 2) % 24))
                RepeatedSequenceStat(
                    packageNames = pkgs,
                    appNames = pkgs.map { appMap[it]?.appName ?: it.substringAfterLast('.') },
                    count = hours.size,
                    peakWindowLabel = windowLabel
                )
            }
    }

    private fun formatHourShort(hour: Int): String = when {
        hour == 0 -> "12 AM"
        hour < 12 -> "$hour AM"
        hour == 12 -> "12 PM"
        else -> "${hour - 12} PM"
    }

    fun buildPeriodReport(
        currentSessions: List<UsageSessionEntity>,
        previousSessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        daysCount: Int,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PeriodReportSummary {
        val totalMs = currentSessions.sumOf { it.duration }
        val totalOpenings = currentSessions.size
        val avgMs = if (totalOpenings > 0) totalMs / totalOpenings else 0L
        val longestMs = currentSessions.maxOfOrNull { it.duration } ?: 0L

        val appComparisons = buildAppUsageStats(currentSessions, appMap, zoneId)
        val mostTimeApp = appComparisons.firstOrNull()
        val mostOpenedApp = appComparisons.maxByOrNull { it.sessionCount }

        val mostActiveHour = currentSessions
            .groupBy { Instant.ofEpochMilli(it.startTime).atZone(zoneId).hour }
            .maxByOrNull { it.value.sumOf { s -> s.duration } }?.key

        val dayFmt = if (daysCount <= 7) DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        else DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        val fullDayFmt = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())

        val dailyTrend = (daysCount - 1 downTo 0).map { offset ->
            val d = todayEpochDay - offset
            val mins = currentSessions.filter { it.sessionDate == d }.sumOf { it.duration / 60_000L }.toInt()
            LocalDate.ofEpochDay(d).format(dayFmt) to mins
        }

        val mostActiveDayEpoch = currentSessions
            .groupBy { it.sessionDate }
            .maxByOrNull { it.value.sumOf { s -> s.duration } }?.key
        val mostActiveDayLabel = mostActiveDayEpoch?.let { LocalDate.ofEpochDay(it).format(fullDayFmt) }

        val prevTotalMs = previousSessions.sumOf { it.duration }
        val screenTimeDelta = if (prevTotalMs >= 60_000L) {
            (((totalMs - prevTotalMs).toFloat() / prevTotalMs) * 100f).roundToInt()
        } else null

        val prevOpenings = previousSessions.size
        val openingsDelta = if (prevOpenings >= 5) {
            (((totalOpenings - prevOpenings).toFloat() / prevOpenings) * 100f).roundToInt()
        } else null

        return PeriodReportSummary(
            totalScreenTimeMillis = totalMs,
            totalOpenings = totalOpenings,
            totalSessions = totalOpenings,
            avgSessionMillis = avgMs,
            longestSessionMillis = longestMs,
            mostOpenedApp = mostOpenedApp,
            mostTimeApp = mostTimeApp,
            mostActiveHour = mostActiveHour,
            mostActiveDayLabel = mostActiveDayLabel,
            screenTimeDeltaPct = screenTimeDelta,
            openingsDeltaPct = openingsDelta,
            dailyUsageTrend = dailyTrend,
            appComparisons = appComparisons
        )
    }

    /**
     * Computes Focus Points, consecutive healthy-day Stars, and public-health benchmark status
     * aligned with WHO / NIMHANS SHUT Clinic adult digital hygiene guidance:
     * - Keep recreational (distracting) screen time <= 120m (2h) optimal, <= 180m (3h) ceiling.
     * - Avoid screens 30-60m before sleep (22:30 - 05:00).
     * - Take breaks every 30-45m and build uninterrupted focus blocks.
     */
    fun computeWellnessRewards(
        thirtyDaySessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        todayScore: Int,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WellnessRewardSummary {
        val targetMins = 120 // 2h recreational target
        val ceilingMins = 180 // 3h recreational ceiling

        fun isLateNight(startMillis: Long): Boolean {
            val zdt = Instant.ofEpochMilli(startMillis).atZone(zoneId)
            val hr = zdt.hour
            val min = zdt.minute
            return (hr == 22 && min >= 30) || hr >= 23 || hr < 5
        }

        fun pointsForDay(daySessions: List<UsageSessionEntity>, dayScore: Int?): Int {
            if (daySessions.isEmpty()) return 0
            val distMins = (daySessions.filter { appMap[it.packageName]?.category == AppCategory.DISTRACTING }
                .sumOf { it.duration } / 60_000L).toInt()
            val focusBlocks = daySessions.count {
                appMap[it.packageName]?.category == AppCategory.FOCUS && it.duration >= 15 * 60_000L
            }
            val lateNightDist = daySessions.any {
                appMap[it.packageName]?.category == AppCategory.DISTRACTING && isLateNight(it.startTime)
            }

            var pts = 0
            pts += when {
                distMins <= targetMins -> 30
                distMins <= ceilingMins -> 15
                else -> 0
            }
            pts += (focusBlocks * 10).coerceAtMost(35)
            if (!lateNightDist) pts += 15
            if ((dayScore ?: 0) >= 70) pts += 20
            return pts.coerceIn(0, 100)
        }

        val byDay = thirtyDaySessions.groupBy { it.sessionDate }
        val todaySessions = byDay[todayEpochDay].orEmpty()
        val todayPoints = pointsForDay(todaySessions, todayScore)
        val recTodayMins = (todaySessions.filter { appMap[it.packageName]?.category == AppCategory.DISTRACTING }
            .sumOf { it.duration } / 60_000L).toInt()
        val lateNightTodayMins = (todaySessions.filter {
            appMap[it.packageName]?.category == AppCategory.DISTRACTING && isLateNight(it.startTime)
        }.sumOf { it.duration } / 60_000L).toInt()

        // Count productive days (>= 55 pts) and current streak
        var totalStars = 0
        var streak = 0
        var streakBroken = false
        for (offset in 0..29) {
            val d = todayEpochDay - offset
            val list = byDay[d].orEmpty()
            val pts = if (d == todayEpochDay) todayPoints else pointsForDay(list, if (list.isNotEmpty()) 70 else 0)
            val isProductive = list.isNotEmpty() && pts >= 55
            if (isProductive) {
                totalStars++
                if (!streakBroken) streak++
            } else if (offset > 0) {
                // Allow today to still be in progress without breaking yesterday's streak
                streakBroken = true
            }
        }

        val statusLabel = when {
            todaySessions.isEmpty() -> "Ready to track"
            recTodayMins <= targetMins -> "Within 2h healthy limit"
            recTodayMins <= ceilingMins -> "Approaching 3h ceiling"
            else -> "Above 3h recreational limit"
        }

        val tip = when {
            lateNightTodayMins > 0 -> "NIMHANS Sleep Guide: Pause distracting apps 30–60m before bed."
            recTodayMins > ceilingMins -> "Public Health Guide: Aim for ≤ 2–3h daily recreational screen time."
            todaySessions.any { it.duration >= 45 * 60_000L } -> "Digital Hygiene: Take a 5-min eye & posture break every 30–45m."
            else -> "WHO / NIMHANS Guide: Keep recreational use ≤ 2h & rest eyes every 30–45m."
        }

        val weekFocusBlocks = (0..6).sumOf { off ->
            byDay[todayEpochDay - off].orEmpty().count {
                appMap[it.packageName]?.category == AppCategory.FOCUS && it.duration >= 15 * 60_000L
            }
        }
        val cleanSleepDays = (0..6).count { off ->
            val list = byDay[todayEpochDay - off].orEmpty()
            list.isNotEmpty() && list.none {
                appMap[it.packageName]?.category == AppCategory.DISTRACTING && isLateNight(it.startTime)
            }
        }

        val badges = listOf(
            RewardBadge("starter", "Starter Star", "1+ healthy day (≥55 pts)", totalStars >= 1),
            RewardBadge("streak3", "3-Day Star", "3 consecutive healthy days", streak >= 3),
            RewardBadge("streak7", "7-Day Gold Star", "7 consecutive healthy days", streak >= 7),
            RewardBadge("minimalist", "2h Balance", "Recreational use ≤ 2h today", todaySessions.isNotEmpty() && recTodayMins <= targetMins),
            RewardBadge("deepwork", "Focus Builder", "3+ deep focus blocks (≥15m) this week", weekFocusBlocks >= 3),
            RewardBadge("sleep", "Sleep Guardian", "3+ nights screen-free after 10:30 PM", cleanSleepDays >= 3)
        )

        return WellnessRewardSummary(
            todayPoints = todayPoints,
            currentStreakDays = streak,
            totalStarsEarned = totalStars,
            recreationalMinutesToday = recTodayMins,
            recreationalTargetMinutes = targetMins,
            lateNightDistractingMinutesToday = lateNightTodayMins,
            benchmarkStatusLabel = statusLabel,
            guidelineTip = tip,
            badges = badges
        )
    }
}

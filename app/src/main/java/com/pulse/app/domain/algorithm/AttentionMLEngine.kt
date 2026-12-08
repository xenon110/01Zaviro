package com.pulse.app.domain.algorithm

import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class SessionClusterSummary(
    val label: String,
    val count: Int,
    val percent: Int,
    val avgDurationSeconds: Long
)

data class MarkovPrediction(
    val fromApp: String,
    val toApp: String,
    val probabilityPercent: Int
)

data class MlPatternSummary(
    val hasEnoughData: Boolean = false,
    val clusters: List<SessionClusterSummary> = emptyList(),
    val peakRiskHourLabel: String = "—",
    val peakRiskPercent: Int = 0,
    val peakFocusHourLabel: String = "—",
    val peakFocusPercent: Int = 0,
    val anomalyStatus: String = "Normal baseline",
    val anomalyZScore: Float = 0f,
    val topMarkovTransition: MarkovPrediction? = null
)

/**
 * Lightweight, 100% on-device ML & Data Science engine:
 * 1. Log-duration K-Means++ (k=3) session clustering (separates true micro-bursts, moderate, and deep blocks)
 * 2. Duration-weighted Empirical Bayes hourly risk & focus estimation (immune to sparse 1-session 2 AM noise)
 * 3. Modified Z-Score (Median + MAD) anomaly detection on daily distraction load
 * 4. Noise-filtered 1st-order Markov Chain transition predictor
 */
object AttentionMLEngine {

    private val SYSTEM_NOISE_TOKENS = listOf(
        "incallui",
        "securitycenter",
        "packageinstaller",
        "permissioncontroller",
        "com.pulse.app",
        "telecom",
        "dialer",
        "contacts",
        "launcher",
        "systemui",
        "inputmethod",
        "vending"
    )

    private fun isSystemNoise(packageName: String, appMap: Map<String, AppEntity>): Boolean {
        val lowerPkg = packageName.lowercase()
        val lowerName = appMap[packageName]?.appName?.lowercase().orEmpty()
        return SYSTEM_NOISE_TOKENS.any { token ->
            lowerPkg.contains(token) || lowerName == token
        }
    }

    fun analyze(
        sessions: List<UsageSessionEntity>,
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MlPatternSummary {
        val userSessions = sessions.filterNot { isSystemNoise(it.packageName, appMap) }
        if (userSessions.size < 6) {
            return MlPatternSummary(hasEnoughData = false)
        }

        val sorted = userSessions.sortedBy { it.startTime }

        // 1. Log-Duration K-Means (k = 3)
        val clusters = runLogDurationKMeans(sorted)

        // 2. Duration-weighted Empirical Bayes Hourly Risk & Focus Windows
        val (riskHour, riskPct, focusHour, focusPct) = computeHourlyBayesWindows(sorted, appMap, zoneId)

        // 3. Modified Z-Score (MAD) Anomaly Detection on today's distraction minutes
        val (anomalyLabel, zScore) = computeMadAnomaly(sorted, appMap, todayEpochDay)

        // 4. Noise-filtered 1st-Order Markov Chain Transition Prediction
        val topMarkov = computeTopMarkovTransition(transitions, appMap)

        return MlPatternSummary(
            hasEnoughData = true,
            clusters = clusters,
            peakRiskHourLabel = riskHour,
            peakRiskPercent = riskPct,
            peakFocusHourLabel = focusHour,
            peakFocusPercent = focusPct,
            anomalyStatus = anomalyLabel,
            anomalyZScore = zScore,
            topMarkovTransition = topMarkov
        )
    }

    private fun runLogDurationKMeans(sorted: List<UsageSessionEntity>): List<SessionClusterSummary> {
        // Use log1p(seconds) as primary axis so short (15s) vs medium (3m) vs deep (20m) never collapse
        val rawSecs = sorted.map { (it.duration / 1000.0).coerceIn(1.0, 7200.0) }
        val logVals = rawSecs.map { ln(1.0 + it).toFloat() }

        val minL = logVals.minOrNull() ?: 0f
        val maxL = logVals.maxOrNull()?.coerceAtLeast(minL + 0.5f) ?: 1f
        val norm = logVals.map { (it - minL) / (maxL - minL) }

        val sortedNorm = norm.sorted()
        val centroids = floatArrayOf(
            sortedNorm[(sortedNorm.size * 0.15).toInt().coerceIn(0, sortedNorm.lastIndex)],
            sortedNorm[(sortedNorm.size * 0.50).toInt().coerceIn(0, sortedNorm.lastIndex)],
            sortedNorm[(sortedNorm.size * 0.85).toInt().coerceIn(0, sortedNorm.lastIndex)]
        )
        val assignments = IntArray(norm.size)

        repeat(15) {
            var changed = false
            for (i in norm.indices) {
                var bestC = 0
                var bestDist = Float.MAX_VALUE
                for (c in 0..2) {
                    val d = (norm[i] - centroids[c]).pow(2)
                    if (d < bestDist) {
                        bestDist = d
                        bestC = c
                    }
                }
                if (assignments[i] != bestC) {
                    assignments[i] = bestC
                    changed = true
                }
            }
            if (!changed) return@repeat

            for (c in 0..2) {
                val members = norm.indices.filter { assignments[it] == c }
                if (members.isNotEmpty()) {
                    centroids[c] = members.map { norm[it] }.average().toFloat()
                }
            }
        }

        val clusterStats = (0..2).map { c ->
            val idxs = rawSecs.indices.filter { assignments[it] == c }
            val avgSec = if (idxs.isNotEmpty()) idxs.map { rawSecs[it] }.average().toLong() else 0L
            Pair(idxs.size, avgSec)
        }.sortedBy { it.second }

        val labels = listOf("Quick checks", "Moderate", "Deep blocks")
        val total = rawSecs.size.coerceAtLeast(1)

        return clusterStats.mapIndexed { rank, (count, avgSec) ->
            SessionClusterSummary(
                label = labels[rank],
                count = count,
                percent = ((count.toFloat() / total) * 100f).roundToInt(),
                avgDurationSeconds = avgSec
            )
        }
    }

    private fun computeHourlyBayesWindows(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId
    ): Tuple4<String, Int, String, Int> {
        val distMins = FloatArray(24)
        val focusMins = FloatArray(24)
        val totalMins = FloatArray(24)
        val counts = IntArray(24)

        for (s in sessions) {
            val hr = Instant.ofEpochMilli(s.startTime).atZone(zoneId).hour
            val mins = (s.duration / 60_000f).coerceAtLeast(0.1f)
            counts[hr]++
            totalMins[hr] += mins
            when (ContextClassifier.effectiveCategory(s, appMap)) {
                AppCategory.DISTRACTING -> distMins[hr] += mins
                AppCategory.FOCUS -> focusMins[hr] += mins
                else -> Unit
            }
        }

        val totalAll = totalMins.sum().coerceAtLeast(1f)
        val priorDist = distMins.sum() / totalAll
        val priorFocus = focusMins.sum() / totalAll
        val mWeight = 15f // Bayesian shrinkage weight (minutes) so 1-minute late-night noise cannot dominate

        var bestRiskHr = -1
        var bestRiskScore = -1f
        var bestFocusHr = -1
        var bestFocusScore = -1f

        for (h in 0..23) {
            if (counts[h] < 2 && totalMins[h] < 5f) continue
            val pRisk = (distMins[h] + mWeight * priorDist) / (totalMins[h] + mWeight)
            val pFocus = (focusMins[h] + mWeight * priorFocus) / (totalMins[h] + mWeight)
            if (distMins[h] > 0f && pRisk > bestRiskScore) {
                bestRiskScore = pRisk
                bestRiskHr = h
            }
            if (focusMins[h] > 0f && pFocus > bestFocusScore) {
                bestFocusScore = pFocus
                bestFocusHr = h
            }
        }

        return Tuple4(
            if (bestRiskHr >= 0) formatHr(bestRiskHr) else "—",
            if (bestRiskHr >= 0) (bestRiskScore * 100f).roundToInt().coerceIn(1, 99) else 0,
            if (bestFocusHr >= 0) formatHr(bestFocusHr) else "—",
            if (bestFocusHr >= 0) (bestFocusScore * 100f).roundToInt().coerceIn(1, 99) else 0
        )
    }

    private fun computeMadAnomaly(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        todayEpochDay: Long
    ): Pair<String, Float> {
        val dailyDist = sessions
            .filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.DISTRACTING }
            .groupBy { it.sessionDate }
            .mapValues { (_, list) -> list.sumOf { it.duration } / 60_000f }

        val todayDist = dailyDist[todayEpochDay] ?: 0f
        val hist = dailyDist.filterKeys { it < todayEpochDay }.values.sorted()
        if (hist.size < 3) return "Calibrating" to 0f

        val med = hist[hist.size / 2]
        val deviations = hist.map { abs(it - med) }.sorted()
        val mad = deviations[deviations.size / 2].coerceAtLeast(10f)
        val z = (0.6745f * (todayDist - med) / mad)

        val status = when {
            z >= 2.0f -> "Distraction spike"
            z <= -1.5f -> "Strong focus day"
            else -> "Normal baseline"
        }
        return status to ((z * 10f).roundToInt() / 10f)
    }

    private fun computeTopMarkovTransition(
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>
    ): MarkovPrediction? {
        val valid = transitions.filter {
            it.previousPackage != "UNLOCK" &&
                it.previousPackage != it.currentPackage &&
                !isSystemNoise(it.previousPackage, appMap) &&
                !isSystemNoise(it.currentPackage, appMap)
        }
        if (valid.isEmpty()) return null

        val outTotals = valid.groupingBy { it.previousPackage }.eachCount()
        val pairCounts = valid
            .groupingBy { it.previousPackage to it.currentPackage }
            .eachCount()
            .filter { it.value >= 2 }

        val best = pairCounts.maxByOrNull { it.value } ?: return null
        val fromPkg = best.key.first
        val toPkg = best.key.second
        val totalFrom = (outTotals[fromPkg] ?: best.value).coerceAtLeast(1)
        val prob = ((best.value.toFloat() / totalFrom) * 100f).roundToInt().coerceIn(1, 100)

        return MarkovPrediction(
            fromApp = appMap[fromPkg]?.appName ?: fromPkg.substringAfterLast('.'),
            toApp = appMap[toPkg]?.appName ?: toPkg.substringAfterLast('.'),
            probabilityPercent = prob
        )
    }

    private fun formatHr(hr: Int): String = when {
        hr == 0 -> "12 AM"
        hr < 12 -> "$hr AM"
        hr == 12 -> "12 PM"
        else -> "${hr - 12} PM"
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}

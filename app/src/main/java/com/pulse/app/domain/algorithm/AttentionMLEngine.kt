package com.pulse.app.domain.algorithm

import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SessionClusterSummary(
    val label: String,
    val count: Int,
    val percent: Int,
    val avgDurationMinutes: Int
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
 * 1. K-Means++ (k=3) session clustering on normalized duration & inter-session gap
 * 2. Empirical Bayes hourly distraction risk estimation
 * 3. Modified Z-Score (Median + MAD) anomaly detection on daily distraction load
 * 4. 1st-order Markov Chain transition probability modeling
 */
object AttentionMLEngine {

    fun analyze(
        sessions: List<UsageSessionEntity>,
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>,
        todayEpochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MlPatternSummary {
        if (sessions.size < 6) {
            return MlPatternSummary(hasEnoughData = false)
        }

        val sorted = sessions.sortedBy { it.startTime }

        // 1. K-Means (k = 3) on [durationMinutes, gapFromPrevMinutes]
        val clusters = runKMeansSessionClustering(sorted)

        // 2. Empirical Bayes Hourly Risk & Focus Windows
        val (riskHour, riskPct, focusHour, focusPct) = computeHourlyBayesWindows(sorted, appMap, zoneId)

        // 3. Modified Z-Score (MAD) Anomaly Detection on today's distraction minutes
        val (anomalyLabel, zScore) = computeMadAnomaly(sorted, appMap, todayEpochDay)

        // 4. 1st-Order Markov Chain Transition Prediction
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

    private fun runKMeansSessionClustering(sorted: List<UsageSessionEntity>): List<SessionClusterSummary> {
        val points = sorted.mapIndexed { idx, s ->
            val durMin = (s.duration / 60_000f).coerceIn(0.1f, 120f)
            val gapMin = if (idx > 0) {
                ((s.startTime - sorted[idx - 1].endTime).coerceIn(0L, 120 * 60_000L) / 60_000f)
            } else 10f
            floatArrayOf(durMin, gapMin)
        }

        val maxDur = points.maxOf { it[0] }.coerceAtLeast(1f)
        val maxGap = points.maxOf { it[1] }.coerceAtLeast(1f)
        val norm = points.map { floatArrayOf(it[0] / maxDur, it[1] / maxGap) }

        // Deterministic K-Means++ style 3-centroid init (min, median, max duration)
        val byDur = norm.indices.sortedBy { norm[it][0] }
        val centroids = arrayOf(
            norm[byDur.first()].clone(),
            norm[byDur[byDur.size / 2]].clone(),
            norm[byDur.last()].clone()
        )
        val assignments = IntArray(norm.size)

        repeat(12) {
            var changed = false
            for (i in norm.indices) {
                var bestC = 0
                var bestDist = Float.MAX_VALUE
                for (c in 0..2) {
                    val d = (norm[i][0] - centroids[c][0]).pow(2) + (norm[i][1] - centroids[c][1]).pow(2)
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
                    centroids[c][0] = members.map { norm[it][0] }.average().toFloat()
                    centroids[c][1] = members.map { norm[it][1] }.average().toFloat()
                }
            }
        }

        // Order clusters by average duration (Micro-bursts < Standard < Deep Block)
        val clusterStats = (0..2).map { c ->
            val idxs = points.indices.filter { assignments[it] == c }
            val avgDur = if (idxs.isNotEmpty()) idxs.map { points[it][0] }.average().roundToInt() else 0
            c to Pair(idxs.size, avgDur)
        }.sortedBy { it.second.second }

        val labels = listOf("Micro-bursts", "Moderate flow", "Deep blocks")
        val total = points.size.coerceAtLeast(1)

        return clusterStats.mapIndexed { rank, (_, pair) ->
            val (count, avgDur) = pair
            SessionClusterSummary(
                label = labels[rank],
                count = count,
                percent = ((count.toFloat() / total) * 100f).roundToInt(),
                avgDurationMinutes = avgDur
            )
        }
    }

    private fun computeHourlyBayesWindows(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        zoneId: ZoneId
    ): Tuple4<String, Int, String, Int> {
        val distCounts = IntArray(24)
        val focusCounts = IntArray(24)
        val totals = IntArray(24)

        for (s in sessions) {
            val hr = Instant.ofEpochMilli(s.startTime).atZone(zoneId).hour
            totals[hr]++
            when (ContextClassifier.effectiveCategory(s, appMap)) {
                AppCategory.DISTRACTING -> distCounts[hr]++
                AppCategory.FOCUS -> focusCounts[hr]++
                else -> Unit
            }
        }

        // Laplace-smoothed posterior P(Category | Hour)
        var bestRiskHr = 0
        var bestRiskProb = 0f
        var bestFocusHr = 0
        var bestFocusProb = 0f

        for (h in 0..23) {
            val pRisk = (distCounts[h] + 1f) / (totals[h] + 3f)
            val pFocus = (focusCounts[h] + 1f) / (totals[h] + 3f)
            if (totals[h] > 0 && pRisk > bestRiskProb) {
                bestRiskProb = pRisk
                bestRiskHr = h
            }
            if (totals[h] > 0 && pFocus > bestFocusProb) {
                bestFocusProb = pFocus
                bestFocusHr = h
            }
        }

        return Tuple4(
            formatHr(bestRiskHr),
            (bestRiskProb * 100f).roundToInt(),
            formatHr(bestFocusHr),
            (bestFocusProb * 100f).roundToInt()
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
        if (hist.size < 3) return "Calibrating baseline" to 0f

        val med = hist[hist.size / 2]
        val deviations = hist.map { abs(it - med) }.sorted()
        val mad = deviations[deviations.size / 2].coerceAtLeast(5f)
        val z = (0.6745f * (todayDist - med) / mad)

        val status = when {
            z >= 2.0f -> "High distraction spike"
            z <= -1.5f -> "Strong focus day"
            else -> "Normal baseline"
        }
        return status to ((z * 10f).roundToInt() / 10f)
    }

    private fun computeTopMarkovTransition(
        transitions: List<AppTransitionEntity>,
        appMap: Map<String, AppEntity>
    ): MarkovPrediction? {
        val valid = transitions.filter { it.previousPackage != "UNLOCK" && it.previousPackage != it.currentPackage }
        if (valid.isEmpty()) return null

        val outTotals = valid.groupingBy { it.previousPackage }.eachCount()
        val pairCounts = valid.groupingBy { it.previousPackage to it.currentPackage }.eachCount()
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

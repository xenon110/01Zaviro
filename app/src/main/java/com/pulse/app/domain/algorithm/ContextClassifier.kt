package com.pulse.app.domain.algorithm

import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.SessionContextTag
import java.time.Instant
import java.time.ZoneId

/**
 * Combines Method 1 (Accessibility UI/URL/Shorts), Method 2 (MediaMetadata),
 * and Method 3 (Context-Chain + Behavioral Signature) to distinguish Study vs Distraction
 * inside mixed-purpose apps such as YouTube, Chrome, Instagram, and Reddit.
 */
object ContextClassifier {

    val DEFAULT_STUDY_KEYWORDS = listOf(
        "lecture", "tutorial", "course", "coding", "programming", "dsa",
        "algorithm", "physics", "math", "calculus", "chemistry", "biology",
        "upsc", "gate", "jee", "neet", "notes", "study", "mit", "stanford",
        "nptel", "freecodecamp", "github.com", "stackoverflow.com",
        "coursera.org", "docs.google.com", "wikipedia.org", "leetcode.com"
    )

    private val DISTRACTION_KEYWORDS = listOf(
        "shorts", "reels", "meme", "prank", "vlog", "gameplay", "roast",
        "trailer", "funny", "comedy", "instagram.com", "tiktok.com", "youtube.com/shorts"
    )

    private val MIXED_APPS = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.sec.android.app.sbrowser",
        "com.reddit.frontpage",
        "org.telegram.messenger",
        "com.instagram.android"
    )

    fun isMixedPurposeApp(packageName: String, appName: String? = null): Boolean {
        if (packageName in MIXED_APPS) return true
        val lower = "${packageName.lowercase()} ${appName?.lowercase().orEmpty()}"
        return lower.contains("youtube") || lower.contains("chrome") ||
            lower.contains("browser") || lower.contains("reddit") || lower.contains("instagram")
    }

    fun effectiveCategory(session: UsageSessionEntity, appMap: Map<String, AppEntity>): AppCategory {
        return when (session.contextTag) {
            SessionContextTag.STUDY.name -> AppCategory.FOCUS
            SessionContextTag.DISTRACTION.name -> AppCategory.DISTRACTING
            SessionContextTag.SOCIAL.name -> AppCategory.SOCIAL
            else -> appMap[session.packageName]?.category ?: AppCategory.UTILITY
        }
    }

    fun classifySessions(
        sessions: List<UsageSessionEntity>,
        appMap: Map<String, AppEntity>,
        workStartHour: Int,
        workEndHour: Int,
        studyKeywords: List<String> = DEFAULT_STUDY_KEYWORDS,
        distractKeywords: List<String> = emptyList(),
        baselineHistory: List<UsageSessionEntity> = emptyList(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<UsageSessionEntity> {
        if (sessions.isEmpty()) return sessions
        val sorted = sessions.sortedBy { it.startTime }
        val normalizedStudy = studyKeywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val normalizedDistract = (DISTRACTION_KEYWORDS + distractKeywords.map { it.trim().lowercase() })
            .filter { it.isNotEmpty() }
            .distinct()

        // Personal 14-day rolling baseline per app (adaptive thresholds)
        val historySource = if (baselineHistory.isNotEmpty()) baselineHistory else sorted
        val appBaselines: Map<String, Pair<Long, Long>> = historySource
            .groupBy { it.packageName }
            .mapValues { (_, list) ->
                val durs = list.map { it.duration }.sorted()
                val p25 = durs.getOrElse((durs.size * 0.25).toInt()) { 3 * 60_000L }
                val p75 = durs.getOrElse((durs.size * 0.75).toInt()) { 15 * 60_000L }
                val shortThresh = p25.coerceIn(60_000L, 4 * 60_000L)
                val studyThresh = p75.coerceIn(10 * 60_000L, 25 * 60_000L)
                shortThresh to studyThresh
            }

        return sorted.mapIndexed { idx, s ->
            // Respect already-tagged sessions unless we have no tag yet
            if (s.contextTag != null) return@mapIndexed s

            val appName = appMap[s.packageName]?.appName

            // Method 1: Accessibility UI / URL / Shorts signal
            val uiMatches = ContextSignalCache.findUiSignals(s.packageName, s.startTime, s.endTime)
            if (uiMatches.isNotEmpty()) {
                val shortsHit = uiMatches.any { it.isShortsOrReels }
                val studyHit = uiMatches.firstOrNull { it.isStudyMatch }
                val distHit = uiMatches.firstOrNull { it.isDistractionMatch }

                when {
                    shortsHit -> {
                        val label = if (s.packageName.contains("instagram")) "Instagram Reels" else "YouTube Shorts"
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.DISTRACTION.name,
                            contextDetail = label
                        )
                    }
                    studyHit != null -> {
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.STUDY.name,
                            contextDetail = "Study: ${studyHit.detectedLabel?.take(42) ?: "Content"}"
                        )
                    }
                    distHit != null -> {
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.DISTRACTION.name,
                            contextDetail = "Web: ${distHit.detectedLabel?.take(42) ?: "Distraction"}"
                        )
                    }
                }
            }

            // Method 2: NotificationListener MediaMetadata (Title + Channel + Duration)
            val mediaMatches = ContextSignalCache.findMediaSignals(s.packageName, s.startTime, s.endTime)
            if (mediaMatches.isNotEmpty()) {
                val latestMedia = mediaMatches.last()
                val text = "${latestMedia.title} ${latestMedia.artistOrChannel.orEmpty()}".lowercase()
                val isStudyMedia = normalizedStudy.any { text.contains(it) } ||
                    (latestMedia.durationMs >= 15 * 60_000L && normalizedDistract.none { text.contains(it) })
                val isShortMedia = (latestMedia.durationMs in 1L..120_000L) ||
                    normalizedDistract.any { text.contains(it) }

                when {
                    isStudyMedia -> {
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.STUDY.name,
                            contextDetail = "Media: ${latestMedia.title.take(38)}"
                        )
                    }
                    isShortMedia -> {
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.DISTRACTION.name,
                            contextDetail = "Short media: ${latestMedia.title.take(34)}"
                        )
                    }
                }
            }

            // Method 3: Context-Chain + Personal Rolling Baseline for mixed-purpose apps
            if (isMixedPurposeApp(s.packageName, appName)) {
                val hr = Instant.ofEpochMilli(s.startTime).atZone(zoneId).hour
                val inWorkHours = if (workStartHour <= workEndHour) {
                    hr in workStartHour..workEndHour
                } else {
                    hr >= workStartHour || hr <= workEndHour
                }
                val isLateNight = hr >= 23 || hr < 5
                val (shortThresh, studyThresh) = appBaselines[s.packageName] ?: (3 * 60_000L to 15 * 60_000L)

                val prev = sorted.getOrNull(idx - 1)
                val next = sorted.getOrNull(idx + 1)
                val prevIsFocus = prev != null &&
                    (s.startTime - prev.endTime) <= 5 * 60_000L &&
                    (appMap[prev.packageName]?.category == AppCategory.FOCUS)
                val nextIsFocus = next != null &&
                    (next.startTime - s.endTime) <= 5 * 60_000L &&
                    (appMap[next.packageName]?.category == AppCategory.FOCUS)

                val recentRapidCount = sorted.count { other ->
                    other.packageName == s.packageName &&
                        kotlin.math.abs(other.startTime - s.startTime) <= 15 * 60_000L &&
                        other.duration < shortThresh
                }

                when {
                    s.duration >= studyThresh && (prevIsFocus || nextIsFocus || inWorkHours) -> {
                        val mins = (s.duration / 60_000L).toInt()
                        val detail = if (prevIsFocus || nextIsFocus) "Study loop (${mins}m)" else "Long session (${mins}m)"
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.STUDY.name,
                            contextDetail = detail
                        )
                    }
                    (s.duration < shortThresh && (s.wasUnlockAssociated || recentRapidCount >= 3)) ||
                        (isLateNight && s.duration >= 60_000L) -> {
                        val detail = if (isLateNight) "Late-night session" else "Short rapid opens"
                        return@mapIndexed s.copy(
                            contextTag = SessionContextTag.DISTRACTION.name,
                            contextDetail = detail
                        )
                    }
                }
            }

            s
        }
    }
}

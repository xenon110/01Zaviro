package com.pulse.app.domain.algorithm

import android.app.usage.UsageEvents
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.AppTransitionEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.TransitionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class RawUsageEvent(
    val packageName: String,
    val eventType: Int,
    val timestamp: Long
)

data class ReconstructedTimeline(
    val sessions: List<UsageSessionEntity>,
    val transitions: List<AppTransitionEntity>,
    val ongoingPackage: String? = null,
    val ongoingStartTime: Long = 0L
)

/**
 * Pure, deterministic timeline reconstructor from raw Android UsageEvents.
 * Handles screen-off boundaries, keyguard unlocks, overlapping timestamps,
 * duplicate events, and missing close events.
 */
object SessionReconstructor {

    const val EVENT_RESUMED = UsageEvents.Event.ACTIVITY_RESUMED
    const val EVENT_PAUSED = UsageEvents.Event.ACTIVITY_PAUSED
    const val EVENT_STOPPED = UsageEvents.Event.ACTIVITY_STOPPED
    const val EVENT_SCREEN_INTERACTIVE = UsageEvents.Event.SCREEN_INTERACTIVE
    const val EVENT_SCREEN_NON_INTERACTIVE = UsageEvents.Event.SCREEN_NON_INTERACTIVE
    const val EVENT_KEYGUARD_HIDDEN = UsageEvents.Event.KEYGUARD_HIDDEN
    const val EVENT_KEYGUARD_SHOWN = UsageEvents.Event.KEYGUARD_SHOWN

    private const val MIN_SESSION_MS = 1_000L
    private const val UNLOCK_WINDOW_MS = 10_000L
    private const val TRANSITION_MAX_GAP_MS = 30_000L

    fun reconstruct(
        rawEvents: List<RawUsageEvent>,
        appMap: Map<String, AppEntity>,
        existingKeys: Set<Pair<String, Long>> = emptySet(),
        selfPackage: String = "com.pulse.app",
        ignoredPackages: Set<String> = emptySet(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ReconstructedTimeline {
        if (rawEvents.isEmpty()) return ReconstructedTimeline(emptyList(), emptyList())

        val sorted = rawEvents.sortedBy { it.timestamp }
        var activePkg: String? = null
        var activeStart: Long = 0L
        var lastUnlockTime: Long = 0L
        var isScreenOn = true
        var activeUnlockFlag = false

        val builtSessions = mutableListOf<UsageSessionEntity>()
        val builtTransitions = mutableListOf<AppTransitionEntity>()
        var lastClosedPkg: String? = null
        var lastClosedTime: Long = 0L
        var seqCounter = 1L

        fun closeCurrent(endTime: Long) {
            val pkg = activePkg ?: return
            val start = activeStart
            activePkg = null
            if (endTime <= start) return
            val duration = endTime - start
            if (duration < MIN_SESSION_MS) return

            // Skip self/system UI/home launchers
            if (pkg == selfPackage || pkg == "android" || pkg.startsWith("com.android.systemui") || pkg in ignoredPackages) return
            val app = appMap[pkg]
            if (app != null && !app.isTracked) return

            val prevPkg = if (lastClosedPkg != null && (start - lastClosedTime) <= TRANSITION_MAX_GAP_MS) {
                lastClosedPkg
            } else null

            // Split across midnight boundaries so daily totals & reports remain exact per calendar day
            var segStart = start
            var isFirstSegment = true
            while (segStart < endTime) {
                val segDate = Instant.ofEpochMilli(segStart).atZone(zoneId).toLocalDate()
                val nextMidnight = segDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val segEnd = minOf(endTime, nextMidnight)
                val segDuration = segEnd - segStart
                if (segDuration >= MIN_SESSION_MS && (pkg to segStart) !in existingKeys) {
                    val session = UsageSessionEntity(
                        packageName = pkg,
                        startTime = segStart,
                        endTime = segEnd,
                        duration = segDuration,
                        sessionDate = segDate.toEpochDay(),
                        previousPackage = if (isFirstSegment) prevPkg else null,
                        nextPackage = null,
                        sequenceId = seqCounter++,
                        wasUnlockAssociated = isFirstSegment && activeUnlockFlag
                    )

                    if (isFirstSegment && prevPkg != null && builtSessions.isNotEmpty() && builtSessions.last().packageName == prevPkg) {
                        val lastIdx = builtSessions.lastIndex
                        builtSessions[lastIdx] = builtSessions[lastIdx].copy(nextPackage = pkg)

                        val prevCat = appMap[prevPkg]?.category ?: AppCategory.UTILITY
                        val currCat = app?.category ?: AppCategory.UTILITY
                        val tType = when {
                            activeUnlockFlag && currCat == AppCategory.DISTRACTING -> TransitionType.UNLOCK_TO_DISTRACTION
                            prevCat == AppCategory.FOCUS && currCat == AppCategory.DISTRACTING -> TransitionType.FOCUS_TO_DISTRACTION
                            duration < 15_000L -> TransitionType.SHORT_SESSION
                            (start - lastClosedTime) < 10_000L -> TransitionType.REPEATED_SWITCH
                            else -> TransitionType.NORMAL
                        }
                        builtTransitions.add(
                            AppTransitionEntity(
                                previousPackage = prevPkg,
                                currentPackage = pkg,
                                timestamp = start,
                                transitionType = tType
                            )
                        )
                    } else if (isFirstSegment && activeUnlockFlag && (app?.category == AppCategory.DISTRACTING)) {
                        builtTransitions.add(
                            AppTransitionEntity(
                                previousPackage = "UNLOCK",
                                currentPackage = pkg,
                                timestamp = start,
                                transitionType = TransitionType.UNLOCK_TO_DISTRACTION
                            )
                        )
                    }

                    builtSessions.add(session)
                }
                isFirstSegment = false
                segStart = segEnd
            }

            lastClosedPkg = pkg
            lastClosedTime = endTime
        }

        for (ev in sorted) {
            when (ev.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    isScreenOn = true
                }
                EVENT_KEYGUARD_HIDDEN -> {
                    isScreenOn = true
                    lastUnlockTime = ev.timestamp
                }
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_KEYGUARD_SHOWN -> {
                    // Never count screen-off time as active app usage
                    closeCurrent(ev.timestamp)
                    isScreenOn = false
                }
                EVENT_RESUMED -> {
                    if (!isScreenOn) isScreenOn = true
                    if (ev.packageName == activePkg) continue // duplicate resume
                    closeCurrent(ev.timestamp)
                    activePkg = ev.packageName
                    activeStart = ev.timestamp
                    activeUnlockFlag = (ev.timestamp - lastUnlockTime) in 0..UNLOCK_WINDOW_MS
                }
                EVENT_PAUSED, EVENT_STOPPED -> {
                    if (ev.packageName == activePkg) {
                        closeCurrent(ev.timestamp)
                    }
                }
            }
        }

        val trackedOngoingPkg = activePkg?.takeIf {
            it != selfPackage && it != "android" && !it.startsWith("com.android.systemui") &&
                it !in ignoredPackages && (appMap[it]?.isTracked != false)
        }
        return ReconstructedTimeline(
            sessions = builtSessions,
            transitions = builtTransitions,
            ongoingPackage = trackedOngoingPkg,
            ongoingStartTime = if (trackedOngoingPkg != null) activeStart else 0L
        )
    }
}

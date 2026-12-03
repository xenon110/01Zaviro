package com.pulse.app.domain.algorithm

import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.ConfidenceLevel
import com.pulse.app.domain.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PulseEngineTest {

    private val apps = mapOf(
        "com.notion.id" to AppEntity("com.notion.id", "Notion", AppCategory.FOCUS, true),
        "com.instagram.android" to AppEntity("com.instagram.android", "Instagram", AppCategory.DISTRACTING, true),
        "com.android.chrome" to AppEntity("com.android.chrome", "Chrome", AppCategory.UTILITY, true)
    )

    private val zone = ZoneId.of("UTC")

    @Test
    fun `normal and rapid switching reconstructs timeline and transitions`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_RESUMED, base),
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_PAUSED, base + 20 * 60_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 20 * 60_000L + 2_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 25 * 60_000L)
        )

        val result = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(2, result.sessions.size)
        assertEquals(1, result.transitions.size)
        assertEquals(TransitionType.FOCUS_TO_DISTRACTION, result.transitions[0].transitionType)
        assertEquals("com.instagram.android", result.sessions[0].nextPackage)
        assertEquals("com.notion.id", result.sessions[1].previousPackage)
    }

    @Test
    fun `screen off terminates active session and excludes screen-off time`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_RESUMED, base),
            RawUsageEvent("android", SessionReconstructor.EVENT_SCREEN_NON_INTERACTIVE, base + 10 * 60_000L),
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_PAUSED, base + 50 * 60_000L)
        )

        val result = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(1, result.sessions.size)
        assertEquals(10 * 60_000L, result.sessions[0].duration)
    }

    @Test
    fun `unlock followed by distracting app is flagged as unlock-associated`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("android", SessionReconstructor.EVENT_KEYGUARD_HIDDEN, base),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 3_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 123_000L)
        )

        val result = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(1, result.sessions.size)
        assertTrue(result.sessions[0].wasUnlockAssociated)
        assertEquals(TransitionType.UNLOCK_TO_DISTRACTION, result.transitions[0].transitionType)
    }

    @Test
    fun `duplicate resume and existing session keys are ignored`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_RESUMED, base),
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_RESUMED, base + 500L),
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_PAUSED, base + 60_000L)
        )

        val first = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(1, first.sessions.size)

        val existing = setOf("com.android.chrome" to base)
        val second = SessionReconstructor.reconstruct(events, apps, existingKeys = existing, zoneId = zone)
        assertEquals(0, second.sessions.size)
    }

    @Test
    fun `habit loops require minimum occurrences and confidence reflects low sample`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_RESUMED, base),
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_PAUSED, base + 30_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 32_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 60_000L),

            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_RESUMED, base + 120_000L),
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_PAUSED, base + 150_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 152_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 180_000L),

            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_RESUMED, base + 240_000L),
            RawUsageEvent("com.android.chrome", SessionReconstructor.EVENT_PAUSED, base + 270_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 272_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 300_000L)
        )

        val timeline = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        val loops = AttentionAnalyzer.detectHabitLoops(timeline.transitions, minOccurrences = 3)
        assertEquals(1, loops.size)
        assertEquals(3, loops[0].occurrenceCount)

        val (_, conf) = AttentionAnalyzer.computeConfidence(sessionCount = 2, totalActiveMillis = 120_000L)
        assertEquals(ConfidenceLevel.INSUFFICIENT, conf)
    }

    @Test
    fun `midnight rollover splits session cleanly across calendar days`() {
        val day1Midnight = java.time.LocalDate.of(2026, 11, 29).atStartOfDay(zone).toInstant().toEpochMilli()
        val start = day1Midnight + 23 * 3600_000L + 50 * 60_000L // 23:50 Day 1
        val end = start + 25 * 60_000L // 00:15 Day 2
        val events = listOf(
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, start),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, end)
        )

        val result = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(2, result.sessions.size)
        assertEquals(10 * 60_000L, result.sessions[0].duration)
        assertEquals(15 * 60_000L, result.sessions[1].duration)
        assertEquals(result.sessions[0].sessionDate + 1, result.sessions[1].sessionDate)
    }

    @Test
    fun `ongoing active session is surfaced for live limit tracking`() {
        val base = 1_700_000_000_000L
        val events = listOf(
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base)
        )

        val result = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        assertEquals(0, result.sessions.size)
        assertEquals("com.instagram.android", result.ongoingPackage)
        assertEquals(base, result.ongoingStartTime)
    }

    @Test
    fun `opening behaviour and period report compute accurate aggregates`() {
        val today = java.time.LocalDate.of(2026, 11, 30)
        val todayEpoch = today.toEpochDay()
        val base = today.atStartOfDay(zone).toInstant().toEpochMilli() + 9 * 3600_000L
        val events = listOf(
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_RESUMED, base),
            RawUsageEvent("com.notion.id", SessionReconstructor.EVENT_PAUSED, base + 12 * 60_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 12 * 60_000L + 2_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 13 * 60_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_RESUMED, base + 14 * 60_000L),
            RawUsageEvent("com.instagram.android", SessionReconstructor.EVENT_PAUSED, base + 15 * 60_000L)
        )

        val timeline = SessionReconstructor.reconstruct(events, apps, zoneId = zone)
        val opening = AttentionAnalyzer.analyzeOpeningBehaviour(
            todaySessions = timeline.sessions,
            weekSessions = timeline.sessions,
            appMap = apps,
            todayEpochDay = todayEpoch,
            zoneId = zone
        )
        assertEquals(3, opening.totalOpenings)
        assertEquals("Instagram", opening.appStats.first().appName)
        assertEquals(2, opening.appStats.first().openings)
        assertEquals(1, opening.appStats.first().repeatedOpeningsCount)

        val report = AttentionAnalyzer.buildPeriodReport(
            currentSessions = timeline.sessions,
            previousSessions = emptyList(),
            appMap = apps,
            daysCount = 7,
            todayEpochDay = todayEpoch,
            zoneId = zone
        )
        assertEquals(3, report.totalOpenings)
        assertEquals("Notion", report.mostTimeApp?.appName)
        assertEquals("Instagram", report.mostOpenedApp?.appName)
    }
}

package com.pulse.app.domain.algorithm

import java.util.concurrent.ConcurrentLinkedDeque

data class UiContextSignal(
    val packageName: String,
    val timestamp: Long,
    val isShortsOrReels: Boolean = false,
    val detectedLabel: String? = null,
    val isStudyMatch: Boolean = false,
    val isDistractionMatch: Boolean = false
)

data class MediaContextSignal(
    val packageName: String,
    val timestamp: Long,
    val title: String,
    val artistOrChannel: String?,
    val durationMs: Long
)

/**
 * Thread-safe in-memory ring buffer storing real-time Accessibility (UI/URL/Shorts)
 * and NotificationListener (MediaMetadata) observations for local session classification.
 */
object ContextSignalCache {
    private const val MAX_AGE_MS = 24L * 3600_000L
    private const val MAX_ITEMS = 300

    private val uiSignals = ConcurrentLinkedDeque<UiContextSignal>()
    private val mediaSignals = ConcurrentLinkedDeque<MediaContextSignal>()

    fun recordUiSignal(signal: UiContextSignal) {
        uiSignals.addLast(signal)
        trimDeque(uiSignals) { it.timestamp }
    }

    fun recordMediaSignal(signal: MediaContextSignal) {
        val last = mediaSignals.peekLast()
        if (last != null &&
            last.packageName == signal.packageName &&
            last.title == signal.title &&
            (signal.timestamp - last.timestamp) < 10_000L
        ) {
            return
        }
        mediaSignals.addLast(signal)
        trimDeque(mediaSignals) { it.timestamp }
    }

    fun findUiSignals(packageName: String, startMs: Long, endMs: Long): List<UiContextSignal> =
        uiSignals.filter {
            it.packageName == packageName && it.timestamp in (startMs - 5_000L)..(endMs + 5_000L)
        }

    fun findMediaSignals(packageName: String, startMs: Long, endMs: Long): List<MediaContextSignal> =
        mediaSignals.filter {
            it.packageName == packageName && it.timestamp in (startMs - 10_000L)..(endMs + 10_000L)
        }

    fun clear() {
        uiSignals.clear()
        mediaSignals.clear()
    }

    private inline fun <T> trimDeque(deque: ConcurrentLinkedDeque<T>, ts: (T) -> Long) {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        while (deque.size > MAX_ITEMS || (deque.peekFirst()?.let { ts(it) < cutoff } == true)) {
            deque.pollFirst() ?: break
        }
    }
}

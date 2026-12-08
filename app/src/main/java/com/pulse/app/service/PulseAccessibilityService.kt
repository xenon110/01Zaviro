package com.pulse.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.domain.algorithm.ContextSignalCache
import com.pulse.app.domain.algorithm.UiContextSignal

/**
 * Optional on-device AccessibilityService that distinguishes YouTube Shorts / Instagram Reels
 * and browser URLs / video titles for mixed-purpose apps without ever storing raw text or screenshots.
 */
class PulseAccessibilityService : AccessibilityService() {

    private var lastScanMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return
        val now = System.currentTimeMillis()
        if (now - lastScanMs < 900L) return
        lastScanMs = now

        val root = rootInActiveWindow ?: return
        try {
            when {
                pkg.contains("youtube") -> inspectYouTube(pkg, root, now)
                pkg.contains("instagram") -> inspectInstagram(pkg, root, now)
                pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("firefox") || pkg.contains("brave") || pkg.contains("emmx") ->
                    inspectBrowser(pkg, root, now)
            }
        } catch (_: Throwable) {
            // Best-effort local inspection; ignore transient window state errors
        } finally {
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
        }
    }

    private fun inspectYouTube(pkg: String, root: AccessibilityNodeInfo, now: Long) {
        val shortsIds = listOf(
            "$pkg:id/reel_recycler",
            "$pkg:id/reel_player_page_container",
            "$pkg:id/shorts_player"
        )
        for (id in shortsIds) {
            if (root.findAccessibilityNodeInfosByViewId(id).isNotEmpty()) {
                ContextSignalCache.recordUiSignal(
                    UiContextSignal(
                        packageName = pkg,
                        timestamp = now,
                        isShortsOrReels = true,
                        detectedLabel = "YouTube Shorts"
                    )
                )
                return
            }
        }

        val titleNodes = root.findAccessibilityNodeInfosByViewId("$pkg:id/title")
        val titleText = titleNodes.firstOrNull()?.text?.toString()?.trim()
        if (!titleText.isNullOrBlank()) {
            val lower = titleText.lowercase()
            val isStudy = ContextClassifier.DEFAULT_STUDY_KEYWORDS.any { lower.contains(it) }
            ContextSignalCache.recordUiSignal(
                UiContextSignal(
                    packageName = pkg,
                    timestamp = now,
                    detectedLabel = titleText,
                    isStudyMatch = isStudy
                )
            )
        }
    }

    private fun inspectInstagram(pkg: String, root: AccessibilityNodeInfo, now: Long) {
        val reelsIds = listOf(
            "$pkg:id/clips_viewer_view_pager",
            "$pkg:id/clips_video_container"
        )
        for (id in reelsIds) {
            if (root.findAccessibilityNodeInfosByViewId(id).isNotEmpty()) {
                ContextSignalCache.recordUiSignal(
                    UiContextSignal(
                        packageName = pkg,
                        timestamp = now,
                        isShortsOrReels = true,
                        detectedLabel = "Instagram Reels"
                    )
                )
                return
            }
        }
    }

    private fun inspectBrowser(pkg: String, root: AccessibilityNodeInfo, now: Long) {
        val urlIds = listOf("$pkg:id/url_bar", "$pkg:id/location_bar_edit_text", "$pkg:id/mozac_browser_toolbar_url_view")
        var urlText: String? = null
        for (id in urlIds) {
            val found = root.findAccessibilityNodeInfosByViewId(id).firstOrNull()?.text?.toString()?.trim()
            if (!found.isNullOrBlank()) {
                urlText = found
                break
            }
        }
        if (urlText.isNullOrBlank()) return

        val lower = urlText.lowercase()
        val isShortsUrl = lower.contains("youtube.com/shorts") || lower.contains("instagram.com/reels")
        val isStudy = ContextClassifier.DEFAULT_STUDY_KEYWORDS.any { lower.contains(it) }
        val isDist = isShortsUrl || lower.contains("instagram.com") || lower.contains("tiktok.com") || lower.contains("reddit.com")

        ContextSignalCache.recordUiSignal(
            UiContextSignal(
                packageName = pkg,
                timestamp = now,
                isShortsOrReels = isShortsUrl,
                detectedLabel = urlText.substringBefore('/').take(40),
                isStudyMatch = isStudy && !isShortsUrl,
                isDistractionMatch = isDist
            )
        )
    }

    override fun onInterrupt() = Unit
}

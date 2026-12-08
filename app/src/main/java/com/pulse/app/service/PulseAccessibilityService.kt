package com.pulse.app.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import com.pulse.app.PulseApplication
import com.pulse.app.R
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.domain.algorithm.ContextSignalCache
import com.pulse.app.domain.algorithm.UiContextSignal
import com.pulse.app.ui.MainActivity

/**
 * Optional on-device AccessibilityService that distinguishes YouTube Shorts / Instagram Reels
 * and browser URLs / video titles for mixed-purpose apps with fallback text heuristics
 * (resilient to app UI ID changes) and real-time 5-minute Shorts/Reels break nudges.
 */
class PulseAccessibilityService : AccessibilityService() {

    private var lastScanMs = 0L
    private var shortsStartMs = 0L
    private var lastNudgeMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return
        val now = System.currentTimeMillis()
        if (now - lastScanMs < 900L) return
        lastScanMs = now

        val root = rootInActiveWindow ?: return
        try {
            var isShortsOrReels = false
            when {
                pkg.contains("youtube") -> isShortsOrReels = inspectYouTube(pkg, root, now)
                pkg.contains("instagram") -> isShortsOrReels = inspectInstagram(pkg, root, now)
                pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("firefox") || pkg.contains("brave") || pkg.contains("emmx") ->
                    isShortsOrReels = inspectBrowser(pkg, root, now)
            }
            updateShortsNudgeTimer(isShortsOrReels, now)
        } catch (_: Throwable) {
            // Best-effort local inspection
        } finally {
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
        }
    }

    private fun inspectYouTube(pkg: String, root: AccessibilityNodeInfo, now: Long): Boolean {
        val shortsIds = listOf(
            "$pkg:id/reel_recycler",
            "$pkg:id/reel_player_page_container",
            "$pkg:id/shorts_player"
        )
        val byId = shortsIds.any { root.findAccessibilityNodeInfosByViewId(it).isNotEmpty() }
        val byFallback = !byId && hasControlLabels(root, setOf("remix", "shorts"), maxNodes = 45)
        if (byId || byFallback) {
            ContextSignalCache.recordUiSignal(
                UiContextSignal(
                    packageName = pkg,
                    timestamp = now,
                    isShortsOrReels = true,
                    detectedLabel = "YouTube Shorts"
                )
            )
            return true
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
        return false
    }

    private fun inspectInstagram(pkg: String, root: AccessibilityNodeInfo, now: Long): Boolean {
        val reelsIds = listOf(
            "$pkg:id/clips_viewer_view_pager",
            "$pkg:id/clips_video_container"
        )
        val byId = reelsIds.any { root.findAccessibilityNodeInfosByViewId(it).isNotEmpty() }
        val byFallback = !byId && hasControlLabels(root, setOf("reels", "original audio"), maxNodes = 45)
        if (byId || byFallback) {
            ContextSignalCache.recordUiSignal(
                UiContextSignal(
                    packageName = pkg,
                    timestamp = now,
                    isShortsOrReels = true,
                    detectedLabel = "Instagram Reels"
                )
            )
            return true
        }
        return false
    }

    private fun inspectBrowser(pkg: String, root: AccessibilityNodeInfo, now: Long): Boolean {
        val urlIds = listOf("$pkg:id/url_bar", "$pkg:id/location_bar_edit_text", "$pkg:id/mozac_browser_toolbar_url_view")
        var urlText: String? = null
        for (id in urlIds) {
            val found = root.findAccessibilityNodeInfosByViewId(id).firstOrNull()?.text?.toString()?.trim()
            if (!found.isNullOrBlank()) {
                urlText = found
                break
            }
        }
        if (urlText.isNullOrBlank()) return false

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
        return isShortsUrl
    }

    private fun hasControlLabels(root: AccessibilityNodeInfo, keywords: Set<String>, maxNodes: Int): Boolean {
        var visited = 0
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var hits = 0
        while (stack.isNotEmpty() && visited < maxNodes) {
            val (node, depth) = stack.removeLast()
            visited++
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val txt = node.text?.toString()?.lowercase().orEmpty()
            if (keywords.any { kw -> desc.contains(kw) || txt == kw }) {
                hits++
                if (hits >= 2) return true
            }
            if (depth < 5) {
                for (i in 0 until node.childCount) {
                    val child = node.getChild(i) ?: continue
                    stack.addLast(child to (depth + 1))
                }
            }
        }
        return false
    }

    private fun updateShortsNudgeTimer(isShortsOrReels: Boolean, now: Long) {
        if (!isShortsOrReels) {
            shortsStartMs = 0L
            return
        }
        if (shortsStartMs == 0L) {
            shortsStartMs = now
            return
        }
        val elapsedMs = now - shortsStartMs
        if (elapsedMs >= 5 * 60_000L && (now - lastNudgeMs) >= 30 * 60_000L) {
            lastNudgeMs = now
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val openIntent = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(this, PulseApplication.ALERT_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("5+ mins in Shorts / Reels")
                .setContentText("Take a quick breath and return to your focus block.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
            nm.notify(20051, notif)
        }
    }

    override fun onInterrupt() = Unit
}

package com.pulse.app.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pulse.app.domain.algorithm.ContextSignalCache
import com.pulse.app.domain.algorithm.MediaContextSignal

/**
 * Optional NotificationListenerService that inspects active MediaSession metadata
 * (video title, channel/artist, duration) locally so mixed-purpose apps like YouTube
 * can be classified accurately as Study vs Distraction.
 */
class PulseNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        captureActiveMediaSessions()
    }

    private fun captureActiveMediaSessions() {
        runCatching {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val component = ComponentName(this, PulseNotificationListenerService::class.java)
            val controllers = mgr.getActiveSessions(component)
            val now = System.currentTimeMillis()
            for (controller in controllers) {
                val meta = controller.metadata ?: continue
                val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                    ?: continue
                val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
                if (title.isNotBlank()) {
                    ContextSignalCache.recordMediaSignal(
                        MediaContextSignal(
                            packageName = controller.packageName,
                            timestamp = now,
                            title = title,
                            artistOrChannel = artist,
                            durationMs = duration
                        )
                    )
                }
            }
        }
    }
}

package com.pulse.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pulse.app.data.repository.PulseRepository
import com.pulse.app.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Lightweight foreground monitoring service that tracks app openings, sessions,
 * transitions, and daily limits in real time whenever the phone screen is on/unlocked.
 * Pauses polling when the screen turns off to preserve battery.
 */
@AndroidEntryPoint
class PulseMonitorService : Service() {

    @Inject
    lateinit var repository: PulseRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        createMonitorChannel()
        startForegroundCompat()
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        serviceScope.launch {
            val enabled = repository.isMonitoringEnabled.first()
            val onboarded = repository.isOnboardingCompleted.first()
            if (!enabled || !onboarded) {
                stopSelf()
                return@launch
            }
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isInteractive != false) {
                startActivePolling()
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("zaviro Attention Monitor")
            .setContentText("Monitoring app usage locally while device is active")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(MONITOR_NOTIFICATION_ID, notification)
        }
    }

    private fun createMonitorChannel() {
        val channel = NotificationChannel(
            MONITOR_CHANNEL_ID,
            "zaviro Active Monitoring",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps local attention analytics active while your phone is open."
            setShowBadge(false)
        }
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(channel)
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                        startActivePolling()
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        pollingJob?.cancel()
                        pollingJob = null
                        // Flush final session boundary as soon as screen turns off
                        serviceScope.launch {
                            runCatching { repository.syncTodayAndRecentUsage() }
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun startActivePolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = serviceScope.launch {
            while (isActive) {
                val enabled = runCatching { repository.isMonitoringEnabled.first() }.getOrDefault(false)
                if (!enabled) {
                    stopSelf()
                    break
                }
                runCatching { repository.syncTodayAndRecentUsage() }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MONITOR_CHANNEL_ID = "pulse_monitor_service_channel"
        private const val MONITOR_NOTIFICATION_ID = 10042
        private const val POLL_INTERVAL_MS = 10_000L

        fun start(context: Context) {
            val intent = Intent(context, PulseMonitorService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PulseMonitorService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}

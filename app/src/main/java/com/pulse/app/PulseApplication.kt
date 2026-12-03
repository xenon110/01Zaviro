package com.pulse.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pulse.app.service.UsageSyncWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class PulseApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        scheduleReconciliation()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "zaviro Smart & Limit Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Local notifications for daily app limits and smart behaviour alerts."
        }
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(channel)
    }

    private fun scheduleReconciliation() {
        val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "pulse_reconcile",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val ALERT_CHANNEL_ID = "pulse_alerts_channel"
    }
}

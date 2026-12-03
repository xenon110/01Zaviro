package com.pulse.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pulse.app.data.repository.PulseRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class UsageSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun repository(): PulseRepository
    }

    override suspend fun doWork(): Result {
        return try {
            val ep = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
            val repo = ep.repository()
            repo.cleanUninstalledApps()
            repo.syncTodayAndRecentUsage()
            repo.pruneOldData(30)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

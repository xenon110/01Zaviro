package com.pulse.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulse.app.data.repository.PulseRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PackageChangeReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: PulseRepository

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        val pkg = intent.data?.schemeSpecificPart ?: return
        val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)

        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED -> {
                CoroutineScope(Dispatchers.IO).launch {
                    repository.registerInstalledApp(pkg)
                }
            }
            Intent.ACTION_PACKAGE_REMOVED, Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                if (!isReplacing) {
                    CoroutineScope(Dispatchers.IO).launch {
                        repository.removeApp(pkg)
                    }
                }
            }
        }
    }
}

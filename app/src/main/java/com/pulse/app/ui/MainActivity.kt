package com.pulse.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.pulse.app.service.PulseMonitorService
import com.pulse.app.ui.navigation.PulseNavHost
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(PulseBackground.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(PulseSurface.toArgb())
        )
        setContent {
            PulseTheme {
                PulseNavHost()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        PulseMonitorService.start(this)
    }
}

package com.pulse.app.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pulse.app.BuildConfig
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.service.PulseAccessibilityService
import com.pulse.app.service.PulseNotificationListenerService
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.formatClockTime
import com.pulse.app.ui.onboarding.checkBatteryUnrestricted
import com.pulse.app.ui.onboarding.checkNotifications
import com.pulse.app.ui.onboarding.checkUsageAccess
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseDistractRed
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateToAppCategories: () -> Unit,
    onResetOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val isMonitoring by viewModel.isMonitoringEnabled.collectAsState()
    val workStart by viewModel.workStartHour.collectAsState()
    val workEnd by viewModel.workEndHour.collectAsState()
    val dailyInsights by viewModel.dailyInsightsEnabled.collectAsState()
    val warnings by viewModel.distractionWarningsEnabled.collectAsState()
    val lastSyncMs by viewModel.lastSyncMs.collectAsState()
    val studyKeywordsRaw by viewModel.studyKeywordsRaw.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    var hasUsage by remember { mutableStateOf(checkUsageAccess(context)) }
    var hasNotif by remember { mutableStateOf(checkNotifications(context)) }
    var hasBattery by remember { mutableStateOf(checkBatteryUnrestricted(context)) }
    var hasAccessibility by remember { mutableStateOf(checkAccessibilityEnabled(context)) }
    var hasNotifListener by remember { mutableStateOf(checkNotificationListenerEnabled(context)) }

    var showDeleteHistoryConfirm by remember { mutableStateOf(false) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var showHoursDialog by remember { mutableStateOf(false) }
    var showKeywordsDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotif = checkNotifications(context)
        if (!granted) {
            runCatching {
                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = viewModel.exportCsv()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    Toast.makeText(context, "zaviro usage data exported to CSV.", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsage = checkUsageAccess(context)
                hasNotif = checkNotifications(context)
                hasBattery = checkBatteryUnrestricted(context)
                hasAccessibility = checkAccessibilityEnabled(context)
                hasNotifListener = checkNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val lastSyncLabel = remember(lastSyncMs) {
        if (lastSyncMs > 0L) "Last synced at ${formatClockTime(lastSyncMs)}" else "Not synced yet"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "CONFIGURATION", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = PulseAccentBlue)
            Text(text = "Settings & Privacy", style = MaterialTheme.typography.titleLarge, color = PulseTextPrimary)
        }

        // 1. Monitoring & Permissions Status
        item {
            PulseCard {
                Text(text = "Permissions & Monitoring", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Usage Monitoring",
                    subtitle = if (isMonitoring) "Active • $lastSyncLabel" else "Paused by user",
                    checked = isMonitoring,
                    onCheckedChange = { enabled ->
                        viewModel.setMonitoringEnabled(enabled)
                        if (enabled) {
                            if (!hasUsage) {
                                Toast.makeText(context, "Grant Usage Access to start monitoring.", Toast.LENGTH_SHORT).show()
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            } else {
                                viewModel.refreshUsage()
                                Toast.makeText(context, "Real-time monitoring enabled.", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "Monitoring paused.", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                SettingsDivider()
                SettingsNavRow("Sync Usage Data Now", lastSyncLabel) {
                    if (!hasUsage) {
                        Toast.makeText(context, "Please grant Usage Access first.", Toast.LENGTH_SHORT).show()
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    } else {
                        viewModel.refreshUsage()
                        Toast.makeText(context, "Syncing latest app usage...", Toast.LENGTH_SHORT).show()
                    }
                }
                SettingsDivider()
                PermissionRow("Usage Access", hasUsage) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                SettingsDivider()
                PermissionRow("Notifications", hasNotif) {
                    if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching {
                            val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(i)
                        }
                    }
                }
                SettingsDivider()
                PermissionRow("Battery Optimisation", hasBattery) {
                    val direct = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(direct) }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                SettingsDivider()
                PermissionRow("Smart Context (Shorts / URLs)", hasAccessibility) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                SettingsDivider()
                PermissionRow("Media Title Detection", hasNotifListener) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }

        // 2. Apps, Hours & Notifications
        item {
            PulseCard {
                Text(text = "Apps & Schedule", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))

                SettingsNavRow("Manage App Groups", "Productive, Normal, Social & Distraction apps", onClick = onNavigateToAppCategories)
                SettingsDivider()
                SettingsNavRow("Work / Focus Hours", "%02d:00 – %02d:00".format(workStart, workEnd)) { showHoursDialog = true }
                SettingsDivider()
                SettingsNavRow(
                    "Study Keywords & Domains",
                    if (studyKeywordsRaw.isBlank()) "Default study list + custom words" else studyKeywordsRaw
                ) { showKeywordsDialog = true }
                SettingsDivider()
                SettingsSwitchRow("Daily Limit Alerts", "Notify when an app reaches its daily warning limit", warnings) { enabled ->
                    viewModel.saveRoutineConfig(workStart, workEnd, dailyInsights, enabled)
                    if (enabled && !hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }

        // 3. Privacy & Data Control
        item {
            PulseCard {
                Text(text = "Privacy & Local Data", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "All data is stored privately on-device in Room SQLite and automatically deleted after 30 days. Zero cloud sync, zero remote analytics, zero ads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseTextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsNavRow("Export Local Data (CSV)", "Save your 30-day session log as a CSV file") {
                    exportCsvLauncher.launch("zaviro_usage_${LocalDate.now()}.csv")
                }
                SettingsDivider()
                SettingsNavRow("Delete Historical Data", "Clear sessions and trends, keep app categories", PulseDistractRed) {
                    showDeleteHistoryConfirm = true
                }
                SettingsDivider()
                SettingsNavRow("Reset All Settings & Data", "Wipe database, stop monitor, and restart onboarding", PulseDistractRed) {
                    showResetAllConfirm = true
                }
            }
        }

        // 4. About & Updates
        item {
            PulseCard {
                Text(text = "About zaviro", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Know your attention. Take it back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseTextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsDivider()
                val updateSub = when {
                    updateState.isDownloading -> "Downloading update ${(updateState.downloadProgress * 100).toInt()}%..."
                    updateState.availableUpdate != null -> "v${updateState.availableUpdate!!.versionName} available · Tap to Update Now"
                    updateState.isChecking -> "Checking GitHub Releases..."
                    else -> updateState.statusMessage ?: "Check GitHub Releases for new versions"
                }
                SettingsNavRow(
                    title = if (updateState.availableUpdate != null) "Update Now (v${updateState.availableUpdate!!.versionName})" else "Check for Updates",
                    subtitle = updateSub,
                    titleColor = if (updateState.availableUpdate != null) PulseAccentBlue else PulseTextPrimary
                ) {
                    if (updateState.availableUpdate != null) {
                        viewModel.startUpdateInstall()
                    } else {
                        viewModel.checkForUpdates(silent = false)
                    }
                }
                SettingsDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Privacy Policy & Terms: Usage data stays strictly on your device and auto-deletes after 30 days.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showHoursDialog) {
        var customStart by remember(workStart) { mutableFloatStateOf(workStart.toFloat()) }
        var customEnd by remember(workEnd) { mutableFloatStateOf(workEnd.toFloat()) }
        val presets = listOf(9 to 18, 7 to 15, 13 to 21, 19 to 23)

        AlertDialog(
            onDismissRequest = { showHoursDialog = false },
            containerColor = PulseSurface,
            title = { Text("Work / Focus Hours", color = PulseTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (s, e) ->
                        val isSelected = customStart.roundToInt() == s && customEnd.roundToInt() == e
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) PulseAccentBlue.copy(alpha = 0.12f) else PulseBackground)
                                .border(1.dp, if (isSelected) PulseAccentBlue else PulseBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    customStart = s.toFloat()
                                    customEnd = e.toFloat()
                                }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "%02d:00 – %02d:00".format(s, e),
                                color = if (isSelected) PulseAccentBlue else PulseTextPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Start: %02d:00".format(customStart.roundToInt()), style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                    Slider(
                        value = customStart,
                        onValueChange = { customStart = it },
                        valueRange = 0f..23f,
                        steps = 22,
                        colors = SliderDefaults.colors(thumbColor = PulseAccentBlue, activeTrackColor = PulseAccentBlue)
                    )
                    Text("End: %02d:00".format(customEnd.roundToInt()), style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                    Slider(
                        value = customEnd,
                        onValueChange = { customEnd = it },
                        valueRange = 0f..23f,
                        steps = 22,
                        colors = SliderDefaults.colors(thumbColor = PulseAccentBlue, activeTrackColor = PulseAccentBlue)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val s = customStart.roundToInt()
                    val e = customEnd.roundToInt()
                    viewModel.saveRoutineConfig(s, e, dailyInsights, warnings)
                    showHoursDialog = false
                    Toast.makeText(context, "Focus hours saved: %02d:00 – %02d:00".format(s, e), Toast.LENGTH_SHORT).show()
                }) { Text("Save", color = PulseAccentBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showHoursDialog = false }) { Text("Cancel", color = PulseTextSecondary) }
            }
        )
    }

    if (showKeywordsDialog) {
        var keywordsInput by remember(studyKeywordsRaw) { mutableStateOf(studyKeywordsRaw) }
        AlertDialog(
            onDismissRequest = { showKeywordsDialog = false },
            containerColor = PulseSurface,
            title = { Text("Study Keywords & Domains", color = PulseTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Comma-separated keywords or domains (in addition to defaults like lecture, tutorial, github.com, coursera.org) used to mark YouTube/browser sessions as Study.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseTextSecondary
                    )
                    OutlinedTextField(
                        value = keywordsInput,
                        onValueChange = { keywordsInput = it },
                        placeholder = { Text("e.g. physics, calculus, udemy.com", color = PulseTextSecondary) },
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveStudyKeywords(keywordsInput.trim())
                    showKeywordsDialog = false
                    Toast.makeText(context, "Study keywords saved.", Toast.LENGTH_SHORT).show()
                }) { Text("Save", color = PulseAccentBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showKeywordsDialog = false }) { Text("Cancel", color = PulseTextSecondary) }
            }
        )
    }

    if (showDeleteHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteHistoryConfirm = false },
            containerColor = PulseSurface,
            title = { Text("Delete Historical Data?", color = PulseTextPrimary) },
            text = { Text("This permanently deletes all recorded usage sessions, transitions, and metrics on this device.", color = PulseTextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteHistoricalData {
                        showDeleteHistoryConfirm = false
                        Toast.makeText(context, "Historical data deleted.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Delete", color = PulseDistractRed) }
            },
            dismissButton = { TextButton(onClick = { showDeleteHistoryConfirm = false }) { Text("Cancel", color = PulseTextSecondary) } }
        )
    }

    if (showResetAllConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllConfirm = false },
            containerColor = PulseSurface,
            title = { Text("Reset Everything?", color = PulseTextPrimary) },
            text = { Text("This wipes all data, limits, and settings and returns to initial onboarding.", color = PulseTextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetAllSettings {
                        showResetAllConfirm = false
                        onResetOnboarding()
                    }
                }) { Text("Reset", color = PulseDistractRed) }
            },
            dismissButton = { TextButton(onClick = { showResetAllConfirm = false }) { Text("Cancel", color = PulseTextSecondary) } }
        )
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onClick: () -> Unit) {
    val color = if (granted) PulseFocusGreen else PulseWarningOrange
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = PulseTextPrimary)
        Text(text = if (granted) "Granted" else "Action needed", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = color)
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = PulseTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PulseAccentBlue))
    }
}

@Composable
private fun SettingsNavRow(title: String, subtitle: String, titleColor: Color = PulseTextPrimary, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = titleColor)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = PulseTextSecondary)
    }
}

@Composable
private fun SettingsDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
}

private fun checkAccessibilityEnabled(context: Context): Boolean {
    val expected = ComponentName(context, PulseAccessibilityService::class.java).flattenToString()
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        if (splitter.next().equals(expected, ignoreCase = true)) return true
    }
    return false
}

private fun checkNotificationListenerEnabled(context: Context): Boolean {
    val expected = ComponentName(context, PulseNotificationListenerService::class.java).flattenToString()
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    return flat.split(":").any { it.equals(expected, ignoreCase = true) }
}

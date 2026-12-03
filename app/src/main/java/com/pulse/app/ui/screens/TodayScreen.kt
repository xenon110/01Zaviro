package com.pulse.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.ui.components.AppIconAvatar
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.ZaviroBrandLogo
import com.pulse.app.ui.components.categoryColor
import com.pulse.app.ui.components.formatDurationShort
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseDistractRed
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSocialPurple
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    viewModel: MainViewModel,
    onViewAllApps: () -> Unit = {},
    onNavigateToAppDetail: (String) -> Unit = {},
    onOpenOpening: () -> Unit = {},
    onOpenPatterns: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onManageApps: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.todayState.collectAsState()
    val rewards by viewModel.wellnessRewardsState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showScoreInfo by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshUsage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dateText = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFB04424)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZaviroBrandLogo(size = 18.dp, color = Color(0xFFFAF6EE))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "zaviro",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = PulseTextPrimary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PulseFocusGreen.copy(alpha = 0.12f))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${rewards.todayPoints} pts",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PulseFocusGreen,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PulseWarningOrange.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Outlined.Star, contentDescription = "Stars", tint = PulseWarningOrange, modifier = Modifier.size(12.dp))
                        Text(
                            text = "${rewards.totalStarsEarned}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PulseWarningOrange,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshUsage() },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(PulseSurface)
                            .border(1.dp, PulseBorder, CircleShape)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = PulseTextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Understand your attention.",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = PulseTextPrimary
            )
        }

        // In-App GitHub Release Update Banner
        val availableUpdate = updateState.availableUpdate
        if (availableUpdate != null && !updateState.dismissed) {
            item {
                PulseCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Update available · v${availableUpdate.versionName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = PulseAccentBlue
                            )
                            Text(
                                text = availableUpdate.releaseNotes.lineSequence().firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = PulseTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!updateState.isDownloading) {
                            Text(
                                text = "Later",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseTextSecondary,
                                modifier = Modifier
                                    .clickable { viewModel.dismissUpdateBanner() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (updateState.isDownloading) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = PulseAccentBlue,
                            trackColor = PulseSurfaceSubtle
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Downloading ${(updateState.downloadProgress * 100).toInt()}%...",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseTextSecondary
                        )
                    } else {
                        updateState.statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = msg, style = MaterialTheme.typography.labelSmall, color = PulseWarningOrange)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.startUpdateInstall() },
                            colors = ButtonDefaults.buttonColors(containerColor = PulseAccentBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Update Now", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Permission banner if Usage Access missing
        if (!state.hasUsageAccess) {
            item {
                PulseCard {
                    Text(text = "Usage Access required", style = MaterialTheme.typography.titleMedium, color = PulseWarningOrange)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Grant Usage Access in Android Settings so zaviro can measure openings, sessions, and attention patterns locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Enable Usage Access →",
                        style = MaterialTheme.typography.labelLarge,
                        color = PulseAccentBlue,
                        modifier = Modifier.clickable {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    )
                }
            }
        }

        // Attention Overview Card
        item {
            val score = state.metric?.attentionScore ?: 0
            val progress = (score / 100f).coerceIn(0f, 1f)
            val scoreColor = when {
                state.totalOpenings == 0 -> PulseAccentBlue
                score >= 75 -> PulseFocusGreen
                score >= 50 -> PulseAccentBlue
                else -> PulseWarningOrange
            }
            val scoreLabel = when {
                state.totalOpenings == 0 -> "Calibrating"
                score >= 75 -> "Strong focus"
                score >= 50 -> "Balanced"
                else -> "Fragmented"
            }
            val totalCatMins = (state.focusMinutes + state.utilityMinutes + state.socialMinutes + state.distractingMinutes).coerceAtLeast(1)
            val focusPct = (state.focusMinutes * 100f / totalCatMins).toInt()
            val utilPct = (state.utilityMinutes * 100f / totalCatMins).toInt()
            val socialPct = (state.socialMinutes * 100f / totalCatMins).toInt()
            val distractPct = (100 - focusPct - utilPct - socialPct).coerceAtLeast(0)

            PulseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Attention overview", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(scoreColor.copy(alpha = 0.12f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = scoreLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scoreColor
                            )
                        }
                    }
                    IconButton(onClick = { showScoreInfo = true }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Outlined.Info, contentDescription = "Score info", tint = PulseTextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(108.dp)
                            .clickable { showScoreInfo = true }
                    ) {
                        CircularProgressIndicator(
                            progress = { 1f },
                            modifier = Modifier.size(108.dp),
                            color = PulseSurfaceSubtle,
                            strokeWidth = 10.dp,
                            strokeCap = StrokeCap.Round
                        )
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(108.dp),
                            color = scoreColor,
                            strokeWidth = 10.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (state.totalOpenings > 0) "$score" else "—",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = PulseTextPrimary
                            )
                            Text(text = "out of 100", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OverviewStatRow("Total usage", formatDurationShort(state.totalScreenTimeMillis), PulseAccentBlue)
                        OverviewStatRow("App openings", "${state.totalOpenings}", PulseWarningOrange)
                        OverviewStatRow("Sessions", "${state.todaySessions.size}", PulseFocusGreen)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                // Visual Attention Split Graph (Productive vs Normal vs Social vs Distraction)
                Text(
                    text = "Where your attention went",
                    style = MaterialTheme.typography.labelSmall,
                    color = PulseTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                ) {
                    val sum = (state.focusMinutes + state.utilityMinutes + state.socialMinutes + state.distractingMinutes).toFloat()
                    if (sum <= 0f) {
                        drawRect(color = PulseSurfaceSubtle, size = size)
                    } else {
                        val fw = size.width * (state.focusMinutes / sum)
                        val uw = size.width * (state.utilityMinutes / sum)
                        val sw = size.width * (state.socialMinutes / sum)
                        val dw = (size.width - fw - uw - sw).coerceAtLeast(0f)
                        if (fw > 0f) drawRect(color = PulseFocusGreen, topLeft = Offset.Zero, size = Size(fw, size.height))
                        if (uw > 0f) drawRect(color = PulseAccentBlue, topLeft = Offset(fw, 0f), size = Size(uw, size.height))
                        if (sw > 0f) drawRect(color = PulseSocialPurple, topLeft = Offset(fw + uw, 0f), size = Size(sw, size.height))
                        if (dw > 0f) drawRect(color = PulseWarningOrange, topLeft = Offset(fw + uw + sw, 0f), size = Size(dw, size.height))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AttentionSplitChip("Productive", "${state.focusMinutes}m", focusPct, PulseFocusGreen)
                    AttentionSplitChip("Normal", "${state.utilityMinutes}m", utilPct, PulseAccentBlue)
                    AttentionSplitChip("Social", "${state.socialMinutes}m", socialPct, PulseSocialPurple)
                    AttentionSplitChip("Distraction", "${state.distractingMinutes}m", distractPct, PulseWarningOrange)
                }
            }
        }

        // Today's Activity Cards (5 compact cards in 2 balanced rows, clickable to deep-dive)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactActivityCard(Modifier.weight(1f), "Screen time", formatDurationShort(state.totalScreenTimeMillis), PulseAccentBlue, onClick = onOpenReports)
                    CompactActivityCard(Modifier.weight(1f), "App openings", "${state.totalOpenings}", PulseWarningOrange, onClick = onOpenOpening)
                    CompactActivityCard(Modifier.weight(1f), "Avg session", formatDurationShort(state.avgSessionMillis), PulseFocusGreen, onClick = onOpenPatterns)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactActivityCard(Modifier.weight(1f), "Longest session", formatDurationShort(state.longestSessionMillis), PulseAccentBlue, onClick = onOpenPatterns)
                    CompactActivityCard(Modifier.weight(1f), "Apps used", "${state.appsUsedCount}", PulseFocusGreen, onClick = onViewAllApps)
                }
            }
        }

        // Hourly Activity Chart (12 AM - 11 PM, tappable bars)
        item {
            val maxHourMins = (state.hourlyMinutes.maxOrNull() ?: 1).coerceAtLeast(15)
            val highThreshold = (maxHourMins * 0.65f).coerceAtLeast(10f)
            PulseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Hourly activity", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    if (selectedHour != null) {
                        val h = selectedHour!!
                        Text(
                            text = "${formatTodayHour(h)}: ${state.hourlyMinutes[h]}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PulseAccentBlue
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot("High", PulseWarningOrange)
                            LegendDot("Moderate", PulseAccentBlue)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val hr = ((offset.x / size.width) * 24).toInt().coerceIn(0, 23)
                                selectedHour = if (selectedHour == hr) null else hr
                            }
                        }
                ) {
                    val gap = 3.dp.toPx()
                    val barW = ((size.width - gap * 23) / 24f).coerceAtLeast(2f)
                    for (h in 0 until 24) {
                        val m = state.hourlyMinutes[h]
                        val barH = if (m > 0) size.height * (m.toFloat() / maxHourMins).coerceIn(0.08f, 1f) else 4.dp.toPx()
                        val barColor = when {
                            selectedHour == h -> PulseTextPrimary
                            m == 0 -> PulseSurfaceSubtle
                            m >= highThreshold -> PulseWarningOrange
                            else -> PulseAccentBlue
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(h * (barW + gap), size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("12A", "6A", "12P", "6P", "11P").forEach {
                        Text(text = it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PulseTextSecondary, maxLines = 1)
                    }
                }
            }
        }

        // Most-Used Applications
        item {
            PulseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Most-used applications", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Text(
                        text = "+ Add / Manage",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PulseAccentBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PulseAccentBlue.copy(alpha = 0.10f))
                            .clickable(onClick = onManageApps)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (state.topUsedApps.isEmpty()) {
                    Text(
                        text = "No application sessions recorded yet today.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseTextSecondary
                    )
                } else {
                    state.topUsedApps.forEachIndexed { idx, app ->
                        val catColor = categoryColor(app.category)
                        val todayMins = (app.totalDurationMillis / 60_000L).toInt()
                        val yestMins = state.yesterdayAppMinutes[app.packageName]
                        val deltaText = if (yestMins != null && yestMins > 0) {
                            val diff = todayMins - yestMins
                            if (diff >= 0) "+${diff}m vs yesterday" else "${diff}m vs yesterday"
                        } else null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToAppDetail(app.packageName) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconAvatar(packageName = app.packageName, appName = app.appName, tintColor = catColor, size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PulseTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatDurationShort(app.totalDurationMillis)} · ${app.sessionCount} opens · ${formatDurationShort(app.averageDurationMillis)} avg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (deltaText != null) {
                                val deltaColor = if (deltaText.startsWith("+")) PulseWarningOrange else PulseFocusGreen
                                Text(
                                    text = deltaText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = deltaColor,
                                    maxLines = 1
                                )
                            }
                        }
                        if (idx < state.topUsedApps.lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PulseAccentBlue.copy(alpha = 0.08f))
                        .border(1.dp, PulseAccentBlue.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable { onViewAllApps() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "View all applications",
                        style = MaterialTheme.typography.labelLarge,
                        color = PulseAccentBlue
                    )
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = PulseAccentBlue, modifier = Modifier.size(16.dp))
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showScoreInfo) {
        val m = state.metric
        AlertDialog(
            onDismissRequest = { showScoreInfo = false },
            containerColor = PulseSurface,
            title = { Text("Attention Score Breakdown", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your score combines 5 local behavioural signals:",
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseTextSecondary
                    )
                    if (m != null) {
                        ScoreFactorBar("Focus depth (30%)", m.focusDepth, PulseFocusGreen)
                        ScoreFactorBar("Attention span (20%)", m.attentionSpan, PulseAccentBlue)
                        ScoreFactorBar("Unlock stability (20%)", m.reflexShield, PulseAccentBlue)
                        ScoreFactorBar("Low switching (15%)", m.switchingTax, PulseFocusGreen)
                        ScoreFactorBar("Focus recovery (15%)", m.recoveryAbility, PulseWarningOrange)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScoreInfo = false }) { Text("Done", color = PulseAccentBlue) }
            }
        )
    }
}

@Composable
private fun AttentionSplitChip(label: String, durationText: String, pct: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(
            text = "$label $durationText ($pct%)",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = PulseTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun ScoreFactorBar(label: String, value: Int, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextPrimary)
            Text(text = "$value/100", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = color)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PulseSurfaceSubtle)) {
            Box(modifier = Modifier.fillMaxWidth((value / 100f).coerceIn(0.04f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
        }
    }
}

@Composable
private fun OverviewStatRow(label: String, value: String, dotColor: Color = PulseAccentBlue) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
        Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
    }
}

@Composable
private fun CompactActivityCard(
    modifier: Modifier,
    label: String,
    value: String,
    accentColor: Color = PulseAccentBlue,
    onClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PulseSurface)
            .border(1.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accentColor))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatTodayHour(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
    }
}

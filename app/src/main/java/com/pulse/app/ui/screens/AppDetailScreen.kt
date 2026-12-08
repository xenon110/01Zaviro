package com.pulse.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.SessionContextTag
import com.pulse.app.ui.components.AppIconAvatar
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.categoryColor
import com.pulse.app.ui.components.formatClockTime
import com.pulse.app.ui.components.formatDurationShort
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppDetailScreen(
    packageName: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ranges = listOf("Today" to 0, "Yesterday" to 1, "Last 7 days" to 7, "Last 30 days" to 30)
    var selectedRangeIdx by remember { mutableIntStateOf(0) }
    var showAllSessions by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone).toEpochDay()
    val daysBack = ranges[selectedRangeIdx].second
    val startDay = if (daysBack == 1) today - 1 else today - (daysBack - 1).coerceAtLeast(0)
    val endDay = if (daysBack == 1) today - 1 else today

    val sessionsFlow = remember(startDay, endDay) { viewModel.getSessionsBetween(startDay, endDay) }
    val allSessions by sessionsFlow.collectAsState(initial = emptyList())
    val monthSessionsFlow = remember { viewModel.getSessionsBetween(today - 29, today) }
    val monthSessions by monthSessionsFlow.collectAsState(initial = emptyList())

    val allApps by viewModel.allApps.collectAsState()
    val allLimits by viewModel.allLimits.collectAsState()
    val appMap = remember(allApps) { allApps.associateBy { it.packageName } }
    val app = appMap[packageName]
    val appName = app?.appName ?: packageName.substringAfterLast('.')
    val appSessions = remember(allSessions, packageName) {
        allSessions.filter { it.packageName == packageName }.sortedBy { it.startTime }
    }

    val existingLimit = allLimits.firstOrNull { it.packageName == packageName }
    var limitEnabled by remember(existingLimit) { mutableIntStateOf(if (existingLimit?.enabled == true) 1 else 0) }
    var limitMins by remember(existingLimit) { mutableFloatStateOf((existingLimit?.dailyLimitMinutes ?: 30).toFloat()) }

    val totalMs = remember(appSessions) { appSessions.sumOf { it.duration } }
    val openingsCount = appSessions.size
    val avgMs = if (openingsCount > 0) totalMs / openingsCount else 0L
    val longestMs = remember(appSessions) { appSessions.maxOfOrNull { it.duration } ?: 0L }
    val shortestMs = remember(appSessions) { appSessions.minOfOrNull { it.duration } ?: 0L }

    // Usage frequency stats
    val frequencyMetrics = remember(appSessions) {
        if (appSessions.isEmpty()) {
            FrequencyMetrics(0f, 0f, 0, null, null, null)
        } else {
            val activeHours = appSessions.map { Instant.ofEpochMilli(it.startTime).atZone(zone).hour }.distinct().size.coerceAtLeast(1)
            val opensPerHr = appSessions.size.toFloat() / activeHours
            val gaps = mutableListOf<Float>()
            var repeated = 0
            for (i in 1 until appSessions.size) {
                val gapMin = (appSessions[i].startTime - appSessions[i - 1].endTime).coerceAtLeast(0L) / 60_000f
                if (gapMin <= 5f) repeated++
                if (gapMin <= 240f) gaps.add(gapMin)
            }
            val avgGap = if (gaps.isNotEmpty()) gaps.average().toFloat() else 0f
            val hrCounts = IntArray(24)
            appSessions.forEach { hrCounts[Instant.ofEpochMilli(it.startTime).atZone(zone).hour]++ }
            var bestStart: Int? = null
            var bestCnt = 0
            for (h in 0..22) {
                val sum = hrCounts[h] + hrCounts[h + 1]
                if (sum > bestCnt) {
                    bestCnt = sum
                    bestStart = h
                }
            }
            FrequencyMetrics(
                openingsPerHour = opensPerHr,
                avgGapMinutes = avgGap,
                repeatedOpenings = repeated,
                peakPeriod = bestStart?.let { "${formatHourCompactDetail(it)}–${formatHourCompactDetail((it + 2) % 24)}" },
                firstOpeningMs = appSessions.first().startTime,
                lastOpeningMs = appSessions.last().startTime
            )
        }
    }

    // 6-bucket session duration distribution
    val durationBuckets = remember(appSessions) {
        val counts = IntArray(6)
        appSessions.forEach { s ->
            val sec = s.duration / 1000L
            when {
                sec < 30 -> counts[0]++
                sec < 120 -> counts[1]++
                sec < 300 -> counts[2]++
                sec < 900 -> counts[3]++
                sec < 1800 -> counts[4]++
                else -> counts[5]++
            }
        }
        listOf(
            "< 30s" to counts[0],
            "30s – 2m" to counts[1],
            "2 – 5m" to counts[2],
            "5 – 15m" to counts[3],
            "15 – 30m" to counts[4],
            "> 30m" to counts[5]
        )
    }

    val catColor = categoryColor(app?.category ?: AppCategory.UTILITY)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with app icon
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(PulseSurface).border(1.dp, PulseBorder, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = PulseTextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                AppIconAvatar(packageName = packageName, appName = appName, tintColor = catColor, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = appName, style = MaterialTheme.typography.titleLarge, color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = (app?.category ?: AppCategory.UTILITY).label, style = MaterialTheme.typography.labelSmall, color = catColor)
                }
            }
        }

        // Date Filter Pills
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ranges.forEachIndexed { idx, (label, _) ->
                    val isSel = selectedRangeIdx == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSel) PulseAccentBlue else PulseSurface)
                            .border(1.dp, if (isSel) PulseAccentBlue else PulseBorder, RoundedCornerShape(20.dp))
                            .clickable { selectedRangeIdx = idx }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(text = label, style = MaterialTheme.typography.labelSmall, color = if (isSel) Color.White else PulseTextSecondary)
                    }
                }
            }
        }

        // Application Overview (6 stats)
        item {
            PulseCard {
                Text(text = "Application overview", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip(Modifier.weight(1f), "Total usage", formatDurationShort(totalMs))
                    MetricChip(Modifier.weight(1f), "Openings", "$openingsCount")
                    MetricChip(Modifier.weight(1f), "Avg session", formatDurationShort(avgMs))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip(Modifier.weight(1f), "Longest", formatDurationShort(longestMs))
                    MetricChip(Modifier.weight(1f), "Shortest", formatDurationShort(shortestMs))
                    MetricChip(Modifier.weight(1f), "Sessions", "$openingsCount")
                }
                val studyMs = appSessions.filter { it.contextTag == SessionContextTag.STUDY.name }.sumOf { it.duration }
                val distMs = appSessions.filter { it.contextTag == SessionContextTag.DISTRACTION.name }.sumOf { it.duration }
                if (studyMs > 0L || distMs > 0L || ContextClassifier.isMixedPurposeApp(packageName, appName)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricChip(Modifier.weight(1f), "Study context", formatDurationShort(studyMs))
                        MetricChip(Modifier.weight(1f), "Distract context", formatDurationShort(distMs))
                    }
                }
            }
        }

        // Session Breakdown Timeline
        item {
            PulseCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Session breakdown", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    if (appSessions.size > 6) {
                        Text(
                            text = if (showAllSessions) "Show less" else "All (${appSessions.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseAccentBlue,
                            modifier = Modifier.clickable { showAllSessions = !showAllSessions }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (appSessions.isEmpty()) {
                    Text(text = "No individual sessions recorded in this range.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Text("#", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, modifier = Modifier.width(28.dp))
                        Text("Opened at", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, modifier = Modifier.weight(1f))
                        Text("Duration", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                    val displayed = if (showAllSessions) appSessions else appSessions.take(6)
                    displayed.forEachIndexed { idx, session ->
                        val tagColor = when (session.contextTag) {
                            SessionContextTag.STUDY.name -> PulseFocusGreen
                            SessionContextTag.DISTRACTION.name -> PulseWarningOrange
                            else -> PulseTextSecondary
                        }
                        val tagLabel = when (session.contextTag) {
                            SessionContextTag.STUDY.name -> "Study"
                            SessionContextTag.DISTRACTION.name -> "Distract"
                            else -> null
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val nextTag = when (session.contextTag) {
                                        null -> SessionContextTag.STUDY.name
                                        SessionContextTag.STUDY.name -> SessionContextTag.DISTRACTION.name
                                        else -> null
                                    }
                                    val nextDetail = if (nextTag != null) (session.contextDetail ?: "Manual tag") else null
                                    viewModel.updateSessionContext(session.id, nextTag, nextDetail)
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, modifier = Modifier.width(28.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(formatClockTime(session.startTime), style = MaterialTheme.typography.bodySmall, color = PulseTextPrimary)
                                if (!session.contextDetail.isNullOrBlank()) {
                                    Text(
                                        text = session.contextDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tagColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (tagLabel != null) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tagColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(tagLabel, style = MaterialTheme.typography.labelSmall, color = tagColor)
                                }
                            }
                            Text(formatDurationShort(session.duration), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
                        }
                        if (idx < displayed.lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                        }
                    }
                }
            }
        }

        // Usage Frequency
        item {
            PulseCard {
                Text(text = "Usage frequency", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip(Modifier.weight(1f), "Opens / active hr", String.format(Locale.getDefault(), "%.1f", frequencyMetrics.openingsPerHour))
                    MetricChip(Modifier.weight(1f), "Avg gap", if (frequencyMetrics.avgGapMinutes > 0f) "${frequencyMetrics.avgGapMinutes.roundToInt()}m" else "—")
                    MetricChip(Modifier.weight(1f), "Repeated (≤5m)", "${frequencyMetrics.repeatedOpenings}")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip(Modifier.weight(1f), "Peak period", frequencyMetrics.peakPeriod ?: "—")
                    MetricChip(Modifier.weight(1f), "First / Last", if (frequencyMetrics.firstOpeningMs != null && frequencyMetrics.lastOpeningMs != null) {
                        "${formatClockTime(frequencyMetrics.firstOpeningMs)} – ${formatClockTime(frequencyMetrics.lastOpeningMs)}"
                    } else "—")
                }
            }
        }

        // Session Duration Distribution (6 buckets)
        item {
            val maxBucket = (durationBuckets.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
            PulseCard {
                Text(text = "Session duration distribution", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                durationBuckets.forEach { (label, count) ->
                    val frac = (count.toFloat() / maxBucket).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, modifier = Modifier.width(74.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(PulseSurfaceSubtle)
                        ) {
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac.coerceAtLeast(0.06f))
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(catColor)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "$count", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary, modifier = Modifier.width(24.dp))
                    }
                }
            }
        }

        // Historical Analytics (Today vs Yesterday + 7D / 30D trend)
        item {
            val todayAppMs = monthSessions.filter { it.packageName == packageName && it.sessionDate == today }.sumOf { it.duration }
            val yestAppMs = monthSessions.filter { it.packageName == packageName && it.sessionDate == today - 1 }.sumOf { it.duration }
            val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
            val sevenDays = (6 downTo 0).map { offset ->
                val d = today - offset
                val list = monthSessions.filter { it.packageName == packageName && it.sessionDate == d }
                val mins = list.sumOf { it.duration / 60_000L }.toInt()
                Triple(LocalDate.ofEpochDay(d).format(dayFmt), mins, list.size)
            }
            val maxD = (sevenDays.maxOfOrNull { it.second } ?: 1).coerceAtLeast(15)

            PulseCard {
                Text(text = "Historical analytics", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Today: ${formatDurationShort(todayAppMs)}  ·  Yesterday: ${formatDurationShort(yestAppMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth().height(86.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    sevenDays.forEach { (lbl, mins, opens) ->
                        val frac = (mins.toFloat() / maxD).coerceIn(0.06f, 1f)
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "${opens}×", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((48 * frac).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (mins > 0) catColor else PulseSurfaceSubtle)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = lbl, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                        }
                    }
                }
            }
        }

        // Transition Context
        item {
            val prevCounts = remember(appSessions, appMap) {
                val list = appSessions.mapNotNull { it.previousPackage }
                val total = list.size.coerceAtLeast(1)
                list.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
                    .map { (pkg, cnt) -> (appMap[pkg]?.appName ?: pkg.substringAfterLast('.')) to ((cnt * 100f / total).roundToInt()) }
            }
            val nextCounts = remember(appSessions, appMap) {
                val list = appSessions.mapNotNull { it.nextPackage }
                val total = list.size.coerceAtLeast(1)
                list.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
                    .map { (pkg, cnt) -> (appMap[pkg]?.appName ?: pkg.substringAfterLast('.')) to ((cnt * 100f / total).roundToInt()) }
            }

            PulseCard {
                Text(text = "Usually opened after", style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                if (prevCounts.isEmpty()) {
                    Text(text = "No preceding transitions recorded", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    prevCounts.forEach { (name, pct) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = name, style = MaterialTheme.typography.bodySmall, color = PulseTextPrimary)
                            Text(text = "$pct%", style = MaterialTheme.typography.labelSmall, color = PulseAccentBlue)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Usually followed by", style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                if (nextCounts.isEmpty()) {
                    Text(text = "No following transitions recorded", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    nextCounts.forEach { (name, pct) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = name, style = MaterialTheme.typography.bodySmall, color = PulseTextPrimary)
                            Text(text = "$pct%", style = MaterialTheme.typography.labelSmall, color = PulseAccentBlue)
                        }
                    }
                }
            }
        }

        // Daily Limit Notification Config
        item {
            PulseCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(text = "Daily Usage Warning Limit", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                        Text(text = "Notifies at 80% of ${limitMins.roundToInt()}m", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                    }
                    Switch(
                        checked = limitEnabled == 1,
                        onCheckedChange = { on ->
                            limitEnabled = if (on) 1 else 0
                            if (on) viewModel.saveLimit(packageName, limitMins.roundToInt(), 80, true)
                            else viewModel.deleteLimit(packageName)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PulseAccentBlue)
                    )
                }
                if (limitEnabled == 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = limitMins,
                        onValueChange = { limitMins = it },
                        onValueChangeFinished = {
                            viewModel.saveLimit(packageName, limitMins.roundToInt(), 80, true)
                        },
                        valueRange = 10f..180f,
                        colors = SliderDefaults.colors(thumbColor = PulseAccentBlue, activeTrackColor = PulseAccentBlue)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private data class FrequencyMetrics(
    val openingsPerHour: Float,
    val avgGapMinutes: Float,
    val repeatedOpenings: Int,
    val peakPeriod: String?,
    val firstOpeningMs: Long?,
    val lastOpeningMs: Long?
)

private fun formatHourCompactDetail(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

@Composable
private fun MetricChip(modifier: Modifier, label: String, value: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PulseBackground)
            .border(1.dp, PulseBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

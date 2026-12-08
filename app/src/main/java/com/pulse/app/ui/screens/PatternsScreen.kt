package com.pulse.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.ui.components.AppIconAvatar
import com.pulse.app.ui.components.DangerHoursHeatmap
import com.pulse.app.ui.components.EmptyState
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.PulseTopBar
import com.pulse.app.ui.components.categoryColor
import com.pulse.app.ui.components.formatClockTime
import com.pulse.app.ui.components.formatDurationShort
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import java.time.Instant
import java.time.ZoneId

@Composable
fun PatternsScreen(
    viewModel: MainViewModel,
    onNavigateToAppDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.patternsState.collectAsState()
    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var selectedSwitchHour by remember { mutableStateOf<Int?>(null) }

    val zone = ZoneId.systemDefault()
    val longestSession = state.uninterruptedSessions.firstOrNull()
    val longestUninterruptedMs = longestSession?.duration ?: 0L

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            PulseTopBar(
                title = "Attention patterns",
                subtitle = "How your attention moves between applications."
            )
        }

        // Switching & Interruption summary row (tinted cards)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PulseAccentBlue.copy(alpha = 0.08f))
                        .border(1.dp, PulseAccentBlue.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text("Switches (7d)", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                    Text("${state.fragmentation.switchCount}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseAccentBlue)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PulseWarningOrange.copy(alpha = 0.08f))
                        .border(1.dp, PulseWarningOrange.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text("Interruptions", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                    Text("${state.fragmentation.focusInterruptionsByDistracting}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseWarningOrange)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PulseFocusGreen.copy(alpha = 0.08f))
                        .border(1.dp, PulseFocusGreen.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .let { m -> if (longestSession != null) m.clickable { onNavigateToAppDetail(longestSession.packageName) } else m }
                        .padding(12.dp)
                ) {
                    Text("Longest block", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                    Text(formatDurationShort(longestUninterruptedMs), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseFocusGreen, maxLines = 1)
                }
            }
        }

        // On-Device ML & Data Science Pattern Analysis
        if (state.mlInsights.hasEnoughData) {
            item {
                val ml = state.mlInsights
                val badgeColor = when {
                    ml.anomalyZScore >= 2.0f -> PulseWarningOrange
                    ml.anomalyZScore <= -1.5f -> PulseFocusGreen
                    else -> PulseAccentBlue
                }
                PulseCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Behavioural ML", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = ml.anomalyStatus,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    val clusterColors = listOf(PulseWarningOrange, PulseAccentBlue, PulseFocusGreen)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ml.clusters.forEachIndexed { idx, cluster ->
                            val cColor = clusterColors.getOrElse(idx) { PulseAccentBlue }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PulseBackground)
                                    .border(1.dp, PulseBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                Text(cluster.label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("${cluster.percent}%", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = PulseTextPrimary)
                                Text(
                                    text = "${formatDurationShort(cluster.avgDurationSeconds * 1000L)} avg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(PulseSurfaceSubtle),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ml.clusters.forEachIndexed { idx, cluster ->
                            if (cluster.percent > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight(cluster.percent.toFloat().coerceAtLeast(1f))
                                        .height(6.dp)
                                        .background(clusterColors.getOrElse(idx) { PulseAccentBlue })
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PulseFocusGreen.copy(alpha = 0.08f))
                                .border(1.dp, PulseFocusGreen.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text("Peak focus hour", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Text(
                                text = if (ml.peakFocusPercent > 0) "${ml.peakFocusHourLabel} · ${ml.peakFocusPercent}%" else "Calibrating",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PulseFocusGreen
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PulseWarningOrange.copy(alpha = 0.08f))
                                .border(1.dp, PulseWarningOrange.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text("Peak risk hour", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Text(
                                text = if (ml.peakRiskPercent > 0) "${ml.peakRiskHourLabel} · ${ml.peakRiskPercent}%" else "Calibrating",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PulseWarningOrange
                            )
                        }
                    }

                    ml.topMarkovTransition?.let { mk ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PulseBackground)
                                .border(1.dp, PulseBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Likely next switch", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Text(
                                text = "${mk.fromApp} → ${mk.toApp} (${mk.probabilityPercent}%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PulseTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Repeated Application Sequences (3-4 step observable sequences)
        item {
            PulseCard {
                Text(text = "Repeated application sequences", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Observed multi-app sequences and when they occur most.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.repeatedSequences.isEmpty()) {
                    Text(text = "No repeated multi-app sequences detected yet.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    state.repeatedSequences.forEachIndexed { idx, seq ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                seq.appNames.forEachIndexed { stepIdx, name ->
                                    val stepPkg = seq.packageNames[stepIdx]
                                    val stepCat = state.appMap[stepPkg]?.category ?: AppCategory.UTILITY
                                    val stepColor = categoryColor(stepCat)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(stepColor.copy(alpha = 0.13f))
                                            .clickable { onNavigateToAppDetail(stepPkg) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = name, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = stepColor)
                                    }
                                    if (stepIdx < seq.appNames.lastIndex) {
                                        Text("→", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Observed ${seq.count}× · Peak window: ${seq.peakWindowLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseTextSecondary
                            )
                        }
                        if (idx < state.repeatedSequences.lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                        }
                    }
                }
            }
        }

        // Most common app-to-app transitions
        item {
            PulseCard {
                Text(text = "Most common app transitions", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.fragmentation.topTransitions.isEmpty()) {
                    Text(text = "Not enough app switches recorded yet.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    state.fragmentation.topTransitions.take(5).forEachIndexed { idx, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToAppDetail(pair.currentPackage) }
                                .padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${pair.previousAppName} → ${pair.currentAppName}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = PulseTextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pair.count}× (${pair.probabilityPercent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseAccentBlue
                            )
                        }
                        if (idx < state.fragmentation.topTransitions.take(5).lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                        }
                    }
                }
            }
        }

        // Frequent switching timeline (24h, tappable)
        item {
            val maxSw = (state.hourlySwitches.maxOrNull() ?: 1).coerceAtLeast(5)
            PulseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Frequent switching hours", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    selectedSwitchHour?.let { h ->
                        val hLabel = when {
                            h == 0 -> "12 AM"
                            h < 12 -> "$h AM"
                            h == 12 -> "12 PM"
                            else -> "${h - 12} PM"
                        }
                        Text(
                            text = "$hLabel: ${state.hourlySwitches[h]} switches",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PulseAccentBlue
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val hr = ((offset.x / size.width) * 24).toInt().coerceIn(0, 23)
                                selectedSwitchHour = if (selectedSwitchHour == hr) null else hr
                            }
                        }
                ) {
                    val gap = 3.dp.toPx()
                    val bw = ((size.width - gap * 23) / 24f).coerceAtLeast(2f)
                    for (h in 0 until 24) {
                        val c = state.hourlySwitches[h]
                        val barH = if (c > 0) size.height * (c.toFloat() / maxSw).coerceIn(0.08f, 1f) else 4.dp.toPx()
                        val col = when {
                            selectedSwitchHour == h -> PulseTextPrimary
                            c >= maxSw * 0.7f && c > 0 -> PulseWarningOrange
                            c > 0 -> PulseAccentBlue
                            else -> PulseSurfaceSubtle
                        }
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(h * (bw + gap), size.height - barH),
                            size = Size(bw, barH),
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

        // Long Uninterrupted Usage Sessions
        item {
            PulseCard {
                Text(text = "Long uninterrupted usage sessions", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.uninterruptedSessions.isEmpty()) {
                    Text(text = "No uninterrupted sessions ≥10m recorded yet.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    val maxDur = (state.uninterruptedSessions.maxOfOrNull { it.duration } ?: 1L).coerceAtLeast(60_000L)
                    state.uninterruptedSessions.forEach { session ->
                        val appName = state.appMap[session.packageName]?.appName ?: session.packageName.substringAfterLast('.')
                        val cat = state.appMap[session.packageName]?.category ?: AppCategory.UTILITY
                        val barColor = categoryColor(cat)
                        val frac = (session.duration.toFloat() / maxDur).coerceIn(0.08f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToAppDetail(session.packageName) }
                                .padding(vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIconAvatar(session.packageName, appName, barColor, size = 28.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = PulseTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(text = "${formatDurationShort(session.duration)} · ${formatClockTime(session.startTime)}", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PulseSurfaceSubtle)) {
                                Box(modifier = Modifier.fillMaxWidth(frac).height(6.dp).clip(RoundedCornerShape(3.dp)).background(barColor))
                            }
                        }
                    }
                }
            }
        }

        // Danger Hours Heatmap
        item {
            PulseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "7-day distraction heatmap", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Text(text = "Tap a cell", style = MaterialTheme.typography.labelSmall, color = PulseAccentBlue)
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (state.weekSessions.isEmpty()) {
                    EmptyState("No weekly sessions yet", "Distraction density by day and hour will appear here.")
                } else {
                    DangerHoursHeatmap(
                        matrix = state.dangerMatrix,
                        selectedCell = selectedCell,
                        onCellClick = { d, h ->
                            selectedCell = if (selectedCell == (d to h)) null else (d to h)
                        }
                    )
                    selectedCell?.let { (d, h) ->
                        val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                        val matching = state.weekSessions.filter { s ->
                            val zdt = Instant.ofEpochMilli(s.startTime).atZone(zone)
                            (zdt.dayOfWeek.value % 7) == d && zdt.hour == h
                        }
                        val distractingMatching = matching.filter { state.appMap[it.packageName]?.category == AppCategory.DISTRACTING }
                        val mins = (distractingMatching.sumOf { it.duration } / 60_000L).toInt()
                        val totalMins = (matching.sumOf { it.duration } / 60_000L).toInt()
                        val hourLabel = when {
                            h == 0 -> "12 AM"
                            h < 12 -> "$h AM"
                            h == 12 -> "12 PM"
                            else -> "${h - 12} PM"
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PulseAccentBlue.copy(alpha = 0.08f))
                                .border(1.dp, PulseAccentBlue.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${dayNames.getOrElse(d) { "" }} $hourLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PulseAccentBlue
                            )
                            Text(
                                text = if (distractingMatching.isNotEmpty()) {
                                    "${distractingMatching.size} distracting (${mins}m)"
                                } else if (matching.isNotEmpty()) {
                                    "${matching.size} general sessions (${totalMins}m)"
                                } else {
                                    "No activity recorded"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseTextPrimary
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

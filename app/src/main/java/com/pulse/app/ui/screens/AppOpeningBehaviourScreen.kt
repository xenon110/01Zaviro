package com.pulse.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppOpeningBehaviourScreen(
    viewModel: MainViewModel,
    onNavigateToAppDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.openingState.collectAsState()
    var selectedHour by remember { mutableStateOf<Int?>(null) }

    val topOpened = state.appStats.firstOrNull()
    val peakWindowApp = remember(state.appStats) {
        state.appStats.filter { it.peakTwoHourCount >= 2 && it.peakTwoHourStart != null }
            .maxByOrNull { it.peakTwoHourCount }
    }
    val shortSessionApps = remember(state.appStats) {
        state.appStats.filter { it.shortSessionCount > 0 }.sortedByDescending { it.shortSessionCount }.take(4)
    }
    val repeatedApps = remember(state.appStats) {
        state.appStats.filter { it.repeatedOpeningsCount > 0 }.sortedByDescending { it.repeatedOpeningsCount }.take(4)
    }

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
                title = "App opening behaviour",
                subtitle = "How often and how rapidly you return to applications."
            )
        }

        if (state.totalOpenings == 0) {
            item {
                EmptyState(
                    title = "No openings recorded today",
                    subtitle = "App opening frequency, intervals, and short-session counts will appear once usage is recorded."
                )
            }
        } else {
            // Observable insight cards (clickable to app details, softly tinted)
            if (topOpened != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(PulseAccentBlue.copy(alpha = 0.08f))
                            .border(1.dp, PulseAccentBlue.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                            .clickable { onNavigateToAppDetail(topOpened.packageName) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconAvatar(
                            packageName = topOpened.packageName,
                            appName = topOpened.appName,
                            tintColor = PulseAccentBlue,
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "You opened ${topOpened.appName} ${topOpened.openings} times today. Your average session lasted ${formatDurationShort(topOpened.averageDurationMillis)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextPrimary
                        )
                    }
                }
            }

            if (peakWindowApp != null && peakWindowApp.peakTwoHourStart != null) {
                item {
                    val startHr = peakWindowApp.peakTwoHourStart
                    val endHr = (startHr + 2) % 24
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(PulseWarningOrange.copy(alpha = 0.09f))
                            .border(1.dp, PulseWarningOrange.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                            .clickable { onNavigateToAppDetail(peakWindowApp.packageName) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconAvatar(
                            packageName = peakWindowApp.packageName,
                            appName = peakWindowApp.appName,
                            tintColor = PulseWarningOrange,
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "You opened ${peakWindowApp.appName} ${peakWindowApp.peakTwoHourCount} times between ${formatHourCompact(startHr)} and ${formatHourCompact(endHr)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextPrimary
                        )
                    }
                }
            }

            // Summary metrics row (tinted mini cards)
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
                        Text("Total openings", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                        Text("${state.totalOpenings}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseAccentBlue)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PulseFocusGreen.copy(alpha = 0.08f))
                            .border(1.dp, PulseFocusGreen.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text("Avg gap", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                        val gapStr = if (state.avgMinutesBetweenOpenings > 0f) "${state.avgMinutesBetweenOpenings.roundToInt()}m" else "—"
                        Text(gapStr, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseFocusGreen)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PulseWarningOrange.copy(alpha = 0.08f))
                            .border(1.dp, PulseWarningOrange.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text("Short (<2m)", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                        val totalShort = state.appStats.sumOf { it.shortSessionCount }
                        Text("$totalShort", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = PulseWarningOrange)
                    }
                }
            }

            // Hourly opening-frequency chart (tappable)
            item {
                val maxHourly = (state.hourlyOpenings.maxOrNull() ?: 1).coerceAtLeast(5)
                PulseCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Hourly opening frequency", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                        selectedHour?.let { h ->
                            Text(
                                text = "${formatHourCompact(h)}: ${state.hourlyOpenings[h]} opens",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PulseAccentBlue
                            )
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
                        val bw = ((size.width - gap * 23) / 24f).coerceAtLeast(2f)
                        for (h in 0 until 24) {
                            val count = state.hourlyOpenings[h]
                            val barH = if (count > 0) size.height * (count.toFloat() / maxHourly).coerceIn(0.08f, 1f) else 4.dp.toPx()
                            val barColor = when {
                                selectedHour == h -> PulseTextPrimary
                                count >= maxHourly * 0.7f && count > 0 -> PulseWarningOrange
                                count > 0 -> PulseAccentBlue
                                else -> PulseSurfaceSubtle
                            }
                            drawRoundRect(
                                color = barColor,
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

            // Daily opening-frequency comparison (7 days)
            item {
                val maxDay = (state.sevenDayDailyOpenings.maxOfOrNull { it.second } ?: 1).coerceAtLeast(10)
                PulseCard {
                    Text(text = "Daily opening comparison", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().height(84.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        state.sevenDayDailyOpenings.forEachIndexed { idx, (dayLbl, count) ->
                            val isToday = idx == state.sevenDayDailyOpenings.lastIndex
                            val frac = (count.toFloat() / maxDay).coerceIn(0.08f, 1f)
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "$count", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PulseTextSecondary, maxLines = 1)
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((48 * frac).dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isToday) PulseAccentBlue else PulseAccentBlue.copy(alpha = 0.35f))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = dayLbl.take(3), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (isToday) PulseTextPrimary else PulseTextSecondary, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Most frequently opened apps
            item {
                PulseCard {
                    Text(text = "Most frequently opened apps", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    state.appStats.take(5).forEachIndexed { idx, app ->
                        val catColor = categoryColor(app.category)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToAppDetail(app.packageName) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconAvatar(app.packageName, app.appName, catColor, size = 34.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(text = app.appName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val gapTxt = if (app.avgMinutesBetweenOpenings > 0f) " · ${app.avgMinutesBetweenOpenings.roundToInt()}m gap" else ""
                                Text(text = "${formatDurationShort(app.averageDurationMillis)} avg$gapTxt", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(text = "${app.openings} opens", style = MaterialTheme.typography.labelLarge, color = PulseAccentBlue, maxLines = 1)
                        }
                        if (idx < state.appStats.take(5).lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                        }
                    }
                }
            }

            // Short sessions & Repeated openings within short intervals
            if (shortSessionApps.isNotEmpty() || repeatedApps.isNotEmpty()) {
                item {
                    PulseCard {
                        Text(text = "Short sessions & rapid re-opens", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        shortSessionApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToAppDetail(app.packageName) }
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PulseTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${app.shortSessionCount} short · ${app.repeatedOpeningsCount} rapid",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseWarningOrange,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // First & Last app opened today
            item {
                PulseCard {
                    Text(text = "Day boundaries", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "First opened", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = state.firstOpenedApp?.first ?: "—",
                                style = MaterialTheme.typography.titleSmall,
                                color = PulseTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.firstOpenedApp?.second?.let { formatClockTime(it) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseAccentBlue
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Last opened", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = state.lastOpenedApp?.first ?: "—",
                                style = MaterialTheme.typography.titleSmall,
                                color = PulseTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.lastOpenedApp?.second?.let { formatClockTime(it) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseAccentBlue
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

private fun formatHourCompact(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

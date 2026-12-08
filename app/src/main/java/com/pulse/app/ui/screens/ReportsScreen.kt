package com.pulse.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

@Composable
fun ReportsScreen(
    viewModel: MainViewModel,
    onNavigateToAppDetail: (String) -> Unit,
    onOpenVisualAnalytics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.reportsState.collectAsState()
    val rewards by viewModel.wellnessRewardsState.collectAsState()
    var periodIdx by remember { mutableIntStateOf(0) } // 0 = Weekly, 1 = Monthly
    val report = if (periodIdx == 0) state.weeklyReport else state.monthlyReport
    val deltaLabel = if (periodIdx == 0) "WoW" else "MoM"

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
                title = "Weekly & Monthly Reports",
                subtitle = "Comprehensive screen time, openings, and period comparisons."
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Weekly | Monthly segmented toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseSurfaceSubtle)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf("Weekly (7D)", "Monthly (30D)").forEachIndexed { idx, lbl ->
                    val isSel = periodIdx == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSel) PulseSurface else Color.Transparent)
                            .clickable { periodIdx = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSel) PulseAccentBlue else PulseTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(PulseAccentBlue)
                    .clickable(onClick = onOpenVisualAnalytics)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Visual Charts & Deep Graphs →",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    color = Color.White
                )
            }
        }

        if (report.totalSessions == 0) {
            item {
                EmptyState(
                    title = "Not enough report history yet",
                    subtitle = "Once zaviro collects sessions for this period, your report card and comparisons will appear here."
                )
            }
        } else {
            // Quick Summary Report Card
            item {
                PulseCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (periodIdx == 0) "Weekly Report Card" else "Monthly Report Card",
                            style = MaterialTheme.typography.titleMedium,
                            color = PulseTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.screenTimeDeltaPct?.let { DeltaBadge("$it% time", it <= 0) }
                            report.openingsDeltaPct?.let { DeltaBadge("$it% opens", it <= 0) }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReportMetric(Modifier.weight(1f), "Total screen time", formatDurationShort(report.totalScreenTimeMillis))
                        ReportMetric(Modifier.weight(1f), "App openings", "${report.totalOpenings}")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReportMetric(Modifier.weight(1f), "Total sessions", "${report.totalSessions}")
                        ReportMetric(Modifier.weight(1f), "Avg session", formatDurationShort(report.avgSessionMillis))
                        ReportMetric(Modifier.weight(1f), "Longest", formatDurationShort(report.longestSessionMillis))
                    }
                }
            }

            // Key Highlights Grid
            item {
                PulseCard {
                    Text(text = "Period highlights", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HighlightBox(
                            modifier = Modifier.weight(1f).let { m ->
                                report.mostOpenedApp?.let { a -> m.clickable { onNavigateToAppDetail(a.packageName) } } ?: m
                            },
                            label = "Most opened app",
                            value = report.mostOpenedApp?.appName ?: "—",
                            sub = report.mostOpenedApp?.let { "${it.sessionCount} opens" } ?: "",
                            accentColor = PulseAccentBlue
                        )
                        HighlightBox(
                            modifier = Modifier.weight(1f).let { m ->
                                report.mostTimeApp?.let { a -> m.clickable { onNavigateToAppDetail(a.packageName) } } ?: m
                            },
                            label = "Most time-consuming",
                            value = report.mostTimeApp?.appName ?: "—",
                            sub = report.mostTimeApp?.let { formatDurationShort(it.totalDurationMillis) } ?: "",
                            accentColor = PulseWarningOrange
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val hourTxt = report.mostActiveHour?.let {
                            when {
                                it == 0 -> "12 AM"
                                it < 12 -> "$it AM"
                                it == 12 -> "12 PM"
                                else -> "${it - 12} PM"
                            }
                        } ?: "—"
                        HighlightBox(modifier = Modifier.weight(1f), label = "Most active hour", value = hourTxt, sub = "Peak window", accentColor = PulseFocusGreen)
                        HighlightBox(modifier = Modifier.weight(1f), label = "Most active day", value = report.mostActiveDayLabel ?: "—", sub = "Highest duration", accentColor = PulseAccentBlue)
                    }
                }
            }

            // Daily Usage Trend
            item {
                val pts = report.dailyUsageTrend
                val maxMins = (pts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(30)
                PulseCard {
                    Text(text = "Daily usage trend", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Canvas(modifier = Modifier.fillMaxWidth().height(96.dp)) {
                        if (pts.size >= 2) {
                            val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
                            val linePath = Path()
                            val fillPath = Path()
                            pts.forEachIndexed { idx, (_, mins) ->
                                val x = idx * stepX
                                val y = size.height - (size.height * (mins.toFloat() / maxMins).coerceIn(0.05f, 1f))
                                if (idx == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, size.height)
                                    fillPath.lineTo(x, y)
                                } else {
                                    linePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                            }
                            fillPath.lineTo((pts.size - 1) * stepX, size.height)
                            fillPath.close()
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(PulseAccentBlue.copy(alpha = 0.22f), Color.Transparent)
                                )
                            )
                            drawPath(linePath, color = PulseAccentBlue, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                            pts.forEachIndexed { idx, (_, mins) ->
                                val x = idx * stepX
                                val y = size.height - (size.height * (mins.toFloat() / maxMins).coerceIn(0.05f, 1f))
                                drawCircle(color = PulseAccentBlue, radius = 3.dp.toPx(), center = Offset(x, y))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val labels = if (pts.size <= 7) pts.map { it.first.take(3) }
                        else listOf(pts.first().first, pts[pts.size / 2].first, pts.last().first)
                        labels.forEach { Text(text = it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PulseTextSecondary, maxLines = 1) }
                    }
                }
            }

            // App-wise usage & opening-frequency comparison
            item {
                val topApps = report.appComparisons.take(6)
                val maxAppMs = (topApps.maxOfOrNull { it.totalDurationMillis } ?: 1L).coerceAtLeast(60_000L)
                PulseCard {
                    Text(text = "App usage & opening comparison", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    topApps.forEachIndexed { idx, app ->
                        val catColor = categoryColor(app.category)
                        val frac = (app.totalDurationMillis.toFloat() / maxAppMs).coerceIn(0.06f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToAppDetail(app.packageName) }
                                .padding(vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIconAvatar(app.packageName, app.appName, catColor, size = 30.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = PulseTextPrimary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatDurationShort(app.totalDurationMillis)} · ${app.sessionCount} opens",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseTextSecondary,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(PulseSurfaceSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(catColor)
                                )
                            }
                        }
                        if (idx < topApps.lastIndex) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }

        item {
            PulseCard {
                Text(text = "Healthy usage guidelines & stars", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Stars earned (30D): ${rewards.totalStarsEarned} · Current streak: ${rewards.currentStreakDays} days · Today: ${rewards.todayPoints} pts",
                    style = MaterialTheme.typography.labelLarge,
                    color = PulseFocusGreen
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "WHO & NIMHANS SHUT Clinic benchmarks: Keep recreational screen time ≤ 2–3h/day, take a 5-min eye/posture break every 30–45m, and avoid distracting screens 30–60m before sleep.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseTextSecondary
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun DeltaBadge(text: String, isGood: Boolean) {
    val c = if (isGood) PulseFocusGreen else PulseWarningOrange
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = c)
    }
}

@Composable
private fun ReportMetric(modifier: Modifier, label: String, value: String) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
    }
}

@Composable
private fun HighlightBox(
    modifier: Modifier,
    label: String,
    value: String,
    sub: String,
    accentColor: Color = PulseAccentBlue
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.06f))
            .border(1.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub.isNotEmpty()) {
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = accentColor)
        }
    }
}

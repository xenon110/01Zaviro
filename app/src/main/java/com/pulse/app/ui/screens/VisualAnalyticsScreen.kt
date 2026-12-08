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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.domain.algorithm.AttentionAnalyzer
import com.pulse.app.domain.algorithm.ContextClassifier
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.RadarProfile
import com.pulse.app.ui.components.AttentionRadarChart
import com.pulse.app.ui.components.DangerHoursHeatmap
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSocialPurple
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun VisualAnalyticsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var periodIdx by remember { mutableIntStateOf(0) } // 0 = 7D, 1 = 30D
    val daysCount = if (periodIdx == 0) 7 else 30

    val zone = ZoneId.systemDefault()
    val todayDay = LocalDate.now(zone).toEpochDay()
    val startDay = todayDay - (daysCount - 1)

    val sessionsFlow = remember(startDay, todayDay) { viewModel.getSessionsBetween(startDay, todayDay) }
    val sessions by sessionsFlow.collectAsState(initial = emptyList())
    val allApps by viewModel.allApps.collectAsState()
    val appMap = remember(allApps) { allApps.associateBy { it.packageName } }
    val todayState by viewModel.todayState.collectAsState()
    val patternsState by viewModel.patternsState.collectAsState()

    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val radarProfile = remember(todayState.metric) {
        val m = todayState.metric
        if (m != null) {
            RadarProfile(m.focusDepth, m.attentionSpan, m.reflexShield, m.switchingTax, m.recoveryAbility)
        } else {
            RadarProfile(50, 50, 50, 50, 50)
        }
    }

    val categorySplit = remember(sessions, appMap) {
        var focus = 0L
        var normal = 0L
        var social = 0L
        var distract = 0L
        for (s in sessions) {
            when (ContextClassifier.effectiveCategory(s, appMap)) {
                AppCategory.FOCUS -> focus += s.duration
                AppCategory.UTILITY -> normal += s.duration
                AppCategory.SOCIAL -> social += s.duration
                AppCategory.DISTRACTING -> distract += s.duration
            }
        }
        val total = (focus + normal + social + distract).coerceAtLeast(1L).toFloat()
        listOf(
            Triple("Productive", PulseFocusGreen, focus / total),
            Triple("Normal", PulseAccentBlue, normal / total),
            Triple("Social", PulseSocialPurple, social / total),
            Triple("Distraction", PulseWarningOrange, distract / total)
        )
    }

    val dailyStudyVsDistract = remember(sessions, appMap, daysCount, todayDay) {
        (daysCount - 1 downTo 0).map { offset ->
            val d = todayDay - offset
            val daySessions = sessions.filter { it.sessionDate == d }
            val studyMin = daySessions
                .filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.FOCUS }
                .sumOf { it.duration / 60_000L }.toInt()
            val distMin = daySessions
                .filter { ContextClassifier.effectiveCategory(it, appMap) == AppCategory.DISTRACTING }
                .sumOf { it.duration / 60_000L }.toInt()
            studyMin to distMin
        }
    }

    val hourlyCurves = remember(sessions, appMap, zone) {
        val focusHrs = FloatArray(24)
        val distHrs = FloatArray(24)
        for (s in sessions) {
            val hr = Instant.ofEpochMilli(s.startTime).atZone(zone).hour
            val mins = s.duration / 60_000f
            when (ContextClassifier.effectiveCategory(s, appMap)) {
                AppCategory.FOCUS -> focusHrs[hr] += mins
                AppCategory.DISTRACTING -> distHrs[hr] += mins
                else -> Unit
            }
        }
        focusHrs to distHrs
    }

    val durationBuckets = remember(sessions) {
        val counts = IntArray(6)
        for (s in sessions) {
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
        listOf("<30s", "30s-2m", "2-5m", "5-15m", "15-30m", ">30m").zip(counts.toList())
    }

    val heatmap = remember(sessions, appMap, zone) {
        AttentionAnalyzer.buildDangerHeatmap(sessions, appMap, zone)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(PulseSurface)
                        .border(1.dp, PulseBorder, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = PulseTextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(12.dp))
                Text(text = "Visual Analytics", style = MaterialTheme.typography.titleLarge, color = PulseTextPrimary)
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseSurfaceSubtle)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf("7D", "30D").forEachIndexed { idx, lbl ->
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
        }

        // 1. 5-Axis Attention Radar Chart
        item {
            PulseCard {
                Text(text = "Attention Radar", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                AttentionRadarChart(profile = radarProfile)
            }
        }

        // 2. Category Split Donut Chart
        item {
            PulseCard {
                Text(text = "Attention Split", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Canvas(modifier = Modifier.size(124.dp)) {
                        val stroke = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Butt)
                        var startAngle = -90f
                        categorySplit.forEach { (_, color, ratio) ->
                            val sweep = (ratio * 360f).coerceAtLeast(if (ratio > 0f) 4f else 0f)
                            if (sweep > 0f) {
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = stroke
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        categorySplit.forEach { (label, color, ratio) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
                                    Text(text = label, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                                }
                                Text(text = "${(ratio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 3. Daily Study vs Distraction Stacked Bars
        item {
            PulseCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Study vs Distraction", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot("Study", PulseFocusGreen)
                        LegendDot("Distract", PulseWarningOrange)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                val maxDay = dailyStudyVsDistract.maxOfOrNull { it.first + it.second }?.coerceAtLeast(30) ?: 30
                Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                    val n = dailyStudyVsDistract.size.coerceAtLeast(1)
                    val gap = 4.dp.toPx()
                    val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(3f)
                    dailyStudyVsDistract.forEachIndexed { idx, (study, dist) ->
                        val x = idx * (barW + gap)
                        val distH = (dist.toFloat() / maxDay) * size.height
                        val studyH = (study.toFloat() / maxDay) * size.height
                        if (distH > 0f) {
                            drawRoundRect(
                                color = PulseWarningOrange,
                                topLeft = Offset(x, size.height - distH),
                                size = Size(barW, distH),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        if (studyH > 0f) {
                            drawRoundRect(
                                color = PulseFocusGreen,
                                topLeft = Offset(x, (size.height - distH - studyH).coerceAtLeast(0f)),
                                size = Size(barW, studyH),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // 4. 24-Hour Dual Curve (Focus vs Distraction)
        item {
            PulseCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "24h Intensity Curve", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot("Focus", PulseAccentBlue)
                        LegendDot("Distract", PulseWarningOrange)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                val (focusHrs, distHrs) = hourlyCurves
                val maxVal = maxOf(focusHrs.maxOrNull() ?: 1f, distHrs.maxOrNull() ?: 1f, 5f)
                Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    fun drawCurve(values: FloatArray, lineColor: Color) {
                        val path = Path()
                        val area = Path()
                        val stepX = size.width / 23f
                        values.forEachIndexed { i, v ->
                            val x = i * stepX
                            val y = size.height - (v / maxVal) * (size.height - 6.dp.toPx())
                            if (i == 0) {
                                path.moveTo(x, y)
                                area.moveTo(x, size.height)
                                area.lineTo(x, y)
                            } else {
                                path.lineTo(x, y)
                                area.lineTo(x, y)
                            }
                        }
                        area.lineTo(size.width, size.height)
                        area.close()
                        drawPath(area, brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)))
                        drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    drawCurve(distHrs, PulseWarningOrange)
                    drawCurve(focusHrs, PulseAccentBlue)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("12A", "6A", "12P", "6P", "11P").forEach {
                        Text(text = it, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                    }
                }
            }
        }

        // 5. Session Duration Distribution Bars
        item {
            PulseCard {
                Text(text = "Session Length Distribution", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                val maxBucket = durationBuckets.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                Row(
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    durationBuckets.forEachIndexed { idx, (label, count) ->
                        val frac = count.toFloat() / maxBucket
                        val barColor = if (idx <= 1) PulseWarningOrange else if (idx >= 4) PulseFocusGreen else PulseAccentBlue
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(text = "$count", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height((frac * 64f).coerceAtLeast(4f).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = PulseTextSecondary)
                        }
                    }
                }
            }
        }

        // 6. 7x24 Weekly Heatmap
        item {
            PulseCard {
                Text(text = "Weekly Activity Heatmap", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                DangerHoursHeatmap(
                    matrix = heatmap,
                    selectedCell = selectedCell,
                    onCellClick = { d, h -> selectedCell = if (selectedCell == (d to h)) null else (d to h) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
    }
}

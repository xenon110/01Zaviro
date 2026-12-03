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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.ui.components.AppIconAvatar
import com.pulse.app.ui.components.EmptyState
import com.pulse.app.ui.components.categoryColor
import com.pulse.app.ui.components.PulseTopBar
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseTextTertiary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun AppsScreen(
    viewModel: MainViewModel,
    onNavigateToAppDetail: (String) -> Unit,
    onBack: () -> Unit = {},
    onManageApps: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
    val weekFlow = remember { viewModel.getSessionsBetween(today - 6, today) }
    val weekSessions by weekFlow.collectAsState(initial = emptyList())
    val stats by viewModel.appStatsToday.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<AppCategory?>(null) }

    val filtered = remember(stats, query, selectedCat) {
        stats.filter {
            (query.isBlank() || it.appName.contains(query, ignoreCase = true)) &&
                (selectedCat == null || it.category == selectedCat)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PulseSurface)
                        .border(1.dp, PulseBorder, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = PulseTextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = "Your applications", style = MaterialTheme.typography.titleLarge, color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = "Understand where your attention goes.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseAccentBlue.copy(alpha = 0.12f))
                    .clickable(onClick = onManageApps)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add or manage apps", tint = PulseAccentBlue, modifier = Modifier.size(16.dp))
                Text(text = "Add / Manage", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = PulseAccentBlue)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // Category Filter Pills: All | Productive | Normal | Social | Distraction
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val cats = listOf(
                null to "All",
                AppCategory.FOCUS to "Productive",
                AppCategory.UTILITY to "Normal",
                AppCategory.SOCIAL to "Social",
                AppCategory.DISTRACTING to "Distraction"
            )
            cats.forEach { (cat, lbl) ->
                val isSel = selectedCat == cat
                val activeColor = cat?.let { categoryColor(it) } ?: PulseAccentBlue
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSel) activeColor else PulseSurface)
                        .border(1.dp, if (isSel) activeColor else PulseBorder, RoundedCornerShape(20.dp))
                        .clickable { selectedCat = cat }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (isSel) Color.White else PulseTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PulseSurface)
                .border(1.dp, PulseBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = PulseTextTertiary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search applications...", style = MaterialTheme.typography.bodyMedium, color = PulseTextTertiary)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = PulseTextPrimary),
                    cursorBrush = SolidColor(PulseAccentBlue),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.Clear, contentDescription = "Clear", tint = PulseTextTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyState(
                title = "No usage recorded today",
                subtitle = "Used applications will appear here with duration, sessions, and 7-day sparklines."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PulseSurface)
                    .border(1.dp, PulseBorder, RoundedCornerShape(16.dp))
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val color = categoryColor(app.category)
                    val totalMins = (app.totalDurationMillis / 60_000L).toInt()
                    val formattedDur = if (totalMins >= 60) "${totalMins / 60}h ${totalMins % 60}m" else "${totalMins}m"

                    val sparklinePts = remember(weekSessions, app.packageName) {
                        (6 downTo 0).map { offset ->
                            val d = today - offset
                            weekSessions.filter { it.packageName == app.packageName && it.sessionDate == d }
                                .sumOf { it.duration / 60_000L }.toFloat()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToAppDetail(app.packageName) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIconAvatar(packageName = app.packageName, appName = app.appName, tintColor = color, size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = app.appName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(text = "${app.category.label} · $formattedDur", style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1)
                                Text(text = "${app.sessionCount} sessions", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary, maxLines = 1)
                            }
                        }

                        // 7-day Sparkline
                        val maxSpark = (sparklinePts.maxOrNull() ?: 1f).coerceAtLeast(10f)
                        Canvas(modifier = Modifier.width(56.dp).height(24.dp)) {
                            val stepX = size.width / 6f
                            val p = Path()
                            sparklinePts.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val y = size.height - (size.height * (v / maxSpark).coerceIn(0.05f, 1f))
                                if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                            }
                            drawPath(p, color = color, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(PulseBorder))
                }
            }
        }
    }
}

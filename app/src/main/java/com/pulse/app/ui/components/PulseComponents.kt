package com.pulse.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.data.local.entity.UsageSessionEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.domain.model.ConfidenceLevel
import com.pulse.app.domain.model.RadarProfile
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseAccentSoft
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
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun categoryColor(category: AppCategory): Color = when (category) {
    AppCategory.FOCUS -> PulseFocusGreen
    AppCategory.UTILITY -> Color(0xFF0F766E)
    AppCategory.SOCIAL -> PulseSocialPurple
    AppCategory.DISTRACTING -> PulseWarningOrange
}

fun formatDurationShort(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 && secs > 0 && mins < 10 -> "${mins}m ${secs}s"
        mins > 0 -> "${mins}m"
        secs > 0 -> "${secs}s"
        else -> "0m"
    }
}

fun formatClockTime(millis: Long): String {
    val fmt = java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(fmt)
}

@Composable
fun AppIconAvatar(
    packageName: String,
    appName: String,
    tintColor: Color,
    size: Dp = 38.dp
) {
    val context = LocalContext.current
    val bitmap: ImageBitmap? = remember(packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            when (drawable) {
                is BitmapDrawable -> drawable.bitmap?.asImageBitmap()
                else -> {
                    val w = drawable.intrinsicWidth.coerceIn(48, 128)
                    val h = drawable.intrinsicHeight.coerceIn(48, 128)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }
            }
        } catch (_: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = appName,
            modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = Modifier.size(size).clip(CircleShape).background(tintColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = appName.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = tintColor)
        }
    }
}

@Composable
fun ZaviroBrandLogo(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFB04424),
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(width = size * 1.45f, height = size)) {
        val h = this.size.height
        val strokeW = (h * 0.14f).coerceAtLeast(2.dp.toPx())
        val radius = (h * 0.36f)
        val cx = radius + strokeW * 0.6f
        val cy = h / 2f
        drawCircle(
            color = color,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokeW)
        )
        val barX = cx + radius + strokeW * 1.5f
        drawLine(
            color = color,
            start = Offset(barX, h * 0.12f),
            end = Offset(barX, h * 0.88f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun PulseWaveformLogo(
    modifier: Modifier = Modifier,
    color: Color = PulseAccentBlue,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(0f, h * 0.55f)
            lineTo(w * 0.22f, h * 0.55f)
            lineTo(w * 0.36f, h * 0.20f)
            lineTo(w * 0.52f, h * 0.82f)
            lineTo(w * 0.68f, h * 0.32f)
            lineTo(w * 0.78f, h * 0.55f)
            lineTo(w, h * 0.55f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun PulseCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(PulseSurface)
            .border(1.dp, PulseBorder, RoundedCornerShape(18.dp))
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
fun PulsePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PulseAccentBlue,
            contentColor = Color.White,
            disabledContainerColor = PulseBorder,
            disabledContentColor = PulseTextSecondary
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
fun PulseTopBar(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = PulseTextSecondary)
        }
        trailing?.invoke()
    }
}

@Composable
fun AttentionScoreCard(
    score: Int,
    focusDepth: Int,
    reflexShield: Int,
    confidence: ConfidenceLevel,
    onInfoClick: () -> Unit,
    onExploreClick: () -> Unit = {}
) {
    val isInsufficient = confidence == ConfidenceLevel.INSUFFICIENT
    val outerAnim by animateFloatAsState(
        targetValue = if (isInsufficient) 0.12f else (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 250),
        label = "outer_ring"
    )
    val midAnim by animateFloatAsState(
        targetValue = if (isInsufficient) 0.12f else (focusDepth.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 250),
        label = "mid_ring"
    )
    val innerAnim by animateFloatAsState(
        targetValue = if (isInsufficient) 0.12f else (reflexShield.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 250),
        label = "inner_ring"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PulseSurface)
            .border(1.dp, PulseBorder, RoundedCornerShape(22.dp))
            .padding(vertical = 22.dp, horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Concentric 3-Ring Gauge
        Box(modifier = Modifier.size(204.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(196.dp)) {
                val stroke = 10.dp.toPx()
                val gap = 14.dp.toPx()

                // Outer Ring: Attention Score (#5B65E8)
                drawArc(
                    color = PulseSurfaceSubtle,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = PulseAccentBlue,
                    startAngle = -90f,
                    sweepAngle = 360f * outerAnim,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Middle Ring: Focus Depth (#A7A9F5)
                drawArc(
                    color = PulseSurfaceSubtle,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(gap, gap),
                    size = Size(size.width - gap * 2, size.height - gap * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = PulseAccentSoft,
                    startAngle = -90f,
                    sweepAngle = 360f * midAnim,
                    useCenter = false,
                    topLeft = Offset(gap, gap),
                    size = Size(size.width - gap * 2, size.height - gap * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Inner Ring: Reflex Control (#E8A34A)
                val gap2 = gap * 2
                drawArc(
                    color = PulseSurfaceSubtle,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(gap2, gap2),
                    size = Size(size.width - gap2 * 2, size.height - gap2 * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = PulseWarningOrange,
                    startAngle = -90f,
                    sweepAngle = 360f * innerAnim,
                    useCenter = false,
                    topLeft = Offset(gap2, gap2),
                    size = Size(size.width - gap2 * 2, size.height - gap2 * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isInsufficient) "—" else "$score",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 46.sp, fontWeight = FontWeight.Bold),
                    color = PulseTextPrimary
                )
                if (isInsufficient) {
                    Text(
                        text = "Calibrating",
                        style = MaterialTheme.typography.labelSmall,
                        color = PulseTextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Clean 3-Dot Ring Legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RingLegendItem(PulseAccentBlue, "Score")
            RingLegendItem(PulseAccentSoft, "Focus")
            RingLegendItem(PulseWarningOrange, "Control")
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Clean Pill CTA
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(PulseBackground)
                .border(1.dp, PulseBorder, RoundedCornerShape(24.dp))
                .clickable(onClick = onExploreClick)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Explore patterns",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                color = PulseTextPrimary
            )
            PulseWaveformLogo(size = 16.dp, color = PulseAccentBlue)
        }
    }
}

@Composable
private fun RingLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .border(2.2.dp, color, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = PulseTextSecondary)
    }
}

@Composable
fun AttentionRadarChart(
    profile: RadarProfile,
    onMetricClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    chartSize: Dp = 228.dp
) {
    val labels = listOf("Focus Depth", "Attention Span", "Reflex Shield", "Switching Tax", "Recovery")
    val scores = listOf(
        profile.focusDepth.coerceIn(10, 100) / 100f,
        profile.attentionSpan.coerceIn(10, 100) / 100f,
        profile.reflexShield.coerceIn(10, 100) / 100f,
        profile.switchingTax.coerceIn(10, 100) / 100f,
        profile.recoveryAbility.coerceIn(10, 100) / 100f
    )

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(chartSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(chartSize)) {
                val center = Offset(size.width / 2f, (size.height / 2f) + 6.dp.toPx())
                val maxRadius = (size.minDimension / 2f) - 42.dp.toPx()
                val numAxes = 5
                val angleStep = (2 * Math.PI / numAxes).toFloat()
                val startAngle = (-Math.PI / 2).toFloat()

                listOf(0.25f, 0.50f, 0.75f, 1.0f).forEach { frac ->
                    val p = Path()
                    for (i in 0 until numAxes) {
                        val a = startAngle + i * angleStep
                        val r = maxRadius * frac
                        val x = center.x + r * cos(a)
                        val y = center.y + r * sin(a)
                        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    p.close()
                    drawPath(p, color = PulseBorder, style = Stroke(width = 1.dp.toPx()))
                }

                for (i in 0 until numAxes) {
                    val a = startAngle + i * angleStep
                    drawLine(
                        color = PulseBorder,
                        start = center,
                        end = Offset(center.x + maxRadius * cos(a), center.y + maxRadius * sin(a)),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val dataPath = Path()
                val pts = mutableListOf<Offset>()
                for (i in 0 until numAxes) {
                    val a = startAngle + i * angleStep
                    val r = maxRadius * scores[i]
                    val pt = Offset(center.x + r * cos(a), center.y + r * sin(a))
                    pts.add(pt)
                    if (i == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
                }
                dataPath.close()
                drawPath(dataPath, color = PulseAccentSoft.copy(alpha = 0.28f), style = Fill)
                drawPath(dataPath, color = PulseAccentBlue, style = Stroke(width = 2.dp.toPx()))

                pts.forEach { pt ->
                    drawCircle(color = PulseAccentBlue, radius = 4.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = pt)
                }

                val paint = Paint().apply {
                    color = android.graphics.Color.rgb(129, 136, 148)
                    textSize = 9.dp.toPx()
                    textAlign = Paint.Align.CENTER
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                }

                for (i in 0 until numAxes) {
                    val a = startAngle + i * angleStep
                    val (lx, ly) = when (i) {
                        0 -> center.x to (center.y - maxRadius - 12.dp.toPx())
                        1 -> (center.x + (maxRadius + 20.dp.toPx()) * cos(a) + 6.dp.toPx()) to (center.y + (maxRadius + 20.dp.toPx()) * sin(a))
                        2 -> (center.x + (maxRadius + 18.dp.toPx()) * cos(a)) to (center.y + (maxRadius + 18.dp.toPx()) * sin(a) + 12.dp.toPx())
                        3 -> (center.x + (maxRadius + 18.dp.toPx()) * cos(a)) to (center.y + (maxRadius + 18.dp.toPx()) * sin(a) + 12.dp.toPx())
                        else -> (center.x + (maxRadius + 20.dp.toPx()) * cos(a) - 6.dp.toPx()) to (center.y + (maxRadius + 20.dp.toPx()) * sin(a))
                    }
                    drawContext.canvas.nativeCanvas.drawText(labels[i].uppercase(), lx, ly, paint)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        // Tappable Metric Pills so user can tap any dimension for full explanation bottom sheet
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val rawVals = listOf(profile.focusDepth, profile.attentionSpan, profile.reflexShield, profile.switchingTax, profile.recoveryAbility)
            val shortNames = listOf("Depth", "Span", "Shield", "Switch", "Recover")
            shortNames.forEachIndexed { idx, name ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PulseBackground)
                        .border(1.dp, PulseBorder, RoundedCornerShape(10.dp))
                        .clickable { onMetricClick(idx) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "${rawVals[idx]}", style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), color = PulseAccentBlue)
                    Text(text = name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = PulseTextSecondary)
                }
            }
        }
    }
}

@Composable
fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color = PulseTextPrimary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PulseSurface)
            .border(1.dp, PulseBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = PulseTextPrimary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = PulseTextSecondary, maxLines = 1)
    }
}

@Composable
fun BehaviourInsightCard(
    heading: String,
    insight: String,
    sequenceText: String?,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    PulseCard {
        Text(text = heading, style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = insight, style = MaterialTheme.typography.bodyMedium, color = PulseTextSecondary)
        if (!sequenceText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PulseBackground)
                    .border(1.dp, PulseBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(text = sequenceText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = PulseAccentBlue)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = PulseAccentBlue,
            modifier = Modifier.clickable(onClick = onActionClick)
        )
    }
}

/**
 * 3-Colour Hourly Activity Timeline (Focus, Utility, Distracting).
 */
@Composable
fun ActivityTimeline(
    sessions: List<UsageSessionEntity>,
    appMap: Map<String, AppEntity>,
    modifier: Modifier = Modifier
) {
    val zone = ZoneId.systemDefault()
    val focusHr = IntArray(24)
    val utilHr = IntArray(24)
    val distHr = IntArray(24)

    for (s in sessions) {
        val hr = Instant.ofEpochMilli(s.startTime).atZone(zone).hour
        val mins = (s.duration / 60_000L).toInt().coerceAtLeast(1)
        when (appMap[s.packageName]?.category ?: AppCategory.UTILITY) {
            AppCategory.FOCUS -> focusHr[hr] += mins
            AppCategory.UTILITY, AppCategory.SOCIAL -> utilHr[hr] += mins
            AppCategory.DISTRACTING -> distHr[hr] += mins
        }
    }

    var selectedHour by remember { mutableIntStateOf(-1) }
    val totals = IntArray(24) { focusHr[it] + utilHr[it] + distHr[it] }
    val maxTotal = (totals.maxOrNull() ?: 1).coerceAtLeast(15)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .pointerInput(sessions) {
                    detectTapGestures { offset ->
                        val bw = size.width / 24f
                        val tapped = (offset.x / bw).toInt().coerceIn(0, 23)
                        selectedHour = if (selectedHour == tapped) -1 else tapped
                    }
                }
        ) {
            val sp = 3.dp.toPx()
            val bw = ((size.width - sp * 23) / 24f).coerceAtLeast(2f)
            for (h in 0 until 24) {
                val x = h * (bw + sp)
                val tot = totals[h]
                if (tot == 0) {
                    drawRoundRect(PulseSurfaceSubtle, Offset(x, size.height - 4.dp.toPx()), Size(bw, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                    continue
                }
                val totalH = size.height * (tot.toFloat() / maxTotal).coerceIn(0.08f, 1f)
                var curBottom = size.height

                val segments = listOf(
                    focusHr[h] to PulseFocusGreen,
                    utilHr[h] to PulseAccentBlue,
                    distHr[h] to PulseWarningOrange
                )
                for ((m, col) in segments) {
                    if (m > 0) {
                        val segH = totalH * (m.toFloat() / tot)
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(x, curBottom - segH),
                            size = Size(bw, segH),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                        curBottom -= segH
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12 AM", "6 AM", "12 PM", "6 PM", "11 PM").forEach { lbl ->
                Text(text = lbl, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(PulseFocusGreen, "Focus")
            LegendDot(PulseAccentBlue, "Utility")
            LegendDot(PulseWarningOrange, "Distracting")
        }

        if (selectedHour in 0..23) {
            Spacer(modifier = Modifier.height(10.dp))
            val hrSessions = sessions.filter { Instant.ofEpochMilli(it.startTime).atZone(zone).hour == selectedHour }
            val byApp = hrSessions.groupBy { it.packageName }
                .mapValues { (_, list) -> (list.sumOf { it.duration } / 60_000L).toInt().coerceAtLeast(1) }
                .entries.sortedByDescending { it.value }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseBackground)
                    .border(1.dp, PulseBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:00 – %02d:00 • %dm", selectedHour, (selectedHour + 1) % 24, totals[selectedHour]),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    color = PulseTextPrimary
                )
                if (byApp.isEmpty()) {
                    Text(text = "No usage observed in this hour.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                    byApp.take(4).forEach { (pkg, m) ->
                        val name = appMap[pkg]?.appName ?: pkg.substringAfterLast('.')
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = name, style = MaterialTheme.typography.bodySmall, color = PulseTextPrimary)
                            Text(text = "${m}m", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = PulseAccentBlue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
    }
}

@Composable
fun DangerHoursHeatmap(
    matrix: Array<FloatArray>,
    onCellClick: (dayIdx: Int, hour: Int) -> Unit,
    selectedCell: Pair<Int, Int>? = null
) {
    val dayShort = listOf("S", "M", "T", "W", "T", "F", "S")
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.width(16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                dayShort.forEach { d ->
                    Text(text = d, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = PulseTextSecondary, modifier = Modifier.height(15.dp))
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(126.dp)
                    .pointerInput(selectedCell) {
                        detectTapGestures { offset ->
                            val sp = 2.dp.toPx()
                            val cw = (size.width - sp * 23) / 24f
                            val ch = (size.height - sp * 6) / 7f
                            val h = (offset.x / (cw + sp)).toInt().coerceIn(0, 23)
                            val d = (offset.y / (ch + sp)).toInt().coerceIn(0, 6)
                            onCellClick(d, h)
                        }
                    }
            ) {
                val sp = 2.dp.toPx()
                val cw = (size.width - sp * 23) / 24f
                val ch = (size.height - sp * 6) / 7f
                val corner = CornerRadius(3.dp.toPx())
                for (d in 0 until 7) {
                    val y = d * (ch + sp)
                    for (h in 0 until 24) {
                        val x = h * (cw + sp)
                        val v = matrix.getOrNull(d)?.getOrNull(h) ?: 0f
                        val c = when {
                            v <= 0.01f -> PulseSurfaceSubtle
                            v < 0.35f -> PulseWarningOrange.copy(alpha = 0.42f)
                            v < 0.70f -> PulseWarningOrange.copy(alpha = 0.82f)
                            else -> PulseDistractRed.copy(alpha = 0.90f)
                        }
                        drawRoundRect(c, Offset(x, y), Size(cw, ch), corner)
                        if (selectedCell == (d to h)) {
                            drawRoundRect(PulseAccentBlue, Offset(x, y), Size(cw, ch), corner, style = Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(start = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12A", "6A", "12P", "6P", "11P").forEach {
                Text(text = it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PulseTextSecondary, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Low activity", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(PulseSurfaceSubtle))
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(PulseWarningOrange.copy(alpha = 0.35f)))
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(PulseWarningOrange.copy(alpha = 0.78f)))
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(PulseDistractRed.copy(alpha = 0.88f)))
            Text(text = "High activity", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
        }
    }
}

@Composable
fun TriggerBreakdownChart(
    items: List<Triple<String, Int, Int>> // Label, Count, Percent
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (label, count, pct) ->
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = PulseTextPrimary)
                    Text(text = "$count ($pct%)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = PulseTextSecondary)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(PulseSurfaceSubtle)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((pct / 100f).coerceIn(0.03f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(PulseAccentBlue)
                    )
                }
            }
        }
    }
}

@Composable
fun WhatIfSlider(
    appName: String,
    percent: Float,
    onPercentChange: (Float) -> Unit,
    dailySavedMins: Int,
    monthlySavedHours: Float,
    annualSavedHours: Float,
    equivFocusSessions: Int
) {
    PulseCard {
        Text(text = "What could you reclaim?", style = MaterialTheme.typography.titleMedium, color = PulseTextPrimary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = "Explore how small changes affect your time.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = "What if you reduced $appName by ${percent.roundToInt()}%?", style = MaterialTheme.typography.titleSmall, color = PulseAccentBlue)
        Slider(
            value = percent,
            onValueChange = onPercentChange,
            valueRange = 0f..80f,
            colors = SliderDefaults.colors(thumbColor = PulseAccentBlue, activeTrackColor = PulseAccentBlue, inactiveTrackColor = PulseSurfaceSubtle)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectionTile(Modifier.weight(1f), "${dailySavedMins}m", "Daily saved", PulseFocusGreen)
            ProjectionTile(Modifier.weight(1f), String.format(Locale.US, "%.1fh", monthlySavedHours), "Monthly", PulseAccentBlue)
            ProjectionTile(Modifier.weight(1f), String.format(Locale.US, "%.0fh", annualSavedHours), "Annual", PulseAccentBlue)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Projection based on historical usage: ~${equivFocusSessions} uninterrupted 25m focus sessions/month.",
            style = MaterialTheme.typography.bodySmall,
            color = PulseTextSecondary
        )
    }
}

@Composable
private fun ProjectionTile(modifier: Modifier, value: String, label: String, color: Color) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PulseBackground)
            .border(1.dp, PulseBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Text(text = value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
    }
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    PulseCard {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
    }
}

@Composable
fun LoadingState(message: String = "Loading...") {
    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = PulseAccentBlue, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
    }
}

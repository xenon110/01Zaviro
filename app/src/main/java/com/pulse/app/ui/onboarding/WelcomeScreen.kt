package com.pulse.app.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.PulsePrimaryButton
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ZaviroTerracotta = Color(0xFFB04424)
private val ZaviroCream = Color(0xFFFAF6EE)

@Composable
fun WelcomeScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Skip action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "zaviro",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                color = ZaviroTerracotta
            )
            if (pagerState.currentPage < 2) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = PulseTextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(2) }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // 3 Animated Intro Pages
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> IntroBrandPage()
                1 -> IntroAnalyticsPage()
                else -> IntroPrivacyPage()
            }
        }

        // Bottom dots + Next / Get started button
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { idx ->
                    val active = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (active) 24.dp else 8.dp,
                        animationSpec = tween(250),
                        label = "dotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (active) ZaviroTerracotta else PulseBorder)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            PulsePrimaryButton(
                text = if (pagerState.currentPage < 2) "Next" else "Get started",
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onContinue()
                    }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Private by design. Your data stays on your device.",
                style = MaterialTheme.typography.bodySmall,
                color = PulseTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun IntroBrandPage() {
    val logoScale = remember { Animatable(0.75f) }
    val logoAlpha = remember { Animatable(0f) }
    var showCopy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        delay(220)
        showCopy = true
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Plain O | zaviro brand mark in terracotta (no card box)
        Row(
            modifier = Modifier
                .scale(logoScale.value)
                .alpha(logoAlpha.value)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(44.dp)) {
                drawCircle(
                    color = ZaviroTerracotta,
                    radius = size.minDimension * 0.42f,
                    style = Stroke(width = 4.8.dp.toPx())
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ZaviroTerracotta)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "zaviro",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = ZaviroTerracotta,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        AnimatedVisibility(
            visible = showCopy,
            enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 3 }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Know your attention.",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = PulseTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Discover the habits behind your screen time and understand where your focus truly goes.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = PulseTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun IntroAnalyticsPage() {
    val infinite = rememberInfiniteTransition(label = "bars")
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "barPulse"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PulseCard {
            Text(
                text = "REAL-TIME TRACKING",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = PulseAccentBlue
            )
            Spacer(modifier = Modifier.height(14.dp))
            val heights = listOf(0.45f, 0.85f, 0.60f, 0.95f * pulse, 0.50f, 0.75f * pulse, 0.40f)
            val colors = listOf(
                PulseAccentBlue, PulseFocusGreen, PulseAccentBlue,
                PulseWarningOrange, PulseAccentBlue, PulseFocusGreen, PulseWarningOrange
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                val gap = 10.dp.toPx()
                val bw = (size.width - gap * (heights.size - 1)) / heights.size
                heights.forEachIndexed { idx, frac ->
                    val bh = size.height * frac.coerceIn(0.2f, 1f)
                    drawRoundRect(
                        color = colors[idx],
                        topLeft = Offset(idx * (bw + gap), size.height - bh),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("App openings", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                Text("Session length", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
                Text("App switches", style = MaterialTheme.typography.labelSmall, color = PulseTextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "Every opening & session.",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = PulseTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Track how often you open apps, how long you stay, and what interrupts your deep focus.",
            style = MaterialTheme.typography.bodyLarge,
            color = PulseTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun IntroPrivacyPage() {
    val infinite = rememberInfiniteTransition(label = "shield")
    val scale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shieldScale"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(PulseFocusGreen.copy(alpha = 0.12f))
                .border(1.5.dp, PulseFocusGreen.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = PulseFocusGreen, modifier = Modifier.size(38.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Your attention. Your data.",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = PulseTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))

        PulseCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                IntroPrivacyRow(Icons.Outlined.PhoneAndroid, "Processed locally on your phone")
                IntroPrivacyRow(Icons.Outlined.Lock, "No account or login required")
                IntroPrivacyRow(Icons.Outlined.VisibilityOff, "Zero cloud uploads, zero ads")
            }
        }
    }
}

@Composable
private fun IntroPrivacyRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PulseFocusGreen.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = PulseFocusGreen, modifier = Modifier.size(18.dp))
        }
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = PulseTextPrimary)
    }
}

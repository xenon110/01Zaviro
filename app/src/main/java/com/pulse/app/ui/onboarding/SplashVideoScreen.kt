package com.pulse.app.ui.onboarding

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashTerracotta = Color(0xFFB04424)

@Composable
fun SplashVideoScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rawResId = remember(context) {
        context.resources.getIdentifier("zaviro_splash", "raw", context.packageName)
    }
    var finished by remember { mutableStateOf(false) }

    fun completeOnce() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    if (rawResId != 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse("android.resource://${ctx.packageName}/$rawResId"))
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                        setOnCompletionListener {
                            completeOnce()
                        }
                        setOnErrorListener { _, _, _ ->
                            completeOnce()
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Text(
                text = "Skip",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { completeOnce() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    } else {
        // Fallback smooth terracotta O | zaviro animation when res/raw/zaviro_splash.mp4 is not added yet
        val alpha = remember { Animatable(0f) }
        val scale = remember { Animatable(0.85f) }

        LaunchedEffect(Unit) {
            launch { alpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
            launch { scale.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
            delay(1300)
            completeOnce()
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(PulseBackground),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Canvas(modifier = Modifier.size(46.dp)) {
                    drawCircle(
                        color = SplashTerracotta,
                        radius = size.minDimension * 0.42f,
                        style = Stroke(width = 4.8.dp.toPx())
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(50.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(SplashTerracotta)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "zaviro",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = SplashTerracotta,
                    letterSpacing = 0.5.sp
                )
            }

            Text(
                text = "Know your attention.",
                style = MaterialTheme.typography.bodySmall,
                color = PulseTextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
                    .alpha(alpha.value)
            )
        }
    }
}

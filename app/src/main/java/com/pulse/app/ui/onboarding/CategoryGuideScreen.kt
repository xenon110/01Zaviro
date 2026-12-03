package com.pulse.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.ui.components.PulsePrimaryButton
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSocialPurple
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseWarningOrange

@Composable
fun CategoryGuideScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "APP GROUPS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = PulseAccentBlue
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Group your apps in 4 easy ways.",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = PulseTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "zaviro uses these 4 simple groups to calculate your Attention Score, Focus Points, and healthy limit alerts.",
                style = MaterialTheme.typography.bodyMedium,
                color = PulseTextSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryGuideCard(
                    title = "Productive",
                    examples = "Study, Docs, Notes, Coding, Classroom",
                    description = "Builds your Attention Score and earns Focus Points & Stars.",
                    color = PulseFocusGreen
                )
                CategoryGuideCard(
                    title = "Normal",
                    examples = "Phone, Settings, Maps, Camera, Banking",
                    description = "Everyday utility tools with neutral impact on your score.",
                    color = PulseAccentBlue
                )
                CategoryGuideCard(
                    title = "Social",
                    examples = "WhatsApp, Messages, Telegram, Gmail",
                    description = "Tracked for frequent openings and quick check-in habits.",
                    color = PulseSocialPurple
                )
                CategoryGuideCard(
                    title = "Distraction",
                    examples = "Instagram, YouTube, Reels, Games",
                    description = "Counts toward your 2h healthy limit and smart break alerts.",
                    color = PulseWarningOrange
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        PulsePrimaryButton(
            text = "Choose my apps →",
            onClick = onContinue
        )
    }
}

@Composable
private fun CategoryGuideCard(
    title: String,
    examples: String,
    description: String,
    color: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PulseSurface)
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PulseTextPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(text = examples, style = MaterialTheme.typography.labelSmall, color = color)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
    }
}

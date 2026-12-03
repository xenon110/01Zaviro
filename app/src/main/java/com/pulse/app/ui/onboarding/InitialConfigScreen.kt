package com.pulse.app.ui.onboarding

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.ui.components.PulseCard
import com.pulse.app.ui.components.PulsePrimaryButton
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary

@Composable
fun InitialConfigScreen(
    onComplete: (workStart: Int, workEnd: Int, dailyInsights: Boolean, warnings: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val schedules = listOf(
        Triple("Standard Day", 9, 18),
        Triple("Early Morning", 7, 15),
        Triple("Afternoon – Evening", 13, 21),
        Triple("Late Study", 19, 23)
    )
    var selectedIdx by remember { mutableIntStateOf(0) }
    var dailyInsights by remember { mutableStateOf(true) }
    var warnings by remember { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PulseBackground)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(text = "CONFIGURATION", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = PulseAccentBlue)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Your Work & Focus Hours", style = MaterialTheme.typography.displaySmall, color = PulseTextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = "Used to contextualise distractions during study or work hours. Editable anytime in Settings.", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
            Spacer(modifier = Modifier.height(20.dp))

            PulseCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "Typical Study / Work Schedule", style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary)
                    schedules.forEachIndexed { idx, (label, start, end) ->
                        val isSel = selectedIdx == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) PulseAccentBlue.copy(alpha = 0.08f) else PulseBackground)
                                .border(1.dp, if (isSel) PulseAccentBlue else PulseBorder, RoundedCornerShape(12.dp))
                                .clickable { selectedIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal), color = if (isSel) PulseAccentBlue else PulseTextPrimary)
                            Text(text = "%02d:00 – %02d:00".format(start, end), style = MaterialTheme.typography.labelSmall, color = if (isSel) PulseAccentBlue else PulseTextSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PulseCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToggleRow("Daily Insights", "Show daily behavioural observations.", dailyInsights) { dailyInsights = it }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                    ToggleRow("Distraction Warnings", "Notify when approaching daily app limits.", warnings) { warnings = it }
                }
            }
        }

        val chosen = schedules[selectedIdx]
        PulsePrimaryButton(
            text = "Finish Setup",
            onClick = { onComplete(chosen.second, chosen.third, dailyInsights, warnings) }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = PulseTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PulseAccentBlue)
        )
    }
}

package com.pulse.app.ui.onboarding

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.app.data.local.entity.AppEntity
import com.pulse.app.domain.model.AppCategory
import com.pulse.app.ui.components.AppIconAvatar
import com.pulse.app.ui.components.PulsePrimaryButton
import com.pulse.app.ui.components.categoryColor
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBackground
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseFocusGreen
import com.pulse.app.ui.theme.PulseSocialPurple
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseSurfaceSubtle
import com.pulse.app.ui.theme.PulseTextPrimary
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.theme.PulseTextTertiary
import com.pulse.app.ui.theme.PulseWarningOrange
import com.pulse.app.ui.viewmodel.MainViewModel

private enum class CategoryFilter(val label: String, val category: AppCategory?) {
    ALL("All", null),
    PRODUCTIVE("Productive", AppCategory.FOCUS),
    NORMAL("Normal", AppCategory.UTILITY),
    SOCIAL("Social", AppCategory.SOCIAL),
    DISTRACTION("Distraction", AppCategory.DISTRACTING)
}

@Composable
fun AppCategorizationScreen(
    viewModel: MainViewModel,
    onComplete: () -> Unit,
    isFromSettings: Boolean = false,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val appsList = remember { mutableStateListOf<AppEntity>() }
    val selectedPackages = remember { mutableStateListOf<String>() }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CategoryFilter.ALL) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val loaded = viewModel.loadLaunchableApps()
        appsList.clear()
        appsList.addAll(loaded)
        isLoading = false
    }

    val filtered = remember(searchQuery, activeFilter, appsList.toList()) {
        appsList.filter { app ->
            val matchQuery = searchQuery.isBlank() || app.appName.contains(searchQuery, ignoreCase = true)
            val matchCat = activeFilter.category == null || app.category == activeFilter.category
            matchQuery && matchCat
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        if (isFromSettings) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = "App Groups", style = MaterialTheme.typography.titleLarge, color = PulseTextPrimary)
                    Text(text = "Productive, Normal, Social, or Distraction", style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary)
                }
            }
        } else {
            Text(text = "CHOOSE YOUR APPS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = PulseAccentBlue)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = "Put apps in the right group.", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = PulseTextPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap a group pill on any app, or check multiple apps to move them together.",
                style = MaterialTheme.typography.bodySmall,
                color = PulseTextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PulseSurface)
                .border(1.dp, PulseBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = PulseTextTertiary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search installed applications...", style = MaterialTheme.typography.bodyMedium, color = PulseTextTertiary)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = PulseTextPrimary),
                    cursorBrush = SolidColor(PulseAccentBlue),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.Clear, contentDescription = "Clear", tint = PulseTextTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryFilter.entries.forEach { f ->
                val isSel = activeFilter == f
                val chipColor = f.category?.let { categoryColor(it) } ?: PulseAccentBlue
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSel) chipColor else PulseSurface)
                        .border(1.dp, if (isSel) chipColor else PulseBorder, RoundedCornerShape(20.dp))
                        .clickable { activeFilter = f }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = f.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (isSel) Color.White else PulseTextSecondary
                    )
                }
            }
        }

        // Bulk Move Bar when checkboxes are selected
        if (selectedPackages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PulseAccentBlue.copy(alpha = 0.08f))
                    .border(1.dp, PulseAccentBlue.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Move ${selectedPackages.size} selected into:",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PulseTextPrimary
                    )
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = PulseAccentBlue,
                        modifier = Modifier.clickable { selectedPackages.clear() }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCategory.entries.forEach { cat ->
                        val c = categoryColor(cat)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(c)
                                .clickable {
                                    for (i in appsList.indices) {
                                        if (appsList[i].packageName in selectedPackages) {
                                            appsList[i] = appsList[i].copy(category = cat)
                                        }
                                    }
                                    selectedPackages.clear()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = cat.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PulseAccentBlue, strokeWidth = 2.5.dp)
            }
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
                    val idx = appsList.indexOfFirst { it.packageName == app.packageName }
                    val isChecked = app.packageName in selectedPackages
                    AppCategorizeRow(
                        app = app,
                        isChecked = isChecked,
                        onToggleCheck = {
                            if (isChecked) selectedPackages.remove(app.packageName) else selectedPackages.add(app.packageName)
                        },
                        onSelectCategory = { newCat ->
                            if (idx != -1) appsList[idx] = app.copy(category = newCat)
                        }
                    )
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(PulseBorder))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        PulsePrimaryButton(
            text = if (isFromSettings) "Save App Groups" else "Complete setup",
            onClick = {
                viewModel.saveApps(appsList.toList()) { onComplete() }
            }
        )
    }
}

@Composable
private fun AppCategorizeRow(
    app: AppEntity,
    isChecked: Boolean,
    onToggleCheck: () -> Unit,
    onSelectCategory: (AppCategory) -> Unit
) {
    val tierColor = categoryColor(app.category)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isChecked,
                onCheckedChange = { onToggleCheck() },
                colors = CheckboxDefaults.colors(checkedColor = PulseAccentBlue)
            )
            AppIconAvatar(packageName = app.packageName, appName = app.appName, tintColor = tierColor, size = 34.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = app.appName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val rows = listOf(
                listOf(AppCategory.FOCUS, AppCategory.UTILITY),
                listOf(AppCategory.SOCIAL, AppCategory.DISTRACTING)
            )
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { cat ->
                        val active = app.category == cat
                        val c = categoryColor(cat)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) c else PulseSurfaceSubtle)
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (active) Color.White else PulseTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

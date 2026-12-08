package com.pulse.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pulse.app.ui.onboarding.AppCategorizationScreen
import com.pulse.app.ui.onboarding.CategoryGuideScreen
import com.pulse.app.ui.onboarding.InitialConfigScreen
import com.pulse.app.ui.onboarding.PermissionExplainerScreen
import com.pulse.app.ui.onboarding.SplashVideoScreen
import com.pulse.app.ui.onboarding.WelcomeScreen
import com.pulse.app.ui.screens.AppDetailScreen
import com.pulse.app.ui.screens.AppOpeningBehaviourScreen
import com.pulse.app.ui.screens.AppsScreen
import com.pulse.app.ui.screens.PatternsScreen
import com.pulse.app.ui.screens.ReportsScreen
import com.pulse.app.ui.screens.SettingsScreen
import com.pulse.app.ui.screens.TodayScreen
import com.pulse.app.ui.screens.VisualAnalyticsScreen
import com.pulse.app.ui.theme.PulseAccentBlue
import com.pulse.app.ui.theme.PulseBorder
import com.pulse.app.ui.theme.PulseSurface
import com.pulse.app.ui.theme.PulseTextSecondary
import com.pulse.app.ui.viewmodel.MainViewModel

sealed class PulseTab(val route: String, val label: String, val icon: ImageVector) {
    data object Today : PulseTab("today", "Today", Icons.Outlined.Today)
    data object Opening : PulseTab("opening", "Opening", Icons.AutoMirrored.Outlined.OpenInNew)
    data object Patterns : PulseTab("patterns", "Patterns", Icons.Outlined.Psychology)
    data object Reports : PulseTab("reports", "Reports", Icons.Outlined.Assessment)
    data object Settings : PulseTab("settings", "Settings", Icons.Outlined.Settings)

    companion object {
        val items = listOf(Today, Opening, Patterns, Reports, Settings)
        val routes = items.map { it.route }.toSet()
    }
}

@Composable
fun PulseNavHost(
    viewModel: MainViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val isOnboardingDone by viewModel.isOnboardingCompleted.collectAsState()
    if (isOnboardingDone == null) return

    val startDestination = "splash"
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (currentRoute in PulseTab.routes) {
                Column(modifier = Modifier.fillMaxWidth().background(PulseSurface).navigationBarsPadding()) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PulseBorder))
                    Row(
                        modifier = Modifier.fillMaxWidth().height(62.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PulseTab.items.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val color = if (selected) PulseAccentBlue else PulseTextSecondary
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (tab.route != currentRoute) {
                                            navController.navigate(tab.route) {
                                                popUpTo(PulseTab.Today.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) PulseAccentBlue.copy(alpha = 0.12f) else Color.Transparent)
                                        .padding(horizontal = 12.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(tab.icon, contentDescription = tab.label, tint = color, modifier = Modifier.size(20.dp))
                                }
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("splash") {
                SplashVideoScreen(
                    onFinished = {
                        val nextRoute = if (isOnboardingDone == true) PulseTab.Today.route else "welcome"
                        navController.navigate(nextRoute) {
                            popUpTo("splash") { inclusive = true }
                        }
                    }
                )
            }
            composable("welcome") {
                WelcomeScreen(onContinue = { navController.navigate("permissions") })
            }
            composable("permissions") {
                PermissionExplainerScreen(onContinue = { navController.navigate("category_guide") })
            }
            composable("category_guide") {
                CategoryGuideScreen(onContinue = { navController.navigate("categorise") })
            }
            composable("categorise") {
                AppCategorizationScreen(
                    viewModel = viewModel,
                    onComplete = {
                        viewModel.completeOnboarding(9, 18, true, true)
                        navController.navigate(PulseTab.Today.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    }
                )
            }
            composable("initial_config") {
                InitialConfigScreen(
                    onComplete = { s, e, insights, warnings ->
                        viewModel.completeOnboarding(s, e, insights, warnings)
                        navController.navigate(PulseTab.Today.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    }
                )
            }

            composable(PulseTab.Today.route) {
                TodayScreen(
                    viewModel = viewModel,
                    onViewAllApps = { navController.navigate("apps") },
                    onNavigateToAppDetail = { pkg -> navController.navigate("app_detail/$pkg") },
                    onOpenOpening = {
                        navController.navigate(PulseTab.Opening.route) {
                            popUpTo(PulseTab.Today.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenPatterns = {
                        navController.navigate(PulseTab.Patterns.route) {
                            popUpTo(PulseTab.Today.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenReports = {
                        navController.navigate(PulseTab.Reports.route) {
                            popUpTo(PulseTab.Today.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onManageApps = { navController.navigate("manage_categories") }
                )
            }
            composable(PulseTab.Opening.route) {
                AppOpeningBehaviourScreen(
                    viewModel = viewModel,
                    onNavigateToAppDetail = { pkg -> navController.navigate("app_detail/$pkg") }
                )
            }
            composable(PulseTab.Patterns.route) {
                PatternsScreen(
                    viewModel = viewModel,
                    onNavigateToAppDetail = { pkg -> navController.navigate("app_detail/$pkg") }
                )
            }
            composable(PulseTab.Reports.route) {
                ReportsScreen(
                    viewModel = viewModel,
                    onNavigateToAppDetail = { pkg -> navController.navigate("app_detail/$pkg") },
                    onOpenVisualAnalytics = { navController.navigate("visual_analytics") }
                )
            }
            composable("visual_analytics") {
                VisualAnalyticsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("apps") {
                AppsScreen(
                    viewModel = viewModel,
                    onNavigateToAppDetail = { pkg -> navController.navigate("app_detail/$pkg") },
                    onBack = { navController.popBackStack() },
                    onManageApps = { navController.navigate("manage_categories") }
                )
            }
            composable(PulseTab.Settings.route) {
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateToAppCategories = { navController.navigate("manage_categories") },
                    onResetOnboarding = {
                        navController.navigate("welcome") {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
            composable("manage_categories") {
                AppCategorizationScreen(
                    viewModel = viewModel,
                    isFromSettings = true,
                    onBack = { navController.popBackStack() },
                    onComplete = { navController.popBackStack() }
                )
            }
            composable(
                route = "app_detail/{packageName}",
                arguments = listOf(navArgument("packageName") { type = NavType.StringType })
            ) { entry ->
                val pkg = entry.arguments?.getString("packageName") ?: return@composable
                AppDetailScreen(
                    packageName = pkg,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

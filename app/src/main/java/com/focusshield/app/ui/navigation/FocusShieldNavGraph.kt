package com.focusshield.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusshield.app.ui.screens.DashboardScreen
import com.focusshield.app.ui.screens.OnboardingScreen
import com.focusshield.app.ui.screens.TargetAppsScreen
import com.focusshield.app.ui.theme.DarkSlate
import com.focusshield.app.ui.theme.FocusShieldIcons
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.NeonGreenDim
import com.focusshield.app.ui.theme.PitchBlack
import com.focusshield.app.ui.theme.TextPrimary
import com.focusshield.app.ui.theme.TextSecondary
import com.focusshield.app.ui.viewmodel.DashboardViewModel
import com.focusshield.app.ui.viewmodel.OnboardingViewModel
import com.focusshield.app.ui.viewmodel.TargetAppsViewModel

sealed class FocusShieldRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Dashboard : FocusShieldRoute("dashboard", "Focus", FocusShieldIcons.Shield)
    data object TargetApps : FocusShieldRoute("target_apps", "Target Apps", FocusShieldIcons.Apps)
    data object HealthCheck : FocusShieldRoute("health_check", "Health Check", FocusShieldIcons.HealthShield)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusShieldNavGraph(startOnOnboarding: Boolean) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val dashboardViewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)
    val onboardingViewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory)
    val targetAppsViewModel: TargetAppsViewModel = viewModel(factory = TargetAppsViewModel.Factory)

    val tabs = listOf(
        FocusShieldRoute.Dashboard,
        FocusShieldRoute.TargetApps,
        FocusShieldRoute.HealthCheck
    )

    val startRoute = if (startOnOnboarding) {
        FocusShieldRoute.HealthCheck.route
    } else {
        FocusShieldRoute.Dashboard.route
    }

    Scaffold(
        containerColor = PitchBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "FocusShield",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PitchBlack,
                    titleContentColor = TextPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = DarkSlate) {
                tabs.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(imageVector = tab.icon, contentDescription = tab.label)
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonGreen,
                            selectedTextColor = NeonGreen,
                            indicatorColor = NeonGreenDim,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(FocusShieldRoute.Dashboard.route) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onOpenHealthCheck = {
                        navController.navigate(FocusShieldRoute.HealthCheck.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(FocusShieldRoute.TargetApps.route) {
                TargetAppsScreen(viewModel = targetAppsViewModel)
            }

            composable(FocusShieldRoute.HealthCheck.route) {
                OnboardingScreen(
                    viewModel = onboardingViewModel,
                    onContinueToDashboard = {
                        navController.navigate(FocusShieldRoute.Dashboard.route) {
                            popUpTo(FocusShieldRoute.HealthCheck.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}

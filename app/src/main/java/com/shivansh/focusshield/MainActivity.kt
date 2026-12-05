package com.shivansh.focusshield

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService
import com.shivansh.focusshield.service.ScrollGuardAccessibilityService
import com.shivansh.focusshield.ui.screens.AnalyticsScreen
import com.shivansh.focusshield.ui.screens.FlashcardsScreen
import com.shivansh.focusshield.ui.screens.FocusScreen
import com.shivansh.focusshield.ui.screens.OnboardingHealthScreen
import com.shivansh.focusshield.ui.screens.ShieldRulesScreen
import com.shivansh.focusshield.ui.screens.TasksScreen
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import kotlinx.coroutines.runBlocking

sealed class FocusTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Focus : FocusTab("focus", "Focus", FocusShieldIcons.Shield)
    data object Tasks : FocusTab("tasks", "Tasks", FocusShieldIcons.Tasks)
    data object Flashcards : FocusTab("flashcards", "Recall", FocusShieldIcons.Flashcards)
    data object Rules : FocusTab("rules", "Rules", FocusShieldIcons.Apps)
    data object Analytics : FocusTab("analytics", "Insights", FocusShieldIcons.Analytics)
    data object HealthCheck : FocusTab("health_check", "Health", FocusShieldIcons.Shield)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleRoutineDeepLink(intent)

        val app = application as FocusShieldApp
        val showOnboarding = runBlocking {
            val prefs = app.container.lockEngine.getSnapshot()
            !prefs.onboardingDismissed && !ScrollGuardAccessibilityService.isServiceEnabled(this@MainActivity)
        }

        setContent {
            FocusShieldTheme {
                FocusShieldRoot(startOnOnboarding = showOnboarding)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRoutineDeepLink(intent)
    }

    /**
     * Module D2: Handles focusshield://action?type=lock&minutes=12&subject=DAA
     * from Samsung Modes & Routines.
     */
    private fun handleRoutineDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "focusshield" || data.host != "action") return
        val type = data.getQueryParameter("type") ?: "lock"
        if (type == "lock") {
            val minutes = data.getQueryParameter("minutes")?.toIntOrNull()?.coerceIn(1, 180) ?: 12
            val subject = data.getQueryParameter("subject")
            FocusLockForegroundService.startSession(
                context = this,
                mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                durationMinutes = minutes,
                triggerSource = "ROUTINE_URI",
                explicitSubjectTag = subject,
                showOverlayImmediately = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusShieldRoot(startOnOnboarding: Boolean) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val viewModel: FocusShieldViewModel = viewModel(factory = FocusShieldViewModel.Factory)

    val tabs = listOf(
        FocusTab.Focus,
        FocusTab.Tasks,
        FocusTab.Flashcards,
        FocusTab.Rules,
        FocusTab.Analytics
    )

    val startRoute = if (startOnOnboarding) FocusTab.HealthCheck.route else FocusTab.Focus.route

    Scaffold(
        containerColor = PitchBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "FocusShield v2",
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
            if (currentDest?.route != FocusTab.HealthCheck.route) {
                NavigationBar(containerColor = DarkSlate) {
                    tabs.forEach { tab ->
                        val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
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
                            icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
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
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(FocusTab.Focus.route) {
                FocusScreen(
                    viewModel = viewModel,
                    onOpenHealthCheck = {
                        navController.navigate(FocusTab.HealthCheck.route) { launchSingleTop = true }
                    }
                )
            }
            composable(FocusTab.Tasks.route) {
                TasksScreen(viewModel = viewModel)
            }
            composable(FocusTab.Flashcards.route) {
                FlashcardsScreen(viewModel = viewModel)
            }
            composable(FocusTab.Rules.route) {
                ShieldRulesScreen(viewModel = viewModel)
            }
            composable(FocusTab.Analytics.route) {
                AnalyticsScreen(
                    viewModel = viewModel,
                    onOpenHealthCheck = {
                        navController.navigate(FocusTab.HealthCheck.route) { launchSingleTop = true }
                    }
                )
            }
            composable(FocusTab.HealthCheck.route) {
                OnboardingHealthScreen(
                    viewModel = viewModel,
                    onContinueToFocus = {
                        navController.navigate(FocusTab.Focus.route) {
                            popUpTo(FocusTab.HealthCheck.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}

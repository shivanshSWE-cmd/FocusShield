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
import androidx.compose.runtime.LaunchedEffect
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
import com.shivansh.focusshield.alarm.NotificationHelper
import com.shivansh.focusshield.service.ScrollGuardAccessibilityService
import com.shivansh.focusshield.ui.screens.DayReportScreen
import com.shivansh.focusshield.ui.screens.HomeScreen
import com.shivansh.focusshield.ui.screens.RecallScreen
import com.shivansh.focusshield.ui.screens.ShieldSetupScreen
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmSlate
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import kotlinx.coroutines.runBlocking

sealed class FocusTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : FocusTab("home", "Home", FocusShieldIcons.SproutLeaf)
    data object Recall : FocusTab("recall", "Recall", FocusShieldIcons.RecallBook)
    data object DayReport : FocusTab("report", "Day Report", FocusShieldIcons.DayReport)
    data object ShieldSetup : FocusTab("setup", "Shield Setup", FocusShieldIcons.ShieldSetup)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FocusShieldApp
        val requestedTab = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_TAB)
        val initialTab = when {
            requestedTab == "report" -> FocusTab.DayReport.route
            runBlocking {
                val prefs = app.container.lockEngine.getSnapshot()
                !prefs.onboardingDismissed && !ScrollGuardAccessibilityService.isServiceEnabled(this@MainActivity)
            } -> FocusTab.ShieldSetup.route
            else -> FocusTab.Home.route
        }

        setContent {
            FocusShieldTheme {
                FocusShieldAppShell(initialRoute = initialTab, requestedTab = requestedTab)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusShieldAppShell(
    initialRoute: String,
    requestedTab: String?
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val viewModel: FocusShieldViewModel = viewModel(factory = FocusShieldViewModel.Factory)

    LaunchedEffect(requestedTab) {
        if (requestedTab == "report") {
            navController.navigate(FocusTab.DayReport.route) { launchSingleTop = true }
        }
    }

    val tabs = listOf(
        FocusTab.Home,
        FocusTab.Recall,
        FocusTab.DayReport,
        FocusTab.ShieldSetup
    )

    Scaffold(
        containerColor = DeepCharcoal,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "FocusShield",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepCharcoal,
                    titleContentColor = TextPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = WarmSlate) {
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
                            selectedIconColor = SoftSageGreen,
                            selectedTextColor = SoftSageGreen,
                            indicatorColor = SoftSageDim,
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
            startDestination = initialRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(FocusTab.Home.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onGoToSetup = {
                        navController.navigate(FocusTab.ShieldSetup.route) { launchSingleTop = true }
                    }
                )
            }
            composable(FocusTab.Recall.route) {
                RecallScreen(viewModel = viewModel)
            }
            composable(FocusTab.DayReport.route) {
                DayReportScreen(viewModel = viewModel)
            }
            composable(FocusTab.ShieldSetup.route) {
                ShieldSetupScreen(viewModel = viewModel)
            }
        }
    }
}

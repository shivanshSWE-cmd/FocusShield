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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.shivansh.focusshield.ui.screens.HomeScreen
import com.shivansh.focusshield.ui.screens.RecallAndInsightsScreen
import com.shivansh.focusshield.ui.screens.ShieldSetupScreen
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.FocusShieldTheme
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import kotlinx.coroutines.runBlocking

sealed class FocusTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Sanctuary : FocusTab("sanctuary", "Sanctuary", FocusShieldIcons.SproutLeaf)
    data object Shield : FocusTab("shield", "Shield", FocusShieldIcons.ShieldSetup)
    data object RecallInsights : FocusTab("recall", "Recall & Insights", FocusShieldIcons.RecallBook)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FocusShieldApp
        val requestedTab = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_TAB)
        val initialTab = when {
            requestedTab == "report" || requestedTab == "insights" -> FocusTab.RecallInsights.route
            runBlocking {
                val prefs = app.container.lockEngine.getSnapshot()
                !prefs.onboardingDismissed && !ScrollGuardAccessibilityService.isServiceEnabled(this@MainActivity)
            } -> FocusTab.Shield.route
            else -> FocusTab.Sanctuary.route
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

    var insightsSubTab by remember {
        mutableIntStateOf(if (requestedTab == "report" || requestedTab == "insights") 1 else 0)
    }

    LaunchedEffect(requestedTab) {
        if (requestedTab == "report" || requestedTab == "insights") {
            insightsSubTab = 1
            navController.navigate(FocusTab.RecallInsights.route) { launchSingleTop = true }
        }
    }

    val tabs = listOf(
        FocusTab.Sanctuary,
        FocusTab.Shield,
        FocusTab.RecallInsights
    )

    Scaffold(
        containerColor = MatteObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "FocusShield",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = AlabasterText
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MatteObsidian,
                    titleContentColor = AlabasterText
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = WarmSlateSurface) {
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
                            selectedIconColor = CalmSageGreen,
                            selectedTextColor = CalmSageGreen,
                            indicatorColor = CalmSageDim,
                            unselectedIconColor = MutedCoolGray,
                            unselectedTextColor = MutedCoolGray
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
            composable(FocusTab.Sanctuary.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onGoToSetup = {
                        navController.navigate(FocusTab.Shield.route) { launchSingleTop = true }
                    },
                    onGoToInsights = {
                        insightsSubTab = 1
                        navController.navigate(FocusTab.RecallInsights.route) { launchSingleTop = true }
                    },
                    onGoToRecall = {
                        insightsSubTab = 0
                        navController.navigate(FocusTab.RecallInsights.route) { launchSingleTop = true }
                    }
                )
            }
            composable(FocusTab.Shield.route) {
                ShieldSetupScreen(viewModel = viewModel)
            }
            composable(FocusTab.RecallInsights.route) {
                RecallAndInsightsScreen(
                    viewModel = viewModel,
                    initialSubTab = insightsSubTab
                )
            }
        }
    }
}

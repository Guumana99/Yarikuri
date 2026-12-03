package com.studioguu.nenkanyarikuri.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.screens.OnboardingScreen
import com.studioguu.nenkanyarikuri.ui.screens.PlaceholderScreen

private enum class Tab(val route: String, @param:StringRes val label: Int) {
    HOME("home", R.string.tab_home),
    YEAR("year", R.string.tab_year),
    ACTUAL("actual", R.string.tab_actual),
    COMPARE("compare", R.string.tab_compare),
}

@Composable
private fun Tab.icon(): ImageVector = when (this) {
    Tab.HOME -> Icons.Filled.Home
    Tab.YEAR -> Icons.AutoMirrored.Filled.List
    Tab.ACTUAL -> Icons.Filled.Edit
    Tab.COMPARE -> ImageVector.vectorResource(R.drawable.ic_tab_compare)
}

private const val SETTINGS_ROUTE = "settings"

@Composable
fun AppRoot(viewModel: AppViewModel = hiltViewModel()) {
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize()) {
        when (onboardingDone) {
            null -> Unit
            false -> OnboardingScreen(onLater = viewModel::finishOnboarding)
            true -> MainScaffold()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val currentTab = Tab.entries.firstOrNull { it.route == route }
    val inSettings = route == SETTINGS_ROUTE

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = if (inSettings) R.string.settings_title else currentTab?.label
                    if (title != null) Text(stringResource(title))
                },
                navigationIcon = {
                    if (inSettings) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (!inSettings) {
                        IconButton(onClick = {
                            navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                        }) {
                            Icon(Icons.Filled.Settings, stringResource(R.string.settings_title))
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!inSettings) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == currentTab,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon(), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(padding),
        ) {
            Tab.entries.forEach { tab ->
                composable(tab.route) { PlaceholderScreen() }
            }
            composable(SETTINGS_ROUTE) { PlaceholderScreen() }
        }
    }
}

package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.ui.guide.GuideScreen
import android.content.res.Configuration
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.ui.common.ScreenTitle
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.ads.AdConsent
import com.studioguu.nenkanyarikuri.data.review.StoreReviewManager
import com.studioguu.nenkanyarikuri.ui.actual.ActualScreen
import com.studioguu.nenkanyarikuri.ui.ads.AdBanner
import com.studioguu.nenkanyarikuri.ui.common.NoticeDialog
import com.studioguu.nenkanyarikuri.ui.common.ScrollingPage
import com.studioguu.nenkanyarikuri.ui.compare.CompareScreen
import com.studioguu.nenkanyarikuri.ui.data.DataEvent
import com.studioguu.nenkanyarikuri.ui.data.DataViewModel
import com.studioguu.nenkanyarikuri.ui.data.ImportScreen
import com.studioguu.nenkanyarikuri.ui.data.shareCsv
import com.studioguu.nenkanyarikuri.ui.home.HomeScreen
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.ledger.rememberToday
import com.studioguu.nenkanyarikuri.ui.screens.OnboardingScreen
import com.studioguu.nenkanyarikuri.ui.settings.AccountsSection
import com.studioguu.nenkanyarikuri.ui.settings.CategoriesSection
import com.studioguu.nenkanyarikuri.ui.settings.ItemEditor
import com.studioguu.nenkanyarikuri.ui.settings.ItemsSection
import com.studioguu.nenkanyarikuri.ui.settings.PeriodSection
import com.studioguu.nenkanyarikuri.ui.settings.SettingsEntry
import com.studioguu.nenkanyarikuri.ui.settings.SettingsMenuScreen
import com.studioguu.nenkanyarikuri.ui.settings.SettingsUiState
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.support.LicensesScreen
import com.studioguu.nenkanyarikuri.ui.support.findActivity
import com.studioguu.nenkanyarikuri.ui.year.NewItem
import com.studioguu.nenkanyarikuri.ui.year.YearScreen
import kotlinx.coroutines.flow.first

private enum class Tab(val route: String, @param:StringRes val label: Int) {
    HOME("home", R.string.tab_home),
    YEAR("year", R.string.tab_year),
    ACTUAL("actual", R.string.tab_actual),
    COMPARE("compare", R.string.tab_compare),
}

@Composable
private fun Tab.icon(): ImageVector = when (this) {
    Tab.HOME -> Icons.Outlined.Home
    Tab.YEAR -> Icons.AutoMirrored.Outlined.List
    Tab.ACTUAL -> Icons.Outlined.Edit
    Tab.COMPARE -> ImageVector.vectorResource(R.drawable.ic_tab_compare)
}

private const val SETTINGS_ROUTE = "settings"
private const val PERIOD_ROUTE = "settings/period"
private const val ACCOUNTS_ROUTE = "settings/accounts"
private const val CATEGORIES_ROUTE = "settings/categories"
private const val ITEMS_ROUTE = "settings/items"
private const val LICENSES_ROUTE = "settings/licenses"
private const val IMPORT_ROUTE = "settings/import"
private const val ITEM_ROUTE = "settings/item?id={id}&table={table}"
private const val ITEM_ID = "id"

// The year the yearly table shows, when the item is added from there; else NOT_FROM_TABLE.
private const val TABLE_YEAR = "table"
private const val NOT_FROM_TABLE = 0

// Under the settings' routes, so that it is treated like them: no tabs and no ads.
private const val GUIDE_ROUTE = "settings/guide"

/** [id] 0 adds a new item. */
private fun itemRoute(id: Long, tableYear: Int = NOT_FROM_TABLE) = "settings/item?id=$id&table=$tableYear"

@Composable
fun AppRoot(
    viewModel: AppViewModel,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    ledgerViewModel: LedgerViewModel = hiltViewModel(),
    dataViewModel: DataViewModel = hiltViewModel(),
) {
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
    // Set by the first-run setup's "put in the plan": the main screen opens at the yearly table.
    var openYearly by rememberSaveable { mutableStateOf(false) }
    val homeRequested by viewModel.homeRequested.collectAsStateWithLifecycle()
    // Not yet set up: there is no home to go to; the setup is left as it is.
    if (onboardingDone == false && homeRequested) LaunchedEffect(Unit) { viewModel.homeOpened() }
    Surface(Modifier.fillMaxSize(), color = AppTheme.colors.ground) {
        when (onboardingDone) {
            null -> Unit
            false -> settingsState?.let {
                OnboardingScreen(
                    it,
                    settingsViewModel,
                    onFinish = viewModel::finishOnboarding,
                    onFinishToYearly = {
                        openYearly = true
                        viewModel.finishOnboarding()
                    },
                )
            }
            true -> MainScaffold(
                settingsState,
                settingsViewModel,
                ledgerViewModel,
                dataViewModel,
                startTab = if (openYearly) Tab.YEAR else Tab.HOME,
                homeRequested = homeRequested,
                onHomeOpened = viewModel::homeOpened,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    state: SettingsUiState?,
    viewModel: SettingsViewModel,
    ledgerViewModel: LedgerViewModel,
    dataViewModel: DataViewModel,
    startTab: Tab = Tab.HOME,
    homeRequested: Boolean = false,
    onHomeOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val ledger by ledgerViewModel.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val canRequestAds by AdConsent.canRequestAds.collectAsStateWithLifecycle()
    // The month (yyyyMM) the home screen asks the actual-amounts screen to open at.
    var actualMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    // The item just added from the yearly table, for the table to bring into view.
    var addedCategory by rememberSaveable { mutableStateOf<Long?>(null) }
    var addedName by rememberSaveable { mutableStateOf("") }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(ledgerViewModel) {
        ledgerViewModel.reviewRequests.collect {
            context.findActivity()?.let { activity -> StoreReviewManager.ask(activity) {} }
        }
    }
    var failure by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(dataViewModel) {
        dataViewModel.eventFlow.collect { event ->
            when (event) {
                is DataEvent.Done -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                is DataEvent.Failed -> failure = event.message
                is DataEvent.Share -> if (!shareCsv(context, event.file)) failure = R.string.share_failed
                DataEvent.ShowPreview -> navController.navigate(IMPORT_ROUTE) { launchSingleTop = true }
                DataEvent.Imported -> navController.popBackStack(IMPORT_ROUTE, inclusive = true)
            }
        }
    }
    failure?.let { NoticeDialog(stringResource(it), onDismiss = { failure = null }) }
    fun openTab(tab: Tab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun openSettings() = navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    // From the payday notice: a fresh home (this month), the rest of the stack let go. Not over an
    // item being edited or a file being imported, whose input would be lost: those stay as they are.
    LaunchedEffect(homeRequested) {
        if (!homeRequested) return@LaunchedEffect
        // The NavHost is set up inside the Scaffold, after this effect starts: wait for its graph.
        val now = navController.currentBackStackEntryFlow.first().destination.route
        if (now != ITEM_ROUTE && now != IMPORT_ROUTE) {
            // The tabs pop up to the start screen: after the setup that was the yearly table, which
            // this takes away. Home is the start from now on, so that Back from a tab still ends there.
            navController.graph.setStartDestination(Tab.HOME.route)
            navController.navigate(Tab.HOME.route) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
        onHomeOpened()
    }
    val currentTab = Tab.entries.firstOrNull { it.route == route }
    val inSettings = route?.startsWith(SETTINGS_ROUTE) == true
    val isNewItem = backStackEntry?.arguments?.getLong(ITEM_ID) == 0L

    Scaffold(
        // Turned sideways, the camera cutout is at one side: nothing goes under it.
        modifier = Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        topBar = {
            // Padded here and not in the bar, so that the banner too is clear of the status bar.
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                // The banner is at the very top, on the four tab screens only: between the table and the
                // tabs it was easily hit by mistake. Kept (hidden) in settings so that it is not loaded
                // anew on coming back. Turned sideways, the yearly table needs the height: no banner there
                // (it is not kept, so that it is read anew on turning back).
                val hideForTable = landscape && route == Tab.YEAR.route
                if (canRequestAds && !hideForTable) AdBanner(visible = !inSettings)
                // Turned sideways, the yearly table needs the height more than its heading.
                // The guide has a heading of its own.
                if (!(landscape && route == Tab.YEAR.route) && route != GUIDE_ROUTE) TopBar(
                    title = {
                        val title = when (route) {
                            SETTINGS_ROUTE -> R.string.settings_title
                            PERIOD_ROUTE -> R.string.menu_period
                            ACCOUNTS_ROUTE -> R.string.menu_accounts
                            CATEGORIES_ROUTE -> R.string.menu_categories
                            ITEMS_ROUTE -> R.string.menu_items
                            LICENSES_ROUTE -> R.string.menu_licenses
                            IMPORT_ROUTE -> R.string.import_title
                            ITEM_ROUTE -> if (isNewItem) R.string.item_add_title else R.string.item_edit_title
                            // The home screen has no title here: its heading is the month.
                            else -> currentTab?.label?.takeIf { currentTab != Tab.HOME }
                        }
                        // The home screen's heading is the month, under the bar.
                        if (title != null) ScreenTitle(stringResource(title), Modifier.padding(start = 12.dp))
                    },
                    navigationIcon = {
                        if (inSettings) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(ImageVector.vectorResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        if (route == Tab.HOME.route) {
                            IconButton(onClick = { navController.navigate(GUIDE_ROUTE) { launchSingleTop = true } }) {
                                Icon(
                                    ImageVector.vectorResource(R.drawable.ic_help),
                                    stringResource(R.string.guide_title),
                                    tint = AppTheme.colors.textSub,
                                )
                            }
                        }
                        if (!inSettings) {
                            IconButton(onClick = {
                                navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                            }) {
                                Icon(Icons.Outlined.Settings, stringResource(R.string.settings_title), tint = AppTheme.colors.textSub)
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            Column {
                if (!inSettings) {
                    HorizontalDivider(color = AppTheme.colors.line)
                    NavigationBar(containerColor = AppTheme.colors.ground, tonalElevation = 0.dp) {
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = tab == currentTab,
                                onClick = { openTab(tab) },
                                icon = { Icon(tab.icon(), contentDescription = null) },
                                label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium.copy(color = Color.Unspecified)) },
                                // The tab in view is told by the accent colour alone: no disc behind it.
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AppTheme.colors.accent,
                                    selectedTextColor = AppTheme.colors.accent,
                                    unselectedIconColor = AppTheme.colors.textFaint,
                                    unselectedTextColor = AppTheme.colors.textFaint,
                                    indicatorColor = Color.Transparent,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startTab.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
        ) {
            composable(Tab.HOME.route) {
                val today = rememberToday()
                ledger?.let { data ->
                    HomeScreen(
                        data,
                        today,
                        onEnterActuals = { month ->
                            actualMonth = month.key
                            openTab(Tab.ACTUAL)
                        },
                    )
                }
            }
            composable(Tab.YEAR.route) {
                val today = rememberToday()
                ledger?.let { data ->
                    YearScreen(
                        data,
                        today,
                        ledgerViewModel,
                        onOpenSettings = if (landscape) ::openSettings else null,
                        onAddItem = { year -> navController.navigate(itemRoute(0, year)) { launchSingleTop = true } },
                        onEditItem = { id -> navController.navigate(itemRoute(id)) { launchSingleTop = true } },
                        reveal = addedCategory?.let { NewItem(it, addedName) },
                        onRevealed = { addedCategory = null },
                    )
                }
            }
            composable(Tab.ACTUAL.route) {
                val today = rememberToday()
                ledger?.let {
                    ActualScreen(
                        it,
                        today,
                        ledgerViewModel,
                        state,
                        viewModel,
                        requestedMonth = actualMonth,
                        onRequestTaken = { actualMonth = null },
                    )
                }
            }
            composable(Tab.COMPARE.route) {
                val today = rememberToday()
                ledger?.let { CompareScreen(it, today) }
            }
            composable(SETTINGS_ROUTE) {
                if (state != null) {
                    SettingsMenuScreen(state, viewModel, dataViewModel) { entry ->
                        val target = when (entry) {
                            SettingsEntry.PERIOD -> PERIOD_ROUTE
                            SettingsEntry.ACCOUNTS -> ACCOUNTS_ROUTE
                            SettingsEntry.CATEGORIES -> CATEGORIES_ROUTE
                            SettingsEntry.ITEMS -> ITEMS_ROUTE
                            SettingsEntry.LICENSES -> LICENSES_ROUTE
                            SettingsEntry.GUIDE -> GUIDE_ROUTE
                            else -> null
                        }
                        if (target != null) navController.navigate(target) { launchSingleTop = true }
                    }
                }
            }
            composable(PERIOD_ROUTE) {
                SettingsPage(state) { PeriodSection(it.settings.monthRule, viewModel::setMonthRule) }
            }
            composable(ACCOUNTS_ROUTE) { SettingsPage(state) { AccountsSection(it, viewModel) } }
            composable(CATEGORIES_ROUTE) { SettingsPage(state) { CategoriesSection(it, viewModel) } }
            composable(ITEMS_ROUTE) {
                SettingsPage(state) {
                    ItemsSection(
                        it,
                        viewModel,
                        onAdd = { navController.navigate(itemRoute(0)) { launchSingleTop = true } },
                        onEdit = { id -> navController.navigate(itemRoute(id)) { launchSingleTop = true } },
                    )
                }
            }
            composable(
                ITEM_ROUTE,
                arguments = listOf(
                    navArgument(ITEM_ID) {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument(TABLE_YEAR) {
                        type = NavType.IntType
                        defaultValue = NOT_FROM_TABLE
                    },
                ),
            ) { entry ->
                val id = entry.arguments?.getLong(ITEM_ID)?.takeIf { it != 0L }
                val tableYear = entry.arguments?.getInt(TABLE_YEAR)?.takeIf { it != NOT_FROM_TABLE }
                SettingsPage(state) {
                    ItemEditor(
                        it,
                        viewModel,
                        id,
                        onDone = { navController.popBackStack(ITEM_ROUTE, inclusive = true) },
                        planYear = tableYear,
                        onAdded = { draft ->
                            if (tableYear != null) {
                                addedCategory = draft.categoryId
                                addedName = draft.name.trim()
                            }
                        },
                    )
                }
            }
            composable(LICENSES_ROUTE) { LicensesScreen() }
            composable(GUIDE_ROUTE) {
                GuideScreen(onClose = { navController.popBackStack(GUIDE_ROUTE, inclusive = true) })
            }
            composable(IMPORT_ROUTE) {
                ImportScreen(dataViewModel, onGone = { navController.popBackStack(IMPORT_ROUTE, inclusive = true) })
            }
        }
    }
}

/** The bar over a screen: back, the heading in serif, and the buttons at the right (no colour of its own). */
@Composable
private fun TopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
            .heightIn(min = 56.dp)
            .padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationIcon()
        Box(Modifier.weight(1f)) { title() }
        actions()
    }
}

/** A settings screen: its content, scrolling, once the data has been read. */
@Composable
private fun SettingsPage(state: SettingsUiState?, content: @Composable (SettingsUiState) -> Unit) {
    if (state == null) return
    ScrollingPage(Modifier.fillMaxSize()) { content(state) }
}

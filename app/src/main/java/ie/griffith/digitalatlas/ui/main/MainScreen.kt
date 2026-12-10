package ie.griffith.digitalatlas.ui.main

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.network.rememberIsOnline
import ie.griffith.digitalatlas.ui.components.OfflineBanner
import ie.griffith.digitalatlas.ui.map.MapScreen
import ie.griffith.digitalatlas.ui.map.MapViewModel
import ie.griffith.digitalatlas.ui.map.mapButtonColor
import ie.griffith.digitalatlas.ui.map.mapButtonIconColor
import ie.griffith.digitalatlas.ui.pinned.PinnedScreen

//keeping both tabs in one enum so the bottom bar, the side rail and the navhost read from the same list
//filled icon when selected and outlined when not, so the current tab is obvious
enum class AtlasTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    MAP("map", R.string.tab_map, Icons.Filled.Map, Icons.Outlined.Map),
    PINNED("pinned", R.string.tab_pinned, Icons.Filled.PushPin, Icons.Outlined.PushPin)
}

//room left for the "show menu" button when the side rail is hidden, so it doesn't cover the content
private val MENU_BUTTON_SPACE = 56.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onSettingsClick: () -> Unit,
    //passed up to MainActivity, which opens the details screen
    onSeeDetails: (Place) -> Unit
) {
    val navController = rememberNavController()
    //watching the back stack so the bottom bar and the rail know which tab to highlight
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    //created here instead of inside the map tab so the pinned tab can reach it too.
    //viewModel() out here belongs to the activity, so it lives as long as MainActivity does
    val mapViewModel: MapViewModel = viewModel()
    //counting how many pins there are, for the badge on the pinned tab
    val pinCount = mapViewModel.pins.collectAsStateWithLifecycle().value.size
    //shows the offline banner while there's no connection
    val isOnline = rememberIsOnline()
    //in landscape there's no top bar and no bottom bar, the tabs and settings move into
    //a side rail on the left that can be hidden, so the map gets as much of the screen as possible
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    //rememberSaveable so the rail stays hidden or shown after rotating the phone
    var railHidden by rememberSaveable { mutableStateOf(false) }
    val showMenuButton = landscape && railHidden

    //switching tabs: going back to the start tab instead of piling up copies of screens,
    //and saving/restoring state so each tab remembers where it was
    fun openTab(tab: AtlasTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        //portrait only, landscape has the settings button at the bottom of the rail instead
        topBar = {
            if (!landscape) {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = onSettingsClick) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    },
                    //only colouring the title teal, a fully teal bar clashes with the status bar icons
                    colors = TopAppBarDefaults.topAppBarColors(
                        titleContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        },
        //portrait only, landscape uses the rail.
        //the offline banner sits just above the tabs (or on its own at the bottom in landscape)
        bottomBar = {
            Column {
                AnimatedVisibility(visible = !isOnline) {
                    //in landscape nothing is under it, so it keeps itself clear of the gesture bar
                    OfflineBanner(modifier = if (landscape) Modifier.navigationBarsPadding() else Modifier)
                }
                if (!landscape) {
                    NavigationBar {
                        AtlasTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { openTab(tab) },
                                //label is already shown under the icon so the icon doesn't need its own description
                                icon = { TabIcon(tab = tab, selected = selected, pinCount = pinCount) },
                                label = { Text(stringResource(tab.labelRes)) },
                                //strong teal pill with a white icon for the open tab, so it's obvious which tab you're on
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        //innerPadding stops the screens from going under the bars (and the status bar in landscape)
        Row(modifier = Modifier.padding(innerPadding)) {
            //the rail slides in and out from the left edge when it's shown or hidden
            AnimatedVisibility(
                visible = landscape && !railHidden,
                enter = expandHorizontally(),
                exit = shrinkHorizontally()
            ) {
                NavigationRail(
                    //button at the top that hides the rail
                    header = {
                        IconButton(onClick = { railHidden = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuOpen,
                                contentDescription = stringResource(R.string.hide_menu_cd)
                            )
                        }
                    }
                ) {
                    AtlasTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { openTab(tab) },
                            icon = { TabIcon(tab = tab, selected = selected, pinCount = pinCount) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    //weight(1f) pushes settings down to the bottom of the rail
                    Spacer(modifier = Modifier.weight(1f))
                    NavigationRailItem(
                        selected = false,
                        onClick = onSettingsClick,
                        icon = { Icon(imageVector = Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.settings)) }
                    )
                }
            }
            //weight(1f) gives the screens all the width that's left next to the rail
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = AtlasTab.MAP.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(AtlasTab.MAP.route) {
                        MapScreen(
                            onSeeDetails = onSeeDetails,
                            searchStartInset = if (showMenuButton) MENU_BUTTON_SPACE else 0.dp,
                            viewModel = mapViewModel
                        )
                    }
                    composable(AtlasTab.PINNED.route) {
                        PinnedScreen(
                            //selecting the pin on the map first, then switching tabs so the map flies to it
                            onPinClick = { pin ->
                                mapViewModel.focusOn(pin)
                                openTab(AtlasTab.MAP)
                            },
                            topInset = if (showMenuButton) MENU_BUTTON_SPACE else 0.dp
                        )
                    }
                }
                //small button in the top left corner that brings the hidden rail back, lined up with the search box,
                //same colours as the map buttons so it matches them
                if (showMenuButton) {
                    SmallFloatingActionButton(
                        onClick = { railHidden = false },
                        containerColor = mapButtonColor(),
                        contentColor = mapButtonIconColor(),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 16.dp, top = 20.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Menu, contentDescription = stringResource(R.string.show_menu_cd))
                    }
                }
            }
        }
    }
}

//the tab's icon, filled when it's open. the pinned tab also gets a small coral badge with how many
//pins there are, so the user can see it without opening the tab
@Composable
private fun TabIcon(tab: AtlasTab, selected: Boolean, pinCount: Int) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AtlasTab.PINNED && pinCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ) {
                    Text(text = pinCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
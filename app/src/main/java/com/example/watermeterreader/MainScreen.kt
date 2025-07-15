package com.example.watermeterreader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun MainScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel,
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel()
) {

    val authState = authViewModel.authState.observeAsState()
    val unreadNotificationCount by meterReadingViewModel.unreadNotificationCount.collectAsState()

    LaunchedEffect(authState.value) {
        when(authState.value){
            is AuthState.Unauthenticated -> navController.navigate(Routes.login)
            else -> Unit
        }
    }

//    LaunchedEffect(authState.value) {
//        when (authState.value) {
//            is AuthState.Unauthenticated -> navController.navigate(Routes.login) {
//                popUpTo(Routes.mainscreen) { inclusive = true } // Clear backstack
//            }
//            else -> Unit
//        }
//    }

    val navItemList = listOf(
        NavItem(
            label = "Home",
            icon = Icons.Default.Home,
            badgeCount = 0,
            route = Routes.home,
            topBarNavIcon = null,
            topBarActionIcon = null,
        ),
        NavItem(
            label = "History",
            icon = Icons.Filled.History,
            badgeCount = 0,
            route = Routes.history,
            topBarNavIcon = null,
            topBarActionIcon = Icons.Filled.MoreHoriz,
        ),
        NavItem(
            label = "Notifications",
            icon = Icons.Default.Notifications,
            badgeCount = unreadNotificationCount,
            route = Routes.notifications,
            topBarNavIcon = null,
            topBarActionIcon = Icons.Filled.MoreHoriz,
        ),
        NavItem(
            label = "Settings",
            icon = Icons.Default.Settings,
            badgeCount = 0,
            route = Routes.settings,
            topBarNavIcon = null,
            topBarActionIcon = null,
        )
    )

    // Initialize selectedIndex, restoring from savedStateHandle if available
    val selectedIndexState = rememberSaveable {
        mutableIntStateOf(
            navController.currentBackStackEntry?.savedStateHandle?.get<Int>("selectedIndex") ?: 0
        )
    }
    var selectedIndex by selectedIndexState
    var showDropdownMenu by remember { mutableStateOf(false) }// dropdown menu visibility
    var sortByLatest by remember { mutableStateOf(true) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    // Restore selectedIndex when popping back to MainScreen
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { backStackEntry ->
            if (backStackEntry.destination.route == Routes.mainscreen) {
                val savedIndex = backStackEntry.savedStateHandle.get<Int>("selectedIndex")
                if (savedIndex != null) {
                    selectedIndex = savedIndex
                }
            }
        }
    }

    val fabVisibleIndices = listOf(0, 1, 2)
    val fabConfig = if (selectedIndex in fabVisibleIndices) {
        FabConfig(
            icon = Icons.Outlined.ElectricMeter,
            contentDescription = "Read Meter",
            onClick = { navController.navigate(Routes.meterreading) }
        )
    } else {
        null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = navItemList[selectedIndex].topBarNavIcon,
                pageTitle = navItemList[selectedIndex].label,
                actionIcon = navItemList[selectedIndex].topBarActionIcon,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    }
                },
                onActionClick = {
                    if (selectedIndex == 1 || selectedIndex == 2) { // History or Notifications
                        showDropdownMenu = true
                    }
                },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.primaryContainer,
                dropdownMenu = {
                    if (selectedIndex == 1 || selectedIndex == 2) { // History or Notifications
                        DropdownMenu(
                            expanded = showDropdownMenu,
                            onDismissRequest = { showDropdownMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort by Date ${if (sortByLatest) "(Latest)" else "(Oldest)"}") },
                                onClick = {
                                    sortByLatest = !sortByLatest
                                    // TODO: Implement sorting in ViewModel based on selected screen (History or Notifications)
                                    // meterReadingViewModel.sortItems(selectedIndex, sortByLatest)
                                    showDropdownMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear All") },
                                onClick = {
                                    showClearConfirmation = true
                                    showDropdownMenu = false
                                }
                            )
                            if (selectedIndex == 2) { // Notifications-specific option
                                DropdownMenuItem(
                                    text = { Text("Mark All as Read") },
                                    onClick = {
                                        // Implement mark all as read logic
                                        meterReadingViewModel.markAllNotificationsAsRead()
                                        showDropdownMenu = false
                                    }
                                )
                            }
                        }
                        if (showClearConfirmation) {
                            AlertDialog(
                                onDismissRequest = { showClearConfirmation = false },
                                title = { Text("Confirm Clear All") },
                                text = {
                                    val itemType = if (selectedIndex == 1) "history items" else "notifications"
                                    Text("Are you sure you want to delete all meter readings? This action cannot be undone.") },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            if (selectedIndex == 1) {
                                                 meterReadingViewModel.clearAllReadings()
                                            } else if (selectedIndex == 2) {
                                                meterReadingViewModel.clearAllNotifications()
                                            }
                                            showClearConfirmation = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Delete")
                                    }
                                },
                                dismissButton = {
                                    Button(
                                        onClick = { showClearConfirmation = false },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            AppNavigationBar(
                navItemList = navItemList,
                selectedIndex = selectedIndex,
                onItemSelected = { index ->
                    selectedIndex = index
                }
            )
        },
        floatingActionButton = {
            FAB(config = fabConfig)
        }
    ) { innerPadding ->
        ContentScreen(
            modifier = Modifier.padding(innerPadding),
            selectedIndex = selectedIndex,
            navController = navController,
            onNavigateToHome = { selectedIndex = 0 },
            authViewModel, userViewModel,
            meterReadingViewModel = meterReadingViewModel
        )
    }
}


@Composable
fun AppNavigationBar(
    navItemList: List<NavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background, // Background color from the image
    selectedItemColor: Color = MaterialTheme.colorScheme.primaryContainer, // Green for selected item (e.g., Home)
    unselectedItemColor: Color = MaterialTheme.colorScheme.secondary, // Black for unselected items
    indicatorColor: Color = Color.Transparent // No visible indicator
) {
    NavigationBar(
        containerColor = containerColor, // White background
        tonalElevation = 0.dp // No elevation for a flat look
    ) {
        navItemList.forEachIndexed { index, navItem ->
            NavigationBarItem(
                selected = selectedIndex == index,
                onClick = { onItemSelected(index) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (navItem.badgeCount > 0) {
                                Badge(
                                    containerColor = Color.Red, // Customize badge color
                                    contentColor = Color.White
                                ) {
                                    Text(text = navItem.badgeCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = navItem.icon,
                            contentDescription = navItem.label,
                            tint = if (selectedIndex == index) selectedItemColor else unselectedItemColor // Dynamic icon color
                        )
                    }
                },
                label = {
                    Text(
                        text = navItem.label,
                        color = unselectedItemColor
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = selectedItemColor,
                    unselectedIconColor = unselectedItemColor,
                    selectedTextColor = unselectedItemColor,
                    unselectedTextColor = unselectedItemColor,
                    indicatorColor = indicatorColor
                )
            )
        }
    }
}

@Composable
fun ContentScreen(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    navController: NavController,
    onNavigateToHome: () -> Unit,
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel,
    meterReadingViewModel: MeterReadingViewModel
) {
    when (selectedIndex) {
        0 -> Home(navController)
        1 -> History(navController)
        2 -> Notifications(navController, meterReadingViewModel)
        3 -> Settings(navController, authViewModel, userViewModel)
    }
}
@file:Suppress("KotlinConstantConditions")

package com.example.watermeterreader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MarkEmailRead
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
import com.example.watermeterreader.composable.FAB
import com.example.watermeterreader.composable.FabConfig
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.model.NavItem
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.NotificationsViewModel
import com.example.watermeterreader.viewmodel.SortOrder
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun MainScreen(
    navController: NavController,
    authViewModel: AuthViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val authState = authViewModel.authState.observeAsState()
    val unreadCount by notificationsViewModel.unreadNotificationCount.collectAsState()
    val showClearReadingsConfirmationDialog = remember { mutableStateOf(false) }
    val showClearNotificationsConfirmationDialog = remember { mutableStateOf(false) }

    val selectedIndexState = rememberSaveable { mutableIntStateOf(navController.currentBackStackEntry?.savedStateHandle?.get<Int>("selectedIndex") ?: 0) }
    var selectedIndex by selectedIndexState
    var showDropdownMenu by remember { mutableStateOf(false) }
    val historySortOrder by meterReadingViewModel.historySortOrder.collectAsState()
    val notificationsSortOrder by notificationsViewModel.notificationsSortOrder.collectAsState()
    val fabVisibleIndices = listOf(0, 1, 2)

    LaunchedEffect(authState.value) {
        when(authState.value){
            is AuthState.Unauthenticated -> navController.navigate(Routes.login)
            else -> Unit
        }
    }

    // --- Confirmation Dialog for Clearing Readings History ---
    if (showClearReadingsConfirmationDialog.value) {
        AlertDialog(
            onDismissRequest = { showClearReadingsConfirmationDialog.value = false },
            title = { Text("Confirm Clear History") },
            containerColor = MaterialTheme.colorScheme.background,
            text = { Text("Are you sure you want to clear the displayed history? This will only clear the readings shown in the app and will not affect readings stored locally or in the server.") },
            confirmButton = {
                Button(
                    onClick = {
                        meterReadingViewModel.clearReadingsForCurrentUserInArea()
                        showClearReadingsConfirmationDialog.value = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear History")
                }
            },
            dismissButton = {
                Button(onClick = { showClearReadingsConfirmationDialog.value = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- Confirmation Dialog for Clearing Notifications ---
    if (showClearNotificationsConfirmationDialog.value) {
        AlertDialog(
            onDismissRequest = { showClearNotificationsConfirmationDialog.value = false },
            title = { Text("Confirm Clear Notifications") },
            containerColor = MaterialTheme.colorScheme.background,
            text = { Text("Are you sure you want to clear all your notifications? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        notificationsViewModel.clearAllNotifications()
                        showClearNotificationsConfirmationDialog.value = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear Notifications")
                }
            },
            dismissButton = {
                Button(onClick = { showClearNotificationsConfirmationDialog.value = false }) {
                    Text("Cancel")
                }
            }
        )
    }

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
            badgeCount = unreadCount,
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
                    if (selectedIndex == 1 || selectedIndex == 2) {
                        showDropdownMenu = true
                    }
                },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.primaryContainer,
                dropdownMenu = {
                    if (showDropdownMenu && (selectedIndex == 1 || selectedIndex == 2)) {
                        DropdownMenu(
                            expanded = showDropdownMenu,
                            onDismissRequest = { showDropdownMenu = false },
                            containerColor = MaterialTheme.colorScheme.background,
                        ) {
                            val currentSortOrder = if (selectedIndex == 1) {
                                historySortOrder
                            } else {
                                notificationsSortOrder
                            }
                            val sortButtonText = "Sort by Date ${
                                if (currentSortOrder == SortOrder.LATEST_FIRST) "(Latest First)"
                                else "(Oldest First)"
                            }"
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null) },
                                text = { Text(sortButtonText) },
                                onClick = {
                                    if (selectedIndex == 1) {
                                        meterReadingViewModel.toggleHistorySortOrder()
                                    } else if (selectedIndex == 2) {
                                        notificationsViewModel.toggleNotificationsSortOrder()
                                    }
                                }
                            )
                            if (selectedIndex == 1) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                    text = { Text("Clear All") },
                                    onClick = {
                                        showClearReadingsConfirmationDialog.value = true
                                        showDropdownMenu = false
                                    }
                                )
                            } else if (selectedIndex == 2) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                    text = { Text("Clear All") },
                                    onClick = {
                                        showClearNotificationsConfirmationDialog.value = true
                                        showDropdownMenu = false
                                    }
                                )
                            }
                            if (selectedIndex == 2) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.MarkEmailRead, contentDescription = null) },
                                    text = { Text("Mark All as Read") },
                                    onClick = {
                                        notificationsViewModel.markAllNotificationsAsRead()
                                        showDropdownMenu = false
                                    }
                                )
                            }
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
    containerColor: Color = MaterialTheme.colorScheme.background,
    selectedItemColor: Color = MaterialTheme.colorScheme.primaryContainer,
    unselectedItemColor: Color = MaterialTheme.colorScheme.secondary,
    indicatorColor: Color = Color.Transparent
) {
    NavigationBar(
        containerColor = containerColor,
        tonalElevation = 0.dp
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
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(text = navItem.badgeCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = navItem.icon,
                            contentDescription = navItem.label,
                            tint = if (selectedIndex == index) selectedItemColor else unselectedItemColor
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
package com.example.watermeterreader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.More
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings

@Composable
fun MainScreen(navController: NavController) {
    val navItemList = listOf(
        NavItem(
            label = "Home",
            icon = Icons.Default.Home,
            badgeCount = 0,
            route = "home",
            topBarNavIcon = null, // No back arrow for Home
            topBarActionIcon = null,
        ),
        NavItem(
            label = "History",
            icon = Icons.Filled.History,
            badgeCount = 0,
            route = "history",
            topBarNavIcon = null, // Back arrow for History
            topBarActionIcon = null,
        ),
        NavItem(
            label = "Notifications",
            icon = Icons.Default.Notifications,
            badgeCount = 10,
            route = "notifications",
            topBarNavIcon = null,
            topBarActionIcon = Icons.Filled.MoreHoriz,
        ),
        NavItem(
            label = "Settings",
            icon = Icons.Default.Settings,
            badgeCount = 0,
            route = "settings",
            topBarNavIcon = null,
            topBarActionIcon = Icons.Filled.MoreHoriz,
        )
    )

    var selectedIndex by remember { mutableIntStateOf(0) }

    BackHandler(enabled = selectedIndex != 0) {
        selectedIndex = 0 // Switch to Home
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = navItemList[selectedIndex].topBarNavIcon,
                pageTitle = navItemList[selectedIndex].label,
                actionIcon = navItemList[selectedIndex].topBarActionIcon,
                actionTitle = "Info",
                onNavigationClick = {
                    if (selectedIndex != 0) {
                        selectedIndex = 0 // Return to Home
                    }
                },
                onActionClick = { navController.navigate(Routes.forgotpassword) },
                navController = navController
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
        }
    ) { innerPadding ->
        ContentScreen(
            modifier = Modifier.padding(innerPadding),
            selectedIndex = selectedIndex,
            navController = navController
        )
    }
}

@Composable
fun AppNavigationBar(
    navItemList: List<NavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit
) {
    NavigationBar {
        navItemList.forEachIndexed { index, navItem ->
            NavigationBarItem(
                selected = selectedIndex == index,
                onClick = { onItemSelected(index) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (navItem.badgeCount > 0) {
                                Badge {
                                    Text(text = navItem.badgeCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = navItem.icon,
                            contentDescription = navItem.label
                        )
                    }
                },
                label = {
                    Text(text = navItem.label)
                }
            )
        }
    }
}

@Composable
fun ContentScreen(modifier: Modifier = Modifier, selectedIndex: Int, navController: NavController) {
    when (selectedIndex) {
        0 -> Home(navController)
        1 -> History()
        2 -> Notifications()
        3 -> Settings()
    }
}
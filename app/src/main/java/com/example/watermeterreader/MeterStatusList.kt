package com.example.watermeterreader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController


@Composable
fun UnreadMeter(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Unread Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate("home") {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                },
                onActionClick = { /* Navigate to info or handle action */ },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // List Cards
        ListCard("Firstname Lastname", "Purok 1, Poblacion Norte", "123456", R.drawable.logo)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456", R.drawable.logo)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456", R.drawable.logo)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456", R.drawable.logo)
    }
}
}

@Composable
fun ReadMeter(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Read Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate("home") {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                },
                onActionClick = { /* Navigate to info or handle action */ },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // List Cards
            ListCard("Firstname Lastname", "Purok 1, Poblacion Norte", "123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
        }
    }
}

@Composable
fun PenaltyMeter(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Penalty",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate("home") {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                },
                onActionClick = { /* Navigate to info or handle action */ },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // List Cards
            ListCard("Firstname Lastname", "Purok 1, Poblacion Norte", "123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
            ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "Serial No. 123456")
        }
    }
}
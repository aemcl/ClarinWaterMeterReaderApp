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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController


@Composable
fun UnreadMeter(navController: NavController){
    val viewModel: MeterReadingViewModel = viewModel()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Unread Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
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
        ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails, navController)
        ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
        ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
        ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
    }
}
}

@Composable
fun ReadMeter(navController: NavController){
    val viewModel: MeterReadingViewModel = viewModel()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Read Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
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
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null,Routes.readingdetails, navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
        }
    }
}

@Composable
fun PenaltyMeter(navController: NavController){
    val viewModel: MeterReadingViewModel = viewModel()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Penalty",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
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
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
            ListCard(viewModel.consumer, viewModel.serviceAddress, viewModel.meterSerial, R.drawable.logo, null, Routes.readingdetails,navController)
        }
    }
}
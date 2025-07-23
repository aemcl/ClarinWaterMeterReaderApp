package com.example.watermeterreader

import android.annotation.SuppressLint
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.composable.ListCard
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.viewmodel.ConsumerListViewModel

@Composable
fun UnreadMeter(
    navController: NavController,
    consumerListViewModel: ConsumerListViewModel = hiltViewModel()
){
    val isLoading by consumerListViewModel.isLoading.collectAsStateWithLifecycle()
    val error by consumerListViewModel.error.collectAsStateWithLifecycle()
    val unreadConsumers by consumerListViewModel.unreadConsumers.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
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
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = error ?: "An error occurred",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            unreadConsumers.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No unread meters found",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.padding(paddingValues),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(unreadConsumers) { consumer ->
                        ListCard(
                            label = consumer.consumerName,
                            secondText = consumer.serviceAddress,
                            thirdText = consumer.consumerAccountNumber,
                            image = R.drawable.logo,
                            icon = null,
                            uniqueReadingRoute = "${Routes.meterreading}",
                            navController = navController
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReadMeter(
    navController: NavController,
    consumerListViewModel: ConsumerListViewModel = hiltViewModel()
) {
    val consumers by consumerListViewModel.readConsumers.collectAsStateWithLifecycle()
    val isLoading by consumerListViewModel.isLoading.collectAsStateWithLifecycle()
    val error by consumerListViewModel.error.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Read Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = { navController.popBackStack() },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = error ?: "An error occurred",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            consumers.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No read meters found",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.padding(paddingValues),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(consumers) { consumer ->
                        ListCard(
                            label = consumer.consumerName,
                            secondText = consumer.serviceAddress,
                            thirdText = consumer.consumerAccountNumber,
                            image = R.drawable.logo,
                            icon = null,
                            uniqueReadingRoute = consumer.readingID?.let { readingID ->
                                Log.d("ReadMeter", "Navigating to MeterReadingDetails with readingID: $readingID")
                                "${Routes.readingdetails}/$readingID"
                            } ?: run {
                                Log.e("ReadMeter", "No readingID for consumer: ${consumer.consumerName} (${consumer.consumerAccountNumber})")
                                Toast.makeText(
                                    context,
                                    "No meter reading available for ${consumer.consumerName}",
                                    Toast.LENGTH_SHORT
                                ).show()
                                "${Routes.meterreading}"
                            },
                            navController = navController
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("DefaultLocale")
@Composable
fun PenaltyMeter(
    navController: NavController,
    consumerListViewModel: ConsumerListViewModel = hiltViewModel()
) {
    val consumers by consumerListViewModel.penaltyConsumers.collectAsStateWithLifecycle()
    val isLoading by consumerListViewModel.isLoading.collectAsStateWithLifecycle()
    val error by consumerListViewModel.error.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Penalty Meter",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = { navController.popBackStack() },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = error ?: "An error occurred",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            consumers.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No penalty meters found",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.padding(paddingValues),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(consumers) { consumer ->
                        ListCard(
                            label = consumer.consumerName,
                            secondText = consumer.serviceAddress,
                            thirdText = "Penalty: ₱${String.format("%.2f", consumer.otherCharges)}",
                            image = R.drawable.logo,
                            icon = null,
                            uniqueReadingRoute = consumer.readingID?.let { "${Routes.readingdetails}/$it" }
                                ?: "${Routes.meterreading}",
                            navController = navController
                        )
                    }
                }
            }
        }
    }
}
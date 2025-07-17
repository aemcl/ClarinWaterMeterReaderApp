package com.example.watermeterreader.pages

import android.annotation.SuppressLint
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.ListCard
import com.example.watermeterreader.R
import com.example.watermeterreader.Routes
import com.example.watermeterreader.TopBar
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("DefaultLocale")
@Composable
fun History(
    navController: NavController,
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel()
) {
    val meterReadings by meterReadingViewModel.allMeterReadings.collectAsStateWithLifecycle()
    val userData by userViewModel.userData.collectAsStateWithLifecycle()

    var sortByLatest by remember { mutableStateOf(true) }
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    val isRefreshing by meterReadingViewModel.isLoading.collectAsStateWithLifecycle()


    val onRefresh = {
        meterReadingViewModel.refreshMeterReadings()
    }

    // Optional: If user logs out and logs in as different user, or if areaOffice could change mid-session
    LaunchedEffect(userData?.userID) { // Re-fetch if user changes
        Log.d("HistoryScreen", "User changed or userData updated. Refreshing history.")
        meterReadingViewModel.refreshMeterReadings()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "History",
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
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(paddingValues)
        ) {
            // Handle empty state
            if (meterReadings.isEmpty() && !isRefreshing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No meter readings found ${userData?.areaOffice?.let { "for $it" } ?: ""}.",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 64.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val displayReadings = if (sortByLatest) {
                        meterReadings.sortedByDescending { it.readingDate.seconds } // Sort by timestamp seconds
                    } else {
                        meterReadings.sortedBy { it.readingDate.seconds }
                    }
                    items(displayReadings, key = { it.readingID.ifEmpty { "${it.consumerAccountNumber}-${it.readingDate.seconds}"} } ) { readings ->
                        ListCard(
                            label = readings.consumerName,
                            secondText = "Reading: ${readings.presentReading} (Date: ${dateFormat.format(readings.readingDate.toDate())})",
                            thirdText = "Amount: ₱${String.format("%.2f", readings.amount)}",
                            image = R.drawable.user,
                            icon = null,
                            uniqueReadingRoute = "${Routes.readingdetails}/${readings.consumerAccountNumber}",
                            navController = navController
                        )
                    }
                }
            }
        }
    }
}

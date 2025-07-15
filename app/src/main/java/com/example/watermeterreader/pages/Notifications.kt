package com.example.watermeterreader.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.watermeterreader.ListCard
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.example.watermeterreader.viewmodel.MeterReadingViewModel

@Composable
fun Notifications(
    navController: NavController,
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel()
) {

    val notifications by meterReadingViewModel.syncNotifications.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive, // Or any other suitable icon
                    contentDescription = "No notifications",
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "No new notifications",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Sync status updates will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp) // Spacing between cards
            ) {
                items(notifications, key = { it.id }) { notification -> // Use unique key
                    val icon: ImageVector = if (notification.isSuccess) {
                        Icons.Filled.Check
                    } else {
                        Icons.Filled.Warning
                    }
                    ListCard(
                        label = notification.title,
                        secondText = notification.message,
                        thirdText = notification.formattedTimestamp, // Use formatted timestamp
                        icon = icon,
                        image = null, // Or some default image if needed
                        uniqueReadingRoute = "", // Not applicable for sync notifications
                        isClickable = false, // Sync notifications are typically not clickable
                        navController = navController
                    )
                }
            }
        }
    }
}
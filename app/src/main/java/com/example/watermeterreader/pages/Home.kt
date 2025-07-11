package com.example.watermeterreader.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.BillingPeriod
import com.example.watermeterreader.InnerCard
import com.example.watermeterreader.LoadingScreen
import com.example.watermeterreader.Routes
import com.example.watermeterreader.viewmodel.ConsumerListViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun Home(
    navController: NavController,
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    consumerListViewModel: ConsumerListViewModel = hiltViewModel()
) {
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val isLoading by waterMeterDetailsViewModel.isLoading.collectAsStateWithLifecycle()
    val error by waterMeterDetailsViewModel.error.collectAsStateWithLifecycle()
    val unreadConsumers by consumerListViewModel.unreadConsumers.collectAsStateWithLifecycle()
    val readConsumers by consumerListViewModel.readConsumers.collectAsStateWithLifecycle()
    val penaltyConsumers by consumerListViewModel.penaltyConsumers.collectAsStateWithLifecycle()

    // Calculate progress for read meters (read / (read + unread))
    val totalConsumers = (unreadConsumers.size + readConsumers.size).toFloat()
    val readProgress = if (totalConsumers > 0) (readConsumers.size / totalConsumers) * 100f else 0f

    // Outer card with top-left and top-right rounded corners
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 96.dp)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            // Show loading indicator covering the Card area
            LoadingScreen(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(top = 70.dp) // Match the Card's top padding
                    .background(MaterialTheme.colorScheme.background) // Match card background
            )
        } else if (error != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(top = 70.dp)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = error ?: "An error occurred",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(top = 70.dp),
                shape = RoundedCornerShape(
                    topStart = 32.dp,
                    topEnd = 32.dp,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        text = "Billing Period",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                    )
                    BillingPeriod(waterMeterDetailsViewModel)

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(15.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(4) { index ->
                            when (index) {
                                0 -> InnerCard(
                                    title = unreadConsumers.size.toString(),
                                    content = "Total \nUnread Meter",
                                    additionalText = "",
                                    progress = 100f - readProgress, // Unread progress
                                    peso = "",
                                    cardColor = MaterialTheme.colorScheme.primaryContainer,
                                    cardRoute = Routes.unreadList,
                                    bottomAdditionaltext = 0.dp,
                                    navController = navController
                                )
                                1 -> InnerCard(
                                    title = readConsumers.size.toString(),
                                    content = "Total \nRead Meter",
                                    additionalText = "",
                                    progress = readProgress,
                                    peso = "",
                                    textColor = MaterialTheme.colorScheme.secondary,
                                    cardRoute = Routes.readList,
                                    bottomAdditionaltext = 0.dp,
                                    navController = navController
                                )
                                2 -> InnerCard(
                                    title = penaltyConsumers.size.toString(),
                                    content = "Total Penalty",
                                    additionalText = "₱${NumberFormat.getNumberInstance(Locale.getDefault()).format(waterMeterDetails?.penaltyCharge ?: 0.0)}",
                                    progress = if (totalConsumers > 0) (penaltyConsumers.size / totalConsumers) * 100f else 0f,
                                    peso = "",
                                    textColor = MaterialTheme.colorScheme.secondary,
                                    cardRoute = Routes.penaltyList,
                                    navController = navController
                                )
                                3 -> InnerCard(
                                    title = NumberFormat.getNumberInstance(Locale.getDefault()).format(waterMeterDetails?.basicCharge ?: 0.0),
                                    titleFontsize = 50.sp,
                                    content = "Basic Charge",
                                    additionalText = "per cubic meter",
                                    progress = null,
                                    cardRoute = "",
                                    textColor = MaterialTheme.colorScheme.secondary,
                                    clickableStatus = false,
                                    navController = navController
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
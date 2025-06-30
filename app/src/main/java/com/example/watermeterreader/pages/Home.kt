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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.lazy.LazyVerticalGridScope
import androidx.navigation.NavController
import com.example.watermeterreader.BillingPeriod
import com.example.watermeterreader.InnerCard
import com.example.watermeterreader.Routes

@Composable
fun Home(navController: NavController) {
    // Outer card with top-left and top-right rounded corners
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 96.dp)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(1f)
                .fillMaxHeight(0.9f),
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
                modifier = Modifier
                    .fillMaxSize(),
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
                BillingPeriod(
                    dayFrom = "01",
                    monthYearFrom = "June\n 2025",
                    dayTo = "21",
                    monthYearTo = "June\n2025"
                )
                // LazyVerticalGrid for 2 cards per row with multiple rows
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier
                        .fillMaxSize()
                ) {

                    items(4) { index ->
                        when (index) {
                            0 -> InnerCard(
                                title = "23",
                                content = "Total \nUnread Meter",
                                additionalText = "",
                                progress = 55f,
                                peso = "",
                                cardColor = Color(0xFF4CAF50),
                                cardRoute = Routes.unreadList,
                                navController = navController
                            )
                            1 -> InnerCard(
                                title = "5",
                                content = "Total \nRead Meter",
                                additionalText = "",
                                progress = 20f,
                                peso = "",
                                textColor = MaterialTheme.colorScheme.secondary,
                                cardRoute = Routes.readList,
                                navController = navController
                            )
                            2 -> InnerCard(
                                title = "3",
                                content = "Total Penalty",
                                additionalText = "P25.00 per month",
                                progress = 45f,
                                peso = "",
                                textColor = MaterialTheme.colorScheme.secondary,
                                cardRoute = Routes.penaltyList,
                                navController = navController
                            )
                            3 -> InnerCard(
                                title = "126.02",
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


@Composable
fun <T> LazyVerticalGridScope.items(
    count: Int,
    itemContent: @Composable (Int) -> Unit
) {
    items(count) { index ->
        itemContent(index)
    }
}
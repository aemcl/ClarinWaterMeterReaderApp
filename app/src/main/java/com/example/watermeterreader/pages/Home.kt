package com.example.watermeterreader.pages

import android.R.attr.progress
import android.R.id.progress
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.lazy.LazyVerticalGridScope
import androidx.navigation.NavController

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
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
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
                // LazyVerticalGrid for 2 cards per row with multiple rows
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(27.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(0.5f)
                ) {
                    items(6) { index ->
                        when (index) {
                            0 -> InnerCard(
                                title = "01",
                                content = "June \n2025",
                                additionalText = "",
                                heightFraction = 0.45f,
                                progress = null,
                                topPadding = 0.dp,
                                bottomPadding = 0.dp
                            )
                            1 -> InnerCard(
                                title = "21",
                                content = "June \n2025",
                                additionalText = "",
                                heightFraction = 0.45f,
                                progress = null,
                                topPadding = 0.dp,
                                bottomPadding = 0.dp
                            )
                            2 -> InnerCard(
                                title = "23",
                                content = "Total Unread Meter",
                                additionalText = "",
                                heightFraction = 1.25f,
                                progress = 0.45f,
                                cardColor = Color(0xFF4CAF50),
                                topPadding = 40.dp,
                                bottomPadding = 0.dp
                            )
                            3 -> InnerCard(
                                title = "5",
                                content = "Total Read Meter",
                                additionalText = "",
                                heightFraction = 1.25f,
                                progress = 0.45f,
                                topPadding = 40.dp,
                                bottomPadding = 0.dp
                            )
                            4 -> InnerCard(
                                title = "3",
                                content = "Total Penalty",
                                additionalText = "P25.00 per month",
                                heightFraction = 1.10f,
                                progress = 0.45f,
                                cardColor = Color(0xFFF44336),
                                topPadding = 5.dp,
                                bottomPadding = 5.dp
                            )
                            5 -> InnerCard(
                                title = "P9.02",
                                content = "Basic Charge",
                                additionalText = "per cubic meter",
                                heightFraction = 1.10f,
                                progress = null,
                                topPadding = 5.dp,
                                bottomPadding = 5.dp
                            )
                        }
                    }
                }
                // Add Read Meter button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.5f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF4CAF50)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Read Meter",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .padding(16.dp)
                                .align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun InnerCard(
    title: String,
    content: String,
    additionalText: String,
    cornerRadius: Dp = 15.dp,
    heightFraction: Float,
    progress: Float? = null, // Progress as a fraction (0.0 to 1.0)
    cardColor: Color = Color.Gray,
    topPadding: Dp = 12.dp,
    bottomPadding: Dp = 12.dp// Default bottom padding
) {
    Card(
        modifier = Modifier
            .fillMaxWidth() // Full width within grid cell
            .heightIn(min = 0.dp, max = Dp.Infinity) // Allow dynamic height
            .aspectRatio(1f / heightFraction) // Adjust height based on fraction
            .padding(top = topPadding, bottom = bottomPadding), // Apply only bottom padding to the Card
        shape = RoundedCornerShape(cornerRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(0.dp), // Reset internal padding to avoid overlap
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        fontSize = 64.sp,
                        color = Color.White,
                        modifier = Modifier
                            .padding(start = 10.dp)
                    )
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp).padding(topPadding)
                    )
                    Text(
                        text = additionalText,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            // Add progress bar if specified
            progress?.let {
                LinearProgressIndicator(
                    progress = { it }, // Pass the progress fraction as a lambda
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f)
                )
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
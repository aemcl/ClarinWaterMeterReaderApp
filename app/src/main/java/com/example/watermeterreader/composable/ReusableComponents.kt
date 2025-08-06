package com.example.watermeterreader.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.R
import com.example.watermeterreader.Routes
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel

@Composable
fun OptionItem(
    iconRes: ImageVector,
    text: String,
    route: String,
    navController: NavController
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = {
                navController.currentBackStackEntry?.savedStateHandle?.set("selectedIndex", 3)
                navController.navigate(route) {
                    popUpTo(Routes.mainscreen) { inclusive = false }
                }
            })
            .padding(top = 5.dp)
            .padding(vertical = 5.dp, horizontal = 25.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = iconRes,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 20.dp)
                    .size(32.dp)
            )
            Text(text = text, fontSize = 22.sp)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(32.dp)
        )
    }
}

//for cards details in History, Unread, Read, Penalty, and Notifications
@Composable
fun ListCard(
    label: String,
    secondText: String,
    thirdText: String,
    @DrawableRes image: Int? = null,
    icon: ImageVector? = null,
    uniqueReadingRoute: String,
    navController: NavController,
    isClickable: Boolean = true
    /*status: Boolean*/
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp, horizontal = 18.dp)
            .then(
                if (isClickable) {
                    Modifier.clickable { navController.navigate(uniqueReadingRoute) }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(10.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onPrimary)

    ) {
        Row(
            modifier = Modifier.padding(15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimary)//circle holder for icon and profile pic
            ){
                image?.let {
                    Image(
                        painter = painterResource(id = it),
                        contentDescription = "Profile Image",
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                    )
                }

                icon?.let {
                    Icon(
                        imageVector = it,
                        contentDescription = "Status Icon",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .size(50.dp)

                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
            ) {
                Text(text = label, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(text = secondText, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 1.2.em)
                Text(text = thirdText, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun InputField(
    label: String,
    status: Boolean,
    value: String,
    textColor: Color,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 18.sp, color = textColor) },
        readOnly = status,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.secondary,
            focusedLabelColor = MaterialTheme.colorScheme.primary
        ),
        shape = RoundedCornerShape(8.dp)
    )
}

//for meter reading details
@Composable
fun DetailItem(label: String, value: String, textColor: Color = MaterialTheme.colorScheme.secondary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = textColor)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = textColor)
    }
}

//Dashboard
@Composable
fun InnerCard(
    title: String,
    content: String,
    additionalText: String,
    progress: Float? = null, //progress bar
    cardColor: Color = MaterialTheme.colorScheme.onPrimary,
    textColor: Color = MaterialTheme.colorScheme.onPrimary,
    cardRoute: String,
    clickableStatus: Boolean = true,
    navController: NavController
) {
    val titleFontSize = if (cardRoute.isEmpty() && !clickableStatus) {
        when {
            title.length > 6 -> 30.sp // Very long barangay name
            title.length > 5 -> 48.sp  // Moderately long barangay name
            else -> 52.sp              // Short barangay name
        }
    } else {
        52.sp // Default font size for other cards (unread, read, penalty)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = clickableStatus) { navController.navigate(cardRoute) }
            .heightIn(min = 0.dp, max = Dp.Infinity)
            .aspectRatio(1f),
        shape = RoundedCornerShape(15.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                lineHeight = 36.sp,
                fontSize = titleFontSize,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = content,
                fontSize = 20.sp,
                color = textColor,
            )
            Text(
                text = additionalText,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primaryContainer
            )
            if (progress != null) {
                Row(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp),
                        color = textColor,
                        trackColor = cardColor.copy(alpha = 0.5f),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${progress.toInt()}%",
                        fontSize = 12.sp,
                        color = textColor,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

//dashboard (billing period cards)
@Composable
fun BillingPeriod(waterMeterDetailsViewModel: WaterMeterDetailsViewModel) {
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Left date section (Last Read Date)
            Card(
                modifier = Modifier
                    .width(164.dp)
                    .height(76.dp),
                shape = RoundedCornerShape(15.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${waterMeterDetails?.billingPeriodDayFrom ?: "N/A"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 52.sp,
                                modifier = Modifier.alignByBaseline().padding(top = 8.dp)
                            )
                            Text(
                                text = "${waterMeterDetails?.billingPeriodMonthFrom ?: "N/A"}\n${waterMeterDetails?.billingPeriodYearFrom ?: "N/A"}",
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 17.dp)
                            )
                        }
                    }
                }
            }

            // Arrow in the center
            Text(
                text = "→",
                fontSize = 50.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Right date section (Due Date)
            Card(
                modifier = Modifier
                    .width(175.dp)
                    .height(80.dp),
                shape = RoundedCornerShape(15.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${waterMeterDetails?.billingPeriodDayTo ?: "N/A"}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 52.sp,
                                modifier = Modifier.alignByBaseline().padding(top = 8.dp)
                            )
                            Text(
                                text = "${waterMeterDetails?.billingPeriodMonthTo ?: "N/A"}\n${waterMeterDetails?.billingPeriodYearTo ?: "N/A"}",
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 17.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

// Used in Settings and Profile
@Composable
fun SettingsProfileLayout(
    navController: NavController,
    @DrawableRes profileImageRes: Int,
    content: @Composable ColumnScope.() -> Unit
) {
    var showImagePreviewDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Profile",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = { navController.popBackStack() },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(25.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top,
                    content = content
                )
            }
        }

        //Profile picture
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 98.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Outer Box for green border
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                // Inner Box for profile picture
                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .align(Alignment.Center)
                        .clickable { showImagePreviewDialog = true }
                ){
                    Image(
                        painter = painterResource(id = R.drawable.user),
                        contentDescription = "Logo"
                    )
                }
            }
        }
    }
    if (showImagePreviewDialog) {
        ImagePreviewOverlay(
            imageRes = profileImageRes,
            onDismissRequest = { showImagePreviewDialog = false }
        )
    }
}

@Composable
fun ImagePreviewOverlay(
    @DrawableRes imageRes: Int,
    onDismissRequest: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false) // Allow dialog to use full screen width
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f)) // Dark semi-transparent background
                .clickable(onClick = onDismissRequest), // Dismiss by clicking background
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.9f) // Image card takes 90% of screen width
                    .aspectRatio(1f)    // Keep it square, adjust if your images are different
                    .clickable(onClick = {}) // To prevent click through to the background dismiss
            ) {
                Box(contentAlignment = Alignment.Center) { // Center image within the card
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = "Image Preview",
                        contentScale = ContentScale.Fit, // Fit the image within the card bounds
                        modifier = Modifier.fillMaxSize()
                    )
                    // Close button at the top-right of the Card
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Preview",
                            tint = MaterialTheme.colorScheme.onSurface // Or a more contrasting color
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun SupportFormat(
    title:  String,
    question:  String,
    content: String
) {
    Column {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Left,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        if (question.isNotEmpty()) {
            Text(
                text = question,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Text(
            text = content,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 20.sp
        )
    }
}

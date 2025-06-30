package com.example.watermeterreader

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController


// Reusable Option Item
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
            .clickable(onClick = {navController.navigate(route)})
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = iconRes,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = text)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null
        )
    }
}


// Reusable List Card
@Composable
fun ListCard(
    name: String,
    address: String,
    accountNumber: String,
    @DrawableRes image: Int? = null,
    icon: ImageVector? = null,
    /*status: Boolean*/
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp, horizontal = 8.dp),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            ){

                // Only render Image if image resource is provided
                image?.let {
                    Image(
                        painter = painterResource(id = it),
                        contentDescription = "Profile Image",
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                    )
                }
                // Render icon if provided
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
                Text(text = name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(text = address, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 0.9.em)
                Text(text = accountNumber, fontSize = 14.sp)
            }
            /*Icon(
                imageVector = if (status) Icons.Default.CheckCircle else Icons.Default.Close,
                contentDescription = if (status) "Completed" else "Pending",
                tint = if (status) Color.Green else Color.Red,
                modifier = Modifier.size(24.dp)
            )*/
        }
    }
}

// Reusable Input Field
@Composable
fun InputField(label: String, status: Boolean, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        readOnly = status,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}

// Reusable Detail Item
@Composable
fun DetailItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(value, fontSize = 16.sp)
    }
}

@Composable
fun InnerCard(
    title: String,
    content: String,
    titleFontsize: TextUnit = 70.sp,
    peso: String = "₱",
    additionalText: String,
    progress: Float? = null, //progress bar
    cardColor: Color = MaterialTheme.colorScheme.onPrimary,
    textColor: Color = MaterialTheme.colorScheme.onPrimary,
    cardRoute: String,
    clickableStatus: Boolean = true,
    navController: NavController
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = clickableStatus){navController.navigate(cardRoute)}
            .heightIn(min = 0.dp, max = Dp.Infinity)
            .aspectRatio(1f)
            .padding(bottom = 5.dp),
        shape = RoundedCornerShape(15.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column {
            Text(
                text = buildAnnotatedString {
                    // Peso sign with smaller font size
                    withStyle(style = SpanStyle(fontSize = 24.sp)) {
                        append(peso)
                    }
                    // Title with larger font size and other styles
                    withStyle(
                        style = SpanStyle(
                            fontSize = titleFontsize,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    ) {
                        append(title)
                    }
                },
                modifier = Modifier.padding(start = 10.dp, top = 15.dp)
            )
            Text(
                text = content,
                fontSize = 20.sp,
                color = textColor,
                modifier = Modifier.padding(start = 10.dp, top = 10.dp)
            )
            Text(
                text = additionalText,
                fontSize = 12.sp,
                color = textColor,
                modifier = Modifier.padding(start = 10.dp)
            )
            if (progress != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, top = 10.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp),
                        color = textColor,
                        trackColor = cardColor.copy(alpha = 0.3f),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${progress.toInt()}%",
                        fontSize = 13.sp,
                        color = textColor,
                        modifier = Modifier
                            .padding(start = 5.dp) // Small gap between progress bar and text
                    )
                }
            }
        }
    }
}

@Composable
fun BillingPeriod(
    dayFrom: String,
    monthYearFrom: String,
    dayTo: String,
    monthYearTo: String
) {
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left date section
            Card(
                modifier = Modifier
                    .width(167.dp)
                    .height(80.dp),
                shape = RoundedCornerShape(15.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Box(modifier = Modifier.fillMaxSize()){
                    Box(modifier = Modifier
                        .fillMaxSize(),
                        contentAlignment = Alignment.CenterStart){
                        Row {
                            Text(
                                text = dayFrom,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary,
                                fontSize = 70.sp,
                                modifier = Modifier.padding(vertical = 2.dp, horizontal = 7.dp).padding(start = 15.dp)
                            )
                            Text(
                                text = monthYearFrom,
                                color = MaterialTheme.colorScheme.secondary,
                                fontSize = 20.sp,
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

            // Right date section
            Card(
                modifier = Modifier
                    .width(175.dp)
                    .height(80.dp),
                shape = RoundedCornerShape(15.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Box(modifier = Modifier.fillMaxSize()){
                    Box(modifier = Modifier
                        .fillMaxSize(),
                        contentAlignment = Alignment.CenterStart){
                        Row {
                            Text(
                                text = dayTo,
                                fontWeight = FontWeight.Bold,
                                fontSize = 70.sp,
                                modifier = Modifier.padding(vertical = 2.dp, horizontal = 7.dp).padding(start = 15.dp)
                            )
                            Text(
                                text = monthYearTo,
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
package com.example.watermeterreader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController

@Composable
fun MeterReading(navController: NavController) {
    val viewModel: MeterReadingViewModel = viewModel()
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Meter Reading",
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
    ) {paddingValues: PaddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(vertical = 20.dp, horizontal = 20.dp)
                    .padding(bottom = 90.dp),
                shape = RoundedCornerShape(
                    topStart = 45.dp,
                    topEnd = 45.dp,
                    bottomStart = 45.dp,
                    bottomEnd = 45.dp
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        text = "Enter Meter Reading",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        viewModel.digitStates.forEachIndexed { index, state ->
                            TextField(
                                value = state.value,
                                onValueChange = { newValue ->
                                    if (newValue.all { it.isDigit() } && newValue.length <= 1) {
                                        state.value = newValue
                                        if (newValue.isNotEmpty() && index < 3) {
                                            focusManager.moveFocus(FocusDirection.Next)
                                        } else if (newValue.isEmpty() && index > 0) {
                                            focusManager.moveFocus(FocusDirection.Previous)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(50.dp, 75.dp)
                                    .border(
                                        1.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(Color.Transparent)
                                    .padding(horizontal = .2.dp),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    textAlign = TextAlign.Center,
                                    fontSize = 35.sp,
                                    color =  MaterialTheme.colorScheme.onPrimary,
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        }
                    }

                    Text(
                        "Enter Consumer Name or Water Meter No.",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 100.dp)
                    )
                    InputField("Name or Water Meter No.", false, "", MaterialTheme.colorScheme.onPrimary) { newValue ->
                        viewModel.consumer = newValue
                        if (newValue.isNotEmpty()) {
                            viewModel.showDetails = true
                            viewModel.meterReading = viewModel.digitStates.joinToString("") { it.value }
                        }
                    }

                    if (viewModel.showDetails) {
                        Spacer(modifier = Modifier.height(16.dp))
                        DetailItem("Meter Serial Number:",viewModel.meterSerial, MaterialTheme.colorScheme.onPrimary)
                        DetailItem("Account Number:", viewModel.accountNumber,MaterialTheme.colorScheme.onPrimary)
                        DetailItem("Consumer Name:", viewModel.consumerName,MaterialTheme.colorScheme.onPrimary)
                        DetailItem("Service Address:", viewModel.serviceAddress,MaterialTheme.colorScheme.onPrimary)
                        DetailItem("Consumer Type:", viewModel.consumerType,MaterialTheme.colorScheme.onPrimary)
                        DetailItem("Previous Reading:", viewModel.previousReading,MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()

                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Checkbox(
                            checked = viewModel.isChecked,
                            onCheckedChange = { viewModel.isChecked = it },
                            modifier = Modifier.padding(end = 1.dp)
                        )
                        Text(
                            text = "I confirm that the reading is correct.",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Button(
                        onClick = {
                            navController.navigate(Routes.readingdetails)

                            /*val meterReading = viewModel.digitStates.joinToString("") { it.value }
                           if (meterReading.length == 7 && viewModel.isChecked) {
                               /* Handle Submit Readings with meterReading */

                           }*/
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text("Submit", fontSize = 25.sp)
                    }
                    Button(
                        onClick = {
                            viewModel.resetFields()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(vertical = 4.dp, horizontal = 20.dp)
                            .padding(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text("Try Again", color = MaterialTheme.colorScheme.secondary, fontSize = 25.sp)
                    }
                   Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
fun MeterReadingDetails(navController: NavController) {
    val viewModel: MeterReadingViewModel = viewModel()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Meter Reading",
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
    ) {paddingValues->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            DetailItem("Meter Serial Number:", viewModel.meterSerial, MaterialTheme.colorScheme.onSurface)
            DetailItem("Account Number:", viewModel.accountNumber, MaterialTheme.colorScheme.onSurface)
            DetailItem("Consumer Name:", viewModel.consumerName, MaterialTheme.colorScheme.onSurface)
            DetailItem("Service Address:", viewModel.serviceAddress, MaterialTheme.colorScheme.onSurface)
            DetailItem("Consumer Type:", viewModel.consumerType, MaterialTheme.colorScheme.onSurface)
            Text("\n")
            DetailItem("Meter Loan:", viewModel.meterloan, MaterialTheme.colorScheme.onSurface)
            DetailItem("Other Charges:", viewModel.othercharges, MaterialTheme.colorScheme.onSurface)
            DetailItem("Previous Reading:", viewModel.previousReading, MaterialTheme.colorScheme.onSurface)
            DetailItem("Present Reading:", viewModel.presentReading, MaterialTheme.colorScheme.onSurface)
            DetailItem("Cubic Meter Used:", viewModel.cubicmeterused, MaterialTheme.colorScheme.onSurface)

            //for total amount
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Current Amount Due: ₱ ",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(vertical = 45.dp)
                )
                Text(viewModel.amount, fontSize = 75.sp, color = MaterialTheme.colorScheme.primary)
            }

            // Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(
                    onClick = { navController.navigate(Routes.seebill) },
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary )
                ) {
                    Text("See Bill", fontSize = 20.sp)
                }
                Button(
                    onClick = {/* add overlay for printing status*/ },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "Print",
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp)) // Add spacing between icon and text
                        Text("Print", fontSize = 20.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun Bill(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Bill",
                actionIcon = Icons.Filled.Print,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) {paddingValues->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            //Insert Bill here
        }
    }
}
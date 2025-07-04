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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel

@Composable
fun MeterReading(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = viewModel(),
    meterReadingViewModel: MeterReadingViewModel = viewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = viewModel()
) {
    val meterReading by meterReadingViewModel.meterReading.collectAsStateWithLifecycle()
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()

    // State for search input, error messages, and UI control
    var searchInput by remember { mutableStateOf("") }
    var isChecked by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // State for the four single-digit input fields
    val digitStates = List(4) { remember { mutableStateOf("") } }

    // Combine digits to form present reading
    val presentReading = digitStates.joinToString("") { it.value }

    // Calculate if submit button should be enabled
    val isSubmitEnabled = isChecked &&
            presentReading.length == 4 &&
            presentReading.all { it.isDigit() } &&
            consumer != null &&
            (presentReading.toIntOrNull() ?: 0) <= (consumer?.previousReading ?: Int.MAX_VALUE)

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
                        digitStates.forEachIndexed { index, state ->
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
                    // Search field for consumer name or meter serial number
                    Text(
                        "Enter Consumer Name or Water Meter No.",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 100.dp)
                    )
                    TextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        label = { Text("Consumer Name or Meter Serial No.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )

                    // Search button
                    Button(
                        onClick = {
                            consumerViewModel.searchConsumer(searchInput) { success ->
                                if (success) {
                                    // Fetch the latest meter reading for this consumer
                                    consumer?.consumerAccountNumber?.let { accountNumber ->
                                        meterReadingViewModel.getMeterReadingByConsumer(accountNumber)
                                    }
                                } else {
                                    errorMessage = "Consumer not found"
                                    showErrorDialog = true
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Text("Search")
                    }

                    // Display consumer details if found
                    if (consumer != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        DetailItem("Meter Serial Number:", "${consumer?.meterSerialNumber}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Account Number:", "${consumer?.consumerAccountNumber}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Consumer Name:", "${consumer?.consumerName}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Service Address:", "${consumer?.serviceAddress}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Consumer Type:", "${consumer?.consumerType}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Previous Reading:", "${consumer?.previousReading}", MaterialTheme.colorScheme.onSurface)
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
                            checked = isChecked,
                            onCheckedChange = { isChecked = it },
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
                            val reading = presentReading.toIntOrNull()
                            if (reading != null && consumer != null && reading > consumer!!.previousReading) {
                                errorMessage = "Present reading cannot be greater than previous reading (${consumer!!.previousReading})"
                                showErrorDialog = true
                            } else if (reading != null && consumer != null) {
                                meterReadingViewModel.saveMeterReading(
                                    consumerAccountNumber = consumer!!.consumerAccountNumber,
                                    presentReading = reading,
                                    previousReading = consumer!!.previousReading,
                                    waterMeterDetailsViewModel = waterMeterDetailsViewModel
                                )
                                navController.navigate(Routes.readingdetails)
                            }
                        },
                        enabled = isSubmitEnabled,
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
                            searchInput = ""
                            digitStates.forEach { it.value = "" }
                            isChecked = false
                            consumerViewModel.resetConsumer()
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
        if (showErrorDialog){
            AlertDialog(
                onDismissRequest = { showErrorDialog = false },
                title = { Text("Error") },
                text = { Text(errorMessage) },
                confirmButton = {
                    Button(onClick = { showErrorDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                        Text("OK")
                    }
                }

            )
        }
    }
}

@Composable
fun MeterReadingDetails(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = viewModel(),
    meterReadingViewModel: MeterReadingViewModel = viewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = viewModel()
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val meterReading by meterReadingViewModel.meterReading.collectAsStateWithLifecycle()
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()

    // Fetch the latest meter reading and water meter details when composable loads
    LaunchedEffect(consumer?.consumerAccountNumber) {
        consumer?.consumerAccountNumber?.let { accountNumber ->
            meterReadingViewModel.getMeterReadingByConsumer(accountNumber)
        }
    }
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
        ) {//add logic that if unsay nga consumerAccountNumber/consumerName, maoy mo display yung details
            Spacer(modifier = Modifier.height(16.dp))

                DetailItem("Meter Serial Number:", "${consumer?.meterSerialNumber}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Account Number:", "${consumer?.consumerAccountNumber}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Consumer Name:", "${consumer?.consumerName}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Service Address:", "${consumer?.serviceAddress}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Consumer Type:", "${consumer?.consumerType}", MaterialTheme.colorScheme.onSurface)
                Text("\n")
                DetailItem("Meter Loan:", "${waterMeterDetails?.meterloan}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Other Charges:", "${waterMeterDetails?.otherCharges}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Previous Reading:", "${consumer?.previousReading}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Present Reading:", "${meterReading?.presentReading}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Cubic Meter Used:", "${meterReading?.cubicMeterUsed}", MaterialTheme.colorScheme.onSurface)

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
                    Text("${meterReading?.amount}", fontSize = 75.sp, color = MaterialTheme.colorScheme.primary)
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
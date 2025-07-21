@file:Suppress("KotlinConstantConditions")

package com.example.watermeterreader

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.example.watermeterreader.composable.DetailItem
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.utils.PrinterSelectionScreen
import com.example.watermeterreader.utils.printReceipt
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel

@SuppressLint("DefaultLocale")
@Composable
fun Bill(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel(),
    consumerAccountNumber: String
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val meterReading by meterReadingViewModel.currentMeterReadingDetails.collectAsStateWithLifecycle()
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val userData by userViewModel.userData.collectAsStateWithLifecycle()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) }
    var selectedPrinter by remember { mutableStateOf<BluetoothConnection?>(null) }
    var showPrinterSelection by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(consumerAccountNumber) {
        if (consumerAccountNumber.isBlank()) {
            errorMessage = "Invalid account number provided."
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        consumerViewModel.searchConsumerByAccountNumber(consumerAccountNumber) { success ->
            if (success) {
                meterReadingViewModel.fetchLatestReadingDetailsForConsumer(consumerAccountNumber)
            } else {
                errorMessage = "Consumer not found for account number: $consumerAccountNumber"
            }
            isLoading = false
        }
    }

    if (showPrintDialog) {
        AlertDialog(
            onDismissRequest = { showPrintDialog = false },
            title = { Text(if (isPrintingSuccess == true) "Print Success" else "Print Error") },
            text = { Text(printStatusMessage) },
            confirmButton = {
                TextButton(onClick = { showPrintDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Bill",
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
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage ?: "An error occurred",
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            consumer != null && meterReading != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.Start
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Bill Details",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    DetailItem("Meter Serial Number", consumer?.meterSerialNumber ?: "N/A")
                    DetailItem("Account Number", consumer?.consumerAccountNumber ?: "N/A")
                    DetailItem("Consumer Name", consumer?.consumerName ?: "N/A")
                    DetailItem("Service Address", consumer?.serviceAddress ?: "N/A")
                    DetailItem("Consumer Type", consumer?.consumerType ?: "N/A")
                    DetailItem(
                        "Billing Period",
                        waterMeterDetails?.let {
                            "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " +
                                    "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}"
                        } ?: "N/A"
                    )
                    DetailItem("Meter Loan", consumer?.meterloan?.formatAsCurrency() ?: "N/A")
                    DetailItem("Other Charges", consumer?.otherCharges?.formatAsCurrency() ?: "N/A")
                    DetailItem(
                        "Previous Reading",
                        meterReading?.previousReading?.toString() ?: "N/A"
                    )
                    DetailItem("Present Reading", meterReading?.presentReading?.toString() ?: "N/A")
                    DetailItem(
                        "Cubic Meter Used",
                        meterReading?.cubicMeterUsed?.toString() ?: "N/A"
                    )
                    DetailItem(
                        "Rate Applied (₱/m³)",
                        meterReading?.ratePerCubicMeter?.formatAsCurrency() ?: "N/A"
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Amount Due",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = meterReading?.amount?.formatAsCurrency() ?: "₱0.00",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (consumer != null && meterReading != null) {
                                printReceipt(
                                    context = context,
                                    printerConnection = selectedPrinter,
                                    consumer = consumer!!,
                                    meterReading = meterReading!!,
                                    waterMeterDetails = waterMeterDetails,
                                    userData = userData!!,
                                    onResult = { success, message ->
                                        printStatusMessage = message
                                        isPrintingSuccess = success
                                        showPrintDialog = true
                                    }
                                )
                            } else {
                                printStatusMessage = "Consumer or meter reading data missing"
                                isPrintingSuccess = false
                                showPrintDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = consumer != null && meterReading != null
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = "Print",
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Print Bill")
                        }
                    }
                }
            }
        }
        if (showPrinterSelection) {
            PrinterSelectionScreen { printer ->
                selectedPrinter = printer
                showPrinterSelection = false
            }
        }
    }
}

@SuppressLint("DefaultLocale")
fun Double.formatAsCurrency(): String {
    return String.format("₱%.2f", this)
}

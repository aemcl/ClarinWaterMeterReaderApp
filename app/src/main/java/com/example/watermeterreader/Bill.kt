@file:Suppress("KotlinConstantConditions")

package com.example.watermeterreader

import android.annotation.SuppressLint
import android.util.Log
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.dantsu.escposprinter.textparser.PrinterTextParserImg
import com.example.watermeterreader.composable.DetailItem
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.utils.PrinterSelectionScreen
import com.example.watermeterreader.utils.printReceipt
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
@SuppressLint("DefaultLocale")
@Composable
fun Bill(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel(),
    readingID: String
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val meterReading by meterReadingViewModel.currentMeterReadingDetails.collectAsStateWithLifecycle()
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val userData by userViewModel.userData.collectAsStateWithLifecycle()

    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) }
    var selectedPrinter by remember { mutableStateOf<BluetoothConnection?>(null) }
    var showPrinterSelection by remember { mutableStateOf(false) }
    var showPrintPreview by remember { mutableStateOf(false) }
    var printPreviewText by remember { mutableStateOf("") }
    val context = LocalContext.current
    // Function to generate preview text (same as in printReceipt but without printer-specific tags)
    @SuppressLint("SimpleDateFormat")
    fun generatePrintPreviewText(): String {
        return buildString {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val billingPeriod = waterMeterDetails?.let {
                "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " +
                        "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}"
            } ?: "N/A"
            append("Republic of the Philippines\n")
            append("Province of Bohol\n")
            append("MUNICIPALITY OF CLARIN\n")
            append("\n")
            append("CLARIN WATERWORKS SYSTEM\n")
            append("--------------------------------\n")
            append("WATER READING AND BILLING\n")
            append("SERVICE INFORMATION\n")
            append("Account Number: ${consumer?.consumerAccountNumber ?: "N/A"}\n")
            append("Consumer Name: ${consumer?.consumerName ?: "N/A"}\n")
            append("Service Address: ${consumer?.serviceAddress ?: "N/A"}\n")
            append("Consumer Type: ${consumer?.consumerType ?: "N/A"}\n")
            append("\n")
            append("METERING INFORMATION\n")
            append("Meter Serial Number: ${consumer?.meterSerialNumber ?: "N/A"}\n")
            append("Present Reading: ${meterReading?.presentReading ?: "N/A"}\n")
            append("Previous Reading: ${meterReading?.previousReading ?: "N/A"}\n")
            append("Cubic Meter Used: ${meterReading?.cubicMeterUsed ?: "N/A"}\n")
            append("\n")
            append("BILLING DETAILS\n")
            append("Billing Period: $billingPeriod\n")
            append("Reading Date: ${meterReading?.readingDate?.toDate()?.let { format.format(it) } ?: "N/A"}\n")
            append("Due Date: ${waterMeterDetails?.billingPeriodTo?.toDate()?.let { format.format(it) } ?: "N/A"}\n")
            append("Basic Charge: ${meterReading?.ratePerCubicMeter?.formatAsCurrency() ?: "N/A"}\n")
            append("Meter Loan: ${consumer?.meterloan?.formatAsCurrency() ?: "N/A"}\n")
            append("Other Charges: ${consumer?.otherCharges?.formatAsCurrency() ?: "N/A"}\n")
            append("\n")
            append("Current Amount Due: ${meterReading?.amount?.formatAsCurrency() ?: "₱0.00"}\n")
            append("================================\n")
            append("\n")
            append("Meter Reader: ${userData?.name ?: "N/A"}\n")
            append("Bill Received: ${format.format(Date())}\n")
            append("No: ${meterReading?.readingID ?: "N/A"}\n")
            append("Date Received: ${format.format(Date())}\n")
            append("\n")
            append("================================\n")
            append("Reminders:\n")
            append("1. Please examine the bill carefully, if no complaint is made within 3 days after receipt, the bill is considered true and correct.\n")
            append("2. Payments must be received not later than the due date to avoid late payment fees and disconnection notices.\n")
            append("\n")
            append("================================\n")
//            append("Barcode: ${consumer?.consumerAccountNumber ?: "N/A"}\n")
//            append("QR Code: https://yourwatercompany.com/\n")
        }
    }

    LaunchedEffect(readingID) {
        if (readingID.isBlank()) {
            errorMessage = "Invalid reading ID provided."
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        Log.d("Bill", "Fetching reading for ID: $readingID")
        meterReadingViewModel.fetchReadingById(readingID)

        var retryCount = 0
        val maxRetries = 3
        while (retryCount < maxRetries && meterReading == null) {
            delay(1000)
            Log.d("Bill", "Retry $retryCount: Fetching reading for ID: $readingID")
            meterReadingViewModel.fetchReadingById(readingID)
            retryCount++
        }
        if (meterReading == null) {
            errorMessage = "Reading not found for ID: $readingID after $maxRetries retries."
            isLoading = false
            return@LaunchedEffect
        }
        meterReading?.consumerAccountNumber?.let { accountNumber ->
            Log.d("Bill", "Fetching consumer for account: $accountNumber")
            consumerViewModel.searchConsumerByAccountNumber(accountNumber) { success ->
                if (success) {
                    waterMeterDetailsViewModel.getWaterMeterDetailsByID()
                    Log.d("Bill", "Consumer fetched successfully for account: $accountNumber")
                } else {
                    errorMessage = "Consumer not found for account: $accountNumber"
                    Log.e("Bill", "Failed to fetch consumer for account: $accountNumber")
                }
                isLoading = false
            }
        } ?: run {
            errorMessage = "Reading data not available for ID: $readingID"
            Log.e("Bill", "No consumer account number in reading for ID: $readingID")
            meterReadingViewModel.forceSyncPendingReadings()
            isLoading = false
        }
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
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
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
                        "A. SERVICE INFORMATION",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    DetailItem("Account Number", consumer?.consumerAccountNumber ?: "N/A")
                    DetailItem("Consumer Name", consumer?.consumerName ?: "N/A")
                    DetailItem("Service Address", consumer?.serviceAddress ?: "N/A")
                    DetailItem("Consumer Type", consumer?.consumerType ?: "N/A")
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        "B. METERING INFORMATION",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    DetailItem("Meter Serial Number", consumer?.meterSerialNumber ?: "N/A")
                    DetailItem("Previous Reading", meterReading?.previousReading?.toString() ?: "N/A")
                    DetailItem("Present Reading", meterReading?.presentReading?.toString() ?: "N/A")
                    DetailItem("Cubic Meter Used", meterReading?.cubicMeterUsed?.toString() ?: "N/A")
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        "C. BILLING DETAILS",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    DetailItem("Billing Period:", waterMeterDetails?.let { "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " + "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}" } ?: "N/A")
                    DetailItem("Reading Date:", meterReading?.readingDate?.toDate()?.let { dateFormat.format(it) } ?: "N/A")
                    DetailItem("Due Date:", waterMeterDetails?.billingPeriodTo?.toDate()?.let { dateFormat.format(it) } ?: "N/A")
                    DetailItem("Basic Charge: ", meterReading?.ratePerCubicMeter?.formatAsCurrency() ?: "N/A")
                    DetailItem("Meter Loan", consumer?.meterloan?.formatAsCurrency() ?: "N/A")
                    DetailItem("Other Charges", consumer?.otherCharges?.formatAsCurrency() ?: "N/A")
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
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
                            // Generate and show print preview
                            printPreviewText = generatePrintPreviewText()
                            showPrintPreview = true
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
        // Print Preview Dialog
        if (showPrintPreview) {
            AlertDialog(
                onDismissRequest = { showPrintPreview = false },
                title = { Text("Print Preview") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = printPreviewText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showPrintPreview = false
                        showPrinterSelection = true
                    }) {
                        Text("Print")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPrintPreview = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
        // Print Status Dialog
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
        // Printer Selection Dialog
        if (showPrinterSelection) {
            PrinterSelectionScreen { printer ->
                selectedPrinter = printer
                showPrinterSelection = false
                if (printer != null && consumer != null && meterReading != null && userData != null) {
                    printReceipt(
                        context = context,
                        printerConnection = printer,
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
                    printStatusMessage = when {
                        printer == null -> "Printer not selected."
                        consumer == null || meterReading == null -> "Consumer or meter reading data missing."
                        else -> "User data missing."
                    }
                    isPrintingSuccess = false
                    showPrintDialog = true
                }
            }
        }
    }
}

@SuppressLint("DefaultLocale")
fun Double.formatAsCurrency(): String {
    return String.format("₱%.2f", this)
}
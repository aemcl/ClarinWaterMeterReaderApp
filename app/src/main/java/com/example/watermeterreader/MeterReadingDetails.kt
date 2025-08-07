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
import androidx.compose.material3.ButtonDefaults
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.example.watermeterreader.composable.DetailItem
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.utils.PrinterSelectionScreen
import com.example.watermeterreader.utils.generatePrintPreviewText
import com.example.watermeterreader.utils.printReceipt
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@SuppressLint("DefaultLocale")
@Composable
fun MeterReadingDetails(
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

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

    var selectedPrinter by remember { mutableStateOf<BluetoothConnection?>(null) }
    var showPrinterSelection by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) }
    var showPrintPreview by remember { mutableStateOf(false) }
    var printPreviewText by remember { mutableStateOf("") }

    LaunchedEffect(readingID) {
        if (readingID.isBlank()) {
            errorMessage = "Invalid reading ID provided."
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        Log.d("MeterReadingDetails", "Fetching reading for ID: $readingID")
        meterReadingViewModel.fetchReadingById(readingID)

        var retryCount = 0
        val maxRetries = 3
        while (retryCount < maxRetries && meterReading == null) {
            delay(1000)
            Log.d("MeterReadingDetails", "Retry $retryCount: Fetching reading for ID: $readingID")
            meterReadingViewModel.fetchReadingById(readingID)
            retryCount++
        }
        if (meterReading == null) {
            errorMessage = "Reading not found for ID: $readingID after $maxRetries retries."
            isLoading = false
            return@LaunchedEffect
        }
        meterReading?.consumerId?.let { accountNumber ->
            Log.d("MeterReadingDetails", "Fetching consumer for account: $accountNumber")
            consumerViewModel.searchConsumerByAccountNumber(accountNumber) { success ->
                if (success) {
                    waterMeterDetailsViewModel.getWaterMeterDetails()
                    Log.d("MeterReadingDetails", "Consumer fetched successfully for account: $accountNumber")
                } else {
                    errorMessage = "Consumer not found for reading ID: $readingID"
                    Log.e("MeterReadingDetails", "Failed to fetch consumer for account: $accountNumber")
                }
                isLoading = false
            }
        } ?: run {
            errorMessage = "Reading data not available for ID: $readingID"
            Log.e("MeterReadingDetails", "No consumer account number in reading for ID: $readingID")
            meterReadingViewModel.forceSyncPendingReadings()
            isLoading = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Meter Reading Details",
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
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            consumer != null && meterReading != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 30.dp)
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    DetailItem("Meter Serial Number:", consumer?.meterSerial ?: "N/A")
                    DetailItem("Account Number:", consumer?.consumerId ?: "N/A")
                    DetailItem("Consumer Name:", consumer?.consumerName ?: "N/A")
                    DetailItem("Service Address:", consumer?.barangay ?: "N/A")
                    DetailItem("Consumer Type:", consumer?.consumerType ?: "N/A")
                    DetailItem("Billing Period", waterMeterDetails?.let {
                        "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - \n" +
                                "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}" } ?: "N/A")
                    Spacer(modifier = Modifier.height(8.dp))
                    DetailItem("Meter Loan:", consumer?.meterloan?.toString() ?: "N/A")
                    DetailItem("Other Charges:", "₱${String.format("%.2f", consumer?.otherCharges ?: 0.0)}")
                    DetailItem("Previous Reading:", meterReading?.previousReading?.toString() ?: "N/A")
                    DetailItem("Present Reading:", meterReading?.presentReading?.toString() ?: "N/A")
                    DetailItem("Cubic Meter Used:", meterReading?.cubicMeterUsed?.toString() ?: "N/A")
                    DetailItem("Rate Applied (₱/m³):", "₱${String.format("%.2f", meterReading?.ratePerCubicMeter ?: 0.0)}")
                    DetailItem("Reading Date:", meterReading?.readingDate?.toDate()?.let { dateFormat.format(it) } ?: "N/A")
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Current Amount Due: ₱",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            String.format("%.2f", meterReading?.amount ?: 0.0),
                            fontSize = 50.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            onClick = { navController.navigate("${Routes.seebill}/$readingID") },
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary),
                            enabled = readingID.isNotBlank(),
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        ) {
                            Text("See Bill", fontSize = 20.sp)
                        }
                        Button(
                            onClick = {
                                printPreviewText = generatePrintPreviewText(
                                    consumer = consumer!!,
                                    meterReading = meterReading!!,
                                    waterMeterDetails = waterMeterDetails,
                                    userData = userData!!,
                                    context = context
                                )
                                showPrintPreview = true
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            enabled = consumer != null && meterReading != null
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = "Print",
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Print", fontSize = 20.sp)
                            }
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
                containerColor = MaterialTheme.colorScheme.background,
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
                        Text("Cancel",color = MaterialTheme.colorScheme.error)
                    }
                }
            )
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
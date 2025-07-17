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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.example.watermeterreader.utils.PrinterSelectionScreen
import com.example.watermeterreader.utils.RequestBluetoothPermissions
import com.example.watermeterreader.utils.printReceipt
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@SuppressLint("DefaultLocale")
@Composable
fun MeterReadingDetails(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    consumerAccountNumber: String
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val meterReading by meterReadingViewModel.currentMeterReadingDetails.collectAsStateWithLifecycle()
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedPrinter by remember { mutableStateOf<BluetoothConnection?>(null) }
    var showPrinterSelection by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) }

    val context = LocalContext.current
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

    // Request Bluetooth permissions
    RequestBluetoothPermissions()

    // Fetch data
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
                waterMeterDetailsViewModel.getWaterMeterDetailsByID()
            } else {
                errorMessage = "Consumer not found for account number: $consumerAccountNumber"
            }
            isLoading = false
        }
    }
    // Print dialog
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
                        textAlign = TextAlign.Center
                    )
                }
            }
            consumer != null && meterReading != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    DetailItem("Meter Serial Number:", consumer?.meterSerialNumber ?: "N/A")
                    DetailItem("Account Number:", consumer?.consumerAccountNumber ?: "N/A")
                    DetailItem("Consumer Name:", consumer?.consumerName ?: "N/A")
                    DetailItem("Service Address:", consumer?.serviceAddress ?: "N/A")
                    DetailItem("Consumer Type:", consumer?.consumerType ?: "N/A")
                    DetailItem(
                        "Billing Period",
                        waterMeterDetails?.let {
                            "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " +
                                    "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}"
                        } ?: "N/A"
                    )
                    Text("\n")
                    DetailItem("Meter Loan:", consumer?.meterloan?.toString() ?: "N/A")
                    DetailItem("Other Charges:", "₱${String.format("%.2f", consumer?.otherCharges ?: 0.0)}")
                    DetailItem("Previous Reading:", meterReading?.previousReading?.toString() ?: "N/A")
                    DetailItem("Present Reading:", meterReading?.presentReading?.toString() ?: "N/A")
                    DetailItem("Cubic Meter Used:", meterReading?.cubicMeterUsed?.toString() ?: "N/A")
                    DetailItem("Rate Applied (₱/m³):", "₱${String.format("%.2f", meterReading?.ratePerCubicMeter ?: 0.0)}")
                    DetailItem("Reading Date:", meterReading?.readingDate?.toDate()?.let { dateFormat.format(it) } ?: "N/A")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Current Amount Due: ₱",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 45.dp)
                        )
                        Text(
                            String.format("%.2f", meterReading?.amount ?: 0.0),
                            fontSize = 75.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            onClick = { navController.navigate("${Routes.seebill}/$consumerAccountNumber") },
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary),
                            enabled = consumerAccountNumber.isNotBlank(),
                            modifier = Modifier.width(150.dp)
                        ) {
                            Text("See Bill", fontSize = 20.sp)
                        }
                        Button(
                            onClick = {
                                showPrinterSelection = true
                                if (consumer != null && meterReading != null) {
                                    printReceipt(
                                        context = context,
                                        printerConnection = selectedPrinter,
                                        consumer = consumer!!,
                                        meterReading = meterReading!!,
                                        waterMeterDetails = waterMeterDetails,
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
                            modifier = Modifier.width(150.dp),
                            enabled = consumer != null && meterReading != null
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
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
        if (showPrinterSelection) {
            PrinterSelectionScreen { printer ->
                selectedPrinter = printer
                showPrinterSelection = false
            }
        }
    }
}
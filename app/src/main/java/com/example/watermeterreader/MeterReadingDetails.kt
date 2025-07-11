package com.example.watermeterreader

import HtmlPrintDocumentAdapter
import android.annotation.SuppressLint
import android.content.Context
import android.print.PrintManager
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.launch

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

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Inside MeterReadingDetails composable

// ... other states (consumer, meterReading, etc.)
    val context = LocalContext.current // If not already defined

    var showPrintStatusDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) } // null: in progress, true: success, false: error

    LaunchedEffect(consumerAccountNumber) {
        if (consumerAccountNumber.isBlank()) {
            errorMessage = "Invalid account number provided."
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        consumerViewModel.searchConsumerByAccountNumber(consumerAccountNumber) { success ->
            if (!success) {
                errorMessage = "Consumer not found for account number: $consumerAccountNumber"
                isLoading = false
            } else {
                meterReadingViewModel.fetchLatestReadingDetailsForConsumer(consumerAccountNumber)
                waterMeterDetailsViewModel.getWaterMeterDetailsByID()
                isLoading = false
            }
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
                    DetailItem("Meter Serial Number:", consumer?.meterSerialNumber?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Account Number:", consumer?.consumerAccountNumber ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Consumer Name:", consumer?.consumerName ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Service Address:", consumer?.serviceAddress ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Consumer Type:", consumer?.consumerType ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    Text("\n")
                    DetailItem("Meter Loan:", consumer?.meterloan ?.toString()?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Other Charges:", "₱${String.format("%.2f", consumer?.otherCharges ?: 0.0)}", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Previous Reading:", meterReading?.previousReading?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Present Reading:", meterReading?.presentReading?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Cubic Meter Used:", meterReading?.cubicMeterUsed?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Rate Applied (₱/m³):", "₱${String.format("%.2f", meterReading?.ratePerCubicMeter ?: 0.0)}", MaterialTheme.colorScheme.onSurface)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Current Amount Due: ₱ ",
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
                            onClick = { navController.navigate(Routes.seebill) },
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("See Bill", fontSize = 20.sp)
                        }
                        Button(
                            onClick = { if (consumer != null && meterReading != null) {
                                showPrintStatusDialog = true
                                printStatusMessage = "Preparing to print..."
                                isPrintingSuccess = null // Start in loading state

                                // Simulate printing process (replace with actual printing logic)
                                // For the HtmlPrintDocumentAdapter, the system UI appears
                                // so this dialog might be shown briefly before that.
                                // Or, you might show it AFTER the system print UI is dismissed.
                                // For this example, let's assume direct control or a brief status.
                                // Inside your Print Button's onClick:
                                val jobName = "WaterMeterReceipt_${consumer?.consumerAccountNumber}"
                                val htmlContent = generateReceiptHtml(consumer, meterReading)

                                // VERY IMPORTANT: Log the HTML content
                                android.util.Log.d("PrintDebug", "HTML Content to Print: $htmlContent") // Use Logcat to view this

                                // Ensure htmlContent is NOT empty or just "<html></html>" before proceeding
                                if (htmlContent.isBlank() || htmlContent.length < 30) { // Arbitrary small length check
                                    android.util.Log.e("PrintDebug", "HTML content is empty or too short!")
                                    printStatusMessage = "Error: Cannot print empty receipt."
                                    isPrintingSuccess = false
                                    showPrintStatusDialog = true
                                    return@Button // Stop here if HTML is bad
                                }

                                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                                val printAdapter = HtmlPrintDocumentAdapter(context, jobName, htmlContent)

                                try {
                                    printManager?.print(jobName, printAdapter, null)
                                    // The system print dialog will appear here.
                                    // To show success/error *after* that, you'd need callbacks from your PrintDocumentAdapter
                                    // or a way to know when the system dialog is dismissed.
                                    // For simplicity, we'll assume an immediate (simulated) result for this dialog example.

                                    // SIMULATED RESULT (Actual result depends on print framework interaction)
                                    // In a real scenario, onFinish or error callbacks in PrintDocumentAdapter
                                    // would update these states.
                                    kotlinx.coroutines.MainScope().launch { // Use a proper coroutine scope
                                        kotlinx.coroutines.delay(1000) // Simulate delay for system print dialog
                                        // This is a placeholder. Real status update is more complex.
                                        // The PrintManager.print() itself doesn't give a direct synchronous result.
                                        // You might show "Print job sent to system." and then dismiss.
                                        printStatusMessage = "Print job sent to system."
                                        isPrintingSuccess = true
                                        // showPrintStatusDialog can remain true to show the "OK" button
                                    }

                                } catch (e: Exception) {
                                    printStatusMessage = "Error: ${e.localizedMessage ?: "Could not start print job."}"
                                    isPrintingSuccess = false
                                    // showPrintStatusDialog can remain true to show the "OK" button
                                }

                            } else {
                                // Show a message that data is not available for printing
                                android.widget.Toast.makeText(context, "Receipt data not available.", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            }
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
    }
    // Call the dialog composable (typically at the end of the Scaffold's content lambda or outside it if preferred)
    PrintingStatusDialog(
        showDialog = showPrintStatusDialog,
        statusMessage = printStatusMessage,
        isSuccess = isPrintingSuccess,
        onDismiss = {
            showPrintStatusDialog = false
            // Reset states if needed when dialog is dismissed
            isPrintingSuccess = null
            printStatusMessage = ""
        }
    )
}


fun generateReceiptHtml(consumerData: Any?, readingData: Any?): String {
    val basicHtml = """
        <!DOCTYPE html>
        <html>
        <head>
            <title>Test Receipt</title>
            <style>
                body { font-family: sans-serif; font-size: 20px; margin: 20px; }
                h1 { color: blue; }
                p { color: green; }
            </style>
        </head>
        <body>
            <h1>Simple Test Print</h1>
            <p>If you see this, the basic HTML to PDF is working.</p>
            <p>Consumer Data: ${consumerData?.toString()}</p>
            <p>Reading Data: ${readingData?.toString()}</p>
        </body>
        </html>
    """.trimIndent()
    android.util.Log.d("PrintDebug", "Using BASIC HTML: $basicHtml")
    return basicHtml
}
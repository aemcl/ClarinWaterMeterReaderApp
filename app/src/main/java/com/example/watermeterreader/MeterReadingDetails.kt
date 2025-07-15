package com.example.watermeterreader

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.launch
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
    consumerAccountNumber: String
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val meterReading by meterReadingViewModel.currentMeterReadingDetails.collectAsStateWithLifecycle()
    val waterMeterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val currentUserData by userViewModel.userData.collectAsStateWithLifecycle()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var printStatusMessage by remember { mutableStateOf("") }
    var isPrintingSuccess by remember { mutableStateOf<Boolean?>(null) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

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
                    DetailItem("Meter Serial Number:", consumer?.meterSerialNumber ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Account Number:", consumer?.consumerAccountNumber ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Consumer Name:", consumer?.consumerName ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Service Address:", consumer?.serviceAddress ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Consumer Type:", consumer?.consumerType ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    Text("\n")
                    DetailItem("Meter Loan:", consumer?.meterloan?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Other Charges:", "₱${String.format("%.2f", consumer?.otherCharges ?: 0.0)}", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Previous Reading:", meterReading?.previousReading?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Present Reading:", meterReading?.presentReading?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Cubic Meter Used:", meterReading?.cubicMeterUsed?.toString() ?: "N/A", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Rate Applied (₱/m³):", "₱${String.format("%.2f", meterReading?.ratePerCubicMeter ?: 0.0)}", MaterialTheme.colorScheme.onSurface)
                    DetailItem("Reading Date:", meterReading?.readingDate?.toDate()?.let { dateFormat.format(it) } ?: "N/A", MaterialTheme.colorScheme.onSurface)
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
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("See Bill", fontSize = 20.sp)
                        }
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    printReceipt(
                                        context = context,
                                        consumer = consumer!!,
                                        meterReading = meterReading!!,
                                        waterMeterDetails = waterMeterDetails,
                                        onResult = { success, message ->
                                            printStatusMessage = message
                                            isPrintingSuccess = success
                                            showPrintDialog = true
                                        }
                                    )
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
}
@Composable
fun RequestBluetoothPermissions(
    onPermissionsResult: (Boolean) -> Unit = {} // Callback to notify parent composable
) {
    val context = LocalContext.current
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            onPermissionsResult(true)
            Toast.makeText(context, "Bluetooth permissions granted", Toast.LENGTH_SHORT).show()
        } else {
            showPermissionDeniedDialog = true
            onPermissionsResult(false)
        }
    }

    // Permission dialog
    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text("Permissions Required") },
            text = { Text("This app needs Bluetooth permissions to print receipts. Please grant them in Settings.") },
            confirmButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH,
                android.Manifest.permission.BLUETOOTH_ADMIN,
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                android.Manifest.permission.BLUETOOTH,
                android.Manifest.permission.BLUETOOTH_ADMIN
            )
        }

        // Only request permissions that haven't been granted
        val permissionsToRequest = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

        if (permissionsToRequest.isNotEmpty()) {
            launcher.launch(permissionsToRequest)
        } else {
            onPermissionsResult(true)
        }
    }
}
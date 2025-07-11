package com.example.watermeterreader

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.watermeterreader.viewmodel.MeterReadingViewModel


@SuppressLint("DefaultLocale")
@Composable
fun Bill(meterReadingViewModel: MeterReadingViewModel = hiltViewModel()) {
    val meterReading by meterReadingViewModel.currentMeterReadingDetails.collectAsStateWithLifecycle()

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (meterReading != null) {
                Text(
                    "Bill Details for Account ${meterReading?.consumerAccountNumber}",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                DetailItem("Present Reading:", "${meterReading?.presentReading}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Previous Reading:", "${meterReading?.previousReading}", MaterialTheme.colorScheme.onSurface) // Added Previous
                DetailItem("Cubic Meter Used:", "${meterReading?.cubicMeterUsed}", MaterialTheme.colorScheme.onSurface)
                DetailItem("Rate Applied (₱/m³):", "₱${String.format("%.2f", meterReading?.ratePerCubicMeter)}", MaterialTheme.colorScheme.onSurface) // Added Rate
                DetailItem(
                    "Amount Due:",
                    "₱${String.format("%.2f", meterReading?.amount)}", // Format amount
                    MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Text("No bill data available to display.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun PrintingStatusDialog(
    showDialog: Boolean,
    statusMessage: String,
    isSuccess: Boolean?, // null for loading, true for success, false for error
    onDismiss: () -> Unit
) {
    if (showDialog) {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = AlertDialogDefaults.TonalElevation
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val icon: ImageVector
                    val iconColor: Color

                    when (isSuccess) {
                        null -> { // Loading/In progress
                            icon = Icons.Filled.HourglassTop // Or use CircularProgressIndicator directly
                            iconColor = MaterialTheme.colorScheme.primary
                        }
                        true -> { // Success
                            icon = Icons.Filled.CheckCircle
                            iconColor = MaterialTheme.colorScheme.primary // Or a specific success color
                        }
                        false -> { // Error
                            icon = Icons.Filled.Error
                            iconColor = MaterialTheme.colorScheme.error
                        }
                    }

                    if (isSuccess == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = iconColor
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = iconColor
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = statusMessage,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Show dismiss button only after loading is complete (success or error)
                    if (isSuccess != null) {
                        TextButton(onClick = onDismiss) {
                            Text("OK")
                        }
                    }
                }
            }
        }
    }
}
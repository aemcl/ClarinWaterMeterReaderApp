@file:Suppress("DEPRECATION")

package com.example.watermeterreader

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.WaterMeterDetailsData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

suspend fun printReceipt(
    context: Context,
    consumer: Consumer,
    meterReading: MeterReadingData,
    waterMeterDetails: WaterMeterDetailsData?,
    onResult: (Boolean, String) -> Unit
) {
    withContext(Dispatchers.IO) {
        try {
            // Check Bluetooth permissions
            val hasBluetoothPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
                        ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_ADMIN) == PackageManager.PERMISSION_GRANTED
            }

            if (!hasBluetoothPermission) {
                onResult(false, "Bluetooth permissions not granted")
                return@withContext
            }

            // Get Bluetooth adapter
            val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
                onResult(false, "Bluetooth is not enabled or supported")
                return@withContext
            }

            // Find paired printer
            val pairedDevices = bluetoothAdapter.bondedDevices
            if (pairedDevices.isEmpty()) {
                onResult(false, "No paired Bluetooth devices found")
                return@withContext
            }

            // Select the first paired device (modify to select specific device if needed)
            val printerDevice: BluetoothDevice = pairedDevices.firstOrNull { it.name.contains("Printer", ignoreCase = true) }
                ?: pairedDevices.first()
            val connection = BluetoothConnection(printerDevice)

            // Initialize printer (assuming 58mm printer, 32 chars per line)
            val printer = EscPosPrinter(connection, 203, 48f, 32)

            // Build receipt text
            val receipt = buildString {
                appendLine("[C]<b>Water Bill Receipt</b>")
                appendLine("[C]-----------------------------")
                appendLine("[L]Consumer Name: ${consumer.consumerName}")
                appendLine("[L]Account Number: ${consumer.consumerAccountNumber}")
                appendLine("[L]Meter Serial Number: ${consumer.meterSerialNumber}")
                appendLine("[L]Service Address: ${consumer.serviceAddress}")
                appendLine("[L]Consumer Type: ${consumer.consumerType}")
                waterMeterDetails?.let {
                    appendLine("[L]Billing Period: ${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - ${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}")
                }
                appendLine("[L]Reading Date: ${meterReading.readingDate}")
                appendLine("[L]Due Date: ${waterMeterDetails?.billingPeriodTo}")
                appendLine("[L]Previous Reading: ${meterReading.previousReading}")
                appendLine("[L]Present Reading: ${meterReading.presentReading}")
                appendLine("[L]Cubic Meter Used: ${meterReading.cubicMeterUsed}")
                appendLine("[L]Rate per m³: ${meterReading.ratePerCubicMeter.formatAsCurrency()}")
                appendLine("[L]Meter Loan: ${consumer.meterloan.formatAsCurrency()}")
                appendLine("[L]Other Charges: ${consumer.otherCharges.formatAsCurrency()}")
                appendLine("[L]<b>Total Amount Due: ${meterReading.amount.formatAsCurrency()}</b>")
                appendLine("[C]-----------------------------")
                appendLine("[C]Printed on: ${SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date())}")
                appendLine("[C]\n\n") // Extra line feeds to eject paper
            }

            // Print receipt
            printer.printFormattedText(receipt)
            printer.disconnectPrinter()
            onResult(true, "Receipt printed successfully")
        } catch (e: SecurityException) {
            onResult(false, "Bluetooth permissions denied: ${e.message}")
        } catch (e: Exception) {
            onResult(false, "Failed to print: ${e.message}")
        }
    }
}

// Utility function for formatting doubles as currency
@SuppressLint("DefaultLocale")
fun Double.formatAsCurrency(): String = "₱${String.format("%.2f", this)}"
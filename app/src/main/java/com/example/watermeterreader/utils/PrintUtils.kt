@file:Suppress("DEPRECATION")
package com.example.watermeterreader.utils

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.dantsu.escposprinter.EscPosCharsetEncoding
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.dantsu.escposprinter.connection.bluetooth.BluetoothPrintersConnections
import com.dantsu.escposprinter.textparser.PrinterTextParserImg
import com.example.watermeterreader.R
import com.example.watermeterreader.formatAsCurrency
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.WaterMeterDetailsData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MeterReading(
    val meterSerialNumber: String,
    val consumerAccountNumber: String,
    val previousReading: Int,
    var presentReading: Int,
    var cubicMeterUsed: Int,
    val amount: Double,
    val meterLoan: Double,
    val otherCharges: Double,
    val consumerName: String,
    val serviceAddress: String,
    val billingPeriod: String,
    val ratePerCubicMeter: Double
)

@Composable
fun RequestBluetoothPermissions(
    onPermissionsGranted: () -> Unit = {}
) {
    val context = LocalContext.current
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsResult ->
        if (permissionsResult.all { it.value }) {
            onPermissionsGranted()
        }
    }

    LaunchedEffect(Unit) {
        val allPermissionsGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allPermissionsGranted) {
            onPermissionsGranted()
        } else {
            permissionLauncher.launch(permissions)
        }
    }
}

@Composable
fun PrinterSelectionScreen(
    onPrinterSelected: (BluetoothConnection?) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var printers by remember { mutableStateOf<List<BluetoothConnection>>(emptyList()) }
    var permissionError by remember { mutableStateOf<String?>(null) }

    RequestBluetoothPermissions {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            listOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
        }
        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            permissionError = "Missing permissions: ${missingPermissions.joinToString(", ")}"
            return@RequestBluetoothPermissions
        }
        try {
            val bluetoothPrinters = BluetoothPrintersConnections().getList()?.toList() ?: emptyList()
            printers = bluetoothPrinters
            showDialog = true
        } catch (e: SecurityException) {
            permissionError = "Permission error: ${e.message}"
        }
    }
    if (permissionError != null) {
        AlertDialog(
            onDismissRequest = { permissionError = null },
            title = { Text("Permission Error") },
            text = { Text(
                "$permissionError\nPlease grant Bluetooth permissions in app settings or enable Bluetooth."
            ) },
            confirmButton = {
                TextButton(onClick = {
                    permissionError = null
                    // Optionally, open app settings
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = "package:${context.packageName}".toUri()
                    context.startActivity(intent)
                }) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { permissionError = null }) {
                    Text("Cancel")
                }
            }
        )
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Select Bluetooth Printer") },
            text = {
                Column {
                    val items = listOf("Default Printer") + printers.map { it.device?.name ?: "Unknown" }
                    items.forEachIndexed { index, name ->
                        TextButton(
                            onClick = {
                                onPrinterSelected(if (index == 0) null else printers.getOrNull(index - 1))
                                showDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = { },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@SuppressLint("SimpleDateFormat", "DefaultLocale")
fun printReceipt(
    context: Context,
    printerConnection: BluetoothConnection?,
    consumer: Consumer,
    meterReading: MeterReadingData,
    waterMeterDetails: WaterMeterDetailsData?,
    userData: UserData,
    onResult: (Boolean, String) -> Unit
) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            } else {
                listOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
            }
            val missingPermissions = requiredPermissions.filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missingPermissions.isNotEmpty()) {
                onResult(false, "Missing Permissions: ${missingPermissions.joinToString(", ")}")
                return@launch
            }

            // TODO: Update printer specifications here once you have the printer
            // - printerDpi: Default is 203; check your printer's DPI in its manual
            // - printerWidthMM: Default is 48f; measure your printer's paper width in mm
            // - printerNbrCharactersPerLine: Default is 32; check your printer's character capacity
            // - charsetEncoding: Default is windows-1252 (ID 16); check your printer's supported charset
            val printer = EscPosPrinter(
                printerConnection ?: try {
                    BluetoothPrintersConnections.selectFirstPaired() ?: throw Exception("No paired printer found")
                } catch (e: SecurityException) {
                    onResult(false, "Permission error: ${e.message}")
                    return@launch
                },
                203, // Printer DPI
                48f, // Printer width in mm
                32,  // Characters per line
                EscPosCharsetEncoding("windows-1252", 16)
            )
            val format = SimpleDateFormat("MMMM dd, yyyy 'at' HH:mm", Locale.getDefault())
            val billingPeriod = waterMeterDetails?.let {
                "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " +
                        "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}"
            } ?: "N/A"
            val logo = ContextCompat.getDrawable(context, R.drawable.logo)
            if (logo == null) {
                onResult(false, "Logo resource not found")
                return@launch
            }
            // TODO: Customize receipt content here
            val receiptText = buildString {
                append("[L]<img>")
                append(PrinterTextParserImg.bitmapToHexadecimalString(printer, logo))
                append("</img>")
                append("[C]<font size='normal'>Republic of the Philippines</font></b>\n")
                append("[C]<font size='normal'>Province of Bohol</font></b>\n")
                append("[C]<font size='normal'>MUNICIPALITY OF CLARIN</font></b>\n")
                append("[L]\n")
                append("[C]<b><font size='big'>CLARIN WATERWORKS SYSTEM</font></b>\n")
                append("[C]--------------------------------\n")
                append("[C]<b><font size='big-3'>WATER READING AND BILLING</font></b>\n")
                append("[C]<b><font size='normal'>SERVICE INFORMATION</font></b>\n")
                append("[L]Account Number:[R]<b>${consumer.consumerAccountNumber}</b>\n")
                append("[L]Consumer Name:[R]<b>${consumer.consumerName}</b>\n")
                append("[L]Service Address:[R]<b>${consumer.serviceAddress}</b>\n")
                append("[L]Consumer Type:[R]<b>${consumer.consumerType}</b>\n")
                append("[L]\n")
                append("[C]<b><font size='normal'>METERING INFORMATION</font></b>\n")
                append("[L]Meter Serial Number:[R]<b>${consumer.meterSerialNumber}</b>\n")
                append("[L]Present Reading:[R]<b>${meterReading.presentReading}</b>\n")
                append("[L]Previous Reading:[R]<b>${meterReading.previousReading}</b>\n")
                append("[L]Cubic Meter Used:[R]<b>${meterReading.cubicMeterUsed}</b>\n")
                append("[L]\n")
                append("[C]<b><font size='normal'>BILLING DETAILS</font></b>\n")
                append("[L]Billing Period:[R]<b>$billingPeriod</b>\n")
                append("[L]Reading Date:[R]<b>${format.format(meterReading.readingDate.toDate())}</b>\n")
                append("[L]Due Date:[R]<b>${waterMeterDetails?.billingPeriodTo ?: "N/A"}</b>\n")
                append("[L]Basic Charge:[R]<b>${String.format("%.2f", meterReading.ratePerCubicMeter)}</b>\n")
                append("[L]Meter Loan:[R]<b>${String.format("%.2f", consumer.meterloan)}PHP</b>\n")
                append("[L]Other Charges:[R]<b>${String.format("%.2f", consumer.otherCharges)}PHP</b>\n")
                append("[C]\n")
                append("[L]<b>Current Amount Due:</b>[R]${String.format("%.2f", meterReading.amount)} PHP\n")
                append("[C]================================\n")
                append("[L]\n")
                append("[L]Meter Reader:<u>${userData.name}</u>[R]Bill Received:<u>${format.format(Date())}</u>\n")
                append("[L]No:<b>${meterReading.readingID}<b>[R]Date Received: ${format.format(Date())}\n")
                append("[L]\n")
                append("[C]================================\n")
                append("[L]Reminders:\n")
                append("[L]1. Please examine the bill carefully, if no complaint is made within 3 days after receipt, the bill is considered true and correct.\n")
                append("[L]2. Payments must be received not later than the due date to avoid late payment fees and disconnection notices.\n")
                append("[L]\n")
                append("[L]\n")
                append("[C]================================\n")
                append("[C]<barcode type='ean13' height='10'>${consumer.consumerAccountNumber}</barcode>\n")
                append("[C]<qrcode size='20'>https://yourwatercompany.com/</qrcode>\n")
            }
            printer.printFormattedTextAndCut(receiptText, 20f)
            printer.disconnectPrinter()
            onResult(true, "Print successful")
        } catch (e: SecurityException) {
            e.printStackTrace()
            onResult(false, "Permission error: ${e.message}")
        } catch (e: Exception) {
            e.printStackTrace()
            onResult(false, "Printing failed: ${e.message}")
        }
    }
}


@Suppress("DEPRECATION")
open class BluetoothConnections {
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    @SuppressLint("MissingPermission")
    open fun getList(): Array<BluetoothConnection>? {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            return null
        }
        try {
            val bluetoothDevicesList = bluetoothAdapter.bondedDevices
            return bluetoothDevicesList.map { BluetoothConnection(it) }.toTypedArray()
        } catch (e: SecurityException) {
            e.printStackTrace()
            return null
        }
    }
}

class BluetoothPrintersConnections : BluetoothConnections() {
    companion object {
        @SuppressLint("MissingPermission")
        fun selectFirstPaired(): BluetoothConnection? {
            try {
                val printers = BluetoothPrintersConnections()
                val bluetoothPrinters = printers.getList() ?: return null
                for (printer in bluetoothPrinters) {
                    try {
                        return printer.connect()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } catch (se: SecurityException) {
                        se.printStackTrace()
                    }
                }
                return null
            } catch (e: SecurityException) {
                e.printStackTrace()
                return null
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun getList(): Array<BluetoothConnection>? {
        val bluetoothDevicesList = super.getList() ?: return null
        val printersTmp = mutableListOf<BluetoothConnection>()
        for (bluetoothConnection in bluetoothDevicesList) {
            val device = bluetoothConnection.device
            val majDeviceCl = device?.bluetoothClass?.majorDeviceClass
            val deviceCl = device?.bluetoothClass?.deviceClass
            if (majDeviceCl == BluetoothClass.Device.Major.IMAGING &&
                (deviceCl == 1664 || deviceCl == BluetoothClass.Device.Major.IMAGING)
            ) {
                printersTmp.add(bluetoothConnection)
            }
        }
        return printersTmp.toTypedArray()
    }
}

@SuppressLint("SimpleDateFormat")
fun generatePrintPreviewText(
    consumer: Consumer,
    meterReading: MeterReadingData,
    waterMeterDetails: WaterMeterDetailsData?,
    userData: UserData
): String {
    return buildString {
        val format = SimpleDateFormat("MMMM dd, yyyy 'at' HH:mm", Locale.getDefault())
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
        append("\n")
        append("SERVICE INFORMATION\n")
        append("Account Number: ${consumer.consumerAccountNumber}\n")
        append("Consumer Name: ${consumer.consumerName}\n")
        append("Service Address: ${consumer.serviceAddress}\n")
        append("Consumer Type: ${consumer.consumerType}\n")
        append("\n")
        append("METERING INFORMATION\n")
        append("Meter Serial Number: ${consumer.meterSerialNumber}\n")
        append("Present Reading: ${meterReading.presentReading}\n")
        append("Previous Reading: ${meterReading.previousReading}\n")
        append("Cubic Meter Used: ${meterReading.cubicMeterUsed}\n")
        append("\n")
        append("BILLING DETAILS\n")
        append("Billing Period: \n$billingPeriod\n")
        append("Reading Date: ${meterReading.readingDate.toDate().let { format.format(it) } ?: "N/A"}\n")
        append("Due Date: ${waterMeterDetails?.billingPeriodTo?.toDate()?.let { format.format(it) } ?: "N/A"}\n")
        append("Basic Charge: ${meterReading.ratePerCubicMeter.formatAsCurrency()}\n")
        append("Meter Loan: ${consumer.meterloan.formatAsCurrency()}\n")
        append("Other Charges: ${consumer.otherCharges.formatAsCurrency()}\n")
        append("\n")
        append("Current Amount Due: ${meterReading.amount.formatAsCurrency()}\n")
        append("================================\n")
        append("\n")
        append("Meter Reader: ${userData.name}\n")
        append("Bill Received: ${format.format(Date())}\n")
        append("No: ${meterReading.readingID}\n")
        append("Date Received: ${format.format(Date())}\n")
        append("\n")
        append("================================\n")
        append("Reminders:\n")
        append("1. Please examine the bill carefully, if no complaint is made within 3 days after receipt, the bill is considered true and correct.\n")
        append("2. Payments must be received not later than the due date to avoid late payment fees and disconnection notices.\n")
        append("\n")
        append("================================\n")
    }
}
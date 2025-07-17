@file:Suppress("DEPRECATION")

package com.example.watermeterreader.utils
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import com.dantsu.escposprinter.EscPosCharsetEncoding
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.dantsu.escposprinter.connection.bluetooth.BluetoothPrintersConnections
import com.dantsu.escposprinter.textparser.PrinterTextParserImg
import com.example.watermeterreader.R
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.WaterMeterDetailsData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MeterReading(
    val meterSerial: String,
    val consumerAccountNumber: String,
    val presentReading: Double,
    val previousReading: Double,
    val cubicMeterUsed: Double,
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
        } else {
            // Handle permission denial (e.g., show a message)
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
        // Check permissions before calling getList()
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
            text = { Text(permissionError ?: "Unknown permission error") },
            confirmButton = {
                TextButton(onClick = { permissionError = null }) {
                    Text("OK")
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
    onResult: (Boolean, String) -> Unit
) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            // Check permissions before initializing printer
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
            val format = SimpleDateFormat("yyyy-MM-dd 'at' HH:mm:ss", Locale.getDefault())
            val billingPeriod = waterMeterDetails?.let {
                "${it.billingPeriodMonthFrom} ${it.billingPeriodDayFrom}, ${it.billingPeriodYearFrom} - " +
                        "${it.billingPeriodMonthTo} ${it.billingPeriodDayTo}, ${it.billingPeriodYearTo}"
            } ?: "N/A"
            // TODO: Customize receipt content here
            // - Modify the text, alignment, and formatting tags as needed
            // - Refer to the ESC/POS syntax guide for tags like [L], [C], [R], <font>, <b>, <u>, etc.
            val receiptText = buildString {
                append("[C]<img>")
                append(PrinterTextParserImg.bitmapToHexadecimalString(printer, context.resources.getDrawable(R.drawable.logo)))
                append("</img>\n")
                append("[L]\n")
                append("[C]<u><font size='big'>METER READING</font></u>\n")
                append("[L]\n")
                append("[C]<u type='double'>${format.format(Date())}</u>\n")
                append("[C]\n")
                append("[C]================================\n")
                append("[L]\n")
                append("[L]<b>Meter Serial</b>[R]${consumer.meterSerialNumber}\n")
                append("[L]<b>Account No.</b>[R]${consumer.consumerAccountNumber}\n")
                append("[L]<b>Billing Period</b>[R]$billingPeriod\n")
                append("[L]\n")
                append("[L]<b>Previous Reading</b>[R]${meterReading.previousReading}\n")
                append("[L]<b>Present Reading</b>[R]${meterReading.presentReading}\n")
                append("[L]<b>Cubic Meters Used</b>[R]${meterReading.cubicMeterUsed}\n")
                append("[L]\n")
                append("[C]--------------------------------\n")
                append("[R]<b>Rate per m³</b>[R]${String.format("%.2f", meterReading.ratePerCubicMeter)} PHP\n")
                append("[R]<b>Total Amount</b>[R]${String.format("%.2f", meterReading.amount)} PHP\n")
                append("[R]<b>Meter Loan</b>[R]${String.format("%.2f", consumer.meterloan)} PHP\n")
                append("[R]<b>Other Charges</b>[R]${String.format("%.2f", consumer.otherCharges)} PHP\n")
                append("[L]\n")
                append("[C]================================\n")
                append("[L]\n")
                append("[L]<u><font size='tall'>Consumer:</font></u>\n")
                append("[L]${consumer.consumerName}\n")
                append("[L]${consumer.serviceAddress}\n")
                append("[L]\n")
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
        // Permissions should be checked by the caller (e.g., PrinterSelectionScreen)
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            return null
        }
        try {
            val bluetoothDevicesList = bluetoothAdapter.bondedDevices
            return bluetoothDevicesList.map { BluetoothConnection(it) }.toTypedArray()
        } catch (e: SecurityException) {
            e.printStackTrace()
            return null // Handle permission error gracefully
        }
    }
}

class BluetoothPrintersConnections : BluetoothConnections() {
    companion object {
        @SuppressLint("MissingPermission")
        fun selectFirstPaired(): BluetoothConnection? {
            // Permissions should be checked by the caller (e.g., printReceipt)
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
                return null // Handle permission error gracefully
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
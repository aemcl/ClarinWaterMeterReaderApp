package com.example.watermeterreader

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.composable.DetailItem
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.utils.NetworkUtils
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.SaveReadingStatus
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.launch

class FourDigitDashTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val input = text.text
        val maxLength = 4

        val formattedText = buildString {
            for (i in 0 until maxLength) {
                if (i < input.length) {
                    append(input[i])
                } else {
                    append('-')
                }
                if (i < maxLength - 1) {
                    append(' ')
                }
            }
        }

        return TransformedText(
            text = AnnotatedString(formattedText),
            offsetMapping = object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                    if (offset >= maxLength) {
                        return maxLength * 2 - 1
                    }
                    return offset * 2
                }

                override fun transformedToOriginal(offset: Int): Int {
                    val originalOffset = (offset + 1) / 2
                    return originalOffset.coerceAtMost(input.length)
                }
            }
        )
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeterReading(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel()
) {
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val waterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val loggedInUser by userViewModel.userData.collectAsStateWithLifecycle()
    val consumerSuggestions by consumerViewModel.consumerSuggestions.collectAsStateWithLifecycle()
    val saveStatus by meterReadingViewModel.saveStatus.collectAsStateWithLifecycle()

    var searchInput by remember { mutableStateOf("") }
    var isChecked by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    var showSuggestions by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var presentReading by remember { mutableStateOf("") }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Ensure waterDetails is fetched on screen load
    LaunchedEffect(Unit) {
        waterMeterDetailsViewModel.getWaterMeterDetails()
    }

    // for submit button onclick
    val reading = presentReading.toIntOrNull()
    val currentConsumer = consumer
    val currentWaterDetails = waterDetails
    val readerId = loggedInUser?.userID

    val isReadingLogicallyCorrect by remember(consumer, presentReading) {
        derivedStateOf {
            val currentReading = presentReading.toIntOrNull()
            val previousReadingFromConsumer = consumer?.presentReading
            currentReading != null && previousReadingFromConsumer != null && currentReading > previousReadingFromConsumer
        }
    }

    val isSubmitEnabled by remember(isChecked, isReadingLogicallyCorrect, presentReading, consumer) {
        derivedStateOf {
            isChecked &&
                    isReadingLogicallyCorrect &&
                    presentReading.length == 4 &&
                    presentReading.all { it.isDigit() } &&
                    consumer != null &&
                    waterDetails != null
        }
    }

    LaunchedEffect(saveStatus) {
        when (val status = saveStatus) {
            is SaveReadingStatus.Success -> {
                if (!NetworkUtils.isNetworkAvailable(context)) {
                    Toast.makeText(context, "Saved locally, will sync when online", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Reading Saved!", Toast.LENGTH_SHORT).show()
                }
                status.reading.readingID.takeIf { it.isNotBlank() }?.let { readingID ->
                    Log.d("MeterReading", "Navigating to MeterReadingDetails with readingID: $readingID")
                    navController.navigate("${Routes.readingdetails}/$readingID") {
                        popUpTo(Routes.meterreading) { inclusive = true }
                    }
                } ?: run {
                    errorMessage = "Reading ID not available after saving."
                    Log.e("MeterReading", "No readingID in SaveReadingStatus.Success")
                    showErrorDialog = true
                }
                meterReadingViewModel.resetSaveStatus()
            }
            is SaveReadingStatus.Error -> {
                errorMessage = status.message
                Log.e("MeterReading", "Save error: ${status.message}")
                showErrorDialog = true
                meterReadingViewModel.resetSaveStatus()
            }
            else -> Unit
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Meter Reading",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(vertical = 20.dp, horizontal = 20.dp)
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(
                    topStart = 45.dp,
                    topEnd = 45.dp,
                    bottomStart = 45.dp,
                    bottomEnd = 45.dp
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        text = "Enter Meter Reading",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                    TextField(
                        value = presentReading,
                        onValueChange = { newValue ->
                            val filteredValue = newValue.filter { it.isDigit() }.take(4)
                            presentReading = filteredValue
                            if (filteredValue.length == 4) {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .focusRequester(focusRequester),
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 64.sp
                        ),
                        visualTransformation = FourDigitDashTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        ),
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary,
                            focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                            unfocusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                    Text(
                        "Enter Consumer Name or Water Meter No.",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 85.dp)
                    )
                    ExposedDropdownMenuBox(
                        expanded = showSuggestions && consumerSuggestions.isNotEmpty(),
                        onExpandedChange = { showSuggestions = it && searchInput.isNotBlank() }
                    ) {
                        TextField(
                            value = searchInput,
                            onValueChange = {
                                searchInput = it
                                loggedInUser?.barangay?.let { area ->
                                    if (area.isNotBlank()) {
                                        consumerViewModel.searchConsumerSuggestions(searchInput, area)
                                    }
                                }
                                showSuggestions = it.isNotBlank()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .menuAnchor(
                                    type = ExposedDropdownMenuAnchorType.PrimaryEditable,
                                    enabled = true
                                ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            )
                        )
                        ExposedDropdownMenu(
                            expanded = showSuggestions && consumerSuggestions.isNotEmpty(),
                            onDismissRequest = {
                                showSuggestions = false
                                focusRequester.requestFocus()
                            }
                        ) {
                            consumerSuggestions.forEach { suggestion ->
                                DropdownMenuItem(
                                    text = { Text("${suggestion.consumerName} (${suggestion.meterSerial})") },
                                    onClick = {
                                        searchInput = suggestion.consumerName
                                        consumerViewModel.selectConsumer(suggestion)
                                        showSuggestions = false
                                        coroutineScope.launch {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            if (waterDetails != null) {
                                                meterReadingViewModel.prepareForNewReading(suggestion, waterDetails!!)
                                            } else {
                                                errorMessage = "Water meter configuration not loaded."
                                                showErrorDialog = true
                                            }
                                        }
                                        suggestion.consumerId.let { accountNumber ->
                                            meterReadingViewModel.fetchLatestReadingDetailsForConsumer(accountNumber)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                consumerViewModel.searchConsumer(searchInput, loggedInUser?.barangay ?: "") { success ->
                                    if (success) {
                                        consumer?.consumerId?.let { accountNumber ->
                                            meterReadingViewModel.fetchLatestReadingDetailsForConsumer(accountNumber)
                                            if (waterDetails != null) {
                                                consumer?.let { meterReadingViewModel.prepareForNewReading(it, waterDetails!!) }
                                            } else {
                                                errorMessage = "Water meter configuration not loaded."
                                                showErrorDialog = true
                                            }
                                        }
                                    } else {
                                        errorMessage = "Consumer not found or invalid search term."
                                        showErrorDialog = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Text("Search")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (consumer != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            DetailItem("Meter Serial Number:", "${consumer?.meterSerial}")
                            DetailItem("Account Number:", "${consumer?.consumerId}")
                            DetailItem("Consumer Name:", "${consumer?.consumerName}")
                            DetailItem("Service Address:", "${consumer?.barangay}")
                            DetailItem("Consumer Type:", "${consumer?.consumerType}")
                            DetailItem("Previous Reading:", "${consumer?.presentReading}")
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { isChecked = it },
                            enabled = isReadingLogicallyCorrect
                        )
                        Text(
                            text = "I confirm that the reading is correct.",
                            fontSize = 16.sp,
                            color = if (isReadingLogicallyCorrect) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            if (currentConsumer == null || currentWaterDetails == null || reading == null || readerId == null) {
                                errorMessage = when {
                                    currentConsumer == null -> "Consumer data not available."
                                    currentWaterDetails == null -> "Water meter configuration not loaded."
                                    reading == null -> "Invalid reading input."
                                    else -> "Meter reader information not available."
                                }
                                showErrorDialog = true
                                return@Button
                            }
                            meterReadingViewModel.recordNewReading(reading)
                        },
                        enabled = isSubmitEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text("Submit", fontSize = 20.sp)
                    }
                    Button(
                        onClick = {
                            searchInput = ""
                            presentReading = ""
                            isChecked = false
                            consumerViewModel.resetConsumer()
                            meterReadingViewModel.resetSaveStatus()
                            showSuggestions = false
                            coroutineScope.launch {
                                focusRequester.requestFocus()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(vertical = 4.dp, horizontal = 20.dp)
                            .padding(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text("Try Again", color = MaterialTheme.colorScheme.secondary, fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
        if (showErrorDialog) {
            AlertDialog(
                onDismissRequest = { showErrorDialog = false },
                title = { Text("Error") },
                text = { Text(errorMessage) },
                confirmButton = {
                    Button(
                        onClick = { showErrorDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Text("OK")
                    }
                }
            )
        }
    }
}
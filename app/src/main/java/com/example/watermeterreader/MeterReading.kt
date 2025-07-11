package com.example.watermeterreader

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.ConsumerViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.SaveReadingStatus
import com.example.watermeterreader.viewmodel.UserViewModel
import com.example.watermeterreader.viewmodel.WaterMeterDetailsViewModel
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeterReading(
    navController: NavController,
    consumerViewModel: ConsumerViewModel = hiltViewModel(),
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel(),
    waterMeterDetailsViewModel: WaterMeterDetailsViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel()
) {
    val digits = 4
    val consumer by consumerViewModel.consumer.collectAsStateWithLifecycle()
    val waterDetails by waterMeterDetailsViewModel.waterMeterDetails.collectAsStateWithLifecycle()
    val loggedInUser by userViewModel.userData.collectAsStateWithLifecycle()
    val consumerSuggestions by consumerViewModel.consumerSuggestions.collectAsStateWithLifecycle()

    var searchInput by remember { mutableStateOf("") }
    var isChecked by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    var showSuggestions by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val digitFocusRequesters = List(digits) { remember { FocusRequester() } }

    val digitStates = List(digits) { remember { mutableStateOf("") } }
    val presentReading = digitStates.joinToString("") { it.value }
    val context = LocalContext.current
    val saveStatus by meterReadingViewModel.saveStatus.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(saveStatus) {
        when (val status = saveStatus) {
            is SaveReadingStatus.Success -> {
                Toast.makeText(context, "Reading Saved!", Toast.LENGTH_SHORT).show()
                consumer?.consumerAccountNumber?.let { accountNumber ->
                    navController.navigate("${Routes.readingdetails}/$accountNumber") {
                        popUpTo(Routes.meterreading) { inclusive = true }
                    }
                } ?: run {
                    errorMessage = "Consumer data not available after saving."
                    showErrorDialog = true
                }
                meterReadingViewModel.resetSaveStatus()
            }
            is SaveReadingStatus.Error -> {
                errorMessage = status.message
                showErrorDialog = true
                meterReadingViewModel.resetSaveStatus()
            }
            SaveReadingStatus.Loading -> { /* ... */ }
            SaveReadingStatus.Idle -> { /* ... */ }
        }
    }

    var isReadingLogicallyCorrect by remember { mutableStateOf(false) }

    LaunchedEffect(presentReading, consumer) {
        val currentReading = presentReading.toIntOrNull()
        val previousReadingFromConsumer = consumer?.lastRecordedReading
        isReadingLogicallyCorrect = if (currentReading != null && previousReadingFromConsumer != null) {
            previousReadingFromConsumer > currentReading
        } else {
            false
        }
    }

    val isSubmitEnabled = isChecked &&
            isReadingLogicallyCorrect &&
            presentReading.length == digits &&
            presentReading.all { it.isDigit() } &&
            consumer != null

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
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
    ) {paddingValues: PaddingValues ->
        LaunchedEffect(consumer, waterDetails) {
            if (consumer != null && waterDetails != null) {
                meterReadingViewModel.prepareForNewReading(consumer!!, waterDetails!!)
            }
        }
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
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        digitStates.forEachIndexed { index, state ->
                            TextField(
                                value = state.value,
                                onValueChange = { newValue ->
                                    // Always restrict to a single digit or empty
                                    val newDigit = newValue.filter { it.isDigit() }.take(1)
                                    state.value = newDigit

                                    if (newDigit.isNotEmpty()) {
                                        // Digit entered
                                        if (index < digits - 1) {
                                            // Not the last digit field, request focus for the next one
                                            digitFocusRequesters[index + 1].requestFocus()
                                        } else {
                                            // Last digit field filled, clear focus and hide keyboard
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            // Optionally, trigger an action when all digits are filled
                                            // e.g., onOtpComplete(digitStates.joinToString("") { it.value })
                                        }
                                    } else { // newDigit is empty, meaning backspace or cleared
                                        // Backspace pressed (newValue is empty for the CURRENT field)
                                        if (index > 0) {
                                            // Move focus to the previous field
                                            digitFocusRequesters[index - 1].requestFocus()
                                        }
                                        // No need to explicitly clear previous field here,
                                        // as the user will naturally backspace on the focused previous field.
                                    }

                                    // Handle paste (if newValue was longer than 1 initially)
                                    if (newValue.length > 1 && newValue.all { it.isDigit() }) {
                                        val pastedDigits = newValue.toCharArray()
                                        // The current field is already set by newDigit logic above
                                        // Now fill subsequent fields
                                        var currentPastedIndex = 1 // Start from the second char of pasted value
                                        for (i in (index + 1) until digits) {
                                            if (currentPastedIndex < pastedDigits.size) {
                                                digitStates[i].value = pastedDigits[currentPastedIndex].toString()
                                                currentPastedIndex++
                                            } else {
                                                break // No more pasted digits
                                            }
                                        }

                                        // Determine where to move focus after paste
                                        val lastFilledIndex = minOf(index + pastedDigits.size -1 , digits - 1)

                                        if (lastFilledIndex < digits - 1 && digitStates[lastFilledIndex + 1].value.isEmpty()) {
                                            digitFocusRequesters[lastFilledIndex + 1].requestFocus()
                                        } else {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            // Optionally, trigger completion if all filled
                                            // if (digitStates.all { it.value.isNotEmpty() }) {
                                            //     onOtpComplete(digitStates.joinToString("") { it.value })
                                            // }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(width = 60.dp, height = 75.dp) // Adjusted size for better appearance
                                    .border(
                                        1.dp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), // Slightly dimmed border
                                        shape = RoundedCornerShape(8.dp) // Standard rounded corners
                                    )
                                    // .background(Color.Transparent) // TextFieldDefaults handles background
                                    .focusRequester(digitFocusRequesters[index])
                                    .onKeyEvent { event ->
                                        // Handle backspace when the field is empty to move to the previous field
                                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && // Prefer ACTION_DOWN for onKeyEvent
                                            event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DEL &&
                                            state.value.isEmpty() &&
                                            index > 0
                                        ) {
                                            digitFocusRequesters[index - 1].requestFocus()
                                            // Optionally clear the previous field's text when jumping back
                                            // digitStates[index - 1].value = ""
                                            return@onKeyEvent true
                                        }
                                        false
                                    },
                                textStyle = MaterialTheme.typography.headlineMedium.copy(
                                    // Using a headline style for larger digits
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer, // Ensure good contrast
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword, // More semantic for PINs
                                    imeAction = if (index == digits - 1) ImeAction.Done else ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        if (index < digits - 1) {
                                            digitFocusRequesters[index + 1].requestFocus()
                                        }
                                    },
                                    onDone = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        // Optionally, trigger an action when Done is pressed
                                        // if (digitStates.all { it.value.isNotEmpty() }) {
                                        //     onOtpComplete(digitStates.joinToString("") { it.value })
                                        // }
                                    }
                                ),
                                singleLine = true,
                                maxLines = 1,
                                colors = TextFieldDefaults.colors( // More standard TextField colors
                                    focusedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    focusedContainerColor = Color.Transparent, // Or a subtle background
                                    unfocusedContainerColor = Color.Transparent, // Or a subtle background
                                    cursorColor = MaterialTheme.colorScheme.primary,
                                    focusedIndicatorColor = Color.Transparent, // Hiding default underline for custom border
                                    unfocusedIndicatorColor = Color.Transparent, // Hiding default underline
                                    disabledIndicatorColor = Color.Transparent
                                ),
                                shape = RoundedCornerShape(8.dp) // Ensure shape is applied to the TextField itself
                            )
                        }
                    }
                    // Search field for consumer name or meter serial number
                    Text(
                        "Enter Consumer Name or Water Meter No.",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 100.dp)
                    )
                    ExposedDropdownMenuBox(
                            expanded = showSuggestions && consumerSuggestions.isNotEmpty(),
                    onExpandedChange = { showSuggestions = it && searchInput.isNotBlank() }
                    ) {
                    TextField(
                        value = searchInput,
                        onValueChange = {
                            searchInput = it
                            consumerViewModel.searchConsumerSuggestions(it)
                            showSuggestions = it.isNotBlank()
                        },
                        label = { Text("") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .menuAnchor()
                            .focusRequester(focusRequester),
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
                                text = { Text("${suggestion.consumerName} (${suggestion.meterSerialNumber})") },
                                onClick = {
                                    searchInput = suggestion.consumerName
                                    consumerViewModel.selectConsumer(suggestion)
                                    showSuggestions = false
                                    coroutineScope.launch {
                                        focusManager.clearFocus() // Clear focus from search field
                                        keyboardController?.hide()
                                    }
                                    suggestion.consumerAccountNumber.let { accountNumber ->
                                        meterReadingViewModel.fetchLatestReadingDetailsForConsumer(accountNumber)
                                    }
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                            )
                        }
                    }
                }
                    // Search button
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                focusManager.clearFocus() // Clear focus before search
                                keyboardController?.hide()
                            }
                            consumerViewModel.searchConsumer(searchInput) { success ->
                                if (success) {
                                    consumer?.consumerAccountNumber?.let { accountNumber ->
                                        meterReadingViewModel.fetchLatestReadingDetailsForConsumer(accountNumber)
                                    }
                                } else {
                                    errorMessage = "Consumer not found or invalid search term."
                                    showErrorDialog = true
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
                    // Display consumer details if found
                    if (consumer != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        DetailItem("Meter Serial Number:", "${consumer?.meterSerialNumber}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Account Number:", "${consumer?.consumerAccountNumber}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Consumer Name:", "${consumer?.consumerName}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Service Address:", "${consumer?.serviceAddress}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Consumer Type:", "${consumer?.consumerType}", MaterialTheme.colorScheme.onSurface)
                        DetailItem("Previous Reading:", "${consumer?.lastRecordedReading}", MaterialTheme.colorScheme.onSurface)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    Row(//for checkbox
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { isChecked = it },
                            enabled = isReadingLogicallyCorrect,
                            modifier = Modifier.padding(end = 1.dp)
                        )
                        Text(
                            text = "I confirm that the reading is correct.",
                            fontSize = 16.sp,
                            color = if (isReadingLogicallyCorrect) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error
                        )
                    }
                    // Submit Button onClick
                    Button(
                        onClick = {
                            val reading = presentReading.toIntOrNull()
                            val currentConsumer = consumer
                            val currentWaterDetails = waterDetails
                            val readerId = loggedInUser?.userID

                            if (currentConsumer == null) {
                                errorMessage = "Consumer data not available. Please search for a consumer."
                                showErrorDialog = true
                                return@Button
                            }
                            if (currentWaterDetails == null) {
                                errorMessage = "Water meter configuration not loaded."
                                showErrorDialog = true
                                return@Button
                            }
                            if (reading == null) {
                                errorMessage = "Invalid reading input."
                                showErrorDialog = true
                                return@Button
                            }
                            if (readerId == null) {
                                errorMessage = "Meter reader information not available. Please log in."
                                showErrorDialog = true
                                return@Button
                            }
                            meterReadingViewModel.prepareForNewReading(currentConsumer, currentWaterDetails)
                            meterReadingViewModel.recordNewReading(
                                presentReadingValue = reading,
                                readByUserId = readerId
                            )
                        },
                        enabled = isSubmitEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text("Submit", fontSize = 25.sp)
                    }
                    Button(
                        onClick = {
                            searchInput = ""
                            digitStates.forEach { it.value = "" }
                            isChecked = false
                            consumerViewModel.resetConsumer()
                            meterReadingViewModel.resetSaveStatus() // Add a method to reset reading specific state if needed
                            showSuggestions = false
                            coroutineScope.launch {
                                digitFocusRequesters.firstOrNull()?.requestFocus()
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
                        Text("Try Again", color = MaterialTheme.colorScheme.secondary, fontSize = 25.sp)
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
        if (showErrorDialog){
            AlertDialog(
                onDismissRequest = { showErrorDialog = false },
                title = { Text("Error") },
                text = { Text(errorMessage) },
                confirmButton = {
                    Button(onClick = { showErrorDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                        Text("OK")
                    }
                }

            )
        }
    }
}
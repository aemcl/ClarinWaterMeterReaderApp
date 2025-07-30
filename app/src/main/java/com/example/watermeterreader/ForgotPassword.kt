package com.example.watermeterreader

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.PasswordResetState

@Composable
fun ForgotPassword(
    navController: NavController,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    var userEmail by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    val context = LocalContext.current
    val passwordResetState by authViewModel.passwordResetState.observeAsState()
    var showNoEmailAppDialog by remember { mutableStateOf(false) }

    LaunchedEffect(passwordResetState) {
        when (val state = passwordResetState) {
            is PasswordResetState.EmailIntentSent -> {
                Toast.makeText(context, "Check your email app to send the password reset request to admin.", Toast.LENGTH_LONG).show()
                navController.navigate(Routes.resetpassword) {
                    popUpTo(Routes.forgotpassword) { inclusive = true }
                }
                authViewModel.clearPasswordResetState()
            }
            is PasswordResetState.Error -> {
                if (state.isNoEmailAppError) {
                    showNoEmailAppDialog = true
                } else {
                    Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                }
                if (!state.isNoEmailAppError) {
                    authViewModel.clearPasswordResetState()
                }
            }
            else -> Unit
        }
    }

    if (showNoEmailAppDialog) {
        AlertDialog(
            onDismissRequest = {
                showNoEmailAppDialog = false
                authViewModel.clearPasswordResetState()
            },
            title = { Text("Email App Required") },
            text = { Text("No email application was found on your device. Please install an email app (like Gmail) from the Play Store to send the password reset request.") },
            confirmButton = {
                TextButton(onClick = {
                    showNoEmailAppDialog = false
                    authViewModel.clearPasswordResetState()
                    try {
                        val playStoreIntent = Intent(Intent.ACTION_VIEW, "market://details?id=com.google.android.gm".toUri())
                        if (playStoreIntent.resolveActivity(context.packageManager) != null) {
                            context.startActivity(playStoreIntent)
                        } else {
                            val genericPlayStoreIntent = Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps".toUri())
                            if (genericPlayStoreIntent.resolveActivity(context.packageManager) != null) {
                                context.startActivity(genericPlayStoreIntent)
                            } else {
                                Toast.makeText(context, "Could not open Play Store.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Could not open Play Store.", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Open Play Store")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNoEmailAppDialog = false
                    authViewModel.clearPasswordResetState()
                }) {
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
                pageTitle = "",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                    authViewModel.clearPasswordResetState()
                },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Forgot Password?",
                fontSize = 38.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 25.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Enter your name and email address associated with your account. We'll help you request a password reset from the administrator.",
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 20.dp) // Adjusted padding
            )
            Spacer(modifier = Modifier.height(30.dp))

            OutlinedTextField(
                value = userEmail,
                onValueChange = { userEmail = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = "Email Icon") },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = KeyboardType.Email
                )
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = "Name Icon") },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = KeyboardType.Email
                )
            )
            Spacer(modifier = Modifier.height(30.dp))
            Button(
                onClick = {
                    if (!showNoEmailAppDialog) {
                        authViewModel.requestPasswordReset(userEmail, name, context)
                    }
                },
                enabled = passwordResetState != PasswordResetState.Loading && !showNoEmailAppDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                if (passwordResetState == PasswordResetState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "Send Request",
                        fontSize = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ResetPassword(
    navController: NavController
) {
    PasswordScreens(
        title = "Request Sent",
        content = "Your password reset request has been prepared. Please check your email client to send the message to the administrator.\n\n" +
                "The administrator will then contact you with further instructions.",
        buttonRoute = Routes.login,
        buttonName = "Back to Log in",
        navController = navController
    )
}

@Composable
fun PasswordScreens(
    title: String,
    content: String,
    buttonRoute: String,
    buttonName: String,
    navController: NavController
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 44.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 25.dp)
            )

            Spacer(modifier = Modifier.height(50.dp))

            Text(
                text = content,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 60.dp)
            )
            Spacer(modifier = Modifier.height(50.dp))
            Button(
                onClick = {navController.navigate(buttonRoute) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(vertical = 4.dp, horizontal = 40.dp),
                shape = RoundedCornerShape(8.dp)
            ){
                Text(
                    text = buttonName,
                    fontSize = 19.sp
                )
            }
        }
    }
}

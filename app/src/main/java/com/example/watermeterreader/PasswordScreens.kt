package com.example.watermeterreader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@Composable
fun ForgotPassword(
    navController: NavController
) {
    PasswordScreens(
        title = "Forgot Password",
        content = "That’s okay, it happens! Click on the \n" +
                "button below to reset your password",
        buttonRoute = Routes.resetpassword,
        buttonName = "Reset Password",
        navController = navController
    )
}

@Composable
fun ResetPassword(
    navController: NavController
) {
    PasswordScreens(
        title = "Reset Password",
        content = "Your password reset request has been submitted.\n\n" +
                "A notification has been sent to your administrator. Please check your email for " +
                "instructions on how to reset your password. ",
        buttonRoute = Routes.login,
        buttonName = "Back to Log in",
        navController = navController
    )
}

@Composable
fun ChangePassword(
    navController: NavController
) {
    PasswordScreens(
        title = "Change Password",
        content = "Your change password request has been submitted.\n\n" +
                "A notification has been sent to your administrator. " +
                "Please check your email for instructions on how to reset your password. ",
        buttonRoute = Routes.settings,
        buttonName = "Back to Settings",
        navController = navController
    )
}

@Composable
fun ChangePasswordConfirm(
    navController: NavController
) {
    PasswordScreens(
        title = "Reset Password",
        content = "Your password reset request has been submitted.\n\n" +
                "A notification has been sent to your administrator. Please check your email for " +
                "instructions on how to reset your password. ",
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
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate("home") {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                },
                onActionClick = { /* Navigate to info or handle action */ },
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
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 80.dp)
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

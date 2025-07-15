package com.example.watermeterreader

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel

@Composable
fun ForgotPassword(
    navController: NavController
) {
    PasswordScreens(
        title = "Forgot Password?",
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
        content = "To change your password, please click the button below to receive a one-time code via email for verification.",
        buttonRoute = Routes.changepasswordconfirm,
        buttonName = "Send Verification Code",
        navController = navController
    )
}

@Composable
fun ChangePasswordConfirm(
    navController: NavController
) {
    //add form or textfield for code/pin here
    PasswordScreens(
        title = "Change Password",
        content = "The verification code has been sent to your email",
        buttonRoute = Routes.changepasswordform,
        buttonName = "Confirm",
        navController = navController
    )
}

@Composable
fun ChangePasswordForm(navController: NavController){
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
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

        TextField(
            value = email,
            onValueChange = {email = it},
            label = {Text("Current Password")},
            leadingIcon = {
                Icon(Icons.Rounded.AccountCircle,
                    contentDescription = "",
                )
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 20.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        TextField(
            value = password,
            onValueChange = {password = it},
            label = {Text("New Password") },
            leadingIcon = {
                Icon(Icons.Rounded.Lock ,
                    contentDescription = "")
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible)
                    painterResource(id = R.drawable.eye)
                else painterResource(id = R. drawable.eye_close)

                Icon(
                    painter = image,
                    contentDescription = "",
                    modifier = Modifier.clickable { passwordVisible=!passwordVisible}
                        .size(24.dp),

                    )
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 20.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        TextField(
            value = password,
            onValueChange = {password = it},
            label = {Text("Confirm New Password") },
            leadingIcon = {
                Icon(Icons.Rounded.Lock ,
                    contentDescription = "")
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible)
                    painterResource(id = R.drawable.eye)
                else painterResource(id = R. drawable.eye_close)

                Icon(
                    painter = image,
                    contentDescription = "",
                    modifier = Modifier.clickable { passwordVisible=!passwordVisible}
                        .size(24.dp),

                    )
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 20.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        Spacer(modifier = Modifier.height(26.dp))
        Button(onClick = {

        },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(vertical = 4.dp, horizontal = 20.dp),
            shape = RoundedCornerShape(8.dp)
        ){
            Text( text = "Change Password", fontSize = 19.sp)
        }
    }
}}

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

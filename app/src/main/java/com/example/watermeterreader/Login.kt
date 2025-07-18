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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel


@Composable
fun LoginScreen(navController: NavController, authViewModel: AuthViewModel){
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val authState = authViewModel.authState.observeAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    LaunchedEffect(authState.value) {
        when (val state = authState.value) {
            is AuthState.Authenticated -> navController.navigate(Routes.mainscreen){
                popUpTo(Routes.login) {inclusive = true}
            }
            is AuthState.Error -> Toast.makeText(context,
                state.message, Toast.LENGTH_SHORT).show()
            // AuthState.Loading and AuthState.Unauthenticated are handled by UI elements
            else -> Unit
        }
    }

    Column (
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scrollState) // Apply vertical scrolling
            .padding(top = 100.dp, bottom = 16.dp), // Added bottom padding for scrollable content
        horizontalAlignment = Alignment.CenterHorizontally
    ){

        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.size(200.dp),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "CLARIN WATERWORKS SYSTEM",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(52.dp))

        Text(
            text = "Log in",
            fontSize = 43.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(16.dp))

        TextField(
            value = email,
            onValueChange = {email = it},
            label = {Text("Email Address")},
            leadingIcon = { Icon(Icons.Rounded.AccountCircle, contentDescription = "")
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 20.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            singleLine = true,
            enabled = authState.value != AuthState.Loading
        )

        Spacer(modifier = Modifier.height(12.dp))

        TextField(value = password,
            onValueChange = {password = it},
            label = {Text("Password") },
            leadingIcon = { Icon(Icons.Rounded.Lock , contentDescription = "") },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible)
                    painterResource(id = R.drawable.eye)
                else painterResource(id = R.drawable.eye_close)

                Icon(
                    painter = image,
                    contentDescription = "",
                    modifier = Modifier
                        .clickable { passwordVisible = !passwordVisible }
                        .size(24.dp),

                    )
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 20.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            singleLine = true,
            enabled = authState.value != AuthState.Loading
        )
        Spacer(modifier = Modifier.height(26.dp))
        Button(onClick = { authViewModel.login(email,password) },
            enabled = authState.value != AuthState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(vertical = 4.dp, horizontal = 20.dp),
            shape = RoundedCornerShape(8.dp)
        ){
            if (authState.value == AuthState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp), // Adjust size as needed
                    color = Color.White // Or MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text( text = "LOG IN", fontSize = 19.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Forgot Password?",
            fontSize = 16.sp,
            modifier = Modifier.clickable(enabled = authState.value != AuthState.Loading) {
                if (authState.value != AuthState.Loading) {
                    navController.navigate(Routes.forgotpassword)
                }
            }
        )
        // Spacer at the end of a scrollable column ensures content isn't flush with the bottom
        // This is covered by the bottom padding on the Column modifier in this case.
        // If you didn't have bottom padding on the Column, you might add:
        // Spacer(modifier = Modifier.height(16.dp))
    }
}
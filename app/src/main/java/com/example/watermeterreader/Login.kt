package com.example.watermeterreader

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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.Red
import androidx.compose.ui.graphics.Color.Companion.Unspecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController


@Composable
fun LoginScreen(navController: NavController){
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var emailError by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf("") }

//    var email by rememberSaveable { mutableStateOf("") }
//    var password by rememberSaveable { mutableStateOf("") }
//    var passwordVisible by rememberSaveable { mutableStateOf(false) }
//    val isFormValid = email.isNotBlank() && password.isNotBlank()
//      val isEmailValid = Patterns.EMAIL_ADDRESS.matcher(email).matcher(password)
//    var emailError by remember { mutableStateOf("") }
//    var passwordError by remember { mutableStateOf("") }
    //val auth = Firebase.auth

    Column (
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 100.dp),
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
            text = "CLARIN WATERWORKS SYSTEM",//APP NAME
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
            label = {Text(emailError.ifEmpty{"Email Address"}, color = if (emailError.isNotEmpty()) Red else Unspecified) },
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

        TextField(value = password,
            onValueChange = {password = it},
            label = {Text(passwordError.ifEmpty{"Password"}, color = if (passwordError.isNotEmpty()) Red else Color.Unspecified) },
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
        Button(
            onClick = {

//                auth.createUserWithEmailAndPassword(email, password)
//                .addOnCompleteListener{ task ->
//                    if (task.isSuccessful){
//                        navController.navigate(Routes.mainscreen)
//                    }else{
//                        Toast.makeText(context, "Authentication failed", Toast.LENGTH_SHORT).show()
//                    }
//            }

//                emailError = if (email.isBlank()) "Email is required" else ""
//                passwordError = if (password.isBlank()) "Password is required" else ""
//                if (emailError.isEmpty() && passwordError.isEmpty()){
//                    //handle log in here
//                }
                navController.navigate(Routes.mainscreen)
            }, modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(vertical = 4.dp, horizontal = 20.dp),
            shape = RoundedCornerShape(8.dp)
        ){
            Text( text = "LOG IN", fontSize = 19.sp,)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Forgot Password?",
            fontSize = 16.sp,
            modifier = Modifier.clickable { navController.navigate(Routes.forgotpassword)
            }
        )
    }
}

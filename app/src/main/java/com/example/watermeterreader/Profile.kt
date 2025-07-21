package com.example.watermeterreader

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.composable.InputField
import com.example.watermeterreader.composable.SettingsProfileLayout
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun Profile(
    navController: NavController,
    userViewModel: UserViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
){

    val userData by userViewModel.userData.collectAsState()
    val authState by authViewModel.authState.observeAsState()
    val isLoading by userViewModel.isLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit){
        userViewModel.fetchCurrentUserData()
    }
    SettingsProfileLayout(
        navController = navController,
        profileImageRes = R.drawable.user
    ) {
        Spacer(modifier = Modifier.height(80.dp))

        if (isLoading || authState is AuthState.Loading) {
            CircularProgressIndicator()
        } else {
            // Check if the authState is Authenticated and then access its email property
            val currentAuthState = authState
            if (currentAuthState is AuthState.Authenticated) {
                currentAuthState.email?.let { email ->
                    InputField(
                        label = "Email",
                        status = true, // Assuming true means read-only
                        value = email,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        onValueChange = { /* Email is usually not changed here */ }
                    )
                }
            } else if (currentAuthState is AuthState.Error) {
                // Optionally display an error message from authState.message
                Text("Error: ${currentAuthState.message}", color = MaterialTheme.colorScheme.error)
            }
            userData?.name?.let {
                InputField(
                    label = "Full Name",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.userID?.let {
                InputField(
                    label = "Account Number",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.areaOffice?.let {
                InputField(
                    label = "Area Office",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.mobileNumber?.let {
                InputField(
                    label = "Mobile Number",
                    status = true,
                    value = "$it",
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
        }

    }
}
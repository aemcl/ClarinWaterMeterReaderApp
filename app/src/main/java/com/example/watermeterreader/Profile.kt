package com.example.watermeterreader

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun Profile(navController: NavController, viewModel: UserViewModel){

    val userData by viewModel.userData.collectAsState()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit){
        viewModel.fetchCurrentUserData()
    }
    SettingsProfileLayout(navController = navController, profileImageRes = R.drawable.user) {
        Spacer(modifier = Modifier.height(80.dp))

        if (isLoading == true) {
            CircularProgressIndicator()
        }else{
            userData?.name?.let{
                InputField(
                    label = "Full Name",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.userID?.let{
                InputField(
                    label = "Account Number",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.areaOffice?.let{
                InputField(
                    label = "Area Office",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData?.mobileNumber?.let{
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
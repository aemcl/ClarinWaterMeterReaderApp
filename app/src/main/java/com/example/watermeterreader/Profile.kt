package com.example.watermeterreader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun Profile(navController: NavController, viewModel: UserViewModel){

    val userData = viewModel.userData.observeAsState()
    val isLoading = viewModel.isLoading.observeAsState()
    LaunchedEffect(Unit){
        viewModel.getUserData()
    }
    SettingsProfileLayout(navController = navController) {
        Spacer(modifier = Modifier.height(80.dp))

        if (isLoading.value == true) {
            CircularProgressIndicator()
        }else{
            userData.value?.username?.let{
                InputField(
                    label = "Username",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData.value?.name?.let{
                InputField(
                    label = "Full Name",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData.value?.userID?.let{
                InputField(
                    label = "Account Number",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData.value?.areaOffice?.let{
                InputField(
                    label = "Area Office",
                    status = true,
                    value = it,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onValueChange = { it }
                )
            }
            userData.value?.mobileNumber?.let{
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


@Composable
fun EditProfile(navController: NavController,viewModel: UserViewModel){
    val userData = viewModel.userData.observeAsState()
    LaunchedEffect(Unit){
        viewModel.getUserData()
    }
    SettingsProfileLayout(navController = navController) {

        Spacer(modifier = Modifier.height(80.dp))
        userData.value?.username?.let{
            InputField(
                label = "Username",
                status = false,
                value = it,
                textColor = MaterialTheme.colorScheme.onSurface,
                onValueChange = { it }
            )
        }
        userData.value?.name?.let{
            InputField(
                label = "Full Name",
                status = false,
                value = it,
                textColor = MaterialTheme.colorScheme.onSurface,
                onValueChange = { it }
            )
        }
        userData.value?.userID?.let{
            InputField(
                label = "Account Number",
                status = false,
                value = it,
                textColor = MaterialTheme.colorScheme.onSurface,
                onValueChange = { it }
            )
        }
        userData.value?.areaOffice?.let{
            InputField(
                label = "Area Office",
                status = false,
                value = it,
                textColor = MaterialTheme.colorScheme.onSurface,
                onValueChange = { it }
            )
        }
        userData.value?.mobileNumber?.let{
            InputField(
                label = "Mobile Number",
                status = false,
                value = it.toString(),
                textColor = MaterialTheme.colorScheme.onSurface,
                onValueChange = { it }
            )
        }
        // Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { navController.popBackStack() },
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary )
            ) {
                Text("Cancel")
            }
            Button(
                onClick = { /* Handle Save */ },
            ) {
                Text("Save")
            }
        }
    }
}
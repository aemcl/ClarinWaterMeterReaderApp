package com.example.watermeterreader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController

@Composable
fun Profile(navController: NavController){
    val viewModel: ProfileViewModel = viewModel()
    SettingsProfileLayout(navController = navController) {
        Spacer(modifier = Modifier.height(80.dp))
        InputField("Username", true, viewModel.username, MaterialTheme.colorScheme.onSurface) { viewModel.username = it }
        InputField("Full Name", true, viewModel.readerName, MaterialTheme.colorScheme.onSurface) { viewModel.readerName = it }
        InputField("Account Number", true, viewModel.readerAccNo, MaterialTheme.colorScheme.onSurface) { viewModel.readerAccNo = it }
        InputField("Area Office", true, viewModel.areaOffice,MaterialTheme.colorScheme.onSurface) { viewModel.areaOffice = it }
        InputField("Mobile Number", true, viewModel.mobileNumber,MaterialTheme.colorScheme.onSurface) { viewModel.mobileNumber = it }
    }
}

@Composable
fun EditProfile(navController: NavController){
    val viewModel: ProfileViewModel = viewModel()

    SettingsProfileLayout(navController = navController) {

        Spacer(modifier = Modifier.height(80.dp))
        InputField("Username", false, viewModel.username,MaterialTheme.colorScheme.onSurface) { viewModel.username = it }
        InputField("Full Name", false, viewModel.readerName,MaterialTheme.colorScheme.onSurface) { viewModel.readerName = it }
        InputField("Account Number", false, viewModel.readerAccNo,MaterialTheme.colorScheme.onSurface) { viewModel.readerAccNo = it }
        InputField("Area Office", false, viewModel.areaOffice,MaterialTheme.colorScheme.onSurface) { viewModel.areaOffice = it }
        InputField("Mobile Number", false, viewModel.mobileNumber,MaterialTheme.colorScheme.onSurface) { viewModel.mobileNumber = it }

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
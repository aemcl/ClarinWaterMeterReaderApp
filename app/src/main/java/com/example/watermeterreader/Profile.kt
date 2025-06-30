package com.example.watermeterreader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.pages.Settings

@Composable
fun Profile(navController: NavController){
    val viewModel: ProfileViewModel = viewModel()
    SettingsProfileLayout(navController = navController) {

        Spacer(modifier = Modifier.height(80.dp))
        InputField("Username", true, viewModel.username) { viewModel.username = it }
        InputField("Full Name", true, viewModel.readerName) { viewModel.readerName = it }
        InputField("Water Meter ID", true, viewModel.waterMeterId) { viewModel.waterMeterId = it }
        InputField("Area Office", true, viewModel.areaOffice) { viewModel.areaOffice = it }
        InputField("Mobile Number", true, viewModel.mobileNumber) { viewModel.mobileNumber = it }
    }
}

@Composable
fun EditProfile(navController: NavController){
    val viewModel: ProfileViewModel = viewModel()

    SettingsProfileLayout(navController = navController) {

        Spacer(modifier = Modifier.height(80.dp))
        InputField("Username", false, viewModel.username) { viewModel.username = it }
        InputField("Full Name", false, viewModel.readerName) { viewModel.readerName = it }
        InputField("Water Meter ID", false, viewModel.waterMeterId) { viewModel.waterMeterId = it }
        InputField("Area Office", false, viewModel.areaOffice) { viewModel.areaOffice = it }
        InputField("Mobile Number", false, viewModel.mobileNumber) { viewModel.mobileNumber = it }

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
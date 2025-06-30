package com.example.watermeterreader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.navigation.NavController

@Composable
fun Profile(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Profile",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Routes.settings) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                },
                onActionClick = {  },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(top = 100.dp),
                shape = RoundedCornerShape(
                    topStart = 32.dp,
                    topEnd = 32.dp,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable{ /*handle view profile picture*/}
                    )

                    // Input Fields
                    var username by remember { mutableStateOf("username") }
                    var fullName by remember { mutableStateOf("Firstname M Lastname") }
                    var waterMeterId by remember { mutableStateOf("A12345") }
                    var areaOffice by remember { mutableStateOf("Poblacion Norte") }
                    var mobileNumber by remember { mutableStateOf("0912 405 9137") }

                    InputField("Username",true, username) { username = it }
                    InputField("Full Name",true, fullName) { fullName = it }
                    InputField("Water Meter ID",true, waterMeterId) { waterMeterId = it }
                    InputField("Area Office",true, areaOffice) { areaOffice = it }
                    InputField("Mobile Number",true, mobileNumber) { mobileNumber = it }

                }
            }
        }
    }
}

@Composable
fun EditProfile(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Edit Profile",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {  },
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .fillMaxHeight(1f)
                    .padding(top = 100.dp),
                shape = RoundedCornerShape(
                    topStart = 32.dp,
                    topEnd = 32.dp,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    ){
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { /* Handle change profile picture */ }
                        )
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Change Profile Picture",
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(24.dp)
                        )
                    }

                    // Input Fields
                    var username by remember { mutableStateOf("username") }
                    var fullName by remember { mutableStateOf("Firstname M Lastname") }
                    var waterMeterId by remember { mutableStateOf("A12345") }
                    var areaOffice by remember { mutableStateOf("Poblacion Norte") }
                    var mobileNumber by remember { mutableStateOf("0912 405 9137") }

                    InputField("Username",false, username) { username = it }
                    InputField("Full Name",false, fullName) { fullName = it }
                    InputField("Water Meter ID",false, waterMeterId) { waterMeterId = it }
                    InputField("Area Office",false, areaOffice) { areaOffice = it }
                    InputField("Mobile Number",false, mobileNumber) { mobileNumber = it }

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
        }
    }
}
package com.example.watermeterreader.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.OptionItem
import com.example.watermeterreader.ProfileViewModel
import com.example.watermeterreader.Routes
import com.example.watermeterreader.SettingsProfileLayout
import com.example.watermeterreader.TopBar

@Composable
fun Settings(navController: NavController) {
    val viewModel: ProfileViewModel = viewModel()
    SettingsProfileLayout(navController) {
        Text(
            text = viewModel.readerName,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 75.dp)
        )
        Text(text = "Account Number: "+ viewModel.readerAccNo, style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = { /* Handle Sync Readings */ },
            modifier = Modifier.padding(top = 16.dp, bottom = 35.dp)
        ) {
            Text("Sync Readings", fontSize = 20.sp)
        }
        // Option Items
        OptionItem(iconRes = Icons.Default.Edit, text = "Edit Profile", route = Routes.editprofile, navController= navController)
        OptionItem(iconRes = Icons.Default.LockOpen, text = "Change Password", route = Routes.changepassword, navController= navController)
        OptionItem(iconRes = Icons.AutoMirrored.Filled.Help, text = "Help Center", route = Routes.helpcenter, navController= navController)
        OptionItem(iconRes = Icons.Default.Info, text = "About", route = Routes.about, navController= navController)
        Spacer(modifier = Modifier.height(80.dp))
        OptionItem(iconRes = Icons.AutoMirrored.Filled.Logout, text = "Logout", route = Routes.login, navController= navController)
    }

}

@Composable
fun HelpCenter(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Help Center",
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
            //Content here
            Text(
                text = "",
                fontSize = 44.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 25.dp)
            )
        }
    }
}

@Composable
fun About(navController: NavController){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon =  Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "About",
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
            //Content here
            Text(
                text = "",
                fontSize = 44.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 25.dp)
            )
        }
    }
}


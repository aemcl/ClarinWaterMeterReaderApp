package com.example.watermeterreader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.navigation.NavController
import com.example.watermeterreader.composable.TopBar

class Agreements {
    @Composable
    fun TermsofService(navController: NavController){

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopBar(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    pageTitle = "Terms of Service",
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

    @Composable
    fun PrivacyPolicy(navController: NavController){

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopBar(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    pageTitle = "Privacy Policy",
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
}


package com.example.watermeterreader.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.watermeterreader.ListCard
import com.example.watermeterreader.R
import com.example.watermeterreader.Routes
import com.example.watermeterreader.TopBar
import com.example.watermeterreader.viewmodel.ConsumerListViewModel

//same logic to read meter
@Composable
fun History(navController: NavController, viewModel: ConsumerListViewModel = viewModel()){

    val consumers by viewModel.consumerList.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "History",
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
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(consumers) { consumer ->
                ListCard(
                    label = consumer.consumerName,
                    secondText = consumer.serviceAddress,
                    thirdText = consumer.consumerAccountNumber.toString(),
                    image = R.drawable.logo,
                    icon = null,
                    uniqueReadingRoute = Routes.readingdetails,
                    navController = navController
                )
            }
        }
    }
}

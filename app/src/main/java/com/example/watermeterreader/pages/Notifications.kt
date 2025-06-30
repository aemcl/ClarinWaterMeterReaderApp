package com.example.watermeterreader.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.watermeterreader.ListCard

@Composable
fun Notifications() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        ListCard(
            name = "Success",
            address = "Data sync completed for all accounts at 12:39 PM PST, June 19, 2025. All field readings are uploaded.",
            accountNumber = "Just now",
            icon = Icons.Filled.Check
        )

        ListCard(
            name = "Success",
            address = "Data sync completed for all accounts at 12:39 PM PST, June 19, 2025. All field readings are uploaded.",
            accountNumber = "Just now",
            icon = Icons.Filled.Warning
        )
    }
}
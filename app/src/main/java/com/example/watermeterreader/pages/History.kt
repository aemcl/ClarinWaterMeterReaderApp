package com.example.watermeterreader.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.watermeterreader.ListCard
import com.example.watermeterreader.R
import com.example.watermeterreader.Routes

@Composable
fun History(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // History Cards
        ListCard("Firstname Lastname", "Purok 1, Poblacion Norte", "123456", R.drawable.logo/*true*/,null, Routes.readingdetails,navController)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "123456",R.drawable.logo,null, Routes.readingdetails,navController)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "123456",R.drawable.logo,null, Routes.readingdetails,navController)
        ListCard("Purok 1, Poblacion Norte", "Purok 1, Poblacion Norte", "123456",R.drawable.logo,null, Routes.readingdetails,navController)
    }
}


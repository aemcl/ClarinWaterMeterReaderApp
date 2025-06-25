package com.example.watermeterreader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

class Agreements {
    @Composable
    fun TermsofService(navController: NavController){

        Column(modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally)
        {
            Row(horizontalArrangement = Arrangement.Center)
            {
                Text(text = " Terms of Service ",
                    color = Color(0xff0BAD4A),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable{
                    })
            }
        }
    }

    @Composable
    fun PrivacyPolicy(navController: NavController){

        Column(modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally)
        {
            Row(horizontalArrangement = Arrangement.Center)
            {
                Text(text = " Privacy Policy ",
                    color = Color(0xff0BAD4A),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable{
                    })
            }
        }
    }
}
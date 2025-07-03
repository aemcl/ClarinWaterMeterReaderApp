package com.example.watermeterreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.ExperimentalMaterial3Api
import com.example.watermeterreader.ui.theme.WaterMeterReaderTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp

@Suppress("DEPRECATION")
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WaterMeterReaderTheme {
                AppNavigation()
            }
        }
    }
}


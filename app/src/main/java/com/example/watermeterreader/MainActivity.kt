package com.example.watermeterreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.example.watermeterreader.ui.theme.WaterMeterReaderTheme
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import com.google.firebase.FirebaseApp

@Suppress("DEPRECATION")
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val userViewModel = ViewModelProvider(owner = this)[UserViewModel::class]
        val authViewModel: AuthViewModel by viewModels()
        FirebaseApp.initializeApp(this)

        setContent {
            WaterMeterReaderTheme {
                AppNavigation(modifier = Modifier, authViewModel = authViewModel, userViewModel)
            }
        }
    }
}


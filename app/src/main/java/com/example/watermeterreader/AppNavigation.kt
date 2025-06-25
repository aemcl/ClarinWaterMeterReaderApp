package com.example.watermeterreader

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.ui.theme.WaterMeterReaderTheme

@Composable
fun AppNavigation(){
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.welcome) {
        composable(Routes.welcome) {
            WelcomePage(navController)
        }
        composable(Routes.login) {
            LoginScreen(navController)
        }
        composable(Routes.mainscreen) {
            MainScreen(navController)
        }
        composable(Routes.termsofservice) {
            Agreements().TermsofService(navController)
        }
        composable(Routes.privacypolicy) {
            Agreements().PrivacyPolicy(navController)
        }
        composable(Routes.forgotpassword) {
            ForgotPassword(navController)
        }
        composable(Routes.resetpassword) {
            ResetPasswordScreen(navController)
        }
    }
}
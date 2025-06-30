package com.example.watermeterreader

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.watermeterreader.pages.About
import com.example.watermeterreader.pages.HelpCenter
import com.example.watermeterreader.pages.Settings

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
        composable(Routes.settings) {
            Settings(navController)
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
            ResetPassword(navController)
        }

        composable(Routes.changepassword) {
            ChangePassword(navController)
        }
        composable(Routes.changepasswordconfirm) {
            ChangePasswordConfirm(navController)
        }

        composable(Routes.profile) {
            Profile(navController)
        }
        composable(Routes.editprofile) {
            EditProfile(navController)
        }

        composable(Routes.meterreading) {
            MeterReading(navController)
        }
        composable(Routes.readingdetails) {
            MeterReadingDetails(navController)
        }
        composable(Routes.seebill) {
            Bill(navController)
        }
        composable(Routes.helpcenter) {
            HelpCenter()
        }
        composable(Routes.about) {
            About()
        }
        composable(Routes.unreadList) {
            UnreadMeter(navController)
        }
        composable(Routes.readList) {
            ReadMeter(navController)
        }
        composable(Routes.penaltyList) {
            PenaltyMeter(navController)
        }
    }
}
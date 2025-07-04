package com.example.watermeterreader

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.UserViewModel

@Composable
fun AppNavigation(modifier: Modifier = Modifier,authViewModel: AuthViewModel, userViewModel: UserViewModel){
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.welcome) {
        composable(Routes.welcome) {
            WelcomePage(navController)
        }
        composable(Routes.login) {
            LoginScreen(navController, authViewModel)
        }
        composable(Routes.mainscreen) {
            MainScreen(navController, authViewModel, userViewModel)
        }
        composable(Routes.home) {
            Home(navController)
        }
        composable(Routes.history) {
            History(navController)
        }
        composable(Routes.settings) {
            Settings(navController,authViewModel, userViewModel)
        }
        composable(Routes.notifications) {
            Notifications(navController)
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
            Profile(navController, userViewModel)
        }
        composable(Routes.editprofile) {
            EditProfile(navController, userViewModel)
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
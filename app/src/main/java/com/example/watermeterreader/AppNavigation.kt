package com.example.watermeterreader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.watermeterreader.pages.About
import com.example.watermeterreader.pages.HelpCenter

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel
){
    val navController = rememberNavController()
    val authState by authViewModel.authState.observeAsState()

    if (authState == null || authState is AuthState.Loading){
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) { Text( text = "Loading...", fontSize = 20.sp) }
    }

    val startDestination = when (authState) {
        is AuthState.Authenticated -> Routes.mainscreen
        else -> Routes.welcome
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.welcome) {
            WelcomePage(navController, authViewModel)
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
        composable(Routes.meterreading) {
            MeterReading(navController)
        }
        composable(Routes.readingdetails) {
            MeterReadingDetails(navController, hiltViewModel(), hiltViewModel(), hiltViewModel(), "")
        }
        composable(Routes.seebill) {
            Bill()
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
        composable(
            route = "${Routes.readingdetails}/{consumerAccountNumber}",
            arguments = listOf(navArgument("consumerAccountNumber") { type = NavType.StringType })
        ) { backStackEntry ->
            val consumerAccountNumber = backStackEntry.arguments?.getString("consumerAccountNumber") ?: ""
            MeterReadingDetails(
                navController = navController,
                consumerViewModel = hiltViewModel(),
                meterReadingViewModel = hiltViewModel(),
                waterMeterDetailsViewModel = hiltViewModel(),
                consumerAccountNumber = consumerAccountNumber
            )
        }
        composable(Routes.helpcenter) {
            HelpCenter(navController)
        }
        composable(Routes.about) {
            About(navController)
        }
    }
}
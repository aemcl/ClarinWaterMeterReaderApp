package com.example.watermeterreader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.watermeterreader.pages.About
import com.example.watermeterreader.pages.HelpCenter
import com.example.watermeterreader.pages.History
import com.example.watermeterreader.pages.Home
import com.example.watermeterreader.pages.Notifications
import com.example.watermeterreader.pages.Settings
import com.example.watermeterreader.utils.RequestBluetoothPermissions
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.UserViewModel


@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel
){
    val navController = rememberNavController()
    val authState by authViewModel.authState.observeAsState()
    var arePermissionsGranted by remember { mutableStateOf(false) }

    // Request Bluetooth permissions at app startup
    RequestBluetoothPermissions {
        arePermissionsGranted = true
    }

    val isLoading = authState == null || authState is AuthState.Loading

    if (isLoading) {
        // You can show a ProgressBar or a dedicated SplashScreen here
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        val startDestination = when (authState) {
            is AuthState.Authenticated -> Routes.mainscreen
            else -> Routes.welcome // Covers Unauthenticated, Error, or any other state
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
        composable(Routes.profile) {
            Profile(navController, userViewModel)
        }
        composable(Routes.meterreading) {
            MeterReading(
                navController = navController,
                consumerViewModel = hiltViewModel(),
                meterReadingViewModel = hiltViewModel(),
                waterMeterDetailsViewModel = hiltViewModel(),
                userViewModel = hiltViewModel()
            )
        }
        composable(
            route = "${Routes.seebill}/{consumerAccountNumber}",
            arguments = listOf(navArgument("consumerAccountNumber") { type = NavType.StringType })
        ) { backStackEntry ->
            val consumerAccountNumber = backStackEntry.arguments?.getString("consumerAccountNumber") ?: ""
            Bill(
                navController = navController,
                consumerViewModel = hiltViewModel(),
                meterReadingViewModel = hiltViewModel(),
                waterMeterDetailsViewModel = hiltViewModel(),
                consumerAccountNumber = consumerAccountNumber
            )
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
}
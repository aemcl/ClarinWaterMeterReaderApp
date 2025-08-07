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
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.watermeterreader.legalandsupport.About
import com.example.watermeterreader.legalandsupport.HelpCenter
import com.example.watermeterreader.legalandsupport.PrivacyPolicy
import com.example.watermeterreader.legalandsupport.TermsOfService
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
    userViewModel: UserViewModel,
    navController: NavHostController
) {
    val authState by authViewModel.authState.observeAsState()
    var arePermissionsGranted by remember { mutableStateOf(false) }

    RequestBluetoothPermissions {
        arePermissionsGranted = true
    }

    val isLoading = authState == null || authState is AuthState.Loading

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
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
                Settings(navController, authViewModel, userViewModel)
            }
            composable(Routes.notifications) {
                Notifications(navController)
            }
            composable(Routes.termsofservice) {
                TermsOfService(navController = navController, context = navController.context)
            }
            composable(Routes.privacypolicy) {
                PrivacyPolicy(navController = navController, context = navController.context)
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
                route = "${Routes.seebill}/{readingID}",
                arguments = listOf(navArgument("readingID") { type = NavType.StringType })
            ) { backStackEntry ->
                Bill(
                    navController = navController,
                    readingID = backStackEntry.arguments?.getString("readingID") ?: ""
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
                route = "${Routes.readingdetails}/{readingID}",
                arguments = listOf(navArgument("readingID") { type = NavType.StringType })
            ) { backStackEntry ->
                val readingID = backStackEntry.arguments?.getString("readingID") ?: ""
                MeterReadingDetails(
                    navController = navController,
                    consumerViewModel = hiltViewModel(),
                    meterReadingViewModel = hiltViewModel(),
                    waterMeterDetailsViewModel = hiltViewModel(),
                    readingID = readingID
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
package com.example.watermeterreader

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.watermeterreader.legalandsupport.ConsentDialog
import com.example.watermeterreader.legalandsupport.LegalRepository
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WelcomePage(navController: NavController, authViewModel: AuthViewModel) {
    val authState by authViewModel.authState.observeAsState(AuthState.Unauthenticated)
    val scrollState = rememberScrollState()
    val legalRepository = remember { LegalRepository(navController.context) }
    var showConsentDialog by remember { mutableStateOf(false) }
    var tosVersion by remember { mutableStateOf<String?>(null) }
    var privacyVersion by remember { mutableStateOf<String?>(null) }
    var hasConsent by remember { mutableStateOf(false) }

    // Check consent status on welcome page load
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val tos = legalRepository.getTermsOfService()
            val privacyPolicy = legalRepository.getPrivacyPolicy()
            tosVersion = tos.version
            privacyVersion = privacyPolicy.version
            val tosConsent = legalRepository.checkConsent(navController.context, "terms_of_service", tos.version)
            val privacyConsent = legalRepository.checkConsent(navController.context, "privacy_policy", privacyPolicy.version)
            hasConsent = tosConsent && privacyConsent
            showConsentDialog = !hasConsent
        }
    }

    // Navigate to mainscreen if authenticated
    LaunchedEffect(authState) {
        if (authState is AuthState.Authenticated) {
            navController.navigate(Routes.mainscreen) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        }
    }

    // Show consent dialog if needed
    if (showConsentDialog) {
        ConsentDialog(
            docType = if (!legalRepository.checkConsent(navController.context, "terms_of_service", tosVersion)) "Terms of Service" else "Privacy Policy",
            version = if (!legalRepository.checkConsent(navController.context, "terms_of_service", tosVersion)) tosVersion ?: "0.0" else privacyVersion ?: "0.0",
            onAccept = {
                if (!legalRepository.checkConsent(navController.context, "terms_of_service", tosVersion)) {
                    legalRepository.saveConsent(navController.context, "terms_of_service", tosVersion ?: "0.0")
                    if (legalRepository.checkConsent(navController.context, "privacy_policy", privacyVersion)) {
                        showConsentDialog = false
                        hasConsent = true
                    } else {
                        // Show Privacy Policy consent next
                    }
                } else {
                    legalRepository.saveConsent(navController.context, "privacy_policy", privacyVersion ?: "0.0")
                    showConsentDialog = false
                    hasConsent = true
                }
            },
            onDismiss = {
                showConsentDialog = false
                (navController.context as? Activity)?.finish() // Exit app if consent declined
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 100.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.size(315.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "CLARIN WATERWORKS SYSTEM",
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Tagline",
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(250.dp))
        Button(
            onClick = {
                if (hasConsent) {
                    navController.navigate(Routes.login) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    }
                } else {
                    showConsentDialog = true
                }
            },
            enabled = hasConsent, // Disable until consent is given
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .padding(vertical = 4.dp, horizontal = 20.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "Continue",
                fontSize = 24.sp
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        HypertextLink(navController)
    }
}

@Composable
fun HypertextLink(navController: NavController) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "By clicking Continue, you agree to our",
            textAlign = TextAlign.Center
        )
        Row(
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = " Terms of Service ",
                color = Color(0xff0BAD4A),
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable { navController.navigate(Routes.termsofservice) }
            )
            Text(text = "and", textAlign = TextAlign.Center)
            Text(
                text = " Privacy Policy ",
                color = Color(0xff0BAD4A),
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable { navController.navigate(Routes.privacypolicy) }
            )
        }
    }
}
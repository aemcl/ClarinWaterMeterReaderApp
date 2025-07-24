package com.example.watermeterreader.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.watermeterreader.R
import com.example.watermeterreader.Routes
import com.example.watermeterreader.composable.OptionItem
import com.example.watermeterreader.composable.SettingsProfileLayout
import com.example.watermeterreader.viewmodel.AuthState
import com.example.watermeterreader.viewmodel.AuthViewModel
import com.example.watermeterreader.viewmodel.MeterReadingViewModel
import com.example.watermeterreader.viewmodel.UserViewModel
import kotlinx.coroutines.launch

@Composable
fun Settings(
    navController: NavController,
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel,
    meterReadingViewModel: MeterReadingViewModel = hiltViewModel()
) {
    val authState = authViewModel.authState.observeAsState()
    val userData by userViewModel.userData.collectAsState()

    val isSyncing by meterReadingViewModel.isSyncing.collectAsState()
    val syncMessage by meterReadingViewModel.syncMessage.collectAsState()

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit){
        userViewModel.fetchCurrentUserData()
    }
    LaunchedEffect(authState.value) {
        when(authState.value){
            is AuthState.Unauthenticated -> navController.navigate(Routes.login)
            else -> Unit
        }
    }

    LaunchedEffect(syncMessage) {
        syncMessage?.let { message ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = androidx.compose.material3.SnackbarDuration.Short
                )
                meterReadingViewModel.clearSyncMessage()
            }
        }
    }

     Box(modifier = Modifier.fillMaxSize()){
        SettingsProfileLayout(navController, profileImageRes = R.drawable.user) {
            userData?.name?.let{
                Text(
                    text = it,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 55.dp)
                )}

            userData?.userID?.let{
                Text(
                    text = "Account Number: $it",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Button(
                onClick = {
                    if (!isSyncing){
                        meterReadingViewModel.syncReadingsFromSettingsButton()
                    }
                },
                enabled = !isSyncing,
                modifier = Modifier.padding(top = 16.dp, bottom = 35.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text("Sync Readings", fontSize = 20.sp)
            }
            OptionItem(iconRes = Icons.Default.Edit, text = "Profile", route = Routes.profile, navController= navController)
            OptionItem(iconRes = Icons.AutoMirrored.Filled.Help, text = "Help Center", route = Routes.helpcenter, navController= navController)
            OptionItem(iconRes = Icons.Default.Info, text = "About", route = Routes.about, navController= navController)
            Spacer(modifier = Modifier.height(80.dp))
            //Logout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = { authViewModel.signOut() })
                    .padding(top = 5.dp)
                    .padding(vertical = 5.dp, horizontal = 25.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 20.dp)
                            .size(32.dp)
                    )
                    Text(text = "Logout", fontSize = 22.sp)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(32.dp)
                )
            }
        }
         SnackbarHost(
             hostState = snackbarHostState,
             modifier = Modifier.align(Alignment.BottomCenter)
         )
    }
}
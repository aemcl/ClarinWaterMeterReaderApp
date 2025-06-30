package com.example.watermeterreader.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.watermeterreader.OptionItem
import com.example.watermeterreader.Routes

@Composable
fun Settings(navController: NavController) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 96.dp)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(1f)
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(
                topStart = 32.dp,
                topEnd = 32.dp,
                bottomStart = 0.dp,
                bottomEnd = 0.dp
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable{navController.navigate(Routes.profile)}
                )
                Text(text = "Firstname Lastname", style = MaterialTheme.typography.titleMedium)
                Text(text = "Account Number 123456", style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { /* Handle Sync Readings */ },
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Text("Sync Readings")
                }
                // Option Items
                OptionItem(iconRes = Icons.Default.Edit, text = "Edit Profile", route = Routes.editprofile, navController= navController)
                OptionItem(iconRes = Icons.Default.LockOpen, text = "Change Password", route = Routes.changepassword, navController= navController)
                OptionItem(iconRes = Icons.AutoMirrored.Filled.Help, text = "Help Center", route = Routes.helpcenter, navController= navController)
                OptionItem(iconRes = Icons.Default.Info, text = "About", route = Routes.about, navController= navController)
            }
        }
    }
}

@Composable
fun HelpCenter(){

}

@Composable
fun About(){

}


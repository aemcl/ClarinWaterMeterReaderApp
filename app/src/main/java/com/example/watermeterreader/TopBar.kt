package com.example.watermeterreader


import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(
    icon: ImageVector?,
    pageTitle: String,
    actionIcon: ImageVector?,
    actionTitle: String,
    topbarColor: Color,
    onNavigationClick: () -> Unit,
    onActionClick: () -> Unit,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        navigationIcon = {
            if (icon != null) {
                IconButton(onClick = onNavigationClick) {
                    Icon(
                        imageVector = icon,
                        modifier = Modifier.size(50.dp),
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        actions = {
            if (actionIcon != null) {
                IconButton(onClick = onActionClick) {
                    Icon(
                        imageVector = actionIcon,
                        modifier = Modifier.size(32.dp),
                        contentDescription = actionTitle,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth(),
//            .statusBarsPadding(),
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = topbarColor)
    )
}

//@Composable
//fun Modifier.statusBarsPadding(): Modifier {
//    return this.then(
//        Modifier.padding(
//            WindowInsets.statusBars.asPaddingValues()
//        )
//    )
//}
package com.example.watermeterreader.model

import androidx.compose.ui.graphics.vector.ImageVector

data class NavItem(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int,
    val route: String,
    val topBarNavIcon: ImageVector? = null,
    val topBarActionIcon: ImageVector? = null,
)
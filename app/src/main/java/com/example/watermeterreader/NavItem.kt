package com.example.watermeterreader

import androidx.compose.ui.graphics.vector.ImageVector

data class NavItem(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int,
    val route: String ,
    val topBarNavIcon: ImageVector? = null,
    val topBarActionIcon: ImageVector? = null,
//    val actionIcon: ImageVector?= null,
//    val actionTitle: String,
)

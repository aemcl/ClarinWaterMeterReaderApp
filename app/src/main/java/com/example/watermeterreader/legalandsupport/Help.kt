package com.example.watermeterreader.legalandsupport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.watermeterreader.composable.SupportFormat
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.watermeterreader.composable.TopBar

data class SupportItem(
    val title: String? = null,
    val question: String? = null,
    val content: String
)

@Composable
fun HelpCenter(navController: NavController) {
    val helpItems = remember {
        listOf(
            SupportItem(
                title = "Getting Started",
                question = "How do I install the Water Meter Reader App?",
                content = "\u2022 Download the Water Meter Reader App from the Apple App Store or Google Play Store.\n" +
                        "\u2022 Follow the on-screen instructions to install and open the app.\n" +
                        "\u2022 Sign up with your email or log in if you already have an account."
            ),
            SupportItem(
                question = "How do I add a water meter reading?",
                content = "1. Open the app and navigate to the \"Add Reading\" section.\n" +
                        "2. Enter the meter reading as shown on your water meter.\n" +
                        "3. Tap \"Save\" to record the reading.\n"
            ),
            SupportItem(
                title = "Features",
                question = "Notifications",
                content = "1. Open the app and navigate to the \"Add Reading\" section.\n" +
                        "2. Enter the meter reading as shown on your water meter.\n" +
                        "3. Tap \"Save\" to record the reading.\n"
            ),
            SupportItem(
                title = "Troubleshooting",
                question = "I forgot my password. How do I reset it?",
                content = "\u2022 On the login screen, tap \"Forgot Password?\"\n" +
                        "\u2022 Enter your email address and follow the instructions sent to your inbox.\n"
            ),
            SupportItem(
                title = "Contact Support",
                question = "If you need further assistance, reach out to us:",
                content = "\u2022 Email: support@watermeterreader.com\n" +
                        "\u2022 Response Time: Within 24 hours\n" +
                        "\u2022 Hours: Monday–Friday, 9 AM–5 PM PST"
            )
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Help Center",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = {
                    navController.popBackStack()
                },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            style = ParagraphStyle(
                                textIndent = TextIndent(firstLine = 24.sp)
                            )
                        ) {
                            append(
                                "Welcome to the Help Center for the Water Meter Reader App! Here, you'll " +
                                "find answers to common questions and guidance on using the app to track your " +
                                "water usage effectively."
                            )
                        }
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Justify,
                    lineHeight = 20.sp
                )
            }
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
            items(helpItems) { helpItem ->
                SupportFormat(
                    title = helpItem.title ?: "",
                    question = helpItem.question ?: "",
                    content = helpItem.content
                )
            }
        }
    }
}

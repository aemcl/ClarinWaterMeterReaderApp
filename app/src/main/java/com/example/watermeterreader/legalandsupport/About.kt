package com.example.watermeterreader.legalandsupport

import androidx.compose.foundation.layout.Arrangement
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
import com.example.watermeterreader.composable.SupportFormat
import com.example.watermeterreader.composable.TopBar

@Composable
fun About(navController: NavController) {
    val aboutItems = remember {
        listOf(
            SupportItem(
                title = "Our Story",
                content = "Founded in 2025, the Water Meter Reader App was created to simplify water usage tracking " +
                        "for homeowners, renters, and property managers. By providing intuitive tools to log meter readings, analyze consumption, " +
                        "and receive timely reminders, we aim to make water management accessible to everyone."+
                "\n"
            ),
            SupportItem(
                title = "Key Features",
                content = "\u2022 Manual Meter Input: Easily log your water meter readings.\n" +
                        "\u2022 Usage Insights: Visualize your consumption patterns with clear graphs.\n" +
                        "\u2022 Goal Setting: Set water-saving goals and track your progress.\n" +
                        "\u2022 Notifications: Get reminders to submit readings on time.\n"

            ),
            SupportItem(
                title = "Our Commitment",
                content = "We are committed to user privacy, data security, and environmental sustainability. " +
                        "The app is designed to be user-friendly, secure, and reliable," +
                        " ensuring you have the tools to make informed decisions about your water usage."+
                        "\n"
            ),
            SupportItem(
                title = "Contact Us",
                question = "Have questions or feedback? Reach out at:",
                content = "\u2022 Email: support@watermeterreader.com\n" +
                        "\u2022 Response Time: Within 24 hours\n" +
                        "\u2022 Hours: Monday–Friday, 9 AM–5 PM PST"
            ),
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "About",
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
                                "The Water Meter Reader App is designed to help you monitor and " +
                                "manage your water usage with ease. " +
                                "Our mission is to empower users to conserve water, reduce utility bills, " +
                                "and contribute to a sustainable future."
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
            items(aboutItems) { aboutItem ->
                SupportFormat(
                    title = aboutItem.title ?: "",
                    question = aboutItem.question?:"",
                    content = aboutItem.content
                )
            }
        }
    }
}
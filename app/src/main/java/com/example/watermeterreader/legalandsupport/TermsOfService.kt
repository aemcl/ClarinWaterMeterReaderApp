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
import com.example.watermeterreader.composable.TopBar
import com.example.watermeterreader.composable.SupportFormat

@Composable
fun TermsOfService(navController: NavController) {
    val privacyPolicyItems = remember {
        listOf(
            SupportItem(
                title = "1. Acceptance of Terms",
                content = "By downloading, installing, or using the app, you agree to be bound by these Terms and our Privacy Policy. If you do not agree, do not use the app.\n"
            ),
            SupportItem(
                title = "2. Use of the App",
                content = "\u2022 Eligibility: You must be at least 13 years old to use the app.\n" +
                        "\u2022 License: We grant you a non-exclusive, non-transferable license to use the app for personal, non-commercial purposes.\n" +
                        "\u2022 Prohibited Actions: You may not:\n" +
                        "\t\u2022 Reverse-engineer, decompile, or modify the app.\n" +
                        "\t\u2022 Use the app for illegal purposes or to violate any laws.\n" +
                        "\t\u2022 Share your account credentials with others.\n"

            ),
            SupportItem(
                title = "4. Intellectual Property",
                content = "All app content, including code, design, and trademarks, is owned by or licensed to us. You may not reproduce or distribute any part of the app without permission.\n"

            ),
            SupportItem(
                title = "5. Termination",
                content ="\u2022 We may suspend or terminate your access if you violate these Terms.\n" +
                        "\u2022 You may stop using the app at any time and request account deletion via support@watermeterreader.com.\n"

            ),
            SupportItem(
                title = "6. Disclaimer of Warranties",
                content = "The app is provided \"as is\" without warranties of any kind. We do not guarantee the accuracy of usage analytics or uninterrupted access to the app.\n"

            ),
            SupportItem(
                title = "7. Limitation of Liability",
                content = "To the extent permitted by law, we are not liable for any damages arising from your use of the app, including data loss or inaccuracies in meter readings.\n"

            ),
            SupportItem(
                title = "8. Changes to Terms",
                content = "We may update these Terms at any time. We will notify you of significant changes via email or in-app notifications. Continued use of the app constitutes acceptance of the updated Terms.\n"

            ),
            SupportItem(
                title = "9. Governing Law",
                content = "These Terms are governed by the laws of the State of California, USA, without regard to conflict of law principles.\n"

            ),
            SupportItem(
                title = "Contact Us",
                question = "For questions about these Terms, contact:",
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
                pageTitle = "Privacy Policy",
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
                                "Effective Date: July 29, 2025\n" +
                                        "\n" +
                                        "Welcome to the Water Meter Reader App (\"we,\" \"us,\" or \"our\"). " +
                                        "By using our app, you agree to these Terms of Service (\"Terms\"). Please read them carefully."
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
            items(privacyPolicyItems) { privacyPolicyItem ->
                SupportFormat(
                    title = privacyPolicyItem.title ?: "",
                    question = privacyPolicyItem.question?:"",
                    content = privacyPolicyItem.content
                )
            }
        }
    }
}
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
import com.example.watermeterreader.composable.SupportFormat
import androidx.navigation.NavController
import com.example.watermeterreader.composable.TopBar

@Composable
fun PrivacyPolicy(navController: NavController) {
    val privacyPolicyItems = remember {
        listOf(
            SupportItem(
                title = "Information We Collect",
                question = "Personal Information",
                content = "\u2022 Account Information: When you sign up, we collect your email address and, optionally, your name.\n" +
                        "\u2022 User-Provided Data: Water meter readings, usage goals, and notification preferences you enter in the app.\n"
            ),
            SupportItem(
                question = "Non-Personal Information",
                content = "\u2022 Usage Data: We collect anonymized data about how you use the app, such as feature usage and session duration.\n" +
                        "\u2022 Device Information: Device type, operating system, and app version to improve performance.\n"

            ),
            SupportItem(
                title = "How We Use Your Information",
                content = "\u2022 To provide and improve app functionality, such as saving readings and generating usage analytics.\n" +
                        "\u2022 To send notifications and reminders based on your preferences.\n" +
                        "\u2022 To analyze anonymized usage data to enhance the app experience.\n" +
                        "\u2022 To respond to your support inquiries or feedback.\n"

            ),
            SupportItem(
                title = "Data Sharing",
                question = "We do not sell or share your personal information with third parties, except:",
                content ="\u2022 With service providers (e.g., cloud storage) who are bound by confidentiality agreements.\n" +
                        "\u2022 To comply with legal obligations, such as responding to a court order.\n"

            ),
            SupportItem(
                title = "Data Security",
                content = "We use industry-standard encryption and security measures to protect your data. However, no system is completely secure, and we cannot guarantee absolute security."

            ),
            SupportItem(
                title = "Your Choices",
                content = "\u2022 Access and Update: You can view and edit your account information in the app’s \"Settings\" section.\n" +
                        "\u2022 Delete Data: Request account deletion by emailing support@watermeterreader.com. We will delete your personal data within 30 days, except where required by law.\n" +
                        "\u2022 Opt-Out: Disable notifications in the app’s \"Settings\" or unsubscribe from emails."

            ),
            SupportItem(
                title = "Children’s Privacy",
                content = "The app is not intended for users under 13. We do not knowingly collect data from children under 13.\n"

            ),
            SupportItem(
                title = "Changes to This Policy",
                content = "We may update this Privacy Policy from time to time. We will notify you of significant changes via email or in-app notifications. The updated policy will be effective upon posting.\n"

            ),
            SupportItem(
                title = "Contact Us",
                question = "For questions about this Privacy Policy, contact:",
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
                                        "Your privacy is important to us. This Privacy Policy explains " +
                                        "how the Water Meter Reader App (\"we,\" \"us,\" or \"our\") collects, uses, " +
                                        "and protects your information when you use our app."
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
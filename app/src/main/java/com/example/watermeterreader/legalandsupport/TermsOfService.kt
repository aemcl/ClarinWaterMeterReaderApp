package com.example.watermeterreader.legalandsupport

import android.content.Context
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TermsOfService(navController: NavController, context: Context) {
    val legalRepository = remember { LegalRepository(context) }
    var document by remember { mutableStateOf<LegalDocument?>(null) }
    var showConsentDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val doc = withContext(Dispatchers.IO) { legalRepository.getTermsOfService() }
        document = doc
        if (!legalRepository.checkConsent(context, "terms_of_service", doc.version)) {
            showConsentDialog = true
        }
    }
    if (showConsentDialog && document != null) {
        ConsentDialog(
            docType = "Terms of Service",
            version = document!!.version.toString(),
            onAccept = {
                legalRepository.saveConsent(context, "terms_of_service", document!!.version)
                showConsentDialog = false
            },
            onDismiss = {
                showConsentDialog = false
                navController.popBackStack()
            }
        )
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                pageTitle = "Terms of Service",
                actionIcon = null,
                actionTitle = "",
                onNavigationClick = { navController.popBackStack() },
                onActionClick = {},
                navController = navController,
                topbarColor = MaterialTheme.colorScheme.background
            )
        }
    ) { paddingValues ->
        document?.let { doc ->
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
                                append("Effective Date: ${doc.effectiveDate}\n\n${doc.intro}")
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
                items(doc.sections) { section ->
                    SupportFormat(
                        title = section.title ?: "",
                        question = section.question ?: "",
                        content = section.content
                    )
                }
            }
        }
    }
}
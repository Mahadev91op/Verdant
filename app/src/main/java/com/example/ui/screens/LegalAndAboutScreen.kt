package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.SupportConfig
import com.example.data.UpdateCheckResult
import com.example.data.UpdateChecker
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import kotlinx.coroutines.launch

enum class LegalAboutTab(val label: String) {
    SUPPORT("Support"),
    PRIVACY_LEGAL("Privacy & Legal"),
    ABOUT_UPDATES("About & Updates")
}

@Composable
fun LegalAndAboutScreen(
    initialTab: LegalAboutTab = LegalAboutTab.ABOUT_UPDATES,
    isOnline: Boolean,
    onOpenDataDeletion: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(initialTab) }
    var whatsappMessage by remember { mutableStateOf(SupportConfig.DEFAULT_WHATSAPP_MESSAGE) }
    var emailSubject by remember { mutableStateOf(SupportConfig.DEFAULT_EMAIL_SUBJECT) }
    var emailBody by remember { mutableStateOf("Hi Verdant Support Team,\n\n[Describe your question or issue here]\n\nApp Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
    var supportFeedback by remember { mutableStateOf<String?>(null) }

    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("legal_about_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.onSurface)
            }
            Spacer(Modifier.width(4.dp))
            Text("Support, Legal & About", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        }

        // Section Tabs (scrollable so labels never clip or wrap on narrow screens)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LegalAboutTab.entries) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                LegalAboutTab.SUPPORT -> {
                    // WhatsApp Support Card (Chat redirect via https://wa.me ONLY — NO tel: links)
                    VerdantCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Chat, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp))
                            Text("WhatsApp Chat Support", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Opens WhatsApp chat directly using an official HTTPS wa.me link (no phone call is placed). Edit your message below before opening.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = whatsappMessage,
                            onValueChange = { if (it.length <= 400) whatsappMessage = it },
                            label = { Text("Pre-filled WhatsApp message") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("whatsapp_message_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val opened = SupportConfig.openWhatsAppSupport(
                                    context = context,
                                    message = whatsappMessage,
                                    appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                                )
                                supportFeedback = if (opened) {
                                    "Opening WhatsApp chat…"
                                } else {
                                    "WhatsApp or a browser was not found on this device. Please use Email Support below."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_whatsapp_support_button")
                        ) {
                            Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Message on WhatsApp", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Email Support Card (mailto:)
                    VerdantCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Email, contentDescription = null, tint = c.secondary, modifier = Modifier.size(22.dp))
                            Text("Email Support", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Contact: ${SupportConfig.SUPPORT_EMAIL}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                            color = c.secondaryText
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = emailSubject,
                            onValueChange = { if (it.length <= 120) emailSubject = it },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("email_subject_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = emailBody,
                            onValueChange = { if (it.length <= 1000) emailBody = it },
                            label = { Text("Message") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("email_body_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                val opened = SupportConfig.openEmailSupport(context, emailSubject, emailBody)
                                supportFeedback = if (opened) {
                                    "Opening your email client…"
                                } else {
                                    "No email app configured. Reach us at ${SupportConfig.SUPPORT_EMAIL}."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.secondarySoft, contentColor = c.secondaryText),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_email_support_button")
                        ) {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Support Email", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (supportFeedback != null) {
                        Surface(shape = RoundedCornerShape(12.dp), color = c.primarySoft) {
                            Text(
                                text = supportFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.primaryText,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    }
                }

                LegalAboutTab.PRIVACY_LEGAL -> {
                    VerdantCard {
                        Text("Privacy Policy & DPDP Act 2023 Alignment", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Verdant is designed with data minimization, purpose limitation, informed user consent, and easy data deletion in mind (aligned with India's Digital Personal Data Protection Act, 2023 principles — provided as product privacy guidance, not formal legal certification).",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        PolicyBullet("Private Data Isolation", "Your email, phone number, private journal entries, knowledge notes, personal goals, tasks, habits, and calendar blocks are stored strictly under your private user path and are never readable by other users.")
                        PolicyBullet("Optional Public Community Data", "Only your chosen Display Name, avatar, 10-digit Public UID, level, XP, active days, and public activity indicators appear in Community Leaderboard or exact-UID lookup — and you can hide yourself in one tap in Settings.")
                        PolicyBullet("Zero Enumeration Protection", "Other users cannot browse or scrape the Public UID directory. Lookup works only by exact 10-digit UID match when your profile is public.")
                        PolicyBullet("Offline & Cloud Retention", "Signed-in accounts use Firebase Firestore offline persistence for reliable local access and automatic cloud sync. Local-Only Mode stores data strictly in private app storage on your device.")
                        PolicyBullet("Soft Archiving & Erasure", "You can archive habits without losing historical streaks, export your full data (JSON/CSV/PDF), or request complete account data deletion at any time.")
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenDataDeletion,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.error.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("legal_open_data_deletion")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Data Export & Account Deletion Center")
                        }
                    }

                    VerdantCard {
                        Text("Terms, Transparency & Community Guidelines", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Spacer(Modifier.height(6.dp))
                        PolicyBullet("Activity Indicators Disclaimer", "Growth scores, discipline percentages, and analytics insights in Verdant are app-generated activity indicators computed solely from your logged sessions and completions — not medical, clinical, or scientific assessments.")
                        PolicyBullet("Fair Community Conduct", "Choose a respectful public Display Name. Attempting to manipulate device clocks or submit fraudulent rewards undermines community leaderboards and is blocked by client integrity guards.")
                        PolicyBullet("Service Availability", "Core personal tracking works offline on your device. Online cloud sync, leaderboards, and public UID lookups require an active internet connection and Firebase backend availability.")
                    }
                }

                LegalAboutTab.ABOUT_UPDATES -> {
                    // About Verdant & Credits Card
                    VerdantCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Eco, contentDescription = null, tint = c.primary, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Verdant", style = MaterialTheme.typography.titleLarge, color = c.onSurface, fontWeight = FontWeight.Bold)
                                Text("Grow Yourself, Every Day.", style = MaterialTheme.typography.bodySmall, color = c.primaryText)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = c.outlineSubtle)
                        Spacer(Modifier.height(10.dp))
                        AboutDetailRow("Installed Version", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                        AboutDetailRow("Developer", "Mahadev")
                        AboutDetailRow("Agency", "DevSamp")
                        AboutDetailRow("Architecture", "Offline-First • Firebase Cloud Sync")
                    }

                    // Update Center Card (Honest, Live BuildConfig Version, No Fake Alerts, No Arbitrary APK Downloads)
                    VerdantCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = c.secondary, modifier = Modifier.size(22.dp))
                            Text("Update Center", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Current build: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}). Updates are checked only against official verified HTTPS release channels — Verdant never downloads unverified executables.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    checkingUpdate = true
                                    updateResult = UpdateChecker.checkForUpdates(isOnline = isOnline)
                                    checkingUpdate = false
                                }
                            },
                            enabled = !checkingUpdate,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.secondary, contentColor = c.onSecondary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("check_for_updates_button")
                        ) {
                            if (checkingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = c.onSecondary)
                                Spacer(Modifier.width(8.dp))
                                Text("Checking official release…")
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Check for Official Updates")
                            }
                        }

                        when (val res = updateResult) {
                            is UpdateCheckResult.UpToDate -> {
                                Spacer(Modifier.height(10.dp))
                                Surface(shape = RoundedCornerShape(10.dp), color = c.primarySoft) {
                                    Text(
                                        text = "You are up to date on Verdant v${res.currentVersionName} (Build ${res.currentVersionCode}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.primaryText,
                                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                                    )
                                }
                            }
                            is UpdateCheckResult.UpdateAvailable -> {
                                Spacer(Modifier.height(10.dp))
                                Surface(shape = RoundedCornerShape(10.dp), color = c.tertiarySoft) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (res.requiresUpdate) {
                                                "Required Update Available: v${res.latestVersionName} (Build ${res.latestVersionCode})"
                                            } else {
                                                "New Version Available: v${res.latestVersionName} (Build ${res.latestVersionCode})"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.tertiaryText,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val metaLine = listOfNotNull(
                                            res.releaseDate.takeIf { it.isNotBlank() }?.let { "Released $it" },
                                            res.fileSizeLabel.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (metaLine.isNotBlank()) {
                                            Text(metaLine, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                        }
                                        Text(res.releaseNotes, style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                        if (res.sha256Checksum.length == 64) {
                                            Text(
                                                text = "SHA-256: ${res.sha256Checksum.take(16)}…${res.sha256Checksum.takeLast(8)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                                color = c.onSurfaceMuted
                                            )
                                        }
                                        if (res.officialStoreUrl.isNotBlank()) {
                                            OutlinedButton(onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(res.officialStoreUrl))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            }) {
                                                Text("Open Official HTTPS Release Link")
                                            }
                                        }
                                    }
                                }
                            }
                            is UpdateCheckResult.Unavailable -> {
                                Spacer(Modifier.height(10.dp))
                                Surface(shape = RoundedCornerShape(10.dp), color = c.surfaceCanvas) {
                                    Text(
                                        text = res.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted,
                                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                                    )
                                }
                            }
                            null -> Unit
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PolicyBullet(title: String, body: String) {
    val c = VerdantTheme.colors
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text("• $title", style = MaterialTheme.typography.labelLarge, color = c.onSurface, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
    }
}

@Composable
private fun AboutDetailRow(label: String, value: String) {
    val c = VerdantTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono), color = c.onSurface)
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DataManagementScreen(
    profile: UserProfile?,
    tasks: List<DailyTask>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    events: List<CalendarEvent>,
    studySessions: List<StudySession>,
    goals: List<Goal>,
    skills: List<Skill>,
    journalEntries: List<JournalEntry>,
    routines: List<Routine>,
    ecosystemViewModel: EcosystemViewModel,
    onSignedOutAfterDelete: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusBanner by remember { mutableStateOf<String?>(null) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val scoresAllTime = remember(profile, tasks, habits, habitLogs, routines, studySessions, goals, skills) {
        GrowthMetricsEngine.compute(
            ReportTimeframe.ALL, profile, tasks, habits, habitLogs, routines, studySessions, goals, skills
        )
    }

    // SAF CreateDocument for CSV
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = ReportExportEngine.buildStudyCsv(studySessions)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess { statusBanner = "Study sessions CSV exported successfully!" }
                    .onFailure { statusBanner = "CSV export failed: ${it.localizedMessage}" }
            }
        }
    }

    // SAF CreateDocument for PDF
    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportExportEngine.writePdfReport(out, profile, ReportTimeframe.ALL, scoresAllTime)
                        }
                    }
                }.onSuccess { statusBanner = "Personal Growth PDF report exported!" }
                    .onFailure { statusBanner = "PDF export failed: ${it.localizedMessage}" }
            }
        }
    }

    // SAF CreateDocument for Full JSON Backup
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val allNotes = ecosystemViewModel.fetchAllNotesForBackup()
                    val json = ReportExportEngine.buildFullBackupJson(
                        profile, tasks, habits, events, studySessions,
                        goals, skills, journalEntries, allNotes, routines
                    )
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess { statusBanner = "Full Verdant JSON backup saved!" }
                    .onFailure { statusBanner = "JSON backup failed: ${it.localizedMessage}" }
            }
        }
    }

    // SAF OpenDocument for JSON Restore
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                    }
                }.getOrDefault("")
                ReportExportEngine.parseBackupJson(raw)
                    .onSuccess { bundle ->
                        ecosystemViewModel.restoreBackup(bundle) { restoredCount ->
                            statusBanner = "Imported $restoredCount records safely into your cloud account!"
                        }
                    }
                    .onFailure { err ->
                        statusBanner = err.localizedMessage ?: "Invalid Verdant JSON backup file."
                    }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("data_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                    }
                    Column {
                        Text(s.dataBackup, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                        Text("Own your growth data — export, backup, restore, or erase", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                    }
                }
            }

            if (statusBanner != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.primarySoft,
                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.primaryText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Export Reports Card
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Export Reports & Backup", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Text(
                        text = "Exports use Android's built-in document picker with zero extra storage permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportCsvLauncher.launch("verdant_study_sessions_${DateUtils.todayDateKey()}.csv") },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Study Sessions (CSV)", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { exportPdfLauncher.launch("verdant_growth_report_${DateUtils.todayDateKey()}.pdf") },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.secondary, contentColor = androidx.compose.ui.graphics.Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Growth Report (PDF)", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { exportJsonLauncher.launch("verdant_full_backup_${DateUtils.todayDateKey()}.json") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_json_button")
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download Full Backup (JSON)")
                        }
                    }
                }
            }

            // Import / Restore Card
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Restore from JSON Backup", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Text(
                        text = "Safely merge a previously exported Verdant JSON backup file into your cloud account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain")) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.primarySoft, contentColor = c.primaryText),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("import_json_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Verdant JSON Backup", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Danger Zone: Clear Personal Data & Delete Account
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Privacy & Data Deletion", style = MaterialTheme.typography.titleMedium, color = c.error)
                    Text(
                        text = "Your journal, notes, goals, skills, tasks, habits, and sessions are stored privately under your account. You can clear all activity records or erase your entire cloud profile at any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showClearDataDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, c.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("clear_personal_data_button")
                    ) {
                        Text("Clear Personal Records")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showDeleteAccountDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = androidx.compose.ui.graphics.Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_data_button")
                    ) {
                        Text("Delete All Cloud Data & Sign Out")
                    }
                }
            }
        }
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            containerColor = c.surfaceElevated,
            title = { Text("Clear Personal Records?") },
            text = {
                Text("This permanently deletes all tasks, habits, events, study sessions, goals, skills, journal entries, notes, and routines from Firestore cloud storage. Your sign-in profile stays intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDataDialog = false
                        ecosystemViewModel.deletePersonalData(includeProfileAndLeaderboard = false) {
                            statusBanner = "All personal records cleared from cloud storage."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = androidx.compose.ui.graphics.Color.White)
                ) { Text("Clear Records") }
            },
            dismissButton = { TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = c.surfaceElevated,
            title = { Text("Delete Account Cloud Data?") },
            text = {
                Text("This permanently removes all your Verdant subcollections, your user profile, and your public leaderboard entry from Firestore, then signs you out on this device. Export a JSON backup first if you wish to keep a copy.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        ecosystemViewModel.deletePersonalData(includeProfileAndLeaderboard = true) {
                            onSignedOutAfterDelete()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = androidx.compose.ui.graphics.Color.White)
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") } }
        )
    }
}

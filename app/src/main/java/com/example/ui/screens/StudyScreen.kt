package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.NotificationHelper
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.StudyTimerState
import com.example.ui.viewmodel.VerdantViewModel
import java.util.Locale

private val DEFAULT_SUBJECTS = listOf(
    "History",
    "Geography",
    "Political Science",
    "English",
    "Coding",
    "Mathematics"
)

@Composable
fun StudyScreen(
    timerState: StudyTimerState,
    sessions: List<StudySession>,
    viewModel: VerdantViewModel
) {
    val c = VerdantTheme.colors
    val context = LocalContext.current
    val todayKey = remember { DateUtils.todayDateKey() }
    val todaySessions = remember(sessions, todayKey) {
        sessions.filter { it.dateKey == todayKey }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    var manualMinutesStr by remember { mutableStateOf("30") }
    var customFocusStr by remember { mutableStateOf("25") }
    var customBreakStr by remember { mutableStateOf("5") }
    var showCustomDialog by remember { mutableStateOf(false) }

    val subjectColors = remember(c) {
        mapOf(
            "History" to c.secondary,
            "Geography" to c.primary,
            "Political Science" to c.tertiary,
            "English" to c.error,
            "Coding" to c.onSurface,
            "Mathematics" to c.primaryText
        )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + 3-Way Segmented Control (exact Stitch Study Focus)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Study Focus",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = c.surfaceElevated,
                        border = BorderStroke(1.dp, c.outlineSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                        ) {
                            StudyMode.entries.forEach { mode ->
                                val selected = timerState.mode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 38.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) c.secondary else Color.Transparent)
                                        .clickable { viewModel.selectStudyMode(mode) }
                                        .padding(vertical = 7.dp)
                                        .testTag("study_mode_${mode.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else c.onSurfaceMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Horizontal Scrollable Subject Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DEFAULT_SUBJECTS.forEach { subj ->
                        val selected = timerState.subject == subj
                        val dotColor = subjectColors[subj] ?: c.secondary
                        Surface(
                            onClick = { viewModel.selectStudySubject(subj) },
                            shape = CircleShape,
                            color = if (selected) c.secondarySoft else c.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) c.secondary.copy(alpha = 0.4f) else c.outlineSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = subj,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) c.secondaryText else c.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Centerpiece Timer or Manual Log Card
            item {
                if (timerState.mode == StudyMode.MANUAL) {
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Text("Log Completed Study Session", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Every 30 minutes awards +25 Sunlight XP & +3 Water Drops.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("15", "25", "30", "45", "60").forEach { preset ->
                                FilterChip(
                                    selected = manualMinutesStr == preset,
                                    onClick = { manualMinutesStr = preset },
                                    label = { Text("${preset}m") }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = manualMinutesStr,
                            onValueChange = { manualMinutesStr = it.filter(Char::isDigit).take(3) },
                            label = { Text("Duration (minutes)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_study_minutes_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = timerState.sessionNotes,
                            onValueChange = { viewModel.updateSessionNotes(it) },
                            label = { Text("Session notes (optional)") },
                            placeholder = { Text("What did you cover or solve?") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("study_session_notes_input")
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val mins = (manualMinutesStr.toLongOrNull() ?: 30L).coerceIn(1L, 720L)
                                NotificationHelper.lightHaptic(context)
                                viewModel.logStudySession(timerState.subject, StudyMode.MANUAL, mins, 0L, timerState.sessionNotes)
                                viewModel.updateSessionNotes("")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_manual_study_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save ${timerState.subject} Session")
                        }
                    }
                } else {
                    // Pomodoro or Stopwatch Centerpiece Card
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (timerState.mode == StudyMode.POMODORO || timerState.mode == StudyMode.CUSTOM) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (timerState.mode == StudyMode.POMODORO) {
                                        PresetChip(
                                            label = "25 / 5",
                                            selected = timerState.pomodoroFocusMinutes == 25 && timerState.pomodoroBreakMinutes == 5,
                                            onClick = { viewModel.setPomodoroPreset(25, 5) }
                                        )
                                        PresetChip(
                                            label = "50 / 10",
                                            selected = timerState.pomodoroFocusMinutes == 50 && timerState.pomodoroBreakMinutes == 10,
                                            onClick = { viewModel.setPomodoroPreset(50, 10) }
                                        )
                                        PresetChip(
                                            label = "Custom",
                                            selected = !(timerState.pomodoroFocusMinutes == 25 && timerState.pomodoroBreakMinutes == 5) &&
                                                !(timerState.pomodoroFocusMinutes == 50 && timerState.pomodoroBreakMinutes == 10),
                                            onClick = { showCustomDialog = true }
                                        )
                                    } else {
                                        listOf(15, 30, 45, 90).forEach { minsPreset ->
                                            PresetChip(
                                                label = "${minsPreset}m",
                                                selected = timerState.pomodoroFocusMinutes == minsPreset,
                                                onClick = { viewModel.setPomodoroPreset(minsPreset, 0) }
                                            )
                                        }
                                        PresetChip(
                                            label = "Edit",
                                            selected = false,
                                            onClick = { showCustomDialog = true }
                                        )
                                    }
                                }
                            }

                            val isCountdown = timerState.mode == StudyMode.POMODORO || timerState.mode == StudyMode.CUSTOM
                            val displaySeconds = if (isCountdown) {
                                timerState.remainingSeconds
                            } else {
                                timerState.stopwatchElapsedSeconds
                            }
                            val mins = displaySeconds / 60L
                            val secs = displaySeconds % 60L
                            val formattedTime = String.format(Locale.US, "%02d:%02d", mins, secs)

                            val progress = if (isCountdown) {
                                val total = (if (timerState.isBreakPhase) timerState.pomodoroBreakMinutes else timerState.pomodoroFocusMinutes) * 60f
                                (timerState.remainingSeconds.toFloat() / total.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            } else {
                                ((timerState.stopwatchElapsedSeconds % 3600L) / 3600f).coerceIn(0.02f, 1f)
                            }

                            // Circular Sky-Blue Progress Ring (exact Stitch centerpiece)
                            Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 11.dp.toPx()
                                    val inset = strokePx / 2f
                                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                    drawArc(
                                        color = c.secondarySoft,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = if (timerState.isBreakPhase) c.primary else c.secondary,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = formattedTime,
                                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = RedHatMono),
                                        color = c.onSurface
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val phaseLabel = when {
                                        timerState.mode == StudyMode.STOPWATCH -> "Stopwatch • ${timerState.subject}"
                                        timerState.mode == StudyMode.CUSTOM -> "Custom Focus • ${timerState.pomodoroFocusMinutes}m"
                                        timerState.isBreakPhase -> "Rest Break • ${timerState.pomodoroBreakMinutes}m"
                                        else -> "Focus Session • ${timerState.sessionIndex} of 4"
                                    }
                                    Text(
                                        text = phaseLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            }

                            // Amber XP reward badge
                            val expectedXp = if (timerState.mode == StudyMode.POMODORO) {
                                ((timerState.pomodoroFocusMinutes * 25) / 30).coerceAtLeast(5)
                            } else 25
                            Surface(
                                shape = CircleShape,
                                color = c.tertiarySoft,
                                border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Filled.WbSunny, contentDescription = null, tint = c.tertiaryText, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "+$expectedXp XP on completion",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.tertiaryText
                                    )
                                }
                            }

                            // Timer Controls (Reset / Emerald Play-Pause / Skip or Save)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        NotificationHelper.lightHaptic(context)
                                        viewModel.resetTimer()
                                    },
                                    shape = CircleShape,
                                    color = c.surfaceCanvas,
                                    border = BorderStroke(1.dp, c.outlineSubtle),
                                    modifier = Modifier.size(50.dp).testTag("timer_reset_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset timer", tint = c.onSurface)
                                    }
                                }

                                Surface(
                                    onClick = {
                                        NotificationHelper.lightHaptic(context)
                                        viewModel.toggleTimer()
                                    },
                                    shape = CircleShape,
                                    color = c.primary,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(66.dp).testTag("timer_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (timerState.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (timerState.isRunning) "Pause timer" else "Start timer",
                                            tint = c.onPrimary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        NotificationHelper.lightHaptic(context)
                                        viewModel.skipOrFinishSession()
                                    },
                                    shape = CircleShape,
                                    color = c.surfaceCanvas,
                                    border = BorderStroke(1.dp, c.outlineSubtle),
                                    modifier = Modifier.size(50.dp).testTag("timer_finish_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (timerState.mode == StudyMode.STOPWATCH) Icons.Filled.Check else Icons.Filled.SkipNext,
                                            contentDescription = if (timerState.mode == StudyMode.STOPWATCH) "Save stopwatch session" else "Complete phase",
                                            tint = c.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Today's Study Log Card (exact Stitch card)
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Study Log", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text(
                            text = "${todaySessions.size} ${if (todaySessions.size == 1) "session" else "sessions"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.onSurfaceMuted
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (todaySessions.isEmpty()) {
                        Text(
                            text = "Complete a focus block or log a session to grow your study insights and garden XP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    } else {
                        todaySessions.forEachIndexed { idx, s ->
                            if (idx > 0) HorizontalDivider(color = c.outlineSubtle, modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(subjectColors[s.subject] ?: c.secondary)
                                    )
                                    Column {
                                        Text(
                                            text = "${s.subject} • ${s.durationMinutes}m",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.onSurface
                                        )
                                        Text(
                                            text = s.timeRangeLabel.ifBlank { s.mode },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.onSurfaceMuted
                                        )
                                    }
                                }
                                Surface(shape = CircleShape, color = c.tertiarySoft) {
                                    Text(
                                        text = "+${s.xpEarned} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.tertiaryText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            containerColor = c.surfaceElevated,
            title = { Text("Custom Pomodoro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customFocusStr,
                        onValueChange = { customFocusStr = it.filter(Char::isDigit).take(3) },
                        label = { Text("Focus minutes (5–180)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customBreakStr,
                        onValueChange = { customBreakStr = it.filter(Char::isDigit).take(2) },
                        label = { Text("Break minutes (1–60)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setPomodoroPreset(
                            focusMinutes = customFocusStr.toIntOrNull() ?: 25,
                            breakMinutes = customBreakStr.toIntOrNull() ?: 5
                        )
                        showCustomDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = VerdantTheme.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) c.secondarySoft else c.surfaceCanvas,
        border = BorderStroke(1.dp, if (selected) c.secondary.copy(alpha = 0.4f) else c.outlineSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) c.secondaryText else c.onSurfaceMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

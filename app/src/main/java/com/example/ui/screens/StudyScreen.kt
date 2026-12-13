package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.NotificationHelper
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.components.VerdantOutlinedButton
import com.example.ui.components.VerdantPrimaryButton
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.StudyTimerState
import com.example.ui.viewmodel.StudyViewModel
import com.example.ui.viewmodel.VerdantViewModel
import java.util.Locale

private enum class StudyWorkspaceTab(val label: String, val tag: String) {
    FOCUS("Focus", "study_tab_focus"),
    SUBJECTS("My Subjects", "study_tab_subjects"),
    GOALS_ALERTS("Goals & Alerts", "study_tab_goals"),
    ANALYTICS("Analytics", "study_tab_analytics")
}

private enum class StudyAnalyticsRange(val label: String, val days: Int?) {
    TODAY("Today", 1),
    D7("7D", 7),
    D30("30D", 30),
    D90("90D", 90),
    Y1("365D", 365),
    ALL("Lifetime", null),
    CUSTOM("Custom", -1)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyScreen(
    timerState: StudyTimerState,
    sessions: List<StudySession>,
    viewModel: VerdantViewModel,
    subjects: List<StudySubject> = emptyList(),
    topics: List<StudyTopic> = emptyList(),
    studyGoals: List<StudyGoal> = emptyList(),
    studyReminders: List<StudyReminder> = emptyList(),
    studyViewModel: StudyViewModel? = null
) {
    val c = VerdantTheme.colors
    val context = LocalContext.current
    val todayKey = remember { DateUtils.todayDateKey() }

    var activeTab by remember { mutableStateOf(StudyWorkspaceTab.FOCUS) }
    var onboardingSkipped by remember { mutableStateOf(false) }

    val activeSubjects = remember(subjects) {
        subjects.filter { !it.isArchived }
            .sortedWith(compareByDescending<StudySubject> { it.pinned }.thenBy { it.sortOrder }.thenBy { it.title })
    }
    val archivedSubjects = remember(subjects) { subjects.filter { it.isArchived } }
    var showArchivedSubjects by remember { mutableStateOf(false) }
    var selectedSubjectForDetail by remember { mutableStateOf<StudySubject?>(null) }

    // Ensure selected timer subject stays valid if user creates their first subject
    LaunchedEffect(activeSubjects) {
        if (timerState.subject.isBlank() && activeSubjects.isNotEmpty()) {
            val first = activeSubjects.first()
            viewModel.selectStudySubject(first.title, first.id)
        }
    }

    val activeTimerSubject = remember(activeSubjects, timerState.subjectId, timerState.subject) {
        activeSubjects.firstOrNull { it.id == timerState.subjectId }
            ?: activeSubjects.firstOrNull { it.title == timerState.subject }
    }
    val topicsForSelectedSubject = remember(topics, activeTimerSubject) {
        if (activeTimerSubject == null) emptyList()
        else topics.filter { it.subjectId == activeTimerSubject.id }
    }

    val todaySessions = remember(sessions, todayKey) {
        sessions.filter { it.dateKey == todayKey }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    // Dialog states
    var showSubjectEditor by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<StudySubject?>(null) }
    var subjectToDelete by remember { mutableStateOf<StudySubject?>(null) }

    var showTopicEditor by remember { mutableStateOf(false) }
    var topicEditorParent by remember { mutableStateOf<StudyTopic?>(null) }
    var editingTopic by remember { mutableStateOf<StudyTopic?>(null) }
    var topicTargetSubject by remember { mutableStateOf<StudySubject?>(null) }

    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<StudyGoal?>(null) }
    var showReminderEditor by remember { mutableStateOf(false) }

    var manualMinutesStr by remember { mutableStateOf("30") }
    var customFocusStr by remember { mutableStateOf("25") }
    var customBreakStr by remember { mutableStateOf("5") }
    var showCustomDialog by remember { mutableStateOf(false) }

    var analyticsRange by remember { mutableStateOf(StudyAnalyticsRange.D7) }
    var customStartDate by remember { mutableStateOf(DateUtils.dateKeyOffset(-14)) }
    var customEndDate by remember { mutableStateOf(todayKey) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Sub-workspace switcher
            item(key = "study_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Study Workspace",
                                style = MaterialTheme.typography.headlineLarge,
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (activeSubjects.isEmpty()) "Personalized learning workspace" else "${activeSubjects.size} active subjects • ${todaySessions.sumOf { it.durationMinutes }}m today",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        if (studyViewModel != null) {
                            FilledTonalButton(
                                onClick = { editingSubject = null; showSubjectEditor = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = c.primarySoft,
                                    contentColor = c.primaryText
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("study_quick_add_subject")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Subject", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StudyWorkspaceTab.entries) { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }

            // Optional First-Time Onboarding / Empty State (when user has zero subjects)
            if (subjects.isEmpty() && !onboardingSkipped && activeTab == StudyWorkspaceTab.FOCUS) {
                item(key = "study_onboarding") {
                    VerdantCard(
                        containerColor = c.surfaceTint,
                        borderColor = c.primary.copy(alpha = 0.35f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(shape = CircleShape, color = c.primarySoft, modifier = Modifier.size(44.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = c.primaryText, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Personalize Your Study Workspace",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Create your own subjects, chapters, goals, and reminders. Nothing is forced on you.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VerdantPrimaryButton(
                                    text = "Add First Subject",
                                    leadingIcon = Icons.Filled.Add,
                                    onClick = { editingSubject = null; showSubjectEditor = true },
                                    modifier = Modifier.weight(1.4f).testTag("onboarding_add_first_subject")
                                )
                                VerdantOutlinedButton(
                                    text = "Skip",
                                    onClick = { onboardingSkipped = true },
                                    modifier = Modifier.weight(0.8f).testTag("onboarding_skip_study")
                                )
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                StudyWorkspaceTab.FOCUS -> {
                    // Study Mode Selector
                    item(key = "study_mode_bar") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = c.surfaceElevated,
                            border = BorderStroke(1.dp, c.outlineSubtle)
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudyMode.entries.forEach { mode ->
                                    val selected = timerState.mode == mode
                                    Surface(
                                        onClick = { viewModel.selectStudyMode(mode) },
                                        shape = CircleShape,
                                        color = if (selected) c.secondary else Color.Transparent,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 38.dp)
                                            .testTag("study_mode_${mode.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) Color.White else c.onSurfaceMuted,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // User's Own Subject Chips (NO hardcoded universal subjects)
                    item(key = "study_subject_picker") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (activeSubjects.isEmpty()) {
                                    Surface(
                                        onClick = { viewModel.selectStudySubject("General Study", "") },
                                        shape = CircleShape,
                                        color = c.secondarySoft,
                                        border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "General Study",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = c.secondaryText,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                } else {
                                    activeSubjects.forEach { subj ->
                                        val selected = timerState.subjectId == subj.id ||
                                            (timerState.subjectId.isBlank() && timerState.subject == subj.title)
                                        val dotColor = Color(subj.colorHex)
                                        Surface(
                                            onClick = { viewModel.selectStudySubject(subj.title, subj.id) },
                                            shape = CircleShape,
                                            color = if (selected) dotColor.copy(alpha = 0.14f) else c.surfaceElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) dotColor else c.outlineSubtle
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                                Text(
                                                    text = subj.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) c.onSurface else c.onSurfaceMuted,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Optional Topic Picker for selected subject
                            if (topicsForSelectedSubject.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    topicsForSelectedSubject.filter { !it.isCompleted }.take(12).forEach { topic ->
                                        val isSel = timerState.topicId == topic.id
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                if (isSel) viewModel.selectStudyTopic("", "")
                                                else viewModel.selectStudyTopic(topic.id, topic.title)
                                            },
                                            label = { Text(topic.title, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Timer / Manual Log Card
                    item(key = "study_timer_card") {
                        val activeSubjectLabel = timerState.subject.ifBlank { "General Study" }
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
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("15", "25", "30", "45", "60").forEach { preset ->
                                        FilterChip(
                                            selected = manualMinutesStr == preset,
                                            onClick = { manualMinutesStr = preset },
                                            label = { Text("${preset}m", maxLines = 1, softWrap = false) }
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
                                    placeholder = { Text("What did you study or practice?") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("study_session_notes_input")
                                )
                                Spacer(Modifier.height(14.dp))
                                VerdantPrimaryButton(
                                    text = "Save $activeSubjectLabel Session",
                                    leadingIcon = Icons.Filled.Check,
                                    onClick = {
                                        val mins = (manualMinutesStr.toLongOrNull() ?: 30L).coerceIn(1L, 720L)
                                        NotificationHelper.lightHaptic(context)
                                        viewModel.logStudySession(
                                            subject = activeSubjectLabel,
                                            mode = StudyMode.MANUAL,
                                            durationMinutes = mins,
                                            breakMinutes = 0L,
                                            notes = timerState.sessionNotes,
                                            subjectId = timerState.subjectId,
                                            topicId = timerState.topicId,
                                            topicTitle = timerState.topicTitle
                                        )
                                        viewModel.updateSessionNotes("")
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("save_manual_study_button")
                                )
                            }
                        } else {
                            VerdantCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (timerState.mode == StudyMode.POMODORO || timerState.mode == StudyMode.CUSTOM) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    val displaySeconds = if (isCountdown) timerState.remainingSeconds else timerState.stopwatchElapsedSeconds
                                    val mins = displaySeconds / 60L
                                    val secs = displaySeconds % 60L
                                    val formattedTime = String.format(Locale.US, "%02d:%02d", mins, secs)
                                    val progress = if (isCountdown) {
                                        val total = (if (timerState.isBreakPhase) timerState.pomodoroBreakMinutes else timerState.pomodoroFocusMinutes) * 60f
                                        (timerState.remainingSeconds.toFloat() / total.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    } else {
                                        ((timerState.stopwatchElapsedSeconds % 3600L) / 3600f).coerceIn(0.02f, 1f)
                                    }

                                    Box(modifier = Modifier.size(204.dp), contentAlignment = Alignment.Center) {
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
                                                timerState.mode == StudyMode.STOPWATCH -> "Stopwatch • $activeSubjectLabel"
                                                timerState.mode == StudyMode.CUSTOM -> "Custom Focus • $activeSubjectLabel"
                                                timerState.isBreakPhase -> "Rest Break • ${timerState.pomodoroBreakMinutes}m"
                                                else -> "$activeSubjectLabel • ${timerState.sessionIndex}/4"
                                            }
                                            Text(
                                                text = phaseLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.onSurfaceMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (timerState.topicTitle.isNotBlank()) {
                                                Text(
                                                    text = timerState.topicTitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    // Session notes quick input
                                    OutlinedTextField(
                                        value = timerState.sessionNotes,
                                        onValueChange = { viewModel.updateSessionNotes(it) },
                                        placeholder = { Text("Session notes (optional)…") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = {
                                                NotificationHelper.lightHaptic(context)
                                                viewModel.cancelTimerSession()
                                            },
                                            shape = CircleShape,
                                            color = c.surfaceCanvas,
                                            border = BorderStroke(1.dp, c.outlineSubtle),
                                            modifier = Modifier.size(50.dp).testTag("timer_reset_button")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Close, contentDescription = "Cancel or reset", tint = c.onSurface)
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
                                                    contentDescription = "Complete phase",
                                                    tint = c.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Today's Study Log
                    item(key = "study_today_log") {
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
                                    text = "No sessions logged today yet. Start a focus timer or log a completed session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurfaceMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    todaySessions.forEach { sess ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = c.surfaceCanvas,
                                            border = BorderStroke(1.dp, c.outlineSubtle)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = buildString {
                                                            append(sess.subject)
                                                            if (sess.topicTitle.isNotBlank()) append(" • ${sess.topicTitle}")
                                                        },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = c.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${sess.durationMinutes}m • ${StudyMode.fromRaw(sess.mode).label}" +
                                                            if (sess.status != "COMPLETED") " (${sess.status.lowercase()})" else "",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = c.onSurfaceMuted
                                                    )
                                                }
                                                Text(
                                                    text = if (sess.xpEarned > 0L) "+${sess.xpEarned} XP" else "0 XP",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                                                    color = if (sess.xpEarned > 0L) c.primaryText else c.onSurfaceMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StudyWorkspaceTab.SUBJECTS -> {
                    val detailSubject = selectedSubjectForDetail?.let { sel ->
                        subjects.firstOrNull { it.id == sel.id }
                    }
                    if (detailSubject != null) {
                        val subjectTopics = topics.filter { it.subjectId == detailSubject.id }
                        item(key = "subject_detail_header") {
                            VerdantCard(
                                containerColor = Color(detailSubject.colorHex).copy(alpha = 0.08f),
                                borderColor = Color(detailSubject.colorHex).copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        IconButton(onClick = { selectedSubjectForDetail = null }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to subjects")
                                        }
                                        Column {
                                            Text(detailSubject.title, style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                                            if (detailSubject.learningGoal.isNotBlank()) {
                                                Text(detailSubject.learningGoal, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                                            }
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.selectStudySubject(detailSubject.title, detailSubject.id)
                                            activeTab = StudyWorkspaceTab.FOCUS
                                        },
                                        shape = CircleShape
                                    ) {
                                        Text("Study", maxLines = 1, softWrap = false)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                VerdantPrimaryButton(
                                    text = "Add Chapter / Topic / Note",
                                    leadingIcon = Icons.Filled.Add,
                                    onClick = {
                                        topicTargetSubject = detailSubject
                                        topicEditorParent = null
                                        editingTopic = null
                                        showTopicEditor = true
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("add_topic_button")
                                )
                            }
                        }

                        if (subjectTopics.isEmpty()) {
                            item(key = "subject_topics_empty") {
                                VerdantCard {
                                    Text(
                                        text = "No chapters, topics, or notes yet. Organize \"${detailSubject.title}\" however you prefer.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            }
                        } else {
                            val topLevel = subjectTopics.filter { it.parentTopicId.isNullOrBlank() }
                            items(topLevel, key = { it.id }) { topic ->
                                val children = subjectTopics.filter { it.parentTopicId == topic.id }
                                StudyTopicTreeCard(
                                    topic = topic,
                                    children = children,
                                    onToggle = { studyViewModel?.toggleTopic(it) },
                                    onAddChild = {
                                        topicTargetSubject = detailSubject
                                        topicEditorParent = topic
                                        editingTopic = null
                                        showTopicEditor = true
                                    },
                                    onDelete = { studyViewModel?.deleteTopic(it.id) },
                                    onStudyTopic = {
                                        viewModel.selectStudySubject(detailSubject.title, detailSubject.id)
                                        viewModel.selectStudyTopic(it.id, it.title)
                                        activeTab = StudyWorkspaceTab.FOCUS
                                    }
                                )
                            }
                        }
                    } else {
                        if (activeSubjects.isEmpty()) {
                            item(key = "subjects_empty") {
                                VerdantCard {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = c.primary, modifier = Modifier.size(40.dp))
                                        Text("No subjects yet", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                        Text(
                                            text = "Add the subjects, courses, or skills you are actually studying.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.onSurfaceMuted
                                        )
                                        VerdantPrimaryButton(
                                            text = "Add Your First Subject",
                                            leadingIcon = Icons.Filled.Add,
                                            onClick = { editingSubject = null; showSubjectEditor = true },
                                            modifier = Modifier.testTag("empty_add_first_subject")
                                        )
                                    }
                                }
                            }
                        } else {
                            items(activeSubjects.indices.toList(), key = { activeSubjects[it].id }) { idx ->
                                val subj = activeSubjects[idx]
                                val subjTopics = topics.filter { it.subjectId == subj.id }
                                val subjMinutes = sessions.filter {
                                    (it.subjectId == subj.id || it.subject == subj.title) && it.status == "COMPLETED"
                                }.sumOf { it.durationMinutes }
                                StudySubjectCard(
                                    subject = subj,
                                    topicCount = subjTopics.size,
                                    completedTopicCount = subjTopics.count { it.isCompleted },
                                    totalMinutes = subjMinutes,
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < activeSubjects.lastIndex,
                                    onOpen = { selectedSubjectForDetail = subj },
                                    onStartFocus = {
                                        viewModel.selectStudySubject(subj.title, subj.id)
                                        activeTab = StudyWorkspaceTab.FOCUS
                                    },
                                    onPin = { studyViewModel?.toggleSubjectPin(subj) },
                                    onMoveUp = { if (idx > 0) studyViewModel?.moveSubject(subj, activeSubjects[idx - 1]) },
                                    onMoveDown = { if (idx < activeSubjects.lastIndex) studyViewModel?.moveSubject(subj, activeSubjects[idx + 1]) },
                                    onEdit = { editingSubject = subj; showSubjectEditor = true },
                                    onArchive = { studyViewModel?.toggleSubjectArchive(subj) },
                                    onDelete = { subjectToDelete = subj }
                                )
                            }
                        }

                        if (archivedSubjects.isNotEmpty()) {
                            item(key = "archived_subjects_toggle") {
                                VerdantCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { showArchivedSubjects = !showArchivedSubjects },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Archived Subjects (${archivedSubjects.size})", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceMuted)
                                        Icon(if (showArchivedSubjects) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                                    }
                                    if (showArchivedSubjects) {
                                        Spacer(Modifier.height(10.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            archivedSubjects.forEach { subj ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(subj.title, style = MaterialTheme.typography.bodyMedium, color = c.onSurface, modifier = Modifier.weight(1f))
                                                    TextButton(onClick = { studyViewModel?.toggleSubjectArchive(subj) }) {
                                                        Text("Restore")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StudyWorkspaceTab.GOALS_ALERTS -> {
                    item(key = "study_goals_card") {
                        VerdantCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Learning Goals", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                TextButton(onClick = { editingGoal = null; showGoalEditor = true }) {
                                    Text("+ New Goal")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (studyGoals.isEmpty()) {
                                Text(
                                    text = "Create daily, weekly, exam, or topic goals using Minutes, Hours, Sessions, Topics, Chapters, or Custom targets.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurfaceMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    studyGoals.forEach { goal ->
                                        val unitLabel = if (goal.unit == StudyGoalUnit.CUSTOM.name && goal.customUnitLabel.isNotBlank()) {
                                            goal.customUnitLabel
                                        } else {
                                            StudyGoalUnit.fromRaw(goal.unit).label.lowercase()
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = c.surfaceCanvas,
                                            border = BorderStroke(1.dp, if (goal.isCompleted) c.primary.copy(alpha = 0.4f) else c.outlineSubtle)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(goal.title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                                        Text(
                                                            "${StudyGoalType.fromRaw(goal.goalType).label} • ${goal.currentProgress}/${goal.target} $unitLabel",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = c.onSurfaceMuted
                                                        )
                                                    }
                                                    if (!goal.isCompleted) {
                                                        FilledTonalButton(
                                                            onClick = {
                                                                studyViewModel?.saveStudyGoal(
                                                                    existingId = goal.id,
                                                                    subjectId = goal.subjectId,
                                                                    title = goal.title,
                                                                    goalType = StudyGoalType.fromRaw(goal.goalType),
                                                                    target = goal.target,
                                                                    currentProgress = goal.currentProgress + 1L,
                                                                    unit = StudyGoalUnit.fromRaw(goal.unit),
                                                                    customUnitLabel = goal.customUnitLabel,
                                                                    startDate = goal.startDate,
                                                                    targetDate = goal.targetDate,
                                                                    rewarded = goal.rewarded
                                                                )
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                                                        ) {
                                                            Text("+1", maxLines = 1, softWrap = false)
                                                        }
                                                    } else {
                                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = c.primary)
                                                    }
                                                }
                                                LinearProgressIndicator(
                                                    progress = { goal.progressFraction },
                                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                                    color = c.primary,
                                                    trackColor = c.surfaceElevated
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "study_reminders_card") {
                        val hasNotif = NotificationHelper.hasNotificationPermission(context)
                        VerdantCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Study Reminders", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                TextButton(onClick = { showReminderEditor = true }) {
                                    Text("+ Add Reminder")
                                }
                            }
                            if (!hasNotif) {
                                Text(
                                    text = "Notifications are currently disabled on this device. Enable them in Settings to receive reminder alerts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tertiaryText
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            if (studyReminders.isEmpty()) {
                                Text(
                                    text = "Schedule optional study session, revision, or exam reminders.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurfaceMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    studyReminders.forEach { rem ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rem.title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                                Text(
                                                    "${StudyReminderType.fromRaw(rem.reminderType).label} • ${rem.scheduleTime}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.onSurfaceMuted
                                                )
                                            }
                                            Switch(
                                                checked = rem.enabled,
                                                onCheckedChange = { studyViewModel?.toggleStudyReminder(rem) }
                                            )
                                            IconButton(onClick = { studyViewModel?.deleteStudyReminder(rem.id) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete reminder", tint = c.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StudyWorkspaceTab.ANALYTICS -> {
                    item(key = "study_analytics_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StudyAnalyticsRange.entries) { range ->
                                    FilterChip(
                                        selected = analyticsRange == range,
                                        onClick = { analyticsRange = range },
                                        label = { Text(range.label, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                            if (analyticsRange == StudyAnalyticsRange.CUSTOM) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customStartDate,
                                        onValueChange = { if (it.length <= 10) customStartDate = it },
                                        label = { Text("Start (YYYY-MM-DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customEndDate,
                                        onValueChange = { if (it.length <= 10) customEndDate = it },
                                        label = { Text("End (YYYY-MM-DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "study_analytics_body") {
                        val startKey = when (analyticsRange) {
                            StudyAnalyticsRange.ALL -> null
                            StudyAnalyticsRange.CUSTOM -> customStartDate.takeIf { it.length == 10 }
                            else -> DateUtils.dateKeyOffset(-((analyticsRange.days ?: 7) - 1))
                        }
                        val endKey = if (analyticsRange == StudyAnalyticsRange.CUSTOM) {
                            customEndDate.takeIf { it.length == 10 } ?: todayKey
                        } else todayKey

                        val analytics = remember(subjects, topics, sessions, studyGoals, startKey, endKey, todayKey) {
                            StudyAnalyticsEngine.compute(subjects, topics, sessions, studyGoals, startKey, endKey, todayKey)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!analytics.hasSufficientData) {
                                VerdantCard {
                                    Text("Insufficient Study Data", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Record study sessions, topics, or learning goals in this period to view verified analytics. Verdant never fabricates study metrics.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VerdantCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                                        Text("Period Total", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                        Text(
                                            DateUtils.formatDurationHoursMinutes(analytics.totalMinutes.toInt()),
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RedHatMono),
                                            color = c.onSurface
                                        )
                                        Text("${analytics.completedSessionCount} sessions • ${analytics.consistencyPercent}% consistency", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                                    }
                                    VerdantCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                                        Text("Weekly / Monthly", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                        Text(
                                            DateUtils.formatDurationHoursMinutes(analytics.weeklyMinutes.toInt()),
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RedHatMono),
                                            color = c.secondaryText
                                        )
                                        Text("30d: ${DateUtils.formatDurationHoursMinutes(analytics.monthlyMinutes.toInt())}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                    }
                                }

                                if (analytics.subjectMinutes.isNotEmpty()) {
                                    VerdantCard {
                                        Text("Subject-Wise Breakdown", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                        Spacer(Modifier.height(10.dp))
                                        val topMins = analytics.subjectMinutes.maxOf { it.second }.coerceAtLeast(1L)
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            analytics.subjectMinutes.forEach { (name, mins) ->
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text(name, style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                                        Text("${mins}m", style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono), color = c.primaryText)
                                                    }
                                                    LinearProgressIndicator(
                                                        progress = { (mins.toFloat() / topMins.toFloat()).coerceIn(0.05f, 1f) },
                                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                                        color = c.primary,
                                                        trackColor = c.surfaceCanvas
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                VerdantCard {
                                    Text("Progress & Completion", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Topics completed: ${analytics.completedTopicsCount}/${analytics.totalTopicsCount}", style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                    Text("Chapters completed: ${analytics.completedChaptersCount}/${analytics.totalChaptersCount}", style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                    Text("Goals completed: ${analytics.completedGoalsCount}/${analytics.totalGoalsCount}", style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                    Text("Average session: ${analytics.averageSessionMinutes}m", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                                    analytics.trendDeltaPercent?.let { delta ->
                                        val sign = if (delta > 0) "+" else ""
                                        Text("Trend vs previous period: $sign$delta%", style = MaterialTheme.typography.labelMedium, color = if (delta >= 0) c.primaryText else c.error)
                                    }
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
            title = { Text("Custom Timer") },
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
                        label = { Text("Break minutes (0–60)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val f = (customFocusStr.toIntOrNull() ?: 25).coerceIn(5, 180)
                        val b = (customBreakStr.toIntOrNull() ?: 5).coerceIn(0, 60)
                        viewModel.setPomodoroPreset(f, b)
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

    if (showSubjectEditor && studyViewModel != null) {
        StudySubjectEditorDialog(
            existing = editingSubject,
            onDismiss = { showSubjectEditor = false },
            onSave = { title, desc, icon, colorHex, goal, targetDate ->
                val ed = editingSubject
                studyViewModel.saveSubject(
                    existingId = ed?.id,
                    title = title,
                    description = desc,
                    icon = icon,
                    colorHex = colorHex,
                    learningGoal = goal,
                    targetDate = targetDate,
                    sortOrder = ed?.sortOrder ?: subjects.size.toLong(),
                    pinned = ed?.pinned ?: false,
                    archived = ed?.isArchived ?: false
                ) { newId ->
                    viewModel.selectStudySubject(title, newId)
                }
                showSubjectEditor = false
            }
        )
    }

    if (subjectToDelete != null && studyViewModel != null) {
        val subj = subjectToDelete!!
        val topicCount = topics.count { it.subjectId == subj.id }
        val goalCount = studyGoals.count { it.subjectId == subj.id }
        AlertDialog(
            onDismissRequest = { subjectToDelete = null },
            containerColor = c.surfaceElevated,
            title = { Text("Delete \"${subj.title}\"?") },
            text = {
                Text(
                    "Deleting this subject will also remove $topicCount associated topic(s), $goalCount goal(s), and its reminders. Your historical study session logs will remain intact for analytics."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        studyViewModel.deleteSubject(subj.id, deleteTopicsAndGoals = true)
                        subjectToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = c.onError)
                ) { Text("Delete Subject") }
            },
            dismissButton = {
                TextButton(onClick = { subjectToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showTopicEditor && topicTargetSubject != null && studyViewModel != null) {
        val subj = topicTargetSubject!!
        StudyTopicEditorDialog(
            subjectTitle = subj.title,
            parentTopic = topicEditorParent,
            existing = editingTopic,
            onDismiss = { showTopicEditor = false },
            onSave = { kind, title, desc, url ->
                studyViewModel.saveTopic(
                    existingId = editingTopic?.id,
                    subjectId = subj.id,
                    parentTopicId = topicEditorParent?.id ?: editingTopic?.parentTopicId,
                    kind = kind,
                    title = title,
                    description = desc,
                    resourceUrl = url,
                    sortOrder = editingTopic?.sortOrder ?: topics.count { it.subjectId == subj.id }.toLong(),
                    completed = editingTopic?.isCompleted ?: false
                )
                showTopicEditor = false
            }
        )
    }

    if (showGoalEditor && studyViewModel != null) {
        StudyGoalEditorDialog(
            subjects = subjects,
            existing = editingGoal,
            onDismiss = { showGoalEditor = false },
            onSave = { subjId, title, type, target, progress, unit, customUnit, targetDate ->
                studyViewModel.saveStudyGoal(
                    existingId = editingGoal?.id,
                    subjectId = subjId,
                    title = title,
                    goalType = type,
                    target = target,
                    currentProgress = progress,
                    unit = unit,
                    customUnitLabel = customUnit,
                    startDate = editingGoal?.startDate ?: todayKey,
                    targetDate = targetDate,
                    rewarded = editingGoal?.rewarded ?: false
                )
                showGoalEditor = false
            }
        )
    }

    if (showReminderEditor && studyViewModel != null) {
        StudyReminderEditorDialog(
            subjects = subjects,
            onDismiss = { showReminderEditor = false },
            onSave = { subjId, title, type, time, days ->
                studyViewModel.saveStudyReminder(
                    existingId = null,
                    subjectId = subjId,
                    title = title,
                    reminderType = type,
                    scheduleTime = time,
                    daysOfWeek = days,
                    enabled = true
                )
                showReminderEditor = false
            }
        )
    }
}

@Composable
private fun StudySubjectCard(
    subject: StudySubject,
    topicCount: Int,
    completedTopicCount: Int,
    totalMinutes: Long,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onStartFocus: () -> Unit,
    onPin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val subjColor = Color(subject.colorHex)

    VerdantCard(
        modifier = Modifier.fillMaxWidth().testTag("study_subject_card_${subject.id}"),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = subjColor.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        studySubjectIconVector(StudySubjectIcon.fromRaw(subject.icon)),
                        contentDescription = null,
                        tint = subjColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(subject.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subject.pinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = c.tertiaryText, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = "${totalMinutes}m studied • $completedTopicCount/$topicCount topics",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
                if (subject.learningGoal.isNotBlank()) {
                    Text(subject.learningGoal, style = MaterialTheme.typography.labelSmall, color = c.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            FilledTonalButton(
                onClick = onStartFocus,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            ) {
                Text("Focus", maxLines = 1, softWrap = false)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Subject options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(if (subject.pinned) "Unpin" else "Pin to top") }, onClick = { menuOpen = false; onPin() })
                    if (canMoveUp) DropdownMenuItem(text = { Text("Move up") }, onClick = { menuOpen = false; onMoveUp() })
                    if (canMoveDown) DropdownMenuItem(text = { Text("Move down") }, onClick = { menuOpen = false; onMoveDown() })
                    DropdownMenuItem(text = { Text("Edit subject") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Archive") }, onClick = { menuOpen = false; onArchive() })
                    DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun StudyTopicTreeCard(
    topic: StudyTopic,
    children: List<StudyTopic>,
    onToggle: (StudyTopic) -> Unit,
    onAddChild: () -> Unit,
    onDelete: (StudyTopic) -> Unit,
    onStudyTopic: (StudyTopic) -> Unit
) {
    val c = VerdantTheme.colors
    VerdantCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(checked = topic.isCompleted, onCheckedChange = { onToggle(topic) })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (topic.isCompleted) c.onSurfaceMuted else c.onSurface,
                    textDecoration = if (topic.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = StudyTopicKind.fromRaw(topic.kind).label + if (topic.description.isNotBlank()) " • ${topic.description}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { onStudyTopic(topic) }) {
                Icon(Icons.Filled.PlayCircleOutline, contentDescription = "Study this topic", tint = c.primary)
            }
            IconButton(onClick = onAddChild) {
                Icon(Icons.Filled.Add, contentDescription = "Add sub-item", tint = c.secondary)
            }
            IconButton(onClick = { onDelete(topic) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = c.error)
            }
        }
        if (children.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier.padding(start = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                children.forEach { child ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = child.isCompleted, onCheckedChange = { onToggle(child) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = child.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (child.isCompleted) c.onSurfaceMuted else c.onSurface,
                                textDecoration = if (child.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(StudyTopicKind.fromRaw(child.kind).label, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                        }
                        IconButton(onClick = { onDelete(child) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove", tint = c.onSurfaceMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = VerdantTheme.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) c.secondarySoft else c.surfaceCanvas,
        border = BorderStroke(1.dp, if (selected) c.secondary else c.outlineSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) c.secondaryText else c.onSurfaceMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

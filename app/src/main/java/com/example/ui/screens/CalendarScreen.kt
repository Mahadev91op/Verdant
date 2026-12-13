package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.VerdantViewModel
import java.util.Calendar
import java.util.TimeZone

private enum class CalendarViewMode(val label: String) {
    MONTH("Month"), WEEK("Week"), DAY("Day")
}

@Composable
fun CalendarScreen(
    events: List<CalendarEvent>,
    tasks: List<DailyTask>,
    viewModel: VerdantViewModel,
    routines: List<Routine> = emptyList(),
    studySessions: List<StudySession> = emptyList(),
    studyGoals: List<StudyGoal> = emptyList(),
    onOpenHub: () -> Unit = {}
) {
    val c = VerdantTheme.colors
    val todayCal = remember { Calendar.getInstance(TimeZone.getDefault()) }
    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(DateUtils.todayDateKey()) }
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var showTodosOnTimeline by remember { mutableStateOf(true) }

    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }

    val monthCells = remember(displayYear, displayMonth) {
        DateUtils.monthGridDays(displayYear, displayMonth)
    }

    val eventsForSelectedDay = remember(events, selectedDateKey) {
        val selectedIso = DateUtils.currentIsoDayOfWeek(selectedDateKey)
        events.filter { ev ->
            when (EventRecurrence.fromRaw(ev.recurrence)) {
                EventRecurrence.NONE -> ev.dateKey == selectedDateKey
                EventRecurrence.DAILY -> ev.dateKey <= selectedDateKey
                EventRecurrence.WEEKLY -> ev.dateKey <= selectedDateKey &&
                    DateUtils.currentIsoDayOfWeek(ev.dateKey) == selectedIso
            }
        }.sortedBy { it.startMinutes }
    }

    val routinesForSelectedDay = remember(routines, selectedDateKey) {
        val selectedIso = DateUtils.currentIsoDayOfWeek(selectedDateKey)
        routines.filter { it.isScheduledOnIsoDay(selectedIso) }.sortedBy { it.startMinutes }
    }

    val todosForSelectedDay = remember(tasks, selectedDateKey) {
        tasks.filter { it.dateKey == selectedDateKey }
    }

    val studySessionsForDay = remember(studySessions, selectedDateKey) {
        studySessions.filter { it.dateKey == selectedDateKey && it.status == "COMPLETED" }
            .distinctBy { it.id.ifBlank { "${it.subject}_${it.timeRangeLabel}_${it.durationMinutes}" } }
    }

    val studyGoalsForDay = remember(studyGoals, selectedDateKey) {
        studyGoals.filter { it.targetDate == selectedDateKey }
    }

    val nowMinutes = remember { DateUtils.currentMinutesOfDay() }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Month/Year + Navigation + Today pill (exact Stitch Calendar header)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (displayMonth == 0) {
                                    displayMonth = 11; displayYear -= 1
                                } else displayMonth -= 1
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month", tint = c.onSurface)
                        }
                        Text(
                            text = DateUtils.formatMonthYear(displayYear, displayMonth),
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.onSurface
                        )
                        IconButton(
                            onClick = {
                                if (displayMonth == 11) {
                                    displayMonth = 0; displayYear += 1
                                } else displayMonth += 1
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Next month", tint = c.onSurface)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                val now = Calendar.getInstance(TimeZone.getDefault())
                                displayYear = now.get(Calendar.YEAR)
                                displayMonth = now.get(Calendar.MONTH)
                                selectedDateKey = DateUtils.todayDateKey()
                            },
                            shape = CircleShape,
                            color = c.secondarySoft,
                            modifier = Modifier.testTag("calendar_today_button")
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.secondaryText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            onClick = onOpenHub,
                            shape = CircleShape,
                            color = c.primarySoft,
                            modifier = Modifier.size(38.dp).testTag("calendar_hub_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.GridView, contentDescription = "Growth Hub", tint = c.primaryText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Segmented View Switcher: Month | Week | Day (Sky Blue active pill)
            item {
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
                        CalendarViewMode.entries.forEach { mode ->
                            val selected = viewMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 38.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) c.secondary else Color.Transparent)
                                    .clickable { viewMode = mode }
                                    .padding(vertical = 7.dp)
                                    .testTag("calendar_mode_${mode.name.lowercase()}"),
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

            // Month Grid or Week Strip
            if (viewMode == CalendarViewMode.MONTH) {
                item {
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(d, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        monthCells.chunked(7).forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                week.forEach { cell ->
                                    val isSelected = cell.dateKey == selectedDateKey
                                    val dayEvents = events.filter { it.dateKey == cell.dateKey }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedDateKey = cell.dateKey }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> c.secondary
                                                        cell.isToday -> c.secondarySoft
                                                        else -> Color.Transparent
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${cell.dayOfMonth}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected || cell.isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isSelected -> Color.White
                                                    !cell.inCurrentMonth -> c.onSurfaceMuted.copy(alpha = 0.45f)
                                                    cell.isToday -> c.secondaryText
                                                    else -> c.onSurface
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.height(5.dp)
                                        ) {
                                            dayEvents.take(3).forEach { ev ->
                                                val dotColor = when (EventColor.fromRaw(ev.colorCategory)) {
                                                    EventColor.SKY -> c.secondary
                                                    EventColor.EMERALD -> c.primary
                                                    EventColor.AMBER -> c.tertiary
                                                    EventColor.ROSE -> c.error
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.5.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (viewMode == CalendarViewMode.WEEK) {
                item {
                    val weekStrip = remember { DateUtils.currentWeekStrip() }
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekStrip.forEach { d ->
                                val selected = d.dateKey == selectedDateKey
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) c.secondarySoft else Color.Transparent)
                                        .clickable { selectedDateKey = d.dateKey }
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(d.label, style = MaterialTheme.typography.labelSmall, color = if (selected) c.secondaryText else c.onSurfaceMuted)
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.secondary else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${d.dayNumber}", style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else c.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Timeline Header + "Show To-Dos on timeline" Toggle Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.formatShortDateHeader(selectedDateKey),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.onSurface
                    )
                    Surface(
                        onClick = { showTodosOnTimeline = !showTodosOnTimeline },
                        shape = CircleShape,
                        color = if (showTodosOnTimeline) c.primarySoft else c.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (showTodosOnTimeline) c.primary.copy(alpha = 0.3f) else c.outlineSubtle
                        ),
                        modifier = Modifier.testTag("toggle_todos_on_timeline")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Show To-Dos on timeline",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showTodosOnTimeline) c.primaryText else c.onSurfaceMuted
                            )
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(if (showTodosOnTimeline) c.primary else c.outlineStrong),
                                contentAlignment = if (showTodosOnTimeline) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }

            // Hour-by-Hour Timeline Card
            item {
                VerdantCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    if (eventsForSelectedDay.isEmpty() && routinesForSelectedDay.isEmpty() &&
                        studySessionsForDay.isEmpty() && studyGoalsForDay.isEmpty() &&
                        (!showTodosOnTimeline || todosForSelectedDay.isEmpty())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = c.secondary, modifier = Modifier.size(32.dp))
                            Text("No events scheduled", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                            Text("Tap + to schedule study blocks, classes, or reminders.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                    } else {
                        // Current Time Indicator Line (when viewing today)
                        if (selectedDateKey == DateUtils.todayDateKey()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = DateUtils.formatMinutesTo24h(nowMinutes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                    color = c.secondaryText,
                                    modifier = Modifier.width(48.dp)
                                )
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.secondary))
                                Box(modifier = Modifier.weight(1f).height(2.dp).background(c.secondary))
                            }
                        }

                        eventsForSelectedDay.forEach { ev ->
                            TimelineEventRow(
                                event = ev,
                                onEdit = {
                                    editingEvent = ev
                                    showEventDialog = true
                                },
                                onDelete = { viewModel.deleteEvent(ev.id) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        if (routinesForSelectedDay.isNotEmpty()) {
                            Text(
                                text = "SCHEDULED ROUTINES",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            routinesForSelectedDay.forEach { rt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = DateUtils.formatMinutesTo24h(rt.startMinutes.toInt()),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = RedHatMono),
                                        color = c.onSurfaceMuted,
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = c.primarySoft,
                                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.25f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rt.name, style = MaterialTheme.typography.titleSmall, color = c.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    DateUtils.formatTimeRange(rt.startMinutes.toInt(), rt.endMinutes.toInt()),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.primaryText.copy(alpha = 0.8f)
                                                )
                                            }
                                            Text(
                                                if (rt.isCompletedOn(selectedDateKey)) "Done" else RoutineSlot.fromRaw(rt.slot).label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.primaryText
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        if (studySessionsForDay.isNotEmpty() || studyGoalsForDay.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = c.outlineSubtle)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "STUDY ACTIVITY & GOALS",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            studySessionsForDay.forEach { sess ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${sess.durationMinutes}m",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                        color = c.secondaryText,
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = c.secondarySoft,
                                        border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.25f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = sess.subject + if (sess.topicTitle.isNotBlank()) " • ${sess.topicTitle}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text("Completed", style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
                                        }
                                    }
                                }
                            }
                            studyGoalsForDay.forEach { goal ->
                                val isMissed = !goal.isCompleted && selectedDateKey < DateUtils.todayDateKey()
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Goal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMissed) c.error else c.tertiaryText,
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isMissed) c.errorSoft else c.tertiarySoft,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = goal.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isMissed) c.error else c.tertiaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (goal.isCompleted) "Done" else if (isMissed) "Missed" else "Due",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMissed) c.error else c.tertiaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showTodosOnTimeline && todosForSelectedDay.isNotEmpty()) {
                            HorizontalDivider(color = c.outlineSubtle)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "TO-DOS ON THIS DAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            todosForSelectedDay.forEach { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = task.dueTime.ifBlank { "Task" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted,
                                        modifier = Modifier.width(64.dp),
                                        maxLines = 1
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = c.surfaceTint,
                                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.25f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = c.primaryText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sky Blue "+" FAB (matches Stitch Calendar)
        FloatingActionButton(
            onClick = {
                editingEvent = null
                showEventDialog = true
            },
            shape = CircleShape,
            containerColor = c.secondary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("add_event_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add calendar event", modifier = Modifier.size(26.dp))
        }
    }

    if (showEventDialog) {
        EventEditorDialog(
            existing = editingEvent,
            defaultDateKey = selectedDateKey,
            onDismiss = { showEventDialog = false },
            onSave = { title, dateKey, startMin, endMin, color, recurrence, remOffset, notes ->
                val ed = editingEvent
                if (ed == null) {
                    viewModel.addEvent(title, dateKey, startMin, endMin, color, recurrence, remOffset, notes)
                } else {
                    viewModel.updateEvent(ed.id, title, dateKey, startMin, endMin, color, recurrence, remOffset, notes)
                }
                showEventDialog = false
            }
        )
    }
}

@Composable
private fun TimelineEventRow(
    event: CalendarEvent,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    val (bg, border, textCol) = when (EventColor.fromRaw(event.colorCategory)) {
        EventColor.SKY -> Triple(c.secondarySoft, c.secondary.copy(alpha = 0.28f), c.secondaryText)
        EventColor.EMERALD -> Triple(c.primarySoft, c.primary.copy(alpha = 0.28f), c.primaryText)
        EventColor.AMBER -> Triple(c.tertiarySoft, c.tertiary.copy(alpha = 0.28f), c.tertiaryText)
        EventColor.ROSE -> Triple(c.errorSoft, c.error.copy(alpha = 0.28f), c.error)
    }
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = DateUtils.formatMinutesTo24h(event.startMinutes.toInt()),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = RedHatMono),
            color = c.onSurfaceMuted,
            modifier = Modifier
                .width(48.dp)
                .padding(top = 6.dp)
        )
        Surface(
            onClick = onEdit,
            shape = RoundedCornerShape(14.dp),
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = textCol
                    )
                    Text(
                        text = DateUtils.formatTimeRange(event.startMinutes.toInt(), event.endMinutes.toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = textCol.copy(alpha = 0.85f)
                    )
                    if (event.notes.isNotBlank()) {
                        Text(
                            text = event.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = textCol.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Event options", tint = textCol, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Edit event") }, onClick = { menuOpen = false; onEdit() })
                        DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
        }
    }
}

@Composable
private fun EventEditorDialog(
    existing: CalendarEvent?,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long, EventColor, EventRecurrence, Long, String) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var startHour by remember { mutableIntStateOf(((existing?.startMinutes ?: 600L) / 60L).toInt()) }
    var durationMins by remember {
        mutableIntStateOf(((existing?.endMinutes ?: 690L) - (existing?.startMinutes ?: 600L)).toInt().coerceAtLeast(30))
    }
    var color by remember { mutableStateOf(EventColor.fromRaw(existing?.colorCategory ?: EventColor.SKY.name)) }
    var recurrence by remember { mutableStateOf(EventRecurrence.fromRaw(existing?.recurrence ?: EventRecurrence.NONE.name)) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Calendar Event" else "Edit Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Event title") },
                    placeholder = { Text("e.g., Deep Study: History") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start: ${DateUtils.formatMinutesToTimeLabel(startHour * 60)}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour - 1).coerceAtLeast(5) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-") }
                        OutlinedButton(onClick = { startHour = (startHour + 1).coerceAtMost(22) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Duration: ${durationMins}m", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90, 120).forEach { mins ->
                            FilterChip(
                                selected = durationMins == mins,
                                onClick = { durationMins = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                }
                Text("Category Color", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventColor.entries.forEach { ec ->
                        FilterChip(
                            selected = color == ec,
                            onClick = { color = ec },
                            label = { Text(ec.label.substringBefore(" ")) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventRecurrence.entries.forEach { rec ->
                        FilterChip(
                            selected = recurrence == rec,
                            onClick = { recurrence = rec },
                            label = { Text(if (rec == EventRecurrence.NONE) "Once" else rec.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 300) notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startMin = (startHour * 60L).coerceIn(0L, 1410L)
                    val endMin = (startMin + durationMins).coerceAtMost(1440L)
                    if (title.isNotBlank()) {
                        onSave(title, existing?.dateKey ?: defaultDateKey, startMin, endMin, color, recurrence, 15L, notes)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.secondary, contentColor = Color.White),
                modifier = Modifier.testTag("save_event_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

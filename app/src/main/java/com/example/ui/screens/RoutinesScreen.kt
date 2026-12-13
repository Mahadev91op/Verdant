package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel

@Composable
fun RoutinesScreen(
    routines: List<Routine>,
    ecosystemViewModel: EcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val todayKey = remember { DateUtils.todayDateKey() }

    var showEditor by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("routines_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                    }
                    Column {
                        Text(s.routines, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                        Text("Reusable morning, afternoon & evening blocks", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                    }
                }
            }

            if (routines.isEmpty()) {
                item {
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.EventRepeat, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                            Text("Design your ideal daily flow", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text(
                                text = "Create reusable Morning, Study, or Evening routines. Routines appear automatically on Today and Calendar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                            Button(
                                onClick = { editingRoutine = null; showEditor = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create First Routine")
                            }
                        }
                    }
                }
            } else {
                items(routines, key = { it.id }) { routine ->
                    RoutineCard(
                        routine = routine,
                        todayKey = todayKey,
                        onToggleDoneToday = { ecosystemViewModel.toggleRoutineCompletedToday(routine) },
                        onTogglePause = { ecosystemViewModel.toggleRoutinePause(routine) },
                        onEdit = { editingRoutine = routine; showEditor = true },
                        onDelete = { ecosystemViewModel.deleteRoutine(routine.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { editingRoutine = null; showEditor = true },
            shape = CircleShape,
            containerColor = c.primary,
            contentColor = c.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_routine_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Routine")
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            existing = editingRoutine,
            onDismiss = { showEditor = false },
            onSave = { name, slot, startMin, endMin, days, steps, reminder, paused ->
                val ed = editingRoutine
                ecosystemViewModel.saveRoutine(
                    existingRoutineId = ed?.id,
                    name = name,
                    slot = slot,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    repeatDays = days,
                    steps = steps,
                    reminderEnabled = reminder,
                    paused = paused,
                    existingCompletedDates = ed?.completedDates ?: emptyList()
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun RoutineCard(
    routine: Routine,
    todayKey: String,
    onToggleDoneToday: () -> Unit,
    onTogglePause: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val doneToday = routine.isCompletedOn(todayKey)
    val slot = RoutineSlot.fromRaw(routine.slot)

    VerdantCard(modifier = Modifier.fillMaxWidth().testTag("routine_card_${routine.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = if (routine.paused) c.surfaceCanvas else c.primarySoft) {
                        Text(
                            text = if (routine.paused) "Paused" else slot.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (routine.paused) c.onSurfaceMuted else c.primaryText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = DateUtils.formatTimeRange(routine.startMinutes.toInt(), routine.endMinutes.toInt()),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                        color = c.onSurfaceMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(routine.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Text(
                    text = "${routine.completedDates.size} total completions • ${routine.repeatDays.size} days/wk",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Routine menu", tint = c.onSurfaceMuted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit routine") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text(if (routine.paused) "Resume" else "Pause (keep history)") }, onClick = { menuOpen = false; onTogglePause() })
                    DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }

        if (routine.steps.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                routine.steps.forEachIndexed { idx, step ->
                    Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                }
            }
        }

        if (!routine.paused) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onToggleDoneToday,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (doneToday) c.primarySoft else c.primary,
                    contentColor = if (doneToday) c.primaryText else c.onPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (doneToday) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (doneToday) "Completed Today" else "Mark Complete Today (+15 XP)", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RoutineEditorDialog(
    existing: Routine?,
    onDismiss: () -> Unit,
    onSave: (String, RoutineSlot, Long, Long, List<Long>, List<String>, Boolean, Boolean) -> Unit
) {
    val c = VerdantTheme.colors
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var slot by remember { mutableStateOf(RoutineSlot.fromRaw(existing?.slot ?: RoutineSlot.MORNING.name)) }
    var startHour by remember { mutableIntStateOf(((existing?.startMinutes ?: slot.defaultStartMin) / 60L).toInt()) }
    var durationMins by remember { mutableIntStateOf(((existing?.endMinutes ?: slot.defaultEndMin) - (existing?.startMinutes ?: slot.defaultStartMin)).toInt().coerceIn(15, 180)) }
    var repeatDays by remember { mutableStateOf(existing?.repeatDays?.toSet() ?: setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)) }
    var stepsText by remember { mutableStateOf(existing?.steps?.joinToString("\n") ?: "") }
    var reminder by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Routine" else "Edit Routine") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Routine name") },
                    placeholder = { Text("e.g., Calm Morning Launch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("routine_name_input")
                )
                Text("Template Slot", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RoutineSlot.entries.forEach { rs ->
                        FilterChip(
                            selected = slot == rs,
                            onClick = {
                                slot = rs
                                startHour = (rs.defaultStartMin / 60L).toInt()
                            },
                            label = { Text(rs.label.substringBefore(" "), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Start: ${DateUtils.formatMinutesToTimeLabel(startHour * 60)}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour - 1).coerceAtLeast(4) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("-") }
                        OutlinedButton(onClick = { startHour = (startHour + 1).coerceAtMost(22) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("+") }
                    }
                }
                Text("Length: ${durationMins}m", style = MaterialTheme.typography.bodyMedium)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(30, 45, 60, 90).forEach { m ->
                        FilterChip(
                            selected = durationMins == m,
                            onClick = { durationMins = m },
                            label = { Text("${m}m", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("Repeat Days", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayLetters.forEachIndexed { idx, l ->
                        val iso = (idx + 1).toLong()
                        val active = repeatDays.contains(iso)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (active) c.primary else c.surfaceCanvas)
                                .border(1.dp, if (active) c.primary else c.outlineSubtle, CircleShape)
                                .clickable {
                                    repeatDays = if (active && repeatDays.size > 1) repeatDays - iso else repeatDays + iso
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(l, style = MaterialTheme.typography.labelSmall, color = if (active) c.onPrimary else c.onSurface)
                        }
                    }
                }
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it },
                    label = { Text("Steps (one per line)") },
                    placeholder = { Text("Hydrate\n10m Stretch\nReview Today's Goals") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val steps = stepsText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(20)
                    val startMin = (startHour * 60L).coerceIn(0L, 1410L)
                    val endMin = (startMin + durationMins).coerceAtMost(1440L)
                    if (name.isNotBlank()) {
                        onSave(name, slot, startMin, endMin, repeatDays.sorted(), steps, reminder, existing?.paused ?: false)
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_routine_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel
import java.util.UUID

@Composable
fun GoalsScreen(
    goals: List<Goal>,
    tasks: List<DailyTask>,
    ecosystemViewModel: EcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val todayKey = remember { DateUtils.todayDateKey() }

    var showArchived by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<GoalCategory?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }

    val filteredGoals = remember(goals, showArchived, selectedCategory) {
        goals.filter { g ->
            g.archived == showArchived &&
                (selectedCategory == null || GoalCategory.fromRaw(g.category) == selectedCategory)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("goals_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                        }
                        Column {
                            Text(s.goals, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                            Text("Milestones, deadlines & linked tasks", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                    }
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived },
                        label = { Text(if (showArchived) "Archived" else "Active") }
                    )
                }
            }

            // Category Filter Strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                    }
                    items(GoalCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filteredGoals.isEmpty()) {
                item {
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Flag, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                            Text(
                                text = if (showArchived) "No archived goals yet" else "Set a clear milestone goal",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface
                            )
                            Text(
                                text = "Break big targets into measurable milestones and link daily tasks directly to your goals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                            if (!showArchived) {
                                Button(
                                    onClick = { editingGoal = null; showEditor = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Goal")
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredGoals, key = { it.id }) { goal ->
                    val linkedTasks = remember(tasks, goal.id) { tasks.filter { it.goalId == goal.id } }
                    val progress = goal.progressPercent(linkedTasks)
                    val overdue = goal.overdueMilestones(todayKey)
                    GoalCard(
                        goal = goal,
                        progressPct = progress,
                        linkedTasksCount = linkedTasks.size,
                        linkedTasksDone = linkedTasks.count { it.completed },
                        overdueCount = overdue.size,
                        todayKey = todayKey,
                        onToggleMilestone = { mId -> ecosystemViewModel.toggleGoalMilestone(goal, mId) },
                        onEdit = { editingGoal = goal; showEditor = true },
                        onArchiveToggle = { ecosystemViewModel.archiveGoal(goal.id, !goal.archived) },
                        onDelete = { ecosystemViewModel.deleteGoal(goal.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { editingGoal = null; showEditor = true },
            shape = CircleShape,
            containerColor = c.primary,
            contentColor = c.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_goal_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Goal")
        }
    }

    if (showEditor) {
        GoalEditorDialog(
            existing = editingGoal,
            onDismiss = { showEditor = false },
            onSave = { title, desc, cat, prio, startDate, targetDate, milestones ->
                val ed = editingGoal
                ecosystemViewModel.saveGoal(
                    existingGoalId = ed?.id,
                    title = title,
                    description = desc,
                    category = cat,
                    priority = prio,
                    startDate = startDate,
                    targetDate = targetDate,
                    milestones = milestones,
                    archived = ed?.archived ?: false,
                    completed = ed?.completed ?: false,
                    rewarded = ed?.rewarded ?: false
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun GoalCard(
    goal: Goal,
    progressPct: Int,
    linkedTasksCount: Int,
    linkedTasksDone: Int,
    overdueCount: Int,
    todayKey: String,
    onToggleMilestone: (String) -> Unit,
    onEdit: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val cat = GoalCategory.fromRaw(goal.category)
    val prio = TaskPriority.fromRaw(goal.priority)

    VerdantCard(modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = c.secondarySoft) {
                        Text(cat.label, style = MaterialTheme.typography.labelSmall, color = c.secondaryText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    Surface(shape = CircleShape, color = if (prio == TaskPriority.HIGH) c.tertiarySoft else c.surfaceCanvas) {
                        Text(prio.label, style = MaterialTheme.typography.labelSmall, color = if (prio == TaskPriority.HIGH) c.tertiaryText else c.onSurfaceMuted, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    if (overdueCount > 0) {
                        Surface(shape = CircleShape, color = c.errorSoft) {
                            Text("$overdueCount overdue", style = MaterialTheme.typography.labelSmall, color = c.error, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(goal.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                if (goal.description.isNotBlank()) {
                    Text(goal.description, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Goal actions", tint = c.onSurfaceMuted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit goal") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text(if (goal.archived) "Restore" else "Archive") }, onClick = { menuOpen = false; onArchiveToggle() })
                    DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Progress Bar + Metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    if (goal.targetDate.isNotBlank()) append("Target: ${goal.targetDate}")
                    if (linkedTasksCount > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("Tasks: $linkedTasksDone/$linkedTasksCount")
                    }
                }.ifBlank { "In progress" },
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceMuted
            )
            Text(
                text = "$progressPct%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                color = c.primaryText,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progressPct / 100f },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = c.primary,
            trackColor = c.surfaceEmerald
        )

        if (goal.milestones.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = c.outlineSubtle)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                goal.milestones.forEach { m ->
                    val isOverdue = !m.completed && m.targetDate.length == 10 && m.targetDate < todayKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleMilestone(m.id) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (m.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Toggle milestone",
                            tint = if (m.completed) c.primary else if (isOverdue) c.error else c.onSurfaceMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = m.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (m.completed) c.onSurfaceMuted else c.onSurface,
                            textDecoration = if (m.completed) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        if (m.targetDate.isNotBlank()) {
                            Text(
                                text = m.targetDate,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                color = if (isOverdue) c.error else c.onSurfaceMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalEditorDialog(
    existing: Goal?,
    onDismiss: () -> Unit,
    onSave: (String, String, GoalCategory, TaskPriority, String, String, List<GoalMilestone>) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(GoalCategory.fromRaw(existing?.category ?: GoalCategory.EDUCATION.name)) }
    var priority by remember { mutableStateOf(TaskPriority.fromRaw(existing?.priority ?: TaskPriority.MEDIUM.name)) }
    var startDate by remember { mutableStateOf(existing?.startDate?.ifBlank { DateUtils.todayDateKey() } ?: DateUtils.todayDateKey()) }
    var targetDate by remember { mutableStateOf(existing?.targetDate ?: "") }
    var milestones by remember { mutableStateOf(existing?.milestones ?: emptyList()) }
    var newMilestoneTitle by remember { mutableStateOf("") }
    var newMilestoneDate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Goal" else "Edit Goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Goal title") },
                    placeholder = { Text("e.g., Master Kotlin & Compose") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_title_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { if (it.length <= 400) desc = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GoalCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { if (it.length <= 10) startDate = it },
                        label = { Text("Start (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { if (it.length <= 10) targetDate = it },
                        label = { Text("Target Date") },
                        placeholder = { Text("2026-12-31") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = c.outlineSubtle)
                Text("Milestones (${milestones.size})", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                milestones.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("• ${m.title}${if (m.targetDate.isNotBlank()) " (${m.targetDate})" else ""}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { milestones = milestones.filterNot { it.id == m.id } }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove milestone", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMilestoneTitle,
                        onValueChange = { if (it.length <= 80) newMilestoneTitle = it },
                        label = { Text("Milestone") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = newMilestoneDate,
                        onValueChange = { if (it.length <= 10) newMilestoneDate = it },
                        label = { Text("Due") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newMilestoneTitle.isNotBlank()) {
                                milestones = milestones + GoalMilestone(
                                    id = UUID.randomUUID().toString().take(8),
                                    title = newMilestoneTitle.trim(),
                                    targetDate = newMilestoneDate.trim(),
                                    completed = false
                                )
                                newMilestoneTitle = ""
                                newMilestoneDate = ""
                            }
                        }
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = "Add milestone", tint = c.primary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onSave(title, desc, category, priority, startDate, targetDate, milestones)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_goal_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

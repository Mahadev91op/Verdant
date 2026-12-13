package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel
import java.util.UUID

@Composable
fun SkillsScreen(
    skills: List<Skill>,
    ecosystemViewModel: EcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings

    var showEditor by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<Skill?>(null) }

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("skills_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                    }
                    Column {
                        Text(s.skills, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                        Text("Track levels, practice hours, projects & milestones", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                    }
                }
            }

            if (skills.isEmpty()) {
                item {
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Psychology, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                            Text("Build your skill portfolio", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text(
                                text = "Add skills like Python, English Communication, Public Speaking, or Writing and log real practice sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                            Button(
                                onClick = { editingSkill = null; showEditor = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add First Skill")
                            }
                        }
                    }
                }
            } else {
                items(skills, key = { it.id }) { skill ->
                    SkillCard(
                        skill = skill,
                        onLogPractice = { mins -> ecosystemViewModel.logSkillPractice(skill, mins) },
                        onToggleMilestone = { mId ->
                            val updated = skill.milestones.map { m ->
                                if (m.id == mId) m.copy(completed = !m.completed) else m
                            }
                            ecosystemViewModel.saveSkill(
                                existingSkillId = skill.id,
                                name = skill.name,
                                category = skill.category,
                                currentLevel = SkillLevel.fromRaw(skill.currentLevel),
                                targetLevel = SkillLevel.fromRaw(skill.targetLevel),
                                learningMinutes = skill.learningMinutes,
                                practiceCount = skill.practiceCount,
                                resources = skill.resources,
                                milestones = updated,
                                projects = skill.projects,
                                notes = skill.notes
                            )
                        },
                        onEdit = { editingSkill = skill; showEditor = true },
                        onDelete = { ecosystemViewModel.deleteSkill(skill.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { editingSkill = null; showEditor = true },
            shape = CircleShape,
            containerColor = c.primary,
            contentColor = c.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_skill_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Skill")
        }
    }

    if (showEditor) {
        SkillEditorDialog(
            existing = editingSkill,
            onDismiss = { showEditor = false },
            onSave = { name, cat, curLvl, tgtLvl, resources, milestones, projects, notes ->
                val ed = editingSkill
                ecosystemViewModel.saveSkill(
                    existingSkillId = ed?.id,
                    name = name,
                    category = cat,
                    currentLevel = curLvl,
                    targetLevel = tgtLvl,
                    learningMinutes = ed?.learningMinutes ?: 0L,
                    practiceCount = ed?.practiceCount ?: 0L,
                    resources = resources,
                    milestones = milestones,
                    projects = projects,
                    notes = notes
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun SkillCard(
    skill: Skill,
    onLogPractice: (Long) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val curLevel = SkillLevel.fromRaw(skill.currentLevel)
    val tgtLevel = SkillLevel.fromRaw(skill.targetLevel)
    val hrs = skill.learningMinutes / 60L
    val mins = skill.learningMinutes % 60L

    VerdantCard(modifier = Modifier.fillMaxWidth().testTag("skill_card_${skill.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(skill.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = c.primarySoft) {
                        Text("${curLevel.label} → ${tgtLevel.label}", style = MaterialTheme.typography.labelSmall, color = c.primaryText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Surface(shape = CircleShape, color = c.secondarySoft) {
                        Text("${hrs}h ${mins}m • ${skill.practiceCount} sessions", style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono), color = c.secondaryText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Skill menu", tint = c.onSurfaceMuted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit skill") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }

        // Quick practice buttons (FlowRow prevents overflow/clipping on narrow phones)
        Spacer(Modifier.height(10.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = { onLogPractice(15L) },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.primarySoft, contentColor = c.primaryText)
            ) { Text("+15m Practice", maxLines = 1, softWrap = false) }
            FilledTonalButton(
                onClick = { onLogPractice(30L) },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.secondarySoft, contentColor = c.secondaryText)
            ) { Text("+30m Practice", maxLines = 1, softWrap = false) }
            FilledTonalButton(
                onClick = { onLogPractice(60L) },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.tertiarySoft, contentColor = c.tertiaryText)
            ) { Text("+1h", maxLines = 1, softWrap = false) }
        }

        if (skill.milestones.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Skill Milestones", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                Text("${skill.milestoneProgressPercent}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono), color = c.primaryText)
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { skill.milestoneProgressPercent / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = c.primary,
                trackColor = c.surfaceEmerald
            )
            Spacer(Modifier.height(6.dp))
            skill.milestones.forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleMilestone(m.id) }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (m.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (m.completed) c.primary else c.onSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = m.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (m.completed) c.onSurfaceMuted else c.onSurface,
                        textDecoration = if (m.completed) TextDecoration.LineThrough else TextDecoration.None
                    )
                }
            }
        }

        if (skill.projects.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Completed Projects: ${skill.projects.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
        }
        if (skill.resources.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Resources: ${skill.resources.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
        }
        if (skill.notes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(skill.notes, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
        }
    }
}

@Composable
private fun SkillEditorDialog(
    existing: Skill?,
    onDismiss: () -> Unit,
    onSave: (String, String, SkillLevel, SkillLevel, List<String>, List<SkillMilestone>, List<String>, String) -> Unit
) {
    val c = VerdantTheme.colors
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Programming") }
    var curLevel by remember { mutableStateOf(SkillLevel.fromRaw(existing?.currentLevel ?: SkillLevel.BEGINNER.name)) }
    var tgtLevel by remember { mutableStateOf(SkillLevel.fromRaw(existing?.targetLevel ?: SkillLevel.ADVANCED.name)) }
    var resourcesStr by remember { mutableStateOf(existing?.resources?.joinToString(", ") ?: "") }
    var projectsStr by remember { mutableStateOf(existing?.projects?.joinToString(", ") ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var milestones by remember { mutableStateOf(existing?.milestones ?: emptyList()) }
    var newMilestone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "Add Skill" else "Edit Skill") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Skill name") },
                    placeholder = { Text("e.g., Python, Public Speaking") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("skill_name_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { if (it.length <= 40) category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Current Level", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SkillLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = curLevel == lvl,
                            onClick = { curLevel = lvl },
                            label = { Text(lvl.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("Target Level", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SkillLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = tgtLevel == lvl,
                            onClick = { tgtLevel = lvl },
                            label = { Text(lvl.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = resourcesStr,
                    onValueChange = { resourcesStr = it },
                    label = { Text("Learning resources (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = projectsStr,
                    onValueChange = { projectsStr = it },
                    label = { Text("Completed projects (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 400) notes = it },
                    label = { Text("Personal notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Milestones", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                milestones.forEach { m ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${m.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { milestones = milestones.filterNot { it.id == m.id } }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newMilestone,
                        onValueChange = { if (it.length <= 80) newMilestone = it },
                        label = { Text("Add milestone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (newMilestone.isNotBlank()) {
                            milestones = milestones + SkillMilestone(UUID.randomUUID().toString().take(8), newMilestone.trim(), false)
                            newMilestone = ""
                        }
                    }) {
                        Icon(Icons.Filled.AddCircle, contentDescription = "Add", tint = c.primary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = resourcesStr.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val projs = projectsStr.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    if (name.isNotBlank()) onSave(name, category, curLevel, tgtLevel, res, milestones, projs, notes)
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_skill_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

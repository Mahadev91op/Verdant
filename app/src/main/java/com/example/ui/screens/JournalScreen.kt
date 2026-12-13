package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel

@Composable
fun JournalScreen(
    entries: List<JournalEntry>,
    ecosystemViewModel: EcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val todayKey = remember { DateUtils.todayDateKey() }

    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var searchQuery by remember { mutableStateOf("") }

    val entryByDate = remember(entries) { entries.associateBy { it.dateKey } }
    val activeEntry = entryByDate[selectedDateKey]

    // Form state bound to selectedDateKey
    var reflection by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.reflection ?: "") }
    var learnedToday by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.learnedToday ?: "") }
    var wentWell by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.wentWell ?: "") }
    var couldImprove by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.couldImprove ?: "") }
    var tomorrowPriority by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.tomorrowPriority ?: "") }
    var selectedMood by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.mood ?: "") }
    var tagsText by remember(selectedDateKey, activeEntry) { mutableStateOf(activeEntry?.tags?.joinToString(", ") ?: "") }

    val filteredHistory = remember(entries, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) entries else entries.filter { e ->
            e.reflection.lowercase().contains(q) ||
                e.learnedToday.lowercase().contains(q) ||
                e.wentWell.lowercase().contains(q) ||
                e.tomorrowPriority.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) } ||
                e.dateKey.contains(q)
        }
    }

    val last14Days = remember { DateUtils.lastNDaysKeys(14).reversed() }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("journal_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                        }
                        Column {
                            Text(s.journal, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                            Text("Private reflection — never shared publicly", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                    }
                    Surface(shape = CircleShape, color = c.primarySoft) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Private", tint = c.primaryText, modifier = Modifier.size(13.dp))
                            Text("Private", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                        }
                    }
                }
            }

            // Recent Calendar Date Selector Strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(last14Days) { dKey ->
                        val selected = dKey == selectedDateKey
                        val hasEntry = entryByDate.containsKey(dKey)
                        Surface(
                            onClick = { selectedDateKey = dKey },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) c.primary else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) c.primary else if (hasEntry) c.primary.copy(alpha = 0.4f) else c.outlineSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dKey.takeLast(5),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                                    color = if (selected) c.onPrimary else c.onSurface
                                )
                                if (hasEntry) {
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.onPrimary else c.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Guided Reflection Editor Card
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateUtils.formatShortDateHeader(selectedDateKey),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.onSurface
                        )
                        if (activeEntry != null) {
                            TextButton(onClick = { ecosystemViewModel.deleteJournalEntry(selectedDateKey) }) {
                                Text("Delete", color = c.error)
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Mood (Optional)", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(JournalMood.entries) { m ->
                            val isSel = selectedMood == m.name
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedMood = if (isSel) "" else m.name },
                                label = { Text("${m.emoji} ${m.label}") }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reflection,
                        onValueChange = { if (it.length <= 2000) reflection = it },
                        label = { Text("Daily reflection") },
                        placeholder = { Text("How did today feel overall?") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("journal_reflection_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = learnedToday,
                        onValueChange = { if (it.length <= 600) learnedToday = it },
                        label = { Text("What I learned today") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wentWell,
                        onValueChange = { if (it.length <= 600) wentWell = it },
                        label = { Text("What went well") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = couldImprove,
                        onValueChange = { if (it.length <= 600) couldImprove = it },
                        label = { Text("What I can improve") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tomorrowPriority,
                        onValueChange = { if (it.length <= 300) tomorrowPriority = it },
                        label = { Text("Tomorrow's #1 priority") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text("Tags (comma-separated)") },
                        placeholder = { Text("focus, coding, gratitude") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    val hasAnyText = reflection.isNotBlank() || learnedToday.isNotBlank() ||
                        wentWell.isNotBlank() || couldImprove.isNotBlank() || tomorrowPriority.isNotBlank()
                    Button(
                        onClick = {
                            val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(8)
                            ecosystemViewModel.saveJournalEntry(
                                dateKey = selectedDateKey,
                                reflection = reflection.trim(),
                                learnedToday = learnedToday.trim(),
                                wentWell = wentWell.trim(),
                                couldImprove = couldImprove.trim(),
                                tomorrowPriority = tomorrowPriority.trim(),
                                mood = selectedMood,
                                tags = tags
                            )
                        },
                        enabled = hasAnyText,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_journal_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Private Entry", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Search & Past Entries
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search reflections, takeaways, or tags…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("journal_search_input")
                )
            }

            if (filteredHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "PAST ENTRIES (${filteredHistory.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceMuted
                    )
                }
                items(filteredHistory, key = { it.dateKey }) { entry ->
                    val moodObj = JournalMood.fromRaw(entry.mood)
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selectedDateKey = entry.dateKey }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateUtils.formatShortDateHeader(entry.dateKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = c.onSurface
                            )
                            if (moodObj != null) {
                                Text("${moodObj.emoji} ${moodObj.label}", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                            }
                        }
                        val preview = entry.reflection.ifBlank { entry.learnedToday.ifBlank { entry.wentWell } }
                        if (preview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(preview, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (entry.tags.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(entry.tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
                        }
                    }
                }
            }
        }
    }
}

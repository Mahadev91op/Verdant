package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.KnowledgeNote
import com.example.data.NoteCategory
import com.example.ui.components.VerdantCard
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel
import com.example.ui.viewmodel.NotesPaginationState

@Composable
fun NotesVaultScreen(
    notesState: NotesPaginationState,
    ecosystemViewModel: EcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings

    LaunchedEffect(Unit) {
        ecosystemViewModel.ensureNotesLoaded()
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<NoteCategory?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<KnowledgeNote?>(null) }

    val visibleNotes = remember(notesState.notes, searchQuery, selectedCategory, favoritesOnly) {
        val q = searchQuery.trim().lowercase()
        notesState.notes
            .filter { note ->
                (selectedCategory == null || NoteCategory.fromRaw(note.category) == selectedCategory) &&
                    (!favoritesOnly || note.favorite) &&
                    (q.isEmpty() || note.title.lowercase().contains(q) || note.content.lowercase().contains(q) || note.tags.any { it.lowercase().contains(q) })
            }
            .sortedByDescending { it.pinned }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("notes_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                        }
                        Column {
                            Text(s.notesVault, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                            Text("Private personal notes, book highlights & ideas", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                    }
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Starred") },
                        leadingIcon = {
                            Icon(
                                if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search title, content, or #tags…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("notes_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                    }
                    items(NoteCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (notesState.error != null) {
                item {
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Text(notesState.error, color = c.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { ecosystemViewModel.refreshNotes() }) { Text(s.retry) }
                    }
                }
            }

            if (notesState.isLoading && notesState.notes.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = c.primary)
                    }
                }
            } else if (visibleNotes.isEmpty()) {
                item {
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                            Text("Your Knowledge Vault is ready", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text("Capture quick study notes, coding snippets, book insights, and ideas in one searchable vault.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                            Button(
                                onClick = { editingNote = null; showEditor = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create First Note")
                            }
                        }
                    }
                }
            } else {
                items(visibleNotes, key = { it.id }) { note ->
                    NoteVaultCard(
                        note = note,
                        onOpen = { editingNote = note; showEditor = true },
                        onTogglePin = {
                            ecosystemViewModel.saveNote(
                                note.id, note.title, note.content, NoteCategory.fromRaw(note.category),
                                note.tags, !note.pinned, note.favorite
                            )
                        },
                        onToggleFavorite = {
                            ecosystemViewModel.saveNote(
                                note.id, note.title, note.content, NoteCategory.fromRaw(note.category),
                                note.tags, note.pinned, !note.favorite
                            )
                        },
                        onDelete = { ecosystemViewModel.deleteNote(note.id) }
                    )
                }

                if (notesState.hasMore) {
                    item {
                        OutlinedButton(
                            onClick = { ecosystemViewModel.loadMoreNotes() },
                            enabled = !notesState.isLoading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("notes_load_more_button")
                        ) {
                            if (notesState.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Load More Notes")
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editingNote = null; showEditor = true },
            shape = CircleShape,
            containerColor = c.primary,
            contentColor = c.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_note_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "New Note")
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            existing = editingNote,
            onDismiss = { showEditor = false },
            onSave = { title, content, cat, tags, pinned, fav ->
                ecosystemViewModel.saveNote(editingNote?.id, title, content, cat, tags, pinned, fav)
                showEditor = false
            }
        )
    }
}

@Composable
private fun NoteVaultCard(
    note: KnowledgeNote,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    val cat = NoteCategory.fromRaw(note.category)
    VerdantCard(
        modifier = Modifier.fillMaxWidth().testTag("note_card_${note.id}"),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = c.primarySoft) {
                    Text(cat.label, style = MaterialTheme.typography.labelSmall, color = c.primaryText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
                if (note.pinned) {
                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = c.tertiaryText, modifier = Modifier.size(15.dp))
                }
            }
            Row {
                IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "Pin note",
                        tint = if (note.pinned) c.tertiaryText else c.onSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (note.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite note",
                        tint = if (note.favorite) c.tertiary else c.onSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = c.error, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(note.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (note.content.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(note.content, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (note.tags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(note.tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
        }
    }
}

@Composable
private fun NoteEditorDialog(
    existing: KnowledgeNote?,
    onDismiss: () -> Unit,
    onSave: (String, String, NoteCategory, List<String>, Boolean, Boolean) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var content by remember { mutableStateOf(existing?.content ?: "") }
    var category by remember { mutableStateOf(NoteCategory.fromRaw(existing?.category ?: NoteCategory.QUICK.name)) }
    var tagsStr by remember { mutableStateOf(existing?.tags?.joinToString(", ") ?: "") }
    var pinned by remember { mutableStateOf(existing?.pinned ?: false) }
    var favorite by remember { mutableStateOf(existing?.favorite ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Note" else "Edit Note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NoteCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 6000) content = it },
                    label = { Text("Content") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                )
                OutlinedTextField(
                    value = tagsStr,
                    onValueChange = { tagsStr = it },
                    label = { Text("Tags (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(selected = pinned, onClick = { pinned = !pinned }, label = { Text("Pinned") })
                    FilterChip(selected = favorite, onClick = { favorite = !favorite }, label = { Text("Favorite") })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tags = tagsStr.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(8)
                    if (title.isNotBlank()) onSave(title.trim(), content.trim(), category, tags, pinned, favorite)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_note_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

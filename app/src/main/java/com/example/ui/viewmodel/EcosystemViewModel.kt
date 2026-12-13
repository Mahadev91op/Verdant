package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class NotesPaginationState(
    val notes: List<KnowledgeNote> = emptyList(),
    val isLoading: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
    val initialized: Boolean = false
)

/**
 * Modular ViewModel for Verdant Ecosystem modules:
 * Goals & Milestones, Skills, Private Daily Journal, Paginated Knowledge Vault Notes,
 * Smart Routine Builder, Idempotent Achievements, Garden Decorations, and Backup/Restore.
 */
class EcosystemViewModel(
    private val repository: EcosystemRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "EcosystemVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val goalsState: StateFlow<UiState<List<Goal>>> =
        repository.observeGoals(currentUserId).toUiStateFlow("goals")

    val skillsState: StateFlow<UiState<List<Skill>>> =
        repository.observeSkills(currentUserId).toUiStateFlow("skills")

    val journalState: StateFlow<UiState<List<JournalEntry>>> =
        repository.observeJournalEntries(currentUserId).toUiStateFlow("journal")

    val routinesState: StateFlow<UiState<List<Routine>>> =
        repository.observeRoutines(currentUserId).toUiStateFlow("routines")

    val achievementsState: StateFlow<UiState<List<AchievementRecord>>> =
        repository.observeAchievements(currentUserId).toUiStateFlow("achievements")

    private val _notesState = MutableStateFlow(NotesPaginationState())
    val notesState: StateFlow<NotesPaginationState> = _notesState.asStateFlow()
    private var lastNoteDoc: DocumentSnapshot? = null

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    // --- GOALS ---

    fun saveGoal(
        existingGoalId: String?,
        title: String,
        description: String,
        category: GoalCategory,
        priority: TaskPriority,
        startDate: String,
        targetDate: String,
        milestones: List<GoalMilestone>,
        archived: Boolean = false,
        completed: Boolean = false,
        rewarded: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveGoal(
                currentUserId, existingGoalId, title, description, category, priority,
                startDate, targetDate, milestones, archived, completed, rewarded
            ).onSuccess {
                _feedbackMessage.value = if (existingGoalId == null) "Goal created!" else "Goal updated"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to save goal"
            }
        }
    }

    fun toggleGoalMilestone(goal: Goal, milestoneId: String) {
        viewModelScope.launch {
            repository.toggleGoalMilestone(currentUserId, goal, milestoneId)
                .onSuccess { goalCompletedNow ->
                    if (goalCompletedNow) {
                        _feedbackMessage.value = "Goal completed! +50 XP • +15 Coins"
                    }
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update milestone" }
        }
    }

    fun archiveGoal(goalId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.archiveGoal(currentUserId, goalId, archived)
                .onSuccess { _feedbackMessage.value = if (archived) "Goal archived" else "Goal restored" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not archive goal" }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goalId)
                .onSuccess { _feedbackMessage.value = "Goal deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete goal" }
        }
    }

    // --- SKILLS ---

    fun saveSkill(
        existingSkillId: String?,
        name: String,
        category: String,
        currentLevel: SkillLevel,
        targetLevel: SkillLevel,
        learningMinutes: Long,
        practiceCount: Long,
        resources: List<String>,
        milestones: List<SkillMilestone>,
        projects: List<String>,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveSkill(
                currentUserId, existingSkillId, name, category, currentLevel, targetLevel,
                learningMinutes, practiceCount, resources, milestones, projects, notes
            ).onSuccess {
                _feedbackMessage.value = if (existingSkillId == null) "Skill added!" else "Skill updated"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save skill"
            }
        }
    }

    fun logSkillPractice(skill: Skill, minutes: Long) {
        viewModelScope.launch {
            repository.logSkillPractice(currentUserId, skill, minutes)
                .onSuccess { _feedbackMessage.value = "Logged ${minutes}m practice on ${skill.name}" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not log practice" }
        }
    }

    fun deleteSkill(skillId: String) {
        viewModelScope.launch {
            repository.deleteSkill(currentUserId, skillId)
                .onSuccess { _feedbackMessage.value = "Skill deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete skill" }
        }
    }

    // --- PRIVATE JOURNAL ---

    fun saveJournalEntry(
        dateKey: String,
        reflection: String,
        learnedToday: String,
        wentWell: String,
        couldImprove: String,
        tomorrowPriority: String,
        mood: String,
        tags: List<String>
    ) {
        viewModelScope.launch {
            repository.saveJournalEntry(
                currentUserId, dateKey, reflection, learnedToday, wentWell,
                couldImprove, tomorrowPriority, mood, tags
            ).onSuccess {
                _feedbackMessage.value = "Private journal entry saved"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save journal entry"
            }
        }
    }

    fun deleteJournalEntry(dateKey: String) {
        viewModelScope.launch {
            repository.deleteJournalEntry(currentUserId, dateKey)
                .onSuccess { _feedbackMessage.value = "Journal entry deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete entry" }
        }
    }

    // --- PAGINATED KNOWLEDGE VAULT NOTES ---

    fun ensureNotesLoaded() {
        if (!_notesState.value.initialized && !_notesState.value.isLoading) {
            refreshNotes()
        }
    }

    fun refreshNotes() {
        lastNoteDoc = null
        _notesState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchNotesPage(currentUserId, pageSize = 20L, startAfterDoc = null)
                .onSuccess { page ->
                    lastNoteDoc = page.lastSnapshot
                    _notesState.value = NotesPaginationState(
                        notes = page.notes,
                        isLoading = false,
                        hasMore = page.hasMore,
                        error = null,
                        initialized = true
                    )
                }
                .onFailure { err ->
                    _notesState.update {
                        it.copy(isLoading = false, error = err.localizedMessage ?: "Failed to load notes", initialized = true)
                    }
                }
        }
    }

    fun loadMoreNotes() {
        val current = _notesState.value
        if (current.isLoading || !current.hasMore || lastNoteDoc == null) return
        _notesState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            repository.fetchNotesPage(currentUserId, pageSize = 20L, startAfterDoc = lastNoteDoc)
                .onSuccess { page ->
                    lastNoteDoc = page.lastSnapshot
                    val combined = (current.notes + page.notes).distinctBy { it.id }
                    _notesState.value = current.copy(
                        notes = combined,
                        isLoading = false,
                        hasMore = page.hasMore,
                        error = null
                    )
                }
                .onFailure { err ->
                    _notesState.update {
                        it.copy(isLoading = false, error = err.localizedMessage ?: "Failed to load more notes")
                    }
                }
        }
    }

    fun saveNote(
        existingNoteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        tags: List<String>,
        pinned: Boolean,
        favorite: Boolean
    ) {
        viewModelScope.launch {
            repository.saveNote(currentUserId, existingNoteId, title, content, category, tags, pinned, favorite)
                .onSuccess {
                    _feedbackMessage.value = if (existingNoteId == null) "Note saved to Vault" else "Note updated"
                    refreshNotes()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not save note" }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(currentUserId, noteId)
                .onSuccess {
                    _notesState.update { it.copy(notes = it.notes.filterNot { n -> n.id == noteId }) }
                    _feedbackMessage.value = "Note deleted"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete note" }
        }
    }

    // --- SMART ROUTINES ---

    fun saveRoutine(
        existingRoutineId: String?,
        name: String,
        slot: RoutineSlot,
        startMinutes: Long,
        endMinutes: Long,
        repeatDays: List<Long>,
        steps: List<String>,
        reminderEnabled: Boolean,
        paused: Boolean,
        existingCompletedDates: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            repository.saveRoutine(
                currentUserId, existingRoutineId, name, slot, startMinutes, endMinutes,
                repeatDays, steps, reminderEnabled, paused, existingCompletedDates
            ).onSuccess {
                _feedbackMessage.value = if (existingRoutineId == null) "Routine created!" else "Routine updated"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save routine"
            }
        }
    }

    fun toggleRoutinePause(routine: Routine) {
        viewModelScope.launch {
            repository.toggleRoutinePause(currentUserId, routine)
                .onSuccess {
                    _feedbackMessage.value = if (routine.paused) "${routine.name} resumed" else "${routine.name} paused (history kept)"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update routine" }
        }
    }

    fun toggleRoutineCompletedToday(routine: Routine) {
        viewModelScope.launch {
            repository.toggleRoutineCompletionToday(currentUserId, routine)
                .onSuccess { done ->
                    if (done) _feedbackMessage.value = "${routine.name} done! +15 XP • +2 Drops"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update routine" }
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            repository.deleteRoutine(currentUserId, routineId)
                .onSuccess { _feedbackMessage.value = "Routine deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete routine" }
        }
    }

    // --- ACHIEVEMENTS ---

    fun claimAchievement(definition: AchievementDefinition) {
        viewModelScope.launch {
            repository.claimAchievement(currentUserId, definition)
                .onSuccess {
                    _feedbackMessage.value = "Claimed \"${definition.title}\"! +${definition.xpReward} XP • +${definition.coinReward} Coins"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Already claimed" }
        }
    }

    // --- GARDEN DECORATIONS ---

    fun unlockDecoration(deco: GardenDecoration, profile: UserProfile) {
        viewModelScope.launch {
            repository.unlockDecoration(currentUserId, deco, profile)
                .onSuccess { _feedbackMessage.value = "Unlocked ${deco.displayName}!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Not enough coins" }
        }
    }

    fun toggleDecorationPlacement(deco: GardenDecoration, profile: UserProfile) {
        viewModelScope.launch {
            repository.togglePlacedDecoration(currentUserId, deco, profile)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update garden" }
        }
    }

    // --- BACKUP / RESTORE / DATA DELETION ---

    suspend fun fetchAllNotesForBackup(): List<KnowledgeNote> {
        return runCatching { repository.fetchAllNotesForBackup(currentUserId) }.getOrDefault(emptyList())
    }

    fun restoreBackup(bundle: VerdantBackupBundle, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            repository.restoreBackup(currentUserId, bundle)
                .onSuccess { count ->
                    _feedbackMessage.value = "Restored $count records from backup!"
                    refreshNotes()
                    onDone(count)
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Restore failed" }
        }
    }

    fun deletePersonalData(includeProfileAndLeaderboard: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAllUserData(currentUserId, includeProfileAndLeaderboard)
                .onSuccess {
                    _feedbackMessage.value = "Personal data deleted from Firestore"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete data" }
        }
    }
}

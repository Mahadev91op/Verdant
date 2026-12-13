package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class StudyViewModel(
    private val repository: StudyRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "StudyVM"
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

    val subjectsState: StateFlow<UiState<List<StudySubject>>> =
        repository.observeSubjects(currentUserId).toUiStateFlow("studySubjects")

    val topicsState: StateFlow<UiState<List<StudyTopic>>> =
        repository.observeTopics(currentUserId).toUiStateFlow("studyTopics")

    val goalsState: StateFlow<UiState<List<StudyGoal>>> =
        repository.observeStudyGoals(currentUserId).toUiStateFlow("studyGoals")

    val remindersState: StateFlow<UiState<List<StudyReminder>>> =
        repository.observeStudyReminders(currentUserId).toUiStateFlow("studyReminders")

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    fun saveSubject(
        existingId: String?,
        title: String,
        description: String,
        icon: StudySubjectIcon,
        colorHex: Long,
        learningGoal: String = "",
        targetDate: String = "",
        sortOrder: Long = 0L,
        pinned: Boolean = false,
        archived: Boolean = false,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveSubject(
                currentUserId, existingId, title, description, icon, colorHex,
                learningGoal, targetDate, sortOrder, pinned, archived
            ).onSuccess { id ->
                _feedbackMessage.value = if (existingId == null) "Subject \"$title\" added!" else "Subject updated"
                onCreated(id)
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save subject"
            }
        }
    }

    fun toggleSubjectPin(subject: StudySubject) {
        saveSubject(
            existingId = subject.id,
            title = subject.title,
            description = subject.description,
            icon = StudySubjectIcon.fromRaw(subject.icon),
            colorHex = subject.colorHex,
            learningGoal = subject.learningGoal,
            targetDate = subject.targetDate,
            sortOrder = subject.sortOrder,
            pinned = !subject.pinned,
            archived = subject.isArchived
        )
    }

    fun toggleSubjectArchive(subject: StudySubject) {
        saveSubject(
            existingId = subject.id,
            title = subject.title,
            description = subject.description,
            icon = StudySubjectIcon.fromRaw(subject.icon),
            colorHex = subject.colorHex,
            learningGoal = subject.learningGoal,
            targetDate = subject.targetDate,
            sortOrder = subject.sortOrder,
            pinned = subject.pinned,
            archived = !subject.isArchived
        )
    }

    fun moveSubject(first: StudySubject, second: StudySubject) {
        viewModelScope.launch {
            repository.swapSubjectOrder(currentUserId, first, second)
        }
    }

    fun deleteSubject(subjectId: String, deleteTopicsAndGoals: Boolean = true) {
        viewModelScope.launch {
            repository.deleteSubjectSafely(currentUserId, subjectId, deleteTopicsAndGoals)
                .onSuccess { _feedbackMessage.value = "Subject deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete subject" }
        }
    }

    fun saveTopic(
        existingId: String?,
        subjectId: String,
        parentTopicId: String?,
        kind: StudyTopicKind,
        title: String,
        description: String = "",
        resourceUrl: String = "",
        sortOrder: Long = 0L,
        completed: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveTopic(
                currentUserId, existingId, subjectId, parentTopicId, kind, title,
                description, resourceUrl, sortOrder, completed
            ).onSuccess {
                _feedbackMessage.value = if (existingId == null) "${kind.label} added" else "${kind.label} updated"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save topic"
            }
        }
    }

    fun toggleTopic(topic: StudyTopic) {
        viewModelScope.launch {
            repository.toggleTopicStatus(currentUserId, topic)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update topic" }
        }
    }

    fun deleteTopic(topicId: String) {
        viewModelScope.launch {
            repository.deleteTopic(currentUserId, topicId)
                .onSuccess { _feedbackMessage.value = "Removed" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete topic" }
        }
    }

    fun saveStudyGoal(
        existingId: String?,
        subjectId: String?,
        title: String,
        goalType: StudyGoalType,
        target: Long,
        currentProgress: Long,
        unit: StudyGoalUnit,
        customUnitLabel: String = "",
        startDate: String = DateUtils.todayDateKey(),
        targetDate: String = "",
        rewarded: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveStudyGoal(
                currentUserId, existingId, subjectId, title, goalType, target,
                currentProgress, unit, customUnitLabel, startDate, targetDate, rewarded
            ).onSuccess { rewardedNow ->
                _feedbackMessage.value = if (rewardedNow) {
                    "Study goal completed! +35 XP • +10 Coins"
                } else if (existingId == null) {
                    "Study goal created!"
                } else {
                    "Study goal updated"
                }
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save study goal"
            }
        }
    }

    fun deleteStudyGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteStudyGoal(currentUserId, goalId)
                .onSuccess { _feedbackMessage.value = "Study goal deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete study goal" }
        }
    }

    fun saveStudyReminder(
        existingId: String?,
        subjectId: String?,
        title: String,
        reminderType: StudyReminderType,
        scheduleTime: String,
        daysOfWeek: List<Long>,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            repository.saveStudyReminder(
                currentUserId, existingId, subjectId, title, reminderType, scheduleTime, daysOfWeek, enabled
            ).onSuccess {
                _feedbackMessage.value = if (existingId == null) "Study reminder saved" else "Reminder updated"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not save reminder"
            }
        }
    }

    fun toggleStudyReminder(reminder: StudyReminder) {
        viewModelScope.launch {
            repository.toggleStudyReminder(currentUserId, reminder)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update reminder" }
        }
    }

    fun deleteStudyReminder(reminderId: String) {
        viewModelScope.launch {
            repository.deleteStudyReminder(currentUserId, reminderId)
                .onSuccess { _feedbackMessage.value = "Reminder deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete reminder" }
        }
    }
}

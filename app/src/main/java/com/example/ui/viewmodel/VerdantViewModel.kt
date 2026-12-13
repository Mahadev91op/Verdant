package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudyTimerState(
    val mode: StudyMode = StudyMode.POMODORO,
    val subject: String = "",
    val subjectId: String = "",
    val topicId: String = "",
    val topicTitle: String = "",
    val sessionNotes: String = "",
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val isBreakPhase: Boolean = false,
    val sessionIndex: Int = 1,
    val isRunning: Boolean = false,
    val remainingSeconds: Long = 25 * 60L,
    val stopwatchElapsedSeconds: Long = 0L,
    val startedAtEpochMs: Long? = null,
    val accumulatedSecondsBeforeRun: Long = 0L,
    val sessionToken: String = ""
)

sealed interface UidSearchUiState {
    data object Idle : UidSearchUiState
    data object Searching : UidSearchUiState
    data class Found(val profile: PublicUidProfile) : UidSearchUiState
    data class NotFound(val query: String) : UidSearchUiState
    data class Error(val message: String) : UidSearchUiState
}

class VerdantViewModel(
    private val repository: VerdantRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?,
    private val initialPhotoUrl: String?,
    private val timerStore: TimerPersistenceStore? = null,
    private val localOfflineStore: LocalOfflineStore? = null,
    private val connectivityFlow: Flow<Boolean> = flowOf(true)
) : ViewModel() {

    private companion object {
        const val TAG = "VerdantVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val tasksState: StateFlow<UiState<List<DailyTask>>> =
        repository.observeTasks(currentUserId).toUiStateFlow("tasks")

    val habitsState: StateFlow<UiState<List<Habit>>> =
        repository.observeHabits(currentUserId).toUiStateFlow("habits")

    val habitLogsState: StateFlow<UiState<List<HabitLog>>> =
        repository.observeHabitLogs(currentUserId).toUiStateFlow("habitLogs")

    val eventsState: StateFlow<UiState<List<CalendarEvent>>> =
        repository.observeEvents(currentUserId).toUiStateFlow("events")

    val studySessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeStudySessions(currentUserId).toUiStateFlow("studySessions")

    val gardenPlotsState: StateFlow<UiState<List<GardenPlot>>> =
        repository.observeGardenPlots(currentUserId).toUiStateFlow("gardenPlots")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId).toUiStateFlow("leaderboard")

    val ledgerState: StateFlow<UiState<List<LedgerTransaction>>> =
        repository.observeLedger(currentUserId).toUiStateFlow("ledger")

    val todayMissionRecordState: StateFlow<UiState<DailyMissionRecord?>> =
        repository.observeMissionsForDate(currentUserId, DateUtils.todayDateKey())
            .toUiStateFlow("missions")

    private val _isManualSyncing = MutableStateFlow(false)
    private val _syncError = MutableStateFlow<String?>(null)
    private val _syncRetryAttempt = MutableStateFlow(0)
    private val _estimatedCacheKb = MutableStateFlow(0L)
    private val _deviceId = MutableStateFlow("")
    private val _hasPendingWrites = repository.observePendingWrites(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    private val _isOnline = connectivityFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)
    private val _lastSyncedEpochMs = (localOfflineStore?.lastSyncedEpochMs ?: flowOf(0L))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0L)

    val syncStatus: StateFlow<SyncStatusSnapshot> = combine(
        _isOnline,
        _hasPendingWrites,
        _isManualSyncing,
        _syncError,
        _lastSyncedEpochMs
    ) { online, hasPending, manualSyncing, err, lastSynced ->
        val pendingCount = if (hasPending) 1 else 0
        SyncStatusSnapshot(
            state = SyncPolicy.deriveState(
                isLocalOnlyMode = false,
                isOnline = online,
                isManualSyncing = manualSyncing,
                pendingWritesCount = pendingCount,
                lastError = err
            ),
            isOnline = online,
            isLocalOnlyMode = false,
            pendingWritesCount = pendingCount,
            lastSyncedEpochMs = lastSynced,
            lastError = err,
            retryAttempt = _syncRetryAttempt.value,
            deviceId = _deviceId.value,
            estimatedCacheKb = _estimatedCacheKb.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = SyncStatusSnapshot()
    )

    private val _uidSearchState = MutableStateFlow<UidSearchUiState>(UidSearchUiState.Idle)
    val uidSearchState: StateFlow<UidSearchUiState> = _uidSearchState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _showDailyRewardDialog = MutableStateFlow(false)
    val showDailyRewardDialog: StateFlow<Boolean> = _showDailyRewardDialog.asStateFlow()
    private val _isClaimingDailyReward = MutableStateFlow(false)
    val isClaimingDailyReward: StateFlow<Boolean> = _isClaimingDailyReward.asStateFlow()
    private val _localDailyClaimedDate = MutableStateFlow("")
    private val _localDailyDismissedDate = MutableStateFlow("")
    private val _dailyPrefsLoaded = MutableStateFlow(localOfflineStore == null)
    private var dailyRewardDismissedThisSession = false

    val isDailyRewardClaimedToday: StateFlow<Boolean> = combine(
        profileState,
        _localDailyClaimedDate
    ) { state, localClaimed ->
        val today = DateUtils.todayDateKey()
        val profile = (state as? UiState.Success)?.data
        (profile?.lastCheckInDate == today) || (localClaimed == today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _timerCompletedEvent = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 2)
    val timerCompletedEvent: SharedFlow<Pair<String, Long>> = _timerCompletedEvent.asSharedFlow()

    private val _timerState = MutableStateFlow(StudyTimerState())
    val timerState: StateFlow<StudyTimerState> = _timerState.asStateFlow()
    private var timerJob: Job? = null
    private val completedTokens = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            localOfflineStore?.let { store ->
                _deviceId.value = store.getOrCreateDeviceId()
                _estimatedCacheKb.value = store.estimateAppCacheKb()
            }
            repository.ensureUserInitialized(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            ).onSuccess {
                localOfflineStore?.recordSuccessfulSync()
                // If user previously used Local-Only Offline Personal Mode, merge safely once
                val store = localOfflineStore
                if (store != null) {
                    val bundle = store.loadBundle()
                    val hasLocalWork = bundle.tasks.isNotEmpty() || bundle.habits.isNotEmpty() || bundle.studySessions.isNotEmpty()
                    if (hasLocalWork && bundle.mergedToCloudUid != currentUserId) {
                        repository.mergeLocalOfflineBundleToCloud(currentUserId, bundle)
                            .onSuccess { mergedCount ->
                                store.saveBundle(bundle.copy(mergedToCloudUid = currentUserId))
                                store.setLocalOnlyMode(false)
                                if (mergedCount > 0) {
                                    _feedbackMessage.value = "Merged $mergedCount offline items into your cloud account!"
                                }
                            }
                    }
                }
            }.onFailure { err ->
                _syncError.value = err.localizedMessage
                _feedbackMessage.value = err.localizedMessage ?: "Working offline — changes will sync automatically"
            }
        }
        // Automatically flush pending writes with exponential backoff when connectivity returns
        viewModelScope.launch {
            _isOnline.collect { online ->
                if (online && (_hasPendingWrites.value || _syncError.value != null)) {
                    syncNow(silent = true)
                }
            }
        }
        // Restore active Study Timer session from DataStore if the app restarted
        viewModelScope.launch {
            restorePersistedTimerIfAny()
        }
        // Load persisted local daily-reward state before evaluating auto-prompt
        viewModelScope.launch {
            localOfflineStore?.let { store ->
                _localDailyClaimedDate.value = store.getDailyRewardClaimedDate(currentUserId)
                _localDailyDismissedDate.value = store.getDailyRewardDismissedDate(currentUserId)
            }
            _dailyPrefsLoaded.value = true
        }
        // Automatically trigger Daily Check-In modal at most once per calendar day
        viewModelScope.launch {
            combine(
                profileState,
                _dailyPrefsLoaded,
                _localDailyClaimedDate,
                _localDailyDismissedDate
            ) { state, prefsLoaded, localClaimed, localDismissed ->
                Triple(state, prefsLoaded, localClaimed to localDismissed)
            }.collect { (state, prefsLoaded, localDates) ->
                if (!prefsLoaded) return@collect
                val profile = (state as? UiState.Success)?.data ?: return@collect
                val today = DateUtils.todayDateKey()
                val (localClaimed, localDismissed) = localDates
                if (profile.lastCheckInDate == today) {
                    if (localClaimed != today) {
                        _localDailyClaimedDate.value = today
                        localOfflineStore?.recordDailyRewardClaimed(currentUserId, today)
                    }
                    _showDailyRewardDialog.value = false
                } else if (!dailyRewardDismissedThisSession && localClaimed != today && localDismissed != today) {
                    _showDailyRewardDialog.value = true
                }
            }
        }
    }

    private suspend fun restorePersistedTimerIfAny() {
        val snap = timerStore?.loadForUser(currentUserId) ?: return
        val mode = StudyMode.fromRaw(snap.modeName)
        val now = System.currentTimeMillis()
        val extraElapsed = if (snap.isRunning && snap.startedAtEpochMs > 0L) {
            ((now - snap.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
        } else 0L
        val totalElapsed = snap.accumulatedSeconds + extraElapsed
        val targetSec = (if (snap.isBreakPhase) snap.breakMinutes else snap.focusMinutes) * 60L

        if ((mode == StudyMode.POMODORO || mode == StudyMode.CUSTOM) && snap.isRunning && totalElapsed >= targetSec) {
            // Focus block finished while the app was closed/backgrounded — complete once via token
            val restored = StudyTimerState(
                mode = mode,
                subject = snap.subject,
                subjectId = snap.subjectId,
                topicId = snap.topicId,
                topicTitle = snap.topicTitle,
                sessionNotes = snap.notes,
                pomodoroFocusMinutes = snap.focusMinutes,
                pomodoroBreakMinutes = snap.breakMinutes,
                isBreakPhase = snap.isBreakPhase,
                sessionIndex = snap.sessionIndex,
                isRunning = false,
                remainingSeconds = 0L,
                sessionToken = snap.sessionToken
            )
            completeCountdownPhase(restored)
        } else {
            val remaining = (targetSec - totalElapsed).coerceAtLeast(0L)
            _timerState.value = StudyTimerState(
                mode = mode,
                subject = snap.subject,
                subjectId = snap.subjectId,
                topicId = snap.topicId,
                topicTitle = snap.topicTitle,
                sessionNotes = snap.notes,
                pomodoroFocusMinutes = snap.focusMinutes,
                pomodoroBreakMinutes = snap.breakMinutes,
                isBreakPhase = snap.isBreakPhase,
                sessionIndex = snap.sessionIndex,
                isRunning = snap.isRunning,
                remainingSeconds = remaining,
                stopwatchElapsedSeconds = totalElapsed,
                startedAtEpochMs = if (snap.isRunning) now else null,
                accumulatedSecondsBeforeRun = totalElapsed,
                sessionToken = snap.sessionToken
            )
            if (snap.isRunning) {
                launchTickerLoop()
            }
        }
    }

    private fun persistTimerState(state: StudyTimerState) {
        val store = timerStore ?: return
        viewModelScope.launch {
            if (!state.isRunning && state.accumulatedSecondsBeforeRun <= 0L) {
                store.clear()
            } else {
                store.save(
                    PersistedTimerSnapshot(
                        userId = currentUserId,
                        modeName = state.mode.name,
                        subject = state.subject,
                        subjectId = state.subjectId,
                        topicId = state.topicId,
                        topicTitle = state.topicTitle,
                        notes = state.sessionNotes,
                        focusMinutes = state.pomodoroFocusMinutes,
                        breakMinutes = state.pomodoroBreakMinutes,
                        isBreakPhase = state.isBreakPhase,
                        sessionIndex = state.sessionIndex,
                        isRunning = state.isRunning,
                        startedAtEpochMs = state.startedAtEpochMs ?: 0L,
                        accumulatedSeconds = state.accumulatedSecondsBeforeRun,
                        sessionToken = state.sessionToken
                    )
                )
            }
        }
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    fun openDailyRewardDialog() {
        val today = DateUtils.todayDateKey()
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile?.lastCheckInDate == today || _localDailyClaimedDate.value == today) {
            _feedbackMessage.value = "Today's daily reward has already been claimed!"
            return
        }
        _showDailyRewardDialog.value = true
    }

    fun dismissDailyRewardDialog() {
        val today = DateUtils.todayDateKey()
        dailyRewardDismissedThisSession = true
        _localDailyDismissedDate.value = today
        _showDailyRewardDialog.value = false
        viewModelScope.launch {
            localOfflineStore?.recordDailyRewardDismissed(currentUserId, today)
        }
    }

    fun claimDailyReward(onSuccess: (DailyRewardTier) -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val today = DateUtils.todayDateKey()
        if (profile.lastCheckInDate == today || _localDailyClaimedDate.value == today) {
            dailyRewardDismissedThisSession = true
            _showDailyRewardDialog.value = false
            _feedbackMessage.value = "Today's daily reward has already been claimed!"
            return
        }
        if (_isClaimingDailyReward.value) return
        _isClaimingDailyReward.value = true
        viewModelScope.launch {
            try {
                repository.claimDailyCheckIn(currentUserId, profile)
                    .onSuccess { tier ->
                        dailyRewardDismissedThisSession = true
                        _localDailyClaimedDate.value = today
                        _localDailyDismissedDate.value = today
                        localOfflineStore?.recordDailyRewardClaimed(currentUserId, today)
                        _showDailyRewardDialog.value = false
                        val bonus = buildString {
                            append("Day ${tier.day} claimed! +${tier.xp} XP, +${tier.drops} Drops")
                            if (tier.coins > 0) append(", +${tier.coins} Coins")
                            if (tier.freezeTokens > 0) append(", +${tier.freezeTokens} Streak Freeze")
                        }
                        _feedbackMessage.value = bonus
                        onSuccess(tier)
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Could not claim daily reward"
                        if (msg.contains("already claimed", ignoreCase = true)) {
                            dailyRewardDismissedThisSession = true
                            _localDailyClaimedDate.value = today
                            localOfflineStore?.recordDailyRewardClaimed(currentUserId, today)
                            _showDailyRewardDialog.value = false
                        }
                        _feedbackMessage.value = msg
                    }
            } finally {
                _isClaimingDailyReward.value = false
            }
        }
    }

    // --- TASKS ---

    fun addTask(
        title: String,
        timeBlock: TimeBlock,
        dueTime: String,
        priority: TaskPriority,
        reminderEnabled: Boolean,
        dateKey: String = DateUtils.todayDateKey(),
        goalId: String? = null
    ) {
        viewModelScope.launch {
            repository.addTask(currentUserId, title, timeBlock, dueTime, dateKey, priority, reminderEnabled, goalId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not add task" }
        }
    }

    fun updateTask(
        taskId: String,
        title: String,
        timeBlock: TimeBlock,
        dueTime: String,
        priority: TaskPriority,
        reminderEnabled: Boolean,
        goalId: String? = null
    ) {
        viewModelScope.launch {
            repository.updateTask(currentUserId, taskId, title, timeBlock, dueTime, priority, reminderEnabled, goalId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update task" }
        }
    }

    fun toggleTask(task: DailyTask, onReward: () -> Unit = {}) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, task)
                .onSuccess { awarded ->
                    if (awarded) {
                        _feedbackMessage.value = "+10 Sunlight XP • +1 Water Drop"
                        onReward()
                    }
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update task" }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete task" }
        }
    }

    // --- HABITS ---

    fun addHabit(
        title: String,
        habitType: HabitType,
        targetCount: Long,
        unit: String,
        scheduleType: HabitSchedule,
        scheduledDays: List<Long>,
        reminderTime: String
    ) {
        viewModelScope.launch {
            repository.addHabit(
                currentUserId, title, habitType, targetCount, unit, scheduleType, scheduledDays, reminderTime
            ).onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not create habit" }
        }
    }

    fun updateHabit(
        habitId: String,
        title: String,
        habitType: HabitType,
        targetCount: Long,
        unit: String,
        scheduleType: HabitSchedule,
        scheduledDays: List<Long>,
        reminderTime: String
    ) {
        viewModelScope.launch {
            repository.updateHabit(
                currentUserId, habitId, title, habitType, targetCount, unit, scheduleType, scheduledDays, reminderTime
            ).onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update habit" }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            repository.deleteHabit(currentUserId, habitId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete habit" }
        }
    }

    fun logHabit(habit: Habit, dateKey: String, newCount: Long, onReward: () -> Unit = {}) {
        viewModelScope.launch {
            repository.logHabitProgress(currentUserId, habit, dateKey, newCount)
                .onSuccess { awarded ->
                    if (awarded) {
                        _feedbackMessage.value = "${habit.title} complete! +15 XP • +2 Drops"
                        onReward()
                    }
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not log habit" }
        }
    }

    // --- CALENDAR EVENTS ---

    fun addEvent(
        title: String,
        dateKey: String,
        startMinutes: Long,
        endMinutes: Long,
        colorCategory: EventColor,
        recurrence: EventRecurrence,
        reminderOffsetMinutes: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addEvent(
                currentUserId, title, dateKey, startMinutes, endMinutes,
                colorCategory, recurrence, reminderOffsetMinutes, notes
            ).onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not add event" }
        }
    }

    fun updateEvent(
        eventId: String,
        title: String,
        dateKey: String,
        startMinutes: Long,
        endMinutes: Long,
        colorCategory: EventColor,
        recurrence: EventRecurrence,
        reminderOffsetMinutes: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateEvent(
                currentUserId, eventId, title, dateKey, startMinutes, endMinutes,
                colorCategory, recurrence, reminderOffsetMinutes, notes
            ).onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update event" }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(currentUserId, eventId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not delete event" }
        }
    }

    // --- STUDY TIMER (WALL-CLOCK ACCURATE + DATASTORE RECOVERY + ANTI-DUPLICATION) ---

    fun selectStudyMode(mode: StudyMode) {
        pauseTimer()
        val updated = _timerState.value.let { state ->
            val focusMins = if (mode == StudyMode.CUSTOM) state.pomodoroFocusMinutes.coerceIn(5, 180) else state.pomodoroFocusMinutes
            state.copy(
                mode = mode,
                pomodoroFocusMinutes = focusMins,
                isRunning = false,
                isBreakPhase = false,
                startedAtEpochMs = null,
                remainingSeconds = focusMins * 60L,
                stopwatchElapsedSeconds = 0L,
                accumulatedSecondsBeforeRun = 0L,
                sessionToken = ""
            )
        }
        _timerState.value = updated
        persistTimerState(updated)
    }

    fun selectStudySubject(subject: String, subjectId: String = "") {
        _timerState.update {
            it.copy(
                subject = subject,
                subjectId = subjectId,
                topicId = if (it.subjectId == subjectId) it.topicId else "",
                topicTitle = if (it.subjectId == subjectId) it.topicTitle else ""
            )
        }
    }

    fun selectStudyTopic(topicId: String, topicTitle: String) {
        _timerState.update { it.copy(topicId = topicId, topicTitle = topicTitle) }
    }

    fun updateSessionNotes(notes: String) {
        _timerState.update { it.copy(sessionNotes = notes.take(300)) }
    }

    fun setPomodoroPreset(focusMinutes: Int, breakMinutes: Int) {
        pauseTimer()
        val safeFocus = focusMinutes.coerceIn(5, 180)
        val safeBreak = breakMinutes.coerceIn(0, 60)
        val updated = _timerState.value.copy(
            pomodoroFocusMinutes = safeFocus,
            pomodoroBreakMinutes = safeBreak,
            isBreakPhase = false,
            isRunning = false,
            startedAtEpochMs = null,
            accumulatedSecondsBeforeRun = 0L,
            remainingSeconds = safeFocus * 60L,
            sessionToken = ""
        )
        _timerState.value = updated
        persistTimerState(updated)
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    private fun startTimer() {
        val now = System.currentTimeMillis()
        val updated = _timerState.value.let { s ->
            val token = s.sessionToken.ifBlank { "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            s.copy(isRunning = true, startedAtEpochMs = now, sessionToken = token)
        }
        _timerState.value = updated
        persistTimerState(updated)
        launchTickerLoop()
    }

    private fun launchTickerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(250L)
                val s = _timerState.value
                if (!s.isRunning || s.startedAtEpochMs == null) break
                val elapsedSinceStart = ((System.currentTimeMillis() - s.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
                val totalElapsed = s.accumulatedSecondsBeforeRun + elapsedSinceStart

                if (s.mode == StudyMode.POMODORO || s.mode == StudyMode.CUSTOM) {
                    val targetSec = (if (s.isBreakPhase) s.pomodoroBreakMinutes else s.pomodoroFocusMinutes) * 60L
                    val remaining = (targetSec - totalElapsed).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        completeCountdownPhase(s)
                        break
                    } else if (remaining != s.remainingSeconds) {
                        _timerState.update { it.copy(remainingSeconds = remaining) }
                    }
                } else if (s.mode == StudyMode.STOPWATCH) {
                    if (totalElapsed != s.stopwatchElapsedSeconds) {
                        _timerState.update { it.copy(stopwatchElapsedSeconds = totalElapsed) }
                    }
                }
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        timerJob = null
        val s = _timerState.value
        if (!s.isRunning || s.startedAtEpochMs == null) return
        val elapsedSinceStart = ((System.currentTimeMillis() - s.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
        val totalElapsed = s.accumulatedSecondsBeforeRun + elapsedSinceStart
        val targetSec = (if (s.isBreakPhase) s.pomodoroBreakMinutes else s.pomodoroFocusMinutes) * 60L
        val updated = s.copy(
            isRunning = false,
            startedAtEpochMs = null,
            accumulatedSecondsBeforeRun = totalElapsed,
            remainingSeconds = (targetSec - totalElapsed).coerceAtLeast(0L),
            stopwatchElapsedSeconds = totalElapsed
        )
        _timerState.value = updated
        persistTimerState(updated)
    }

    fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        val updated = _timerState.value.let { s ->
            val targetSec = (if (s.isBreakPhase) s.pomodoroBreakMinutes else s.pomodoroFocusMinutes) * 60L
            s.copy(
                isRunning = false,
                startedAtEpochMs = null,
                accumulatedSecondsBeforeRun = 0L,
                remainingSeconds = targetSec,
                stopwatchElapsedSeconds = 0L,
                sessionToken = ""
            )
        }
        _timerState.value = updated
        persistTimerState(updated)
    }

    fun cancelTimerSession() {
        val s = _timerState.value
        val elapsedSec = if (s.isRunning && s.startedAtEpochMs != null) {
            s.accumulatedSecondsBeforeRun + ((System.currentTimeMillis() - s.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
        } else {
            s.accumulatedSecondsBeforeRun
        }
        if (elapsedSec >= 60L && !s.isBreakPhase) {
            val token = s.sessionToken.ifBlank { "cancel_${System.currentTimeMillis()}" }
            logStudySession(
                subject = s.subject.ifBlank { "General Study" },
                mode = s.mode,
                durationMinutes = (elapsedSec / 60L).coerceAtLeast(1L),
                breakMinutes = 0L,
                notes = s.sessionNotes,
                sessionToken = token,
                subjectId = s.subjectId,
                topicId = s.topicId,
                topicTitle = s.topicTitle,
                status = "CANCELLED"
            )
        }
        resetTimer()
    }

    fun skipOrFinishSession() {
        val s = _timerState.value
        val subjName = s.subject.ifBlank { "General Study" }
        if (s.mode == StudyMode.STOPWATCH) {
            pauseTimer()
            val updated = _timerState.value
            val mins = (updated.stopwatchElapsedSeconds / 60L).coerceAtLeast(1L)
            if (updated.stopwatchElapsedSeconds >= 10L) {
                val token = updated.sessionToken.ifBlank { "sw_${System.currentTimeMillis()}" }
                logStudySession(
                    subject = subjName,
                    mode = StudyMode.STOPWATCH,
                    durationMinutes = mins,
                    breakMinutes = 0L,
                    notes = updated.sessionNotes,
                    sessionToken = token,
                    subjectId = updated.subjectId,
                    topicId = updated.topicId,
                    topicTitle = updated.topicTitle
                )
                resetTimer()
            } else {
                _feedbackMessage.value = "Study for at least 10 seconds to save session"
            }
        } else if (s.mode == StudyMode.POMODORO || s.mode == StudyMode.CUSTOM) {
            completeCountdownPhase(s)
        }
    }

    private fun completeCountdownPhase(state: StudyTimerState) {
        timerJob?.cancel()
        timerJob = null
        val wasFocus = !state.isBreakPhase
        val subjName = state.subject.ifBlank { "General Study" }
        val token = state.sessionToken.ifBlank { "focus_${System.currentTimeMillis()}" }
        if (wasFocus && completedTokens.add(token)) {
            val mins = state.pomodoroFocusMinutes.toLong()
            val breakMins = if (state.mode == StudyMode.POMODORO) state.pomodoroBreakMinutes.toLong() else 0L
            logStudySession(
                subject = subjName,
                mode = state.mode,
                durationMinutes = mins,
                breakMinutes = breakMins,
                notes = state.sessionNotes,
                sessionToken = token,
                subjectId = state.subjectId,
                topicId = state.topicId,
                topicTitle = state.topicTitle
            )
            _timerCompletedEvent.tryEmit(Pair(subjName, mins))
        }
        val nextIsBreak = wasFocus && state.pomodoroBreakMinutes > 0
        val nextSessionIdx = if (wasFocus) state.sessionIndex else ((state.sessionIndex % 4) + 1)
        val nextDuration = (if (nextIsBreak) state.pomodoroBreakMinutes else state.pomodoroFocusMinutes) * 60L
        val nextState = state.copy(
            isRunning = false,
            isBreakPhase = nextIsBreak,
            sessionIndex = nextSessionIdx,
            startedAtEpochMs = null,
            accumulatedSecondsBeforeRun = 0L,
            remainingSeconds = nextDuration,
            sessionToken = "",
            sessionNotes = if (wasFocus) "" else state.sessionNotes
        )
        _timerState.value = nextState
        persistTimerState(nextState)
    }

    fun logStudySession(
        subject: String,
        mode: StudyMode,
        durationMinutes: Long,
        breakMinutes: Long = 0L,
        notes: String = "",
        sessionToken: String = "",
        subjectId: String = "",
        topicId: String = "",
        topicTitle: String = "",
        status: String = "COMPLETED"
    ) {
        val safeSubj = subject.trim().ifBlank { "General Study" }
        viewModelScope.launch {
            repository.recordStudySession(
                userId = currentUserId,
                subject = safeSubj,
                mode = mode,
                durationMinutes = durationMinutes,
                breakMinutes = breakMinutes,
                notes = notes,
                sessionToken = sessionToken,
                subjectId = subjectId,
                topicId = topicId,
                topicTitle = topicTitle,
                status = status,
                endedAtEpochMs = System.currentTimeMillis()
            )
                .onSuccess { (xp, drops) ->
                    if (xp > 0L) {
                        _feedbackMessage.value = "Logged ${durationMinutes}m $safeSubj • +$xp XP • +$drops Drops"
                    } else if (status != "COMPLETED") {
                        _feedbackMessage.value = "Session cancelled (recorded in focus log)"
                    }
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save study session" }
        }
    }

    // --- VIRTUAL GARDEN ---

    fun waterTree(plot: GardenPlot, onSuccess: () -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.waterPlot(currentUserId, plot, profile.waterDrops)
                .onSuccess {
                    _feedbackMessage.value = "Watered ${plot.treeSpecies.displayName}! +35 XP"
                    onSuccess()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Need 2 Water Drops" }
        }
    }

    fun harvestTree(plot: GardenPlot, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.harvestPlot(currentUserId, plot)
                .onSuccess { coins ->
                    _feedbackMessage.value = "Harvested +$coins Garden Coins!"
                    onSuccess()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Not ready to harvest" }
        }
    }

    fun plantTreeOnPlot(plot: GardenPlot, species: TreeSpecies) {
        viewModelScope.launch {
            repository.plantTree(currentUserId, plot, species)
                .onSuccess { _feedbackMessage.value = "Planted ${species.displayName}!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not plant tree" }
        }
    }

    fun unlockGardenPlot(plot: GardenPlot, costCoins: Long) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.unlockPlot(currentUserId, plot, costCoins, profile.gardenCoins)
                .onSuccess { _feedbackMessage.value = "Unlocked Plot #${plot.plotIndex + 1}!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Not enough coins" }
        }
    }

    fun unlockTreeSpecies(species: TreeSpecies) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.unlockSpecies(currentUserId, species, profile)
                .onSuccess { _feedbackMessage.value = "Unlocked ${species.displayName} seeds!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Not enough coins" }
        }
    }

    // --- SETTINGS & PERSONALIZATION ---

    fun updateSettings(
        displayName: String? = null,
        phone: String? = null,
        avatarIcon: String? = null,
        selectedSound: NotificationSound? = null,
        soundEnabled: Boolean? = null,
        habitRemindersEnabled: Boolean? = null,
        taskRemindersEnabled: Boolean? = null,
        calendarAlertsEnabled: Boolean? = null,
        pomodoroChimeEnabled: Boolean? = null,
        reflectionRemindersEnabled: Boolean? = null,
        goalDeadlinesEnabled: Boolean? = null,
        weeklyReportsEnabled: Boolean? = null,
        quietHoursEnabled: Boolean? = null,
        quietHoursStart: String? = null,
        quietHoursEnd: String? = null,
        dailyStudyGoalMinutes: Long? = null,
        darkModeEnabled: Boolean? = null,
        accentTheme: AccentThemeOption? = null,
        fontScaleMode: FontScaleOption? = null,
        compactLayout: Boolean? = null,
        languageCode: String? = null,
        reducedMotion: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        leaderboardPublic: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                displayName = displayName,
                phone = phone,
                avatarIcon = avatarIcon,
                selectedSound = selectedSound,
                soundEnabled = soundEnabled,
                habitRemindersEnabled = habitRemindersEnabled,
                taskRemindersEnabled = taskRemindersEnabled,
                calendarAlertsEnabled = calendarAlertsEnabled,
                pomodoroChimeEnabled = pomodoroChimeEnabled,
                reflectionRemindersEnabled = reflectionRemindersEnabled,
                goalDeadlinesEnabled = goalDeadlinesEnabled,
                weeklyReportsEnabled = weeklyReportsEnabled,
                quietHoursEnabled = quietHoursEnabled,
                quietHoursStart = quietHoursStart,
                quietHoursEnd = quietHoursEnd,
                dailyStudyGoalMinutes = dailyStudyGoalMinutes,
                darkModeEnabled = darkModeEnabled,
                accentTheme = accentTheme,
                fontScaleMode = fontScaleMode,
                compactLayout = compactLayout,
                languageCode = languageCode,
                reducedMotion = reducedMotion,
                hapticsEnabled = hapticsEnabled,
                leaderboardPublic = leaderboardPublic
            ).onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not save setting" }
        }
    }

    fun syncHabitConsistencyToLeaderboard(habitConsistencyPercent: Int, achievementsCount: Int? = null) {
        viewModelScope.launch {
            repository.syncLeaderboardConsistency(currentUserId, habitConsistencyPercent, achievementsCount)
        }
    }

    // --- VERDANT 2.0 ACTIONS: SYNC NOW, 365 ACTIVE-DAY, DAILY MISSIONS, 10-DIGIT UID SEARCH, HABIT ARCHIVE ---

    fun syncNow(silent: Boolean = false) {
        if (!_isOnline.value) {
            if (!silent) _feedbackMessage.value = "Offline — pending changes will sync when reconnected"
            return
        }
        if (_isManualSyncing.value) return
        viewModelScope.launch {
            _isManualSyncing.value = true
            _syncError.value = null
            var succeeded = false
            var lastErr: String? = null
            val maxAttempts = if (silent) 3 else 2
            for (attempt in 1..maxAttempts) {
                _syncRetryAttempt.value = attempt
                val res = repository.waitForPendingWrites()
                if (res.isSuccess) {
                    succeeded = true
                    break
                } else {
                    lastErr = res.exceptionOrNull()?.localizedMessage ?: "Sync interrupted"
                    if (attempt < maxAttempts) {
                        delay(SyncPolicy.retryDelayMs(attempt))
                    }
                }
            }
            _isManualSyncing.value = false
            if (succeeded) {
                _syncRetryAttempt.value = 0
                _syncError.value = null
                localOfflineStore?.recordSuccessfulSync()
                localOfflineStore?.let { _estimatedCacheKb.value = it.estimateAppCacheKb() }
                if (!silent) _feedbackMessage.value = "All data synced with cloud ✓"
            } else {
                _syncError.value = lastErr
                if (!silent) _feedbackMessage.value = lastErr ?: "Sync paused — please retry"
            }
        }
    }

    fun setHabitArchived(habitId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.setHabitArchived(currentUserId, habitId, archived)
                .onSuccess {
                    _feedbackMessage.value = if (archived) "Habit archived (history preserved)" else "Habit restored"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update habit" }
        }
    }

    fun claimActiveDayReward(dayNumber: Int, onSuccess: (ActiveDayReward) -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val online = _isOnline.value
        viewModelScope.launch {
            repository.claimActiveDayReward(currentUserId, profile, dayNumber, online)
                .onSuccess { reward ->
                    val statusTag = if (online) "Confirmed" else "Provisional (offline)"
                    _feedbackMessage.value = "Day ${reward.dayNumber} claimed ($statusTag)! +${reward.xp} XP • +${reward.coins} Coins"
                    onSuccess(reward)
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not claim active day reward"
                }
        }
    }

    fun claimDailyMission(mission: DailyMission, onSuccess: (DailyMission) -> Unit = {}) {
        val online = _isOnline.value
        val today = DateUtils.todayDateKey()
        viewModelScope.launch {
            repository.claimDailyMission(currentUserId, mission, today, online)
                .onSuccess { claimed ->
                    val statusTag = if (online) "" else " (pending sync)"
                    _feedbackMessage.value = "Mission claimed$statusTag! +${claimed.xpReward} XP • +${claimed.coinsReward} Coins"
                    onSuccess(claimed)
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not claim mission"
                }
        }
    }

    fun searchPublicProfileByUid(rawUid10: String) {
        val sanitized = PublicUidGenerator.sanitizeInput(rawUid10)
        if (!PublicUidGenerator.isValid10DigitUid(sanitized)) {
            _uidSearchState.value = UidSearchUiState.Error("Enter an exact 10-digit numeric Public UID.")
            return
        }
        viewModelScope.launch {
            _uidSearchState.value = UidSearchUiState.Searching
            repository.lookupPublicProfileByUid(currentUserId, sanitized)
                .onSuccess { profile ->
                    _uidSearchState.value = if (profile != null) {
                        UidSearchUiState.Found(profile)
                    } else {
                        UidSearchUiState.NotFound(sanitized)
                    }
                }
                .onFailure { err ->
                    _uidSearchState.value = UidSearchUiState.Error(err.localizedMessage ?: "Lookup failed")
                }
        }
    }

    fun clearUidSearch() {
        _uidSearchState.value = UidSearchUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}

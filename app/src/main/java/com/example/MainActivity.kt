package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.ChimeSoundEngine
import com.example.audio.NotificationHelper
import com.example.auth.signOutUser
import com.example.data.*
import com.example.ui.components.DailyRewardModal
import com.example.ui.components.MainTab
import com.example.ui.components.VerdantBottomNavBar
import com.example.ui.screens.*
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel
import com.example.ui.viewmodel.StudyViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.VerdantViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

import android.content.Intent
import com.example.widget.WidgetIntentExtras
import com.example.widget.WidgetSnapshot
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private data class WidgetLaunchRequest(
    val route: String,
    val action: String? = null,
    val targetId: String? = null,
    val actionToken: String? = null
)

private enum class OverlayScreen {
    HUB,
    ACTIVE_DAY_365,
    WIDGET_STUDIO,
    PERSONAL_GROWTH,
    GOALS,
    SKILLS,
    ROUTINES,
    JOURNAL,
    NOTES_VAULT,
    ACHIEVEMENTS,
    LEADERBOARD,
    DATA_BACKUP,
    LEGAL_SUPPORT,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    private val _widgetLaunchRequest = MutableStateFlow<WidgetLaunchRequest?>(null)
    private val widgetLaunchRequest: StateFlow<WidgetLaunchRequest?> = _widgetLaunchRequest.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        NotificationHelper.ensureChannel(this)
        handleIncomingWidgetIntent(intent)

        setContent {
            VerdantRoot(
                widgetLaunchFlow = widgetLaunchRequest,
                onConsumeWidgetLaunch = { _widgetLaunchRequest.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingWidgetIntent(intent)
    }

    private fun handleIncomingWidgetIntent(intent: Intent?) {
        val route = intent?.getStringExtra(WidgetIntentExtras.EXTRA_WIDGET_ROUTE) ?: return
        _widgetLaunchRequest.value = WidgetLaunchRequest(
            route = route,
            action = intent.getStringExtra(WidgetIntentExtras.EXTRA_WIDGET_ACTION),
            targetId = intent.getStringExtra(WidgetIntentExtras.EXTRA_WIDGET_TARGET_ID),
            actionToken = intent.getStringExtra(WidgetIntentExtras.EXTRA_WIDGET_ACTION_TOKEN)
        )
    }
}

@Composable
private fun VerdantRoot(
    widgetLaunchFlow: StateFlow<WidgetLaunchRequest?>,
    onConsumeWidgetLaunch: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val localStore = remember(appContext) { LocalOfflineStore(appContext) }
    val localModeEnabled by localStore.isLocalOnlyMode.collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user, localModeEnabled) {
        if (user == null && !localModeEnabled) {
            WidgetSnapshotStore.clearOnSignOut(appContext)
        }
    }

    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedVerdantShell(
                    user = user,
                    localOfflineStore = localStore,
                    widgetLaunchFlow = widgetLaunchFlow,
                    onConsumeWidgetLaunch = onConsumeWidgetLaunch
                )
            }
        }
        localModeEnabled -> {
            VerdantTheme(darkTheme = false) {
                LocalOfflineShellScreen(
                    localStore = localStore,
                    onRequestGoogleSignIn = {
                        scope.launch { localStore.setLocalOnlyMode(false) }
                    }
                )
            }
        }
        else -> {
            VerdantTheme(darkTheme = false) {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    },
                    onContinueOffline = {
                        scope.launch { localStore.setLocalOnlyMode(true) }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedVerdantShell(
    user: FirebaseUser,
    localOfflineStore: LocalOfflineStore,
    widgetLaunchFlow: StateFlow<WidgetLaunchRequest?>,
    onConsumeWidgetLaunch: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val uid = user.uid
    val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Verdant Grower"
    val email = user.email
    val photoUrl = user.photoUrl?.toString()
    val connectivityFlow = remember(appContext) { ConnectivityMonitor.observeIsOnline(appContext) }

    val viewModel: VerdantViewModel = viewModel(
        key = "verdant_$uid",
        factory = viewModelFactory {
            initializer {
                VerdantViewModel(
                    repository = VerdantRepository(appContext),
                    currentUserId = uid,
                    initialDisplayName = displayName,
                    initialEmail = email,
                    initialPhotoUrl = photoUrl,
                    timerStore = TimerPersistenceStore(appContext),
                    localOfflineStore = localOfflineStore,
                    connectivityFlow = connectivityFlow
                )
            }
        }
    )

    val ecosystemViewModel: EcosystemViewModel = viewModel(
        key = "eco_$uid",
        factory = viewModelFactory {
            initializer {
                EcosystemViewModel(
                    repository = EcosystemRepository(appContext),
                    currentUserId = uid
                )
            }
        }
    )

    val studyViewModel: StudyViewModel = viewModel(
        key = "study_$uid",
        factory = viewModelFactory {
            initializer {
                StudyViewModel(
                    repository = StudyRepository(appContext),
                    currentUserId = uid
                )
            }
        }
    )

    val isOnline by connectivityFlow.collectAsStateWithLifecycle(initialValue = true)
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsState.collectAsStateWithLifecycle()
    val habitLogsState by viewModel.habitLogsState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val studySessionsState by viewModel.studySessionsState.collectAsStateWithLifecycle()
    val gardenPlotsState by viewModel.gardenPlotsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val todayMissionRecordState by viewModel.todayMissionRecordState.collectAsStateWithLifecycle()
    val uidSearchState by viewModel.uidSearchState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val showDailyRewardDialog by viewModel.showDailyRewardDialog.collectAsStateWithLifecycle()
    val isClaimingDailyReward by viewModel.isClaimingDailyReward.collectAsStateWithLifecycle()

    val goalsState by ecosystemViewModel.goalsState.collectAsStateWithLifecycle()
    val skillsState by ecosystemViewModel.skillsState.collectAsStateWithLifecycle()
    val journalState by ecosystemViewModel.journalState.collectAsStateWithLifecycle()
    val routinesState by ecosystemViewModel.routinesState.collectAsStateWithLifecycle()
    val achievementsState by ecosystemViewModel.achievementsState.collectAsStateWithLifecycle()
    val notesState by ecosystemViewModel.notesState.collectAsStateWithLifecycle()
    val ecoFeedback by ecosystemViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val studySubjectsState by studyViewModel.subjectsState.collectAsStateWithLifecycle()
    val studyTopicsState by studyViewModel.topicsState.collectAsStateWithLifecycle()
    val studyGoalsState by studyViewModel.goalsState.collectAsStateWithLifecycle()
    val studyRemindersState by studyViewModel.remindersState.collectAsStateWithLifecycle()
    val studyFeedback by studyViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val studySubjects = (studySubjectsState as? UiState.Success)?.data ?: emptyList()
    val studyTopics = (studyTopicsState as? UiState.Success)?.data ?: emptyList()
    val studyGoals = (studyGoalsState as? UiState.Success)?.data ?: emptyList()
    val studyReminders = (studyRemindersState as? UiState.Success)?.data ?: emptyList()

    val profile = (profileState as? UiState.Success)?.data
    val tasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val habits = (habitsState as? UiState.Success)?.data ?: emptyList()
    val habitLogs = (habitLogsState as? UiState.Success)?.data ?: emptyList()
    val events = (eventsState as? UiState.Success)?.data ?: emptyList()
    val studySessions = (studySessionsState as? UiState.Success)?.data ?: emptyList()
    val gardenPlots = (gardenPlotsState as? UiState.Success)?.data ?: emptyList()
    val leaderboardEntries = (leaderboardState as? UiState.Success)?.data ?: emptyList()
    val ledgerTransactions = (ledgerState as? UiState.Success)?.data ?: emptyList()
    val todayMissionRecord = (todayMissionRecordState as? UiState.Success)?.data
    val goals = (goalsState as? UiState.Success)?.data ?: emptyList()
    val skills = (skillsState as? UiState.Success)?.data ?: emptyList()
    val journalEntries = (journalState as? UiState.Success)?.data ?: emptyList()
    val routines = (routinesState as? UiState.Success)?.data ?: emptyList()
    val claimedAchievements = (achievementsState as? UiState.Success)?.data ?: emptyList()

    val todayKey = remember { DateUtils.todayDateKey() }
    val todayIsoDay = remember(todayKey) { DateUtils.currentIsoDayOfWeek(todayKey) }

    val dailyMissions = remember(todayKey, tasks, habits, habitLogs, studySessions, journalEntries, todayMissionRecord) {
        DailyMissionsEngine.evaluateMissions(
            todayDateKey = todayKey,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            studySessions = studySessions,
            journalEntries = journalEntries,
            claimedMissionIds = todayMissionRecord?.claimedMissionIds?.toSet() ?: emptySet()
        )
    }

    val dailySummary = remember(todayKey, todayIsoDay, tasks, habits, habitLogs, studySessions, journalEntries, dailyMissions) {
        DailyMissionsEngine.computeDailySummary(
            todayDateKey = todayKey,
            todayIsoDay = todayIsoDay,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            studySessions = studySessions,
            journalEntries = journalEntries,
            missions = dailyMissions
        )
    }

    val growth7d = remember(profile, tasks, habits, habitLogs, routines, studySessions, goals, skills) {
        GrowthMetricsEngine.compute(
            ReportTimeframe.D7, profile, tasks, habits, habitLogs, routines, studySessions, goals, skills
        )
    }

    val growth30d = remember(profile, tasks, habits, habitLogs, routines, studySessions, goals, skills) {
        GrowthMetricsEngine.compute(
            ReportTimeframe.D30, profile, tasks, habits, habitLogs, routines, studySessions, goals, skills
        )
    }

    // Live privacy-safe snapshot pushed to all placed Android Home Screen Widgets on real data changes
    val liveWidgetSnapshot = remember(
        profile, tasks, habits, habitLogs, events, studySessions, gardenPlots, goals, routines, journalEntries, dailySummary, growth7d, growth30d, isOnline
    ) {
        val todayTasksList = tasks.filter { it.dateKey == todayKey || it.dateKey.isBlank() }
        val nextIncompleteTask = todayTasksList.firstOrNull { !it.completed }
        val activeHabitsToday = habits.filter { !it.archived && it.isScheduledOnIsoDay(todayIsoDay) }
        val todayLog = habitLogs.firstOrNull { it.dateKey == todayKey }
        val nextIncompleteHabit = activeHabitsToday.firstOrNull { h ->
            (todayLog?.entries?.get(h.id) ?: 0L) < h.targetCount
        }
        val activeGoalsList = goals.filter { !it.archived && !it.completed }
        val topGoal = activeGoalsList.firstOrNull()
        val topGoalPct = if (topGoal != null && topGoal.milestones.isNotEmpty()) {
            (topGoal.milestones.count { it.completed } * 100) / topGoal.milestones.size
        } else 0
        val todayEventsList = events.filter { it.dateKey == todayKey }.sortedBy { it.startMinutes }
        val nextEvt = todayEventsList.firstOrNull()
        val todayRoutinesList = routines.filter { it.isScheduledOnIsoDay(todayIsoDay) }
        val primaryPlot = gardenPlots.firstOrNull { it.plotIndex == 4L && it.species != TreeSpecies.EMPTY.name }
            ?: gardenPlots.firstOrNull { it.species != TreeSpecies.EMPTY.name }

        WidgetSnapshot(
            isAuthenticated = true,
            isLocalOnlyMode = false,
            isOffline = !isOnline,
            todayDateKey = todayKey,
            displayName = profile?.displayName ?: displayName,
            completedTasksToday = dailySummary.completedTasks,
            totalTasksToday = dailySummary.totalTasks,
            nextTaskId = nextIncompleteTask?.id ?: "",
            nextTaskTitle = nextIncompleteTask?.title ?: "",
            nextTaskDueTime = nextIncompleteTask?.dueTime ?: "",
            completedHabitsToday = dailySummary.completedHabits,
            scheduledHabitsToday = dailySummary.scheduledHabits,
            nextHabitId = nextIncompleteHabit?.id ?: "",
            nextHabitTitle = nextIncompleteHabit?.title ?: "",
            focusMinutesToday = dailySummary.focusMinutesToday,
            focusGoalMinutes = (profile?.dailyStudyGoalMinutes ?: 120L).toInt().coerceAtLeast(15),
            focusSessionsToday = dailySummary.studySessionsToday,
            currentStreak = (profile?.currentStreak ?: 0L).toInt(),
            longestStreak = (profile?.longestStreak ?: 0L).toInt(),
            activeDayCount = (profile?.activeDayCount ?: 1L).toInt().coerceIn(0, 365),
            claimedActiveDaysCount = profile?.claimedActiveDays?.size ?: 0,
            sunlightXp = profile?.sunlightXp ?: 0L,
            gardenCoins = profile?.gardenCoins ?: 0L,
            waterDrops = profile?.waterDrops ?: 0L,
            activeGoalsCount = activeGoalsList.size,
            topGoalTitle = topGoal?.title ?: "",
            topGoalProgressPct = topGoalPct,
            weeklyProgressPct = growth7d.overallGrowth,
            monthlyProgressPct = growth30d.overallGrowth,
            productivityScore = growth7d.dailyDiscipline,
            nextEventTitle = nextEvt?.title ?: "",
            nextEventTime = nextEvt?.let { DateUtils.formatMinutesToTimeLabel(it.startMinutes.toInt()) } ?: "",
            completedRoutinesToday = todayRoutinesList.count { it.isCompletedOn(todayKey) },
            totalRoutinesToday = todayRoutinesList.size,
            activeTreeSpecies = primaryPlot?.species ?: TreeSpecies.MANGO.name,
            activeTreeXp = primaryPlot?.treeXp ?: 0L,
            unlockedPlotsCount = gardenPlots.count { it.unlocked }.coerceAtLeast(1),
            journalLoggedToday = dailySummary.journalLoggedToday
        )
    }

    LaunchedEffect(liveWidgetSnapshot) {
        if (profile != null) {
            WidgetSnapshotStore.saveSnapshotAndRefresh(appContext, liveWidgetSnapshot)
        }
    }

    val evaluatedAchievements = remember(profile, tasks, habits, studySessions, goals, skills, gardenPlots, claimedAchievements) {
        GrowthMetricsEngine.evaluateAchievements(
            profile, tasks, habits, studySessions, goals, skills, gardenPlots, claimedAchievements
        )
    }

    // Keep leaderboard habitConsistency & achievements synced
    LaunchedEffect(growth7d.habitConsistency, claimedAchievements.size) {
        if (habits.isNotEmpty() || claimedAchievements.isNotEmpty()) {
            viewModel.syncHabitConsistencyToLeaderboard(growth7d.habitConsistency, claimedAchievements.size)
        }
    }

    val activeError = listOf(
        profileState,
        tasksState,
        habitsState,
        habitLogsState,
        eventsState,
        studySessionsState,
        gardenPlotsState,
        leaderboardState,
        goalsState,
        skillsState,
        journalState,
        routinesState,
        achievementsState
    ).filterIsInstance<UiState.Error>().firstOrNull()?.message

    var dismissedErrorMessage by remember { mutableStateOf<String?>(null) }
    var dismissedNamePromptThisSession by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableStateOf(MainTab.TODAY) }
    var activeOverlay by remember { mutableStateOf<OverlayScreen?>(null) }
    var returnToHubOnBack by remember { mutableStateOf(false) }
    var legalInitialTab by remember { mutableStateOf(LegalAboutTab.ABOUT_UPDATES) }

    // Handle deep links & validated idempotent quick actions launched from Native Home Screen Widgets
    val pendingWidgetLaunch by widgetLaunchFlow.collectAsStateWithLifecycle()
    LaunchedEffect(pendingWidgetLaunch, tasks, habits, habitLogs) {
        val req = pendingWidgetLaunch ?: return@LaunchedEffect
        when (req.route) {
            "TAB_TODAY", "TAB_TODAY_HABITS", "QUICK_ADD_TASK" -> {
                activeOverlay = null
                selectedTab = MainTab.TODAY
            }
            "TAB_CALENDAR" -> {
                activeOverlay = null
                selectedTab = MainTab.CALENDAR
            }
            "TAB_GARDEN" -> {
                activeOverlay = null
                selectedTab = MainTab.GARDEN
            }
            "TAB_STUDY" -> {
                activeOverlay = null
                selectedTab = MainTab.STUDY
            }
            "TAB_ANALYTICS" -> {
                activeOverlay = null
                selectedTab = MainTab.ANALYTICS
            }
            "OVERLAY_ACTIVE_DAY_365" -> activeOverlay = OverlayScreen.ACTIVE_DAY_365
            "OVERLAY_GOALS" -> activeOverlay = OverlayScreen.GOALS
            "OVERLAY_JOURNAL" -> activeOverlay = OverlayScreen.JOURNAL
            "OVERLAY_ROUTINES" -> activeOverlay = OverlayScreen.ROUTINES
            "OVERLAY_PERSONAL_GROWTH" -> activeOverlay = OverlayScreen.PERSONAL_GROWTH
            "OVERLAY_HUB" -> activeOverlay = OverlayScreen.HUB
        }
        val token = req.actionToken ?: ""
        if (!req.action.isNullOrBlank() && token.isNotBlank() &&
            WidgetSnapshotStore.markActionHandledIfNew(appContext, token)
        ) {
            when (req.action) {
                "COMPLETE_NEXT_TASK" -> {
                    val targetTask = tasks.firstOrNull { it.id == req.targetId && !it.completed }
                    if (targetTask != null) {
                        viewModel.toggleTask(targetTask)
                    }
                }
                "CHECKIN_NEXT_HABIT" -> {
                    val targetHabit = habits.firstOrNull { it.id == req.targetId && !it.archived }
                    if (targetHabit != null) {
                        val todayLog = habitLogs.firstOrNull { it.dateKey == todayKey }
                        val currentCount = todayLog?.entries?.get(targetHabit.id) ?: 0L
                        val nextCount = (currentCount + 1L).coerceAtMost(targetHabit.targetCount)
                        if (nextCount > currentCount) {
                            viewModel.logHabit(targetHabit, todayKey, nextCount)
                        }
                    }
                }
            }
        }
        onConsumeWidgetLaunch()
    }

    fun navigateOverlay(target: OverlayScreen, fromHub: Boolean = false) {
        returnToHubOnBack = fromHub
        activeOverlay = target
    }

    fun closeSubScreen() {
        activeOverlay = if (returnToHubOnBack && activeOverlay != OverlayScreen.HUB) {
            returnToHubOnBack = false
            OverlayScreen.HUB
        } else {
            null
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        viewModel.dismissFeedback()
    }

    LaunchedEffect(ecoFeedback) {
        val msg = ecoFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        ecosystemViewModel.dismissFeedback()
    }

    LaunchedEffect(studyFeedback) {
        val msg = studyFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        studyViewModel.dismissFeedback()
    }

    // Play chosen botanical chime & post local notification when a focus block completes
    LaunchedEffect(uid) {
        viewModel.timerCompletedEvent.collect { (subject, minutes) ->
            val currentProfile = (viewModel.profileState.value as? UiState.Success)?.data
            val soundAllowed = (currentProfile?.soundEnabled ?: true) && (currentProfile?.pomodoroChimeEnabled ?: true)
            val hapticsAllowed = currentProfile?.hapticsEnabled ?: true
            val sound = NotificationSound.fromRaw(
                currentProfile?.selectedSound ?: NotificationSound.MARIMBA.name
            )
            if (soundAllowed) {
                ChimeSoundEngine.play(sound)
            }
            if (hapticsAllowed) {
                NotificationHelper.lightHaptic(context)
            }
            NotificationHelper.sendNotification(
                context = context,
                title = "Focus Session Complete!",
                body = "Logged ${minutes}m of $subject. Your virtual garden grew stronger!"
            )
        }
    }

    val darkThemeEnabled = profile?.darkModeEnabled == true
    val activity = context as? ComponentActivity
    DisposableEffect(activity, darkThemeEnabled) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (darkThemeEnabled) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (darkThemeEnabled) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )
        onDispose {}
    }

    val systemReducedMotion = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    VerdantTheme(
        darkTheme = darkThemeEnabled,
        accentTheme = "EMERALD",
        fontScaleMode = "DEFAULT",
        compactLayout = false,
        reducedMotion = systemReducedMotion,
        hapticsEnabled = true,
        languageCode = profile?.languageCode ?: "en"
    ) {
        val c = VerdantTheme.colors
        val s = VerdantTheme.strings

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(c.surfaceCanvas)
        ) {
            val useNavRail = maxWidth >= 600.dp
            val autoCompact = maxWidth < 380.dp
            CompositionLocalProvider(
                com.example.ui.theme.LocalVerdantPrefs provides VerdantTheme.prefs.copy(
                    compactLayout = autoCompact,
                    reducedMotion = systemReducedMotion,
                    hapticsEnabled = true
                )
            ) {

            Scaffold(
                containerColor = c.surfaceCanvas,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = c.onSurface,
                            contentColor = c.surfaceElevated,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                bottomBar = {
                    if (activeOverlay == null && !useNavRail) {
                        VerdantBottomNavBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (activeOverlay == null && useNavRail) {
                        NavigationRail(
                            containerColor = c.surfaceElevated,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            MainTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag),
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = c.primaryText,
                                        selectedTextColor = c.primaryText,
                                        indicatorColor = c.primarySoft,
                                        unselectedIconColor = c.onSurfaceMuted,
                                        unselectedTextColor = c.onSurfaceMuted
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 840.dp)
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                                .then(
                                    if (activeOverlay != null || useNavRail) {
                                        Modifier.navigationBarsPadding()
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            // Offline Banner
                            if (!isOnline) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .testTag("offline_status_banner"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.tertiarySoft,
                                    border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = c.tertiaryText, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = s.offlineBanner,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.tertiaryText
                                        )
                                    }
                                }
                            }

                            // Inline non-crashing error banner if any Firestore listener reports an error
                            if (activeError != null && activeError != dismissedErrorMessage) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.errorSoft,
                                    border = BorderStroke(1.dp, c.error.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = c.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = activeError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.error,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { dismissedErrorMessage = activeError },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Dismiss error",
                                                tint = c.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                when (activeOverlay) {
                                    OverlayScreen.HUB -> GrowthHubScreen(
                                        profile = profile,
                                        overallGrowthScore = growth7d.overallGrowth,
                                        activeGoalsCount = goals.count { !it.archived },
                                        skillsCount = skills.size,
                                        activeRoutinesCount = routines.count { !it.paused },
                                        journalCount = journalEntries.size,
                                        notesCount = notesState.notes.size,
                                        unclaimedAchievementsCount = evaluatedAchievements.count { it.isUnlocked && !it.isClaimed },
                                        syncStatus = syncStatus,
                                        onManualSyncNow = { viewModel.syncNow(silent = false) },
                                        onNavigate = { dest ->
                                            val screen = when (dest) {
                                                HubDestination.ACTIVE_DAY_365 -> OverlayScreen.ACTIVE_DAY_365
                                                HubDestination.WIDGET_STUDIO -> OverlayScreen.WIDGET_STUDIO
                                                HubDestination.PERSONAL_GROWTH -> OverlayScreen.PERSONAL_GROWTH
                                                HubDestination.GOALS -> OverlayScreen.GOALS
                                                HubDestination.SKILLS -> OverlayScreen.SKILLS
                                                HubDestination.ROUTINES -> OverlayScreen.ROUTINES
                                                HubDestination.JOURNAL -> OverlayScreen.JOURNAL
                                                HubDestination.NOTES_VAULT -> OverlayScreen.NOTES_VAULT
                                                HubDestination.ACHIEVEMENTS -> OverlayScreen.ACHIEVEMENTS
                                                HubDestination.LEADERBOARD -> OverlayScreen.LEADERBOARD
                                                HubDestination.DATA_BACKUP -> OverlayScreen.DATA_BACKUP
                                                HubDestination.LEGAL_SUPPORT -> {
                                                    legalInitialTab = LegalAboutTab.SUPPORT
                                                    OverlayScreen.LEGAL_SUPPORT
                                                }
                                                HubDestination.SETTINGS -> OverlayScreen.SETTINGS
                                            }
                                            navigateOverlay(screen, fromHub = true)
                                        },
                                        onBack = { activeOverlay = null }
                                    )

                                    OverlayScreen.WIDGET_STUDIO -> WidgetStudioScreen(
                                        snapshot = liveWidgetSnapshot,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.ACTIVE_DAY_365 -> ActiveDayJourneyScreen(
                                        profile = profile,
                                        ledger = ledgerTransactions,
                                        isOnline = isOnline,
                                        onClaimDay = { dayNumber ->
                                            viewModel.claimActiveDayReward(dayNumber) {
                                                if (profile?.soundEnabled != false) {
                                                    val sound = NotificationSound.fromRaw(
                                                        profile?.selectedSound ?: NotificationSound.MARIMBA.name
                                                    )
                                                    ChimeSoundEngine.play(sound)
                                                }
                                                if (profile?.hapticsEnabled != false) {
                                                    NotificationHelper.lightHaptic(context)
                                                }
                                            }
                                        },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.PERSONAL_GROWTH -> PersonalGrowthScreen(
                                        profile = profile,
                                        tasks = tasks,
                                        habits = habits,
                                        habitLogs = habitLogs,
                                        routines = routines,
                                        studySessions = studySessions,
                                        goals = goals,
                                        skills = skills,
                                        onOpenExport = { navigateOverlay(OverlayScreen.DATA_BACKUP, fromHub = true) },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.GOALS -> GoalsScreen(
                                        goals = goals,
                                        tasks = tasks,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.SKILLS -> SkillsScreen(
                                        skills = skills,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.ROUTINES -> RoutinesScreen(
                                        routines = routines,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.JOURNAL -> JournalScreen(
                                        entries = journalEntries,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.NOTES_VAULT -> NotesVaultScreen(
                                        notesState = notesState,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.ACHIEVEMENTS -> AchievementsScreen(
                                        profile = profile,
                                        evaluatedAchievements = evaluatedAchievements,
                                        claimedRecords = claimedAchievements,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onOpenDailyReward = { viewModel.openDailyRewardDialog() },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.LEADERBOARD -> LeaderboardScreen(
                                        entries = leaderboardEntries,
                                        currentUserId = uid,
                                        isLoading = leaderboardState is UiState.Loading,
                                        isPublicProfile = profile?.leaderboardPublic ?: true,
                                        onTogglePublicProfile = { viewModel.updateSettings(leaderboardPublic = it) },
                                        uidSearchState = uidSearchState,
                                        onSearchByUid = { viewModel.searchPublicProfileByUid(it) },
                                        onClearUidSearch = { viewModel.clearUidSearch() },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.DATA_BACKUP -> DataManagementScreen(
                                        profile = profile,
                                        tasks = tasks,
                                        habits = habits,
                                        habitLogs = habitLogs,
                                        events = events,
                                        studySessions = studySessions,
                                        goals = goals,
                                        skills = skills,
                                        journalEntries = journalEntries,
                                        routines = routines,
                                        ecosystemViewModel = ecosystemViewModel,
                                        onSignedOutAfterDelete = { signOutUser(credentialManager, scope) },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.LEGAL_SUPPORT -> LegalAndAboutScreen(
                                        initialTab = legalInitialTab,
                                        isOnline = isOnline,
                                        onOpenDataDeletion = { navigateOverlay(OverlayScreen.DATA_BACKUP, fromHub = false) },
                                        onBack = { closeSubScreen() }
                                    )

                                    OverlayScreen.SETTINGS -> SettingsScreen(
                                        profile = profile,
                                        viewModel = viewModel,
                                        syncStatus = syncStatus,
                                        onOpenDataBackup = { navigateOverlay(OverlayScreen.DATA_BACKUP, fromHub = false) },
                                        onOpenLegalSupport = { tab ->
                                            legalInitialTab = tab
                                            navigateOverlay(OverlayScreen.LEGAL_SUPPORT, fromHub = false)
                                        },
                                        onBack = { closeSubScreen() }
                                    )

                                    null -> {
                                        when (selectedTab) {
                                            MainTab.TODAY -> TodayAndHabitsScreen(
                                                profile = profile,
                                                tasks = tasks,
                                                habits = habits,
                                                habitLogs = habitLogs,
                                                studySessions = studySessions,
                                                gardenPlots = gardenPlots,
                                                viewModel = viewModel,
                                                onOpenSettings = { navigateOverlay(OverlayScreen.SETTINGS) },
                                                onOpenLeaderboard = { navigateOverlay(OverlayScreen.LEADERBOARD) },
                                                onOpenGarden = { selectedTab = MainTab.GARDEN },
                                                goals = goals,
                                                routines = routines,
                                                onToggleRoutineToday = { ecosystemViewModel.toggleRoutineCompletedToday(it) },
                                                onOpenHub = { navigateOverlay(OverlayScreen.HUB) },
                                                dailyMissions = dailyMissions,
                                                dailySummary = dailySummary,
                                                onClaimMission = { mission -> viewModel.claimDailyMission(mission) },
                                                onOpenActiveDay365 = { navigateOverlay(OverlayScreen.ACTIVE_DAY_365) }
                                            )

                                            MainTab.CALENDAR -> CalendarScreen(
                                                events = events,
                                                tasks = tasks,
                                                viewModel = viewModel,
                                                routines = routines,
                                                studySessions = studySessions,
                                                studyGoals = studyGoals,
                                                onOpenHub = { navigateOverlay(OverlayScreen.HUB) }
                                            )

                                            MainTab.GARDEN -> GardenScreen(
                                                profile = profile,
                                                plots = gardenPlots,
                                                viewModel = viewModel,
                                                onOpenLeaderboard = { navigateOverlay(OverlayScreen.LEADERBOARD) },
                                                onUnlockDecoration = { deco ->
                                                    profile?.let { ecosystemViewModel.unlockDecoration(deco, it) }
                                                },
                                                onToggleDecoration = { deco ->
                                                    profile?.let { ecosystemViewModel.toggleDecorationPlacement(deco, it) }
                                                }
                                            )

                                            MainTab.STUDY -> StudyScreen(
                                                timerState = timerState,
                                                sessions = studySessions,
                                                viewModel = viewModel,
                                                subjects = studySubjects,
                                                topics = studyTopics,
                                                studyGoals = studyGoals,
                                                studyReminders = studyReminders,
                                                studyViewModel = studyViewModel
                                            )

                                            MainTab.ANALYTICS -> AnalyticsScreen(
                                                profile = profile,
                                                sessions = studySessions,
                                                onOpenLeaderboard = { navigateOverlay(OverlayScreen.LEADERBOARD) },
                                                tasks = tasks,
                                                habits = habits,
                                                habitLogs = habitLogs,
                                                goals = goals,
                                                onOpenPersonalGrowth = { navigateOverlay(OverlayScreen.PERSONAL_GROWTH) },
                                                onOpenExport = { navigateOverlay(OverlayScreen.DATA_BACKUP) },
                                                onOpenHub = { navigateOverlay(OverlayScreen.HUB) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showDailyRewardDialog) {
                val cycleDay = (profile?.checkInCycleDay ?: 0L).toInt()
                DailyRewardModal(
                    currentCycleDay = cycleDay,
                    isClaiming = isClaimingDailyReward,
                    onClaim = {
                        viewModel.claimDailyReward {
                            if (profile?.soundEnabled != false) {
                                val sound = NotificationSound.fromRaw(
                                    profile?.selectedSound ?: NotificationSound.MARIMBA.name
                                )
                                ChimeSoundEngine.play(sound)
                            }
                            NotificationHelper.lightHaptic(context)
                        }
                    },
                    onDismiss = { viewModel.dismissDailyRewardDialog() }
                )
            }

            // One-time Choose Your Display Name onboarding dialog (never forces Gmail address)
            if (profile != null && !profile.displayNameChosen && !dismissedNamePromptThisSession && !showDailyRewardDialog) {
                var chosenName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
                AlertDialog(
                    onDismissRequest = {
                        dismissedNamePromptThisSession = true
                        viewModel.updateSettings(displayName = profile.displayName.ifBlank { "Verdant Grower" })
                    },
                    containerColor = c.surfaceElevated,
                    title = {
                        Text(
                            text = "Choose Your Public Name",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.onSurface
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Pick how you appear on your profile and leaderboard. Your email is never shown publicly. You can edit this anytime in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                            if (profile.publicUid.length == 10) {
                                Text(
                                    text = "Your 10-Digit Public UID: ${profile.publicUid}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.primaryText
                                )
                            }
                            OutlinedTextField(
                                value = chosenName,
                                onValueChange = { if (it.length <= 32) chosenName = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_display_name_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val cleaned = chosenName.trim().ifBlank { "Verdant Grower" }
                                dismissedNamePromptThisSession = true
                                viewModel.updateSettings(displayName = cleaned)
                            },
                            modifier = Modifier.testTag("onboarding_save_name_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.primary,
                                contentColor = c.onPrimary
                            )
                        ) {
                            Text("Save Name")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                dismissedNamePromptThisSession = true
                                viewModel.updateSettings(displayName = profile.displayName.ifBlank { "Verdant Grower" })
                            }
                        ) {
                            Text("Keep Current")
                        }
                    }
                )
            }
        }
        }
    }
}

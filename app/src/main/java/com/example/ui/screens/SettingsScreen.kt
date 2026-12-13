package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.example.BuildConfig
import com.example.audio.ChimeSoundEngine
import com.example.audio.NotificationHelper
import com.example.auth.signOutUser
import com.example.data.AccentThemeOption
import com.example.data.FontScaleOption
import com.example.data.NotificationSound
import com.example.data.SyncState
import com.example.data.SyncStatusSnapshot
import com.example.data.UserProfile
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.VerdantViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    viewModel: VerdantViewModel,
    syncStatus: SyncStatusSnapshot = SyncStatusSnapshot(),
    onOpenDataBackup: () -> Unit = {},
    onOpenLegalSupport: (LegalAboutTab) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val c = VerdantTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    // Re-check permission if the user returns from system notification settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (!granted) {
            openNotificationSettings(context)
        }
    }

    var showPhoneDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showStudyGoalDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val selectedSound = remember(profile?.selectedSound) {
        NotificationSound.fromRaw(profile?.selectedSound ?: NotificationSound.MARIMBA.name)
    }
    val soundEnabled = profile?.soundEnabled ?: true
    val habitReminders = profile?.habitRemindersEnabled ?: true
    val taskReminders = profile?.taskRemindersEnabled ?: true
    val calendarAlerts = profile?.calendarAlertsEnabled ?: true
    val pomodoroChime = profile?.pomodoroChimeEnabled ?: true
    val reflectionReminders = profile?.reflectionRemindersEnabled ?: true
    val goalDeadlines = profile?.goalDeadlinesEnabled ?: true
    val weeklyReports = profile?.weeklyReportsEnabled ?: true
    val quietHoursEnabled = profile?.quietHoursEnabled ?: false
    val darkMode = profile?.darkModeEnabled ?: false
    val accentTheme = AccentThemeOption.fromRaw(profile?.accentTheme ?: AccentThemeOption.EMERALD.name)
    val fontScale = FontScaleOption.fromRaw(profile?.fontScaleMode ?: FontScaleOption.DEFAULT.name)
    val compactLayout = profile?.compactLayout ?: false
    val languageCode = profile?.languageCode ?: "en"
    val reducedMotion = profile?.reducedMotion ?: false
    val hapticsEnabled = profile?.hapticsEnabled ?: true
    val leaderboardPublic = profile?.leaderboardPublic ?: true
    val dailyGoalMins = profile?.dailyStudyGoalMinutes ?: 180L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = c.onSurface
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = c.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { viewModel.openDailyRewardDialog() },
                modifier = Modifier.testTag("settings_daily_rewards_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CardGiftcard,
                    contentDescription = null,
                    tint = c.tertiaryText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Rewards", color = c.tertiaryText)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Profile Card
            VerdantCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GrowerAvatar(
                        displayName = profile?.displayName ?: "Verdant Grower",
                        photoUrl = profile?.photoUrl,
                        size = 58.dp,
                        borderColor = c.primary
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = profile?.displayName ?: "Verdant Grower",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.onSurface
                        )
                        if (!profile?.email.isNullOrBlank()) {
                            Text(
                                text = profile?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.primarySoft)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Google Account Linked ✓",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.primaryText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = c.outlineSubtle)
                Spacer(Modifier.height(10.dp))

                // Editable Display Name Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showNameDialog = true }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .testTag("settings_name_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = c.onSurfaceMuted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Display Name", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                        Text(profile?.displayName?.ifBlank { "Verdant Grower" } ?: "Verdant Grower", style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
                    }
                    Text("Edit", style = MaterialTheme.typography.labelLarge, color = c.primaryText)
                }

                HorizontalDivider(color = c.outlineSubtle)

                // Editable Phone Number Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showPhoneDialog = true }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .testTag("settings_phone_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Phone,
                        contentDescription = null,
                        tint = c.onSurfaceMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phone Number",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.onSurfaceMuted
                        )
                        Text(
                            text = profile?.phone?.takeIf { it.isNotBlank() } ?: "Add phone number",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurface
                        )
                    }
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.primaryText
                    )
                }

                HorizontalDivider(color = c.outlineSubtle)

                // Copyable 10-Digit Public UID Row
                val publicUid = profile?.publicUid.orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = publicUid.length == 10) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Verdant Public UID", publicUid))
                            Toast.makeText(context, "Copied Public UID $publicUid", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .testTag("settings_public_uid_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Badge, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("10-Digit Public UID", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                        Text(
                            text = if (publicUid.length == 10) publicUid else "Allocating unique UID…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = RedHatMono),
                            color = c.onSurface
                        )
                    }
                    if (publicUid.length == 10) {
                        Text("Copy", style = MaterialTheme.typography.labelLarge, color = c.primaryText)
                    }
                }

                HorizontalDivider(color = c.outlineSubtle)

                SettingsSwitchRow(
                    title = "Show on Leaderboard & UID Search",
                    subtitle = if (leaderboardPublic) "Public display name, UID & stats visible" else "Hidden from public search & rankings",
                    checked = leaderboardPublic,
                    testTag = "toggle_leaderboard_public",
                    onCheckedChange = { viewModel.updateSettings(leaderboardPublic = it) }
                )
            }

            // 1B. Offline & Cloud Sync Status Card
            VerdantCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (syncStatus.state) {
                                SyncState.SYNCED -> Icons.Outlined.CloudDone
                                SyncState.OFFLINE, SyncState.LOCAL_ONLY -> Icons.Outlined.CloudOff
                                else -> Icons.Outlined.Sync
                            },
                            contentDescription = null,
                            tint = if (syncStatus.state == SyncState.SYNC_FAILED) c.error else c.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Offline & Cloud Sync", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (syncStatus.state == SyncState.SYNCED) c.primarySoft else c.tertiarySoft
                    ) {
                        Text(
                            text = syncStatus.state.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncStatus.state == SyncState.SYNCED) c.primaryText else c.tertiaryText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Last synced: ${syncStatus.formattedLastSynced()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
                Text(
                    text = "Local offline cache: ~${syncStatus.estimatedCacheKb} KB • Pending ops: ${syncStatus.pendingWritesCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                    color = c.onSurfaceMuted
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { viewModel.syncNow(silent = false) },
                    enabled = syncStatus.isOnline && syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("settings_sync_now_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (syncStatus.state == SyncState.SYNCING) "Syncing…" else "Sync Now")
                }
            }

            // 2. Notification Sounds Card
            VerdantCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Notification Sounds",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap a chime to select it, or press play to preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
                Spacer(Modifier.height(10.dp))

                NotificationSound.entries.forEachIndexed { index, sound ->
                    val isSelected = sound == selectedSound
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) c.surfaceTint else c.surfaceElevated)
                            .clickable {
                                viewModel.updateSettings(selectedSound = sound)
                                ChimeSoundEngine.play(sound)
                                NotificationHelper.lightHaptic(context)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("sound_option_${sound.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                viewModel.updateSettings(selectedSound = sound)
                                ChimeSoundEngine.play(sound)
                                NotificationHelper.lightHaptic(context)
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = c.primary)
                        )
                        Text(
                            text = sound.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = c.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                ChimeSoundEngine.play(sound)
                                NotificationHelper.lightHaptic(context)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sound_preview_${sound.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) c.primarySoft else c.surfaceCanvas),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Preview ${sound.label}",
                                    tint = if (isSelected) c.primaryText else c.onSurfaceMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (index < NotificationSound.entries.lastIndex) {
                        HorizontalDivider(color = c.outlineSubtle.copy(alpha = 0.6f))
                    }
                }
            }

            // 3. Reminder Reliability Card
            VerdantCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = c.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Reminder Reliability",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Sound Effects",
                    subtitle = "Enable gentle chimes on timers and rewards",
                    checked = soundEnabled,
                    testTag = "toggle_sound_enabled",
                    onCheckedChange = { viewModel.updateSettings(soundEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Habit Reminders",
                    subtitle = "Gentle daily nudges for unlogged habits",
                    checked = habitReminders,
                    testTag = "toggle_habit_reminders",
                    onCheckedChange = { viewModel.updateSettings(habitRemindersEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Task Reminders",
                    subtitle = "Time-block task completion alerts",
                    checked = taskReminders,
                    testTag = "toggle_task_reminders",
                    onCheckedChange = { viewModel.updateSettings(taskRemindersEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Calendar Alerts",
                    subtitle = "Advance alerts before scheduled blocks",
                    checked = calendarAlerts,
                    testTag = "toggle_calendar_alerts",
                    onCheckedChange = { viewModel.updateSettings(calendarAlertsEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Pomodoro Chime",
                    subtitle = "Play botanical chime when focus blocks end",
                    checked = pomodoroChime,
                    testTag = "toggle_pomodoro_chime",
                    onCheckedChange = { viewModel.updateSettings(pomodoroChimeEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Daily Reflection Prompts",
                    subtitle = "Evening reminder for your private journal",
                    checked = reflectionReminders,
                    testTag = "toggle_reflection_reminders",
                    onCheckedChange = { viewModel.updateSettings(reflectionRemindersEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Goal Deadlines",
                    subtitle = "Alerts for upcoming & overdue milestones",
                    checked = goalDeadlines,
                    testTag = "toggle_goal_deadlines",
                    onCheckedChange = { viewModel.updateSettings(goalDeadlinesEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Weekly Progress Reports",
                    subtitle = "Summary of weekly growth & study consistency",
                    checked = weeklyReports,
                    testTag = "toggle_weekly_reports",
                    onCheckedChange = { viewModel.updateSettings(weeklyReportsEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Quiet Hours (${profile?.quietHoursStart ?: "22:00"} – ${profile?.quietHoursEnd ?: "07:00"})",
                    subtitle = "Silence sounds & chimes overnight",
                    checked = quietHoursEnabled,
                    testTag = "toggle_quiet_hours",
                    onCheckedChange = { viewModel.updateSettings(quietHoursEnabled = it) }
                )

                Spacer(Modifier.height(12.dp))

                // Permission / Reliability Status Row
                if (!hasNotifPermission) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.tertiarySoft,
                        border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = "Permission needed",
                                tint = c.tertiaryText,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notifications Disabled",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.tertiaryText
                                )
                                Text(
                                    text = "Enable permission so study and habit alerts arrive on time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tertiaryText.copy(alpha = 0.85f)
                                )
                            }
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        openNotificationSettings(context)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.tertiary,
                                    contentColor = c.onTertiary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("fix_notifications_button")
                            ) {
                                Text("Fix Now", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.primarySoft,
                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = c.primaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Alerts Active & Reliable",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    ChimeSoundEngine.play(selectedSound)
                                    NotificationHelper.sendNotification(
                                        context = context,
                                        title = "Verdant Chime Check",
                                        body = "Your ${selectedSound.label} reminders are working great!"
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, c.primary.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("test_notification_button")
                            ) {
                                Text("Test", style = MaterialTheme.typography.labelMedium, color = c.primaryText)
                            }
                        }
                    }
                }
            }

            // 4. Daily Goals & Appearance Card
            VerdantCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = c.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Daily Goals & Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Daily Study Goal Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showStudyGoalDialog = true }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("settings_study_goal_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Study Goal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurface
                        )
                        Text(
                            text = "Target bar shown on Study & Analytics charts",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.secondarySoft)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        val h = dailyGoalMins / 60
                        val m = dailyGoalMins % 60
                        val label = if (h > 0 && m > 0) "${h}h ${m}m" else if (h > 0) "${h}h" else "${m}m"
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono),
                            color = c.secondaryText
                        )
                    }
                }

                HorizontalDivider(color = c.outlineSubtle)

                // Light / Dark Appearance Toggle
                SettingsSwitchRow(
                    title = "Dark Botanical Mode",
                    subtitle = if (darkMode) "Dark foliage theme active" else "Botanical light canvas active",
                    checked = darkMode,
                    testTag = "toggle_dark_mode",
                    onCheckedChange = { viewModel.updateSettings(darkModeEnabled = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                Spacer(Modifier.height(10.dp))

                // Accent Color Picker
                Text("Accent Palette", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AccentThemeOption.entries.forEach { opt ->
                        FilterChip(
                            selected = accentTheme == opt,
                            onClick = { viewModel.updateSettings(accentTheme = opt) },
                            label = { Text(opt.label) },
                            modifier = Modifier.weight(1f).testTag("accent_${opt.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Language Selector (English / Hindi)
                Text("Language / भाषा", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = languageCode != "hi",
                        onClick = { viewModel.updateSettings(languageCode = "en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en")
                    )
                    FilterChip(
                        selected = languageCode == "hi",
                        onClick = { viewModel.updateSettings(languageCode = "hi") },
                        label = { Text("हिन्दी (Hindi)") },
                        modifier = Modifier.testTag("lang_hi")
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Font Size Selector
                Text("Font Size", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FontScaleOption.entries.forEach { opt ->
                        FilterChip(
                            selected = fontScale == opt,
                            onClick = { viewModel.updateSettings(fontScaleMode = opt) },
                            label = { Text(opt.label) },
                            modifier = Modifier.testTag("font_${opt.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Compact Layout Density",
                    subtitle = "Fit more items per screen with tighter card spacing",
                    checked = compactLayout,
                    testTag = "toggle_compact_layout",
                    onCheckedChange = { viewModel.updateSettings(compactLayout = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Reduced Motion",
                    subtitle = "Minimize animations in the garden and transitions",
                    checked = reducedMotion,
                    testTag = "toggle_reduced_motion",
                    onCheckedChange = { viewModel.updateSettings(reducedMotion = it) }
                )
                HorizontalDivider(color = c.outlineSubtle)
                SettingsSwitchRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle tactile vibrations when completing tasks",
                    checked = hapticsEnabled,
                    testTag = "toggle_haptics",
                    onCheckedChange = { viewModel.updateSettings(hapticsEnabled = it) }
                )

                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onOpenDataBackup,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.secondarySoft, contentColor = c.secondaryText),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_open_data_backup")
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Data Export, Backup & Deletion", fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenLegalSupport(LegalAboutTab.SUPPORT) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_open_support")
                    ) {
                        Icon(Icons.Outlined.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Support", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onOpenLegalSupport(LegalAboutTab.PRIVACY_LEGAL) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_open_privacy")
                    ) {
                        Icon(Icons.Outlined.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onOpenLegalSupport(LegalAboutTab.ABOUT_UPDATES) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_open_updates")
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Updates", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Sign Out Button
                OutlinedButton(
                    onClick = { showSignOutConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_sign_out_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = c.errorSoft,
                        contentColor = c.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.SemiBold)
                }
            }

            // Subtle, Professional About & Credits Footer (Dynamic BuildConfig Version)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("settings_credits_footer"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Verdant v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                    color = c.onSurfaceMuted
                )
                Text(
                    text = "Developed by Mahadev • Agency: DevSamp",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceMuted.copy(alpha = 0.85f)
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showNameDialog) {
        var nameInput by remember { mutableStateOf(profile?.displayName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 50) nameInput = it },
                    label = { Text("Your public name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("name_input_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            viewModel.updateSettings(displayName = nameInput.trim())
                            showNameDialog = false
                        }
                    },
                    enabled = nameInput.isNotBlank(),
                    modifier = Modifier.testTag("name_save_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPhoneDialog) {
        var phoneInput by remember { mutableStateOf(profile?.phone.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showPhoneDialog = false },
            title = { Text("Phone Number") },
            text = {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { if (it.length <= 24) phoneInput = it },
                    label = { Text("Phone number") },
                    placeholder = { Text("+1 555 123 4567") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_input_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSettings(phone = phoneInput.trim())
                        showPhoneDialog = false
                    },
                    modifier = Modifier.testTag("phone_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPhoneDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStudyGoalDialog) {
        var sliderMinutes by remember { mutableFloatStateOf(dailyGoalMins.toFloat().coerceIn(30f, 480f)) }
        AlertDialog(
            onDismissRequest = { showStudyGoalDialog = false },
            title = { Text("Daily Study Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val rounded = ((sliderMinutes / 15f).roundToInt() * 15).coerceIn(30, 480)
                    val h = rounded / 60
                    val m = rounded % 60
                    Text(
                        text = if (h > 0 && m > 0) "$h hr $m min / day" else if (h > 0) "$h hours / day" else "$m min / day",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RedHatMono),
                        color = c.primaryText
                    )
                    Slider(
                        value = sliderMinutes,
                        onValueChange = { sliderMinutes = it },
                        valueRange = 30f..480f,
                        steps = 29,
                        colors = SliderDefaults.colors(
                            thumbColor = c.primary,
                            activeTrackColor = c.primary
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60, 120, 180, 240).forEach { preset ->
                            FilterChip(
                                selected = rounded == preset,
                                onClick = { sliderMinutes = preset.toFloat() },
                                label = { Text("${preset / 60}h") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rounded = ((sliderMinutes / 15f).roundToInt() * 15).coerceIn(30, 480)
                        viewModel.updateSettings(dailyStudyGoalMinutes = rounded.toLong())
                        showStudyGoalDialog = false
                    },
                    modifier = Modifier.testTag("study_goal_save_button")
                ) {
                    Text("Save Goal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStudyGoalDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out of Verdant?") },
            text = {
                Text("Your habits, study analytics, calendar events, and virtual garden remain safely synced to your Google account.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        signOutUser(credentialManager, scope)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.error,
                        contentColor = c.onError
                    ),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Stay Signed In")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = VerdantTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceMuted
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onPrimary,
                checkedTrackColor = c.primary
            )
        )
    }
}

private fun openNotificationSettings(context: android.content.Context) {
    runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

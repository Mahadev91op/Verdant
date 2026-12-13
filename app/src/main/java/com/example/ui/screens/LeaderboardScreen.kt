package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.LeaderboardEntry
import com.example.data.PublicUidGenerator
import com.example.data.PublicUidProfile
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.UidSearchUiState
import java.util.Locale

private enum class LeaderboardMetric(val label: String, val tag: String) {
    WEEKLY_XP("Weekly XP", "lb_tab_xp"),
    MONTHLY_XP("Monthly XP", "lb_tab_monthly_xp"),
    ALL_TIME_XP("Lifetime XP", "lb_tab_lifetime_xp"),
    STUDY_HOURS("Study Hours", "lb_tab_study"),
    HABIT_CONSISTENCY("Habit %", "lb_tab_habit"),
    ACTIVITIES("Activities", "lb_tab_activities"),
    LONGEST_STREAK("Streak", "lb_tab_streak")
}

private val GoldMedal = Color(0xFFF59E0B)
private val SilverMedal = Color(0xFF94A3B8)
private val BronzeMedal = Color(0xFFD97706)

@Composable
fun LeaderboardScreen(
    entries: List<LeaderboardEntry>,
    currentUserId: String,
    isLoading: Boolean,
    isPublicProfile: Boolean = true,
    onTogglePublicProfile: (Boolean) -> Unit = {},
    uidSearchState: UidSearchUiState = UidSearchUiState.Idle,
    onSearchByUid: (String) -> Unit = {},
    onClearUidSearch: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val c = VerdantTheme.colors
    var selectedMetric by remember { mutableStateOf(LeaderboardMetric.WEEKLY_XP) }
    var uidQuery by remember { mutableStateOf("") }
    var visibleLimit by remember { mutableIntStateOf(20) }

    val sortedEntries = remember(entries, selectedMetric) {
        entries.filter { it.publicVisible || it.userId == currentUserId }.sortedWith(
            compareByDescending<LeaderboardEntry> { entry ->
                when (selectedMetric) {
                    LeaderboardMetric.WEEKLY_XP -> entry.weeklyXp
                    LeaderboardMetric.MONTHLY_XP -> entry.monthlyXp
                    LeaderboardMetric.ALL_TIME_XP -> entry.allTimeXp
                    LeaderboardMetric.STUDY_HOURS -> entry.studyMinutes
                    LeaderboardMetric.HABIT_CONSISTENCY -> entry.habitConsistency
                    LeaderboardMetric.ACTIVITIES -> entry.totalCompletedActivities
                    LeaderboardMetric.LONGEST_STREAK -> entry.longestStreak
                }
            }.thenByDescending { it.gardenLevel }
                .thenBy { it.displayName.lowercase(Locale.getDefault()) }
        )
    }

    val top20 = remember(sortedEntries, visibleLimit) { sortedEntries.take(visibleLimit) }
    val podiumEntries = remember(top20) { top20.take(3) }
    val listEntries = remember(top20) { if (top20.size > 3) top20.drop(3) else emptyList() }
    val currentUserRankIndex = remember(sortedEntries, currentUserId) {
        sortedEntries.indexOfFirst { it.userId == currentUserId }
    }
    val pinnedUserOutsideTop20 = remember(sortedEntries, currentUserRankIndex, visibleLimit) {
        if (currentUserRankIndex >= visibleLimit) sortedEntries[currentUserRankIndex] else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        // Top Header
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
                    .testTag("leaderboard_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = c.onSurface
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Top Performers",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.onSurface
                )
                Text(
                    text = if (sortedEntries.isEmpty()) "Community garden rankings" else "${sortedEntries.size} active growers",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.tertiarySoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = c.tertiaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (currentUserRankIndex >= 0) "#${currentUserRankIndex + 1}" else "Top 20",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                        color = c.tertiaryText
                    )
                }
            }
        }

        // Privacy Participation Strip (One-tap Hide/Show)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (isPublicProfile) c.primarySoft else c.surfaceElevated,
            border = BorderStroke(1.dp, if (isPublicProfile) c.primary.copy(alpha = 0.25f) else c.outlineSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPublicProfile) "Public Ranking Active" else "Profile Hidden from Community",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isPublicProfile) c.primaryText else c.onSurface
                    )
                    Text(
                        text = "Only display name & activity stats appear — never email, notes, or journal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceMuted
                    )
                }
                Switch(
                    checked = isPublicProfile,
                    onCheckedChange = onTogglePublicProfile,
                    modifier = Modifier.testTag("leaderboard_privacy_switch")
                )
            }
        }

        // Exact 10-Digit Public UID Search Bar (Strictly Non-PII Lookup)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = uidQuery,
                onValueChange = { uidQuery = PublicUidGenerator.sanitizeInput(it) },
                placeholder = { Text("Search exact 10-digit Public UID") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("uid_search_input")
            )
            Button(
                onClick = { onSearchByUid(uidQuery) },
                enabled = uidQuery.length == 10 && uidSearchState !is UidSearchUiState.Searching,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("uid_search_button")
            ) {
                if (uidSearchState is UidSearchUiState.Searching) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = c.onPrimary)
                } else {
                    Text("Find")
                }
            }
        }

        if (uidSearchState is UidSearchUiState.NotFound) {
            Text(
                text = "No public profile found for UID ${uidSearchState.query} (either doesn't exist or user enabled Private mode).",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceMuted,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
            )
        } else if (uidSearchState is UidSearchUiState.Error) {
            Text(
                text = uidSearchState.message,
                style = MaterialTheme.typography.bodySmall,
                color = c.error,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
            )
        }

        // Metric Filter Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LeaderboardMetric.entries) { metric ->
                val selected = metric == selectedMetric
                FilterChip(
                    selected = selected,
                    onClick = { selectedMetric = metric },
                    label = { Text(metric.label) },
                    modifier = Modifier.testTag(metric.tag)
                )
            }
        }

        if (isLoading && sortedEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = c.primary)
            }
        } else if (sortedEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VerdantCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = c.tertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Rankings Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.onSurface
                        )
                        Text(
                            text = "Complete tasks, habits, or study sessions to appear on the community leaderboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Visual Top 3 Podium
                item(key = "podium") {
                    PodiumSection(
                        podium = podiumEntries,
                        metric = selectedMetric,
                        currentUserId = currentUserId
                    )
                }

                if (listEntries.isNotEmpty()) {
                    item(key = "list_header") {
                        Text(
                            text = "Rankings",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.onSurfaceMuted,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }

                    itemsIndexed(
                        items = listEntries,
                        key = { _, item -> item.userId.ifBlank { item.id } }
                    ) { idx, entry ->
                        val rank = idx + 4
                        LeaderboardRow(
                            rank = rank,
                            entry = entry,
                            metric = selectedMetric,
                            isCurrentUser = entry.userId == currentUserId
                        )
                    }
                    if (sortedEntries.size > visibleLimit) {
                        item(key = "lb_load_more") {
                            OutlinedButton(
                                onClick = { visibleLimit += 20 },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Load More (${sortedEntries.size - visibleLimit} remaining)")
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        // Pinned current user rank card if outside Top 20
        if (pinnedUserOutsideTop20 != null) {
            Surface(
                color = c.surfaceElevated,
                border = BorderStroke(1.dp, c.primary.copy(alpha = 0.4f)),
                shadowElevation = 8.dp
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    LeaderboardRow(
                        rank = currentUserRankIndex + 1,
                        entry = pinnedUserOutsideTop20,
                        metric = selectedMetric,
                        isCurrentUser = true
                    )
                }
            }
        }
    }

    // Strictly Non-PII Public Profile Dialog when UID Search Finds a Match
    if (uidSearchState is UidSearchUiState.Found) {
        PublicProfileModal(
            profile = uidSearchState.profile,
            onDismiss = onClearUidSearch
        )
    }
}

@Composable
private fun PublicProfileModal(
    profile: PublicUidProfile,
    onDismiss: () -> Unit
) {
    val c = VerdantTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GrowerAvatar(
                    displayName = profile.displayName,
                    photoUrl = profile.photoUrl,
                    size = 48.dp,
                    borderColor = c.primary
                )
                Column {
                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Text(
                        text = "UID ${profile.publicUid} • Lv.${profile.gardenLevel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                        color = c.primaryText
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = c.primarySoft) {
                    Text(
                        text = "Rank: ${profile.badge}",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.primaryText,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                PublicStatLine("Lifetime XP", "${profile.allTimeXp} XP")
                PublicStatLine("Weekly XP", "${profile.weeklyXp} XP")
                PublicStatLine("365-Day Active Journey", "Day ${profile.activeDayCount} / 365")
                PublicStatLine("Study Logged", "${profile.studyMinutes / 60}h ${profile.studyMinutes % 60}m")
                PublicStatLine("Habit Consistency", "${profile.habitConsistency}%")
                PublicStatLine("Longest Streak", "${profile.longestStreak} days")
                PublicStatLine("Completed Activities", "${profile.totalCompletedActivities}")
                PublicStatLine("Achievements", "${profile.achievementsCount}")
                Text(
                    text = "Only public profile stats are shared. Email, journal, notes, and private schedules are never exposed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceMuted
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("close_public_profile_dialog")) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun PublicStatLine(label: String, value: String) {
    val c = VerdantTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono), color = c.onSurface)
    }
}

@Composable
private fun PodiumSection(
    podium: List<LeaderboardEntry>,
    metric: LeaderboardMetric,
    currentUserId: String
) {
    val c = VerdantTheme.colors
    val first = podium.getOrNull(0)
    val second = podium.getOrNull(1)
    val third = podium.getOrNull(2)

    VerdantCard(
        containerColor = c.surfaceElevated,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // 2nd Place (Left)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                if (second != null) {
                    PodiumColumn(
                        rank = 2,
                        entry = second,
                        metric = metric,
                        medalColor = SilverMedal,
                        pedestalHeight = 56.dp,
                        avatarSize = 52.dp,
                        isCurrentUser = second.userId == currentUserId
                    )
                }
            }

            // 1st Place (Center, Elevated)
            Box(modifier = Modifier.weight(1.15f), contentAlignment = Alignment.BottomCenter) {
                if (first != null) {
                    PodiumColumn(
                        rank = 1,
                        entry = first,
                        metric = metric,
                        medalColor = GoldMedal,
                        pedestalHeight = 76.dp,
                        avatarSize = 62.dp,
                        isCurrentUser = first.userId == currentUserId
                    )
                }
            }

            // 3rd Place (Right)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                if (third != null) {
                    PodiumColumn(
                        rank = 3,
                        entry = third,
                        metric = metric,
                        medalColor = BronzeMedal,
                        pedestalHeight = 44.dp,
                        avatarSize = 48.dp,
                        isCurrentUser = third.userId == currentUserId
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    rank: Int,
    entry: LeaderboardEntry,
    metric: LeaderboardMetric,
    medalColor: Color,
    pedestalHeight: Dp,
    avatarSize: Dp,
    isCurrentUser: Boolean
) {
    val c = VerdantTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            GrowerAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = avatarSize,
                borderColor = medalColor
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(medalColor)
                    .border(2.dp, c.surfaceElevated, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RedHatMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }

        Text(
            text = if (isCurrentUser) "${entry.displayName.substringBefore(" ")} (You)" else entry.displayName.substringBefore(" "),
            style = MaterialTheme.typography.labelLarge,
            color = c.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Lv.${entry.gardenLevel} • ${entry.badge.substringBefore(" ")}",
            style = MaterialTheme.typography.labelSmall,
            color = c.onSurfaceMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            medalColor.copy(alpha = 0.22f),
                            medalColor.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = medalColor.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatMetricValue(entry, metric),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RedHatMono,
                    fontWeight = FontWeight.Bold
                ),
                color = c.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    metric: LeaderboardMetric,
    isCurrentUser: Boolean
) {
    val c = VerdantTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUser) c.surfaceTint else c.surfaceElevated,
        border = BorderStroke(
            width = if (isCurrentUser) 1.5.dp else 1.dp,
            color = if (isCurrentUser) c.primary else c.outlineSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = RedHatMono),
                color = if (isCurrentUser) c.primaryText else c.onSurfaceMuted,
                modifier = Modifier.width(34.dp)
            )

            GrowerAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = 42.dp,
                borderColor = if (isCurrentUser) c.primary else c.outlineSubtle
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.primarySoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "You",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.primaryText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "Lv.${entry.gardenLevel} • ${entry.badge}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val metricIcon = when (metric) {
                    LeaderboardMetric.WEEKLY_XP, LeaderboardMetric.MONTHLY_XP, LeaderboardMetric.ALL_TIME_XP -> Icons.Filled.WbSunny
                    LeaderboardMetric.STUDY_HOURS -> Icons.Filled.Schedule
                    LeaderboardMetric.HABIT_CONSISTENCY -> Icons.Filled.CheckCircle
                    LeaderboardMetric.ACTIVITIES -> Icons.Filled.EmojiEvents
                    LeaderboardMetric.LONGEST_STREAK -> Icons.Filled.LocalFireDepartment
                }
                val metricTint = when (metric) {
                    LeaderboardMetric.WEEKLY_XP, LeaderboardMetric.MONTHLY_XP, LeaderboardMetric.ALL_TIME_XP -> c.primary
                    LeaderboardMetric.STUDY_HOURS -> c.secondary
                    LeaderboardMetric.HABIT_CONSISTENCY -> c.primary
                    LeaderboardMetric.ACTIVITIES -> c.secondary
                    LeaderboardMetric.LONGEST_STREAK -> c.tertiary
                }
                Icon(
                    imageVector = metricIcon,
                    contentDescription = null,
                    tint = metricTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = formatMetricValue(entry, metric),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RedHatMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = c.onSurface
                )
            }
        }
    }
}

@Composable
fun GrowerAvatar(
    displayName: String,
    photoUrl: String?,
    size: Dp,
    borderColor: Color
) {
    val c = VerdantTheme.colors
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "V" }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(c.primarySoft)
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall,
            color = c.primaryText,
            fontWeight = FontWeight.Bold
        )
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

private fun formatMetricValue(entry: LeaderboardEntry, metric: LeaderboardMetric): String {
    return when (metric) {
        LeaderboardMetric.WEEKLY_XP -> "${entry.weeklyXp} XP"
        LeaderboardMetric.MONTHLY_XP -> "${entry.monthlyXp} XP"
        LeaderboardMetric.ALL_TIME_XP -> "${entry.allTimeXp} XP"
        LeaderboardMetric.STUDY_HOURS -> {
            val hours = entry.studyMinutes / 60.0
            if (entry.studyMinutes < 60) "${entry.studyMinutes}m"
            else String.format(Locale.getDefault(), "%.1fh", hours)
        }
        LeaderboardMetric.HABIT_CONSISTENCY -> "${entry.habitConsistency}%"
        LeaderboardMetric.ACTIVITIES -> "${entry.totalCompletedActivities}"
        LeaderboardMetric.LONGEST_STREAK -> "${entry.longestStreak}d"
    }
}

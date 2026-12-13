package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.example.data.SyncState
import com.example.data.SyncStatusSnapshot
import com.example.data.UserProfile
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme

enum class HubDestination {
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

@Composable
fun GrowthHubScreen(
    profile: UserProfile?,
    overallGrowthScore: Int,
    activeGoalsCount: Int,
    skillsCount: Int,
    activeRoutinesCount: Int,
    journalCount: Int,
    notesCount: Int,
    unclaimedAchievementsCount: Int,
    syncStatus: SyncStatusSnapshot = SyncStatusSnapshot(),
    onManualSyncNow: () -> Unit = {},
    onNavigate: (HubDestination) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.back,
                            tint = c.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.hubTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.onSurface
                        )
                        Text(
                            text = s.hubSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    }
                }
            }

            // Gamer-Inspired Botanical Profile Card (Display Name, Rank, Level Progress Bar, 10-Digit Public UID, Sync Pill)
            item {
                val context = LocalContext.current
                val levelInfo = profile?.levelInfo ?: com.example.data.LevelProgression.fromXp(0L)
                val publicUid = profile?.publicUid.orEmpty()
                VerdantCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_personal_growth_hero"),
                    onClick = { onNavigate(HubDestination.PERSONAL_GROWTH) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = profile?.displayName?.ifBlank { "Verdant Grower" } ?: "Verdant Grower",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(shape = CircleShape, color = c.primarySoft) {
                                    Text(
                                        text = "Lv.${levelInfo.level}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                        color = c.primaryText,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${levelInfo.rankTitle} • Active Day ${profile?.activeDayCount ?: 1}/365 • ${profile?.gardenCoins ?: 0} Coins",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.primarySoft,
                            border = BorderStroke(1.dp, c.primary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$overallGrowthScore",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = RedHatMono),
                                    color = c.primaryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Growth",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.primaryText
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    // XP Level Progress Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Level ${levelInfo.level} → ${levelInfo.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceMuted
                        )
                        Text(
                            text = "${levelInfo.xpIntoLevel} / ${levelInfo.xpForNextLevel} XP",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                            color = c.primaryText
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { levelInfo.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = c.primary,
                        trackColor = c.surfaceCanvas
                    )

                    Spacer(Modifier.height(10.dp))
                    // Copyable 10-Digit Public UID + Live Sync Status Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (publicUid.length == 10) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = c.surfaceCanvas,
                                border = BorderStroke(1.dp, c.outlineSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Verdant Public UID", publicUid))
                                        Toast.makeText(context, "Public UID $publicUid copied!", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("hub_copy_public_uid")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "UID $publicUid",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                        color = c.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy Public UID",
                                        tint = c.onSurfaceMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        } else {
                            Text("Generating UID…", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                        }

                        val syncColor = when (syncStatus.state) {
                            SyncState.SYNCED -> c.primaryText
                            SyncState.SYNCING -> c.secondaryText
                            SyncState.SYNC_FAILED -> c.error
                            else -> c.tertiaryText
                        }
                        val syncBg = when (syncStatus.state) {
                            SyncState.SYNCED -> c.primarySoft
                            SyncState.SYNCING -> c.secondarySoft
                            SyncState.SYNC_FAILED -> c.errorSoft
                            else -> c.tertiarySoft
                        }
                        Surface(
                            shape = CircleShape,
                            color = syncBg,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onManualSyncNow() }
                                .testTag("hub_sync_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (syncStatus.state) {
                                        SyncState.SYNCED -> Icons.Filled.CloudDone
                                        SyncState.OFFLINE, SyncState.LOCAL_ONLY -> Icons.Filled.CloudOff
                                        else -> Icons.Filled.Sync
                                    },
                                    contentDescription = "Sync status",
                                    tint = syncColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = syncStatus.state.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = syncColor
                                )
                            }
                        }
                    }
                }
            }

            // Growth & Execution section
            item {
                SectionLabel("GROWTH & EXECUTION")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubTile(
                        title = s.personalGrowth,
                        subtitle = s.personalGrowthSub,
                        icon = Icons.Outlined.AutoGraph,
                        accentBg = c.primarySoft,
                        accentFg = c.primaryText,
                        badge = "$overallGrowthScore/100",
                        testTag = "hub_tile_personal_growth",
                        onClick = { onNavigate(HubDestination.PERSONAL_GROWTH) }
                    )
                    HubTile(
                        title = s.goals,
                        subtitle = s.goalsSub,
                        icon = Icons.Outlined.Flag,
                        accentBg = c.secondarySoft,
                        accentFg = c.secondaryText,
                        badge = if (activeGoalsCount > 0) "$activeGoalsCount active" else null,
                        testTag = "hub_tile_goals",
                        onClick = { onNavigate(HubDestination.GOALS) }
                    )
                    HubTile(
                        title = s.skills,
                        subtitle = s.skillsSub,
                        icon = Icons.Outlined.Psychology,
                        accentBg = c.primarySoft,
                        accentFg = c.primaryText,
                        badge = if (skillsCount > 0) "$skillsCount tracked" else null,
                        testTag = "hub_tile_skills",
                        onClick = { onNavigate(HubDestination.SKILLS) }
                    )
                    HubTile(
                        title = s.routines,
                        subtitle = s.routinesSub,
                        icon = Icons.Outlined.EventRepeat,
                        accentBg = c.tertiarySoft,
                        accentFg = c.tertiaryText,
                        badge = if (activeRoutinesCount > 0) "$activeRoutinesCount active" else null,
                        testTag = "hub_tile_routines",
                        onClick = { onNavigate(HubDestination.ROUTINES) }
                    )
                }
            }

            // Reflection & Knowledge section
            item {
                SectionLabel("REFLECTION & KNOWLEDGE")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubTile(
                        title = s.journal,
                        subtitle = s.journalSub,
                        icon = Icons.Outlined.MenuBook,
                        accentBg = c.secondarySoft,
                        accentFg = c.secondaryText,
                        badge = if (journalCount > 0) "$journalCount private" else "Private",
                        testTag = "hub_tile_journal",
                        onClick = { onNavigate(HubDestination.JOURNAL) }
                    )
                    HubTile(
                        title = s.notesVault,
                        subtitle = s.notesVaultSub,
                        icon = Icons.Outlined.Description,
                        accentBg = c.primarySoft,
                        accentFg = c.primaryText,
                        badge = if (notesCount > 0) "$notesCount notes" else null,
                        testTag = "hub_tile_notes",
                        onClick = { onNavigate(HubDestination.NOTES_VAULT) }
                    )
                }
            }

            // Community, Rewards & System section
            item {
                SectionLabel("REWARDS, COMMUNITY & DATA")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val activeDay = (profile?.activeDayCount ?: 1L).toInt().coerceIn(1, 365)
                    val unclaimedActiveDays = (1..activeDay).count { d ->
                        profile?.claimedActiveDays?.none { it.toInt() == d } ?: true
                    }
                    HubTile(
                        title = "365-Day Active Journey",
                        subtitle = "Active-day milestones & immutable XP ledger",
                        icon = Icons.Outlined.WorkspacePremium,
                        accentBg = c.primarySoft,
                        accentFg = c.primaryText,
                        badge = if (unclaimedActiveDays > 0) "Day $activeDay • Claim!" else "Day $activeDay/365",
                        testTag = "hub_tile_active_day_365",
                        onClick = { onNavigate(HubDestination.ACTIVE_DAY_365) }
                    )
                    HubTile(
                        title = s.achievements,
                        subtitle = s.achievementsSub,
                        icon = Icons.Outlined.MilitaryTech,
                        accentBg = c.tertiarySoft,
                        accentFg = c.tertiaryText,
                        badge = if (unclaimedAchievementsCount > 0) "$unclaimedAchievementsCount ready!" else null,
                        testTag = "hub_tile_achievements",
                        onClick = { onNavigate(HubDestination.ACHIEVEMENTS) }
                    )
                    HubTile(
                        title = s.leaderboard,
                        subtitle = "Community rankings & 10-digit UID profile search",
                        icon = Icons.Outlined.EmojiEvents,
                        accentBg = c.tertiarySoft,
                        accentFg = c.tertiaryText,
                        badge = if (profile?.leaderboardPublic == false) "Hidden" else "Public",
                        testTag = "hub_tile_leaderboard",
                        onClick = { onNavigate(HubDestination.LEADERBOARD) }
                    )
                    HubTile(
                        title = "Home Screen Widgets",
                        subtitle = "25 native Android widgets × 10 Botanical styles",
                        icon = Icons.Outlined.Widgets,
                        accentBg = c.primarySoft,
                        accentFg = c.primaryText,
                        badge = "25 Widgets",
                        testTag = "hub_tile_widget_studio",
                        onClick = { onNavigate(HubDestination.WIDGET_STUDIO) }
                    )
                    HubTile(
                        title = s.dataBackup,
                        subtitle = s.dataBackupSub,
                        icon = Icons.Outlined.CloudDownload,
                        accentBg = c.secondarySoft,
                        accentFg = c.secondaryText,
                        badge = "CSV • JSON • PDF",
                        testTag = "hub_tile_data_backup",
                        onClick = { onNavigate(HubDestination.DATA_BACKUP) }
                    )
                    HubTile(
                        title = "Support, Legal & Updates",
                        subtitle = "WhatsApp/Email support, DPDP privacy, & release check",
                        icon = Icons.Outlined.SupportAgent,
                        accentBg = c.secondarySoft,
                        accentFg = c.secondaryText,
                        badge = null,
                        testTag = "hub_tile_legal_support",
                        onClick = { onNavigate(HubDestination.LEGAL_SUPPORT) }
                    )
                    HubTile(
                        title = s.settings,
                        subtitle = s.settingsSub,
                        icon = Icons.Outlined.Settings,
                        accentBg = c.surfaceCanvas,
                        accentFg = c.onSurface,
                        badge = null,
                        testTag = "hub_tile_settings",
                        onClick = { onNavigate(HubDestination.SETTINGS) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = VerdantTheme.colors.onSurfaceMuted,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun HubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentBg: Color,
    accentFg: Color,
    badge: String?,
    testTag: String,
    onClick: () -> Unit
) {
    val c = VerdantTheme.colors
    VerdantCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badge != null) {
                Surface(shape = CircleShape, color = accentBg) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = c.onSurfaceMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.EcosystemViewModel

@Composable
fun AchievementsScreen(
    profile: UserProfile?,
    evaluatedAchievements: List<EvaluatedAchievement>,
    claimedRecords: List<AchievementRecord>,
    ecosystemViewModel: EcosystemViewModel,
    onOpenDailyReward: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val todayKey = remember { DateUtils.todayDateKey() }

    val claimedCount = evaluatedAchievements.count { it.isClaimed }
    val readyToClaimCount = evaluatedAchievements.count { it.isUnlocked && !it.isClaimed }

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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("achievements_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                    }
                    Column {
                        Text(s.achievements, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                        Text("$claimedCount/${evaluatedAchievements.size} milestones claimed", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                    }
                }
            }

            // Reward Summary + Daily Check-in shortcut
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("7-Day Check-In Cycle", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            val claimedToday = profile?.lastCheckInDate == todayKey
                            Text(
                                text = if (claimedToday) "Today's check-in claimed • Day ${profile?.checkInCycleDay ?: 1}" else "Your daily check-in reward is ready!",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (claimedToday) c.onSurfaceMuted else c.tertiaryText
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenDailyReward,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = c.tertiarySoft,
                                contentColor = c.tertiaryText
                            ),
                            modifier = Modifier.testTag("open_daily_checkin_from_rewards")
                        ) {
                            Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check-In")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatChip("Sunlight XP", "${profile?.sunlightXp ?: 0}", c.tertiarySoft, c.tertiaryText)
                        StatChip("Coins", "${profile?.gardenCoins ?: 0}", c.primarySoft, c.primaryText)
                        StatChip("Freezes", "${profile?.streakFreezes ?: 0}", c.secondarySoft, c.secondaryText)
                    }
                }
            }

            if (readyToClaimCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.primarySoft,
                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$readyToClaimCount milestone reward${if (readyToClaimCount > 1) "s" else ""} ready to claim below!",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.primaryText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            items(evaluatedAchievements, key = { it.definition.id }) { item ->
                val def = item.definition
                VerdantCard(modifier = Modifier.fillMaxWidth().testTag("achievement_${def.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    item.isClaimed -> c.primarySoft
                                    item.isUnlocked -> c.tertiarySoft
                                    else -> c.surfaceCanvas
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when {
                                            item.isClaimed -> Icons.Filled.Verified
                                            item.isUnlocked -> Icons.Filled.MilitaryTech
                                            else -> Icons.Outlined.Lock
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            item.isClaimed -> c.primaryText
                                            item.isUnlocked -> c.tertiaryText
                                            else -> c.onSurfaceMuted
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(def.title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                Text(def.description, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "+${def.xpReward} XP • +${def.coinReward} Coins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.tertiaryText
                                )
                            }
                        }

                        if (item.isClaimed) {
                            Surface(shape = CircleShape, color = c.primarySoft) {
                                Text("Claimed", style = MaterialTheme.typography.labelSmall, color = c.primaryText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        } else if (item.isUnlocked) {
                            Button(
                                onClick = { ecosystemViewModel.claimAchievement(def) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("claim_achievement_${def.id}")
                            ) {
                                Text("Claim", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = "${item.currentValue}/${def.targetValue}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                color = c.onSurfaceMuted
                            )
                        }
                    }

                    if (!item.isClaimed) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = if (item.isUnlocked) c.tertiary else c.primary,
                            trackColor = c.surfaceEmerald
                        )
                    }
                }
            }

            if (claimedRecords.isNotEmpty()) {
                item {
                    Text("REWARD HISTORY", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                }
                items(claimedRecords, key = { it.id }) { rec ->
                    VerdantCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                Text(rec.category, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                            }
                            Text(
                                text = "+${rec.xpAwarded} XP • +${rec.coinsAwarded} Coins",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                color = c.primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.StatChip(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier.weight(1f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = RedHatMono), color = fg, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

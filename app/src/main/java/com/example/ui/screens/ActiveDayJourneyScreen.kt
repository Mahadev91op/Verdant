package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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

@Composable
fun ActiveDayJourneyScreen(
    profile: UserProfile?,
    ledger: List<LedgerTransaction>,
    isOnline: Boolean,
    onClaimDay: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors

    val activeDayCount = (profile?.activeDayCount ?: 1L).toInt().coerceIn(1, 365)
    val claimedSet = remember(profile?.claimedActiveDays) {
        profile?.claimedActiveDays?.map { it.toInt() }?.toSet() ?: emptySet()
    }
    val nextClaimableDay = remember(activeDayCount, claimedSet) {
        (1..activeDayCount).firstOrNull { !claimedSet.contains(it) }
    }

    var selectedTierIndex by remember {
        mutableIntStateOf(
            ActiveDayCatalog.tierRanges.indexOfFirst { activeDayCount in it.second }.coerceAtLeast(0)
        )
    }
    val selectedRange = ActiveDayCatalog.tierRanges[selectedTierIndex].second
    val tierRewards = remember(selectedTierIndex) {
        ActiveDayCatalog.entries.filter { it.dayNumber in selectedRange }
    }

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
                    .testTag("active_day_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.onSurface)
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("365-Day Active Journey", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                Text(
                    text = "Counts active days you open Verdant — missed days never reset you",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Progress Card
            item {
                VerdantCard(containerColor = c.surfaceTint, borderColor = c.primary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ACTIVE DAY $activeDayCount / 365",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono),
                                    color = c.primaryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (isOnline) c.primarySoft else c.tertiarySoft
                                ) {
                                    Text(
                                        text = if (isOnline) "Cloud Synced" else "Provisional Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) c.primaryText else c.tertiaryText,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ActiveDayCatalog.getReward(activeDayCount).tierName,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface
                            )
                            Text(
                                text = "${claimedSet.size} of $activeDayCount unlocked days claimed",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.surfaceElevated,
                            border = BorderStroke(1.dp, c.primary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${((activeDayCount / 365f) * 100f).toInt()}%",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = RedHatMono),
                                    color = c.primaryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Year", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (activeDayCount / 365f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = c.primary,
                        trackColor = c.surfaceElevated
                    )

                    if (nextClaimableDay != null) {
                        val reward = ActiveDayCatalog.getReward(nextClaimableDay)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onClaimDay(nextClaimableDay) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("claim_next_active_day_button")
                        ) {
                            Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Claim Day $nextClaimableDay (+${reward.xp} XP, +${reward.coins} Coins)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Tier Filter Strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ActiveDayCatalog.tierRanges.indices.toList()) { idx ->
                        val (label, _) = ActiveDayCatalog.tierRanges[idx]
                        FilterChip(
                            selected = selectedTierIndex == idx,
                            onClick = { selectedTierIndex = idx },
                            label = { Text(label) },
                            modifier = Modifier.testTag("active_day_tier_$idx")
                        )
                    }
                }
            }

            // Day Reward Cards for Selected Tier
            items(items = tierRewards, key = { it.dayNumber }) { reward ->
                val isClaimed = claimedSet.contains(reward.dayNumber)
                val isUnlocked = reward.dayNumber <= activeDayCount
                val isCurrent = reward.dayNumber == activeDayCount
                val rarityBg = when (reward.rarity) {
                    RewardRarity.LEGENDARY -> c.tertiarySoft
                    RewardRarity.EPIC -> c.secondarySoft
                    RewardRarity.RARE -> c.primarySoft
                    else -> c.surfaceCanvas
                }
                val rarityFg = when (reward.rarity) {
                    RewardRarity.LEGENDARY -> c.tertiaryText
                    RewardRarity.EPIC -> c.secondaryText
                    RewardRarity.RARE -> c.primaryText
                    else -> c.onSurfaceMuted
                }

                VerdantCard(
                    borderColor = when {
                        isCurrent -> c.primary
                        reward.milestoneTag != null -> c.tertiary.copy(alpha = 0.45f)
                        else -> c.outlineSubtle
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isClaimed -> c.primarySoft
                                isUnlocked -> c.tertiarySoft
                                else -> c.surfaceCanvas
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "D${reward.dayNumber}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = RedHatMono),
                                    color = when {
                                        isClaimed -> c.primaryText
                                        isUnlocked -> c.tertiaryText
                                        else -> c.onSurfaceMuted
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = reward.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(shape = CircleShape, color = rarityBg) {
                                    Text(
                                        text = reward.milestoneTag ?: reward.rarity.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = rarityFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = reward.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("+${reward.xp} XP • +${reward.coins} Coins • +${reward.waterDrops} Drops")
                                    if (reward.streakFreezes > 0) append(" • +${reward.streakFreezes} Freeze")
                                    if (!reward.badgeName.isNullOrBlank()) append(" • Badge: ${reward.badgeName}")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                color = c.primaryText
                            )
                        }

                        when {
                            isClaimed -> {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Claimed",
                                    tint = c.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            isUnlocked -> {
                                Button(
                                    onClick = { onClaimDay(reward.dayNumber) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("claim_day_${reward.dayNumber}")
                                ) {
                                    Text("Claim", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Locked",
                                    tint = c.onSurfaceMuted.copy(alpha = 0.6f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Immutable XP / Coins Ledger
            if (ledger.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "RECENT REWARD LEDGER (IMMUTABLE)",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceMuted,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
                items(items = ledger.take(10), key = { it.id.ifBlank { it.txId } }) { tx ->
                    VerdantCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.description.ifBlank { tx.source }, style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                Text(
                                    text = if (tx.provisional) "${tx.source} • Provisional (offline)" else "${tx.source} • Verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurfaceMuted
                                )
                            }
                            Text(
                                text = "${if (tx.delta >= 0) "+" else ""}${tx.delta} ${tx.currency}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono),
                                color = if (tx.delta >= 0) c.primaryText else c.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

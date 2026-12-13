package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.ChimeSoundEngine
import com.example.audio.NotificationHelper
import com.example.data.*
import com.example.ui.components.IsometricGardenCanvas
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.VerdantViewModel

@Composable
fun GardenScreen(
    profile: UserProfile?,
    plots: List<GardenPlot>,
    viewModel: VerdantViewModel,
    onOpenLeaderboard: () -> Unit,
    onUnlockDecoration: (GardenDecoration) -> Unit = {},
    onToggleDecoration: (GardenDecoration) -> Unit = {}
) {
    val c = VerdantTheme.colors
    val context = LocalContext.current
    var selectedPlotIndex by remember { mutableIntStateOf(4) }
    var waterAnimTick by remember { mutableIntStateOf(0) }
    var showShopDialog by remember { mutableStateOf(false) }
    var showPlantPicker by remember { mutableStateOf(false) }

    val selectedPlot = remember(plots, selectedPlotIndex) {
        plots.firstOrNull { it.plotIndex.toInt() == selectedPlotIndex }
    }
    val hasHarvestable = remember(plots) { plots.any { it.canHarvestToday } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(c.secondarySoft, c.surfaceTint, c.surfaceEmerald)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Floating Frosted-White HUD Bar (exact Stitch Garden HUD)
            Surface(
                shape = CircleShape,
                color = c.surfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, c.outlineSubtle),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudMetric(
                            icon = Icons.Filled.WbSunny,
                            tint = c.tertiaryText,
                            label = "${profile?.sunlightXp ?: 0} XP"
                        )
                        HudMetric(
                            icon = Icons.Filled.WaterDrop,
                            tint = c.secondaryText,
                            label = "${profile?.waterDrops ?: 0}"
                        )
                        HudMetric(
                            icon = Icons.Filled.MonetizationOn,
                            tint = c.tertiaryText,
                            label = "${profile?.gardenCoins ?: 0}"
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenLeaderboard,
                            shape = CircleShape,
                            color = c.tertiarySoft,
                            modifier = Modifier.size(34.dp).testTag("garden_leaderboard_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.EmojiEvents,
                                    contentDescription = "Leaderboard",
                                    tint = c.tertiaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { showShopDialog = true },
                            shape = CircleShape,
                            color = c.primarySoft,
                            modifier = Modifier.testTag("open_seed_shop_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Storefront,
                                    contentDescription = "Open Seed Shop",
                                    tint = c.primaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Shop", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                            }
                        }
                    }
                }
            }

            // Center Isometric 3x3 Garden Canvas + Garden Expansion Tier Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val unlockedPlotsCount = remember(plots) { plots.count { it.unlocked }.coerceAtLeast(1) }
                val expansionTier = remember(unlockedPlotsCount) {
                    GardenExpansionTier.fromUnlockedPlots(unlockedPlotsCount)
                }
                Surface(
                    shape = CircleShape,
                    color = c.surfaceElevated.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, c.outlineSubtle),
                    modifier = Modifier.padding(bottom = 6.dp).testTag("garden_expansion_tier_badge")
                ) {
                    Text(
                        text = "${expansionTier.label} • $unlockedPlotsCount/9 Plots",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                        color = c.primaryText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (hasHarvestable || selectedPlot?.canHarvestToday == true) {
                    Surface(
                        shape = CircleShape,
                        color = c.surfaceElevated,
                        border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.45f)),
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = "Tap to Harvest!",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.tertiaryText,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                IsometricGardenCanvas(
                    plots = plots,
                    selectedPlotIndex = selectedPlotIndex,
                    waterAnimationTick = waterAnimTick,
                    placedDecorations = profile?.placedDecorations ?: emptyList(),
                    onSelectPlot = { idx ->
                        NotificationHelper.lightHaptic(context)
                        selectedPlotIndex = idx
                    }
                )
            }

            // Bottom Floating White Detail Card for Selected Plot
            VerdantCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                if (selectedPlot == null) {
                    Text("Loading your botanical garden…", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceMuted)
                } else if (!selectedPlot.unlocked) {
                    val plotCost = 30L + (selectedPlot.plotIndex * 5L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Locked Soil Plot #${selectedPlot.plotIndex + 1}", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text("Expand your garden to grow more trees simultaneously.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                        Surface(shape = CircleShape, color = c.tertiarySoft) {
                            Text("${plotCost} Coins", style = MaterialTheme.typography.labelMedium, color = c.tertiaryText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { viewModel.unlockGardenPlot(selectedPlot, plotCost) },
                        enabled = (profile?.gardenCoins ?: 0L) >= plotCost,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("unlock_plot_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock Plot ($plotCost Coins)")
                    }
                } else if (selectedPlot.treeSpecies == TreeSpecies.EMPTY) {
                    Text("Plot #${selectedPlot.plotIndex + 1} • Ready to Plant", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text("Choose a botanical seed from your collection to start growing here.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { showPlantPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("plant_seed_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                    ) {
                        Icon(Icons.Filled.Eco, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Plant a Tree Seed")
                    }
                } else {
                    val stage = selectedPlot.stage
                    val needsWater = selectedPlot.needsWater()
                    val statusBg = if (needsWater) c.secondarySoft else c.primarySoft
                    val statusText = if (needsWater) c.secondaryText else c.primaryText
                    val statusLabel = if (needsWater) "Needs Water" else "Thriving"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlot.treeSpecies.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface
                            )
                            Text(
                                text = "${stage.label} • Tree Lv.${selectedPlot.treeLevel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        Surface(shape = CircleShape, color = statusBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (needsWater) Icons.Filled.WaterDrop else Icons.Filled.Eco,
                                    contentDescription = statusLabel,
                                    tint = statusText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusText)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Emerald Growth XP Bar
                    val nextCap = stage.nextXp.coerceAtLeast(1)
                    val pct = (selectedPlot.treeXp.toFloat() / nextCap.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Growth Progress", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                        Text(
                            text = "${selectedPlot.treeXp} / $nextCap XP",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                            color = c.primaryText
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(c.surfaceCanvas)
                            .border(1.dp, c.outlineSubtle, CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(c.primary)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Side-by-side Action Buttons: Water (-2 Drops) & Harvest (+Coins)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                NotificationHelper.lightHaptic(context)
                                ChimeSoundEngine.play(NotificationSound.WATER_DROP)
                                waterAnimTick += 1
                                viewModel.waterTree(selectedPlot)
                            },
                            enabled = (profile?.waterDrops ?: 0L) >= 2L,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("water_tree_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = c.secondarySoft,
                                contentColor = c.secondaryText
                            ),
                            border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.25f)),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Filled.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Water (-2)", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = {
                                NotificationHelper.lightHaptic(context)
                                ChimeSoundEngine.play(NotificationSound.MARIMBA)
                                viewModel.harvestTree(selectedPlot)
                            },
                            enabled = selectedPlot.canHarvestToday,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("harvest_tree_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.tertiary,
                                contentColor = c.onTertiary
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Filled.ShoppingBasket, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            val label = if (selectedPlot.stage == TreeStage.BLOOMING || selectedPlot.stage == TreeStage.FRUIT_BEARING) {
                                if (selectedPlot.canHarvestToday) "Harvest (+${selectedPlot.treeSpecies.harvestCoins})" else "Harvested"
                            } else {
                                "Bloom 550 XP"
                            }
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (showPlantPicker && selectedPlot != null) {
        val unlocked = profile?.unlockedSpecies ?: listOf(TreeSpecies.MANGO.name)
        AlertDialog(
            onDismissRequest = { showPlantPicker = false },
            containerColor = c.surfaceElevated,
            title = { Text("Plant in Plot #${selectedPlot.plotIndex + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TreeSpecies.entries.filter { it != TreeSpecies.EMPTY }.forEach { sp ->
                        val isOwned = unlocked.contains(sp.name)
                        Surface(
                            onClick = {
                                if (isOwned) {
                                    viewModel.plantTreeOnPlot(selectedPlot, sp)
                                    showPlantPicker = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOwned) c.surfaceTint else c.surfaceCanvas,
                            border = BorderStroke(1.dp, if (isOwned) c.primary.copy(alpha = 0.3f) else c.outlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sp.displayName, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                    Text(sp.description, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                                }
                                Text(
                                    text = if (isOwned) "Plant" else "Shop (${sp.unlockCost})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOwned) c.primaryText else c.onSurfaceMuted
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlantPicker = false; showShopDialog = true }) { Text("Open Shop") }
            },
            dismissButton = {
                TextButton(onClick = { showPlantPicker = false }) { Text("Close") }
            }
        )
    }

    if (showShopDialog) {
        val unlocked = profile?.unlockedSpecies ?: listOf(TreeSpecies.MANGO.name)
        val unlockedDecos = profile?.unlockedDecorations ?: emptyList()
        val placedDecos = profile?.placedDecorations ?: emptyList()
        val coins = profile?.gardenCoins ?: 0L
        var shopTab by remember { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = { showShopDialog = false },
            containerColor = c.surfaceElevated,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Botanical Shop")
                        Surface(shape = CircleShape, color = c.tertiarySoft) {
                            Text("$coins Coins", style = MaterialTheme.typography.labelMedium, color = c.tertiaryText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = shopTab == 0, onClick = { shopTab = 0 }, label = { Text("Seeds") })
                        FilterChip(selected = shopTab == 1, onClick = { shopTab = 1 }, label = { Text("Decorations") })
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (shopTab == 0) {
                        TreeSpecies.entries.filter { it != TreeSpecies.EMPTY }.forEach { sp ->
                            val owned = unlocked.contains(sp.name)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.surfaceCanvas,
                                border = BorderStroke(1.dp, c.outlineSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.displayName, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                        Text("${sp.description} • +${sp.harvestCoins} coins/harvest", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (owned) {
                                        Surface(shape = CircleShape, color = c.primarySoft) {
                                            Text("Owned", style = MaterialTheme.typography.labelSmall, color = c.primaryText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                        }
                                    } else {
                                        Button(
                                            onClick = { viewModel.unlockTreeSpecies(sp) },
                                            enabled = coins >= sp.unlockCost,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = c.tertiary, contentColor = c.onTertiary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("${sp.unlockCost}")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        GardenDecoration.entries.forEach { deco ->
                            val owned = unlockedDecos.contains(deco.name)
                            val placed = placedDecos.contains(deco.name)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.surfaceCanvas,
                                border = BorderStroke(1.dp, if (placed) c.primary.copy(alpha = 0.4f) else c.outlineSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${deco.iconEmoji} ${deco.displayName}", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                        Text(
                                            if (owned) (if (placed) "Placed in garden" else "Owned • Hidden") else "${deco.costCoins} Garden Coins",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.onSurfaceMuted
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (owned) {
                                        OutlinedButton(
                                            onClick = { onToggleDecoration(deco) },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(if (placed) "Hide" else "Place")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onUnlockDecoration(deco) },
                                            enabled = coins >= deco.costCoins,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = c.tertiary, contentColor = c.onTertiary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("${deco.costCoins}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShopDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun HudMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
            color = VerdantTheme.colors.onSurface
        )
    }
}

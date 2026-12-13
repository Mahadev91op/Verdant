package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.DAILY_REWARD_CYCLE
import com.example.data.DailyRewardTier
import com.example.data.TreeStage
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    TODAY("Today", Icons.Filled.Today, Icons.Outlined.Today, "nav_today"),
    CALENDAR("Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
    GARDEN("Garden", Icons.Filled.Park, Icons.Outlined.Park, "nav_garden"),
    STUDY("Study", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_study"),
    ANALYTICS("Analytics", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_analytics"),
}

@Composable
fun Modifier.verdantPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true
): Modifier {
    val reducedMotion = VerdantTheme.prefs.reducedMotion
    if (!enabled || reducedMotion) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Responsive primary button with guaranteed 48dp touch target, single-line non-clipping label,
 * loading spinner state, and immediate press feedback.
 */
@Composable
fun VerdantPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    containerColor: Color = VerdantTheme.colors.primary,
    contentColor: Color = VerdantTheme.colors.onPrimary,
    cornerRadius: Dp = 14.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = { if (!isLoading) onClick() },
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.42f),
            disabledContentColor = contentColor.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .verdantPressScale(interactionSource, enabled && !isLoading)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun VerdantOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = VerdantTheme.colors.onSurface,
    borderColor: Color = VerdantTheme.colors.outlineSubtle,
    cornerRadius: Dp = 14.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .verdantPressScale(interactionSource, enabled)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun VerdantCard(
    modifier: Modifier = Modifier,
    containerColor: Color = VerdantTheme.colors.surfaceElevated,
    borderColor: Color = VerdantTheme.colors.outlineSubtle,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(VerdantTheme.prefs.cardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier.verdantPressScale(interactionSource, enabled = true),
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun VerdantLogoBadge(modifier: Modifier = Modifier, size: Dp = 68.dp) {
    val c = VerdantTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = c.primary.copy(alpha = 0.25f),
                spotColor = c.primary.copy(alpha = 0.28f)
            )
            .clip(CircleShape)
            .background(c.primarySoft)
            .border(1.5.dp, c.primary.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val w = this.size.width
            val h = this.size.height
            // Stem
            drawLine(
                color = VerdantPrimaryText,
                start = Offset(w * 0.5f, h * 0.86f),
                end = Offset(w * 0.5f, h * 0.44f),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round
            )
            // Right leaf
            val rightLeaf = Path().apply {
                moveTo(w * 0.5f, h * 0.48f)
                cubicTo(w * 0.5f, h * 0.28f, w * 0.66f, h * 0.14f, w * 0.84f, h * 0.14f)
                cubicTo(w * 0.84f, h * 0.34f, w * 0.68f, h * 0.48f, w * 0.5f, h * 0.48f)
                close()
            }
            drawPath(rightLeaf, color = VerdantPrimary)
            drawPath(rightLeaf, color = VerdantPrimaryText, style = Stroke(width = w * 0.05f))

            // Left leaf
            val leftLeaf = Path().apply {
                moveTo(w * 0.5f, h * 0.58f)
                cubicTo(w * 0.5f, h * 0.42f, w * 0.36f, h * 0.30f, w * 0.18f, h * 0.30f)
                cubicTo(w * 0.18f, h * 0.46f, w * 0.32f, h * 0.58f, w * 0.5f, h * 0.58f)
                close()
            }
            drawPath(leftLeaf, color = VerdantPrimary.copy(alpha = 0.55f))
            drawPath(leftLeaf, color = VerdantPrimaryText, style = Stroke(width = w * 0.05f))
        }
    }
}

@Composable
fun CompactSaplingIllustration(stage: TreeStage, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VerdantTheme.colors.primarySoft.copy(alpha = 0.8f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(38.dp)) {
            val w = size.width
            val h = size.height
            // Soil mound
            drawOval(
                color = VerdantOutline,
                topLeft = Offset(w * 0.22f, h * 0.78f),
                size = Size(w * 0.56f, h * 0.14f)
            )
            when (stage) {
                TreeStage.SEED -> {
                    drawOval(
                        color = VerdantTrunkBrown,
                        topLeft = Offset(w * 0.39f, h * 0.64f),
                        size = Size(w * 0.22f, h * 0.18f)
                    )
                }
                TreeStage.SPROUT -> {
                    drawLine(VerdantPrimaryText, Offset(w * 0.5f, h * 0.80f), Offset(w * 0.5f, h * 0.52f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawOval(VerdantPrimary, Offset(w * 0.5f, h * 0.44f), Size(w * 0.26f, h * 0.16f))
                    drawOval(VerdantLeafMid, Offset(w * 0.24f, h * 0.48f), Size(w * 0.26f, h * 0.16f))
                }
                TreeStage.SAPLING -> {
                    drawLine(VerdantPrimaryText, Offset(w * 0.5f, h * 0.80f), Offset(w * 0.5f, h * 0.40f), strokeWidth = 6f, cap = StrokeCap.Round)
                    drawOval(VerdantPrimary, Offset(w * 0.48f, h * 0.32f), Size(w * 0.32f, h * 0.22f))
                    drawOval(VerdantLeafMid, Offset(w * 0.20f, h * 0.40f), Size(w * 0.32f, h * 0.20f))
                    drawCircle(VerdantLeafLight, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.28f))
                }
                TreeStage.MATURE, TreeStage.BLOOMING, TreeStage.FRUIT_BEARING -> {
                    drawLine(VerdantTrunkBrown, Offset(w * 0.5f, h * 0.80f), Offset(w * 0.5f, h * 0.48f), strokeWidth = 8f, cap = StrokeCap.Round)
                    drawCircle(VerdantLeafDark, radius = w * 0.22f, center = Offset(w * 0.34f, h * 0.46f))
                    drawCircle(VerdantLeafMid, radius = w * 0.22f, center = Offset(w * 0.66f, h * 0.46f))
                    drawCircle(VerdantPrimary, radius = w * 0.26f, center = Offset(w * 0.5f, h * 0.36f))
                    drawCircle(VerdantLeafLight, radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.24f))
                    if (stage == TreeStage.BLOOMING || stage == TreeStage.FRUIT_BEARING) {
                        drawCircle(VerdantTertiary, radius = w * 0.065f, center = Offset(w * 0.38f, h * 0.38f))
                        drawCircle(VerdantTertiary, radius = w * 0.065f, center = Offset(w * 0.62f, h * 0.36f))
                        drawCircle(VerdantTertiary, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.48f))
                    }
                    if (stage == TreeStage.FRUIT_BEARING) {
                        drawCircle(Color(0xFFEA580C), radius = w * 0.06f, center = Offset(w * 0.48f, h * 0.26f))
                        drawCircle(Color(0xFFEA580C), radius = w * 0.06f, center = Offset(w * 0.28f, h * 0.48f))
                    }
                }
            }
        }
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    percentageText: String,
    ringColor: Color = VerdantTheme.colors.primary,
    trackColor: Color = VerdantTheme.colors.outlineSubtle,
    size: Dp = 80.dp,
    strokeWidth: Dp = 7.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ring_progress"
    )
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = percentageText,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RedHatMono),
            color = VerdantTheme.colors.onSurface
        )
    }
}

@Composable
fun VerdantBottomNavBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    val c = VerdantTheme.colors
    Surface(
        color = c.surfaceElevated,
        border = BorderStroke(1.dp, c.outlineSubtle),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val s = VerdantTheme.strings
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val bgColor = if (selected) c.primarySoft else Color.Transparent
                val tintColor = if (selected) c.primaryText else c.onSurfaceMuted
                val localizedLabel = when (tab) {
                    MainTab.TODAY -> s.tabToday
                    MainTab.CALENDAR -> s.tabCalendar
                    MainTab.GARDEN -> s.tabGarden
                    MainTab.STUDY -> s.tabStudy
                    MainTab.ANALYTICS -> s.tabAnalytics
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp)
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = localizedLabel,
                        tint = tintColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = localizedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tintColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun DailyRewardModal(
    currentCycleDay: Int,
    isClaiming: Boolean = false,
    onClaim: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = VerdantTheme.colors
    val nextDay = (currentCycleDay % 7) + 1
    val todayTier = DAILY_REWARD_CYCLE.first { it.day == nextDay }

    val reducedMotion = VerdantTheme.prefs.reducedMotion
    val pulse = if (reducedMotion) {
        0.5f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "sparkle")
        val animatedPulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        animatedPulse
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.surfaceElevated,
            border = BorderStroke(1.dp, c.outlineSubtle),
            shadowElevation = 12.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Lightweight 12-particle ambient botanical sparkle header
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val particleColors = listOf(VerdantPrimary, VerdantTertiary, VerdantSecondary, VerdantLeafLight)
                    for (i in 0 until 12) {
                        val angle = (i * 30.0) * PI / 180.0
                        val px = size.width * 0.5f + (cos(angle) * (size.width * 0.38f)).toFloat()
                        val py = size.height * 0.55f + (sin(angle) * (size.height * 0.35f)).toFloat() - pulse * 8f
                        drawCircle(
                            color = particleColors[i % particleColors.size].copy(alpha = 0.25f + 0.35f * pulse),
                            radius = 3.5f + (i % 3) * 1.5f,
                            center = Offset(px, py)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(c.tertiarySoft, c.primarySoft)
                                )
                            )
                            .border(1.5.dp, c.tertiary.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = "Daily Check-In Gift",
                            tint = c.tertiaryText,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Daily Check-In Reward",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Day $nextDay of 7 — keep your garden thriving!",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted,
                            textAlign = TextAlign.Center
                        )
                    }

                    // 7-Day Escalating Grid (Row of 4 + Row of 3)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DAILY_REWARD_CYCLE.take(4).forEach { tier ->
                                RewardDayTile(
                                    tier = tier,
                                    isClaimed = tier.day < nextDay,
                                    isCurrent = tier.day == nextDay,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DAILY_REWARD_CYCLE.drop(4).forEach { tier ->
                                RewardDayTile(
                                    tier = tier,
                                    isClaimed = tier.day < nextDay,
                                    isCurrent = tier.day == nextDay,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Today's reward summary banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surfaceTint)
                            .border(1.dp, c.primary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                append("+${todayTier.xp} XP  •  +${todayTier.drops} Drops")
                                if (todayTier.coins > 0) append("  •  +${todayTier.coins} Coins")
                                if (todayTier.freezeTokens > 0) append("  •  +${todayTier.freezeTokens} Freeze")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = c.primaryText,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VerdantOutlinedButton(
                            text = "Later",
                            onClick = onDismiss,
                            enabled = !isClaiming,
                            contentColor = c.onSurfaceMuted,
                            borderColor = c.outlineSubtle,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("daily_reward_later_button")
                        )
                        VerdantPrimaryButton(
                            text = if (isClaiming) "Claiming…" else "Claim Day $nextDay",
                            onClick = onClaim,
                            isLoading = isClaiming,
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("daily_reward_claim_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardDayTile(
    tier: DailyRewardTier,
    isClaimed: Boolean,
    isCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    val c = VerdantTheme.colors
    val bg = when {
        isCurrent -> c.primarySoft
        isClaimed -> c.surfaceTint
        else -> c.surfaceCanvas
    }
    val border = when {
        isCurrent -> c.primary
        isClaimed -> c.primary.copy(alpha = 0.3f)
        else -> c.outlineSubtle
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (isCurrent) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "D${tier.day}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isCurrent) c.primaryText else c.onSurfaceMuted,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
        )
        if (isClaimed) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Claimed",
                tint = c.primary,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Text(
                text = "+${tier.xp}",
                style = MaterialTheme.typography.labelMedium,
                color = if (isCurrent) c.primaryText else c.onSurface
            )
        }
        Text(
            text = if (tier.freezeTokens > 0) "Freeze!" else "${tier.drops}💧",
            style = MaterialTheme.typography.labelSmall,
            color = if (tier.freezeTokens > 0) c.tertiaryText else c.secondaryText
        )
    }
}

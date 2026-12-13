package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.GardenPlot
import com.example.data.TreeSpecies
import com.example.data.TreeStage
import com.example.ui.theme.*
import kotlin.math.abs

/**
 * Interactive 3x3 Isometric Virtual Garden Canvas rendered cleanly with vector primitives
 * (zero heavy bitmaps, 60fps smooth on budget phones).
 * Supports 5 growth stages × 4 species, gentle "Needs Water" indicator, and water-splash animation.
 */
@Composable
fun IsometricGardenCanvas(
    plots: List<GardenPlot>,
    selectedPlotIndex: Int,
    waterAnimationTick: Int,
    onSelectPlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
    placedDecorations: List<String> = emptyList()
) {
    val plotMap = remember(plots) { plots.associateBy { it.plotIndex.toInt() } }
    val reducedMotion = VerdantTheme.prefs.reducedMotion

    // Gentle ambient sun & fruit glow pulse (disabled when reducedMotion is enabled)
    val glowPulse = if (reducedMotion) {
        0.4f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "garden_ambient")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow_pulse"
        )
        anim
    }

    // Water droplet burst animation whenever waterAnimationTick increments
    val waterAnim = remember { Animatable(0f) }
    LaunchedEffect(waterAnimationTick) {
        if (waterAnimationTick > 0) {
            waterAnim.snapTo(0f)
            waterAnim.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
        }
    }

    // Store computed diamond centers for accurate tap hit-testing
    val tileCenters = remember { mutableStateMapOf<Int, Pair<Offset, Pair<Float, Float>>>() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .semantics { contentDescription = "Interactive 3 by 3 isometric virtual garden" }
            .pointerInput(plotMap) {
                detectTapGestures { tap ->
                    // Check isometric diamond hit-test: |dx|/halfW + |dy|/halfH <= 1.15
                    var bestIdx: Int? = null
                    var bestDist = Float.MAX_VALUE
                    tileCenters.forEach { (idx, pair) ->
                        val (center, radii) = pair
                        val normDist = abs(tap.x - center.x) / radii.first + abs(tap.y - center.y) / radii.second
                        if (normDist <= 1.25f && normDist < bestDist) {
                            bestDist = normDist
                            bestIdx = idx
                        }
                    }
                    if (bestIdx != null) {
                        onSelectPlot(bestIdx!!)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val topY = h * 0.20f

        // Ambient golden sun orb top-right (matches Stitch design)
        val sunCenter = Offset(w * 0.85f, h * 0.14f)
        drawCircle(
            color = VerdantTertiary.copy(alpha = 0.16f + 0.08f * glowPulse),
            radius = w * 0.085f,
            center = sunCenter
        )
        drawCircle(
            color = VerdantTertiary.copy(alpha = 0.38f),
            radius = w * 0.045f,
            center = sunCenter
        )

        // Isometric platform geometry
        val platHalfW = w * 0.44f
        val platHalfH = h * 0.30f
        val platCenterY = topY + platHalfH
        val depthH = h * 0.055f

        val topPt = Offset(cx, topY)
        val rightPt = Offset(cx + platHalfW, platCenterY)
        val bottomPt = Offset(cx, platCenterY + platHalfH)
        val leftPt = Offset(cx - platHalfW, platCenterY)

        // Left & right 3D platform bevels
        val leftBevel = Path().apply {
            moveTo(leftPt.x, leftPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(bottomPt.x, bottomPt.y + depthH)
            lineTo(leftPt.x, leftPt.y + depthH)
            close()
        }
        drawPath(leftBevel, color = VerdantOutline)

        val rightBevel = Path().apply {
            moveTo(rightPt.x, rightPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(bottomPt.x, bottomPt.y + depthH)
            lineTo(rightPt.x, rightPt.y + depthH)
            close()
        }
        drawPath(rightBevel, color = VerdantSoilBorder)

        // Lush grass diamond top
        val grassPath = Path().apply {
            moveTo(topPt.x, topPt.y)
            lineTo(rightPt.x, rightPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(leftPt.x, leftPt.y)
            close()
        }
        drawPath(grassPath, color = VerdantSurfaceEmerald)
        drawPath(grassPath, color = VerdantOutline, style = Stroke(width = 3f))

        // Render unlocked & placed botanical decorations around the garden border
        if (placedDecorations.contains("KOI_POND")) {
            drawOval(
                color = VerdantSecondary.copy(alpha = 0.28f),
                topLeft = Offset(leftPt.x + platHalfW * 0.14f, platCenterY - platHalfH * 0.14f),
                size = Size(platHalfW * 0.28f, platHalfH * 0.20f)
            )
            drawCircle(
                color = Color(0xFFF472B6),
                radius = 4.5f,
                center = Offset(leftPt.x + platHalfW * 0.28f, platCenterY - platHalfH * 0.04f)
            )
        }
        if (placedDecorations.contains("LANTERN")) {
            val lx = rightPt.x - platHalfW * 0.16f
            val ly = platCenterY - platHalfH * 0.12f
            drawLine(VerdantTrunkBrown, Offset(lx, ly + 12f), Offset(lx, ly - 8f), strokeWidth = 3.5f)
            drawCircle(VerdantTertiary.copy(alpha = 0.35f + 0.25f * glowPulse), radius = 11f, center = Offset(lx, ly - 10f))
            drawCircle(VerdantTertiary, radius = 5f, center = Offset(lx, ly - 10f))
        }
        if (placedDecorations.contains("FLOWER_BED")) {
            val flowerColors = listOf(VerdantBlossomPink, VerdantTertiary, Color(0xFF60A5FA))
            for (f in 0..4) {
                val fx = cx - platHalfW * 0.32f + f * platHalfW * 0.16f
                val fy = bottomPt.y - platHalfH * 0.14f - abs(f - 2) * 5f
                drawCircle(flowerColors[f % flowerColors.size], radius = 4f, center = Offset(fx, fy))
            }
        }
        if (placedDecorations.contains("STONE_PATH")) {
            for (s in 0..2) {
                drawOval(
                    color = Color(0xFFCBD5E1),
                    topLeft = Offset(cx - 10f + s * 10f, bottomPt.y - 18f - s * 4f),
                    size = Size(12f, 6f)
                )
            }
        }
        if (placedDecorations.contains("ZEN_BENCH")) {
            val bx = topPt.x - platHalfW * 0.24f
            val by = topPt.y + platHalfH * 0.28f
            drawLine(VerdantTrunkBrown, Offset(bx - 12f, by), Offset(bx + 12f, by - 6f), strokeWidth = 5.5f, cap = StrokeCap.Round)
        }

        // 3x3 isometric tile grid
        val tileHalfW = platHalfW * 0.285f
        val tileHalfH = platHalfH * 0.285f
        val stepX = platHalfW * 0.30f
        val stepY = platHalfH * 0.30f

        tileCenters.clear()

        // Draw back-to-front by (row + col) so trees overlap naturally in isometric perspective
        val drawOrder = (0 until 9).sortedBy { idx -> (idx / 3) + (idx % 3) }

        for (idx in drawOrder) {
            val row = idx / 3
            val col = idx % 3
            val tx = cx + (col - row) * stepX
            val ty = topY + platHalfH * 0.40f + (col + row) * stepY
            val tileCenter = Offset(tx, ty)
            tileCenters[idx] = Pair(tileCenter, Pair(tileHalfW, tileHalfH))

            val plot = plotMap[idx]
            val isSelected = idx == selectedPlotIndex
            val isUnlocked = plot?.unlocked == true
            val species = plot?.treeSpecies ?: TreeSpecies.EMPTY
            val stage = plot?.stage ?: TreeStage.SEED

            val tilePath = Path().apply {
                moveTo(tx, ty - tileHalfH)
                lineTo(tx + tileHalfW, ty)
                lineTo(tx, ty + tileHalfH)
                lineTo(tx - tileHalfW, ty)
                close()
            }

            val fillColor = when {
                isSelected -> VerdantPlotGlow
                !isUnlocked -> Color(0xFFD0DDD4).copy(alpha = 0.65f)
                species != TreeSpecies.EMPTY -> Color(0xFFD9F3E2)
                else -> VerdantSoilLight
            }
            val borderColor = if (isSelected) VerdantPrimary else VerdantOutline
            drawPath(tilePath, color = fillColor)
            drawPath(tilePath, color = borderColor, style = Stroke(width = if (isSelected) 4.5f else 2.2f))

            if (!isUnlocked) {
                // Subtle lock dot indicator
                drawCircle(
                    color = VerdantOnSurfaceMuted.copy(alpha = 0.45f),
                    radius = 5.5f,
                    center = tileCenter
                )
            } else if (species == TreeSpecies.EMPTY) {
                // Clean "+" plant indicator
                val arm = tileHalfW * 0.18f
                drawLine(VerdantOnSurfaceMuted, Offset(tx - arm, ty), Offset(tx + arm, ty), strokeWidth = 3.5f, cap = StrokeCap.Round)
                drawLine(VerdantOnSurfaceMuted, Offset(tx, ty - arm), Offset(tx, ty + arm), strokeWidth = 3.5f, cap = StrokeCap.Round)
            } else {
                // Draw 5-stage botanical tree
                drawIsometricTree(
                    base = tileCenter,
                    scale = tileHalfW * 0.95f,
                    species = species,
                    stage = stage,
                    glowPulse = glowPulse,
                    needsWater = plot?.needsWater() == true
                )
            }

            // Animated watering droplets on selected plot
            if (isSelected && waterAnim.value in 0.01f..0.99f) {
                val p = waterAnim.value
                for (d in -2..2) {
                    val dropX = tx + d * 11f
                    val dropY = ty - 68f + p * 66f + abs(d) * 5f
                    drawCircle(
                        color = VerdantSecondary.copy(alpha = (1f - p) * 0.9f),
                        radius = 4.5f,
                        center = Offset(dropX, dropY)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawIsometricTree(
    base: Offset,
    scale: Float,
    species: TreeSpecies,
    stage: TreeStage,
    glowPulse: Float,
    needsWater: Boolean
) {
    val primaryFoliage = when (species) {
        TreeSpecies.MANGO -> VerdantPrimary
        TreeSpecies.CHERRY_BLOSSOM -> VerdantBlossomPink
        TreeSpecies.PINE -> VerdantPineDark
        TreeSpecies.BANYAN -> VerdantLeafDark
        TreeSpecies.EMPTY -> VerdantPrimary
    }
    val midFoliage = when (species) {
        TreeSpecies.MANGO -> VerdantLeafMid
        TreeSpecies.CHERRY_BLOSSOM -> VerdantBlossomLight
        TreeSpecies.PINE -> VerdantPrimary
        TreeSpecies.BANYAN -> VerdantPrimary
        TreeSpecies.EMPTY -> VerdantLeafMid
    }
    val highlightFoliage = when (species) {
        TreeSpecies.MANGO -> VerdantLeafLight
        TreeSpecies.CHERRY_BLOSSOM -> Color(0xFFFDF2F8)
        TreeSpecies.PINE -> VerdantLeafLight
        TreeSpecies.BANYAN -> VerdantLeafMid
        TreeSpecies.EMPTY -> VerdantLeafLight
    }
    val fruitColor = when (species) {
        TreeSpecies.MANGO -> VerdantTertiary
        TreeSpecies.CHERRY_BLOSSOM -> Color(0xFFFFFFFF)
        TreeSpecies.PINE -> Color(0xFFFBBF24)
        TreeSpecies.BANYAN -> Color(0xFFFB7185)
        TreeSpecies.EMPTY -> VerdantTertiary
    }

    // Soft ground shadow
    drawOval(
        color = Color(0xFF006C49).copy(alpha = 0.15f),
        topLeft = Offset(base.x - scale * 0.36f, base.y - scale * 0.12f),
        size = Size(scale * 0.72f, scale * 0.24f)
    )

    when (stage) {
        TreeStage.SEED -> {
            drawOval(
                color = VerdantTrunkBrown,
                topLeft = Offset(base.x - scale * 0.14f, base.y - scale * 0.16f),
                size = Size(scale * 0.28f, scale * 0.20f)
            )
            drawCircle(
                color = VerdantLeafLight,
                radius = scale * 0.06f,
                center = Offset(base.x + scale * 0.05f, base.y - scale * 0.17f)
            )
        }
        TreeStage.SPROUT -> {
            drawLine(
                color = VerdantPrimaryText,
                start = base,
                end = Offset(base.x, base.y - scale * 0.42f),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round
            )
            drawOval(
                color = primaryFoliage,
                topLeft = Offset(base.x, base.y - scale * 0.56f),
                size = Size(scale * 0.34f, scale * 0.20f)
            )
            drawOval(
                color = highlightFoliage,
                topLeft = Offset(base.x - scale * 0.34f, base.y - scale * 0.50f),
                size = Size(scale * 0.34f, scale * 0.20f)
            )
        }
        TreeStage.SAPLING -> {
            drawLine(
                color = VerdantPrimaryText,
                start = base,
                end = Offset(base.x, base.y - scale * 0.78f),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawOval(
                color = primaryFoliage,
                topLeft = Offset(base.x - scale * 0.02f, base.y - scale * 0.85f),
                size = Size(scale * 0.44f, scale * 0.26f)
            )
            drawOval(
                color = midFoliage,
                topLeft = Offset(base.x - scale * 0.44f, base.y - scale * 0.74f),
                size = Size(scale * 0.44f, scale * 0.25f)
            )
            drawCircle(
                color = highlightFoliage,
                radius = scale * 0.20f,
                center = Offset(base.x, base.y - scale * 0.90f)
            )
        }
        TreeStage.MATURE, TreeStage.BLOOMING, TreeStage.FRUIT_BEARING -> {
            // Sturdy trunk
            drawLine(
                color = VerdantTrunkBrown,
                start = base,
                end = Offset(base.x, base.y - scale * 0.95f),
                strokeWidth = 11f,
                cap = StrokeCap.Round
            )
            if (species == TreeSpecies.BANYAN) {
                // Aerial roots for Banyan
                drawLine(VerdantTrunkBrown.copy(alpha = 0.75f), Offset(base.x - scale * 0.28f, base.y - scale * 0.65f), Offset(base.x - scale * 0.30f, base.y - scale * 0.04f), strokeWidth = 3.5f)
                drawLine(VerdantTrunkBrown.copy(alpha = 0.75f), Offset(base.x + scale * 0.28f, base.y - scale * 0.65f), Offset(base.x + scale * 0.30f, base.y - scale * 0.04f), strokeWidth = 3.5f)
            }

            if (species == TreeSpecies.PINE) {
                val t1 = Path().apply {
                    moveTo(base.x, base.y - scale * 1.48f)
                    lineTo(base.x + scale * 0.46f, base.y - scale * 0.80f)
                    lineTo(base.x - scale * 0.46f, base.y - scale * 0.80f)
                    close()
                }
                val t2 = Path().apply {
                    moveTo(base.x, base.y - scale * 1.24f)
                    lineTo(base.x + scale * 0.58f, base.y - scale * 0.48f)
                    lineTo(base.x - scale * 0.58f, base.y - scale * 0.48f)
                    close()
                }
                drawPath(t2, color = primaryFoliage)
                drawPath(t1, color = midFoliage)
            } else {
                drawCircle(color = primaryFoliage, radius = scale * 0.40f, center = Offset(base.x - scale * 0.34f, base.y - scale * 0.96f))
                drawCircle(color = midFoliage, radius = scale * 0.40f, center = Offset(base.x + scale * 0.34f, base.y - scale * 0.96f))
                drawCircle(color = primaryFoliage, radius = scale * 0.56f, center = Offset(base.x, base.y - scale * 1.12f))
                drawCircle(color = highlightFoliage, radius = scale * 0.36f, center = Offset(base.x, base.y - scale * 1.38f))
            }

            if (stage == TreeStage.BLOOMING || stage == TreeStage.FRUIT_BEARING) {
                val r = scale * (0.105f + 0.02f * glowPulse)
                val fruits = buildList {
                    add(Offset(base.x - scale * 0.30f, base.y - scale * 1.06f))
                    add(Offset(base.x + scale * 0.28f, base.y - scale * 1.08f))
                    add(Offset(base.x - scale * 0.04f, base.y - scale * 0.84f))
                    if (stage == TreeStage.FRUIT_BEARING) {
                        add(Offset(base.x + scale * 0.04f, base.y - scale * 1.34f))
                        add(Offset(base.x - scale * 0.22f, base.y - scale * 0.78f))
                        add(Offset(base.x + scale * 0.32f, base.y - scale * 0.80f))
                    }
                }
                fruits.forEach { pos ->
                    drawCircle(color = VerdantTertiarySoft, radius = r * 1.38f, center = pos)
                    drawCircle(color = fruitColor, radius = r, center = pos)
                }
            }
        }
    }

    // Gentle non-punitive "Needs Water" sky-blue droplet badge (trees never die!)
    if (needsWater) {
        val dropCenter = Offset(base.x + scale * 0.48f, base.y - scale * 1.25f - glowPulse * 4f)
        drawCircle(color = Color.White, radius = 10f, center = dropCenter)
        drawCircle(color = VerdantSecondary, radius = 6.5f, center = dropCenter)
    }
}

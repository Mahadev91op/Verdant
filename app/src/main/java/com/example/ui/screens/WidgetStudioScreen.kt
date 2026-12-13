package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.VerdantCard
import com.example.ui.theme.VerdantTheme
import com.example.widget.*

/**
 * In-app Native Android Home Screen Widget Studio.
 * Lets users preview all 25 widget concepts × 10 design variants with real cached data
 * and pin real Android AppWidgets directly to their launcher (Android 8+).
 */
@Composable
fun WidgetStudioScreen(
    snapshot: WidgetSnapshot,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val context = LocalContext.current

    var selectedStyle by remember { mutableStateOf(WidgetVisualStyle.BOTANICAL_LIGHT) }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedConcept by remember { mutableStateOf(WidgetConcept.TODAY_PROGRESS) }
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    val categories = remember {
        listOf("All") + WidgetConcept.entries.map { it.category }.distinct()
    }
    val filteredConcepts = remember(selectedCategory) {
        if (selectedCategory == "All") WidgetConcept.entries
        else WidgetConcept.entries.filter { it.category == selectedCategory }
    }

    val activeWidgetCount = remember(snapshot.updatedEpochMs, pinFeedback) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(context)
            WidgetSnapshotStore.allProviderClasses().sumOf { cls ->
                mgr.getAppWidgetIds(ComponentName(context, cls)).size
            }
        }.getOrDefault(0)
    }

    val renderedPreview = remember(selectedConcept, selectedStyle, snapshot) {
        WidgetContentRenderer.render(selectedConcept, selectedStyle, snapshot)
    }

    fun requestPinWidget(concept: WidgetConcept) {
        val providerClass = when (concept.recommendedSize) {
            WidgetSizeClass.SMALL -> VerdantProgressWidgetProvider::class.java
            WidgetSizeClass.LARGE -> VerdantDashboardWidgetProvider::class.java
            WidgetSizeClass.MEDIUM -> when (concept.category) {
                "Tasks", "Actions" -> VerdantTasksWidgetProvider::class.java
                "Habits" -> VerdantHabitsWidgetProvider::class.java
                "Study" -> VerdantFocusWidgetProvider::class.java
                "Garden", "Rewards" -> VerdantGardenWidgetProvider::class.java
                else -> VerdantTasksWidgetProvider::class.java
            }
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, providerClass)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
            val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
            pinFeedback = if (requested) {
                "Confirm on your Android home screen to place the widget — then pick \"${concept.displayName}\" & \"${selectedStyle.displayName}\"."
            } else {
                "Long-press your Android Home Screen → Widgets → Verdant to add this widget."
            }
        } else {
            pinFeedback = "Long-press your Android Home Screen → Widgets → Verdant to add and configure any of the 25 widgets."
        }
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("widget_studio_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.onSurface)
                }
                Column {
                    Text(
                        text = "Home Screen Widgets",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${WidgetConcept.entries.size} Native Concepts • ${WidgetVisualStyle.entries.size} Styles • $activeWidgetCount placed",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                }
            }
            TextButton(
                onClick = {
                    WidgetSnapshotStore.saveSnapshotAndRefresh(context, snapshot)
                    pinFeedback = "Refreshed all placed Verdant Home Screen Widgets."
                }
            ) {
                Text("Refresh")
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Native Widget Preview Card
            item {
                VerdantCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_live_preview_card"),
                    containerColor = when (selectedStyle) {
                        WidgetVisualStyle.EMERALD_FOCUS -> Color(0xFFECFDF5)
                        WidgetVisualStyle.GARDEN_ILLUSTRATION -> Color(0xFFF0FDF4)
                        WidgetVisualStyle.MINIMAL -> c.surfaceCanvas
                        else -> c.surfaceElevated
                    },
                    borderColor = Color(selectedStyle.accentHex).copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = renderedPreview.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(selectedStyle.accentHex),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = renderedPreview.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = renderedPreview.headlineValue,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(selectedStyle.accentHex),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = renderedPreview.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (renderedPreview.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = Color(selectedStyle.accentHex),
                        trackColor = c.outlineSubtle
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = renderedPreview.detailLine1,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                    Text(
                        text = renderedPreview.detailLine2,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = renderedPreview.statusFooter,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceMuted
                        )
                        Button(
                            onClick = { requestPinWidget(selectedConcept) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.primary,
                                contentColor = c.onPrimary
                            ),
                            modifier = Modifier.testTag("pin_native_widget_button")
                        ) {
                            Icon(Icons.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin to Home Screen")
                        }
                    }
                }
            }

            if (pinFeedback != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.primarySoft,
                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = pinFeedback ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.primaryText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 10 Visual Style Selector
            item {
                Text(
                    text = "DESIGN VARIANTS (10 STYLES)",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WidgetVisualStyle.entries) { style ->
                        FilterChip(
                            selected = style == selectedStyle,
                            onClick = { selectedStyle = style },
                            label = { Text(style.displayName) }
                        )
                    }
                }
            }

            // Category Filter Chips
            item {
                Text(
                    text = "WIDGET COLLECTION (${WidgetConcept.entries.size} CONCEPTS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = cat == selectedCategory,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            // All 25 Native Widget Concepts List
            items(filteredConcepts, key = { it.name }) { concept ->
                val isSelected = concept == selectedConcept
                val previewItem = remember(concept, selectedStyle, snapshot) {
                    WidgetContentRenderer.render(concept, selectedStyle, snapshot)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) c.primarySoft else c.surfaceElevated,
                    border = BorderStroke(1.dp, if (isSelected) c.primary else c.outlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedConcept = concept }
                        .testTag("widget_concept_${concept.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = concept.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(shape = CircleShape, color = c.surfaceCanvas) {
                                    Text(
                                        text = concept.recommendedSize.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.onSurfaceMuted,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = previewItem.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = previewItem.headlineValue,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.primaryText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Battery & Privacy Note
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Battery & Privacy Guarantee",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Widgets use Verdant's lightweight local cache with zero continuous background polling, refresh automatically when your data changes or on reboot/midnight, and immediately hide all private data when you sign out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                }
            }
        }
    }
}

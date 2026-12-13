package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.VerdantCard
import com.example.ui.theme.VerdantTheme

/**
 * Native Android AppWidget configuration Activity (`android:configure`).
 * Lets users pick any of the 25 Verdant widget concepts and any of the 10 visual styles
 * with live preview before placing or reconfiguring a home screen widget.
 */
class VerdantWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val existing = WidgetSnapshotStore.loadInstanceConfig(
            context = this,
            appWidgetId = appWidgetId,
            defaultConcept = WidgetConcept.TODAY_PROGRESS
        )
        val snapshot = WidgetSnapshotStore.loadSnapshot(this)

        setContent {
            VerdantTheme(darkTheme = false) {
                WidgetConfigScreen(
                    initialConcept = existing.concept,
                    initialStyle = existing.style,
                    snapshot = snapshot,
                    onSave = { concept, style ->
                        WidgetSnapshotStore.saveInstanceConfig(this, appWidgetId, concept, style)
                        WidgetSnapshotStore.refreshAllWidgets(this)
                        val result = Intent().apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    },
                    onCancel = { finish() }
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialConcept: WidgetConcept,
    initialStyle: WidgetVisualStyle,
    snapshot: WidgetSnapshot,
    onSave: (WidgetConcept, WidgetVisualStyle) -> Unit,
    onCancel: () -> Unit
) {
    val c = VerdantTheme.colors
    var selectedConcept by remember { mutableStateOf(initialConcept) }
    var selectedStyle by remember { mutableStateOf(initialStyle) }

    val preview = remember(selectedConcept, selectedStyle, snapshot) {
        WidgetContentRenderer.render(selectedConcept, selectedStyle, snapshot)
    }

    Scaffold(
        containerColor = c.surfaceCanvas,
        bottomBar = {
            Surface(
                color = c.surfaceElevated,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, c.outlineSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSave(selectedConcept, selectedStyle) },
                        modifier = Modifier.weight(1.6f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.primary,
                            contentColor = c.onPrimary
                        )
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Widget")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Widgets, contentDescription = null, tint = c.primaryText)
                    Column {
                        Text(
                            text = "Configure Verdant Widget",
                            style = MaterialTheme.typography.headlineSmall,
                            color = c.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Choose any of 25 live concepts & 10 visual styles",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    }
                }
            }

            // Live Preview Card
            item {
                VerdantCard(
                    modifier = Modifier.fillMaxWidth(),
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
                                text = preview.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(selectedStyle.accentHex),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = preview.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = preview.headlineValue,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(selectedStyle.accentHex),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = preview.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (preview.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp),
                        color = Color(selectedStyle.accentHex),
                        trackColor = c.outlineSubtle
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preview.statusFooter,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceMuted
                        )
                        preview.actionButtonLabel?.let { lbl ->
                            Surface(shape = CircleShape, color = Color(selectedStyle.accentHex)) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 10 Visual Style Variants
            item {
                Text(
                    text = "VISUAL STYLE (10 VARIANTS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WidgetVisualStyle.entries) { style ->
                        val active = style == selectedStyle
                        FilterChip(
                            selected = active,
                            onClick = { selectedStyle = style },
                            label = { Text(style.displayName) }
                        )
                    }
                }
            }

            // 25 Widget Concepts
            item {
                Text(
                    text = "WIDGET CONCEPT (25 OPTIONS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(WidgetConcept.entries, key = { it.name }) { concept ->
                val selected = concept == selectedConcept
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) c.primarySoft else c.surfaceElevated,
                    border = BorderStroke(1.dp, if (selected) c.primary else c.outlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedConcept = concept }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = concept.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${concept.category} • ${concept.recommendedSize.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = c.primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

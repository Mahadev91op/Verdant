package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object WidgetIntentExtras {
    const val EXTRA_WIDGET_ROUTE = "verdant_widget_route"
    const val EXTRA_WIDGET_ACTION = "verdant_widget_action"
    const val EXTRA_WIDGET_TARGET_ID = "verdant_widget_target_id"
    const val EXTRA_WIDGET_ACTION_TOKEN = "verdant_widget_action_token"
}

abstract class BaseVerdantWidgetProvider : AppWidgetProvider() {

    abstract val defaultConcept: WidgetConcept
    abstract val defaultStyle: WidgetVisualStyle
    abstract val defaultLayoutSize: WidgetSizeClass

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            updateWidgetInstance(context, appWidgetManager, appWidgetId, options)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateWidgetInstance(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            WidgetSnapshotStore.deleteInstanceConfig(context, id)
        }
    }

    fun updateWidgetInstance(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle? = null
    ) {
        val config = WidgetSnapshotStore.loadInstanceConfig(
            context = context,
            appWidgetId = appWidgetId,
            defaultConcept = defaultConcept,
            defaultStyle = defaultStyle
        )
        val snapshot = WidgetSnapshotStore.loadSnapshot(context)
        val rendered = WidgetContentRenderer.render(config.concept, config.style, snapshot)

        val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val layoutRes = chooseLayoutRes(minWidth, minHeight, defaultLayoutSize)

        val views = RemoteViews(context.packageName, layoutRes)

        // Apply visual style background drawable & accent colors
        val bgRes = when (config.style) {
            WidgetVisualStyle.MINIMAL -> R.drawable.widget_bg_minimal
            WidgetVisualStyle.EMERALD_FOCUS -> R.drawable.widget_bg_emerald
            WidgetVisualStyle.GLASS_INSPIRED -> R.drawable.widget_bg_glass
            WidgetVisualStyle.GARDEN_ILLUSTRATION -> R.drawable.widget_bg_garden
            else -> R.drawable.widget_bg_botanical
        }
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
        views.setTextColor(R.id.widget_badge, config.style.accentHex)
        if (layoutRes != R.layout.widget_verdant_compact) {
            views.setTextColor(R.id.widget_headline, config.style.accentHex)
        }

        views.setTextViewText(R.id.widget_badge, rendered.badgeLabel)
        views.setTextViewText(R.id.widget_title, rendered.title)
        views.setTextViewText(R.id.widget_headline, rendered.headlineValue)
        views.setTextViewText(R.id.widget_subtitle, rendered.subtitle)
        views.setProgressBar(R.id.widget_progress, 100, rendered.progressPercent.coerceIn(0, 100), false)

        if (layoutRes == R.layout.widget_verdant_large) {
            views.setTextViewText(R.id.widget_detail_1, rendered.detailLine1)
            views.setTextViewText(R.id.widget_detail_2, rendered.detailLine2)
        }

        if (layoutRes == R.layout.widget_verdant_medium || layoutRes == R.layout.widget_verdant_large) {
            views.setTextViewText(R.id.widget_footer, rendered.statusFooter)
            val actionLabel = rendered.actionButtonLabel
            if (!actionLabel.isNullOrBlank()) {
                views.setViewVisibility(R.id.widget_action_btn, View.VISIBLE)
                views.setTextViewText(R.id.widget_action_btn, actionLabel)
                val targetId = when (config.concept.quickActionId) {
                    "COMPLETE_NEXT_TASK" -> snapshot.nextTaskId
                    "CHECKIN_NEXT_HABIT" -> snapshot.nextHabitId
                    else -> ""
                }
                val actionToken = "${config.concept.name}_${targetId}_${snapshot.todayDateKey}_${snapshot.updatedEpochMs}"
                val actionIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(WidgetIntentExtras.EXTRA_WIDGET_ROUTE, config.concept.deepLinkRoute)
                    if (!config.concept.quickActionId.isNullOrBlank()) {
                        putExtra(WidgetIntentExtras.EXTRA_WIDGET_ACTION, config.concept.quickActionId)
                        putExtra(WidgetIntentExtras.EXTRA_WIDGET_TARGET_ID, targetId)
                        putExtra(WidgetIntentExtras.EXTRA_WIDGET_ACTION_TOKEN, actionToken)
                    }
                }
                val actionPendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId * 10 + 2,
                    actionIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_action_btn, actionPendingIntent)
            } else {
                views.setViewVisibility(R.id.widget_action_btn, View.GONE)
            }
        }

        // Root tap opens the exact matching Verdant screen
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(WidgetIntentExtras.EXTRA_WIDGET_ROUTE, config.concept.deepLinkRoute)
        }
        val rootPendingIntent = PendingIntent.getActivity(
            context,
            appWidgetId * 10 + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, rootPendingIntent)

        runCatching {
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun chooseLayoutRes(minWidthDp: Int, minHeightDp: Int, fallback: WidgetSizeClass): Int {
        if (minWidthDp <= 0 || minHeightDp <= 0) {
            return when (fallback) {
                WidgetSizeClass.SMALL -> R.layout.widget_verdant_compact
                WidgetSizeClass.MEDIUM -> R.layout.widget_verdant_medium
                WidgetSizeClass.LARGE -> R.layout.widget_verdant_large
            }
        }
        return when {
            minWidthDp < 180 -> R.layout.widget_verdant_compact
            minHeightDp >= 185 -> R.layout.widget_verdant_large
            else -> R.layout.widget_verdant_medium
        }
    }
}

class VerdantProgressWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.COMPLETION_RING
    override val defaultStyle = WidgetVisualStyle.RING_PROGRESS
    override val defaultLayoutSize = WidgetSizeClass.SMALL
}

class VerdantTasksWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.DAILY_TASKS
    override val defaultStyle = WidgetVisualStyle.BOTANICAL_LIGHT
    override val defaultLayoutSize = WidgetSizeClass.MEDIUM
}

class VerdantHabitsWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.HABIT_TRACKER
    override val defaultStyle = WidgetVisualStyle.EMERALD_FOCUS
    override val defaultLayoutSize = WidgetSizeClass.MEDIUM
}

class VerdantFocusWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.FOCUS_TIMER
    override val defaultStyle = WidgetVisualStyle.MINIMAL
    override val defaultLayoutSize = WidgetSizeClass.MEDIUM
}

class VerdantGardenWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.VIRTUAL_GARDEN
    override val defaultStyle = WidgetVisualStyle.GARDEN_ILLUSTRATION
    override val defaultLayoutSize = WidgetSizeClass.MEDIUM
}

class VerdantDashboardWidgetProvider : BaseVerdantWidgetProvider() {
    override val defaultConcept = WidgetConcept.TODAY_PROGRESS
    override val defaultStyle = WidgetVisualStyle.PREMIUM_DASHBOARD
    override val defaultLayoutSize = WidgetSizeClass.LARGE
}

/**
 * Restores and refreshes all native Verdant Home Screen Widgets after device reboot,
 * app update, midnight date rollovers, or timezone changes.
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            WidgetSnapshotStore.refreshAllWidgets(context)
        }
    }
}

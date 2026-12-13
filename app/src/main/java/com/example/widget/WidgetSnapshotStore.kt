package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.data.DateUtils
import org.json.JSONObject

data class WidgetInstanceConfig(
    val concept: WidgetConcept,
    val style: WidgetVisualStyle
)

/**
 * Lightweight SharedPreferences cache bridging Verdant's live state and native Android Home Screen Widgets.
 * - Zero background polling; updated only when real app data changes or user configures a widget.
 * - Immediately wiped on sign-out so widgets NEVER leak private data.
 */
object WidgetSnapshotStore {

    private const val PREFS_NAME = "verdant_home_widgets_v2"
    private const val KEY_SNAPSHOT_JSON = "snapshot_json"
    private const val KEY_PENDING_ACTION_TOKEN = "pending_action_token"
    private const val KEY_LAST_HANDLED_ACTION_TOKEN = "last_handled_action_token"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSnapshotAndRefresh(context: Context, snapshot: WidgetSnapshot) {
        val obj = JSONObject().apply {
            put("isAuthenticated", snapshot.isAuthenticated)
            put("isLocalOnlyMode", snapshot.isLocalOnlyMode)
            put("isOffline", snapshot.isOffline)
            put("todayDateKey", snapshot.todayDateKey)
            put("displayName", snapshot.displayName.take(40))
            put("completedTasksToday", snapshot.completedTasksToday)
            put("totalTasksToday", snapshot.totalTasksToday)
            put("nextTaskId", snapshot.nextTaskId)
            put("nextTaskTitle", snapshot.nextTaskTitle.take(60))
            put("nextTaskDueTime", snapshot.nextTaskDueTime.take(20))
            put("completedHabitsToday", snapshot.completedHabitsToday)
            put("scheduledHabitsToday", snapshot.scheduledHabitsToday)
            put("nextHabitId", snapshot.nextHabitId)
            put("nextHabitTitle", snapshot.nextHabitTitle.take(60))
            put("focusMinutesToday", snapshot.focusMinutesToday)
            put("focusGoalMinutes", snapshot.focusGoalMinutes)
            put("focusSessionsToday", snapshot.focusSessionsToday)
            put("currentStreak", snapshot.currentStreak)
            put("longestStreak", snapshot.longestStreak)
            put("activeDayCount", snapshot.activeDayCount)
            put("claimedActiveDaysCount", snapshot.claimedActiveDaysCount)
            put("sunlightXp", snapshot.sunlightXp)
            put("gardenCoins", snapshot.gardenCoins)
            put("waterDrops", snapshot.waterDrops)
            put("activeGoalsCount", snapshot.activeGoalsCount)
            put("topGoalTitle", snapshot.topGoalTitle.take(60))
            put("topGoalProgressPct", snapshot.topGoalProgressPct)
            put("weeklyProgressPct", snapshot.weeklyProgressPct)
            put("monthlyProgressPct", snapshot.monthlyProgressPct)
            put("productivityScore", snapshot.productivityScore)
            put("nextEventTitle", snapshot.nextEventTitle.take(60))
            put("nextEventTime", snapshot.nextEventTime.take(20))
            put("completedRoutinesToday", snapshot.completedRoutinesToday)
            put("totalRoutinesToday", snapshot.totalRoutinesToday)
            put("activeTreeSpecies", snapshot.activeTreeSpecies)
            put("activeTreeXp", snapshot.activeTreeXp)
            put("unlockedPlotsCount", snapshot.unlockedPlotsCount)
            put("journalLoggedToday", snapshot.journalLoggedToday)
            put("updatedEpochMs", if (snapshot.updatedEpochMs > 0L) snapshot.updatedEpochMs else System.currentTimeMillis())
        }
        prefs(context).edit().putString(KEY_SNAPSHOT_JSON, obj.toString()).apply()
        refreshAllWidgets(context)
    }

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val raw = prefs(context).getString(KEY_SNAPSHOT_JSON, null) ?: return WidgetSnapshot()
        return runCatching {
            val o = JSONObject(raw)
            WidgetSnapshot(
                isAuthenticated = o.optBoolean("isAuthenticated", false),
                isLocalOnlyMode = o.optBoolean("isLocalOnlyMode", false),
                isOffline = o.optBoolean("isOffline", false),
                todayDateKey = o.optString("todayDateKey", DateUtils.todayDateKey()),
                displayName = o.optString("displayName", ""),
                completedTasksToday = o.optInt("completedTasksToday", 0),
                totalTasksToday = o.optInt("totalTasksToday", 0),
                nextTaskId = o.optString("nextTaskId", ""),
                nextTaskTitle = o.optString("nextTaskTitle", ""),
                nextTaskDueTime = o.optString("nextTaskDueTime", ""),
                completedHabitsToday = o.optInt("completedHabitsToday", 0),
                scheduledHabitsToday = o.optInt("scheduledHabitsToday", 0),
                nextHabitId = o.optString("nextHabitId", ""),
                nextHabitTitle = o.optString("nextHabitTitle", ""),
                focusMinutesToday = o.optInt("focusMinutesToday", 0),
                focusGoalMinutes = o.optInt("focusGoalMinutes", 120),
                focusSessionsToday = o.optInt("focusSessionsToday", 0),
                currentStreak = o.optInt("currentStreak", 0),
                longestStreak = o.optInt("longestStreak", 0),
                activeDayCount = o.optInt("activeDayCount", 0),
                claimedActiveDaysCount = o.optInt("claimedActiveDaysCount", 0),
                sunlightXp = o.optLong("sunlightXp", 0L),
                gardenCoins = o.optLong("gardenCoins", 0L),
                waterDrops = o.optLong("waterDrops", 0L),
                activeGoalsCount = o.optInt("activeGoalsCount", 0),
                topGoalTitle = o.optString("topGoalTitle", ""),
                topGoalProgressPct = o.optInt("topGoalProgressPct", 0),
                weeklyProgressPct = o.optInt("weeklyProgressPct", 0),
                monthlyProgressPct = o.optInt("monthlyProgressPct", 0),
                productivityScore = o.optInt("productivityScore", 0),
                nextEventTitle = o.optString("nextEventTitle", ""),
                nextEventTime = o.optString("nextEventTime", ""),
                completedRoutinesToday = o.optInt("completedRoutinesToday", 0),
                totalRoutinesToday = o.optInt("totalRoutinesToday", 0),
                activeTreeSpecies = o.optString("activeTreeSpecies", "MANGO"),
                activeTreeXp = o.optLong("activeTreeXp", 0L),
                unlockedPlotsCount = o.optInt("unlockedPlotsCount", 1),
                journalLoggedToday = o.optBoolean("journalLoggedToday", false),
                updatedEpochMs = o.optLong("updatedEpochMs", 0L)
            )
        }.getOrDefault(WidgetSnapshot())
    }

    /**
     * Immediately clears private user snapshot data on sign-out and refreshes all widgets to Sign-In state.
     */
    fun clearOnSignOut(context: Context) {
        prefs(context).edit()
            .remove(KEY_SNAPSHOT_JSON)
            .remove(KEY_PENDING_ACTION_TOKEN)
            .apply()
        refreshAllWidgets(context)
    }

    fun saveInstanceConfig(context: Context, appWidgetId: Int, concept: WidgetConcept, style: WidgetVisualStyle) {
        prefs(context).edit()
            .putString("w_concept_$appWidgetId", concept.name)
            .putString("w_style_$appWidgetId", style.name)
            .apply()
    }

    fun loadInstanceConfig(
        context: Context,
        appWidgetId: Int,
        defaultConcept: WidgetConcept,
        defaultStyle: WidgetVisualStyle = WidgetVisualStyle.BOTANICAL_LIGHT
    ): WidgetInstanceConfig {
        val p = prefs(context)
        val concept = WidgetConcept.fromRaw(p.getString("w_concept_$appWidgetId", defaultConcept.name))
        val style = WidgetVisualStyle.fromRaw(p.getString("w_style_$appWidgetId", defaultStyle.name))
        return WidgetInstanceConfig(concept = concept, style = style)
    }

    fun deleteInstanceConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("w_concept_$appWidgetId")
            .remove("w_style_$appWidgetId")
            .apply()
    }

    /**
     * Idempotent action token guard so repeated widget taps never duplicate task/habit mutations.
     */
    fun markActionHandledIfNew(context: Context, token: String): Boolean {
        if (token.isBlank()) return false
        val p = prefs(context)
        val last = p.getString(KEY_LAST_HANDLED_ACTION_TOKEN, null)
        if (last == token) return false
        p.edit().putString(KEY_LAST_HANDLED_ACTION_TOKEN, token).apply()
        return true
    }

    fun allProviderClasses(): List<Class<out BaseVerdantWidgetProvider>> = listOf(
        VerdantProgressWidgetProvider::class.java,
        VerdantTasksWidgetProvider::class.java,
        VerdantHabitsWidgetProvider::class.java,
        VerdantFocusWidgetProvider::class.java,
        VerdantGardenWidgetProvider::class.java,
        VerdantDashboardWidgetProvider::class.java
    )

    fun refreshAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        allProviderClasses().forEach { cls ->
            val ids = manager.getAppWidgetIds(ComponentName(appContext, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(appContext, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }
        }
    }
}

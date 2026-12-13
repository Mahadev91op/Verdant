package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

data class VerdantBackupBundle(
    val exportedAtDate: String,
    val tasks: List<DailyTask>,
    val habits: List<Habit>,
    val events: List<CalendarEvent>,
    val studySessions: List<StudySession>,
    val goals: List<Goal>,
    val skills: List<Skill>,
    val journalEntries: List<JournalEntry>,
    val notes: List<KnowledgeNote>,
    val routines: List<Routine>
)

/**
 * Pure CSV, JSON Backup/Restore, and native Android PdfDocument report exporter.
 * Uses Android built-in org.json and PdfDocument with zero extra dependencies.
 */
object ReportExportEngine {

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildStudyCsv(sessions: List<StudySession>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Subject,Mode,DurationMinutes,BreakMinutes,XpEarned,TimeRange,Notes")
        sessions.sortedByDescending { it.dateKey }.forEach { s ->
            sb.append(csvEscape(s.dateKey)).append(',')
            sb.append(csvEscape(s.subject)).append(',')
            sb.append(csvEscape(s.mode)).append(',')
            sb.append(s.durationMinutes).append(',')
            sb.append(s.breakMinutes).append(',')
            sb.append(s.xpEarned).append(',')
            sb.append(csvEscape(s.timeRangeLabel)).append(',')
            sb.appendLine(csvEscape(s.notes))
        }
        return sb.toString()
    }

    fun buildFullBackupJson(
        profile: UserProfile?,
        tasks: List<DailyTask>,
        habits: List<Habit>,
        events: List<CalendarEvent>,
        studySessions: List<StudySession>,
        goals: List<Goal>,
        skills: List<Skill>,
        journalEntries: List<JournalEntry>,
        notes: List<KnowledgeNote>,
        routines: List<Routine>
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 2)
        root.put("app", "Verdant")
        root.put("exportedAtDate", DateUtils.todayDateKey())

        if (profile != null) {
            root.put("profileSummary", JSONObject().apply {
                put("displayName", profile.displayName)
                put("sunlightXp", profile.sunlightXp)
                put("gardenLevel", profile.gardenLevel)
                put("currentStreak", profile.currentStreak)
                put("longestStreak", profile.longestStreak)
                put("dailyStudyGoalMinutes", profile.dailyStudyGoalMinutes)
                put("totalStudyMinutes", profile.totalStudyMinutes)
            })
        }

        root.put("tasks", JSONArray().apply {
            tasks.forEach { t ->
                put(JSONObject().apply {
                    put("title", t.title)
                    put("timeBlock", t.timeBlock)
                    put("dueTime", t.dueTime)
                    put("dateKey", t.dateKey)
                    put("priority", t.priority)
                    put("completed", t.completed)
                    put("reminderEnabled", t.reminderEnabled)
                    put("goalId", t.goalId ?: "")
                })
            }
        })

        root.put("habits", JSONArray().apply {
            habits.forEach { h ->
                put(JSONObject().apply {
                    put("title", h.title)
                    put("habitType", h.habitType)
                    put("targetCount", h.targetCount)
                    put("unit", h.unit)
                    put("scheduleType", h.scheduleType)
                    put("scheduledDays", JSONArray(h.scheduledDays))
                    put("reminderTime", h.reminderTime)
                })
            }
        })

        root.put("events", JSONArray().apply {
            events.forEach { e ->
                put(JSONObject().apply {
                    put("title", e.title)
                    put("dateKey", e.dateKey)
                    put("startMinutes", e.startMinutes)
                    put("endMinutes", e.endMinutes)
                    put("colorCategory", e.colorCategory)
                    put("recurrence", e.recurrence)
                    put("reminderOffsetMinutes", e.reminderOffsetMinutes)
                    put("notes", e.notes)
                })
            }
        })

        root.put("studySessions", JSONArray().apply {
            studySessions.forEach { s ->
                put(JSONObject().apply {
                    put("subject", s.subject)
                    put("mode", s.mode)
                    put("durationMinutes", s.durationMinutes)
                    put("breakMinutes", s.breakMinutes)
                    put("xpEarned", s.xpEarned)
                    put("dateKey", s.dateKey)
                    put("startHour", s.startHour)
                    put("timeRangeLabel", s.timeRangeLabel)
                    put("notes", s.notes)
                })
            }
        })

        root.put("goals", JSONArray().apply {
            goals.forEach { g ->
                put(JSONObject().apply {
                    put("title", g.title)
                    put("description", g.description)
                    put("category", g.category)
                    put("priority", g.priority)
                    put("startDate", g.startDate)
                    put("targetDate", g.targetDate)
                    put("archived", g.archived)
                    put("completed", g.completed)
                    put("milestones", JSONArray().apply {
                        g.milestones.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("title", m.title)
                                put("targetDate", m.targetDate)
                                put("completed", m.completed)
                            })
                        }
                    })
                })
            }
        })

        root.put("skills", JSONArray().apply {
            skills.forEach { sk ->
                put(JSONObject().apply {
                    put("name", sk.name)
                    put("category", sk.category)
                    put("currentLevel", sk.currentLevel)
                    put("targetLevel", sk.targetLevel)
                    put("learningMinutes", sk.learningMinutes)
                    put("practiceCount", sk.practiceCount)
                    put("resources", JSONArray(sk.resources))
                    put("projects", JSONArray(sk.projects))
                    put("notes", sk.notes)
                    put("milestones", JSONArray().apply {
                        sk.milestones.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("title", m.title)
                                put("completed", m.completed)
                            })
                        }
                    })
                })
            }
        })

        root.put("journalEntries", JSONArray().apply {
            journalEntries.forEach { j ->
                put(JSONObject().apply {
                    put("dateKey", j.dateKey)
                    put("reflection", j.reflection)
                    put("learnedToday", j.learnedToday)
                    put("wentWell", j.wentWell)
                    put("couldImprove", j.couldImprove)
                    put("tomorrowPriority", j.tomorrowPriority)
                    put("mood", j.mood)
                    put("tags", JSONArray(j.tags))
                })
            }
        })

        root.put("notes", JSONArray().apply {
            notes.forEach { n ->
                put(JSONObject().apply {
                    put("title", n.title)
                    put("content", n.content)
                    put("category", n.category)
                    put("tags", JSONArray(n.tags))
                    put("pinned", n.pinned)
                    put("favorite", n.favorite)
                })
            }
        })

        root.put("routines", JSONArray().apply {
            routines.forEach { r ->
                put(JSONObject().apply {
                    put("name", r.name)
                    put("slot", r.slot)
                    put("startMinutes", r.startMinutes)
                    put("endMinutes", r.endMinutes)
                    put("repeatDays", JSONArray(r.repeatDays))
                    put("steps", JSONArray(r.steps))
                    put("reminderEnabled", r.reminderEnabled)
                    put("paused", r.paused)
                    put("completedDates", JSONArray(r.completedDates))
                })
            }
        })

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<VerdantBackupBundle> {
        return runCatching {
            val root = JSONObject(rawJson)
            require(root.optString("app") == "Verdant") { "File is not a valid Verdant backup JSON." }
            val exportedDate = root.optString("exportedAtDate", DateUtils.todayDateKey())

            val tasks = parseArray(root.optJSONArray("tasks")) { o ->
                DailyTask(
                    title = o.optString("title").take(120),
                    timeBlock = TimeBlock.fromRaw(o.optString("timeBlock")).name,
                    dueTime = o.optString("dueTime", "09:00 AM").take(20),
                    dateKey = o.optString("dateKey", DateUtils.todayDateKey()),
                    priority = TaskPriority.fromRaw(o.optString("priority")).name,
                    completed = o.optBoolean("completed", false),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    goalId = o.optString("goalId").takeIf { it.isNotBlank() }
                )
            }.filter { it.title.isNotBlank() }

            val habits = parseArray(root.optJSONArray("habits")) { o ->
                Habit(
                    title = o.optString("title").take(80),
                    habitType = HabitType.fromRaw(o.optString("habitType")).name,
                    targetCount = o.optLong("targetCount", 1L).coerceIn(1L, 500L),
                    unit = o.optString("unit", "times").take(30),
                    scheduleType = HabitSchedule.fromRaw(o.optString("scheduleType")).name,
                    scheduledDays = parseLongList(o.optJSONArray("scheduledDays")).ifEmpty { listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) },
                    reminderTime = o.optString("reminderTime", "08:00 AM").take(20)
                )
            }.filter { it.title.isNotBlank() }

            val events = parseArray(root.optJSONArray("events")) { o ->
                val start = o.optLong("startMinutes", 540L).coerceIn(0L, 1425L)
                val end = o.optLong("endMinutes", start + 60L).coerceIn(start + 15L, 1440L)
                CalendarEvent(
                    title = o.optString("title").take(120),
                    dateKey = o.optString("dateKey", DateUtils.todayDateKey()),
                    startMinutes = start,
                    endMinutes = end,
                    colorCategory = EventColor.fromRaw(o.optString("colorCategory")).name,
                    recurrence = EventRecurrence.fromRaw(o.optString("recurrence")).name,
                    reminderOffsetMinutes = o.optLong("reminderOffsetMinutes", 15L).coerceIn(0L, 1440L),
                    notes = o.optString("notes").take(300)
                )
            }.filter { it.title.isNotBlank() }

            val sessions = parseArray(root.optJSONArray("studySessions")) { o ->
                StudySession(
                    subject = o.optString("subject", "General Study").take(40),
                    mode = StudyMode.fromRaw(o.optString("mode")).name,
                    durationMinutes = o.optLong("durationMinutes", 25L).coerceIn(1L, 720L),
                    breakMinutes = o.optLong("breakMinutes", 0L).coerceIn(0L, 180L),
                    xpEarned = o.optLong("xpEarned", 20L).coerceIn(0L, 2000L),
                    dateKey = o.optString("dateKey", DateUtils.todayDateKey()),
                    startHour = o.optLong("startHour", 9L).coerceIn(0L, 23L),
                    timeRangeLabel = o.optString("timeRangeLabel").take(40),
                    notes = o.optString("notes").take(300)
                )
            }

            val goals = parseArray(root.optJSONArray("goals")) { o ->
                val msArr = o.optJSONArray("milestones")
                val milestones = parseArray(msArr) { m ->
                    GoalMilestone(
                        id = m.optString("id", "m_${System.nanoTime()}"),
                        title = m.optString("title").take(80),
                        targetDate = m.optString("targetDate", DateUtils.todayDateKey()),
                        completed = m.optBoolean("completed", false)
                    )
                }.filter { it.title.isNotBlank() }
                Goal(
                    title = o.optString("title").take(120),
                    description = o.optString("description").take(300),
                    category = GoalCategory.fromRaw(o.optString("category")).name,
                    priority = TaskPriority.fromRaw(o.optString("priority")).name,
                    startDate = o.optString("startDate", DateUtils.todayDateKey()),
                    targetDate = o.optString("targetDate", DateUtils.todayDateKey()),
                    archived = o.optBoolean("archived", false),
                    completed = o.optBoolean("completed", false),
                    milestones = milestones
                )
            }.filter { it.title.isNotBlank() }

            val skills = parseArray(root.optJSONArray("skills")) { o ->
                val ms = parseArray(o.optJSONArray("milestones")) { m ->
                    SkillMilestone(
                        id = m.optString("id", "sm_${System.nanoTime()}"),
                        title = m.optString("title").take(80),
                        completed = m.optBoolean("completed", false)
                    )
                }.filter { it.title.isNotBlank() }
                Skill(
                    name = o.optString("name").take(80),
                    category = o.optString("category", "General").take(40),
                    currentLevel = SkillLevel.fromRaw(o.optString("currentLevel")).name,
                    targetLevel = SkillLevel.fromRaw(o.optString("targetLevel")).name,
                    learningMinutes = o.optLong("learningMinutes", 0L).coerceAtLeast(0L),
                    practiceCount = o.optLong("practiceCount", 0L).coerceAtLeast(0L),
                    resources = parseStringList(o.optJSONArray("resources")),
                    projects = parseStringList(o.optJSONArray("projects")),
                    milestones = ms,
                    notes = o.optString("notes").take(1000)
                )
            }.filter { it.name.isNotBlank() }

            val journals = parseArray(root.optJSONArray("journalEntries")) { o ->
                JournalEntry(
                    dateKey = o.optString("dateKey"),
                    reflection = o.optString("reflection").take(2000),
                    learnedToday = o.optString("learnedToday").take(1000),
                    wentWell = o.optString("wentWell").take(1000),
                    couldImprove = o.optString("couldImprove").take(1000),
                    tomorrowPriority = o.optString("tomorrowPriority").take(300),
                    mood = o.optString("mood").take(30),
                    tags = parseStringList(o.optJSONArray("tags")).take(12)
                )
            }.filter { it.dateKey.length == 10 }

            val notes = parseArray(root.optJSONArray("notes")) { o ->
                KnowledgeNote(
                    title = o.optString("title").take(120),
                    content = o.optString("content").take(5000),
                    category = NoteCategory.fromRaw(o.optString("category")).name,
                    tags = parseStringList(o.optJSONArray("tags")).take(12),
                    pinned = o.optBoolean("pinned", false),
                    favorite = o.optBoolean("favorite", false)
                )
            }.filter { it.title.isNotBlank() }

            val routines = parseArray(root.optJSONArray("routines")) { o ->
                val start = o.optLong("startMinutes", 390L).coerceIn(0L, 1425L)
                val end = o.optLong("endMinutes", start + 45L).coerceIn(start + 15L, 1440L)
                Routine(
                    name = o.optString("name").take(80),
                    slot = RoutineSlot.fromRaw(o.optString("slot")).name,
                    startMinutes = start,
                    endMinutes = end,
                    repeatDays = parseLongList(o.optJSONArray("repeatDays")).ifEmpty { listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) },
                    steps = parseStringList(o.optJSONArray("steps")).take(20),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    paused = o.optBoolean("paused", false),
                    completedDates = parseStringList(o.optJSONArray("completedDates")).take(400)
                )
            }.filter { it.name.isNotBlank() }

            VerdantBackupBundle(
                exportedAtDate = exportedDate,
                tasks = tasks,
                habits = habits,
                events = events,
                studySessions = sessions,
                goals = goals,
                skills = skills,
                journalEntries = journals,
                notes = notes,
                routines = routines
            )
        }
    }

    fun writePdfReport(
        outputStream: OutputStream,
        profile: UserProfile?,
        timeframe: ReportTimeframe,
        scores: GrowthPillarScores
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#006C49")
            textSize = 22f
            isFakeBoldText = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#374151")
            textSize = 11.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#6B7280")
            textSize = 9.5f
        }

        var y = 56f
        canvas.drawText("VERDANT — Personal Growth Report", 40f, y, titlePaint)
        y += 22f
        canvas.drawText(
            "Grower: ${profile?.displayName ?: "Verdant User"}  •  Period: ${timeframe.label}  •  Generated: ${DateUtils.todayDateKey()}",
            40f, y, mutedPaint
        )
        y += 28f

        canvas.drawText("Activity Indicator Summary (0-100)", 40f, y, headingPaint)
        y += 18f
        val rows = listOf(
            "Overall Growth Score: ${scores.overallGrowth}/100",
            "Daily Discipline Score: ${scores.dailyDiscipline}/100",
            "Study Consistency: ${scores.studyConsistency}/100 (${scores.totalStudyMinutes} min total, ${scores.avgDailyStudyMinutes} min/day avg)",
            "Habit Consistency: ${scores.habitConsistency}/100",
            "Task Completion: ${scores.taskCompletion}/100 (${scores.tasksCompleted}/${scores.tasksTotal} tasks)",
            "Time Management: ${scores.timeManagement}/100",
            "Skill Development: ${scores.skillDevelopment}/100 (${scores.skillPracticeMinutes} min logged)",
            "Goal Completion: ${scores.goalCompletion}/100"
        )
        rows.forEach { line ->
            canvas.drawText("•  $line", 48f, y, bodyPaint)
            y += 20f
        }

        y += 14f
        canvas.drawText("Data-Derived Insights", 40f, y, headingPaint)
        y += 18f
        scores.insights.forEach { insight ->
            canvas.drawText("•  $insight", 48f, y, bodyPaint)
            y += 20f
        }

        y += 20f
        canvas.drawText(
            "Note: All scores are app-generated activity indicators derived from your recorded Verdant data,",
            40f, y, mutedPaint
        )
        y += 14f
        canvas.drawText("not clinical or scientific assessments.", 40f, y, mutedPaint)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    private fun <T> parseArray(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        val list = mutableListOf<T>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { list.add(mapper(it)) }
        }
        return list
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }

    private fun parseLongList(arr: JSONArray?): List<Long> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optLong(it) }
    }
}

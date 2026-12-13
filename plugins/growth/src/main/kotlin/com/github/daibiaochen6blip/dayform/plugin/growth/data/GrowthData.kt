package com.github.daibiaochen6blip.dayform.plugin.growth.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** 目标状态。目标有终点，不会永远挂在那里。 */
enum class GoalStatus(val label: String) {
    ACTIVE("进行中"),
    DONE("已完成"),
    ARCHIVED("已放弃"),
}

/**
 * 习惯不只是"名字 + 颜色"：有目标频次和单位，才能回答"这周该做几次、做到没有"。
 */
data class Habit(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    /** 每周几次；0 表示不限次数，只记有没有做 */
    val timesPerWeek: Int,
    /** 计量单位，例如「次」「页」「公里」 */
    val unit: String,
    val note: String,
    val createdDay: Long,
) {
    val targetLabel: String get() = if (timesPerWeek <= 0) "每天做一次" else "每周 $timesPerWeek 次"
}

data class FocusSession(
    val id: Long,
    val startedAt: Long,
    val minutes: Int,
    val label: String,
)

data class Goal(
    val id: Long,
    val title: String,
    val progress: Float,
    val target: Float,
    val unit: String,
    /** 期限；null 表示没有截止日期 */
    val dueDate: Long?,
    val status: GoalStatus,
    val note: String,
    val createdAt: Long,
) {
    val ratio: Float get() = if (target <= 0f) 0f else (progress / target).coerceIn(0f, 1f)
    val remaining: Float get() = (target - progress).coerceAtLeast(0f)
}

data class GrowthData(
    val habits: List<Habit> = emptyList(),
    /** habitId -> 打卡过的 epochDay 集合 */
    val checkIns: Map<Long, Set<Long>> = emptyMap(),
    val focusSessions: List<FocusSession> = emptyList(),
    val goals: List<Goal> = emptyList(),
)

class GrowthDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = GrowthSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_growth.db"
    override val schemaVersion: Int = 2

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("成长插件数据库需要 Android Context")
        return GrowthSqliteHandle(context, fileName, schemaVersion)
    }
}

class GrowthSqliteHandle(
    private val appContext: Context,
    private val fileName: String,
    schemaVersion: Int,
) : SQLiteOpenHelper(appContext, fileName, null, schemaVersion), DatabaseHandle {

    override val namespace: String = NAMESPACE
    override val filePath: String get() = appContext.getDatabasePath(fileName).absolutePath

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE habits (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                color_argb INTEGER NOT NULL,
                times_per_week INTEGER NOT NULL DEFAULT 0,
                unit TEXT NOT NULL DEFAULT '次',
                note TEXT NOT NULL DEFAULT '',
                created_day INTEGER NOT NULL,
                archived INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE habit_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                habit_id INTEGER NOT NULL,
                epoch_day INTEGER NOT NULL,
                UNIQUE(habit_id, epoch_day)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE focus_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                started_at INTEGER NOT NULL,
                minutes INTEGER NOT NULL,
                label TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE goals (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                progress REAL NOT NULL DEFAULT 0,
                target REAL NOT NULL DEFAULT 1,
                unit TEXT NOT NULL DEFAULT '',
                due_date INTEGER,
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE habits ADD COLUMN times_per_week INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE habits ADD COLUMN unit TEXT NOT NULL DEFAULT '次'")
            db.execSQL("ALTER TABLE habits ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE habits ADD COLUMN created_day INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE habits ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE goals ADD COLUMN due_date INTEGER")
            db.execSQL("ALTER TABLE goals ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'")
            db.execSQL("ALTER TABLE goals ADD COLUMN note TEXT NOT NULL DEFAULT ''")
        }
    }

    companion object {
        const val NAMESPACE = "growth"
    }
}

class GrowthRepository(private val handle: GrowthSqliteHandle) {

    private val _data = MutableStateFlow(GrowthData())
    val data: StateFlow<GrowthData> = _data.asStateFlow()

    fun cached(): GrowthData = _data.value

    suspend fun refresh() = withContext(Dispatchers.IO) { reload() }

    /* ---------------- 习惯 ---------------- */

    suspend fun saveHabit(habit: Habit): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("name", habit.name.trim())
            put("color_argb", habit.colorArgb)
            put("times_per_week", habit.timesPerWeek)
            put("unit", habit.unit.ifBlank { "次" })
            put("note", habit.note)
        }
        val id = if (habit.id == 0L) {
            values.put("created_day", DayMath.today())
            db.insert("habits", null, values)
        } else {
            db.update("habits", values, "id = ?", arrayOf(habit.id.toString()))
            habit.id
        }
        reload()
        id
    }

    suspend fun deleteHabit(id: Long) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        db.delete("habit_logs", "habit_id = ?", arrayOf(id.toString()))
        db.delete("habits", "id = ?", arrayOf(id.toString()))
        reload()
    }

    /** 打卡 / 取消打卡 */
    suspend fun toggleCheckIn(habitId: Long, epochDay: Long) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val exists = db.rawQuery(
            "SELECT 1 FROM habit_logs WHERE habit_id = ? AND epoch_day = ?",
            arrayOf(habitId.toString(), epochDay.toString()),
        ).use { it.moveToFirst() }
        if (exists) {
            db.delete(
                "habit_logs",
                "habit_id = ? AND epoch_day = ?",
                arrayOf(habitId.toString(), epochDay.toString()),
            )
        } else {
            db.insert(
                "habit_logs",
                null,
                ContentValues().apply {
                    put("habit_id", habitId)
                    put("epoch_day", epochDay)
                },
            )
        }
        reload()
    }

    /* ---------------- 专注 ---------------- */

    suspend fun addFocusSession(minutes: Int, label: String) = withContext(Dispatchers.IO) {
        handle.writableDatabase.insert(
            "focus_sessions",
            null,
            ContentValues().apply {
                put("started_at", System.currentTimeMillis())
                put("minutes", minutes)
                put("label", label)
            },
        )
        reload()
    }

    /* ---------------- 目标 ---------------- */

    suspend fun saveGoal(goal: Goal): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("title", goal.title.trim())
            put("progress", goal.progress)
            put("target", goal.target.coerceAtLeast(0.1f))
            put("unit", goal.unit)
            goal.dueDate?.let { put("due_date", it) } ?: putNull("due_date")
            put("status", goal.status.name)
            put("note", goal.note)
        }
        val id = if (goal.id == 0L) {
            values.put("created_at", System.currentTimeMillis())
            db.insert("goals", null, values)
        } else {
            db.update("goals", values, "id = ?", arrayOf(goal.id.toString()))
            goal.id
        }
        reload()
        id
    }

    /** 推进进度；到达目标自动置为已完成 */
    suspend fun advanceGoal(id: Long, delta: Float) = withContext(Dispatchers.IO) {
        val goal = cached().goals.firstOrNull { it.id == id } ?: return@withContext
        val next = (goal.progress + delta).coerceIn(0f, goal.target)
        val status = when {
            goal.status == GoalStatus.ARCHIVED -> GoalStatus.ARCHIVED
            next >= goal.target -> GoalStatus.DONE
            else -> GoalStatus.ACTIVE
        }
        handle.writableDatabase.update(
            "goals",
            ContentValues().apply {
                put("progress", next)
                put("status", status.name)
            },
            "id = ?",
            arrayOf(id.toString()),
        )
        reload()
    }

    suspend fun setGoalStatus(id: Long, status: GoalStatus) = withContext(Dispatchers.IO) {
        handle.writableDatabase.update(
            "goals",
            ContentValues().apply { put("status", status.name) },
            "id = ?",
            arrayOf(id.toString()),
        )
        reload()
    }

    suspend fun deleteGoal(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("goals", "id = ?", arrayOf(id.toString()))
        reload()
    }

    /* ---------------- 读 ---------------- */

    private fun reload() {
        val db = handle.readableDatabase
        val since = DayMath.today() - 120

        val habits = mutableListOf<Habit>()
        db.query("habits", null, "archived = 0", null, null, null, "id ASC").use { cursor ->
            while (cursor.moveToNext()) habits += cursor.toHabit()
        }

        val checkIns = mutableMapOf<Long, MutableSet<Long>>()
        db.query("habit_logs", null, "epoch_day >= ?", arrayOf(since.toString()), null, null, null)
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val habitId = cursor.getLong(cursor.getColumnIndexOrThrow("habit_id"))
                    val day = cursor.getLong(cursor.getColumnIndexOrThrow("epoch_day"))
                    checkIns.getOrPut(habitId) { mutableSetOf() }.add(day)
                }
            }

        val sessions = mutableListOf<FocusSession>()
        db.query("focus_sessions", null, null, null, null, null, "started_at DESC").use { cursor ->
            while (cursor.moveToNext()) {
                sessions += FocusSession(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    startedAt = cursor.getLong(cursor.getColumnIndexOrThrow("started_at")),
                    minutes = cursor.getInt(cursor.getColumnIndexOrThrow("minutes")),
                    label = cursor.getString(cursor.getColumnIndexOrThrow("label")),
                )
            }
        }

        val goals = mutableListOf<Goal>()
        db.query("goals", null, null, null, null, null, "status ASC, created_at DESC").use { cursor ->
            while (cursor.moveToNext()) goals += cursor.toGoal()
        }

        _data.value = GrowthData(
            habits = habits,
            checkIns = checkIns,
            focusSessions = sessions,
            goals = goals,
        )
    }

    private fun Cursor.longOrNull(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private fun Cursor.toHabit(): Habit = Habit(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        colorArgb = getLong(getColumnIndexOrThrow("color_argb")),
        timesPerWeek = runCatching { getInt(getColumnIndexOrThrow("times_per_week")) }.getOrDefault(0),
        unit = runCatching { getString(getColumnIndexOrThrow("unit")) }.getOrDefault("次"),
        note = runCatching { getString(getColumnIndexOrThrow("note")) }.getOrDefault(""),
        createdDay = runCatching { getLong(getColumnIndexOrThrow("created_day")) }.getOrDefault(0L),
    )

    private fun Cursor.toGoal(): Goal = Goal(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        progress = getFloat(getColumnIndexOrThrow("progress")),
        target = getFloat(getColumnIndexOrThrow("target")),
        unit = getString(getColumnIndexOrThrow("unit")),
        dueDate = longOrNull("due_date"),
        status = runCatching { GoalStatus.valueOf(getString(getColumnIndexOrThrow("status"))) }
            .getOrDefault(GoalStatus.ACTIVE),
        note = runCatching { getString(getColumnIndexOrThrow("note")) }.getOrDefault(""),
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
    )
}

/* ------------------------------------------------------------------ 统计 */

/** 习惯的连续打卡天数（含今天，允许今天还没打但昨天打了） */
fun GrowthData.streakOf(habitId: Long, today: Long): Int {
    val days = checkIns[habitId].orEmpty()
    var cursor = if (today in days) today else today - 1
    var streak = 0
    while (cursor in days) {
        streak++
        cursor--
    }
    return streak
}

fun GrowthData.checkInsBetween(habitId: Long, from: Long, to: Long): Int =
    checkIns[habitId].orEmpty().count { it in from..to }

fun GrowthData.focusMinutesBetween(from: Long, to: Long): Int =
    focusSessions.filter {
        val day = DayMath.fromMillis(it.startedAt)
        day in from..to
    }.sumOf { it.minutes }

/** 区间内的打卡率：应做次数 = 每周目标 × 周数，未设目标时按每天一次算 */
fun GrowthData.checkInRate(habit: Habit, from: Long, to: Long): Float {
    val weeks = ((to - from + 1).toFloat() / 7f).coerceAtLeast(1f / 7f)
    val expected = if (habit.timesPerWeek <= 0) {
        (to - from + 1).coerceAtLeast(1).toFloat()
    } else {
        habit.timesPerWeek * weeks
    }
    val actual = checkInsBetween(habit.id, from, to).toFloat()
    return (actual / expected).coerceIn(0f, 1f)
}

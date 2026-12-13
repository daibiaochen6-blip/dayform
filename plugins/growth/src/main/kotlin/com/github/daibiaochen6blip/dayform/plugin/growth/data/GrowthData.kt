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

data class Habit(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    val createdAt: Long,
)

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
)

/** 一次性读取的成长数据快照，避免页面拼多个 Flow。 */
data class GrowthData(
    val habits: List<Habit> = emptyList(),
    val checkIns: Map<Long, Set<Long>> = emptyMap(),
    val focusSessions: List<FocusSession> = emptyList(),
    val goals: List<Goal> = emptyList(),
)

class GrowthDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = GrowthSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_growth.db"
    override val schemaVersion: Int = 1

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
                created_at INTEGER NOT NULL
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
                unit TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val NAMESPACE = "growth"
    }
}

class GrowthRepository(private val handle: GrowthSqliteHandle) {

    private val _data = MutableStateFlow(GrowthData())
    val data: StateFlow<GrowthData> = _data.asStateFlow()

    fun cached(): GrowthData = _data.value

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _data.value = readAll()
    }

    suspend fun addHabit(name: String, colorArgb: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.insert(
            "habits",
            null,
            ContentValues().apply {
                put("name", name.ifBlank { "新习惯" })
                put("color_argb", colorArgb)
                put("created_at", System.currentTimeMillis())
            },
        )
        _data.value = readAll()
    }

    suspend fun deleteHabit(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("habits", "id = ?", arrayOf(id.toString()))
        handle.writableDatabase.delete("habit_logs", "habit_id = ?", arrayOf(id.toString()))
        _data.value = readAll()
    }

    /** 打卡/取消打卡。 */
    suspend fun toggleCheckIn(habitId: Long, epochDay: Long) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val exists = db.rawQuery(
            "SELECT 1 FROM habit_logs WHERE habit_id = ? AND epoch_day = ? LIMIT 1",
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
        _data.value = readAll()
    }

    suspend fun addFocusSession(minutes: Int, label: String) = withContext(Dispatchers.IO) {
        if (minutes <= 0) return@withContext
        handle.writableDatabase.insert(
            "focus_sessions",
            null,
            ContentValues().apply {
                put("started_at", System.currentTimeMillis())
                put("minutes", minutes)
                put("label", label)
            },
        )
        _data.value = readAll()
    }

    suspend fun addGoal(title: String, target: Float, unit: String) = withContext(Dispatchers.IO) {
        handle.writableDatabase.insert(
            "goals",
            null,
            ContentValues().apply {
                put("title", title.ifBlank { "新目标" })
                put("progress", 0f)
                put("target", target.coerceAtLeast(1f))
                put("unit", unit)
            },
        )
        _data.value = readAll()
    }

    suspend fun updateGoalProgress(id: Long, progress: Float) = withContext(Dispatchers.IO) {
        handle.writableDatabase.update(
            "goals",
            ContentValues().apply { put("progress", progress.coerceAtLeast(0f)) },
            "id = ?",
            arrayOf(id.toString()),
        )
        _data.value = readAll()
    }

    suspend fun deleteGoal(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("goals", "id = ?", arrayOf(id.toString()))
        _data.value = readAll()
    }

    private fun readAll(): GrowthData {
        val db = handle.readableDatabase
        val since = DayMath.today() - 120
        val habits = mutableListOf<Habit>()
        db.query("habits", null, null, null, null, null, "created_at ASC").use { cursor ->
            while (cursor.moveToNext()) habits += cursor.toHabit()
        }
        val checkIns = mutableMapOf<Long, MutableSet<Long>>()
        db.rawQuery(
            "SELECT habit_id, epoch_day FROM habit_logs WHERE epoch_day >= ?",
            arrayOf(since.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val habitId = cursor.getLong(0)
                val day = cursor.getLong(1)
                checkIns.getOrPut(habitId) { mutableSetOf() }.add(day)
            }
        }
        val sessions = mutableListOf<FocusSession>()
        db.query("focus_sessions", null, null, null, null, null, "started_at DESC").use { cursor ->
            while (cursor.moveToNext()) sessions += cursor.toSession()
        }
        val goals = mutableListOf<Goal>()
        db.query("goals", null, null, null, null, null, "id DESC").use { cursor ->
            while (cursor.moveToNext()) goals += cursor.toGoal()
        }
        return GrowthData(
            habits = habits,
            checkIns = checkIns,
            focusSessions = sessions,
            goals = goals,
        )
    }

    private fun Cursor.toHabit(): Habit = Habit(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        colorArgb = getLong(getColumnIndexOrThrow("color_argb")),
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
    )

    private fun Cursor.toSession(): FocusSession = FocusSession(
        id = getLong(getColumnIndexOrThrow("id")),
        startedAt = getLong(getColumnIndexOrThrow("started_at")),
        minutes = getInt(getColumnIndexOrThrow("minutes")),
        label = getString(getColumnIndexOrThrow("label")),
    )

    private fun Cursor.toGoal(): Goal = Goal(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        progress = getFloat(getColumnIndexOrThrow("progress")),
        target = getFloat(getColumnIndexOrThrow("target")),
        unit = getString(getColumnIndexOrThrow("unit")),
    )
}

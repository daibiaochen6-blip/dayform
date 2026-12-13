package com.github.daibiaochen6blip.dayform.plugin.calendar.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaKind
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaProvider
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * 四类对象共用一张表，但字段语义按类型区分：
 * - 事件：有开始时间，可跨时段
 * - 时间块：一段被占住的时间（开始 + 结束）
 * - 倒数日：只有日期，不占时段，倒着数
 * - 纪念日：只有日期，可每年重复
 */
enum class EventKind(val label: String) {
    EVENT("事件"),
    BLOCK("时间块"),
    DDAY("倒数日"),
    ANNIVERSARY("纪念日"),
    ;

    /** 是否需要时段（开始/结束时间） */
    val timed: Boolean get() = this == EVENT || this == BLOCK

    /** 默认是否每年重复 */
    val recurringYearly: Boolean get() = this == ANNIVERSARY
}

data class CalEvent(
    val id: Long,
    val title: String,
    val notes: String,
    val dateEpoch: Long,
    val startMinute: Int?,
    val endMinute: Int?,
    val kind: EventKind,
    val colorArgb: Long?,
    /** 关联任务的来源插件 id；null 表示没关联 */
    val taskSource: String?,
    /** 关联任务的 id；显示时实时解析标题，不存副本 */
    val taskId: Long?,
    val yearly: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val timed: Boolean get() = kind.timed
    val taskKey: String? get() = if (taskSource != null && taskId != null) "$taskSource:$taskId" else null
}

class CalendarDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = CalendarSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_calendar.db"
    override val schemaVersion: Int = 2

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("日历插件数据库需要 Android Context")
        return CalendarSqliteHandle(context, fileName, schemaVersion)
    }
}

class CalendarSqliteHandle(
    private val appContext: Context,
    private val fileName: String,
    schemaVersion: Int,
) : SQLiteOpenHelper(appContext, fileName, null, schemaVersion), DatabaseHandle {

    override val namespace: String = NAMESPACE
    override val filePath: String get() = appContext.getDatabasePath(fileName).absolutePath

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                date_epoch INTEGER NOT NULL,
                start_minute INTEGER,
                end_minute INTEGER,
                kind TEXT NOT NULL,
                color_argb INTEGER,
                task_source TEXT,
                task_id INTEGER,
                yearly INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_events_date ON events(date_epoch)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE events ADD COLUMN task_source TEXT")
            db.execSQL("ALTER TABLE events ADD COLUMN task_id INTEGER")
            db.execSQL("ALTER TABLE events ADD COLUMN yearly INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE events ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0")
        }
    }

    companion object {
        const val NAMESPACE = "calendar"
    }
}

class CalendarRepository(
    private val handle: CalendarSqliteHandle,
    private val onChanged: () -> Unit,
) {

    private val _items = MutableStateFlow<List<CalEvent>>(emptyList())
    val items: StateFlow<List<CalEvent>> = _items.asStateFlow()

    fun cached(): List<CalEvent> = _items.value

    suspend fun refresh() = withContext(Dispatchers.IO) { reload() }

    suspend fun save(event: CalEvent): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("title", event.title.trim().ifBlank { "未命名" })
            put("notes", event.notes)
            put("date_epoch", event.dateEpoch)
            event.startMinute?.let { put("start_minute", it) } ?: putNull("start_minute")
            event.endMinute?.let { put("end_minute", it) } ?: putNull("end_minute")
            put("kind", event.kind.name)
            event.colorArgb?.let { put("color_argb", it) } ?: putNull("color_argb")
            event.taskSource?.let { put("task_source", it) } ?: putNull("task_source")
            event.taskId?.let { put("task_id", it) } ?: putNull("task_id")
            put("yearly", if (event.yearly) 1 else 0)
            put("updated_at", now)
        }
        val id = if (event.id == 0L) {
            values.put("created_at", now)
            db.insert("events", null, values)
        } else {
            db.update("events", values, "id = ?", arrayOf(event.id.toString()))
            event.id
        }
        reload()
        id
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("events", "id = ?", arrayOf(id.toString()))
        reload()
    }

    private fun reload() {
        val list = mutableListOf<CalEvent>()
        handle.readableDatabase
            .query("events", null, null, null, null, null, "date_epoch ASC, start_minute ASC, id ASC")
            .use { cursor -> while (cursor.moveToNext()) list += cursor.toEvent() }
        _items.value = list
        onChanged()
    }

    private fun Cursor.longOrNull(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private fun Cursor.intOrNull(column: String): Int? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getInt(it) }

    private fun Cursor.toEvent(): CalEvent = CalEvent(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        notes = getString(getColumnIndexOrThrow("notes")),
        dateEpoch = getLong(getColumnIndexOrThrow("date_epoch")),
        startMinute = intOrNull("start_minute"),
        endMinute = intOrNull("end_minute"),
        kind = runCatching { EventKind.valueOf(getString(getColumnIndexOrThrow("kind"))) }
            .getOrDefault(EventKind.EVENT),
        colorArgb = longOrNull("color_argb"),
        taskSource = getColumnIndexOrThrow("task_source").let {
            if (isNull(it)) null else getString(it)
        },
        taskId = longOrNull("task_id"),
        yearly = getColumnIndexOrThrow("yearly").let { !isNull(it) && getInt(it) == 1 },
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = longOrNull("updated_at") ?: 0L,
    )
}

/**
 * 把时间块、事件、倒数日、纪念日投影给内核。
 * 日历因此也是"当天有什么"的数据源之一，四个页面读的是同一份视图。
 */
class CalendarAgendaProvider(private val repository: CalendarRepository) : AgendaProvider {

    override val source: String = CalendarSqliteHandle.NAMESPACE

    override fun entriesFor(dateEpochDay: Long): List<AgendaEntry> =
        repository.cached()
            .filter { it.occursOn(dateEpochDay) }
            .map { it.toEntry(dateEpochDay) }

    override fun entriesBetween(fromEpochDay: Long, toEpochDay: Long): List<AgendaEntry> {
        val list = mutableListOf<AgendaEntry>()
        var day = fromEpochDay
        while (day <= toEpochDay) {
            list += entriesFor(day)
            day++
        }
        return list
    }

    override fun all(): List<AgendaEntry> = repository.cached().map { it.toEntry(it.dateEpoch) }

    private fun CalEvent.occursOn(day: Long): Boolean {
        if (dateEpoch == day) return true
        if (!yearly) return false
        val (_, month, dayOfMonth) = DayMath.civil(day)
        val (_, eventMonth, eventDay) = DayMath.civil(dateEpoch)
        return day > dateEpoch && month == eventMonth && dayOfMonth == eventDay
    }

    private fun CalEvent.toEntry(day: Long): AgendaEntry = AgendaEntry(
        source = CalendarSqliteHandle.NAMESPACE,
        id = id,
        title = title,
        dateEpochDay = day,
        kind = when (kind) {
            EventKind.EVENT -> AgendaKind.EVENT
            EventKind.BLOCK -> AgendaKind.BLOCK
            EventKind.DDAY -> AgendaKind.DDAY
            EventKind.ANNIVERSARY -> AgendaKind.ANNIVERSARY
        },
        timeMinute = startMinute,
        endMinute = endMinute,
        subtitle = notes.ifBlank { kind.label },
    )
}

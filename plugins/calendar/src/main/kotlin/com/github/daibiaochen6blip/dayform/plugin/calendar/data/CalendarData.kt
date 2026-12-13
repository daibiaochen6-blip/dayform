package com.github.daibiaochen6blip.dayform.plugin.calendar.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** 日历条目类型。时间块与事件在视觉上要清楚区分，所以类型是一等公民。 */
enum class EventKind(val label: String) {
    EVENT("事件"),
    BLOCK("时间块"),
    ANNIVERSARY("纪念日"),
    DDAY("D-Day"),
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
    val createdAt: Long,
)

class CalendarDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = CalendarSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_calendar.db"
    override val schemaVersion: Int = 1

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
                kind TEXT NOT NULL DEFAULT 'EVENT',
                color_argb INTEGER,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_events_date ON events(date_epoch)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val NAMESPACE = "calendar"
    }
}

class CalendarRepository(private val handle: CalendarSqliteHandle) {

    private val _items = MutableStateFlow<List<CalEvent>>(emptyList())
    val items: StateFlow<List<CalEvent>> = _items.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _items.value = queryAll()
    }

    suspend fun save(event: CalEvent): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("title", event.title.ifBlank { "未命名" })
            put("notes", event.notes)
            put("date_epoch", event.dateEpoch)
            event.startMinute?.let { put("start_minute", it) } ?: putNull("start_minute")
            event.endMinute?.let { put("end_minute", it) } ?: putNull("end_minute")
            put("kind", event.kind.name)
            event.colorArgb?.let { put("color_argb", it) } ?: putNull("color_argb")
        }
        val id = if (event.id == 0L) {
            values.put("created_at", System.currentTimeMillis())
            db.insert("events", null, values)
        } else {
            db.update("events", values, "id = ?", arrayOf(event.id.toString()))
            event.id
        }
        _items.value = queryAll()
        id
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("events", "id = ?", arrayOf(id.toString()))
        _items.value = queryAll()
    }

    private fun queryAll(): List<CalEvent> {
        val list = mutableListOf<CalEvent>()
        handle.readableDatabase
            .query("events", null, null, null, null, null, "date_epoch ASC, start_minute ASC")
            .use { cursor -> while (cursor.moveToNext()) list += cursor.toEvent() }
        return list
    }

    private fun Cursor.toEvent(): CalEvent = CalEvent(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        notes = getString(getColumnIndexOrThrow("notes")),
        dateEpoch = getLong(getColumnIndexOrThrow("date_epoch")),
        startMinute = getColumnIndexOrThrow("start_minute").let { if (isNull(it)) null else getInt(it) },
        endMinute = getColumnIndexOrThrow("end_minute").let { if (isNull(it)) null else getInt(it) },
        kind = runCatching {
            EventKind.valueOf(getString(getColumnIndexOrThrow("kind")))
        }.getOrDefault(EventKind.EVENT),
        colorArgb = getColumnIndexOrThrow("color_argb").let { if (isNull(it)) null else getLong(it) },
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
    )
}

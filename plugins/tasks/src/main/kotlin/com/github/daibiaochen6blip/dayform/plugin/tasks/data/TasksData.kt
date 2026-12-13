package com.github.daibiaochen6blip.dayform.plugin.tasks.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaProvider
import com.github.daibiaochen6blip.dayform.core.api.agenda.TaskStat
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** 重复规则。空串表示不重复。 */
object Repeat {
    const val NONE = ""
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"

    val all = listOf(NONE to "不重复", DAILY to "每天", WEEKLY to "每周", MONTHLY to "每月")

    fun label(rule: String): String = all.firstOrNull { it.first == rule }?.second ?: "不重复"
}

/** 优先级：0 低 / 1 中 / 2 高。 */
object Priority {
    const val LOW = 0
    const val MEDIUM = 1
    const val HIGH = 2

    fun label(value: Int): String = when (value) {
        HIGH -> "高"
        LOW -> "低"
        else -> "中"
    }
}

data class TaskItem(
    val id: Long,
    val title: String,
    val notes: String,
    val done: Boolean,
    val dueDate: Long?,
    val dueMinute: Int?,
    val priority: Int,
    val category: String,
    val repeatRule: String,
    val remindAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val doneAt: Long?,
) {
    val hasTime: Boolean get() = dueMinute != null
}

class TasksDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = TasksSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_tasks.db"
    override val schemaVersion: Int = 1

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("任务插件数据库需要 Android Context")
        return TasksSqliteHandle(context, fileName, schemaVersion)
    }
}

/**
 * 任务插件私有库。内核只把它当 [DatabaseHandle]，不认识表结构。
 */
class TasksSqliteHandle(
    private val appContext: Context,
    private val fileName: String,
    schemaVersion: Int,
) : SQLiteOpenHelper(appContext, fileName, null, schemaVersion), DatabaseHandle {

    override val namespace: String = NAMESPACE
    override val filePath: String get() = appContext.getDatabasePath(fileName).absolutePath

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                done INTEGER NOT NULL DEFAULT 0,
                due_date INTEGER,
                due_minute INTEGER,
                priority INTEGER NOT NULL DEFAULT 1,
                category TEXT NOT NULL DEFAULT '默认',
                repeat_rule TEXT NOT NULL DEFAULT '',
                remind_at INTEGER,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                done_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_tasks_due ON tasks(due_date)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val NAMESPACE = "tasks"
    }
}

/**
 * 任务仓库。所有读写都在 IO 线程，结果同步到 [items]，UI 只需订阅它。
 */
class TasksRepository(private val handle: TasksSqliteHandle) {

    private val _items = MutableStateFlow<List<TaskItem>>(emptyList())
    val items: StateFlow<List<TaskItem>> = _items.asStateFlow()

    fun cached(): List<TaskItem> = _items.value

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _items.value = queryAll()
    }

    suspend fun save(item: TaskItem): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("title", item.title.ifBlank { "未命名任务" })
            put("notes", item.notes)
            put("done", if (item.done) 1 else 0)
            item.dueDate?.let { put("due_date", it) } ?: putNull("due_date")
            item.dueMinute?.let { put("due_minute", it) } ?: putNull("due_minute")
            put("priority", item.priority)
            put("category", item.category)
            put("repeat_rule", item.repeatRule)
            item.remindAt?.let { put("remind_at", it) } ?: putNull("remind_at")
            put("updated_at", System.currentTimeMillis())
            item.doneAt?.let { put("done_at", it) } ?: putNull("done_at")
        }
        val id = if (item.id == 0L) {
            values.put("created_at", System.currentTimeMillis())
            db.insert("tasks", null, values)
        } else {
            db.update("tasks", values, "id = ?", arrayOf(item.id.toString()))
            item.id
        }
        _items.value = queryAll()
        id
    }

    /**
     * 勾选/取消。重复任务完成后自动生成下一次的实例，
     * 已完成的历史保留，因此周报统计不会因为滚动重复任务而失真。
     */
    suspend fun setDone(id: Long, done: Boolean): Long? = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val current = queryAll().firstOrNull { it.id == id } ?: return@withContext null
        val values = ContentValues().apply {
            put("done", if (done) 1 else 0)
            put("done_at", if (done) System.currentTimeMillis() else null as Long?)
            put("updated_at", System.currentTimeMillis())
        }
        db.update("tasks", values, "id = ?", arrayOf(id.toString()))

        var nextId: Long? = null
        if (done && current.repeatRule != Repeat.NONE) {
            val nextDue = current.dueDate?.let { advance(it, current.repeatRule) }
            val nextItem = current.copy(
                id = 0,
                done = false,
                doneAt = null,
                dueDate = nextDue,
                remindAt = null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
            nextId = saveInternal(db, nextItem)
        }
        _items.value = queryAll()
        nextId
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("tasks", "id = ?", arrayOf(id.toString()))
        _items.value = queryAll()
    }

    private fun saveInternal(db: SQLiteDatabase, item: TaskItem): Long {
        val values = ContentValues().apply {
            put("title", item.title)
            put("notes", item.notes)
            put("done", 0)
            put("priority", item.priority)
            put("category", item.category)
            put("repeat_rule", item.repeatRule)
            item.dueDate?.let { put("due_date", it) }
            item.dueMinute?.let { put("due_minute", it) }
            put("created_at", item.createdAt)
            put("updated_at", item.updatedAt)
        }
        return db.insert("tasks", null, values)
    }

    private fun advance(epochDay: Long, rule: String): Long = when (rule) {
        Repeat.DAILY -> epochDay + 1
        Repeat.WEEKLY -> epochDay + 7
        Repeat.MONTHLY -> {
            val (y, m, d) = DayMath.civil(epochDay)
            val nextMonth = if (m == 12) 1 else m + 1
            val nextYear = if (m == 12) y + 1 else y
            val day = d.coerceAtMost(DayMath.daysInMonth(nextYear, nextMonth))
            DayMath.epochDay(nextYear, nextMonth, day)
        }
        else -> epochDay
    }

    private fun queryAll(): List<TaskItem> {
        val list = mutableListOf<TaskItem>()
        handle.readableDatabase
            .query("tasks", null, null, null, null, null, "done ASC, due_date ASC, priority DESC, id DESC")
            .use { cursor -> while (cursor.moveToNext()) list += cursor.toItem() }
        return list
    }

    private fun Cursor.toItem(): TaskItem = TaskItem(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        notes = getString(getColumnIndexOrThrow("notes")),
        done = getInt(getColumnIndexOrThrow("done")) == 1,
        dueDate = getColumnIndexOrThrow("due_date").let { if (isNull(it)) null else getLong(it) },
        dueMinute = getColumnIndexOrThrow("due_minute").let { if (isNull(it)) null else getInt(it) },
        priority = getInt(getColumnIndexOrThrow("priority")),
        category = getString(getColumnIndexOrThrow("category")),
        repeatRule = getString(getColumnIndexOrThrow("repeat_rule")),
        remindAt = getColumnIndexOrThrow("remind_at").let { if (isNull(it)) null else getLong(it) },
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
        doneAt = getColumnIndexOrThrow("done_at").let { if (isNull(it)) null else getLong(it) },
    )
}

/** 把任务投影给内核的跨插件视图，供日历与成长读取。 */
class TasksAgendaProvider(private val repository: TasksRepository) : AgendaProvider {

    override fun entriesFor(dateEpochDay: Long): List<AgendaEntry> =
        repository.cached()
            .filter { it.dueDate == dateEpochDay }
            .map { task ->
                AgendaEntry(
                    id = "task:${task.id}",
                    title = task.title,
                    dateEpochDay = dateEpochDay,
                    done = task.done,
                    priority = task.priority,
                    source = "任务",
                    meta = task.dueMinute?.let { DayMath.minuteLabel(it) } ?: task.category,
                )
            }

    override fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat {
        val inRange = repository.cached().filter { task ->
            val due = task.dueDate ?: return@filter false
            due in fromEpochDay..toEpochDay
        }
        return TaskStat(total = inRange.size, done = inRange.count { it.done })
    }
}

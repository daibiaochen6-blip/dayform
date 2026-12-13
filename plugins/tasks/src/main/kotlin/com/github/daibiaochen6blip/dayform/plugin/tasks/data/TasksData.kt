package com.github.daibiaochen6blip.dayform.plugin.tasks.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaKind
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

/** 优先级：0 低 / 1 中 / 2 高。 */
object Priority {
    const val LOW = 0
    const val MEDIUM = 1
    const val HIGH = 2

    val all = listOf(LOW to "低", MEDIUM to "中", HIGH to "高")

    fun label(value: Int): String = all.firstOrNull { it.first == value }?.second ?: "中"
}

/**
 * 重复规则。存成字符串，语义是"下一次什么时候"。
 *
 * 支持按周几、按 N 天、按年月，不再只有"每天/每周/每月"三档。
 */
sealed interface Recurrence {

    data object None : Recurrence

    /** 每 n 天 */
    data class Every(val days: Int) : Recurrence

    /** 每周的某几天（1 = 周一 … 7 = 周日） */
    data class Weekly(val weekdays: Set<Int>) : Recurrence

    data object Monthly : Recurrence

    data object Yearly : Recurrence

    /** 工作日（周一至周五） */
    data object Weekdays : Recurrence

    companion object {
        const val NONE = ""
        const val MONTHLY = "MONTHLY"
        const val YEARLY = "YEARLY"
        const val WEEKDAYS = "WEEKDAYS"

        fun encode(rule: Recurrence): String = when (rule) {
            None -> NONE
            is Every -> "EVERY:${rule.days.coerceAtLeast(1)}"
            is Weekly -> "WEEKLY:" + rule.weekdays.sorted().joinToString(",")
            Monthly -> MONTHLY
            Yearly -> YEARLY
            Weekdays -> WEEKDAYS
        }

        fun parse(raw: String): Recurrence = when {
            raw.isBlank() -> None
            raw == "DAILY" -> Every(1)
            raw == "WEEKLY" -> Weekly(emptySet())
            raw == MONTHLY -> Monthly
            raw == YEARLY -> Yearly
            raw == WEEKDAYS -> Weekdays
            raw.startsWith("EVERY:") -> Every(raw.substringAfter(':').toIntOrNull() ?: 1)
            raw.startsWith("WEEKLY:") -> Weekly(
                raw.substringAfter(':')
                    .split(',')
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..7 }
                    .toSet(),
            )
            else -> None
        }

        /** 下一次的日期；不重复返回 null */
        fun next(fromEpochDay: Long, raw: String): Long? {
            val rule = parse(raw)
            return when (rule) {
                None -> null
                is Every -> fromEpochDay + rule.days.coerceAtLeast(1)
                is Weekly -> {
                    if (rule.weekdays.isEmpty()) {
                        fromEpochDay + 7
                    } else {
                        var step = 1
                        while (step <= 7) {
                            val candidate = fromEpochDay + step
                            if (DayMath.dayOfWeek(candidate) in rule.weekdays) return candidate
                            step++
                        }
                        fromEpochDay + 7
                    }
                }
                Monthly -> addMonths(fromEpochDay, 1)
                Yearly -> addMonths(fromEpochDay, 12)
                Weekdays -> {
                    var step = 1
                    while (DayMath.dayOfWeek(fromEpochDay + step) > 5) step++
                    fromEpochDay + step
                }
            }
        }

        /** 给用户看的一句话 */
        fun label(raw: String): String = when (val rule = parse(raw)) {
            None -> "不重复"
            is Every -> if (rule.days == 1) "每天" else "每 ${rule.days} 天"
            is Weekly -> when {
                rule.weekdays.isEmpty() -> "每周"
                rule.weekdays.size == 5 && rule.weekdays == setOf(1, 2, 3, 4, 5) -> "每个工作日"
                else -> "每周 " + rule.weekdays.sorted().joinToString("、") { weekdayShort(it) }
            }
            Monthly -> "每月"
            Yearly -> "每年"
            Weekdays -> "每个工作日"
        }

        fun weekdayShort(value: Int): String =
            listOf("一", "二", "三", "四", "五", "六", "日").getOrElse(value - 1) { "" }

        private fun addMonths(epochDay: Long, months: Int): Long {
            val (y, m, d) = DayMath.civil(epochDay)
            var year = y
            var month = m + months
            while (month > 12) {
                month -= 12
                year++
            }
            val day = d.coerceAtMost(DayMath.daysInMonth(year, month))
            return DayMath.epochDay(year, month, day)
        }
    }
}

/** 提醒提前量。null 表示不提醒。 */
object ReminderOffset {
    val options = listOf(
        0 to "准时",
        5 to "提前 5 分钟",
        10 to "提前 10 分钟",
        30 to "提前 30 分钟",
        60 to "提前 1 小时",
        180 to "提前 3 小时",
        1440 to "提前 1 天",
    )

    fun label(minutes: Int?): String =
        if (minutes == null) "不提醒" else options.firstOrNull { it.first == minutes }?.second ?: "提前 $minutes 分钟"
}

data class TaskCategory(
    val id: Long,
    val name: String,
    val colorArgb: Long?,
)

data class TaskItem(
    val id: Long,
    val title: String,
    val notes: String,
    val done: Boolean,
    val dueDate: Long?,
    val dueMinute: Int?,
    val priority: Int,
    val categoryId: Long?,
    val repeatRule: String,
    /** 提前多少分钟提醒；null = 不提醒 */
    val remindOffset: Int?,
    /** 计算出来的提醒触发时间（毫秒） */
    val remindAt: Long?,
    /** 重复任务的首个实例 id；自己就是首个时为自己 */
    val occurrenceRoot: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val doneAt: Long?,
) {
    val hasTime: Boolean get() = dueMinute != null
    val recurring: Boolean get() = repeatRule.isNotBlank()
}

class TasksDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = TasksSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_tasks.db"
    override val schemaVersion: Int = 2

    /** 插件需要 Context 才能排闹钟；内核不暴露平台上下文，这里在打开库时留一份 */
    var appContext: Context? = null
        private set

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("任务插件数据库需要 Android Context")
        appContext = context.applicationContext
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
            CREATE TABLE categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                color_argb INTEGER,
                sort INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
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
                category_id INTEGER,
                repeat_rule TEXT NOT NULL DEFAULT '',
                remind_offset INTEGER,
                remind_at INTEGER,
                occurrence_root INTEGER,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                done_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_tasks_due ON tasks(due_date)")
        db.execSQL("CREATE INDEX idx_tasks_root ON tasks(occurrence_root)")
        seedCategories(db)
    }

    /**
     * 旧库升级：分类从自由文本搬进分类表，提醒从写死 10 分钟改成可选的提前量。
     * 重复历史（occurrence_root）补齐成自身。
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    color_argb INTEGER,
                    sort INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL("ALTER TABLE tasks ADD COLUMN category_id INTEGER")
            db.execSQL("ALTER TABLE tasks ADD COLUMN remind_offset INTEGER")
            db.execSQL("ALTER TABLE tasks ADD COLUMN occurrence_root INTEGER")
            seedCategories(db)
            // 旧的 category 文本 -> 分类表
            val legacy = mutableSetOf<String>()
            db.rawQuery("SELECT DISTINCT category FROM tasks WHERE category IS NOT NULL", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0)?.trim().orEmpty()
                    if (name.isNotEmpty()) legacy += name
                }
            }
            legacy.forEach { name ->
                db.execSQL("INSERT OR IGNORE INTO categories(name, sort) VALUES(?, 100)", arrayOf(name))
            }
            db.execSQL(
                """
                UPDATE tasks SET category_id = (
                    SELECT id FROM categories WHERE categories.name = tasks.category
                ) WHERE category IS NOT NULL AND category != ''
                """.trimIndent(),
            )
            db.execSQL("UPDATE tasks SET occurrence_root = id WHERE occurrence_root IS NULL")
        }
    }

    private fun seedCategories(db: SQLiteDatabase) {
        val defaults = listOf("工作", "学习", "生活", "健康")
        defaults.forEachIndexed { index, name ->
            // 绑定参数混了 String 与 Int，数组元素类型显式写成 Any，
            // 否则 arrayOf 会把 T 推成 Comparable & Serializable 的交集类型
            db.execSQL(
                "INSERT OR IGNORE INTO categories(name, sort) VALUES(?, ?)",
                arrayOf<Any>(name, index),
            )
        }
    }

    companion object {
        const val NAMESPACE = "tasks"
    }
}

/**
 * 任务仓库。所有读写都在 IO 线程，结果同步到 [items] / [categories]，UI 只订阅它们。
 */
class TasksRepository(
    private val handle: TasksSqliteHandle,
    private val onChanged: () -> Unit,
) {

    private val _items = MutableStateFlow<List<TaskItem>>(emptyList())
    val items: StateFlow<List<TaskItem>> = _items.asStateFlow()

    private val _categories = MutableStateFlow<List<TaskCategory>>(emptyList())
    val categories: StateFlow<List<TaskCategory>> = _categories.asStateFlow()

    fun cached(): List<TaskItem> = _items.value

    fun cachedCategories(): List<TaskCategory> = _categories.value

    fun categoryName(id: Long?): String? = if (id == null) null else _categories.value.firstOrNull { it.id == id }?.name

    suspend fun refresh() = withContext(Dispatchers.IO) {
        reload()
    }

    suspend fun save(item: TaskItem): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val id = if (item.id == 0L) {
            val values = baseValues(item).apply {
                put("created_at", item.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis())
                put("occurrence_root", 0L)
            }
            val newId = db.insert("tasks", null, values)
            // 首个实例的 occurrence_root 指向自己
            db.update("tasks", ContentValues().apply { put("occurrence_root", newId) }, "id = ?", arrayOf(newId.toString()))
            newId
        } else {
            db.update("tasks", baseValues(item), "id = ?", arrayOf(item.id.toString()))
            item.id
        }
        reload()
        id
    }

    /**
     * 勾选 / 取消。
     *
     * 重复任务完成时**不改动已有那一条**：把这一次标记完成（保留 done_at），
     * 另外插入下一次的实例。因此"上周三那件事做完了吗"永远查得到。
     */
    suspend fun setDone(id: Long, done: Boolean): Long? = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val current = cached().firstOrNull { it.id == id } ?: return@withContext null
        val now = System.currentTimeMillis()
        db.update(
            "tasks",
            ContentValues().apply {
                put("done", if (done) 1 else 0)
                put("done_at", if (done) now else null as Long?)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id.toString()),
        )

        var created: Long? = null
        if (done && current.recurring) {
            val nextDue = current.dueDate?.let { Recurrence.next(it, current.repeatRule) }
            if (nextDue != null) {
                created = db.insert(
                    "tasks",
                    null,
                    baseValues(
                        current.copy(
                            id = 0,
                            done = false,
                            doneAt = null,
                            dueDate = nextDue,
                            remindAt = null,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    ).apply {
                        put("created_at", now)
                        put("occurrence_root", current.occurrenceRoot)
                    },
                )
            }
        }
        reload()
        created
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("tasks", "id = ?", arrayOf(id.toString()))
        reload()
    }

    /** 同一次重复任务的全部实例，按日期正序，用来回看历史 */
    fun history(rootId: Long): List<TaskItem> =
        cached().filter { it.occurrenceRoot == rootId }.sortedBy { it.dueDate ?: Long.MAX_VALUE }

    /* ---------------- 分类 ---------------- */

    suspend fun saveCategory(category: TaskCategory): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("name", category.name.trim())
            category.colorArgb?.let { put("color_argb", it) } ?: putNull("color_argb")
        }
        val id = if (category.id == 0L) {
            db.insert("categories", null, values)
        } else {
            db.update("categories", values, "id = ?", arrayOf(category.id.toString()))
            category.id
        }
        reload()
        id
    }

    /** 删掉分类不会删任务，任务变成"未分类" */
    suspend fun deleteCategory(id: Long) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        db.update("tasks", ContentValues().apply { putNull("category_id") }, "category_id = ?", arrayOf(id.toString()))
        db.delete("categories", "id = ?", arrayOf(id.toString()))
        reload()
    }

    /* ---------------- 内部 ---------------- */

    private fun baseValues(item: TaskItem): ContentValues = ContentValues().apply {
        put("title", item.title.trim().ifBlank { "未命名任务" })
        put("notes", item.notes)
        put("done", if (item.done) 1 else 0)
        item.dueDate?.let { put("due_date", it) } ?: putNull("due_date")
        item.dueMinute?.let { put("due_minute", it) } ?: putNull("due_minute")
        put("priority", item.priority)
        item.categoryId?.let { put("category_id", it) } ?: putNull("category_id")
        put("repeat_rule", item.repeatRule)
        item.remindOffset?.let { put("remind_offset", it) } ?: putNull("remind_offset")
        item.remindAt?.let { put("remind_at", it) } ?: putNull("remind_at")
        if (item.occurrenceRoot > 0) put("occurrence_root", item.occurrenceRoot)
        put("updated_at", System.currentTimeMillis())
        item.doneAt?.let { put("done_at", it) } ?: putNull("done_at")
    }

    private fun reload() {
        _categories.value = queryCategories()
        _items.value = queryTasks()
        onChanged()
    }

    private fun queryCategories(): List<TaskCategory> {
        val list = mutableListOf<TaskCategory>()
        handle.readableDatabase
            .query("categories", null, null, null, null, null, "sort ASC, id ASC")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    list += TaskCategory(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        colorArgb = cursor.getColumnIndexOrThrow("color_argb").let {
                            if (cursor.isNull(it)) null else cursor.getLong(it)
                        },
                    )
                }
            }
        return list
    }

    private fun queryTasks(): List<TaskItem> {
        val list = mutableListOf<TaskItem>()
        handle.readableDatabase
            .query("tasks", null, null, null, null, null, "done ASC, due_date ASC, priority DESC, id DESC")
            .use { cursor -> while (cursor.moveToNext()) list += cursor.toItem() }
        return list
    }

    private fun Cursor.longOrNull(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private fun Cursor.intOrNull(column: String): Int? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getInt(it) }

    private fun Cursor.toItem(): TaskItem {
        val id = getLong(getColumnIndexOrThrow("id"))
        return TaskItem(
            id = id,
            title = getString(getColumnIndexOrThrow("title")),
            notes = getString(getColumnIndexOrThrow("notes")),
            done = getInt(getColumnIndexOrThrow("done")) == 1,
            dueDate = longOrNull("due_date"),
            dueMinute = intOrNull("due_minute"),
            priority = getInt(getColumnIndexOrThrow("priority")),
            categoryId = longOrNull("category_id"),
            repeatRule = getString(getColumnIndexOrThrow("repeat_rule")),
            remindOffset = intOrNull("remind_offset"),
            remindAt = longOrNull("remind_at"),
            occurrenceRoot = longOrNull("occurrence_root") ?: id,
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
            doneAt = longOrNull("done_at"),
        )
    }
}

/**
 * 把任务投影给内核的跨插件视图。
 *
 * 日历、成长、记录都只读这里，所以"某天有什么""完成率多少""关联的是哪个任务"
 * 全应用只有一份答案。标题也在这里实时给出，存引用的一方不用怕改名。
 */
class TasksAgendaProvider(private val repository: TasksRepository) : AgendaProvider {

    override val source: String = TasksSqliteHandle.NAMESPACE

    override fun entriesFor(dateEpochDay: Long): List<AgendaEntry> =
        repository.cached()
            .filter { it.dueDate == dateEpochDay }
            .map { it.toEntry() }

    override fun entriesBetween(fromEpochDay: Long, toEpochDay: Long): List<AgendaEntry> =
        repository.cached()
            .filter { it.dueDate?.let { due -> due in fromEpochDay..toEpochDay } == true }
            .map { it.toEntry() }

    override fun all(): List<AgendaEntry> = repository.cached().map { it.toEntry() }

    override fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat {
        val inRange = repository.cached().filter { task ->
            val due = task.dueDate ?: return@filter false
            due in fromEpochDay..toEpochDay
        }
        return TaskStat(total = inRange.size, done = inRange.count { it.done })
    }

    private fun TaskItem.toEntry(): AgendaEntry = AgendaEntry(
        source = TasksSqliteHandle.NAMESPACE,
        id = id,
        title = title,
        dateEpochDay = dueDate ?: DayMath.today(),
        kind = AgendaKind.TASK,
        done = done,
        priority = priority,
        timeMinute = dueMinute,
        subtitle = listOfNotNull(repository.categoryName(categoryId), Priority.label(priority))
            .joinToString(" · "),
    )
}

package com.github.daibiaochen6blip.dayform.plugin.todo.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class TodoItem(
    val id: Long,
    val title: String,
    val done: Boolean,
    val createdAt: Long,
)

/** 待办插件自己的数据库描述。namespace 必须等于 pluginId。 */
class TodoDatabaseProvider : PluginDatabaseProvider {

    override val namespace: String = TodoSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_todo.db"
    override val schemaVersion: Int = 1

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("待办插件数据库需要 Android Context")
        return TodoSqliteHandle(context, fileName, schemaVersion)
    }
}

/**
 * 待办插件私有库。内核只把这个对象当 DatabaseHandle 使用，不认识任何表结构。
 */
class TodoSqliteHandle(
    private val appContext: Context,
    private val fileName: String,
    schemaVersion: Int,
) : SQLiteOpenHelper(appContext, fileName, null, schemaVersion), DatabaseHandle {

    override val namespace: String = NAMESPACE

    override val filePath: String
        get() = appContext.getDatabasePath(fileName).absolutePath

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE todos (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                done INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun close() {
        super.close()
    }

    fun queryAll(): List<TodoItem> {
        val items = mutableListOf<TodoItem>()
        readableDatabase
            .query("todos", null, null, null, null, null, "done ASC, created_at DESC")
            .use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow("id")
                val titleIndex = cursor.getColumnIndexOrThrow("title")
                val doneIndex = cursor.getColumnIndexOrThrow("done")
                val createdIndex = cursor.getColumnIndexOrThrow("created_at")
                while (cursor.moveToNext()) {
                    items += TodoItem(
                        id = cursor.getLong(idIndex),
                        title = cursor.getString(titleIndex) ?: "",
                        done = cursor.getInt(doneIndex) == 1,
                        createdAt = cursor.getLong(createdIndex),
                    )
                }
            }
        return items
    }

    fun insert(title: String): TodoItem {
        val createdAt = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("title", title)
            put("done", 0)
            put("created_at", createdAt)
        }
        val id = writableDatabase.insert("todos", null, values)
        return TodoItem(id = id, title = title, done = false, createdAt = createdAt)
    }

    fun updateDone(id: Long, done: Boolean) {
        val values = ContentValues().apply { put("done", if (done) 1 else 0) }
        writableDatabase.update("todos", values, "id = ?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("todos", "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val NAMESPACE = "todo"
    }
}

/**
 * 数据访问全部走 IO 线程，UI 只订阅 StateFlow。
 */
class TodoRepository(private val helper: TodoSqliteHandle) {

    private val _items = MutableStateFlow<List<TodoItem>>(emptyList())
    val items: StateFlow<List<TodoItem>> = _items.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _items.value = helper.queryAll()
    }

    suspend fun add(title: String): TodoItem? = withContext(Dispatchers.IO) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            null
        } else {
            val item = helper.insert(trimmed)
            _items.value = helper.queryAll()
            item
        }
    }

    suspend fun setDone(id: Long, done: Boolean): TodoItem? = withContext(Dispatchers.IO) {
        helper.updateDone(id, done)
        _items.value = helper.queryAll()
        _items.value.firstOrNull { it.id == id }
    }

    suspend fun remove(id: Long) = withContext(Dispatchers.IO) {
        helper.delete(id)
        _items.value = helper.queryAll()
    }
}

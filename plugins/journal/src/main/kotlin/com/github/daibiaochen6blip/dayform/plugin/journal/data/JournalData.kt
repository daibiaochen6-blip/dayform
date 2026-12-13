package com.github.daibiaochen6blip.dayform.plugin.journal.data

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

data class Note(
    val id: Long,
    val title: String,
    val body: String,
    val tags: List<String>,
    val favorite: Boolean,
    val dateEpoch: Long?,
    val taskTitle: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

enum class NoteSort(val label: String) {
    UPDATED("按更新时间"),
    CREATED("按创建时间"),
}

class JournalDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = JournalSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_journal.db"
    override val schemaVersion: Int = 1

    override fun open(androidContext: Any): DatabaseHandle {
        val context = androidContext as? Context
            ?: error("记录插件数据库需要 Android Context")
        return JournalSqliteHandle(context, fileName, schemaVersion)
    }
}

class JournalSqliteHandle(
    private val appContext: Context,
    private val fileName: String,
    schemaVersion: Int,
) : SQLiteOpenHelper(appContext, fileName, null, schemaVersion), DatabaseHandle {

    override val namespace: String = NAMESPACE
    override val filePath: String get() = appContext.getDatabasePath(fileName).absolutePath

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                favorite INTEGER NOT NULL DEFAULT 0,
                date_epoch INTEGER,
                task_title TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_notes_updated ON notes(updated_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

class JournalRepository(private val handle: JournalSqliteHandle) {

    private val _items = MutableStateFlow<List<Note>>(emptyList())
    val items: StateFlow<List<Note>> = _items.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _items.value = queryAll()
    }

    suspend fun save(note: Note): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val values = ContentValues().apply {
            put("title", note.title.ifBlank { "无标题" })
            put("body", note.body)
            put("tags", note.tags.joinToString(" "))
            put("favorite", if (note.favorite) 1 else 0)
            note.dateEpoch?.let { put("date_epoch", it) } ?: putNull("date_epoch")
            note.taskTitle?.let { put("task_title", it) } ?: putNull("task_title")
            put("updated_at", System.currentTimeMillis())
        }
        val id = if (note.id == 0L) {
            values.put("created_at", System.currentTimeMillis())
            db.insert("notes", null, values)
        } else {
            db.update("notes", values, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
        _items.value = queryAll()
        id
    }

    suspend fun toggleFavorite(id: Long, favorite: Boolean) = withContext(Dispatchers.IO) {
        handle.writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("favorite", if (favorite) 1 else 0)
                put("updated_at", System.currentTimeMillis())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
        _items.value = queryAll()
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        handle.writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
        _items.value = queryAll()
    }

    private fun queryAll(): List<Note> {
        val list = mutableListOf<Note>()
        handle.readableDatabase
            .query("notes", null, null, null, null, null, "updated_at DESC")
            .use { cursor -> while (cursor.moveToNext()) list += cursor.toNote() }
        return list
    }

    private fun Cursor.toNote(): Note = Note(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        body = getString(getColumnIndexOrThrow("body")),
        tags = getString(getColumnIndexOrThrow("tags"))
            .split(" ", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        favorite = getInt(getColumnIndexOrThrow("favorite")) == 1,
        dateEpoch = getColumnIndexOrThrow("date_epoch").let { if (isNull(it)) null else getLong(it) },
        taskTitle = getColumnIndexOrThrow("task_title").let { if (isNull(it)) null else getString(it) },
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
    )

    companion object {
        const val NAMESPACE = "journal"
    }
}

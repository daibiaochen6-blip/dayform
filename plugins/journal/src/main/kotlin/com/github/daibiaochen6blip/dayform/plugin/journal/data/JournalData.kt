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

/**
 * 一条记录。
 *
 * [taskKey] 是任务引用的 `来源:主键`（例如 `tasks:12`），不是标题。
 * 标题在渲染时按这个引用实时解析：任务改名这里跟着变，任务删掉这里知道它没了。
 */
data class Note(
    val id: Long,
    val title: String,
    val body: String,
    val tags: List<String>,
    val favorite: Boolean,
    val dateEpoch: Long?,
    val taskKey: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

enum class NoteSort(val label: String) {
    UPDATED("最近修改"),
    CREATED("最近创建"),
}

class JournalDatabaseProvider : PluginDatabaseProvider {
    override val namespace: String = JournalSqliteHandle.NAMESPACE
    override val fileName: String = "dayform_journal.db"
    override val schemaVersion: Int = 2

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
                favorite INTEGER NOT NULL DEFAULT 0,
                date_epoch INTEGER,
                task_source TEXT,
                task_id INTEGER,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE tags (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE note_tags (
                note_id INTEGER NOT NULL,
                tag_id INTEGER NOT NULL,
                PRIMARY KEY(note_id, tag_id)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_notes_updated ON notes(updated_at)")
        db.execSQL("CREATE INDEX idx_note_tags_tag ON note_tags(tag_id)")
    }

    /**
     * 旧库里标签是"空格分隔的一个字符串"，任务关联是手打的标题。
     * 标签搬进 tags / note_tags；标题当外键的那部分没法可靠还原成 id，直接清空，
     * 让用户重新用选择器关联一次，比留着一个改名就错、删任务还在的字符串要好。
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS tags (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS note_tags (
                    note_id INTEGER NOT NULL,
                    tag_id INTEGER NOT NULL,
                    PRIMARY KEY(note_id, tag_id)
                )
                """.trimIndent(),
            )
            db.execSQL("ALTER TABLE notes ADD COLUMN task_source TEXT")
            db.execSQL("ALTER TABLE notes ADD COLUMN task_id INTEGER")

            val legacy = mutableListOf<Pair<Long, List<String>>>()
            runCatching {
                db.rawQuery("SELECT id, tags FROM notes", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val raw = cursor.getString(1).orEmpty()
                        val names = raw.split(' ', ',', '，')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        if (names.isNotEmpty()) legacy += id to names
                    }
                }
            }
            legacy.forEach { (noteId, names) ->
                names.forEach { name ->
                    db.execSQL("INSERT OR IGNORE INTO tags(name) VALUES(?)", arrayOf(name))
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO note_tags(note_id, tag_id)
                        SELECT ?, id FROM tags WHERE name = ?
                        """.trimIndent(),
                        arrayOf<Any>(noteId, name),
                    )
                }
            }
        }
    }

    companion object {
        const val NAMESPACE = "journal"
    }
}

class JournalRepository(private val handle: JournalSqliteHandle) {

    private val _items = MutableStateFlow<List<Note>>(emptyList())
    val items: StateFlow<List<Note>> = _items.asStateFlow()

    private val _tags = MutableStateFlow<List<String>>(emptyList())
    val tags: StateFlow<List<String>> = _tags.asStateFlow()

    fun cached(): List<Note> = _items.value

    fun knownTags(): List<String> = _tags.value

    suspend fun refresh() = withContext(Dispatchers.IO) { reload() }

    suspend fun save(note: Note): Long = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("title", note.title.trim().ifBlank { "无标题" })
            put("body", note.body)
            put("favorite", if (note.favorite) 1 else 0)
            note.dateEpoch?.let { put("date_epoch", it) } ?: putNull("date_epoch")
            note.taskKey?.let { key ->
                put("task_source", key.substringBeforeLast(':'))
                put("task_id", key.substringAfterLast(':').toLongOrNull())
            } ?: run {
                putNull("task_source")
                putNull("task_id")
            }
            put("updated_at", now)
        }
        val id = if (note.id == 0L) {
            values.put("created_at", now)
            db.insert("notes", null, values)
        } else {
            db.update("notes", values, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
        writeTags(id, note.tags)
        reload()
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
        reload()
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        db.delete("note_tags", "note_id = ?", arrayOf(id.toString()))
        db.delete("notes", "id = ?", arrayOf(id.toString()))
        reload()
    }

    /** 改标签名；同名会合并到已有的那个 */
    suspend fun renameTag(from: String, to: String) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        val target = to.trim()
        if (target.isEmpty() || target == from) return@withContext
        db.execSQL("INSERT OR IGNORE INTO tags(name) VALUES(?)", arrayOf(target))
        db.execSQL(
            """
            INSERT OR IGNORE INTO note_tags(note_id, tag_id)
            SELECT nt.note_id, (SELECT id FROM tags WHERE name = ?)
            FROM note_tags nt JOIN tags t ON t.id = nt.tag_id
            WHERE t.name = ?
            """.trimIndent(),
            arrayOf(target, from),
        )
        db.execSQL(
            "DELETE FROM note_tags WHERE tag_id = (SELECT id FROM tags WHERE name = ?)",
            arrayOf(from),
        )
        db.execSQL("DELETE FROM tags WHERE name = ?", arrayOf(from))
        reload()
    }

    /** 删标签只是取消这类标记，不删记录 */
    suspend fun deleteTag(name: String) = withContext(Dispatchers.IO) {
        val db = handle.writableDatabase
        db.execSQL(
            "DELETE FROM note_tags WHERE tag_id = (SELECT id FROM tags WHERE name = ?)",
            arrayOf(name),
        )
        db.execSQL("DELETE FROM tags WHERE name = ?", arrayOf(name))
        reload()
    }

    private fun writeTags(noteId: Long, tags: List<String>) {
        val db = handle.writableDatabase
        db.delete("note_tags", "note_id = ?", arrayOf(noteId.toString()))
        tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { name ->
                db.execSQL("INSERT OR IGNORE INTO tags(name) VALUES(?)", arrayOf(name))
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO note_tags(note_id, tag_id)
                    SELECT ?, id FROM tags WHERE name = ?
                    """.trimIndent(),
                    arrayOf<Any>(noteId, name),
                )
            }
    }

    private fun reload() {
        val db = handle.readableDatabase

        val tagsById = mutableMapOf<Long, String>()
        db.query("tags", null, null, null, null, null, "name ASC").use { cursor ->
            while (cursor.moveToNext()) {
                tagsById[cursor.getLong(cursor.getColumnIndexOrThrow("id"))] =
                    cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
        }
        _tags.value = tagsById.values.sorted()

        val tagsByNote = mutableMapOf<Long, MutableList<String>>()
        db.query("note_tags", null, null, null, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                val noteId = cursor.getLong(cursor.getColumnIndexOrThrow("note_id"))
                val tagId = cursor.getLong(cursor.getColumnIndexOrThrow("tag_id"))
                val name = tagsById[tagId] ?: continue
                tagsByNote.getOrPut(noteId) { mutableListOf() }.add(name)
            }
        }

        val list = mutableListOf<Note>()
        db.query("notes", null, null, null, null, null, "updated_at DESC").use { cursor ->
            while (cursor.moveToNext()) list += cursor.toNote(tagsByNote)
        }
        _items.value = list
    }

    private fun Cursor.longOrNull(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private fun Cursor.toNote(tagsByNote: Map<Long, List<String>>): Note {
        val id = getLong(getColumnIndexOrThrow("id"))
        val taskId = longOrNull("task_id")
        val taskSource = getColumnIndexOrThrow("task_source").let {
            if (isNull(it)) null else getString(it)
        }
        return Note(
            id = id,
            title = getString(getColumnIndexOrThrow("title")),
            body = getString(getColumnIndexOrThrow("body")),
            tags = tagsByNote[id].orEmpty().sorted(),
            favorite = getInt(getColumnIndexOrThrow("favorite")) == 1,
            dateEpoch = longOrNull("date_epoch"),
            taskKey = if (taskSource != null && taskId != null) "$taskSource:$taskId" else null,
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
        )
    }
}

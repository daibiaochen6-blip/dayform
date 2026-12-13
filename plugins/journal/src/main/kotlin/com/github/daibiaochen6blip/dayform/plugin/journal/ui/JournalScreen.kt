package com.github.daibiaochen6blip.dayform.plugin.journal.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfChipRow
import com.github.daibiaochen6blip.dayform.core.ui.DfConfirmDialog
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfFormPage
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfMultiChipRow
import com.github.daibiaochen6blip.dayform.core.ui.DfNote
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.DfTextField
import com.github.daibiaochen6blip.dayform.core.ui.TabNav
import com.github.daibiaochen6blip.dayform.core.ui.dfSection
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalRepository
import com.github.daibiaochen6blip.dayform.plugin.journal.data.Note
import com.github.daibiaochen6blip.dayform.plugin.journal.data.NoteSort
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.theme.MochiTheme

private const val ROUTE_EDIT = "journal/edit/"

private fun editRoute(id: Long = 0L): String = "$ROUTE_EDIT$id"

@Composable
fun JournalScreen(nav: TabNav, repository: JournalRepository, agenda: AgendaService) {
    when {
        nav.route.startsWith(ROUTE_EDIT) -> NoteEditorPage(
            nav = nav,
            repository = repository,
            agenda = agenda,
            noteId = nav.route.removePrefix(ROUTE_EDIT).toLongOrNull() ?: 0L,
        )

        nav.route == "journal/tags" -> TagPage(nav = nav, repository = repository)

        else -> NoteListPage(nav = nav, repository = repository, agenda = agenda)
    }
}

/* ------------------------------------------------------------------ 列表 */

@Composable
private fun NoteListPage(nav: TabNav, repository: JournalRepository, agenda: AgendaService) {
    val notes by repository.items.collectAsState()
    val tags by repository.tags.collectAsState()
    val revision by agenda.revision.collectAsState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(NoteSort.UPDATED) }
    var tagFilter by remember { mutableStateOf<String?>(null) }
    var favoriteOnly by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Note?>(null) }

    val visible = remember(notes, query, sort, tagFilter, favoriteOnly) {
        notes
            .filter { note ->
                val byTag = tagFilter == null || tagFilter in note.tags
                val byFavorite = !favoriteOnly || note.favorite
                val byQuery = query.isBlank() ||
                    note.title.contains(query.trim(), ignoreCase = true) ||
                    note.body.contains(query.trim(), ignoreCase = true)
                byTag && byFavorite && byQuery
            }
            .let { list ->
                when (sort) {
                    NoteSort.UPDATED -> list.sortedByDescending { it.updatedAt }
                    NoteSort.CREATED -> list.sortedByDescending { it.createdAt }
                }
            }
    }

    DfPage(
        title = "记录",
        actions = {
            DfIconButton(
                key = if (searchOpen) IconKeys.DISMISS else IconKeys.SEARCH,
                contentDescription = if (searchOpen) "关闭搜索" else "搜索",
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
            )
            DfIconButton(
                key = IconKeys.TAG,
                contentDescription = "管理标签",
                onClick = { nav.push("journal/tags") },
            )
            DfIconButton(
                key = IconKeys.ADD,
                contentDescription = "新建记录",
                onClick = { nav.push(editRoute()) },
            )
        },
    ) {
        if (searchOpen) {
            item(key = "search") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    DfTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索标题和正文",
                    )
                }
            }
        }

        item(key = "sort") {
            DfSegmented(
                items = NoteSort.entries.map { it.label },
                selectedIndex = NoteSort.entries.indexOf(sort),
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { sort = NoteSort.entries[it] },
            )
            Spacer(Modifier.height(10.dp))
        }

        item(key = "filters") {
            DfChipRow(
                items = buildList {
                    add("全部")
                    add("收藏")
                    tags.forEach { add(it) }
                },
                selected = when {
                    favoriteOnly -> "收藏"
                    tagFilter != null -> tagFilter
                    else -> "全部"
                },
                onSelect = { name ->
                    when (name) {
                        "全部" -> {
                            favoriteOnly = false
                            tagFilter = null
                        }
                        "收藏" -> {
                            favoriteOnly = true
                            tagFilter = null
                        }
                        else -> {
                            favoriteOnly = false
                            tagFilter = name
                        }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                DfEmpty(
                    title = when {
                        query.isNotBlank() -> "没有匹配的记录"
                        favoriteOnly -> "还没有收藏"
                        tagFilter != null -> "「$tagFilter」下还没有记录"
                        else -> "还没有记录"
                    },
                    message = if (query.isNotBlank()) "换个词试试，或者清掉搜索条件。" else "写下第一条，之后可以打标签、关联任务。",
                    iconKey = IconKeys.JOURNAL,
                    action = {
                        DfTextButton(
                            text = if (query.isNotBlank()) "清空搜索" else "写一条",
                            onClick = {
                                if (query.isNotBlank()) query = "" else nav.push(editRoute())
                            },
                        )
                    },
                )
            }
        } else {
            val favorites = visible.filter { it.favorite }
            val others = visible.filterNot { it.favorite }

            if (favorites.isNotEmpty() && !favoriteOnly) {
                dfSection(key = "favorites", header = "收藏") {
                    favorites.forEach { note ->
                        row(key = "fav-${note.id}") {
                            NoteRow(
                                note = note,
                                taskTitle = note.taskKey?.let { key -> agenda.entry(key)?.title },
                                onClick = { nav.push(editRoute(note.id)) },
                                onFavorite = { scope.launch { repository.toggleFavorite(note.id, false) } },
                                onDelete = { deleting = note },
                            )
                        }
                    }
                }
            }

            val section = if (favoriteOnly) favorites else others
            if (section.isNotEmpty()) {
                dfSection(
                    key = "notes",
                    header = if (favoriteOnly) null else "全部记录 · ${visible.size} 条",
                ) {
                    section.forEach { note ->
                        row(key = "note-${note.id}") {
                            NoteRow(
                                note = note,
                                taskTitle = note.taskKey?.let { key -> agenda.entry(key)?.title },
                                onClick = { nav.push(editRoute(note.id)) },
                                onFavorite = { scope.launch { repository.toggleFavorite(note.id, !note.favorite) } },
                                onDelete = { deleting = note },
                            )
                        }
                    }
                }
            }
        }
    }

    deleting?.let { note ->
        DfConfirmDialog(
            visible = true,
            title = "删除这条记录？",
            message = "「${note.title}」会被永久删除，无法恢复。",
            confirmLabel = "永久删除",
            onConfirm = {
                scope.launch { repository.delete(note.id) }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun NoteRow(
    note: Note,
    taskTitle: String?,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val subtitle = buildString {
        if (note.body.isNotBlank()) append(note.body.replace('\n', ' ').take(48))
        note.dateEpoch?.let {
            if (isNotEmpty()) append(" · ")
            append(DayMath.dateLabel(it))
        }
        if (note.tags.isNotEmpty()) {
            if (isNotEmpty()) append(" · ")
            append(note.tags.joinToString(" "))
        }
        if (taskTitle != null) {
            if (isNotEmpty()) append(" · ")
            append("任务：$taskTitle")
        }
    }.ifBlank { null }

    DfRow(
        title = note.title,
        subtitle = subtitle,
        leadingKey = IconKeys.JOURNAL,
        leadingTint = scheme.onSurfaceVariant,
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DfIconButton(
                    key = if (note.favorite) IconKeys.STAR else IconKeys.HEART,
                    contentDescription = if (note.favorite) "取消收藏" else "收藏",
                    tint = if (note.favorite) scheme.tertiary else scheme.onSurfaceVariant,
                    filled = note.favorite,
                    onClick = onFavorite,
                )
                DfIconButton(
                    key = IconKeys.DELETE,
                    contentDescription = "删除",
                    tint = scheme.error,
                    onClick = onDelete,
                )
            }
        },
    )
}

/* ------------------------------------------------------------------ 编辑（整页） */

@Composable
private fun NoteEditorPage(
    nav: TabNav,
    repository: JournalRepository,
    agenda: AgendaService,
    noteId: Long,
) {
    val existing = remember(noteId) { repository.cached().firstOrNull { it.id == noteId } }
    val knownTags by repository.tags.collectAsState()
    val revision by agenda.revision.collectAsState()
    val scope = rememberCoroutineScope()

    var title by remember(noteId) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(noteId) { mutableStateOf(existing?.body.orEmpty()) }
    var selectedTags by remember(noteId) { mutableStateOf(existing?.tags.orEmpty().toSet()) }
    var newTag by remember { mutableStateOf("") }
    var favorite by remember(noteId) { mutableStateOf(existing?.favorite ?: false) }
    var dateEpoch by remember(noteId) { mutableStateOf(existing?.dateEpoch) }
    var showDatePicker by remember(noteId) { mutableStateOf(existing?.dateEpoch != null) }
    var taskKey by remember(noteId) { mutableStateOf(existing?.taskKey) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 关联的任务实时解析：任务改名这里跟着变，任务删掉这里立刻知道
    val linkedTask = remember(taskKey, revision) { taskKey?.let { agenda.entry(it) } }
    val tasks = remember(revision) { agenda.tasks() }

    DfFormPage(
        title = if (noteId == 0L) "新建记录" else "编辑记录",
        onBack = { nav.pop() },
        saveEnabled = title.isNotBlank() || body.isNotBlank(),
        onSave = {
            scope.launch {
                repository.save(
                    Note(
                        id = existing?.id ?: 0,
                        title = title.trim(),
                        body = body,
                        tags = selectedTags.toList(),
                        favorite = favorite,
                        dateEpoch = dateEpoch,
                        taskKey = taskKey,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                nav.pop()
            }
        },
    ) {
        dfSection(key = "content") {
            row(key = "title") {
                MochiListTextFieldRow(
                    value = title,
                    onValueChange = { title = it },
                    label = "标题",
                    placeholder = "一句话概括",
                )
            }
            row(key = "body") {
                MochiListTextFieldRow(
                    value = body,
                    onValueChange = { body = it },
                    label = "正文",
                    placeholder = "详细写下来",
                    singleLine = false,
                    maxLines = 8,
                )
            }
        }

        dfSection(
            key = "tags",
            header = "标签",
            footer = "标签是一个一个的结构化标记，不是空格分隔的字符串，所以标签里带空格也不会断开。",
        ) {
            row(key = "tag-chips") {
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    DfMultiChipRow(
                        items = knownTags,
                        selected = selectedTags,
                        onToggle = { name ->
                            selectedTags = if (name in selectedTags) selectedTags - name else selectedTags + name
                        },
                    )
                }
            }
            row(key = "new-tag") {
                MochiListTextFieldRow(
                    value = newTag,
                    onValueChange = { newTag = it },
                    label = "新标签",
                    placeholder = "输入后按旁边的按钮加上",
                )
            }
            if (newTag.isNotBlank()) {
                row(key = "add-tag") {
                    DfRow(
                        title = "加上「${newTag.trim()}」",
                        leadingKey = IconKeys.ADD,
                        onClick = {
                            selectedTags = selectedTags + newTag.trim()
                            newTag = ""
                        },
                    )
                }
            }
        }

        dfSection(key = "meta", header = "其他") {
            row(key = "favorite") {
                DfRow(
                    title = "收藏",
                    subtitle = "收藏的记录会单独排在最前面",
                    trailing = { MochiSwitch(checked = favorite, onCheckedChange = { favorite = it }) },
                )
            }
            row(key = "date") {
                DfRow(
                    title = "关联日期",
                    value = dateEpoch?.let { DayMath.dateLabel(it) } ?: "不关联",
                    chevron = true,
                    onClick = { showDatePicker = !showDatePicker },
                )
            }
            if (showDatePicker) {
                row(key = "date-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                        MochiDatePicker(
                            date = (dateEpoch ?: DayMath.today()).toMochiDate(),
                            onDateChange = { dateEpoch = DayMath.epochDay(it.year, it.month, it.day) },
                        )
                    }
                }
                row(key = "date-clear") {
                    DfRow(
                        title = "不关联日期",
                        leadingKey = IconKeys.DISMISS,
                        onClick = {
                            dateEpoch = null
                            showDatePicker = false
                        },
                    )
                }
            }
        }

        dfSection(
            key = "task-link",
            header = "关联任务",
            footer = when {
                taskKey == null -> "关联的是任务本身，不存标题，所以任务改名或删除都不会让这条记录指向错误的东西。"
                linkedTask == null -> "关联的任务已经不在了，这条记录不会显示任务。"
                else -> "当前关联：${linkedTask.title}"
            },
        ) {
            row(key = "task") {
                val options = listOf("不关联") + tasks.map { it.title }
                val index = if (taskKey == null) {
                    0
                } else {
                    tasks.indexOfFirst { it.key == taskKey }.let { if (it < 0) 0 else it + 1 }
                }
                MochiListPickerRow(
                    title = "任务",
                    options = persistentListOf(*options.toTypedArray()),
                    selectedIndex = index,
                    onSelect = { i -> taskKey = if (i == 0) null else tasks.getOrNull(i - 1)?.key },
                )
            }
            if (taskKey != null && linkedTask == null) {
                row(key = "task-dangling") {
                    DfRow(
                        title = "清除这个已失效的关联",
                        leadingKey = IconKeys.DISMISS,
                        destructive = true,
                        onClick = { taskKey = null },
                    )
                }
            }
        }

        if (noteId != 0L) {
            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfTextButton(
                        text = "删除这条记录",
                        destructive = true,
                        onClick = { confirmDelete = true },
                    )
                    Spacer(Modifier.height(6.dp))
                    DfNote("删除后无法恢复。")
                }
            }
        }
    }

    if (confirmDelete) {
        DfConfirmDialog(
            visible = true,
            title = "删除这条记录？",
            message = "「${existing?.title.orEmpty()}」会被永久删除，无法恢复。",
            confirmLabel = "永久删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    repository.delete(noteId)
                    nav.pop()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/* ------------------------------------------------------------------ 标签管理 */

@Composable
private fun TagPage(nav: TabNav, repository: JournalRepository) {
    val tags by repository.tags.collectAsState()
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }

    DfFormPage(title = "标签", onBack = { nav.pop() }) {
        dfSection(
            key = "tags",
            header = "标签",
            footer = "改名会把已有的记录一起带过去；删标签只是取消标记，不会删记录。",
        ) {
            if (tags.isEmpty()) {
                row(key = "empty") {
                    DfRow(title = "还没有标签", subtitle = "在记录里给一条加上标签就会出现在这里")
                }
            }
            tags.forEach { name ->
                row(key = "tag-$name") {
                    if (renaming == name) {
                        MochiListTextFieldRow(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = "改名",
                            placeholder = name,
                        )
                    } else {
                        DfRow(
                            title = name,
                            subtitle = "点一下改名",
                            onClick = {
                                renaming = name
                                renameText = name
                            },
                            trailing = {
                                DfIconButton(
                                    key = IconKeys.DELETE,
                                    contentDescription = "删除标签 $name",
                                    tint = MochiTheme.colorScheme.error,
                                    onClick = { deleting = name },
                                )
                            },
                        )
                    }
                }
                if (renaming == name) {
                    row(key = "tag-save-$name") {
                        DfRow(
                            title = "保存改名",
                            leadingKey = IconKeys.CHECK,
                            enabled = renameText.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    repository.renameTag(name, renameText.trim())
                                    renaming = null
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    deleting?.let { name ->
        DfConfirmDialog(
            visible = true,
            title = "删除标签「$name」？",
            message = "所有记录上的这个标签都会消失，记录本身不会删。",
            confirmLabel = "删除标签",
            onConfirm = {
                scope.launch { repository.deleteTag(name) }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

private fun Long.toMochiDate(): MochiDate {
    val (y, m, d) = DayMath.civil(this)
    return MochiDate(y, m, d)
}

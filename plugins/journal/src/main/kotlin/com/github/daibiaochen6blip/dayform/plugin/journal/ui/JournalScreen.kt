package com.github.daibiaochen6blip.dayform.plugin.journal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfBadge
import com.github.daibiaochen6blip.dayform.core.ui.DfCard
import com.github.daibiaochen6blip.dayform.core.ui.DfChipRow
import com.github.daibiaochen6blip.dayform.core.ui.DfDivider
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfSheet
import com.github.daibiaochen6blip.dayform.core.ui.DfSwitchRow
import com.github.daibiaochen6blip.dayform.core.ui.DfTextField
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.DfTonalButton
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalRepository
import com.github.daibiaochen6blip.dayform.plugin.journal.data.Note
import com.github.daibiaochen6blip.dayform.plugin.journal.data.NoteSort
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.theme.MochiTheme

private const val ALL_TAGS = "全部"

/**
 * 记录页：备忘录列表、搜索、标签筛选、收藏、排序、关联日期与任务、二次确认删除。
 */
@Composable
fun JournalScreen(repository: JournalRepository) {
    val scope = rememberCoroutineScope()
    val notes by repository.items.collectAsState()

    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var tag by remember { mutableStateOf(ALL_TAGS) }
    var sort by remember { mutableStateOf(NoteSort.UPDATED) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Note?>(null) }
    var pendingDelete by remember { mutableStateOf<Note?>(null) }

    LaunchedEffect(Unit) { repository.refresh() }

    val allTags = remember(notes) {
        listOf(ALL_TAGS) + notes.flatMap { it.tags }.distinct().sorted()
    }

    val filtered = remember(notes, query, tag, sort) {
        notes
            .asSequence()
            .filter { note ->
                tag == ALL_TAGS || tag in note.tags
            }
            .filter { note ->
                query.isBlank() ||
                    note.title.contains(query, ignoreCase = true) ||
                    note.body.contains(query, ignoreCase = true) ||
                    note.tags.any { it.contains(query, ignoreCase = true) }
            }
            .sortedByDescending { if (sort == NoteSort.UPDATED) it.updatedAt else it.createdAt }
            .toList()
    }

    val favorites = filtered.filter { it.favorite }
    val others = filtered.filterNot { it.favorite }

    DfPage(
        title = "记录",
        subtitle = "${notes.size} 条备忘",
        actions = {
            DfIconButton(
                key = IconKeys.SEARCH,
                contentDescription = "搜索",
                onClick = {
                    searching = !searching
                    if (!searching) query = ""
                },
            )
            Spacer(Modifier.width(6.dp))
            DfIconButton(
                key = IconKeys.ADD,
                contentDescription = "新建记录",
                onClick = {
                    editing = null
                    editorOpen = true
                },
            )
        },
    ) {
        if (searching) {
            item {
                DfTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索标题、正文或标签",
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        item {
            DfSegmented(
                items = NoteSort.entries.map { it.label },
                selectedIndex = NoteSort.entries.indexOf(sort),
                onSelect = { sort = NoteSort.entries[it] },
            )
        }

        if (allTags.size > 1) {
            item {
                Spacer(Modifier.height(10.dp))
                DfChipRow(items = allTags, selected = tag, onSelect = { tag = it })
            }
        }

        if (filtered.isEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                DfCard {
                    DfEmpty(
                        title = if (notes.isEmpty()) "还没有记录" else "没有匹配的内容",
                        message = if (notes.isEmpty()) "想到什么就写下来，之后能按标签和日期翻回去" else "换个关键词或标签试试",
                        iconKey = IconKeys.JOURNAL,
                    )
                }
            }
        }

        if (favorites.isNotEmpty()) {
            item { SectionLabel("收藏") }
            item {
                DfCard(padding = PaddingValues(vertical = 4.dp)) {
                    favorites.forEachIndexed { index, note ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        NoteRow(
                            note = note,
                            query = query,
                            onOpen = {
                                editing = note
                                editorOpen = true
                            },
                            onFavorite = {
                                scope.launch { repository.toggleFavorite(note.id, !note.favorite) }
                            },
                        )
                    }
                }
            }
        }

        if (others.isNotEmpty()) {
            item { SectionLabel(if (favorites.isEmpty()) "全部记录" else "其他") }
            item {
                DfCard(padding = PaddingValues(vertical = 4.dp)) {
                    others.forEachIndexed { index, note ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        NoteRow(
                            note = note,
                            query = query,
                            onOpen = {
                                editing = note
                                editorOpen = true
                            },
                            onFavorite = {
                                scope.launch { repository.toggleFavorite(note.id, !note.favorite) }
                            },
                            onDelete = { pendingDelete = note },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (editorOpen) {
        NoteEditorSheet(
            initial = editing,
            onDismiss = { editorOpen = false },
            onSave = { note ->
                scope.launch { repository.save(note) }
                editorOpen = false
            },
            onRequestDelete = { note ->
                editorOpen = false
                pendingDelete = note
            },
        )
    }

    val target = pendingDelete
    if (target != null) {
        MochiConfirmationDialog(
            visible = true,
            onDismissRequest = { pendingDelete = null },
            title = "删除这条记录？",
            message = "「${target.title}」删除后无法恢复。",
            actions = persistentListOf(
                MochiDialogAction(
                    label = "取消",
                    role = MochiDialogActionRole.Cancel,
                    onClick = { pendingDelete = null },
                ),
                MochiDialogAction(
                    label = "删除",
                    role = MochiDialogActionRole.Destructive,
                    onClick = {
                        scope.launch { repository.delete(target.id) }
                        pendingDelete = null
                    },
                ),
            ),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MochiTheme.textStyles.footnote,
        color = MochiTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun NoteRow(
    note: Note,
    query: String,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val scheme = MochiTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = note.title,
                style = MochiTheme.textStyles.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (note.tags.isNotEmpty()) {
                    DfBadge(text = note.tags.first(), color = scheme.secondary)
                }
                note.dateEpoch?.let {
                    DfBadge(text = DayMath.dateLabel(it), color = scheme.tertiary)
                }
                note.taskTitle?.let {
                    DfBadge(text = "任务", color = scheme.primary)
                }
                Text(
                    text = DayMath.dateLabel(DayMath.fromMillis(note.updatedAt)),
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clickable { onFavorite() },
            contentAlignment = Alignment.Center,
        ) {
            DfIcon(
                key = IconKeys.STAR,
                contentDescription = if (note.favorite) "取消收藏" else "收藏",
                size = 18.dp,
                tint = if (note.favorite) scheme.primary else scheme.onSurfaceVariant,
                filled = note.favorite,
            )
        }
        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center,
            ) {
                DfIcon(key = IconKeys.DELETE, contentDescription = "删除", size = 16.dp, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NoteEditorSheet(
    initial: Note?,
    onDismiss: () -> Unit,
    onSave: (Note) -> Unit,
    onRequestDelete: (Note) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var tagsText by remember { mutableStateOf(initial?.tags?.joinToString(" ") ?: "") }
    var favorite by remember { mutableStateOf(initial?.favorite ?: false) }
    var date by remember { mutableStateOf(initial?.dateEpoch) }
    var taskTitle by remember { mutableStateOf(initial?.taskTitle ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    DfSheet(
        visible = true,
        onDismiss = onDismiss,
        title = if (initial == null) "新建记录" else "编辑记录",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            DfTextField(value = title, onValueChange = { title = it }, placeholder = "标题")
            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = body,
                onValueChange = { body = it },
                placeholder = "写点什么…",
                singleLine = false,
                maxLines = 8,
            )
            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                placeholder = "标签，用空格分隔",
            )

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DfTonalButton(
                    text = date?.let { DayMath.dateLabel(it) } ?: "关联日期",
                    onClick = { showDatePicker = !showDatePicker },
                )
                if (date != null) {
                    Spacer(Modifier.width(8.dp))
                    DfTextButton(text = "清除", onClick = { date = null })
                }
            }
            if (showDatePicker) {
                Spacer(Modifier.height(8.dp))
                val current = date ?: DayMath.today()
                MochiDatePicker(
                    date = MochiDate(
                        DayMath.yearOf(current),
                        DayMath.monthOf(current),
                        DayMath.dayOfMonth(current),
                    ),
                    onDateChange = { picked ->
                        date = DayMath.epochDay(picked.year, picked.month, picked.day)
                    },
                )
            }

            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = taskTitle,
                onValueChange = { taskTitle = it },
                placeholder = "关联任务（可选，填任务标题）",
            )

            Spacer(Modifier.height(8.dp))
            DfSwitchRow(
                title = "收藏",
                description = "收藏的记录会排在列表最前",
                checked = favorite,
                onCheckedChange = { favorite = it },
            )

            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) {
                    DfTextButton(
                        text = "删除",
                        destructive = true,
                        onClick = { onRequestDelete(initial) },
                    )
                }
                Spacer(Modifier.weight(1f))
                DfTextButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                DfTonalButton(
                    text = "保存",
                    enabled = title.isNotBlank() || body.isNotBlank(),
                    onClick = {
                        val now = System.currentTimeMillis()
                        onSave(
                            Note(
                                id = initial?.id ?: 0L,
                                title = title.trim().ifBlank { body.take(12).ifBlank { "无标题" } },
                                body = body.trim(),
                                tags = tagsText.split(" ", ",", "，")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() },
                                favorite = favorite,
                                dateEpoch = date,
                                taskTitle = taskTitle.trim().ifBlank { null },
                                createdAt = initial?.createdAt ?: now,
                                updatedAt = now,
                            ),
                        )
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

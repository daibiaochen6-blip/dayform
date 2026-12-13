package com.github.daibiaochen6blip.dayform.plugin.tasks.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfBadge
import com.github.daibiaochen6blip.dayform.core.ui.DfChipRow
import com.github.daibiaochen6blip.dayform.core.ui.DfConfirmDialog
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfFormPage
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfInlineAction
import com.github.daibiaochen6blip.dayform.core.ui.DfMultiChipRow
import com.github.daibiaochen6blip.dayform.core.ui.DfNote
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfProgressBar
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfStat
import com.github.daibiaochen6blip.dayform.core.ui.DfStatStrip
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.TabNav
import com.github.daibiaochen6blip.dayform.core.ui.dfSlot
import com.github.daibiaochen6blip.dayform.core.ui.dfSection
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.Priority
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.Recurrence
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.ReminderOffset
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TaskCategory
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TaskItem
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.picker.MochiTime
import ui.feice.mochi.picker.MochiTimePicker
import ui.feice.mochi.theme.MochiTheme

/** 提醒的落地区：由插件提供，UI 只调用。 */
interface TaskScheduler {
    fun schedule(task: TaskItem)
    fun cancel(taskId: Long)
}

private enum class TaskView(val label: String) {
    TODAY("今天"),
    UPCOMING("接下来"),
    ALL("全部"),
    DONE("已完成"),
}

private const val ROUTE_EDIT = "tasks/edit/"

private fun editRoute(id: Long = 0L): String = "$ROUTE_EDIT$id"

@Composable
fun TasksScreen(
    nav: TabNav,
    repository: TasksRepository,
    agenda: AgendaService,
    scheduler: TaskScheduler,
) {
    val route = nav.route
    when {
        route.startsWith(ROUTE_EDIT) -> TaskEditorPage(
            nav = nav,
            repository = repository,
            scheduler = scheduler,
            taskId = route.removePrefix(ROUTE_EDIT).toLongOrNull() ?: 0L,
        )

        route == "tasks/categories" -> CategoryPage(nav = nav, repository = repository)

        else -> TaskListPage(nav = nav, repository = repository, agenda = agenda)
    }
}

/* --------------------------------------------------------- 列表：全应用"今天"的唯一入口 */

@Composable
private fun TaskListPage(
    nav: TabNav,
    repository: TasksRepository,
    agenda: AgendaService,
) {
    val tasks by repository.items.collectAsState()
    val categories by repository.categories.collectAsState()
    val revision by agenda.revision.collectAsState()
    val scope = rememberCoroutineScope()

    var view by remember { mutableStateOf(TaskView.TODAY) }
    var categoryFilter by remember { mutableStateOf<Long?>(null) }

    // 完成率只有一处算法：走内核的跨插件视图，成长页读的是同一个数
    val today = DayMath.today()
    val todayStat = remember(revision, today) { agenda.stats(today, today) }

    val visible = remember(tasks, view, categoryFilter, today) {
        tasks
            .filter { categoryFilter == null || it.categoryId == categoryFilter }
            .filter { task ->
                when (view) {
                    TaskView.TODAY -> task.dueDate == today
                    TaskView.UPCOMING -> !task.done && (task.dueDate?.let { it > today } ?: true)
                    TaskView.ALL -> !task.done
                    TaskView.DONE -> task.done
                }
            }
    }

    DfPage(
        title = "任务",
        actions = {
            DfIconButton(
                key = IconKeys.TAG,
                contentDescription = "分类管理",
                onClick = { nav.push("tasks/categories") },
            )
            DfIconButton(
                key = IconKeys.ADD,
                contentDescription = "新建任务",
                onClick = { nav.push(editRoute()) },
            )
        },
    ) {
        item(key = "stat") {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                DfStatStrip {
                    DfStat(
                        label = "今天完成",
                        value = if (todayStat.total == 0) "—" else "${todayStat.done} / ${todayStat.total}",
                        caption = if (todayStat.total == 0) {
                            "今天还没有安排"
                        } else {
                            "${(todayStat.rate * 100).toInt()}%"
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                DfProgressBar(
                    progress = todayStat.rate,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(4.dp))
            }
        }

        item(key = "views") {
            DfSegmented(
                items = TaskView.entries.map { it.label },
                selectedIndex = TaskView.entries.indexOf(view),
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { view = TaskView.entries[it] },
            )
            Spacer(Modifier.height(12.dp))
        }

        item(key = "categories") {
            DfChipRow(
                items = listOf("全部") + categories.map { it.name },
                selected = categories.firstOrNull { it.id == categoryFilter }?.name ?: "全部",
                onSelect = { name -> categoryFilter = categories.firstOrNull { it.name == name }?.id },
            )
            Spacer(Modifier.height(8.dp))
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                DfEmpty(
                    title = when (view) {
                        TaskView.TODAY -> "今天没有待办"
                        TaskView.UPCOMING -> "接下来没有要赶的事"
                        TaskView.ALL -> "没有未完成的任务"
                        TaskView.DONE -> "还没有完成过任务"
                    },
                    message = if (view == TaskView.DONE) null else "新建一条，它会出现在今天。",
                    iconKey = IconKeys.CHECK_CIRCLE,
                    action = if (view == TaskView.DONE) {
                        null
                    } else {
                        dfSlot { DfTextButton(text = "新建任务", onClick = { nav.push(editRoute()) }) }
                    },
                )
            }
        } else {
            dfSection(
                key = "tasks-${view.name}-${categoryFilter ?: 0}",
                header = sectionHeader(view, visible.size),
                footer = if (view == TaskView.DONE) {
                    "已完成的任务会一直留在这里，重复任务的每一次完成都单独保留。"
                } else {
                    null
                },
            ) {
                visible.forEach { task ->
                    row(key = "task-${task.id}") {
                        TaskRow(
                            task = task,
                            categoryName = repository.categoryName(task.categoryId),
                            onToggle = {
                                scope.launch {
                                    repository.setDone(task.id, !task.done)
                                    agenda.notifyChanged()
                                }
                            },
                            onClick = { nav.push(editRoute(task.id)) },
                        )
                    }
                }
            }
        }
    }
}

private fun sectionHeader(view: TaskView, count: Int): String = when (view) {
    TaskView.TODAY -> "今天 · $count 件"
    TaskView.UPCOMING -> "接下来 · $count 件"
    TaskView.ALL -> "未完成 · $count 件"
    TaskView.DONE -> "已完成 · $count 件"
}

@Composable
private fun TaskRow(
    task: TaskItem,
    categoryName: String?,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    DfRow(
        title = task.title,
        subtitle = subtitleOf(task, categoryName),
        leadingKey = if (task.done) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
        leadingTint = if (task.done) scheme.primary else scheme.onSurfaceVariant,
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (task.priority == Priority.HIGH && !task.done) {
                    DfBadge(text = "高", color = scheme.error)
                    Spacer(Modifier.width(6.dp))
                }
                if (task.recurring) {
                    DfIcon(key = IconKeys.RESET, size = 14.dp, tint = scheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                }
                MochiSwitch(checked = task.done, onCheckedChange = { onToggle() })
            }
        },
    )
}

private fun subtitleOf(task: TaskItem, categoryName: String?): String? {
    val parts = buildList {
        task.dueDate?.let { due ->
            add(
                if (task.dueMinute != null) {
                    "${DayMath.relativeLabel(due)} ${DayMath.minuteLabel(task.dueMinute)}"
                } else {
                    DayMath.relativeLabel(due)
                },
            )
        }
        categoryName?.let { add(it) }
        if (task.recurring) add(Recurrence.label(task.repeatRule))
    }
    return parts.take(2).joinToString(" · ").ifBlank { null }
}

/* ------------------------------------------------------------------ 编辑：整页表单 */

@Composable
private fun TaskEditorPage(
    nav: TabNav,
    repository: TasksRepository,
    scheduler: TaskScheduler,
    taskId: Long,
) {
    val existing = remember(taskId) { repository.cached().firstOrNull { it.id == taskId } }
    val requestNotifications = rememberNotificationPermission()
    val categories by repository.categories.collectAsState()
    val scope = rememberCoroutineScope()

    var title by remember(taskId) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(taskId) { mutableStateOf(existing?.notes.orEmpty()) }
    var priority by remember(taskId) { mutableStateOf(existing?.priority ?: Priority.MEDIUM) }
    var categoryId by remember(taskId) { mutableStateOf(existing?.categoryId) }
    var dueDate by remember(taskId) { mutableStateOf(existing?.dueDate) }
    var dueMinute by remember(taskId) { mutableStateOf(existing?.dueMinute) }
    var repeatRule by remember(taskId) { mutableStateOf(existing?.repeatRule ?: Recurrence.NONE) }
    var remindOffset by remember(taskId) { mutableStateOf(existing?.remindOffset) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDatePicker by remember(taskId) { mutableStateOf(existing?.dueDate != null) }

    val history = remember(taskId, existing) {
        existing?.takeIf { it.recurring }?.let { repository.history(it.occurrenceRoot) }.orEmpty()
    }

    DfFormPage(
        title = if (taskId == 0L) "新建任务" else "编辑任务",
        onBack = { nav.pop() },
        saveEnabled = title.isNotBlank(),
        onSave = {
            val base = existing?.copy(
                title = title.trim(),
                notes = notes,
                priority = priority,
                categoryId = categoryId,
                dueDate = dueDate,
                dueMinute = dueMinute,
                repeatRule = repeatRule,
                remindOffset = remindOffset,
                remindAt = remindAt(dueDate, dueMinute, remindOffset),
                updatedAt = System.currentTimeMillis(),
            ) ?: TaskItem(
                id = 0,
                title = title.trim(),
                notes = notes,
                done = false,
                dueDate = dueDate,
                dueMinute = dueMinute,
                priority = priority,
                categoryId = categoryId,
                repeatRule = repeatRule,
                remindOffset = remindOffset,
                remindAt = remindAt(dueDate, dueMinute, remindOffset),
                occurrenceRoot = 0,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                doneAt = null,
            )
            scope.launch {
                val id = repository.save(base)
                val saved = base.copy(id = id, occurrenceRoot = id)
                scheduler.cancel(id)
                if (saved.remindAt != null) scheduler.schedule(saved)
                nav.pop()
            }
        },
    ) {
        dfSection(key = "basic") {
            row(key = "title") {
                MochiListTextFieldRow(
                    value = title,
                    onValueChange = { title = it },
                    label = "标题",
                    placeholder = "要做什么",
                )
            }
            row(key = "notes") {
                MochiListTextFieldRow(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "备注",
                    placeholder = "可留空",
                    singleLine = false,
                    maxLines = 4,
                )
            }
        }

        dfSection(
            key = "schedule",
            header = "时间",
            footer = if (dueDate == null) "没有日期就不会进今天，也不出现在日历上。" else null,
        ) {
            row(key = "due-preset") {
                MochiListPickerRow(
                    title = "日期",
                    options = persistentListOf("不设日期", "今天", "明天", "下周", "自定义"),
                    selectedIndex = duePresetIndex(dueDate),
                    onSelect = { index ->
                        when (index) {
                            0 -> {
                                dueDate = null
                                showDatePicker = false
                            }
                            1 -> {
                                dueDate = DayMath.today()
                                showDatePicker = false
                            }
                            2 -> {
                                dueDate = DayMath.today() + 1
                                showDatePicker = false
                            }
                            3 -> {
                                dueDate = DayMath.today() + 7
                                showDatePicker = false
                            }
                            else -> {
                                if (dueDate == null) dueDate = DayMath.today()
                                showDatePicker = true
                            }
                        }
                    },
                )
            }
            if (showDatePicker && dueDate != null) {
                row(key = "due-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                        MochiDatePicker(
                            date = dueDate!!.toMochiDate(),
                            onDateChange = { dueDate = DayMath.epochDay(it.year, it.month, it.day) },
                        )
                    }
                }
            }
            row(key = "due-time") {
                DfRow(
                    title = "具体时间",
                    value = dueMinute?.let { DayMath.minuteLabel(it) } ?: "不设时间",
                    enabled = dueDate != null,
                    trailing = {
                        MochiSwitch(
                            checked = dueMinute != null,
                            onCheckedChange = { on -> dueMinute = if (on) (dueMinute ?: 9 * 60) else null },
                        )
                    },
                )
            }
            if (dueMinute != null) {
                row(key = "time-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                        MochiTimePicker(
                            time = MochiTime(hour = dueMinute!! / 60, minute = dueMinute!! % 60),
                            onTimeChange = { dueMinute = it.hour * 60 + it.minute },
                        )
                    }
                }
            }
        }

        dfSection(key = "repeat", header = "重复") {
            row(key = "repeat-rule") {
                MochiListPickerRow(
                    title = "重复方式",
                    options = persistentListOf(
                        "不重复", "每天", "每 2 天", "每 3 天", "每周", "每月", "每年", "工作日",
                    ),
                    selectedIndex = repeatPresetIndex(repeatRule),
                    onSelect = { index ->
                        repeatRule = listOf(
                            Recurrence.NONE,
                            Recurrence.encode(Recurrence.Every(1)),
                            Recurrence.encode(Recurrence.Every(2)),
                            Recurrence.encode(Recurrence.Every(3)),
                            Recurrence.encode(Recurrence.Weekly(setOfNotNull(dueDate?.let { DayMath.dayOfWeek(it) }))),
                            Recurrence.encode(Recurrence.Monthly),
                            Recurrence.encode(Recurrence.Yearly),
                            Recurrence.encode(Recurrence.Weekdays),
                        )[index]
                    },
                )
            }
            val weekly = Recurrence.parse(repeatRule) as? Recurrence.Weekly
            if (weekly != null) {
                row(key = "repeat-weekdays") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text(
                            text = "选哪几天",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
                        )
                        DfMultiChipRow(
                            items = (1..7).map { "周${Recurrence.weekdayShort(it)}" },
                            selected = weekly.weekdays.map { "周${Recurrence.weekdayShort(it)}" }.toSet(),
                            onToggle = { label ->
                                val day = (1..7).first { "周${Recurrence.weekdayShort(it)}" == label }
                                val next = if (day in weekly.weekdays) {
                                    weekly.weekdays - day
                                } else {
                                    weekly.weekdays + day
                                }
                                repeatRule = Recurrence.encode(Recurrence.Weekly(next))
                            },
                        )
                    }
                }
            }
        }

        dfSection(
            key = "remind",
            header = "提醒",
            footer = if (dueDate == null) {
                "先设一个日期，提醒才有意义。"
            } else {
                "到点在通知栏提醒一次；系统省电策略下可能略有延迟。"
            },
        ) {
            row(key = "remind-offset") {
                MochiListPickerRow(
                    title = "提前多久",
                    options = persistentListOf(
                        *listOf("不提醒").plus(ReminderOffset.options.map { it.second }).toTypedArray(),
                    ),
                    selectedIndex = remindIndex(remindOffset),
                    enabled = dueDate != null,
                    onSelect = { index ->
                        remindOffset = if (index == 0) null else ReminderOffset.options[index - 1].first
                        if (remindOffset != null) requestNotifications()
                    },
                )
            }
        }

        dfSection(key = "organize", header = "归类") {
            row(key = "priority") {
                MochiListPickerRow(
                    title = "优先级",
                    options = persistentListOf(*Priority.all.map { it.second }.toTypedArray()),
                    selectedIndex = Priority.all.indexOfFirst { it.first == priority }.coerceAtLeast(0),
                    onSelect = { priority = Priority.all[it].first },
                )
            }
            row(key = "category") {
                val options = listOf("未分类") + categories.map { it.name }
                val index = if (categoryId == null) {
                    0
                } else {
                    categories.indexOfFirst { it.id == categoryId }.let { if (it < 0) 0 else it + 1 }
                }
                MochiListPickerRow(
                    title = "分类",
                    options = persistentListOf(*options.toTypedArray()),
                    selectedIndex = index,
                    onSelect = { i -> categoryId = if (i == 0) null else categories.getOrNull(i - 1)?.id },
                    titleTrailing = { DfInlineAction(text = "管理", onClick = { nav.push("tasks/categories") }) },
                )
            }
        }

        if (history.size > 1) {
            dfSection(
                key = "history",
                header = "这件事的所有记录",
                footer = "重复任务的每一次都单独保留，完成过的那次不会被下一次覆盖。",
            ) {
                history.forEach { occurrence ->
                    row(key = "occurrence-${occurrence.id}") {
                        DfRow(
                            title = occurrence.dueDate?.let { DayMath.dateLabel(it) } ?: "未设日期",
                            subtitle = if (occurrence.id == taskId) "正在看这一次" else null,
                            value = if (occurrence.done) "已完成" else "待办",
                            leadingKey = if (occurrence.done) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                            leadingTint = if (occurrence.done) {
                                MochiTheme.colorScheme.primary
                            } else {
                                MochiTheme.colorScheme.onSurfaceVariant
                            },
                            onClick = if (occurrence.id == taskId) {
                                null
                            } else {
                                { nav.push(editRoute(occurrence.id)) }
                            },
                        )
                    }
                }
            }
        }

        if (taskId != 0L) {
            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfTextButton(
                        text = "删除这条任务",
                        destructive = true,
                        onClick = { confirmDelete = true },
                    )
                    Spacer(Modifier.height(6.dp))
                    DfNote("只删这一条。同一次重复的其他记录会留在历史里。")
                }
            }
        }
    }

    if (confirmDelete) {
        DfConfirmDialog(
            visible = true,
            title = "删除这条任务？",
            message = "「${existing?.title.orEmpty()}」会被永久删除，无法恢复。",
            confirmLabel = "永久删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    scheduler.cancel(taskId)
                    repository.delete(taskId)
                    nav.pop()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private fun remindAt(dueDate: Long?, dueMinute: Int?, offset: Int?): Long? {
    if (dueDate == null || offset == null) return null
    val minute = dueMinute ?: (9 * 60)
    return DayMath.toMillis(dueDate, minute) - offset * 60_000L
}

private fun remindIndex(offset: Int?): Int =
    if (offset == null) 0 else ReminderOffset.options.indexOfFirst { it.first == offset } + 1

private fun Long.toMochiDate(): MochiDate {
    val (y, m, d) = DayMath.civil(this)
    return MochiDate(y, m, d)
}

private fun duePresetIndex(dueDate: Long?): Int {
    if (dueDate == null) return 0
    val today = DayMath.today()
    return when (dueDate) {
        today -> 1
        today + 1 -> 2
        today + 7 -> 3
        else -> 4
    }
}

private fun repeatPresetIndex(rule: String): Int = when {
    rule.isBlank() -> 0
    rule == "EVERY:1" -> 1
    rule == "EVERY:2" -> 2
    rule == "EVERY:3" -> 3
    rule.startsWith("WEEKLY") -> 4
    rule == Recurrence.MONTHLY -> 5
    rule == Recurrence.YEARLY -> 6
    rule == Recurrence.WEEKDAYS -> 7
    else -> 0
}

/* ------------------------------------------------------------------ 分类管理 */

@Composable
private fun CategoryPage(nav: TabNav, repository: TasksRepository) {
    val categories by repository.categories.collectAsState()
    val scope = rememberCoroutineScope()
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<TaskCategory?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<TaskCategory?>(null) }

    DfFormPage(title = "分类", onBack = { nav.pop() }) {
        dfSection(
            key = "add",
            footer = "分类用来把任务分组。删掉分类不会删任务，任务会回到「未分类」。",
        ) {
            row(key = "new") {
                MochiListTextFieldRow(
                    value = newName,
                    onValueChange = { newName = it },
                    label = "新分类",
                    placeholder = "例如：家里的事",
                )
            }
            if (newName.isNotBlank()) {
                row(key = "add-action") {
                    DfRow(
                        title = "添加「${newName.trim()}」",
                        leadingKey = IconKeys.ADD,
                        onClick = {
                            scope.launch {
                                repository.saveCategory(TaskCategory(0, newName.trim(), null))
                                newName = ""
                            }
                        },
                    )
                }
            }
        }

        dfSection(key = "list", header = "现有的分类") {
            categories.forEach { category ->
                row(key = "cat-${category.id}") {
                    if (renaming?.id == category.id) {
                        MochiListTextFieldRow(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = "改名",
                            placeholder = category.name,
                        )
                    } else {
                        DfRow(
                            title = category.name,
                            subtitle = "点一下改名",
                            onClick = {
                                renaming = category
                                renameText = category.name
                            },
                            trailing = {
                                DfIconButton(
                                    key = IconKeys.DELETE,
                                    contentDescription = "删除 ${category.name}",
                                    tint = MochiTheme.colorScheme.error,
                                    onClick = { deleting = category },
                                )
                            },
                        )
                    }
                }
                if (renaming?.id == category.id) {
                    row(key = "cat-save-${category.id}") {
                        DfRow(
                            title = "保存改名",
                            leadingKey = IconKeys.CHECK,
                            enabled = renameText.isNotBlank(),
                            onClick = {
                                val target = renaming ?: return@DfRow
                                scope.launch {
                                    repository.saveCategory(target.copy(name = renameText.trim()))
                                    renaming = null
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    deleting?.let { category ->
        DfConfirmDialog(
            visible = true,
            title = "删除分类「${category.name}」？",
            message = "这个分类下的任务不会被删除，会变成「未分类」。",
            confirmLabel = "删除分类",
            onConfirm = {
                scope.launch { repository.deleteCategory(category.id) }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

/** 打开提醒时才申请通知权限；用户拒绝也不影响其他功能，只是收不到提醒。 */
@Composable
private fun rememberNotificationPermission(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

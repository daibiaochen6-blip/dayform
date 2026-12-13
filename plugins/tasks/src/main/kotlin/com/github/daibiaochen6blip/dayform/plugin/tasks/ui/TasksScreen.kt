package com.github.daibiaochen6blip.dayform.plugin.tasks.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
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
import com.github.daibiaochen6blip.dayform.core.ui.DfProgressBar
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfSheet
import com.github.daibiaochen6blip.dayform.core.ui.DfStat
import com.github.daibiaochen6blip.dayform.core.ui.DfSwitchRow
import com.github.daibiaochen6blip.dayform.core.ui.DfTextField
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.DfTonalButton
import com.github.daibiaochen6blip.dayform.plugin.tasks.TaskReminders
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.Priority
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.Repeat
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TaskItem
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksRepository
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.picker.MochiTime
import ui.feice.mochi.picker.MochiTimePicker
import ui.feice.mochi.theme.MochiTheme

private enum class TaskFilter(val label: String) {
    TODAY("今日"),
    ALL("全部"),
    UPCOMING("即将到期"),
    DONE("已完成"),
}

private const val ALL_CATEGORIES = "全部"

/**
 * 任务页：今日 / 全部 / 即将到期 / 已完成四个视角，支持分类、优先级、截止时间、重复与提醒。
 */
@Composable
fun TasksScreen(repository: TasksRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by repository.items.collectAsState()

    val today = remember { DayMath.today() }
    var filter by remember { mutableStateOf(TaskFilter.TODAY) }
    var category by remember { mutableStateOf(ALL_CATEGORIES) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TaskItem?>(null) }

    LaunchedEffect(Unit) { repository.refresh() }

    val categories = remember(items) {
        listOf(ALL_CATEGORIES) + items.map { it.category }.distinct().sorted()
    }

    val inCategory = remember(items, category) {
        if (category == ALL_CATEGORIES) items else items.filter { it.category == category }
    }

    val todayItems = inCategory.filter { it.dueDate == today }
    val todayDone = todayItems.count { it.done }
    val progress = if (todayItems.isEmpty()) 0f else todayDone.toFloat() / todayItems.size

    val sections: List<Pair<String, List<TaskItem>>> = remember(inCategory, filter, today) {
        when (filter) {
            TaskFilter.TODAY -> listOf(
                "已逾期" to inCategory.filter { !it.done && (it.dueDate ?: Long.MAX_VALUE) < today },
                "今天" to inCategory.filter { it.dueDate == today && !it.done },
                "今天已完成" to inCategory.filter { it.dueDate == today && it.done },
                "未排期" to inCategory.filter { it.dueDate == null && !it.done },
            )
            TaskFilter.ALL -> listOf(
                "进行中" to inCategory.filter { !it.done },
                "已完成" to inCategory.filter { it.done },
            )
            TaskFilter.UPCOMING -> listOf(
                "未来 7 天" to inCategory.filter { !it.done && it.dueDate != null && it.dueDate in (today + 1)..(today + 7) },
                "更晚" to inCategory.filter { !it.done && (it.dueDate ?: 0) > today + 7 },
            )
            TaskFilter.DONE -> listOf("已完成" to inCategory.filter { it.done })
        }.filter { it.second.isNotEmpty() }
    }

    DfPage(
        title = "任务",
        subtitle = "今天 $todayDone / ${todayItems.size} 件已完成",
        actions = {
            DfIconButton(
                key = IconKeys.ADD,
                contentDescription = "新建任务",
                onClick = {
                    editing = null
                    editorOpen = true
                },
            )
        },
    ) {
        item {
            DfCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DfStat(
                        label = "今日完成率",
                        value = "${(progress * 100).toInt()}%",
                        caption = "$todayDone / ${todayItems.size}",
                        modifier = Modifier.weight(1f),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = DayMath.monthLabel(today),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = DayMath.weekdayLabel(today) + " " + DayMath.dateLabel(today),
                            style = MochiTheme.textStyles.subhead,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                DfProgressBar(progress = progress)
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            DfSegmented(
                items = TaskFilter.entries.map { it.label },
                selectedIndex = TaskFilter.entries.indexOf(filter),
                onSelect = { filter = TaskFilter.entries[it] },
            )
        }

        item {
            Spacer(Modifier.height(10.dp))
            DfChipRow(
                items = categories,
                selected = category,
                onSelect = { category = it },
            )
        }

        if (sections.isEmpty()) {
            item {
                DfEmpty(
                    title = "这里还没有任务",
                    message = "点右上角加号创建，或切换到其他视角看看",
                    iconKey = IconKeys.TASKS,
                )
            }
        }

        sections.forEach { (header, tasks) ->
            item(key = "header-$header") {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = header,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${tasks.size}",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "card-$header") {
                DfCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    tasks.forEachIndexed { index, task ->
                        if (index > 0) DfDivider(startInset = 56.dp)
                        TaskRow(
                            task = task,
                            today = today,
                            onToggle = {
                                scope.launch {
                                    repository.setDone(task.id, !task.done)
                                    if (!task.done) TaskReminders.cancel(context, task.id)
                                }
                            },
                            onClick = {
                                editing = task
                                editorOpen = true
                            },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (editorOpen) {
        TaskEditorSheet(
            initial = editing,
            defaultDate = if (filter == TaskFilter.TODAY) today else null,
            onDismiss = { editorOpen = false },
            onSave = { item, reminder ->
                scope.launch {
                    val id = repository.save(item)
                    if (reminder && item.dueDate != null && item.dueMinute != null) {
                        val triggerAt = DayMath.toMillis(item.dueDate, item.dueMinute) - 10 * 60_000L
                        TaskReminders.schedule(context, id, item.title, triggerAt)
                    } else {
                        TaskReminders.cancel(context, id)
                    }
                }
                editorOpen = false
            },
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskItem,
    today: Long,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            DfIcon(
                key = if (task.done) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                contentDescription = if (task.done) "标记为未完成" else "标记为已完成",
                size = 22.dp,
                tint = if (task.done) scheme.primary else scheme.onSurfaceVariant,
                filled = task.done,
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = if (task.done) {
                    MochiTheme.textStyles.body.copy(textDecoration = TextDecoration.LineThrough)
                } else {
                    MochiTheme.textStyles.body
                },
                color = if (task.done) scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildList {
                task.dueDate?.let { add(DayMath.relativeLabel(it, today)) }
                task.dueMinute?.let { add(DayMath.minuteLabel(it)) }
                if (task.category.isNotBlank()) add(task.category)
                if (task.repeatRule != Repeat.NONE) add(Repeat.label(task.repeatRule))
                if (task.remindAt != null) add("提醒")
            }
            if (meta.isNotEmpty()) {
                Text(
                    text = meta.joinToString(" · "),
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (task.priority != Priority.MEDIUM) {
            DfBadge(
                text = Priority.label(task.priority),
                color = if (task.priority == Priority.HIGH) scheme.error else scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TaskEditorSheet(
    initial: TaskItem?,
    defaultDate: Long?,
    onDismiss: () -> Unit,
    onSave: (TaskItem, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: Priority.MEDIUM) }
    var category by remember { mutableStateOf(initial?.category ?: "默认") }
    var repeatRule by remember { mutableStateOf(initial?.repeatRule ?: Repeat.NONE) }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: defaultDate) }
    var dueMinute by remember { mutableStateOf(initial?.dueMinute) }
    var remind by remember { mutableStateOf(initial?.remindAt != null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) remind = true }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    DfSheet(
        visible = true,
        onDismiss = onDismiss,
        title = if (initial == null) "新建任务" else "编辑任务",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            DfTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "要做什么？",
            )
            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "备注（可选）",
                singleLine = false,
                maxLines = 3,
            )

            Spacer(Modifier.height(16.dp))
            EditorLabel("优先级")
            DfSegmented(
                items = listOf("低", "中", "高"),
                selectedIndex = priority,
                onSelect = { priority = it },
            )

            Spacer(Modifier.height(16.dp))
            EditorLabel("截止日期")
            DfChipRow(
                items = buildList {
                    add("今天")
                    add("明天")
                    add("后天")
                    add("自定义")
                    if (dueDate != null) add("清除")
                },
                selected = dueDate?.let { DayMath.relativeLabel(it) },
                onSelect = { choice ->
                    when (choice) {
                        "今天" -> dueDate = DayMath.today()
                        "明天" -> dueDate = DayMath.today() + 1
                        "后天" -> dueDate = DayMath.today() + 2
                        "自定义" -> showDatePicker = !showDatePicker
                        "清除" -> {
                            dueDate = null
                            dueMinute = null
                            remind = false
                        }
                    }
                },
            )
            if (showDatePicker) {
                Spacer(Modifier.height(8.dp))
                val current = dueDate ?: DayMath.today()
                val (y, m, d) = DayMath.civil(current)
                MochiDatePicker(
                    date = MochiDate(y, m, d),
                    onDateChange = { picked ->
                        dueDate = DayMath.epochDay(picked.year, picked.month, picked.day)
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
            EditorLabel("具体时间")
            Row(verticalAlignment = Alignment.CenterVertically) {
                DfTonalButton(
                    text = dueMinute?.let { DayMath.minuteLabel(it) } ?: "未设置",
                    onClick = { showTimePicker = !showTimePicker },
                    enabled = dueDate != null,
                )
                if (dueMinute != null) {
                    Spacer(Modifier.width(8.dp))
                    DfTextButton(text = "清除时间", onClick = { dueMinute = null })
                }
            }
            if (showTimePicker && dueDate != null) {
                Spacer(Modifier.height(8.dp))
                MochiTimePicker(
                    time = dueMinute?.let { MochiTime(it / 60, it % 60) } ?: MochiTime(9, 0),
                    onTimeChange = { dueMinute = it.hour * 60 + it.minute },
                )
            }

            Spacer(Modifier.height(16.dp))
            EditorLabel("分类")
            DfTextField(
                value = category,
                onValueChange = { category = it.ifBlank { "默认" } },
                placeholder = "默认",
            )
            Spacer(Modifier.height(8.dp))
            DfChipRow(
                items = listOf("默认", "工作", "学习", "生活", "健康"),
                selected = category,
                onSelect = { category = it },
            )

            Spacer(Modifier.height(16.dp))
            EditorLabel("重复")
            DfChipRow(
                items = Repeat.all.map { it.second },
                selected = Repeat.label(repeatRule),
                onSelect = { label ->
                    repeatRule = Repeat.all.firstOrNull { it.second == label }?.first ?: Repeat.NONE
                },
            )

            Spacer(Modifier.height(12.dp))
            DfSwitchRow(
                title = "到点提醒",
                description = "在截止时间前 10 分钟发一条通知，需要日期的具体时间",
                checked = remind,
                onCheckedChange = { checked ->
                    if (checked && dueMinute == null) {
                        remind = false
                    } else {
                        remind = checked
                        if (checked) ensureNotificationPermission()
                    }
                },
            )

            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                DfTextButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                DfTonalButton(
                    text = "保存",
                    enabled = title.isNotBlank(),
                    onClick = {
                        val now = System.currentTimeMillis()
                        onSave(
                            TaskItem(
                                id = initial?.id ?: 0L,
                                title = title.trim(),
                                notes = notes.trim(),
                                done = initial?.done ?: false,
                                dueDate = dueDate,
                                dueMinute = dueMinute,
                                priority = priority,
                                category = category.ifBlank { "默认" },
                                repeatRule = repeatRule,
                                remindAt = if (remind) 1L else null,
                                createdAt = initial?.createdAt ?: now,
                                updatedAt = now,
                                doneAt = initial?.doneAt,
                            ),
                            remind,
                        )
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EditorLabel(text: String) {
    Text(
        text = text,
        style = MochiTheme.textStyles.footnote,
        color = MochiTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

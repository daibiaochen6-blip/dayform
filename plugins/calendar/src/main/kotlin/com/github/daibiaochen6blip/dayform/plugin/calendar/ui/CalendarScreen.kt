package com.github.daibiaochen6blip.dayform.plugin.calendar.ui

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
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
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
import com.github.daibiaochen6blip.dayform.core.ui.DfTextField
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.DfTonalButton
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalEvent
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarRepository
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.EventKind
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.picker.MochiTime
import ui.feice.mochi.picker.MochiTimePicker
import ui.feice.mochi.theme.MochiTheme

private val CalendarCells = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 日历页：月/周视图切换、当天议程（事件 + 时间块 + 关联任务）、纪念日与 D-Day 倒数。
 */
@Composable
fun CalendarScreen(repository: CalendarRepository, agenda: AgendaService) {
    val scope = rememberCoroutineScope()
    val events by repository.items.collectAsState()
    val today = remember { DayMath.today() }

    var selected by remember { mutableStateOf(today) }
    var monthCursor by remember { mutableStateOf(DayMath.startOfMonth(today)) }
    var weekMode by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CalEvent?>(null) }
    var linkedTasks by remember { mutableStateOf<List<AgendaEntry>>(emptyList()) }

    LaunchedEffect(Unit) { repository.refresh() }
    LaunchedEffect(selected, events) { linkedTasks = agenda.entriesFor(selected) }

    val byDate = remember(events) { events.groupBy { it.dateEpoch } }
    val dayEvents = byDate[selected].orEmpty()
    val blocks = dayEvents.filter { it.kind == EventKind.BLOCK }
    val normalEvents = dayEvents.filter { it.kind == EventKind.EVENT }
    val recurring = events.filter { it.kind == EventKind.DDAY || it.kind == EventKind.ANNIVERSARY }
        .sortedBy { kotlin.math.abs(it.dateEpoch - today) }

    DfPage(
        title = "日历",
        subtitle = DayMath.monthLabel(monthCursor),
        actions = {
            DfIconButton(
                key = IconKeys.CALENDAR_ADD,
                contentDescription = "新建事件",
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
                    DfIconButton(
                        key = IconKeys.CHEVRON_LEFT,
                        contentDescription = "上个月",
                        onClick = { monthCursor = shiftMonth(monthCursor, -1) },
                    )
                    Text(
                        text = DayMath.monthLabel(monthCursor),
                        style = MochiTheme.textStyles.navTitle,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { monthCursor = DayMath.startOfMonth(today) },
                    )
                    DfIconButton(
                        key = IconKeys.CHEVRON_RIGHT,
                        contentDescription = "下个月",
                        onClick = { monthCursor = shiftMonth(monthCursor, 1) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                DfSegmented(
                    items = listOf("月视图", "周视图"),
                    selectedIndex = if (weekMode) 1 else 0,
                    onSelect = { weekMode = it == 1 },
                )
                Spacer(Modifier.height(12.dp))
                if (weekMode) {
                    WeekStrip(
                        anchor = selected,
                        today = today,
                        marks = byDate,
                        onSelect = { selected = it },
                    )
                } else {
                    MonthGrid(
                        monthStart = monthCursor,
                        selected = selected,
                        today = today,
                        marks = byDate,
                        onSelect = { selected = it },
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = DayMath.relativeLabel(selected, today),
                    style = MochiTheme.textStyles.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = DayMath.weekdayLabel(selected),
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (blocks.isEmpty() && normalEvents.isEmpty() && linkedTasks.isEmpty()) {
            item {
                DfCard {
                    DfEmpty(
                        title = "这一天还空着",
                        message = "新建事件或时间块，也可以给任务设个截止日期",
                        iconKey = IconKeys.CALENDAR,
                    )
                }
            }
        }

        if (blocks.isNotEmpty()) {
            item { SectionLabel("时间块") }
            item {
                DfCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    blocks.forEachIndexed { index, block ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        BlockRow(block = block, onClick = {
                            editing = block
                            editorOpen = true
                        })
                    }
                }
            }
        }

        if (normalEvents.isNotEmpty()) {
            item { SectionLabel("事件") }
            item {
                DfCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    normalEvents.forEachIndexed { index, event ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        EventRow(event = event, onClick = {
                            editing = event
                            editorOpen = true
                        })
                    }
                }
            }
        }

        if (linkedTasks.isNotEmpty()) {
            item { SectionLabel("关联任务") }
            item {
                DfCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    linkedTasks.forEachIndexed { index, task ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DfIcon(
                                key = if (task.done) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                                size = 18.dp,
                                tint = if (task.done) {
                                    MochiTheme.colorScheme.primary
                                } else {
                                    MochiTheme.colorScheme.onSurfaceVariant
                                },
                                filled = task.done,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = task.title,
                                style = MochiTheme.textStyles.body,
                                color = if (task.done) {
                                    MochiTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MochiTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            DfBadge(text = task.source, color = MochiTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }

        item { SectionLabel("倒数与纪念日") }
        if (recurring.isEmpty()) {
            item {
                DfCard {
                    Text(
                        text = "还没有 D-Day 或纪念日，新建时选择对应类型即可。",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item {
                DfCard(padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    recurring.forEachIndexed { index, item ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        CountdownRow(
                            event = item,
                            today = today,
                            onClick = {
                                selected = item.dateEpoch
                                monthCursor = DayMath.startOfMonth(item.dateEpoch)
                                editing = item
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
        EventEditorSheet(
            initial = editing,
            defaultDate = selected,
            onDismiss = { editorOpen = false },
            onSave = { event ->
                scope.launch { repository.save(event) }
                editorOpen = false
            },
            onDelete = editing?.let { event ->
                {
                    scope.launch { repository.delete(event.id) }
                    editorOpen = false
                }
            },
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
private fun MonthGrid(
    monthStart: Long,
    selected: Long,
    today: Long,
    marks: Map<Long, List<CalEvent>>,
    onSelect: (Long) -> Unit,
) {
    val year = DayMath.yearOf(monthStart)
    val month = DayMath.monthOf(monthStart)
    val leading = DayMath.dayOfWeek(monthStart) - 1
    val days = DayMath.daysInMonth(year, month)
    val totalCells = leading + days
    val rows = (totalCells + 6) / 7

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            CalendarCells.forEach { label ->
                Text(
                    text = label,
                    style = MochiTheme.textStyles.footnote.copy(
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    ),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val index = row * 7 + col
                    val dayIndex = index - leading + 1
                    if (dayIndex in 1..days) {
                        val date = monthStart + (dayIndex - 1)
                        DayCell(
                            day = dayIndex,
                            selected = date == selected,
                            today = date == today,
                            hasItems = marks[date].orEmpty().isNotEmpty(),
                            hasBlock = marks[date].orEmpty().any { it.kind == EventKind.BLOCK },
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(date) },
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(
    anchor: Long,
    today: Long,
    marks: Map<Long, List<CalEvent>>,
    onSelect: (Long) -> Unit,
) {
    val start = DayMath.startOfWeek(anchor)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 7) {
            val date = start + i
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(date) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = DayMath.weekdayLabel(date).removePrefix("周"),
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            color = when {
                                date == anchor -> MochiTheme.colorScheme.primary
                                else -> Color.Transparent
                            },
                            shape = MochiTheme.shapes.full,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = DayMath.dayOfMonth(date).toString(),
                        style = MochiTheme.textStyles.subhead,
                        color = if (date == anchor) {
                            MochiTheme.colorScheme.onPrimary
                        } else if (date == today) {
                            MochiTheme.colorScheme.primary
                        } else {
                            MochiTheme.colorScheme.onSurface
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(modifier = Modifier.size(4.dp)) {
                    if (marks[date].orEmpty().isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(MochiTheme.colorScheme.primary, MochiTheme.shapes.full),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    selected: Boolean,
    today: Boolean,
    hasItems: Boolean,
    hasBlock: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(
                    color = if (selected) scheme.primary else Color.Transparent,
                    shape = MochiTheme.shapes.full,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = day.toString(),
                style = MochiTheme.textStyles.subhead,
                color = when {
                    selected -> scheme.onPrimary
                    today -> scheme.primary
                    else -> scheme.onSurface
                },
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (hasBlock) {
                Box(Modifier.size(4.dp).background(scheme.tertiary, MochiTheme.shapes.full))
            }
            if (hasItems) {
                Box(Modifier.size(4.dp).background(scheme.primary, MochiTheme.shapes.full))
            }
        }
    }
}

@Composable
private fun BlockRow(block: CalEvent, onClick: () -> Unit) {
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
                .width(4.dp)
                .height(34.dp)
                .background(scheme.tertiary, MochiTheme.shapes.full),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = block.title, style = MochiTheme.textStyles.body, maxLines = 1)
            Text(
                text = timeRange(block),
                style = MochiTheme.textStyles.footnote,
                color = scheme.onSurfaceVariant,
            )
        }
        DfBadge(text = "时间块", color = scheme.tertiary)
    }
}

@Composable
private fun EventRow(event: CalEvent, onClick: () -> Unit) {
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
                .width(4.dp)
                .height(34.dp)
                .background(scheme.primary, MochiTheme.shapes.full),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = event.title, style = MochiTheme.textStyles.body, maxLines = 1)
            Text(
                text = if (event.startMinute != null) {
                    timeRange(event)
                } else {
                    event.notes.ifBlank { "全天" }
                },
                style = MochiTheme.textStyles.footnote,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CountdownRow(event: CalEvent, today: Long, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    val diff = event.dateEpoch - today
    val badgeText = when {
        diff == 0L -> "就是今天"
        diff > 0 -> "D-$diff"
        else -> "已过 ${-diff} 天"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DfIcon(
            key = if (event.kind == EventKind.DDAY) IconKeys.TARGET else IconKeys.HEART,
            size = 18.dp,
            tint = if (event.kind == EventKind.DDAY) scheme.primary else scheme.tertiary,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = event.title, style = MochiTheme.textStyles.body, maxLines = 1)
            Text(
                text = DayMath.dateLabel(event.dateEpoch),
                style = MochiTheme.textStyles.footnote,
                color = scheme.onSurfaceVariant,
            )
        }
        DfBadge(
            text = badgeText,
            color = if (diff >= 0) scheme.primary else scheme.onSurfaceVariant,
        )
    }
}

private fun timeRange(event: CalEvent): String {
    val start = event.startMinute?.let { DayMath.minuteLabel(it) } ?: "--:--"
    val end = event.endMinute?.let { DayMath.minuteLabel(it) }
    return if (end != null) "$start – $end" else start
}

private fun shiftMonth(monthStart: Long, delta: Int): Long {
    val year = DayMath.yearOf(monthStart)
    val month = DayMath.monthOf(monthStart)
    var newMonth = month + delta
    var newYear = year
    if (newMonth < 1) {
        newMonth = 12
        newYear -= 1
    } else if (newMonth > 12) {
        newMonth = 1
        newYear += 1
    }
    return DayMath.epochDay(newYear, newMonth, 1)
}

@Composable
private fun EventEditorSheet(
    initial: CalEvent?,
    defaultDate: Long,
    onDismiss: () -> Unit,
    onSave: (CalEvent) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: EventKind.EVENT) }
    var date by remember { mutableStateOf(initial?.dateEpoch ?: defaultDate) }
    var startMinute by remember { mutableStateOf(initial?.startMinute) }
    var endMinute by remember { mutableStateOf(initial?.endMinute) }
    var showDatePicker by remember { mutableStateOf(false) }
    var timeTarget by remember { mutableStateOf(0) } // 0 不显示 1 开始 2 结束

    DfSheet(
        visible = true,
        onDismiss = onDismiss,
        title = if (initial == null) "新建" else "编辑",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            DfTextField(value = title, onValueChange = { title = it }, placeholder = "标题")
            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "备注（可选）",
                singleLine = false,
                maxLines = 3,
            )

            Spacer(Modifier.height(14.dp))
            DfSegmented(
                items = EventKind.entries.map { it.label },
                selectedIndex = EventKind.entries.indexOf(kind),
                onSelect = { kind = EventKind.entries[it] },
            )

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DfTonalButton(
                    text = DayMath.dateLabel(date),
                    onClick = { showDatePicker = !showDatePicker },
                )
                Spacer(Modifier.width(8.dp))
                DfTextButton(
                    text = "今天",
                    onClick = { date = DayMath.today() },
                )
            }
            if (showDatePicker) {
                Spacer(Modifier.height(8.dp))
                MochiDatePicker(
                    date = MochiDate(
                        DayMath.yearOf(date),
                        DayMath.monthOf(date),
                        DayMath.dayOfMonth(date),
                    ),
                    onDateChange = { picked ->
                        date = DayMath.epochDay(picked.year, picked.month, picked.day)
                    },
                )
            }

            if (kind == EventKind.EVENT || kind == EventKind.BLOCK) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DfTonalButton(
                        text = startMinute?.let { DayMath.minuteLabel(it) } ?: "开始时间",
                        onClick = { timeTarget = if (timeTarget == 1) 0 else 1 },
                    )
                    if (kind == EventKind.BLOCK) {
                        Spacer(Modifier.width(8.dp))
                        DfTonalButton(
                            text = endMinute?.let { DayMath.minuteLabel(it) } ?: "结束时间",
                            onClick = { timeTarget = if (timeTarget == 2) 0 else 2 },
                        )
                    }
                }
                if (timeTarget != 0) {
                    Spacer(Modifier.height(8.dp))
                    val minute = if (timeTarget == 1) startMinute else endMinute
                    MochiTimePicker(
                        time = minute?.let { MochiTime(it / 60, it % 60) } ?: MochiTime(9, 0),
                        onTimeChange = { picked ->
                            val value = picked.hour * 60 + picked.minute
                            if (timeTarget == 1) startMinute = value else endMinute = value
                        },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (onDelete != null) {
                    DfTextButton(text = "删除", onClick = onDelete, destructive = true)
                    Spacer(Modifier.weight(1f))
                }
                DfTextButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                DfTonalButton(
                    text = "保存",
                    enabled = title.isNotBlank(),
                    onClick = {
                        onSave(
                            CalEvent(
                                id = initial?.id ?: 0L,
                                title = title.trim(),
                                notes = notes.trim(),
                                dateEpoch = date,
                                startMinute = startMinute,
                                endMinute = endMinute,
                                kind = kind,
                                colorArgb = initial?.colorArgb,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            ),
                        )
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

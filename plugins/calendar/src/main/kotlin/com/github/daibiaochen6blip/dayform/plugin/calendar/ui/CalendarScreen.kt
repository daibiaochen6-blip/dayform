package com.github.daibiaochen6blip.dayform.plugin.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaKind
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfBadge
import com.github.daibiaochen6blip.dayform.core.ui.DfConfirmDialog
import com.github.daibiaochen6blip.dayform.core.ui.DfDot
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfFormPage
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfNote
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.TabNav
import com.github.daibiaochen6blip.dayform.core.ui.dfSection
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalEvent
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarRepository
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.EventKind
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

private const val ROUTE_EDIT = "calendar/edit/"

private fun editRoute(id: Long = 0L): String = "$ROUTE_EDIT$id"

@Composable
fun CalendarScreen(
    nav: TabNav,
    repository: CalendarRepository,
    agenda: AgendaService,
) {
    val route = nav.route
    if (route.startsWith(ROUTE_EDIT)) {
        EventEditorPage(
            nav = nav,
            repository = repository,
            agenda = agenda,
            eventId = route.removePrefix(ROUTE_EDIT).toLongOrNull() ?: 0L,
        )
    } else {
        CalendarMonthPage(nav = nav, repository = repository, agenda = agenda)
    }
}

/* ------------------------------------------------------------------ 月视图 */

@Composable
private fun CalendarMonthPage(
    nav: TabNav,
    repository: CalendarRepository,
    agenda: AgendaService,
) {
    val events by repository.items.collectAsState()
    val revision by agenda.revision.collectAsState()

    val today = DayMath.today()
    var selected by remember { mutableStateOf(today) }
    var monthAnchor by remember { mutableStateOf(today) }
    var showWeek by remember { mutableStateOf(false) }

    val dayEntries = remember(revision, selected) { agenda.entriesFor(selected) }
    val marks = remember(events, monthAnchor, revision) { markedDays(events, monthAnchor) }
    val countdowns = remember(events, revision) { upcomingCountdowns(events, today) }

    DfPage(
        title = "日历",
        actions = {
            DfIconButton(
                key = IconKeys.CALENDAR_ADD,
                contentDescription = "新建安排",
                onClick = { nav.push("$ROUTE_EDIT-new-date-$selected") },
            )
        },
    ) {
        item(key = "month-head") {
            MonthHeader(
                monthAnchor = monthAnchor,
                onShift = { delta -> monthAnchor = shiftMonth(monthAnchor, delta) },
                onToday = {
                    monthAnchor = today
                    selected = today
                },
            )
        }

        item(key = "month-grid") {
            if (showWeek) {
                WeekStrip(
                    anchor = selected,
                    selected = selected,
                    marks = marks,
                    onSelect = { selected = it },
                )
            } else {
                MonthGrid(
                    monthAnchor = monthAnchor,
                    selected = selected,
                    today = today,
                    marks = marks,
                    onSelect = { selected = it },
                )
            }
            Spacer(Modifier.height(8.dp))
            DfSegmented(
                items = listOf("月视图", "周视图"),
                selectedIndex = if (showWeek) 1 else 0,
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { showWeek = it == 1 },
            )
            Spacer(Modifier.height(12.dp))
        }

        // 当天：时间块与事件（可编辑）
        val blocks = dayEntries.filter { it.kind == AgendaKind.BLOCK || it.kind == AgendaKind.EVENT }
        val tasks = dayEntries.filter { it.kind == AgendaKind.TASK }

        if (blocks.isEmpty()) {
            item(key = "no-blocks") {
                DfEmpty(
                    title = "${DayMath.dateLabel(selected)}还没有安排",
                    message = "加一个事件或时间块，这一天就有形状了。",
                    iconKey = IconKeys.CALENDAR,
                    action = {
                        DfTextButton(
                            text = "新建安排",
                            onClick = { nav.push("$ROUTE_EDIT-new-date-$selected") },
                        )
                    },
                )
            }
        } else {
            dfSection(
                key = "day-blocks-$selected",
                header = "${DayMath.dateLabel(selected)} · ${DayMath.weekdayLabel(selected)}",
                footer = "时间块是占住的一段，事件是有开始时间的安排，两者在列表里用不同的标记区分。",
            ) {
                blocks.forEach { entry ->
                    row(key = "block-${entry.key}") {
                        AgendaRow(
                            entry = entry,
                            onClick = { nav.push(editRoute(entry.id)) },
                        )
                    }
                }
            }
        }

        // 当天的待办：只读引用，处理在任务页
        if (tasks.isNotEmpty()) {
            dfSection(
                key = "day-tasks-$selected",
                header = "这天的待办",
                footer = "任务在「任务」页处理，这里只是同一份数据的另一个视角。",
            ) {
                tasks.forEach { entry ->
                    row(key = "task-${entry.key}") {
                        DfRow(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            value = if (entry.done) "已完成" else null,
                            leadingKey = if (entry.done) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                            leadingTint = if (entry.done) {
                                MochiTheme.colorScheme.primary
                            } else {
                                MochiTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        if (countdowns.isNotEmpty()) {
            dfSection(
                key = "countdowns",
                header = "倒数与纪念",
            ) {
                countdowns.forEach { (event, days) ->
                    row(key = "countdown-${event.id}") {
                        DfRow(
                            title = event.title,
                            subtitle = DayMath.dateLabel(actualDate(event, today)),
                            value = when {
                                days == 0L -> "就是今天"
                                days > 0 -> "还有 $days 天"
                                else -> "已过 ${-days} 天"
                            },
                            leadingKey = if (event.kind == EventKind.ANNIVERSARY) IconKeys.HEART else IconKeys.FLAG,
                            leadingTint = if (event.kind == EventKind.ANNIVERSARY) {
                                MochiTheme.colorScheme.tertiary
                            } else {
                                MochiTheme.colorScheme.primary
                            },
                            onClick = { nav.push(editRoute(event.id)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(monthAnchor: Long, onShift: (Int) -> Unit, onToday: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = DayMath.monthLabel(monthAnchor),
            style = MochiTheme.textStyles.navTitle,
            modifier = Modifier.weight(1f),
        )
        DfTextButton(text = "今天", onClick = onToday)
        DfIconButton(
            key = IconKeys.CHEVRON_LEFT,
            contentDescription = "上个月",
            onClick = { onShift(-1) },
        )
        DfIconButton(
            key = IconKeys.CHEVRON_RIGHT,
            contentDescription = "下个月",
            onClick = { onShift(1) },
        )
    }
}

/**
 * 月历网格。
 *
 * 库的 MochiCalendar 没有"某天有安排"的标记接口，所以这里自绘一个月网格；
 * 尺寸沿用库的令牌（每格高度与选中圆直径），选中态、今天高亮、超范围淡化都照它的规则。
 */
@Composable
private fun MonthGrid(
    monthAnchor: Long,
    selected: Long,
    today: Long,
    marks: Set<Long>,
    onSelect: (Long) -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val firstCell = DayMath.startOfWeek(DayMath.startOfMonth(monthAnchor))
    val month = DayMath.monthOf(monthAnchor)

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            (1..7).forEach { day ->
                Text(
                    text = "周" + listOf("一", "二", "三", "四", "五", "六", "日")[day - 1],
                    style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
        }
        (0 until 6).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { index ->
                    val day = firstCell + week * 7L + index
                    val inMonth = DayMath.monthOf(day) == month
                    val isSelected = day == selected
                    val isToday = day == today
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable { onSelect(day) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) scheme.primary else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = DayMath.dayOfMonth(day).toString(),
                                style = MochiTheme.textStyles.body,
                                color = when {
                                    isSelected -> scheme.onPrimary
                                    !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    isToday -> scheme.primary
                                    else -> scheme.onSurface
                                },
                                maxLines = 1,
                            )
                        }
                        if (day in marks && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 5.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(
    anchor: Long,
    selected: Long,
    marks: Set<Long>,
    onSelect: (Long) -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val start = DayMath.startOfWeek(anchor)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        (0 until 7).forEach { index ->
            val day = start + index
            val isSelected = day == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(day) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = listOf("一", "二", "三", "四", "五", "六", "日")[index],
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) scheme.primary else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = DayMath.dayOfMonth(day).toString(),
                        style = MochiTheme.textStyles.body,
                        color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                    )
                }
                Spacer(Modifier.height(4.dp))
                DfDot(if (day in marks) scheme.primary else Color.Transparent, size = 4.dp)
            }
        }
    }
}

/** 一条安排：时间块用实心竖条，事件用空心点，靠形状区分而不只靠颜色。 */
@Composable
private fun AgendaRow(entry: AgendaEntry, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    val isBlock = entry.kind == AgendaKind.BLOCK
    val accent = if (isBlock) scheme.tertiary else scheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(if (isBlock) accent else accent.copy(alpha = 0.35f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MochiTheme.textStyles.body,
                maxLines = 1,
            )
            Text(
                text = timeRange(entry),
                style = MochiTheme.textStyles.footnote,
                color = scheme.onSurfaceVariant,
            )
        }
        DfBadge(text = entry.kind.label, color = accent)
    }
}

private fun timeRange(entry: AgendaEntry): String {
    val start = entry.timeMinute
    val end = entry.endMinute
    return when {
        start != null && end != null -> "${DayMath.minuteLabel(start)} – ${DayMath.minuteLabel(end)}"
        start != null -> DayMath.minuteLabel(start)
        else -> "全天"
    }
}

/* ------------------------------------------------------------------ 编辑（整页） */

@Composable
private fun EventEditorPage(
    nav: TabNav,
    repository: CalendarRepository,
    agenda: AgendaService,
    eventId: Long,
) {
    // 路由 calendar/edit/new-date-<epochDay> 表示"在某天新建"
    val newDate = nav.route.substringAfter("new-date-", "").toLongOrNull()
    val existing = remember(eventId) { repository.cached().firstOrNull { it.id == eventId } }
    val scope = rememberCoroutineScope()

    var kind by remember(eventId) {
        mutableStateOf(existing?.kind ?: EventKind.EVENT)
    }
    var title by remember(eventId) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(eventId) { mutableStateOf(existing?.notes.orEmpty()) }
    var date by remember(eventId) { mutableStateOf(existing?.dateEpoch ?: newDate ?: DayMath.today()) }
    var startMinute by remember(eventId) { mutableStateOf(existing?.startMinute ?: 9 * 60) }
    var endMinute by remember(eventId) { mutableStateOf(existing?.endMinute ?: 10 * 60) }
    var yearly by remember(eventId) { mutableStateOf(existing?.yearly ?: false) }
    var taskKey by remember(eventId) { mutableStateOf(existing?.taskKey) }
    var confirmDelete by remember { mutableStateOf(false) }

    val revision by agenda.revision.collectAsState()
    val tasks = remember(revision) { agenda.tasks() }

    DfFormPage(
        title = if (eventId == 0L) "新建安排" else "编辑安排",
        onBack = { nav.pop() },
        saveEnabled = title.isNotBlank(),
        onSave = {
            scope.launch {
                repository.save(
                    CalEvent(
                        id = existing?.id ?: 0,
                        title = title.trim(),
                        notes = notes,
                        dateEpoch = date,
                        startMinute = if (kind.timed) startMinute else null,
                        endMinute = if (kind.timed) endMinute else null,
                        kind = kind,
                        colorArgb = existing?.colorArgb,
                        taskSource = taskKey?.substringBeforeLast(':')?.takeIf { taskKey != null },
                        taskId = taskKey?.substringAfterLast(':')?.toLongOrNull(),
                        yearly = yearly,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                agenda.notifyChanged()
                nav.pop()
            }
        },
    ) {
        dfSection(
            key = "kind",
            header = "类型",
            footer = when (kind) {
                EventKind.BLOCK -> "时间块表示一段被占住的时间，在日历里用实心竖条标记。"
                EventKind.EVENT -> "事件是有开始时间的安排，用空心点标记。"
                EventKind.DDAY -> "倒数日只记日期，不占时段，按天倒着数。"
                EventKind.ANNIVERSARY -> "纪念日只记日期，可以每年重复出现。"
            },
        ) {
            row(key = "kind-seg") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    DfSegmented(
                        items = EventKind.entries.map { it.label },
                        selectedIndex = EventKind.entries.indexOf(kind),
                        onSelect = { index ->
                            kind = EventKind.entries[index]
                            if (kind.recurringYearly) yearly = true
                        },
                    )
                }
            }
        }

        dfSection(key = "basic") {
            row(key = "title") {
                MochiListTextFieldRow(
                    value = title,
                    onValueChange = { title = it },
                    label = "标题",
                    placeholder = "要安排什么",
                )
            }
            row(key = "notes") {
                MochiListTextFieldRow(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "备注",
                    placeholder = "可留空",
                    singleLine = false,
                    maxLines = 3,
                )
            }
        }

        dfSection(key = "when", header = "时间") {
            row(key = "date-picker") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                    MochiDatePicker(
                        date = date.toMochiDate(),
                        onDateChange = { date = DayMath.epochDay(it.year, it.month, it.day) },
                    )
                }
            }
            if (kind.timed) {
                row(key = "start") {
                    DfRow(
                        title = "开始",
                        value = DayMath.minuteLabel(startMinute),
                        leadingKey = IconKeys.CLOCK,
                    )
                }
                row(key = "start-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        MochiTimePicker(
                            time = MochiTime(startMinute / 60, startMinute % 60),
                            onTimeChange = { startMinute = it.hour * 60 + it.minute },
                        )
                    }
                }
                row(key = "end") {
                    DfRow(
                        title = "结束",
                        value = DayMath.minuteLabel(endMinute),
                        leadingKey = IconKeys.CLOCK,
                    )
                }
                row(key = "end-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        MochiTimePicker(
                            time = MochiTime(endMinute / 60, endMinute % 60),
                            onTimeChange = { endMinute = it.hour * 60 + it.minute },
                        )
                    }
                }
            }
            row(key = "yearly") {
                DfRow(
                    title = "每年重复",
                    subtitle = "到每年的这一天自动出现",
                    trailing = { MochiSwitch(checked = yearly, onCheckedChange = { yearly = it }) },
                )
            }
        }

        dfSection(
            key = "task-link",
            header = "关联任务",
            footer = "关联的是任务本身，任务改名这里会跟着变；任务删掉后这里会显示没有关联。",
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
        }

        if (eventId != 0L) {
            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfTextButton(
                        text = "删除这条安排",
                        destructive = true,
                        onClick = { confirmDelete = true },
                    )
                    Spacer(Modifier.height(6.dp))
                    DfNote("只删这一条安排，关联的任务不受影响。")
                }
            }
        }
    }

    if (confirmDelete) {
        DfConfirmDialog(
            visible = true,
            title = "删除「${existing?.title.orEmpty()}」？",
            message = "这条安排会被永久删除，无法恢复。",
            confirmLabel = "永久删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    repository.delete(eventId)
                    agenda.notifyChanged()
                    nav.pop()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/* ------------------------------------------------------------------ 计算 */

private fun Long.toMochiDate(): MochiDate {
    val (y, m, d) = DayMath.civil(this)
    return MochiDate(y, m, d)
}

private fun shiftMonth(anchor: Long, delta: Int): Long {
    val (y, m, _) = DayMath.civil(anchor)
    var year = y
    var month = m + delta
    if (month < 1) {
        month = 12
        year--
    } else if (month > 12) {
        month = 1
        year++
    }
    return DayMath.epochDay(year, month, 1)
}

/** 当前月里有安排的日期（含每年重复的纪念日） */
private fun markedDays(events: List<CalEvent>, monthAnchor: Long): Set<Long> {
    val first = DayMath.startOfMonth(monthAnchor)
    val days = DayMath.daysInMonth(DayMath.yearOf(monthAnchor), DayMath.monthOf(monthAnchor))
    val last = first + days - 1
    val marks = mutableSetOf<Long>()
    events.forEach { event ->
        if (event.dateEpoch in first..last) marks += event.dateEpoch
        if (event.yearly) {
            val (_, month, day) = DayMath.civil(event.dateEpoch)
            if (month == DayMath.monthOf(monthAnchor)) {
                val candidate = DayMath.epochDay(DayMath.yearOf(monthAnchor), month, day)
                if (candidate in first..last) marks += candidate
            }
        }
    }
    return marks
}

/** 最近的倒数日与纪念日（按距今绝对天数排序，取前 5 个） */
private fun upcomingCountdowns(events: List<CalEvent>, today: Long): List<Pair<CalEvent, Long>> =
    events
        .filter { it.kind == EventKind.DDAY || it.kind == EventKind.ANNIVERSARY }
        .map { event -> event to (actualDate(event, today) - today) }
        .sortedBy { kotlin.math.abs(it.second) }
        .take(5)

/** 每年重复的纪念日按"今年那一天"算，还没到就按今年的，已过就按明年的。 */
private fun actualDate(event: CalEvent, today: Long): Long {
    if (!event.yearly) return event.dateEpoch
    val (_, month, day) = DayMath.civil(event.dateEpoch)
    val thisYear = DayMath.epochDay(DayMath.yearOf(today), month, day)
    return if (thisYear >= today) thisYear else DayMath.epochDay(DayMath.yearOf(today) + 1, month, day)
}

package com.github.daibiaochen6blip.dayform.plugin.growth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfBarChart
import com.github.daibiaochen6blip.dayform.core.ui.DfConfirmDialog
import com.github.daibiaochen6blip.dayform.core.ui.DfDot
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfFormPage
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfNote
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfProgressBar
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfStat
import com.github.daibiaochen6blip.dayform.core.ui.DfStatStrip
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.TabNav
import com.github.daibiaochen6blip.dayform.core.ui.dfSection
import com.github.daibiaochen6blip.dayform.plugin.growth.data.FocusSession
import com.github.daibiaochen6blip.dayform.plugin.growth.data.Goal
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GoalStatus
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthRepository
import com.github.daibiaochen6blip.dayform.plugin.growth.data.Habit
import com.github.daibiaochen6blip.dayform.plugin.growth.data.checkInRate
import com.github.daibiaochen6blip.dayform.plugin.growth.data.checkInsBetween
import com.github.daibiaochen6blip.dayform.plugin.growth.data.focusMinutesBetween
import com.github.daibiaochen6blip.dayform.plugin.growth.data.streakOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.theme.MochiTheme

private const val ROUTE_HABIT = "growth/habit/"
private const val ROUTE_GOAL = "growth/goal/"

private enum class Range(val label: String) {
    DAY("今天"),
    WEEK("本周"),
    MONTH("本月"),
}

@Composable
fun GrowthScreen(nav: TabNav, repository: GrowthRepository) {
    when {
        nav.route.startsWith(ROUTE_HABIT) -> HabitEditorPage(
            nav = nav,
            repository = repository,
            habitId = nav.route.removePrefix(ROUTE_HABIT).toLongOrNull() ?: 0L,
        )

        nav.route.startsWith(ROUTE_GOAL) -> GoalEditorPage(
            nav = nav,
            repository = repository,
            goalId = nav.route.removePrefix(ROUTE_GOAL).toLongOrNull() ?: 0L,
        )

        else -> GrowthOverview(nav = nav, repository = repository)
    }
}

/* ------------------------------------------------------------------ 概览 */

@Composable
private fun GrowthOverview(nav: TabNav, repository: GrowthRepository) {
    val data by repository.data.collectAsState()
    val scope = rememberCoroutineScope()
    val today = DayMath.today()

    var range by remember { mutableStateOf(Range.WEEK) }

    val from = when (range) {
        Range.DAY -> today
        Range.WEEK -> DayMath.startOfWeek(today)
        Range.MONTH -> DayMath.startOfMonth(today)
    }

    val focusMinutes = data.focusMinutesBetween(from, today)
    val habitRate = data.habits
        .takeIf { it.isNotEmpty() }
        ?.map { data.checkInRate(it, from, today) }
        ?.average()
        ?.toFloat() ?: 0f

    DfPage(
        title = "成长",
        actions = {
            DfIconButton(
                key = IconKeys.HEART,
                contentDescription = "新建习惯",
                onClick = { nav.push("${ROUTE_HABIT}0") },
            )
            DfIconButton(
                key = IconKeys.TARGET,
                contentDescription = "新建目标",
                onClick = { nav.push("${ROUTE_GOAL}0") },
            )
        },
    ) {
        item(key = "range") {
            DfSegmented(
                items = Range.entries.map { it.label },
                selectedIndex = Range.entries.indexOf(range),
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { range = Range.entries[it] },
            )
            Spacer(Modifier.height(12.dp))
        }

        item(key = "stats") {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                DfStatStrip {
                    DfStat(
                        label = "习惯完成",
                        value = "${(habitRate * 100).toInt()}%",
                        caption = when (range) {
                            Range.DAY -> "今天已完成的习惯"
                            Range.WEEK -> "本周目标完成情况"
                            Range.MONTH -> "本月目标完成情况"
                        },
                    )
                    DfStat(
                        label = "专注",
                        value = "$focusMinutes",
                        caption = "分钟",
                        accent = MochiTheme.colorScheme.tertiary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                DfProgressBar(progress = habitRate, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(16.dp))
            }
        }

        // 番茄钟
        item(key = "pomodoro") {
            PomodoroPanel(
                onFinished = { minutes, label ->
                    scope.launch { repository.addFocusSession(minutes, label) }
                },
            )
        }

        // 习惯
        if (data.habits.isEmpty()) {
            item(key = "habits-empty") {
                DfEmpty(
                    title = "还没有习惯",
                    message = "加一个想坚持的习惯，之后每天打一次卡。",
                    iconKey = IconKeys.HEART,
                    action = { DfTextButton(text = "新建习惯", onClick = { nav.push("${ROUTE_HABIT}0") }) },
                )
            }
        } else {
            dfSection(
                key = "habits",
                header = "习惯",
                footer = "点圆点打卡；长按没有，点名字进去可以改目标和看历史。",
            ) {
                data.habits.forEach { habit ->
                    row(key = "habit-${habit.id}") {
                        HabitRow(
                            habit = habit,
                            checkIns = data.checkIns[habit.id].orEmpty(),
                            streak = data.streakOf(habit.id, today),
                            weekCount = data.checkInsBetween(habit.id, DayMath.startOfWeek(today), today),
                            onClick = { nav.push("$ROUTE_HABIT${habit.id}") },
                            onToggleDay = { day ->
                                scope.launch { repository.toggleCheckIn(habit.id, day) }
                            },
                        )
                    }
                }
            }
        }

        // 近 7 天专注
        item(key = "focus-chart") {
            FocusChart(sessions = data.focusSessions, today = today)
        }

        // 目标
        if (data.goals.isNotEmpty()) {
            dfSection(
                key = "goals",
                header = "目标",
                footer = "进度到 100% 会自动标记完成；放弃的目标会留在列表里，不再催你。",
            ) {
                data.goals.forEach { goal ->
                    row(key = "goal-${goal.id}") {
                        GoalRow(
                            goal = goal,
                            onClick = { nav.push("$ROUTE_GOAL${goal.id}") },
                            onAdvance = { delta -> scope.launch { repository.advanceGoal(goal.id, delta) } },
                        )
                    }
                }
            }
        } else {
            item(key = "goals-empty") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfNote("还没有目标。目标有期限，也会完成，而不是一直挂在那里。")
                    Spacer(Modifier.height(6.dp))
                    DfTextButton(text = "新建目标", onClick = { nav.push("${ROUTE_GOAL}0") })
                }
            }
        }
    }
}

@Composable
private fun HabitRow(
    habit: Habit,
    checkIns: Set<Long>,
    streak: Int,
    weekCount: Int,
    onClick: () -> Unit,
    onToggleDay: (Long) -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val accent = Color(habit.colorArgb)
    val today = DayMath.today()
    val start = DayMath.startOfWeek(today)

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DfDot(color = accent, size = 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(text = habit.name, style = MochiTheme.textStyles.body, maxLines = 1)
                Text(
                    text = buildString {
                        append(habit.targetLabel)
                        if (streak > 0) append(" · 连续 $streak 天")
                        if (habit.timesPerWeek > 0) append(" · 本周 $weekCount/${habit.timesPerWeek}")
                    },
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            DfIcon(
                key = IconKeys.CHEVRON_RIGHT,
                size = 14.dp,
                tint = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0 until 7).forEach { offset ->
                val day = start + offset
                val on = day in checkIns
                val isToday = day == today
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                on -> accent
                                else -> scheme.onSurfaceVariant.copy(alpha = 0.10f)
                            },
                        )
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = listOf("一", "二", "三", "四", "五", "六", "日")[offset],
                        style = MochiTheme.textStyles.footnote,
                        color = when {
                            on -> Color.White
                            isToday -> scheme.primary
                            else -> scheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        modifier = Modifier.clip(CircleShape),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // 点整行进去看详情；勾选当天的快捷入口单独给一个可点的圆点区
            DfTextButton(
                text = if (today in checkIns) "取消今天的打卡" else "今天打卡",
                onClick = { onToggleDay(today) },
            )
            DfTextButton(text = "查看", onClick = onClick)
        }
    }
}

@Composable
private fun GoalRow(goal: Goal, onClick: () -> Unit, onAdvance: (Float) -> Unit) {
    val scheme = MochiTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = goal.title, style = MochiTheme.textStyles.body, maxLines = 1)
                Text(
                    text = buildString {
                        append("${formatAmount(goal.progress)} / ${formatAmount(goal.target)} ${goal.unit}")
                        goal.dueDate?.let { append(" · ${DayMath.relativeLabel(it)}") }
                        append(" · ${goal.status.label}")
                    },
                    style = MochiTheme.textStyles.footnote,
                    color = when (goal.status) {
                        GoalStatus.DONE -> scheme.primary
                        GoalStatus.ARCHIVED -> scheme.onSurfaceVariant
                        GoalStatus.ACTIVE -> scheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        DfProgressBar(
            progress = goal.ratio,
            color = when (goal.status) {
                GoalStatus.DONE -> scheme.primary
                GoalStatus.ARCHIVED -> scheme.onSurfaceVariant
                GoalStatus.ACTIVE -> scheme.tertiary
            },
        )
        if (goal.status == GoalStatus.ACTIVE) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DfTextButton(text = "+1", onClick = { onAdvance(1f) })
                DfTextButton(text = "+5", onClick = { onAdvance(5f) })
                Spacer(Modifier.weight(1f))
                DfTextButton(text = "详情", onClick = onClick)
            }
        } else {
            Spacer(Modifier.height(6.dp))
            DfTextButton(text = "详情", onClick = onClick)
        }
    }
}

@Composable
private fun FocusChart(sessions: List<FocusSession>, today: Long) {
    val start = DayMath.startOfWeek(today)
    val values = (0 until 7).map { offset ->
        val day = start + offset
        sessions.filter { DayMath.fromMillis(it.startedAt) == day }.sumOf { it.minutes }.toFloat()
    }
    val total = values.sum().toInt()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "本周专注 $total 分钟",
            style = MochiTheme.textStyles.navTitle,
        )
        Spacer(Modifier.height(12.dp))
        DfBarChart(
            values = values,
            labels = (0 until 7).map { listOf("一", "二", "三", "四", "五", "六", "日")[it] },
        )
    }
}

/* ------------------------------------------------------------------ 番茄钟 */

@Composable
private fun PomodoroPanel(onFinished: (Int, String) -> Unit) {
    val scheme = MochiTheme.colorScheme
    var totalMinutes by remember { mutableIntStateOf(25) }
    var remaining by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000)
            remaining -= 1
        }
        if (remaining == 0) {
            running = false
            onFinished(totalMinutes, "番茄钟")
            remaining = totalMinutes * 60
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = "番茄钟",
            style = MochiTheme.textStyles.navTitle,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "%02d:%02d".format(remaining / 60, remaining % 60),
            style = MochiTheme.textStyles.largeTitle,
            color = if (running) scheme.primary else scheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45).forEach { minutes ->
                val selected = totalMinutes == minutes
                DfIconButton(
                    key = if (selected) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                    contentDescription = "$minutes 分钟",
                    filled = selected,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    onClick = {
                        if (!running) {
                            totalMinutes = minutes
                            remaining = minutes * 60
                        }
                    },
                )
                Text(
                    text = "$minutes",
                    style = MochiTheme.textStyles.footnote,
                    color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Spacer(Modifier.weight(1f))
            DfIconButton(
                key = if (running) IconKeys.PAUSE else IconKeys.PLAY,
                contentDescription = if (running) "暂停" else "开始",
                onClick = { running = !running },
            )
            DfIconButton(
                key = IconKeys.RESET,
                contentDescription = "重来",
                onClick = {
                    running = false
                    remaining = totalMinutes * 60
                },
            )
        }
    }
}

/* ------------------------------------------------------------------ 习惯编辑 */

@Composable
private fun HabitEditorPage(nav: TabNav, repository: GrowthRepository, habitId: Long) {
    val data by repository.data.collectAsState()
    val existing = remember(habitId) { data.habits.firstOrNull { it.id == habitId } }
    val scope = rememberCoroutineScope()

    var name by remember(habitId) { mutableStateOf(existing?.name.orEmpty()) }
    var timesPerWeek by remember(habitId) { mutableStateOf(existing?.timesPerWeek ?: 0) }
    var unit by remember(habitId) { mutableStateOf(existing?.unit ?: "次") }
    var note by remember(habitId) { mutableStateOf(existing?.note.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    DfFormPage(
        title = if (habitId == 0L) "新建习惯" else "习惯",
        onBack = { nav.pop() },
        saveEnabled = name.isNotBlank(),
        onSave = {
            scope.launch {
                repository.saveHabit(
                    Habit(
                        id = existing?.id ?: 0,
                        name = name.trim(),
                        colorArgb = existing?.colorArgb ?: DefaultHabitColors.random(),
                        timesPerWeek = timesPerWeek,
                        unit = unit,
                        note = note,
                        createdDay = existing?.createdDay ?: DayMath.today(),
                    ),
                )
                nav.pop()
            }
        },
    ) {
        dfSection(key = "basic") {
            row(key = "name") {
                MochiListTextFieldRow(
                    value = name,
                    onValueChange = { name = it },
                    label = "名称",
                    placeholder = "例如：读 20 页书",
                )
            }
            row(key = "unit") {
                MochiListTextFieldRow(
                    value = unit,
                    onValueChange = { unit = it },
                    label = "单位",
                    placeholder = "次",
                )
            }
            row(key = "note") {
                MochiListTextFieldRow(
                    value = note,
                    onValueChange = { note = it },
                    label = "备注",
                    placeholder = "为什么想坚持它（可留空）",
                    singleLine = false,
                    maxLines = 3,
                )
            }
        }

        dfSection(
            key = "target",
            header = "目标",
            footer = "设成每周几次，成长页的完成率就按它算；设 0 表示只要每天做过就算完成。",
        ) {
            row(key = "times") {
                MochiListPickerRow(
                    title = "每周几次",
                    options = persistentListOf("不设次数", "1 次", "2 次", "3 次", "4 次", "5 次", "6 次", "7 次"),
                    selectedIndex = timesPerWeek.coerceIn(0, 7),
                    onSelect = { timesPerWeek = it },
                )
            }
        }

        if (habitId != 0L) {
            item(key = "heatmap") {
                HabitHeatmap(
                    checkIns = data.checkIns[habitId].orEmpty(),
                    today = DayMath.today(),
                )
            }
        }

        if (habitId != 0L) {
            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfTextButton(
                        text = "删除这个习惯",
                        destructive = true,
                        onClick = { confirmDelete = true },
                    )
                    Spacer(Modifier.height(6.dp))
                    DfNote("连同它的打卡记录一起删除，无法恢复。")
                }
            }
        }
    }

    if (confirmDelete) {
        DfConfirmDialog(
            visible = true,
            title = "删除「${existing?.name.orEmpty()}」？",
            message = "这个习惯和它的全部打卡记录都会被永久删除。",
            confirmLabel = "永久删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    repository.deleteHabit(habitId)
                    nav.pop()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** 近 28 天打卡热力图 */
@Composable
private fun HabitHeatmap(checkIns: Set<Long>, today: Long) {
    val scheme = MochiTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(text = "最近 28 天", style = MochiTheme.textStyles.navTitle)
        Spacer(Modifier.height(10.dp))
        (0 until 4).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { index ->
                    val day = today - 27 + week * 7 + index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (day in checkIns) {
                                    scheme.primary
                                } else {
                                    scheme.onSurfaceVariant.copy(alpha = 0.12f)
                                },
                            ),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = "共 ${checkIns.count { it > today - 28 }} 天完成",
            style = MochiTheme.textStyles.footnote,
            color = scheme.onSurfaceVariant,
        )
    }
}

/* ------------------------------------------------------------------ 目标编辑 */

@Composable
private fun GoalEditorPage(nav: TabNav, repository: GrowthRepository, goalId: Long) {
    val data by repository.data.collectAsState()
    val existing = remember(goalId) { data.goals.firstOrNull { it.id == goalId } }
    val scope = rememberCoroutineScope()

    var title by remember(goalId) { mutableStateOf(existing?.title.orEmpty()) }
    var targetText by remember(goalId) { mutableStateOf(formatAmount(existing?.target ?: 10f)) }
    var unit by remember(goalId) { mutableStateOf(existing?.unit.orEmpty()) }
    var dueDate by remember(goalId) { mutableStateOf(existing?.dueDate) }
    var showDatePicker by remember(goalId) { mutableStateOf(existing?.dueDate != null) }
    var confirmDelete by remember { mutableStateOf(false) }

    DfFormPage(
        title = if (goalId == 0L) "新建目标" else "目标",
        onBack = { nav.pop() },
        saveEnabled = title.isNotBlank() && targetText.toFloatOrNull() != null,
        onSave = {
            scope.launch {
                repository.saveGoal(
                    Goal(
                        id = existing?.id ?: 0,
                        title = title.trim(),
                        progress = existing?.progress ?: 0f,
                        target = targetText.toFloatOrNull() ?: 1f,
                        unit = unit,
                        dueDate = dueDate,
                        status = existing?.status ?: GoalStatus.ACTIVE,
                        note = existing?.note.orEmpty(),
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    ),
                )
                nav.pop()
            }
        },
    ) {
        dfSection(key = "basic") {
            row(key = "title") {
                MochiListTextFieldRow(
                    value = title,
                    onValueChange = { title = it },
                    label = "目标",
                    placeholder = "例如：读完 12 本书",
                )
            }
            row(key = "target") {
                MochiListTextFieldRow(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = "总量",
                    placeholder = "12",
                )
            }
            row(key = "unit") {
                MochiListTextFieldRow(
                    value = unit,
                    onValueChange = { unit = it },
                    label = "单位",
                    placeholder = "本",
                )
            }
        }

        dfSection(
            key = "deadline",
            header = "期限",
            footer = if (dueDate == null) "没有期限的目标容易一直挂着，建议设一个。" else null,
        ) {
            row(key = "due") {
                DfRow(
                    title = "截止日期",
                    value = dueDate?.let { DayMath.dateLabel(it) } ?: "不设期限",
                    chevron = true,
                    onClick = { showDatePicker = !showDatePicker },
                )
            }
            if (showDatePicker) {
                row(key = "due-picker") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                        MochiDatePicker(
                            date = (dueDate ?: DayMath.today()).toMochiDate(),
                            onDateChange = { dueDate = DayMath.epochDay(it.year, it.month, it.day) },
                        )
                    }
                }
                row(key = "due-clear") {
                    DfRow(
                        title = "清除期限",
                        leadingKey = IconKeys.DISMISS,
                        onClick = {
                            dueDate = null
                            showDatePicker = false
                        },
                    )
                }
            }
        }

        if (goalId != 0L && existing != null) {
            dfSection(key = "status", header = "状态") {
                row(key = "status-done") {
                    DfRow(
                        title = "标记为已完成",
                        checked = existing.status == GoalStatus.DONE,
                        onClick = {
                            scope.launch {
                                repository.setGoalStatus(
                                    goalId,
                                    if (existing.status == GoalStatus.DONE) {
                                        GoalStatus.ACTIVE
                                    } else {
                                        GoalStatus.DONE
                                    },
                                )
                            }
                        },
                    )
                }
                row(key = "status-archived") {
                    DfRow(
                        title = "放弃这个目标",
                        subtitle = "会留在列表里，不再催你",
                        checked = existing.status == GoalStatus.ARCHIVED,
                        onClick = {
                            scope.launch {
                                repository.setGoalStatus(
                                    goalId,
                                    if (existing.status == GoalStatus.ARCHIVED) {
                                        GoalStatus.ACTIVE
                                    } else {
                                        GoalStatus.ARCHIVED
                                    },
                                )
                            }
                        },
                    )
                }
            }

            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    DfTextButton(
                        text = "删除这个目标",
                        destructive = true,
                        onClick = { confirmDelete = true },
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        DfConfirmDialog(
            visible = true,
            title = "删除「${existing?.title.orEmpty()}」？",
            message = "这个目标会被永久删除，进度记录一起消失。",
            confirmLabel = "永久删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    repository.deleteGoal(goalId)
                    nav.pop()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/* ------------------------------------------------------------------ 工具 */

private fun Long.toMochiDate(): MochiDate {
    val (y, m, d) = DayMath.civil(this)
    return MochiDate(y, m, d)
}

private fun formatAmount(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else "%.1f".format(value)

/** 新习惯的默认色：避开极亮和极暗，保证在白底和深色底上都看得清 */
private val DefaultHabitColors = listOf(
    0xFF2E6B5E,
    0xFF3A6EA5,
    0xFF7B5EA7,
    0xFFB4635A,
    0xFF4F7A5A,
    0xFF9A4E63,
)

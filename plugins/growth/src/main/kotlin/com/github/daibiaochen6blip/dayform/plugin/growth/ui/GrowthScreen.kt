package com.github.daibiaochen6blip.dayform.plugin.growth.ui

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.time.DayMath
import com.github.daibiaochen6blip.dayform.core.ui.DfBadge
import com.github.daibiaochen6blip.dayform.core.ui.DfBarChart
import com.github.daibiaochen6blip.dayform.core.ui.DfCard
import com.github.daibiaochen6blip.dayform.core.ui.DfDivider
import com.github.daibiaochen6blip.dayform.core.ui.DfEmpty
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfPage
import com.github.daibiaochen6blip.dayform.core.ui.DfProgressBar
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfSheet
import com.github.daibiaochen6blip.dayform.core.ui.DfStat
import com.github.daibiaochen6blip.dayform.core.ui.DfTextField
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import com.github.daibiaochen6blip.dayform.core.ui.DfTonalButton
import com.github.daibiaochen6blip.dayform.plugin.growth.data.Goal
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthRepository
import com.github.daibiaochen6blip.dayform.plugin.growth.data.Habit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

private val HabitColors = listOf(0xFF2E6B5E, 0xFF1F5F8B, 0xFF6B4E9B, 0xFFB4552D, 0xFF2D7B4F)
private val PomodoroChoices = listOf(15, 25, 45)

/**
 * 成长页：日/周/月统计、任务完成率、习惯打卡与连续天数、番茄钟与专注时长、目标进度。
 */
@Composable
fun GrowthScreen(repository: GrowthRepository, agenda: AgendaService) {
    val scope = rememberCoroutineScope()
    val data by repository.data.collectAsState()
    val today = remember { DayMath.today() }

    var rangeIndex by remember { mutableIntStateOf(1) }
    var addHabitOpen by remember { mutableStateOf(false) }
    var addGoalOpen by remember { mutableStateOf(false) }

    var pomodoroMinutes by remember { mutableIntStateOf(25) }
    var remaining by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { repository.refresh() }

    LaunchedEffect(running, remaining) {
        if (running && remaining > 0) {
            delay(1000)
            remaining -= 1
            if (remaining == 0) {
                running = false
                repository.addFocusSession(pomodoroMinutes, "番茄钟")
                remaining = pomodoroMinutes * 60
            }
        }
    }

    val from: Long = when (rangeIndex) {
        0 -> today
        1 -> DayMath.startOfWeek(today)
        else -> DayMath.startOfMonth(today)
    }
    val to: Long = when (rangeIndex) {
        0 -> today
        1 -> DayMath.startOfWeek(today) + 6
        else -> {
            val (y, m, _) = DayMath.civil(today)
            DayMath.epochDay(y, m, DayMath.daysInMonth(y, m))
        }
    }
    val rangeLabel = when (rangeIndex) {
        0 -> "今天"
        1 -> "本周"
        else -> "本月"
    }

    val stats = agenda.stats(from, to)
    val focusMinutes = remember(data.focusSessions, from, to) {
        data.focusSessions
            .filter { DayMath.fromMillis(it.startedAt) in from..to }
            .sumOf { it.minutes }
    }
    val bestStreak = data.habits.maxOfOrNull { streakOf(data.checkIns[it.id].orEmpty(), today) } ?: 0

    DfPage(
        title = "成长",
        subtitle = "${rangeLabel}的进展",
        actions = {
            DfIconButton(
                key = IconKeys.ADD,
                contentDescription = "新建习惯",
                onClick = { addHabitOpen = true },
            )
        },
    ) {
        item {
            DfSegmented(
                items = listOf("日", "周", "月"),
                selectedIndex = rangeIndex,
                onSelect = { rangeIndex = it },
            )
        }

        item {
            Spacer(Modifier.height(14.dp))
            DfCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DfStat(
                        label = "任务完成率",
                        value = "${(stats.rate * 100).toInt()}%",
                        caption = "${stats.done} / ${stats.total} 件",
                        modifier = Modifier.weight(1f),
                    )
                    DfStat(
                        label = "专注时长",
                        value = "$focusMinutes",
                        caption = "分钟",
                        accent = MochiTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    DfStat(
                        label = "连续打卡",
                        value = "$bestStreak",
                        caption = "天",
                        accent = MochiTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                DfProgressBar(progress = stats.rate)
            }
        }

        // -------- 番茄钟 --------
        item { SectionLabel("番茄钟") }
        item {
            DfCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatClock(remaining),
                            style = MochiTheme.textStyles.largeTitle,
                            color = MochiTheme.colorScheme.primary,
                        )
                        Text(
                            text = when {
                                running -> "专注中，别切走太久"
                                remaining == pomodoroMinutes * 60 -> "$pomodoroMinutes 分钟一轮"
                                else -> "已暂停"
                            },
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DfIconButton(
                        key = if (running) IconKeys.PAUSE else IconKeys.PLAY,
                        contentDescription = if (running) "暂停" else "开始",
                        filled = true,
                        tint = MochiTheme.colorScheme.primary,
                        onClick = { running = !running },
                    )
                    Spacer(Modifier.width(8.dp))
                    DfIconButton(
                        key = IconKeys.RESET,
                        contentDescription = "结束并记录",
                        onClick = {
                            val elapsed = pomodoroMinutes * 60 - remaining
                            running = false
                            remaining = pomodoroMinutes * 60
                            if (elapsed >= 60) {
                                scope.launch {
                                    repository.addFocusSession(elapsed / 60, "番茄钟")
                                }
                            }
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PomodoroChoices.forEach { minutes ->
                        DfTonalButton(
                            text = "$minutes 分钟",
                            enabled = !running,
                            onClick = {
                                pomodoroMinutes = minutes
                                remaining = minutes * 60
                            },
                        )
                    }
                }
            }
        }

        // -------- 习惯 --------
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("习惯打卡", Modifier.weight(1f))
                DfTextButton(text = "添加", onClick = { addHabitOpen = true })
            }
        }
        if (data.habits.isEmpty()) {
            item {
                DfCard {
                    DfEmpty(
                        title = "还没有习惯",
                        message = "先加一个想坚持的小习惯，比如读书 10 分钟",
                        iconKey = IconKeys.CHECK_CIRCLE,
                    )
                }
            }
        } else {
            item {
                DfCard(padding = PaddingValues(vertical = 4.dp)) {
                    data.habits.forEachIndexed { index, habit ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        HabitRow(
                            habit = habit,
                            checked = data.checkIns[habit.id].orEmpty(),
                            today = today,
                            onToggle = { day ->
                                scope.launch { repository.toggleCheckIn(habit.id, day) }
                            },
                            onDelete = { scope.launch { repository.deleteHabit(habit.id) } },
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                DfCard {
                    Text(
                        text = "最近 28 天",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    HabitHeatmap(
                        habits = data.habits,
                        checkIns = data.checkIns,
                        today = today,
                    )
                }
            }
        }

        // -------- 专注统计 --------
        item { SectionLabel("专注统计") }
        item {
            DfCard {
                val days = (6 downTo 0).map { today - it }
                val values = days.map { day ->
                    data.focusSessions
                        .filter { DayMath.fromMillis(it.startedAt) == day }
                        .sumOf { it.minutes }
                        .toFloat()
                }
                if (values.all { it == 0f }) {
                    DfEmpty(
                        title = "本周还没有专注记录",
                        message = "用上面的番茄钟专注一轮就会记进来",
                        iconKey = IconKeys.TIMER,
                    )
                } else {
                    DfBarChart(
                        values = values,
                        labels = days.map { DayMath.weekdayLabel(it).removePrefix("周") },
                    )
                }
            }
        }

        // -------- 目标 --------
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("目标", Modifier.weight(1f))
                DfTextButton(text = "添加", onClick = { addGoalOpen = true })
            }
        }
        item {
            DfCard(padding = PaddingValues(vertical = 4.dp)) {
                if (data.goals.isEmpty()) {
                    DfEmpty(
                        title = "还没有目标",
                        message = "给这个月定一个能计数的目标",
                        iconKey = IconKeys.TARGET,
                    )
                } else {
                    data.goals.forEachIndexed { index, goal ->
                        if (index > 0) DfDivider(startInset = 16.dp)
                        GoalRow(
                            goal = goal,
                            onStep = { delta ->
                                scope.launch {
                                    repository.updateGoalProgress(goal.id, goal.progress + delta)
                                }
                            },
                            onDelete = { scope.launch { repository.deleteGoal(goal.id) } },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (addHabitOpen) {
        AddHabitSheet(
            onDismiss = { addHabitOpen = false },
            onSave = { name, color ->
                scope.launch { repository.addHabit(name, color) }
                addHabitOpen = false
            },
        )
    }

    if (addGoalOpen) {
        AddGoalSheet(
            onDismiss = { addGoalOpen = false },
            onSave = { title, target, unit ->
                scope.launch { repository.addGoal(title, target, unit) }
                addGoalOpen = false
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MochiTheme.textStyles.footnote,
        color = MochiTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun HabitRow(
    habit: Habit,
    checked: Set<Long>,
    today: Long,
    onToggle: (Long) -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val streak = streakOf(checked, today)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(Color(habit.colorArgb), MochiTheme.shapes.full),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = habit.name,
                style = MochiTheme.textStyles.body,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (streak > 0) {
                DfBadge(text = "连续 $streak 天", color = scheme.primary)
            }
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.size(36.dp).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                DfIcon(key = IconKeys.DELETE, size = 16.dp, tint = scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (offset in 6 downTo 0) {
                val day = today - offset
                val done = day in checked
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DayMath.weekdayLabel(day).removePrefix("周"),
                        style = MochiTheme.textStyles.footnote,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(
                                color = if (done) Color(habit.colorArgb) else scheme.onSurfaceVariant.copy(alpha = 0.12f),
                                shape = MochiTheme.shapes.full,
                            )
                            .clickable { onToggle(day) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) {
                            DfIcon(
                                key = IconKeys.CHECK,
                                size = 14.dp,
                                tint = Color.White,
                            )
                        } else {
                            Text(
                                text = DayMath.dayOfMonth(day).toString(),
                                style = MochiTheme.textStyles.footnote,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitHeatmap(
    habits: List<Habit>,
    checkIns: Map<Long, Set<Long>>,
    today: Long,
) {
    val scheme = MochiTheme.colorScheme
    val days = (27 downTo 0).map { today - it }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        days.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val doneCount = habits.count { day in checkIns[it.id].orEmpty() }
                    val ratio = if (habits.isEmpty()) 0f else doneCount.toFloat() / habits.size
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                color = if (doneCount == 0) {
                                    scheme.onSurfaceVariant.copy(alpha = 0.10f)
                                } else {
                                    scheme.primary.copy(alpha = 0.25f + 0.75f * ratio)
                                },
                                shape = MochiTheme.shapes.small,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = DayMath.dayOfMonth(day).toString(),
                            style = MochiTheme.textStyles.footnote,
                            color = if (ratio > 0.55f) scheme.onPrimary else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalRow(goal: Goal, onStep: (Float) -> Unit, onDelete: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    val progress = (goal.progress / goal.target).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = goal.title,
                style = MochiTheme.textStyles.body,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${goal.progress.toInt()} / ${goal.target.toInt()} ${goal.unit}".trim(),
                style = MochiTheme.textStyles.footnote,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        DfProgressBar(progress = progress, color = scheme.secondary)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DfTextButton(text = "+1", onClick = { onStep(1f) })
            DfTextButton(text = "+5", onClick = { onStep(5f) })
            Spacer(Modifier.weight(1f))
            DfTextButton(text = "删除", onClick = onDelete, destructive = true)
        }
    }
}

@Composable
private fun AddHabitSheet(onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(HabitColors.first()) }
    DfSheet(visible = true, onDismiss = onDismiss, title = "新建习惯") {
        DfTextField(value = name, onValueChange = { name = it }, placeholder = "习惯名称")
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HabitColors.forEach { argb ->
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(Color(argb), MochiTheme.shapes.full)
                        .clickable { color = argb },
                    contentAlignment = Alignment.Center,
                ) {
                    if (argb == color) {
                        DfIcon(key = IconKeys.CHECK, size = 14.dp, tint = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DfTextButton(text = "取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            DfTonalButton(
                text = "保存",
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), color) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AddGoalSheet(onDismiss: () -> Unit, onSave: (String, Float, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("30") }
    var unit by remember { mutableStateOf("次") }
    DfSheet(visible = true, onDismiss = onDismiss, title = "新建目标") {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            DfTextField(value = title, onValueChange = { title = it }, placeholder = "目标名称")
            Spacer(Modifier.height(10.dp))
            DfTextField(
                value = target,
                onValueChange = { target = it.filter { c -> c.isDigit() } },
                placeholder = "目标数量",
            )
            Spacer(Modifier.height(10.dp))
            DfTextField(value = unit, onValueChange = { unit = it }, placeholder = "单位，如 次 / 小时")
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                DfTextButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                DfTonalButton(
                    text = "保存",
                    enabled = title.isNotBlank() && (target.toFloatOrNull() ?: 0f) > 0f,
                    onClick = {
                        onSave(title.trim(), target.toFloatOrNull() ?: 1f, unit.trim())
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 连续打卡天数：从今天（或昨天）往前数。 */
private fun streakOf(checked: Set<Long>, today: Long): Int {
    if (checked.isEmpty()) return 0
    var cursor = if (today in checked) today else today - 1
    if (cursor !in checked) return 0
    var count = 0
    while (cursor in checked) {
        count += 1
        cursor -= 1
    }
    return count
}

private fun formatClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return "%02d:%02d".format(minutes, seconds)
}

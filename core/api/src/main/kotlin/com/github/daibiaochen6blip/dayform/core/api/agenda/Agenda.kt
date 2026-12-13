package com.github.daibiaochen6blip.dayform.core.api.agenda

import kotlinx.coroutines.flow.StateFlow

/** "日期上的事"的类型。用于同一份日程视图里的视觉区分与文案。 */
enum class AgendaKind(val label: String) {
    TASK("任务"),
    EVENT("事件"),
    BLOCK("时间块"),
    DDAY("倒数日"),
    ANNIVERSARY("纪念日"),
}

/**
 * 一条"日期上的事"。
 *
 * [source] + [id] 是跨插件的唯一引用：引用别人时存这两项，标题在渲染时按需解析。
 * 不要存标题 —— 标题被改名、被删除之后存下来的副本就是错的。
 */
data class AgendaEntry(
    val source: String,
    val id: Long,
    val title: String,
    val dateEpochDay: Long,
    val kind: AgendaKind,
    val done: Boolean = false,
    /** 0 低 / 1 中 / 2 高 */
    val priority: Int = 1,
    val timeMinute: Int? = null,
    val endMinute: Int? = null,
    /** 分类名、标签等一行补充信息 */
    val subtitle: String? = null,
) {
    /** 全局唯一键：跨插件引用时存这个 */
    val key: String get() = "$source:$id"
}

/** 区间内的完成情况。整个应用只有这一处算法。 */
data class TaskStat(val total: Int, val done: Int) {
    val rate: Float get() = if (total <= 0) 0f else done.toFloat() / total

    companion object {
        val Empty = TaskStat(0, 0)
    }
}

/**
 * 数据提供方。实现必须同步返回、不做 IO 阻塞：数据来自各自仓库已经缓存好的快照。
 */
interface AgendaProvider {
    /** 本提供方的标识，与插件的 [com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId.value] 一致 */
    val source: String

    fun entriesFor(dateEpochDay: Long): List<AgendaEntry>

    fun entriesBetween(fromEpochDay: Long, toEpochDay: Long): List<AgendaEntry> = emptyList()

    /** 全部条目（不限日期），供"关联任务"这类选择器使用 */
    fun all(): List<AgendaEntry> = emptyList()

    /** 区间完成情况；不统计完成率的提供方返回 null */
    fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat? = null
}

/**
 * 内核提供的跨插件只读视图。四个页面都从这里读"某一天有什么"，
 * 因此不存在两套计算：写各自在自己的插件里，读统一走这里。
 */
interface AgendaService {
    /** 任何提供方数据变化后自增，UI 据此重新解析引用并刷新视图 */
    val revision: StateFlow<Long>

    /** 由数据变化的一方调用 */
    fun notifyChanged()

    fun register(provider: AgendaProvider)

    fun unregister(source: String)

    fun entriesFor(dateEpochDay: Long): List<AgendaEntry>

    fun entriesBetween(fromEpochDay: Long, toEpochDay: Long): List<AgendaEntry>

    fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat

    /** 按 [AgendaEntry.key] 取一条；返回 null 表示它已被删除 */
    fun entry(key: String): AgendaEntry?

    /** 可被引用的任务（未完成的在前，按截止日期），[query] 为空时返回全部 */
    fun tasks(query: String = ""): List<AgendaEntry>
}

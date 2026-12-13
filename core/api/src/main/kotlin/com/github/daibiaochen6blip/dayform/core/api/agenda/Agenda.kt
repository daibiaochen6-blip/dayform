package com.github.daibiaochen6blip.dayform.core.api.agenda

/**
 * 一条"日期上的事"。任务插件把待办投影成 AgendaEntry，
 * 日历与成长页面只读这个统一视图，因此三个插件之间零编译期依赖。
 */
data class AgendaEntry(
    val id: String,
    val title: String,
    val dateEpochDay: Long,
    val done: Boolean = false,
    /** 0 低 / 1 中 / 2 高 */
    val priority: Int = 1,
    val source: String = "",
    val meta: String? = null,
)

/** 区间内的任务完成情况。 */
data class TaskStat(val total: Int, val done: Int) {
    val rate: Float get() = if (total <= 0) 0f else done.toFloat() / total
}

/**
 * 数据提供方：由持有数据的插件注册（当前是任务插件）。
 * 实现必须同步返回且不做 IO 阻塞，调用方在组合/IO 线程上读。
 */
interface AgendaProvider {
    fun entriesFor(dateEpochDay: Long): List<AgendaEntry>
    fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat
}

/** 内核提供的跨插件只读视图。 */
interface AgendaService {
    fun register(owner: String, provider: AgendaProvider)
    fun unregister(owner: String)
    fun entriesFor(dateEpochDay: Long): List<AgendaEntry>
    fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat
}

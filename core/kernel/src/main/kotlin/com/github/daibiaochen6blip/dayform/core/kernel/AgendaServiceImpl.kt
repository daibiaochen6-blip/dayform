package com.github.daibiaochen6blip.dayform.core.kernel

import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaProvider
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.agenda.TaskStat

/**
 * 内核持有的跨插件只读视图。
 *
 * 任务插件注册提供方，日历与成长页面通过它读"某天有哪些任务"和"某区间完成情况"，
 * 三个插件之间没有任何直接依赖，也不需要读取彼此的数据库。
 */
class AgendaServiceImpl : AgendaService {

    private val providers = LinkedHashMap<String, AgendaProvider>()
    private val lock = Any()

    override fun register(owner: String, provider: AgendaProvider) {
        synchronized(lock) { providers[owner] = provider }
    }

    override fun unregister(owner: String) {
        synchronized(lock) { providers.remove(owner) }
    }

    override fun entriesFor(dateEpochDay: Long): List<AgendaEntry> {
        val snapshot = synchronized(lock) { providers.values.toList() }
        return snapshot
            .flatMap { runCatching { it.entriesFor(dateEpochDay) }.getOrDefault(emptyList()) }
            .sortedWith(compareByDescending<AgendaEntry> { it.priority }.thenBy { it.done })
    }

    override fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat {
        val snapshot = synchronized(lock) { providers.values.toList() }
        var total = 0
        var done = 0
        snapshot.forEach { provider ->
            val stat = runCatching { provider.stats(fromEpochDay, toEpochDay) }.getOrNull()
            if (stat != null) {
                total += stat.total
                done += stat.done
            }
        }
        return TaskStat(total = total, done = done)
    }
}

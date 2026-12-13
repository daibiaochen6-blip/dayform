package com.github.daibiaochen6blip.dayform.core.kernel

import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaEntry
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaKind
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaProvider
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.agenda.TaskStat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 内核持有的跨插件日程视图。
 *
 * 任务插件与日历插件各自注册提供方，四个页面都从这里读"某一天有什么"，
 * 所以同一个数字只有一处算法。插件之间没有直接依赖，也不读彼此的数据库。
 */
class AgendaServiceImpl : AgendaService {

    private val providers = LinkedHashMap<String, AgendaProvider>()
    private val lock = Any()
    private val _revision = MutableStateFlow(0L)

    override val revision: StateFlow<Long> = _revision.asStateFlow()

    override fun notifyChanged() {
        _revision.update { it + 1 }
    }

    override fun register(provider: AgendaProvider) {
        synchronized(lock) { providers[provider.source] = provider }
        notifyChanged()
    }

    override fun unregister(source: String) {
        synchronized(lock) { providers.remove(source) }
        notifyChanged()
    }

    override fun entriesFor(dateEpochDay: Long): List<AgendaEntry> {
        val snapshot = snapshot()
        return snapshot
            .flatMap { runCatching { it.entriesFor(dateEpochDay) }.getOrDefault(emptyList()) }
            .sortedWith(
                compareBy<AgendaEntry> { it.done }
                    .thenByDescending { it.priority }
                    .thenBy { it.timeMinute ?: Int.MAX_VALUE },
            )
    }

    override fun entriesBetween(fromEpochDay: Long, toEpochDay: Long): List<AgendaEntry> {
        val snapshot = snapshot()
        return snapshot
            .flatMap { runCatching { it.entriesBetween(fromEpochDay, toEpochDay) }.getOrDefault(emptyList()) }
            .sortedWith(compareBy<AgendaEntry> { it.dateEpochDay }.thenBy { it.timeMinute ?: Int.MAX_VALUE })
    }

    override fun stats(fromEpochDay: Long, toEpochDay: Long): TaskStat {
        var total = 0
        var done = 0
        snapshot().forEach { provider ->
            val stat = runCatching { provider.stats(fromEpochDay, toEpochDay) }.getOrNull() ?: return@forEach
            total += stat.total
            done += stat.done
        }
        return TaskStat(total = total, done = done)
    }

    override fun entry(key: String): AgendaEntry? {
        val (source, id) = splitKey(key) ?: return null
        val provider = synchronized(lock) { providers[source] } ?: return null
        return runCatching { provider.all().firstOrNull { it.id == id } }.getOrNull()
    }

    override fun tasks(query: String): List<AgendaEntry> {
        val needle = query.trim()
        return snapshot()
            .flatMap { runCatching { it.all() }.getOrDefault(emptyList()) }
            .filter { it.kind == AgendaKind.TASK }
            .filter { needle.isEmpty() || it.title.contains(needle, ignoreCase = true) }
            .sortedWith(
                compareBy<AgendaEntry> { it.done }
                    .thenBy { it.dateEpochDay }
                    .thenByDescending { it.priority },
            )
            .take(MAX_PICKABLE)
    }

    private fun snapshot(): List<AgendaProvider> = synchronized(lock) { providers.values.toList() }

    private fun splitKey(key: String): Pair<String, Long>? {
        val at = key.lastIndexOf(':')
        if (at <= 0 || at == key.lastIndex) return null
        val id = key.substring(at + 1).toLongOrNull() ?: return null
        return key.substring(0, at) to id
    }

    private companion object {
        /** 关联任务选择器最多列出这么多条，避免一次性铺几百行 */
        const val MAX_PICKABLE = 200
    }
}

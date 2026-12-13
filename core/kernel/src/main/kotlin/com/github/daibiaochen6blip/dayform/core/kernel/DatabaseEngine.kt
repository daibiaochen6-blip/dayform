package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context
import android.util.Log
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider

/**
 * 一插件一库：内核只持有抽象句柄，不认识任何 Entity。
 * 停用时只 [close]，不删文件；重新启用时重新打开同一个文件。
 */
class DatabaseEngine(private val context: Context) {

    private val providers = mutableMapOf<String, PluginDatabaseProvider>()
    private val handles = mutableMapOf<String, DatabaseHandle>()

    fun register(provider: PluginDatabaseProvider) {
        providers[provider.namespace] = provider
        open(provider.namespace)
    }

    fun open(namespace: String): DatabaseHandle? {
        handles[namespace]?.let { return it }
        val provider = providers[namespace] ?: return null
        return runCatching { provider.open(context) }
            .onSuccess { handles[namespace] = it }
            .onFailure { Log.e(TAG, "打开插件数据库失败: $namespace", it) }
            .getOrNull()
    }

    fun handle(namespace: String): DatabaseHandle? = handles[namespace]

    fun filePath(namespace: String): String =
        context.getDatabasePath(providers[namespace]?.fileName ?: "$namespace.db").absolutePath

    fun close(namespace: String) {
        runCatching { handles.remove(namespace)?.close() }
    }

    fun unregister(namespace: String) {
        close(namespace)
        providers.remove(namespace)
    }

    fun closeAll() {
        handles.values.forEach { runCatching { it.close() } }
        handles.clear()
    }

    private companion object {
        const val TAG = "DayformDatabase"
    }
}

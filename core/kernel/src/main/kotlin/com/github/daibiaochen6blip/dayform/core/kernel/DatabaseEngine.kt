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

    /**
     * 停用插件时只关闭句柄，但保留句柄对象本身。
     * SQLiteOpenHelper 在 close() 之后再次访问会自动重开同一个文件，
     * 因此插件重新启用时能直接恢复原数据，且内核与插件始终共用同一个句柄。
     */
    fun close(namespace: String) {
        runCatching { handles[namespace]?.close() }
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

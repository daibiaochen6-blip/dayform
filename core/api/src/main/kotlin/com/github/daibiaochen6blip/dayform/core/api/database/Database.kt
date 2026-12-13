package com.github.daibiaochen6blip.dayform.core.api.database

import java.io.Closeable

/**
 * 内核只认识这个抽象句柄，不认识任何 Entity / DAO，因此一插件一库互不影响。
 */
interface DatabaseHandle : Closeable {
    val namespace: String
    val filePath: String
}

/**
 * 每个插件必须提供自己的数据库描述。namespace 必须等于 pluginId，fileName 全局唯一。
 *
 * [open] 的入参是宿主平台上下文（Android 下为 android.content.Context），
 * 之所以声明为 Any，是为了让 core:api 保持纯 JVM、不依赖 Android SDK。
 */
interface PluginDatabaseProvider {
    val namespace: String
    val fileName: String
    val schemaVersion: Int

    fun open(androidContext: Any): DatabaseHandle
}

interface DatabaseRegistrar {
    fun register(provider: PluginDatabaseProvider)
}

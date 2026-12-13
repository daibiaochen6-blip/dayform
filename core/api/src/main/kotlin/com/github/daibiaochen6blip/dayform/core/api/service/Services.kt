package com.github.daibiaochen6blip.dayform.core.api.service

import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.event.PluginEvent
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry

/** 可取消的订阅句柄。 */
fun interface Subscription {
    fun cancel()
}

/** 内核持有唯一导航容器，插件只提交描述与发起跳转。 */
interface NavigationService {
    fun navigate(route: String)
    fun currentRoute(): String?
    fun entries(): List<NavigationEntry>
    fun setVisible(route: String, visible: Boolean)
}

/** 类型安全事件总线视图。 */
interface EventBusService {
    fun <T : PluginEvent> subscribe(type: Class<T>, handler: (T) -> Unit): Subscription
    fun publish(event: PluginEvent)
    fun publishAsync(event: PluginEvent)
    fun activeSubscriptionCount(): Int
}

/** 插件只能访问自己命名空间的数据库。 */
interface DatabaseService {
    fun handle(): DatabaseHandle
    fun filePath(): String
}

/** 统一权限。 */
interface PermissionService {
    fun isGranted(permission: String): Boolean
    fun openAppSettings()
}

/** 命名空间隔离的键值持久化。 */
interface SettingsService {
    fun getString(key: String, default: String = ""): String
    fun putString(key: String, value: String)

    fun getBoolean(key: String, default: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)

    fun getInt(key: String, default: Int = 0): Int
    fun putInt(key: String, value: Int)

    fun getLong(key: String, default: Long = 0L): Long
    fun putLong(key: String, value: Long)

    fun remove(key: String)
    fun allKeys(): Set<String>
    fun clearAll()
}

/** 主题读取与统一提示。 */
interface UIService {
    fun isDarkTheme(): Boolean
    fun setDarkTheme(dark: Boolean)
    fun toast(message: String)
}

/** 统一日志。 */
interface Logger {
    fun d(message: String)
    fun w(message: String)
    fun e(message: String, throwable: Throwable? = null)
}

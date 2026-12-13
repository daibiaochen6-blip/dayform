package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseRegistrar
import com.github.daibiaochen6blip.dayform.core.api.database.PluginDatabaseProvider
import com.github.daibiaochen6blip.dayform.core.api.event.EventRegistrar
import com.github.daibiaochen6blip.dayform.core.api.event.PluginEvent
import com.github.daibiaochen6blip.dayform.core.api.event.ThemeChangedEvent
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.service.DatabaseService
import com.github.daibiaochen6blip.dayform.core.api.service.EventBusService
import com.github.daibiaochen6blip.dayform.core.api.service.Logger
import com.github.daibiaochen6blip.dayform.core.api.service.NavigationService
import com.github.daibiaochen6blip.dayform.core.api.service.PermissionService
import com.github.daibiaochen6blip.dayform.core.api.service.SettingsService
import com.github.daibiaochen6blip.dayform.core.api.service.Subscription
import com.github.daibiaochen6blip.dayform.core.api.service.UIService
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingSpec
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingsRegistrar
import com.github.daibiaochen6blip.dayform.core.eventbus.TypedEventBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 主题与 Toast 的持有者，供内核 UI 与插件 UIService 共用。 */
class UiStateHolder(
    private val context: Context,
    private val settings: SettingsManager,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _dark = MutableStateFlow(
        settings.getBoolean(KERNEL_NAMESPACE, "dark_theme", false),
    )
    val dark: StateFlow<Boolean> = _dark.asStateFlow()

    fun setDark(dark: Boolean) {
        _dark.value = dark
        settings.putBoolean(KERNEL_NAMESPACE, "dark_theme", dark)
    }

    fun toast(message: String) {
        mainHandler.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}

class NavigationServiceImpl(private val navigation: NavigationManager) : NavigationService {
    override fun navigate(route: String) = navigation.navigate(route)
    override fun currentRoute(): String? = navigation.currentRouteValue()
    override fun entries(): List<NavigationEntry> = navigation.entriesSnapshot()
    override fun setVisible(route: String, visible: Boolean) = navigation.setVisible(route, visible)
}

class NamespacedEventBus(
    private val pluginId: PluginId,
    private val bus: TypedEventBus,
    private val tracker: SubscriptionTracker,
) : EventBusService {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun <T : PluginEvent> subscribe(type: Class<T>, handler: (T) -> Unit): Subscription {
        val subscription = bus.subscribe(type, handler)
        tracker.track(pluginId, subscription)
        return subscription
    }

    override fun publish(event: PluginEvent) {
        bus.publish(event)
    }

    override fun publishAsync(event: PluginEvent) {
        mainHandler.post { bus.publish(event) }
    }

    override fun activeSubscriptionCount(): Int = bus.activeSubscriptionCount()
}

class NamespacedDatabase(
    private val pluginId: PluginId,
    private val engine: DatabaseEngine,
) : DatabaseService {
    override fun handle(): DatabaseHandle =
        engine.handle(pluginId.value) ?: error("插件 ${pluginId.value} 未注册数据库")

    override fun filePath(): String = engine.filePath(pluginId.value)
}

class PermissionManager(private val context: Context) : PermissionService {
    override fun isGranted(permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    override fun openAppSettings() {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

class NamespacedSettings(
    private val pluginId: PluginId,
    private val manager: SettingsManager,
) : SettingsService {

    override fun getString(key: String, default: String): String =
        manager.getString(pluginId.value, key, default)

    override fun putString(key: String, value: String) =
        manager.putString(pluginId.value, key, value)

    override fun getBoolean(key: String, default: Boolean): Boolean =
        manager.getBoolean(pluginId.value, key, default)

    override fun putBoolean(key: String, value: Boolean) =
        manager.putBoolean(pluginId.value, key, value)

    override fun getInt(key: String, default: Int): Int =
        manager.getInt(pluginId.value, key, default)

    override fun putInt(key: String, value: Int) = manager.putInt(pluginId.value, key, value)

    override fun getLong(key: String, default: Long): Long =
        manager.getLong(pluginId.value, key, default)

    override fun putLong(key: String, value: Long) = manager.putLong(pluginId.value, key, value)

    override fun remove(key: String) = manager.remove(pluginId.value, key)

    override fun allKeys(): Set<String> = manager.keys(pluginId.value)

    override fun clearAll() = manager.clearNamespace(pluginId.value)
}

class UiService(
    private val holder: UiStateHolder,
    private val bus: TypedEventBus,
) : UIService {
    override fun isDarkTheme(): Boolean = holder.dark.value

    override fun setDarkTheme(dark: Boolean) {
        holder.setDark(dark)
        bus.publish(ThemeChangedEvent(dark, PluginId(KERNEL_NAMESPACE)))
    }

    override fun toast(message: String) = holder.toast(message)
}

class AndroidLogger(private val pluginId: PluginId) : Logger {
    private val tag = "Dayform/${pluginId.value}"
    override fun d(message: String) { Log.d(tag, message) }
    override fun w(message: String) { Log.w(tag, message) }
    override fun e(message: String, throwable: Throwable?) { Log.e(tag, message, throwable) }
}

class PluginContextImpl(
    override val pluginId: PluginId,
    override val navigation: NavigationService,
    override val events: EventBusService,
    override val database: DatabaseService,
    override val permissions: PermissionService,
    override val settings: SettingsService,
    override val ui: UIService,
    override val agenda: AgendaService,
    override val logger: Logger,
) : PluginContext

class NavigationRegistrarImpl(
    private val pluginId: PluginId,
    private val navigation: NavigationManager,
) : NavigationRegistrar {
    override fun page(entry: NavigationEntry) = navigation.register(entry, pluginId)

    override fun subPage(parentRoute: String, entry: NavigationEntry) =
        navigation.register(entry.copy(parentRoute = parentRoute), pluginId)
}

class SettingsRegistrarImpl(
    private val pluginId: PluginId,
    private val store: MutableMap<String, MutableList<SettingSpec>>,
) : SettingsRegistrar {
    override fun toggle(
        key: String,
        title: String,
        description: String?,
        defaultValue: Boolean,
    ) {
        store.getOrPut(pluginId.value) { mutableListOf() }
            .add(SettingSpec.Toggle(key, title, description, defaultValue))
    }

    override fun text(
        key: String,
        title: String,
        description: String?,
        defaultValue: String,
    ) {
        store.getOrPut(pluginId.value) { mutableListOf() }
            .add(SettingSpec.Text(key, title, description, defaultValue))
    }
}

class DatabaseRegistrarImpl(private val engine: DatabaseEngine) : DatabaseRegistrar {
    override fun register(provider: PluginDatabaseProvider) = engine.register(provider)
}

class EventRegistrarImpl(
    private val pluginId: PluginId,
    private val bus: TypedEventBus,
    private val tracker: SubscriptionTracker,
) : EventRegistrar {
    override fun <T : PluginEvent> on(type: Class<T>, handler: (T) -> Unit) {
        tracker.track(pluginId, bus.subscribe(type, handler))
    }
}

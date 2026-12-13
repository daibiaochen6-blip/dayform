package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context

/**
 * 命名空间隔离的键值持久化。所有插件的 key 都带 pluginId 前缀，
 * 因此停用插件时只需保留数据、无需清理。
 */
class SettingsManager(context: Context) {

    private val prefs = context.getSharedPreferences("dayform_settings", Context.MODE_PRIVATE)

    private fun key(namespace: String, key: String) = "$namespace.$key"

    fun getString(namespace: String, key: String, default: String): String =
        prefs.getString(key(namespace, key), default) ?: default

    fun putString(namespace: String, key: String, value: String) {
        prefs.edit().putString(key(namespace, key), value).apply()
    }

    fun getBoolean(namespace: String, key: String, default: Boolean): Boolean =
        prefs.getBoolean(key(namespace, key), default)

    fun putBoolean(namespace: String, key: String, value: Boolean) {
        prefs.edit().putBoolean(key(namespace, key), value).apply()
    }

    fun getInt(namespace: String, key: String, default: Int): Int =
        prefs.getInt(key(namespace, key), default)

    fun putInt(namespace: String, key: String, value: Int) {
        prefs.edit().putInt(key(namespace, key), value).apply()
    }

    fun getLong(namespace: String, key: String, default: Long): Long =
        prefs.getLong(key(namespace, key), default)

    fun putLong(namespace: String, key: String, value: Long) {
        prefs.edit().putLong(key(namespace, key), value).apply()
    }

    fun remove(namespace: String, key: String) {
        prefs.edit().remove(key(namespace, key)).apply()
    }

    fun keys(namespace: String): Set<String> {
        val prefix = "$namespace."
        return prefs.all.keys
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toSet()
    }

    fun clearNamespace(namespace: String) {
        val prefix = "$namespace."
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }
}

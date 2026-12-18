package com.yexingyu.howtocook.tv.data

import android.content.SharedPreferences

/**
 * 菜单数据包相关的本地状态（活动包 / 上次检查时间 / 用户推迟的包版本）。
 * 抽象成 [PackKeyValueStore] 以便 JVM 单测用内存实现验证 24h 节流与活动包切换；
 * Android 端用 SharedPreferences（文件 `howtocook_prefs`）。
 */
interface PackKeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun getLong(key: String, defaultValue: Long): Long
    fun putLong(key: String, value: Long)
}

class MemoryPackKeyValueStore : PackKeyValueStore {
    private val map = HashMap<String, String>()

    override fun getString(key: String): String? = map[key]

    override fun putString(key: String, value: String?) {
        if (value == null) map.remove(key) else map[key] = value
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        map[key]?.toLongOrNull() ?: defaultValue

    override fun putLong(key: String, value: Long) {
        map[key] = value.toString()
    }
}

class SharedPrefsPackKeyValueStore(private val prefs: SharedPreferences) : PackKeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }

    override fun getLong(key: String, defaultValue: Long): Long = prefs.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }
}

class PackStore(private val kv: PackKeyValueStore) {

    /** 活动数据包 packId（null = 跟随内置包）。 */
    var activePackId: String?
        get() = kv.getString(KEY_ACTIVE_PACK)?.takeIf { it.isNotBlank() }
        set(value) {
            kv.putString(KEY_ACTIVE_PACK, value?.takeIf { it.isNotBlank() })
        }

    /** 上次检查远端清单的时间（epoch millis，0 = 从未检查）。 */
    val lastCheckAt: Long
        get() = kv.getLong(KEY_LAST_CHECK_AT, 0L)

    /** 用户点过「稍后」的包版本（0 = 未推迟过）。 */
    var dismissedPackVersion: Int
        get() = kv.getLong(KEY_DISMISSED_PACK_VERSION, 0L).toInt()
        set(value) {
            kv.putLong(KEY_DISMISSED_PACK_VERSION, value.toLong())
        }

    fun markChecked(now: Long) {
        kv.putLong(KEY_LAST_CHECK_AT, now)
    }

    fun dismissPackVersion(version: Int) {
        dismissedPackVersion = version
    }

    fun clearDismissed() {
        kv.putLong(KEY_DISMISSED_PACK_VERSION, 0L)
    }

    companion object {
        const val KEY_ACTIVE_PACK = "menu_pack.active_pack_id"
        const val KEY_LAST_CHECK_AT = "menu_pack.last_check_at"
        const val KEY_DISMISSED_PACK_VERSION = "menu_pack.dismissed_pack_version"
    }
}

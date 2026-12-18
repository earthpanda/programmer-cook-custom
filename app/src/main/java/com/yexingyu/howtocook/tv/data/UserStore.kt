package com.yexingyu.howtocook.tv.data

import java.io.File

/** 本地状态的低层存储：一个完整 JSON 文本的读 / 写。 */
interface StorageBackend {
    fun read(): String?

    fun write(text: String)
}

/** 内存实现（JVM 单测用）。 */
class MemoryStorageBackend(initial: String? = null) : StorageBackend {
    var text: String? = initial
        private set
    var writes: Int = 0
        private set

    override fun read(): String? = text

    override fun write(text: String) {
        this.text = text
        writes++
    }
}

/**
 * 文件实现：先写同目录 `<name>.tmp`，再 rename 覆盖目标文件（POSIX 上原子替换；
 * Windows 上 renameTo 不能覆盖已存在目标，退化为先删再改名，最后兜底直接写）。
 */
class AtomicFileBackend(private val file: File) : StorageBackend {
    override fun read(): String? =
        if (file.isFile) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null

    override fun write(text: String) {
        val parent = file.absoluteFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (tmp.renameTo(file)) return
        if (file.exists()) file.delete()
        if (tmp.renameTo(file)) return
        file.writeText(text, Charsets.UTF_8)
        tmp.delete()
    }
}

/**
 * 收藏 / 最近观看 / 做饭进度的本地仓库。线程安全（方法级同步），纯 Kotlin，可在 JVM 单测里直接跑。
 *
 * 约定：
 * - 所有方法的键都是全局键 `uid = sourceId + ':' + id`（[Recipe.uid]），不是裸 id；
 * - 收藏、最近观看、进度都放在同一个 [UserState] 里，每次变更后整体落盘；
 * - 「最近观看」最多保留 [MAX_RECENTS] 条，最近的在最前；
 * - 做饭进度挂在对应的最近观看条目上（`stepIndex / stepTotal / percent`），
 *   做完或放弃时调用 [clearProgress]（条目仍留在最近观看里）；
 * - 兼容 0.2.0 之前的旧状态文件（只有 `recipeId` 字段）：读取时自动迁移成
 *   `howtocook:<recipeId>`，下次落盘不再写旧字段；
 * - 0.4.0 起同一个 [UserState] 还存「今晚菜单」[tonightMenuUids]（uid 列表，加入顺序）
 *   与语音播报开关 [speakEnabled]（默认关）；旧 JSON 缺这两个字段时按默认值解码，不丢既有数据。
 */
class UserStore(
    private val backend: StorageBackend,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private var state: UserState = normalize(load())

    private fun load(): UserState {
        val raw = backend.read() ?: return UserState()
        if (raw.isBlank()) return UserState()
        return runCatching { HowToCookJson.decodeFromString(UserState.serializer(), raw) }
            .getOrNull()
            ?: UserState()
    }

    /** 旧字段 recipeId → uid（仅对 uid 为空的旧条目做一次性迁移）；今晚菜单去空白 / 去重（保序）。 */
    private fun normalize(loaded: UserState): UserState = loaded.copy(
        tonightMenu = normalizeUids(loaded.tonightMenu),
        favorites = loaded.favorites.map { entry ->
            if (entry.uid.isBlank() && entry.recipeId.isNotBlank()) {
                FavoriteEntry(uid = SourceIds.uidOf(SourceIds.DEFAULT, entry.recipeId), addedAt = entry.addedAt)
            } else {
                entry
            }
        },
        recents = loaded.recents.map { entry ->
            if (entry.uid.isBlank() && entry.recipeId.isNotBlank()) {
                RecentEntry(
                    uid = SourceIds.uidOf(SourceIds.DEFAULT, entry.recipeId),
                    viewedAt = entry.viewedAt,
                    stepIndex = entry.stepIndex,
                    stepTotal = entry.stepTotal,
                    percent = entry.percent,
                )
            } else {
                entry
            }
        },
    )

    private fun normalizeUids(uids: List<String>): List<String> =
        uids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun persist() {
        runCatching { backend.write(HowToCookJson.encodeToString(UserState.serializer(), state)) }
    }

    @Synchronized
    fun snapshot(): UserState = state

    @Synchronized
    fun isFavorite(uid: String): Boolean = state.favorites.any { it.uid == uid }

    @Synchronized
    fun favoriteUids(): List<String> = state.favorites.map { it.uid }

    @Synchronized
    fun favoriteCount(): Int = state.favorites.size

    /** 切换收藏状态，返回切换后的结果（true = 已收藏）。 */
    @Synchronized
    fun toggleFavorite(uid: String): Boolean {
        val next = !isFavorite(uid)
        setFavoriteInternal(uid, next)
        return next
    }

    @Synchronized
    fun setFavorite(uid: String, favorite: Boolean) {
        setFavoriteInternal(uid, favorite)
    }

    private fun setFavoriteInternal(uid: String, favorite: Boolean) {
        if (uid.isBlank()) return
        val exists = isFavorite(uid)
        if (favorite == exists) return
        state = if (favorite) {
            state.copy(
                favorites = listOf(FavoriteEntry(uid = uid, addedAt = clock())) +
                    state.favorites.filterNot { it.uid == uid },
            )
        } else {
            state.copy(favorites = state.favorites.filterNot { it.uid == uid })
        }
        persist()
    }

    @Synchronized
    fun clearFavorites() {
        if (state.favorites.isEmpty()) return
        state = state.copy(favorites = emptyList())
        persist()
    }

    @Synchronized
    fun recents(): List<RecentEntry> = state.recents

    @Synchronized
    fun recentCount(): Int = state.recents.size

    /** 打开详情 / 观看记录：移到最前并刷新时间，保留该菜谱未完成的做饭进度。 */
    @Synchronized
    fun markViewed(uid: String) {
        if (uid.isBlank()) return
        val now = clock()
        val existing = state.recents.firstOrNull { it.uid == uid }
        val entry = existing?.copy(viewedAt = now) ?: RecentEntry(uid = uid, viewedAt = now)
        val rest = state.recents.filterNot { it.uid == uid }
        state = state.copy(recents = (listOf(entry) + rest).take(MAX_RECENTS))
        persist()
    }

    /** 写入做饭进度（[stepIndex] 为 0 基下标）。同时把该菜谱移到最近观看最前。 */
    @Synchronized
    fun updateProgress(uid: String, stepIndex: Int, stepTotal: Int) {
        if (uid.isBlank() || stepTotal <= 0) return
        val now = clock()
        val clamped = stepIndex.coerceIn(0, stepTotal - 1)
        val percent = (((clamped + 1) * 100) / stepTotal).coerceIn(0, 100)
        val entry = RecentEntry(
            uid = uid,
            viewedAt = now,
            stepIndex = clamped,
            stepTotal = stepTotal,
            percent = percent,
        )
        val rest = state.recents.filterNot { it.uid == uid }
        state = state.copy(recents = (listOf(entry) + rest).take(MAX_RECENTS))
        persist()
    }

    /** 做完 / 放弃后清除做饭进度（条目仍保留在最近观看里）。 */
    @Synchronized
    fun clearProgress(uid: String) {
        val existing = state.recents.firstOrNull { it.uid == uid } ?: return
        if (!existing.hasProgress) return
        val updated = existing.copy(stepIndex = null, stepTotal = null, percent = null)
        state = state.copy(recents = state.recents.map { if (it.uid == uid) updated else it })
        persist()
    }

    @Synchronized
    fun inProgressRecents(): List<RecentEntry> = state.recents.filter { it.hasProgress }

    @Synchronized
    fun progressOf(uid: String): RecentEntry? =
        state.recents.firstOrNull { it.uid == uid && it.hasProgress }

    @Synchronized
    fun clearRecents() {
        if (state.recents.isEmpty()) return
        state = state.copy(recents = emptyList())
        persist()
    }

    @Synchronized
    fun keepScreenOn(): Boolean = state.settings.keepScreenOn

    @Synchronized
    fun setKeepScreenOn(enabled: Boolean) {
        if (state.settings.keepScreenOn == enabled) return
        state = state.copy(settings = state.settings.copy(keepScreenOn = enabled))
        persist()
    }

    // ---- 0.4.0 今晚菜单（uid 列表，顺序 = 加入顺序，无重复）----

    /** 当前「今晚菜单」的菜谱 uid 列表（加入顺序）。 */
    @Synchronized
    fun tonightMenuUids(): List<String> = state.tonightMenu

    @Synchronized
    fun isInTonightMenu(uid: String): Boolean = state.tonightMenu.any { it == uid }

    @Synchronized
    fun tonightMenuCount(): Int = state.tonightMenu.size

    /** 切换「今晚菜单」成员，返回切换后的结果（true = 已在今晚菜单里）。空白 uid 忽略，返回 false。 */
    @Synchronized
    fun toggleTonightMenu(uid: String): Boolean {
        val key = uid.trim()
        if (key.isEmpty()) return false
        return if (isInTonightMenu(key)) {
            state = state.copy(tonightMenu = state.tonightMenu.filterNot { it == key })
            persist()
            false
        } else {
            state = state.copy(tonightMenu = state.tonightMenu + key)
            persist()
            true
        }
    }

    /** 一次性替换整份今晚菜单（去空白 / 去重 / 保序），供「一桌菜」整套加入使用。 */
    @Synchronized
    fun setTonightMenu(uids: List<String>) {
        val next = normalizeUids(uids)
        if (next == state.tonightMenu) return
        state = state.copy(tonightMenu = next)
        persist()
    }

    /** 清空今晚菜单（空列表时不落盘）。 */
    @Synchronized
    fun clearTonightMenu() {
        if (state.tonightMenu.isEmpty()) return
        state = state.copy(tonightMenu = emptyList())
        persist()
    }

    // ---- 0.4.0 做法语音播报开关（默认关）----

    @Synchronized
    fun speakEnabled(): Boolean = state.settings.speakEnabled

    @Synchronized
    fun setSpeakEnabled(enabled: Boolean) {
        if (state.settings.speakEnabled == enabled) return
        state = state.copy(settings = state.settings.copy(speakEnabled = enabled))
        persist()
    }

    companion object {
        const val MAX_RECENTS = 30
        const val STATE_FILE_NAME = "howtocook-user-state.json"
    }
}

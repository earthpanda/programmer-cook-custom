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
 * 收藏 / 最近观看 / 今晚菜单的本地仓库。线程安全（方法级同步），纯 Kotlin，可在 JVM 单测里直接跑。
 *
 * 约定：
 * - 所有方法的键都是全局键 `uid = sourceId + ':' + id`（[Recipe.uid]），不是裸 id；
 * - 收藏、最近观看、今晚菜单都放在同一个 [UserState] 里，每次变更后整体落盘；
 * - 「最近观看」最多保留 [MAX_RECENTS] 条，最近的在最前；
 * - 兼容 0.2.0 之前的旧状态文件（只有 `recipeId` 字段）：读取时自动迁移成
 *   `howtocook:<recipeId>`，下次落盘不再写旧字段；
 * - 0.5.0 整改①（删除整套做饭模式）：移除了做饭进度读写 / 恢复（`updateProgress` / `clearProgress` /
 *   `progressOf` / `inProgressRecents`）与 `keepScreenOn` / `speakEnabled` 设置；旧 JSON 里的
 *   `stepIndex` / `stepTotal` / `percent` / `settings` 由 [HowToCookJson] 忽略，读取不崩、既有数据不丢。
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
        focusMemory = normalizeFocusMemory(loaded.focusMemory),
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

    /** 打开详情 / 观看记录：移到最前并刷新时间。 */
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

    @Synchronized
    fun clearRecents() {
        if (state.recents.isEmpty()) return
        state = state.copy(recents = emptyList())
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

    // ---- CATALOG-UX P0：页面焦点记忆（上次真实焦点；给推荐 / 分类 / 收藏 / 最近 / 搜索恢复焦点）----

    /**
     * 读某页的焦点记忆。**null = 该页没有记录 / 首次进入**（调用方走默认焦点）。
     * screenKey 见 [FocusScreens]（recommend / catalog / favorites / recent / search）；读取时同样归一（trim + 小写）。
     */
    @Synchronized
    fun focusMemory(screenKey: String): FocusMemory? {
        val key = normalizeFocusScreen(screenKey) ?: return null
        return state.focusMemory[key]?.takeIf { it.hasContent }
    }

    /**
     * 保存某页的焦点记忆（同 screenKey 覆盖；写完立即持久化）。
     *
     * - 空白 screenKey / 全字段都为 null 的记忆 -> 返回 false，不写盘（清记录请用 [clearFocusMemory]）；
     * - 字符串字段归一：trim + 去控制字符 + 长度上限（256），空白 -> null；负数 itemIndex / scrollX / scrollY -> null；
     * - [FocusMemory.updatedAt] 一律用 [clock] 重写；
     * - 超过 [MAX_FOCUS_SCREENS] 个 screenKey 时淘汰最久没更新的一条；
     * - 内容完全没变 -> 返回 true 但不重复写盘（updatedAt 也不动）。
     */
    @Synchronized
    fun saveFocusMemory(screenKey: String, memory: FocusMemory): Boolean {
        val key = normalizeFocusScreen(screenKey) ?: return false
        val normalized = normalizeFocus(memory)
        if (!normalized.hasContent) return false
        val existing = state.focusMemory[key]
        if (existing != null && existing.copy(updatedAt = 0L) == normalized.copy(updatedAt = 0L)) return true
        val stamped = normalized.copy(updatedAt = clock())
        val others = state.focusMemory.filterKeys { it != key }
        val merged = (others + (key to stamped))
            .entries
            .sortedByDescending { it.value.updatedAt }
            .take(MAX_FOCUS_SCREENS)
            .associate { it.key to it.value }
        state = state.copy(focusMemory = merged)
        persist()
        return true
    }

    /** 清掉某一页的焦点记忆（没有该页记录时不落盘）。 */
    @Synchronized
    fun clearFocusMemory(screenKey: String) {
        val key = normalizeFocusScreen(screenKey) ?: return
        if (!state.focusMemory.containsKey(key)) return
        state = state.copy(focusMemory = state.focusMemory.filterKeys { it != key })
        persist()
    }

    /** 清掉全部页面的焦点记忆（空时不落盘）。 */
    @Synchronized
    fun clearAllFocusMemory() {
        if (state.focusMemory.isEmpty()) return
        state = state.copy(focusMemory = emptyMap())
        persist()
    }

    /** screenKey 归一：trim + 小写 + 去控制字符 + 长度上限；空白 -> null。 */
    private fun normalizeFocusScreen(screenKey: String): String? {
        val key = stripControl(screenKey).trim().lowercase().take(MAX_FOCUS_SCREEN_LEN)
        return key.ifEmpty { null }
    }

    private fun cleanText(value: String?): String? {
        val t = value?.let { stripControl(it) }?.trim().orEmpty()
        return t.take(MAX_FOCUS_TEXT_LEN).ifEmpty { null }
    }

    private fun stripControl(text: String): String {
        if (text.none { it.code < 0x20 || it.code == 0x7F }) return text
        return text.filterNot { it.code < 0x20 || it.code == 0x7F }
    }

    /** 记忆归一（字段清洗 + 去空 + 负值置 null + 空 context 置 null）。 */
    private fun normalizeFocus(memory: FocusMemory): FocusMemory {
        val context = memory.context?.let {
            FocusMemoryContext(
                categoryKey = cleanText(it.categoryKey),
                filterKey = cleanText(it.filterKey),
                query = cleanText(it.query),
            )
        }?.takeIf { it.hasContent }
        return FocusMemory(
            focusTag = cleanText(memory.focusTag),
            recipeUid = cleanText(memory.recipeUid),
            itemIndex = memory.itemIndex?.takeIf { it >= 0 },
            scrollY = memory.scrollY?.takeIf { it >= 0 },
            scrollX = memory.scrollX?.takeIf { it >= 0 },
            context = context,
            updatedAt = 0L,
        )
    }

    /** 载入归一：清洗每个 screenKey 与记忆、丢无效项、按 updatedAt 新->旧 截到条数上限。 */
    private fun normalizeFocusMemory(loaded: Map<String, FocusMemory>): Map<String, FocusMemory> {
        if (loaded.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, FocusMemory>()
        for ((rawKey, rawMemory) in loaded) {
            val key = normalizeFocusScreen(rawKey) ?: continue
            val cleaned = normalizeFocus(rawMemory).copy(updatedAt = rawMemory.updatedAt.coerceAtLeast(0L))
            if (!cleaned.hasContent) continue
            val existing = out[key]
            if (existing == null || cleaned.updatedAt >= existing.updatedAt) out[key] = cleaned
        }
        return out.entries
            .sortedByDescending { it.value.updatedAt }
            .take(MAX_FOCUS_SCREENS)
            .associate { it.key to it.value }
    }

    companion object {
        const val MAX_RECENTS = 30
        const val STATE_FILE_NAME = "howtocook-user-state.json"

        /** CATALOG-UX P0：焦点记忆最多保留的页面条数。 */
        const val MAX_FOCUS_SCREENS = 16
        const val MAX_FOCUS_SCREEN_LEN = 64
        const val MAX_FOCUS_TEXT_LEN = 256
    }
}

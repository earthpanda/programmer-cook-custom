package com.yexingyu.howtocook.tv

import android.app.Application
import com.bumptech.glide.Glide
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.yexingyu.howtocook.tv.data.ActivePackLoad
import com.yexingyu.howtocook.tv.data.AndroidAssetSource
import com.yexingyu.howtocook.tv.data.AtomicFileBackend
import com.yexingyu.howtocook.tv.data.CoverAssets
import com.yexingyu.howtocook.tv.data.MenuPack
import com.yexingyu.howtocook.tv.data.MenuPackRepository
import com.yexingyu.howtocook.tv.data.PackNetwork
import com.yexingyu.howtocook.tv.data.PackStore
import com.yexingyu.howtocook.tv.data.PackUpdateConfig
import com.yexingyu.howtocook.tv.data.PackUpdateCoordinator
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.SharedPrefsPackKeyValueStore
import com.yexingyu.howtocook.tv.data.UserStore
import com.yexingyu.howtocook.tv.ui.EmberBackdrop
import com.yexingyu.howtocook.tv.ui.Fonts
import java.io.File

/**
 * 进程级单例：
 * - [packStore]：菜单数据包本地状态（active_pack_id / lastCheckAt / dismissed 版本，SharedPreferences）；
 * - [menuPacks]：菜单数据包仓储（内置 assets 数据包 + `filesDir/packs/<packId>-v<packVersion>/` 外部包）；
 * - [repository]：当前活动数据包对应的离线菜谱仓库（首次访问时解析一次；外部包不可用时自动回落内置包）；
 * - [updateCoordinator] / [packUpdateClient]：数据包后台检查 / 下载校验切换 / 回滚；
 * - [userStore]：本地用户状态（收藏 / 最近观看 / 今晚菜单，按 uid 作键，原子写入）。
 */
class HowToCookApplication : Application() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }

    val packStore: PackStore by lazy { PackStore(SharedPrefsPackKeyValueStore(prefs)) }

    val packsRoot: File get() = File(filesDir, PACKS_DIR)

    private val packCacheDir: File get() = File(cacheDir, PACK_CACHE_DIR)

    /** vc31：外部数据包首页轻量索引扫描缓存目录（cacheDir/home-index）。 */
    private val homeIndexCacheDir: File get() = File(cacheDir, HOME_INDEX_CACHE_DIR)

    val menuPacks: MenuPackRepository by lazy {
        MenuPackRepository(
            builtinAssets = AndroidAssetSource(assets),
            externalRoot = packsRoot,
            requestedActivePackId = { packStore.activePackId },
            homeIndexCacheDir = homeIndexCacheDir,
        )
    }

    @Volatile
    private var loadedActive: ActivePackLoad? = null

    /**
     * CATALOG-UX P2（vc60）：活动数据包仓库热缓存——同一数据包身份（packId+版本+内外包 root）复用同一个
     * 已解析的 [com.yexingyu.howtocook.tv.data.RecipeRepository]，数据包切换 / 回滚 / 坏包时按矩阵失效。
     */
    val activePackCache: com.yexingyu.howtocook.tv.data.ActivePackCache by lazy {
        com.yexingyu.howtocook.tv.data.ActivePackCache()
    }

    val activePack: MenuPack
        get() = ensureActive().pack

    val repository: RecipeRepository
        get() = ensureActive().repository

    val updateCoordinator: PackUpdateCoordinator by lazy {
        PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = packCacheDir,
            store = packStore,
            fetchManifest = { url, connectTimeoutMs, readTimeoutMs ->
                PackNetwork.fetchText(url, connectTimeoutMs, readTimeoutMs)
            },
            downloadPack = { url, dest -> PackNetwork.download(url, dest) },
            onPackChanged = { !reloadActivePack().fellBackToBuiltin },
            isOnline = { isNetworkAvailable() },
            manifestUrl = { PackUpdateConfig.manifestUrl },
            log = { message -> Log.w(TAG, message) },
        )
    }

    val packUpdateClient: PackUpdateClient by lazy { PackUpdateClient(this) }

    /** App 自更新（v0.3.0）：检查 update.json / 镜像优先 4 段并行下载 / 校验 / 安装跳转（与菜单数据包更新分离）。 */
    val appUpdateClient: AppUpdateClient by lazy { AppUpdateClient(this) }

    val userStore: UserStore by lazy {
        UserStore(AtomicFileBackend(File(filesDir, UserStore.STATE_FILE_NAME)))
    }

    override fun onCreate() {
        super.onCreate()
        StartupTrace.mark("app_oncreate_begin")
        // 封面 URI 按当前数据包根解析（内置包 file:///android_asset/...；外部包 file://<filesDir/packs/...>）
        CoverAssets.install { recipe, full -> repository.coverUri(recipe, full) }
        // vc29/vc30：冷启动预热（全部后台线程，不阻塞主线程 / 不拖首帧）：
        // ① 纸底图 bg_paper.webp 后台 decode 一次（首帧先画纯色纸底，就绪后自动换图）；
        // ② 三套随包字体后台 createFromAsset 好（Noto 600/700 与 6.3MB ZCOOL 分两线程并行）；
        // ③ 首页快速索引（data/home-index.json ~235KB，只含首页字段；冷启动不再这里解析 3MB recipes.json）；
        EmberBackdrop.warmUp(this)
        Fonts.warmUp(this)
        Thread({
            val t0 = StartupTrace.nowMs()
            runCatching { repository.preloadHome() }
            // vc31：本地用户状态（收藏 / 最近 / 今晚菜单 JSON）预热到后台线程，首页 renderTable 不在主线程读盘 / 解析
            runCatching { userStore.snapshot() }
            StartupTrace.mark("warm_repo_done", StartupTrace.nowMs() - t0)
        }, "howtocook-repo-warm").apply { isDaemon = true }.start()
        // ④ Glide 首次初始化较重（类加载 / Engine / 线程池，实测 ~180ms），后台先做掉，首帧后封面请求时主线程不付这笔钱
        Thread({
            val t0 = StartupTrace.nowMs()
            runCatching { Glide.get(applicationContext) }
            StartupTrace.mark("warm_glide_done", StartupTrace.nowMs() - t0)
        }, "howtocook-glide-warm").apply { isDaemon = true }.start()
        // 说明：全量菜谱目录（3MB recipes.json + search-index + tips，双线程解析 ~1.5s）不在进程启动时抢 CPU，
        // 由首页首帧绘制完成后在后台补齐（MainActivity.startFullCatalogIfNeeded）；其它页面首次进入时仍走 repo.preload()。
        StartupTrace.mark("app_oncreate_end", 0)
    }

    private fun ensureActive(): ActivePackLoad {
        loadedActive?.let { return it }
        return synchronized(this) {
            loadedActive ?: resolveActive().also { loadedActive = it }
        }
    }

    private fun resolveActive(): ActivePackLoad {
        // vc30：只做清单 / 结构校验并打开仓库（不解析 JSON）——首页首屏走 preloadHome() 轻量索引
        val t0 = StartupTrace.nowMs()
        val packs = menuPacks
        val tPacks = StartupTrace.nowMs()
        val fast = menuPacks.loadActiveRepositoryFast(BuildConfig.VERSION_CODE)
        // vc60（CATALOG-UX P2）：同一数据包身份复用热缓存里的已解析仓库（命中即跳过重新打开 / 后续再解析）
        val loaded = withCachedRepository(fast)
        StartupTrace.markExtra(
            "resolve_active_done",
            "menuPacks=${tPacks - t0}ms loadFast=${StartupTrace.nowMs() - tPacks}ms total=${StartupTrace.nowMs() - t0}ms cached=${loaded !== fast}",
        )
        if (loaded.fellBackToBuiltin) {
            Log.w(TAG, "外部数据包不可用，已自动回退内置包：${loaded.fallbackReason}")
            packStore.activePackId = null
            val broken = loaded.attemptedPack
            if (!broken.isBuiltin) {
                broken.rootDir?.let { dir -> runCatching { dir.deleteRecursively() } }
            }
            activePackCache.onPackBroken(loaded.attemptedPack.packId)
        }
        return loaded
    }

    /**
     * vc60（CATALOG-UX P2）：把 [ActivePackLoad] 里的仓库换成热缓存里的同一份——
     * 命中 → 直接用已解析的仓库实例（不再 parse 3MB recipes.json / search-index / tips）；
     * 未命中 → 把本次打开的仓库放进缓存（LRU 上限 2）。
     */
    private fun withCachedRepository(load: ActivePackLoad): ActivePackLoad {
        val cached = activePackCache.cached(load.pack)
        if (cached != null) {
            return if (cached === load.repository) load else load.copy(repository = cached)
        }
        activePackCache.remember(load.pack, load.repository)
        return load
    }

    /**
     * vc60：切换 / 回滚时先看缓存——活动包（非回落路径）命中已解析仓库就直接返回，不重新解析；
     * 未命中返回 null，由调用方走完整加载。
     */
    private fun cachedActiveLoad(): ActivePackLoad? {
        val fast = menuPacks.loadActiveRepositoryFast(BuildConfig.VERSION_CODE)
        if (fast.fellBackToBuiltin) return null
        val cached = activePackCache.cached(fast.pack) ?: return null
        return fast.copy(repository = cached)
    }

    /**
     * 数据包切换 / 回滚后重载：清掉内存里的活动包与仓库，按最新 active_pack_id 重新解析（会解析新包，请在 IO 线程调用）。
     * vc30：切换 / 回滚走完整解析（严格校验新包可解析，解析失败自动回落内置包）。
     */
    fun reloadActivePack(): ActivePackLoad = synchronized(this) {
        menuPacks.reload()
        // vc60（CATALOG-UX P2）：命中热缓存（例如回滚到仍在缓存里的内置包）→ 直接复用已解析仓库，不重新 parse
        val cached = cachedActiveLoad()
        val loaded = cached ?: menuPacks.loadActiveRepository(BuildConfig.VERSION_CODE).also { fresh ->
            activePackCache.remember(fresh.pack, fresh.repository)
        }
        if (loaded.fellBackToBuiltin) {
            Log.w(TAG, "外部数据包不可用，已自动回退内置包：${loaded.fallbackReason}")
            packStore.activePackId = null
            val broken = loaded.attemptedPack
            if (!broken.isBuiltin) {
                broken.rootDir?.let { dir -> runCatching { dir.deleteRecursively() } }
            }
            activePackCache.onPackBroken(loaded.attemptedPack.packId)
        } else {
            // 新包生效：按矩阵清掉同 packId 旧版本（外部包）或外部包条目（回滚到内置包）
            activePackCache.onPackActivated(loaded.pack)
            if (cached != null) {
                StartupTrace.markExtra("reload_active_cached", "pack=${loaded.pack.packId} v${loaded.pack.packVersion}")
            }
        }
        loadedActive = loaded
        loaded
    }

    /**
     * vc30：快速解析的外部数据包在首屏加载时才发现内容损坏（JSON 解析失败）→ 回退内置包并重载（同旧版回落语义）。
     * 返回回落后生效的包；当前活动包本身是内置包（内置数据损坏）时返回 null，由调用方按原错误展示失败文案。
     */
    fun fallbackFromBrokenActivePack(): ActivePackLoad? = synchronized(this) {
        val current = loadedActive ?: return null
        val broken = current.pack
        if (broken.isBuiltin) return null
        Log.w(TAG, "外部数据包解析失败，自动回退内置包：${broken.packId} v${broken.packVersion}")
        packStore.activePackId = null
        broken.rootDir?.let { dir -> runCatching { dir.deleteRecursively() } }
        val loaded = menuPacks.loadActiveRepository(BuildConfig.VERSION_CODE)
        activePackCache.remember(loaded.pack, loaded.repository)
        activePackCache.onPackBroken(broken.packId)
        loadedActive = loaded
        loaded
    }

    /** 记录用户选定的活动数据包 id（SharedPreferences `menu_pack.active_pack_id`）；null = 恢复内置包。 */
    fun rememberActivePackId(packId: String?) {
        packStore.activePackId = packId
    }

    /**
     * 回滚到内置包：清 active_pack_id、清「稍后」记录、删除全部外部数据包目录（内置包在 assets 里不受影响），
     * 然后重载仓库。需在 IO 线程调用。
     */
    fun rollbackToBuiltinPack(): ActivePackLoad {
        packStore.activePackId = null
        packStore.clearDismissed()
        runCatching { packsRoot.deleteRecursively() }
        return reloadActivePack()
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        const val PACKS_DIR = "packs"
        private const val PACK_CACHE_DIR = "pack-updates"
        private const val HOME_INDEX_CACHE_DIR = "home-index"
        private const val PREFS_NAME = "howtocook_prefs"
        private const val TAG = "HowToCookPack"
    }
}

package com.yexingyu.howtocook.tv

import android.app.Application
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
import java.io.File

/**
 * 进程级单例：
 * - [packStore]：菜单数据包本地状态（active_pack_id / lastCheckAt / dismissed 版本，SharedPreferences）；
 * - [menuPacks]：菜单数据包仓储（内置 assets 数据包 + `filesDir/packs/<packId>-v<packVersion>/` 外部包）；
 * - [repository]：当前活动数据包对应的离线菜谱仓库（首次访问时解析一次；外部包不可用时自动回落内置包）；
 * - [updateCoordinator] / [packUpdateClient]：数据包后台检查 / 下载校验切换 / 回滚；
 * - [userStore]：本地用户状态（收藏 / 最近 / 做饭进度 / 设置，按 uid 作键，原子写入）。
 */
class HowToCookApplication : Application() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }

    val packStore: PackStore by lazy { PackStore(SharedPrefsPackKeyValueStore(prefs)) }

    val packsRoot: File get() = File(filesDir, PACKS_DIR)

    private val packCacheDir: File get() = File(cacheDir, PACK_CACHE_DIR)

    val menuPacks: MenuPackRepository by lazy {
        MenuPackRepository(
            builtinAssets = AndroidAssetSource(assets),
            externalRoot = packsRoot,
            requestedActivePackId = { packStore.activePackId },
        )
    }

    @Volatile
    private var loadedActive: ActivePackLoad? = null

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
        // 封面 URI 按当前数据包根解析（内置包 file:///android_asset/...；外部包 file://<filesDir/packs/...>）
        CoverAssets.install { recipe, full -> repository.coverUri(recipe, full) }
    }

    private fun ensureActive(): ActivePackLoad {
        loadedActive?.let { return it }
        return synchronized(this) {
            loadedActive ?: resolveActive().also { loadedActive = it }
        }
    }

    private fun resolveActive(): ActivePackLoad {
        val loaded = menuPacks.loadActiveRepository(BuildConfig.VERSION_CODE)
        if (loaded.fellBackToBuiltin) {
            Log.w(TAG, "外部数据包不可用，已自动回退内置包：${loaded.fallbackReason}")
            packStore.activePackId = null
            val broken = loaded.attemptedPack
            if (!broken.isBuiltin) {
                broken.rootDir?.let { dir -> runCatching { dir.deleteRecursively() } }
            }
        }
        return loaded
    }

    /**
     * 数据包切换 / 回滚后重载：清掉内存里的活动包与仓库，按最新 active_pack_id 重新解析（会解析新包，请在 IO 线程调用）。
     */
    fun reloadActivePack(): ActivePackLoad = synchronized(this) {
        menuPacks.reload()
        val loaded = resolveActive()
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
        private const val PREFS_NAME = "howtocook_prefs"
        private const val TAG = "HowToCookPack"
    }
}

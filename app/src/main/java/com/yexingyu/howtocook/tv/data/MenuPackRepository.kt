package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.StartupTrace
import java.io.File

/**
 * 菜单数据包（MenuPack）仓储。
 *
 * 当前行为（阶段 2b）：
 * - 只读随 APK 内置的 assets 数据包（清单 `assets/data/menu-pack.json`：packId=`builtin-v1`、packVersion=1、
 *   sourceId=`howtocook`、recipeCount=374）；
 * - 如果存在 `filesDir/packs/<packId>/data/menu-pack.json` 的外部数据包，按 packId 分组取 packVersion 最高者，
 *   外部包版本严格高于内置包时覆盖内置包（同版本仍用内置包）；外部包根目录即该目录，资源路径按包根解析；
 * - 预留活动包入口：构造参数 [requestedActivePackId] 返回用户选定的 packId（App 里存 SharedPreferences
 *   `menu_pack.active_pack_id`），找不到该包或版本不满足时回退到内置包。
 *
 * 0.2.5 起接入数据包更新链路（见 [PackInstaller] / [PackUpdateCoordinator]）：
 * - [reload]：重新读内置清单（外部包每次调用都会重新扫描目录），切换 / 回滚后由 Application 调用；
 * - [validatePack]：外部包结构校验（schemaVersion / minAppVersion / 必需文件是否存在）；
 * - [loadActiveRepository]：按当前活动包解析仓库，外部包损坏或解析失败时自动回落内置包。
 */
class MenuPackRepository(
    private val builtinAssets: AssetSource,
    private val externalRoot: File? = null,
    /** vc31：外部数据包首页轻量索引扫描缓存的目录（null = 不缓存）。 */
    private val homeIndexCacheDir: File? = null,
    private val requestedActivePackId: () -> String? = { null },
) {
    var builtinPack: MenuPack = loadBuiltinPack()
        private set

    /** 重载内置清单（外部包目录每次都是现扫，无缓存）。 */
    fun reload() {
        builtinPack = loadBuiltinPack()
    }

    private fun loadBuiltinPack(): MenuPack {
        val manifest = readManifest(builtinAssets, MenuPackFiles.DEFAULT_MANIFEST)
            ?: MenuPackManifest(
                packId = BUILTIN_PACK_ID,
                packVersion = 1,
                name = "HowToCook 内置数据包",
                recipeCount = 0,
                sources = listOf(MenuPackSource(sourceId = SourceIds.DEFAULT)),
            )
        val normalized = if (manifest.packId.isBlank()) manifest.copy(packId = BUILTIN_PACK_ID) else manifest
        return MenuPack(
            manifest = normalized,
            location = PackLocation.BUILTIN_ASSETS,
            rootDir = null,
            assetPrefix = "",
        )
    }

    /** 外部数据包（`filesDir/packs/<dir>/data/menu-pack.json`），当前没有下载逻辑，目录不存在时返回空。 */
    fun externalPacks(): List<MenuPack> {
        val root = externalRoot ?: return emptyList()
        if (!root.isDirectory) return emptyList()
        // 跳过隐藏目录：安装器解压中的 `.tmp-*` 半成品不作为数据包
        val dirs = root.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
            ?.sortedBy { it.name }
            ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val source = DirectoryAssetSource(dir)
            val manifest = readManifest(source, MenuPackFiles.DEFAULT_MANIFEST) ?: return@mapNotNull null
            if (manifest.packId.isBlank()) return@mapNotNull null
            MenuPack(
                manifest = manifest,
                location = PackLocation.EXTERNAL_DIR,
                rootDir = dir,
                assetPrefix = "",
            )
        }
    }

    /** 全部可用包：外部包 + 内置包（按 packId、packVersion 降序）。 */
    fun availablePacks(): List<MenuPack> {
        val all = ArrayList<MenuPack>()
        all.addAll(externalPacks())
        all.add(builtinPack)
        return all.sortedWith(
            compareBy<MenuPack> { it.packId }
                .thenByDescending { it.packVersion }
                .thenBy { if (it.isBuiltin) 0 else 1 },
        )
    }

    /**
     * 生效包列表：每个 packId 取 packVersion 最高者；同版本优先内置包。
     * 当前通常只有内置包一条（=「全部 / HowToCook / 新源」筛选的数据底座）。
     */
    fun activePacks(): List<MenuPack> =
        availablePacks()
            .groupBy { it.packId }
            .values
            .map { candidates ->
                candidates.sortedWith(
                    compareByDescending<MenuPack> { it.packVersion }.thenBy { if (it.isBuiltin) 0 else 1 },
                ).first()
            }
            .sortedBy { it.packId }

    /**
     * 当前活动包：优先用户选定（[requestedActivePackId]）且生效的包；否则内置包所属 packId 的生效包；
     * 再否则内置包。外部包版本不高于内置包时不会生效。
     */
    fun activePack(): MenuPack {
        val t0 = StartupTrace.nowMs()
        val active = activePacks()
        val t1 = StartupTrace.nowMs()
        val requested = requestedActivePackId()?.takeIf { it.isNotBlank() }
        val t2 = StartupTrace.nowMs()
        StartupTrace.markExtra(
            "pack_active_resolve",
            "available=${t1 - t0}ms requested=${t2 - t1}ms count=${active.size}",
        )
        if (requested != null) {
            active.firstOrNull { it.packId == requested }?.let { return it }
        }
        active.firstOrNull { it.packId == builtinPack.packId }?.let { return it }
        return active.firstOrNull() ?: builtinPack
    }

    /** 数据包根对应的 [AssetSource]：外部包走目录，内置包走 assets（可带前缀）。 */
    fun sourceFor(pack: MenuPack): AssetSource {
        if (pack.location == PackLocation.EXTERNAL_DIR && pack.rootDir != null) {
            return DirectoryAssetSource(pack.rootDir)
        }
        return PrefixedAssetSource(builtinAssets, pack.assetPrefix)
    }

    /** 以某个数据包打开菜谱仓库（数据文件路径相对包根解析）。 */
    fun openRepository(pack: MenuPack = activePack()): RecipeRepository =
        RecipeRepository(
            source = sourceFor(pack),
            files = pack.manifest.files,
            defaultSourceId = pack.primarySourceId,
            homeCacheDir = homeIndexCacheDir,
            homeCacheKey = "${pack.packId}-v${pack.packVersion}",
        )

    /**
     * 外部数据包结构校验（内置包恒返回 null）：
     * schemaVersion 必须为 1、packId 非空、minAppVersion（数据包要求的最低 App versionCode）满足、
     * recipes / search-index / placeholder 数据文件必须存在。返回 null 表示通过，否则为简短原因。
     */
    fun validatePack(pack: MenuPack, appVersionCode: Int = Int.MAX_VALUE): String? {
        val manifest = pack.manifest
        if (manifest.schemaVersion != PackManifestRules.SUPPORTED_SCHEMA) {
            return "清单格式不支持（schemaVersion=${manifest.schemaVersion}）"
        }
        if (manifest.packId.isBlank()) return "清单缺少 packId"
        if (manifest.minAppVersion > appVersionCode) {
            return "需要更新 App（minAppVersion=${manifest.minAppVersion}）"
        }
        if (pack.isBuiltin) return null
        val source = sourceFor(pack)
        val files = manifest.files
        if (files.recipes.isBlank() || !source.exists(files.recipes)) return "缺少 ${files.recipes}"
        if (files.searchIndex.isBlank() || !source.exists(files.searchIndex)) return "缺少 ${files.searchIndex}"
        if (files.placeholder.isBlank() || !source.exists(files.placeholder)) return "缺少 ${files.placeholder}"
        return null
    }

    /**
     * 解析当前活动包并返回可用仓库（会触发一次完整加载，请在 IO 线程调用）：
     * - 活动包是外部包且结构不合法 / 数据解析失败 → 自动回落到内置包（`fellBackToBuiltin = true`，
     *   `attemptedPack` 指向出问题的外部包，`fallbackReason` 写明原因）；
     * - 活动包是内置包（或内置包本身有问题）→ 与原有行为一致（内置包损坏时抛异常）。
     */
    fun loadActiveRepository(appVersionCode: Int = Int.MAX_VALUE): ActivePackLoad {
        val requested = activePack()
        if (!requested.isBuiltin) {
            val invalid = validatePack(requested, appVersionCode)
            if (invalid != null) {
                return fallbackToBuiltin(
                    requested,
                    "${requested.packId} v${requested.packVersion} 不可用：$invalid",
                )
            }
            val loaded = runCatching { openRepository(requested).also { it.preload() } }
            loaded.getOrNull()?.let { return ActivePackLoad(requested, it, false, null) }
            val error = loaded.exceptionOrNull()
            return fallbackToBuiltin(
                requested,
                "${requested.packId} v${requested.packVersion} 加载失败：${error?.message ?: error?.javaClass?.simpleName ?: "未知错误"}",
            )
        }
        val repo = openRepository(builtinPack)
        repo.preload()
        return ActivePackLoad(builtinPack, repo, false, null)
    }

    private fun fallbackToBuiltin(attempted: MenuPack, reason: String): ActivePackLoad {
        val repo = openRepository(builtinPack)
        repo.preload()
        return ActivePackLoad(builtinPack, repo, fellBackToBuiltin = true, fallbackReason = reason, attemptedPack = attempted)
    }

    /**
     * vc30：快速解析活动包（只读清单 / 做结构校验并打开仓库，**不**在调用线程解析 recipes.json / search-index）：
     * - 外部包结构不合法（schemaVersion / 必需文件缺失 / minAppVersion 不满足）→ 与 [loadActiveRepository] 一样直接回落内置包；
     * - 外部包结构合法但 JSON 内容损坏 → 先返回该外部包仓库，页面首屏加载失败时由 Application 回退内置包（同回落语义）；
     * - 内置包 → 直接打开仓库（首页走 `preloadHome()` 轻量索引，全量目录由首帧后后台补齐）。
     * 需要「解析成功才算可用」的调用方（切换 / 回滚数据包、PackUpdateCoordinator）仍走完整版 [loadActiveRepository]。
     */
    fun loadActiveRepositoryFast(appVersionCode: Int = Int.MAX_VALUE): ActivePackLoad {
        val t0 = StartupTrace.nowMs()
        val requested = activePack()
        val tActive = StartupTrace.nowMs()
        if (!requested.isBuiltin) {
            val invalid = validatePack(requested, appVersionCode)
            val tValidate = StartupTrace.nowMs()
            if (invalid != null) {
                return fallbackToBuiltinFast(
                    requested,
                    "${requested.packId} v${requested.packVersion} 不可用：$invalid",
                )
            }
            val repo = openRepository(requested)
            val tOpen = StartupTrace.nowMs()
            StartupTrace.markExtra(
                "pack_active_fast_done",
                "active=${tActive - t0}ms validate=${tValidate - tActive}ms open=${tOpen - tValidate}ms pack=${requested.packId} v${requested.packVersion}",
            )
            return ActivePackLoad(requested, repo, false, null)
        }
        return ActivePackLoad(builtinPack, openRepository(builtinPack), false, null)
    }

    private fun fallbackToBuiltinFast(attempted: MenuPack, reason: String): ActivePackLoad {
        val repo = openRepository(builtinPack)
        return ActivePackLoad(builtinPack, repo, fellBackToBuiltin = true, fallbackReason = reason, attemptedPack = attempted)
    }

    private fun readManifest(source: AssetSource, path: String): MenuPackManifest? {
        if (!source.exists(path)) return null
        val t0 = StartupTrace.nowMs()
        val manifest = runCatching {
            val text = source.open(path).use { it.readBytes().toString(Charsets.UTF_8) }
            HowToCookJson.decodeFromString(MenuPackManifest.serializer(), text)
        }.getOrNull()
        StartupTrace.markExtra(
            "pack_manifest_read",
            "path=$path dur=${StartupTrace.nowMs() - t0}ms ok=${manifest != null}",
        )
        return manifest
    }

    companion object {
        const val BUILTIN_PACK_ID = "builtin-v1"
    }
}

/**
 * 一次活动包解析的结果：
 * - [pack] / [repository]：实际生效的包与仓库（正常 = 活动包；被回落时 = 内置包）；
 * - [fellBackToBuiltin] / [fallbackReason]：是否发生了「外部包 → 内置包」自动回落；
 * - [attemptedPack]：本次原本要使用的包（回落时即出问题的外部包）。
 */
data class ActivePackLoad(
    val pack: MenuPack,
    val repository: RecipeRepository,
    val fellBackToBuiltin: Boolean,
    val fallbackReason: String?,
    val attemptedPack: MenuPack = pack,
)

/** 给 [AssetSource] 加统一路径前缀（预留给 `assets/packs/<packId>/` 形式的内置多包）。 */
class PrefixedAssetSource(
    private val base: AssetSource,
    private val prefix: String,
) : AssetSource {
    private fun resolve(path: String): String =
        if (prefix.isBlank()) path else "${prefix.trimEnd('/')}/$path"

    override fun exists(path: String): Boolean = base.exists(resolve(path))

    override fun open(path: String): java.io.InputStream = base.open(resolve(path))

    override fun list(dir: String): List<String> = base.list(resolve(dir))

    override fun uri(path: String): String? = base.uri(resolve(path))
}

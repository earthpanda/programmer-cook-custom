package com.yexingyu.howtocook.tv.data

import java.io.File

/** 一次检查远端清单的结果。 */
sealed class PackCheckOutcome {
    /** 24h 节流跳过（未发请求）。 */
    object Throttled : PackCheckOutcome()

    /** 离线 / 无网，跳过（未发请求）。 */
    object Offline : PackCheckOutcome()

    /** 已是最新。 */
    object UpToDate : PackCheckOutcome()

    /** 发现可用新版。 */
    data class Available(val manifest: RemotePackManifest) : PackCheckOutcome()

    /** 清单不适用（schema / minAppVersion / 版本更旧 / 字段非法）。 */
    data class Rejected(val decision: UpdateDecision, val reason: String) : PackCheckOutcome()

    /** 网络或解析失败；[reason] 已是可直接显示的完整短句（如「尚未发布菜单数据包（HTTP 404）」「网络请求失败（请求超时）」）。 */
    data class Failed(val reason: String) : PackCheckOutcome()
}

/** 一次下载 + 校验 + 安装 + 切换的结果。 */
sealed class PackInstallOutcome {
    data class Installed(
        val packId: String,
        val packVersion: Int,
        val recipeCount: Int,
        val sources: Int,
    ) : PackInstallOutcome()

    data class Failed(val message: String) : PackInstallOutcome()
}

/**
 * 菜单数据包更新协调器（纯 JVM，无 Android 依赖）：
 * - [checkForUpdate]：24h 节流（[PackUpdateSchedule]）→ 依次尝试候选地址（主地址 → 镜像，总预算 [checkBudgetMs]）→
 *   解析 → [PackManifestRules.decide]；发现新版时记到 [pendingUpdate] 供首页非模态提示；用户「稍后」记
 *   [PackStore.dismissPackVersion]；404 返回「尚未发布菜单数据包（HTTP 404）」，超时 / 明文 / DNS / 连接 / TLS
 *   各自归类（见 [PackNetworkErrors.shortReason]）；失败原因与每次尝试的 URL / 异常链写 [log]；
 * - [install]：按候选地址（manifest 的 `packUrl` → 镜像）下载 zip 到 cacheDir（先成功者胜出）→ [PackInstaller]
 *   校验并安装到 `packsRoot/<packId>-v<packVersion>/` → 写 `active_pack_id` → 回调 [onPackChanged] 重载活动包
 *   （返回 false 表示新包加载失败 → 自动回退）→ 清理旧外部包；任一步失败都保留原活动包并返回简短原因（可重试）。
 */
class PackUpdateCoordinator(
    private val packsRoot: File,
    private val cacheDir: File,
    private val store: PackStore,
    /** 取清单：URL、连接超时 ms、读取超时 ms。 */
    private val fetchManifest: (String, Int, Int) -> String,
    private val downloadPack: (String, File) -> Unit,
    private val onPackChanged: () -> Boolean = { true },
    private val isOnline: () -> Boolean = { true },
    private val manifestUrl: () -> String = { PackUpdateConfig.manifestUrl },
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** 失败 / 切换日志（默认丢弃；Android 侧接 Log.w，单测可捕获断言）。 */
    private val log: (String) -> Unit = {},
    /** 镜像兜底（顺序即尝试顺序；只对 https://github.com/ 主地址生效）。 */
    private val mirrors: List<PackMirror> = PackMirrors.DEFAULT,
    /** 一次检查的总时间预算（主地址 + 所有镜像合计，毫秒；超预算即停止尝试剩余线路）。 */
    private val checkBudgetMs: Long = DEFAULT_CHECK_BUDGET_MS,
) {
    /** 当前已发现但用户还没安装的新版（首页 / 设置页提示用）。 */
    @Volatile
    var pendingUpdate: RemotePackManifest? = null
        private set

    fun checkForUpdate(activePackVersion: Int, appVersionCode: Int, force: Boolean = false): PackCheckOutcome {
        if (!isOnline()) return PackCheckOutcome.Offline
        val now = clock()
        if (!force && !PackUpdateSchedule.shouldCheck(store.lastCheckAt, now)) return PackCheckOutcome.Throttled

        val primaryUrl = manifestUrl()
        val candidates = PackMirrors.candidates(primaryUrl, mirrors)
        val startAt = now
        var firstError: Throwable? = null
        var text: String? = null
        var usedUrl = primaryUrl
        var attempted = 0
        for (candidate in candidates) {
            val remaining = checkBudgetMs - (clock() - startAt)
            if (remaining < MIN_ATTEMPT_MS) {
                log("检查菜单数据包：总预算 ${checkBudgetMs}ms 已用完，跳过剩余线路（已试 $attempted/${candidates.size} 条）")
                break
            }
            val connect = minOf(PackNetwork.CONNECT_TIMEOUT_MS.toLong(), remaining).toInt().coerceAtLeast(1)
            val read = minOf(PackNetwork.READ_TIMEOUT_MS.toLong(), remaining).toInt().coerceAtLeast(1)
            attempted++
            try {
                text = fetchManifest(candidate, connect, read)
                usedUrl = candidate
                if (attempted > 1) log("检查菜单数据包：镜像线路可用 $candidate")
                break
            } catch (t: Throwable) {
                if (firstError == null) firstError = t
                log("检查菜单数据包失败（$candidate）：${PackNetworkErrors.chain(t)}")
            }
        }
        store.markChecked(clock())

        if (text == null) {
            val err = firstError
            val reason = when {
                err == null -> "请求超时"
                PackNetworkErrors.isNotFound(err) -> PackUpdateConfig.NOT_PUBLISHED_MESSAGE
                else -> "网络请求失败（${PackNetworkErrors.shortReason(err)}）"
            }
            log("检查菜单数据包最终失败：$reason（主地址 $primaryUrl，已试 $attempted/${candidates.size} 条线路）")
            return PackCheckOutcome.Failed(reason)
        }

        val remote = try {
            PackManifestRules.parse(text)
        } catch (t: Throwable) {
            pendingUpdate = null
            log("菜单数据包清单解析失败（$usedUrl）：${PackNetworkErrors.chain(t)}；内容前 160 字：${text.take(160)}")
            return PackCheckOutcome.Failed("清单解析失败")
        }
        val decision = PackManifestRules.decide(remote, activePackVersion, appVersionCode)
        return when (decision) {
            UpdateDecision.AVAILABLE -> {
                pendingUpdate = remote
                PackCheckOutcome.Available(remote)
            }
            UpdateDecision.NO_UPDATE -> {
                pendingUpdate = null
                PackCheckOutcome.UpToDate
            }
            else -> {
                pendingUpdate = null
                PackCheckOutcome.Rejected(decision, PackManifestRules.describe(decision, remote, activePackVersion, appVersionCode))
            }
        }
    }

    fun install(remote: RemotePackManifest, appVersionCode: Int): PackInstallOutcome {
        val expected = remote.toExpected()
        if (expected.size <= 0L || expected.sha256.isBlank()) {
            return PackInstallOutcome.Failed("清单缺少校验信息（sha256 / size）")
        }
        if (expected.minAppVersionCode > appVersionCode) {
            return PackInstallOutcome.Failed("需要更新 App（要求 versionCode ≥ ${expected.minAppVersionCode}）")
        }
        if (!isOnline()) return PackInstallOutcome.Failed("网络不可用，无法下载数据包")

        try {
            runCatching { cacheDir.mkdirs() }
            runCatching { packsRoot.mkdirs() }
            // 清理上次残留的下载半成品
            runCatching {
                cacheDir.listFiles { f -> f.isFile && f.name.startsWith("pack-") && f.name.endsWith(".zip") }
                    ?.forEach { it.delete() }
            }
            val zipFile = File(cacheDir, "pack-${PackInstaller.safeName(expected.packId)}-v${expected.packVersion}.zip")

            // 下载：先 manifest 的 packUrl，失败则逐一到镜像（镜像前缀 + packUrl），先成功者胜出
            val candidates = PackMirrors.candidates(remote.packUrl, mirrors)
            var firstError: Throwable? = null
            var downloaded = false
            for (candidate in candidates) {
                try {
                    runCatching { if (zipFile.exists()) zipFile.delete() }
                    downloadPack(candidate, zipFile)
                    if (zipFile.isFile && zipFile.length() > 0L) {
                        downloaded = true
                        if (candidate != remote.packUrl.trim()) log("数据包下载：镜像线路可用 $candidate")
                        break
                    }
                    log("下载菜单数据包失败（$candidate）：文件为空")
                } catch (t: Throwable) {
                    if (firstError == null) firstError = t
                    log("下载菜单数据包失败（$candidate）：${PackNetworkErrors.chain(t)}")
                    runCatching { if (zipFile.exists()) zipFile.delete() }
                }
            }
            if (!downloaded) {
                val err = firstError
                val message = when {
                    err == null -> "下载失败（文件为空）"
                    PackNetworkErrors.isNotFound(err) -> "下载失败（HTTP 404）"
                    else -> "下载失败（${PackNetworkErrors.shortReason(err)}）"
                }
                log("下载菜单数据包最终失败：$message（已试 ${candidates.size} 条线路）")
                return PackInstallOutcome.Failed(message)
            }

            return when (val result = PackInstaller.install(zipFile, packsRoot, expected, appVersionCode)) {
                is PackInstallResult.Failed -> {
                    log("安装菜单数据包失败：${result.reason} ${result.message}")
                    PackInstallOutcome.Failed(result.message)
                }
                is PackInstallResult.Installed -> {
                    val previousActive = store.activePackId
                    store.activePackId = result.packId
                    val switched = try {
                        onPackChanged()
                    } catch (t: Throwable) {
                        false
                    }
                    if (!switched) {
                        store.activePackId = previousActive
                        runCatching { result.packDir.deleteRecursively() }
                        runCatching { onPackChanged() }
                        return PackInstallOutcome.Failed("新数据包加载失败，已回退到原数据包")
                    }
                    cleanupOtherPacks(keep = result.packDir)
                    pendingUpdate = null
                    log("已切换到菜单数据包 ${result.packId} v${result.packVersion}（${result.recipeCount} 道 / ${result.sourceCount} 个来源）")
                    PackInstallOutcome.Installed(
                        packId = result.packId,
                        packVersion = result.packVersion,
                        recipeCount = result.recipeCount,
                        sources = result.sourceCount,
                    )
                }
            }
        } finally {
            runCatching {
                cacheDir.listFiles { f -> f.isFile && f.name.startsWith("pack-") && f.name.endsWith(".zip") }
                    ?.forEach { it.delete() }
            }
        }
    }

    /** 用户点「稍后」：记住推迟的包版本（同版本不再在首页提示）。 */
    fun dismiss(remote: RemotePackManifest) {
        store.dismissPackVersion(remote.packVersion)
    }

    /** 清理旧的外部数据包目录（内置包在 assets 里，不受影响）。 */
    private fun cleanupOtherPacks(keep: File) {
        val keepCanonical = runCatching { keep.canonicalFile }.getOrNull() ?: keep
        packsRoot.listFiles()?.forEach { file ->
            val canonical = runCatching { file.canonicalFile }.getOrElse { file }
            if (canonical != keepCanonical) runCatching { file.deleteRecursively() }
        }
    }

    companion object {
        /** 检查一次的总预算：主地址 + 所有镜像合计 25s（后台 / 手动检查都不会超过这个上限）。 */
        const val DEFAULT_CHECK_BUDGET_MS = 25_000L

        /** 剩余预算低于该值就不再开始新线路的尝试。 */
        const val MIN_ATTEMPT_MS = 500L
    }
}

package com.yexingyu.howtocook.tv

import android.util.Log
import com.yexingyu.howtocook.tv.data.AppUpdateCheckOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateConfig
import com.yexingyu.howtocook.tv.data.AppUpdateCoordinator
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadCoordinator
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadErrors
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadSession
import com.yexingyu.howtocook.tv.data.AppUpdateDownloader
import com.yexingyu.howtocook.tv.data.AppUpdateInstallOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateInstaller
import com.yexingyu.howtocook.tv.data.AppUpdateManifest
import com.yexingyu.howtocook.tv.data.AppUpdateVerifyOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateVerifier
import com.yexingyu.howtocook.tv.data.PackNetwork
import com.yexingyu.howtocook.tv.data.PackNetworkErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * App 自更新的 Android 侧入口（WP1.8–10）：
 * 检查 update.json（镜像回退）→ 镜像优先 + 4 段并行下载（失败/低速换镜像、可取消）→ 校验 → 调起系统安装器。
 * 与菜单数据包更新（[PackUpdateClient] / tag `menu-packs`）完全分离，日志 tag `HowToCookAppUpdate`。
 */
class AppUpdateClient(private val app: HowToCookApplication) {

    private val session = AppUpdateDownloadSession()

    private val coordinator: AppUpdateCoordinator by lazy {
        AppUpdateCoordinator(
            currentVersionCode = BuildConfig.VERSION_CODE,
            fetchManifest = { url, connectTimeoutMs, readTimeoutMs ->
                PackNetwork.fetchText(url, connectTimeoutMs, readTimeoutMs)
            },
            log = { message -> Log.w(TAG, message) },
        )
    }

    /** 当前应用版本显示：`v0.3.0 (12)`。 */
    fun currentVersionLabel(): String = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    /** 检查应用更新（IO 线程；网络失败归类成原因，不向 UI 抛异常）。 */
    suspend fun check(): AppUpdateCheckOutcome = withContext(Dispatchers.IO) {
        runCatching { coordinator.check() }.getOrElse { t ->
            AppUpdateCheckOutcome.Failed("网络请求失败（${PackNetworkErrors.shortReason(t)}）")
        }
    }

    /**
     * 下载安装包到 `cacheDir/app-updates/howtocooktv-<versionCode>.apk`：
     * 镜像优先逐条尝试（同一镜像内 4 段并行，失败/低速换下一条线路从头重下）；[onProgress] 回调在后台线程。
     */
    suspend fun download(
        manifest: AppUpdateManifest,
        onProgress: (downloaded: Long, total: Long, speedKb: Long) -> Unit,
    ): AppUpdateDownloadOutcome = withContext(Dispatchers.IO) {
        session.reset()
        val dir = File(app.cacheDir, AppUpdateConfig.DOWNLOAD_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            return@withContext AppUpdateDownloadOutcome.Failed("下载失败（无法创建下载目录）")
        }
        // 清理旧安装包（只保留本次下载目标）
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk") || file.name.contains(".apk.part"))) file.delete()
            }
        }
        val dest = File(dir, "howtocooktv-${manifest.versionCode}.apk")
        val downloader = AppUpdateDownloadCoordinator(
            downloadFrom = { url, file, size, progress ->
                AppUpdateDownloader.downloadFrom(url, file, size, session, progress)
            },
            log = { message -> Log.w(TAG, message) },
        )
        try {
            downloader.download(manifest, dest, onProgress)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            AppUpdateDownloadOutcome.Failed("下载失败（${AppUpdateDownloadErrors.reason(t)}）")
        }
    }

    /** 用户取消下载：标记取消并立即断开正在进行的连接（下载协程会抛 CancellationException）。 */
    fun cancelDownload() {
        session.cancel()
    }

    /** 安装前校验：size / sha256 / 包名 / versionCode / minSdk / 签名证书（IO 线程）。 */
    suspend fun verify(apkFile: File, manifest: AppUpdateManifest): AppUpdateVerifyOutcome = withContext(Dispatchers.IO) {
        runCatching {
            AppUpdateVerifier.verify(
                packageManager = app.packageManager,
                installedPackageName = app.packageName,
                deviceSdk = android.os.Build.VERSION.SDK_INT,
                apkFile = apkFile,
                manifest = manifest,
            )
        }.getOrElse { t ->
            AppUpdateVerifyOutcome.Failed("安装包校验失败（${PackNetworkErrors.shortReason(t)}）")
        }
    }

    /** 调起系统安装器（未授权「安装未知应用」→ NeedPermission，由调用方跳系统授权页）。 */
    fun install(apkFile: File): AppUpdateInstallOutcome = AppUpdateInstaller.install(app, apkFile)

    fun openUnknownSourcesSettings(): Boolean = AppUpdateInstaller.openUnknownSourcesSettings(app)

    companion object {
        private const val TAG = "HowToCookAppUpdate"
    }
}

/** 检查结果 → 设置页状态行 / Toast 文案。 */
fun AppUpdateCheckOutcome.summaryText(currentVersionName: String): String = when (this) {
    AppUpdateCheckOutcome.UpToDate -> "已是最新（当前 v$currentVersionName）"
    is AppUpdateCheckOutcome.Available -> "发现新版本 v${manifest.versionName}（当前 $currentVersionName）"
    is AppUpdateCheckOutcome.Failed -> reason
}

/** 清单版本显示：`v0.3.1 (13)`（设置页确认弹窗用）。 */
fun AppUpdateManifest.versionLabel(): String = "v$versionName ($versionCode)"

/** 安装包体积简短显示（B / KB / MB）。 */
fun formatUpdateSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

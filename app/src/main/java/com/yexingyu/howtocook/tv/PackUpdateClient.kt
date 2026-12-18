package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.PackCheckOutcome
import com.yexingyu.howtocook.tv.data.PackInstallOutcome
import com.yexingyu.howtocook.tv.data.PackUpdateCoordinator
import com.yexingyu.howtocook.tv.data.RemotePackManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 菜单数据包更新的 Android 侧入口：把 [PackUpdateCoordinator] 的阻塞操作放到 IO 线程，
 * 失败一律转成结果对象（不向 UI 抛异常；后台检查失败静默，手动检查给简短原因）。
 */
class PackUpdateClient(private val app: HowToCookApplication) {

    private val coordinator: PackUpdateCoordinator get() = app.updateCoordinator

    /** 已发现但未安装的新版（首页提示 / 设置页手动检查用）。 */
    val pendingUpdate: RemotePackManifest? get() = coordinator.pendingUpdate

    /** 启动后台检查（24h 节流；离线 / 失败静默，不阻塞进入）。 */
    suspend fun checkInBackground(activePackVersion: Int): PackCheckOutcome = withContext(Dispatchers.IO) {
        runCatching {
            coordinator.checkForUpdate(activePackVersion, BuildConfig.VERSION_CODE, force = false)
        }.getOrElse { PackCheckOutcome.Failed(it.message ?: "检查失败") }
    }

    /** 手动检查（忽略 24h 节流，立即查一次）。 */
    suspend fun checkManually(activePackVersion: Int): PackCheckOutcome = withContext(Dispatchers.IO) {
        runCatching {
            coordinator.checkForUpdate(activePackVersion, BuildConfig.VERSION_CODE, force = true)
        }.getOrElse { PackCheckOutcome.Failed(it.message ?: "检查失败") }
    }

    /** 下载 → 校验 → 安装 → 切换 → 清理旧包（失败保留原活动包并返回简短原因，可重试）。 */
    suspend fun install(remote: RemotePackManifest): PackInstallOutcome = withContext(Dispatchers.IO) {
        runCatching {
            coordinator.install(remote, BuildConfig.VERSION_CODE)
        }.getOrElse { PackInstallOutcome.Failed(it.message ?: "安装失败") }
    }

    /** 「稍后」：记住推迟的包版本，同版本不再在首页提示。 */
    fun dismiss(remote: RemotePackManifest) {
        coordinator.dismiss(remote)
    }
}

/**
 * 把检查结果转成一句简短中文提示（Toast / 设置页状态行用）。
 * 失败原因本身已是完整短句（「尚未发布菜单数据包（HTTP 404）」「网络请求失败（请求超时）」等），不再加前缀。
 */
fun PackCheckOutcome.summaryText(activePackVersion: Int): String = when (this) {
    PackCheckOutcome.Throttled -> "24 小时内已检查过，稍后自动检查"
    PackCheckOutcome.Offline -> "网络不可用，已跳过检查"
    PackCheckOutcome.UpToDate -> "已是最新（当前 v$activePackVersion）"
    is PackCheckOutcome.Available -> "发现新菜单数据包 v${manifest.packVersion}（当前 v$activePackVersion）"
    is PackCheckOutcome.Rejected -> reason
    is PackCheckOutcome.Failed -> reason
}

/** 数据包体积简短显示（B / KB / MB）。 */
fun formatPackSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

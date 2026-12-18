package com.yexingyu.howtocook.tv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * App 更新安装跳转（Android 侧）：
 * - 未授权「安装未知应用」→ 跳 `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`（返回 [AppUpdateInstallOutcome.NeedPermission]，
 *   用户授权后回到设置页再点一次即可）；
 * - 已授权 → `FileProvider`（authority `<packageName>.fileprovider`，provider_paths = cache-path `app-updates/`）
 *   生成 `content://` URI → `ACTION_VIEW` + MIME `application/vnd.android.package-archive` + `FLAG_GRANT_READ_URI_PERMISSION`
 *   （无 Activity 可处理时退回 `ACTION_INSTALL_PACKAGE`）。
 */
object AppUpdateInstaller {

    fun authority(packageName: String): String = packageName + AppUpdateConfig.FILE_PROVIDER_AUTHORITY_SUFFIX

    fun canInstallUnknownApps(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    /** 跳系统「安装未知应用」授权页（返回是否成功拉起）。 */
    fun openUnknownSourcesSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun install(context: Context, apkFile: File): AppUpdateInstallOutcome {
        if (!apkFile.isFile) return AppUpdateInstallOutcome.Failed("安装包文件不存在")
        if (!canInstallUnknownApps(context)) return AppUpdateInstallOutcome.NeedPermission
        val uri = runCatching { FileProvider.getUriForFile(context, authority(context.packageName), apkFile) }
            .getOrElse { return AppUpdateInstallOutcome.Failed("无法共享安装包文件（${it.javaClass.simpleName}）") }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, AppUpdateConfig.APK_MIME)
            .addFlags(flags)
        val launched = runCatching { context.startActivity(view); true }.getOrElse {
            runCatching { context.startActivity(legacyInstallIntent(uri, flags)); true }.getOrDefault(false)
        }
        return if (launched) AppUpdateInstallOutcome.Launched else AppUpdateInstallOutcome.Failed("未找到系统安装器")
    }

    /** 旧式 ACTION_INSTALL_PACKAGE 兜底（部分 TV 桌面只认这个 action；API 35 已标注 deprecated，保留兼容）。 */
    @Suppress("DEPRECATION")
    private fun legacyInstallIntent(uri: Uri, flags: Int): Intent =
        Intent(Intent.ACTION_INSTALL_PACKAGE)
            .setData(uri)
            .addFlags(flags)
            .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
}

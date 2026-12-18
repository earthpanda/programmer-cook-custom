package com.yexingyu.howtocook.tv.data

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * App 更新安装前校验（Android 侧）：
 * 1) 文件：大小 == 清单 size、SHA-256 == 清单 sha256（[AppUpdateVerifyRules.checkFile]）；
 * 2) 身份：`PackageManager.getPackageArchiveInfo`（下载的 APK）与 `getPackageInfo`（当前已安装应用）
 *    取包名 / versionCode / minSdk / 签名证书 SHA-256，按 [AppUpdateVerifyRules.checkIdentity] 比对
 *    （签名必须包含团队 key 证书 07d651df…62fc7 且与当前应用一致）。
 */
object AppUpdateVerifier {

    fun installedIdentity(packageManager: PackageManager, packageName: String): ApkIdentity? {
        val info = runCatching { packageManager.getPackageInfo(packageName, signingFlags()) }.getOrNull() ?: return null
        return info.toIdentity()
    }

    fun archiveIdentity(packageManager: PackageManager, apkFile: File): ApkIdentity? {
        val info = runCatching {
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, signingFlags())
        }.getOrNull() ?: return null
        return info.toIdentity()
    }

    fun verify(
        packageManager: PackageManager,
        installedPackageName: String,
        deviceSdk: Int,
        apkFile: File,
        manifest: AppUpdateManifest,
    ): AppUpdateVerifyOutcome {
        if (!apkFile.isFile) return AppUpdateVerifyOutcome.Failed("安装包文件不存在")
        val actualSize = apkFile.length()
        if (actualSize != manifest.size) {
            return AppUpdateVerifyOutcome.Failed("安装包大小不符（预期 ${manifest.size} 字节，实际 $actualSize 字节）")
        }
        val sha256 = runCatching { PackDigest.sha256(apkFile) }.getOrNull()
            ?: return AppUpdateVerifyOutcome.Failed("安装包读取失败")
        AppUpdateVerifyRules.checkFile(manifest.size, actualSize, manifest.sha256, sha256)?.let {
            return AppUpdateVerifyOutcome.Failed(it)
        }
        val installed = installedIdentity(packageManager, installedPackageName)
            ?: return AppUpdateVerifyOutcome.Failed("无法读取当前应用的签名信息")
        val archive = archiveIdentity(packageManager, apkFile)
            ?: return AppUpdateVerifyOutcome.Failed("安装包无法识别（不是有效的 APK）")
        AppUpdateVerifyRules.checkIdentity(manifest, installed, archive, deviceSdk)?.let {
            return AppUpdateVerifyOutcome.Failed(it)
        }
        return AppUpdateVerifyOutcome.Ok(sha256)
    }

    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun PackageInfo.toIdentity(): ApkIdentity = ApkIdentity(
        packageName = packageName.orEmpty(),
        versionCode = versionCodeLong(),
        versionName = versionName.orEmpty(),
        minSdk = applicationInfo?.minSdkVersion ?: 1,
        signerSha256 = signerHashes(),
    )

    @Suppress("DEPRECATION")
    private fun PackageInfo.versionCodeLong(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

    private fun PackageInfo.signerHashes(): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            signatures
        }
        return signatures.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}

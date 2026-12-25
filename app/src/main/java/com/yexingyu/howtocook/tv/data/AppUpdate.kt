package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException

/**
 * App 自更新（WP1.8–10，v0.3.0）——纯 Kotlin 逻辑层（无 Android 依赖，JVM 单测直接覆盖）：
 * - 清单地址固定 `https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json`
 *   （与菜单数据包固定 tag `menu-packs` 的 `pack-manifest.json` 分离）；可用 `-Phowtocook.updateManifestUrl=...` 覆盖 BuildConfig；
 * - 清单六字段：`schemaVersion=1` / `versionCode`(int) / `versionName`(string) / `apkUrl` / `size`(int 真值字节) / `sha256`(小写 64 hex)；
 * - `apkUrl` 必须属于本仓库 `releases/download/<tag>/<file>.apk`；`size` 5 MB–150 MB；`sha256` 小写 64 位；
 * - 镜像候选与 [PackMirrors] 同组（原地址 → gh-proxy.com → ghproxy.net → ghfast.top，前缀式）：
 *   清单按「原地址优先」逐条尝试，APK 按「镜像优先」逐条尝试（同一时刻只用一条线路，不做多镜像混合并发）；
 * - 同一镜像 4 段并行（HTTP Range）；失败或低速（<120 KB/s 持续 6 秒）→ 换下一条镜像从头重下；
 * - 安装前校验：size / sha256 / 包名 / versionCode / minSdk / 签名证书（团队 key 07d651df…62fc7）。
 */
object AppUpdateConfig {
    const val REPO_OWNER = "earthpanda"
    const val REPO_NAME = "programmer-cook-custom"
    const val REPO_SLUG = "$REPO_OWNER/$REPO_NAME"

    /** `/releases/latest/download` 目录（App 更新清单走 latest，菜单数据包走固定 tag `menu-packs`，两者分离）。 */
    const val RELEASE_LATEST_BASE = "https://github.com/$REPO_SLUG/releases/latest/download"

    /** App 更新清单固定地址（官方构建默认值；`-Phowtocook.updateManifestUrl=...` 可覆盖 BuildConfig.APP_UPDATE_MANIFEST_URL）。 */
    const val DEFAULT_MANIFEST_URL = "$RELEASE_LATEST_BASE/update.json"

    /** apkUrl 必须以此前缀开头：本仓库 releases/download/<tag>/<file>.apk。 */
    const val RELEASES_DOWNLOAD_PREFIX = "https://github.com/$REPO_SLUG/releases/download/"

    /** 清单 HTTP 404（Release 尚未发布 update.json）时的精确提示文案。 */
    const val NOT_PUBLISHED_MESSAGE = "尚未发布应用更新清单（HTTP 404）"

    /** 安装包大小合法区间：5 MB – 150 MB（当前 release APK ≈ 34 MB）。 */
    const val MIN_APK_BYTES = 5L * 1024 * 1024
    const val MAX_APK_BYTES = 150L * 1024 * 1024

    /** 全系列统一签名证书 SHA-256（小写）；安装前必须与安装包签名一致。 */
    const val EXPECTED_SIGNER_SHA256 = "07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7"

    const val APK_MIME = "application/vnd.android.package-archive"
    const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"
    const val DOWNLOAD_DIR_NAME = "app-updates"
    const val DOWNLOAD_PROGRESS_INTERVAL_MS = 200L

    @Volatile
    var manifestUrl: String = defaultManifestUrl()

    fun defaultManifestUrl(): String =
        runCatching { BuildConfig.APP_UPDATE_MANIFEST_URL }.getOrNull()?.takeIf { it.isNotBlank() } ?: DEFAULT_MANIFEST_URL

    fun resetManifestUrl() {
        manifestUrl = defaultManifestUrl()
    }
}

/** 应用更新清单（update.json 六字段）。 */
data class AppUpdateManifest(
    val schemaVersion: Int,
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val size: Long,
    val sha256: String,
)

/** 检查结果（设置页状态行 / Toast 用）。 */
sealed class AppUpdateCheckOutcome {
    /** 已是最新（清单 versionCode ≤ 当前）。 */
    object UpToDate : AppUpdateCheckOutcome()

    /** 发现新版本（清单 versionCode > 当前）。 */
    data class Available(val manifest: AppUpdateManifest) : AppUpdateCheckOutcome()

    /** 检查失败或清单非法（[reason] 为完整中文短句）。 */
    data class Failed(val reason: String) : AppUpdateCheckOutcome()
}

/** 安装包下载结果。 */
sealed class AppUpdateDownloadOutcome {
    data class Success(val file: File, val mirror: String) : AppUpdateDownloadOutcome()
    data class Failed(val reason: String) : AppUpdateDownloadOutcome()
}

/** 安装前校验结果。 */
sealed class AppUpdateVerifyOutcome {
    data class Ok(val sha256: String) : AppUpdateVerifyOutcome()
    data class Failed(val reason: String) : AppUpdateVerifyOutcome()
}

/** 安装跳转结果。 */
sealed class AppUpdateInstallOutcome {
    /** 已调起系统安装器（ACTION_VIEW / ACTION_INSTALL_PACKAGE）。 */
    object Launched : AppUpdateInstallOutcome()

    /** 未授权「安装未知应用」：已跳系统授权页，用户授权后需重试。 */
    object NeedPermission : AppUpdateInstallOutcome()

    data class Failed(val reason: String) : AppUpdateInstallOutcome()
}

/** update.json 严格校验（六字段），纯函数。 */
object AppUpdateRules {
    const val SUPPORTED_SCHEMA = 1

    private val SHA256_LOWER = Regex("^[0-9a-f]{64}$")
    private val VERSION_NAME = Regex("^[A-Za-z0-9._+-]{1,32}$")
    private val TAG_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
    private val APK_FILE_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}\\.apk$")
    private val CONTROL = Regex("[\\u0000-\\u001F\\u007F]")

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 解析 + 严格校验 update.json 并给出结果：
     * - schemaVersion 必须为整数 1；
     * - versionCode 必须为正整数；`versionCode > currentVersionCode` → [AppUpdateCheckOutcome.Available]，
     *   否则（同版本 / 更旧）→ [AppUpdateCheckOutcome.UpToDate]；
     * - versionName 非空且为 1..32 位 `A-Za-z0-9._+-`；
     * - apkUrl 必须为本仓库 `releases/download/<tag>/<file>.apk`（无 query / fragment）；
     * - sha256 必须为 64 位小写十六进制；size 必须在 5 MB–150 MB 之间。
     * 任何不合法都返回 [AppUpdateCheckOutcome.Failed]，reason 指明具体字段。
     */
    fun parseAndValidate(text: String, currentVersionCode: Int): AppUpdateCheckOutcome {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return AppUpdateCheckOutcome.Failed("应用更新清单无效：不是 JSON 对象")
        val schema = root.intValue("schemaVersion")
            ?: return AppUpdateCheckOutcome.Failed("应用更新清单无效：缺少 schemaVersion 或不是整数")
        if (schema != SUPPORTED_SCHEMA) {
            return AppUpdateCheckOutcome.Failed("应用更新清单无效：schemaVersion 不受支持（需 $SUPPORTED_SCHEMA，实际 $schema）")
        }
        val versionCode = root.intValue("versionCode")
            ?: return AppUpdateCheckOutcome.Failed("应用更新清单无效：缺少 versionCode 或不是整数")
        if (versionCode <= 0) {
            return AppUpdateCheckOutcome.Failed("应用更新清单无效：versionCode 非法（$versionCode）")
        }
        val versionName = root.stringValue("versionName")?.trim().orEmpty()
        if (versionName.isEmpty() || !VERSION_NAME.matches(versionName)) {
            return AppUpdateCheckOutcome.Failed("应用更新清单无效：versionName 非法（需 1–32 位字母数字 . _ + -）")
        }
        val apkUrl = root.stringValue("apkUrl")?.trim().orEmpty()
        apkUrlProblem(apkUrl)?.let { return AppUpdateCheckOutcome.Failed("应用更新清单无效：$it") }
        val sha = root.stringValue("sha256")?.trim().orEmpty()
        if (!SHA256_LOWER.matches(sha)) {
            return AppUpdateCheckOutcome.Failed("应用更新清单无效：sha256 非法（需 64 位小写十六进制）")
        }
        val size = root.longValue("size")
            ?: return AppUpdateCheckOutcome.Failed("应用更新清单无效：缺少 size 或不是整数")
        if (size < AppUpdateConfig.MIN_APK_BYTES || size > AppUpdateConfig.MAX_APK_BYTES) {
            return AppUpdateCheckOutcome.Failed(
                "应用更新清单无效：size 超出允许范围（5–150 MB，实际 $size 字节）",
            )
        }
        val manifest = AppUpdateManifest(schema, versionCode, versionName, apkUrl, size, sha)
        return if (versionCode > currentVersionCode) {
            AppUpdateCheckOutcome.Available(manifest)
        } else {
            AppUpdateCheckOutcome.UpToDate
        }
    }

    /**
     * apkUrl 合法性：`https://github.com/earthpanda/programmer-cook-custom/releases/download/<tag>/<file>.apk`
     * （tag / 文件名仅 `A-Za-z0-9._-`，无 query / fragment / 空白 / 控制字符，禁止 `..`）。合法返回 null。
     */
    fun apkUrlProblem(url: String): String? {
        if (url.isEmpty()) return "apkUrl 缺失"
        val prefix = AppUpdateConfig.RELEASES_DOWNLOAD_PREFIX
        if (!url.startsWith(prefix)) {
            return "apkUrl 必须属于本仓库 releases（$prefix<tag>/<file>.apk）"
        }
        val rest = url.substring(prefix.length)
        if (rest.any { it == '?' || it == '#' || it.isWhitespace() } || CONTROL.containsMatchIn(rest)) {
            return "apkUrl 非法（不允许 query / fragment / 空白或控制字符）"
        }
        val segments = rest.split('/')
        if (segments.size != 2) return "apkUrl 非法（路径应为 <tag>/<file>.apk）"
        val tag = segments[0]
        val file = segments[1]
        if (tag == "." || tag == ".." || !TAG_REGEX.matches(tag)) return "apkUrl 非法（tag 名不合法：$tag）"
        if (!APK_FILE_REGEX.matches(file) || file.contains("..")) return "apkUrl 非法（文件名需为 <name>.apk：$file）"
        return null
    }

    private fun JsonObject.intValue(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.content.toIntOrNull()
    }

    private fun JsonObject.longValue(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.content.toLongOrNull()
    }

    private fun JsonObject.stringValue(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.content
    }
}

/** 应用更新镜像候选（与 [PackMirrors] 同组：gh-proxy.com → ghproxy.net → ghfast.top，前缀式）。 */
object AppUpdateMirrors {
    val DEFAULT: List<PackMirror> = PackMirrors.DEFAULT

    /** 清单候选：原地址优先 → 镜像（非 GitHub 地址只有原地址，供测试 / 内网覆盖）。 */
    fun manifestCandidates(
        url: String = AppUpdateConfig.manifestUrl,
        mirrors: List<PackMirror> = DEFAULT,
    ): List<String> = PackMirrors.candidates(url, mirrors)

    /**
     * APK 候选：**镜像优先**（先 gh-proxy.com → ghproxy.net → ghfast.top，原地址兜底）——
     * GitHub 直连在国内常被限速 / 超时；非 GitHub 地址（测试 / 内网）只试原地址。
     */
    fun apkCandidates(apkUrl: String, mirrors: List<PackMirror> = DEFAULT): List<String> {
        val primary = apkUrl.trim()
        if (primary.isEmpty()) return emptyList()
        if (!primary.startsWith(PackMirrors.GITHUB_PREFIX)) return listOf(primary)
        val out = ArrayList<String>()
        for (mirror in mirrors) {
            val derived = PackMirrors.mirrorUrl(primary, mirror.prefix) ?: continue
            if (derived !in out) out.add(derived)
        }
        if (primary !in out) out.add(primary)
        return out
    }

    /** 线路显示名：镜像名 / github.com / 自定义地址。 */
    fun label(url: String, mirrors: List<PackMirror> = DEFAULT): String {
        val trimmed = url.trim()
        for (mirror in mirrors) {
            val prefix = mirror.prefix.trim().trimEnd('/') + "/"
            if (trimmed.startsWith(prefix)) return mirror.name
        }
        return if (trimmed.startsWith(PackMirrors.GITHUB_PREFIX)) "github.com" else "自定义地址"
    }
}

/** 一段 Range 区间（[start]..[endInclusive] 均为闭区间，字节偏移）。 */
data class RangePart(
    val index: Int,
    val start: Long,
    val endInclusive: Long,
    val length: Long,
)

/** 4 段并行下载的区间规划（纯函数）。 */
object AppUpdateDownloadPlan {
    const val PARALLEL_PARTS = 4

    /** ≥4 MB 才切 4 段（小包单段直下；4 段并行对国内镜像提速明显）。 */
    const val MIN_SIZE_FOR_PARALLEL = 4L * 1024 * 1024

    /** 把 [size] 切成连续的 [parallelParts] 段（默认 4）：覆盖完整、无重叠、无空隙；<4 MB 或 size≤0 时退化为 1 段 / 空。 */
    fun parts(size: Long, parallelParts: Int = PARALLEL_PARTS): List<RangePart> {
        if (size <= 0L) return emptyList()
        val count = if (size >= MIN_SIZE_FOR_PARALLEL && parallelParts > 1) parallelParts else 1
        val chunk = (size + count - 1) / count
        val out = ArrayList<RangePart>(count)
        var start = 0L
        for (index in 0 until count) {
            if (start >= size) break
            val end = minOf(start + chunk, size) - 1
            out.add(RangePart(index, start, end, end - start + 1))
            start = end + 1
        }
        return out
    }

    /** `Range: bytes=<start>-<end>` 请求头。 */
    fun rangeHeader(part: RangePart): String = "bytes=${part.start}-${part.endInclusive}"
}

/** 低速 / 换线路决策（纯函数，单测覆盖）。 */
object AppUpdatePolicy {
    /** 低速阈值：<120 KB/s 持续 6 秒 → 换下一个镜像。 */
    const val LOW_SPEED_BYTES_PER_SEC = 120L * 1024L
    const val LOW_SPEED_WINDOW_MS = 6_000L

    /** 已下到距终点 512 KB 以内时不再因低速切换（避免快下完时误切）。 */
    const val END_GUARD_BYTES = 512L * 1024L

    /**
     * 是否判为「线路过慢」：已跑满 6 秒、平均速度 < 120 KB/s，且剩余量 > 512 KB。
     * 判定基于当前镜像本次尝试的**累计已下字节 / 耗时**（从头重下的尝试分别记录耗时）。
     */
    fun isTooSlow(elapsedMs: Long, downloadedBytes: Long, totalBytes: Long): Boolean {
        if (elapsedMs < LOW_SPEED_WINDOW_MS) return false
        if (downloadedBytes < 0L) return false
        if (totalBytes > 0L && downloadedBytes >= totalBytes - END_GUARD_BYTES) return false
        return downloadedBytes * 1000L / elapsedMs < LOW_SPEED_BYTES_PER_SEC
    }

    /** 当前平均速度（KB/s，整数）。 */
    fun speedKbPerSec(downloadedBytes: Long, elapsedMs: Long): Long =
        if (elapsedMs <= 0L || downloadedBytes <= 0L) 0L else (downloadedBytes * 1000L / elapsedMs) / 1024L

    /** 下一条候选线路下标；已无下一条返回 null（终止并上报失败）。 */
    fun nextCandidate(currentIndex: Int, candidateCount: Int): Int? =
        if (currentIndex + 1 < candidateCount) currentIndex + 1 else null

    /** 下载进度百分比（0..100）。 */
    fun percent(downloadedBytes: Long, totalBytes: Long): Int =
        if (totalBytes <= 0L) 0 else ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
}

/** 安装包下载异常类型。 */
enum class AppUpdateDownloadErrorKind {
    /** 低速（<120 KB/s 持续 6 秒）触发换镜像。 */
    LOW_SPEED,

    /** 线路不支持 Range 分段（返回 HTTP 200）→ 换镜像。 */
    RANGE_UNSUPPORTED,

    /** HTTP 非 2xx。 */
    HTTP_STATUS,

    /** 分块长度不符 / 合并后大小不符。 */
    INCOMPLETE,

    IO,
}

/** 下载阶段异常（[message] 为中文短原因，可直接展示）。 */
class AppUpdateDownloadException(
    val kind: AppUpdateDownloadErrorKind,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/** 下载阶段错误 → 中文短原因（失败换镜像时用；最终失败拼成「下载失败（…）」）。 */
object AppUpdateDownloadErrors {
    fun reason(t: Throwable): String = when {
        t is AppUpdateDownloadException -> t.message?.takeIf { it.isNotBlank() } ?: "下载异常"
        else -> PackNetworkErrors.shortReason(t)
    }

    fun isSlow(t: Throwable): Boolean = t is AppUpdateDownloadException && t.kind == AppUpdateDownloadErrorKind.LOW_SPEED

    fun httpCode(t: Throwable): Int? = (t as? AppUpdateDownloadException)?.let { e ->
        e.message?.removePrefix("HTTP ")?.toIntOrNull()
    }
}

/**
 * 清单检查协调器（纯 JVM，可注入 fetch / now 做单测）：
 * 按 [AppUpdateMirrors.manifestCandidates] 逐条尝试（原地址 → 镜像），总预算默认 25s；
 * 404 → 「尚未发布应用更新清单（HTTP 404）」；超时 / DNS / 连接 / TLS 归类进「网络请求失败（…）」；
 * 每次失败写日志（URL + 异常链），最终失败写汇总。解析校验失败直接返回（不再逐条重试）。
 */
class AppUpdateCoordinator(
    private val currentVersionCode: Int,
    private val fetchManifest: (url: String, connectTimeoutMs: Int, readTimeoutMs: Int) -> String,
    private val manifestUrl: () -> String = { AppUpdateConfig.manifestUrl },
    private val mirrors: List<PackMirror> = AppUpdateMirrors.DEFAULT,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val checkBudgetMs: Long = DEFAULT_CHECK_BUDGET_MS,
    private val log: (String) -> Unit = {},
) {
    fun check(): AppUpdateCheckOutcome {
        val primary = manifestUrl().trim()
        val candidates = AppUpdateMirrors.manifestCandidates(primary, mirrors)
        if (candidates.isEmpty()) return AppUpdateCheckOutcome.Failed("应用更新清单地址无效")
        val deadline = now() + checkBudgetMs
        var attempted = 0
        var lastError: Throwable? = null
        for (candidate in candidates) {
            val remaining = deadline - now()
            if (remaining < MIN_ATTEMPT_MS) {
                log("检查应用更新：总预算 ${checkBudgetMs}ms 用尽，跳过剩余线路")
                break
            }
            attempted++
            val connect = minOf(CONNECT_TIMEOUT_MS.toLong(), remaining).toInt().coerceAtLeast(1)
            val read = minOf(READ_TIMEOUT_MS.toLong(), remaining).toInt().coerceAtLeast(1)
            try {
                val text = fetchManifest(candidate, connect, read)
                val outcome = AppUpdateRules.parseAndValidate(text, currentVersionCode)
                if (outcome is AppUpdateCheckOutcome.Failed) {
                    log("应用更新清单非法（$candidate）：${outcome.reason}")
                    return outcome
                }
                log("检查应用更新成功（${AppUpdateMirrors.label(candidate, mirrors)}）")
                return outcome
            } catch (t: Throwable) {
                lastError = t
                log("检查应用更新失败（$candidate）：${PackNetworkErrors.chain(t)}")
            }
        }
        val reason = when {
            lastError == null -> "请求超时"
            PackNetworkErrors.isNotFound(lastError) -> AppUpdateConfig.NOT_PUBLISHED_MESSAGE
            else -> "网络请求失败（${PackNetworkErrors.shortReason(lastError)}）"
        }
        log("检查应用更新最终失败：$reason（主地址 $primary，已试 $attempted/${candidates.size} 条线路）")
        return AppUpdateCheckOutcome.Failed(reason)
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 6_000
        const val READ_TIMEOUT_MS = 12_000
        const val DEFAULT_CHECK_BUDGET_MS = 25_000L
        const val MIN_ATTEMPT_MS = 500L
    }
}

/**
 * 安装包下载协调器（纯 JVM，可注入单线路下载器做单测）：
 * 按 [AppUpdateMirrors.apkCandidates]（镜像优先 → 直连）逐条尝试；**每次只使用一条线路**（同一镜像内 4 段并行），
 * 该线路失败或低速 → 删掉半成品 → 换下一条线路**从头重下**；全部失败返回「下载失败（原因）」。
 * 用户取消（[CancellationException]）直接向上抛，不换线路。
 */
class AppUpdateDownloadCoordinator(
    private val downloadFrom: suspend (
        url: String,
        dest: File,
        size: Long,
        progress: (downloaded: Long, total: Long, speedKb: Long) -> Unit,
    ) -> Unit,
    private val mirrors: List<PackMirror> = AppUpdateMirrors.DEFAULT,
    private val log: (String) -> Unit = {},
    private val onAttempt: (index: Int, label: String, candidateCount: Int) -> Unit = { _, _, _ -> },
) {
    suspend fun download(
        manifest: AppUpdateManifest,
        dest: File,
        progress: (downloaded: Long, total: Long, speedKb: Long) -> Unit,
    ): AppUpdateDownloadOutcome {
        val candidates = AppUpdateMirrors.apkCandidates(manifest.apkUrl, mirrors)
        if (candidates.isEmpty()) return AppUpdateDownloadOutcome.Failed("安装包下载地址无效")
        var lastReason = "未知原因"
        for ((index, url) in candidates.withIndex()) {
            val label = AppUpdateMirrors.label(url, mirrors)
            onAttempt(index, label, candidates.size)
            try {
                downloadFrom(url, dest, manifest.size, progress)
                log("安装包下载完成（线路 $label，${dest.length()} 字节）")
                return AppUpdateDownloadOutcome.Success(dest, label)
            } catch (c: CancellationException) {
                runCatching { dest.delete() }
                throw c
            } catch (t: Throwable) {
                runCatching { dest.delete() }
                lastReason = AppUpdateDownloadErrors.reason(t)
                log("安装包下载失败（$url）：${PackNetworkErrors.chain(t)}")
                if (AppUpdatePolicy.nextCandidate(index, candidates.size) == null) break
                log("切换下一条线路从头重下（原因：$lastReason）")
            }
        }
        return AppUpdateDownloadOutcome.Failed("下载失败（$lastReason）")
    }
}

/** APK 身份信息（已安装应用 / 下载的安装包），用于安装前比对。 */
data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    /** 签名证书 SHA-256 集合（小写十六进制）。 */
    val signerSha256: Set<String>,
)

/** 安装前校验规则（纯函数）：size / sha256 / 包名 / versionCode / minSdk / 签名证书。 */
object AppUpdateVerifyRules {

    /** 文件校验（size 必须等于清单真值；sha256 必须一致）。合法返回 null，否则返回中文原因。 */
    fun checkFile(expectedSize: Long, actualSize: Long, expectedSha256: String, actualSha256: String): String? {
        if (actualSize != expectedSize) {
            return "安装包大小不符（预期 $expectedSize 字节，实际 $actualSize 字节）"
        }
        if (!expectedSha256.trim().equals(actualSha256.trim(), ignoreCase = true)) {
            return "安装包校验失败（SHA-256 不一致）"
        }
        return null
    }

    /**
     * 身份校验：包名 == 已安装应用、versionCode == 清单值且 > 已安装、minSdk ≤ 设备 SDK、
     * 安装包签名包含团队 key 证书（[expectedSignerSha256]）且与已安装应用签名一致。
     */
    fun checkIdentity(
        manifest: AppUpdateManifest,
        installed: ApkIdentity,
        archive: ApkIdentity,
        deviceSdk: Int,
        expectedSignerSha256: String = AppUpdateConfig.EXPECTED_SIGNER_SHA256,
    ): String? {
        if (archive.packageName != installed.packageName) {
            return "安装包应用标识不符（${archive.packageName} ≠ ${installed.packageName}）"
        }
        if (archive.versionCode != manifest.versionCode.toLong()) {
            return "安装包版本号与清单不一致（安装包 ${archive.versionCode}，清单 ${manifest.versionCode}）"
        }
        if (archive.versionCode <= installed.versionCode) {
            return "安装包版本不高于当前版本（安装包 ${archive.versionCode}，当前 ${installed.versionCode}）"
        }
        if (archive.minSdk > deviceSdk) {
            return "安装包要求更高的系统版本（minSdk ${archive.minSdk}，当前设备 $deviceSdk）"
        }
        if (archive.signerSha256.isEmpty()) return "安装包缺少签名信息"
        val normalized = archive.signerSha256.map { it.lowercase() }.toSet()
        val expected = expectedSignerSha256.trim().lowercase()
        if (expected !in normalized) {
            return "安装包签名证书不受信任（需 ${expected.take(8)}…${expected.takeLast(4)}）"
        }
        val installedSigners = installed.signerSha256.map { it.lowercase() }.toSet()
        if (installedSigners.isNotEmpty() && !normalized.all { it in installedSigners }) {
            return "安装包签名与当前应用不一致"
        }
        return null
    }
}

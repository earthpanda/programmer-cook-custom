package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.BuildConfig
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

/**
 * 菜单数据包「远端清单」（GitHub Release 上的 `pack-manifest.json`）与更新判定规则。
 *
 * 与调研草案 `pack-manifest.draft.json` 兼容但做了精简：
 * - 保留 `schemaVersion` / `packId` / `packVersion` / `generatedAt` / `minAppVersionCode` /
 *   `recipeCount` / `sources[].{sourceId,displayName,license,licenseName,licenseUrl,...}` /
 *   `packUrl` / `sha256` / `size`；
 * - 草案里的 `packName` / `channel` / `generator` / `artifacts` / `compatibility` / `rollback` 等
 *   附加字段一律忽略（`HowToCookJson` 打开 `ignoreUnknownKeys`）；
 * - `schemaVersion` 固定为 1，`packVersion` 为递增整数（与 App 内 [MenuPackManifest.packVersion] 同口径），
 *   `minAppVersionCode` 为最低 App versionCode（0 = 不限）。
 * - 各整数字段用 [FlexibleIntSerializer] 容错：JSON 里写成数字字符串（如 `"3"`）也按 Int 接受；
 *   非整数写法（`"3.5"` / `"0.0.0-test+1"` / `"abc"`）仍拒绝。
 *
 * 全部为纯 Kotlin（无 Android 依赖），JVM 单测直接覆盖解析 / 拒绝 / 版本比较。
 */
@Serializable
data class RemotePackManifest(
    @Serializable(with = FlexibleIntSerializer::class)
    val schemaVersion: Int = 0,
    val packId: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val packVersion: Int = 0,
    val generatedAt: String? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val minAppVersionCode: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val recipeCount: Int = 0,
    val sources: List<RemotePackSource> = emptyList(),
    /** 数据包 zip 的下载地址。 */
    val packUrl: String = "",
    /** 数据包 zip 的 SHA-256（64 位十六进制）。 */
    val sha256: String = "",
    /** 数据包 zip 的字节数。 */
    val size: Long = 0,
)

@Serializable
data class RemotePackSource(
    val sourceId: String = "",
    val displayName: String = "",
    val url: String = "",
    val author: String = "",
    val license: String = "",
    val licenseName: String = "",
    val licenseUrl: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val recipeCount: Int = 0,
) {
    val displayLabel: String get() = displayName.ifBlank { sourceId }
}

/** 远端清单判定结果。 */
enum class UpdateDecision {
    AVAILABLE,
    NO_UPDATE,
    OLDER_VERSION,
    UNSUPPORTED_SCHEMA,
    INCOMPATIBLE_MIN_APP,
    INVALID,
}

object PackManifestRules {
    const val SUPPORTED_SCHEMA = 1
    private val PACK_ID_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun parse(json: String): RemotePackManifest =
        HowToCookJson.decodeFromString(RemotePackManifest.serializer(), json)

    /** 版本比较：候选版本是否严格高于当前版本。 */
    fun isNewer(candidate: Int, current: Int): Boolean = candidate > current

    /** 结构校验（不含 schema / minAppVersion 兼容性判定）：返回 null 表示合法，否则为简短原因。 */
    fun validate(remote: RemotePackManifest): String? {
        if (!PACK_ID_REGEX.matches(remote.packId)) return "packId 非法"
        if (remote.packVersion <= 0) return "packVersion 非法"
        if (!SHA256_REGEX.matches(remote.sha256)) return "sha256 非法"
        if (remote.size <= 0L) return "size 非法"
        if (!remote.packUrl.startsWith("https://") && !remote.packUrl.startsWith("http://")) return "packUrl 非法"
        if (remote.recipeCount < 0) return "recipeCount 非法"
        return null
    }

    /**
     * 更新条件：`schemaVersion == 1 && packVersion > 当前活动包 packVersion && minAppVersionCode <= 当前 versionCode`。
     */
    fun decide(remote: RemotePackManifest, activePackVersion: Int, appVersionCode: Int): UpdateDecision {
        if (remote.schemaVersion != SUPPORTED_SCHEMA) return UpdateDecision.UNSUPPORTED_SCHEMA
        if (validate(remote) != null) return UpdateDecision.INVALID
        if (remote.minAppVersionCode > appVersionCode) return UpdateDecision.INCOMPATIBLE_MIN_APP
        return when {
            isNewer(remote.packVersion, activePackVersion) -> UpdateDecision.AVAILABLE
            remote.packVersion == activePackVersion -> UpdateDecision.NO_UPDATE
            else -> UpdateDecision.OLDER_VERSION
        }
    }

    fun describe(
        decision: UpdateDecision,
        remote: RemotePackManifest,
        activePackVersion: Int,
        appVersionCode: Int,
    ): String = when (decision) {
        UpdateDecision.AVAILABLE -> "发现新菜单数据包 v${remote.packVersion}（当前 v$activePackVersion）"
        UpdateDecision.NO_UPDATE -> "已是最新（v$activePackVersion）"
        UpdateDecision.OLDER_VERSION -> "服务器清单版本更旧（v${remote.packVersion} < 当前 v$activePackVersion），已忽略"
        UpdateDecision.UNSUPPORTED_SCHEMA ->
            "清单格式不支持（schemaVersion=${remote.schemaVersion}，需要 $SUPPORTED_SCHEMA）"
        UpdateDecision.INCOMPATIBLE_MIN_APP ->
            "需要更新 App（要求 versionCode ≥ ${remote.minAppVersionCode}，当前 $appVersionCode）"
        UpdateDecision.INVALID -> validate(remote) ?: "清单不完整"
    }
}

object PackUpdateConfig {
    /**
     * 默认检查地址常量（0.2.7 起改用 **固定 tag `menu-packs`**，不用 `releases/latest`——
     * 后者会被以后的 App APK Release 抢占；数据包固定发布在
     * `https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/` 下）。
     * 构建时可用 `-Phowtocook.packManifestUrl=...` 覆盖 BuildConfig.PACK_MANIFEST_URL（测试 / 内测地址），
     * 运行期也可直接改 [manifestUrl]。
     */
    const val DEFAULT_MANIFEST_URL =
        "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"

    /** GitHub 仓库 / 固定 tag 的目录（数据包 zip 与 manifest 都放这里；供文档 / 测试对齐）。 */
    const val RELEASE_TAG_BASE_URL =
        "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs"

    /** 检查清单遇到 HTTP 404（Release 尚未发布数据包）时的精确提示文案：设置页 / Toast / 日志统一用它。 */
    const val NOT_PUBLISHED_MESSAGE = "尚未发布菜单数据包（HTTP 404）"

    @Volatile
    var manifestUrl: String = defaultManifestUrl()

    fun defaultManifestUrl(): String =
        runCatching { BuildConfig.PACK_MANIFEST_URL }.getOrNull()?.takeIf { it.isNotBlank() } ?: DEFAULT_MANIFEST_URL

    fun resetManifestUrl() {
        manifestUrl = defaultManifestUrl()
    }
}

/** 一个 GitHub 代理镜像：完整地址 = [prefix] + 原始 GitHub 地址（如 `https://gh-proxy.com/https://github.com/...`）。 */
data class PackMirror(val name: String, val prefix: String)

/**
 * 清单 / 数据包的镜像兜底（GitHub 直连在部分网络不可达时依次尝试）：
 * - 只对 `https://github.com/` 开头的主地址派生镜像；`-Phowtocook.packManifestUrl` 指向的本机 / 内网地址
 *   或非 GitHub 地址不派生镜像（只试原地址）；
 * - 候选顺序 = 原地址 → 可达镜像 → 不可达镜像（留在末尾兜底）。
 * - 2026-12-18 本机（PC）实测 `releases/download/menu-packs/pack-manifest.json`：
 *   github.com 直连 8s 超时；ghfast.top 域名解析失败；**gh-proxy.com 200（≈1.2s）**；**ghproxy.net 200（≈4.3s）**。
 *   因此顺序为 gh-proxy.com → ghproxy.net → ghfast.top（盒子上如另有可达性差异，可用 [mirrors] 参数覆盖）。
 */
object PackMirrors {
    val DEFAULT: List<PackMirror> = listOf(
        PackMirror("gh-proxy.com", "https://gh-proxy.com/"),
        PackMirror("ghproxy.net", "https://ghproxy.net/"),
        PackMirror("ghfast.top", "https://ghfast.top/"),
    )

    const val GITHUB_PREFIX = "https://github.com/"

    /** 主地址 → 镜像地址；非 GitHub 地址 / 空地址返回 null。 */
    fun mirrorUrl(url: String, prefix: String): String? {
        val primary = url.trim()
        if (!primary.startsWith(GITHUB_PREFIX)) return null
        val cleanPrefix = prefix.trim().trimEnd('/')
        if (cleanPrefix.isEmpty()) return null
        return "$cleanPrefix/$primary"
    }

    /** 候选地址列表：[原地址] + 镜像（按 [mirrors] 顺序，去重；非 GitHub 地址只有原地址）。 */
    fun candidates(url: String, mirrors: List<PackMirror> = DEFAULT): List<String> {
        val primary = url.trim()
        if (primary.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        out.add(primary)
        for (mirror in mirrors) {
            val derived = mirrorUrl(primary, mirror.prefix) ?: continue
            if (derived !in out) out.add(derived)
        }
        return out
    }

    /** 是否已是某个镜像地址（`mirrorPrefix + 原地址`）。 */
    fun isMirrorUrl(url: String, mirrors: List<PackMirror> = DEFAULT): Boolean {
        val trimmed = url.trim()
        return mirrors.any { trimmed.startsWith(it.prefix.trim().trimEnd('/') + "/") }
    }
}

/** 24 小时节流：从未检查过（<=0）、时钟回拨（now < last）或距上次检查满 24h 才允许后台检查。 */
object PackUpdateSchedule {
    const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    fun shouldCheck(lastCheckAt: Long, now: Long, intervalMs: Long = CHECK_INTERVAL_MS): Boolean =
        lastCheckAt <= 0L || now < lastCheckAt || now - lastCheckAt >= intervalMs
}

/** SHA-256 摘要工具（下载校验用）。 */
object PackDigest {
    private const val HEX = "0123456789abcdef"

    fun sha256(bytes: ByteArray): String = toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        return toHex(md.digest())
    }

    fun matches(expected: String, actual: String): Boolean =
        expected.trim().equals(actual.trim(), ignoreCase = true)

    private fun toHex(bytes: ByteArray): String {
        val out = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            out.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return out.toString()
    }
}

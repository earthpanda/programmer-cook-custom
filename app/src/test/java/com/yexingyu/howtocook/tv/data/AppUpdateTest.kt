package com.yexingyu.howtocook.tv.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * App 自更新（WP1.8–10，v0.3.0）纯逻辑单测：
 * 清单六字段严格校验 / 镜像候选与顺序 / 4 段 Range 规划 / 低速与换线路决策 /
 * 检查协调器回退与预算 / 下载协调器换镜像与取消 / 校验规则映射 / Manifest 与品牌护栏。
 */
class AppUpdateTest {

    private val currentCode = 12
    private val validApkUrl =
        "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/howtocooktv-0.3.1.apk"
    private val validSha = "0123456789abcdef".repeat(4)
    private val validSize = 34_234_303L

    private fun manifestJson(
        schema: String = "1",
        versionCode: String = "13",
        versionName: String = "\"0.3.1\"",
        apkUrl: String = "\"$validApkUrl\"",
        size: String = validSize.toString(),
        sha: String = "\"$validSha\"",
        extra: String = "",
    ): String {
        val parts = ArrayList<String>()
        if (schema.isNotEmpty()) parts += "\"schemaVersion\":$schema"
        if (versionCode.isNotEmpty()) parts += "\"versionCode\":$versionCode"
        if (versionName.isNotEmpty()) parts += "\"versionName\":$versionName"
        if (apkUrl.isNotEmpty()) parts += "\"apkUrl\":$apkUrl"
        if (size.isNotEmpty()) parts += "\"size\":$size"
        if (sha.isNotEmpty()) parts += "\"sha256\":$sha"
        if (extra.isNotEmpty()) parts += extra
        return "{" + parts.joinToString(",") + "}"
    }

    private fun validManifest(): AppUpdateManifest = AppUpdateManifest(
        schemaVersion = 1,
        versionCode = 13,
        versionName = "0.3.1",
        apkUrl = validApkUrl,
        size = validSize,
        sha256 = validSha,
    )

    // ------------------------------------------------------------ 配置常量

    @Test
    fun configConstantsAndOverridableUrl() {
        assertEquals(
            "https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json",
            AppUpdateConfig.DEFAULT_MANIFEST_URL,
        )
        assertTrue(AppUpdateConfig.DEFAULT_MANIFEST_URL.startsWith(AppUpdateConfig.RELEASE_LATEST_BASE + "/"))
        assertEquals(
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/",
            AppUpdateConfig.RELEASES_DOWNLOAD_PREFIX,
        )
        assertEquals("尚未发布应用更新清单（HTTP 404）", AppUpdateConfig.NOT_PUBLISHED_MESSAGE)
        assertEquals("07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7", AppUpdateConfig.EXPECTED_SIGNER_SHA256)
        assertEquals(5L * 1024 * 1024, AppUpdateConfig.MIN_APK_BYTES)
        assertEquals(150L * 1024 * 1024, AppUpdateConfig.MAX_APK_BYTES)
        assertEquals("application/vnd.android.package-archive", AppUpdateConfig.APK_MIME)
        assertEquals(".fileprovider", AppUpdateConfig.FILE_PROVIDER_AUTHORITY_SUFFIX)
        // 官方默认来自 BuildConfig.APP_UPDATE_MANIFEST_URL（测试构建可被 -Phowtocook.updateManifestUrl 覆盖）
        assertTrue(AppUpdateConfig.defaultManifestUrl().endsWith("/update.json"))
        val original = AppUpdateConfig.manifestUrl
        try {
            AppUpdateConfig.manifestUrl = "https://example.invalid/custom/update.json"
            assertEquals("https://example.invalid/custom/update.json", AppUpdateConfig.manifestUrl)
            AppUpdateConfig.resetManifestUrl()
            assertTrue(AppUpdateConfig.manifestUrl.endsWith("/releases/latest/download/update.json"))
        } finally {
            AppUpdateConfig.manifestUrl = original
        }
    }

    // ------------------------------------------------------------ 清单六字段严格校验

    @Test
    fun validManifestIsAvailableWhenNewerAndUpToDateOtherwise() {
        val available = AppUpdateRules.parseAndValidate(manifestJson(), currentCode)
        assertTrue("新版本应 Available：$available", available is AppUpdateCheckOutcome.Available)
        val manifest = (available as AppUpdateCheckOutcome.Available).manifest
        assertEquals(1, manifest.schemaVersion)
        assertEquals(13, manifest.versionCode)
        assertEquals("0.3.1", manifest.versionName)
        assertEquals(validApkUrl, manifest.apkUrl)
        assertEquals(validSize, manifest.size)
        assertEquals(validSha, manifest.sha256)

        // 同版本 / 更旧 → 已是最新
        assertEquals(AppUpdateCheckOutcome.UpToDate, AppUpdateRules.parseAndValidate(manifestJson(versionCode = "12"), currentCode))
        assertEquals(AppUpdateCheckOutcome.UpToDate, AppUpdateRules.parseAndValidate(manifestJson(versionCode = "11"), currentCode))
        // 额外未知字段忽略（向前兼容）
        val extra = AppUpdateRules.parseAndValidate(manifestJson(extra = "\"notes\":\"x\",\"publishedAt\":\"2026-12-18\""), currentCode)
        assertTrue(extra is AppUpdateCheckOutcome.Available)
    }

    @Test
    fun rejectsBadSchemaVersion() {
        val r2 = AppUpdateRules.parseAndValidate(manifestJson(schema = "2"), currentCode)
        assertTrue("schema 2 应拒绝：$r2", r2 is AppUpdateCheckOutcome.Failed && r2.reason.contains("schemaVersion"))
        val missing = AppUpdateRules.parseAndValidate(manifestJson(schema = ""), currentCode)
        assertTrue("缺 schemaVersion 应拒绝：$missing", missing is AppUpdateCheckOutcome.Failed && missing.reason.contains("schemaVersion"))
        val stringSchema = AppUpdateRules.parseAndValidate(manifestJson(schema = "\"1\""), currentCode)
        assertTrue("字符串 schemaVersion 应拒绝：$stringSchema", stringSchema is AppUpdateCheckOutcome.Failed && stringSchema.reason.contains("schemaVersion"))
        val notJson = AppUpdateRules.parseAndValidate("<html>404</html>", currentCode)
        assertTrue("非 JSON 应拒绝：$notJson", notJson is AppUpdateCheckOutcome.Failed && notJson.reason.contains("不是 JSON"))
    }

    @Test
    fun rejectsBadVersionCodeAndVersionName() {
        for (bad in listOf("", "0", "-1", "\"13\"", "13.5")) {
            val outcome = AppUpdateRules.parseAndValidate(manifestJson(versionCode = bad), currentCode)
            assertTrue("versionCode=$bad 应拒绝：$outcome", outcome is AppUpdateCheckOutcome.Failed && outcome.reason.contains("versionCode"))
        }
        for (bad in listOf("", "\"\"", "\"0.3.0 beta\"", "\"版本\"", "\"${"1".repeat(33)}\"", "123")) {
            val outcome = AppUpdateRules.parseAndValidate(manifestJson(versionName = bad), currentCode)
            assertTrue("versionName=$bad 应拒绝：$outcome", outcome is AppUpdateCheckOutcome.Failed && outcome.reason.contains("versionName"))
        }
    }

    @Test
    fun rejectsApkUrlOutsideThisRepository() {
        val badUrls = listOf(
            "",
            "http://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/app.apk",
            "https://github.com/other/howtocook-tv/releases/download/v0.3.1/app.apk",
            "https://github.com/yexingyu0319/other/releases/download/v0.3.1/app.apk",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/app.apk?x=1",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/app.apk#frag",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/app.zip",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/sub/app.apk",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/..apk",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/a..b.apk",
            "https://github.com/earthpanda/programmer-cook-custom/releases/download//app.apk",
            "https://example.com/earthpanda/programmer-cook-custom/releases/download/v0.3.1/app.apk",
        )
        for (bad in badUrls) {
            val outcome = AppUpdateRules.parseAndValidate(manifestJson(apkUrl = "\"$bad\""), currentCode)
            assertTrue("apkUrl=$bad 应拒绝：$outcome", outcome is AppUpdateCheckOutcome.Failed && outcome.reason.contains("apkUrl"))
        }
        // 合法：零填充 tag 与带点文件名可接受
        assertNull(AppUpdateRules.apkUrlProblem("https://github.com/earthpanda/programmer-cook-custom/releases/download/v0.3.0/HowToCookTV_v0.3.0-release.apk"))
        assertEquals("apkUrl 缺失", AppUpdateRules.apkUrlProblem(""))
    }

    @Test
    fun rejectsBadSha256AndSize() {
        val badShas = listOf(
            "",
            "\"\"",
            "\"${"a".repeat(63)}\"",
            "\"${"a".repeat(65)}\"",
            "\"${"A".repeat(64)}\"",
            "\"${"g".repeat(64)}\"",
            "12345",
        )
        for (bad in badShas) {
            val outcome = AppUpdateRules.parseAndValidate(manifestJson(sha = bad), currentCode)
            assertTrue("sha256=$bad 应拒绝：$outcome", outcome is AppUpdateCheckOutcome.Failed && outcome.reason.contains("sha256"))
        }
        val badSizes = listOf(
            "",
            "\"34234303\"",
            "0",
            "-1",
            (AppUpdateConfig.MIN_APK_BYTES - 1).toString(),
            (AppUpdateConfig.MAX_APK_BYTES + 1).toString(),
            "34.5",
        )
        for (bad in badSizes) {
            val outcome = AppUpdateRules.parseAndValidate(manifestJson(size = bad), currentCode)
            assertTrue("size=$bad 应拒绝：$outcome", outcome is AppUpdateCheckOutcome.Failed && outcome.reason.contains("size"))
        }
        // 边界值：恰好 5MB / 150MB 合法
        assertTrue(AppUpdateRules.parseAndValidate(manifestJson(size = AppUpdateConfig.MIN_APK_BYTES.toString()), currentCode) is AppUpdateCheckOutcome.Available)
        assertTrue(AppUpdateRules.parseAndValidate(manifestJson(size = AppUpdateConfig.MAX_APK_BYTES.toString()), currentCode) is AppUpdateCheckOutcome.Available)
    }

    // ------------------------------------------------------------ 镜像候选

    @Test
    fun mirrorCandidatesOrderAndDerivation() {
        val manifestCandidates = AppUpdateMirrors.manifestCandidates(AppUpdateConfig.DEFAULT_MANIFEST_URL)
        assertEquals(
            listOf(
                "https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json",
                "https://gh-proxy.com/https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json",
                "https://ghproxy.net/https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json",
                "https://ghfast.top/https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json",
            ),
            manifestCandidates,
        )
        // APK：镜像优先（gh-proxy → ghproxy.net → ghfast），原地址兜底
        val apkCandidates = AppUpdateMirrors.apkCandidates(validApkUrl)
        assertEquals(
            listOf(
                "https://gh-proxy.com/$validApkUrl",
                "https://ghproxy.net/$validApkUrl",
                "https://ghfast.top/$validApkUrl",
                validApkUrl,
            ),
            apkCandidates,
        )
        // 非 GitHub 地址（测试 / 内网）：只试原地址
        assertEquals(listOf("http://10.0.0.1:8765/update.json"), AppUpdateMirrors.manifestCandidates("http://10.0.0.1:8765/update.json"))
        assertEquals(listOf("http://10.0.0.1:8765/app.apk"), AppUpdateMirrors.apkCandidates("http://10.0.0.1:8765/app.apk"))
        assertTrue(AppUpdateMirrors.manifestCandidates("  ").isEmpty())
        assertTrue(AppUpdateMirrors.apkCandidates("").isEmpty())
        // 线路名
        assertEquals("gh-proxy.com", AppUpdateMirrors.label(apkCandidates[0]))
        assertEquals("ghproxy.net", AppUpdateMirrors.label(apkCandidates[1]))
        assertEquals("ghfast.top", AppUpdateMirrors.label(apkCandidates[2]))
        assertEquals("github.com", AppUpdateMirrors.label(apkCandidates[3]))
        assertEquals("自定义地址", AppUpdateMirrors.label("http://10.0.0.1:8765/app.apk"))
    }

    // ------------------------------------------------------------ 4 段 Range 规划

    @Test
    fun downloadPlanSplitsLargeApkIntoFourContiguousRanges() {
        val size = validSize // 34_234_303
        val parts = AppUpdateDownloadPlan.parts(size)
        assertEquals(4, parts.size)
        assertEquals(listOf(0, 1, 2, 3), parts.map { it.index })
        assertEquals(0L, parts.first().start)
        assertEquals(size - 1, parts.last().endInclusive)
        assertEquals("bytes=0-8558575", AppUpdateDownloadPlan.rangeHeader(parts[0]))
        assertEquals("bytes=8558576-17117151", AppUpdateDownloadPlan.rangeHeader(parts[1]))
        assertEquals("bytes=17117152-25675727", AppUpdateDownloadPlan.rangeHeader(parts[2]))
        assertEquals("bytes=25675728-34234302", AppUpdateDownloadPlan.rangeHeader(parts[3]))
        // 连续、无重叠、无空隙，长度之和 == size
        var expectedStart = 0L
        var sum = 0L
        for (part in parts) {
            assertEquals(expectedStart, part.start)
            assertEquals(part.endInclusive - part.start + 1, part.length)
            assertTrue(part.length > 0)
            expectedStart = part.endInclusive + 1
            sum += part.length
        }
        assertEquals(size, sum)
        // 阈值：≥4 MB 才 4 段；<4 MB 单段直下
        assertEquals(4, AppUpdateDownloadPlan.parts(AppUpdateDownloadPlan.MIN_SIZE_FOR_PARALLEL).size)
        val small = AppUpdateDownloadPlan.parts(AppUpdateDownloadPlan.MIN_SIZE_FOR_PARALLEL - 1)
        assertEquals(1, small.size)
        assertEquals(0L, small[0].start)
        assertEquals(AppUpdateDownloadPlan.MIN_SIZE_FOR_PARALLEL - 2, small[0].endInclusive)
        assertEquals("bytes=0-99", AppUpdateDownloadPlan.rangeHeader(AppUpdateDownloadPlan.parts(100, parallelParts = 1)[0]))
        assertTrue(AppUpdateDownloadPlan.parts(0).isEmpty())
        assertTrue(AppUpdateDownloadPlan.parts(-5).isEmpty())
    }

    // ------------------------------------------------------------ 低速 / 换线路决策

    @Test
    fun lowSpeedAndSwitchPolicy() {
        val total = 34_000_000L
        // 未满 6 秒不判低速
        assertFalse(AppUpdatePolicy.isTooSlow(5_999, 100_000, total))
        // 6 秒时 600 KB → 100 KB/s < 120 KB/s → 判低速
        assertTrue(AppUpdatePolicy.isTooSlow(6_000, 600_000, total))
        // 6 秒时 900 KB → 150 KB/s → 不慢
        assertFalse(AppUpdatePolicy.isTooSlow(6_000, 900_000, total))
        // 恰好 120 KB/s（737,280 B / 6s = 122,880 B/s）→ 不低于阈值，不判低速
        assertFalse(AppUpdatePolicy.isTooSlow(6_000, 737_280, total))
        assertTrue(AppUpdatePolicy.isTooSlow(6_000, 737_279, total))
        // 距终点 512 KB 内不因低速切换（避免快下完误切）
        assertFalse(AppUpdatePolicy.isTooSlow(6_000, 700_000, 800_000))
        assertTrue(AppUpdatePolicy.isTooSlow(6_000, 100_000, 800_000))
        // 速度 / 百分比 / 下一线路
        assertEquals(1024L, AppUpdatePolicy.speedKbPerSec(1024L * 1024L, 1_000L))
        assertEquals(0L, AppUpdatePolicy.speedKbPerSec(0, 1_000))
        assertEquals(0L, AppUpdatePolicy.speedKbPerSec(1_000, 0))
        assertEquals(25, AppUpdatePolicy.percent(50, 200))
        assertEquals(100, AppUpdatePolicy.percent(200, 200))
        assertEquals(0, AppUpdatePolicy.percent(10, 0))
        assertEquals(1, AppUpdatePolicy.nextCandidate(0, 4))
        assertEquals(3, AppUpdatePolicy.nextCandidate(2, 4))
        assertNull(AppUpdatePolicy.nextCandidate(3, 4))
        assertNull(AppUpdatePolicy.nextCandidate(0, 1))
    }

    // ------------------------------------------------------------ 检查协调器

    @Test
    fun checkCoordinatorFallsBackAcrossMirrors() {
        val fetched = ArrayList<String>()
        val timeouts = ArrayList<Pair<Int, Int>>()
        val manifestUrl = AppUpdateConfig.DEFAULT_MANIFEST_URL
        val coordinator = AppUpdateCoordinator(
            currentVersionCode = currentCode,
            fetchManifest = { url, connect, read ->
                fetched += url
                timeouts += connect to read
                if (url == manifestUrl) {
                    throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")
                }
                manifestJson()
            },
            manifestUrl = { manifestUrl },
        )
        val outcome = coordinator.check()
        assertTrue("镜像回退后应 Available：$outcome", outcome is AppUpdateCheckOutcome.Available)
        assertEquals(manifestUrl, fetched[0])
        assertTrue("第二条应走 gh-proxy.com 镜像：${fetched[1]}", fetched[1].startsWith("https://gh-proxy.com/https://github.com/"))
        assertEquals(listOf(6000 to 12000, 6000 to 12000), timeouts)
    }

    @Test
    fun checkCoordinatorAll404ReportsNotPublishedAndLogsEveryCandidate() {
        val logs = ArrayList<String>()
        val manifestUrl = AppUpdateConfig.DEFAULT_MANIFEST_URL
        val coordinator = AppUpdateCoordinator(
            currentVersionCode = currentCode,
            fetchManifest = { _, _, _ ->
                throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")
            },
            manifestUrl = { manifestUrl },
            log = { logs += it },
        )
        val outcome = coordinator.check()
        assertEquals(AppUpdateCheckOutcome.Failed("尚未发布应用更新清单（HTTP 404）"), outcome)
        assertEquals("4 条线路都应尝试", 4, logs.count { it.startsWith("检查应用更新失败（") })
        assertTrue("每条失败日志应含 URL：${logs.first()}", logs.first().contains("releases/latest/download/update.json"))
        assertTrue("最终日志应含汇总：${logs.last()}", logs.last().contains("已试 4/4 条线路") && logs.last().contains("尚未发布应用更新清单（HTTP 404）"))
    }

    @Test
    fun checkCoordinatorTimeoutAndDnsMapToNetworkReasons() {
        val manifestUrl = AppUpdateConfig.DEFAULT_MANIFEST_URL
        val timeout = AppUpdateCoordinator(currentCode, { _, _, _ -> throw SocketTimeoutException("timeout") }, { manifestUrl }).check()
        assertEquals(AppUpdateCheckOutcome.Failed("网络请求失败（请求超时）"), timeout)
        val dns = AppUpdateCoordinator(currentCode, { _, _, _ -> throw java.net.UnknownHostException("gh-proxy.com") }, { manifestUrl }).check()
        assertEquals(AppUpdateCheckOutcome.Failed("网络请求失败（域名解析失败）"), dns)
        // 清单内容非法：直接失败，不再逐条重试
        var calls = 0
        val invalid = AppUpdateCoordinator(
            currentCode,
            { _, _, _ -> calls++; manifestJson(schema = "9") },
            { manifestUrl },
        ).check()
        assertTrue("非法清单应 Failed：$invalid", invalid is AppUpdateCheckOutcome.Failed && invalid.reason.contains("schemaVersion"))
        assertEquals(1, calls)
    }

    @Test
    fun checkCoordinatorBudgetClampsTimeoutsAndStopsEarly() {
        val manifestUrl = AppUpdateConfig.DEFAULT_MANIFEST_URL
        var clock = 0L
        val timeouts = ArrayList<Pair<Int, Int>>()
        val logs = ArrayList<String>()
        val coordinator = AppUpdateCoordinator(
            currentVersionCode = currentCode,
            fetchManifest = { _, connect, read ->
                timeouts += connect to read
                // 第 1 次用掉 20s，第 2 次再用掉 4.8s
                clock += if (timeouts.size == 1) 20_000L else 4_800L
                throw SocketTimeoutException("timeout")
            },
            manifestUrl = { manifestUrl },
            now = { clock },
            checkBudgetMs = 25_000L,
            log = { logs += it },
        )
        val outcome = coordinator.check()
        assertTrue(outcome is AppUpdateCheckOutcome.Failed)
        assertEquals(2, timeouts.size)
        assertEquals(6000 to 12000, timeouts[0])
        assertEquals("第 2 次按剩余 5000ms 收缩超时", 5000 to 5000, timeouts[1])
        assertTrue("剩余预算不足 500ms 应跳过剩余线路：$logs", logs.any { it.contains("跳过剩余线路") })
    }

    // ------------------------------------------------------------ 下载协调器（换镜像 / 低速 / 取消）

    @Test
    fun downloadCoordinatorSwitchesMirrorOnLowSpeedOrFailure() {
        val tempDir = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-appupdate-test-${System.nanoTime()}")
        tempDir.mkdirs()
        val dest = File(tempDir, "howtocooktv-13.apk")
        try {
            val attempts = ArrayList<String>()
            val logs = ArrayList<String>()
            val outcome = runBlocking {
                AppUpdateDownloadCoordinator(
                    downloadFrom = { url, file, _, _ ->
                        attempts += url
                        if (attempts.size == 1) {
                            // 第一条线路（gh-proxy.com）：低速 → 换线路从头重下
                            throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.LOW_SPEED, "线路过慢（<120 KB/s 持续 6 秒）")
                        }
                        file.writeBytes(ByteArray(16) { 1 })
                    },
                    log = { logs += it },
                ).download(validManifest(), dest) { _, _, _ -> }
            }
            assertTrue("应换到第二条线路成功：$outcome", outcome is AppUpdateDownloadOutcome.Success)
            outcome as AppUpdateDownloadOutcome.Success
            assertEquals("ghproxy.net", outcome.mirror)
            assertEquals(dest, outcome.file)
            assertTrue(dest.isFile)
            assertEquals(2, attempts.size)
            assertTrue(attempts[0].startsWith("https://gh-proxy.com/"))
            assertTrue(attempts[1].startsWith("https://ghproxy.net/"))
            assertTrue("日志应记录换线路：$logs", logs.any { it.contains("切换下一条线路从头重下") && it.contains("线路过慢") })

            // 全部线路失败 → Failed("下载失败（原因）")，且试满 4 条
            val allAttempts = ArrayList<String>()
            val failed = runBlocking {
                AppUpdateDownloadCoordinator(
                    downloadFrom = { url, _, _, _ ->
                        allAttempts += url
                        if (allAttempts.size == 1) {
                            throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.RANGE_UNSUPPORTED, "线路不支持分段下载（HTTP 200）")
                        }
                        throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.HTTP_STATUS, "HTTP 404")
                    },
                ).download(validManifest(), dest) { _, _, _ -> }
            }
            assertEquals(AppUpdateDownloadOutcome.Failed("下载失败（HTTP 404）"), failed)
            assertEquals(4, allAttempts.size)
            assertFalse("失败后不应留下半成品", dest.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun downloadCoordinatorPropagatesCancellationWithoutSwitchingMirror() {
        val tempDir = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-appupdate-cancel-${System.nanoTime()}")
        tempDir.mkdirs()
        val dest = File(tempDir, "howtocooktv-13.apk")
        try {
            val attempts = ArrayList<String>()
            var cancelled = false
            try {
                runBlocking {
                    AppUpdateDownloadCoordinator(
                        downloadFrom = { url, _, _, _ ->
                            attempts += url
                            throw CancellationException("已取消下载")
                        },
                    ).download(validManifest(), dest) { _, _, _ -> }
                }
            } catch (c: CancellationException) {
                cancelled = true
            }
            assertTrue("取消应向上抛 CancellationException", cancelled)
            assertEquals("取消不应触发换线路", 1, attempts.size)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    // ------------------------------------------------------------ 安装前校验

    @Test
    fun verifyRulesMapFileAndIdentityFailures() {
        val manifest = validManifest()
        // 文件：size / sha256
        assertNull(AppUpdateVerifyRules.checkFile(validSize, validSize, validSha, validSha))
        assertNull(AppUpdateVerifyRules.checkFile(validSize, validSize, validSha, validSha.uppercase()))
        val sizeFail = AppUpdateVerifyRules.checkFile(validSize, validSize - 1, validSha, validSha)
        assertTrue("$sizeFail", sizeFail != null && sizeFail.contains("大小不符"))
        val shaFail = AppUpdateVerifyRules.checkFile(validSize, validSize, validSha, "f".repeat(64))
        assertTrue("$shaFail", shaFail != null && shaFail.contains("SHA-256 不一致"))

        val installed = ApkIdentity(
            packageName = "com.yexingyu.howtocook.tv",
            versionCode = 12,
            versionName = "0.3.0",
            minSdk = 26,
            signerSha256 = setOf(AppUpdateConfig.EXPECTED_SIGNER_SHA256),
        )
        val archive = installed.copy(versionCode = 13, versionName = "0.3.1")
        assertNull(AppUpdateVerifyRules.checkIdentity(manifest, installed, archive, deviceSdk = 35))

        // 包名不符
        val wrongPackage = AppUpdateVerifyRules.checkIdentity(manifest, installed, archive.copy(packageName = "com.other.app"), 35)
        assertTrue("$wrongPackage", wrongPackage != null && wrongPackage.contains("应用标识不符"))
        // 安装包版本号与清单不一致
        val wrongVersion = AppUpdateVerifyRules.checkIdentity(manifest, installed, archive.copy(versionCode = 14), 35)
        assertTrue("$wrongVersion", wrongVersion != null && wrongVersion.contains("版本号与清单不一致"))
        // 不高于当前版本
        val notNewer = AppUpdateVerifyRules.checkIdentity(manifest.copy(versionCode = 12), installed, archive.copy(versionCode = 12), 35)
        assertTrue("$notNewer", notNewer != null && notNewer.contains("不高于当前版本"))
        // minSdk 高于设备
        val minSdk = AppUpdateVerifyRules.checkIdentity(manifest, installed, archive.copy(minSdk = 36), deviceSdk = 35)
        assertTrue("$minSdk", minSdk != null && minSdk.contains("minSdk 36"))
        // 无签名 / 签名证书不受信任 / 与当前应用不一致
        val noSigner = AppUpdateVerifyRules.checkIdentity(manifest, installed, archive.copy(signerSha256 = emptySet()), 35)
        assertTrue("$noSigner", noSigner != null && noSigner.contains("缺少签名信息"))
        val badSigner = AppUpdateVerifyRules.checkIdentity(manifest, installed, archive.copy(signerSha256 = setOf("a".repeat(64))), 35)
        assertTrue("$badSigner", badSigner != null && badSigner.contains("签名证书不受信任"))
        val otherInstalled = installed.copy(signerSha256 = setOf("b".repeat(64)))
        val mismatch = AppUpdateVerifyRules.checkIdentity(manifest, otherInstalled, archive, 35)
        assertTrue("$mismatch", mismatch != null && mismatch.contains("签名与当前应用不一致"))
    }

    // ------------------------------------------------------------ Manifest / 构建 / 品牌护栏

    @Test
    fun manifestBuildAndBrandGuards() {
        val appMain = appMainDir()
        val mainFiles = File(appMain, "java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() +
            File(appMain, "res").walkTopDown().filter { it.isFile && it.extension == "xml" }.toList()
        val brandRegex = Regex("kuaishou|快手|lantern|dongpiandi", RegexOption.IGNORE_CASE)
        val hits = ArrayList<String>()
        for (file in mainFiles) {
            file.readText(Charsets.UTF_8).lineSequence().forEachIndexed { index, line ->
                if (brandRegex.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("工程不得引入外来品牌 / 命名：\n${hits.joinToString("\n")}", hits.isEmpty())

        val manifest = File(appMain, "AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("Manifest 需 REQUEST_INSTALL_PACKAGES", manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        assertTrue("Manifest 需 FileProvider", manifest.contains("androidx.core.content.FileProvider"))
        assertTrue("Manifest 需 ${'$'}{applicationId}.fileprovider", manifest.contains("android:authorities=\"\${applicationId}.fileprovider\""))
        assertTrue("Manifest 需 app_update_paths", manifest.contains("@xml/app_update_paths"))
        assertTrue("FileProvider 需 grantUriPermissions", manifest.contains("android:grantUriPermissions=\"true\""))
        val paths = File(appMain, "res/xml/app_update_paths.xml")
        assertTrue("provider_paths 文件应存在", paths.isFile)
        val pathsText = paths.readText(Charsets.UTF_8)
        assertTrue(pathsText.contains("<cache-path"))
        assertTrue(pathsText.contains("app-updates/"))
        assertFalse("provider_paths 不应暴露外部存储", pathsText.contains("external-path") || pathsText.contains("root-path"))

        val gradle = File(appMain.parentFile?.parentFile, "build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue("build.gradle 需 APP_UPDATE_MANIFEST_URL", gradle.contains("APP_UPDATE_MANIFEST_URL"))
        assertTrue("build.gradle 需 -Phowtocook.updateManifestUrl 覆盖", gradle.contains("howtocook.updateManifestUrl"))
        assertTrue(
            "默认更新清单地址应为 releases/latest/download/update.json",
            gradle.contains("https://github.com/earthpanda/programmer-cook-custom/releases/latest/download/update.json"),
        )

        // 设置页：应用更新与菜单数据包更新两个入口都要有，且文案区分
        val settings = File(File(appMain, "java"), "com/yexingyu/howtocook/tv/SettingsActivity.kt").readText(Charsets.UTF_8)
        for (text in listOf("检查菜单更新", "检查应用更新", "取消下载", "应用版本", "应用更新", "检查应用更新…", "正在下载", "KB/s")) {
            assertTrue("设置页应包含「$text」", settings.contains(text))
        }
        // 结果文案（已是最新 / 发现新版本）在 AppUpdateClient.summaryText
        val client = File(File(appMain, "java"), "com/yexingyu/howtocook/tv/AppUpdateClient.kt").readText(Charsets.UTF_8)
        assertTrue("已是最新", client.contains("已是最新（当前 v"))
        assertTrue("发现新版本", client.contains("发现新版本 v"))
        assertTrue("首选项文案", client.contains("versionLabel"))
        // 菜单与 App 更新分离：设置页两个按钮分别调用不同 client，日志 tag 区分
        assertTrue(settings.contains("appUpdateClient.check()"))
        assertTrue(settings.contains("packUpdateClient.checkManually("))
        assertTrue(client.contains("HowToCookAppUpdate"))
        assertFalse(client.contains("HowToCookPack"))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}

package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.summaryText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException

/**
 * 数据包更新链路单测（本地夹具 + 假网络，不联网）：
 * - 24h 节流 / 手动 force / 离线跳过 / 失败静默；
 * - 安装 → active 切换 → MenuPackRepository 读到外部包（2 道测试菜、封面 URI 按外部包根解析）；
 * - 「稍后」记 dismissed 版本；安装失败保留原活动包；旧包清理；加载失败回退；
 * - 回滚到内置包（清 active_pack_id + 删外部包）→ 回到 374 道内置菜单；
 * - 外部包损坏（缺文件 / recipes.json 损坏）自动回落内置包。
 */
class PackUpdateFlowTest {

    private lateinit var tmp: File
    private lateinit var packsRoot: File
    private lateinit var cacheDir: File
    private lateinit var store: PackStore
    private lateinit var serverZip: File
    private lateinit var manifestText: String
    private lateinit var packs: MenuPackRepository
    private lateinit var coordinator: PackUpdateCoordinator

    private var now = 1_700_000_000_000L
    private var fetchCalls = 0
    private var online = true
    private var packChangedOk = true
    private var lastLoad: ActivePackLoad? = null

    @Before
    fun setUp() {
        tmp = PackFixture.tempDir("flow")
        packsRoot = File(tmp, "packs")
        cacheDir = File(tmp, "cache")
        store = PackStore(MemoryPackKeyValueStore())
        serverZip = PackFixture.copyZipTo(File(tmp, "server"))
        manifestText = PackFixture.text("pack-manifest.json")
        lastLoad = null
        packs = MenuPackRepository(
            builtinAssets = DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()),
            externalRoot = packsRoot,
            requestedActivePackId = { store.activePackId },
        )
        coordinator = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> fetchCalls++; manifestText },
            downloadPack = { _, dest -> serverZip.copyTo(dest, overwrite = true) },
            onPackChanged = {
                if (!packChangedOk) {
                    false
                } else {
                    packs.reload()
                    val loaded = packs.loadActiveRepository(APP_VERSION_CODE)
                    lastLoad = loaded
                    !loaded.fellBackToBuiltin
                }
            },
            isOnline = { online },
            manifestUrl = { "https://example.invalid/pack-manifest.json" },
            clock = { now },
        )
    }

    @After
    fun tearDown() {
        tmp.deleteRecursively()
    }

    @Test
    fun checkThrottlesFor24HoursAndFindsNewVersion() {
        val first = coordinator.checkForUpdate(activePackVersion = 2, appVersionCode = APP_VERSION_CODE)
        assertEquals(1, fetchCalls)
        assertTrue(first is PackCheckOutcome.Available)
        val manifest = (first as PackCheckOutcome.Available).manifest
        assertEquals("test-pack", manifest.packId)
        assertEquals(3, manifest.packVersion)
        assertEquals("test-pack", coordinator.pendingUpdate?.packId)
        assertEquals(now, store.lastCheckAt)

        // 24h 内再次后台检查 → 节流，不发请求
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Throttled)
        assertEquals(1, fetchCalls)
        now += 23L * 3600_000L
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Throttled)
        assertEquals(1, fetchCalls)

        // 满 24h → 再查一次
        now += 3600_000L
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        assertEquals(2, fetchCalls)

        // 手动检查（force）立即查，忽略节流
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE, force = true) is PackCheckOutcome.Available)
        assertEquals(3, fetchCalls)

        // 离线：跳过、不发请求、不写 lastCheckAt
        val lastCheck = store.lastCheckAt
        now += 60_000L
        online = false
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE, force = true) is PackCheckOutcome.Offline)
        assertEquals(3, fetchCalls)
        assertEquals(lastCheck, store.lastCheckAt)
        online = true

        // 已是最新（当前 v3）→ UpToDate 且清掉 pending
        assertTrue(coordinator.checkForUpdate(3, APP_VERSION_CODE, force = true) is PackCheckOutcome.UpToDate)
        assertNull(coordinator.pendingUpdate)
    }

    @Test
    fun failedFetchIsSilentAndMarksChecked() {
        var calls = 0
        val logs = ArrayList<String>()
        val failing = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> calls++; throw IOException("timeout") },
            downloadPack = { _, _ -> throw IOException("should not download") },
            onPackChanged = { true },
            isOnline = { true },
            manifestUrl = { "https://example.invalid/pack-manifest.json" },
            clock = { now },
            log = { logs += it },
        )
        val out = failing.checkForUpdate(2, APP_VERSION_CODE)
        assertTrue(out is PackCheckOutcome.Failed)
        // 0.2.6：失败原因带进提示文案，且写日志（含异常类名与消息 + URL）
        assertEquals("网络请求失败（timeout）", (out as PackCheckOutcome.Failed).reason)
        assertEquals(now, store.lastCheckAt)
        // 每次线路失败 1 行 + 最终汇总 1 行
        assertEquals(2, logs.size)
        assertTrue(logs[0].contains("检查菜单数据包失败"))
        assertTrue(logs[0].contains("IOException"))
        assertTrue(logs[0].contains("timeout"))
        assertTrue(logs[0].contains("https://example.invalid/pack-manifest.json"))
        assertTrue(logs[1].contains("最终失败"))
        assertTrue(logs[1].contains("网络请求失败（timeout）"))
        // 失败后 24h 内不再重复请求
        assertTrue(failing.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Throttled)
        assertEquals(1, calls)
    }

    @Test
    fun networkFailuresCarrySpecificReasonsAndLogDetails() {
        // 明文 HTTP 被系统拦截（0.2.5 主盒验证里的真实异常形态）
        val cleartext = UnknownServiceException(
            "CLEARTEXT communication to 10.192.30.117 not permitted by network security policy",
        )
        val logs = ArrayList<String>()
        fun coordinatorThrowing(fetch: Throwable, download: Throwable) = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> throw fetch },
            downloadPack = { _, _ -> throw download },
            onPackChanged = { true },
            isOnline = { true },
            manifestUrl = { "https://example.invalid/pack-manifest.json" },
            clock = { now },
            log = { logs += it },
        )

        val clearOut = coordinatorThrowing(cleartext, cleartext).checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertTrue(clearOut is PackCheckOutcome.Failed)
        assertEquals("网络请求失败（明文 HTTP 被拦截）", (clearOut as PackCheckOutcome.Failed).reason)
        assertTrue(logs.any { it.contains("CLEARTEXT") && it.contains("UnknownServiceException") })

        val timeoutOut = coordinatorThrowing(SocketTimeoutException("connect timed out"), IOException("x"))
            .checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("网络请求失败（请求超时）", (timeoutOut as PackCheckOutcome.Failed).reason)

        // 404（Release 尚未发布数据包）→ 精确文案「尚未发布菜单数据包（HTTP 404）」（设置页 / 日志都用它）
        val httpOut = coordinatorThrowing(
            PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404"),
            PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404"),
        ).checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("尚未发布菜单数据包（HTTP 404）", (httpOut as PackCheckOutcome.Failed).reason)
        assertEquals("尚未发布菜单数据包（HTTP 404）", httpOut.summaryText(2))
        assertTrue(logs.last().contains("尚未发布菜单数据包（HTTP 404）"))
        assertTrue(logs.any { it.contains("检查菜单数据包失败") && it.contains("HTTP 404") && it.contains("https://example.invalid/pack-manifest.json") })

        // 非 404 的 HTTP 码仍走「网络请求失败（HTTP xxx）」
        val http500 = coordinatorThrowing(
            PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 500, "HTTP 500"),
            IOException("x"),
        ).checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("网络请求失败（HTTP 500）", (http500 as PackCheckOutcome.Failed).reason)

        val dnsOut = coordinatorThrowing(UnknownHostException("github.com"), IOException("x"))
            .checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("网络请求失败（域名解析失败）", (dnsOut as PackCheckOutcome.Failed).reason)

        // 下载失败同样给出具体原因并写日志
        val dlLogs = ArrayList<String>()
        val dlCoordinator = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> manifestText },
            downloadPack = { _, _ -> throw cleartext },
            onPackChanged = { true },
            isOnline = { true },
            manifestUrl = { "https://example.invalid/pack-manifest.json" },
            clock = { now },
            log = { dlLogs += it },
        )
        val dlOut = dlCoordinator.install(PackFixture.manifest(), APP_VERSION_CODE)
        assertTrue(dlOut is PackInstallOutcome.Failed)
        assertEquals("下载失败（明文 HTTP 被拦截）", (dlOut as PackInstallOutcome.Failed).message)
        assertTrue(dlLogs.any { it.contains("下载菜单数据包失败") && it.contains("CLEARTEXT") })
    }

    @Test
    fun manifestMirrorFallbackTriesOfficialThenMirrorsAnd404IsFriendly() {
        // 主地址 = 官方固定 tag 地址（GitHub）；镜像按 PackMirrors.DEFAULT 顺序派生
        val official = PackUpdateConfig.DEFAULT_MANIFEST_URL
        assertEquals(
            "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json",
            official,
        )
        val attempted = ArrayList<String>()
        val logs = ArrayList<String>()
        val viaMirror = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { url, _, _ ->
                attempted += url
                if (url == official) throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")
                manifestText
            },
            downloadPack = { _, _ -> throw IOException("no") },
            isOnline = { true },
            manifestUrl = { official },
            clock = { now },
            log = { logs += it },
        )
        val out = viaMirror.checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertTrue("主地址失败后应由镜像成功：$out", out is PackCheckOutcome.Available)
        assertEquals(
            listOf(
                official,
                "https://gh-proxy.com/$official",
                "https://ghproxy.net/$official",
                "https://ghfast.top/$official",
            ),
            PackMirrors.candidates(official),
        )
        // 主地址 404 → 第二条（gh-proxy.com 镜像）成功，后面不再试
        assertEquals(listOf(official, "https://gh-proxy.com/$official"), attempted)
        assertTrue(logs.any { it.contains("镜像线路可用") && it.contains("gh-proxy.com") })

        // 全部线路 404 → 「尚未发布菜单数据包（HTTP 404）」，每条线路都写日志（带 URL）
        val all404Logs = ArrayList<String>()
        val allAttempted = ArrayList<String>()
        val notPublished = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { url, _, _ ->
                allAttempted += url
                throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")
            },
            downloadPack = { _, _ -> throw IOException("no") },
            isOnline = { true },
            manifestUrl = { official },
            clock = { now },
            log = { all404Logs += it },
        )
        val failOut = notPublished.checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("尚未发布菜单数据包（HTTP 404）", (failOut as PackCheckOutcome.Failed).reason)
        assertEquals(4, allAttempted.size)
        assertEquals(
            listOf(
                official,
                "https://gh-proxy.com/$official",
                "https://ghproxy.net/$official",
                "https://ghfast.top/$official",
            ),
            allAttempted,
        )
        for (url in allAttempted) {
            assertTrue("每次尝试都应有日志：$url", all404Logs.any { it.contains(url) && it.contains("HTTP 404") })
        }
        assertTrue(all404Logs.last().contains("尚未发布菜单数据包（HTTP 404）"))
        assertTrue(all404Logs.last().contains(official))
    }

    @Test
    fun checkBudgetStopsAfterDeadlineAndClampsTimeouts() {
        val official = PackUpdateConfig.DEFAULT_MANIFEST_URL
        var fakeNow = 1_700_000_000_000L
        val calls = ArrayList<Triple<String, Int, Int>>()
        val logs = ArrayList<String>()
        val budgeted = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { url, connect, read ->
                calls += Triple(url, connect, read)
                fakeNow += 10_000L // 每次尝试耗时 10s
                throw SocketTimeoutException("timed out")
            },
            downloadPack = { _, _ -> throw IOException("no") },
            isOnline = { true },
            manifestUrl = { official },
            clock = { fakeNow },
            log = { logs += it },
            checkBudgetMs = 25_000L,
        )
        val out = budgeted.checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertEquals("网络请求失败（请求超时）", (out as PackCheckOutcome.Failed).reason)
        // 预算 25s：第 1 次 25s 剩余 → 6s/12s；第 2 次剩 15s → 6s/12s；第 3 次剩 5s → 5000/5000；第 4 次剩余 < 500ms → 不再尝试
        assertEquals(3, calls.size)
        assertEquals(6_000 to 12_000, calls[0].second to calls[0].third)
        assertEquals(6_000 to 12_000, calls[1].second to calls[1].third)
        assertEquals(5_000 to 5_000, calls[2].second to calls[2].third)
        assertEquals(official, calls[0].first)
        assertEquals("https://gh-proxy.com/$official", calls[1].first)
        assertEquals("https://ghproxy.net/$official", calls[2].first)
        assertTrue(logs.any { it.contains("总预算") && it.contains("跳过剩余线路") })
    }

    @Test
    fun packDownloadFallsBackToMirrorsAndAllFailureIsReported() {
        val packUrl = "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/menu-pack.zip"
        val remote = PackFixture.manifest().copy(packUrl = packUrl)
        val requested = ArrayList<String>()
        val logs = ArrayList<String>()
        val viaMirror = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> manifestText },
            downloadPack = { url, dest ->
                requested += url
                if (url == packUrl) throw IOException("direct blocked")
                serverZip.copyTo(dest, overwrite = true)
            },
            onPackChanged = {
                packs.reload()
                val loaded = packs.loadActiveRepository(APP_VERSION_CODE)
                lastLoad = loaded
                !loaded.fellBackToBuiltin
            },
            isOnline = { true },
            clock = { now },
            log = { logs += it },
        )
        val ok = viaMirror.install(remote, APP_VERSION_CODE)
        assertTrue("主地址失败后应由镜像下载成功：$ok", ok is PackInstallOutcome.Installed)
        // 先试 manifest 的 packUrl，再试 gh-proxy.com 镜像；成功后不再试其余镜像
        assertEquals(listOf(packUrl, "https://gh-proxy.com/$packUrl"), requested)
        assertEquals("test-pack", store.activePackId)
        assertTrue(logs.any { it.contains("镜像线路可用") && it.contains("gh-proxy.com") })

        // 所有线路都失败 → 返回主地址的失败原因并写全部线路日志，活动包不变
        val allLogs = ArrayList<String>()
        val allRequested = ArrayList<String>()
        val allFail = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> manifestText },
            downloadPack = { url, _ ->
                allRequested += url
                throw IOException("blocked")
            },
            onPackChanged = { true },
            isOnline = { true },
            clock = { now },
            log = { allLogs += it },
        )
        val failOut = allFail.install(remote.copy(packVersion = 9), APP_VERSION_CODE)
        assertEquals("下载失败（blocked）", (failOut as PackInstallOutcome.Failed).message)
        assertEquals(4, allRequested.size)
        assertEquals(packUrl, allRequested[0])
        assertEquals("https://gh-proxy.com/$packUrl", allRequested[1])
        assertEquals("https://ghproxy.net/$packUrl", allRequested[2])
        assertEquals("https://ghfast.top/$packUrl", allRequested[3])
        assertEquals("test-pack", store.activePackId)
        assertTrue(allLogs.last().contains("下载菜单数据包最终失败"))
        assertTrue(allLogs.last().contains("下载失败（blocked）"))
    }

    @Test
    fun rejectsUnsupportedSchemaAndTooNewAppManifest() {
        manifestText = PackFixture.text("pack-manifest-bad-schema.json")
        val badSchema = coordinator.checkForUpdate(2, APP_VERSION_CODE)
        assertTrue(badSchema is PackCheckOutcome.Rejected)
        assertEquals(UpdateDecision.UNSUPPORTED_SCHEMA, (badSchema as PackCheckOutcome.Rejected).decision)
        assertNull(coordinator.pendingUpdate)

        manifestText = PackFixture.text("pack-manifest-requires-newer-app.json")
        val newerApp = coordinator.checkForUpdate(2, APP_VERSION_CODE, force = true)
        assertTrue(newerApp is PackCheckOutcome.Rejected)
        val rejected = newerApp as PackCheckOutcome.Rejected
        assertEquals(UpdateDecision.INCOMPATIBLE_MIN_APP, rejected.decision)
        assertTrue(rejected.reason.contains("99"))
        assertNull(coordinator.pendingUpdate)
    }

    @Test
    fun installSwitchesActivePackAndServesExternalTestRecipes() {
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        val remote = coordinator.pendingUpdate!!
        val installed = coordinator.install(remote, APP_VERSION_CODE)
        assertTrue("应安装成功：$installed", installed is PackInstallOutcome.Installed)
        installed as PackInstallOutcome.Installed
        assertEquals("test-pack", installed.packId)
        assertEquals(3, installed.packVersion)
        assertEquals(2, installed.recipeCount)
        assertEquals(1, installed.sources)
        assertEquals("test-pack", store.activePackId)
        assertNull(coordinator.pendingUpdate)

        // MenuPackRepository 选到外部包
        val active = packs.activePack()
        assertEquals(PackLocation.EXTERNAL_DIR, active.location)
        assertEquals("test-pack", active.packId)
        assertEquals(3, active.packVersion)
        assertEquals(2, active.recipeCount)
        assertEquals("testkitchen", active.primarySourceId)
        assertEquals("test-pack-v3", active.rootDir?.name)

        // 重载后的仓库读到夹具的 2 道测试菜
        val loaded = lastLoad!!
        assertFalse(loaded.fellBackToBuiltin)
        val repo = loaded.repository
        assertEquals(2, repo.recipeCount)
        assertEquals(listOf("测试菜一", "测试菜二"), repo.allRecipes().map { it.name })
        assertTrue(repo.allRecipes().all { it.sourceId == "testkitchen" })
        val first = repo.allRecipes().first()
        assertEquals("testkitchen:test_dish/测试菜一/测试菜一", first.uid)
        assertEquals(first, repo.recipeByUid(first.uid))
        assertEquals(1, repo.search("测试菜一").size)
        assertEquals("测试菜一", repo.search("cscy").first().entry.name)
        assertTrue("外部包没带 tips 时应为空列表", repo.tips().isEmpty())

        // 封面 URI 按外部包根解析
        val coverUri = repo.coverUri(first, full = true)
        assertNotNull(coverUri)
        assertTrue(coverUri!!.startsWith("file://"))
        assertTrue(coverUri.endsWith("test-pack-v3/covers/full/test_dish__测试菜一-960.webp"))
        assertEquals("covers/test_dish__测试菜一-480.webp", first.cover.file)
        assertEquals("covers/full/test_dish__测试菜一-960.webp", first.cover.fullFile)

        // 下载缓存已清理；外部包目录只剩新包
        assertTrue(cacheDir.listFiles().isNullOrEmpty())
        assertEquals(listOf("test-pack-v3"), packsRoot.listFiles()!!.map { it.name }.sorted())
    }

    @Test
    fun dismissRemembersPostponedVersion() {
        coordinator.dismiss(PackFixture.manifest())
        assertEquals(3, store.dismissedPackVersion)
        coordinator.dismiss(PackFixture.manifest().copy(packVersion = 4))
        assertEquals(4, store.dismissedPackVersion)
        store.clearDismissed()
        assertEquals(0, store.dismissedPackVersion)
    }

    @Test
    fun failedInstallKeepsPreviousActivePackAndIsRetryable() {
        // 先成功装一版 v3
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        assertTrue(coordinator.install(coordinator.pendingUpdate!!, APP_VERSION_CODE) is PackInstallOutcome.Installed)
        assertEquals("test-pack", store.activePackId)
        assertEquals(3, packs.activePack().packVersion)

        // sha256 不符的新版 v5：失败，保留原活动包
        val badSha = PackFixture.manifest().copy(packVersion = 5, sha256 = "0".repeat(64))
        val shaFail = coordinator.install(badSha, APP_VERSION_CODE)
        assertTrue(shaFail is PackInstallOutcome.Failed)
        assertTrue((shaFail as PackInstallOutcome.Failed).message.contains("sha256"))
        assertEquals("test-pack", store.activePackId)
        assertEquals(3, packs.activePack().packVersion)
        assertTrue(File(packsRoot, "test-pack-v3/data/recipes.json").isFile)
        assertFalse(File(packsRoot, "test-pack-v5").exists())

        // 大小不符：失败
        val badSize = PackFixture.manifest().copy(packVersion = 5, size = 999_999L)
        val sizeFail = coordinator.install(badSize, APP_VERSION_CODE)
        assertTrue(sizeFail is PackInstallOutcome.Failed)
        assertTrue((sizeFail as PackInstallOutcome.Failed).message.contains("大小不符"))
        assertEquals(3, packs.activePack().packVersion)

        // 下载失败：失败，原包不动、缓存清干净
        val failingDownload = PackUpdateCoordinator(
            packsRoot = packsRoot,
            cacheDir = cacheDir,
            store = store,
            fetchManifest = { _, _, _ -> manifestText },
            downloadPack = { _, _ -> throw IOException("boom") },
            onPackChanged = { true },
            isOnline = { true },
            clock = { now },
        )
        val dlFail = failingDownload.install(PackFixture.manifest().copy(packVersion = 5), APP_VERSION_CODE)
        assertTrue(dlFail is PackInstallOutcome.Failed)
        assertEquals("下载失败（boom）", (dlFail as PackInstallOutcome.Failed).message)
        assertEquals("test-pack", store.activePackId)
        assertEquals(3, packs.activePack().packVersion)
        assertTrue(cacheDir.listFiles().isNullOrEmpty())

        // 失败后可重试：再装一次原始 v3 清单（now 指向修复后的远端）
        assertTrue(coordinator.install(PackFixture.manifest(), APP_VERSION_CODE) is PackInstallOutcome.Installed)
        assertEquals(3, packs.activePack().packVersion)
    }

    @Test
    fun installCleansOldExternalPacks() {
        val oldDir = File(packsRoot, "old-pack-v1").apply { mkdirs() }
        File(oldDir, "stale.txt").writeText("old")
        val anotherOld = File(packsRoot, "builtin-v1").apply { mkdirs() }
        File(anotherOld, "stale.txt").writeText("old")

        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        assertTrue(coordinator.install(coordinator.pendingUpdate!!, APP_VERSION_CODE) is PackInstallOutcome.Installed)

        assertFalse(oldDir.exists())
        assertFalse(anotherOld.exists())
        assertEquals(listOf("test-pack-v3"), packsRoot.listFiles()!!.map { it.name }.sorted())
    }

    @Test
    fun installRevertsSwitchWhenNewPackCannotLoad() {
        packChangedOk = false
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        val out = coordinator.install(coordinator.pendingUpdate!!, APP_VERSION_CODE)
        assertTrue(out is PackInstallOutcome.Failed)
        assertTrue((out as PackInstallOutcome.Failed).message.contains("回退"))
        assertNull(store.activePackId)
        assertFalse(File(packsRoot, "test-pack-v3").exists())
        assertEquals("builtin-v1", packs.activePack().packId)
    }

    @Test
    fun rollbackToBuiltinClearsActivePackAndDeletesExternalPacks() {
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        assertTrue(coordinator.install(coordinator.pendingUpdate!!, APP_VERSION_CODE) is PackInstallOutcome.Installed)
        assertEquals(PackLocation.EXTERNAL_DIR, packs.activePack().location)

        // 回滚（与 Application.rollbackToBuiltinPack 相同步骤）：清 active_pack_id + 删外部包 + 重载
        store.activePackId = null
        store.clearDismissed()
        packsRoot.deleteRecursively()
        packs.reload()
        val loaded = packs.loadActiveRepository(APP_VERSION_CODE)
        assertFalse(loaded.fellBackToBuiltin)
        assertTrue(loaded.pack.isBuiltin)
        assertEquals("builtin-v1", loaded.pack.packId)
        assertEquals(3, loaded.pack.packVersion)
        assertEquals(374, loaded.repository.recipeCount)
        assertEquals(PackLocation.BUILTIN_ASSETS, packs.activePack().location)
        assertTrue("回滚后仓库读到内置 374 道菜", loaded.repository.allRecipes().any { it.name == "拔丝土豆" })
    }

    @Test
    fun brokenExternalPackFallsBackToBuiltin() {
        // 外部包清单合法（v9）但缺 data/recipes.json 等数据文件
        val dataDir = File(packsRoot, "test-pack-v9/data").apply { mkdirs() }
        File(dataDir, "menu-pack.json").writeText(
            """{"schemaVersion":1,"packId":"test-pack","packVersion":9,"minAppVersion":1,""" +
                """"recipeCount":2,"sources":[{"sourceId":"testkitchen","name":"Test Kitchen","recipeCount":2}]}""",
            Charsets.UTF_8,
        )
        store.activePackId = "test-pack"
        // 清单解析正常时 activePack() 选到外部包
        assertEquals(PackLocation.EXTERNAL_DIR, packs.activePack().location)
        assertEquals(9, packs.activePack().packVersion)

        // 加载时发现缺文件 → 自动回落内置包
        val loaded = packs.loadActiveRepository(APP_VERSION_CODE)
        assertTrue(loaded.fellBackToBuiltin)
        val reason = loaded.fallbackReason
        assertNotNull(reason)
        assertTrue(reason!!.contains("test-pack"))
        assertTrue(reason.contains("缺少"))
        assertEquals("test-pack", loaded.attemptedPack.packId)
        assertEquals("builtin-v1", loaded.pack.packId)
        assertTrue(loaded.pack.isBuiltin)
        assertEquals(374, loaded.repository.recipeCount)
    }

    @Test
    fun corruptExternalPackRecipesFallsBackToBuiltin() {
        assertTrue(coordinator.checkForUpdate(2, APP_VERSION_CODE) is PackCheckOutcome.Available)
        assertTrue(coordinator.install(coordinator.pendingUpdate!!, APP_VERSION_CODE) is PackInstallOutcome.Installed)

        // 把已安装外部包的 recipes.json 破坏
        val recipesFile = File(packsRoot, "test-pack-v3/data/recipes.json")
        recipesFile.writeText("{ this is not json", Charsets.UTF_8)

        val loaded = packs.loadActiveRepository(APP_VERSION_CODE)
        assertTrue(loaded.fellBackToBuiltin)
        assertTrue(loaded.attemptedPack.packId == "test-pack")
        assertEquals("builtin-v1", loaded.pack.packId)
        assertEquals(374, loaded.repository.recipeCount)
        assertTrue(loaded.fallbackReason?.contains("加载失败") == true)
    }

    private companion object {
        const val APP_VERSION_CODE = 7
    }
}

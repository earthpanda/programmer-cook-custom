package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 数据包更新规则单测（不联网）：
 * - 远端清单解析（夹具 manifest + 兼容调研草案的多余字段）；
 * - 拒绝条件：schemaVersion / packVersion 比较 / minAppVersionCode / 字段非法；
 * - 24h 节流判定；sha256 已知向量与夹具 zip 校验；检查地址常量与覆盖。
 */
class PackUpdateRulesTest {

    @Test
    fun parsesFixtureRemoteManifestAndMatchesZip() {
        val manifest = PackFixture.manifest()
        assertEquals(1, manifest.schemaVersion)
        assertEquals("test-pack", manifest.packId)
        assertEquals(3, manifest.packVersion)
        assertEquals(1, manifest.minAppVersionCode)
        assertEquals(2, manifest.recipeCount)
        assertEquals(1, manifest.sources.size)
        val source = manifest.sources[0]
        assertEquals("testkitchen", source.sourceId)
        assertEquals("Test Kitchen", source.displayLabel)
        assertEquals("CC0-1.0", source.license)
        assertEquals("CC0 1.0 Universal", source.licenseName)
        assertTrue(manifest.packUrl.startsWith("https://"))
        assertNull(PackManifestRules.validate(manifest))

        // 夹具清单里的 sha256 / size 与夹具 zip 一致
        val zip = PackFixture.bytes(PackFixture.ZIP_NAME)
        assertEquals(zip.size.toLong(), manifest.size)
        assertEquals(PackDigest.sha256(zip), manifest.sha256)
    }

    @Test
    fun ignoresUnknownFieldsFromResearchDraft() {
        val json = """
            {
              "schemaVersion": 1,
              "packId": "menu-pack-cn",
              "packVersion": 5,
              "generatedAt": "2026-12-17T18:00:00+08:00",
              "minAppVersionCode": 7,
              "recipeCount": 400,
              "packName": "菜单数据包（中文家常菜 + 补充源）",
              "channel": "stable",
              "basePack": "builtin-1.3.x",
              "generator": {"name": "howtocook-pack-builder", "version": "0.3.0", "runId": "gh-1"},
              "sources": [
                {
                  "sourceId": "howtocook",
                  "displayName": "HowToCook（程序员做饭指南）",
                  "license": "Unlicense",
                  "licenseName": "The Unlicense（公有领域）",
                  "licenseUrl": "https://unlicense.org/",
                  "repo": "Anduin2017/HowToCook",
                  "upstreamCommit": "deadbeef",
                  "attributionText": "菜谱来自 Anduin2017/HowToCook"
                }
              ],
              "artifacts": {"packSha256": "aa"},
              "compatibility": {"dataSchemaVersion": 2, "requiredFeatures": ["fourSectionRecipe"]},
              "rollback": {"keepPrevious": true, "maxKeptPacks": 2},
              "packUrl": "https://example.invalid/pack.zip",
              "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
              "size": 12345
            }
        """.trimIndent()
        val manifest = PackManifestRules.parse(json)
        assertEquals("menu-pack-cn", manifest.packId)
        assertEquals(5, manifest.packVersion)
        assertEquals("HowToCook（程序员做饭指南）", manifest.sources[0].displayLabel)
        assertEquals(UpdateDecision.AVAILABLE, PackManifestRules.decide(manifest, activePackVersion = 4, appVersionCode = 7))
        assertEquals(UpdateDecision.NO_UPDATE, PackManifestRules.decide(manifest, activePackVersion = 5, appVersionCode = 7))
    }

    @Test
    fun rejectsManifestBySchemaVersionAndVersionCompare() {
        val valid = PackFixture.manifest()
        assertEquals(UpdateDecision.AVAILABLE, PackManifestRules.decide(valid, activePackVersion = 2, appVersionCode = 7))
        assertEquals(UpdateDecision.NO_UPDATE, PackManifestRules.decide(valid, activePackVersion = 3, appVersionCode = 7))
        assertEquals(UpdateDecision.OLDER_VERSION, PackManifestRules.decide(valid, activePackVersion = 4, appVersionCode = 7))
        assertTrue(
            PackManifestRules.describe(UpdateDecision.OLDER_VERSION, valid, 4, 7).contains("更旧"),
        )
        assertTrue(PackManifestRules.describe(UpdateDecision.AVAILABLE, valid, 2, 7).contains("v3（当前 v2）"))

        // 坏清单夹具：schemaVersion=2 → 拒绝
        val badSchema = PackManifestRules.parse(PackFixture.text("pack-manifest-bad-schema.json"))
        assertEquals(UpdateDecision.UNSUPPORTED_SCHEMA, PackManifestRules.decide(badSchema, 2, 7))
        assertTrue(PackManifestRules.describe(UpdateDecision.UNSUPPORTED_SCHEMA, badSchema, 2, 7).contains("schemaVersion=2"))

        // 旧版清单夹具：packVersion=2
        val older = PackManifestRules.parse(PackFixture.text("pack-manifest-older.json"))
        assertEquals(UpdateDecision.NO_UPDATE, PackManifestRules.decide(older, 2, 7))
        assertEquals(UpdateDecision.OLDER_VERSION, PackManifestRules.decide(older, 3, 7))
    }

    @Test
    fun rejectsManifestByMinAppVersionCode() {
        val valid = PackFixture.manifest()
        assertEquals(
            UpdateDecision.INCOMPATIBLE_MIN_APP,
            PackManifestRules.decide(valid.copy(minAppVersionCode = 8), activePackVersion = 2, appVersionCode = 7),
        )
        assertEquals(
            UpdateDecision.AVAILABLE,
            PackManifestRules.decide(valid.copy(minAppVersionCode = 7), activePackVersion = 2, appVersionCode = 7),
        )
        val newerApp = PackManifestRules.parse(PackFixture.text("pack-manifest-requires-newer-app.json"))
        assertEquals(UpdateDecision.INCOMPATIBLE_MIN_APP, PackManifestRules.decide(newerApp, 2, 7))
        assertTrue(PackManifestRules.describe(UpdateDecision.INCOMPATIBLE_MIN_APP, newerApp, 2, 7).contains("99"))
    }

    @Test
    fun rejectsInvalidFieldsAndUnparseableJson() {
        val valid = PackFixture.manifest()
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(sha256 = "xyz"), 2, 7))
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(size = 0L), 2, 7))
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(packUrl = "ftp://example.invalid/p.zip"), 2, 7))
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(packId = "../evil"), 2, 7))
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(packVersion = 0), 2, 7))
        assertEquals(UpdateDecision.INVALID, PackManifestRules.decide(valid.copy(recipeCount = -1), 2, 7))
        assertEquals(UpdateDecision.UNSUPPORTED_SCHEMA, PackManifestRules.decide(valid.copy(schemaVersion = 0), 2, 7))

        var threw = false
        try {
            PackManifestRules.parse("{ not json")
        } catch (t: Throwable) {
            threw = true
        }
        assertTrue("非法 JSON 应抛异常", threw)
    }

    @Test
    fun versionComparisonIsStrictlyNewer() {
        assertTrue(PackManifestRules.isNewer(3, 2))
        assertTrue(PackManifestRules.isNewer(2, 1))
        assertFalse(PackManifestRules.isNewer(2, 2))
        assertFalse(PackManifestRules.isNewer(1, 2))
    }

    @Test
    fun checkIntervalIs24Hours() {
        val now = 1_800_000_000_000L
        assertEquals(86_400_000L, PackUpdateSchedule.CHECK_INTERVAL_MS)
        assertTrue(PackUpdateSchedule.shouldCheck(0L, now))
        assertFalse(PackUpdateSchedule.shouldCheck(now - 1L, now))
        assertFalse(PackUpdateSchedule.shouldCheck(now - 23L * 3600_000L, now))
        assertFalse(PackUpdateSchedule.shouldCheck(now - PackUpdateSchedule.CHECK_INTERVAL_MS + 1L, now))
        assertTrue(PackUpdateSchedule.shouldCheck(now - PackUpdateSchedule.CHECK_INTERVAL_MS, now))
        assertTrue(PackUpdateSchedule.shouldCheck(now - 30L * 3600_000L, now))
        // 时钟回拨（上次检查时间在未来）→ 允许检查
        assertTrue(PackUpdateSchedule.shouldCheck(now + 3600_000L, now))
        // 自定义间隔
        assertTrue(PackUpdateSchedule.shouldCheck(now - 1000L, now, intervalMs = 500L))
        assertFalse(PackUpdateSchedule.shouldCheck(now - 100L, now, intervalMs = 500L))
    }

    @Test
    fun sha256MatchesKnownVectorAndFixtureZip() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            PackDigest.sha256("abc".toByteArray(Charsets.UTF_8)),
        )
        val manifest = PackFixture.manifest()
        val tmp = PackFixture.tempDir("digest")
        try {
            val zip = PackFixture.copyZipTo(tmp)
            assertEquals(manifest.sha256, PackDigest.sha256(zip))
            assertTrue(PackDigest.matches(manifest.sha256.uppercase(), manifest.sha256))
            assertFalse(PackDigest.matches("0".repeat(64), manifest.sha256))
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun manifestUrlDefaultIsGithubReleaseConstantAndOverridable() {
        // 0.2.7：改用固定 tag menu-packs（不用 releases/latest，避免被 App APK Release 抢占）
        assertEquals(
            "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json",
            PackUpdateConfig.DEFAULT_MANIFEST_URL,
        )
        assertFalse(PackUpdateConfig.DEFAULT_MANIFEST_URL.contains("releases/latest"))
        assertEquals(
            "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs",
            PackUpdateConfig.RELEASE_TAG_BASE_URL,
        )
        assertEquals("尚未发布菜单数据包（HTTP 404）", PackUpdateConfig.NOT_PUBLISHED_MESSAGE)
        val original = PackUpdateConfig.manifestUrl
        try {
            PackUpdateConfig.manifestUrl = "https://example.invalid/custom/pack-manifest.json"
            assertEquals("https://example.invalid/custom/pack-manifest.json", PackUpdateConfig.manifestUrl)
            PackUpdateConfig.resetManifestUrl()
            assertTrue(PackUpdateConfig.manifestUrl.endsWith("/menu-packs/pack-manifest.json"))
        } finally {
            PackUpdateConfig.manifestUrl = original
        }
    }

    @Test
    fun acceptsNumericStringPackVersionAndRejectsNonIntegerText() {
        val json = PackFixture.text("pack-manifest.json")
        val stringVersion = json.replace("\"packVersion\": 3", "\"packVersion\": \"3\"")
        assertTrue("夹具应含整数 packVersion: 3", stringVersion != json)
        val parsed = PackManifestRules.parse(stringVersion)
        assertEquals(3, parsed.packVersion)
        assertEquals(UpdateDecision.AVAILABLE, PackManifestRules.decide(parsed, 2, 7))
        assertEquals(UpdateDecision.NO_UPDATE, PackManifestRules.decide(parsed, 3, 7))

        // 带空格的数字字符串也接受
        val spaced = json.replace("\"packVersion\": 3", "\"packVersion\": \" 12 \"")
        assertEquals(12, PackManifestRules.parse(spaced).packVersion)

        // 非法写法一律拒绝（含 0.2.5 主盒素材里的 "0.0.0-test+1"）：解析报错，或解析后判定为不可用
        for (bad in listOf("\"0.0.0-test+1\"", "\"3.5\"", "\"abc\"", "\"\"", "true", "3.5", "null", "[3]")) {
            val badJson = json.replace("\"packVersion\": 3", "\"packVersion\": $bad")
            val rejected = try {
                val p = PackManifestRules.parse(badJson)
                PackManifestRules.decide(p, 2, 7) != UpdateDecision.AVAILABLE
            } catch (t: Throwable) {
                true
            }
            assertTrue("应拒绝 packVersion=$bad", rejected)
        }

        // 其它整数字段同样容错（schemaVersion / minAppVersionCode / recipeCount / sources[].recipeCount）
        val otherInts = json
            .replace("\"schemaVersion\": 1", "\"schemaVersion\": \"1\"")
            .replace("\"minAppVersionCode\": 1", "\"minAppVersionCode\": \"1\"")
            .replace("\"recipeCount\": 2", "\"recipeCount\": \"2\"")
        val p2 = PackManifestRules.parse(otherInts)
        assertEquals(1, p2.schemaVersion)
        assertEquals(1, p2.minAppVersionCode)
        assertEquals(2, p2.recipeCount)
        assertEquals(2, p2.sources[0].recipeCount)
        assertEquals(UpdateDecision.AVAILABLE, PackManifestRules.decide(p2, 2, 7))
    }

    @Test
    fun innerMenuPackManifestAcceptsNumericStringPackVersionAndRejectsText() {
        val inner = """
            {
              "schemaVersion": "1",
              "packId": "test-pack",
              "packVersion": "3",
              "version": "9",
              "minAppVersion": "1",
              "recipeCount": "2",
              "sources": [{"sourceId": "testkitchen", "recipeCount": "2"}]
            }
        """.trimIndent()
        val manifest = HowToCookJson.decodeFromString(MenuPackManifest.serializer(), inner)
        assertEquals(3, manifest.packVersion)
        assertEquals(3, manifest.effectiveVersion)
        assertEquals(2, manifest.recipeCount)
        assertEquals(1, manifest.minAppVersion)
        assertEquals(9, manifest.version)
        assertEquals(2, manifest.sources[0].recipeCount)

        // 非整数串仍拒绝（与 0.2.5 主盒验证里的 "0.0.0-test+1" 同型）
        for (bad in listOf("\"0.0.0-test+1\"", "\"3.5\"", "\"abc\"")) {
            var threw = false
            try {
                HowToCookJson.decodeFromString(
                    MenuPackManifest.serializer(),
                    """{"schemaVersion":1,"packId":"test-pack","packVersion":$bad}""",
                )
            } catch (t: Throwable) {
                threw = true
            }
            assertTrue("应拒绝内层 packVersion=$bad", threw)
        }
    }
}

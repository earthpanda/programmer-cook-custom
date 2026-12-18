package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 数据包安装器单测（本地夹具，不联网）：
 * 正常安装（含把根 menu-pack.json 归一写入 data/menu-pack.json）、
 * 大小 / sha256 不符拒绝、recipeCount 与实际条数不符拒绝、recipes.json 损坏拒绝、
 * 缺 menu-pack.json、packId / 版本 / minAppVersion 不符拒绝、zip-slip 拒绝且不留半成品。
 */
class PackInstallerTest {

    private lateinit var tmp: File
    private lateinit var packsRoot: File
    private lateinit var zip: File

    private val manifest: RemotePackManifest get() = PackFixture.manifest()

    @Before
    fun setUp() {
        tmp = PackFixture.tempDir("installer")
        packsRoot = File(tmp, "packs")
        zip = PackFixture.copyZipTo(File(tmp, "download"))
    }

    @After
    fun tearDown() {
        tmp.deleteRecursively()
    }

    @Test
    fun installsFixturePackAndNormalizesManifest() {
        val result = PackInstaller.install(zip, packsRoot, manifest.toExpected(), appVersionCode = 7)
        assertTrue("应安装成功：$result", result is PackInstallResult.Installed)
        result as PackInstallResult.Installed
        assertEquals("test-pack", result.packId)
        assertEquals(3, result.packVersion)
        assertEquals(2, result.recipeCount)
        assertEquals(1, result.sourceCount)
        assertEquals("test-pack-v3", result.packDir.name)

        assertTrue(File(result.packDir, "menu-pack.json").isFile)
        assertTrue(File(result.packDir, "data/menu-pack.json").isFile)
        assertTrue(File(result.packDir, "data/recipes.json").isFile)
        assertTrue(File(result.packDir, "data/search-index.json").isFile)
        assertTrue(File(result.packDir, "data/placeholder.json").isFile)
        assertTrue(File(result.packDir, "covers/test_dish__测试菜一-480.webp").isFile)
        assertTrue(File(result.packDir, "covers/full/test_dish__测试菜二-960.webp").isFile)
        assertTrue(File(result.packDir, "ATTRIBUTION.md").isFile)

        // 归一后的 data/menu-pack.json 能被 MenuPackManifest 解析
        val installed = HowToCookJson.decodeFromString(
            MenuPackManifest.serializer(),
            File(result.packDir, "data/menu-pack.json").readText(Charsets.UTF_8),
        )
        assertEquals("test-pack", installed.packId)
        assertEquals(3, installed.effectiveVersion)
        assertEquals(2, installed.recipeCount)
        assertEquals("testkitchen", installed.sources.first().sourceId)

        // 没有残留 .tmp-* 临时目录
        val names = packsRoot.listFiles()!!.map { it.name }.sorted()
        assertEquals(listOf("test-pack-v3"), names)
    }

    @Test
    fun rejectsWhenSizeDoesNotMatchManifest() {
        val expected = manifest.toExpected().copy(size = manifest.size + 1)
        val result = PackInstaller.install(zip, packsRoot, expected, 7)
        assertTrue(result is PackInstallResult.Failed)
        result as PackInstallResult.Failed
        assertEquals(PackInstaller.REASON_SIZE, result.reason)
        assertTrue(result.message.contains("大小不符"))
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsWhenSha256DoesNotMatchManifest() {
        val expected = manifest.toExpected().copy(sha256 = "0".repeat(64))
        val result = PackInstaller.install(zip, packsRoot, expected, 7)
        assertTrue(result is PackInstallResult.Failed)
        result as PackInstallResult.Failed
        assertEquals(PackInstaller.REASON_SHA, result.reason)
        assertTrue(result.message.contains("sha256"))
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsWhenRecipeCountDoesNotMatchExpectedOrActual() {
        // 远端清单声明 5 条，实际 2 条
        val expectedFive = manifest.toExpected().copy(recipeCount = 5)
        val r1 = PackInstaller.install(zip, packsRoot, expectedFive, 7)
        assertTrue(r1 is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_RECIPE_COUNT, (r1 as PackInstallResult.Failed).reason)

        // 包内 menu-pack.json 声明 2 条，但 data/recipes.json 只有 1 条
        val work = File(tmp, "work-count")
        extractFixture(work)
        val recipesFile = File(work, "data/recipes.json")
        val recipes = HowToCookJson.decodeFromString(RecipesFile.serializer(), recipesFile.readText(Charsets.UTF_8))
        recipesFile.writeText(HowToCookJson.encodeToString(RecipesFile.serializer(), recipes.copy(recipes = recipes.recipes.take(1))), Charsets.UTF_8)
        val modZip = rezip(work, File(tmp, "count-mismatch.zip"))
        val r2 = PackInstaller.install(modZip, packsRoot, expectedFor(modZip), 7)
        assertTrue(r2 is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_RECIPE_COUNT, (r2 as PackInstallResult.Failed).reason)
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsCorruptRecipesJson() {
        val work = File(tmp, "work-corrupt")
        extractFixture(work)
        File(work, "data/recipes.json").writeText("{ this is not valid json", Charsets.UTF_8)
        val modZip = rezip(work, File(tmp, "corrupt.zip"))
        val result = PackInstaller.install(modZip, packsRoot, expectedFor(modZip), 7)
        assertTrue(result is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_RECIPES_INVALID, (result as PackInstallResult.Failed).reason)
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsMissingManifest() {
        val onlyOther = File(tmp, "no-manifest.zip")
        ZipOutputStream(onlyOther.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("ATTRIBUTION.md"))
            zos.write("hello".toByteArray())
            zos.closeEntry()
        }
        val result = PackInstaller.install(onlyOther, packsRoot, expectedFor(onlyOther), 7)
        assertTrue(result is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_MANIFEST_MISSING, (result as PackInstallResult.Failed).reason)
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsPackIdVersionAndMinAppMismatch() {
        val base = manifest.toExpected()
        val badId = PackInstaller.install(zip, packsRoot, base.copy(packId = "other-pack"), 7)
        assertEquals(PackInstaller.REASON_PACK_ID_MISMATCH, (badId as PackInstallResult.Failed).reason)

        val badVersion = PackInstaller.install(zip, packsRoot, base.copy(packVersion = 4), 7)
        assertEquals(PackInstaller.REASON_VERSION_MISMATCH, (badVersion as PackInstallResult.Failed).reason)

        val badApp = PackInstaller.install(zip, packsRoot, base.copy(minAppVersionCode = 99), 7)
        assertEquals(PackInstaller.REASON_MIN_APP, (badApp as PackInstallResult.Failed).reason)

        // 包内 minAppVersion（=1）超过当前 App versionCode
        val appTooOld = PackInstaller.install(zip, packsRoot, base, appVersionCode = 0)
        assertEquals(PackInstaller.REASON_MIN_APP, (appTooOld as PackInstallResult.Failed).reason)
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun rejectsZipSlipZipAndLeavesNoPartialFiles() {
        val evil = File(tmp, "evil.zip")
        ZipOutputStream(evil.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("menu-pack.json"))
            zos.write("{}".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("../escaped.txt"))
            zos.write("evil".toByteArray())
            zos.closeEntry()
        }
        val result = PackInstaller.install(evil, packsRoot, expectedFor(evil), 7)
        assertTrue(result is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_ZIP_SLIP, (result as PackInstallResult.Failed).reason)
        assertFalse(File(tmp, "escaped.txt").exists())
        assertFalse(File(packsRoot.parentFile, "escaped.txt").exists())
        assertTrue("不应留下临时目录 / 半成品", packsRoot.listFiles().isNullOrEmpty())
    }

    @Test
    fun acceptsNumericStringPackVersionInsideZipManifestAndRejectsText() {
        // 内层 menu-pack.json 的 packVersion 写成字符串 "3" → 容错为 3，照常安装
        val work = File(tmp, "work-string-version")
        extractFixture(work)
        val manifestFile = File(work, "menu-pack.json")
        val original = manifestFile.readText(Charsets.UTF_8)
        val replaced = original.replace("\"packVersion\": 3", "\"packVersion\": \"3\"")
        assertTrue("夹具内层清单应含整数 packVersion: 3", replaced != original)
        manifestFile.writeText(replaced, Charsets.UTF_8)
        val okZip = rezip(work, File(tmp, "string-version.zip"))
        val ok = PackInstaller.install(okZip, packsRoot, expectedFor(okZip), 7)
        assertTrue("应接受字符串数字 packVersion：$ok", ok is PackInstallResult.Installed)
        assertEquals(3, (ok as PackInstallResult.Installed).packVersion)

        // 非整数文本（"0.0.0-test+1"）仍拒绝为「清单解析失败」
        val workBad = File(tmp, "work-text-version")
        extractFixture(workBad)
        val badManifest = File(workBad, "menu-pack.json")
        badManifest.writeText(
            badManifest.readText(Charsets.UTF_8).replace("\"packVersion\": 3", "\"packVersion\": \"0.0.0-test+1\""),
            Charsets.UTF_8,
        )
        val badZip = rezip(workBad, File(tmp, "text-version.zip"))
        val bad = PackInstaller.install(badZip, packsRoot, expectedFor(badZip), 7)
        assertTrue(bad is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_MANIFEST_INVALID, (bad as PackInstallResult.Failed).reason)
    }

    @Test
    fun rejectsNonZipFile() {
        val notZip = File(tmp, "not-a-zip.bin")
        notZip.writeText("plain text pretending to be a pack")
        val result = PackInstaller.install(notZip, packsRoot, expectedFor(notZip), 7)
        assertTrue(result is PackInstallResult.Failed)
        assertEquals(PackInstaller.REASON_ZIP_INVALID, (result as PackInstallResult.Failed).reason)
        assertTrue(packsRoot.listFiles().isNullOrEmpty())
    }

    private fun expectedFor(zipFile: File): ExpectedPack = manifest.toExpected().copy(
        sha256 = PackDigest.sha256(zipFile),
        size = zipFile.length(),
    )

    private fun extractFixture(dest: File) {
        val srcZip = PackFixture.copyZipTo(File(tmp, "_src-${dest.name}"))
        PackZip.unzip(srcZip, dest)
    }

    private fun rezip(sourceDir: File, out: File): File {
        val prefix = sourceDir.absolutePath.length + 1
        ZipOutputStream(out.outputStream()).use { zos ->
            sourceDir.walkTopDown().filter { it.isFile }.sortedBy { it.absolutePath }.forEach { file ->
                val rel = file.absolutePath.substring(prefix).replace('\\', '/')
                zos.putNextEntry(ZipEntry(rel))
                zos.write(file.readBytes())
                zos.closeEntry()
            }
        }
        return out
    }
}

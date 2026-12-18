package com.yexingyu.howtocook.tv.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipOutputStream

/**
 * 数据包 zip 安全解压单测：正常解压夹具 zip；zip-slip / 绝对路径 / 盘符条目一律拒绝且不写出目标目录之外。
 */
class PackZipTest {

    private lateinit var tmp: File

    @Before
    fun setUp() {
        tmp = PackFixture.tempDir("zip")
    }

    @After
    fun tearDown() {
        tmp.deleteRecursively()
    }

    @Test
    fun unzipsFixturePackContents() {
        val zip = PackFixture.copyZipTo(tmp)
        val dest = File(tmp, "out")
        val count = PackZip.unzip(zip, dest)
        assertTrue(count >= 9)
        val expected = listOf(
            "menu-pack.json",
            "data/recipes.json",
            "data/search-index.json",
            "data/placeholder.json",
            "covers/test_dish__测试菜一-480.webp",
            "covers/test_dish__测试菜二-480.webp",
            "covers/full/test_dish__测试菜一-960.webp",
            "covers/full/test_dish__测试菜二-960.webp",
            "ATTRIBUTION.md",
        )
        for (rel in expected) {
            assertTrue("缺少 $rel", File(dest, rel).isFile)
        }
        val recipes = HowToCookJson.decodeFromString(
            RecipesFile.serializer(),
            File(dest, "data/recipes.json").readText(Charsets.UTF_8),
        )
        assertEquals(2, recipes.recipes.size)
        assertEquals(listOf("测试菜一", "测试菜二"), recipes.recipes.map { it.name })
        assertEquals("testkitchen", recipes.sourceId)
    }

    @Test
    fun rejectsZipSlipEntriesAndWritesNothingOutsideDestination() {
        val malicious = listOf(
            "../evil.txt",
            "a/../../evil.txt",
            "/abs-evil.txt",
            "..\\evil.txt",
            "C:/evil.txt",
            "covers/../../../evil.txt",
        )
        malicious.forEachIndexed { index, entryName ->
            val zip = File(tmp, "malicious-$index.zip")
            buildZip(zip, mapOf(entryName to "evil".toByteArray()))
            val dest = File(tmp, "dest-$index")
            var threw = false
            try {
                PackZip.unzip(zip, dest)
            } catch (e: PackZipException) {
                threw = true
            }
            assertTrue("应拒绝条目：$entryName", threw)
            assertFalse("不应写出目标目录之外：${File(tmp, "evil.txt").absolutePath}", File(tmp, "evil.txt").exists())
            assertFalse("不应写出仓库 / 临时目录之外", File(tmp.parentFile, "evil.txt").exists())
            assertTrue("目标目录内不应有 evil.txt", !File(dest, "evil.txt").exists())
        }
    }

    @Test
    fun rejectsCorruptedZip() {
        val bad = File(tmp, "bad.zip")
        bad.writeText("this is not a zip")
        var threw = false
        try {
            PackZip.unzip(bad, File(tmp, "out-bad"))
        } catch (e: ZipException) {
            threw = true
        }
        assertTrue("损坏 zip 应抛 ZipException", threw)
    }

    @Test
    fun extractsNormalNestedEntriesAndDirectories() {
        val zip = File(tmp, "normal.zip")
        buildZip(
            zip,
            mapOf(
                "data/" to null,
                "data/recipes.json" to "{}".toByteArray(),
                "covers/a.webp" to byteArrayOf(1, 2, 3),
            ),
        )
        val dest = File(tmp, "out-normal")
        PackZip.unzip(zip, dest)
        assertEquals("{}", File(dest, "data/recipes.json").readText(Charsets.UTF_8))
        assertEquals(3, File(dest, "covers/a.webp").length().toInt())
    }

    private fun buildZip(out: File, entries: Map<String, ByteArray?>) {
        ZipOutputStream(out.outputStream()).use { zos ->
            entries.forEach { (name, data) ->
                val entry = ZipEntry(name)
                zos.putNextEntry(entry)
                if (data != null) zos.write(data)
                zos.closeEntry()
            }
        }
    }
}

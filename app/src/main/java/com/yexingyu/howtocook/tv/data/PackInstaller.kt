package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.KSerializer
import java.io.File
import java.io.IOException
import java.util.zip.ZipException

/** 期望安装的数据包（来自远端清单）。 */
data class ExpectedPack(
    val packId: String,
    val packVersion: Int,
    val sha256: String,
    val size: Long,
    val recipeCount: Int,
    val minAppVersionCode: Int,
)

fun RemotePackManifest.toExpected(): ExpectedPack = ExpectedPack(
    packId = packId,
    packVersion = packVersion,
    sha256 = sha256,
    size = size,
    recipeCount = recipeCount,
    minAppVersionCode = minAppVersionCode,
)

sealed class PackInstallResult {
    data class Installed(
        val packId: String,
        val packVersion: Int,
        val packDir: File,
        val recipeCount: Int,
        val sourceCount: Int,
    ) : PackInstallResult()

    data class Failed(val reason: String, val message: String) : PackInstallResult()
}

/**
 * 数据包 zip 安装器（纯 JVM，可单测）：
 * 1) 校验 zip 大小与 sha256（与远端清单一致，不符直接失败）；
 * 2) 安全解压（[PackZip]，防 zip-slip）到 `packsRoot/.tmp-*` 临时目录；
 * 3) 校验 `menu-pack.json`（zip 根目录，兼容 `data/menu-pack.json`）、schemaVersion、packId / packVersion、
 *    minAppVersion，并把清单归一写入 `data/menu-pack.json`（[MenuPackRepository] 按此路径读取）；
 * 4) 校验 `data/recipes.json` 可解析且条数与 `recipeCount` 一致，`search-index.json` / `placeholder.json` 可解析；
 * 5) 原子移入 `packsRoot/<packId>-v<packVersion>/`（同名旧目录先删）。
 *
 * 任一步失败：删除临时目录、不留半成品；已存在的旧包目录保持不动（由调用方决定何时删旧包）。
 */
object PackInstaller {
    const val ROOT_MANIFEST = "menu-pack.json"

    const val REASON_IO = "io-error"
    const val REASON_SIZE = "size-mismatch"
    const val REASON_SHA = "sha256-mismatch"
    const val REASON_ZIP_SLIP = "zip-slip"
    const val REASON_ZIP_INVALID = "zip-invalid"
    const val REASON_MANIFEST_MISSING = "manifest-missing"
    const val REASON_MANIFEST_INVALID = "manifest-invalid"
    const val REASON_PACK_ID_MISMATCH = "pack-id-mismatch"
    const val REASON_VERSION_MISMATCH = "pack-version-mismatch"
    const val REASON_MIN_APP = "min-app-version"
    const val REASON_DATA_FILE = "data-file-invalid"
    const val REASON_RECIPES_INVALID = "recipes-invalid"
    const val REASON_RECIPE_COUNT = "recipe-count-mismatch"

    fun install(
        zipFile: File,
        packsRoot: File,
        expected: ExpectedPack,
        appVersionCode: Int = Int.MAX_VALUE,
    ): PackInstallResult {
        if (!zipFile.isFile) return fail(REASON_IO, "数据包文件不存在")
        if (expected.size > 0L && zipFile.length() != expected.size) {
            return fail(REASON_SIZE, "数据包大小不符（期望 ${expected.size} B，实际 ${zipFile.length()} B）")
        }
        if (expected.sha256.isBlank()) return fail(REASON_SHA, "清单缺少 sha256，拒绝安装")
        val actualSha = runCatching { PackDigest.sha256(zipFile) }.getOrNull()
            ?: return fail(REASON_IO, "无法读取数据包文件")
        if (!PackDigest.matches(expected.sha256, actualSha)) {
            return fail(REASON_SHA, "数据包校验失败（sha256 不符）")
        }
        if (expected.minAppVersionCode > appVersionCode) {
            return fail(REASON_MIN_APP, "需要更新 App（要求 versionCode ≥ ${expected.minAppVersionCode}，当前 $appVersionCode）")
        }
        if (!packsRoot.exists() && !packsRoot.mkdirs()) return fail(REASON_IO, "无法创建数据包目录")

        val tmpDir = File(packsRoot, ".tmp-${safeName(expected.packId)}-v${expected.packVersion}-${System.nanoTime()}")
        try {
            try {
                PackZip.unzip(zipFile, tmpDir)
            } catch (e: PackZipException) {
                return fail(REASON_ZIP_SLIP, "数据包内路径非法：${e.message ?: ""}")
            } catch (e: ZipException) {
                return fail(REASON_ZIP_INVALID, "数据包不是有效的 zip")
            } catch (e: IOException) {
                return fail(REASON_ZIP_INVALID, "数据包解压失败")
            }

            val rootManifest = File(tmpDir, ROOT_MANIFEST)
            val dataManifest = File(tmpDir, MenuPackFiles.DEFAULT_MANIFEST)
            val manifestFile = when {
                rootManifest.isFile -> rootManifest
                dataManifest.isFile -> dataManifest
                else -> return fail(REASON_MANIFEST_MISSING, "数据包缺少 menu-pack.json")
            }
            val manifestText = runCatching { manifestFile.readBytes().toString(Charsets.UTF_8) }.getOrNull()
                ?: return fail(REASON_IO, "无法读取 menu-pack.json")
            val manifest = runCatching {
                HowToCookJson.decodeFromString(MenuPackManifest.serializer(), manifestText)
            }.getOrNull() ?: return fail(REASON_MANIFEST_INVALID, "menu-pack.json 解析失败")

            if (manifest.schemaVersion != PackManifestRules.SUPPORTED_SCHEMA) {
                return fail(REASON_MANIFEST_INVALID, "清单 schemaVersion 不支持（${manifest.schemaVersion}）")
            }
            if (manifest.packId.isBlank()) return fail(REASON_MANIFEST_INVALID, "清单缺少 packId")
            if (manifest.packId != expected.packId) {
                return fail(REASON_PACK_ID_MISMATCH, "数据包 packId 不符（期望 ${expected.packId}，实际 ${manifest.packId}）")
            }
            if (manifest.effectiveVersion != expected.packVersion) {
                return fail(
                    REASON_VERSION_MISMATCH,
                    "数据包版本不符（期望 ${expected.packVersion}，实际 ${manifest.effectiveVersion}）",
                )
            }
            if (manifest.minAppVersion > appVersionCode) {
                return fail(REASON_MIN_APP, "需要更新 App（数据包要求 minAppVersion=${manifest.minAppVersion}）")
            }

            // 归一：把 zip 根目录的 menu-pack.json 同步到 data/menu-pack.json（MenuPackRepository 读这个路径）
            if (manifestFile == rootManifest || !dataManifest.isFile) {
                val written = runCatching {
                    dataManifest.parentFile?.mkdirs()
                    dataManifest.writeBytes(manifestText.toByteArray(Charsets.UTF_8))
                }.isSuccess
                if (!written) return fail(REASON_IO, "写入 data/menu-pack.json 失败")
            }

            val files = manifest.files
            val source = DirectoryAssetSource(tmpDir)
            for (required in listOf(files.recipes, files.searchIndex, files.placeholder)) {
                if (required.isBlank() || !source.exists(required)) {
                    return fail(REASON_DATA_FILE, "数据包缺少 ${required.ifBlank { "数据文件" }}")
                }
            }
            val recipesFile = readJsonOrNull(source, files.recipes, RecipesFile.serializer())
                ?: return fail(REASON_RECIPES_INVALID, "${files.recipes} 解析失败")
            readJsonOrNull(source, files.searchIndex, SearchIndexFile.serializer())
                ?: return fail(REASON_DATA_FILE, "${files.searchIndex} 解析失败")
            readJsonOrNull(source, files.placeholder, PlaceholderFile.serializer())
                ?: return fail(REASON_DATA_FILE, "${files.placeholder} 解析失败")

            val actualCount = recipesFile.recipes.size
            if (actualCount != manifest.recipeCount) {
                return fail(REASON_RECIPE_COUNT, "菜谱条数不符（清单 ${manifest.recipeCount} / 实际 $actualCount）")
            }
            if (expected.recipeCount > 0 && actualCount != expected.recipeCount) {
                return fail(REASON_RECIPE_COUNT, "菜谱条数不符（远端清单 ${expected.recipeCount} / 实际 $actualCount）")
            }

            val packDir = File(packsRoot, "${safeName(manifest.packId)}-v${manifest.effectiveVersion}")
            if (packDir.exists() && !packDir.deleteRecursively()) {
                return fail(REASON_IO, "无法替换同名旧数据包目录")
            }
            if (!tmpDir.renameTo(packDir)) {
                val copied = runCatching { tmpDir.copyRecursively(packDir, overwrite = true) }.isSuccess
                if (!copied) {
                    runCatching { packDir.deleteRecursively() }
                    return fail(REASON_IO, "数据包安装失败（无法移动目录）")
                }
                runCatching { tmpDir.deleteRecursively() }
            }
            return PackInstallResult.Installed(
                packId = manifest.packId,
                packVersion = manifest.effectiveVersion,
                packDir = packDir,
                recipeCount = actualCount,
                sourceCount = manifest.sources.size,
            )
        } catch (e: Throwable) {
            return fail(REASON_IO, "数据包安装失败：${e.message ?: e.javaClass.simpleName}")
        } finally {
            runCatching { if (tmpDir.exists()) tmpDir.deleteRecursively() }
        }
    }

    /** 仅用于测试 / 目录命名的安全化：非 `[A-Za-z0-9._-]` 一律替换成 `_`。 */
    fun safeName(raw: String): String = raw.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "pack" }

    private fun <T> readJsonOrNull(source: AssetSource, path: String, serializer: KSerializer<T>): T? =
        runCatching {
            val text = source.open(path).use { it.readBytes().toString(Charsets.UTF_8) }
            HowToCookJson.decodeFromString(serializer, text)
        }.getOrNull()

    private fun fail(reason: String, message: String): PackInstallResult.Failed =
        PackInstallResult.Failed(reason, message)
}

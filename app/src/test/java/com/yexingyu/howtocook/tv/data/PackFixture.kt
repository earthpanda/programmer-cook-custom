package com.yexingyu.howtocook.tv.data

import java.io.File

/**
 * 任务 M 单测夹具访问器：资源位于 `app/src/test/resources/pack-fixture/`
 * （2 道测试菜的数据包 zip + 远端清单 + 坏清单；只用于单测，不进 assets、不进正式数据包）。
 */
object PackFixture {
    const val DIR = "pack-fixture"
    const val ZIP_NAME = "pack-v3.zip"

    fun bytes(name: String): ByteArray =
        PackFixture::class.java.getResourceAsStream("/$DIR/$name")?.use { it.readBytes() }
            ?: error("缺少单测夹具资源：/$DIR/$name")

    fun text(name: String): String = bytes(name).toString(Charsets.UTF_8)

    /** 远端清单（pack-manifest.json，sha256 / size 与夹具 zip 一致）。 */
    fun manifest(): RemotePackManifest = PackManifestRules.parse(text("pack-manifest.json"))

    fun copyZipTo(destDir: File): File {
        destDir.mkdirs()
        val out = File(destDir, ZIP_NAME)
        out.writeBytes(bytes(ZIP_NAME))
        return out
    }

    fun tempDir(prefix: String): File {
        val dir = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-$prefix-${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }
}

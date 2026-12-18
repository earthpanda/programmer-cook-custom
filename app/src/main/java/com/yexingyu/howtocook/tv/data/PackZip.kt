package com.yexingyu.howtocook.tv.data

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

class PackZipException(message: String) : IOException(message)

/**
 * 安全解压数据包 zip（防 zip-slip）：
 * - 拒绝绝对路径、盘符（`:`）、`..` 路径段以及经 canonical 解析后落在目标目录之外的条目；
 * - 反斜杠按 `/` 归一后再判断（兼顾 Windows 风格路径）；
 * - 限制条目数（[MAX_ENTRIES]）与解压总字节数（[MAX_TOTAL_BYTES]），防 zip 炸弹。
 */
object PackZip {
    const val MAX_ENTRIES = 20_000
    const val MAX_TOTAL_BYTES = 512L * 1024L * 1024L

    /** 返回解压出的条目数（含目录）。任何越界 / 非法条目抛 [PackZipException]；损坏 zip 抛 `ZipException`。 */
    fun unzip(zipFile: File, destDir: File): Int {
        val destRoot = destDir.canonicalFile
        if (!destRoot.exists() && !destRoot.mkdirs()) throw IOException("无法创建解压目录：$destRoot")
        val destPrefix = destRoot.path + File.separator
        var count = 0
        var total = 0L
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            val buffer = ByteArray(64 * 1024)
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (++count > MAX_ENTRIES) throw PackZipException("zip 条目过多（> $MAX_ENTRIES）")
                val raw = entry.name
                if (raw.isBlank()) continue
                if (raw.startsWith("/") || raw.startsWith("\\") || raw.contains(':')) {
                    throw PackZipException("非法路径：$raw")
                }
                val name = raw.replace('\\', '/')
                if (name.split('/').any { it == ".." }) {
                    throw PackZipException("路径越界：$raw")
                }
                val target = File(destRoot, name).canonicalFile
                if (target == destRoot || !target.path.startsWith(destPrefix)) {
                    throw PackZipException("路径越界：$raw")
                }
                if (entry.isDirectory) {
                    if (!target.exists() && !target.mkdirs()) throw IOException("无法创建目录：$target")
                    continue
                }
                val parent = target.parentFile
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw IOException("无法创建目录：$parent")
                }
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { out ->
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > MAX_TOTAL_BYTES) throw PackZipException("zip 解压体积过大")
                            out.write(buffer, 0, n)
                        }
                    }
                }
            }
        }
        return count
    }
}

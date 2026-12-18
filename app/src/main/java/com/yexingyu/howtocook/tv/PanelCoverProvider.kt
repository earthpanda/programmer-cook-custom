package com.yexingyu.howtocook.tv

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.yexingyu.howtocook.tv.logic.PanelCoverUris
import java.io.FileNotFoundException

/**
 * GHCP 面板封面只读 Provider（0.2.8 起）：
 * - authority = `<packageName>.covers`（manifest 里 `${applicationId}.covers`，exported，供宿主按快照里的 content:// 读取）；
 * - URI 形如 `content://<pkg>.covers/cover/<card|full>/<URL 编码后的封面文件名>`，无 query / fragment；
 * - 只按文件名在当前数据包的 `covers/`（card = 480×270）或 `covers/full/`（full = 960×540）里精确匹配
 *   （必须出现在目录列表里，天然防路径穿越）；数据来自当前活动数据包（内置 assets 或外部包目录）；
 * - 只读（mode 必须为 "r"），不返回任何列表查询能力。
 */
class PanelCoverProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("read-only provider")
        val app = context as? HowToCookApplication ?: throw FileNotFoundException("no application")
        val path = resolvePath(app, uri) ?: throw FileNotFoundException(uri.toString())
        val source = app.menuPacks.sourceFor(app.activePack)
        val pipe = ParcelFileDescriptor.createPipe()
        val read = pipe[0]
        val write = pipe[1]
        Thread({
            try {
                source.open(path).use { input ->
                    ParcelFileDescriptor.AutoCloseOutputStream(write).use { out ->
                        input.copyTo(out, 16 * 1024)
                    }
                }
            } catch (_: Throwable) {
                runCatching { write.close() }
            }
        }, "howtocook-cover").start()
        return read
    }

    override fun getType(uri: Uri): String? {
        val app = context as? HowToCookApplication ?: return null
        return if (resolvePath(app, uri) != null) "image/webp" else null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")

    private fun resolvePath(app: HowToCookApplication, uri: Uri): String? {
        if (uri.authority != PanelCoverUris.authority(app.packageName)) return null
        if (uri.query != null || uri.fragment != null) return null
        val segments = uri.pathSegments
        if (segments.size != 3 || segments[0] != "cover") return null
        val dir = when (segments[1]) {
            "card" -> "covers"
            "full" -> "covers/full"
            else -> return null
        }
        val name = segments[2]
        if (!PanelCoverUris.isSafeFileName(name)) return null
        val source = app.menuPacks.sourceFor(app.activePack)
        val matched = source.list(dir).firstOrNull { it == name } ?: return null
        return "$dir/$matched"
    }

    companion object {
        /** 只允许纯文件名（`.webp` 结尾、无路径分隔符 / `..` / 控制字符）。 */
        fun isSafeCoverName(name: String): Boolean = PanelCoverUris.isSafeFileName(name)
    }
}

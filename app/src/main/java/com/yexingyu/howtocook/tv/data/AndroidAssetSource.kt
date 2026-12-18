package com.yexingyu.howtocook.tv.data

import android.content.res.AssetManager
import java.io.IOException
import java.io.InputStream

/**
 * Android 端从 APK assets 读取素材（相对数据包根解析；[prefix] 预留给 `assets/packs/<packId>/`）。
 */
class AndroidAssetSource(
    private val assets: AssetManager,
    private val prefix: String = "",
) : AssetSource {

    private fun resolve(path: String): String =
        if (prefix.isBlank()) path else "${prefix.trimEnd('/')}/$path"

    override fun exists(path: String): Boolean = try {
        assets.open(resolve(path)).use { true }
    } catch (_: IOException) {
        false
    }

    override fun open(path: String): InputStream = assets.open(resolve(path))

    override fun list(dir: String): List<String> = assets.list(resolve(dir))?.toList() ?: emptyList()

    override fun uri(path: String): String = "file:///android_asset/${resolve(path)}"
}

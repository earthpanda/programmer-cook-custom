package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 镜像兜底纯函数单测（0.2.7）：
 * - GitHub 地址 → 镜像地址 = 镜像前缀 + 原地址（gh-proxy.com / ghproxy.net / ghfast.top）；
 * - 非 GitHub 地址（测试 / 内网 / 自定义）不派生镜像，只试原地址；
 * - 候选顺序 = 原地址 → 可达镜像 → 不可达镜像（2026-12-18 本机实测顺序，见 [PackMirrors.DEFAULT] 注释）；
 * - 官方固定 tag 地址与 packUrl 派生正确。
 */
class PackMirrorsTest {

    private val official =
        "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"
    private val officialZip =
        "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/menu-pack.zip"

    @Test
    fun mirrorUrlPrefixesGitHubUrlsOnly() {
        assertEquals(
            "https://gh-proxy.com/$official",
            PackMirrors.mirrorUrl(official, "https://gh-proxy.com/"),
        )
        assertEquals(
            "https://ghproxy.net/$officialZip",
            PackMirrors.mirrorUrl(officialZip, "https://ghproxy.net"),
        )
        assertEquals(
            "https://ghfast.top/$official",
            PackMirrors.mirrorUrl("  $official  ", "https://ghfast.top/"),
        )
        // 非 GitHub 地址（内网 / 测试 / 自定义域名 / 空）不派生镜像
        assertNull(PackMirrors.mirrorUrl("http://10.192.30.117:8765/pack-manifest.json", "https://gh-proxy.com/"))
        assertNull(PackMirrors.mirrorUrl("https://example.invalid/pack-manifest.json", "https://gh-proxy.com/"))
        assertNull(PackMirrors.mirrorUrl("", "https://gh-proxy.com/"))
        // 已是镜像地址（不以 https://github.com/ 开头）不再套娃
        assertNull(PackMirrors.mirrorUrl("https://gh-proxy.com/$official", "https://gh-proxy.com/"))
        // 空前缀不派生
        assertNull(PackMirrors.mirrorUrl(official, "   "))
    }

    @Test
    fun candidatesPutOfficialFirstThenReachableMirrorsThenUnreachable() {
        // 实测顺序（2026-12-18 PC）：gh-proxy.com 200 ≈1.2s；ghproxy.net 200 ≈4.3s；ghfast.top DNS 失败（留末尾兜底）
        assertEquals(
            listOf("https://gh-proxy.com/", "https://ghproxy.net/", "https://ghfast.top/"),
            PackMirrors.DEFAULT.map { it.prefix },
        )
        assertEquals(
            listOf(
                official,
                "https://gh-proxy.com/$official",
                "https://ghproxy.net/$official",
                "https://ghfast.top/$official",
            ),
            PackMirrors.candidates(official),
        )
        assertEquals(
            listOf(
                officialZip,
                "https://gh-proxy.com/$officialZip",
                "https://ghproxy.net/$officialZip",
                "https://ghfast.top/$officialZip",
            ),
            PackMirrors.candidates(officialZip),
        )
    }

    @Test
    fun candidatesDoNotAddMirrorsForNonGitHubOrEmptyUrls() {
        val local = "http://10.192.30.117:8765/pack-manifest.json"
        assertEquals(listOf(local), PackMirrors.candidates(local))
        assertEquals(listOf("https://example.invalid/pack-manifest.json"), PackMirrors.candidates("https://example.invalid/pack-manifest.json"))
        assertTrue(PackMirrors.candidates("").isEmpty())
        assertTrue(PackMirrors.candidates("   ").isEmpty())
        // 自定义镜像列表：只按给定顺序派生，且去重
        val custom = listOf(PackMirror("a", "https://a.example/"), PackMirror("dup", "https://a.example/"))
        assertEquals(listOf(official, "https://a.example/$official"), PackMirrors.candidates(official, custom))
    }

    @Test
    fun isMirrorUrlRecognisesDefaultMirrors() {
        assertTrue(PackMirrors.isMirrorUrl("https://gh-proxy.com/$official"))
        assertTrue(PackMirrors.isMirrorUrl("https://ghproxy.net/$official"))
        assertTrue(PackMirrors.isMirrorUrl("https://ghfast.top/$officialZip"))
        assertFalse(PackMirrors.isMirrorUrl(official))
        assertFalse(PackMirrors.isMirrorUrl("http://10.192.30.117:8765/pack-manifest.json"))
    }
}

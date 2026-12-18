package com.yexingyu.howtocook.tv.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * GHCP 1 协议校验单测（0.2.8）：
 * - 只做协议校验：what=1 / protocolMajor=1 / component=本包 MainActivity / replyTo 存在；任一不符拒绝；
 * - **不做 UID 校验**：源码 grep 断言无 `sendingUid` / `getPackagesForUid` / 宿主包名身份检查；
 * - Manifest 声明：启动 Activity 上的元数据（整数 1）、BIND_CONTENT Service、howtocooktv scheme、封面 Provider。
 */
class PanelProtocolTest {

    private val pkg = "com.yexingyu.howtocook.tv"
    private val cls = "com.yexingyu.howtocook.tv.MainActivity"
    private val short = "com.yexingyu.howtocook.tv/.MainActivity"

    @Test
    fun acceptsValidRequest() {
        assertTrue(PanelProtocol.validateRequest(1, 1, short, pkg, cls, true))
        assertTrue(PanelProtocol.validateRequest(1, 1, "$pkg/$cls", pkg, cls, true))
        assertEquals(short, PanelProtocol.flattenShort(pkg, cls))
    }

    @Test
    fun rejectsWrongWhatProtocolComponentOrMissingReplyTo() {
        // what != 1（如 SNAPSHOT=2 / 无效 0）
        assertFalse(PanelProtocol.validateRequest(2, 1, short, pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(0, 1, short, pkg, cls, true))
        // protocolMajor != 1
        assertFalse(PanelProtocol.validateRequest(1, 0, short, pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 2, short, pkg, cls, true))
        // replyTo 缺失
        assertFalse(PanelProtocol.validateRequest(1, 1, short, pkg, cls, false))
        // component 不匹配 / 缺失 / 格式坏
        assertFalse(PanelProtocol.validateRequest(1, 1, null, pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "", pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "com.other.app/.MainActivity", pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "$pkg/.OtherActivity", pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "$pkg/OtherActivity", pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "$pkg/", pkg, cls, true))
        assertFalse(PanelProtocol.validateRequest(1, 1, "no-slash", pkg, cls, true))
        // 解析辅助
        assertEquals(pkg to cls, PanelProtocol.parseComponent(short))
        assertEquals(pkg to cls, PanelProtocol.parseComponent("$pkg/$cls"))
        assertEquals(null, PanelProtocol.parseComponent(null))
        assertEquals(null, PanelProtocol.parseComponent("/X"))
    }

    @Test
    fun protocolConstantsMatchGhcp1Spec() {
        assertEquals(1, PanelProtocol.PROTOCOL_MAJOR)
        assertEquals(1, PanelProtocol.REQUEST_WHAT)
        assertEquals(2, PanelProtocol.SNAPSHOT_WHAT)
        assertEquals("com.gentv.tv.home.BIND_CONTENT", PanelProtocol.ACTION_BIND_CONTENT)
        assertEquals("com.gentv.tv.home.ACTION_ID", PanelProtocol.EXTRA_ACTION_ID)
        assertEquals("com.gentv.tv.home.PROTOCOL_MAJOR", PanelProtocol.META_PROTOCOL_MAJOR)
        assertEquals("com.gentv.tv.home.CONTENT_SERVICE", PanelProtocol.META_CONTENT_SERVICE)
        assertEquals("protocolMajor", PanelProtocol.BUNDLE_PROTOCOL_MAJOR)
        assertEquals("component", PanelProtocol.BUNDLE_COMPONENT)
        assertEquals("mediaGrid", PanelProtocol.BUNDLE_MEDIA_GRID)
        assertEquals("snapshot", PanelProtocol.BUNDLE_SNAPSHOT)
        assertEquals("media_grid", PanelProtocol.TEMPLATE_MEDIA_GRID)
        assertEquals("media_row", PanelProtocol.TEMPLATE_MEDIA_ROW)
    }

    @Test
    fun sourceAndManifestDoNotCheckCallerUidOrHostPackage() {
        val appMain = appMainDir()
        val kotlinRoot = File(appMain, "java")
        val files = kotlinRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("应能读到工程源码（cwd=${System.getProperty("user.dir")}）", files.size > 20)
        val forbiddenInSource = listOf(
            "sendingUid",
            "getPackagesForUid",
            "com.gentv.tv\"",
            "com.gentv.tv'",
        )
        for (file in files) {
            val text = file.readText(Charsets.UTF_8)
            for (token in forbiddenInSource) {
                assertFalse(
                    "${file.name} 不应包含「$token」（硬规则：只做协议校验，不做 UID / 宿主包名身份检查）",
                    text.contains(token),
                )
            }
        }
        // 协议 action / extra / meta-data 名只作为常量出现（带 .home. 后缀），不得出现裸「宿主包名」身份判断
        for (file in files) {
            val text = file.readText(Charsets.UTF_8)
            assertFalse(
                "${file.name} 不应按宿主包名 com.gentv.tv 做身份判断（只做协议校验）",
                text.contains("\"com.gentv.tv\""),
            )
            assertFalse(
                "${file.name} 不应比较 getPackageName() 与宿主包名",
                Regex("getPackageName\\(\\)\\s*==\\s*\"com\\.gentv").containsMatchIn(text),
            )
        }
        // GHCP 常量集中在 PanelProtocol.kt（其它文件不允许再定义协议 action / extra 名字面量）
        val ghcpFiles = files.filter { it.readText(Charsets.UTF_8).contains("com.gentv.tv.") }.map { it.name }
        assertTrue("PanelProtocol.kt 应定义协议常量", ghcpFiles.contains("PanelProtocol.kt"))
        // 内容 Service 与 Provider 源码不得出现 UID / 宿主包名检查 token（上面已全量校验）

        // Manifest 声明核对
        val manifest = File(appMain, "AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue(manifest.contains("com.gentv.tv.home.BIND_CONTENT"))
        assertTrue(manifest.contains("com.gentv.tv.home.PROTOCOL_MAJOR"))
        assertTrue(manifest.contains("com.gentv.tv.home.CONTENT_SERVICE"))
        assertTrue(manifest.contains("com.yexingyu.howtocook.tv.HowToCookHomeContentService"))
        assertTrue(manifest.contains("android:scheme=\"howtocooktv\""))
        assertTrue(manifest.contains("android:authorities=\"\${applicationId}.covers\""))
        assertTrue(manifest.contains("android:name=\".HowToCookHomeContentService\""))
        assertTrue(manifest.contains("android:name=\".PanelCoverProvider\""))
        assertFalse(manifest.contains("sendingUid"))
        assertFalse(manifest.contains("getPackagesForUid"))
        // 协议元数据挂在 MainActivity 上（启动 Activity），且值 1 为字面量
        val mainStart = manifest.indexOf("android:name=\".MainActivity\"")
        val mainEnd = manifest.indexOf("</activity>", mainStart)
        val mainBlock = manifest.substring(mainStart, mainEnd)
        assertTrue(mainBlock.contains("com.gentv.tv.home.PROTOCOL_MAJOR"))
        assertTrue(mainBlock.contains("android:value=\"1\""))
        assertTrue(mainBlock.contains("com.gentv.tv.home.CONTENT_SERVICE"))
        assertTrue(mainBlock.contains("android.intent.action.VIEW"))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}

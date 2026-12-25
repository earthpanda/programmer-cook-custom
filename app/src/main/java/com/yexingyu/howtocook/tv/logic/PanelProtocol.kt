package com.yexingyu.howtocook.tv.logic

/**
 * GenTV GHCP 1 协议常量与请求校验（纯 Kotlin，可单测；0.2.8 起）：
 * - 只做协议校验：`what == 1`（REQUEST）、`protocolMajor == 1`、`component` = 本包启动 Activity（MainActivity）、
 *   以及必须有 `replyTo` 回调；
 * - **不做任何调用方 UID / 宿主包名身份校验**（按任务硬规则：只认协议字段，不读调用方 UID、不查调用方包列表）。
 */
object PanelProtocol {
    /** 宿主绑定内容 Service 的 action。 */
    const val ACTION_BIND_CONTENT = "com.gentv.tv.home.BIND_CONTENT"

    /** 宿主点击卡片后放在 Intent 里的字符串 extra（值是 `howtocooktv://...` 的 actionId）。 */
    const val EXTRA_ACTION_ID = "com.gentv.tv.home.ACTION_ID"

    /** 启动 Activity 上的协议元数据名。 */
    const val META_PROTOCOL_MAJOR = "com.gentv.tv.home.PROTOCOL_MAJOR"
    const val META_CONTENT_SERVICE = "com.gentv.tv.home.CONTENT_SERVICE"

    /** Messenger 消息类型：1 = REQUEST，2 = SNAPSHOT。 */
    const val REQUEST_WHAT = 1
    const val SNAPSHOT_WHAT = 2

    const val PROTOCOL_MAJOR = 1

    // REQUEST Bundle 键
    const val BUNDLE_PROTOCOL_MAJOR = "protocolMajor"
    const val BUNDLE_COMPONENT = "component"
    const val BUNDLE_MEDIA_GRID = "mediaGrid"

    /** 声明式布局能力字段（3.7.37+ 宿主实发，值为宿主支持的最高布局级别 = 1；缺省 = 不支持）。 */
    const val BUNDLE_LAYOUT = "layout"

    /** 根节点可用画布宽 / 高（dp；内容区再各减 20 dp 留给焦点环），用于 layout 自适应缩放与画布自检，不用于版本判断。 */
    const val BUNDLE_LAYOUT_WIDTH_DP = "layoutWidthDp"
    const val BUNDLE_LAYOUT_HEIGHT_DP = "layoutHeightDp"

    // SNAPSHOT Bundle 键
    const val BUNDLE_SNAPSHOT = "snapshot"

    const val TEMPLATE_MEDIA_GRID = "media_grid"
    const val TEMPLATE_MEDIA_ROW = "media_row"
    const val TEMPLATE_LAYOUT = "layout"

    /** 本 App 能生成 `layout` 快照的布局级别（快照里写死 `layout.level = 1`）。 */
    const val LAYOUT_LEVEL = 1

    /** 宿主声明的 `layout` 能力级别（缺省 / null 视为 0 = 不支持）。 */
    fun layoutLevel(raw: Int?): Int = raw ?: 0

    fun supportsLayout(raw: Int?): Boolean = layoutLevel(raw) >= LAYOUT_LEVEL

    /**
     * 按能力字段协商模板（**绝不按版本号**）：
     * `layout >= 1` → `layout`；否则 `mediaGrid == true` → `media_grid`；否则 `media_row`。
     * 每次 REQUEST 都重新调用，不缓存上一次结果。
     */
    fun selectTemplate(layout: Int?, mediaGridSupported: Boolean): String = when {
        supportsLayout(layout) -> TEMPLATE_LAYOUT
        mediaGridSupported -> TEMPLATE_MEDIA_GRID
        else -> TEMPLATE_MEDIA_ROW
    }

    /** `layout` 快照构建失败（异常 / 超限 / 自检不通过）时的回退模板：有 `mediaGrid` 回 `media_grid`，否则 `media_row`。 */
    fun fallbackTemplate(mediaGridSupported: Boolean): String =
        if (mediaGridSupported) TEMPLATE_MEDIA_GRID else TEMPLATE_MEDIA_ROW

    /**
     * 协议校验：只校验 what / protocolMajor / component（= 本包启动 Activity）/ replyTo，不校验 UID。
     * 任何一项不符即拒绝（不回快照）。
     */
    fun validateRequest(
        what: Int,
        protocolMajor: Int,
        component: String?,
        launcherPackage: String,
        launcherClass: String,
        hasReplyTo: Boolean,
    ): Boolean =
        what == REQUEST_WHAT &&
            hasReplyTo &&
            protocolMajor == PROTOCOL_MAJOR &&
            componentMatches(component, launcherPackage, launcherClass)

    /** `component` 是否为 `包/类`（flattened short：`pkg/.MainActivity` 或全限定 `pkg/pkg.MainActivity`）。 */
    fun componentMatches(component: String?, launcherPackage: String, launcherClass: String): Boolean {
        val parsed = parseComponent(component) ?: return false
        return parsed.first == launcherPackage && parsed.second == launcherClass
    }

    /** 解析 flattened component：返回 (包名, 全限定类名)；格式非法返回 null。 */
    fun parseComponent(raw: String?): Pair<String, String>? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val slash = text.indexOf('/')
        if (slash <= 0 || slash >= text.length - 1) return null
        val pkg = text.substring(0, slash).trim()
        val classPart = text.substring(slash + 1).trim()
        if (pkg.isEmpty() || classPart.isEmpty()) return null
        val cls = if (classPart.startsWith(".")) pkg + classPart else classPart
        return pkg to cls
    }

    /** `pkg` + 全限定类名 → flattened short 字符串（`pkg/.MainActivity`）。 */
    fun flattenShort(pkg: String, cls: String): String {
        val suffix = cls.removePrefix(pkg)
        return if (cls.startsWith("$pkg.") && suffix.isNotEmpty()) "$pkg/$suffix" else "$pkg/$cls"
    }
}

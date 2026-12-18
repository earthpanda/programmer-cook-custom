package com.yexingyu.howtocook.tv

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.AppUpdateCheckOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateInstallOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateManifest
import com.yexingyu.howtocook.tv.data.AppUpdateVerifyOutcome
import com.yexingyu.howtocook.tv.data.MenuPack
import com.yexingyu.howtocook.tv.data.PackCheckOutcome
import com.yexingyu.howtocook.tv.data.PackInstallOutcome
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RemotePackManifest
import com.yexingyu.howtocook.tv.logic.LicenseSummary
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 设置页（0.2.9 W4 重写）：分组「应用信息 / 数据包 / 更新 / 存储 / 关于与许可」，
 * 面向普通用户（不出现开发术语与内部标识）；
 * 检查更新带 loading 转圈 + 进行中禁用 + 上次检查时间 + 失败原因（如「尚未发布菜单数据包（HTTP 404）」
 * 「网络请求失败（请求超时）」）+ 失败后按钮变「重试」；保留当前数据包、回滚到内置数据包、清空收藏 / 最近观看。
 */
class SettingsActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var backBtn: TextView
    private lateinit var checkUpdateBtn: TextView
    private lateinit var updateSpinner: ProgressBar
    private lateinit var updateStatusValue: TextView
    private lateinit var storageValue: TextView
    private lateinit var clearRecentBtn: TextView
    private lateinit var clearFavoritesBtn: TextView
    private var rollbackBtn: TextView? = null

    // 应用自更新（WP1.8–10）：当前版本 / 状态 / 检查按钮 / 取消按钮 / spinner
    private lateinit var appVersionValue: TextView
    private lateinit var appUpdateStatusValue: TextView
    private lateinit var appCheckBtn: TextView
    private lateinit var appCancelBtn: TextView
    private lateinit var appUpdateSpinner: ProgressBar
    private var appBusyStatus: String? = null
    private var appBusyButtonLabel: String? = null
    private var appUpdateStatusSummary: String? = null
    private var appUpdateFailed = false
    private var appDownloading = false
    private var appPendingManifest: AppUpdateManifest? = null

    private var loaded = false
    /** 进行中的状态行文案（检查中 / 下载中 / 回滚中；null = 空闲）。 */
    private var busyStatus: String? = null
    /** 进行中的按钮文案（正在检查… / 正在更新… / 正在回滚…）。 */
    private var busyButtonLabel: String? = null
    /** 本次会话最近一次检查 / 更新的结果摘要（展示在「上次检查」之后）。 */
    private var updateStatusSummary: String? = null
    /** 最近一次检查是否失败（失败后主按钮变「重试」）。 */
    private var updateFailed = false

    private val packBusy: Boolean get() = busyStatus != null

    /** 应用自更新是否在进行中（检查 / 下载 / 校验）；菜单数据包更新用独立的 [packBusy]。 */
    private val appBusy: Boolean get() = appDownloading || appBusyStatus != null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        loadData()
    }

    override fun onResume() {
        super.onResume()
        if (loaded) updateTexts()
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = {
                    loaded = true
                    buildContent()
                    updateTexts()
                },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    // ---------------------------------------------------------------- 布局

    private fun buildContent() {
        root.removeAllViews()
        val app = application as HowToCookApplication
        val pack = app.activePack
        val hasExternal = !pack.isBuiltin || app.menuPacks.externalPacks().isNotEmpty()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            // 滚动容器本身不接收焦点：焦点只在 返回 / 检查更新 / 回滚 / 清空 之间移动
            isFocusable = false
            isFocusableInTouchMode = false
        }
        scroll.addView(
            column,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        root.addView(
            scroll,
            frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP),
        )

        // 顶部：返回 + 页面标题（滚动容器内，随内容顶部对齐）
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        backBtn = Widgets.ghostPill(this, "‹ 返回", 9.5f).apply { id = View.generateViewId() }
        backBtn.setOnClickListener { finish() }
        head.addView(backBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))
        head.addView(
            textView("设置", 22f, color(R.color.on_surface), bold = true),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 12f),
        )
        column.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30f)))

        // 分组 1：应用信息
        val appPanel = panel("应用信息")
        appPanel.addView(infoRow("版本", "HowToCook TV v${BuildConfig.VERSION_NAME}"))
        appPanel.addView(infoRow("菜谱", "${repo.recipeCount} 道 · ${repo.categories().size} 个分类"))
        appPanel.addView(infoRow("离线使用", "全部菜谱与封面已随应用保存，无需联网"))
        column.addView(appPanel, linearParams(top = 8f))

        // 分组 2：数据包
        val packPanel = panel("数据包")
        packPanel.addView(infoRow("当前数据包", packTitle(pack)))
        packPanel.addView(infoRow("数据包内容", packContentLine(pack)))
        if (hasExternal) {
            val rollback = Widgets.ghostPill(this, "回滚到内置数据包", 10.5f).apply {
                id = View.generateViewId()
                setOnClickListener { confirmRollback() }
            }
            rollbackBtn = rollback
            packPanel.addView(rollback, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f), top = 6f))
        }
        column.addView(packPanel, linearParams(top = 6f))

        // 分组 3：更新
        val updatePanel = panel("更新")
        val (statusRow, statusValue) = valueRow("菜单数据包")
        updateStatusValue = statusValue
        updatePanel.addView(statusRow)
        val updateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, 6f, 0f, 0f)
        }
        updateSpinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(color(R.color.on_surface))
            visibility = View.GONE
        }
        updateRow.addView(
            updateSpinner,
            LinearLayout.LayoutParams(dp(16f), dp(16f)).apply { marginEnd = dp(6f) },
        )
        checkUpdateBtn = Widgets.primaryPill(this, "检查菜单更新", 11f).apply {
            id = View.generateViewId()
            setOnClickListener { checkMenuUpdate() }
        }
        updateRow.addView(checkUpdateBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))
        updatePanel.addView(updateRow)

        // ---- 应用自更新（WP1.8–10）：当前版本 / 应用更新状态 / [检查应用更新] + 下载中 [取消下载]
        val (appVersionRow, appVersionView) = valueRow("应用版本")
        appVersionValue = appVersionView
        updatePanel.addView(appVersionRow)
        val (appStatusRow, appStatusView) = valueRow("应用更新")
        appUpdateStatusValue = appStatusView
        updatePanel.addView(appStatusRow)
        val appRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, 6f, 0f, 0f)
        }
        appUpdateSpinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(color(R.color.on_surface))
            visibility = View.GONE
        }
        appRow.addView(
            appUpdateSpinner,
            LinearLayout.LayoutParams(dp(16f), dp(16f)).apply { marginEnd = dp(6f) },
        )
        appCheckBtn = Widgets.primaryPill(this, "检查应用更新", 11f).apply {
            id = View.generateViewId()
            setOnClickListener { checkAppUpdate() }
        }
        appRow.addView(appCheckBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))
        appCancelBtn = Widgets.ghostPill(this, "取消下载", 10.5f).apply {
            id = View.generateViewId()
            visibility = View.GONE
            isFocusable = false
            setOnClickListener { cancelAppDownload() }
        }
        appRow.addView(appCancelBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f), left = 8f))
        updatePanel.addView(appRow)
        column.addView(updatePanel, linearParams(top = 6f))

        // 分组 4：存储
        val storagePanel = panel("存储")
        val (storageRow, storageValueView) = valueRow("本地数据")
        storageValue = storageValueView
        storagePanel.addView(storageRow)
        val storageActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, 6f, 0f, 0f)
        }
        clearRecentBtn = Widgets.ghostPill(this, "清空最近观看", 10.5f).apply {
            id = View.generateViewId()
            setOnClickListener { confirmClearRecent() }
        }
        clearFavoritesBtn = Widgets.ghostPill(this, "清空收藏", 10.5f).apply {
            id = View.generateViewId()
            setOnClickListener { confirmClearFavorites() }
        }
        storageActions.addView(clearRecentBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))
        storageActions.addView(clearFavoritesBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f), left = 8f))
        storagePanel.addView(storageActions)
        column.addView(storagePanel, linearParams(top = 6f))

        // 分组 5：关于与许可（WP4.4）：菜谱许可 + 封面许可统计（主封面 374 张）+ 网页图说明 + 逐图署名 + 估算声明 + 免责
        val aboutPanel = panel("关于与许可")
        LicenseSummary.aboutRows(repo.allRecipes()).forEach { (label, value) ->
            aboutPanel.addView(infoRow(label, value))
        }
        aboutPanel.addView(infoRow("更新说明", "菜单数据包每 24 小时自动检查一次；检查失败不影响离线使用"))
        column.addView(aboutPanel, linearParams(top = 6f))
        column.addView(View(this), linearParams(height = dp(10f)))

        // 底部提示条（不展示任何内部设计标签）
        addHintBar(
            root,
            listOf(
                "方向键" to "选择",
                "OK" to "确定",
                "BACK" to "返回",
            ),
            rightText = "设置 · 离线",
        )
        wireFocus()
        checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }
    }

    private fun panel(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = Shapes.roundRect(
            color(R.color.surface),
            UiScale.dpf(10f),
            color(R.color.outline),
            dp(1f).coerceAtLeast(1),
        )
        setDesignPadding(14f, 9f, 14f, 9f)
        clipChildren = false
        addView(
            textView(title, 11.5f, color(R.color.on_surface_variant), bold = true),
            linearParams(bottom = 3f),
        )
    }

    /** 一行「标签 + 值」；返回 (行, 值 TextView)，便于动态刷新。 */
    private fun valueRow(label: String): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setDesignPadding(0f, 2.5f, 0f, 2.5f)
            clipChildren = false
        }
        row.addView(
            textView(label, 10f, color(R.color.on_surface_variant)),
            LinearLayout.LayoutParams(dp(64f), ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        val value = textView("", 11f, color(R.color.on_surface)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(1f, 1.2f)
        }
        row.addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return row to value
    }

    private fun infoRow(label: String, value: String): LinearLayout {
        val (row, valueView) = valueRow(label)
        valueView.text = value
        return row
    }

    /**
     * D-pad 焦点顺序（W4 基础上插入应用自更新，不改变 W4 顺序）：
     * 初始焦点 = 检查菜单更新；↑ → 返回；↓ → 检查应用更新 →（下载中：取消下载 ↔）→ 回滚（如有）→ 清空最近 → 清空收藏；清空两键左右互通。
     */
    private fun wireFocus() {
        backBtn.nextFocusDownId = checkUpdateBtn.id
        checkUpdateBtn.nextFocusUpId = backBtn.id
        checkUpdateBtn.nextFocusDownId = appCheckBtn.id
        appCheckBtn.nextFocusUpId = checkUpdateBtn.id
        appCancelBtn.nextFocusLeftId = appCheckBtn.id
        appCancelBtn.nextFocusUpId = appCheckBtn.id
        val rollback = rollbackBtn
        if (rollback != null) {
            appCheckBtn.nextFocusDownId = rollback.id
            appCancelBtn.nextFocusDownId = rollback.id
            rollback.nextFocusUpId = appCheckBtn.id
            rollback.nextFocusDownId = clearRecentBtn.id
            clearRecentBtn.nextFocusUpId = rollback.id
            clearFavoritesBtn.nextFocusUpId = rollback.id
        } else {
            appCheckBtn.nextFocusDownId = clearRecentBtn.id
            appCancelBtn.nextFocusDownId = clearRecentBtn.id
            clearRecentBtn.nextFocusUpId = appCheckBtn.id
            clearFavoritesBtn.nextFocusUpId = appCheckBtn.id
        }
        clearRecentBtn.nextFocusRightId = clearFavoritesBtn.id
        clearFavoritesBtn.nextFocusLeftId = clearRecentBtn.id
    }

    private fun packTitle(pack: MenuPack): String =
        if (pack.isBuiltin) "内置数据包 · 第 ${pack.packVersion} 版" else "已下载数据包 v${pack.packVersion}"

    private fun packContentLine(pack: MenuPack): String = buildString {
        append(repo.recipeCount).append(" 道菜谱")
        append(" · ").append(coverCount(Recipe.COVER_STATUS_HAS_COVER)).append(" 张封面")
        val placeholders = coverCount(Recipe.COVER_STATUS_PLACEHOLDER)
        if (placeholders > 0) append(" · 占位封面 ").append(placeholders).append(" 道")
        append(" · ").append(pack.manifest.sources.size).append(" 个来源")
    }

    private fun coverCount(status: String): Int =
        repo.allRecipes().count { it.coverStatus == status }

    // ---------------------------------------------------------------- 状态刷新

    private fun updateTexts() {
        if (::storageValue.isInitialized) {
            storageValue.text = "收藏 ${store.favoriteCount()} 道 · 最近观看 ${store.recentCount()} 条"
        }
        renderUpdateUi()
        renderAppUpdateUi()
    }

    // ---------------------------------------------------------------- 应用自更新（WP1.8–10）

    /** 刷新应用自更新区：当前版本 / 状态行 / 按钮文案与禁用态 / spinner / 取消按钮显隐与焦点右链。 */
    private fun renderAppUpdateUi() {
        if (!::appUpdateStatusValue.isInitialized) return
        val app = application as HowToCookApplication
        appVersionValue.text = app.appUpdateClient.currentVersionLabel()
        appUpdateStatusValue.text = when {
            appBusyStatus != null -> appBusyStatus
            appUpdateStatusSummary != null -> appUpdateStatusSummary
            else -> "尚未检查"
        }
        appCheckBtn.text = when {
            appDownloading -> "正在下载…"
            appBusyButtonLabel != null -> appBusyButtonLabel
            appUpdateFailed -> "重试"
            else -> "检查应用更新"
        }
        appCheckBtn.isEnabled = !appBusy
        appCheckBtn.alpha = if (appBusy) 0.45f else 1f
        appUpdateSpinner.visibility = if (appBusy) View.VISIBLE else View.GONE
        appCancelBtn.visibility = if (appDownloading) View.VISIBLE else View.GONE
        appCancelBtn.isEnabled = appDownloading
        appCancelBtn.isFocusable = appDownloading
        appCheckBtn.nextFocusRightId = if (appDownloading) appCancelBtn.id else View.NO_ID
    }

    private fun checkAppUpdate() {
        if (appBusy || packBusy) return
        appUpdateFailed = false
        appPendingManifest = null
        appBusyStatus = "正在检查应用更新…"
        appBusyButtonLabel = "正在检查…"
        renderAppUpdateUi()
        val app = application as HowToCookApplication
        val currentName = BuildConfig.VERSION_NAME
        lifecycleScope.launch {
            val outcome = try {
                app.appUpdateClient.check()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                AppUpdateCheckOutcome.Failed("网络请求失败（${t.javaClass.simpleName}）")
            } finally {
                appBusyStatus = null
                appBusyButtonLabel = null
                if (!isFinishing && !isDestroyed) renderAppUpdateUi()
            }
            if (isFinishing || isDestroyed) return@launch
            val summary = outcome.summaryText(currentName)
            appUpdateStatusSummary = summary
            appUpdateFailed = outcome is AppUpdateCheckOutcome.Failed
            if (outcome is AppUpdateCheckOutcome.Available) appPendingManifest = outcome.manifest
            renderAppUpdateUi()
            toast(summary)
            if (outcome is AppUpdateCheckOutcome.Available) promptAppUpdate(outcome.manifest)
        }
    }

    private fun promptAppUpdate(manifest: AppUpdateManifest) {
        val app = application as HowToCookApplication
        val currentName = BuildConfig.VERSION_NAME
        TvConfirmDialog(
            context = this,
            title = "发现新版本 v${manifest.versionName}（当前 $currentName）",
            message = "当前版本 ${app.appUpdateClient.currentVersionLabel()} · 新版本 ${manifest.versionLabel()}" +
                " · ${formatUpdateSize(manifest.size)}。\n" +
                "将按「镜像优先 + 同一镜像 4 段并行」下载；安装前校验大小 / SHA-256 / 应用标识 / 版本 / 签名，失败或过慢会自动换线路。",
            confirmText = "更新",
            cancelText = "稍后",
            onConfirm = { startAppDownload(manifest) },
            onCancel = {
                appUpdateStatusSummary = "已推迟 v${manifest.versionName} 的更新提示"
                appPendingManifest = null
                renderAppUpdateUi()
            },
        ).show()
    }

    private fun startAppDownload(manifest: AppUpdateManifest) {
        if (appBusy) return
        appUpdateFailed = false
        appPendingManifest = manifest
        appDownloading = true
        appBusyStatus = "正在下载 v${manifest.versionName}… 0%"
        appBusyButtonLabel = "正在下载…"
        renderAppUpdateUi()
        appCancelBtn.post { if (appCancelBtn.visibility == View.VISIBLE) appCancelBtn.requestFocus() }
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val downloadOutcome = try {
                app.appUpdateClient.download(manifest) { done, total, speedKb ->
                    val percent = com.yexingyu.howtocook.tv.data.AppUpdatePolicy.percent(done, total)
                    runOnUiThread {
                        if (isFinishing || isDestroyed || !appDownloading) return@runOnUiThread
                        appBusyStatus = "正在下载 ${percent}% · ${speedKb} KB/s"
                        renderAppUpdateUi()
                    }
                }
            } catch (c: CancellationException) {
                appDownloading = false
                appBusyStatus = null
                appBusyButtonLabel = null
                if (!isFinishing && !isDestroyed) {
                    appUpdateStatusSummary = "已取消下载"
                    renderAppUpdateUi()
                }
                throw c
            } finally {
                appDownloading = false
            }
            if (isFinishing || isDestroyed) return@launch
            when (downloadOutcome) {
                is AppUpdateDownloadOutcome.Failed -> {
                    appBusyStatus = null
                    appBusyButtonLabel = null
                    appUpdateStatusSummary = downloadOutcome.reason
                    appUpdateFailed = true
                    renderAppUpdateUi()
                    toast(downloadOutcome.reason)
                    appCheckBtn.requestFocus()
                }
                is AppUpdateDownloadOutcome.Success -> {
                    appBusyStatus = "正在校验安装包…"
                    appBusyButtonLabel = "正在校验…"
                    renderAppUpdateUi()
                    val verifyOutcome = try {
                        app.appUpdateClient.verify(downloadOutcome.file, manifest)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        AppUpdateVerifyOutcome.Failed("安装包校验失败（${t.javaClass.simpleName}）")
                    }
                    appBusyStatus = null
                    appBusyButtonLabel = null
                    when (verifyOutcome) {
                        is AppUpdateVerifyOutcome.Failed -> {
                            appUpdateStatusSummary = verifyOutcome.reason
                            appUpdateFailed = true
                            renderAppUpdateUi()
                            toast(verifyOutcome.reason)
                        }
                        is AppUpdateVerifyOutcome.Ok -> {
                            when (val install = app.appUpdateClient.install(downloadOutcome.file)) {
                                AppUpdateInstallOutcome.NeedPermission -> {
                                    appUpdateStatusSummary = "需要允许「安装未知应用」后重试"
                                    appUpdateFailed = true
                                    renderAppUpdateUi()
                                    toast("请在系统设置中允许本应用安装应用，返回后再点「重试」")
                                    app.appUpdateClient.openUnknownSourcesSettings()
                                }
                                AppUpdateInstallOutcome.Launched -> {
                                    appUpdateStatusSummary =
                                        "已校验并调起系统安装器（${downloadOutcome.mirror} 线路）· 安装完成后重新打开应用"
                                    appUpdateFailed = false
                                    renderAppUpdateUi()
                                    toast("已调起系统安装器，请完成安装")
                                }
                                is AppUpdateInstallOutcome.Failed -> {
                                    appUpdateStatusSummary = install.reason
                                    appUpdateFailed = true
                                    renderAppUpdateUi()
                                    toast(install.reason)
                                }
                            }
                        }
                    }
                    appCheckBtn.requestFocus()
                }
            }
        }
    }

    private fun cancelAppDownload() {
        if (!appDownloading) return
        val app = application as HowToCookApplication
        app.appUpdateClient.cancelDownload()
        appDownloading = false
        appBusyStatus = null
        appBusyButtonLabel = null
        appUpdateStatusSummary = "已取消下载"
        renderAppUpdateUi()
        appCheckBtn.post { if (!appCheckBtn.isFocused) appCheckBtn.requestFocus() }
    }

    override fun onDestroy() {
        // 页面销毁时取消进行中的安装包下载（断开连接，避免后台空跑）
        if (appDownloading) runCatching { (application as HowToCookApplication).appUpdateClient.cancelDownload() }
        super.onDestroy()
    }

    /** 刷新「更新」分组：上次检查时间 + 最近结果 / 失败原因；按钮 loading / 重试 / 禁用态；spinner 显隐。 */
    private fun renderUpdateUi() {
        if (!::updateStatusValue.isInitialized) return
        val app = application as HowToCookApplication
        val activeVersion = app.activePack.packVersion
        val last = app.packStore.lastCheckAt
        val lastText = if (last > 0L) {
            "上次检查 ${CHECK_TIME_FORMAT.format(Date(last))}"
        } else {
            "上次检查：尚未检查"
        }
        val pending = app.updateCoordinator.pendingUpdate
        val summary = updateStatusSummary
        updateStatusValue.text = when {
            busyStatus != null -> busyStatus
            summary != null -> "$lastText · $summary"
            pending != null && pending.packVersion > activeVersion ->
                "$lastText · 发现新版本 v${pending.packVersion}（当前 v$activeVersion）"
            else -> lastText
        }
        checkUpdateBtn.text = when {
            busyButtonLabel != null -> busyButtonLabel
            updateFailed -> "重试"
            else -> "检查菜单更新"
        }
        checkUpdateBtn.isEnabled = !packBusy
        checkUpdateBtn.alpha = if (packBusy) 0.45f else 1f
        updateSpinner.visibility = if (packBusy) View.VISIBLE else View.GONE
    }

    // ---------------------------------------------------------------- 检查菜单更新 / 下载 / 回滚

    private fun checkMenuUpdate() {
        if (packBusy) return
        updateFailed = false
        busyStatus = "正在检查菜单数据包…"
        busyButtonLabel = "正在检查…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        val activeVersion = app.activePack.packVersion
        lifecycleScope.launch {
            val outcome = try {
                app.packUpdateClient.checkManually(activeVersion)
            } catch (t: Throwable) {
                PackCheckOutcome.Failed("网络请求失败（${t.javaClass.simpleName}）")
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            val summary = outcome.summaryText(activeVersion)
            updateStatusSummary = summary
            updateFailed = outcome is PackCheckOutcome.Failed
            renderUpdateUi()
            toast(summary)
            if (outcome is PackCheckOutcome.Available) promptUpdate(outcome.manifest)
        }
    }

    private fun promptUpdate(manifest: RemotePackManifest) {
        val app = application as HowToCookApplication
        val currentVersion = app.activePack.packVersion
        TvConfirmDialog(
            context = this,
            title = "发现新菜单数据包 v${manifest.packVersion}（当前 v$currentVersion）",
            message = "共 ${manifest.recipeCount} 道菜谱 · ${manifest.sources.size} 个来源 · ${formatPackSize(manifest.size)}。\n" +
                "下载后会校验大小与 SHA-256，通过才切换；失败会保留当前数据包，可重试。",
            confirmText = "更新",
            cancelText = "稍后",
            onConfirm = { startPackUpdate(manifest) },
            onCancel = {
                app.packUpdateClient.dismiss(manifest)
                updateStatusSummary = "已推迟 v${manifest.packVersion} 的更新提示"
                renderUpdateUi()
            },
        ).show()
    }

    private fun startPackUpdate(manifest: RemotePackManifest) {
        if (packBusy) return
        updateFailed = false
        busyStatus = "正在下载并校验数据包 v${manifest.packVersion}…"
        busyButtonLabel = "正在更新…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val outcome = try {
                app.packUpdateClient.install(manifest)
            } catch (t: Throwable) {
                PackInstallOutcome.Failed(t.message ?: t.javaClass.simpleName)
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            when (outcome) {
                is PackInstallOutcome.Installed -> {
                    toast("已更新到菜单数据包 v${outcome.packVersion}（${outcome.recipeCount} 道）")
                    recreate()
                }
                is PackInstallOutcome.Failed -> {
                    updateStatusSummary = "更新失败：${outcome.message}（可重试）"
                    updateFailed = true
                    renderUpdateUi()
                    toast("更新失败：${outcome.message}")
                }
            }
        }
    }

    private fun confirmRollback() {
        if (packBusy) return
        val app = application as HowToCookApplication
        val active = app.activePack
        val activeText = if (!active.isBuiltin) "已下载数据包（v${active.packVersion}）" else "外部数据包记录"
        TvConfirmDialog(
            context = this,
            title = "回滚到内置数据包？",
            message = "将删除${activeText}并恢复为内置数据包。收藏 / 最近观看会保留，不会删除。",
            confirmText = "回滚",
            cancelText = "取消",
            onConfirm = { doRollback() },
        ).show()
    }

    private fun doRollback() {
        if (packBusy) return
        busyStatus = "正在回滚到内置数据包…"
        busyButtonLabel = "正在回滚…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { runCatching { app.rollbackToBuiltinPack() } }
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            result.fold(
                onSuccess = { loadedPack ->
                    toast("已回滚到内置数据包 v${loadedPack.pack.packVersion}（${loadedPack.repository.recipeCount} 道）")
                    recreate()
                },
                onFailure = { error ->
                    updateStatusSummary = "回滚失败：${error.message ?: error.javaClass.simpleName}"
                    renderUpdateUi()
                    toast("回滚失败")
                },
            )
        }
    }

    // ---------------------------------------------------------------- 清空

    private fun confirmClearRecent() {
        if (store.recentCount() == 0) {
            toast("没有最近观看记录")
            return
        }
        TvConfirmDialog(
            context = this,
            title = "清空最近观看？",
            message = "将删除 ${store.recentCount()} 条最近观看记录与其中的做饭进度，操作不可撤销。",
            confirmText = "清空",
            cancelText = "取消",
            onConfirm = {
                store.clearRecents()
                toast("已清空最近观看")
                updateTexts()
            },
        ).show()
    }

    private fun confirmClearFavorites() {
        if (store.favoriteCount() == 0) {
            toast("没有收藏")
            return
        }
        TvConfirmDialog(
            context = this,
            title = "清空收藏？",
            message = "将删除全部 ${store.favoriteCount()} 道收藏，操作不可撤销。",
            confirmText = "清空",
            cancelText = "取消",
            onConfirm = {
                store.clearFavorites()
                toast("已清空收藏")
                updateTexts()
            },
        ).show()
    }

    companion object {
        private val CHECK_TIME_FORMAT = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    }
}

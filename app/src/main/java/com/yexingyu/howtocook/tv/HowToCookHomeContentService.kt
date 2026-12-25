package com.yexingyu.howtocook.tv

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import com.yexingyu.howtocook.tv.logic.PanelLayout
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import java.util.Locale

/**
 * GenTV GHCP 1 内容 Service（0.2.8 起；阶段 2 起支持声明式 `layout`）：
 * - Manifest 声明：`com.gentv.tv.home.BIND_CONTENT`、exported、同包；
 * - 收到 REQUEST（what=1）→ 只做协议校验（what / protocolMajor=1 / component=本包 MainActivity / replyTo 存在；
 *   按项目既有规则**不做任何调用方 UID / 包名校验**，只校验协议字段）→ 按能力字段协商模板（**绝不按版本号**）：
 *   `layout >= 1` → `template=layout` 声明式布局快照；否则 `mediaGrid=true` → `media_grid`；否则 `media_row`。
 *   `layout` 构建异常 / 超限 / 自检不通过时回退 `media_grid`（有 mediaGrid）或 `media_row`，旧宿主不回归；
 *   `layoutWidthDp` / `layoutHeightDp` 作为真实画布传给 [HomePanelSnapshotBuilder.buildLayout] 做等比自适应缩放
 *   （vc47 设计基 1148×420 dp，真机 1148×420 → k = 1；缺省回退设计基），并把缩放系数 k 记录进日志；
 * - 回 SNAPSHOT（what=2，arg1 原样回传 token，Bundle.snapshot = JSON 字符串 ≤ 65,536 字节）。
 * 每次请求实时构建：收藏 / 最近观看变化后，下次请求的快照即反映。
 */
class HowToCookHomeContentService : Service() {

    private lateinit var worker: HandlerThread
    private lateinit var messenger: Messenger

    override fun onCreate() {
        super.onCreate()
        worker = HandlerThread("howtocook-home-content").apply { start() }
        messenger = Messenger(Handler(worker.looper) { request -> handleRequest(request) })
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        worker.quitSafely()
        super.onDestroy()
    }

    private fun handleRequest(request: Message): Boolean {
        val replyTo = request.replyTo
        val data = request.data
        val protocol = data?.getInt(PanelProtocol.BUNDLE_PROTOCOL_MAJOR, 0) ?: 0
        val component = data?.getString(PanelProtocol.BUNDLE_COMPONENT)
        val accepted = PanelProtocol.validateRequest(
            what = request.what,
            protocolMajor = protocol,
            component = component,
            launcherPackage = packageName,
            launcherClass = MainActivity::class.java.name,
            hasReplyTo = replyTo != null,
        )
        if (!accepted) {
            // 只记录协议字段（不记录任何快照 / 用户数据）；按硬规则不做调用方身份校验
            Log.i(TAG, "rejected what=${request.what} protocolMajor=$protocol component=$component hasReplyTo=${replyTo != null}")
            return true
        }
        val mediaGrid = data?.getBoolean(PanelProtocol.BUNDLE_MEDIA_GRID, false) ?: false
        // 能力协商（每次 REQUEST 重读，不缓存）：layout>=1 → layout；否则 mediaGrid → media_grid；否则 media_row。
        // layoutWidthDp / layoutHeightDp 是宿主给的真实画布（dp），用于自适应缩放；不参与任何版本 / 能力判断。
        val layoutLevel = data?.getInt(PanelProtocol.BUNDLE_LAYOUT, 0) ?: 0
        val layoutWidthDp = data?.getInt(PanelProtocol.BUNDLE_LAYOUT_WIDTH_DP, 0) ?: 0
        val layoutHeightDp = data?.getInt(PanelProtocol.BUNDLE_LAYOUT_HEIGHT_DP, 0) ?: 0
        val layoutScale = PanelLayout.scaleFor(layoutWidthDp, layoutHeightDp)
        val requestedTemplate = PanelProtocol.selectTemplate(layoutLevel, mediaGrid)
        val builder = HomePanelSnapshotBuilder(application as HowToCookApplication)
        var template = requestedTemplate
        var snapshot: String? = null
        if (requestedTemplate == PanelProtocol.TEMPLATE_LAYOUT) {
            snapshot = try {
                builder.buildLayout(layoutWidthDp, layoutHeightDp)
            } catch (t: Throwable) {
                Log.w(TAG, "layout snapshot failed: ${t.javaClass.simpleName}: ${t.message}")
                null
            }
            if (snapshot == null) {
                // 布局构建异常 / 超限 / 自检不通过 → 回退旧模板，基础模板永不缺位
                template = PanelProtocol.fallbackTemplate(mediaGrid)
                snapshot = buildLegacy(builder, mediaGrid)
            }
        } else {
            snapshot = buildLegacy(builder, mediaGrid)
        }
        if (snapshot == null) {
            Log.w(TAG, "snapshot unavailable")
            return true
        }
        try {
            val response = Message.obtain(null, PanelProtocol.SNAPSHOT_WHAT).apply {
                arg1 = request.arg1
                setData(Bundle().apply { putString(PanelProtocol.BUNDLE_SNAPSHOT, snapshot) })
            }
            replyTo!!.send(response)
            val bytes = snapshot.toByteArray(Charsets.UTF_8).size
            Log.i(
                TAG,
                "snapshot sent template=$template bytes=$bytes layoutLevel=$layoutLevel" +
                    " layoutWidthDp=$layoutWidthDp layoutHeightDp=$layoutHeightDp" +
                    " layoutScale=" + String.format(Locale.US, "%.4f", layoutScale),
            )
        } catch (e: RemoteException) {
            Log.w(TAG, "snapshot send failed: ${e.javaClass.simpleName}")
        } catch (e: RuntimeException) {
            Log.w(TAG, "snapshot send failed: ${e.javaClass.simpleName}")
        }
        return true
    }

    /** 旧模板（media_grid / media_row）构建 + 静态兜底。 */
    private fun buildLegacy(builder: HomePanelSnapshotBuilder, mediaGrid: Boolean): String? = try {
        builder.build(mediaGrid)
    } catch (t: Throwable) {
        Log.w(TAG, "snapshot build failed: ${t.javaClass.simpleName}: ${t.message}")
        runCatching { builder.buildFallback(mediaGrid) }.getOrNull()
    }

    companion object {
        private const val TAG = "HowToCookPanel"
    }
}

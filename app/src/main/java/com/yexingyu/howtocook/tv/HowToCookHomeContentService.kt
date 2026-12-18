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
import com.yexingyu.howtocook.tv.logic.PanelProtocol

/**
 * GenTV GHCP 1 内容 Service（0.2.8 起）：
 * - Manifest 声明：`com.gentv.tv.home.BIND_CONTENT`、exported、同包；
 * - 收到 REQUEST（what=1）→ 只做协议校验（what / protocolMajor=1 / component=本包 MainActivity / replyTo 存在；
 *   按任务硬规则**不做任何调用方 UID / 包名身份校验**）→ 在后台线程按当前数据包 + 本地状态构建
 *   `media_grid` 快照（旧宿主未带 mediaGrid 时回落 `media_row`）→ 回 SNAPSHOT（what=2，arg1 原样回传 token，
 *   Bundle.snapshot = JSON 字符串 ≤ 65,536 字节）。
 * 每次请求实时构建：收藏 / 最近观看 / 做饭进度变化后，下次请求的快照即反映。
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
        val builder = HomePanelSnapshotBuilder(application as HowToCookApplication)
        val snapshot = try {
            builder.build(mediaGrid)
        } catch (t: Throwable) {
            Log.w(TAG, "snapshot build failed: ${t.javaClass.simpleName}: ${t.message}")
            runCatching { builder.buildFallback(mediaGrid) }.getOrNull()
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
            val template = if (mediaGrid) PanelProtocol.TEMPLATE_MEDIA_GRID else PanelProtocol.TEMPLATE_MEDIA_ROW
            Log.i(TAG, "snapshot sent template=$template bytes=$bytes")
        } catch (e: RemoteException) {
            Log.w(TAG, "snapshot send failed: ${e.javaClass.simpleName}")
        } catch (e: RuntimeException) {
            Log.w(TAG, "snapshot send failed: ${e.javaClass.simpleName}")
        }
        return true
    }

    companion object {
        private const val TAG = "HowToCookPanel"
    }
}

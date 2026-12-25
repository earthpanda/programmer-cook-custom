package com.yexingyu.howtocook.tv

import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * vc31：冷启动节点日志（统一 tag `HowToCookStartup`，QA 用 `adb logcat -s HowToCookStartup` 验收）。
 *
 * - [mark] 输出 `stage sinceProcessStart=NNNms`（相对进程启动）；
 * - [mark] 可带 `extra`（如 `dur=NNms` 分段耗时 / `thread=...`）；
 * - 所有方法内部 `runCatching` 兜底：数据层（RecipeRepository 等）也在纯 JVM 单测里运行，
 *   单测没有 Android 运行时（`Stub!`）时静默跳过，不影响解析结果与测试。
 */
object StartupTrace {

    const val TAG = "HowToCookStartup"

    /** 当前时刻距进程启动的毫秒数（JVM 单测环境返回 0）。 */
    fun sinceProcessStart(): Long = runCatching {
        SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
    }.getOrDefault(0L)

    /** 单调时钟毫秒（纯 JVM，可在单测 / 数据层安全用于量分段耗时）。 */
    fun nowMs(): Long = System.nanoTime() / 1_000_000L

    /** 距 [startUptime]（[SystemClock.elapsedRealtime] 或 [SystemClock.uptimeMillis] 同源）的耗时 ms。 */
    fun since(startUptime: Long): Long = runCatching {
        SystemClock.elapsedRealtime() - startUptime
    }.getOrDefault(0L)

    /** 记一个节点：`stage sinceProcessStart=NNNms`。 */
    fun mark(stage: String) {
        runCatching { Log.i(TAG, "$stage sinceProcessStart=${sinceProcessStart()}ms") }
    }

    /** 记一个节点并附分段耗时 / 线程名：`stage sinceProcessStart=NNNms dur=NNms thread=howtocook-xxx`。 */
    fun mark(stage: String, durMs: Long, thread: String = Thread.currentThread().name) {
        runCatching { Log.i(TAG, "$stage sinceProcessStart=${sinceProcessStart()}ms dur=${durMs}ms thread=$thread") }
    }

    /** 记一个节点并附自定义说明：`stage sinceProcessStart=NNNms extra`。 */
    fun markExtra(stage: String, extra: String) {
        runCatching { Log.i(TAG, "$stage sinceProcessStart=${sinceProcessStart()}ms $extra") }
    }
}

package com.yexingyu.howtocook.tv.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * 一次「单线路下载」的连接集合与取消开关：
 * - [cancel]：用户取消（断开所有连接并标记 cancelled，下载器会抛 CancellationException，不换线路）；
 * - [abortActive]：低速看门狗只断开连接、不标记 cancelled（下载器据此抛 LOW_SPEED → 协调器换下一条镜像）。
 */
class AppUpdateDownloadSession {
    private val connections: MutableSet<HttpURLConnection> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var cancelled = false

    val isCancelled: Boolean get() = cancelled

    fun reset() {
        cancelled = false
        connections.clear()
    }

    fun register(connection: HttpURLConnection) {
        connections.add(connection)
        if (cancelled) runCatching { connection.disconnect() }
    }

    fun unregister(connection: HttpURLConnection) {
        connections.remove(connection)
    }

    /** 只断开当前所有连接（低速换线路用）。 */
    fun abortActive() {
        val snapshot = connections.toList()
        connections.clear()
        snapshot.forEach { runCatching { it.disconnect() } }
    }

    /** 用户取消。 */
    fun cancel() {
        cancelled = true
        abortActive()
    }
}

/**
 * 安装包下载器（Android 侧，JDK `HttpURLConnection`，不新增依赖）：
 * - 同一线路内按 [AppUpdateDownloadPlan] 切 4 段并行（HTTP Range，每段独立 `.partN` 文件，完成后按序合并为 [dest]）；
 * - 进度回调 `(已下字节, 总字节, 速度 KB/s)`，节流 ~200ms；
 * - 低速看门狗：每 250ms 检查 [AppUpdatePolicy.isTooSlow]（<120 KB/s 持续 6 秒）→ 断开连接 → 抛 LOW_SPEED 异常由协调器换镜像；
 * - 支持取消（[AppUpdateDownloadSession.cancel] → 立即断开连接 → CancellationException）。
 */
object AppUpdateDownloader {
    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 15_000
    private const val BUFFER_SIZE = 64 * 1024

    suspend fun downloadFrom(
        url: String,
        dest: File,
        size: Long,
        session: AppUpdateDownloadSession,
        progress: (downloaded: Long, total: Long, speedKb: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (session.isCancelled) throw CancellationException("已取消下载")
        val dir = dest.parentFile ?: throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.IO, "下载目录无效")
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.IO, "无法创建下载目录")
        }
        val plan = AppUpdateDownloadPlan.parts(size)
        if (plan.isEmpty()) throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.INCOMPLETE, "安装包大小无效")
        val parallel = plan.size > 1
        val partFiles = plan.map { File(dir, "${dest.name}.part${it.index}") }
        runCatching { dest.delete() }
        partFiles.forEach { runCatching { it.delete() } }

        val startedAtNanos = System.nanoTime()
        val written = AtomicLong(0L)
        val lastReportMs = AtomicLong(-1_000L)
        val slow = AtomicBoolean(false)

        fun elapsedMs(): Long = (System.nanoTime() - startedAtNanos) / 1_000_000L

        fun report(force: Boolean = false) {
            val nowMs = elapsedMs()
            if (!force) {
                val last = lastReportMs.get()
                if (nowMs - last < AppUpdateConfig.DOWNLOAD_PROGRESS_INTERVAL_MS) return
                if (!lastReportMs.compareAndSet(last, nowMs)) return
            } else {
                lastReportMs.set(nowMs)
            }
            val done = written.get()
            progress(done, size, AppUpdatePolicy.speedKbPerSec(done, nowMs))
        }

        try {
            report(force = true)
            var failure: Throwable? = null
            try {
                coroutineScope {
                    val watchdog = launch(Dispatchers.Default) {
                        while (isActive) {
                            delay(250L)
                            if (AppUpdatePolicy.isTooSlow(elapsedMs(), written.get(), size)) {
                                slow.set(true)
                                session.abortActive()
                                break
                            }
                        }
                    }
                    try {
                        plan.mapIndexed { index, part ->
                            async(Dispatchers.IO) {
                                fetchPart(
                                    url = url,
                                    part = part,
                                    target = partFiles[index],
                                    parallel = parallel,
                                    session = session,
                                ) { delta ->
                                    written.addAndGet(delta)
                                    report()
                                }
                            }
                        }.awaitAll()
                    } finally {
                        watchdog.cancel()
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                failure = t
            }
            if (session.isCancelled) throw CancellationException("已取消下载")
            if (slow.get()) {
                throw AppUpdateDownloadException(
                    AppUpdateDownloadErrorKind.LOW_SPEED,
                    "线路过慢（<120 KB/s 持续 6 秒）",
                )
            }
            failure?.let { throw it }

            // 合并各段 → dest
            dest.outputStream().buffered(BUFFER_SIZE).use { out ->
                for (partFile in partFiles) {
                    if (!partFile.isFile) {
                        throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.INCOMPLETE, "分块文件缺失（${partFile.name}）")
                    }
                    partFile.inputStream().use { input -> input.copyTo(out, BUFFER_SIZE) }
                }
            }
            val actual = dest.length()
            if (actual != size) {
                throw AppUpdateDownloadException(
                    AppUpdateDownloadErrorKind.INCOMPLETE,
                    "安装包大小不符（预期 $size 字节，实际 $actual 字节）",
                )
            }
            report(force = true)
        } catch (c: CancellationException) {
            runCatching { dest.delete() }
            throw c
        } catch (t: Throwable) {
            runCatching { dest.delete() }
            if (session.isCancelled) throw CancellationException("已取消下载")
            throw t
        } finally {
            partFiles.forEach { runCatching { it.delete() } }
        }
    }

    /** 下载单段 Range 并写入 [target]（独立分块文件，避免多线程随机写同一文件）。 */
    private suspend fun fetchPart(
        url: String,
        part: RangePart,
        target: File,
        parallel: Boolean,
        session: AppUpdateDownloadSession,
        onBytes: (Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        if (session.isCancelled) throw CancellationException("已取消下载")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            useCaches = false
            setRequestProperty("Accept", "*/*")
            setRequestProperty("User-Agent", PackNetwork.USER_AGENT)
            setRequestProperty("Range", AppUpdateDownloadPlan.rangeHeader(part))
        }
        session.register(connection)
        try {
            val code = connection.responseCode
            currentCoroutineContext().ensureActive()
            if (session.isCancelled) throw CancellationException("已取消下载")
            if (code !in 200..299) {
                throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.HTTP_STATUS, "HTTP $code")
            }
            if (code == 200 && parallel) {
                // 服务器忽略 Range（回了整包）：同一镜像内多段会重复写整包，直接判该线路不可用并换镜像
                throw AppUpdateDownloadException(AppUpdateDownloadErrorKind.RANGE_UNSUPPORTED, "线路不支持分段下载（HTTP 200）")
            }
            val limit = if (code == 206) part.length else part.length
            var received = 0L
            connection.inputStream.use { input ->
                target.outputStream().buffered(BUFFER_SIZE).use { out ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (session.isCancelled) throw CancellationException("已取消下载")
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (received + count > limit) {
                            throw AppUpdateDownloadException(
                                AppUpdateDownloadErrorKind.INCOMPLETE,
                                "分块数据超长（分块 ${part.index} 预期 $limit 字节）",
                            )
                        }
                        out.write(buffer, 0, count)
                        received += count
                        onBytes(count.toLong())
                    }
                }
            }
            if (received != part.length) {
                throw AppUpdateDownloadException(
                    AppUpdateDownloadErrorKind.INCOMPLETE,
                    "分块长度不符（分块 ${part.index}：预期 ${part.length} 字节，实际 $received 字节）",
                )
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (session.isCancelled) throw CancellationException("已取消下载")
            throw t
        } finally {
            session.unregister(connection)
            runCatching { connection.disconnect() }
        }
    }
}

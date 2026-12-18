package com.yexingyu.howtocook.tv.data

import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.net.UnknownServiceException
import javax.net.ssl.SSLException

/** 网络层失败分类（0.2.6：把失败原因写日志 + 给出更具体的提示文案）。 */
enum class PackNetworkErrorKind {
    /** 明文 HTTP 被系统网络策略拦截（正式包只允许 HTTPS；debug 构建放开了明文）。 */
    CLEARTEXT_BLOCKED,
    TIMEOUT,
    HTTP_STATUS,
    DNS,
    CONNECT,
    TLS,
    IO,
    OTHER,
}

/** 带「简短中文原因」的网络异常；[shortReason] 可直接拼进「检查失败：…」/「下载失败（…）」。 */
class PackNetworkException(
    val kind: PackNetworkErrorKind,
    val httpCode: Int? = null,
    val shortReason: String,
    cause: Throwable? = null,
) : IOException(shortReason, cause)

/** 把网络异常归类成简短原因与日志摘要（纯 JVM，含 `java.net.UnknownServiceException`，JVM 单测直接覆盖）。 */
object PackNetworkErrors {

    /** 简短中文原因：明文被拦 / 超时 / HTTP 码 / DNS / 连接 / TLS / 其它（退回异常 message 或类名）。 */
    fun shortReason(t: Throwable): String = when {
        t is PackNetworkException -> t.shortReason
        isCleartextBlocked(t) -> "明文 HTTP 被拦截"
        t is SocketTimeoutException -> "请求超时"
        t is UnknownHostException -> "域名解析失败"
        t is ConnectException -> "无法连接服务器"
        t is SSLException -> "HTTPS 握手失败"
        else -> t.message?.trim()?.takeIf { it.isNotEmpty() } ?: t.javaClass.simpleName
    }

    /** 是否属于「明文 HTTP 被系统策略拦截」（Android 抛 `UnknownServiceException: CLEARTEXT ... not permitted`）。 */
    fun isCleartextBlocked(t: Throwable): Boolean =
        generateSequence(t) { it.cause }.any { cause ->
            cause is UnknownServiceException ||
                cause.message?.contains("CLEARTEXT", ignoreCase = true) == true ||
                cause.javaClass.simpleName.contains("Cleartext", ignoreCase = true)
        }

    /** 是否 HTTP 404（GitHub Release 尚未发布数据包 / 资源不存在）。 */
    fun isNotFound(t: Throwable): Boolean =
        generateSequence(t) { it.cause }.any { cause ->
            (cause is PackNetworkException && cause.httpCode == 404) ||
                cause.message?.contains("HTTP 404", ignoreCase = true) == true
        }

    /** 异常链摘要（写 Log.w 用，例如 `UnknownServiceException: CLEARTEXT communication to 10.x not permitted <- ...`）。 */
    fun chain(t: Throwable): String =
        generateSequence(t) { it.cause }.joinToString(" <- ") { "${it.javaClass.simpleName}: ${it.message ?: ""}" }

    /** 归类并包装成 [PackNetworkException]（已包装的原样返回）。 */
    fun wrap(t: Throwable): PackNetworkException {
        if (t is PackNetworkException) return t
        val kind = when {
            isCleartextBlocked(t) -> PackNetworkErrorKind.CLEARTEXT_BLOCKED
            t is SocketTimeoutException -> PackNetworkErrorKind.TIMEOUT
            t is UnknownHostException -> PackNetworkErrorKind.DNS
            t is ConnectException -> PackNetworkErrorKind.CONNECT
            t is SSLException -> PackNetworkErrorKind.TLS
            t is IOException -> PackNetworkErrorKind.IO
            else -> PackNetworkErrorKind.OTHER
        }
        return PackNetworkException(kind, null, shortReason(t), t)
    }
}

/**
 * 数据包检查 / 下载的网络层：只用 JDK 自带 HttpURLConnection（不新增需联网的依赖）。
 * 0.2.7 起适当放宽：检查清单连接 6s / 读取 12s（总尝试预算由 [PackUpdateCoordinator] 控制，约 25s）；
 * 下载 zip 连接 6s / 读取 15s。失败一律抛 [PackNetworkException]（带简短中文原因 + 原始异常链），
 * 由协调器写日志并转成结果对象。
 */
object PackNetwork {
    const val CONNECT_TIMEOUT_MS = 6_000
    const val READ_TIMEOUT_MS = 12_000
    const val DOWNLOAD_CONNECT_TIMEOUT_MS = 6_000
    const val DOWNLOAD_READ_TIMEOUT_MS = 15_000
    const val USER_AGENT = "HowToCookTV/0.3.1"

    fun fetchText(
        url: String,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
    ): String {
        try {
            val conn = open(url, "application/json", connectTimeoutMs, readTimeoutMs)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, code, "HTTP $code")
                }
                return conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            } catch (t: PackNetworkException) {
                throw t
            } catch (t: Throwable) {
                throw PackNetworkErrors.wrap(t)
            } finally {
                runCatching { conn.disconnect() }
            }
        } catch (t: PackNetworkException) {
            throw t
        } catch (t: Throwable) {
            throw PackNetworkErrors.wrap(t)
        }
    }

    fun download(
        url: String,
        dest: File,
        connectTimeoutMs: Int = DOWNLOAD_CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = DOWNLOAD_READ_TIMEOUT_MS,
    ): Long {
        try {
            val conn = open(url, "*/*", connectTimeoutMs, readTimeoutMs)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, code, "HTTP $code")
                }
                var total = 0L
                conn.inputStream.use { input ->
                    dest.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            total += n
                        }
                    }
                }
                return total
            } catch (t: PackNetworkException) {
                throw t
            } catch (t: Throwable) {
                throw PackNetworkErrors.wrap(t)
            } finally {
                runCatching { conn.disconnect() }
            }
        } catch (t: PackNetworkException) {
            throw t
        } catch (t: Throwable) {
            throw PackNetworkErrors.wrap(t)
        }
    }

    private fun open(url: String, accept: String, connectTimeoutMs: Int, readTimeoutMs: Int): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            useCaches = false
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", USER_AGENT)
        }
}

package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import javax.net.ssl.SSLException

/**
 * 网络失败原因归类单测（0.2.6，纯 JVM 不联网）：
 * - 明文 HTTP 被系统拦截（Android 抛 `UnknownServiceException: CLEARTEXT ... not permitted`）→「明文 HTTP 被拦截」；
 * - 超时 / HTTP 码 / DNS / 连接 / TLS / 其它 → 各自简短原因；异常链摘要用于 Log.w；
 * - 超时常量与 User-Agent 版本。
 */
class PackNetworkTest {

    @Test
    fun classifiesCommonNetworkFailures() {
        val cleartext = UnknownServiceException(
            "CLEARTEXT communication to 10.192.30.117 not permitted by network security policy",
        )
        assertEquals(PackNetworkErrorKind.CLEARTEXT_BLOCKED, PackNetworkErrors.wrap(cleartext).kind)
        assertEquals("明文 HTTP 被拦截", PackNetworkErrors.shortReason(cleartext))
        // 包了一层普通 IOException 也能识别出明文拦截
        assertEquals("明文 HTTP 被拦截", PackNetworkErrors.shortReason(IOException("wrapper", cleartext)))
        assertTrue(PackNetworkErrors.isCleartextBlocked(IOException("wrapper", cleartext)))

        assertEquals("请求超时", PackNetworkErrors.shortReason(SocketTimeoutException("timeout")))
        assertEquals(PackNetworkErrorKind.TIMEOUT, PackNetworkErrors.wrap(SocketTimeoutException("timeout")).kind)
        assertEquals("域名解析失败", PackNetworkErrors.shortReason(UnknownHostException("example.invalid")))
        assertEquals("无法连接服务器", PackNetworkErrors.shortReason(ConnectException("refused")))
        assertEquals("HTTPS 握手失败", PackNetworkErrors.shortReason(SSLException("handshake failed")))
        assertEquals("boom", PackNetworkErrors.shortReason(IOException("boom")))

        val http = PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")
        assertEquals("HTTP 404", PackNetworkErrors.shortReason(http))
        assertEquals(404, http.httpCode)
        assertEquals(PackNetworkErrorKind.HTTP_STATUS, PackNetworkErrors.wrap(http).kind)
        assertSame(http, PackNetworkErrors.wrap(http))
    }

    @Test
    fun chainIncludesRootCauseForLogging() {
        val t = IOException("outer", UnknownServiceException("CLEARTEXT communication to 10.0.0.1 not permitted"))
        val chain = PackNetworkErrors.chain(t)
        assertTrue(chain.contains("IOException: outer"))
        assertTrue(chain.contains("UnknownServiceException"))
        assertTrue(chain.contains("CLEARTEXT"))
    }

    @Test
    fun timeoutConstantsAndNotFoundClassification() {
        // 0.2.7：清单连接 6s / 读取 12s；下载连接 6s / 读取 15s（总尝试预算由协调器 25s 控制）
        assertEquals(6_000, PackNetwork.CONNECT_TIMEOUT_MS)
        assertEquals(12_000, PackNetwork.READ_TIMEOUT_MS)
        assertEquals(6_000, PackNetwork.DOWNLOAD_CONNECT_TIMEOUT_MS)
        assertEquals(15_000, PackNetwork.DOWNLOAD_READ_TIMEOUT_MS)
        assertEquals("HowToCookTV/0.3.0", PackNetwork.USER_AGENT)

        // 404 判定（尚未发布数据包）：HTTP 404 异常 / 包装后的 / 普通 IOException 带 HTTP 404 都算；其它不算
        assertTrue(PackNetworkErrors.isNotFound(PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404")))
        assertTrue(PackNetworkErrors.isNotFound(IOException("wrapper", PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 404, "HTTP 404"))))
        assertTrue(PackNetworkErrors.isNotFound(IOException("HTTP 404")))
        assertFalse(PackNetworkErrors.isNotFound(PackNetworkException(PackNetworkErrorKind.HTTP_STATUS, 500, "HTTP 500")))
        assertFalse(PackNetworkErrors.isNotFound(SocketTimeoutException("timeout")))
        assertFalse(PackNetworkErrors.isNotFound(UnknownServiceException("CLEARTEXT communication not permitted")))
    }
}

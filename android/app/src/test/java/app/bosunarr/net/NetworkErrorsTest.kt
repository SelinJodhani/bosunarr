package app.bosunarr.net

import app.bosunarr.feature.services.errorDetail
import app.bosunarr.ui.common.friendlyError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import javax.net.ssl.SSLHandshakeException

class NetworkErrorsTest {
    private val n = "Sonarr"

    @Test
    fun eachCauseGetsItsOwnMessage() {
        val cert = SSLHandshakeException("Chain validation failed").apply { initCause(CertPathValidatorException("Trust anchor for certification path not found.")) }
        val messages = listOf(
            describeNetworkError(n, cert),
            describeNetworkError(n, SSLHandshakeException("handshake failed")),
            describeNetworkError(n, javax.net.ssl.SSLException("Unable to parse TLS packet header")),
            describeNetworkError(n, UnknownHostException("nas.local")),
            describeNetworkError(n, SocketTimeoutException("Read timed out")),
            describeNetworkError(n, SocketTimeoutException("failed to connect to /10.0.0.5 (port 8989) after 8000ms")),
            describeNetworkError(n, ConnectException("Failed to connect to /10.0.0.5:8989: Connection refused")),
            describeNetworkError(n, ConnectException("Network is unreachable")),
        )
        assertEquals(messages.size, messages.toSet().size)
        assertTrue(messages[0].contains("certificate"))
        assertTrue(messages[2].contains("HTTPS"))
        assertTrue(messages[3].contains("address"))
        assertTrue(messages[4].contains("timed out"))
        assertTrue(messages[5].contains("timed out"))
        assertTrue(messages[6].contains("refused"))
    }

    @Test
    fun wholeCallTimeoutCountsAsATimeout() {
        assertTrue(describeNetworkError(n, InterruptedIOException("timeout")).contains("timed out"))
    }

    @Test
    fun unknownIoErrorFallsBack() {
        assertEquals("Sonarr is unreachable", describeNetworkError(n, java.io.IOException("boom")))
    }

    @Test
    fun accessMessagesAreDistinct() {
        assertEquals("Sonarr rejected the credentials", httpAccessMessage(n, 401))
        assertNotEquals(httpAccessMessage(n, 401), httpAccessMessage(n, 403))
        assertNull(httpAccessMessage(n, 404))
    }

    @Test
    fun friendlyHttpErrors() {
        assertTrue(friendlyError("Sonarr returned HTTP 404").message.contains("base path"))
        assertTrue(friendlyError("Sonarr returned HTTP 500").message.contains("on its side"))
        assertTrue(friendlyError("Sonarr returned HTTP 502").message.contains("proxy"))
        assertEquals("HTTP 502", friendlyError("Sonarr returned HTTP 502").details)
    }

    @Test
    fun friendlyRawNetworkErrors() {
        assertTrue(friendlyError("Network error — Unable to resolve host \"nas\"").message.contains("find the server"))
        assertTrue(friendlyError("Network error — Connection refused").message.contains("refused"))
        assertEquals("Sonarr timed out while connecting.", friendlyError("Sonarr timed out while connecting.").message)
    }

    @Test
    fun bazarrPlainStringErrorIsParsed() {
        assertEquals("Episode file not found. Path mapping issue?", errorDetail("\"Episode file not found. Path mapping issue?\""))
        assertEquals("nope", errorDetail("""{"message":"nope"}"""))
        assertNull(errorDetail("<html>"))
    }
}

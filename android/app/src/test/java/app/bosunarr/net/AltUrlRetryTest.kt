package app.bosunarr.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class AltUrlRetryTest {
    private val readTimeout = SocketTimeoutException("Read timed out")
    private val connectTimeout = SocketTimeoutException("failed to connect to /192.168.1.5 (port 8989) from /10.0.0.2 (port 40000) after 8000ms")

    @Test
    fun readsAreAlwaysRetried() {
        assertTrue(mayRetryOnAlternate("GET", readTimeout))
        assertTrue(mayRetryOnAlternate("get", IOException("reset")))
        assertTrue(mayRetryOnAlternate("HEAD", readTimeout))
    }

    @Test
    fun writesAreNotRetriedAfterATimeoutOrReset() {
        for (m in listOf("POST", "PUT", "DELETE", "PATCH")) {
            assertFalse(m, mayRetryOnAlternate(m, readTimeout))
            assertFalse(m, mayRetryOnAlternate(m, IOException("unexpected end of stream")))
        }
    }

    @Test
    fun writesAreRetriedWhenNeverConnected() {
        assertTrue(mayRetryOnAlternate("POST", ConnectException("Connection refused")))
        assertTrue(mayRetryOnAlternate("DELETE", UnknownHostException("nas.local")))
        assertTrue(mayRetryOnAlternate("PUT", connectTimeout))
        assertTrue(mayRetryOnAlternate("POST", SSLHandshakeException("handshake failed")))
    }
}

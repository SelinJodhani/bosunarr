package app.bosunarr.net

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * Plain-language reason a request to [name] never got an answer, one distinct message per cause so people know what
 * to fix. Timeouts keep the words "timed out" (screens key hints off them) and refusals "refused".
 */
internal fun describeNetworkError(name: String, e: IOException): String {
    val chain = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
    val message = chain.mapNotNull { it.message }.joinToString(" ").lowercase()
    return when {
        chain.any { it is CertPathValidatorException || it is CertificateException } || e is SSLPeerUnverifiedException ->
            "$name's certificate isn't trusted by this phone. If it's self-signed, use http:// on your home network or install a trusted certificate."
        // https:// pointed at a plain-HTTP port: the "server" answers with something that isn't TLS.
        e is SSLException && ("wrong version number" in message || "unable to parse tls" in message || "not an ssl" in message || "first record does not look like" in message) ->
            "$name isn't answering over HTTPS. Check the address and port, or try http://."
        e is SSLHandshakeException || e is SSLException ->
            "Couldn't make a secure connection to $name. Check the address and that its certificate is valid."
        chain.any { it is UnknownHostException } ->
            "Can't find $name's address. Check the host name, or that your VPN or DNS is working."
        // OkHttp's whole-call timeout is a plain InterruptedIOException("timeout").
        (e is SocketTimeoutException && !connectionNeverEstablished(e)) || (e is java.io.InterruptedIOException && e !is SocketTimeoutException) ->
            "$name timed out waiting for an answer. It may be busy."
        e is SocketTimeoutException ->
            "$name timed out while connecting. Check the address and your network or VPN."
        chain.any { it is ConnectException } && "refused" in message ->
            "$name refused the connection. Check that it's running and the port is right."
        chain.any { it is ConnectException || it is NoRouteToHostException } ->
            "Can't reach $name. Check the address and your network or VPN."
        else -> "$name is unreachable"
    }
}

/** User-facing text for the HTTP statuses that mean "you can't do that" rather than "it broke". */
internal fun httpAccessMessage(name: String, code: Int): String? = when (code) {
    401 -> "$name rejected the credentials"
    403 -> "$name refused access (HTTP 403). Check the API key, and any firewall or proxy rules in front of it."
    else -> null
}

package rocks.midas.gloed.auth

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

// Immutable client metadata. Changing this URL invalidates previously granted refresh tokens.
internal const val CLIENT_ID =
    "https://raw.githubusercontent.com/midasvo/gloed/bf6b6aed9913f22608c9ace636302c1ae20b756d/docs/client.html"

internal fun origin(input: String, allowLan: Boolean = false): String {
    val uri = URI.create(input.trim())
    val scheme = uri.scheme?.lowercase()
    require(!uri.host.isNullOrBlank())
    if (scheme != "https") {
        require(allowLan && scheme == "http")
        val parts = uri.host.split('.')
        require(parts.size == 4 && parts.all {
            it.toIntOrNull()?.let { n -> n in 0..255 && n.toString() == it } == true
        })
        require(parts[0] == "10" || (parts[0] == "172" && parts[1].toInt() in 16..31) ||
            (parts[0] == "192" && parts[1] == "168"))
    }
    require(uri.rawAuthority == uri.host + if (uri.port < 0) "" else ":${uri.port}")
    require(uri.port == -1 || uri.port in 1..65535)
    require(uri.rawPath in listOf("", "/") && uri.rawQuery == null && uri.rawFragment == null)
    return "$scheme://${uri.rawAuthority}"
}

internal class Login(
    val server: String,
    private val callback: String,
    private val started: Long,
) {
    private val random = SecureRandom()
    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    private fun nonce() = encode(ByteArray(32).also(random::nextBytes))
    private val state = nonce()
    val verifier = nonce()

    fun authorizationUrl(): String {
        val challenge = encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val fields = mapOf(
            "client_id" to CLIENT_ID, "redirect_uri" to callback, "response_type" to "code",
            "state" to state, "code_challenge" to challenge, "code_challenge_method" to "S256",
        )
        return "$server/auth/authorize?" + fields.entries.joinToString("&") {
            it.key + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
    }

    fun codeFrom(url: String, now: Long): String {
        require(now - started in 0..600_000L)
        val uri = URI.create(url)
        require(url.substringBefore('?') == callback && uri.rawFragment == null)
        val params = mutableMapOf<String, String>()
        for (pair in requireNotNull(uri.rawQuery).split('&')) {
            val key = URLDecoder.decode(pair.substringBefore('='), "UTF-8")
            val value = URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
            require(params.put(key, value) == null)
        }
        require(params["state"] == state && "error" !in params)
        return requireNotNull(params["code"]).also { require(it.isNotBlank()) }
    }
}

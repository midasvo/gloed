package rocks.midas.gloed.auth

import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.Proxy

internal fun connection(server: String, path: String): HttpURLConnection {
    require(origin(server, allowLan = true) == server)
    val url = URL(server + path)
    val raw = if (url.protocol == "http") url.openConnection(Proxy.NO_PROXY) else url.openConnection()
    return (raw as HttpURLConnection).apply {
        instanceFollowRedirects = false
        useCaches = false
        connectTimeout = 12_000
        readTimeout = 12_000
    }
}

/** Synchronous Home Assistant OAuth token operations. Call from an IO dispatcher. */
internal class HaTokenApi : TokenApi {
    override fun exchange(server: String, code: String, verifier: String): Tokens =
        tokenRequest(
            server,
            listOf(
                "client_id" to CLIENT_ID,
                "grant_type" to "authorization_code",
                "code" to code,
                "code_verifier" to verifier,
            ),
        )

    override fun refresh(server: String, refreshToken: String): Tokens =
        tokenRequest(
            server,
            listOf(
                "client_id" to CLIENT_ID,
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken,
            ),
            previousRefresh = refreshToken,
        )

    override fun revoke(server: String, refreshToken: String) {
        val response = request(
            server,
            listOf(
                "client_id" to CLIENT_ID,
                "action" to "revoke",
                "token" to refreshToken,
            ),
        )
        if (response.status !in 200..299) throw responseException(response)
    }

    private fun tokenRequest(server: String, fields: List<Pair<String, String>>, previousRefresh: String? = null): Tokens {
        val response = request(server, fields)
        if (response.status !in 200..299) throw responseException(response)
        val json = try {
            JSONObject(response.body)
        } catch (exception: JSONException) {
            throw IOException("Home Assistant returned an invalid token response")
        }
        val access = (json.opt("access_token") as? String)?.takeIf(String::isNotBlank)
            ?: throw IOException("Home Assistant token response has no access token")
        val refresh = (json.opt("refresh_token") as? String)?.takeIf(String::isNotBlank)
            ?: previousRefresh
            ?: throw IOException("Home Assistant token response has no refresh token")
        val lifetime = json.optLong("expires_in", -1L)
        if (lifetime <= 0L) throw IOException("Home Assistant token response has an invalid lifetime")
        return Tokens(access, refresh, lifetime)
    }

    private fun request(server: String, fields: List<Pair<String, String>>): Response {
        val body = fields.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }.toByteArray(Charsets.UTF_8)
        val connection = connection(server, "/auth/token")
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.use { readBounded(it) }.orEmpty()
            return Response(status, responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun responseException(response: Response): Exception {
        val error = try {
            JSONObject(response.body).optString("error")
        } catch (_: JSONException) {
            ""
        }
        if (error == "invalid_grant") return Revoked()
        return IOException("Home Assistant token request failed (HTTP ${response.status})")
    }

    private fun readBounded(input: java.io.InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_RESPONSE_BYTES) {
                throw IOException("Home Assistant response is too large")
            }
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private data class Response(val status: Int, val body: String)

    private companion object {
        const val TIMEOUT_MS = 15_000
        const val MAX_RESPONSE_BYTES = 64 * 1024
    }
}

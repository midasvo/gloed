package rocks.midas.gloed.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64

class LoginTest {
    private val callback = "rocks.midas.gloed://auth/callback"
    private val login = Login("https://ha.example", callback, 50_000L)

    @Test
    fun acceptsValidCallbackOnlyWithinTenMinuteWindow() {
        assertEquals("authorization-code", login.codeFrom(callbackUrl(), 650_000L))
    }

    @Test
    fun rejectsWrongStateCallbackAndDuplicateParameters() {
        val valid = callbackUrl()
        val state = parameter(login.authorizationUrl(), "state")
        val wrongState = valid.replace("state=$state", "state=wrong")
        assertRejected { login.codeFrom(wrongState, 50_001L) }
        assertRejected { login.codeFrom(valid.replace(callback, "rocks.midas.gloed://other/callback"), 50_001L) }
        assertRejected { login.codeFrom("$valid&state=$state", 50_001L) }
    }

    @Test
    fun rejectsOAuthErrorEmptyCodeAndFragment() {
        val state = parameter(login.authorizationUrl(), "state")
        assertRejected { login.codeFrom("$callback?state=$state&error=access_denied", 50_001L) }
        assertRejected { login.codeFrom("$callback?state=$state&code=", 50_001L) }
        assertRejected { login.codeFrom("${callbackUrl()}#fragment", 50_001L) }
    }

    @Test
    fun rejectsCallbacksBeforeStartAndAfterExpiry() {
        val valid = callbackUrl()
        assertRejected { login.codeFrom(valid, 49_999L) }
        assertRejected { login.codeFrom(valid, 650_001L) }
    }

    @Test
    fun authorizationUrlUsesPkceS256AndUniqueState() {
        val firstUrl = login.authorizationUrl()
        val state = parameter(firstUrl, "state")
        val challenge = parameter(firstUrl, "code_challenge")
        val expected = Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(login.verifier.toByteArray()),
        )

        assertEquals(expected, challenge)
        assertEquals("S256", parameter(firstUrl, "code_challenge_method"))
        assertEquals(CLIENT_ID, parameter(firstUrl, "client_id"))
        assertEquals(callback, parameter(firstUrl, "redirect_uri"))
        assertEquals("code", parameter(firstUrl, "response_type"))
        assertTrue(state.length >= 40)
        assertTrue(login.verifier.length >= 40)
        assertFalse(state == login.verifier)
    }

    @Test
    fun originAcceptsHttpsOriginsAndRejectsUnsafeOrNonOriginUrls() {
        assertEquals("https://ha.example", origin(" https://ha.example/ "))
        assertEquals("https://ha.example:8123", origin("https://ha.example:8123"))

        listOf(
            "http://ha.example",
            "https://user@ha.example",
            "https://ha.example/path",
            "https://ha.example?query=1",
            "https://ha.example#fragment",
            "https://ha.example:0",
            "https://ha.example:65536",
            "https://ha.example\\evil",
            "not a URL",
        ).forEach { input -> assertRejected { origin(input) } }
    }

    private fun callbackUrl(): String {
        val state = parameter(login.authorizationUrl(), "state")
        return "$callback?code=authorization-code&state=$state"
    }

    private fun parameter(url: String, key: String): String {
        val query = url.substringAfter('?')
        val value = query.split('&').map { part ->
            URLDecoder.decode(part.substringBefore('='), "UTF-8") to
                URLDecoder.decode(part.substringAfter('=', ""), "UTF-8")
        }.first { it.first == key }.second
        return value
    }

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected input to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }
}

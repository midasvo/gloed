package rocks.midas.gloed.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTest {
    @Test
    fun localAccessRequiresConsentAndNeverPersists() {
        val host = "http://192.168.10.8:8123"
        assertTrue(runCatching { origin(host) }.isFailure)
        assertEquals(host, origin(host, true))
        for (ip in listOf("127.0.0.1", "172.32.0.1", "192.168.001.2", "10.1.1.256",
            "host.example", "10.1.2.3@evil.example", "10.1.2.3/path", "169.254.1.1")) {
            assertTrue(runCatching { origin("http://$ip", true) }.isFailure)
        }
        val vault = MemoryVault()
        val api = FakeApi().apply {
            exchanged = Tokens("old", "refresh", 60)
            refreshed = Tokens("new", "rotated", 300)
        }
        var now = 0L
        val account = Account(vault, api) { now }
        account.connect(Login(host, "test://callback", now), "code")
        now = 61_000L
        assertEquals("new", account.accessToken())
        assertNull(vault.value)
        assertTrue(account.signOut())
        assertNull(account.accessToken())
    }

    private val server = "https://ha.example"

    @Test
    fun connectPersistsRefreshAndReturnsUnexpiredAccessToken() {
        val vault = MemoryVault()
        val api = FakeApi().apply { exchanged = Tokens("access-1", "refresh-1", 120) }
        val account = Account(vault, api) { 1_000L }
        val login = login()

        account.connect(login, "auth-code")

        assertEquals("access-1", account.accessToken())
        assertEquals("$server\nrefresh-1", vault.value)
        assertEquals(server, account.server)
        assertEquals(listOf(Triple(server, "auth-code", login.verifier)), api.exchanges)
    }

    @Test
    fun expiredAccessTokenRefreshesAndPersistsRotatedCredential() {
        var now = 1_000L
        val vault = MemoryVault()
        val api = FakeApi().apply {
            exchanged = Tokens("old-access", "old-refresh", 120)
            refreshed = Tokens("new-access", "new-refresh", 300)
        }
        val account = Account(vault, api) { now }
        account.connect(login(), "code")
        now += 90_001L

        assertEquals("new-access", account.accessToken())
        assertEquals("$server\nnew-refresh", vault.value)
        assertEquals(listOf(server to "old-refresh"), api.refreshes)
    }

    @Test
    fun coldRestartLoadsPersistedRefreshCredential() {
        val vault = MemoryVault("$server\npersisted-refresh")
        val api = FakeApi().apply { refreshed = Tokens("restored-access", "rotated-refresh", 300) }
        val account = Account(vault, api) { 10_000L }

        assertEquals("restored-access", account.accessToken())
        assertEquals(server, account.server)
        assertEquals("$server\nrotated-refresh", vault.value)
        assertEquals(listOf(server to "persisted-refresh"), api.refreshes)
    }

    @Test
    fun revocationClearsCredentialAndAccount() {
        val vault = MemoryVault("$server\nrevoked-refresh")
        val api = FakeApi().apply { refreshFailure = Revoked() }
        val account = Account(vault, api) { 10_000L }

        try {
            account.accessToken()
            throw AssertionError("Expected Revoked")
        } catch (_: Revoked) {
            // Expected: revoked credentials are removed before the exception escapes.
        }

        assertNull(vault.value)
        assertNull(account.server)
        assertEquals(1, vault.clears)
    }

    @Test
    fun signOutClearsLocalCredentialsEvenWhenRemoteRevokeFails() {
        val vault = MemoryVault("$server\nrefresh")
        val api = FakeApi().apply { revokeFailure = IllegalStateException("synthetic failure") }
        val account = Account(vault, api) { 10_000L }
        account.connect(login(), "code")

        assertFalse(account.signOut())
        assertNull(vault.value)
        assertNull(account.server)
        assertEquals(listOf(server to "refresh"), api.revocations)
        assertEquals(1, vault.clears)
    }

    @Test
    fun signOutWithoutSavedCredentialSucceedsAndClears() {
        val vault = MemoryVault()
        val account = Account(vault, FakeApi()) { 10_000L }

        assertTrue(account.signOut())
        assertEquals(1, vault.clears)
    }

    @Test
    fun invalidSavedServerUrlIsRejectedBeforeRefresh() {
        val vault = MemoryVault("http://ha.example\nrefresh")
        val api = FakeApi()
        val account = Account(vault, api) { 10_000L }

        try {
            account.accessToken()
            throw AssertionError("Expected invalid server URL")
        } catch (_: IllegalArgumentException) {
            // The account validates persisted server origins before making a request.
        }
        assertTrue(api.refreshes.isEmpty())
    }

    private fun login() = Login(server, "rocks.midas.gloed://auth/callback", 0L)

    private class MemoryVault(var value: String? = null) : Vault {
        var clears = 0
        override fun read(): String? = value
        override fun write(value: String) { this.value = value }
        override fun clear() { value = null; clears++ }
    }

    private class FakeApi : TokenApi {
        var exchanged = Tokens("access", "refresh", 120)
        var refreshed = Tokens("refreshed-access", "refreshed-refresh", 120)
        var refreshFailure: Exception? = null
        var revokeFailure: Exception? = null
        val exchanges = mutableListOf<Triple<String, String, String>>()
        val refreshes = mutableListOf<Pair<String, String>>()
        val revocations = mutableListOf<Pair<String, String>>()
        override fun exchange(server: String, code: String, verifier: String): Tokens {
            exchanges += Triple(server, code, verifier)
            return exchanged
        }
        override fun refresh(server: String, refreshToken: String): Tokens {
            refreshes += server to refreshToken
            refreshFailure?.let { throw it }
            return refreshed
        }
        override fun revoke(server: String, refreshToken: String) {
            revocations += server to refreshToken
            revokeFailure?.let { throw it }
        }
    }
}

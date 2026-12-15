package rocks.midas.gloed.auth

internal interface Vault {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

internal class Tokens(val access: String, val refresh: String, val lifetimeSeconds: Long)
internal class Revoked : Exception()

internal interface TokenApi {
    fun exchange(server: String, code: String, verifier: String): Tokens
    fun refresh(server: String, refreshToken: String): Tokens
    fun revoke(server: String, refreshToken: String)
}

/** Called serially on an IO dispatcher. Only the server and refresh credential survive process death. */
internal class Account(
    private val vault: Vault,
    private val api: TokenApi,
    private val clock: () -> Long,
) {
    private var current: Tokens? = null
    private var expiresAt = 0L
    var server: String? = null
        private set

    @Synchronized
    fun connect(login: Login, code: String) {
        remember(login.server, api.exchange(login.server, code, login.verifier))
    }

    private fun remember(host: String, tokens: Tokens) {
        require(tokens.refresh.isNotBlank() && tokens.access.isNotBlank())
        require(tokens.lifetimeSeconds in 1..31_536_000L)
        if (current?.refresh != tokens.refresh || server != host) {
            if (host.startsWith("https://")) vault.write(host + "\n" + tokens.refresh)
        }
        server = host
        current = tokens
        expiresAt = clock() + tokens.lifetimeSeconds * 1000
    }

    @Synchronized
    fun accessToken(): String? {
        current?.let { if (clock() < expiresAt - 30_000) return it.access }
        val record = localRecord() ?: return null
        val host = origin(record.substringBefore('\n'), allowLan = server?.startsWith("http://") == true)
        val refresh = record.substringAfter('\n', "")
        require(refresh.isNotBlank())
        try {
            remember(host, api.refresh(host, refresh))
        } catch (e: Revoked) {
            forget()
            throw e
        }
        return current?.access
    }

    private fun localRecord(): String? =
        if (server?.startsWith("http://") == true) "$server\n${requireNotNull(current).refresh}"
        else vault.read()

    private fun forget() {
        current = null
        server = null
        vault.clear()
    }

    @Synchronized
    fun signOut(): Boolean {
        val lan = server?.startsWith("http://") == true
        val record = try {
            localRecord()
        } finally {
            forget()
        } ?: return true
        return runCatching {
            api.revoke(origin(record.substringBefore('\n'), allowLan = lan), record.substringAfter('\n'))
        }.isSuccess
    }
}

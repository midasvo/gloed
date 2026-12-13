package rocks.midas.gloed.auth

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rocks.midas.gloed.R

internal data class AccountUi(
    val server: String? = null,
    val lamps: List<Lamp> = emptyList(),
    val busy: Boolean = false,
    val waiting: Boolean = false,
    val retry: Boolean = false,
    val message: Int? = null,
)

internal class AccountModel(app: Application) : AndroidViewModel(app) {
    private val callback = "${app.packageName}://auth/callback"
    private val account by lazy {
        Account(AndroidVault(app), HaTokenApi(), SystemClock::elapsedRealtime)
    }
    private var pending: Login? = null
    private val ui = MutableStateFlow(AccountUi())
    val state = ui.asStateFlow()

    init { restore() }

    private fun snapshot(change: Command? = null): AccountUi {
        val token = account.accessToken() ?: return AccountUi()
        val host = requireNotNull(account.server)
        return AccountUi(server = host, lamps = loadLights(host, token, change))
    }

    fun send(command: Command) {
        if (command.lamp.available && command.lamp in ui.value.lamps) work {
            try {
                snapshot(command)
            } catch (e: Revoked) {
                throw e
            } catch (_: java.io.IOException) {
                snapshot().copy(message = R.string.command_failed)
            } catch (_: IllegalStateException) {
                snapshot().copy(message = R.string.command_failed)
            }
        }
    }

    fun restore() {
        if (ui.value.busy || pending != null) return
        work {
            snapshot()
        }
    }

    fun begin(input: String, lan: Boolean): String? {
        if (ui.value.busy || ui.value.server != null || ui.value.retry) return null
        val server = try {
            origin(input, lan && rocks.midas.gloed.BuildConfig.BUILD_TYPE == "beta")
        } catch (_: IllegalArgumentException) {
            ui.value = AccountUi(message = R.string.invalid_server)
            return null
        }
        val login = Login(server, callback, SystemClock.elapsedRealtime())
        pending = login
        ui.value = AccountUi(waiting = true)
        return login.authorizationUrl()
    }

    fun cancel(message: Int? = null) {
        if (pending == null) {
            ui.value = ui.value.copy(message = null)
            return
        }
        pending = null
        ui.value = AccountUi(message = message)
    }

    fun complete(url: String) {
        val login = pending ?: return
        val code = try {
            login.codeFrom(url, SystemClock.elapsedRealtime())
        } catch (_: IllegalArgumentException) {
            cancel(R.string.invalid_callback)
            return
        }
        pending = null
        work {
            account.connect(login, code)
            snapshot()
        }
    }

    fun signOut() = work {
        if (account.signOut()) AccountUi() else AccountUi(message = R.string.revoke_failed)
    }

    private fun work(block: () -> AccountUi) {
        if (ui.value.busy) return
        ui.value = ui.value.copy(busy = true, message = null)
        viewModelScope.launch {
            ui.value = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Revoked) {
                AccountUi(message = R.string.expired)
            } catch (_: Exception) {
                AccountUi(retry = true, message = R.string.connection_failed)
            }
        }
    }
}

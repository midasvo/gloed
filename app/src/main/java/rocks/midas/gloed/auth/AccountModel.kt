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
    val profile: String? = null,
    val layout: Layout = Layout(),
    val dashboardLoaded: Boolean = false,
    val targets: Map<Preset, Set<String>> = emptyMap(),
    val failed: List<String> = emptyList(),
    val names: Map<String, String> = emptyMap(),
    val live: Boolean = false,
    val busy: Boolean = false,
    val waiting: Boolean = false,
    val retry: Boolean = false,
    val message: Int? = null,
)

internal class AccountModel(app: Application) : AndroidViewModel(app) {
    private val callback = "${app.packageName}://auth/callback"
    private val quick = Quick.get(app)
    private val account get() = quick.account
    private val preferences = app.getSharedPreferences("layouts", 0)

    fun customize(id: String, tile: TileOptions, first: Boolean) {
        val state = ui.value
        val profile = state.profile ?: return
        if (state.lamps.none { it.id == id }) return
        val layout = state.layout.change(id, tile, first)
        preferences.edit().putString(profile, layout.encode()).apply()
        ui.value = state.copy(layout = layout)
    }

    private var pending: Login? = null
    private val ui = MutableStateFlow(AccountUi())
    val state = ui.asStateFlow()

    init {
        viewModelScope.launch {
            var lastLayout: Layout? = null
            state.collect { current ->
                if (current.profile != null && !current.busy && (current.live || current.layout != lastLayout)) {
                    lastLayout = current.layout
                    quick.sync(current)
                    withContext(Dispatchers.IO) {
                        rocks.midas.gloed.LightWidget.update(app, if (current.live) current.lamps else emptyList())
                    }
                }
            }
        }
        restore()
    }

    private var stream: kotlinx.coroutines.Job? = null
    private var visible = false

    fun foreground(active: Boolean) {
        visible = active
        if (!active) {
            stream?.cancel()
            stream = null
            ui.value = ui.value.copy(live = false)
        } else watch()
    }

    private fun watch() {
        val host = ui.value.server ?: return
        if (!visible || stream?.isActive == true) return
        stream = viewModelScope.launch {
            var backoff = 1000L
            while (ui.value.server == host) {
                try {
                    val token = withContext(Dispatchers.IO) { account.accessToken() } ?: return@launch
                    liveLights(host, token).collect { update ->
                        if (ui.value.server == host) {
                            ui.value = when (update) {
                                is Feed.Profile -> {
                                    val profile = layoutKey(host, update.id)
                                    val layout = Layout.decode(preferences.getString(profile, null))
                                    ui.value.copy(profile = profile, layout = layout)
                                }
                                is Feed.States -> ui.value.copy(lamps = update.lamps, live = true)
                                is Feed.Names -> ui.value.copy(dashboardLoaded = true, names = update.labels, targets = update.targets)
                            }
                            backoff = 1000L
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Revoked) {
                    quick.forget()
                    ui.value = AccountUi(message = R.string.expired)
                    return@launch
                } catch (_: Exception) {
                    // A fresh subscription always obtains a new snapshot, never replays commands.
                }
                ui.value = ui.value.copy(live = false)
                kotlinx.coroutines.delay(backoff)
                backoff = (backoff * 2).coerceAtMost(30_000L)
            }
        }
    }

    private fun snapshot(change: Command? = null): AccountUi {
        val token = account.accessToken() ?: return AccountUi()
        val host = requireNotNull(account.server)
        return AccountUi(server = host, lamps = loadLights(host, token, change))
    }

    fun remembered(preset: Preset): Set<String>? {
        val state = ui.value
        val profile = state.profile ?: return null
        return preferences.getStringSet("$profile-${preset.name}", null) ?: state.targets[preset]
    }

    fun applyPreset(preset: Preset, ids: Set<String>) {
        val state = ui.value
        val profile = state.profile ?: return
        val host = state.server ?: return
        if (!state.live || state.busy) return
        val commands = preset.commands(state.lamps, state.layout, ids)
        if (commands.isEmpty()) return
        if (preset != Preset.OFF) {
            val saved = savedTargets(remembered(preset).orEmpty(), ids, state)
            preferences.edit().putStringSet("$profile-${preset.name}", saved).apply()
        }
        work {
            val token = requireNotNull(account.accessToken())
            val failed = executePreset(commands) { postLight(host, token, it) }
            val names = state.layout.arrange(state.lamps, state.names)
                .filter { it.id in failed }.map { it.name }
            val current = try {
                snapshot()
            } catch (_: java.io.IOException) {
                return@work state.copy(message = R.string.readback_failed, failed = names)
            }
            current.copy(failed = names)
        }
    }

    fun dismissFailures() { ui.value = ui.value.copy(failed = emptyList()) }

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
            quick.forget()
            account.connect(login, code)
            snapshot()
        }
    }

    fun signOut() = work {
        quick.forget()
        if (account.signOut()) AccountUi() else AccountUi(message = R.string.revoke_failed)
    }

    private fun work(block: () -> AccountUi) {
        if (ui.value.busy) return
        val before = ui.value
        ui.value = ui.value.copy(busy = true, message = null)
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Revoked) {
                quick.forget()
                AccountUi(message = R.string.expired)
            } catch (_: Exception) {
                AccountUi(retry = true, message = R.string.connection_failed)
            }
            if (result.server == null) {
                stream?.cancel()
                stream = null
                ui.value = result
            } else {
                val latest = ui.value
                val changed = latest.lamps !== before.lamps && latest.live
                ui.value = result.copy(dashboardLoaded = latest.dashboardLoaded, targets = latest.targets, profile = latest.profile, layout = latest.layout, names = latest.names, live = latest.live, lamps = if (changed) latest.lamps else result.lamps)
                watch()
            }
        }
    }
}

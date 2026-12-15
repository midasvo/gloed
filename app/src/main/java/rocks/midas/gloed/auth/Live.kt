package rocks.midas.gloed.auth

import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.*
import org.json.JSONObject

private val client by lazy {
    OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .proxy(Proxy.NO_PROXY).pingInterval(20, TimeUnit.SECONDS).build()
}

// Subscribe first. Keep intervening events until the initial snapshot arrives.
internal class LiveLights {
    private val current = mutableMapOf<String, Lamp>()
    private val early = mutableMapOf<String, Lamp?>()
    @Volatile private var ready = false
    val initialized get() = ready

    fun accept(packet: JSONObject): List<Lamp>? {
        when (packet.optString("type")) {
            "result" -> {
                if (packet.optInt("id") != 2 || ready) return null
                check(packet.getBoolean("success"))
                lamps(packet.getJSONArray("result").toString()).associateByTo(current) { it.id }
                early.forEach { (id, lamp) -> apply(id, lamp) }
                early.clear()
                ready = true
            }
            "event" -> {
                if (packet.optInt("id") != 1) return null
                val data = packet.getJSONObject("event").getJSONObject("data")
                val id = data.getString("entity_id")
                if (!id.startsWith("light.")) return null
                check(data.has("new_state"))
                val lamp = if (data.isNull("new_state")) null else {
                    lamps("[${data.getJSONObject("new_state")}]").single().also { check(it.id == id) }
                }
                if (!ready) {
                    early[id] = lamp
                    return null
                }
                apply(id, lamp)
            }
            else -> return null
        }
        return current.values.sortedBy { it.name.lowercase() }
    }

    private fun apply(id: String, lamp: Lamp?) {
        if (lamp == null) current.remove(id) else current[id] = lamp
    }
}

internal sealed interface Feed {
    data class States(val lamps: List<Lamp>) : Feed
    data class Profile(val id: String) : Feed
    data class Names(val labels: Map<String, String>, val targets: Map<Preset, Set<String>>) : Feed
}

internal fun liveLights(host: String, token: String) = callbackFlow<Feed> {
    require(origin(host, allowLan = true) == host)
    val updates = LiveLights()
    val socket = client.newWebSocket(Request.Builder().url("$host/api/websocket").build(),
        object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val packet = JSONObject(text)
                    when (packet.getString("type")) {
                        "auth_required" -> webSocket.send(JSONObject().put("type", "auth").put("access_token", token).toString())
                        "auth_invalid" -> close()
                        "auth_ok" -> webSocket.send("""{"id":1,"type":"subscribe_events","event_type":"state_changed"}""")
                        "result" -> if (packet.optInt("id") == 1) {
                            check(packet.getBoolean("success"))
                            webSocket.send("""{"id":2,"type":"get_states"}""")
                            webSocket.send("""{"id":3,"type":"lovelace/dashboards/list"}""")
                            webSocket.send("""{"id":4,"type":"auth/current_user"}""")
                        } else if (packet.optInt("id") == 4) {
                            val user = packet.optJSONObject("result")?.opt("id") as? String
                            if (!user.isNullOrBlank() && trySend(Feed.Profile(user)).isFailure) close()
                        } else if (packet.optInt("id") == 3) {
                            val path = packet.optJSONArray("result")?.let(::dashboardPath)
                            webSocket.send(JSONObject().put("id", 5).put("type", "lovelace/config")
                                .put("url_path", path).toString())
                        } else if (packet.optInt("id") == 5) {
                            val targets = mutableMapOf<Preset, Set<String>>()
                            val labels = packet.optJSONObject("result")?.let { dashboardNames(it, targets) }.orEmpty()
                            if (trySend(Feed.Names(labels, targets)).isFailure) close()
                        } else updates.accept(packet)?.let { if (trySend(Feed.States(it)).isFailure) close() }
                        "event" -> updates.accept(packet)?.let { if (trySend(Feed.States(it)).isFailure) close() }
                    }
                } catch (_: Exception) {
                    close()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { close() }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { close() }
        })
    val timeout = launch {
        delay(25_000)
        if (!updates.initialized) close()
    }
    awaitClose { timeout.cancel(); socket.cancel() }
}

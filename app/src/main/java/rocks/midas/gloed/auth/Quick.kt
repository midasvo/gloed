package rocks.midas.gloed.auth

import android.content.Context
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class Favourite(val key: String, val id: String, val name: String, val dim: Boolean)

internal fun favourites(previous: List<Favourite>, state: AccountUi): List<Favourite> =
    state.layout.arrange(state.lamps, state.names).filter { state.layout[it.id].pinned }.map { lamp ->
        val key = previous.find { it.id == lamp.id }?.key ?: UUID.randomUUID().toString()
        Favourite(key, lamp.id, lamp.name, lamp.dimmable || (!lamp.available && previous.any { it.key == key && it.dim }))
    }

internal fun quickCommand(target: Favourite, key: String, power: Boolean, percent: Int?): Command {
    require(target.key == key && (percent == null || target.dim && percent in 1..100 && power))
    return Command(Lamp(target.id, target.name, if (power) "off" else "on", target.dim, null, null, null), percent = percent, power = power)
}

// The service, widget and activity share one token refresh lock in the default process.
internal class Quick private constructor(private val context: Context) {
    private val store = context.getSharedPreferences("quick", 0)
    val account by lazy { Account(AndroidVault(context), HaTokenApi(), SystemClock::elapsedRealtime) }
    private var profile = store.getString("profile", null)
    private var items = runCatching {
        val array = JSONArray(store.getString("items", "[]"))
        List(array.length()) {
            val obj = array.getJSONObject(it)
            Favourite(obj.getString("key"), obj.getString("id"), obj.getString("name"), obj.getBoolean("dim"))
        }
    }.getOrDefault(emptyList())

    @Synchronized fun list() = items
    @Synchronized fun unlocked() = store.getBoolean("allowLocked", false)
    @Synchronized fun allowLocked(value: Boolean) { store.edit().putBoolean("allowLocked", value).apply() }

    @Synchronized fun forget() {
        profile = null
        items = emptyList()
        store.edit().clear().commit()
        rocks.midas.gloed.LightWidget.update(context, emptyList())
    }

    @Synchronized fun sync(state: AccountUi) {
        val next = state.profile ?: return
        val updated = favourites(if (profile == next) items else emptyList(), state)
        if (profile == next && updated == items) return
        if (profile != next) store.edit().clear().apply()
        profile = next
        items = updated
        if (state.server?.startsWith("https://") == true) {
            val array = JSONArray()
            updated.forEach {
                array.put(JSONObject().put("key", it.key).put("id", it.id).put("name", it.name).put("dim", it.dim))
            }
            store.edit().putString("profile", next).putString("items", array.toString()).apply()
        }
    }

    private fun access(): Pair<String, String> {
        val token = try {
            account.accessToken()
        } catch (e: Revoked) {
            forget()
            throw e
        }
        if (token == null) {
            forget()
            error("Signed out")
        }
        return requireNotNull(account.server) to token
    }

    fun read(key: String): Lamp {
        val (host, token) = access()
        val target = requireNotNull(list().find { it.key == key })
        require(Regex("light[.][a-z0-9_]+").matches(target.id))
        val get = connection(host, "/api/states/${target.id}")
        return try {
            get.connectTimeout = 2000
            get.readTimeout = 2000
            get.setRequestProperty("Authorization", "Bearer $token")
            check(get.responseCode == 200)
            val payload = get.inputStream.bufferedReader().use { reader ->
                buildString {
                    val buffer = CharArray(2048)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        check(length + count <= 512 * 1024)
                        append(buffer, 0, count)
                    }
                }
            }
            lamps("[$payload]").single { it.id == target.id }.copy(name = target.name)
        } finally {
            get.disconnect()
        }
    }

    fun send(key: String, power: Boolean, level: Int?, started: Long) {
        val (host, token) = access()
        val target = requireNotNull(list().find { it.key == key })
        check(SystemClock.elapsedRealtime() - started in 0..4000)
        postLight(host, token, quickCommand(target, key, power, level), 2200)
    }

    companion object {
        @Volatile private var instance: Quick? = null
        fun get(context: Context): Quick = instance ?: synchronized(this) {
            instance ?: Quick(context.applicationContext).also { instance = it }
        }
    }
}

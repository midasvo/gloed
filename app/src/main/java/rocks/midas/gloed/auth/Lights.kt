package rocks.midas.gloed.auth

import org.json.JSONArray
import org.json.JSONObject

internal data class Lamp(val id: String, val name: String, val state: String) {
    val available get() = state == "on" || state == "off"
}

private val lightId = Regex("""light[.][a-z0-9_]+""")

internal fun lamps(payload: String): List<Lamp> {
    val states = JSONArray(payload)
    return buildList {
        for (i in 0 until states.length()) {
            val item = states.optJSONObject(i) ?: continue
            val id = item.optString("entity_id")
            if (!lightId.matches(id)) continue
            val name = item.optJSONObject("attributes")?.optString("friendly_name").orEmpty()
            add(Lamp(id, name.ifBlank { id }, item.optString("state")))
        }
    }.sortedBy { it.name.lowercase() }
}

internal fun loadLights(host: String, token: String, change: Lamp? = null): List<Lamp> {
    if (change != null) {
        require(change.available && lightId.matches(change.id))
        val action = if (change.state == "on") "turn_off" else "turn_on"
        val post = connection(host, "/api/services/light/$action")
        try {
            post.requestMethod = "POST"
            post.setRequestProperty("Authorization", "Bearer $token")
            post.setRequestProperty("Content-Type", "application/json")
            post.doOutput = true
            val body = JSONObject().put("entity_id", change.id).toString().toByteArray()
            post.setFixedLengthStreamingMode(body.size)
            post.outputStream.use { it.write(body) }
            check(post.responseCode in 200..299)
        } finally {
            post.disconnect()
        }
    }
    val get = connection(host, "/api/states")
    try {
        get.setRequestProperty("Authorization", "Bearer $token")
        check(get.responseCode == 200)
        val data = get.inputStream.bufferedReader().use { reader ->
            buildString {
                val buf = CharArray(8192)
                while (true) {
                    val n = reader.read(buf)
                    if (n < 0) break
                    check(length + n <= 12 * 1024 * 1024)
                    append(buf, 0, n)
                }
            }
        }
        return lamps(data)
    } finally {
        get.disconnect()
    }
}

package rocks.midas.gloed.auth

import org.json.JSONArray
import org.json.JSONObject

internal data class Lamp(
    val id: String, val name: String, val state: String,
    val dimmable: Boolean, val percent: Int?, val range: IntRange?, val kelvin: Int?,
) {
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
            val attr = item.optJSONObject("attributes") ?: JSONObject()
            val modes = attr.optJSONArray("supported_color_modes") ?: JSONArray()
            val supported = (0 until modes.length()).map { modes.optString(it) }
            val dim = supported.any { it in setOf("brightness", "color_temp", "hs", "xy", "rgb", "rgbw", "rgbww", "white") }
            val low = attr.optInt("min_color_temp_kelvin")
            val high = attr.optInt("max_color_temp_kelvin")
            val range = if ("color_temp" in supported && low in 1 until high) low..high else null
            val percent = attr.optInt("brightness").takeIf { it in 1..255 }
                ?.let { ((it * 100 + 127) / 255).coerceAtLeast(1) }
            val kelvin = attr.optInt("color_temp_kelvin").takeIf { it > 0 && range != null }?.coerceIn(range ?: 1..1)
            add(Lamp(id, name.ifBlank { id }, item.optString("state"), dim, percent, range, kelvin))
        }
    }.sortedBy { it.name.lowercase() }
}

internal data class Command(val lamp: Lamp, val percent: Int? = null, val kelvin: Int? = null, val power: Boolean? = null) {
    val action get() = if (power ?: (lamp.state != "on" || percent != null || kelvin != null)) "turn_on" else "turn_off"
    fun body(): JSONObject {
        require(lamp.available && lightId.matches(lamp.id))
        return JSONObject().put("entity_id", lamp.id).apply {
            percent?.let {
                require(lamp.dimmable)
                put("brightness_pct", it.coerceIn(1, 100))
            }
            kelvin?.let { put("color_temp_kelvin", it.coerceIn(requireNotNull(lamp.range))) }
        }
    }
}

internal fun loadLights(host: String, token: String, change: Command? = null): List<Lamp> {
    if (change != null) postLight(host, token, change)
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

internal fun postLight(host: String, token: String, change: Command, timeout: Int = 12_000) {
    val action = change.action
    val post = connection(host, "/api/services/light/$action")
    try {
        post.connectTimeout = timeout
        post.readTimeout = timeout
        post.requestMethod = "POST"
        post.setRequestProperty("Authorization", "Bearer $token")
        post.setRequestProperty("Content-Type", "application/json")
        post.doOutput = true
        val body = change.body().toString().toByteArray()
        post.setFixedLengthStreamingMode(body.size)
        post.outputStream.use { it.write(body) }
        check(post.responseCode in 200..299)
    } finally {
        post.disconnect()
    }
}

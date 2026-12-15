package rocks.midas.gloed.auth

import java.security.MessageDigest
import org.json.JSONObject

internal data class TileOptions(
    val alias: String = "",
    val group: String = "",
    val pinned: Boolean = false,
    val hidden: Boolean = false,
    val priority: Long = 0,
)

internal data class Layout(val options: Map<String, TileOptions> = emptyMap()) {
    operator fun get(id: String) = options[id] ?: TileOptions()

    fun change(id: String, tile: TileOptions, first: Boolean): Layout {
        val updated = tile.copy(alias = tile.alias.trim(), group = tile.group.trim(),
            priority = if (first) (options.values.maxOfOrNull { it.priority } ?: 0) + 1 else tile.priority)
        return Layout(if (updated == TileOptions()) options - id else options + (id to updated))
    }

    fun arrange(lamps: List<Lamp>, names: Map<String, String>, includeHidden: Boolean = false): List<Lamp> {
        val aliases = options.filterValues { it.alias.isNotBlank() }.mapValues { it.value.alias }
        return namedLights(lamps.filter { includeHidden || !get(it.id).hidden }, names + aliases)
            .sortedWith(compareBy<Lamp> { get(it.id).hidden }
                .thenByDescending { get(it.id).pinned }
                .thenByDescending { get(it.id).priority })
    }

    fun encode(): String = JSONObject().apply {
        options.forEach { (id, tile) ->
            put(id, JSONObject().put("alias", tile.alias).put("group", tile.group)
                .put("pinned", tile.pinned).put("hidden", tile.hidden).put("priority", tile.priority))
        }
    }.toString()

    companion object {
        fun decode(raw: String?): Layout {
            val obj = raw?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return Layout()
            return Layout(buildMap {
                for (id in obj.keys()) {
                    val tile = obj.optJSONObject(id) ?: continue
                    put(id, TileOptions(tile.optString("alias"), tile.optString("group"),
                        tile.optBoolean("pinned"), tile.optBoolean("hidden"), tile.optLong("priority")))
                }
            })
        }
    }
}

internal fun layoutKey(server: String, user: String) =
    MessageDigest.getInstance("SHA-256").digest("$server\n$user".toByteArray())
        .joinToString("") { "%02x".format(it) }

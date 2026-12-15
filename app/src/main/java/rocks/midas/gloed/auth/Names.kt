package rocks.midas.gloed.auth

import org.json.JSONArray
import org.json.JSONObject

/** Prefer a Mushroom dashboard, otherwise use the only custom dashboard or Overview. */
internal fun dashboardPath(items: JSONArray): String? {
    val dashboards = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
        .filter { it.optString("url_path").let { path -> path.isNotBlank() && path != "lovelace" } }
    val chosen = dashboards.firstOrNull {
        it.optString("title").equals("Mushroom", true) ||
            it.optString("url_path").substringAfterLast('-').equals("mushroom", true)
    } ?: dashboards.singleOrNull()
    return chosen?.optString("url_path")
}

// Follow presentation containers only. Never traverse service targets or execute templates.
internal fun dashboardNames(config: JSONObject, targets: MutableMap<Preset, Set<String>> = mutableMapOf()): Map<String, String> {
    val names = linkedMapOf<String, String>()
    fun visit(node: Any?, depth: Int) {
        if (depth > 24) return
        when (node) {
            is JSONArray -> for (i in 0 until node.length()) visit(node.opt(i), depth + 1)
            is JSONObject -> {
                val id = node.optString("entity")
                val label = (node.opt("name") as? String)?.trim().orEmpty()
                val preset = when (label.lowercase()) {
                    "film" -> Preset.FILM
                    "gezellig" -> Preset.COSY
                    "alles uit" -> Preset.OFF
                    else -> null
                }
                if (preset != null) {
                    val tap = node.optJSONObject("tap_action")
                    val action = if (preset == Preset.OFF) "light.turn_off" else "light.turn_on"
                    if (tap?.optString("perform_action") == action) {
                        val raw = tap.optJSONObject("target")?.opt("entity_id")
                        val ids = when (raw) {
                            is String -> listOf(raw)
                            is JSONArray -> (0 until raw.length()).map { raw.optString(it) }
                            else -> emptyList()
                        }.filter { it.startsWith("light.") }.toSet()
                        if (ids.isNotEmpty()) targets.putIfAbsent(preset, ids)
                    }
                }
                if (id.startsWith("light.") && label.length in 1..80 &&
                    !label.contains("{{") && !label.contains("[[") && !label.contains("{%")) {
                    names.putIfAbsent(id, label)
                }
                for (key in listOf("views", "sections", "cards", "card", "entities", "badges")) {
                    visit(node.opt(key), depth + 1)
                }
            }
        }
    }
    visit(config, 0)
    return names
}

private fun Lamp.readable(): String {
    val raw = name.ifBlank { id }.removePrefix("light.")
    if ('_' !in raw && name != id) return raw
    return raw.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }.ifBlank { id }
}

internal fun namedLights(lamps: List<Lamp>, names: Map<String, String>): List<Lamp> {
    val labels = lamps.associate { it.id to (names[it.id] ?: it.readable()) }
    val counts = labels.values.groupingBy { it.lowercase() }.eachCount()
    val taken = mutableSetOf<String>()
    return lamps.sortedBy { it.id }.map { lamp ->
        val label = labels.getValue(lamp.id)
        val base = if (counts.getValue(label.lowercase()) > 1) {
            val suffix = lamp.readable().takeUnless { it.equals(label, true) } ?: lamp.id.removePrefix("light.").replace('_', ' ')
            "$label · $suffix"
        } else label
        var unique = base
        var n = 2
        while (!taken.add(unique.lowercase())) unique = "$base (${n++})"
        lamp.copy(name = unique)
    }.sortedBy { it.name.lowercase() }
}

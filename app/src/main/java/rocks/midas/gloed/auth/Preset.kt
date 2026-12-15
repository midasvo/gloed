package rocks.midas.gloed.auth

internal enum class Preset(val percent: Int?, val kelvin: Int?) {
    COSY(45, 2700), FILM(15, 2300), BRIGHT(100, Int.MAX_VALUE), OFF(null, null);

    fun commands(lamps: List<Lamp>, layout: Layout, ids: Set<String>): List<Command> =
        lamps.filter { it.id in ids && it.available && !layout[it.id].hidden }
            .distinctBy { it.id }
            .filter { this != OFF || it.state == "on" }
            .map { lamp ->
                Command(lamp, percent.takeIf { lamp.dimmable },
                    lamp.range?.let { kelvin?.coerceIn(it) }, power = this != OFF)
            }
}

internal fun executePreset(commands: List<Command>, post: (Command) -> Unit): Set<String> =
    buildSet {
        for (command in commands) {
            try {
                post(command)
            } catch (_: java.io.IOException) {
                add(command.lamp.id)
            } catch (_: IllegalStateException) {
                add(command.lamp.id)
            }
        }
    }

/** Preserve temporarily unreachable selections without targeting them in this request. */
internal fun savedTargets(previous: Set<String>, selected: Set<String>, state: AccountUi): Set<String> =
    selected + state.lamps.filter { !it.available && it.id in previous && !state.layout[it.id].hidden }
        .map { it.id }

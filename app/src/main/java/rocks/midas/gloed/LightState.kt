package rocks.midas.gloed

/** Current state of the demo light. */
data class LightState(
    val on: Boolean = true,
    val brightness: Int = 65,
    val kelvin: Int = 2700,
)

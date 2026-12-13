package nl.midasvo.gloed.demo

/** Current state of the demo light. */
data class LightState(
    val on: Boolean = true,
    val brightness: Int = 65,
    val kelvin: Int = 2700,
)

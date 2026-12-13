package nl.midasvo.gloed.demo

/** Synchronous boundary for the local demo light. */
interface DemoLight {
    fun state(): LightState
    fun toggle(): LightState
    fun setBrightness(percent: Int): LightState
    fun setKelvin(kelvin: Int): LightState
}

/** In-memory light used by the demo and its ViewModel. */
class FakeDemoLight(initialState: LightState = LightState()) : DemoLight {
    private var currentState = initialState

    override fun state(): LightState = currentState

    override fun toggle(): LightState {
        currentState = currentState.copy(on = !currentState.on)
        return currentState
    }

    override fun setBrightness(percent: Int): LightState {
        currentState = currentState.copy(on = true, brightness = percent.coerceIn(1, 100))
        return currentState
    }

    override fun setKelvin(kelvin: Int): LightState {
        currentState = currentState.copy(on = true, kelvin = kelvin.coerceIn(2200, 6500))
        return currentState
    }
}

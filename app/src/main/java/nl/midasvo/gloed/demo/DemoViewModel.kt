package nl.midasvo.gloed.demo

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DemoViewModel(
    private val light: DemoLight = FakeDemoLight(),
) : ViewModel() {
    private val _state = MutableStateFlow(light.state())
    val state: StateFlow<LightState> = _state.asStateFlow()

    fun toggle() {
        _state.value = light.toggle()
    }

    fun setBrightness(percent: Int) {
        _state.value = light.setBrightness(percent)
    }

    fun setKelvin(kelvin: Int) {
        _state.value = light.setKelvin(kelvin)
    }
}

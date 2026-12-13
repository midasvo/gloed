package nl.midasvo.gloed.demo

import org.junit.Assert.assertEquals
import org.junit.Test

class DemoViewModelTest {
    @Test
    fun defaultsToWarmLightAtSixtyFivePercent() {
        val viewModel = DemoViewModel()

        assertEquals(LightState(on = true, brightness = 65, kelvin = 2700), viewModel.state.value)
    }

    @Test
    fun togglePreservesBrightnessAndColourWhenTurningOffAndOn() {
        val viewModel = DemoViewModel()
        viewModel.setBrightness(42)
        viewModel.setKelvin(3200)

        viewModel.toggle()
        assertEquals(LightState(on = false, brightness = 42, kelvin = 3200), viewModel.state.value)

        viewModel.toggle()
        assertEquals(LightState(on = true, brightness = 42, kelvin = 3200), viewModel.state.value)
    }

    @Test
    fun changingBrightnessTurnsLightOnAndClampsValue() {
        val viewModel = DemoViewModel()
        viewModel.toggle()

        viewModel.setBrightness(120)
        assertEquals(LightState(on = true, brightness = 100, kelvin = 2700), viewModel.state.value)

        viewModel.setBrightness(0)
        assertEquals(1, viewModel.state.value.brightness)
    }

    @Test
    fun changingKelvinTurnsLightOnAndClampsValue() {
        val viewModel = DemoViewModel()
        viewModel.toggle()

        viewModel.setKelvin(7000)
        assertEquals(LightState(on = true, brightness = 65, kelvin = 6500), viewModel.state.value)

        viewModel.setKelvin(1000)
        assertEquals(2200, viewModel.state.value.kelvin)
    }
}

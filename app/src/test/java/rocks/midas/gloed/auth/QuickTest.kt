package rocks.midas.gloed.auth

import org.junit.Assert.*
import org.junit.Test

class QuickTest {
    private val lamp = Lamp("light.test", "Test", "on", true, 30, null, null)
    private val layout = Layout().change(lamp.id, TileOptions(pinned = true), false)
    private val state = AccountUi(lamps = listOf(lamp), layout = layout)

    @Test fun onlyPinnedVisibleLightsKeepTheirKeys() {
        val targets = favourites(emptyList(), state)
        val changed = favourites(targets, state.copy(names = mapOf(lamp.id to "Desk"))).single()
        assertEquals(targets.single().key, changed.key)
        assertEquals("Desk", changed.name)
        assertTrue(favourites(targets, state.copy(layout = Layout())).isEmpty())
        assertTrue(favourites(targets, state.copy(layout = layout.change(lamp.id,
            TileOptions(pinned = true, hidden = true), false))).isEmpty())
        assertNotEquals(targets.single().key, favourites(emptyList(), state).single().key)
    }

    @Test fun requireExactKeyAndExplicitIntent() {
        val target = favourites(emptyList(), state).single()
        assertEquals("turn_off", quickCommand(target, target.key, false, null).action)
        assertEquals(42, quickCommand(target, target.key, true, 42).body().getInt("brightness_pct"))
        assertTrue(runCatching { quickCommand(target, "obsolete", true, null) }.isFailure)
        assertTrue(runCatching { quickCommand(target.copy(dim = false), target.key, true, 40) }.isFailure)
    }
}

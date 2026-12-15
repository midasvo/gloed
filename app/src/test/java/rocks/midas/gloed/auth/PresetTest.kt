package rocks.midas.gloed.auth

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PresetTest {
    private val desk = Lamp("light.desk", "Desk", "on", true, 100, 2500..5000, 5000)
    private val hall = Lamp("light.hall", "Hall", "on", false, null, null, null)
    private val floor = desk.copy(id = "light.floor", state = "off", range = 2000..6500)
    private val all = listOf(desk, hall, floor, desk.copy(id = "light.missing", state = "unknown"))
    private val ids = all.map { it.id }.toSet()

    @Test fun temporarilyOfflineSelectionsSurviveWithoutBeingSent() {
        val state = AccountUi(lamps = all)
        val saved = savedTargets(ids, setOf(desk.id), state)
        assertEquals(setOf(desk.id, "light.missing"), saved)
        assertEquals(desk.id, Preset.FILM.commands(all, Layout(), saved).single().lamp.id)
        val hidden = Layout().change("light.missing", TileOptions(hidden = true), false)
        assertEquals(setOf(desk.id), savedTargets(ids, setOf(desk.id), state.copy(layout = hidden)))
    }

    @Test fun warmAfterBrightAndNeverToggleBasicLights() {
        val bright = Preset.BRIGHT.commands(all, Layout(), ids)
        assertEquals(3, bright.size)
        assertEquals(5000, bright.first().kelvin)
        assertEquals(6500, bright.last().kelvin)
        assertEquals(100, bright.first().percent)
        assertEquals("turn_on", bright[1].action)
        assertEquals(1, bright[1].body().length())
        val film = Preset.FILM.commands(all, Layout(), ids)
        assertEquals(2500, film.first().kelvin)
        assertEquals(2300, film.last().kelvin)
        assertEquals(15, film.last().percent)
        val cosy = Preset.COSY.commands(all, Layout(), setOf(desk.id)).single()
        assertEquals(2700, cosy.kelvin)
        assertEquals(45, cosy.percent)
    }

    @Test fun offOnlyTargetsSelectedVisibleLightsThatAreOn() {
        val layout = Layout().change(hall.id, TileOptions(hidden = true), false)
        val off = Preset.OFF.commands(all, layout, ids).single()
        assertEquals(desk.id, off.lamp.id)
        assertEquals("turn_off", off.action)
        assertTrue(Preset.OFF.commands(all, layout, emptySet()).isEmpty())
    }

    @Test fun partialFailureDoesNotStopOrReplay() {
        val seen = mutableListOf<String>()
        val failed = executePreset(Preset.COSY.commands(all, Layout(), ids)) {
            seen.add(it.lamp.id)
            if (it.lamp == hall) throw java.io.IOException()
        }
        assertEquals(setOf(hall.id), failed)
        assertEquals(listOf(desk.id, hall.id, floor.id), seen)
    }

    @Test fun dashboardOnlySuppliesStaticLightIds() {
        val targets = mutableMapOf<Preset, Set<String>>()
        dashboardNames(JSONObject("""{"cards":[
            {"name":"Film","tap_action":{"perform_action":"light.turn_on",
              "target":{"entity_id":["light.desk","switch.other"]}}},
            {"name":"Gezellig","tap_action":{"perform_action":"script.turn_on",
              "target":{"entity_id":"light.hall"}}}
        ]}"""), targets)
        assertEquals(mapOf(Preset.FILM to setOf(desk.id)), targets)
    }
}

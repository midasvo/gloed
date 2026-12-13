package rocks.midas.gloed.auth

import org.junit.Assert.*
import org.junit.Test

class LampsTest {
    @Test fun unknownAndOfflineAreNeverShownAsOff() {
        val all = lamps("""[
            {"entity_id":"light.one","state":"off"},
            {"entity_id":"light.two","state":"on"},
            {"entity_id":"light.three","state":"unknown"},
            {"entity_id":"light.four","state":"unavailable"}
        ]""")
        assertEquals(4, all.count(rocks.midas.gloed.LightFilter.ALL::accepts))
        assertEquals("light.one", all.single(rocks.midas.gloed.LightFilter.OFF::accepts).id)
        assertEquals("light.two", all.single(rocks.midas.gloed.LightFilter.ON::accepts).id)
    }

    @Test fun eventsDuringStartupAreKeptAndRemovedLightsDisappear() {
        val stream = LiveLights()
        fun event(id: String, state: String) = org.json.JSONObject("""{"type":"event","id":1,
            "event":{"data":{"entity_id":"$id","new_state":$state}}}""")
        assertNull(stream.accept(event("light.one", """{"entity_id":"light.one","state":"on"}""")))
        val first = stream.accept(org.json.JSONObject("""{"type":"result","id":2,"success":true,
            "result":[{"entity_id":"light.one","state":"off"}]}"""))
        assertEquals("on", first!!.single().state)
        assertNull(stream.accept(event("sensor.other", "null")))
        assertTrue(stream.accept(event("light.one", "null"))!!.isEmpty())
    }

    @Test fun clampToDeviceAndKeepCommandsExplicit() {
        val lamp = lamps("""[{"entity_id":"light.desk","state":"on","attributes":{
            "supported_color_modes":["color_temp"],"brightness":128,
            "min_color_temp_kelvin":2200,"max_color_temp_kelvin":4000,"color_temp_kelvin":5000}}]""").single()
        assertEquals(50, lamp.percent)
        assertEquals(4000, lamp.kelvin)
        assertEquals("turn_off", Command(lamp).action)
        val command = Command(lamp, 110, 1500)
        assertEquals("turn_on", command.action)
        assertEquals(100, command.body().getInt("brightness_pct"))
        assertEquals(2200, command.body().getInt("color_temp_kelvin"))
        assertFalse(Command(lamp, 10).body().has("color_temp_kelvin"))
    }

    @Test fun onlyLightsAndOnlyKnownStatesAreActionable() {
        val result = lamps("""[
            {"entity_id":"sensor.test","state":"on"},
            {"entity_id":"light.one","state":"off","attributes":{"friendly_name":"Desk"}},
            {"entity_id":"light.two","state":"unavailable"},
            {"entity_id":"light.three","state":"unknown"},
            {"entity_id":"light.bad,light.two","state":"on"}
        ]""")
        assertEquals(3, result.size)
        assertEquals("Desk", result.single { it.available }.name)
    }
}

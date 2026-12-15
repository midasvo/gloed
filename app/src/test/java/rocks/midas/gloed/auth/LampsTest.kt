package rocks.midas.gloed.auth

import org.junit.Assert.*
import org.junit.Test

class LampsTest {
    @Test fun dashboardReadsExplicitNestedLabelsOnly() {
        val config = org.json.JSONObject("""{"views":[{"sections":[{"cards":[{"type":"grid","cards":[
            {"type":"custom:mushroom-light-card","entity":"light.a","name":"Desk"},
            {"entity":"light.a","name":"Alternative"},
            {"entity":"light.b","name":"{{ dynamic }}"},
            {"entity":"sensor.other","name":"Sensor"},
            {"tap_action":{"entity":"light.c","name":"Action"}},
            {"entities":[{"entity":"light.d","name":"Door"}]}
        ]}]}]}]}""")
        assertEquals(mapOf("light.a" to "Desk", "light.d" to "Door"), dashboardNames(config))
        assertEquals("custom-test", dashboardPath(org.json.JSONArray("""[
            {"url_path":"other"}, {"url_path":"custom-test","title":"Mushroom"}]""")))
        assertNull(dashboardPath(org.json.JSONArray()))
    }

    @Test fun aliasesFollowEntityIdsAndKeepDuplicateNamesDistinct() {
        val source = lamps("""[
            {"entity_id":"light.one","state":"off"},
            {"entity_id":"light.two","state":"unavailable"},
            {"entity_id":"light.desk_light","state":"on"}
        ]""")
        val labels = mapOf("light.one" to "Hall", "light.two" to "Hall", "light.gone" to "Old")
        val display = namedLights(source, labels)
        assertEquals(3, display.map { it.name }.toSet().size)
        assertTrue(display.any { it.name == "Desk light" })
        assertEquals("Hall", namedLights(source.filter { it.id == "light.two" }, labels).single().name)
        val command = Command(display.single { it.state == "off" })
        assertEquals("light.one", command.body().getString("entity_id"))
        assertEquals("One", namedLights(source, emptyMap()).single { it.state == "off" }.name)
    }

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

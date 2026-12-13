package rocks.midas.gloed.auth

import org.junit.Assert.*
import org.junit.Test

class LampsTest {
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

package rocks.midas.gloed.auth

import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
    private val source = lamps("""[
        {"entity_id":"light.a","state":"off"},
        {"entity_id":"light.b","state":"on"},
        {"entity_id":"light.c","state":"unavailable"}
    ]""")

    @Test fun roundTripAndRestore() {
        val prefs = Layout().change("light.a", TileOptions(hidden = true), false)
            .change("light.c", TileOptions(alias = "Desk", group = "Office", pinned = true), true)
        val restored = Layout.decode(prefs.encode())
        assertEquals(prefs, restored)
        val visible = restored.arrange(source, mapOf("light.c" to "Changed"))
        assertEquals(listOf("light.c", "light.b"), visible.map { it.id })
        assertEquals("Desk", visible.first().name)
        assertEquals(3, restored.arrange(source, emptyMap(), true).size)
        assertEquals(3, restored.change("light.a", TileOptions(), false).arrange(source, emptyMap()).size)
        assertEquals(1, restored.arrange(source.take(2), emptyMap()).size)
    }

    @Test fun moveToFrontAndProfileIsolation() {
        val prefs = Layout().change("light.c", TileOptions(), true).change("light.b", TileOptions(), true)
        assertEquals(listOf("light.b", "light.c", "light.a"), prefs.arrange(source, emptyMap()).map { it.id })
        assertNotEquals(layoutKey("https://a.example", "1"), layoutKey("https://b.example", "1"))
        assertNotEquals(layoutKey("https://a.example", "1"), layoutKey("https://a.example", "2"))
        assertEquals(Layout(), Layout.decode("broken"))
    }
}

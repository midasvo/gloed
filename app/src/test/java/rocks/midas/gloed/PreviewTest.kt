package rocks.midas.gloed

import org.junit.Assert.*
import org.junit.Test
import rocks.midas.gloed.auth.Preset

class PreviewTest {
    @Test fun onlyExactPreviewActionsChooseAStand() {
        Preset.entries.forEach { assertEquals(it, previewFor(it.previewAction())) }
        assertNull(previewFor(CHOOSE_MOOD))
        assertNull(previewFor(null))
        assertNull(previewFor("android.intent.action.VIEW"))
        assertNull(previewFor("OFF"))
        assertNull(previewFor(Preset.OFF.previewAction() + ".apply"))
    }
}

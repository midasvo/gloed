package rocks.midas.gloed

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

internal const val CHOOSE_MOOD = "rocks.midas.gloed.CHOOSE_MOOD"

class MoodTile : TileService() {
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        val open = Intent(this, MainActivity::class.java)
            .setAction(CHOOSE_MOOD).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
        } else {
            // The PendingIntent overload does not exist before Android 14.
            @Suppress("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(open)
        }
    }
}

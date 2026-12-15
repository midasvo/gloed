package rocks.midas.gloed

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import rocks.midas.gloed.auth.Preset

internal val Preset.icon get() = when (this) {
    Preset.COSY -> R.drawable.mood_cosy
    Preset.FILM -> R.drawable.mood_film
    Preset.BRIGHT -> R.drawable.mood_bright
    Preset.OFF -> R.drawable.mood_all_off
}

private val Preset.button get() = when (this) {
    Preset.COSY -> R.id.mood_cosy
    Preset.FILM -> R.id.mood_film
    Preset.BRIGHT -> R.id.mood_bright
    Preset.OFF -> R.id.mood_all_off
}

internal fun Preset.previewAction() = "rocks.midas.gloed.preview.$name"
internal fun previewFor(action: String?) = Preset.entries.find { it.previewAction() == action }

private fun Preset.preview(context: Context) =
    Intent(context, MainActivity::class.java).setAction(previewAction())

internal fun installShortcuts(context: Context) {
    val manager = context.getSystemService(ShortcutManager::class.java)
    if (!context.getSystemService(android.os.UserManager::class.java).isUserUnlocked) return
    val modes = Preset.entries.take(manager.maxShortcutCountPerActivity)
    if (manager.dynamicShortcuts.map { it.id }.toSet() == modes.map { it.name }.toSet()) return
    manager.setDynamicShortcuts(modes.mapIndexed { rank, mode ->
        ShortcutInfo.Builder(context, mode.name).setShortLabel(context.getString(mode.title))
            .setIcon(Icon.createWithResource(context, mode.icon)).setRank(rank)
            .setIntent(mode.preview(context)).build()
    })
}

class MoodWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.mood_widget)
        Preset.entries.forEach { mode ->
            views.setOnClickPendingIntent(mode.button, PendingIntent.getActivity(context, mode.ordinal,
                mode.preview(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        manager.updateAppWidget(ids, views)
    }
}

package rocks.midas.gloed

import android.app.KeyguardManager
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.*
import rocks.midas.gloed.auth.Lamp
import rocks.midas.gloed.auth.Quick

class LightWidget : AppWidgetProvider() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) prefs(context).edit().remove(id.toString()).apply()
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) render(context, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) {
            super.onReceive(context, intent)
            return
        }
        val parts = intent.data?.pathSegments ?: return
        if (parts.size != 3 || parts[2] !in setOf("on", "off", "refresh")) return
        val id = parts[0].toIntOrNull() ?: return
        val key = parts[1]
        if (binding(context, id) != key || !pending.add(id)) return
        val started = SystemClock.elapsedRealtime()
        val result = goAsync()
        val app = context.applicationContext
        render(app, id, note = R.string.pending)
        scope.launch {
            try {
                val job = scope.async {
                    val quick = Quick.get(app)
                    check(binding(app, id) == key)
                    if (parts[2] != "refresh") {
                        check(!app.getSystemService(KeyguardManager::class.java).isDeviceLocked)
                        quick.send(key, parts[2] == "on", null, started)
                    }
                    quick.read(key)
                }
                val lamp = try {
                    withTimeout(7500) { job.await() }
                } finally {
                    job.cancel()
                }
                if (binding(app, id) == key) updateOne(app, key, lamp, id)
            } catch (_: Exception) {
                if (binding(app, id) == key) render(app, id, note = R.string.widget_failed)
            } finally {
                pending.remove(id)
                result.finish()
            }
        }
    }

    companion object {
        private const val ACTION = "rocks.midas.gloed.WIDGET"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val pending = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
        private fun prefs(context: Context) = context.getSharedPreferences("widget", 0)
        private fun binding(context: Context, id: Int) = prefs(context).getString(id.toString(), null)

        internal fun bind(context: Context, id: Int, key: String) {
            prefs(context).edit().putString(id.toString(), key).apply()
            render(context, id)
            context.sendBroadcast(action(context, id, key, "refresh"))
        }

        internal fun updateOne(context: Context, key: String, lamp: Lamp, owner: Int? = null) {
            val manager = AppWidgetManager.getInstance(context)
            for (id in manager.getAppWidgetIds(ComponentName(context, LightWidget::class.java))) {
                if ((id == owner || id !in pending) && binding(context, id) == key) render(context, id, lamp)
            }
        }

        internal fun update(context: Context, lamps: List<Lamp>) {
            val manager = AppWidgetManager.getInstance(context)
            val targets = Quick.get(context).list()
            for (id in manager.getAppWidgetIds(ComponentName(context, LightWidget::class.java))) {
                val target = targets.find { it.key == binding(context, id) }
                if (target == null || id !in pending) render(context, id, lamps.find { it.id == target?.id })
            }
        }

        private fun action(context: Context, id: Int, key: String, verb: String) =
            Intent(context, LightWidget::class.java).setAction(ACTION)
                .setData(Uri.parse("gloed://widget/$id/$key/$verb")).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

        private fun render(context: Context, id: Int, lamp: Lamp? = null, note: Int? = null) {
            val manager = AppWidgetManager.getInstance(context)
            val target = Quick.get(context).list().find { it.key == binding(context, id) }
            val views = RemoteViews(context.packageName, R.layout.light_widget)
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            views.setTextViewText(R.id.widget_name, target?.name ?: context.getString(R.string.app_name))
            val status = when {
                target == null -> context.getString(R.string.widget_setup)
                note != null -> context.getString(note)
                lamp == null -> context.getString(R.string.widget_open)
                else -> {
                    val label = when (lamp.state) {
                        "on" -> lamp.percent?.let { context.getString(R.string.lit_percent, it) } ?: context.getString(R.string.on)
                        "off" -> context.getString(R.string.off)
                        else -> context.getString(R.string.offline)
                    }
                    val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date())
                    context.getString(R.string.widget_status, label, time)
                }
            }
            views.setTextViewText(R.id.widget_state, status)
            views.setImageViewResource(R.id.widget_icon, if (target != null && lamp?.state == "on")
                R.drawable.widget_glow else R.drawable.widget_dim)
            val open = if (target == null) Intent(context, WidgetSetup::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id) else Intent(context, MainActivity::class.java)
            views.setOnClickPendingIntent(R.id.widget_header, PendingIntent.getActivity(context, id, open, flags))
            views.setViewVisibility(R.id.widget_buttons, if (target == null) View.GONE else View.VISIBLE)
            if (target != null) {
                for ((view, verb) in listOf(R.id.widget_on to "on", R.id.widget_off to "off")) {
                    val label = context.getString(if (verb == "on") R.string.on else R.string.off)
                    views.setContentDescription(view, context.getString(R.string.widget_action, target.name, label))
                    views.setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, id,
                        action(context, id, target.key, verb), flags))
                }
            }
            manager.updateAppWidget(id, views)
        }
    }
}

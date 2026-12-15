package rocks.midas.gloed

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.service.controls.*
import android.service.controls.actions.*
import android.service.controls.templates.*
import androidx.annotation.RequiresApi
import java.util.concurrent.Flow
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Consumer
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import rocks.midas.gloed.auth.*

@RequiresApi(30)
class LightControls : ControlsProviderService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val quick by lazy { Quick.get(this) }
    private val launch by lazy {
        PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    }
    private val revision = AtomicLong()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun createPublisherForAllAvailable() = publisher(null)
    override fun createPublisherFor(controlIds: List<String>) = publisher(controlIds.distinct())

    private fun publisher(ids: List<String>?) = Flow.Publisher<Control> { subscriber ->
        val demand = AtomicLong()
        val wake = Channel<Unit>(Channel.CONFLATED)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            suspend fun emit(control: Control) {
                while (demand.get() == 0L) wake.receive()
                ensureActive()
                demand.decrementAndGet()
                subscriber.onNext(control)
            }
            if (ids == null) {
                for (target in quick.list()) {
                    emit(Control.StatelessBuilder(target.key, launch).setTitle(target.name)
                        .setStructure(getString(R.string.home)).setDeviceType(DeviceTypes.TYPE_LIGHT).build())
                }
                subscriber.onComplete()
            } else while (isActive) {
                val start = revision.get()
                for (key in ids) {
                    ensureActive()
                    val target = quick.list().find { it.key == key }
                    val lamp = if (target == null) null else runCatching { quick.read(key) }.getOrNull()
                    emit(control(key, quick.list().find { it.key == key }, lamp))
                    if (lamp != null) LightWidget.updateOne(this@LightControls, key, lamp)
                }
                repeat(20) { if (start == revision.get()) delay(250) }
            }
        }
        subscriber.onSubscribe(object : Flow.Subscription {
            override fun cancel() { job.cancel() }
            override fun request(n: Long) {
                if (n <= 0) {
                    cancel()
                    subscriber.onError(IllegalArgumentException())
                    return
                }
                demand.updateAndGet { if (it > Long.MAX_VALUE - n) Long.MAX_VALUE else it + n }
                wake.trySend(Unit)
                job.start()
            }
        })
    }

    private fun control(key: String, target: Favourite?, lamp: Lamp?): Control {
        val builder = Control.StatefulBuilder(key, launch).setDeviceType(DeviceTypes.TYPE_LIGHT)
            .setStructure(getString(R.string.home)).setTitle(target?.name ?: getString(R.string.removed))
        if (Build.VERSION.SDK_INT >= 33) builder.setAuthRequired(!quick.unlocked())
        if (target == null) return builder.setStatus(Control.STATUS_NOT_FOUND).build()
        if (lamp == null || !lamp.available) return builder.setStatus(Control.STATUS_ERROR)
            .setStatusText(getString(R.string.offline)).build()
        val on = lamp.state == "on"
        val button = ControlButton(on, target.name)
        val template = if (lamp.dimmable && target.dim) {
            ToggleRangeTemplate(key, button, RangeTemplate("level", 1f, 100f,
                lamp.percent?.toFloat() ?: 1f, 1f, "%.0f%%"))
        } else ToggleTemplate(key, button)
        return builder.setStatus(Control.STATUS_OK).setControlTemplate(template)
            .setStatusText(getString(if (on) R.string.on else R.string.off)).build()
    }

    override fun performControlAction(controlId: String, action: ControlAction, consumer: Consumer<Int>) {
        val started = SystemClock.elapsedRealtime()
        scope.launch {
            val result = runCatching {
                when (action) {
                    is BooleanAction -> quick.send(controlId, action.newState, null, started)
                    is FloatAction -> {
                        require(action.newValue in 1f..100f)
                        quick.send(controlId, true, Math.round(action.newValue), started)
                    }
                    else -> error("Unsupported action")
                }
            }
            revision.incrementAndGet()
            consumer.accept(if (result.isSuccess) ControlAction.RESPONSE_OK else ControlAction.RESPONSE_FAIL)
        }
    }
}

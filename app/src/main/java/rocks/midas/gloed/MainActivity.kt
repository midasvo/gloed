package rocks.midas.gloed

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.viewModels
import rocks.midas.gloed.auth.AccountModel
import rocks.midas.gloed.auth.AccountPanel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import rocks.midas.gloed.auth.Command
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

private val amber = Color(0xFFFFB574)
private val muted = Color(0xFFBDB7B0)
private val panel = Color(0xFF242322)
private val warm = Color(0xFFFF9C42)
private val cool = Color(0xFFB3DBFF)
private val white = Color(0xFFFFF1D5)

class MainActivity : ComponentActivity() {
    private val account by viewModels<AccountModel>()

    override fun onStart() {
        super.onStart()
        account.foreground(true)
    }

    override fun onStop() {
        account.foreground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) intent.dataString?.let(account::complete)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val model = viewModel<DemoViewModel>()
            val state by model.state.collectAsStateWithLifecycle()
            val session by account.state.collectAsStateWithLifecycle()
            val connectionPanel: @Composable () -> Unit = {
                AccountPanel(account) { url ->
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
                    } catch (_: android.content.ActivityNotFoundException) {
                        account.cancel(R.string.no_browser)
                    }
                }
            }
            if (session.server != null) {
                MaterialTheme(colorScheme = darkColorScheme(primary = amber)) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.lights), style = MaterialTheme.typography.headlineLarge)
                            Row {
                                connectionPanel()
                                TextButton(enabled = !session.busy, onClick = account::restore) {
                                    Text(stringResource(R.string.refresh))
                                }
                            }
                            Text(stringResource(when {
                                session.busy -> R.string.pending
                                session.live -> R.string.live
                                else -> R.string.reconnecting
                            }), color = if (session.live) amber else muted)
                            if (session.busy) LinearProgressIndicator()
                            if (session.lamps.isEmpty()) Text(stringResource(R.string.no_lights))
                            session.lamps.forEach { lamp -> key(lamp.id) {
                                Card(Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(lamp.name, style = MaterialTheme.typography.titleMedium)
                                            Text(stringResource(when (lamp.state) {
                                                "on" -> R.string.on
                                                "off" -> R.string.off
                                                "unavailable" -> R.string.offline
                                                else -> R.string.unknown
                                            }))
                                        }
                                        if (lamp.available) Switch(
                                            checked = lamp.state == "on",
                                            enabled = !session.busy,
                                            modifier = Modifier.semantics { contentDescription = lamp.name },
                                            onCheckedChange = { account.send(Command(lamp)) },
                                        )
                                    }
                                    if (lamp.state == "on") {
                                        if (lamp.dimmable) LightSlider(lamp.name, R.string.brightness, R.string.percent,
                                            lamp.percent, 1..100, session.busy) { account.send(Command(lamp, percent = it)) }
                                        lamp.range?.let { range ->
                                            LightSlider(lamp.name, R.string.temperature, R.string.kelvin,
                                                lamp.kelvin, range, session.busy) { account.send(Command(lamp, kelvin = it)) }
                                        }
                                    }
                                }
                            } }
                        }
                    }
                }
            } else DemoScreen(state, model::toggle, model::setBrightness, model::setKelvin, connectionPanel)
        }
    }
}

@Composable
private fun LightSlider(name: String, labelId: Int, format: Int, value: Int?, range: IntRange,
                        busy: Boolean, send: (Int) -> Unit) {
    var drag by remember(range, busy) { mutableStateOf<Int?>(null) }
    val shown = drag ?: value
    val label = stringResource(labelId)
    Column(Modifier.padding(horizontal = 18.dp)) {
        Row {
            Text(label, Modifier.weight(1f))
            Text(shown?.let { stringResource(format, it) } ?: stringResource(R.string.unknown))
        }
        Slider(
            value = (shown ?: (range.first + (range.last - range.first) / 2)).toFloat(),
            valueRange = range.first.toFloat()..range.last.toFloat(),
            enabled = !busy,
            modifier = Modifier.semantics { contentDescription = "$name, $label" },
            onValueChange = { drag = it.roundToInt() },
            onValueChangeFinished = {
                drag?.takeIf { it != value }?.let(send)
                drag = null
            },
        )
    }
}

@Composable
private fun DemoScreen(
    state: LightState,
    toggle: () -> Unit,
    brightness: (Int) -> Unit,
    temperature: (Int) -> Unit,
    accountPanel: @Composable () -> Unit = {},
) {
    val fraction = (state.kelvin - 2200) / 4300f
    val light = if (fraction < .5f) lerp(warm, white, fraction * 2)
                else lerp(white, cool, fraction * 2 - 1)
    MaterialTheme(colorScheme = darkColorScheme(primary = amber, background = Color(0xFF131313))) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                val width = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                Row(width, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.app_name), Modifier.weight(1f),
                        fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                    Text(stringResource(R.string.demo),
                        Modifier.background(Color(0xFF392B20), RoundedCornerShape(24.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        color = amber, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                }
                Column(width.background(panel, RoundedCornerShape(32.dp))) {
                    Pendant(light, if (state.on) state.brightness / 100f else 0f)
                    Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.room), color = muted, fontSize = 15.sp)
                            Text(stringResource(R.string.lamp), fontWeight = FontWeight.SemiBold,
                                fontSize = 24.sp, lineHeight = 30.sp)
                        }
                        val lamp = stringResource(R.string.lamp)
                        FilledTonalButton(
                            onClick = toggle,
                            modifier = Modifier.heightIn(min = 52.dp).semantics {
                                contentDescription = lamp
                                role = Role.Switch
                                toggleableState = androidx.compose.ui.state.ToggleableState(state.on)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (state.on) amber else Color(0xFF464443),
                                contentColor = if (state.on) Color.Black else Color.White,
                            ),
                        ) {
                            Text(stringResource(if (state.on) R.string.on else R.string.off),
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Column(width.background(panel, RoundedCornerShape(30.dp)).padding(22.dp)) {
                    Control(R.string.brightness, state.brightness, 1..100, R.string.percent,
                        listOf(Color(0xFF504C46), light), brightness)
                    HorizontalDivider(Modifier.padding(vertical = 14.dp), color = Color(0xFF403E3C))
                    Control(R.string.temperature, state.kelvin, 2200..6500, R.string.kelvin,
                        listOf(warm, white, cool), temperature)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.warm), color = muted, fontSize = 14.sp)
                        Text(stringResource(R.string.cool), color = muted, fontSize = 14.sp)
                    }
                }
                accountPanel()
                Text(stringResource(R.string.demo_note), color = muted, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun Control(
    labelId: Int, value: Int, range: IntRange, format: Int,
    gradient: List<Color>, onChange: (Int) -> Unit,
) {
    val label = stringResource(labelId)
    val formatted = stringResource(format, value)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Text(formatted, color = muted, fontSize = 16.sp)
    }
    val slider = rememberSliderState(value.toFloat(), 0, range.first.toFloat()..range.last.toFloat())
    androidx.compose.runtime.SideEffect { slider.value = value.toFloat() }
    Slider(
        state = slider,
        onValueChange = { onChange(it.roundToInt()) },
        modifier = Modifier.heightIn(min = 56.dp).semantics {
            contentDescription = label
            stateDescription = formatted
        }.drawBehind {
            val inset = 10.dp.toPx()
            drawLine(Brush.horizontalGradient(gradient), Offset(inset, center.y),
                Offset(size.width - inset, center.y), inset * 1.65f, StrokeCap.Round)
        },
        colors = SliderDefaults.colors(thumbColor = Color.White,
            activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
    )
}

@Preview
@Composable
private fun PreviewDemo() {
    DemoScreen(LightState(), {}, {}, {})
}

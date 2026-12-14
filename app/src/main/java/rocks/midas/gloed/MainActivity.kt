package rocks.midas.gloed

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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

    private var choosing by mutableStateOf(false)
    private var preview by mutableStateOf<rocks.midas.gloed.auth.Preset?>(null)

    override fun onStart() {
        super.onStart()
        account.foreground(true)
    }

    override fun onStop() {
        choosing = false
        preview = null
        account.foreground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        choosing = intent.action == CHOOSE_MOOD
        preview = previewFor(intent.action)
        if (intent.action == Intent.ACTION_VIEW) intent.dataString?.let(account::complete)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            choosing = intent.action == CHOOSE_MOOD
            preview = previewFor(intent.action)
        }
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { installShortcuts(applicationContext) }
        }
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
                val display = remember(session.lamps, session.names, session.layout) {
                    session.layout.arrange(session.lamps, session.names)
                }
                Home(session.copy(lamps = display), { command ->
                    session.lamps.find { it.id == command.lamp.id }?.let { original ->
                        account.send(command.copy(lamp = original))
                    }
                }, account::restore, connectionPanel) {
                    PresetBar(session.copy(lamps = display)) { preview = it }
                }
                if (session.failed.isNotEmpty()) AlertDialog(
                    onDismissRequest = account::dismissFailures,
                    title = { Text(stringResource(R.string.failed_lamps)) },
                    text = { Text(session.failed.joinToString(", ")) },
                    confirmButton = { TextButton(onClick = account::dismissFailures) { Text(stringResource(R.string.close)) } },
                )
            } else DemoScreen(state, model::toggle, model::setBrightness, model::setKelvin, connectionPanel)

            if (choosing) MaterialTheme(colorScheme = darkColorScheme(primary = amber)) {
                AlertDialog(
                    onDismissRequest = { choosing = false },
                    title = { Text(stringResource(R.string.choose_mood)) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            rocks.midas.gloed.auth.Preset.entries.forEach { mode ->
                                TextButton(
                                    onClick = { choosing = false; preview = mode },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                ) {
                                    Icon(androidx.compose.ui.res.painterResource(mode.icon), null, tint = Color.Unspecified)
                                    Spacer(Modifier.width(16.dp))
                                    Text(stringResource(mode.title), Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium, color = Color.White)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.close)) }
                    },
                )
            }
            preview?.let { mode ->
                val dismiss = { preview = null }
                MaterialTheme(colorScheme = darkColorScheme(primary = amber, onPrimary = Color.Black)) {
                    val connected = session.live && session.profile != null && session.dashboardLoaded
                    if (connected) {
                        PresetDialog(mode, session.copy(lamps = session.layout.arrange(session.lamps, session.names)),
                            account::remembered, account::applyPreset, dismiss)
                    } else {
                        var timedOut by remember(mode) { mutableStateOf(false) }
                        LaunchedEffect(mode) { kotlinx.coroutines.delay(10000); timedOut = true }
                        AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(mode.title)) },
                            text = { Text(stringResource(when {
                                session.server == null && !session.busy -> R.string.mood_login
                                timedOut -> R.string.mood_retry
                                else -> R.string.mood_wait
                            })) },
                            confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.close)) } })
                    }
                }
            }
        }
    }
}

@Composable
internal fun LightSlider(name: String, labelId: Int, format: Int, value: Int?, range: IntRange,
                        busy: Boolean, send: (Int) -> Unit) {
    var drag by remember(range, busy) { mutableStateOf<Int?>(null) }
    val shown = drag ?: value
    val label = stringResource(labelId)
    Column(Modifier.padding(horizontal = 18.dp)) {
        Row {
            Text(label, Modifier.weight(1f))
            Text(shown?.let { stringResource(format, it) } ?: stringResource(R.string.unknown))
        }
        val position = (shown ?: (range.first + (range.last - range.first) / 2)).toFloat()
        val slider = key(range) { rememberSliderState(position, 0, range.first.toFloat()..range.last.toFloat()) }
        SideEffect { slider.value = position }
        val colors = if (format == R.string.percent) listOf(Color(0xFF51473E), amber)
            else listOf(warm, white, cool)
        Slider(
            state = slider,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent),
            enabled = !busy,
            modifier = Modifier.heightIn(min = 60.dp).semantics { contentDescription = "$name, $label" }
                .drawBehind {
                    val inset = 11.dp.toPx()
                    drawLine(Brush.horizontalGradient(colors), Offset(inset, center.y),
                        Offset(size.width - inset, center.y), inset * 1.8f, StrokeCap.Round)
                },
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

package rocks.midas.gloed

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rocks.midas.gloed.auth.AccountUi
import rocks.midas.gloed.auth.Command
import rocks.midas.gloed.auth.Lamp

private val ink = Color(0xFF211B16)
private val peach = Color(0xFFFFBD80)
private val smoke = Color(0xFFAAA9B1)
private val tile = Color(0xFF27272D)

private fun Lamp.tint(): Color = lerp(Color(0xFFFFB467), Color(0xFFB9DBFF),
    (((kelvin ?: 2700) - 2700) / 3700f).coerceIn(0f, 1f))

@Composable
internal fun RoundTool(label: Int, enabled: Boolean, click: () -> Unit) {
    val description = stringResource(label)
    IconButton(onClick = click, enabled = enabled, modifier = Modifier.size(48.dp)
        .semantics { contentDescription = description }) {
        Canvas(Modifier.size(40.dp)) {
            drawCircle(Color.White.copy(alpha = .09f))
            for (i in -1..1) drawCircle(Color.White, 1.8.dp.toPx(), center + Offset(i * 7.dp.toPx(), 0f))
        }
    }
}

internal enum class LightFilter(val label: Int) {
    ALL(R.string.all_lights), ON(R.string.on), OFF(R.string.off);

    fun accepts(lamp: Lamp) = when (this) {
        ALL -> true
        ON -> lamp.state == "on"
        OFF -> lamp.state == "off"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Home(session: AccountUi, send: (Command) -> Unit, refresh: () -> Unit,
                  account: @Composable () -> Unit, presets: @Composable () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(LightFilter.ALL) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val count = session.lamps.count { it.state == "on" }
    val missing = session.lamps.count { !it.available }
    val visible = session.lamps.filter(filter::accepts)
    val grid = rememberLazyGridState()
    LaunchedEffect(filter) { grid.scrollToItem(0) }
    MaterialTheme(colorScheme = darkColorScheme(primary = peach, onPrimary = ink, surface = tile, onSurface = Color.White)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(
            listOf(if (count > 0) Color(0xFF37281F) else Color(0xFF24252D), Color(0xFF111115)),
            endY = with(LocalDensity.current) { 345.dp.toPx() })).safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter) {
            val large = LocalDensity.current.fontScale > 1.22f || maxWidth < 340.dp
            LazyVerticalGrid(columns = GridCells.Fixed(if (large) 1 else if (maxWidth >= 660.dp) 3 else 2),
                state = grid, modifier = Modifier.widthIn(max = 820.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Box(Modifier.fillMaxWidth()) {
                            if (!large) Box(Modifier.align(Alignment.TopEnd).padding(end = 23.dp).width(174.dp)) {
                                Pendant(peach, if (count > 0) .9f else 0f)
                            }
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 12.dp)) { account() }
                            Column(Modifier.padding(top = 46.dp, bottom = 16.dp, end = if (large) 0.dp else 132.dp)) {
                                Text(stringResource(R.string.home), color = Color.White, fontWeight = FontWeight.Bold,
                                    fontSize = 39.sp, letterSpacing = (-1.6).sp, lineHeight = 46.sp)
                                Text(when {
                                    count > 0 -> pluralStringResource(R.plurals.lit_count, count, count)
                                    missing == 0 && session.lamps.isNotEmpty() -> stringResource(R.string.none_lit)
                                    else -> stringResource(R.string.none_known)
                                }, color = if (count > 0) peach else smoke, fontSize = 17.sp)
                                if (missing > 0) Text(stringResource(R.string.unreachable, missing), color = smoke)
                            }
                        }
                        if (!session.live) {
                            TextButton(onClick = refresh, enabled = !session.busy) {
                                Text(stringResource(R.string.reconnecting), Modifier.weight(1f))
                                Text(stringResource(R.string.refresh))
                            }
                        }
                        presets()
                        Row(Modifier.fillMaxWidth().selectableGroup().background(Color.Black.copy(.28f), CircleShape)
                            .padding(4.dp)) {
                            LightFilter.entries.forEach { index ->
                                val active = index == filter
                                Box(Modifier.weight(1f).clip(CircleShape)
                                    .background(if (active) Color(0xFF474346) else Color.Transparent)
                                    .selectable(active, role = Role.Tab) { filter = index }
                                    .heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                    Text(stringResource(index.label), color = if (active) Color.White else smoke,
                                        fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(8.dp)) {
                            if (session.busy) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.BottomCenter))
                        }
                    }
                }
                if (visible.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(if (session.lamps.isEmpty() && session.layout.options.values.any { it.hidden }) R.string.all_hidden else if (session.lamps.isEmpty()) R.string.no_lights else R.string.filter_empty),
                        color = smoke, modifier = Modifier.padding(12.dp))
                }
                val sections = visible.groupBy {
                    val option = session.layout[it.id]
                    if (option.pinned) null else option.group
                }
                val groups = sections.keys.sortedWith(compareBy<String?> { it != null }
                    .thenBy { it.isNullOrEmpty() }.thenBy { it?.lowercase() })
                for (group in groups) {
                    if (groups.size > 1 || group != "") item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(when (group) {
                            null -> stringResource(R.string.favourites)
                            "" -> stringResource(R.string.remaining)
                            else -> group
                        }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    items(sections.getValue(group), key = { it.id }) { lamp ->
                        LightTile(lamp, large, session.busy, { send(Command(lamp)) }, { selected = lamp.id })
                    }
                }
            }
        }
        val lamp = session.lamps.find { it.id == selected }
        if (lamp != null) {
            ModalBottomSheet(onDismissRequest = { selected = null },
                sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
                containerColor = tile) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)
                    .padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(lamp.name, Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Switch(lamp.state == "on", { send(Command(lamp)) }, enabled = lamp.available && !session.busy,
                            modifier = Modifier.semantics { contentDescription = lamp.name })
                    }
                    if (lamp.state == "on") {
                        if (lamp.dimmable) LightSlider(lamp.name, R.string.brightness, R.string.percent,
                            lamp.percent, 1..100, session.busy) { send(Command(lamp, percent = it)) }
                        if (lamp.dimmable) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (level in listOf(25, 50, 100)) {
                                    val active = lamp.percent == level
                                    Surface(onClick = { send(Command(lamp, percent = level)) },
                                        enabled = !session.busy, shape = CircleShape,
                                        color = if (active) peach else Color(0xFF39393F),
                                        contentColor = if (active) ink else Color.White,
                                        modifier = Modifier.weight(1f)) {
                                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                            Text(stringResource(R.string.percent, level), fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                        lamp.range?.let { range ->
                            LightSlider(lamp.name, R.string.temperature, R.string.kelvin,
                                lamp.kelvin, range, session.busy) { send(Command(lamp, kelvin = it)) }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.warm), color = peach)
                                Text(stringResource(R.string.cool), color = Color(0xFFB9DBFF))
                            }
                        }
                    } else Text(stringResource(when (lamp.state) {
                        "off" -> R.string.enable_to_adjust
                        "unavailable" -> R.string.offline
                        else -> R.string.unknown
                    }), Modifier.padding(18.dp))
                    TextButton(onClick = { selected = null }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

@Composable
private fun LightTile(lamp: Lamp, compact: Boolean, busy: Boolean, toggle: () -> Unit, adjust: () -> Unit) {
    val on = lamp.state == "on"
    val tone = lamp.tint()
    val bg by animateColorAsState(if (on) lerp(tone, Color.White, .68f) else tile)
    val fg by animateColorAsState(if (on) ink else if (lamp.available) Color.White else smoke)
    val glow by animateColorAsState(if (on) lerp(tone, Color.White, .23f) else tile)
    val shape = RoundedCornerShape(26.dp)
    val haptic = LocalHapticFeedback.current
    val status = when (lamp.state) {
        "on" -> if (lamp.percent == null) stringResource(R.string.on) else stringResource(R.string.lit_percent, lamp.percent)
        "off" -> stringResource(R.string.off)
        "unavailable" -> stringResource(R.string.offline)
        else -> stringResource(R.string.unknown)
    }
    Box(Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(bg, glow)))
        .border(1.dp, Color.White.copy(.06f), shape)) {
        Column(Modifier.fillMaxWidth().then(if (lamp.available) Modifier.toggleable(on, enabled = !busy, role = Role.Switch) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            toggle()
        } else Modifier).padding(17.dp)) {
            if (!compact) Canvas(Modifier.size(35.dp)) {
                val u = size.width / 32
                val stroke = Stroke(2 * u, cap = StrokeCap.Round)
                val bulb = Path().apply {
                    moveTo(12*u, 23*u)
                    cubicTo(12*u, 19*u, 7*u, 18*u, 7*u, 12*u)
                    cubicTo(7*u, 0f, 25*u, 0f, 25*u, 12*u)
                    cubicTo(25*u, 18*u, 20*u, 19*u, 20*u, 23*u)
                    close()
                }
                if (on) drawPath(bulb, fg) else drawPath(bulb, fg, style = stroke)
                for (i in 0..1) drawLine(fg, Offset((12+i*2)*u,(26+3*i)*u),
                    Offset((20-i*2)*u,(26+3*i)*u), 2*u, StrokeCap.Round)
                if (on) for (i in listOf(-1,1)) drawLine(fg, Offset((16+i*13)*u,12*u),
                    Offset((16+i*15)*u,12*u),2*u, StrokeCap.Round)
            }
            if (!compact) Spacer(Modifier.height(23.dp))
            Column(Modifier.padding(end = if (compact) 48.dp else 0.dp)) {
                Text(lamp.name, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = fg)
                Text(status, fontSize = 14.sp, color = if (on) ink.copy(.78f) else smoke)
            }
        }
        if (lamp.available && (lamp.dimmable || lamp.range != null)) {
            val description = stringResource(R.string.adjust, lamp.name)
            IconButton(onClick = adjust, modifier = Modifier.align(if (compact) Alignment.CenterEnd else Alignment.TopEnd).padding(7.dp)
                .size(48.dp).semantics { contentDescription = description }) {
                Canvas(Modifier.size(34.dp)) {
                    drawCircle(fg.copy(.10f))
                    val u = size.width / 34
                    for (i in -1..1 step 2) {
                        val y = (17 + i*4)*u
                        drawLine(fg, Offset(9*u,y), Offset(25*u,y), 1.6f*u, StrokeCap.Round)
                        drawCircle(fg, 2.6f*u, Offset((17+i*3)*u,y))
                    }
                }
            }
        }
    }
}

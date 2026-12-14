package rocks.midas.gloed

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rocks.midas.gloed.auth.AccountUi
import rocks.midas.gloed.auth.Preset
import kotlin.math.cos
import kotlin.math.sin

internal val Preset.title get() = when (this) {
    Preset.COSY -> R.string.cosy
    Preset.FILM -> R.string.film
    Preset.BRIGHT -> R.string.bright
    Preset.OFF -> R.string.all_off
}

@Composable
internal fun PresetBar(state: AccountUi, choose: (Preset) -> Unit) {
    if (state.lamps.isEmpty()) return
    val enabled = state.live && state.profile != null && state.dashboardLoaded && !state.busy
    val columns = if (LocalDensity.current.fontScale > 1.1f) 2 else 4
    Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in Preset.entries.chunked(columns)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (mode in row) {
                    val tint = when (mode) {
                        Preset.COSY -> Color(0xFFFFB469)
                        Preset.FILM -> Color(0xFFD4B7FF)
                        Preset.BRIGHT -> Color(0xFFBBDFFF)
                        Preset.OFF -> Color(0xFFDBD8D6)
                    }
                    val active = enabled && state.lamps.any { it.available && (mode != Preset.OFF || it.state == "on") }
                    Surface(onClick = { choose(mode) }, enabled = active, color = tint.copy(.10f),
                        shape = RoundedCornerShape(19.dp), modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val color = tint.copy(if (active) 1f else .45f)
                            Canvas(Modifier.size(22.dp)) {
                                val u = size.width / 22
                                val line = Stroke(1.9f*u, cap = StrokeCap.Round)
                                when (mode) {
                                    Preset.OFF -> {
                                        drawArc(color, -52f, 284f, false, Offset(2*u,2*u),
                                            androidx.compose.ui.geometry.Size(18*u,18*u), style = line)
                                        drawLine(color, Offset(11*u,u), Offset(11*u,10*u), 2*u, StrokeCap.Round)
                                    }
                                    Preset.BRIGHT -> {
                                        drawCircle(color, 5*u)
                                        repeat(8) {
                                            val d = Offset(cos(it * .7854f), sin(it * .7854f))
                                            drawLine(color, center + d * (8*u), center + d * (10*u), 1.8f*u, StrokeCap.Round)
                                        }
                                    }
                                    Preset.FILM -> {
                                        drawRoundRect(color, Offset(u,4*u), androidx.compose.ui.geometry.Size(20*u,14*u),
                                            androidx.compose.ui.geometry.CornerRadius(3*u), style = line)
                                        drawPath(androidx.compose.ui.graphics.Path().apply {
                                            moveTo(9*u,7*u); lineTo(15*u,11*u); lineTo(9*u,15*u); close()
                                        }, color)
                                    }
                                    Preset.COSY -> {
                                        drawPath(androidx.compose.ui.graphics.Path().apply {
                                            moveTo(11*u, 20*u)
                                            cubicTo(-12*u, 4*u, 8*u, -2*u, 11*u, 7*u)
                                            cubicTo(14*u, -2*u, 34*u, 4*u, 11*u, 20*u)
                                        }, color)
                                    }
                                }
                            }
                            Text(stringResource(mode.title), color = color, fontSize = 13.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PresetDialog(mode: Preset, state: AccountUi, remembered: (Preset) -> Set<String>?,
                          apply: (Preset, Set<String>) -> Unit, dismiss: () -> Unit) {
    val enabled = state.live && state.profile != null && state.dashboardLoaded && !state.busy
    val off = mode == Preset.OFF
    val candidates = state.lamps.filter { it.available && (!off || it.state == "on") }
    var selected by remember(mode) {
        val defaults = if (off) null else remembered(mode)
        mutableStateOf(defaults ?: candidates.filter { off || mode == Preset.BRIGHT || it.state == "on" }
            .map { it.id }.toSet())
    }
    val ids = candidates.map { it.id }.toSet()
    val targets = selected.intersect(ids)
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text(stringResource(if (mode == Preset.BRIGHT) R.string.full_bright else mode.title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(when (mode) {
                    Preset.COSY -> R.string.cosy_help
                    Preset.FILM -> R.string.film_help
                    Preset.BRIGHT -> R.string.bright_help
                    Preset.OFF -> R.string.off_help
                }))
                val missing = state.lamps.count { !it.available }
                if (missing > 0) Text(stringResource(R.string.unreachable, missing), color = MaterialTheme.colorScheme.primary)
                if (candidates.isEmpty()) Text(stringResource(if (off) R.string.mood_off_empty else R.string.mood_empty))
                if (!off && candidates.isNotEmpty()) TextButton(onClick = { selected = if (targets == ids) emptySet() else ids }) {
                    Text(stringResource(if (targets == ids) R.string.select_none else R.string.select_all))
                }
                val groups = candidates.groupBy { state.layout[it.id].group }
                val grouped = groups.keys.any { it.isNotBlank() }
                groups.entries.sortedBy { it.key.isEmpty() }.forEach { (group, lamps) ->
                    if (grouped) {
                        val groupIds = lamps.map { it.id }.toSet()
                        val check = when {
                            selected.containsAll(groupIds) -> ToggleableState.On
                            groupIds.any { it in selected } -> ToggleableState.Indeterminate
                            else -> ToggleableState.Off
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .triStateToggleable(check, role = Role.Checkbox) {
                                selected = if (check == ToggleableState.On) selected - groupIds else selected + groupIds
                            }, verticalAlignment = Alignment.CenterVertically) {
                            TriStateCheckbox(check, null)
                            Spacer(Modifier.width(10.dp))
                            Text(group.ifEmpty { stringResource(R.string.remaining) },
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    lamps.forEach { lamp ->
                        val checked = lamp.id in selected
                        Row(Modifier.fillMaxWidth().padding(start = if (grouped) 20.dp else 0.dp).heightIn(min = 48.dp)
                            .toggleable(checked, role = Role.Checkbox) {
                                selected = if (it) selected + lamp.id else selected - lamp.id
                            }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, null)
                            Spacer(Modifier.width(10.dp))
                            Text(lamp.name)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = enabled && targets.isNotEmpty(), onClick = {
                dismiss()
                apply(mode, targets)
            }) { Text(stringResource(if (off) R.string.off_count else R.string.apply_count, targets.size)) }
        },
        dismissButton = { TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.cancel)) } },
    )
}

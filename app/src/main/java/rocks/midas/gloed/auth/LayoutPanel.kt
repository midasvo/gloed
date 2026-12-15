package rocks.midas.gloed.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import rocks.midas.gloed.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LayoutPanel(state: AccountUi, save: (String, TileOptions, Boolean) -> Unit, close: () -> Unit) {
    var editing by remember(state.profile) { mutableStateOf<String?>(null) }
    val lamps = state.layout.arrange(state.lamps, state.names, includeHidden = true)
    val selected = lamps.find { it.id == editing }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.arrange), modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = close) { Text(stringResource(R.string.done)) }
            }
            Text(stringResource(R.string.layout_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).padding(top = 12.dp)) {
                items(lamps, key = { it.id }) { lamp ->
                    val tile = state.layout[lamp.id]
                    val status = when {
                        tile.hidden -> R.string.hidden
                        tile.pinned -> R.string.favourites
                        else -> null
                    }
                    Row(Modifier.fillMaxWidth().clickable { editing = lamp.id }.heightIn(min = 68.dp)
                        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lamp.name, style = MaterialTheme.typography.titleMedium)
                            if (status != null || tile.group.isNotBlank()) Text(
                                status?.let { stringResource(it) } ?: tile.group,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        Text(stringResource(R.string.edit_tile), color = MaterialTheme.colorScheme.primary)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    if (selected != null) key(selected.id) {
        var tile by remember { mutableStateOf(state.layout[selected.id]) }
        var first by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(selected.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(tile.alias, { tile = tile.copy(alias = it.take(50)) }, singleLine = true,
                        label = { Text(stringResource(R.string.local_name)) },
                        supportingText = { Text(stringResource(R.string.name_hint)) })
                    OutlinedTextField(tile.group, { tile = tile.copy(group = it.take(32)) }, singleLine = true,
                        label = { Text(stringResource(R.string.section)) },
                        supportingText = { Text(stringResource(R.string.section_hint)) })
                    Choice(R.string.pin, tile.pinned) { tile = tile.copy(pinned = it, hidden = false) }
                    Choice(R.string.move_first, first) { first = it; if (it) tile = tile.copy(hidden = false) }
                    Choice(R.string.hide, tile.hidden) {
                        tile = tile.copy(hidden = it, pinned = false)
                        first = false
                    }
                    TextButton(onClick = { tile = TileOptions(); first = false }) {
                        Text(stringResource(R.string.reset_tile))
                    }
                }
            },
            confirmButton = {
                Button(onClick = { save(selected.id, tile, first); editing = null }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun Choice(label: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(checked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked, null)
    }
}

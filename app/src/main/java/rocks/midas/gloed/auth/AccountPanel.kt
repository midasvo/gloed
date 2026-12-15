package rocks.midas.gloed.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import rocks.midas.gloed.R

@Composable
internal fun AccountPanel(model: AccountModel, open: (String) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    var arranging by remember { mutableStateOf(false) }
    var server by remember { mutableStateOf("") }
    var lan by remember(server, expanded) { mutableStateOf(false) }
    if (state.server != null) {
        rocks.midas.gloed.RoundTool(R.string.account, true) { expanded = true }
    } else TextButton(onClick = { expanded = true }) {
        Text(stringResource(R.string.connect))
    }
    if (arranging && state.profile != null) {
        LayoutPanel(state, model::customize) { arranging = false }
        return
    }
    if (!expanded && !state.waiting && state.message == null) return
    val dismiss = {
        model.cancel()
        expanded = false
        server = ""
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.account)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                when {
                    state.busy -> LinearProgressIndicator()
                    state.waiting -> Text(stringResource(R.string.wait_browser))
                    state.server != null -> {
                        Button(enabled = state.profile != null, onClick = {
                            expanded = false
                            arranging = true
                        }) { Text(stringResource(R.string.arrange)) }
                        if (android.os.Build.VERSION.SDK_INT >= 30) Text(stringResource(R.string.quick_help))
                        if (android.os.Build.VERSION.SDK_INT >= 33 && state.profile != null) {
                            val quick = Quick.get(androidx.compose.ui.platform.LocalContext.current)
                            var allow by remember(state.profile) { mutableStateOf(quick.unlocked()) }
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(stringResource(R.string.unlock_preference), Modifier.weight(1f))
                                Switch(allow, { allow = it; quick.allowLocked(it) })
                            }
                            Text(stringResource(R.string.unlock_hint), style = MaterialTheme.typography.bodySmall)
                        }
                        Text(state.server.orEmpty())
                        Text(stringResource(if (state.live) R.string.live else R.string.reconnecting))
                        TextButton(onClick = model::restore) { Text(stringResource(R.string.refresh)) }
                    }
                    state.retry -> TextButton(onClick = model::signOut) {
                        Text(stringResource(R.string.sign_out))
                    }
                    else -> {
                        Text(stringResource(R.string.login_help))
                        OutlinedTextField(
                            value = server,
                            onValueChange = { server = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.server)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        )
                        if (rocks.midas.gloed.BuildConfig.BUILD_TYPE == "beta" &&
                            server.trim().startsWith("http://", true)) {
                            Row {
                                Checkbox(checked = lan, onCheckedChange = { lan = it })
                                Text(stringResource(R.string.lan_warning))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!state.busy && !state.waiting) {
                when {
                    state.server != null -> TextButton(onClick = model::signOut) {
                        Text(stringResource(R.string.sign_out))
                    }
                    state.retry -> TextButton(onClick = model::restore) {
                        Text(stringResource(R.string.retry))
                    }
                    else -> Button(onClick = { model.begin(server, lan)?.let(open) }) {
                        Text(stringResource(R.string.login))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) {
                Text(stringResource(if (state.waiting) R.string.cancel else R.string.close))
            }
        },
    )
}

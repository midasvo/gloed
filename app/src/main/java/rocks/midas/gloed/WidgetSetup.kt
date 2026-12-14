package rocks.midas.gloed

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import rocks.midas.gloed.auth.Quick

class WidgetSetup : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        if (AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider != ComponentName(this, LightWidget::class.java)) {
            finish()
            return
        }
        val choices = Quick.get(this).list()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFCA96))) {
                Surface(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { Text(stringResource(R.string.choose_light), style = MaterialTheme.typography.headlineMedium) }
                        if (choices.isEmpty()) item {
                            Text(stringResource(R.string.widget_help))
                            TextButton(onClick = {
                                startActivity(Intent(this@WidgetSetup, MainActivity::class.java))
                                finish()
                            }) { Text(stringResource(R.string.widget_open)) }
                        }
                        items(choices, key = { it.key }) { target ->
                            FilledTonalButton(onClick = {
                                LightWidget.bind(this@WidgetSetup, id, target.key)
                                setResult(RESULT_OK, result)
                                finish()
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) { Text(target.name) }
                        }
                        item { TextButton(onClick = { finish() }) { Text(stringResource(R.string.cancel)) } }
                    }
                }
            }
        }
    }
}

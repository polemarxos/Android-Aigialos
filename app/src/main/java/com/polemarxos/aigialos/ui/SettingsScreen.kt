package com.polemarxos.aigialos.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.polemarxos.aigialos.R
import com.polemarxos.aigialos.data.DebugLog
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.Settings
import com.polemarxos.aigialos.data.ThemeMode

@Composable
fun SettingsScreen(settings: Settings, status: Status, actions: Actions, data: com.polemarxos.aigialos.data.AppData = com.polemarxos.aigialos.data.AppData()) {
    var showLog by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Section(stringResource(R.string.language)) {
            ChipRow(listOf("" to stringResource(R.string.lang_system), "el" to "Ελληνικά", "en" to "English"), status.language) { actions.setLanguage(it) }
        }
        Section(stringResource(R.string.theme)) {
            ChipRow(
                listOf(ThemeMode.SYSTEM to stringResource(R.string.theme_system), ThemeMode.LIGHT to stringResource(R.string.theme_light), ThemeMode.DARK to stringResource(R.string.theme_dark)),
                settings.theme,
            ) { m -> Prefs.update { it.copy(theme = m) } }
            if (Build.VERSION.SDK_INT >= 31) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dynamic_color), Modifier.weight(1f))
                Switch(settings.dynamicColor, { v -> Prefs.update { it.copy(dynamicColor = v) } })
            }
        }
        Section(stringResource(R.string.about)) {
            Text(stringResource(R.string.version, status.version), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodySmall)
            if (data.listUpdated.isNotEmpty()) Text(
                stringResource(R.string.list_info, data.beaches.size, data.listUpdated.split('-').reversed().joinToString("/")),
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.sources_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row {
                TextButton(onClick = actions::checkUpdates) { Text(stringResource(R.string.check_updates)) }
                TextButton(onClick = { showLog = true }) { Text(stringResource(R.string.debug_log)) }
            }
        }
    }
    if (showLog) AlertDialog(
        onDismissRequest = { showLog = false },
        title = { Text(stringResource(R.string.debug_log)) },
        text = {
            SelectionContainer {
                Text(DebugLog.text().ifBlank { "—" }, Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = { TextButton(onClick = { actions.copyLog() }) { Text(stringResource(R.string.copy)) } },
        dismissButton = { TextButton(onClick = { showLog = false }) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun Section(title: String, body: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            body()
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(items: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (v, label) -> FilterChip(selected == v, { onPick(v) }, label = { Text(label) }) }
    }
}

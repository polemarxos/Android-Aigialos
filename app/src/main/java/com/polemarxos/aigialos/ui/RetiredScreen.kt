package com.polemarxos.aigialos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.polemarxos.aigialos.R

/** What the retired-app screen can do. */
interface RetiredActions {
    fun getFaros() {}
    fun openFaros() {}
    fun uninstall() {}
    object None : RetiredActions
}

/**
 * Aigialos' last version: its beaches now live in Φάρος, so the whole app is this one page
 * (the user's pick "Α1"). Nothing here needs the Aigialos repository, which will be deleted.
 */
@Composable
fun RetiredScreen(farosInstalled: Boolean, actions: RetiredActions) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(Modifier.widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.faros_icon), null, Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)))
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.retired_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.retired_text), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(28.dp))
                if (farosInstalled) {
                    Button(actions::openFaros, Modifier.fillMaxWidth()) { Text(stringResource(R.string.retired_open_faros)) }
                } else {
                    Button(actions::getFaros, Modifier.fillMaxWidth()) { Text(stringResource(R.string.retired_get_faros)) }
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.retired_after), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(actions::uninstall) { Text(stringResource(R.string.retired_uninstall)) }
            }
        }
    }
}

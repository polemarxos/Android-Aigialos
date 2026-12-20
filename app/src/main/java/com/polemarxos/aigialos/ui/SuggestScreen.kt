package com.polemarxos.aigialos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.polemarxos.aigialos.R
import com.polemarxos.aigialos.data.ATHENS
import com.polemarxos.aigialos.data.AppData
import com.polemarxos.aigialos.data.Geo
import com.polemarxos.aigialos.data.LocState
import com.polemarxos.aigialos.data.Pick
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.Recommend
import com.polemarxos.aigialos.data.Settings
import com.polemarxos.aigialos.data.Sky
import com.polemarxos.aigialos.data.When
import java.time.Instant

@Composable
fun SuggestScreen(data: AppData, settings: Settings, actions: Actions, now: Long, whenGo: When, onWhen: (When) -> Unit) {
    val time = whenGo.time(now)
    val maxKm = if (data.loc == null) null else settings.maxKm
    val picks = remember(data, maxKm, time) {
        val p = Recommend.picks(data.beaches, data::forecast, data.loc, maxKm, time)
        if (p.isEmpty() && maxKm != null && data.weather.isNotEmpty()) Recommend.picks(data.beaches, data::forecast, data.loc, null, time) to true
        else p to false
    }
    val (list, widened) = picks
    val month = Instant.ofEpochMilli(now).atZone(ATHENS).monthValue

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (data.weatherTime > 0) stringResource(R.string.updated_at, Texts.time(data.weatherTime)) else stringResource(R.string.subtitle),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = actions::refresh) { Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh)) }
            }
        }
        item {
            Text(stringResource(R.string.when_go), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(When.NOW to R.string.when_now, When.IN_3H to R.string.when_3h, When.TOMORROW_MORNING to R.string.when_tm, When.TOMORROW_AFTERNOON to R.string.when_ta)
                    .forEach { (w, l) -> FilterChip(whenGo == w, { onWhen(w) }, label = { Text(stringResource(l)) }) }
            }
            if (data.loc != null) {
                Spacer(Modifier.size(4.dp))
                Text(stringResource(R.string.how_far), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Recommend.distances.forEach { d ->
                        FilterChip(settings.maxKm == d, { Prefs.update { it.copy(maxKm = d) } },
                            label = { Text(if (d == null) stringResource(R.string.all_greece) else stringResource(R.string.within_km, d)) })
                    }
                }
            }
        }
        if (data.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(stringResource(R.string.loading_weather, data.beaches.size), style = MaterialTheme.typography.bodySmall) }
        data.error?.let { e ->
            item {
                Notice(Icons.Outlined.Info, stringResource(R.string.weather_error, e)) { TextButton(onClick = actions::refresh) { Text(stringResource(R.string.retry)) } }
            }
        }
        if (data.loc == null) {
            item {
                Notice(Icons.Outlined.LocationOff, stringResource(if (data.locState == LocState.SEARCHING) R.string.finding_location else R.string.no_location)) {
                    if (data.locState != LocState.SEARCHING) TextButton(onClick = actions::askLocation) { Text(stringResource(R.string.allow_location)) }
                }
            }
        }
        if (month in 11..12 || month in 1..4) item { Notice(Icons.Outlined.Info, stringResource(R.string.off_season)) {} }
        if (widened && maxKm != null) item { Notice(Icons.Outlined.Info, stringResource(R.string.none_in_range, maxKm)) {} }
        val best = list.firstOrNull()
        if (best != null) {
            item { BestCard(best, whenGo, actions) }
            if (list.size > 1) item { Text(stringResource(R.string.other_picks), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(list.drop(1), key = { it.beach.id }) { p -> PickRow(p, actions) }
        } else if (!data.loading && data.weather.isEmpty() && data.error == null) {
            item { Text(stringResource(R.string.no_weather_yet), style = MaterialTheme.typography.bodyMedium) }
        }
        item {
            Text(stringResource(R.string.data_credit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Notice(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, action: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            action()
        }
    }
}

@Composable
private fun BestCard(p: Pick, whenGo: When, actions: Actions) {
    val greek = Texts.isGreek(LocalContext.current)
    val h = p.hour
    ElevatedCard(
        Modifier.fillMaxWidth().clickable { actions.open(p.beach) },
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(if (whenGo == When.NOW) R.string.best_pick else R.string.best_pick_later), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.beach.name(greek), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(p.beach.municipality(greek) + " · " + p.beach.area(greek), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(8.dp))
                BfBadge(h.bf, 56.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WindArrow(h.dir, MaterialTheme.colorScheme.onPrimaryContainer)
                Text(windLine(h), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            StatGrid {
                Stat(WavesIcon, stringResource(R.string.waves), h.wave?.let { Texts.waves(it) } ?: "–")
                Stat(Icons.Outlined.Thermostat, stringResource(R.string.sea_temp), h.sea?.let { Texts.deg(it) } ?: "–")
                Stat(Texts.skyIcon(Sky.of(h.code)), stringResource(Texts.skyText(Sky.of(h.code))), Texts.deg(h.temp))
                p.km?.let { Stat(Icons.Outlined.Place, stringResource(R.string.distance), Geo.distText(it)) }
            }
            ReasonChips(p.reasons)
            ButtonRow {
                Button(onClick = { actions.navigate(p.beach) }) {
                    Icon(Icons.Outlined.Directions, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.navigate))
                }
                OutlinedButton(onClick = { actions.showOnMap(p.beach) }) {
                    Icon(Icons.Outlined.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.on_map))
                }
            }
        }
    }
}

@Composable
fun PickRow(p: Pick, actions: Actions) {
    val greek = Texts.isGreek(LocalContext.current)
    Card(Modifier.fillMaxWidth().clickable { actions.open(p.beach) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BfBadge(p.hour.bf, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.beach.name(greek), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(p.beach.area(greek), p.km?.let { Geo.distText(it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WindArrow(p.hour.dir, size = 14.dp)
                    Text(listOfNotNull(
                        com.polemarxos.aigialos.data.Compass.short(p.hour.dir, greek),
                        p.hour.wave?.let { Texts.waves(it) },
                        p.hour.sea?.let { stringResource(R.string.sea_short, Texts.deg(it)) },
                    ).joinToString(" · "), style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(onClick = { actions.navigate(p.beach) }) { Icon(Icons.Outlined.Directions, stringResource(R.string.navigate), tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

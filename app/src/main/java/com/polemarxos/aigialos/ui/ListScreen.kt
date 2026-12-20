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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.polemarxos.aigialos.R
import com.polemarxos.aigialos.data.AppData
import com.polemarxos.aigialos.data.Compass
import com.polemarxos.aigialos.data.Geo
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.Settings
import com.polemarxos.aigialos.data.SortBy
import java.text.Normalizer
import java.util.Locale

/** Lower case without accents, so "χανια" finds "Χανιά". */
fun fold(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('ς', 'σ')

@Composable
fun ListScreen(data: AppData, settings: Settings, actions: Actions, now: Long) {
    val greek = Texts.isGreek(LocalContext.current)
    var query by rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val sort = if (settings.sort == SortBy.DISTANCE && data.loc == null) SortBy.NAME else settings.sort
    val rows = remember(data, query, sort, now / 600_000L, greek) {
        val q = fold(query.trim())
        data.beaches.asSequence()
            .filter { q.isEmpty() || fold(it.el + " " + it.en + " " + it.dm + " " + it.dmEn + " " + it.pe + " " + it.peEn).contains(q) }
            .map { Triple(it, data.forecast(it)?.at(now), data.km(it)) }
            .sortedWith(
                when (sort) {
                    SortBy.DISTANCE -> compareBy { it.third ?: 0.0 }
                    SortBy.WIND -> compareBy<Triple<com.polemarxos.aigialos.data.Beach, com.polemarxos.aigialos.data.Hour?, Double?>> { it.second?.wind ?: 999.0 }
                        .thenBy { it.second?.wave ?: 9.0 }.thenBy { it.third ?: 0.0 }
                    SortBy.NAME -> compareBy(java.text.Collator.getInstance(Locale.forLanguageTag(if (greek) "el" else "en"))) { it.first.name(greek) }
                },
            ).toList()
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
            placeholder = { Text(stringResource(R.string.search)) }, singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, stringResource(R.string.clear)) } },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(SortBy.DISTANCE to R.string.sort_distance, SortBy.WIND to R.string.sort_wind, SortBy.NAME to R.string.sort_name).forEach { (s, l) ->
                FilterChip(sort == s, {
                    if (s == SortBy.DISTANCE && data.loc == null) actions.askLocation()
                    Prefs.update { it.copy(sort = s) }
                }, label = { Text(stringResource(l)) })
            }
            Text(pluralStringResource(R.plurals.beaches, rows.size, rows.size), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(rows, key = { it.first.id }) { (b, h, km) ->
                Row(Modifier.fillMaxWidth().clickable { actions.open(b) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BfBadge(h?.bf, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.name(greek), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(b.municipality(greek) + " · " + b.area(greek), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (h != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            WindArrow(h.dir, size = 14.dp)
                            Text(listOfNotNull(Compass.short(h.dir, greek), h.wave?.let { Texts.waves(it) }, Texts.deg(h.temp)).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    km?.let { Text(Geo.distText(it), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                }
                HorizontalDivider(Modifier.padding(start = 66.dp))
            }
        }
    }
}


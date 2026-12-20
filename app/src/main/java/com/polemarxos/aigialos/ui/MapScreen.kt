package com.polemarxos.aigialos.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.polemarxos.aigialos.R
import com.polemarxos.aigialos.data.AppData
import com.polemarxos.aigialos.data.Beach
import com.polemarxos.aigialos.data.Geo
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private val iconCache = HashMap<String, BitmapDrawable>()

/** Round marker with the Beaufort number, in the Beaufort colour (grey while the wind is unknown). */
private fun bfMarker(context: Context, bf: Int?, big: Boolean): BitmapDrawable = iconCache.getOrPut("$bf/$big") {
    val d = context.resources.displayMetrics.density
    val s = ((if (big) 34f else 24f) * d).toInt()
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(s / 2f, s / 2f, s / 2f, p)
    p.color = bf?.let { Texts.bfColor(it).toArgb() } ?: android.graphics.Color.rgb(120, 130, 145)
    c.drawCircle(s / 2f, s / 2f, s / 2f - 2 * d, p)
    p.color = android.graphics.Color.WHITE
    p.textAlign = Paint.Align.CENTER
    p.typeface = Typeface.DEFAULT_BOLD
    p.textSize = s * 0.5f
    c.drawText(bf?.toString() ?: "?", s / 2f, s / 2f - (p.descent() + p.ascent()) / 2, p)
    BitmapDrawable(context.resources, bmp)
}

private fun meMarker(context: Context, color: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val s = (18 * d).toInt()
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(s / 2f, s / 2f, s / 2f, p)
    p.color = color
    c.drawCircle(s / 2f, s / 2f, s / 2f - 3 * d, p)
    return BitmapDrawable(context.resources, bmp)
}

@Composable
fun MapScreen(data: AppData, actions: Actions, now: Long, focus: MapFocus?) {
    val context = LocalContext.current
    val greek = Texts.isGreek(context)
    var picked by remember { mutableStateOf<Beach?>(null) }
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 5.5
            maxZoomLevel = 18.0
            controller.setZoom(6.6)
            controller.setCenter(GeoPoint(38.3, 24.0))
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    LaunchedEffect(focus?.stamp, data.loc == null) {
        if (focus != null) {
            map.controller.setZoom(12.5)
            map.controller.setCenter(GeoPoint(focus.lat, focus.lon))
            picked = data.beaches.firstOrNull { it.id == focus.id }
        } else data.loc?.let {
            map.controller.setZoom(10.0)
            map.controller.setCenter(GeoPoint(it.lat, it.lon))
        }
    }
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    LaunchedEffect(data.weather, data.loc, now / 600_000L, picked?.id) {
        map.overlays.clear()
        // Calmest drawn last so they sit on top where markers overlap.
        data.beaches.map { it to data.forecast(it)?.at(now) }.sortedByDescending { it.second?.bf ?: 99 }.forEach { (b, h) ->
            map.overlays += Marker(map).apply {
                position = GeoPoint(b.lat, b.lon)
                icon = bfMarker(context, h?.bf, b.id == picked?.id)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setOnMarkerClickListener { _, _ -> picked = b; true }
            }
        }
        data.loc?.let { me ->
            map.overlays += Marker(map).apply {
                position = GeoPoint(me.lat, me.lon)
                icon = meMarker(context, primary)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setInfoWindow(null)
            }
        }
        map.invalidate()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ map }, Modifier.fillMaxSize())
        Legend(Modifier.align(Alignment.TopStart).padding(8.dp))
        SmallFloatingActionButton(
            onClick = {
                val me = data.loc
                if (me == null) actions.askLocation() else { map.controller.setZoom(11.0); map.controller.animateTo(GeoPoint(me.lat, me.lon)) }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        ) { Icon(Icons.Default.MyLocation, stringResource(R.string.my_location)) }
        Text(stringResource(R.string.osm_credit), Modifier.align(Alignment.BottomStart).padding(6.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        picked?.let { b ->
            val h = data.forecast(b)?.at(now)
            Surface(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                shape = MaterialTheme.shapes.large, tonalElevation = 6.dp, shadowElevation = 6.dp,
            ) {
                Box {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BfBadge(h?.bf, 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f).padding(end = 28.dp)) {
                                Text(b.name(greek), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(listOfNotNull(b.area(greek), data.km(b)?.let { Geo.distText(it) }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (h != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WindArrow(h.dir)
                            Text(windLine(h) + (h.wave?.let { " · " + stringResource(R.string.waves) + " " + Texts.waves(it) } ?: ""),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        ButtonRow {
                            Button(onClick = { actions.navigate(b) }) {
                                Icon(Icons.Outlined.Directions, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.navigate))
                            }
                            OutlinedButton(onClick = { actions.open(b) }) { Text(stringResource(R.string.details)) }
                        }
                    }
                    IconButton(onClick = { picked = null }, modifier = Modifier.align(Alignment.TopEnd).size(40.dp)) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, tonalElevation = 3.dp, shadowElevation = 2.dp) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.beaufort), style = MaterialTheme.typography.labelSmall)
            listOf(2, 3, 4, 5, 6, 8).forEach { bf ->
                Surface(color = Texts.bfColor(bf), shape = MaterialTheme.shapes.extraSmall) {
                    Text(if (bf == 2) "0-2" else if (bf == 6) "6-7" else if (bf == 8) "8+" else "$bf",
                        Modifier.padding(horizontal = 5.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

package com.polemarxos.aigialos

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.polemarxos.aigialos.data.ATHENS
import com.polemarxos.aigialos.data.AppData
import com.polemarxos.aigialos.data.Forecast
import com.polemarxos.aigialos.data.Hour
import com.polemarxos.aigialos.data.LatLon
import com.polemarxos.aigialos.data.LocState
import com.polemarxos.aigialos.data.Repo
import com.polemarxos.aigialos.data.Settings
import com.polemarxos.aigialos.data.ThemeMode
import com.polemarxos.aigialos.net.Weather
import com.polemarxos.aigialos.ui.AigialosTheme
import com.polemarxos.aigialos.ui.Status
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Demo data: a July noon in Athens with made-up but believable winds (meltemi in the Aegean, calm Ionian). */
object Demo {
    val now: Long = LocalDateTime.of(2026, 7, 15, 12, 10).atZone(ATHENS).toInstant().toEpochMilli()
    private const val H = 3600_000L
    val me = LatLon(37.905, 23.745)

    val beaches = Repo.parseBeaches(File("src/main/assets/beaches.json").readText())

    private fun baseWind(lat: Double, lon: Double): Double = when {
        lon < 21.6 -> 7.0                                   // Ionian
        lat > 40.0 -> 11.0                                  // north
        lon in 24.2..26.8 && lat in 36.2..38.2 -> 34.0      // Cyclades meltemi
        lat < 35.6 -> 14.0                                  // south Crete
        lon > 26.8 -> 24.0                                  // Dodecanese / east
        lat in 37.6..38.2 && lon in 23.4..24.1 -> 17.0      // Attica
        else -> 16.0
    }

    private fun forecast(key: String, lat: Double, lon: Double): Forecast {
        val start = now - (now % H) - 2 * H
        val jitter = (abs(key.hashCode()) % 9 - 4).toDouble()
        val base = (baseWind(lat, lon) + jitter).coerceAtLeast(2.0)
        return Forecast((0 until 50).map { i ->
            val t = start + i * H
            val hourOfDay = ((t / H) + 3) % 24
            val wind = (base * (0.75 + 0.35 * sin((hourOfDay - 8) / 24.0 * 2 * PI))).coerceAtLeast(1.0)
            Hour(t, wind, wind * 1.45, if (lon > 24 && lat < 38.5) 15 else 300 + (abs(key.hashCode()) % 40), 29.0 + 3 * sin((hourOfDay - 9) / 24.0 * 2 * PI),
                if (i % 17 == 9) 2 else 0, (wind / 60.0).coerceAtMost(1.6), 24.5 + (lat < 37).compareTo(false) * 1.5)
        })
    }

    val weather: Map<String, Forecast> = Weather.points(beaches).associate { it.key to forecast(it.key, it.lat, it.lon) }

    val data = AppData(beaches, weather, now - 14 * 60_000L, loc = me, locState = LocState.OK, listUpdated = "2026-12-20")
    val noLocation = data.copy(loc = null, locState = LocState.NO_PERMISSION)
    val empty = AppData(beaches, loc = null, locState = LocState.NO_PERMISSION, error = "HTTP 429 Daily API request limit exceeded")

    val settings = Settings(dynamicColor = false, maxKm = 50)
    val status = Status(language = "", version = "1.0.0")
}

class Shooter(private val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>) {
    private val content = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var started = false
    var outDir: File = File(System.getProperty("outDir") ?: ".", "app/build/layout").apply { mkdirs() }
    var enabled = System.getProperty("screenshots") == "true"

    fun show(lang: String, dark: Boolean, fontScale: Float, body: @Composable () -> Unit) {
        content.value = {
            val base = LocalContext.current
            val cfg = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag(lang))
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            }
            val ctx: Context = base.createConfigurationContext(cfg)
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides cfg,
                LocalDensity provides Density(d.density, fontScale),
            ) {
                AigialosTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, dynamic = false) { body() }
            }
        }
        if (!started) {
            started = true
            rule.setContent { content.value?.invoke() }
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
    }

    fun save(name: String) {
        if (!enabled) return
        draw(name, rule.activity.window.decorView)
    }

    fun saveDialog(name: String) {
        val dialog = ShadowDialog.getLatestDialog() ?: error("no dialog for $name")
        if (enabled) draw(name, dialog.window!!.decorView)
        dialog.dismiss()
        rule.waitForIdle()
    }

    private fun draw(name: String, view: View) {
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.GRAY)
        view.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

package com.polemarxos.aigialos.data

import android.content.Context
import android.content.SharedPreferences
import com.polemarxos.aigialos.net.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class SortBy { DISTANCE, WIND, NAME }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    /** Recommendation radius in km, null = all of Greece. */
    val maxKm: Int? = 50,
    val sort: SortBy = SortBy.DISTANCE,
)

object Prefs {
    private var sp: SharedPreferences? = null
    private val _s = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _s.asStateFlow()

    fun init(c: Context) {
        val p = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
        sp = p
        _s.value = Settings(
            theme = runCatching { ThemeMode.valueOf(p.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = p.getBoolean("dynamic", false),
            maxKm = p.getInt("maxKm", 50).takeIf { it > 0 },
            sort = runCatching { SortBy.valueOf(p.getString("sort", "DISTANCE")!!) }.getOrDefault(SortBy.DISTANCE),
        )
    }

    fun update(f: (Settings) -> Settings) {
        val s = f(_s.value)
        _s.value = s
        sp?.edit()?.putString("theme", s.theme.name)?.putBoolean("dynamic", s.dynamicColor)
            ?.putInt("maxKm", s.maxKm ?: 0)?.putString("sort", s.sort.name)?.apply()
    }

    fun setForTest(s: Settings) { _s.value = s }

    fun long(key: String) = sp?.getLong(key, 0L) ?: 0L
    fun putLong(key: String, v: Long) { sp?.edit()?.putLong(key, v)?.apply() }
}

enum class LocState { UNKNOWN, NO_PERMISSION, SEARCHING, OK, OFF }

data class AppData(
    val beaches: List<Beach> = emptyList(),
    /** Weather per grid cell, see [Weather.cellKey]. */
    val weather: Map<String, Forecast> = emptyMap(),
    val weatherTime: Long = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val loc: LatLon? = null,
    val locState: LocState = LocState.UNKNOWN,
) {
    fun forecast(b: Beach): Forecast? = weather[Weather.cellKey(b.lat, b.lon)]
    fun km(b: Beach): Double? = loc?.let { Geo.km(it, b.lat, b.lon) }
}

/** App state in one place: the bundled beach list, cached weather and the phone's position. */
object Repo {
    const val FRESH_MS = 30 * 60_000L
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()
    private var cacheFile: File? = null

    fun setForTest(d: AppData) { _data.value = d }

    fun loadBeaches(c: Context) {
        if (_data.value.beaches.isNotEmpty()) return
        val json = c.assets.open("beaches.json").bufferedReader().use { it.readText() }
        _data.update { it.copy(beaches = parseBeaches(json)) }
        cacheFile = File(c.filesDir, "weather.json")
        runCatching {
            val (t, map) = Weather.fromJson(cacheFile!!.readText())
            // An old forecast still says what tomorrow looks like; drop it only after two days.
            if (System.currentTimeMillis() - t < 48 * 3600_000L) _data.update { it.copy(weather = map, weatherTime = t) }
        }
    }

    fun parseBeaches(json: String): List<Beach> {
        val a = JSONObject(json).getJSONArray("beaches")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Beach(o.getString("id"), o.getString("el"), o.getString("en"), o.getString("dm"), o.getString("dmEn"),
                o.getString("pe"), o.getString("peEn"), o.getDouble("lat"), o.getDouble("lon"))
        }
    }

    fun setLocation(loc: LatLon?, state: LocState) = _data.update { it.copy(loc = loc ?: it.loc, locState = state) }

    fun needsWeather(now: Long = System.currentTimeMillis()) = now - _data.value.weatherTime > FRESH_MS

    suspend fun refreshWeather(force: Boolean = false) {
        val d = _data.value
        if (d.loading || (!force && !needsWeather())) return
        _data.update { it.copy(loading = true, error = null) }
        try {
            val map = Weather.fetch(Weather.points(d.beaches)) { DebugLog.add(it) }
            val now = System.currentTimeMillis()
            _data.update { it.copy(weather = map, weatherTime = now, loading = false) }
            withContext(Dispatchers.IO) { runCatching { cacheFile?.writeText(Weather.toJson(now, map)) } }
        } catch (e: Exception) {
            DebugLog.add("weather failed: $e")
            _data.update { it.copy(loading = false, error = e.message ?: e.javaClass.simpleName) }
        }
    }
}

/** Last lines of what the app did (requests, location, errors), for Settings → About → Debug log. */
object DebugLog {
    private val lines = ArrayDeque<String>()
    fun add(s: String) = synchronized(lines) {
        val t = java.time.LocalTime.now(ATHENS).withNano(0)
        lines.addFirst("$t $s")
        while (lines.size > 300) lines.removeLast()
    }
    fun text(): String = synchronized(lines) { lines.joinToString("\n") }
    fun clear() = synchronized(lines) { lines.clear() }
}

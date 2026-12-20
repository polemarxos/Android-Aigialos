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
    /** Date of the beach list in use (yyyy-mm-dd), from the app or downloaded later. */
    val listUpdated: String = "",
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

    /** The beach list on GitHub, kept up to date every week by the "Beach list" workflow. */
    const val LIST_URL = "https://raw.githubusercontent.com/polemarxos/Android-Aigialos/main/data/beaches.json"
    private var listFile: File? = null

    data class BeachList(val updated: String, val beaches: List<Beach>)

    fun loadBeaches(c: Context) {
        if (_data.value.beaches.isNotEmpty()) return
        listFile = File(c.filesDir, "beaches.json")
        val bundled = parseList(c.assets.open("beaches.json").bufferedReader().use { it.readText() })
        // A list downloaded earlier wins when it is newer than the one inside the app.
        val downloaded = runCatching { parseList(listFile!!.readText()) }.getOrNull()?.takeIf { valid(it) && it.updated > bundled.updated }
        val list = downloaded ?: bundled
        _data.update { it.copy(beaches = list.beaches, listUpdated = list.updated) }
        cacheFile = File(c.filesDir, "weather.json")
        runCatching {
            val (t, map) = Weather.fromJson(cacheFile!!.readText())
            // An old forecast still says what tomorrow looks like; drop it only after two days.
            if (System.currentTimeMillis() - t < 48 * 3600_000L) _data.update { it.copy(weather = map, weatherTime = t) }
        }
    }

    fun parseList(json: String) = BeachList(JSONObject(json).optString("updated", ""), parseBeaches(json))

    /** A downloaded list is used only if it looks right; otherwise the app keeps the one it has. */
    fun valid(l: BeachList): Boolean =
        l.updated.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && l.beaches.size >= 300 &&
            l.beaches.map { it.id }.toSet().size == l.beaches.size &&
            l.beaches.all { it.lat in 34.7..41.8 && it.lon in 19.3..29.7 && it.el.isNotBlank() && it.pe.isNotBlank() }

    /** Once a day: download the newest beach list from GitHub and use it if it is newer and valid. */
    suspend fun syncBeaches(force: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!force && now - Prefs.long("lastListCheck") < 24 * 3600_000L) return false
        try {
            val json = withContext(Dispatchers.IO) {
                val c = java.net.URL(LIST_URL).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.setRequestProperty("User-Agent", "Aigialos/${com.polemarxos.aigialos.BuildConfig.VERSION_NAME}")
                try {
                    if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
                    c.inputStream.bufferedReader().use { it.readText() }
                } finally { c.disconnect() }
            }
            val l = parseList(json)
            Prefs.putLong("lastListCheck", now)
            when {
                !valid(l) -> DebugLog.add("beach list: downloaded list rejected (${l.beaches.size} beaches, ${l.updated})")
                l.updated <= _data.value.listUpdated -> DebugLog.add("beach list: up to date (${_data.value.listUpdated})")
                else -> {
                    withContext(Dispatchers.IO) { listFile?.writeText(json) }
                    DebugLog.add("beach list: ${_data.value.beaches.size} → ${l.beaches.size} beaches (${l.updated})")
                    _data.update { it.copy(beaches = l.beaches, listUpdated = l.updated) }
                    return true
                }
            }
        } catch (e: Exception) {
            DebugLog.add("beach list check failed: ${e.message ?: e.javaClass.simpleName}")
        }
        return false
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

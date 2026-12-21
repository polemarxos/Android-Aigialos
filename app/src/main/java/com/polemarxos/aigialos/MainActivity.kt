package com.polemarxos.aigialos

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.polemarxos.aigialos.data.Beach
import com.polemarxos.aigialos.data.DebugLog
import com.polemarxos.aigialos.data.LatLon
import com.polemarxos.aigialos.data.LocState
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.Repo
import com.polemarxos.aigialos.data.When
import com.polemarxos.aigialos.location.Locator
import com.polemarxos.aigialos.ui.Actions
import com.polemarxos.aigialos.ui.AigialosTheme
import com.polemarxos.aigialos.ui.AppScreen
import com.polemarxos.aigialos.ui.MapFocus
import com.polemarxos.aigialos.ui.Status
import com.polemarxos.aigialos.ui.Tab
import com.polemarxos.aigialos.ui.UpdateState
import com.polemarxos.aigialos.ui.UpdateUi
import com.polemarxos.aigialos.update.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), Actions {

    private var tab by mutableStateOf(Tab.SUGGEST)
    private var selected by mutableStateOf<Beach?>(null)
    private var focus by mutableStateOf<MapFocus?>(null)
    private var whenGo by mutableStateOf(When.NOW)
    private var now by mutableLongStateOf(System.currentTimeMillis())
    private var status by mutableStateOf(Status())

    private val locationLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { findLocation() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UpdateUi.onDownload = { downloadUpdate(it) }
        savedInstanceState?.getString("tab")?.let { t -> runCatching { tab = Tab.valueOf(t) } }
        savedInstanceState?.getString("beach")?.let { id -> selected = Repo.data.value.beaches.firstOrNull { it.id == id } }

        // Last version: the beaches now live in Φάρος. Only the "moved to Faros" page; no update check,
        // no location, no weather, nothing that needs the Aigialos repository (it will be deleted).
        setContent {
            val settings by Prefs.settings.collectAsState()
            AigialosTheme(settings.theme, settings.dynamicColor) {
                com.polemarxos.aigialos.ui.RetiredScreen(installed(FAROS), retired)
            }
        }
    }

    private fun installed(pkg: String) = packageManager.getLaunchIntentForPackage(pkg) != null

    private val retired = object : com.polemarxos.aigialos.ui.RetiredActions {
        // Faros' page on the apps site (Greek or English), with its download and screenshots.
        override fun getFaros() { openSafely(Intent(Intent.ACTION_VIEW, Uri.parse(if (resources.configuration.locales[0].language == "el") FAROS_PAGE_EL else FAROS_PAGE_EN))) }
        override fun openFaros() { packageManager.getLaunchIntentForPackage(FAROS)?.let { openSafely(it) } }
        override fun uninstall() { openSafely(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))) }
    }

    companion object {
        const val FAROS = "com.polemarxos.faros"
        const val FAROS_PAGE_EL = "https://polemarxos.github.io/app/faros/"
        const val FAROS_PAGE_EN = "https://polemarxos.github.io/en/app/faros/"
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("tab", tab.name)
        selected?.let { outState.putString("beach", it.id) }
    }

    override fun onResume() {
        super.onResume()
        // Recompose so the buttons follow whether Faros is installed now.
        if (resumed++ > 0) recreate()
    }

    private var resumed = 0

    private var startChecked = false

    /**
     * Every start: look for a newer version and, if there is one, download it straight away and open
     * Android's install screen (Android always asks for that one tap). Without permission to install,
     * the update window explains it instead.
     */
    private fun updateAtStart() {
        lifecycleScope.launch {
            val result = runCatching { Updater.check() }
            result.onFailure { DebugLog.add("update at start failed: ${it.message ?: it.javaClass.simpleName}") }
            if (result.isFailure) return@launch
            Prefs.putLong("lastUpdateCheck", System.currentTimeMillis())
            val release = result.getOrNull()
            DebugLog.add("update at start: ${release?.let { "new version ${it.version}, downloading" } ?: "up to date"}")
            if (release == null) return@launch
            if (Updater.canInstall(this@MainActivity)) downloadUpdate(release) else UpdateUi.state = UpdateState.Available(release)
        }
    }

    private fun findLocation() {
        if (!Locator.hasPermission(this)) {
            Repo.setLocation(null, LocState.NO_PERMISSION)
            return
        }
        Repo.setLocation(null, LocState.SEARCHING)
        lifecycleScope.launch {
            val l = Locator.current(this@MainActivity)
            DebugLog.add("location: ${l?.let { "%.3f, %.3f ±%.0f m".format(it.latitude, it.longitude, it.accuracy) } ?: "none"}")
            Repo.setLocation(l?.let { LatLon(it.latitude, it.longitude) }, if (l != null) LocState.OK else LocState.OFF)
        }
    }

    override fun askLocation() {
        if (Locator.hasPermission(this)) findLocation()
        else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    override fun refresh() {
        now = System.currentTimeMillis()
        lifecycleScope.launch { Repo.refreshWeather(force = true) }
        if (Locator.hasPermission(this)) findLocation()
    }

    override fun navigate(b: Beach) {
        val nav = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${b.lat},${b.lon}")).setPackage("com.google.android.apps.maps")
        if (!openSafely(nav)) openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${b.lat},${b.lon}")))
    }

    override fun open(b: Beach?) { selected = b }

    override fun showOnMap(b: Beach) {
        selected = null
        focus = MapFocus(b.lat, b.lon, b.id)
        tab = Tab.MAP
    }

    override fun openUrl(url: String) { openSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    override fun setLanguage(tag: String) {
        AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
    }

    override fun copyLog() {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Aigialos log", "Aigialos ${BuildConfig.VERSION_NAME}\n" + DebugLog.text()))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    override fun checkUpdates() {
        UpdateUi.state = UpdateState.Checking
        lifecycleScope.launch {
            UpdateUi.state = try {
                Updater.check()?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Quiet check when the app comes to the front, at most once an hour; shows the window only for a new version. */
    private fun autoCheckUpdate() {
        val t = System.currentTimeMillis()
        if (t - Prefs.long("lastUpdateCheck") < 60 * 60 * 1000L) return
        lifecycleScope.launch {
            val result = runCatching { Updater.check() }
            result.onFailure { DebugLog.add("update check failed: ${it.message ?: it.javaClass.simpleName}") }
            if (result.isFailure) return@launch
            Prefs.putLong("lastUpdateCheck", t)
            val release = result.getOrNull()
            DebugLog.add("update check: ${release?.let { "new version ${it.version}" } ?: "up to date"}")
            if (release != null && UpdateUi.state == null) UpdateUi.state = UpdateState.Available(release)
        }
    }

    private fun downloadUpdate(release: Updater.Release) {
        if (!Updater.canInstall(this)) {
            openSafely(Updater.allowInstallIntent(this))
            return
        }
        UpdateUi.state = UpdateState.Downloading(0f)
        lifecycleScope.launch {
            try {
                val apk = Updater.download(this@MainActivity, release) { UpdateUi.state = UpdateState.Downloading(it) }
                UpdateUi.state = null
                Updater.install(this@MainActivity, apk)
            } catch (e: Exception) {
                UpdateUi.state = UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun openSafely(intent: Intent): Boolean = try {
        startActivity(intent); true
    } catch (e: Exception) {
        false
    }
}

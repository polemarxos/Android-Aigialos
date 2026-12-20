package com.polemarxos.aigialos.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.polemarxos.aigialos.R
import com.polemarxos.aigialos.data.AppData
import com.polemarxos.aigialos.data.Beach
import com.polemarxos.aigialos.data.Settings
import com.polemarxos.aigialos.data.When

enum class Tab { SUGGEST, MAP, LIST, SETTINGS }

data class Status(val language: String = "", val version: String = "")

interface Actions {
    fun navigate(b: Beach) {}
    fun openUrl(url: String) {}
    fun askLocation() {}
    fun refresh() {}
    fun open(b: Beach?) {}
    fun showOnMap(b: Beach) {}
    fun setLanguage(tag: String) {}
    fun checkUpdates() {}
    fun copyLog() {}

    object None : Actions
}

/** Map position the map tab should show (from "On map" buttons). */
data class MapFocus(val lat: Double, val lon: Double, val id: String?, val stamp: Long = System.nanoTime())

@Composable
fun AppScreen(
    tab: Tab,
    onTab: (Tab) -> Unit,
    data: AppData,
    settings: Settings,
    status: Status,
    actions: Actions,
    now: Long,
    selected: Beach? = null,
    focus: MapFocus? = null,
    whenGo: When = When.NOW,
    onWhen: (When) -> Unit = {},
) {
    // Below 360 dp (width / font scale) only the chosen tab shows its name.
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / androidx.compose.ui.platform.LocalDensity.current.fontScale < 360
    if (selected != null) {
        BeachScreen(selected, data, now, actions)
        return
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple(Tab.SUGGEST, Icons.Outlined.AutoAwesome, R.string.tab_suggest),
                    Triple(Tab.MAP, Icons.Outlined.Map, R.string.tab_map),
                    Triple(Tab.LIST, Icons.Outlined.FormatListBulleted, R.string.tab_list),
                    Triple(Tab.SETTINGS, Icons.Outlined.Settings, R.string.tab_settings),
                ).forEach { (t, icon, label) ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { onTab(t) },
                        icon = { Icon(icon, null) },
                        label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        alwaysShowLabel = !narrow,
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                Tab.SUGGEST -> SuggestScreen(data, settings, actions, now, whenGo, onWhen)
                Tab.MAP -> MapScreen(data, actions, now, focus)
                Tab.LIST -> ListScreen(data, settings, actions, now)
                Tab.SETTINGS -> SettingsScreen(settings, status, actions, data)
            }
        }
    }
    UpdateDialog()
}

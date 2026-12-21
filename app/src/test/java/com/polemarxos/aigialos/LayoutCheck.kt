package com.polemarxos.aigialos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.When
import com.polemarxos.aigialos.ui.Actions
import com.polemarxos.aigialos.ui.AppScreen
import com.polemarxos.aigialos.ui.Tab
import com.polemarxos.aigialos.ui.UpdateState
import com.polemarxos.aigialos.ui.UpdateUi
import com.polemarxos.aigialos.update.Updater
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * GUI check: every screen at 320 dp wide with 130 % text, English + Greek, light + dark.
 * ./gradlew testDebugUnitTest -Pscreenshots --tests '*LayoutCheck*'  → PNGs in app/build/layout
 * Without -Pscreenshots it still composes every screen (catches crashes).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w320dp-h1400dp-xhdpi")
class LayoutCheck {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun allScreens() {
        val shot = Shooter(rule)
        Prefs.setForTest(Demo.settings)
        val beach = Demo.beaches.first { it.el == "Βουλιαγμένη" }
        for (lang in listOf("el", "en")) for (dark in listOf(false, true)) {
            val tag = "$lang-${if (dark) "dark" else "light"}"
            fun show(name: String, body: @androidx.compose.runtime.Composable () -> Unit) {
                shot.show(lang, dark, 1.3f, body); shot.save("$tag-$name")
            }
            show("suggest") { AppScreen(Tab.SUGGEST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) }
            show("suggest-tomorrow") { AppScreen(Tab.SUGGEST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now, whenGo = When.TOMORROW_AFTERNOON) }
            show("suggest-noloc") { AppScreen(Tab.SUGGEST, {}, Demo.noLocation, Demo.settings, Demo.status, Actions.None, Demo.now) }
            show("suggest-error") { AppScreen(Tab.SUGGEST, {}, Demo.empty, Demo.settings, Demo.status, Actions.None, Demo.now) }
            show("list") { AppScreen(Tab.LIST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) }
            show("map") { AppScreen(Tab.MAP, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) }
            show("beach") { AppScreen(Tab.LIST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now, selected = beach) }
            show("beach-noweather") { AppScreen(Tab.LIST, {}, Demo.empty, Demo.settings, Demo.status, Actions.None, Demo.now, selected = beach) }
            show("retired") { com.polemarxos.aigialos.ui.RetiredScreen(false, com.polemarxos.aigialos.ui.RetiredActions.None) }
            show("retired-faros") { com.polemarxos.aigialos.ui.RetiredScreen(true, com.polemarxos.aigialos.ui.RetiredActions.None) }
            show("settings") { AppScreen(Tab.SETTINGS, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) }
        }
        UpdateUi.state = UpdateState.Available(Updater.Release("1.1.0", "## What's new\n- Something better", "", 0))
        shot.show("el", false, 1.3f) { AppScreen(Tab.SUGGEST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) }
        shot.saveDialog("el-update")
        UpdateUi.state = null
    }
}

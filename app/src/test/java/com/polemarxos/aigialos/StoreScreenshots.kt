package com.polemarxos.aigialos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.ui.Actions
import com.polemarxos.aigialos.ui.AppScreen
import com.polemarxos.aigialos.ui.MapFocus
import com.polemarxos.aigialos.ui.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** README / store pictures (Greek): 1 Suggestion, 2 Map, 3 Beaches, 4 Beach → store/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class StoreScreenshots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun store() {
        if (System.getProperty("screenshots") != "true") return
        val root = File(System.getProperty("outDir") ?: ".")
        val shot = Shooter(rule)
        shot.outDir = File(root, "store/screenshots").apply { mkdirs() }
        Prefs.setForTest(Demo.settings)
        val beach = Demo.beaches.first { it.el == "Βουλιαγμένη" }
        val screens = listOf<@androidx.compose.runtime.Composable () -> Unit>(
            { AppScreen(Tab.SUGGEST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) },
            { AppScreen(Tab.MAP, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) },
            { AppScreen(Tab.LIST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now) },
            { AppScreen(Tab.LIST, {}, Demo.data, Demo.settings, Demo.status, Actions.None, Demo.now, selected = beach) },
        )
        screens.forEachIndexed { i, s -> shot.show("el", false, 1f, s); shot.save("${i + 1}") }
    }
}

package com.polemarxos.aigialos

import android.app.Application
import com.polemarxos.aigialos.data.Prefs
import com.polemarxos.aigialos.data.Repo
import org.osmdroid.config.Configuration

class AigialosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Repo.loadBeaches(this)
        Configuration.getInstance().apply {
            userAgentValue = "Aigialos/${BuildConfig.VERSION_NAME} (com.polemarxos.aigialos)"
            osmdroidBasePath = filesDir.resolve("osmdroid")
            osmdroidTileCache = cacheDir.resolve("tiles")
        }
    }
}

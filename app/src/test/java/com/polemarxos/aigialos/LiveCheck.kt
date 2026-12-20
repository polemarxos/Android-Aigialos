package com.polemarxos.aigialos

import com.polemarxos.aigialos.net.Weather
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** Talks to Open-Meteo for real: ./gradlew testDebugUnitTest -Plive --tests '*LiveCheck*' */
class LiveCheck {
    @Test fun openMeteo() {
        if (System.getProperty("live") != "true") return
        val pts = Weather.points(Demo.beaches).take(5)
        val log = StringBuilder()
        val map = runBlocking { Weather.fetch(pts) { log.appendLine(it) } }
        println(log)
        assertTrue(map.size == 5 && map.values.all { it.hours.size > 40 })
        println(map.values.first().hours.take(3))
    }
}

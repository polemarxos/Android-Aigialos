package com.polemarxos.aigialos

import com.polemarxos.aigialos.data.Beach
import com.polemarxos.aigialos.data.Beaufort
import com.polemarxos.aigialos.data.Compass
import com.polemarxos.aigialos.data.Forecast
import com.polemarxos.aigialos.data.Hour
import com.polemarxos.aigialos.data.LatLon
import com.polemarxos.aigialos.data.Reason
import com.polemarxos.aigialos.data.Recommend
import com.polemarxos.aigialos.data.Repo
import com.polemarxos.aigialos.net.Weather
import com.polemarxos.aigialos.ui.fold
import com.polemarxos.aigialos.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreTests {
    @Test fun beaufortScale() {
        assertEquals(0, Beaufort.of(0.5))
        assertEquals(1, Beaufort.of(5.9))
        assertEquals(2, Beaufort.of(6.0))
        assertEquals(3, Beaufort.of(19.9))
        assertEquals(4, Beaufort.of(20.0))
        assertEquals(5, Beaufort.of(38.0))
        assertEquals(6, Beaufort.of(45.0))
        assertEquals(8, Beaufort.of(70.0))
        assertEquals(12, Beaufort.of(130.0))
        assertEquals("Μέτριος", Beaufort.name(4, true))
    }

    @Test fun compass() {
        assertEquals("Β", Compass.short(0, true))
        assertEquals("Β", Compass.short(350, true))
        assertEquals("ΒΔ", Compass.short(315, true))
        assertEquals("Μαΐστρος", Compass.windName(320))
        assertEquals("Όστρια", Compass.windName(180))
        assertEquals("SW", Compass.short(225, false))
    }

    @Test fun forecastPicksTheCurrentHour() {
        val f = Forecast(listOf(Hour(1000, 5.0, 8.0, 0, 20.0, 0), Hour(2000, 25.0, 30.0, 0, 20.0, 0)))
        assertEquals(5.0, f.at(1500)!!.wind, 0.0)
        assertEquals(25.0, f.at(9999)!!.wind, 0.0)
        assertEquals(5.0, f.at(10)!!.wind, 0.0)
    }

    @Test fun parsesOpenMeteoMultiPoint() {
        val json = """[{"latitude":40.0,"longitude":23.0,"hourly":{"time":[1784000000,1784003600],
            "wind_speed_10m":[12.5,null],"wind_direction_10m":[315,320],"wind_gusts_10m":[22.0,30.0],
            "temperature_2m":[29.1,30.0],"weather_code":[0,2]}},
            {"latitude":37.0,"longitude":25.0,"hourly":{"time":[1784000000],"wind_speed_10m":[40.0],
            "wind_direction_10m":[10],"wind_gusts_10m":[null],"temperature_2m":[27.0],"weather_code":[1]}}]"""
        val p = Weather.parseForecast(json)
        assertEquals(2, p.size)
        assertEquals(1, p[0].size) // the hour with no wind is dropped
        assertEquals(3, p[0][0].bf)
        assertEquals(1784000000000L, p[0][0].time)
        assertEquals(40.0, p[1][0].gust, 0.0) // missing gust = the wind
        val marine = Weather.parseMarine("""{"hourly":{"time":[1784000000],"wave_height":[0.4],"sea_surface_temperature":[null]}}""")
        assertEquals(0.4, marine[0][1784000000000L]!!.first!!, 0.0)
        assertNull(marine[0][1784000000000L]!!.second)
        val merged = Weather.merge(p[0], marine[0])
        assertEquals(0.4, merged[0].wave!!, 0.0)
    }

    @Test fun cacheRoundTrip() {
        val m = mapOf("a" to Forecast(listOf(Hour(3_600_000, 10.0, 15.0, 90, 25.5, 3, 0.3, null))))
        val (t, back) = Weather.fromJson(Weather.toJson(42, m))
        assertEquals(42, t)
        assertEquals(m, back)
    }

    private fun beach(id: String, lat: Double, lon: Double) = Beach(id, id, id, "x", "x", "x", "x", lat, lon)

    @Test fun recommendsTheCalmNearBeach() {
        val me = LatLon(37.9, 23.7)
        val calmNear = beach("calmNear", 37.85, 23.75)
        val windyNear = beach("windyNear", 37.8, 23.8)
        val calmFar = beach("calmFar", 35.3, 25.1)
        val hours = mapOf(
            "calmNear" to Hour(0, 8.0, 12.0, 0, 30.0, 0, 0.1, 25.0),
            "windyNear" to Hour(0, 42.0, 60.0, 0, 30.0, 0, 1.2, 25.0),
            "calmFar" to Hour(0, 8.0, 12.0, 0, 30.0, 0, 0.1, 25.0),
        )
        val picks = Recommend.picks(listOf(windyNear, calmFar, calmNear), { Forecast(listOf(hours.getValue(it.id))) }, me, null, 0)
        assertEquals(listOf("calmNear", "calmFar", "windyNear"), picks.map { it.beach.id })
        assertTrue(Reason.CALM in picks[0].reasons && Reason.NEAR in picks[0].reasons)
        assertTrue(Reason.BIG_WAVES in picks[2].reasons && Reason.GUSTS in picks[2].reasons)
        // The radius leaves far beaches out.
        assertEquals(listOf("calmNear", "windyNear"), Recommend.picks(listOf(windyNear, calmFar, calmNear), { Forecast(listOf(hours.getValue(it.id))) }, me, 50, 0).map { it.beach.id })
    }

    @Test fun bundledBeachList() {
        val beaches = Repo.parseBeaches(File("src/main/assets/beaches.json").readText())
        assertTrue(beaches.size > 600)
        assertEquals(beaches.size, beaches.map { it.id }.toSet().size)
        beaches.forEach {
            assertTrue(it.id, it.lat in 34.7..41.8 && it.lon in 19.3..29.7)
            assertTrue(it.id, it.el.isNotBlank() && it.pe.isNotBlank() && it.dm.isNotBlank())
        }
        // A beach far from every other beach of its regional unit has a wrong position.
        beaches.groupBy { it.pe }.values.filter { it.size > 1 }.flatten().forEach { b ->
            val near = beaches.filter { it.pe == b.pe && it !== b }.minOf { com.polemarxos.aigialos.data.Geo.km(LatLon(b.lat, b.lon), it.lat, it.lon) }
            assertTrue("${b.id} ${b.el} is $near km from the rest of ${b.pe}", near < 100)
        }
        // Every beach falls in a weather cell; ~300 points cover all of Greece.
        assertTrue(Weather.points(beaches).size in 200..400)
        assertTrue(beaches.any { it.el == "Βουλιαγμένη" })
    }

    @Test fun downloadedListChecks() {
        val text = File("../data/beaches.json").readText()
        val l = Repo.parseList(text)
        assertTrue(Repo.valid(l))
        assertEquals(l, Repo.parseList(File("src/main/assets/beaches.json").readText()))
        assertTrue(l.updated.isNotEmpty())
        assertFalse(Repo.valid(l.copy(beaches = l.beaches.take(100))))
        assertFalse(Repo.valid(l.copy(updated = "")))
        assertFalse(Repo.valid(l.copy(beaches = l.beaches + l.beaches.first())))
        assertFalse(Repo.valid(l.copy(beaches = l.beaches.drop(1) + l.beaches.first().copy(lat = 48.0))))
    }

    @Test fun searchIgnoresAccents() {
        assertEquals("χανια", fold("Χανιά"))
        assertTrue(fold("Αγ. Ισίδωρος").contains(fold("ισιδωρος")))
        assertEquals("γλυφαδασ", fold("Γλυφάδας"))
    }

    @Test fun versions() {
        assertTrue(Updater.isNewer("1.0.10", "1.0.9"))
        assertFalse(Updater.isNewer("v1.0.0", "1.0.0"))
    }
}

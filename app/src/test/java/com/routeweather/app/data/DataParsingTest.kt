package com.routeweather.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataParsingTest {
    private val hourly = JSONObject(
        """{"time":[1000000800,1000004400,1000008000],
            "temperature_2m":[10.0,14.0,null],
            "precipitation_probability":[20,60,80],
            "precipitation":[0.0,1.2,3.0],
            "weather_code":[1,61,63],
            "is_day":[1,1,0]}""",
    )

    @Test fun interpolates_half_hour_between_hours() {
        val w = Weather.interpolate(hourly, 1000000800 + 1800)!!
        assertEquals(12.0, w.tempC, 1e-9)
        assertEquals(40, w.precipProbability)
        assertEquals(61, w.code) // 30 min is nearer to the next hour (ties go forward)
    }

    @Test fun exact_hour_and_missing_next_value() {
        val w = Weather.interpolate(hourly, 1000004400 + 900)!!
        assertEquals(14.0, w.tempC, 1e-9) // next temp is null → keep current
        assertEquals(61, w.code)
    }

    @Test fun outside_range_is_null() {
        assertNull(Weather.interpolate(hourly, 1000000800 - 10))
        assertNull(Weather.interpolate(hourly, 1000008000 + 3600))
    }

    @Test fun consensus_averages_models_like_real_karaburun_case() {
        // Real Open-Meteo values, Karaburun/Görele 3 Dec 2026 14:00 local. Google showed 45%.
        val t = 1000000800L
        val h = JSONObject(
            """{"time":[$t],
            "temperature_2m_a":[10.5],"precipitation_probability_a":[76],"weather_code_a":[61],"is_day_a":[1],"precipitation_a":[1.4],
            "temperature_2m_b":[11.4],"precipitation_probability_b":[52],"weather_code_b":[51],"is_day_b":[1],"precipitation_b":[0.07],
            "temperature_2m_c":[10.8],"precipitation_probability_c":[35],"weather_code_c":[3],"is_day_c":[1],"precipitation_c":[0.0],
            "temperature_2m_d":[9.9],"precipitation_probability_d":[18],"weather_code_d":[61],"is_day_d":[1],"precipitation_d":[1.4],
            "temperature_2m_e":[null],"precipitation_probability_e":[null],"weather_code_e":[null],"is_day_e":[null],"precipitation_e":[null]}""",
        )
        val w = Weather.consensus(h, t, listOf("a", "b", "c", "d", "e"))!!
        assertEquals(45, w.precipProbability) // model "e" has no data and is skipped
        assertEquals(10.65, w.tempC, 1e-9)
        assertEquals(51, w.code) // middle of [3, 51, 61, 61]
    }

    @Test fun ensemble_probability_counts_members_above_threshold() {
        val t = 1000000800L
        // 20 members: hour 0 → 5 wet (25%), hour 1 → 15 wet (75%). 0.4 mm is light drizzle below the threshold.
        val sb = StringBuilder("""{"time":[$t,${t + 3600}]""")
        for (m in 1..20) {
            val h0 = if (m <= 5) 0.6 else 0.4
            val h1 = if (m <= 15) 1.0 else 0.0
            sb.append(""","precipitation_member${m}_x":[$h0,$h1]""")
        }
        sb.append(""","temperature_2m":[1,2]}""") // non-precipitation keys are ignored
        val h = JSONObject(sb.toString())
        assertEquals(25, Weather.ensembleProbability(h, t))
        assertEquals(50, Weather.ensembleProbability(h, t + 1800))
        assertEquals(75, Weather.ensembleProbability(h, t + 3600))
        assertNull(Weather.ensembleProbability(h, t + 7200))
    }

    @Test fun ensemble_snow_chance_counts_members_where_precip_falls_as_snow() {
        val t = 1000000800L
        // 20 members: 12 wet; 9 of them mostly snow (1.4 cm ≈ 2 mm water vs 2 mm precip), 3 rain
        val sb = StringBuilder("""{"time":[$t]""")
        for (m in 1..20) {
            val mm = if (m <= 12) 2.0 else 0.0
            val cm = if (m <= 9) 1.4 else 0.0
            sb.append(""","precipitation_member${m}_x":[$mm],"snowfall_member${m}_x":[$cm]""")
        }
        val c = Weather.ensembleChances(JSONObject(sb.append("}").toString()), t)!!
        assertEquals(60, c.precip)
        assertEquals(45, c.snow)
        val w = Weather.withChances(WeatherAt(-2.0, 10, 2.0, 63, true, snowCm = 1.2), c)
        assertTrue(w.isSnow)
        assertEquals(73, w.code) // rain icon from the models' middle code becomes snow
    }

    @Test fun rain_stays_rain_when_few_members_bring_snow() {
        val w = Weather.withChances(WeatherAt(4.0, 10, 2.0, 61, true), Weather.Chances(precip = 70, snow = 10))
        assertFalse(w.isSnow)
        assertEquals(61, w.code)
        assertEquals(70, w.precipProbability)
    }

    @Test fun percentile_chance() {
        val v = listOf(0.0, 0.0, 0.2, 0.9, 1.5) // p10..p90
        assertEquals(32.14, Weather.percentileChance(v, 0.7), 0.01) // 5/7 of the way from p50 (0.2) to p75 (0.9)
        assertEquals(95.0, Weather.percentileChance(listOf(1.0, 2.0, 3.0, 4.0, 5.0), 0.7), 1e-9)
        assertEquals(5.0, Weather.percentileChance(listOf(0.0, 0.0, 0.0, 0.1, 0.35), 0.7), 1e-9)
    }

    @Test fun combine_uses_weathernext_temperature_and_averages_chances() {
        val w = WeatherAt(10.0, 80, 1.0, 61, true)
        val r = Weather.combine(w, Weather.Chances(precip = 40, snow = 0), Weather.Wn(tempC = 8.4, precipChance = 60.0))
        assertEquals(8.4, r.tempC, 1e-9)
        assertEquals(50, r.precipProbability)
        assertFalse(r.isSnow)
        // ensemble unavailable: WeatherNext alone
        assertEquals(20, Weather.combine(w, null, Weather.Wn(null, 20.0)).precipProbability)
        // nothing extra: unchanged
        assertEquals(w, Weather.combine(w, null, null))
    }

    @Test fun combine_keeps_snow_share_from_ensemble() {
        val w = WeatherAt(-3.0, 50, 2.0, 73, true, snowCm = 1.5)
        val r = Weather.combine(w, Weather.Chances(precip = 60, snow = 45), Weather.Wn(-2.0, 40.0))
        assertEquals(50, r.precipProbability)
        assertEquals(38, r.snowProbability) // 50 × 45/60
        assertTrue(r.isSnow)
    }

    @Test fun ensemble_probability_null_with_too_few_members() {
        val t = 1000000800L
        val h = JSONObject("""{"time":[$t],"precipitation_member01_x":[1.0],"precipitation_member02_x":[null]}""")
        assertNull(Weather.ensembleProbability(h, t))
    }

    @Test fun consensus_null_when_no_model_has_data() {
        assertNull(Weather.consensus(hourly, 1000000800, listOf("x", "y")))
    }

    @Test fun parses_osrm_routes_with_annotations() {
        // two points 0.01° apart (polyline6), one leg with summary
        val body = """{"code":"Ok","routes":[{"geometry":"_ibE_ibE_}hQ_}hQ","duration":120,"distance":1500,
            "legs":[{"summary":"D100","annotation":{"duration":[100]}}]}]}"""
        val r = CarRoutes.parse(body)
        assertEquals(1, r.size)
        assertEquals("via D100", r[0].subtitle)
        assertEquals(120.0, r[0].durationSec, 1e-9)
        assertEquals(0.1, r[0].timed.path[0].lat, 1e-9)
        assertEquals(0.4, r[0].timed.path[1].lat, 1e-9)
    }

    @Test(expected = NoRouteException::class)
    fun osrm_no_route() {
        CarRoutes.parse("""{"code":"NoRoute","routes":[]}""")
    }

    @Test fun flight_time_estimate() {
        // 1346 km → 30 min ground + ~1h41m cruise ≈ 2h10m, rounded to 5 min
        val s = Flights.flightSeconds(1346.0)
        assertTrue(s in 7500.0..8100.0)
        assertEquals(0.0, s % 300, 1e-9)
    }
}

class HazardsTest {
    private fun w(t: Double, p: Int, code: Int = 61, mm: Double = 0.5, snowP: Int? = 0, gust: Double? = 20.0, vis: Double? = 20000.0) =
        WeatherAt(t, p, mm, code, true, snowProbability = snowP, gustKmh = gust, visibilityM = vis)

    @Test fun dry_mild_weather_has_no_hazards() {
        org.junit.Assert.assertTrue(Hazards.of(w(12.0, 10, code = 2)).isEmpty())
    }

    @Test fun cold_rain_is_ice_risk() {
        org.junit.Assert.assertEquals(listOf(Hazard.ICE), Hazards.of(w(0.5, 60)))
    }

    @Test fun likely_snow_is_snow_not_ice() {
        org.junit.Assert.assertEquals(listOf(Hazard.SNOW), Hazards.of(w(-2.0, 70, code = 73, snowP = 60)))
    }

    @Test fun gusts_fog_and_heavy_rain() {
        val h = Hazards.of(w(8.0, 80, code = 65, mm = 6.0, gust = 75.0, vis = 400.0))
        org.junit.Assert.assertEquals(listOf(Hazard.HEAVY_RAIN, Hazard.WIND, Hazard.FOG), h)
    }

    @Test fun risk_adds_severity_and_chance() {
        org.junit.Assert.assertEquals(3.6, Hazards.risk(w(0.0, 60)), 1e-9)
        org.junit.Assert.assertEquals(0.1, Hazards.risk(w(12.0, 10, code = 2)), 1e-9)
    }
}

class FogConsensusTest {
    @Test fun one_model_alone_does_not_make_fog() {
        val h = org.json.JSONObject(
            """{"time":[1000000800],
            "temperature_2m_a":[1.0],"weather_code_a":[45],"visibility_a":[200.0],
            "temperature_2m_b":[1.0],"weather_code_b":[3],"visibility_b":[8000.0],
            "temperature_2m_c":[1.0],"weather_code_c":[3]}""",
        )
        val w = Weather.consensus(h, 1000000800, listOf("a", "b", "c"))!!
        org.junit.Assert.assertEquals(8000.0, w.visibilityM!!, 1e-9)
        org.junit.Assert.assertFalse(Hazards.of(w).contains(Hazard.FOG))
    }
}

class BlizzardTest {
    @Test fun wind_driven_snow_is_a_blizzard() {
        val w = WeatherAt(-6.0, 80, 2.0, 75, true, snowProbability = 75, snowCm = 1.0, gustKmh = 55.0)
        org.junit.Assert.assertEquals(listOf(Hazard.BLIZZARD, Hazard.SNOW), Hazards.of(w))
    }

    @Test fun light_calm_snow_is_not() {
        val w = WeatherAt(-2.0, 60, 0.5, 71, true, snowProbability = 55, snowCm = 0.4, gustKmh = 20.0)
        org.junit.Assert.assertEquals(listOf(Hazard.SNOW), Hazards.of(w))
    }
}

class TripStoreTest {
    @Test fun snapshot_survives_json_round_trip() {
        val route = com.routeweather.app.data.RouteOption(
            en = RouteText("Option 1", "via D100"), tr = RouteText("Seçenek 1", "D100 üzerinden"),
            distanceM = 1000.0,
            timed = com.routeweather.app.core.TimedPath(
                listOf(com.routeweather.app.core.LatLon(40.0, 30.0), com.routeweather.app.core.LatLon(40.0, 30.1)), doubleArrayOf(0.0, 3600.0),
            ),
            legEndsSec = listOf(1800.0),
            pauses = listOf(com.routeweather.app.core.Pause(1800.0, 900.0, 0)),
        )
        val w = WeatherAt(-2.5, 40, 1.2, 73, false, 30, 0.8, 55.0, 900.0)
        val trip = com.routeweather.app.TripOption(
            route, listOf(com.routeweather.app.Checkpoint(0, 1000, com.routeweather.app.core.LatLon(40.0, 30.0), w),
                com.routeweather.app.Checkpoint(3600, 4600, com.routeweather.app.core.LatLon(40.0, 30.1), null)), true,
        )
        val snap = com.routeweather.app.TripSnapshot(
            123L, Vehicle.CAR, 1000L, Place("Ankara", "Turkey", com.routeweather.app.core.LatLon(39.9, 32.8)), null,
            listOf("Yozgat"), listOf(com.routeweather.app.core.LatLon(39.8, 34.8)), listOf(trip), mapOf("0:1" to "Kırıkkale"), setOf("0:1"),
        )
        val back = com.routeweather.app.TripStore.fromJson(org.json.JSONObject(com.routeweather.app.TripStore.toJson(snap).toString()))
        org.junit.Assert.assertEquals(snap.from, back.from)
        org.junit.Assert.assertEquals(snap.names, back.names)
        org.junit.Assert.assertEquals(snap.stopNames, back.stopNames)
        val t = back.options.single()
        org.junit.Assert.assertEquals(w, t.checkpoints[0].weather)
        org.junit.Assert.assertNull(t.checkpoints[1].weather)
        org.junit.Assert.assertEquals(route.pauses, t.route.pauses)
        org.junit.Assert.assertEquals(3600.0, t.route.durationSec, 1e-9)
        org.junit.Assert.assertEquals("Seçenek 1", t.route.tr.title)
    }
}

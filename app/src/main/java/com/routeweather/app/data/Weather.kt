package com.routeweather.app.data

import com.routeweather.app.core.LatLon
import com.routeweather.app.i18n.En
import com.routeweather.app.i18n.S
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

data class WeatherAt(
    val tempC: Double,
    val precipProbability: Int?, // % chance of measurable precipitation (rain or snow)
    val precipMm: Double?,       // mm in that hour (water equivalent)
    val code: Int,               // WMO weather code
    val isDay: Boolean,
    val snowProbability: Int? = null, // % chance that it is snow
    val snowCm: Double? = null,       // fresh snow in that hour
    val gustKmh: Double? = null,      // wind gusts at 10 m
    val visibilityM: Double? = null,
) {
    /**
     * Like Google: one "chance of precipitation", labelled as snow when snow is the expected type
     * (most of the forecasts that bring precipitation bring snow).
     */
    val isSnow: Boolean get() {
        val p = precipProbability ?: 0
        val sp = snowProbability
        return if (sp != null) sp > 0 && sp * 2 >= p
        else code in SNOW_CODES || (snowCm ?: 0.0) >= 0.2
    }
}

val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)

data class WeatherQuery(val pos: LatLon, val epochSec: Long)

/**
 * Hourly forecasts from Open-Meteo (free, no key).
 * - Temperature: Google WeatherNext 3 (the AI model behind Google's own weather); falls back to
 *   the mean of five national models (ECMWF, ICON, GFS, GEM, UKMO).
 * - Chance of precipitation: average of two estimates, tuned against Google Search's hourly
 *   numbers (25 cities, 600 hours): ECMWF+GEFS ensemble share with ≥ 0.5 mm, and the
 *   WeatherNext 3 probability of ≥ 0.7 mm (from its percentiles).
 * Values are interpolated to the exact minute (e.g. 14:30 sits between the 14:00 and 15:00 forecasts).
 */
object Weather {
    /** Open-Meteo forecasts reach ~16 days ahead; the app limits departures to 14 days. */
    const val FORECAST_DAYS = 16
    private const val CHUNK = 40

    /**
     * Ensemble threshold for "chance of precipitation". Compared with Google Search's hourly
     * numbers, 0.254 mm (the US "measurable" definition) came out ~9 points too high;
     * 0.5 mm is unbiased. Light trace drizzle is not counted, as on Google.
     */
    const val RAIN_THRESHOLD_MM = 0.5
    /** Threshold for the WeatherNext 3 percentile-based probability. */
    const val WN_THRESHOLD_MM = 0.7
    private const val ENSEMBLE_CHUNK = 20

    /** A place and the time range we need forecasts for there. */
    data class Span(val pos: LatLon, val fromEpoch: Long, val toEpoch: Long)

    /**
     * Downloaded hourly data for one place. It can be evaluated at any time in its range,
     * so many departure times can be compared without downloading again.
     */
    class PointForecast internal constructor(
        private val det: JSONObject?,
        private val ens: JSONObject?,
        private val wn: JSONObject?,
    ) {
        fun at(epochSec: Long): WeatherAt? {
            val w = det?.let { consensus(it, epochSec) } ?: return null
            return combine(w, ens?.let { ensembleChances(it, epochSec) }, wn?.let { weatherNextAt(it, epochSec) })
        }
    }

    /** Weather at each (place, time). */
    fun fetch(queries: List<WeatherQuery>): List<WeatherAt?> {
        val f = forecasts(queries.map { Span(it.pos, it.epochSec, it.epochSec) })
        return queries.indices.map { f[it].at(queries[it].epochSec) }
    }

    /**
     * Downloads the hourly data for each span: the five models (required), plus the
     * ECMWF+GEFS ensemble and Google WeatherNext 3 (optional: if one fails because of a
     * rate limit or an outage, the model average is used for it).
     */
    fun forecasts(spans: List<Span>): List<PointForecast> {
        val det = hourly(
            "https://api.open-meteo.com/v1/forecast",
            "temperature_2m,precipitation_probability,precipitation,snowfall,weather_code,is_day,wind_gusts_10m,visibility",
            "&models=" + MODELS.joinToString(","), spans, CHUNK, FORECAST_DAYS, 30_000,
        )
        val ens = try {
            hourly(
                "https://ensemble-api.open-meteo.com/v1/ensemble", "precipitation,snowfall",
                "&models=ecmwf_ifs025,gfs025", spans, ENSEMBLE_CHUNK, ENSEMBLE_DAYS, 60_000,
            )
        } catch (e: Exception) { null }
        val wn = try {
            hourly(
                "https://ensemble-api.open-meteo.com/v1/ensemble",
                "temperature_2m," + WN_PCT.joinToString(",") { "precipitation_p$it" },
                "&models=google_weathernext3_ensemble_mean", spans, ENSEMBLE_CHUNK, WN_DAYS, 60_000,
            )
        } catch (e: Exception) { null }
        return spans.indices.map { PointForecast(det[it], ens?.get(it), wn?.get(it)) }
    }

    private const val ENSEMBLE_DAYS = 15

    private fun day(epochSec: Long): LocalDate = Instant.ofEpochSecond(epochSec).atZone(ZoneOffset.UTC).toLocalDate()

    /** One request per [chunk] places; returns each place's "hourly" object (null when out of range). */
    private fun hourly(
        base: String, vars: String, extra: String, spans: List<Span>, chunk: Int, maxDays: Int, timeoutMs: Int,
    ): List<JSONObject?> {
        val out = arrayOfNulls<JSONObject>(spans.size)
        val lastDay = LocalDate.now(ZoneOffset.UTC).plusDays(maxDays - 1L)
        spans.indices.chunked(chunk).forEach { idx ->
            val c = idx.map { spans[it] }
            val start = c.minOf { day(it.fromEpoch) }
            if (start.isAfter(lastDay)) return@forEach
            // +1 day so 23:30 can interpolate towards 00:00 of the next day
            val end = c.maxOf { day(it.toEpoch) }.plusDays(1).coerceAtMost(lastDay).coerceAtLeast(start)
            val url = base +
                "?latitude=" + c.joinToString(",") { String.format(Locale.US, "%.4f", it.pos.lat) } +
                "&longitude=" + c.joinToString(",") { String.format(Locale.US, "%.4f", it.pos.lon) } +
                "&hourly=" + vars + extra +
                "&timezone=GMT&timeformat=unixtime&start_date=$start&end_date=$end"
            val body = Http.getFirst(listOf(url), timeoutMs)
            val locations: List<JSONObject> = body.trimStart().let { t ->
                if (t.startsWith("[")) JSONArray(t).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
                else listOf(JSONObject(t))
            }
            idx.forEachIndexed { k, qi -> out[qi] = locations.getOrNull(k)?.optJSONObject("hourly") }
        }
        return out.toList()
    }

    /** Google WeatherNext 3 values for one point in time. */
    data class Wn(val tempC: Double?, val precipChance: Double?)

    /** Merges the optional ensemble and WeatherNext estimates into the model-average result. */
    internal fun combine(w: WeatherAt, ens: Chances?, wn: Wn?): WeatherAt {
        val base = wn?.tempC?.let { w.copy(tempC = it) } ?: w
        val parts = listOfNotNull(ens?.precip?.toDouble(), wn?.precipChance)
        if (parts.isEmpty()) return base
        val precip = parts.average().roundToInt()
        // share of the wet forecasts that bring snow: from the ensemble members, else from the models
        val snowShare = when {
            ens != null && ens.precip > 0 -> ens.snow.toDouble() / ens.precip
            ens != null -> 0.0
            else -> if (w.code in SNOW_CODES || (w.snowCm ?: 0.0) >= 0.2) 1.0 else 0.0
        }
        return withChances(base, Chances(precip, (precip * snowShare).roundToInt()))
    }

    /** Applies the final chances and keeps the icon consistent with them. */
    internal fun withChances(w: WeatherAt, c: Chances): WeatherAt {
        val updated = w.copy(precipProbability = c.precip, snowProbability = c.snow)
        val code = when {
            c.precip < 25 && w.code >= 50 -> 3 // most likely stays dry: no rain/snow icon
            updated.isSnow && w.code !in SNOW_CODES && w.code >= 50 && w.code < 95 -> when {
                w.code in 80..82 -> if ((w.snowCm ?: 0.0) >= 1.0) 86 else 85
                (w.snowCm ?: 0.0) >= 2.5 -> 75
                (w.snowCm ?: 0.0) >= 1.0 -> 73
                else -> 71
            }
            updated.isSnow && w.code < 50 && c.precip >= 25 -> 71 // models' middle icon dry, but snow is likely
            else -> w.code
        }
        return updated.copy(code = code)
    }

    data class Chances(val precip: Int, val snow: Int)

    private const val WN_DAYS = 15
    private val WN_PCT = listOf(10, 25, 50, 75, 90)

    internal fun weatherNextAt(hourly: JSONObject, epochSec: Long): Wn? {
        val time = hourly.getJSONArray("time")
        if (time.length() == 0) return null
        val pos = (epochSec - time.getLong(0)) / 3600.0
        val i = floor(pos).toInt()
        if (i < 0 || i >= time.length()) return null
        val j = (i + 1).coerceAtMost(time.length() - 1)
        val f = pos - i
        fun num(name: String, k: Int): Double? =
            hourly.optJSONArray(name)?.let { a -> if (k < a.length() && !a.isNull(k)) a.getDouble(k) else null }
        fun blend(a: Double?, b: Double?) = if (a == null) b else if (b == null) a else a + (b - a) * f
        fun chance(k: Int): Double? {
            val v = WN_PCT.map { num("precipitation_p$it", k) ?: return null }
            return percentileChance(v, WN_THRESHOLD_MM)
        }
        val t = blend(num("temperature_2m", i), num("temperature_2m", j))
        val p = blend(chance(i), chance(j))
        return if (t == null && p == null) null else Wn(t, p)
    }

    /**
     * P(precipitation ≥ [th]) in % from the 10/25/50/75/90th percentiles, by linear
     * interpolation of the distribution between them.
     */
    internal fun percentileChance(v: List<Double>, th: Double): Double {
        val q = listOf(0.10, 0.25, 0.50, 0.75, 0.90)
        if (v[0] >= th) return 95.0
        if (v[4] < th) return 10.0 * v[4] / th
        for (k in 0 until 4) {
            if (v[k] < th && th <= v[k + 1]) {
                val cdf = q[k] + (q[k + 1] - q[k]) * (th - v[k]) / (v[k + 1] - v[k])
                return 100.0 * (1 - cdf)
            }
        }
        return 50.0
    }

    /** Share (%) of members with ≥ threshold at [epochSec], blended between the surrounding hours. */
    internal fun ensembleProbability(hourly: JSONObject, epochSec: Long): Int? = ensembleChances(hourly, epochSec)?.precip

    /**
     * Precipitation chance (any type) and snow chance from the ensemble members.
     * A member counts as snow when at least half of its precipitation falls as snow
     * (Open-Meteo snowfall is in cm; 7 cm of snow ≈ 10 mm of water).
     */
    internal fun ensembleChances(hourly: JSONObject, epochSec: Long): Chances? {
        val time = hourly.getJSONArray("time")
        if (time.length() == 0) return null
        val pos = (epochSec - time.getLong(0)) / 3600.0
        val i = floor(pos).toInt()
        if (i < 0 || i >= time.length()) return null
        val j = (i + 1).coerceAtMost(time.length() - 1)
        val f = pos - i
        val members = hourly.keys().asSequence().filter { it.startsWith("precipitation") }.toList()

        fun share(k: Int): Pair<Double, Double>? {
            var n = 0; var wet = 0; var snowy = 0
            for (m in members) {
                val a = hourly.getJSONArray(m)
                if (k < a.length() && !a.isNull(k)) {
                    n++
                    val mm = a.getDouble(k)
                    if (mm >= RAIN_THRESHOLD_MM) {
                        wet++
                        val snowCm = hourly.optJSONArray("snowfall" + m.removePrefix("precipitation"))
                            ?.let { s -> if (k < s.length() && !s.isNull(k)) s.getDouble(k) else null } ?: 0.0
                        if (snowCm * 10.0 / 7.0 >= mm * 0.5) snowy++
                    }
                }
            }
            if (n < 10) return null // too few members = no reliable answer
            return wet * 100.0 / n to snowy * 100.0 / n
        }

        val a = share(i) ?: return null
        val b = share(j) ?: a
        return Chances(
            precip = (a.first + (b.first - a.first) * f).roundToInt(),
            snow = (a.second + (b.second - a.second) * f).roundToInt(),
        )
    }

    /**
     * The big global weather centres. A single model can be far off for rain chance (e.g. ICON
     * said 55% where ECMWF said 10%); the average of several models is what commercial
     * services like weather.com (shown by Google) effectively give, and is more reliable.
     */
    val MODELS = listOf("ecmwf_ifs025", "icon_seamless", "gfs_seamless", "gem_seamless", "ukmo_seamless")

    /** Averages the models that have data for that time (short-range models drop out after a few days). */
    internal fun consensus(hourly: JSONObject, epochSec: Long, models: List<String> = MODELS): WeatherAt? {
        val each = models.mapNotNull { interpolate(hourly, epochSec, "_$it") }
        if (each.isEmpty()) return null
        val probs = each.mapNotNull { it.precipProbability }
        val mm = each.mapNotNull { it.precipMm }
        val snow = each.mapNotNull { it.snowCm }
        val gust = each.mapNotNull { it.gustKmh }
        val vis = each.mapNotNull { it.visibilityM }.sorted()
        // middle weather code (codes grow with severity: clear < cloudy < drizzle < rain < snow < showers < storm)
        val codes = each.map { it.code }.sorted()
        return WeatherAt(
            tempC = each.map { it.tempC }.average(),
            precipProbability = if (probs.isEmpty()) null else probs.average().roundToInt(),
            precipMm = if (mm.isEmpty()) null else mm.average(),
            code = codes[(codes.size - 1) / 2],
            isDay = each.first().isDay,
            snowCm = if (snow.isEmpty()) null else snow.average(),
            gustKmh = if (gust.isEmpty()) null else gust.average(),
            visibilityM = if (vis.isEmpty()) null else vis[vis.size / 2], // upper median: fog only when the models agree
        )
    }

    /** Picks/blends one model's hourly values around [epochSec]. Null when outside its forecast range. */
    internal fun interpolate(hourly: JSONObject, epochSec: Long, suffix: String = ""): WeatherAt? {
        val time = hourly.getJSONArray("time")
        if (time.length() == 0) return null
        val t0 = time.getLong(0)
        val pos = (epochSec - t0) / 3600.0
        val i = floor(pos).toInt()
        if (i < 0 || i >= time.length()) return null
        val j = (i + 1).coerceAtMost(time.length() - 1)
        val f = pos - i
        val nearest = if (f < 0.5) i else j

        fun num(name: String, k: Int): Double? =
            hourly.optJSONArray(name + suffix)?.let { a -> if (k < a.length() && !a.isNull(k)) a.getDouble(k) else null }

        fun blend(name: String): Double? {
            val a = num(name, i) ?: return null
            val b = num(name, j) ?: return a
            return a + (b - a) * f
        }

        val temp = blend("temperature_2m") ?: return null
        val code = num("weather_code", nearest) ?: num("weather_code", i) ?: return null
        return WeatherAt(
            tempC = temp,
            precipProbability = blend("precipitation_probability")?.roundToInt(),
            precipMm = num("precipitation", i),
            code = code.toInt(),
            isDay = (num("is_day", nearest) ?: 1.0) >= 0.5,
            snowCm = num("snowfall", i),
            gustKmh = blend("wind_gusts_10m"),
            visibilityM = blend("visibility"),
        )
    }

    /** WMO weather code → description in the chosen language + emoji icon. */
    fun describe(code: Int, isDay: Boolean, s: S = En): Pair<String, String> = s.condition(code) to icon(code, isDay)

    fun icon(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "☀️" else "🌙"
        1 -> if (isDay) "🌤️" else "🌙"
        2 -> if (isDay) "⛅" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 61, 80 -> if (isDay) "🌦️" else "🌧️"
        56, 57, 63, 65, 66, 67, 81 -> "🌧️"
        71, 73, 77, 85, 86 -> "🌨️"
        75 -> "❄️"
        82, 95, 96, 99 -> "⛈️"
        else -> "❔"
    }
}

package com.routeweather.app.data

import com.routeweather.app.core.Geo
import com.routeweather.app.core.LatLon
import com.routeweather.app.core.Pause
import com.routeweather.app.core.TimedPath
import com.routeweather.app.i18n.Lang
import org.json.JSONObject
import java.util.Locale

enum class Vehicle { CAR, PLANE }

/** Texts of one route option in one language. */
data class RouteText(
    val title: String,      // "Option 1" or "IST → WAW"
    val subtitle: String,   // "via Anadolu Otoyolu" or airport names
    val note: String? = null, // extra info, e.g. airport distance from your start point
    val startName: String? = null, // e.g. departure airport; null = use the searched place
    val endName: String? = null,
)

data class RouteOption(
    val en: RouteText,
    val tr: RouteText,
    val distanceM: Double,
    val timed: TimedPath,
    /** Driving time at which each via point is reached (one per via point). */
    val legEndsSec: List<Double> = emptyList(),
    val pauses: List<Pause> = emptyList(),
) {
    val pauseSec: Double get() = pauses.sumOf { it.durationSec }
    val durationSec: Double get() = timed.totalSec
    val title: String get() = en.title
    val subtitle: String get() = en.subtitle

    fun text(lang: Lang): RouteText = if (lang == Lang.TR) tr else en

    /** Lightweight version of the path for drawing on the map (timing still uses the full path). */
    val displayPath: List<LatLon> by lazy { Geo.simplify(timed.path, 25.0) }
}

class NoRouteException(val reason: Reason) : Exception(reason.en) {
    enum class Reason(val en: String, val tr: String) {
        NO_CAR_ROUTE("No driving route found between these places. Try Plane.",
            "Bu yerler arasında araba rotası bulunamadı. Uçak seçeneğini dene."),
        NO_ORIGIN_AIRPORT("No airport with passenger flights within 300 km of the start.",
            "Başlangıç noktasının 300 km yakınında yolcu uçuşu olan havalimanı yok."),
        NO_DEST_AIRPORT("No airport with passenger flights within 300 km of the destination.",
            "Varış noktasının 300 km yakınında yolcu uçuşu olan havalimanı yok."),
        TOO_CLOSE("These places are too close for a flight. Try Car.",
            "Bu yerler uçuş için çok yakın. Araba seçeneğini dene."),
    }

    fun message(lang: Lang) = if (lang == Lang.TR) reason.tr else reason.en
}

/** Driving routes on OpenStreetMap roads via public OSRM servers (no key, no account). */
object CarRoutes {
    private val servers = listOf(
        "https://routing.openstreetmap.de/routed-car/route/v1/driving/",
        "https://router.project-osrm.org/route/v1/driving/",
    )

    /** [points] = start, optional via points, destination. Alternatives only exist without via points. */
    fun find(points: List<LatLon>): List<RouteOption> {
        val coords = points.joinToString(";") { String.format(Locale.US, "%.6f,%.6f", it.lon, it.lat) }
        val alt = if (points.size == 2) "3" else "false"
        val query = "?alternatives=$alt&overview=full&geometries=polyline6&annotations=duration&steps=true"
        val body = try {
            Http.getFirst(servers.map { it + coords + query }, 90_000)
        } catch (e: HttpException) {
            if (e.code == 400) throw NoRouteException(NoRouteException.Reason.NO_CAR_ROUTE)
            throw e
        }
        return parse(body)
    }

    internal fun parse(body: String): List<RouteOption> {
        val json = JSONObject(body)
        if (json.optString("code") != "Ok") {
            throw NoRouteException(NoRouteException.Reason.NO_CAR_ROUTE)
        }
        val routes = json.getJSONArray("routes")
        val out = ArrayList<RouteOption>()
        for (i in 0 until routes.length()) {
            val r = routes.getJSONObject(i)
            val path = Geo.decodePolyline(r.getString("geometry"), 6)
            if (path.size < 2) continue
            val legs = r.getJSONArray("legs")
            val durations = ArrayList<Double>()
            val summaries = ArrayList<String>()
            val legEnds = ArrayList<Double>()
            var legAcc = 0.0
            for (l in 0 until legs.length()) {
                val leg = legs.getJSONObject(l)
                leg.optJSONObject("annotation")?.optJSONArray("duration")?.let { a ->
                    for (k in 0 until a.length()) durations += a.getDouble(k)
                }
                leg.optString("summary").takeIf { it.isNotBlank() }?.let { summaries += it }
                legAcc += leg.optDouble("duration", 0.0)
                if (l < legs.length() - 1) legEnds += legAcc
            }
            val total = r.getDouble("duration")
            val timed = TimedPath.fromSegments(path, durations.toDoubleArray(), total)
            val n = out.size + 1
            val via = summaries.joinToString(", ")
            out += RouteOption(
                en = RouteText("Option $n", if (via.isEmpty()) "Fastest available roads" else "via $via"),
                tr = RouteText("Seçenek $n", if (via.isEmpty()) "En hızlı yollar" else "$via üzerinden"),
                distanceM = r.getDouble("distance"),
                timed = timed,
                legEndsSec = legEnds,
            )
        }
        if (out.isEmpty()) throw NoRouteException(NoRouteException.Reason.NO_CAR_ROUTE)
        return out
    }
}

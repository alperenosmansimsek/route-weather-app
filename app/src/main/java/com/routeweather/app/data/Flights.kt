package com.routeweather.app.data

import android.content.Context
import com.routeweather.app.core.Geo
import com.routeweather.app.core.LatLon
import com.routeweather.app.core.TimedPath
import java.util.Locale
import kotlin.math.roundToLong

data class Airport(
    val iata: String,
    val name: String,
    val city: String,
    val country: String,
    val pos: LatLon,
    val large: Boolean,
)

/**
 * Flight estimate, fully offline:
 *  - nearest airports with scheduled passenger service (OurAirports data, bundled in the app)
 *  - the great-circle path between them (the curved shortest route that airliners roughly fly)
 *  - block time = 30 min ground (taxi, take-off, landing) + cruise at ~800 km/h
 *
 * Real flights deviate from the great circle because of airways, winds and closed airspace,
 * so this is an approximation.
 */
object Flights {
    private const val CRUISE_KMH = 800.0
    private const val GROUND_SEC_EACH_END = 15 * 60.0
    private const val MAX_AIRPORT_DISTANCE_KM = 300.0
    private const val MIN_FLIGHT_KM = 150.0

    @Volatile private var airports: List<Airport>? = null

    fun load(context: Context): List<Airport> = airports ?: synchronized(this) {
        airports ?: context.assets.open("airports.txt").bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 7) null else Airport(
                    iata = p[0], name = p[1], city = p[2], country = p[3],
                    pos = LatLon(p[4].toDouble(), p[5].toDouble()), large = p[6] == "L",
                )
            }.toList()
        }.also { airports = it }
    }

    /** Up to [count] good airports near [pos]; big hubs are preferred over small airports. */
    internal fun nearbyAirports(all: List<Airport>, pos: LatLon, count: Int): List<Pair<Airport, Double>> =
        all.asSequence()
            .map { it to Geo.distanceM(pos, it.pos) / 1000 }
            .filter { it.second <= MAX_AIRPORT_DISTANCE_KM }
            .sortedBy { (a, km) -> score(a, km) }
            .take(count)
            .toList()

    /** Lower is better: distance, with small airports penalised (few international routes). */
    private fun score(a: Airport, km: Double) = if (a.large) km else km * 1.8 + 120

    fun flightSeconds(distanceKm: Double): Double =
        (2 * GROUND_SEC_EACH_END + distanceKm / CRUISE_KMH * 3600).let { (it / 300).roundToLong() * 300.0 }

    fun find(context: Context, from: LatLon, to: LatLon): List<RouteOption> {
        val all = load(context)
        val origins = nearbyAirports(all, from, 2)
        val dests = nearbyAirports(all, to, 2)
        if (origins.isEmpty()) throw NoRouteException(NoRouteException.Reason.NO_ORIGIN_AIRPORT)
        if (dests.isEmpty()) throw NoRouteException(NoRouteException.Reason.NO_DEST_AIRPORT)

        val combos = origins.flatMap { o -> dests.map { d -> o to d } }
            .filter { (o, d) -> o.first.iata != d.first.iata }
            .map { (o, d) -> Triple(o, d, Geo.distanceM(o.first.pos, d.first.pos) / 1000) }
            .filter { it.third >= MIN_FLIGHT_KM }
            // big hubs close to start/destination first
            .sortedBy { (o, d, _) -> score(o.first, o.second) + score(d.first, d.second) }
            .take(3)
        if (combos.isEmpty()) throw NoRouteException(NoRouteException.Reason.TOO_CLOSE)

        return combos.map { (o, d, km) ->
            val secs = flightSeconds(km)
            val title = "${o.first.iata} → ${d.first.iata}"
            val subtitle = "${o.first.name} → ${d.first.name}"
            val dep = "${o.first.name} (${o.first.iata})"
            val arr = "${d.first.name} (${d.first.iata})"
            RouteOption(
                en = RouteText(
                    title, subtitle,
                    note = String.format(Locale.US, "Airports are %.0f km from start and %.0f km from destination", o.second, d.second),
                    startName = "$dep – take-off", endName = "$arr – landing",
                ),
                tr = RouteText(
                    title, subtitle,
                    note = String.format(Locale.US, "Havalimanları başlangıca %.0f km, varışa %.0f km uzaklıkta", o.second, d.second),
                    startName = "$dep – kalkış", endName = "$arr – iniş",
                ),
                distanceM = km * 1000,
                timed = TimedPath.forFlight(o.first.pos, d.first.pos, secs, GROUND_SEC_EACH_END),
            )
        }
    }
}

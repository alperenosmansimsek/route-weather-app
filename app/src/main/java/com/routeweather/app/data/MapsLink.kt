package com.routeweather.app.data

import com.routeweather.app.core.LatLon
import java.util.Locale

/**
 * Google Maps directions link (free, no key). Used for live traffic and to share a route:
 * https://developers.google.com/maps/documentation/urls/get-started
 */
object MapsLink {
    fun directions(from: LatLon, to: LatLon, via: List<LatLon> = emptyList()): String =
        "https://www.google.com/maps/dir/?api=1&origin=${f(from)}&destination=${f(to)}" +
            (if (via.isEmpty()) "" else "&waypoints=" + via.joinToString("%7C") { f(it) }) +
            "&travelmode=driving"

    private fun f(p: LatLon) = String.format(Locale.US, "%.5f,%.5f", p.lat, p.lon)
}

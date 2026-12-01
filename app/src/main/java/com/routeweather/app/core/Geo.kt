package com.routeweather.app.core

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

object Geo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    private fun Double.rad() = Math.toRadians(this)

    /** Great-circle distance in metres. */
    fun distanceM(a: LatLon, b: LatLon): Double {
        val dLat = (b.lat - a.lat).rad()
        val dLon = (b.lon - a.lon).rad()
        val h = sin(dLat / 2).let { it * it } +
            cos(a.lat.rad()) * cos(b.lat.rad()) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Straight (planar) interpolation – fine for the short segments of a road polyline. */
    fun lerp(a: LatLon, b: LatLon, f: Double) =
        LatLon(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f)

    /**
     * Points along the great-circle (shortest path on the globe) between [a] and [b].
     * This is the curved "airline" route you see on flight maps.
     */
    fun greatCircle(a: LatLon, b: LatLon, segments: Int): List<LatLon> {
        val lat1 = a.lat.rad(); val lon1 = a.lon.rad()
        val lat2 = b.lat.rad(); val lon2 = b.lon.rad()
        val d = distanceM(a, b) / EARTH_RADIUS_M
        if (d < 1e-9) return listOf(a, b)
        val out = ArrayList<LatLon>(segments + 1)
        for (i in 0..segments) {
            val f = i.toDouble() / segments
            val p = sin((1 - f) * d) / sin(d)
            val q = sin(f * d) / sin(d)
            val x = p * cos(lat1) * cos(lon1) + q * cos(lat2) * cos(lon2)
            val y = p * cos(lat1) * sin(lon1) + q * cos(lat2) * sin(lon2)
            val z = p * sin(lat1) + q * sin(lat2)
            out += LatLon(
                Math.toDegrees(atan2(z, sqrt(x * x + y * y))),
                Math.toDegrees(atan2(y, x)),
            )
        }
        return out
    }

    /**
     * Douglas–Peucker line simplification: drops points that deviate less than [toleranceM]
     * metres from the simplified line. Used only for drawing — a 15 000-point road polyline
     * becomes ~1–2 000 points and looks identical on screen. Iterative (no deep recursion).
     */
    fun simplify(points: List<LatLon>, toleranceM: Double): List<LatLon> {
        if (points.size < 3) return points
        val last = points.lastIndex
        val keep = BooleanArray(points.size)
        keep[0] = true; keep[last] = true
        val stack = ArrayDeque<Long>()
        stack.addLast(last.toLong()) // packed (start shl 32) or end, start = 0
        while (stack.isNotEmpty()) {
            val packed = stack.removeLast()
            val s = (packed ushr 32).toInt(); val e = (packed and 0xffffffffL).toInt()
            if (e - s < 2) continue
            val a = points[s]; val b = points[e]
            val kx = 111_320.0 * cos(((a.lat + b.lat) / 2).rad()); val ky = 110_540.0
            val bx = (b.lon - a.lon) * kx; val by = (b.lat - a.lat) * ky
            val len2 = bx * bx + by * by
            var maxD = -1.0; var idx = -1
            for (i in s + 1 until e) {
                val px = (points[i].lon - a.lon) * kx; val py = (points[i].lat - a.lat) * ky
                val d = if (len2 == 0.0) sqrt(px * px + py * py)
                else Math.abs(px * by - py * bx) / sqrt(len2)
                if (d > maxD) { maxD = d; idx = i }
            }
            if (maxD > toleranceM) {
                keep[idx] = true
                stack.addLast((s.toLong() shl 32) or idx.toLong())
                stack.addLast((idx.toLong() shl 32) or e.toLong())
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    /** Decodes a Google/OSRM encoded polyline. OSRM "polyline6" uses precision 6. */
    fun decodePolyline(encoded: String, precision: Int = 6): List<LatLon> {
        val factor = Math.pow(10.0, precision.toDouble())
        val out = ArrayList<LatLon>()
        var index = 0; var lat = 0L; var lon = 0L
        while (index < encoded.length) {
            var result = 0L; var shift = 0; var b: Int
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if (result and 1L != 0L) (result shr 1).inv() else (result shr 1)
            result = 0L; shift = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lon += if (result and 1L != 0L) (result shr 1).inv() else (result shr 1)
            out += LatLon(lat / factor, lon / factor)
        }
        return out
    }
}

package com.routeweather.app.core

/**
 * A path together with the elapsed travel time (seconds from departure) at each vertex.
 * [cumTimeSec] has the same size as [path], starts at 0 and never decreases.
 */
class TimedPath(val path: List<LatLon>, val cumTimeSec: DoubleArray) {
    init {
        require(path.size == cumTimeSec.size && path.size >= 2) { "path/time size mismatch" }
    }

    val totalSec: Double get() = cumTimeSec.last()

    /** Estimated position after [t] seconds of travel. */
    fun positionAt(t: Double): LatLon {
        if (t <= 0) return path.first()
        if (t >= totalSec) return path.last()
        // first index whose time is >= t
        var lo = 0; var hi = cumTimeSec.size - 1
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (cumTimeSec[mid] < t) lo = mid + 1 else hi = mid
        }
        val t1 = cumTimeSec[lo - 1]; val t2 = cumTimeSec[lo]
        val f = if (t2 > t1) (t - t1) / (t2 - t1) else 1.0
        return Geo.lerp(path[lo - 1], path[lo], f)
    }

    /** The part of the path travelled between [t1] and [t2] seconds (for highlighting on the map). */
    fun slice(t1: Double, t2: Double): List<LatLon> {
        val a = t1.coerceIn(0.0, totalSec); val b = t2.coerceIn(a, totalSec)
        val out = ArrayList<LatLon>()
        out += positionAt(a)
        for (i in cumTimeSec.indices) if (cumTimeSec[i] > a && cumTimeSec[i] < b) out += path[i]
        out += positionAt(b)
        return out
    }

    /**
     * Where along the route [p] is: the travel time at the nearest point of the path and the
     * distance to it. Searching starts at segment [fromIndex] so a route that passes the same
     * place twice is followed forwards.
     */
    fun locate(p: LatLon, fromIndex: Int = 0): Located {
        val kx = Math.cos(Math.toRadians(p.lat)) * 111_320.0
        val ky = 110_540.0
        var best = Located(0.0, Double.MAX_VALUE, 0)
        for (i in fromIndex.coerceIn(0, path.size - 2) until path.size - 1) {
            val a = path[i]; val b = path[i + 1]
            val ax = (a.lon - p.lon) * kx; val ay = (a.lat - p.lat) * ky
            val bx = (b.lon - p.lon) * kx; val by = (b.lat - p.lat) * ky
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val u = if (len2 > 0) (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0) else 0.0
            val x = ax + u * dx; val y = ay + u * dy
            val d = Math.sqrt(x * x + y * y)
            if (d < best.distanceM) best = Located(cumTimeSec[i] + u * (cumTimeSec[i + 1] - cumTimeSec[i]), d, i)
        }
        return best
    }

    companion object {
        /**
         * Builds the time profile of a road route.
         * [segmentDurations] (size = path.size - 1) comes from the router and reflects that
         * motorways are faster than villages. It is rescaled so it adds up to [totalSec].
         * If it is missing or broken we fall back to spreading time evenly by distance.
         */
        fun fromSegments(path: List<LatLon>, segmentDurations: DoubleArray?, totalSec: Double): TimedPath {
            val n = path.size
            val seg = DoubleArray(n - 1)
            val usable = segmentDurations != null && segmentDurations.size == n - 1 &&
                segmentDurations.all { it >= 0 } && segmentDurations.sum() > 0
            if (usable) {
                segmentDurations!!.copyInto(seg)
            } else {
                for (i in 0 until n - 1) seg[i] = Geo.distanceM(path[i], path[i + 1])
            }
            val sum = seg.sum()
            val cum = DoubleArray(n)
            var acc = 0.0
            for (i in 1 until n) {
                acc += if (sum > 0) seg[i - 1] / sum * totalSec else totalSec / (n - 1)
                cum[i] = acc
            }
            cum[n - 1] = totalSec
            return TimedPath(path, cum)
        }

        /**
         * Flight profile: [groundSec] taxi/take-off at the origin, cruise at constant speed along
         * the great circle, then [groundSec] landing/taxi at the destination.
         */
        fun forFlight(from: LatLon, to: LatLon, totalSec: Double, groundSec: Double): TimedPath {
            val arc = Geo.greatCircle(from, to, 256)
            val airborne = (totalSec - 2 * groundSec).coerceAtLeast(totalSec * 0.5)
            val ground = (totalSec - airborne) / 2
            val path = ArrayList<LatLon>(arc.size + 2)
            val cum = ArrayList<Double>(arc.size + 2)
            path += from; cum += 0.0
            for ((i, p) in arc.withIndex()) {
                path += p; cum += ground + airborne * i / (arc.size - 1)
            }
            path += to; cum += totalSec
            return TimedPath(path, cum.toDoubleArray())
        }
    }
}

/** Result of [TimedPath.locate]. [index] is the path segment the point is on. */
data class Located(val timeSec: Double, val distanceM: Double, val index: Int)

data class Sample(val offsetSec: Long, val pos: LatLon)

/**
 * Splits the trip into checkpoints every [stepSec] (default 30 min) plus the arrival point.
 */
fun sampleEvery(route: TimedPath, stepSec: Long = 1800): List<Sample> {
    val total = route.totalSec.toLong()
    val out = ArrayList<Sample>()
    var t = 0L
    while (t < total) {
        out += Sample(t, route.positionAt(t.toDouble()))
        t += stepSec
    }
    // Always end with the arrival point. If the last 30-min checkpoint is within 5 minutes of
    // arrival, the arrival replaces it (unless that checkpoint is the departure itself).
    val arrival = Sample(total, route.path.last())
    if (out.size > 1 && total - out.last().offsetSec <= 300) out[out.size - 1] = arrival
    else out += arrival
    return out
}

/** A stop on the road: [atTravelSec] of driving before it, [durationSec] long. [stopIndex] null = rest break. */
data class Pause(val atTravelSec: Double, val durationSec: Double, val stopIndex: Int? = null)

/**
 * Plans the pauses of a drive of [totalTravelSec]:
 * - a stop of [stopDurSec] at each via point (reached after [stopAtTravelSec] of driving);
 * - with [breakEverySec], a rest of [breakSec] after that much driving without a pause.
 *   No break within 10 min before a stop or 15 min before arrival; a stop resets the count.
 */
fun planPauses(
    totalTravelSec: Double,
    stopAtTravelSec: List<Double>,
    stopDurSec: List<Double>,
    breakEverySec: Double?,
    breakSec: Double,
): List<Pause> {
    val out = ArrayList<Pause>()
    var lastRest = 0.0
    fun breaksUntil(limit: Double) {
        if (breakEverySec == null || breakSec <= 0) return
        while (lastRest + breakEverySec < limit) {
            lastRest += breakEverySec
            out += Pause(lastRest, breakSec)
        }
    }
    stopAtTravelSec.forEachIndexed { k, at ->
        breaksUntil(at - 600)
        val dur = stopDurSec.getOrElse(k) { 0.0 }
        if (dur > 0) { out += Pause(at, dur, k); lastRest = at }
    }
    breaksUntil(totalTravelSec - 900)
    return out
}

/** Same route with the [pauses] (sorted by travel time) inserted: you stand still while time goes on. */
fun TimedPath.withPauses(pauses: List<Pause>): TimedPath {
    val ps = pauses.filter { it.durationSec > 0 && it.atTravelSec < totalSec }.sortedBy { it.atTravelSec }
    if (ps.isEmpty()) return this
    val pts = ArrayList<LatLon>(path.size + 2 * ps.size)
    val times = ArrayList<Double>(path.size + 2 * ps.size)
    var shift = 0.0
    var k = 0
    for (i in path.indices) {
        while (k < ps.size && ps[k].atTravelSec <= cumTimeSec[i] && i > 0) {
            val p = positionAt(ps[k].atTravelSec)
            pts += p; times += ps[k].atTravelSec + shift
            shift += ps[k].durationSec
            pts += p; times += ps[k].atTravelSec + shift
            k++
        }
        pts += path[i]; times += cumTimeSec[i] + shift
    }
    return TimedPath(pts, times.toDoubleArray())
}

/** Elapsed time (including earlier pauses) at which each pause starts. */
fun pauseStarts(pauses: List<Pause>): List<Double> {
    var before = 0.0
    return pauses.sortedBy { it.atTravelSec }.map { p -> (p.atTravelSec + before).also { before += p.durationSec } }
}

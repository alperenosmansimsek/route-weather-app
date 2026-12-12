package com.routeweather.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private val istanbul = LatLon(41.2749, 28.7321)
    private val warsaw = LatLon(52.1657, 20.9671)

    @Test fun distance_istanbul_warsaw_is_about_1346km() {
        val km = Geo.distanceM(istanbul, warsaw) / 1000
        assertEquals(1346.0, km, 5.0)
    }

    @Test fun greatCircle_starts_and_ends_at_endpoints_and_bends_north() {
        val ny = LatLon(40.64, -73.78); val tokyo = LatLon(35.55, 139.78)
        val arc = Geo.greatCircle(ny, tokyo, 100)
        assertEquals(ny.lat, arc.first().lat, 1e-6); assertEquals(tokyo.lon, arc.last().lon, 1e-6)
        // the NY→Tokyo great circle goes far north (over Alaska/Arctic), unlike a straight map line
        assertTrue(arc.maxOf { it.lat } > 60)
    }

    @Test fun decodePolyline_precision5_reference() {
        // Google's documented example
        val pts = Geo.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertEquals(3, pts.size)
        assertEquals(38.5, pts[0].lat, 1e-5); assertEquals(-120.2, pts[0].lon, 1e-5)
        assertEquals(43.252, pts[2].lat, 1e-5); assertEquals(-126.453, pts[2].lon, 1e-5)
    }

    @Test fun simplify_removes_collinear_points_and_keeps_corners() {
        val line = (0..1000).map { LatLon(0.0, it / 1000.0) } + (1..1000).map { LatLon(it / 1000.0, 1.0) }
        val s = Geo.simplify(line, 30.0)
        assertEquals(3, s.size) // start, corner, end
        assertEquals(LatLon(0.0, 1.0), s[1])
        assertEquals(line.first(), s.first()); assertEquals(line.last(), s.last())
    }

    @Test fun simplify_keeps_detail_above_tolerance() {
        // zig-zag with ~1 km amplitude must survive a 30 m tolerance
        val zig = (0..20).map { LatLon(if (it % 2 == 0) 0.0 else 0.01, it * 0.01) }
        assertEquals(zig.size, Geo.simplify(zig, 30.0).size)
    }

    @Test fun positionAt_uses_segment_durations() {
        // 3 points on a line; first segment takes 1h, second 3h
        val path = listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0), LatLon(0.0, 2.0))
        val tp = TimedPath.fromSegments(path, doubleArrayOf(3600.0, 10800.0), 14400.0)
        assertEquals(1.0, tp.positionAt(3600.0).lon, 1e-9)
        assertEquals(1.5, tp.positionAt(3600.0 + 5400.0).lon, 1e-9)
        assertEquals(0.5, tp.positionAt(1800.0).lon, 1e-9)
    }

    @Test fun fromSegments_rescales_to_router_total() {
        val path = listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0), LatLon(0.0, 2.0))
        val tp = TimedPath.fromSegments(path, doubleArrayOf(100.0, 100.0), 7200.0)
        assertEquals(7200.0, tp.totalSec, 1e-9)
        assertEquals(1.0, tp.positionAt(3600.0).lon, 1e-9)
    }

    @Test fun fromSegments_falls_back_to_distance_when_durations_mismatch() {
        val path = listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0), LatLon(0.0, 3.0))
        val tp = TimedPath.fromSegments(path, doubleArrayOf(1.0), 3000.0)
        assertEquals(1.0, tp.positionAt(1000.0).lon, 1e-6)
    }

    @Test fun sampleEvery_half_hour_with_arrival() {
        val path = listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0))
        val tp = TimedPath.fromSegments(path, null, 16 * 3600.0 + 600) // 16h10m
        val s = sampleEvery(tp)
        assertEquals(0L, s.first().offsetSec)
        assertEquals(1800L, s[1].offsetSec)
        assertEquals(16 * 3600L + 600, s.last().offsetSec)
        assertEquals(34, s.size) // 0..16h every 30 min = 33, + arrival
    }

    @Test fun sampleEvery_arrival_replaces_checkpoint_within_5_min() {
        val tp = TimedPath.fromSegments(listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0)), null, 3600.0 + 120)
        val s = sampleEvery(tp)
        assertEquals(listOf(0L, 1800L, 3720L), s.map { it.offsetSec })
    }

    @Test fun sampleEvery_short_trip_keeps_departure_and_arrival() {
        val tp = TimedPath.fromSegments(listOf(LatLon(0.0, 0.0), LatLon(0.0, 1.0)), null, 200.0)
        assertEquals(listOf(0L, 200L), sampleEvery(tp).map { it.offsetSec })
    }

    @Test fun flight_profile_waits_on_ground_then_follows_arc() {
        val tp = TimedPath.forFlight(istanbul, warsaw, 3 * 3600.0, 900.0)
        assertTrue(Geo.distanceM(istanbul, tp.positionAt(600.0)) < 1.0)
        assertTrue(Geo.distanceM(warsaw, tp.positionAt(3 * 3600.0 - 300)) < 1.0)
        val mid = tp.positionAt(1.5 * 3600)
        assertEquals(Geo.distanceM(istanbul, warsaw) / 2, Geo.distanceM(istanbul, mid), 15_000.0)
    }
}

class LocateTest {
    private val route = TimedPath(
        listOf(LatLon(40.0, 30.0), LatLon(40.0, 30.1), LatLon(40.0, 30.2)),
        doubleArrayOf(0.0, 600.0, 1800.0),
    )

    @Test fun point_on_route_gets_its_travel_time() {
        val l = route.locate(LatLon(40.0, 30.05))
        org.junit.Assert.assertEquals(300.0, l.timeSec, 1.0)
        org.junit.Assert.assertTrue(l.distanceM < 1.0)
    }

    @Test fun point_beside_route_is_projected_and_distance_reported() {
        val l = route.locate(LatLon(40.01, 30.15)) // ~1.1 km north of the second segment
        org.junit.Assert.assertEquals(1200.0, l.timeSec, 1.0)
        org.junit.Assert.assertEquals(1105.0, l.distanceM, 20.0)
        org.junit.Assert.assertEquals(1, l.index)
    }

    @Test fun search_can_start_later_on_the_route() {
        val l = route.locate(LatLon(40.0, 30.0), fromIndex = 1)
        org.junit.Assert.assertEquals(600.0, l.timeSec, 1.0)
    }
}

class PausesTest {
    @Test fun breaks_every_two_hours_but_not_just_before_arrival() {
        val p = planPauses(5.0 * 3600, emptyList(), emptyList(), 7200.0, 900.0)
        org.junit.Assert.assertEquals(listOf(7200.0, 14400.0), p.map { it.atTravelSec })
        // 4 h 10 min: the 4 h break would be 10 min before arrival → skipped
        org.junit.Assert.assertEquals(1, planPauses(4.0 * 3600 + 600, emptyList(), emptyList(), 7200.0, 900.0).size)
    }

    @Test fun a_stop_resets_the_break_count() {
        val p = planPauses(6.0 * 3600, listOf(1.5 * 3600), listOf(1800.0), 7200.0, 900.0)
        org.junit.Assert.assertEquals(listOf(1.5 * 3600, 3.5 * 3600, 5.5 * 3600), p.map { it.atTravelSec })
        org.junit.Assert.assertEquals(0, p[0].stopIndex)
        org.junit.Assert.assertNull(p[1].stopIndex)
    }

    @Test fun pauses_shift_the_timeline_and_hold_the_position() {
        val route = TimedPath(listOf(LatLon(40.0, 30.0), LatLon(40.0, 31.0)), doubleArrayOf(0.0, 3600.0))
        val r = route.withPauses(listOf(Pause(1800.0, 900.0)))
        org.junit.Assert.assertEquals(4500.0, r.totalSec, 1e-9)
        val mid = route.positionAt(1800.0)
        org.junit.Assert.assertEquals(mid.lon, r.positionAt(1800.0).lon, 1e-9)
        org.junit.Assert.assertEquals(mid.lon, r.positionAt(2400.0).lon, 1e-9) // still at the stop
        org.junit.Assert.assertEquals(31.0, r.positionAt(4500.0).lon, 1e-9)
        org.junit.Assert.assertEquals(listOf(1800.0, 3600.0), pauseStarts(listOf(Pause(1800.0, 900.0), Pause(2700.0, 600.0))))
    }
}

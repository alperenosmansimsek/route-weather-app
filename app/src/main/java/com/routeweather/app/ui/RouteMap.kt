package com.routeweather.app.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.routeweather.app.TripOption
import com.routeweather.app.core.Geo
import com.routeweather.app.core.LatLon
import com.routeweather.app.data.Weather
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private val ROUTE_COLORS = intArrayOf(
    Color.parseColor("#1565C0"), Color.parseColor("#2E7D32"), Color.parseColor("#EF6C00"),
    Color.parseColor("#6A1B9A"), Color.parseColor("#C62828"),
)

fun routeColor(i: Int) = ROUTE_COLORS[i % ROUTE_COLORS.size]

/** Map objects kept between recompositions so they are built once, not on every state change. */
private class MapState {
    var dataKey: String? = null
    val markers = ArrayList<Marker>()
    var liveMarker: Marker? = null
}

/**
 * OpenStreetMap map (free, no key) showing the route lines.
 * [highlight] = index of the route to emphasise; with [showCheckpoints] its 30-min points are drawn.
 * Lines and markers are rebuilt only when the routes change; names/weather just update marker text.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun RouteMap(
    trips: List<TripOption>,
    highlight: Int?,
    showCheckpoints: Boolean,
    modifier: Modifier = Modifier,
    nameOf: (Int) -> String? = { null },
    livePos: LatLon? = null,
) {
    val context = LocalContext.current
    val s = Fmt.s
    val state = remember { MapState() }
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            isTilesScaledToDpi = true
            minZoomLevel = 2.0
            // let the map receive drags instead of the scrolling page around it
            setOnTouchListener { v, e ->
                if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                false
            }
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    AndroidView(factory = { map }, modifier = modifier.clipToBounds(), update = { mv ->
        val hazardKey = highlight?.let { h -> trips.getOrNull(h) }?.let { t ->
            if (!t.weatherReady || !showCheckpoints) "" else t.checkpoints.indices.filter { t.checkpoints[it].hazards.isNotEmpty() }.joinToString(",")
        } ?: ""
        val dataKey = trips.joinToString { it.route.title + it.route.durationSec } + "|$highlight|$showCheckpoints|$hazardKey"
        if (state.dataKey != dataKey) {
            state.dataKey = dataKey
            rebuild(mv, state, trips, highlight, showCheckpoints)
        }
        // live GPS position (blue dot), moved without rebuilding the map
        if (livePos != null) {
            val m = state.liveMarker ?: Marker(mv).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    val px = (20 * mv.resources.displayMetrics.density).toInt()
                    setSize(px, px); setColor(Color.parseColor("#1E88E5"))
                    setStroke((3 * mv.resources.displayMetrics.density).toInt(), Color.WHITE)
                }
                state.liveMarker = this
            }
            if (!mv.overlays.contains(m)) mv.overlays += m
            m.position = GeoPoint(livePos.lat, livePos.lon)
            mv.invalidate()
        } else state.liveMarker?.let { mv.overlays.remove(it); state.liveMarker = null; mv.invalidate() }
        // cheap: refresh marker texts (names and weather arrive after the map is drawn)
        val trip = highlight?.let { trips.getOrNull(it) }
        if (trip != null) {
            state.markers.forEachIndexed { i, m ->
                val cp = trip.checkpoints.getOrNull(i) ?: return@forEachIndexed
                m.title = Fmt.time(cp.epochSec) + "  " + (nameOf(i) ?: "")
                val w = cp.weather
                m.snippet = when {
                    !trip.weatherReady -> s.loadingWeather
                    w == null -> s.noForecastYet
                    else -> {
                        val (txt, emoji) = Weather.describe(w.code, w.isDay, s)
                        "$emoji $txt · ${Fmt.temp(w.tempC)} · ${chance(w, s)}"
                    }
                }
            }
        }
    })
}

private fun rebuild(mv: MapView, state: MapState, trips: List<TripOption>, highlight: Int?, showCheckpoints: Boolean) {
    mv.overlays.clear()
    state.markers.clear()
    state.liveMarker = null
    val order = trips.indices.sortedBy { if (it == highlight) 1 else 0 } // highlighted on top
    for (i in order) {
        val emphasised = highlight == null || highlight == i
        mv.overlays += Polyline(mv).apply {
            setPoints(trips[i].route.displayPath.map { GeoPoint(it.lat, it.lon) })
            outlinePaint.color = if (emphasised) routeColor(i) else Color.argb(150, 120, 120, 120)
            outlinePaint.strokeWidth = if (emphasised) 11f else 7f
            outlinePaint.isAntiAlias = true
        }
    }
    // road sections with a hazard (±15 min around each checkpoint) in red, on top of the route
    if (showCheckpoints && highlight != null) {
        val t = trips.getOrNull(highlight)
        if (t != null && t.weatherReady) t.checkpoints.forEach { cp ->
            if (cp.hazards.isEmpty()) return@forEach
            val seg = Geo.simplify(t.route.timed.slice(cp.offsetSec - 900.0, cp.offsetSec + 900.0), 25.0)
            if (seg.size >= 2) mv.overlays += Polyline(mv).apply {
                setPoints(seg.map { GeoPoint(it.lat, it.lon) })
                outlinePaint.color = Color.parseColor("#D32F2F")
                outlinePaint.strokeWidth = 14f
                outlinePaint.isAntiAlias = true
            }
        }
    }
    val density = mv.resources.displayMetrics.density
    if (showCheckpoints && highlight != null) {
        val cps = trips.getOrNull(highlight)?.checkpoints.orEmpty()
        // two shared icons instead of one drawable per marker
        fun dot(big: Boolean) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            val px = ((if (big) 18 else 12) * density).toInt()
            setSize(px, px)
            setColor(if (big) Color.parseColor("#D32F2F") else Color.WHITE)
            setStroke((2.5f * density).toInt(), routeColor(highlight))
        }
        val small = dot(false); val big = dot(true)
        cps.forEachIndexed { idx, cp ->
            val m = Marker(mv).apply {
                position = GeoPoint(cp.pos.lat, cp.pos.lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = if (idx == 0 || idx == cps.lastIndex) big else small
            }
            state.markers += m
            mv.overlays += m
        }
    }
    val pts = (if (highlight != null) listOfNotNull(trips.getOrNull(highlight)) else trips).flatMap { it.route.displayPath }
    if (pts.isNotEmpty()) {
        val box = BoundingBox.fromGeoPointsSafe(pts.map { GeoPoint(it.lat, it.lon) }).increaseByScale(1.15f)
        if (mv.width > 0 && mv.height > 0) mv.zoomToBoundingBox(box, false, 40)
        else mv.addOnFirstLayoutListener { _, _, _, _, _ -> mv.zoomToBoundingBox(box, false, 40) }
    }
    mv.invalidate()
}

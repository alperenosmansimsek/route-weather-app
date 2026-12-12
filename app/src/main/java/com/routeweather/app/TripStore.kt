package com.routeweather.app

import android.content.Context
import com.routeweather.app.core.LatLon
import com.routeweather.app.core.Pause
import com.routeweather.app.core.TimedPath
import com.routeweather.app.data.Place
import com.routeweather.app.data.RouteOption
import com.routeweather.app.data.RouteText
import com.routeweather.app.data.Vehicle
import com.routeweather.app.data.WeatherAt
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToLong

/** Everything needed to show the last search again, even without internet. */
data class TripSnapshot(
    val savedAt: Long,
    val vehicle: Vehicle,
    val departureEpoch: Long,
    val from: Place?,
    val to: Place?,
    val stopNames: List<String>,
    val viaPos: List<LatLon>,
    val options: List<TripOption>,
    val names: Map<String, String>,
    val done: Set<String>,
)

/** Saves the last trip as JSON in the app's private storage. */
object TripStore {
    private const val FILE = "last_trip.json"

    fun save(ctx: Context, snap: TripSnapshot) {
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        tmp.writeText(toJson(snap).toString())
        tmp.renameTo(File(ctx.filesDir, FILE)) // replace in one step so a crash can't leave half a file
    }

    fun load(ctx: Context): TripSnapshot? = try {
        val f = File(ctx.filesDir, FILE)
        if (f.exists()) fromJson(JSONObject(f.readText())) else null
    } catch (e: Exception) {
        null // unreadable (e.g. older format): just start fresh
    }

    // ---- JSON ----

    internal fun toJson(s: TripSnapshot): JSONObject = JSONObject().apply {
        put("v", 1)
        put("savedAt", s.savedAt)
        put("vehicle", s.vehicle.name)
        put("departure", s.departureEpoch)
        s.from?.let { put("from", place(it)) }
        s.to?.let { put("to", place(it)) }
        put("stopNames", JSONArray(s.stopNames))
        put("via", JSONArray().apply { s.viaPos.forEach { put(r5(it.lat)); put(r5(it.lon)) } })
        put("options", JSONArray().apply { s.options.forEach { put(trip(it)) } })
        put("names", JSONObject(s.names))
        put("done", JSONArray(s.done.toList()))
    }

    internal fun fromJson(o: JSONObject): TripSnapshot {
        require(o.optInt("v") == 1)
        val via = o.getJSONArray("via").let { a -> (0 until a.length() / 2).map { LatLon(a.getDouble(2 * it), a.getDouble(2 * it + 1)) } }
        return TripSnapshot(
            savedAt = o.getLong("savedAt"),
            vehicle = Vehicle.valueOf(o.getString("vehicle")),
            departureEpoch = o.getLong("departure"),
            from = o.optJSONObject("from")?.let { place(it) },
            to = o.optJSONObject("to")?.let { place(it) },
            stopNames = o.getJSONArray("stopNames").let { a -> (0 until a.length()).map { a.getString(it) } },
            viaPos = via,
            options = o.getJSONArray("options").let { a -> (0 until a.length()).map { trip(a.getJSONObject(it)) } },
            names = o.getJSONObject("names").let { n -> n.keys().asSequence().associateWith { n.getString(it) } },
            done = o.getJSONArray("done").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
        )
    }

    private fun r5(x: Double) = Math.round(x * 1e5) / 1e5

    private fun place(p: Place) = JSONObject().put("name", p.name).put("detail", p.detail).put("lat", p.pos.lat).put("lon", p.pos.lon)
    private fun place(o: JSONObject) = Place(o.getString("name"), o.getString("detail"), LatLon(o.getDouble("lat"), o.getDouble("lon")))

    private fun text(t: RouteText) = JSONObject().put("title", t.title).put("subtitle", t.subtitle)
        .put("note", t.note).put("startName", t.startName).put("endName", t.endName)
    private fun text(o: JSONObject) = RouteText(
        o.getString("title"), o.getString("subtitle"),
        o.optString("note").ifEmpty { null }, o.optString("startName").ifEmpty { null }, o.optString("endName").ifEmpty { null },
    )

    private fun trip(t: TripOption): JSONObject {
        val r = t.route
        return JSONObject().apply {
            put("en", text(r.en)); put("tr", text(r.tr))
            put("distance", r.distanceM)
            put("path", JSONArray().apply { r.timed.path.forEach { put(r5(it.lat)); put(r5(it.lon)) } })
            put("times", JSONArray().apply { r.timed.cumTimeSec.forEach { put(it.roundToLong()) } })
            put("legEnds", JSONArray(r.legEndsSec))
            put("pauses", JSONArray().apply { r.pauses.forEach { put(JSONArray().put(it.atTravelSec).put(it.durationSec).put(it.stopIndex ?: -1)) } })
            put("checkpoints", JSONArray().apply {
                t.checkpoints.forEach { c ->
                    put(JSONObject().put("o", c.offsetSec).put("e", c.epochSec).put("lat", c.pos.lat).put("lon", c.pos.lon)
                        .put("w", c.weather?.let { weather(it) }))
                }
            })
            put("ready", t.weatherReady)
        }
    }

    private fun trip(o: JSONObject): TripOption {
        val p = o.getJSONArray("path"); val tm = o.getJSONArray("times")
        val path = (0 until p.length() / 2).map { LatLon(p.getDouble(2 * it), p.getDouble(2 * it + 1)) }
        val times = DoubleArray(tm.length()) { tm.getDouble(it) }
        val pauses = o.getJSONArray("pauses").let { a ->
            (0 until a.length()).map { a.getJSONArray(it) }.map { x -> Pause(x.getDouble(0), x.getDouble(1), x.getInt(2).takeIf { it >= 0 }) }
        }
        val route = RouteOption(
            en = text(o.getJSONObject("en")), tr = text(o.getJSONObject("tr")),
            distanceM = o.getDouble("distance"),
            timed = TimedPath(path, times),
            legEndsSec = o.getJSONArray("legEnds").let { a -> (0 until a.length()).map { a.getDouble(it) } },
            pauses = pauses,
        )
        val cps = o.getJSONArray("checkpoints").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { c ->
                Checkpoint(c.getLong("o"), c.getLong("e"), LatLon(c.getDouble("lat"), c.getDouble("lon")), c.optJSONObject("w")?.let { weather(it) })
            }
        }
        return TripOption(route, cps, o.getBoolean("ready"))
    }

    private fun weather(w: WeatherAt) = JSONObject().put("t", w.tempC).put("p", w.precipProbability).put("mm", w.precipMm)
        .put("c", w.code).put("d", w.isDay).put("sp", w.snowProbability).put("cm", w.snowCm)
        .put("g", w.gustKmh).put("vis", w.visibilityM)

    private fun weather(o: JSONObject): WeatherAt {
        fun d(k: String) = if (o.has(k) && !o.isNull(k)) o.getDouble(k) else null
        fun i(k: String) = if (o.has(k) && !o.isNull(k)) o.getInt(k) else null
        return WeatherAt(o.getDouble("t"), i("p"), d("mm"), o.getInt("c"), o.getBoolean("d"), i("sp"), d("cm"), d("g"), d("vis"))
    }
}

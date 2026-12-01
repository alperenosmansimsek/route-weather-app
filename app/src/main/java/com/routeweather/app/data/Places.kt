package com.routeweather.app.data

import com.routeweather.app.core.LatLon
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class Place(val name: String, val detail: String, val pos: LatLon) {
    val label: String get() = if (detail.isBlank()) name else "$name, $detail"
}

/**
 * Worldwide place search (cities, districts, villages, streets, POIs) on OpenStreetMap data.
 * Primary: Photon (komoot). Fallback: Open-Meteo geocoding (towns/cities only).
 */
object Places {

    fun search(query: String): List<Place> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        return try {
            searchPhoton(q).ifEmpty { searchOpenMeteo(q) }
        } catch (e: Exception) {
            searchOpenMeteo(q)
        }
    }

    private fun searchPhoton(q: String): List<Place> {
        val body = Http.get("https://photon.komoot.io/api/?q=${Http.enc(q)}&limit=8&lang=en", 20_000)
        val features = JSONObject(body).getJSONArray("features")
        val out = ArrayList<Place>()
        for (i in 0 until features.length()) {
            val f = features.getJSONObject(i)
            val p = f.getJSONObject("properties")
            val c = f.getJSONObject("geometry").getJSONArray("coordinates")
            val name = p.optString("name").ifBlank {
                listOf(p.optString("street"), p.optString("housenumber")).filter { it.isNotBlank() }.joinToString(" ")
            }
            if (name.isBlank()) continue
            val detail = listOf("district", "city", "county", "state", "country")
                .map { p.optString(it) }
                .filter { it.isNotBlank() && !it.equals(name, true) }
                .distinct()
                .joinToString(", ")
            val place = Place(name, detail, LatLon(c.getDouble(1), c.getDouble(0)))
            if (out.none { it.label == place.label }) out += place
        }
        return out
    }

    private fun searchOpenMeteo(q: String): List<Place> {
        val body = Http.get(
            "https://geocoding-api.open-meteo.com/v1/search?name=${Http.enc(q)}&count=8&language=en&format=json",
            20_000,
        )
        val arr = JSONObject(body).optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val r = arr.getJSONObject(i)
            val detail = listOf("admin2", "admin1", "country").map { r.optString(it) }
                .filter { it.isNotBlank() }.distinct().joinToString(", ")
            Place(r.getString("name"), detail, LatLon(r.getDouble("latitude"), r.getDouble("longitude")))
        }
    }

    private val reverseCache = ConcurrentHashMap<String, String>()

    /**
     * Name of the nearest settlement to [pos], e.g. "Mikelis, Yusufeli, Artvin".
     * Returns null if nothing is nearby (open sea, desert, while flying over remote areas).
     */
    fun nearestName(pos: LatLon): String? {
        val key = String.format(Locale.US, "%.3f,%.3f", pos.lat, pos.lon)
        reverseCache[key]?.let { return it.ifEmpty { null } }
        val url = "https://photon.komoot.io/reverse?lat=${pos.lat}&lon=${pos.lon}&lang=en&limit=1" +
            "&layer=city&layer=district&layer=locality&radius=15"
        val features = JSONObject(Http.getFirst(listOf(url), 20_000)).getJSONArray("features")
        val name = if (features.length() == 0) "" else {
            val p = features.getJSONObject(0).getJSONObject("properties")
            // only use "name" when it is a settlement; otherwise it can be a building/POI name
            val fields = if (p.optString("osm_key") == "place") listOf("name", "city", "county", "state")
            else listOf("district", "city", "county", "state")
            fields
                .map { p.optString(it) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(3)
                .joinToString(", ")
                .let { s -> val cc = p.optString("countrycode"); if (cc.isNotBlank()) "$s ($cc)" else s }
        }
        reverseCache[key] = name
        return name.ifEmpty { null }
    }
}

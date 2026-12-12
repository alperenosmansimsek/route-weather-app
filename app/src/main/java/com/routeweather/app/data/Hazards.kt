package com.routeweather.app.data

/** Driving hazards, worst first. [severity] weighs them when comparing departure times. */
enum class Hazard(val severity: Int) {
    BLIZZARD(4), ICE(3), STORM(3), SNOW(2), HEAVY_RAIN(2), WIND(2), FOG(2),
}

/**
 * Turns a forecast into road hazards. Thresholds are deliberately simple and conservative:
 * they flag conditions that usually make driving slower or more dangerous.
 */
object Hazards {
    const val GUST_KMH = 60.0
    const val FOG_VISIBILITY_M = 1000.0
    const val HEAVY_RAIN_MM = 4.0
    const val BLIZZARD_GUST_KMH = 50.0
    const val HEAVY_SNOW_CM = 2.0

    private val FREEZING_CODES = setOf(56, 57, 66, 67)
    private val FOG_CODES = setOf(45, 48)

    fun of(w: WeatherAt?): List<Hazard> {
        if (w == null) return emptyList()
        val p = w.precipProbability ?: 0
        val out = ArrayList<Hazard>()
        if (w.code >= 95 && p >= 30) out += Hazard.STORM
        if ((w.code in FREEZING_CODES && p >= 30) || (!w.isSnow && w.tempC <= 1.0 && p >= 40)) out += Hazard.ICE
        // heavy or wind-driven snow: drifts and closed passes are likely
        if (w.isSnow && p >= 50 && ((w.gustKmh ?: 0.0) >= BLIZZARD_GUST_KMH || (w.snowCm ?: 0.0) >= HEAVY_SNOW_CM)) out += Hazard.BLIZZARD
        if (w.isSnow && p >= 40) out += Hazard.SNOW
        if (!w.isSnow && p >= 40 && ((w.precipMm ?: 0.0) >= HEAVY_RAIN_MM || w.code == 65 || w.code == 82)) out += Hazard.HEAVY_RAIN
        if ((w.gustKmh ?: 0.0) >= GUST_KMH) out += Hazard.WIND
        if ((w.visibilityM ?: Double.MAX_VALUE) < FOG_VISIBILITY_M || w.code in FOG_CODES) out += Hazard.FOG
        return out.sortedBy { it.ordinal }
    }

    /**
     * Risk of one 30-minute checkpoint, used to rank departure times:
     * hazard severities plus the chance of precipitation (0–1).
     */
    fun risk(w: WeatherAt?): Double {
        if (w == null) return 0.0
        return of(w).sumOf { it.severity } + (w.precipProbability ?: 0) / 100.0
    }
}

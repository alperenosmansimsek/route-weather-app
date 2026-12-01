package com.routeweather.app.ui

import com.routeweather.app.i18n.En
import com.routeweather.app.i18n.S
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** Current language; set by the activity before drawing the screen. */
    var s: S = En
        set(value) {
            field = value
            dayHm = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", value.lang.locale)
            day = DateTimeFormatter.ofPattern("EEE d MMM", value.lang.locale)
        }
    private var dayHm = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH)
    private var day = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    fun duration(sec: Double): String {
        val m = (sec / 60).roundToInt()
        val h = m / 60; val r = m % 60
        return when {
            h == 0 -> "$r ${s.min}"
            r == 0 -> "$h ${s.h}"
            else -> "$h ${s.h} $r ${s.min}"
        }
    }

    /** "+2:30" style elapsed time. */
    fun elapsed(sec: Long): String = "+%d:%02d".format(sec / 3600, (sec % 3600) / 60)

    fun time(epochSec: Long): String = hm.format(Instant.ofEpochSecond(epochSec).atZone(zone))
    fun dayTime(epochSec: Long): String = dayHm.format(Instant.ofEpochSecond(epochSec).atZone(zone))
    fun dayTime(dt: LocalDateTime): String = dayHm.format(dt)
    fun day(epochSec: Long): String = day.format(Instant.ofEpochSecond(epochSec).atZone(zone))
    fun sameDay(a: Long, b: Long): Boolean =
        Instant.ofEpochSecond(a).atZone(zone).toLocalDate() == Instant.ofEpochSecond(b).atZone(zone).toLocalDate()

    fun km(m: Double): String = String.format(Locale.US, "%,d km", (m / 1000).roundToInt())
    fun temp(c: Double): String = "${c.roundToInt()}°"
}

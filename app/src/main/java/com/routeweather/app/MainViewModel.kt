package com.routeweather.app

import android.annotation.SuppressLint
import android.app.Application
import android.location.LocationListener
import android.location.LocationManager
import android.speech.tts.TextToSpeech
import android.os.Looper
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.routeweather.app.core.LatLon
import com.routeweather.app.core.planPauses
import com.routeweather.app.core.sampleEvery
import com.routeweather.app.core.withPauses
import com.routeweather.app.data.CarRoutes
import com.routeweather.app.data.Flights
import com.routeweather.app.data.Hazard
import com.routeweather.app.data.Hazards
import com.routeweather.app.data.NoRouteException
import com.routeweather.app.data.Place
import com.routeweather.app.data.Places
import com.routeweather.app.data.RouteOption
import com.routeweather.app.data.Vehicle
import com.routeweather.app.data.Weather
import com.routeweather.app.data.WeatherAt
import com.routeweather.app.data.WeatherQuery
import com.routeweather.app.i18n.Lang
import com.routeweather.app.i18n.S
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** One 30-minute checkpoint: where you are estimated to be, and when. Weather is added afterwards. */
data class Checkpoint(
    val offsetSec: Long,
    val epochSec: Long,
    val pos: LatLon,
    val weather: WeatherAt? = null,
) {
    val hazards: List<Hazard> get() = Hazards.of(weather)
}

data class TripOption(
    val route: RouteOption,
    val checkpoints: List<Checkpoint>,
    val weatherReady: Boolean = false,
) {
    val maxRain: Int? get() = checkpoints.mapNotNull { it.weather?.takeIf { w -> !w.isSnow }?.precipProbability }.maxOrNull()
    val maxSnow: Int? get() = checkpoints.mapNotNull { it.weather?.takeIf { w -> w.isSnow }?.precipProbability }.maxOrNull()
    val minTemp: Double? get() = checkpoints.mapNotNull { it.weather?.tempC }.minOrNull()
    val maxTemp: Double? get() = checkpoints.mapNotNull { it.weather?.tempC }.maxOrNull()
    val hazards: List<Hazard> get() = checkpoints.flatMap { it.hazards }.distinct().sortedBy { it.ordinal }
}

/** Live trip state: where the traveller is on the route and when they will arrive. */
data class LiveState(
    val option: Int,
    val pos: LatLon? = null,          // null until the first GPS fix
    val progressSec: Double = 0.0,    // travel time already covered on the route
    val offRouteM: Double = 0.0,
    val etaEpoch: Long = 0,
    val delaySec: Long = 0,           // + late, − early compared with the plan
)

/** One candidate departure time and how the trip would look. */
data class DepartureChoice(
    val epochSec: Long,
    val risk: Double,
    val maxRain: Int,
    val maxSnow: Int,
    val hazards: List<Hazard>,
)

class DepartureScan(val option: Int, val currentEpoch: Long, val choices: List<DepartureChoice>) {
    val current: DepartureChoice? get() = choices.firstOrNull { it.epochSec == currentEpoch }
    /** Lowest risk; among (nearly) equal ones the closest to the chosen time. */
    val best: DepartureChoice? get() {
        val min = choices.minOfOrNull { it.risk } ?: return null
        return choices.filter { it.risk <= min + 0.05 }.minByOrNull { kotlin.math.abs(it.epochSec - currentEpoch) }
    }
}

/** What the search is doing right now, shown to the user step by step. */
enum class Stage {
    IDLE, ROUTES, POSITIONS, WEATHER;

    fun label(s: S) = when (this) {
        IDLE -> ""; ROUTES -> s.stageRoutes; POSITIONS -> s.stagePositions; WEATHER -> s.stageWeather
    }
}

/** A message rendered in whatever language is selected when it is shown. */
typealias Msg = (S) -> String

/** Rest breaks while driving. */
enum class BreakPlan(val everySec: Double?, val breakSec: Double) {
    NONE(null, 0.0), SHORT(2 * 3600.0, 15 * 60.0), LONG(3 * 3600.0, 30 * 60.0),
}

/** A via point on a car trip and how long you stay there. */
class StopField {
    val field = FieldState()
    var minutes by mutableStateOf(15)
}

class FieldState {
    var text by mutableStateOf("")
    var selected by mutableStateOf<Place?>(null)
    val suggestions = mutableStateListOf<Place>()
    var searching by mutableStateOf(false)
    var error by mutableStateOf<Msg?>(null)
    internal var job: Job? = null
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** App language, chosen with the ENG/TR switch (first start: phone language). */
    var lang by mutableStateOf(
        prefs.getString("lang", null)?.let { saved -> Lang.entries.firstOrNull { it.name == saved } }
            ?: if (Locale.getDefault().language == "tr") Lang.TR else Lang.EN,
    )
        private set
    val s: S get() = S.of(lang)

    fun changeLang(l: Lang) {
        lang = l
        prefs.edit().putString("lang", l.name).apply()
    }

    var vehicle by mutableStateOf(Vehicle.CAR)
    val from = FieldState()
    val to = FieldState()
    var departure by mutableStateOf(defaultDeparture())

    var stage by mutableStateOf(Stage.IDLE)
    val loading: Boolean get() = stage != Stage.IDLE
    var error by mutableStateOf<Msg?>(null)
    val options = mutableStateListOf<TripOption>()
    var searchedVehicle by mutableStateOf(Vehicle.CAR)
    var departureEpochSec by mutableStateOf(0L)
    private var fromName = ""
    private var toName = ""

    val stops = mutableStateListOf<StopField>()
    var breakPlan by mutableStateOf(BreakPlan.NONE)
    /** Names of the via points used in the last search (for the timeline rows). */
    var stopNames by mutableStateOf<List<String>>(emptyList())
        private set

    fun addStop() { if (stops.size < 3) stops += StopField() }
    fun removeStop(i: Int) { stops.getOrNull(i)?.field?.job?.cancel(); if (i in stops.indices) stops.removeAt(i) }

    /** Nearest town per checkpoint, key = "option:checkpoint". Kept apart so a new name only redraws its row. */
    val placeNames = mutableStateMapOf<String, String>()
    /** Keys whose lookup finished (with or without a name). */
    val placeDone = mutableStateMapOf<String, Boolean>()

    var detailsIndex by mutableStateOf<Int?>(null)

    /** Positions of the last search, for the Google Maps link. */
    var fromPos by mutableStateOf<LatLon?>(null)
        private set
    var toPos by mutableStateOf<LatLon?>(null)
        private set
    var viaPos by mutableStateOf<List<LatLon>>(emptyList())
        private set

    /** Set when the shown trip was restored from the phone instead of searched now. */
    var restoredAt by mutableStateOf<Long?>(null)
        private set
    var savedOffline by mutableStateOf(false)
        private set
    private var saveJob: Job? = null

    var voiceAlerts by mutableStateOf(prefs.getBoolean("voice", true))
        private set
    fun toggleVoice() {
        voiceAlerts = !voiceAlerts
        prefs.edit().putBoolean("voice", voiceAlerts).apply()
        if (voiceAlerts && live != null) ensureTts()
    }
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val alerted = HashSet<Int>()

    var scan by mutableStateOf<DepartureScan?>(null)
        private set
    var scanning by mutableStateOf(false)
        private set
    var scanError by mutableStateOf<Msg?>(null)
        private set
    private var scanJob: Job? = null

    var live by mutableStateOf<LiveState?>(null)
        private set
    var liveError by mutableStateOf<Msg?>(null)
        private set
    private var locationManager: LocationManager? = null
    private var listener: LocationListener? = null
    private var liveIndex = 0          // path segment of the last fix, to follow the route forwards
    private var weatherShiftSec = 0L   // timing shift used for the weather currently shown
    private var weatherAtMs = 0L
    private var liveWeatherJob: Job? = null

    private var searchJob: Job? = null
    private val namesParent = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val nameGate = Semaphore(3)
    private val requested = HashSet<String>()

    companion object {
        const val MAX_DAYS_AHEAD = 14L

        fun defaultDeparture(): LocalDateTime {
            val now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
            return now.plusMinutes((15 - now.minute % 15).toLong())
        }

        fun key(option: Int, checkpoint: Int) = "$option:$checkpoint"
    }

    // ---------- place autocomplete ----------

    fun onQueryChange(field: FieldState, text: String) {
        field.text = text
        field.selected = null
        field.error = null
        field.job?.cancel()
        if (text.trim().length < 2) {
            field.suggestions.clear(); field.searching = false; return
        }
        field.job = viewModelScope.launch {
            delay(350) // wait until the user pauses typing
            field.searching = true
            try {
                val res = withContext(Dispatchers.IO) { Places.search(text) }
                field.suggestions.clear(); field.suggestions.addAll(res)
                if (res.isEmpty()) field.error = { it.noPlaces }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                field.error = { it.placeUnreachable }
            } catch (e: Exception) {
                field.error = { it.placeFailed }
            } finally {
                field.searching = false
            }
        }
    }

    fun onPlacePicked(field: FieldState, place: Place) {
        field.job?.cancel()
        field.selected = place
        field.text = place.label
        field.suggestions.clear()
        field.error = null
    }

    // ---------- search: routes → positions → weather ----------

    fun search() {
        val a = from.selected; val b = to.selected
        error = null
        if (a == null || b == null) {
            error = { it.pickBoth }; return
        }
        val dep = departure
        if (dep.isBefore(LocalDateTime.now().minusMinutes(5))) {
            error = { it.pastDeparture }; return
        }
        val depEpoch = dep.atZone(ZoneId.systemDefault()).toEpochSecond()
        val mode = vehicle
        // via points (car only): ignore empty rows, but every typed one must be picked from the list
        val via = if (mode == Vehicle.CAR) stops.filter { it.field.text.isNotBlank() || it.field.selected != null } else emptyList()
        if (via.any { it.field.selected == null }) { error = { it.pickStops }; return }
        val viaPlaces = via.map { it.field.selected!! }
        val viaMinutes = via.map { it.minutes }
        val plan = if (mode == Vehicle.CAR) breakPlan else BreakPlan.NONE

        searchJob?.cancel()
        namesParent.cancelChildren()
        synchronized(requested) { requested.clear() }
        placeNames.clear(); placeDone.clear()
        options.clear()
        detailsIndex = null
        scanJob?.cancel(); scan = null; scanning = false; scanError = null
        stopLive()

        searchJob = viewModelScope.launch {
            try {
                // 1) routes
                stage = Stage.ROUTES
                val routes = withContext(Dispatchers.IO) {
                    val r = if (mode == Vehicle.CAR) {
                        CarRoutes.find(listOf(a.pos) + viaPlaces.map { it.pos } + b.pos).map { r ->
                            val pauses = planPauses(
                                r.timed.totalSec, r.legEndsSec, viaMinutes.map { it * 60.0 }, plan.everySec, plan.breakSec,
                            )
                            r.copy(timed = r.timed.withPauses(pauses), pauses = pauses)
                        }
                    } else Flights.find(getApplication(), a.pos, b.pos)
                    r.forEach { it.displayPath } // simplify map lines off the UI thread
                    r
                }

                // 2) estimated position every 30 min (shown right away, names load in the background)
                stage = Stage.POSITIONS
                val trips = withContext(Dispatchers.Default) {
                    routes.map { r ->
                        val samples = sampleEvery(r.timed)
                        TripOption(r, samples.map { Checkpoint(it.offsetSec, depEpoch + it.offsetSec, it.pos) })
                    }
                }
                searchedVehicle = mode
                fromName = a.name; toName = b.name
                stopNames = viaPlaces.map { it.name }
                fromPos = a.pos; toPos = b.pos; viaPos = viaPlaces.map { it.pos }
                restoredAt = null; savedOffline = false
                departureEpochSec = depEpoch
                options.addAll(trips)
                trips.indices.forEach { loadNames(it) }

                // 3) weather for each of those positions at that exact time
                stage = Stage.WEATHER
                val withWeather = withContext(Dispatchers.IO) {
                    val all = trips.flatMap { t -> t.checkpoints.map { WeatherQuery(it.pos, it.epochSec) } }
                    val w = Weather.fetch(all)
                    var k = 0
                    trips.map { t -> t.copy(checkpoints = t.checkpoints.map { it.copy(weather = w[k++]) }, weatherReady = true) }
                }
                for (i in withWeather.indices) options[i] = withWeather[i]
                persist()
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoRouteException) {
                error = { e.message(it.lang) }
            } catch (e: IOException) {
                val detail = e.message?.take(120).orEmpty()
                error = if (options.isEmpty()) { s -> s.networkRoutes(detail) } else { s -> s.weatherFailed }
            } catch (e: Exception) {
                val detail = e.message?.take(150).orEmpty()
                error = { it.generic(detail) }
            } finally {
                stage = Stage.IDLE
            }
        }
    }

    // ---------- best departure time ----------

    /**
     * Compares departures every hour from 6 h before to 24 h after the searched time (never in
     * the past) for one route. The hourly data is downloaded once for all checkpoints and then
     * evaluated for each candidate, so this costs about as much as one normal search.
     */
    fun findBestDeparture(option: Int) {
        val trip = options.getOrNull(option) ?: return
        val base = departureEpochSec
        scanJob?.cancel()
        scan = null; scanError = null; scanning = true
        scanJob = viewModelScope.launch {
            try {
                val now = System.currentTimeMillis() / 1000
                val candidates = (-6..24).map { base + it * 3600L }.filter { it >= now - 300 }
                // at most ~20 places along the route; each stands for `step` checkpoints
                val step = ((trip.checkpoints.size + 19) / 20).coerceAtLeast(1)
                val points = trip.checkpoints.filterIndexed { i, _ -> i % step == 0 || i == trip.checkpoints.lastIndex }
                val first = candidates.first(); val last = candidates.last()
                val result = withContext(Dispatchers.IO) {
                    val f = Weather.forecasts(points.map { Weather.Span(it.pos, first + it.offsetSec, last + it.offsetSec) })
                    candidates.mapNotNull { dep ->
                        val ws = points.indices.map { f[it].at(dep + points[it].offsetSec) }
                        if (ws.any { it == null }) return@mapNotNull null // beyond the forecast range
                        DepartureChoice(
                            epochSec = dep,
                            risk = ws.sumOf { Hazards.risk(it) } * step,
                            maxRain = ws.filter { !it!!.isSnow }.maxOfOrNull { it!!.precipProbability ?: 0 } ?: 0,
                            maxSnow = ws.filter { it!!.isSnow }.maxOfOrNull { it!!.precipProbability ?: 0 } ?: 0,
                            hazards = ws.flatMap { Hazards.of(it) }.distinct().sortedBy { it.ordinal },
                        )
                    }
                }
                if (result.isEmpty()) scanError = { it.bestNoData } else scan = DepartureScan(option, base, result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                scanError = { it.bestFailed }
            } finally {
                scanning = false
            }
        }
    }

    /** Takes a suggested departure time and searches again. */
    fun useDeparture(epochSec: Long) {
        departure = java.time.Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()).toLocalDateTime()
        search()
    }

    // ---------- live trip ----------

    /** Starts following the phone's GPS along route [option] (location permission already granted). */
    @SuppressLint("MissingPermission")
    fun startLive(option: Int) {
        stopLive()
        liveError = null
        val lm = getApplication<Application>().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            try { lm.isProviderEnabled(it) } catch (e: Exception) { false }
        }
        if (providers.isEmpty()) { liveError = { it.liveNoGps }; return }
        val l = LocationListener { loc -> onFix(LatLon(loc.latitude, loc.longitude)) }
        try {
            providers.forEach { lm.requestLocationUpdates(it, 10_000L, 30f, l, Looper.getMainLooper()) }
        } catch (e: SecurityException) {
            liveError = { it.liveDenied }; return
        }
        locationManager = lm; listener = l
        liveIndex = 0; weatherShiftSec = 0; weatherAtMs = 0
        live = LiveState(option)
        alerted.clear()
        LiveTripService.start(getApplication(), lang, s.liveWaiting)
        if (voiceAlerts) ensureTts()
        providers.firstNotNullOfOrNull { lm.getLastKnownLocation(it) }
            ?.takeIf { System.currentTimeMillis() - it.time < 5 * 60_000 }
            ?.let { onFix(LatLon(it.latitude, it.longitude)) }
    }

    fun stopLive() {
        if (live != null) LiveTripService.stop(getApplication())
        tts?.stop()
        listener?.let { l -> try { locationManager?.removeUpdates(l) } catch (e: Exception) { } }
        listener = null; locationManager = null
        liveWeatherJob?.cancel()
        live = null
    }

    fun livePermissionDenied() { liveError = { it.liveDenied } }

    override fun onCleared() {
        tts?.shutdown(); tts = null
        stopLive()
        super.onCleared()
    }

    private fun onFix(pos: LatLon) {
        val state = live ?: return
        val option = state.option
        val trip = options.getOrNull(option) ?: return
        val route = trip.route.timed
        viewModelScope.launch {
            val located = withContext(Dispatchers.Default) {
                // follow the route forwards; search everything again if we seem to have left it
                route.locate(pos, (liveIndex - 20).coerceAtLeast(0)).let { if (it.distanceM > 2_000) route.locate(pos) else it }
            }
            if (live?.option != option) return@launch
            liveIndex = located.index
            val now = System.currentTimeMillis() / 1000
            val progress = located.timeSec
            val eta = now + (route.totalSec - progress).toLong()
            val planned = departureEpochSec + route.totalSec.toLong()
            live = LiveState(option, pos, progress, located.distanceM, eta, eta - planned)
            retime(option, now, progress)
            val total = route.totalSec
            Notifier.updateLive(getApplication(), s, s.liveStatus(fmtDur(progress), fmtDur(total - progress), fmtClock(eta)))
            checkAlerts(option, progress)
        }
    }

    private fun fmtDur(sec: Double): String {
        val m = (sec.coerceAtLeast(0.0) / 60).roundToInt()
        return if (m < 60) "$m ${s.min}" else "${m / 60} ${s.h} ${m % 60} ${s.min}"
    }
    private fun fmtClock(epoch: Long) = java.time.Instant.ofEpochSecond(epoch).atZone(ZoneId.systemDefault())
        .toLocalTime().toString().take(5)

    /** Warns once about the next checkpoint with a hazard within the coming hour (notification + voice). */
    private fun checkAlerts(option: Int, progress: Double) {
        val trip = options.getOrNull(option) ?: return
        val next = trip.checkpoints.withIndex().firstOrNull { (i, cp) ->
            cp.offsetSec > progress && cp.offsetSec - progress <= 3600 && cp.hazards.isNotEmpty() && i !in alerted
        } ?: return
        alerted += next.index
        val cp = next.value
        val min = ((cp.offsetSec - progress) / 60).toLong().coerceAtLeast(1)
        val place = (placeName(option, next.index) ?: "").replace(Regex("\\s*\\([A-Z]{2}\\)$"), "")
        val temp = cp.weather?.let { "${it.tempC.roundToInt()}°C" } ?: ""
        val text = s.alert(min, place, temp, cp.hazards.joinToString(", ") { s.hazard(it) })
        Notifier.alert(getApplication(), s, text)
        if (voiceAlerts) speak(text)
    }

    private fun ensureTts() {
        if (tts != null) return
        tts = TextToSpeech(getApplication()) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }

    private fun speak(text: String) {
        val t = tts ?: return
        if (!ttsReady) return
        val ok = t.setLanguage(lang.locale)
        if (ok == TextToSpeech.LANG_MISSING_DATA || ok == TextToSpeech.LANG_NOT_SUPPORTED) return // no voice for this language
        t.speak(text.replace("⚠️", ""), TextToSpeech.QUEUE_ADD, null, "alert-${System.nanoTime()}")
    }

    // ---------- offline copy ----------

    /** Saves the shown trip on the phone a moment after the last change (names arrive one by one). */
    private fun persist() {
        if (options.isEmpty()) return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(2_000)
            val snap = TripSnapshot(
                savedAt = System.currentTimeMillis() / 1000,
                vehicle = searchedVehicle, departureEpoch = departureEpochSec,
                from = from.selected, to = to.selected, stopNames = stopNames, viaPos = viaPos,
                options = options.toList(), names = placeNames.toMap(), done = placeDone.keys.toSet(),
            )
            try {
                withContext(Dispatchers.IO) { TripStore.save(getApplication(), snap) }
                savedOffline = true
            } catch (e: Exception) { }
        }
    }

    /** On start: show the last trip again if it has not finished more than 12 hours ago. */
    private fun restore() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { TripStore.load(getApplication()) } ?: return@launch
            if (options.isNotEmpty() || searchJob?.isActive == true) return@launch
            val arrival = snap.options.maxOfOrNull { it.checkpoints.lastOrNull()?.epochSec ?: 0 } ?: 0
            if (arrival < System.currentTimeMillis() / 1000 - 12 * 3600) return@launch
            vehicle = snap.vehicle; searchedVehicle = snap.vehicle
            snap.from?.let { onPlacePicked(from, it) }
            snap.to?.let { onPlacePicked(to, it) }
            departureEpochSec = snap.departureEpoch
            fromName = snap.from?.name ?: ""; toName = snap.to?.name ?: ""
            fromPos = snap.from?.pos; toPos = snap.to?.pos; viaPos = snap.viaPos
            stopNames = snap.stopNames
            placeNames.putAll(snap.names)
            snap.done.forEach { placeDone[it] = true }
            options.addAll(snap.options)
            restoredAt = snap.savedAt; savedOffline = true
        }
    }

    init { restore() }

    /** Moves the remaining checkpoints to the new times; refreshes their weather when the shift is large. */
    private fun retime(option: Int, now: Long, progress: Double) {
        val trip = options.getOrNull(option) ?: return
        val shift = now - progress.toLong() - departureEpochSec // how much later than planned we are at this point
        val moved = trip.checkpoints.map { cp ->
            if (cp.offsetSec > progress) cp.copy(epochSec = departureEpochSec + shift + cp.offsetSec) else cp
        }
        options[option] = trip.copy(checkpoints = moved)
        val stale = System.currentTimeMillis() - weatherAtMs > 20 * 60_000
        if ((kotlin.math.abs(shift - weatherShiftSec) < 600 && !stale) || liveWeatherJob?.isActive == true) return
        weatherShiftSec = shift; weatherAtMs = System.currentTimeMillis()
        liveWeatherJob = viewModelScope.launch {
            try {
                val remaining = moved.withIndex().filter { it.value.offsetSec > progress }
                val ws = withContext(Dispatchers.IO) { Weather.fetch(remaining.map { WeatherQuery(it.value.pos, it.value.epochSec) }) }
                val cur = options.getOrNull(option) ?: return@launch
                val updated = cur.checkpoints.toMutableList()
                // times may have moved by a few seconds since; a forecast for a few minutes earlier is fine
                remaining.forEachIndexed { k, (i, _) ->
                    if (i < updated.size) updated[i] = updated[i].copy(weather = ws[k] ?: updated[i].weather)
                }
                options[option] = cur.copy(checkpoints = updated)
                persist()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                weatherAtMs = 0 // try again on the next fix
            }
        }
    }

    // ---------- details ----------

    fun openDetails(index: Int) {
        detailsIndex = index
        if (scan?.option != index) { scanJob?.cancel(); scan = null; scanning = false; scanError = null }
        loadNames(index)
    }

    fun closeDetails() {
        detailsIndex = null
    }

    /** Name shown for a checkpoint: start/end are known (place or airport), others come from the lookup. */
    fun placeName(option: Int, checkpoint: Int): String? {
        val trip = options.getOrNull(option) ?: return null
        val t = trip.route.text(lang)
        return when (checkpoint) {
            0 -> t.startName ?: fromName
            trip.checkpoints.lastIndex -> t.endName ?: toName
            else -> placeNames[key(option, checkpoint)]
        }
    }

    fun placeLookupDone(option: Int, checkpoint: Int): Boolean {
        val last = options.getOrNull(option)?.checkpoints?.lastIndex
        return checkpoint == 0 || checkpoint == last || placeDone[key(option, checkpoint)] == true
    }

    /** Looks up the nearest town for each checkpoint of one option (3 requests at a time, cached). */
    private fun loadNames(option: Int) {
        val trip = options.getOrNull(option) ?: return
        trip.checkpoints.forEachIndexed { ci, cp ->
            if (ci == 0 || ci == trip.checkpoints.lastIndex) return@forEachIndexed // known without a lookup
            val k = key(option, ci)
            if (!synchronized(requested) { requested.add(k) }) return@forEachIndexed
            viewModelScope.launch(namesParent) {
                nameGate.withPermit {
                    val name = try {
                        withContext(Dispatchers.IO) { Places.nearestName(cp.pos) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    if (name != null) placeNames[k] = name
                    placeDone[k] = true
                    persist()
                }
            }
        }
    }
}

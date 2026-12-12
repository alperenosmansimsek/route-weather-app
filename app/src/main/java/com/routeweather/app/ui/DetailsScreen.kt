package com.routeweather.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Switch
import com.routeweather.app.data.MapsLink
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.routeweather.app.Checkpoint
import com.routeweather.app.DepartureChoice
import com.routeweather.app.DepartureScan
import com.routeweather.app.data.Hazard
import com.routeweather.app.core.pauseStarts
import kotlin.math.roundToInt
import com.routeweather.app.MainViewModel
import com.routeweather.app.data.Vehicle
import com.routeweather.app.data.Weather
import com.routeweather.app.data.WeatherAt
import com.routeweather.app.i18n.S
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(vm: MainViewModel, index: Int) {
    val trip = vm.options.getOrNull(index) ?: return
    val plane = vm.searchedVehicle == Vehicle.PLANE
    val s = vm.s
    val t = trip.route.text(s.lang)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("${t.title} · ${Fmt.duration(trip.route.durationSec)}", fontWeight = FontWeight.Bold)
                        Text(t.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeDetails() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.back) }
                },
                actions = {
                    val ctx = LocalContext.current
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, shareText(vm, index, s))
                        ctx.startActivity(Intent.createChooser(send, s.share))
                    }) { Icon(Icons.Filled.Share, s.share) }
                    LangSwitch(vm, Modifier.padding(end = 8.dp))
                },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                RouteMap(
                    vm.options, highlight = index, showCheckpoints = true,
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    nameOf = { i -> vm.placeName(index, i) },
                    livePos = vm.live?.takeIf { it.option == index }?.pos,
                )
            }
            if (!plane && trip.weatherReady) item { LiveSection(vm, index, s) }
            if (!plane) item { TrafficLink(vm, s) }
            if (!trip.weatherReady) item {
                Text(
                    s.positionsReady,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                )
            }
            item {
                Text(
                    s.every30, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
                )
                // Google-style horizontal hourly strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // while live, only the part of the trip still ahead
                    val ahead = vm.live?.takeIf { it.option == index && it.pos != null }?.let { l ->
                        trip.checkpoints.filter { it.offsetSec > l.progressSec }
                    } ?: trip.checkpoints
                    itemsIndexed(ahead) { _, cp -> StripItem(cp, trip.weatherReady, s) }
                }
                t.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
            }
            if (trip.weatherReady) item { BestDepartureSection(vm, index, s) }
            val starts = pauseStarts(trip.route.pauses)
            val sortedPauses = trip.route.pauses.sortedBy { it.atTravelSec }
            itemsIndexed(trip.checkpoints) { i, cp ->
                val prev = trip.checkpoints.getOrNull(i - 1)
                // breaks and stops that begin between the previous checkpoint and this one
                sortedPauses.forEachIndexed { k, p ->
                    val st = starts[k]
                    if (prev != null && st > prev.offsetSec && st <= cp.offsetSec) {
                        val min = (p.durationSec / 60).roundToInt()
                        Text(
                            if (p.stopIndex == null) s.breakRow(min)
                            else s.stopRow(vm.stopNames.getOrElse(p.stopIndex) { "" }, min),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                if (prev == null || !Fmt.sameDay(prev.epochSec, cp.epochSec)) {
                    Text(
                        Fmt.day(cp.epochSec), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                val passed = vm.live?.let { it.option == index && it.pos != null && cp.offsetSec <= it.progressSec } == true
                if (passed) Box(Modifier.alpha(0.4f)) { CheckpointRow(
                    cp, isFirst = i == 0, isLast = i == trip.checkpoints.lastIndex,
                    placeName = vm.placeName(index, i), placeDone = vm.placeLookupDone(index, i),
                    weatherReady = trip.weatherReady, s = s,
                ) } else CheckpointRow(
                    cp, isFirst = i == 0, isLast = i == trip.checkpoints.lastIndex,
                    placeName = vm.placeName(index, i), placeDone = vm.placeLookupDone(index, i),
                    weatherReady = trip.weatherReady, s = s,
                )
                HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            item {
                Text(
                    (if (plane) s.planeGroundNote else "") + s.detailsFooter,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun StripItem(cp: Checkpoint, weatherReady: Boolean, s: S) {
    val w = cp.weather
    Column(
        Modifier
            .widthIn(min = 64.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Fmt.time(cp.epochSec), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        if (w == null) {
            Text(if (weatherReady) "–" else "⏳", fontSize = 22.sp)
            Text(if (weatherReady) "n/a" else "…", style = MaterialTheme.typography.labelSmall)
        } else {
            Text(Weather.icon(w.code, w.isDay), fontSize = 24.sp)
            Text(Fmt.temp(w.tempC), fontWeight = FontWeight.Bold)
            Text(chance(w, s), style = MaterialTheme.typography.labelSmall, color = rainColor(w))
        }
    }
}

@Composable
private fun CheckpointRow(
    cp: Checkpoint,
    isFirst: Boolean,
    isLast: Boolean,
    placeName: String?,
    placeDone: Boolean,
    weatherReady: Boolean,
    s: S,
) {
    val w = cp.weather
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(58.dp)) {
            Text(Fmt.time(cp.epochSec), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(
                when { isFirst -> s.start; isLast -> s.arrive; else -> Fmt.elapsed(cp.offsetSec) },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                when {
                    placeName != null -> placeName
                    placeDone -> s.remoteArea(String.format(Locale.US, "%.2f, %.2f", cp.pos.lat, cp.pos.lon))
                    else -> s.findingPlace(String.format(Locale.US, "%.2f, %.2f", cp.pos.lat, cp.pos.lon))
                },
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2,
            )
            Text(
                if (w == null) (if (weatherReady) s.noForecastTime else s.gettingWeatherTime)
                else s.condition(w.code) + amount(w, s),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val hz = cp.hazards
            if (hz.isNotEmpty()) Text(
                "⚠️ " + hz.joinToString(" · ") { h ->
                    s.hazard(h) + if (h == Hazard.WIND) " (${w?.gustKmh?.roundToInt()} km/h)" else ""
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold,
            )
        }
        if (w != null) {
            Text(Weather.icon(w.code, w.isDay), fontSize = 26.sp)
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(52.dp)) {
                Text(Fmt.temp(w.tempC) + "C", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                Text(chance(w, s), style = MaterialTheme.typography.labelMedium, color = rainColor(w))
            }
        }
    }
}

/** "💧30%" for rain, "❄️60%" when the expected precipitation is snow (one chance, like Google). */
fun chance(w: WeatherAt, s: S): String = (if (w.isSnow) "❄️" else "💧") + s.pct(w.precipProbability ?: 0)

/** " · 2.1 cm snow" or " · 1.4 mm" when something is expected to fall. */
private fun amount(w: WeatherAt, s: S): String {
    val cm = w.snowCm ?: 0.0
    val mm = w.precipMm ?: 0.0
    val num = { v: Double -> String.format(s.lang.locale, "%.1f", v) }
    return when {
        w.isSnow && cm >= 0.1 -> " · " + s.snowAmount(num(cm))
        mm > 0.05 -> " · ${num(mm)} mm"
        else -> ""
    }
}

@Composable
private fun rainColor(w: WeatherAt): Color {
    val p = w.precipProbability
    return when {
        p == null || p < 20 -> MaterialTheme.colorScheme.onSurfaceVariant
        w.isSnow -> if (p < 50) Color(0xFF0097A7) else Color(0xFF006064)
        p < 50 -> Color(0xFF1E88E5)
        else -> Color(0xFF0D47A1)
    }
}

@Composable
private fun BestDepartureSection(vm: MainViewModel, index: Int, s: S) {
    val scan = vm.scan?.takeIf { it.option == index }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(s.bestTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        when {
            vm.scanning -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(s.bestScanning, style = MaterialTheme.typography.bodyMedium)
            }
            scan == null -> {
                Text(s.bestHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                vm.scanError?.let { Text(it(s), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.findBestDeparture(index) }) { Text("🕒  " + s.bestButton) }
            }
            else -> {
                val best = scan.best
                val cur = scan.current
                if (best == null || (cur != null && best.epochSec == cur.epochSec)) {
                    Text(s.bestAlready, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                } else {
                    ChoiceLine(s.bestLeaveAt, best, s, highlight = true)
                    cur?.let { ChoiceLine(s.yourTime, it, s, highlight = false) }
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { vm.useDeparture(best.epochSec) }) { Text(s.useThisTime + " · " + Fmt.dayTime(best.epochSec)) }
                }
                Spacer(Modifier.height(10.dp))
                RiskBars(scan)
                Text(
                    s.bestNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
    HorizontalDivider()
}

@Composable
private fun ChoiceLine(label: String, c: DepartureChoice, s: S, highlight: Boolean) {
    val parts = listOfNotNull(
        "💧" + s.pct(c.maxRain),
        if (c.maxSnow > 0) "❄️" + s.pct(c.maxSnow) else null,
        if (c.hazards.isEmpty()) s.noHazards else "⚠️ " + c.hazards.joinToString(", ") { s.hazard(it) },
    )
    Text(
        "$label ${Fmt.dayTime(c.epochSec)}  ·  " + parts.joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        color = if (highlight) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
    )
}

/** One bar per candidate hour: height = risk, colour = worst condition, outline = best. */
@Composable
private fun RiskBars(scan: DepartureScan) {
    val maxRisk = (scan.choices.maxOfOrNull { it.risk } ?: 1.0).coerceAtLeast(1.0)
    val best = scan.best?.epochSec
    LazyRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        items(scan.choices.size) { i ->
            val c = scan.choices[i]
            val color = when {
                c.hazards.any { it.severity >= 3 } -> Color(0xFFD32F2F)
                c.hazards.isNotEmpty() -> Color(0xFFF57C00)
                c.maxRain >= 50 || c.maxSnow >= 50 -> Color(0xFF1E88E5)
                else -> Color(0xFF43A047)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(26.dp)) {
                Box(
                    Modifier
                        .width(16.dp)
                        .height((6 + 54 * c.risk / maxRisk).dp)
                        .background(color, RoundedCornerShape(3.dp))
                        .then(if (c.epochSec == best) Modifier.border(2.dp, Color.Black, RoundedCornerShape(3.dp)) else Modifier),
                )
                Text(
                    Fmt.time(c.epochSec).substring(0, 2), style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (c.epochSec == scan.currentEpoch) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun LiveSection(vm: MainViewModel, index: Int, s: S) {
    val context = LocalContext.current
    val live = vm.live?.takeIf { it.option == index }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        // notifications are optional; location is required
        if (hasLocation(context)) vm.startLive(index) else vm.livePermissionDenied()
    }
    // keep the screen on while following the trip
    val view = LocalView.current
    DisposableEffect(live != null) {
        view.keepScreenOn = live != null
        onDispose { view.keepScreenOn = false }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (live == null) {
            Text(s.liveHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            vm.liveError?.let { Text(it(s), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(6.dp))
            Button(onClick = {
                // ask for whatever is still missing: location (needed) and notifications (for alerts)
                val missing = buildList {
                    if (!hasLocation(context)) { add(Manifest.permission.ACCESS_FINE_LOCATION); add(Manifest.permission.ACCESS_COARSE_LOCATION) }
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (missing.isEmpty()) vm.startLive(index) else launcher.launch(missing.toTypedArray())
            }) { Text(s.liveStart) }
            VoiceToggle(vm, s)
        } else {
            if (live.pos == null) {
                Text(s.liveWaiting, style = MaterialTheme.typography.bodyMedium)
            } else {
                val total = vm.options.getOrNull(index)?.route?.durationSec ?: 0.0
                Text(
                    s.liveStatus(Fmt.duration(live.progressSec), Fmt.duration((total - live.progressSec).coerceAtLeast(0.0)), Fmt.dayTime(live.etaEpoch)),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                )
                val min = kotlin.math.abs(live.delaySec) / 60
                Text(
                    when { min < 5 -> s.onTime; live.delaySec > 0 -> s.late(min); else -> s.early(min) },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (live.delaySec > 600) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (live.offRouteM > 1_000) Text(
                    s.offRoute(String.format(s.lang.locale, "%.1f", live.offRouteM / 1000)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { vm.stopLive() }) { Text(s.liveStop) }
            VoiceToggle(vm, s)
        }
    }
    HorizontalDivider()
}

@Composable
private fun VoiceToggle(vm: MainViewModel, s: S) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(s.voiceAlerts, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = vm.voiceAlerts, onCheckedChange = { vm.toggleVoice() })
    }
}

/** Opens the same route in Google Maps for live traffic and road closures (free, no key). */
@Composable
private fun TrafficLink(vm: MainViewModel, s: S) {
    val from = vm.fromPos ?: return
    val to = vm.toPos ?: return
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        OutlinedButton(onClick = {
            try {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MapsLink.directions(from, to, vm.viaPos))))
            } catch (e: Exception) { }
        }) { Text(s.openInMaps) }
        Text(s.openInMapsHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}

/** Plain-text summary for WhatsApp, Telegram, SMS… */
private fun shareText(vm: MainViewModel, index: Int, s: S): String {
    val trip = vm.options.getOrNull(index) ?: return ""
    val t = trip.route.text(s.lang)
    val first = trip.checkpoints.first(); val last = trip.checkpoints.last()
    val icon = if (vm.searchedVehicle == Vehicle.PLANE) "✈️" else "🚗"
    val out = StringBuilder()
    out.appendLine("$icon ${vm.placeName(index, 0)} → ${vm.placeName(index, trip.checkpoints.lastIndex)}")
    out.appendLine("${t.title} · ${Fmt.duration(trip.route.durationSec)}")
    out.appendLine(s.shareLeaving(Fmt.dayTime(first.epochSec), Fmt.dayTime(last.epochSec)))
    val lo = trip.minTemp; val hi = trip.maxTemp
    if (trip.weatherReady && lo != null && hi != null) {
        out.appendLine(listOfNotNull(
            s.rainUpTo(trip.maxRain ?: 0),
            trip.maxSnow?.let { s.snowUpTo(it) },
            "🌡️ ${Fmt.temp(lo)} / ${Fmt.temp(hi)}C",
        ).joinToString(" · "))
        trip.checkpoints.withIndex().filter { it.value.hazards.isNotEmpty() }.take(6).forEach { (i, cp) ->
            val place = vm.placeName(index, i)?.let { " $it" } ?: ""
            out.appendLine("⚠️ ${Fmt.time(cp.epochSec)}$place: " + cp.hazards.joinToString(", ") { s.hazard(it) })
        }
    }
    if (vm.searchedVehicle == Vehicle.CAR) {
        val from = vm.fromPos; val to = vm.toPos
        if (from != null && to != null) out.appendLine("${s.shareRoute} ${MapsLink.directions(from, to, vm.viaPos)}")
    }
    out.append("${s.shareGetApp} https://github.com/alperenosmansimsek/route-weather-app")
    return out.toString()
}

private fun hasLocation(ctx: android.content.Context) =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

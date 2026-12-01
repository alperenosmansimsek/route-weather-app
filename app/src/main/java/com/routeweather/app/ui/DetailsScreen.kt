package com.routeweather.app.ui

import androidx.compose.foundation.background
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
                actions = { LangSwitch(vm, Modifier.padding(end = 8.dp)) },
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
                )
            }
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
                    itemsIndexed(trip.checkpoints) { _, cp -> StripItem(cp, trip.weatherReady, s) }
                }
                t.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
            }
            itemsIndexed(trip.checkpoints) { i, cp ->
                val prev = trip.checkpoints.getOrNull(i - 1)
                if (prev == null || !Fmt.sameDay(prev.epochSec, cp.epochSec)) {
                    Text(
                        Fmt.day(cp.epochSec), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                CheckpointRow(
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

package com.routeweather.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.routeweather.app.BreakPlan
import com.routeweather.app.FieldState
import com.routeweather.app.MainViewModel
import com.routeweather.app.TripOption
import com.routeweather.app.data.Vehicle
import com.routeweather.app.i18n.Lang
import com.routeweather.app.i18n.S
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** ENG | TR switch shown in the top-right corner. */
@Composable
fun LangSwitch(vm: MainViewModel, modifier: Modifier = Modifier) {
    Row(
        modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(2.dp),
    ) {
        Lang.entries.forEach { l ->
            val on = vm.lang == l
            Text(
                l.code,
                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { vm.changeLang(l) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
fun SearchScreen(vm: MainViewModel) {
    val focus = LocalFocusManager.current
    val s = vm.s
    var showAll by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        LangSwitch(vm, Modifier.align(Alignment.End))
        Text(
            "Route Weather", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Text(
            s.subtitle,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(20.dp))

        SectionLabel(s.vehicleType)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val items = listOf(Vehicle.CAR to s.car, Vehicle.PLANE to s.plane)
            items.forEachIndexed { i, (v, label) ->
                SegmentedButton(
                    selected = vm.vehicle == v,
                    onClick = { vm.vehicle = v },
                    shape = SegmentedButtonDefaults.itemShape(i, items.size),
                ) { Text(label) }
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionLabel(s.from)
        PlaceField(vm, vm.from, s.placeHint)
        Spacer(Modifier.height(12.dp))
        SectionLabel(s.to)
        PlaceField(vm, vm.to, s.placeHint)
        Spacer(Modifier.height(12.dp))
        if (vm.vehicle == Vehicle.CAR) {
            StopsAndBreaks(vm, s)
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel(if (vm.vehicle == Vehicle.PLANE) s.takeoffDateTime else s.departureDateTime)
        DateTimeField(vm)
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = { focus.clearFocus(); showAll = false; vm.search() },
            enabled = !vm.loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Filled.Search, null); Spacer(Modifier.width(8.dp))
            Text(s.search, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }

        Spacer(Modifier.height(8.dp))
        Text(
            s.estimateDisclaimer + "\n" + s.dataSources,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        vm.error?.let {
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(it(s), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        if (vm.loading) {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(12.dp))
                Text(vm.stage.label(s), style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (vm.options.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                s.optionsHeader(vm.options.size, Fmt.dayTime(vm.departureEpochSec)),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            )
            val restored = vm.restoredAt
            if (restored != null) Text(
                s.savedTrip(Fmt.dayTime(restored)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium,
            ) else if (vm.savedOffline) Text(
                s.savedOffline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            val visible = if (showAll) vm.options.size else minOf(2, vm.options.size)
            for (i in 0 until visible) {
                OptionCard(i, vm.options[i], s) { vm.openDetails(i) }
                Spacer(Modifier.height(10.dp))
            }
            if (vm.options.size > 2) {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (showAll) s.fewerOptions else s.moreOptions(vm.options.size - 2))
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(s.routeOverview)
            RouteMap(
                vm.options, highlight = null, showCheckpoints = false,
                modifier = Modifier.fillMaxWidth().height(300.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (vm.searchedVehicle == Vehicle.PLANE) s.flightPathNote else s.carTimeNote,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun PlaceField(vm: MainViewModel, field: FieldState, hint: String) {
    val focus = LocalFocusManager.current
    Column {
        OutlinedTextField(
            value = field.text,
            onValueChange = { vm.onQueryChange(field, it) },
            placeholder = { Text(hint) },
            singleLine = true,
            leadingIcon = {
                Icon(if (field.selected != null) Icons.Filled.LocationOn else Icons.Filled.Search, null,
                    tint = if (field.selected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            },
            trailingIcon = {
                when {
                    field.searching -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    field.text.isNotEmpty() -> IconButton(onClick = { vm.onQueryChange(field, "") }) {
                        Icon(Icons.Filled.Clear, vm.s.clear)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        field.error?.let {
            Text(it(vm.s), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        if (field.suggestions.isNotEmpty()) {
            Card(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                elevation = CardDefaults.cardElevation(4.dp),
            ) {
                field.suggestions.forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.onPlacePicked(field, p); focus.clearFocus() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Place, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (p.detail.isNotBlank()) Text(
                                p.detail, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(vm: MainViewModel) {
    val s = vm.s
    var step by remember { mutableStateOf(0) } // 0 none, 1 date, 2 time
    var pickedDate by remember { mutableStateOf(vm.departure.toLocalDate()) }
    val today = LocalDate.now()
    val lastDay = today.plusDays(MainViewModel.MAX_DAYS_AHEAD)

    OutlinedCard(
        onClick = { step = 1 },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DateRange, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(Fmt.dayTime(vm.departure), style = MaterialTheme.typography.titleMedium)
                Text(s.tapToSelect(MainViewModel.MAX_DAYS_AHEAD),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (step == 1) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = vm.departure.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            yearRange = today.year..lastDay.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isBefore(today) && !d.isAfter(lastDay)
                }
                override fun isSelectableYear(year: Int) = year in today.year..lastDay.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { step = 0 },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        pickedDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    step = 2
                }) { Text(s.next) }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text(s.cancel) } },
        ) { InLang(s.lang) { DatePicker(state) } }
    }

    if (step == 2) {
        val state = rememberTimePickerState(vm.departure.hour, vm.departure.minute, is24Hour = true)
        var warn by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { step = 0 },
            title = { Text(s.departureTime) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    InLang(s.lang) { TimePicker(state) }
                    warn?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = LocalDateTime.of(pickedDate, LocalTime.of(state.hour, state.minute))
                    if (chosen.isBefore(LocalDateTime.now().minusMinutes(1))) {
                        warn = s.timePassed
                    } else {
                        vm.departure = chosen; step = 0
                    }
                }) { Text(s.ok) }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text(s.cancel) } },
        )
    }
}

/**
 * Shows [content] in the app language. Material's calendar/clock follow the phone language,
 * and every dialog window resets it, so this wraps the content inside the dialog.
 */
@Composable
private fun InLang(lang: Lang, content: @Composable () -> Unit) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val config = remember(lang, baseConfig) { Configuration(baseConfig).apply { setLocale(lang.locale) } }
    val localized = remember(config) { baseContext.createConfigurationContext(config) }
    CompositionLocalProvider(LocalConfiguration provides config, LocalContext provides localized, content = content)
}

@Composable
private fun OptionCard(index: Int, trip: TripOption, s: S, onDetails: () -> Unit) {
    val r = trip.route
    val t = r.text(s.lang)
    val pauseNote = if (r.pauses.isEmpty()) "" else " · " + s.inclPauses(Fmt.duration(r.pauseSec))
    Card(
        onClick = onDetails,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 6.dp, height = 56.dp)
                    .background(Color(routeColor(index)), RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${t.title}  (${Fmt.duration(r.durationSec)})",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(t.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val arrive = trip.checkpoints.last().epochSec
                Text(
                    s.distanceArrive(Fmt.km(r.distanceM), Fmt.dayTime(arrive)) + pauseNote,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                val rain = trip.maxRain
                val snow = trip.maxSnow
                val lo = trip.minTemp; val hi = trip.maxTemp
                Text(
                    if (!trip.weatherReady) s.gettingWeatherRoute
                    else if (lo == null || hi == null) s.noForecastDates
                    else listOfNotNull(
                        if (snow == null || (rain ?: 0) > 0) s.rainUpTo(rain ?: 0) else null,
                        snow?.let { s.snowUpTo(it) },
                        "🌡️ ${Fmt.temp(lo)} / ${Fmt.temp(hi)}C",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                )
                val hz = if (trip.weatherReady) trip.hazards else emptyList()
                if (hz.isNotEmpty()) Text(
                    "⚠️ " + hz.joinToString(", ") { s.hazard(it) },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold,
                )
            }
            Text(s.details, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Via points (up to 3, each with a stay time) and rest breaks, for car trips. */
@Composable
private fun StopsAndBreaks(vm: MainViewModel, s: S) {
    vm.stops.forEachIndexed { i, stop ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(s.stopLabel(i + 1))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.removeStop(i) }) { Text("✕ " + s.removeStop) }
        }
        PlaceField(vm, stop.field, s.placeHint)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 15, 30, 60).forEach { m ->
                FilterChip(
                    selected = stop.minutes == m,
                    onClick = { stop.minutes = m },
                    label = { Text(if (m == 0) s.passThrough else s.minutes(m)) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    if (vm.stops.size < 3) {
        TextButton(onClick = { vm.addStop() }) { Text(s.addStop) }
    }
    SectionLabel(s.breaks)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val items = listOf(BreakPlan.NONE to s.breakNone, BreakPlan.SHORT to s.breakShort, BreakPlan.LONG to s.breakLong)
        items.forEachIndexed { i, (p, label) ->
            SegmentedButton(
                selected = vm.breakPlan == p,
                onClick = { vm.breakPlan = p },
                shape = SegmentedButtonDefaults.itemShape(i, items.size),
            ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

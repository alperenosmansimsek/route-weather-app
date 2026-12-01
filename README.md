# Route Weather

**Know the weather where you'll be, when you'll be there.**

Route Weather is an Android app for road trips and flights. Pick where you start, where you're going and when you leave. The app works out where you will be every 30 minutes along the way, then shows the forecast for each of those places at that exact time: condition, temperature, and chance of rain or snow.

It is free, has no ads and no accounts, and uses no API keys. Everything runs on free, open data services.

<p align="center">
  <img src="docs/search-en.png" width="260" alt="Search screen in English">
  <img src="docs/results-tr.png" width="260" alt="Route options with rain and snow chances (Turkish)">
  <img src="docs/details-tr.png" width="260" alt="30-minute timeline with place names and weather (Turkish)">
</p>

## Features

- **Car or plane.**
  - Car: real driving routes with up to 3 alternatives.
  - Plane: an estimated flight between the nearest suitable airports, drawn as a great-circle path (the curved line real flights follow on a round Earth).
- **Any place in the world.** Search cities, towns or districts, for example "Gürsu, Bursa" or "Warsaw".
- **Departure date and time.** From now up to 14 days ahead.
- **A checkpoint every 30 minutes.** Each one shows:
  - the estimated position and the nearest town,
  - the forecast condition and temperature,
  - the chance of precipitation.
- **Rain and snow.** When snow is the expected precipitation, the app shows ❄️ with the snow chance and the expected snowfall in cm instead of 💧 rain.
- **Map.** The routes and checkpoints are drawn on OpenStreetMap.
- **English and Turkish.** Switch with the ENG / TR toggle in the top-right corner. The choice is remembered.

## How it works

1. **Routes.** Driving routes come from OSRM. Flights are computed offline from a bundled airport list. Larger hubs are preferred, and flight time is estimated at 800 km/h cruise plus 15 minutes at each end.
2. **Positions.** The travel time of each road segment is used to work out where you will be every 30 minutes. The arrival point is always included.
3. **Weather.** For each position and time, the forecast for that hour is blended between the surrounding hours (14:30 sits between the 14:00 and 15:00 forecasts).
   - **Temperature and condition:** the average of five global models (ECMWF, DWD ICON, NOAA GFS, Environment Canada GEM, UK Met Office).
   - **Chance of precipitation:** the share of 82 ensemble forecasts (ECMWF 51 + NOAA GEFS 31) that bring at least 0.254 mm in that hour. That threshold is the "measurable precipitation" definition behind the percentages weather.com and Google show.
   - **Rain or snow:** a forecast counts as snow when at least half of its precipitation falls as snow. If most of the wet forecasts are snowy, the point is shown as snow.

The screen updates step by step (routes → positions → weather), so you can already see the route while the forecast loads.

## Free services used

No API keys, accounts or paid cloud services are needed.

| What | Service |
|---|---|
| Place search | [Photon](https://photon.komoot.io) (OpenStreetMap), fallback: Open-Meteo geocoding |
| Nearest town per checkpoint | Photon reverse geocoding |
| Driving routes | [OSRM](https://project-osrm.org) on routing.openstreetmap.de, fallback: router.project-osrm.org |
| Forecasts and ensembles | [Open-Meteo](https://open-meteo.com) |
| Map tiles | OpenStreetMap via [osmdroid](https://github.com/osmdroid/osmdroid) |
| Airports | [OurAirports](https://ourairports.com) (bundled, offline) |

## Accuracy

All values are estimates.
- Travel times assume no breaks or live traffic.
- Flight paths are not real schedules.
- For flights, weather is shown for the ground below the plane, not at cruising altitude.
- Forecasts can be wrong, especially several days ahead.

Use the app as a planning aid, not as a guarantee.

## Install

Download the APK from the [latest release](../../releases/latest) and open it on your Android phone. You may need to allow installs from your browser or file manager. Requires Android 8.0 or newer.

## Build from source

Requirements: Android Studio (or JDK 17+) and the Android SDK 35.

```bash
./gradlew test assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. To sign release builds, put a `keystore.properties` file (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) next to your keystore in the project root. Both files are git-ignored. Without them the release APK is built unsigned.

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Coroutines · osmdroid · JUnit

```
app/src/main/java/com/routeweather/app/
├── core/      geometry (distances, great circle, polyline, simplification) and the 30-min timeline
├── data/      routes, flights, places and weather clients
├── i18n/      English and Turkish texts
├── ui/        search and details screens, map, formatting
└── MainViewModel.kt   search flow: routes → positions → weather
```

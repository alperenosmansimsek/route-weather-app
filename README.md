# Route Weather

**Know the weather where you'll be, when you'll be there.**

## The problem: a forecast that only covers both ends of the trip

It is a December evening and you are about to drive from Van to Erzurum, about six hours across eastern Turkey. You check the weather: Van is −3 °C and cloudy, Erzurum is cold but dry. It looks fine, so you leave.

Two hours later you are in a valley near Tatvan and it starts to drizzle on a dark road. After midnight, on the high pass towards Erzurum, the drizzle turns to snow and the temperature drops to −7 °C. You have no chains, and the road is icy. Nothing in the forecast you checked warned you, because you only looked at **the start and the end** of the trip, and the trouble was **in the middle**.

This happens to drivers, bus passengers, truck drivers and flyers every day. Weather apps answer *"What is the weather **here**?"* or *"What will it be at **my destination**?"* A traveller needs a different answer: *"What will the weather be **at the place I'm passing through, at the moment I'm there**?"*

## Why it matters

- **Safety.** Snow on a mountain pass, heavy rain on a motorway, fog or black ice at night all cause accidents, and they often happen between two cities, not in them. Knowing in advance is the difference between driving into a storm and avoiding it.
- **It takes too long to work out by hand.** To get this today you have to:
  1. Look up the route.
  2. Guess which town you'll reach at what time.
  3. Search the forecast for each town one by one.
  4. Scroll to the right hour every time.

  For a long trip that means dozens of searches, so most people simply don't do it.
- **The information already exists, just scattered.** Routes, travel times, place names and hourly forecasts are all freely available. Nothing connects them **in time and place**.

## What it is for and why you would use it

Route Weather does that work for you in one search. You enter where you start, where you're going and when you leave. It then:
- works out where you will be **every 30 minutes**,
- shows the forecast for **that place at that time**: condition, temperature, and chance of rain or snow.

With that you can:
- **Decide when to leave.** Go earlier, later, or wait a day to avoid snow or a storm.
- **Choose the safer route.** Compare up to three driving alternatives side by side.
- **Prepare.** Pack chains, warm clothes or an umbrella for the part of the trip that needs them.
- **Plan flights.** See the weather at take-off, along the flight path and at landing, at the right local times.

## The goal

To make the weather along a journey **as easy to check as the weather at home**, for everyone, everywhere, for free. A safety tool should not depend on a subscription. Route Weather therefore:
- has no ads, no accounts and no tracking,
- needs no API keys or paid cloud services, so it can keep working long term,
- runs on free, open data,
- says clearly that its values are forecast-based estimates.

---

## The app

Route Weather is a free Android app for road trips and flights, in English and Turkish.

<p align="center">
  <img src="docs/search-en.png" width="200" alt="Search screen">
  <img src="docs/results-en.png" width="200" alt="Route options from Munich to Vienna with weather summary and map">
  <img src="docs/details-en.png" width="200" alt="30-minute timeline with map, place names and weather">
  <img src="docs/snow-en.png" width="200" alt="Van to Erzurum timeline where rain turns into snow">
</p>

## How it works

1. **Routes.** Real driving routes with up to three alternatives come from OSRM (OpenStreetMap). Flights are estimated between the nearest suitable airports along a *great-circle* path, the curved line real aircraft fly on a round Earth.
2. **Timeline.** The travel time of every road segment is used to place you on the map every 30 minutes, so slow mountain roads and fast motorways are both reflected correctly.
3. **Forecasts.** For each position and time:
   - **Temperature** comes from **Google WeatherNext 3**, the AI model behind Google's own weather, via Open-Meteo. If it is unavailable, the app falls back to the average of five global models (ECMWF, DWD ICON, NOAA GFS, Environment Canada GEM, UK Met Office). The **condition** (cloudy, rain, snow…) is the middle value of those five models.
   - **Chance of precipitation** is the average of two estimates:
     - the share of 82 ensemble forecasts (ECMWF 51 + NOAA GEFS 31) that bring at least 0.5 mm in that hour,
     - the WeatherNext 3 probability of at least 0.7 mm, read from its percentiles.
   - **Rain or snow:** an ensemble forecast counts as snow when at least half of its precipitation falls as snow. When most wet forecasts are snowy, the app shows ❄️ with the snow chance and the expected snowfall in cm.

### Checked against Google

These settings were chosen by measuring them against the hourly forecasts Google Search showed for 25 cities in Turkey and Europe (600 hours, December 2026):

| | Before | Now |
|---|---|---|
| Temperature, average difference | 0.69 °C | **0.40 °C** |
| Temperature, same whole degree | 45 % | **61 %** |
| Chance of precipitation, average difference | 10.8 points | **7.3 points** |
| Dry hours shown within ±10 points of Google | 85 % | **94 %** |

The largest remaining differences are in hours where Google expects rain (≥ 30 %): there the app is on average about 8 points lower. Google combines its model with live observations and its own post-processing, which free data cannot fully reproduce.
4. **Experience.**
   - The screen fills in step by step (routes → positions → weather), so the route is visible within a second.
   - A map shows the route and every checkpoint.

## Features

- **Car or plane:** driving routes with alternatives, or estimated flights between the nearest airports.
- **Any place in the world:** search cities, towns or districts, for example "Munich", "Vienna" or "Lyon".
- **Departure date and time:** from now up to 14 days ahead.
- **A checkpoint every 30 minutes:** estimated position, nearest town, condition, temperature and chance of rain or snow.
- **Google-style hourly strip** and a detailed timeline grouped by day.
- **Map:** routes and checkpoints on OpenStreetMap.
- **English and Turkish:** ENG / TR switch in the top-right corner. The choice is remembered.

## Free services used

No API keys, accounts or paid cloud services are needed.

| What | Service |
|---|---|
| Place search | [Photon](https://photon.komoot.io) (OpenStreetMap), fallback: Open-Meteo geocoding |
| Nearest town per checkpoint | Photon reverse geocoding |
| Driving routes | [OSRM](https://project-osrm.org) on routing.openstreetmap.de, fallback: router.project-osrm.org |
| Forecasts, ensembles and Google WeatherNext 3 | [Open-Meteo](https://open-meteo.com) |
| Map tiles | OpenStreetMap via [osmdroid](https://github.com/osmdroid/osmdroid) |
| Airports | [OurAirports](https://ourairports.com) (bundled, offline) |

## Accuracy

All values are estimates.
- Travel times assume no breaks or live traffic.
- Flight paths are not real schedules.
- For flights, weather is shown for the ground below the plane, not at cruising altitude.
- Forecasts become less certain the further ahead they are.

Use the app as a planning aid, not as a guarantee.

## Install

Download the APK from the [latest release](../../releases/latest) and open it on your Android phone. You may need to allow installs from your browser or file manager. Requires Android 8.0 or newer.

## Build from source

Requirements: Android Studio (or JDK 17+) and the Android SDK 35.

```bash
./gradlew test assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. To sign release builds, put a `keystore.properties` file (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) and your keystore in the project root. Both are git-ignored. Without them the release APK is built unsigned.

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

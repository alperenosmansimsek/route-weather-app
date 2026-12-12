# Route Weather

[![Android CI](https://github.com/alperenosmansimsek/route-weather-app/actions/workflows/android.yml/badge.svg)](https://github.com/alperenosmansimsek/route-weather-app/actions/workflows/android.yml)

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

1. **Routes.** Real driving routes with up to three alternatives come from OSRM (OpenStreetMap). You can add up to three stops on the way and plan rest breaks. Flights are estimated between the nearest suitable airports along a *great-circle* path, the curved line real aircraft fly on a round Earth.
2. **Timeline.** The travel time of every road segment is used to place you on the map every 30 minutes, so slow mountain roads and fast motorways are both reflected correctly. Stops and breaks are inserted into the timeline, so everything after them moves later.
3. **Forecasts.** For each position and time:
   - **Temperature** comes from **Google WeatherNext 3**, the AI model behind Google's own weather, via Open-Meteo. If it is unavailable, the app falls back to the average of five global models (ECMWF, DWD ICON, NOAA GFS, Environment Canada GEM, UK Met Office). The **condition** (cloudy, rain, snow…) is the middle value of those five models.
   - **Chance of precipitation** is the average of two estimates:
     - the share of 82 ensemble forecasts (ECMWF 51 + NOAA GEFS 31) that bring at least 0.5 mm in that hour,
     - the WeatherNext 3 probability of at least 0.7 mm, read from its percentiles.
   - **Rain or snow:** an ensemble forecast counts as snow when at least half of its precipitation falls as snow. When most wet forecasts are snowy, the app shows ❄️ with the snow chance and the expected snowfall in cm.
4. **Road hazards.** Each checkpoint is checked for blizzard (heavy or wind-driven snow, so the road may close), ice risk (rain around or below 1 °C), snow on the road, heavy rain, thunderstorms, strong gusts (≥ 60 km/h) and fog (only when the models agree). Hazardous sections are drawn in red on the map.
5. **Best time to leave.** The app tries every hour from 6 hours before to 24 hours after your departure. It downloads the forecasts once and scores each option by its hazards and chance of precipitation, then suggests the safest time.
6. **Live trip.** During a car trip the app follows your GPS position along the route. It shows how much is left and your new arrival time, and moves the remaining checkpoints to their new times. If you are 10+ minutes early or late, it refreshes their weather. It keeps running with the screen off or another app (such as navigation) in front, and warns you about the next hazard within the coming hour with a notification and a spoken alert, for example *"In about 45 min near Bolu: −2 °C, ice risk."*
7. **Offline copy.** The last trip (route, town names and all forecasts) is saved on the phone, so it still opens on a mountain pass without signal.
8. **Sharing and live traffic.** One tap shares a summary with the route link to WhatsApp, Telegram or any other app. Another tap opens the same route in Google Maps for live traffic and road closures.
9. **Experience.** The screen fills in step by step (routes → positions → weather), so the route is visible within a second.

### Checked against Google

These settings were chosen by measuring them against the hourly forecasts Google Search showed for 25 cities in Turkey and Europe (600 hours, December 2026):

| | Before | Now |
|---|---|---|
| Temperature, average difference | 0.69 °C | **0.40 °C** |
| Temperature, same whole degree | 45 % | **61 %** |
| Chance of precipitation, average difference | 10.8 points | **7.3 points** |
| Dry hours shown within ±10 points of Google | 85 % | **94 %** |

The largest remaining differences are in hours where Google expects rain (≥ 30 %): there the app is on average about 8 points lower. Google combines its model with live observations and its own post-processing, which free data cannot fully reproduce.

## Features

- **Car or plane:** driving routes with alternatives, or estimated flights between the nearest airports.
- **Any place in the world:** search cities, towns or districts, for example "Munich", "Vienna" or "Lyon".
- **Departure date and time:** from now up to 14 days ahead.
- **Stops and breaks:** up to 3 via points with a stay time, plus rest breaks (15 min every 2 h or 30 min every 3 h).
- **A checkpoint every 30 minutes:** estimated position, nearest town, condition, temperature and chance of rain or snow.
- **Hazard warnings:** ice, snow, heavy rain, storms, strong wind and fog, on the cards, in the timeline and in red on the map.
- **Best time to leave:** compares 30 departure times and suggests the safest one.
- **Live trip:** GPS-based arrival time, delay and re-timed weather while you drive, also in the background.
- **Hazard alerts while driving:** a notification and a spoken warning about the next hazard within the hour (voice can be turned off).
- **Works offline:** the last trip is saved on the phone and opens without internet.
- **Share:** send the trip summary and route link to family or a travel companion.
- **Live traffic:** opens the same route in Google Maps.
- **Google-style hourly strip** and a detailed timeline grouped by day.
- **English and Turkish:** ENG / TR switch in the top-right corner. The choice is remembered.

## Architecture

The app has **no backend**. Each phone talks directly to free public services, so no server costs grow with the number of users and there is nothing to keep running.

```mermaid
flowchart LR
    UI["Compose UI<br/>Search · Details · Map"] <--> VM["MainViewModel<br/>search flow, live trip,<br/>best departure"]
    VM --> R["Routes<br/>OSRM / flights"]
    VM --> T["Timeline<br/>30-min checkpoints,<br/>stops and breaks"]
    VM --> W["Weather<br/>5 models + ensembles<br/>+ WeatherNext 3"]
    VM --> P["Places<br/>Photon"]
    VM --> G["GPS<br/>LocationManager"]
    W --> H["Hazards<br/>ice, snow, wind, fog…"]
    R -.-> OSRM[(OSRM)]
    W -.-> OM[(Open-Meteo)]
    P -.-> PH[(Photon)]
```

The search runs in three visible steps: **routes → positions → weather**. Positions are computed first, then the weather is requested for each position at its own time.

### Design decisions

- **Batching.** Up to 40 places go into one forecast request (20 for ensembles), so a 16-hour trip with 33 checkpoints needs about 4 weather requests, not 33.
- **Download once, evaluate many times.** Hourly data per place is kept in memory and evaluated at any time. Comparing 30 departure times therefore costs about as much as one normal search.
- **Graceful fallback.** Each extra data source is optional. If the ensembles or WeatherNext 3 fail, the five-model average is still shown, and every service has a mirror or fallback where one exists.
- **Offline copy.** The last trip is stored as JSON in the app's private storage and written in one step (temporary file, then rename), so a crash cannot leave a broken file. It is shown again on start if it ended less than 12 hours ago.
- **Background without battery drain.** Live tracking uses a foreground service of type *location* with GPS updates every 10 s / 30 m, only while a live trip is running.
- **Honest about traffic.** There is no free, key-less source of live traffic or road closures, so the app does not pretend to have one. It derives a blizzard (possible closure) warning from the weather and hands live traffic to Google Maps with a link.
- **Caching.** Town names for checkpoints are cached and loaded 3 at a time in the background, so the timeline appears before the names arrive.
- **Smooth map.** Route lines are simplified (Douglas–Peucker, 25 m) only for drawing, and map overlays are rebuilt only when the routes or hazards change.
- **Measured, not guessed.** Thresholds for the chance of precipitation were chosen by comparison with Google's numbers (see above), and the hazard rules are covered by unit tests.
- **Fair use.** Open-Meteo's free tier is for non-commercial use, which fits a free app without ads. Commercial use would need their paid plan.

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
| Live position | The phone's own GPS (no Google Play services) |
| Spoken alerts | The phone's own text-to-speech |
| Live traffic | Google Maps app or website, opened with a [directions link](https://developers.google.com/maps/documentation/urls/get-started) (no API) |

## Accuracy

All values are estimates.
- Travel times do not include live traffic or road closures (use the Google Maps button for those). Breaks are only included if you choose them; the live trip mode corrects the times while you drive.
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

**Continuous integration:** every push and pull request runs the unit tests and builds a debug APK on GitHub Actions (see the badge at the top). The APK can be downloaded from the run's artifacts.

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Coroutines · osmdroid · JUnit · GitHub Actions

```
app/src/main/java/com/routeweather/app/
├── core/      geometry (distances, great circle, polyline, simplification), the 30-min
│              timeline, locating a GPS position on the route, stops and breaks
├── data/      routes, flights, places, weather clients and hazard rules
├── i18n/      English and Turkish texts
├── ui/        search and details screens, map, formatting, sharing
├── MainViewModel.kt   search flow, best departure time, live trip, alerts
├── Notifier.kt        notifications and the live-trip foreground service
└── TripStore.kt       offline copy of the last trip
```

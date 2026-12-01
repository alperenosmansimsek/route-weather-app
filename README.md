# Route Weather

**Know the weather where you'll be, when you'll be there.**

Route Weather is a free Android app for road trips and flights. You choose where you start, where you're going and when you leave. The app works out where you will be every 30 minutes along the way. For each of those places, at that exact time, it shows the forecast: the condition, the temperature, and the chance of rain or snow.

<p align="center">
  <img src="docs/search-en.png" width="200" alt="Search screen">
  <img src="docs/results-en.png" width="200" alt="Route options from Munich to Vienna with weather summary and map">
  <img src="docs/details-en.png" width="200" alt="30-minute timeline with map, place names and weather">
  <img src="docs/snow-en.png" width="200" alt="Timeline where rain turns into snow along the route">
</p>

---

## Why this project exists

### Situation: weather apps answer the wrong question for travellers

Every weather app answers *"What will the weather be **here**?"* or *"What will it be in **my destination**?"* A traveller needs to know something else: *"What will the weather be **at the place I'll be passing through, at the moment I'm there**?"*

Long journeys cross many weather zones. Take a 16-hour drive across Turkey, or a 5-hour drive from Van to Erzurum in December. It can be dry and 2 °C at the start, drizzling in a valley two hours later, and snowing on a mountain pass at midnight. Checking the forecast for the start and the destination misses everything in between, and that middle part is usually where the danger is: icy passes, heavy rain on a motorway, fog at night.

Today a driver has to piece this together by hand:
1. Look up the route.
2. Guess which town they'll reach at what time.
3. Search the forecast for each town one by one.
4. Scroll to the right hour every time.

That takes long enough that most people skip it. Then they get surprised by snow or a storm on the road.

### Problem: the information exists but is scattered

Each piece is already available for free:
- Routes and travel times come from open map data.
- Hourly forecasts come from national weather services.
- Place names come from OpenStreetMap.

What is missing is a tool that **connects time and place**. It has to take a route, turn it into a timeline of positions, and ask the forecast for *that* position at *that* time.

### Task: what the app had to do

- Turn any trip into a **timeline of estimated positions every 30 minutes**.
- Show the **forecast for each position at its arrival time**, in a format people already know from Google's hourly weather.
- Work for **cars and planes**, anywhere in the world, up to 14 days ahead.
- Show **rain and snow** clearly, since they are the conditions that change travel plans.
- Be **free forever**, with no ads, no accounts, no API keys and no paid cloud services. A safety tool should not depend on a subscription.
- Be honest that everything is an estimate.

### Action: how it was built

1. **Routes.** Real driving routes with up to three alternatives come from OSRM (OpenStreetMap). Flights are estimated between the nearest suitable airports along a *great-circle* path, the curved line real aircraft fly on a round Earth.
2. **Timeline.** The travel time of every road segment is used to place the traveller on the map every 30 minutes, so time spent on slow mountain roads and fast motorways is reflected correctly.
3. **Forecasts.** For each position and time:
   - **Temperature and condition** are the average of five global models (ECMWF, DWD ICON, NOAA GFS, Environment Canada GEM, UK Met Office). The average is more reliable than any single model.
   - **Chance of precipitation** is the share of 82 ensemble forecasts (ECMWF 51 + NOAA GEFS 31) that bring at least 0.254 mm in that hour. That threshold is the "measurable precipitation" definition behind the percentages weather.com and Google show.
   - **Rain or snow:** an ensemble forecast counts as snow when at least half of its precipitation falls as snow. When most wet forecasts are snowy, the app shows ❄️ with the snow chance and the expected snowfall in cm.
4. **Experience.**
   - The screen fills in step by step (routes → positions → weather), so the route is visible within a second.
   - A map shows the route and every 30-minute checkpoint.
   - The interface is available in English and Turkish.

### Result: what it gives people

- **One search instead of dozens.** A whole trip's weather timeline appears in a few seconds.
- **Safer decisions.** Drivers can see in advance if they'll hit snow on a pass or heavy rain at night. They can then leave earlier, take the alternative route, pack chains, or wait a day.
- **Better planning for flights.** Travellers can see the weather at take-off, along the flight path and at landing at the right local times.
- **Accessible to everyone.** It is free, needs no sign-up, and has no tracking. It works worldwide, so anyone with an Android phone can use it.

> **Example:** Van → Erzurum on 4 December, leaving at 20:30. The app shows light snow chances at the start, rain and drizzle chances around Tatvan and Muş, and snow again near Erzurum after midnight, with temperatures falling to −7 °C. A start-and-destination forecast would never show this.

---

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
| Forecasts and ensembles | [Open-Meteo](https://open-meteo.com) |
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

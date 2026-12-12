package com.routeweather.app.i18n

import com.routeweather.app.data.Hazard
import java.util.Locale

enum class Lang(val code: String, val locale: Locale) {
    EN("ENG", Locale.ENGLISH),
    TR("TR", Locale.forLanguageTag("tr-TR")),
}

/** Every user-visible text of the app, in English and Turkish. */
sealed class S {
    abstract val lang: Lang

    // search screen
    abstract val subtitle: String
    abstract val vehicleType: String
    abstract val car: String
    abstract val plane: String
    abstract val from: String
    abstract val to: String
    abstract val placeHint: String
    abstract val clear: String
    abstract val takeoffDateTime: String
    abstract val departureDateTime: String
    abstract fun tapToSelect(days: Long): String
    abstract val search: String
    abstract val stageRoutes: String
    abstract val stagePositions: String
    abstract val stageWeather: String
    abstract fun optionsHeader(n: Int, leaving: String): String
    abstract val fewerOptions: String
    abstract fun moreOptions(n: Int): String
    abstract val routeOverview: String
    abstract val flightPathNote: String
    abstract val carTimeNote: String
    abstract val estimateDisclaimer: String
    abstract val dataSources: String

    // date/time pickers
    abstract val next: String
    abstract val cancel: String
    abstract val ok: String
    abstract val departureTime: String
    abstract val timePassed: String

    // option card
    abstract fun distanceArrive(km: String, arrive: String): String
    abstract val gettingWeatherRoute: String
    abstract val noForecastDates: String
    abstract fun rainUpTo(p: Int): String
    abstract fun snowUpTo(p: Int): String
    abstract val details: String

    // details screen
    abstract val back: String
    abstract val positionsReady: String
    abstract val every30: String
    abstract val start: String
    abstract val arrive: String
    abstract fun remoteArea(coords: String): String
    abstract fun findingPlace(coords: String): String
    abstract val noForecastTime: String
    abstract val gettingWeatherTime: String
    abstract fun snowAmount(cm: String): String
    abstract val planeGroundNote: String
    abstract val detailsFooter: String

    // map
    abstract val loadingWeather: String
    abstract val noForecastYet: String

    // errors
    abstract val pickBoth: String
    abstract val pastDeparture: String
    abstract fun networkRoutes(detail: String): String
    abstract val weatherFailed: String
    abstract fun generic(detail: String): String
    abstract val noPlaces: String
    abstract val placeUnreachable: String
    abstract val placeFailed: String

    // durations
    abstract val h: String
    abstract val min: String

    // hazards and best departure time
    abstract fun hazard(h: Hazard): String
    abstract val noHazards: String
    abstract val bestTitle: String
    abstract val bestButton: String
    abstract val bestHint: String
    abstract val bestScanning: String
    abstract val bestAlready: String
    abstract val bestLeaveAt: String
    abstract val yourTime: String
    abstract val useThisTime: String
    abstract val bestNote: String
    abstract val bestFailed: String
    abstract val bestNoData: String

    // live trip
    abstract val liveStart: String
    abstract val liveStop: String
    abstract val liveHint: String
    abstract val liveWaiting: String
    abstract fun liveStatus(driven: String, left: String, eta: String): String
    abstract fun late(min: Long): String
    abstract fun early(min: Long): String
    abstract val onTime: String
    abstract fun offRoute(km: String): String
    abstract val liveDenied: String
    abstract val liveNoGps: String

    // breaks and stops
    abstract val breaks: String
    abstract val breakNone: String
    abstract val breakShort: String
    abstract val breakLong: String
    abstract val addStop: String
    abstract fun stopLabel(n: Int): String
    abstract val passThrough: String
    abstract fun minutes(n: Int): String
    abstract fun breakRow(min: Int): String
    abstract fun stopRow(name: String, min: Int): String
    abstract fun inclPauses(t: String): String
    abstract val pickStops: String
    abstract val removeStop: String

    // traffic link, alerts, offline, sharing
    abstract val openInMaps: String
    abstract val openInMapsHint: String
    abstract val voiceAlerts: String
    abstract val notifLiveTitle: String
    abstract val notifAlertChannel: String
    abstract val notifLiveChannel: String
    abstract fun alert(min: Long, place: String, temp: String, hazards: String): String
    abstract fun savedTrip(time: String): String
    abstract val savedOffline: String
    abstract val share: String
    abstract fun shareLeaving(dep: String, arr: String): String
    abstract val shareRoute: String
    abstract val shareGetApp: String

    // weather condition names, by WMO code group
    abstract fun condition(code: Int): String

    /** "30%" in English, "%30" in Turkish. */
    fun pct(p: Int) = if (lang == Lang.TR) "%$p" else "$p%"

    companion object {
        fun of(lang: Lang): S = if (lang == Lang.TR) Tr else En
    }
}

object En : S() {
    override val lang = Lang.EN
    override val subtitle = "Weather every 30 minutes along your trip"
    override val vehicleType = "Vehicle type"
    override val car = "🚗  Car"
    override val plane = "✈️  Plane"
    override val from = "From"
    override val to = "To"
    override val placeHint = "Search a place"
    override val clear = "Clear"
    override val takeoffDateTime = "Take-off date & time"
    override val departureDateTime = "Departure date & time"
    override fun tapToSelect(days: Long) = "Tap to select (today up to $days days ahead)"
    override val search = "SEARCH"
    override val stageRoutes = "1/3  Finding routes…"
    override val stagePositions = "2/3  Estimating where you'll be every 30 min…"
    override val stageWeather = "3/3  Getting the weather for each position at that time…"
    override fun optionsHeader(n: Int, leaving: String) = "$n option${if (n > 1) "s" else ""} · leaving $leaving"
    override val fewerOptions = "Fewer options"
    override fun moreOptions(n: Int) = "More options ($n)"
    override val routeOverview = "Route overview"
    override val flightPathNote = "Flight paths are great-circle estimates between the nearest airports, not real schedules."
    override val carTimeNote = "Travel times are estimates without breaks or live traffic."
    override val estimateDisclaimer = "⚠️ Weather, rain/snow chances, positions and times are forecast-based estimates and may not be exactly right."
    override val dataSources = "Data: © OpenStreetMap contributors · Weather: Open-Meteo.com · Airports: OurAirports"
    override val next = "Next"
    override val cancel = "Cancel"
    override val ok = "OK"
    override val departureTime = "Departure time"
    override val timePassed = "That time has already passed. Pick a later time."
    override fun distanceArrive(km: String, arrive: String) = "$km · arrive $arrive"
    override val gettingWeatherRoute = "⏳ Getting weather along this route…"
    override val noForecastDates = "No forecast available yet for these dates"
    override fun rainUpTo(p: Int) = "💧 Rain up to $p%"
    override fun snowUpTo(p: Int) = "❄️ Snow up to $p%"
    override val details = "Details →"
    override val back = "Back"
    override val positionsReady = "⏳ Positions are ready. Getting the weather for each one at that time…"
    override val every30 = "Every 30 minutes"
    override val start = "Start"
    override val arrive = "Arrive"
    override fun remoteArea(coords: String) = "Remote area / over water ($coords)"
    override fun findingPlace(coords: String) = "Finding place… ($coords)"
    override val noForecastTime = "No forecast available yet for this time"
    override val gettingWeatherTime = "Getting weather for this time…"
    override fun snowAmount(cm: String) = "$cm cm snow"
    override val planeGroundNote = "Weather is shown for the ground below the estimated aircraft position, not at cruising altitude. "
    override val detailsFooter = "Positions are estimates from the planned travel time; weather is an hourly forecast " +
        "interpolated to each 30-minute point. Times are in your phone's time zone. " +
        "All values are estimates and may not be exactly right."
    override val loadingWeather = "Loading weather…"
    override val noForecastYet = "No forecast yet"
    override val pickBoth = "Pick both From and To from the suggestion list."
    override val pastDeparture = "Departure time is in the past. Pick a time from now on."
    override fun networkRoutes(detail: String) = "Network problem: couldn't reach the free route servers. Please try again.\n($detail)"
    override val weatherFailed = "Routes found, but the weather servers didn't answer. Tap SEARCH to try again."
    override fun generic(detail: String) = "Something went wrong: $detail"
    override val noPlaces = "No places found"
    override val placeUnreachable = "Can't reach the place search. Check your internet."
    override val placeFailed = "Place search failed"
    override val h = "h"
    override val min = "min"
    override fun hazard(h: Hazard) = when (h) {
        Hazard.ICE -> "Ice risk"; Hazard.STORM -> "Thunderstorm"; Hazard.SNOW -> "Snow on the road"
        Hazard.BLIZZARD -> "Blizzard: road may close"
        Hazard.HEAVY_RAIN -> "Heavy rain"; Hazard.WIND -> "Strong gusts"; Hazard.FOG -> "Fog"
    }
    override val noHazards = "no hazards"
    override val bestTitle = "Best time to leave"
    override val bestButton = "Compare departure times"
    override val bestHint = "Tries every hour from 6 h before to 24 h after your departure on this route."
    override val bestScanning = "Comparing departure times…"
    override val bestAlready = "✅ Your departure time is already the best one in this window."
    override val bestLeaveAt = "Best:"
    override val yourTime = "Your time:"
    override val useThisTime = "Use this time"
    override val bestNote = "Assumes the same travel time at every hour (no traffic). Bars: lower is better."
    override val bestFailed = "Couldn't compare departure times. Check your internet and try again."
    override val bestNoData = "No forecasts available for these hours yet."
    override val liveStart = "▶  Start live trip"
    override val liveStop = "■  Stop live trip"
    override val liveHint = "Uses your GPS to re-time the rest of the trip and refresh the weather when you are early or late. Keep the app open."
    override val liveWaiting = "🛰️ Waiting for your GPS position…"
    override fun liveStatus(driven: String, left: String, eta: String) = "🟢 Live · $driven driven · $left left · arrive $eta"
    override fun late(min: Long) = "$min min later than planned"
    override fun early(min: Long) = "$min min earlier than planned"
    override val onTime = "on time"
    override fun offRoute(km: String) = "⚠️ You are $km km away from this route, so the times below may be wrong. Search again from here."
    override val liveDenied = "Location permission is needed for the live trip."
    override val liveNoGps = "Location is turned off on this phone."
    override val breaks = "Breaks"
    override val breakNone = "None"
    override val breakShort = "15 min / 2 h"
    override val breakLong = "30 min / 3 h"
    override val addStop = "+  Add a stop"
    override fun stopLabel(n: Int) = "Stop $n"
    override val passThrough = "Pass"
    override fun minutes(n: Int) = if (n >= 60) "${n / 60} h" else "$n min"
    override fun breakRow(min: Int) = "☕ Break · $min min"
    override fun stopRow(name: String, min: Int) = "📍 $name · ${minutes(min)} stop"
    override fun inclPauses(t: String) = "incl. $t of breaks/stops"
    override val pickStops = "Pick each stop from the suggestion list (or remove it)."
    override val removeStop = "Remove stop"
    override val openInMaps = "🚦  Live traffic in Google Maps"
    override val openInMapsHint = "Live traffic and road closures are not available for free; this opens the same route in Google Maps."
    override val voiceAlerts = "🔊 Voice alerts"
    override val notifLiveTitle = "Route Weather · live trip"
    override val notifAlertChannel = "Road weather alerts"
    override val notifLiveChannel = "Live trip"
    override fun alert(min: Long, place: String, temp: String, hazards: String) =
        "In about $min min" + (if (place.isNotBlank()) " near $place" else "") + ": $temp, $hazards."
    override fun savedTrip(time: String) = "📦 Saved trip (searched $time). Search again for fresh forecasts."
    override val savedOffline = "📦 Saved on this phone, also works without internet."
    override val share = "Share"
    override fun shareLeaving(dep: String, arr: String) = "Leaving $dep · arriving $arr"
    override val shareRoute = "🗺️ Route:"
    override val shareGetApp = "Made with Route Weather:"
    override fun condition(code: Int) = when (code) {
        0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"; 56, 57 -> "Freezing drizzle"
        61 -> "Light rain"; 63 -> "Rain"; 65 -> "Heavy rain"; 66, 67 -> "Freezing rain"
        71 -> "Light snow"; 73 -> "Snow"; 75 -> "Heavy snow"; 77 -> "Snow grains"
        80 -> "Light showers"; 81 -> "Showers"; 82 -> "Violent showers"
        85 -> "Light snow showers"; 86 -> "Snow showers"
        95 -> "Thunderstorm"; 96, 99 -> "Thunderstorm, hail"
        else -> "Unknown"
    }
}

object Tr : S() {
    override val lang = Lang.TR
    override val subtitle = "Yolculuğun boyunca her 30 dakikada hava durumu"
    override val vehicleType = "Araç tipi"
    override val car = "🚗  Araba"
    override val plane = "✈️  Uçak"
    override val from = "Nereden"
    override val to = "Nereye"
    override val placeHint = "Bir yer ara"
    override val clear = "Temizle"
    override val takeoffDateTime = "Kalkış tarihi ve saati"
    override val departureDateTime = "Yola çıkış tarihi ve saati"
    override fun tapToSelect(days: Long) = "Seçmek için dokun (bugünden $days gün sonrasına kadar)"
    override val search = "ARA"
    override val stageRoutes = "1/3  Rotalar bulunuyor…"
    override val stagePositions = "2/3  Her 30 dakikada nerede olacağın hesaplanıyor…"
    override val stageWeather = "3/3  Her konum için o saatin hava durumu alınıyor…"
    override fun optionsHeader(n: Int, leaving: String) = "$n seçenek · çıkış $leaving"
    override val fewerOptions = "Daha az seçenek"
    override fun moreOptions(n: Int) = "Daha fazla seçenek ($n)"
    override val routeOverview = "Rota genel görünümü"
    override val flightPathNote = "Uçuş yolları en yakın havalimanları arasındaki büyük daire tahminleridir, gerçek tarifeler değildir."
    override val carTimeNote = "Yolculuk süreleri mola ve canlı trafik hariç tahminlerdir."
    override val estimateDisclaimer = "⚠️ Hava durumu, yağmur/kar ihtimalleri, konumlar ve saatler tahmine dayalıdır; kesin doğru olmayabilir."
    override val dataSources = "Veri: © OpenStreetMap katkıcıları · Hava: Open-Meteo.com · Havalimanları: OurAirports"
    override val next = "İleri"
    override val cancel = "İptal"
    override val ok = "Tamam"
    override val departureTime = "Çıkış saati"
    override val timePassed = "Bu saat geçti. Daha ileri bir saat seç."
    override fun distanceArrive(km: String, arrive: String) = "$km · varış $arrive"
    override val gettingWeatherRoute = "⏳ Bu rota boyunca hava durumu alınıyor…"
    override val noForecastDates = "Bu tarihler için henüz tahmin yok"
    override fun rainUpTo(p: Int) = "💧 Yağmur maks. %$p"
    override fun snowUpTo(p: Int) = "❄️ Kar maks. %$p"
    override val details = "Detaylar →"
    override val back = "Geri"
    override val positionsReady = "⏳ Konumlar hazır. Her biri için o saatin hava durumu alınıyor…"
    override val every30 = "Her 30 dakikada"
    override val start = "Çıkış"
    override val arrive = "Varış"
    override fun remoteArea(coords: String) = "Issız bölge / su üstü ($coords)"
    override fun findingPlace(coords: String) = "Yer bulunuyor… ($coords)"
    override val noForecastTime = "Bu saat için henüz tahmin yok"
    override val gettingWeatherTime = "Bu saatin hava durumu alınıyor…"
    override fun snowAmount(cm: String) = "$cm cm kar"
    override val planeGroundNote = "Hava durumu, uçağın tahmini konumunun altındaki yer için gösterilir, seyir irtifası için değil. "
    override val detailsFooter = "Konumlar planlanan yolculuk süresinden tahmin edilir; hava durumu saatlik tahminin her " +
        "30 dakikalık noktaya göre ara değeridir. Saatler telefonunun saat dilimindedir. " +
        "Tüm değerler tahmindir, kesin doğru olmayabilir."
    override val loadingWeather = "Hava durumu yükleniyor…"
    override val noForecastYet = "Henüz tahmin yok"
    override val pickBoth = "Nereden ve Nereye için öneri listesinden bir yer seç."
    override val pastDeparture = "Çıkış saati geçmişte kaldı. Şu andan sonrası için bir saat seç."
    override fun networkRoutes(detail: String) = "Bağlantı sorunu: ücretsiz rota sunucularına ulaşılamadı. Tekrar dene.\n($detail)"
    override val weatherFailed = "Rotalar bulundu ama hava durumu sunucuları yanıt vermedi. Tekrar denemek için ARA'ya dokun."
    override fun generic(detail: String) = "Bir şeyler ters gitti: $detail"
    override val noPlaces = "Yer bulunamadı"
    override val placeUnreachable = "Yer aramasına ulaşılamıyor. İnternet bağlantını kontrol et."
    override val placeFailed = "Yer araması başarısız oldu"
    override val h = "sa"
    override val min = "dk"
    override fun hazard(h: Hazard) = when (h) {
        Hazard.ICE -> "Buzlanma riski"; Hazard.STORM -> "Gök gürültülü fırtına"; Hazard.SNOW -> "Yolda kar"
        Hazard.BLIZZARD -> "Tipi: yol kapanabilir"
        Hazard.HEAVY_RAIN -> "Şiddetli yağmur"; Hazard.WIND -> "Kuvvetli rüzgâr"; Hazard.FOG -> "Sis"
    }
    override val noHazards = "tehlike yok"
    override val bestTitle = "En iyi çıkış saati"
    override val bestButton = "Çıkış saatlerini karşılaştır"
    override val bestHint = "Bu rota için çıkışından 6 saat öncesinden 24 saat sonrasına kadar her saati dener."
    override val bestScanning = "Çıkış saatleri karşılaştırılıyor…"
    override val bestAlready = "✅ Seçtiğin saat bu aralıktaki en iyi saat."
    override val bestLeaveAt = "En iyisi:"
    override val yourTime = "Senin saatin:"
    override val useThisTime = "Bu saati kullan"
    override val bestNote = "Her saatte aynı yolculuk süresi varsayılır (trafik hariç). Çubuk ne kadar kısaysa o kadar iyi."
    override val bestFailed = "Çıkış saatleri karşılaştırılamadı. İnternetini kontrol edip tekrar dene."
    override val bestNoData = "Bu saatler için henüz tahmin yok."
    override val liveStart = "▶  Canlı yolculuğu başlat"
    override val liveStop = "■  Canlı yolculuğu durdur"
    override val liveHint = "GPS ile yolun geri kalanının saatlerini yeniden hesaplar; erken ya da geç kalırsan hava durumunu yeniler. Uygulamayı açık tut."
    override val liveWaiting = "🛰️ GPS konumun bekleniyor…"
    override fun liveStatus(driven: String, left: String, eta: String) = "🟢 Canlı · $driven gidildi · $left kaldı · varış $eta"
    override fun late(min: Long) = "plandan $min dk geç"
    override fun early(min: Long) = "plandan $min dk erken"
    override val onTime = "zamanında"
    override fun offRoute(km: String) = "⚠️ Bu rotadan $km km uzaktasın, aşağıdaki saatler yanlış olabilir. Buradan yeniden ara."
    override val liveDenied = "Canlı yolculuk için konum izni gerekiyor."
    override val liveNoGps = "Bu telefonda konum kapalı."
    override val breaks = "Molalar"
    override val breakNone = "Yok"
    override val breakShort = "2 sa'te 15 dk"
    override val breakLong = "3 sa'te 30 dk"
    override val addStop = "+  Durak ekle"
    override fun stopLabel(n: Int) = "$n. durak"
    override val passThrough = "Geçiş"
    override fun minutes(n: Int) = if (n >= 60) "${n / 60} sa" else "$n dk"
    override fun breakRow(min: Int) = "☕ Mola · $min dk"
    override fun stopRow(name: String, min: Int) = "📍 $name · ${minutes(min)} durak"
    override fun inclPauses(t: String) = "$t mola/durak dahil"
    override val pickStops = "Her durağı öneri listesinden seç (ya da kaldır)."
    override val removeStop = "Durağı kaldır"
    override val openInMaps = "🚦  Canlı trafik için Google Haritalar"
    override val openInMapsHint = "Canlı trafik ve yol kapanmaları ücretsiz sunulmuyor; bu düğme aynı rotayı Google Haritalar'da açar."
    override val voiceAlerts = "🔊 Sesli uyarılar"
    override val notifLiveTitle = "Route Weather · canlı yolculuk"
    override val notifAlertChannel = "Yol hava uyarıları"
    override val notifLiveChannel = "Canlı yolculuk"
    override fun alert(min: Long, place: String, temp: String, hazards: String) =
        "Yaklaşık $min dakika sonra" + (if (place.isNotBlank()) " $place civarında" else "") + ": $temp, $hazards."
    override fun savedTrip(time: String) = "📦 Kayıtlı yolculuk ($time tarihli arama). Güncel tahmin için yeniden ara."
    override val savedOffline = "📦 Telefona kaydedildi, internet olmadan da açılır."
    override val share = "Paylaş"
    override fun shareLeaving(dep: String, arr: String) = "Çıkış $dep · varış $arr"
    override val shareRoute = "🗺️ Rota:"
    override val shareGetApp = "Route Weather ile hazırlandı:"
    override fun condition(code: Int) = when (code) {
        0 -> "Açık"; 1 -> "Çoğunlukla açık"; 2 -> "Parçalı bulutlu"; 3 -> "Bulutlu"
        45, 48 -> "Sis"
        51, 53, 55 -> "Çisenti"; 56, 57 -> "Donan çisenti"
        61 -> "Hafif yağmur"; 63 -> "Yağmur"; 65 -> "Kuvvetli yağmur"; 66, 67 -> "Donan yağmur"
        71 -> "Hafif kar"; 73 -> "Kar"; 75 -> "Yoğun kar"; 77 -> "Kar taneleri"
        80 -> "Hafif sağanak"; 81 -> "Sağanak"; 82 -> "Şiddetli sağanak"
        85 -> "Hafif kar sağanağı"; 86 -> "Kar sağanağı"
        95 -> "Gök gürültülü fırtına"; 96, 99 -> "Dolulu fırtına"
        else -> "Bilinmiyor"
    }
}

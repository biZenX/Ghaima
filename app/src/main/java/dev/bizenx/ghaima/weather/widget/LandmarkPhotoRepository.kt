package dev.bizenx.ghaima.weather.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import androidx.glance.appwidget.GlanceAppWidgetManager
import dev.bizenx.ghaima.BuildConfig
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.WeatherRepository
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves the user's **Governorate / State** (never micro-neighborhood) from GPS coordinates
 * (on-device Geocoder -> BigDataCloud free reverse geocode -> snapshot.region) and fetches + caches
 * that governorate's iconic landmark photograph from the free Wikipedia REST API.
 */
internal object LandmarkPhotoRepository {

    private const val USER_AGENT = "GhaimaWeatherApp/1.0 (https://github.com/biZenX/Ghaima; contact@bizenx.dev)"
    private const val PREFS = "landmark_governorates"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    // Direct curated Wikimedia Commons full-shot landmark files for flagship cities (guarantees full monument, never cropped doorways)
    private val curatedCommonsFiles = mapOf(
        "cairo" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
        "al qahirah" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
        "al-qahirah" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
        "qahirah" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
        "القاهرة" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
        "القاهره" to "File:Egypt-2A-010_-_Cairo_(2217349050).jpg",
    )

    // Curated landmark Wikipedia page titles (English) for Egyptian governorates (incl. ISO transliterations), Arab & global cities
    private val iconicLandmarks = mapOf(
        // Egypt — all 27 governorates
        "cairo" to "Cairo_Tower",
        "al qahirah" to "Cairo_Tower",
        "al-qahirah" to "Cairo_Tower",
        "qahirah" to "Cairo_Tower",
        "القاهرة" to "Cairo_Tower",
        "القاهره" to "Cairo_Tower",
        "giza" to "Great_Pyramid_of_Giza",
        "al jizah" to "Great_Pyramid_of_Giza",
        "al-jizah" to "Great_Pyramid_of_Giza",
        "الجيزة" to "Great_Pyramid_of_Giza",
        "الجيزه" to "Great_Pyramid_of_Giza",
        "alexandria" to "Citadel_of_Qaitbay",
        "al iskandariyah" to "Citadel_of_Qaitbay",
        "الإسكندرية" to "Citadel_of_Qaitbay",
        "الاسكندرية" to "Citadel_of_Qaitbay",
        "الاسكندريه" to "Citadel_of_Qaitbay",
        "luxor" to "Karnak",
        "al uqsur" to "Karnak",
        "الأقصر" to "Karnak",
        "الاقصر" to "Karnak",
        "aswan" to "Philae",
        "أسوان" to "Philae",
        "اسوان" to "Philae",
        "red sea" to "Hurghada",
        "al bahr al ahmar" to "Hurghada",
        "البحر الأحمر" to "Hurghada",
        "البحر الاحمر" to "Hurghada",
        "الغردقة" to "Hurghada",
        "south sinai" to "Mount_Sinai",
        "janub sina" to "Mount_Sinai",
        "جنوب سيناء" to "Mount_Sinai",
        "شرم الشيخ" to "Sharm_El_Sheikh",
        "north sinai" to "Arish",
        "shamal sina" to "Arish",
        "شمال سيناء" to "Arish",
        "port said" to "Port_Said_Lighthouse",
        "bur said" to "Port_Said_Lighthouse",
        "بورسعيد" to "Port_Said_Lighthouse",
        "suez" to "Suez_Canal",
        "as suways" to "Suez_Canal",
        "السويس" to "Suez_Canal",
        "ismailia" to "Suez_Canal",
        "al ismailiyah" to "Suez_Canal",
        "الإسماعيلية" to "Suez_Canal",
        "الاسماعيلية" to "Suez_Canal",
        "dakahlia" to "Mansoura,_Egypt",
        "ad daqahliyah" to "Mansoura,_Egypt",
        "الدقهلية" to "Mansoura,_Egypt",
        "المنصورة" to "Mansoura,_Egypt",
        "gharbia" to "Tanta",
        "al gharbiyah" to "Tanta",
        "الغربية" to "Tanta",
        "طنطا" to "Tanta",
        "sharqia" to "Bubastis",
        "ash sharqiyah" to "Bubastis",
        "الشرقية" to "Bubastis",
        "الزقازيق" to "Bubastis",
        "qalyubia" to "Qalyubia_Governorate",
        "al qalyubiyah" to "Qalyubia_Governorate",
        "القليوبية" to "Qalyubia_Governorate",
        "monufia" to "Monufia_Governorate",
        "al minufiyah" to "Monufia_Governorate",
        "المنوفية" to "Monufia_Governorate",
        "beheira" to "Rosetta,_Egypt",
        "al buhayrah" to "Rosetta,_Egypt",
        "البحيرة" to "Rosetta,_Egypt",
        "kafr el sheikh" to "Kafr_El_Sheikh",
        "كفر الشيخ" to "Kafr_El_Sheikh",
        "damietta" to "Ras_El_Bar",
        "dumyat" to "Ras_El_Bar",
        "دمياط" to "Ras_El_Bar",
        "faiyum" to "Wadi_El_Rayan",
        "fayoum" to "Wadi_El_Rayan",
        "al fayyum" to "Wadi_El_Rayan",
        "الفيوم" to "Wadi_El_Rayan",
        "beni suef" to "Meidum",
        "bani suwayf" to "Meidum",
        "بني سويف" to "Meidum",
        "minya" to "Beni_Hasan",
        "al minya" to "Beni_Hasan",
        "المنيا" to "Beni_Hasan",
        "asyut" to "Asyut",
        "أسيوط" to "Asyut",
        "اسيوط" to "Asyut",
        "sohag" to "Abydos,_Egypt",
        "suhaj" to "Abydos,_Egypt",
        "سوهاج" to "Abydos,_Egypt",
        "qena" to "Dendera_Temple_complex",
        "qina" to "Dendera_Temple_complex",
        "قنا" to "Dendera_Temple_complex",
        "matrouh" to "Siwa_Oasis",
        "matruh" to "Siwa_Oasis",
        "مطروح" to "Siwa_Oasis",
        "new valley" to "White_Desert_National_Park",
        "al wadi al jadid" to "White_Desert_National_Park",
        "الوادي الجديد" to "White_Desert_National_Park",

        // Arab World
        "mecca" to "Kaaba",
        "makkah" to "Kaaba",
        "مكة" to "Kaaba",
        "مكه" to "Kaaba",
        "medina" to "Al-Masjid_an-Nabawi",
        "madinah" to "Al-Masjid_an-Nabawi",
        "المدينة" to "Al-Masjid_an-Nabawi",
        "riyadh" to "Kingdom_Centre",
        "الرياض" to "Kingdom_Centre",
        "jeddah" to "King_Fahd%27s_Fountain",
        "جدة" to "King_Fahd%27s_Fountain",
        "eastern province" to "King_Abdulaziz_Center_for_World_Culture",
        "الدمام" to "King_Abdulaziz_Center_for_World_Culture",
        "الخبر" to "King_Abdulaziz_Center_for_World_Culture",
        "dubai" to "Burj_Khalifa",
        "دبي" to "Burj_Khalifa",
        "abu dhabi" to "Sheikh_Zayed_Grand_Mosque",
        "أبوظبي" to "Sheikh_Zayed_Grand_Mosque",
        "ابوظبي" to "Sheikh_Zayed_Grand_Mosque",
        "doha" to "Museum_of_Islamic_Art,_Doha",
        "الدوحة" to "Museum_of_Islamic_Art,_Doha",
        "kuwait" to "Kuwait_Towers",
        "الكويت" to "Kuwait_Towers",
        "manama" to "Bahrain_World_Trade_Center",
        "المنامة" to "Bahrain_World_Trade_Center",
        "muscat" to "Sultan_Qaboos_Grand_Mosque",
        "مسقط" to "Sultan_Qaboos_Grand_Mosque",
        "amman" to "Amman_Citadel",
        "عمان" to "Amman_Citadel",
        "jerusalem" to "Dome_of_the_Rock",
        "القدس" to "Dome_of_the_Rock",
        "beirut" to "Raouche",
        "بيروت" to "Raouche",
        "damascus" to "Umayyad_Mosque",
        "دمشق" to "Umayyad_Mosque",
        "baghdad" to "Al-Shaheed_Monument",
        "بغداد" to "Al-Shaheed_Monument",
        "casablanca" to "Hassan_II_Mosque",
        "الدار البيضاء" to "Hassan_II_Mosque",
        "marrakesh" to "Koutoubia_Mosque",
        "مراكش" to "Koutoubia_Mosque",
        "tunis" to "Al-Zaytuna_Mosque",
        "تونس" to "Al-Zaytuna_Mosque",
        "algiers" to "Maqam_Echahid",
        "الجزائر" to "Maqam_Echahid",

        // Global
        "istanbul" to "Hagia_Sophia",
        "إسطنبول" to "Hagia_Sophia",
        "اسطنبول" to "Hagia_Sophia",
        "london" to "Big_Ben",
        "لندن" to "Big_Ben",
        "england" to "Big_Ben",
        "paris" to "Eiffel_Tower",
        "باريس" to "Eiffel_Tower",
        "île-de-france" to "Eiffel_Tower",
        "moscow" to "Saint_Basil%27s_Cathedral",
        "موسكو" to "Saint_Basil%27s_Cathedral",
        "new york" to "Statue_of_Liberty",
        "نيويورك" to "Statue_of_Liberty",
        "tokyo" to "Tokyo_Tower",
        "طوكيو" to "Tokyo_Tower",
        "rome" to "Colosseum",
        "روما" to "Colosseum",
        "toronto" to "CN_Tower",
        "ontario" to "CN_Tower",
        "amsterdam" to "Amsterdam",
        "أمستردام" to "Amsterdam",
        "berlin" to "Brandenburg_Gate",
        "برلين" to "Brandenburg_Gate",
        "madrid" to "Royal_Palace_of_Madrid",
        "مدريد" to "Royal_Palace_of_Madrid",
        "barcelona" to "Sagrada_Fam%C3%ADlia",
        "برشلونة" to "Sagrada_Fam%C3%ADlia",
    )

    private val arabicGovernorateNames = mapOf(
        "cairo" to "القاهرة",
        "al qahirah" to "القاهرة",
        "al-qahirah" to "القاهرة",
        "giza" to "الجيزة",
        "al jizah" to "الجيزة",
        "al-jizah" to "الجيزة",
        "alexandria" to "الإسكندرية",
        "al iskandariyah" to "الإسكندرية",
        "luxor" to "الأقصر",
        "al uqsur" to "الأقصر",
        "aswan" to "أسوان",
        "red sea" to "البحر الأحمر",
        "al bahr al ahmar" to "البحر الأحمر",
        "south sinai" to "جنوب سيناء",
        "north sinai" to "شمال سيناء",
        "port said" to "بورسعيد",
        "suez" to "السويس",
        "ismailia" to "الإسماعيلية",
        "dakahlia" to "الدقهلية",
        "gharbia" to "الغربية",
        "sharqia" to "الشرقية",
        "qalyubia" to "القليوبية",
        "monufia" to "المنوفية",
        "beheira" to "البحيرة",
        "kafr el sheikh" to "كفر الشيخ",
        "damietta" to "دمياط",
        "faiyum" to "الفيوم",
        "fayoum" to "الفيوم",
        "beni suef" to "بني سويف",
        "minya" to "المنيا",
        "asyut" to "أسيوط",
        "sohag" to "سوهاج",
        "qena" to "قنا",
        "matrouh" to "مطروح",
        "new valley" to "الوادي الجديد",
        "mecca" to "مكة المكرمة",
        "makkah" to "مكة المكرمة",
        "medina" to "المدينة المنورة",
        "riyadh" to "الرياض",
        "jeddah" to "جدة",
        "dubai" to "دبي",
        "abu dhabi" to "أبوظبي",
        "doha" to "الدوحة",
        "kuwait" to "الكويت",
        "london" to "لندن",
        "paris" to "باريس",
        "moscow" to "موسكو",
        "istanbul" to "إسطنبول",
    )

    private fun stripAdminAffixes(raw: String): String {
        var s = raw.trim()
        val arPrefixes = listOf("محافظة ", "إمارة ", "منطقة ", "ولاية ", "إقليم ", "مقاطعة ")
        for (p in arPrefixes) {
            if (s.startsWith(p)) s = s.removePrefix(p).trim()
        }
        val enSuffixes = listOf(" Governorate", " Province", " State", " Region", " Emirate", " Oblast", " Prefecture")
        for (suf in enSuffixes) {
            if (s.endsWith(suf, ignoreCase = true)) s = s.dropLast(suf.length).trim()
        }
        return s
    }

    private fun lookupKey(region: String?, locationName: String?): String =
        "${region.orEmpty().trim()}|${locationName.orEmpty().trim()}".lowercase(Locale.ROOT)

    /**
     * Returns the clean governorate display name for the Landmark widget header
     * (prefers cached coordinate-resolved governorate, then snapshot.region, then locationName).
     */
    fun displayGovernorate(context: Context, region: String?, locationName: String?): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = prefs.getString(lookupKey(region, locationName), null)
        val raw = cached?.takeIf { it.isNotBlank() }
            ?: stripAdminAffixes(region.orEmpty().substringBefore(','))
                .takeIf { it.isNotBlank() && !it.equals("مصر", true) && !it.equals("Egypt", true) }
            ?: stripAdminAffixes(locationName.orEmpty().substringBefore(','))
        if (AppLanguage.state.value == AppLanguage.ARABIC) {
            val mapped = arabicGovernorateNames[raw.lowercase(Locale.ROOT)]
            if (mapped != null) return mapped
        }
        return raw
    }

    fun loadCached(context: Context, region: String?, locationName: String?): Bitmap? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cachedGov = prefs.getString(lookupKey(region, locationName), null)
        val keys = listOfNotNull(
            cachedGov?.takeIf { it.isNotBlank() },
            stripAdminAffixes(region.orEmpty().substringBefore(',')).takeIf { it.isNotBlank() },
            stripAdminAffixes(locationName.orEmpty().substringBefore(',')).takeIf { it.isNotBlank() },
        ).distinct()
        for (k in keys) {
            val file = cacheFile(context, k)
            if (file.exists() && file.length() >= 1024L) {
                runCatching { decodeSampled(file.readBytes(), 720) }.getOrNull()?.let { return it }
            }
        }
        return null
    }

    /**
     * Non-blocking prefetch: resolves governorate from GPS coordinates, fetches Wikipedia landmark JPEG,
     * caches both the governorate name and photo, and immediately updates all Landmark widgets.
     */
    fun prefetchAsync(context: Context, region: String?, locationName: String?) {
        val app = context.applicationContext
        val lKey = lookupKey(region, locationName)
        if (loadCached(app, region, locationName) != null) return
        if (!inFlight.add(lKey)) return
        scope.launch {
            try {
                val resolvedGovs = resolveGovernorateFromCoords(app, region, locationName)
                val primaryGov = resolvedGovs.firstOrNull() ?: return@launch
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(lKey, primaryGov)
                    .apply()

                val bmp = fetchAndCache(app, primaryGov, resolvedGovs)
                if (bmp != null) {
                    WidgetHub.bumpRevision()
                    val appWidgets = AppWidgetManager.getInstance(app)
                    val glance = GlanceAppWidgetManager(app)
                    val widget = LandmarkWidget()
                    appWidgets.getAppWidgetIds(ComponentName(app, LandmarkWidgetReceiver::class.java)).forEach { id ->
                        runCatching { widget.update(app, glance.getGlanceIdBy(id)) }
                    }
                }
            } finally {
                inFlight.remove(lKey)
            }
        }
    }

    private suspend fun resolveGovernorateFromCoords(
        context: Context,
        region: String?,
        locationName: String?,
    ): List<String> = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<String>()

        // 1. Resolve governorate from actual GPS / saved coordinates!
        val loc = runCatching { WeatherRepository.lastKnownLocation(context) }.getOrNull()
        if (loc != null) {
            // 1a. On-device Geocoder (fast, works offline/online)
            if (Geocoder.isPresent()) {
                runCatching {
                    @Suppress("DEPRECATION")
                    val enAddr = Geocoder(context, Locale.ENGLISH).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                    enAddr?.adminArea?.let { stripAdminAffixes(it) }?.takeIf { it.isNotBlank() }?.let { candidates += it }
                    enAddr?.locality?.let { stripAdminAffixes(it) }?.takeIf { it.isNotBlank() }?.let { candidates += it }
                }
            }
            // 1b. Free zero-key BigDataCloud reverse geocode (returns principalSubdivision = Governorate + city)
            if (candidates.isEmpty()) {
                fetchBigDataCloudGovernorate(loc.latitude, loc.longitude)?.let { (subdiv, city) ->
                    stripAdminAffixes(city).takeIf { it.isNotBlank() }?.let { candidates += it }
                    stripAdminAffixes(subdiv).takeIf { it.isNotBlank() }?.let { candidates += it }
                }
            }
        }

        // 2. Fallback to snapshot.region and snapshot.locationName
        stripAdminAffixes(region.orEmpty().substringBefore(','))
            .takeIf { it.isNotBlank() && !it.equals("مصر", true) && !it.equals("Egypt", true) }
            ?.let { candidates += it }
        stripAdminAffixes(locationName.orEmpty().substringBefore(','))
            .takeIf { it.isNotBlank() }
            ?.let { candidates += it }

        candidates.distinct()
    }

    private fun fetchBigDataCloudGovernorate(lat: Double, lon: Double): Pair<String, String>? = runCatching {
        val endpoint = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=en"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val subdiv = json.optString("principalSubdivision").orEmpty()
            val city = json.optString("city").orEmpty()
            if (subdiv.isBlank() && city.isBlank()) null else subdiv to city
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    fun clearCache(context: Context) {
        runCatching { File(context.cacheDir, "landmarks").deleteRecursively() }
        inFlight.clear()
    }

    private suspend fun fetchAndCache(context: Context, primaryGov: String, candidates: List<String>): Bitmap? = withContext(Dispatchers.IO) {
        var imageUrl: String? = null
        val unsplashKey = SettingsRepository(context).getUnsplashApiKey()
            ?: BuildConfig.UNSPLASH_ACCESS_KEY.takeIf { it.isNotBlank() }

        // 0. Use Unsplash API first (built-in key or user override) for magazine-grade framed landmark photography
        if (!unsplashKey.isNullOrBlank()) {
            // 0a. If we know the exact iconic landmark for this governorate, search that landmark directly!
            for (cand in candidates) {
                val lower = cand.lowercase(Locale.ROOT)
                val curated = iconicLandmarks.entries.firstOrNull { (key, _) -> lower.contains(key) }?.value
                if (curated != null) {
                    val searchTerm = curated.replace('_', ' ').replace("%27", "'").replace("%C3%AD", "i")
                    imageUrl = fetchUnsplashLandmark(searchTerm, unsplashKey)
                    if (imageUrl != null) break
                }
            }
            // 0b. Otherwise search "<governorate/city> landmark architecture"
            if (imageUrl == null) {
                for (cand in candidates) {
                    imageUrl = fetchUnsplashLandmark("$cand landmark architecture", unsplashKey)
                    if (imageUrl != null) break
                }
            }
        }

        // 1. Try curated full-shot Wikimedia Commons files for flagship cities
        if (imageUrl == null) {
            for (cand in candidates) {
                val lower = cand.lowercase(Locale.ROOT)
                val fileTitle = curatedCommonsFiles.entries.firstOrNull { (key, _) -> lower.contains(key) }?.value
                if (fileTitle != null) {
                    imageUrl = fetchCommonsFileThumb(fileTitle)
                    if (imageUrl != null) break
                }
            }
        }

        // 2. Try curated iconic landmark Wikipedia match + smart Commons search filtered for ideal framing
        if (imageUrl == null) {
            for (cand in candidates) {
                val lower = cand.lowercase(Locale.ROOT)
                val curated = iconicLandmarks.entries.firstOrNull { (key, _) -> lower.contains(key) }?.value
                if (curated != null) {
                    val searchTerm = curated.replace('_', ' ').replace("%27", "'").replace("%C3%AD", "i")
                    imageUrl = fetchCommonsBestFramed(searchTerm)
                        ?: fetchWikiThumb("en", curated, alreadyEncoded = true)
                    if (imageUrl != null) break
                }
            }
        }

        // 3. Fallback for ANY governorate/city worldwide: quality-filtered Commons search -> Wikipedia en/ar summary
        if (imageUrl == null) {
            for (cand in candidates) {
                imageUrl = fetchCommonsBestFramed("$cand landmark")
                    ?: fetchCommonsBestFramed("$cand skyline")
                    ?: fetchWikiThumb("en", cand, alreadyEncoded = false)
                    ?: fetchWikiThumb("ar", cand, alreadyEncoded = false)
                if (imageUrl != null) break
            }
        }
        if (imageUrl == null) return@withContext null

        val bytes = downloadBytes(imageUrl) ?: return@withContext null
        val bitmap = decodeSampled(bytes, 960) ?: return@withContext null
        runCatching {
            val file = cacheFile(context, primaryGov)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
        }
        bitmap
    }

    private fun fetchUnsplashLandmark(queryText: String, accessKey: String): String? = runCatching {
        val query = URLEncoder.encode(queryText, "UTF-8")
        val endpoint = "https://api.unsplash.com/search/photos?query=$query&orientation=squarish&per_page=8&content_filter=high"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("Authorization", "Client-ID $accessKey")
            setRequestProperty("Accept-Version", "v1")
            setRequestProperty("User-Agent", USER_AGENT)
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val results = json.optJSONArray("results") ?: return@runCatching null
            var bestUrl: String? = null
            var bestDownloadLocation: String? = null
            var bestScore = Double.NEGATIVE_INFINITY
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val w = item.optInt("width", 0)
                val h = item.optInt("height", 0)
                if (w < 800 || h < 600) continue
                val ratio = w.toDouble() / h.toDouble()
                if (ratio < 0.72 || ratio > 1.70) continue
                val likes = item.optInt("likes", 0).coerceAtMost(500)
                val ratioScore = 1.0 - abs(ratio - 1.12)
                val score = ratioScore * 100.0 + likes * 0.08
                val url = item.optJSONObject("urls")?.optString("regular")?.takeIf { it.isNotBlank() } ?: continue
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = url
                    bestDownloadLocation = item.optJSONObject("links")?.optString("download_location")?.takeIf { it.isNotBlank() }
                }
            }
            if (bestUrl != null && bestDownloadLocation != null) {
                // Trigger Unsplash download endpoint as required by Unsplash API Guidelines Section 6
                pingUnsplashDownload(bestDownloadLocation, accessKey)
            }
            bestUrl
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun pingUnsplashDownload(downloadLocationUrl: String, accessKey: String) {
        runCatching {
            val conn = (URL(downloadLocationUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Authorization", "Client-ID $accessKey")
                setRequestProperty("Accept-Version", "v1")
                setRequestProperty("User-Agent", USER_AGENT)
                connectTimeout = 4_000
                readTimeout = 4_000
            }
            try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        }
    }

    private val rejectedFileKeywords = listOf(
        "map", "flag", "logo", "coat", "seal", "emblem", "diagram", "locator", "location",
        "interior", "plan", "stamp", "coin", "portrait", "sign", "ticket", "chart", "svg",
    )

    private fun fetchCommonsBestFramed(query: String): String? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=12&gsrsearch=$encoded&prop=imageinfo&iiprop=url|size|mime&iiurlwidth=960&format=json"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val pages = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                .optJSONObject("query")
                ?.optJSONObject("pages") ?: return@runCatching null
            var bestUrl: String? = null
            var bestScore = Double.NEGATIVE_INFINITY
            pages.keys().forEach { key ->
                val page = pages.optJSONObject(key) ?: return@forEach
                val titleLower = page.optString("title").lowercase(Locale.ROOT)
                if (rejectedFileKeywords.any { titleLower.contains(it) }) return@forEach
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@forEach
                if (info.optString("mime") != "image/jpeg") return@forEach
                val w = info.optInt("width", 0)
                val h = info.optInt("height", 0)
                if (w < 800 || h < 600) return@forEach
                val ratio = w.toDouble() / h.toDouble()
                if (ratio < 0.72 || ratio > 1.75) return@forEach
                val thumbUrl = info.optString("thumburl").takeIf { it.isNotBlank() } ?: return@forEach
                // Prefer balanced 4:3 / squarish outdoor framing + crisp resolution
                val score = (1.0 - abs(ratio - 1.25)) * 100.0 + (w.coerceAtMost(3000) / 150.0)
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = thumbUrl
                }
            }
            bestUrl
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun cacheFile(context: Context, keyName: String): File {
        val key = keyName.lowercase(Locale.ROOT).hashCode().toUInt().toString(16)
        return File(File(context.cacheDir, "landmarks"), "lm3_$key.jpg")
    }

    private fun fetchCommonsFileThumb(fileTitle: String): String? = runCatching {
        val encoded = URLEncoder.encode(fileTitle, "UTF-8")
        val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&titles=$encoded&prop=imageinfo&iiprop=url&iiurlwidth=800&format=json"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching null
            val firstKey = pages.keys().asSequence().firstOrNull() ?: return@runCatching null
            val info = pages.optJSONObject(firstKey)?.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@runCatching null
            info.optString("thumburl").takeIf { it.isNotBlank() }
                ?: info.optString("url").takeIf { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun fetchWikiThumb(lang: String, title: String, alreadyEncoded: Boolean): String? = runCatching {
        val encoded = if (alreadyEncoded) title else URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
        val endpoint = "https://$lang.wikipedia.org/api/rest_v1/page/summary/$encoded"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            // Prefer crisp original image (downsampled safely in decodeSampled) or fall back to thumbnail
            json.optJSONObject("originalimage")?.optString("source")?.takeIf { it.isNotBlank() }
                ?: json.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun downloadBytes(url: String): ByteArray? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}

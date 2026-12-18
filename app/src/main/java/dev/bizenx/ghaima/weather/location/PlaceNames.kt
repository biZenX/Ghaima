/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Weather Module
 * File: PlaceNames.kt
 * Description: Turns a coordinate into the place name the home screen shows.
 */

package dev.bizenx.ghaima.weather.location

import android.content.Context
import android.location.Geocoder
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.weather.provider.ProviderHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Turns a coordinate into the place name the home screen shows.
 *
 * The order matters. The answer for the same coordinate is remembered first, so a refresh never
 * pays for the same lookup twice and a cold start shows the last name it had. The platform
 * geocoder comes next: it answers from the device, knows the local spelling, and does not need a
 * network round trip. The online reverse geocoder is the fallback for builds where the platform
 * one is absent, which is why a device location used to reach the home screen with no name at all
 * when that single request failed.
 *
 * A coordinate that has never been named, on a device with no platform geocoder and no network,
 * still returns null. The screen treats that as "the place is not known yet" and keeps whatever it
 * showed before rather than falling back to the empty state.
 */
object PlaceNames {
    private const val PREFS = "place_names"
    private const val PREFIX = "place_"
    private const val MAX_ENTRIES = 60
    private const val SEPARATOR = '\u001F'

    @Volatile private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    // The name follows the device's language, so a cached name is only reused for the language it
    // was resolved in: an Arabic build must not show the English spelling from an earlier run.
    private fun key(latitude: Double, longitude: Double): String =
        PREFIX + AppLanguage.locale(AppLanguage.state.value).language + "_" + "%.2f,%.2f".format(Locale.US, latitude, longitude)

    /** The last name resolved for this coordinate, if one was ever resolved. */
    fun cached(latitude: Double, longitude: Double): Pair<String, String>? {
        val context = appContext ?: return null
        val raw =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(key(latitude, longitude), null) ?: return null
        val name = raw.substringBefore(SEPARATOR)
        if (name.isBlank()) return null
        return name to raw.substringAfter(SEPARATOR, "")
    }

    fun remember(latitude: Double, longitude: Double, name: String, region: String) {
        val context = appContext ?: return
        if (name.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val entry = key(latitude, longitude)
        prefs.edit().putString(entry, "$name$SEPARATOR$region").apply()
        val all = prefs.all
        if (all.size > MAX_ENTRIES) {
            all.keys.filter { it.startsWith(PREFIX) && it != entry }
                .take(all.size - MAX_ENTRIES)
                .forEach { prefs.edit().remove(it).apply() }
        }
    }

    /** Name and region for a coordinate, or null when nothing could name it. */
    suspend fun resolve(latitude: Double, longitude: Double): Pair<String, String>? {
        cached(latitude, longitude)?.let { (name, region) -> return localised(name, region) }
        platform(latitude, longitude)?.let { (name, region) ->
            remember(latitude, longitude, name, region)
            return name to region
        }
        ProviderHttp.networkReverseGeocode(latitude, longitude)?.let { (name, region) ->
            val pair = localised(name, region)
            remember(latitude, longitude, pair.first, pair.second)
            return pair
        }
        return null
    }

    // Places the owner actually sees, in the language the page is in. The platform geocoder answers
    // in the device's language on many phones and some answer only in Latin, so this covers the
    // cities around him and the country; anything else keeps the geocoder's own spelling rather
    // than being guessed at.
    private val ARABIC_PLACES =
        mapOf(
            "cairo" to "القاهرة",
            "giza" to "الجيزة",
            "alexandria" to "الإسكندرية",
            "shubra el kheima" to "شبرا الخيمة",
            "banha" to "بنها",
            "qalyub" to "قليوب",
            "al khusous" to "الخصوص",
            "el khosous" to "الخصوص",
            "al qalyubiyah" to "القليوبية",
            "qalyubia" to "القليوبية",
            "tanta" to "طنطا",
            "mansoura" to "المنصورة",
            "port said" to "بورسعيد",
            "suez" to "السويس",
            "ismailia" to "الإسماعيلية",
            "aswan" to "أسوان",
            "luxor" to "الأقصر",
            "egypt" to "مصر",
        )

    /** The name as the page should show it, for a name that may have come from a cache. */
    fun displayName(name: String): String {
        if (AppLanguage.state.value != AppLanguage.ARABIC) return name
        return ARABIC_PLACES[name.trim().lowercase()] ?: name
    }

    private fun localised(name: String, region: String): Pair<String, String> {
        if (AppLanguage.state.value != AppLanguage.ARABIC) return name to region
        fun ar(value: String): String = ARABIC_PLACES[value.trim().lowercase()] ?: value
        return ar(name) to ar(region)
    }

    // The platform geocoder: on-device, no request, and asked for the language the page is in.
    private suspend fun platform(latitude: Double, longitude: Double): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            val context = appContext ?: return@withContext null
            if (!Geocoder.isPresent()) return@withContext null
            runCatching {
                @Suppress("DEPRECATION")
                val address = Geocoder(context, AppLanguage.locale(AppLanguage.state.value)).getFromLocation(latitude, longitude, 1)?.firstOrNull()
                    ?: return@runCatching null
                val name =
                    listOf(address.locality, address.subLocality, address.subAdminArea, address.adminArea, address.countryName)
                        .firstOrNull { !it.isNullOrBlank() }
                        ?: return@runCatching null
                val region =
                    address.adminArea?.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) }
                        ?: address.countryName.orEmpty()
                localised(name, region)
            }.getOrNull()
        }
}

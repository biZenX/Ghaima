package dev.bizenx.ghaima.weather.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import dev.bizenx.ghaima.weather.model.WeatherLocation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object DeviceLocationSource {
    private const val TIMEOUT_MS = 3_500L
    private const val FRESH_LAST_KNOWN_AGE_MS = 15 * 60_000L
    private const val MAX_LAST_KNOWN_AGE_MS = 2 * 60 * 60_000L

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            hasPrecisePermission(context)

    fun hasPrecisePermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    // Instant last-known fix when recent; otherwise a fast balanced one-shot fix with short timeout.
    @SuppressLint("MissingPermission")
    suspend fun current(context: Context): WeatherLocation? {
        if (!hasPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val now = System.currentTimeMillis()
        val lastKnown = try {
            client.lastLocation.awaitOrNull()
        } catch (_: SecurityException) {
            null
        }
        // Return a recent fused fix immediately so weather fetches start in milliseconds instead of stalling on GPS.
        val location = if (lastKnown != null && now - lastKnown.time <= FRESH_LAST_KNOWN_AGE_MS) {
            lastKnown
        } else {
            val tokenSource = CancellationTokenSource()
            val fresh = withTimeoutOrNull(TIMEOUT_MS) {
                try {
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token).awaitOrNull()
                } catch (_: SecurityException) {
                    null
                }
            }
            tokenSource.cancel()
            fresh ?: lastKnown?.takeIf { now - it.time <= MAX_LAST_KNOWN_AGE_MS }
        }
        // Carry the remembered name so a provider does not have to resolve it again, and so the
        // home screen can label the place before any network answer arrives.
        return location?.let {
            WeatherLocation(it.latitude, it.longitude, PlaceNames.cached(it.latitude, it.longitude)?.first)
        }
    }

    private suspend fun Task<Location>.awaitOrNull(): Location? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { if (cont.isActive) cont.resume(it) }
        addOnFailureListener { if (cont.isActive) cont.resume(null) }
        addOnCanceledListener { if (cont.isActive) cont.resume(null) }
    }
}

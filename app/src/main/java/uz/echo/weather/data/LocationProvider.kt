package uz.echo.weather.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

sealed interface LocationResult {
    data class Found(val place: Place) : LocationResult
    /** The user is outside the supported region; [fallback] is used instead. */
    data class OutsideRegion(val fallback: Place) : LocationResult
    data object NoPermission : LocationResult
    data object Unavailable : LocationResult
}

/**
 * Battery-friendly location:
 *  - reuses the last fix from the fused provider when it is fresh (no radio wake-up at all);
 *  - otherwise asks for a single fix with BALANCED_POWER priority (Wi-Fi/cell, GPS only if needed);
 *  - never subscribes to continuous updates.
 */
class LocationProvider(private val context: Context) {
    private val client by lazy { LocationServices.getFusedLocationProviderClient(context) }

    fun hasPermission(): Boolean =
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    /** @param allowFreshFix false in background work: only the cached last fix is used. */
    @SuppressLint("MissingPermission")
    suspend fun locate(allowFreshFix: Boolean, locale: Locale): LocationResult {
        if (!hasPermission()) return LocationResult.NoPermission
        val location: Location = try {
            val last = client.lastLocation.await()
            val fresh = last != null && System.currentTimeMillis() - last.time < MAX_LAST_FIX_AGE_MS
            when {
                fresh -> last
                allowFreshFix -> withTimeoutOrNull(15_000) {
                    val cts = CancellationTokenSource()
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                } ?: last
                else -> last
            }
        } catch (e: Exception) {
            null
        } ?: return LocationResult.Unavailable

        return resolve(location.latitude, location.longitude, locale)
    }

    private suspend fun resolve(lat: Double, lon: Double, locale: Locale): LocationResult {
        val address = reverseGeocode(lat, lon, locale)
        val (nearest, distance) = UzCities.nearest(lat, lon)
        val inUz = address?.countryCode?.equals("UZ", ignoreCase = true)
            ?: UzCities.isLikelyInUzbekistan(lat, lon)
        if (!inUz) return LocationResult.OutsideRegion(UzCities.default.toPlace())

        val geoName = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        val place = if (geoName != null) {
            Place(geoName, lat, lon, isDeviceLocation = true)
        } else {
            // No geocoder: name the nearest known city, translated at display time.
            Place(nearest.names.en, lat, lon, isDeviceLocation = true, cityId = nearest.id, nearCity = distance >= 15)
        }
        return LocationResult.Found(place)
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double, locale: Locale): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, locale)
        return withTimeoutOrNull(5_000) {
            if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses.firstOrNull()) }
                        override fun onError(errorMessage: String?) { cont.resume(null) }
                    })
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
                }
            }
        }
    }

    private companion object {
        const val MAX_LAST_FIX_AGE_MS = 10 * 60 * 1000L
    }
}

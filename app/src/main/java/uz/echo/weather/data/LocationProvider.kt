package uz.echo.weather.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.location.LocationManagerCompat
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
    /** Location is switched off in the phone's settings. */
    data object LocationOff : LocationResult
    data object Unavailable : LocationResult
}

/**
 * Battery-friendly but dependable location. Sources are tried in order, stopping at the first fix:
 *  1. a fresh cached fix (fused provider, then the platform's providers) — no radio wake-up;
 *  2. (foreground only) one fused fix at BALANCED_POWER (Wi-Fi/cell), then one at HIGH_ACCURACY (GPS),
 *     which matters outside cities where Wi-Fi/cell positioning is weak;
 *  3. (foreground only) one fix from the platform LocationManager, for phones where Google Play
 *     services location is missing or broken;
 *  4. the newest cached fix of any age — still far better than a default city.
 * Never subscribes to continuous updates.
 */
class LocationProvider(private val context: Context) {
    private val client by lazy { LocationServices.getFusedLocationProviderClient(context) }

    fun hasPermission(): Boolean =
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    private val manager by lazy { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }

    /** @param allowFreshFix false in background work: only cached fixes are used. */
    suspend fun locate(allowFreshFix: Boolean, locale: Locale): LocationResult {
        if (!hasPermission()) return LocationResult.NoPermission
        if (!LocationManagerCompat.isLocationEnabled(manager)) return LocationResult.LocationOff

        val cached = listOfNotNull(fusedLast(), platformLast()).maxByOrNull { it.time }
        val location = when {
            cached != null && cached.isFresh() -> cached
            !allowFreshFix -> cached
            else -> fusedCurrent(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                ?: fusedCurrent(Priority.PRIORITY_HIGH_ACCURACY)
                ?: platformCurrent()
                ?: cached
        } ?: return LocationResult.Unavailable

        return resolve(location.latitude, location.longitude, locale)
    }

    private fun Location.isFresh() = System.currentTimeMillis() - time < MAX_LAST_FIX_AGE_MS

    @SuppressLint("MissingPermission")
    private suspend fun fusedLast(): Location? = try {
        withTimeoutOrNull(3_000) { client.lastLocation.await() }
    } catch (e: Exception) {
        null // e.g. Google Play services missing or outdated
    }

    @SuppressLint("MissingPermission")
    private suspend fun fusedCurrent(priority: Int): Location? = try {
        withTimeoutOrNull(10_000) {
            client.getCurrentLocation(priority, CancellationTokenSource().token).await()
        }
    } catch (e: Exception) {
        null
    }

    @SuppressLint("MissingPermission")
    private fun platformLast(): Location? = try {
        manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
    } catch (e: Exception) {
        null
    }

    @SuppressLint("MissingPermission")
    private suspend fun platformCurrent(): Location? {
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        return try {
            withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    LocationManagerCompat.getCurrentLocation(
                        manager, provider, signal, ContextCompat.getMainExecutor(context),
                    ) { loc -> if (cont.isActive) cont.resume(loc) }
                }
            }
        } catch (e: Exception) {
            null
        }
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

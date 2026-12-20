package com.polemarxos.aigialos.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import kotlin.coroutines.resume

object Locator {

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED


    /** A fix this fresh and this accurate is used at once, without waiting for a new one. */
    private const val GOOD_AGE_MS = 10 * 60_000L
    private const val GOOD_ACCURACY_M = 500f

    /**
     * Best current location: a fresh fix if one comes within [timeoutMs],
     * otherwise the newest last known one. Null when location is off or not allowed.
     */
    @SuppressLint("MissingPermission")
    suspend fun current(context: Context, timeoutMs: Long = 25_000): Location? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        if (!hasPermission(context)) return null

        val last = lastKnown(lm)
        if (last != null && age(last) < GOOD_AGE_MS && last.hasAccuracy() && last.accuracy <= GOOD_ACCURACY_M) {
            return last
        }

        val executor = ContextCompat.getMainExecutor(context)
        for (provider in providers(lm)) {
            val fix = withTimeoutOrNull(timeoutMs) { single(lm, provider, executor) }
            if (fix != null) return fix
        }
        return last
    }

    private fun providers(lm: LocationManager): List<String> {
        val list = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31 && lm.hasProvider(LocationManager.FUSED_PROVIDER) &&
            lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
        ) list += LocationManager.FUSED_PROVIDER
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) list += LocationManager.GPS_PROVIDER
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) list += LocationManager.NETWORK_PROVIDER
        return list
    }

    @SuppressLint("MissingPermission")
    private suspend fun single(lm: LocationManager, provider: String, executor: Executor): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(lm, provider, signal, executor) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private fun lastKnown(lm: LocationManager): Location? =
        lm.allProviders.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }

    private fun age(loc: Location): Long =
        (android.os.SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000

}

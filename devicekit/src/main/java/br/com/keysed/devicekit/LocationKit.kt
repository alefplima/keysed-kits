package br.com.keysed.devicekit

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import androidx.activity.ComponentActivity
import androidx.annotation.VisibleForTesting
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Um ponto no mapa. accuracyMeters: raio de incerteza. precise = false quando o usuário deu só a aproximada. */
data class GeoPoint(val latitude: Double, val longitude: Double, val accuracyMeters: Float = 0f, val precise: Boolean = true) {
    /** Distância em metros até outro ponto (sobre a esfera terrestre). */
    fun distanceTo(other: GeoPoint): Float = LocationKit.distanceMeters(this, other)
}

sealed interface LocationResult {
    data class Found(val point: GeoPoint) : LocationResult
    data class PermissionDenied(val permanently: Boolean) : LocationResult
    /** Permissão ok, mas sem sinal (GPS desligado, ambiente fechado…). */
    data object Unavailable : LocationResult
}

/**
 * Localização atual com a permissão já tratada.
 *
 * ```
 * private val location = LocationKit(this)
 * location.current(rationale = "Para achar a praia mais perto") { result -> }
 * ```
 * Declare ACCESS_FINE_LOCATION e ACCESS_COARSE_LOCATION no AndroidManifest.xml.
 */
class LocationKit private constructor(private val host: Host, private val permissions: PermissionKit) {

    constructor(activity: ComponentActivity) : this(Host.of(activity), PermissionKit(activity))
    constructor(fragment: Fragment) : this(Host.of(fragment), PermissionKit(fragment))

    fun current(rationale: String? = null, onResult: (LocationResult) -> Unit) {
        permissions.request(FINE, COARSE, rationale = rationale) { r ->
            when (r) {
                is PermissionResult.Denied -> onResult(LocationResult.PermissionDenied(r.permanently))
                else -> host.owner.lifecycleScope.launch {
                    val ctx = host.activity()
                    val precise = PermissionKit.isGranted(ctx, FINE)
                    val point = runCatching { source(ctx, precise) }.getOrNull()
                    onResult(point?.let { LocationResult.Found(it) } ?: LocationResult.Unavailable)
                }
            }
        }
    }

    companion object {
        const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
        const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION

        /** Para quem já tem a permissão (ex.: num ViewModel): ponto atual ou null. */
        suspend fun currentOrNull(context: Context): GeoPoint? {
            if (!PermissionKit.isGranted(context, FINE) && !PermissionKit.isGranted(context, COARSE)) return null
            return runCatching { source(context, PermissionKit.isGranted(context, FINE)) }.getOrNull()
        }

        fun distanceMeters(a: GeoPoint, b: GeoPoint): Float {
            val out = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, out)
            return out[0]
        }

        /** De onde vem a posição. Trocável em testes: LocationKit.source = { _, _ -> GeoPoint(-23.97, -46.33) } */
        @VisibleForTesting
        var source: suspend (Context, Boolean) -> GeoPoint? = { ctx, precise -> fused(ctx, precise) }

        @SuppressLint("MissingPermission")
        private suspend fun fused(ctx: Context, precise: Boolean): GeoPoint? {
            val priority = if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
            return LocationServices.getFusedLocationProviderClient(ctx).getCurrentLocation(priority, null).await()
                ?.let { GeoPoint(it.latitude, it.longitude, it.accuracy, precise) }
        }
    }
}

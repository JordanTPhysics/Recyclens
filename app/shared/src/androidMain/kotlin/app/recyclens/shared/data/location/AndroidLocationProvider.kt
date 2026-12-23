package app.recyclens.shared.data.location

import android.annotation.SuppressLint
import android.content.Context
import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.LocationProvider
import app.recyclens.shared.domain.permission.AppPermission
import app.recyclens.shared.domain.permission.PermissionController
import app.recyclens.shared.domain.permission.isGranted
import app.recyclens.shared.platform.currentUtcIso
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class AndroidLocationProvider(
    context: Context,
    private val permissionController: PermissionController,
) : LocationProvider {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    override suspend fun currentFix(timeoutMillis: Long): GeoFix? {
        val location =
            if (!permissionController.status(AppPermission.Location).isGranted()) {
                null
            } else {
                val request =
                    CurrentLocationRequest
                        .Builder()
                        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .setDurationMillis(timeoutMillis)
                        .build()
                withTimeoutOrNull(timeoutMillis) {
                    client.getCurrentLocation(request, null).await()
                }
            }
        return location?.let { fix ->
            GeoFix(
                latitude = fix.latitude,
                longitude = fix.longitude,
                accuracyMeters = fix.accuracy.toDouble(),
                capturedAtIso = currentUtcIso(),
            )
        }
    }
}

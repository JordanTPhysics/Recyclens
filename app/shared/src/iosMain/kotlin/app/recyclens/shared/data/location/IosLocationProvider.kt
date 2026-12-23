@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.data.location

import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.LocationProvider
import app.recyclens.shared.domain.permission.AppPermission
import app.recyclens.shared.domain.permission.PermissionController
import app.recyclens.shared.domain.permission.isGranted
import app.recyclens.shared.platform.currentUtcIso
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyNearestTenMeters
import platform.Foundation.NSError
import platform.darwin.NSObject
import kotlin.coroutines.resume

class IosLocationProvider(
    private val permissionController: PermissionController,
) : LocationProvider {
    override suspend fun currentFix(timeoutMillis: Long): GeoFix? {
        if (!permissionController.status(AppPermission.Location).isGranted()) {
            return null
        }
        return withTimeoutOrNull(timeoutMillis) {
            requestSingleFix()
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private suspend fun requestSingleFix(): GeoFix? =
        suspendCancellableCoroutine { continuation ->
            val manager = CLLocationManager()
            manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
            val delegate =
                object : NSObject(), CLLocationManagerDelegateProtocol {
                    override fun locationManager(
                        manager: CLLocationManager,
                        didUpdateLocations: List<*>,
                    ) {
                        val location = didUpdateLocations.lastOrNull() as? CLLocation
                        if (location == null) {
                            continuation.resume(null)
                            return
                        }
                        val coordinate = location.coordinate.useContents { latitude to longitude }
                        continuation.resume(
                            GeoFix(
                                latitude = coordinate.first,
                                longitude = coordinate.second,
                                accuracyMeters = location.horizontalAccuracy,
                                capturedAtIso = currentUtcIso(),
                            ),
                        )
                    }

                    override fun locationManager(
                        manager: CLLocationManager,
                        didFailWithError: NSError,
                    ) {
                        continuation.resume(null)
                    }
                }
            manager.delegate = delegate
            manager.requestLocation()
            continuation.invokeOnCancellation {
                manager.delegate = null
            }
        }
}

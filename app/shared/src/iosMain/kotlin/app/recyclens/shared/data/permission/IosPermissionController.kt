@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.data.permission

import app.recyclens.shared.domain.permission.AppPermission
import app.recyclens.shared.domain.permission.PermissionController
import app.recyclens.shared.domain.permission.PermissionStatus
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVAuthorizationStatusRestricted
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

class IosPermissionController : PermissionController {
    private val locationManager = CLLocationManager()

    override suspend fun status(permission: AppPermission): PermissionStatus =
        when (permission) {
            AppPermission.Camera -> cameraStatus()
            AppPermission.Location -> locationStatus()
            AppPermission.Notifications -> notificationStatus()
        }

    override suspend fun request(permission: AppPermission): PermissionStatus {
        val current = status(permission)
        if (current == PermissionStatus.Granted || current == PermissionStatus.PermanentlyDenied) {
            return current
        }
        return when (permission) {
            AppPermission.Camera -> requestCamera()
            AppPermission.Location -> requestLocation()
            AppPermission.Notifications -> requestNotifications()
        }
    }

    private fun cameraStatus(): PermissionStatus =
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> PermissionStatus.Granted
            AVAuthorizationStatusNotDetermined -> PermissionStatus.NotDetermined
            AVAuthorizationStatusDenied, AVAuthorizationStatusRestricted -> PermissionStatus.PermanentlyDenied
            else -> PermissionStatus.Denied
        }

    private fun locationStatus(): PermissionStatus =
        when (locationManager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedAlways,
            kCLAuthorizationStatusAuthorizedWhenInUse,
            -> PermissionStatus.Granted
            kCLAuthorizationStatusNotDetermined -> PermissionStatus.NotDetermined
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> PermissionStatus.PermanentlyDenied
            else -> PermissionStatus.Denied
        }

    private suspend fun notificationStatus(): PermissionStatus =
        suspendCancellableCoroutine { continuation ->
            UNUserNotificationCenter
                .currentNotificationCenter()
                .getNotificationSettingsWithCompletionHandler { settings ->
                    val status =
                        when (settings?.authorizationStatus) {
                            UNAuthorizationStatusAuthorized,
                            UNAuthorizationStatusProvisional,
                            -> PermissionStatus.Granted
                            UNAuthorizationStatusNotDetermined -> PermissionStatus.NotDetermined
                            UNAuthorizationStatusDenied -> PermissionStatus.PermanentlyDenied
                            else -> PermissionStatus.Denied
                        }
                    dispatch_async(dispatch_get_main_queue()) {
                        continuation.resume(status)
                    }
                }
        }

    private suspend fun requestCamera(): PermissionStatus =
        suspendCancellableCoroutine { continuation ->
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                dispatch_async(dispatch_get_main_queue()) {
                    continuation.resume(
                        if (granted) PermissionStatus.Granted else PermissionStatus.PermanentlyDenied,
                    )
                }
            }
        }

    private suspend fun requestLocation(): PermissionStatus =
        suspendCancellableCoroutine { continuation ->
            val delegate =
                LocationAuthorizationDelegate { status ->
                    continuation.resume(status)
                }
            locationManager.delegate = delegate
            locationManager.requestWhenInUseAuthorization()
            continuation.invokeOnCancellation {
                locationManager.delegate = null
            }
        }

    private suspend fun requestNotifications(): PermissionStatus =
        suspendCancellableCoroutine { continuation ->
            val options =
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
            UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
                options,
            ) { granted, _ ->
                dispatch_async(dispatch_get_main_queue()) {
                    continuation.resume(
                        if (granted) PermissionStatus.Granted else PermissionStatus.PermanentlyDenied,
                    )
                }
            }
        }
}

private class LocationAuthorizationDelegate(
    private val onChange: (PermissionStatus) -> Unit,
) : platform.darwin.NSObject(),
    platform.CoreLocation.CLLocationManagerDelegateProtocol {
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        val status =
            when (manager.authorizationStatus) {
                kCLAuthorizationStatusAuthorizedAlways,
                kCLAuthorizationStatusAuthorizedWhenInUse,
                -> PermissionStatus.Granted
                kCLAuthorizationStatusNotDetermined -> return
                else -> PermissionStatus.PermanentlyDenied
            }
        onChange(status)
    }
}

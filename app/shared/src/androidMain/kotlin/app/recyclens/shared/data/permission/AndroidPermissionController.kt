package app.recyclens.shared.data.permission

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import app.recyclens.shared.domain.permission.AppPermission
import app.recyclens.shared.domain.permission.PermissionController
import app.recyclens.shared.domain.permission.PermissionStatus
import app.recyclens.shared.platform.AndroidRuntime

class AndroidPermissionController : PermissionController {
    private val requested = mutableSetOf<AppPermission>()

    override suspend fun status(permission: AppPermission): PermissionStatus {
        val notificationsAlreadyGranted =
            permission == AppPermission.Notifications &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        return if (notificationsAlreadyGranted) {
            PermissionStatus.Granted
        } else {
            currentRuntimeStatus(permission)
        }
    }

    override suspend fun request(permission: AppPermission): PermissionStatus {
        val current = status(permission)
        val names = permissionNames(permission)
        return when {
            current == PermissionStatus.Granted || current == PermissionStatus.PermanentlyDenied -> current
            names.isEmpty() -> PermissionStatus.Granted
            else -> {
                requested += permission
                AndroidRuntime.requestPermissions(names)
                status(permission)
            }
        }
    }

    private fun currentRuntimeStatus(permission: AppPermission): PermissionStatus {
        val names = permissionNames(permission)
        val host = AndroidRuntime.requireActivity()
        val granted =
            if (permission == AppPermission.Location) {
                names.any { name ->
                    host.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
                }
            } else {
                names.all { name ->
                    host.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
                }
            }
        val canShowRationale = names.any { host.shouldShowRequestPermissionRationale(it) }
        return when {
            granted -> PermissionStatus.Granted
            permission !in requested && !canShowRationale -> PermissionStatus.NotDetermined
            canShowRationale -> PermissionStatus.Denied
            permission in requested -> PermissionStatus.PermanentlyDenied
            else -> PermissionStatus.Denied
        }
    }

    private fun permissionNames(permission: AppPermission): Array<String> =
        when (permission) {
            AppPermission.Camera -> arrayOf(Manifest.permission.CAMERA)
            AppPermission.Location ->
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            AppPermission.Notifications ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    emptyArray()
                }
        }
}

package app.recyclens.shared.domain.permission

enum class AppPermission {
    Camera,
    Location,
    Notifications,
}

enum class PermissionStatus {
    Granted,
    Denied,
    NotDetermined,
    PermanentlyDenied,
}

interface PermissionController {
    suspend fun status(permission: AppPermission): PermissionStatus

    suspend fun request(permission: AppPermission): PermissionStatus
}

fun PermissionStatus.isGranted(): Boolean = this == PermissionStatus.Granted

fun PermissionStatus.canAskAgain(): Boolean = this == PermissionStatus.NotDetermined || this == PermissionStatus.Denied

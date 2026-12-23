package app.recyclens.shared.platform

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred

object AndroidRuntime {
    private var activity: ComponentActivity? = null
    private var permissionLauncher: ActivityResultLauncher<Array<String>>? = null
    private var galleryLauncher: ActivityResultLauncher<PickVisualMediaRequest>? = null
    private var permissionResult: CompletableDeferred<Map<String, Boolean>>? = null
    private var galleryResult: CompletableDeferred<Uri?>? = null

    fun attach(host: ComponentActivity) {
        activity = host
        permissionLauncher =
            host.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                permissionResult?.complete(result)
                permissionResult = null
            }
        galleryLauncher =
            host.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                galleryResult?.complete(uri)
                galleryResult = null
            }
    }

    fun detach(host: ComponentActivity) {
        if (activity === host) {
            activity = null
            permissionLauncher = null
            galleryLauncher = null
            permissionResult?.cancel()
            galleryResult?.cancel()
            permissionResult = null
            galleryResult = null
        }
    }

    fun requireActivity(): ComponentActivity =
        checkNotNull(activity) { "MainActivity is not attached. Open the camera from the running app." }

    suspend fun requestPermissions(permissions: Array<String>): Map<String, Boolean> {
        val host = requireActivity()
        val alreadyGranted =
            permissions.associateWith { permission ->
                host.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        if (alreadyGranted.values.all { it }) {
            return alreadyGranted
        }
        val deferred = CompletableDeferred<Map<String, Boolean>>()
        permissionResult = deferred
        checkNotNull(permissionLauncher) { "Permission launcher is not registered." }.launch(permissions)
        return deferred.await()
    }

    suspend fun pickImage(): Uri? {
        val deferred = CompletableDeferred<Uri?>()
        galleryResult = deferred
        checkNotNull(galleryLauncher) { "Gallery launcher is not registered." }.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
        return deferred.await()
    }
}

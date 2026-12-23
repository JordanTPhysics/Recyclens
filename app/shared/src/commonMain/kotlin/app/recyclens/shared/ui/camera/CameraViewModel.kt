package app.recyclens.shared.ui.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.recyclens.shared.data.api.Scan
import app.recyclens.shared.data.processing.ImageProcessingClient
import app.recyclens.shared.data.processing.ProcessingSubmitResult
import app.recyclens.shared.domain.capture.CameraSession
import app.recyclens.shared.domain.capture.CameraSessionFactory
import app.recyclens.shared.domain.capture.CaptureMode
import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.GalleryPicker
import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.domain.capture.LocationProvider
import app.recyclens.shared.domain.capture.isAccurateEnoughForReport
import app.recyclens.shared.domain.permission.AppPermission
import app.recyclens.shared.domain.permission.PermissionController
import app.recyclens.shared.domain.permission.PermissionStatus
import app.recyclens.shared.domain.permission.canAskAgain
import app.recyclens.shared.domain.permission.isGranted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PermissionPrompt {
    Camera,
    Location,
    Notifications,
}

data class CameraUiState(
    val mode: CaptureMode,
    val cameraPermission: PermissionStatus = PermissionStatus.NotDetermined,
    val locationPermission: PermissionStatus = PermissionStatus.NotDetermined,
    val notificationPermission: PermissionStatus = PermissionStatus.NotDetermined,
    val prompt: PermissionPrompt? = PermissionPrompt.Camera,
    val torchEnabled: Boolean = false,
    val capturing: Boolean = false,
    val previewJpeg: ByteArray? = null,
    val photoSource: ImageSource? = null,
    val capturedAtIso: String? = null,
    val locationFix: GeoFix? = null,
    val locating: Boolean = false,
    val uploadMessage: String? = null,
    val cameraAvailable: Boolean = true,
    val errorMessage: String? = null,
)

sealed interface CameraEvent {
    data object Appear : CameraEvent

    data object AllowPrompt : CameraEvent

    data object SkipPrompt : CameraEvent

    data class SwitchMode(
        val mode: CaptureMode,
    ) : CameraEvent

    data object ToggleTorch : CameraEvent

    data object Shutter : CameraEvent

    data object PickGallery : CameraEvent

    data object Retake : CameraEvent

    data object Submit : CameraEvent
}

class CameraViewModel(
    initialMode: CaptureMode,
    cameraSessionFactory: CameraSessionFactory,
    private val permissionController: PermissionController,
    private val locationProvider: LocationProvider,
    private val galleryPicker: GalleryPicker,
    private val imageProcessor: ImageProcessor,
    private val processingClient: ImageProcessingClient,
) : ViewModel() {
    val session: CameraSession = cameraSessionFactory.create()

    private val mutableState =
        MutableStateFlow(
            CameraUiState(mode = initialMode, cameraAvailable = session.isAvailable),
        )
    val state: StateFlow<CameraUiState> = mutableState.asStateFlow()

    private var askedNotifications = false

    fun onEvent(event: CameraEvent) {
        when (event) {
            CameraEvent.Appear -> refreshPermissions(requestCamera = true)
            CameraEvent.AllowPrompt -> allowCurrentPrompt()
            CameraEvent.SkipPrompt -> skipCurrentPrompt()
            is CameraEvent.SwitchMode -> switchMode(event.mode)
            CameraEvent.ToggleTorch -> toggleTorch()
            CameraEvent.Shutter -> capture()
            CameraEvent.PickGallery -> pickGallery()
            CameraEvent.Retake -> retake()
            CameraEvent.Submit -> submit()
        }
    }

    override fun onCleared() {
        session.close()
        super.onCleared()
    }

    private fun refreshPermissions(requestCamera: Boolean) {
        viewModelScope.launch {
            val camera = permissionController.status(AppPermission.Camera)
            val location = permissionController.status(AppPermission.Location)
            val notifications = permissionController.status(AppPermission.Notifications)
            mutableState.update {
                it.copy(
                    cameraPermission = camera,
                    locationPermission = location,
                    notificationPermission = notifications,
                    prompt =
                        when {
                            !camera.isGranted() -> PermissionPrompt.Camera
                            it.mode == CaptureMode.Report && location == PermissionStatus.NotDetermined ->
                                PermissionPrompt.Location
                            else -> it.prompt.takeIf { prompt -> prompt != PermissionPrompt.Camera }
                        },
                )
            }
            if (requestCamera && camera.canAskAgain() && !camera.isGranted()) {
                mutableState.update { it.copy(prompt = PermissionPrompt.Camera) }
            }
        }
    }

    private fun allowCurrentPrompt() {
        val prompt = mutableState.value.prompt ?: return
        viewModelScope.launch {
            val permission =
                when (prompt) {
                    PermissionPrompt.Camera -> AppPermission.Camera
                    PermissionPrompt.Location -> AppPermission.Location
                    PermissionPrompt.Notifications -> AppPermission.Notifications
                }
            val result = permissionController.request(permission)
            mutableState.update { state ->
                when (permission) {
                    AppPermission.Camera ->
                        state.copy(
                            cameraPermission = result,
                            prompt = nextPromptAfterCamera(state, result),
                        )
                    AppPermission.Location ->
                        state.copy(
                            locationPermission = result,
                            prompt = null,
                        )
                    AppPermission.Notifications ->
                        state.copy(
                            notificationPermission = result,
                            prompt = null,
                        )
                }
            }
            if (permission == AppPermission.Location && result.isGranted()) {
                refreshLocation()
            }
        }
    }

    private fun skipCurrentPrompt() {
        val prompt = mutableState.value.prompt ?: return
        mutableState.update { state ->
            when (prompt) {
                PermissionPrompt.Camera -> state.copy(prompt = null)
                PermissionPrompt.Location -> state.copy(prompt = null)
                PermissionPrompt.Notifications -> state.copy(prompt = null)
            }
        }
        if (prompt == PermissionPrompt.Location) {
            mutableState.update {
                it.copy(
                    uploadMessage =
                        "Location skipped. You can still take the photo; a report needs a GPS fix to submit.",
                )
            }
        }
    }

    private fun nextPromptAfterCamera(
        state: CameraUiState,
        camera: PermissionStatus,
    ): PermissionPrompt? =
        when {
            !camera.isGranted() -> PermissionPrompt.Camera
            state.mode == CaptureMode.Report && state.locationPermission == PermissionStatus.NotDetermined ->
                PermissionPrompt.Location
            else -> null
        }

    private fun switchMode(mode: CaptureMode) {
        mutableState.update { it.copy(mode = mode, errorMessage = null) }
        if (mode == CaptureMode.Report) {
            viewModelScope.launch {
                val location = permissionController.status(AppPermission.Location)
                mutableState.update { it.copy(locationPermission = location) }
                if (location == PermissionStatus.NotDetermined) {
                    mutableState.update { it.copy(prompt = PermissionPrompt.Location) }
                } else if (location.isGranted()) {
                    refreshLocation()
                }
            }
        }
    }

    private fun toggleTorch() {
        val enabled = !mutableState.value.torchEnabled
        session.setTorchEnabled(enabled)
        mutableState.update { it.copy(torchEnabled = enabled) }
    }

    private fun capture() {
        val current = mutableState.value
        if (!current.cameraPermission.isGranted() || current.capturing) {
            mutableState.update { it.copy(prompt = PermissionPrompt.Camera) }
            return
        }
        viewModelScope.launch {
            mutableState.update { it.copy(capturing = true, errorMessage = null) }
            runCatching { session.capture() }
                .onSuccess { photo -> onPhotoReady(photo) }
                .onFailure { error ->
                    mutableState.update {
                        it.copy(capturing = false, errorMessage = error.message ?: "Could not take the photo.")
                    }
                }
        }
    }

    private fun pickGallery() {
        if (mutableState.value.mode == CaptureMode.Report) {
            mutableState.update {
                it.copy(errorMessage = "Report mode uses the camera so the photo matches the place you are standing.")
            }
            return
        }
        viewModelScope.launch {
            val photo = galleryPicker.pickImage() ?: return@launch
            onPhotoReady(photo)
        }
    }

    private suspend fun onPhotoReady(photo: CapturedPhoto) {
        val prepared = imageProcessor.prepareJpeg(photo.bytes)
        mutableState.update {
            it.copy(
                capturing = false,
                previewJpeg = prepared.bytes,
                photoSource = photo.source,
                capturedAtIso = photo.capturedAtIso,
                uploadMessage = null,
            )
        }
        if (mutableState.value.mode == CaptureMode.Report && mutableState.value.locationPermission.isGranted()) {
            refreshLocation()
        }
        maybeAskNotifications()
    }

    private fun maybeAskNotifications() {
        if (askedNotifications) {
            return
        }
        viewModelScope.launch {
            val status = permissionController.status(AppPermission.Notifications)
            mutableState.update { it.copy(notificationPermission = status) }
            if (status == PermissionStatus.NotDetermined) {
                askedNotifications = true
                mutableState.update { it.copy(prompt = PermissionPrompt.Notifications) }
            }
        }
    }

    private fun refreshLocation() {
        viewModelScope.launch {
            mutableState.update { it.copy(locating = true) }
            val fix = locationProvider.currentFix()
            mutableState.update { it.copy(locating = false, locationFix = fix) }
        }
    }

    private fun retake() {
        mutableState.update {
            it.copy(
                previewJpeg = null,
                photoSource = null,
                capturedAtIso = null,
                uploadMessage = null,
                errorMessage = null,
            )
        }
    }

    private fun submit() {
        val current = mutableState.value
        val jpeg = current.previewJpeg ?: return
        val capturedAt = current.capturedAtIso ?: return
        val photo =
            CapturedPhoto(
                bytes = jpeg,
                capturedAtIso = capturedAt,
                source = current.photoSource ?: ImageSource.Camera,
            )
        viewModelScope.launch {
            mutableState.update { it.copy(uploadMessage = "Preparing the upload…") }
            val result =
                if (current.mode == CaptureMode.Scan) {
                    processingClient.submitScan(photo)
                } else {
                    val fix = current.locationFix
                    if (fix == null) {
                        mutableState.update {
                            it.copy(uploadMessage = "A report needs a location fix before it can be uploaded.")
                        }
                        return@launch
                    }
                    if (!fix.isAccurateEnoughForReport()) {
                        mutableState.update {
                            it.copy(
                                uploadMessage =
                                    "GPS accuracy is ${fix.accuracyMeters.toInt()} m. Wait until it is 50 m or better.",
                            )
                        }
                        return@launch
                    }
                    processingClient.submitReport(photo, fix)
                }
            mutableState.update { it.copy(uploadMessage = result.toMessage(current.mode)) }
        }
    }
}

private fun ProcessingSubmitResult<*>.toMessage(mode: CaptureMode): String =
    when (this) {
        is ProcessingSubmitResult.Queued ->
            if (mode == CaptureMode.Scan) {
                val insightName = (value as? Scan)?.insight?.detectedObject?.name
                if (insightName != null) {
                    "Identified: $insightName"
                } else {
                    "Scan complete."
                }
            } else {
                "Report queued for processing."
            }
        is ProcessingSubmitResult.ApiUnavailable ->
            "Photo is ready. $reason"
        is ProcessingSubmitResult.Rejected -> reason
    }

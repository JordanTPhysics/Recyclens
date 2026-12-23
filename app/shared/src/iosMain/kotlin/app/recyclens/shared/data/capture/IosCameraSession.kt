@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.data.capture

import app.recyclens.shared.domain.capture.CameraSession
import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.platform.currentUtcIso
import app.recyclens.shared.platform.toByteArray
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.hasTorch
import platform.AVFoundation.torchMode
import platform.Foundation.NSError
import platform.QuartzCore.CATransaction
import platform.QuartzCore.kCATransactionDisableActions
import platform.UIKit.UIView
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosCameraSession : CameraSession {
    private val session = AVCaptureSession()
    private val photoOutput = AVCapturePhotoOutput()
    private var device: AVCaptureDevice? = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var configured = false
    private var captureDelegate: PhotoCaptureDelegate? = null

    override val isAvailable: Boolean = device != null

    @OptIn(ExperimentalForeignApi::class)
    fun attachPreview(view: UIView) {
        configureIfNeeded()
        val layer = previewLayer ?: AVCaptureVideoPreviewLayer(session = session).also { previewLayer = it }
        layer.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.frame = view.bounds
        view.layer.addSublayer(layer)
        start()
    }

    @OptIn(ExperimentalForeignApi::class)
    fun layoutPreview(view: UIView) {
        CATransaction.begin()
        CATransaction.setValue(true, kCATransactionDisableActions)
        previewLayer?.frame = view.bounds
        CATransaction.commit()
    }

    override suspend fun capture(): CapturedPhoto {
        configureIfNeeded()
        val photo =
            suspendCancellableCoroutine { continuation ->
                val delegate =
                    PhotoCaptureDelegate(
                        onPhoto = { data -> continuation.resume(data) },
                        onError = { error -> continuation.resumeWithException(error) },
                    )
                captureDelegate = delegate
                photoOutput.capturePhotoWithSettings(AVCapturePhotoSettings.photoSettings(), delegate)
            }
        return CapturedPhoto(
            bytes = photo,
            capturedAtIso = currentUtcIso(),
            source = ImageSource.Camera,
        )
    }

    override fun setTorchEnabled(enabled: Boolean) {
        val camera = device ?: return
        if (!camera.hasTorch) {
            return
        }
        camera.lockForConfiguration(null)
        camera.torchMode = if (enabled) AVCaptureTorchModeOn else AVCaptureTorchModeOff
        camera.unlockForConfiguration()
    }

    override fun close() {
        setTorchEnabled(false)
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            if (session.isRunning()) {
                session.stopRunning()
            }
        }
    }

    private fun configureIfNeeded() {
        if (configured) {
            return
        }
        val camera = device ?: return
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        val input = AVCaptureDeviceInput.deviceInputWithDevice(camera, null)
        if (input != null && session.canAddInput(input)) {
            session.addInput(input)
        }
        if (session.canAddOutput(photoOutput)) {
            session.addOutput(photoOutput)
        }
        session.commitConfiguration()
        configured = true
    }

    private fun start() {
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            if (!session.isRunning()) {
                session.startRunning()
            }
        }
    }
}

private class PhotoCaptureDelegate(
    private val onPhoto: (ByteArray) -> Unit,
    private val onError: (Throwable) -> Unit,
) : NSObject(),
    AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(
        output: AVCapturePhotoOutput,
        didFinishProcessingPhoto: AVCapturePhoto,
        error: NSError?,
    ) {
        dispatch_async(dispatch_get_main_queue()) {
            if (error != null) {
                onError(IllegalStateException(error.localizedDescription))
                return@dispatch_async
            }
            val data = didFinishProcessingPhoto.fileDataRepresentation()
            if (data == null) {
                onError(IllegalStateException("The camera did not return image data."))
            } else {
                onPhoto(data.toByteArray())
            }
        }
    }
}

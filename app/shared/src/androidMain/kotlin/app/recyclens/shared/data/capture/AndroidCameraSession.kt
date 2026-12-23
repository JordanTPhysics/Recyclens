package app.recyclens.shared.data.capture

import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import app.recyclens.shared.domain.capture.CameraSession
import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.platform.currentUtcIso
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidCameraSession(
    private val context: Context,
) : CameraSession {
    private val mainExecutor: Executor = context.mainExecutor
    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var torchEnabled: Boolean = false

    override val isAvailable: Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
    ) {
        val provider = ProcessCameraProvider.getInstance(context).await(context)
        cameraProvider = provider
        val preview =
            Preview.Builder().build().also { useCase ->
                useCase.surfaceProvider = previewView.surfaceProvider
            }
        val capture =
            ImageCapture
                .Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
        imageCapture = capture
        provider.unbindAll()
        camera =
            provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                capture,
            )
        camera?.cameraControl?.enableTorch(torchEnabled)
    }

    override suspend fun capture(): CapturedPhoto {
        val capture = checkNotNull(imageCapture) { "Camera preview is not ready." }
        val bytes =
            suspendCancellableCoroutine { continuation ->
                capture.takePicture(
                    mainExecutor,
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            try {
                                continuation.resume(image.toJpegBytes())
                            } finally {
                                image.close()
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            continuation.resumeWithException(exception)
                        }
                    },
                )
            }
        return CapturedPhoto(
            bytes = bytes,
            capturedAtIso = currentUtcIso(),
            source = ImageSource.Camera,
        )
    }

    override fun setTorchEnabled(enabled: Boolean) {
        torchEnabled = enabled
        camera?.cameraControl?.enableTorch(enabled)
    }

    override fun close() {
        cameraProvider?.unbindAll()
        camera = null
        imageCapture = null
    }
}

private fun ImageProxy.toJpegBytes(): ByteArray {
    val buffer = planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return bytes
}

private suspend fun com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider>.await(
    context: Context,
): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        addListener(
            {
                try {
                    continuation.resume(get())
                } catch (error: java.util.concurrent.ExecutionException) {
                    continuation.resumeWithException(error.cause ?: error)
                } catch (error: InterruptedException) {
                    continuation.resumeWithException(error)
                }
            },
            context.mainExecutor,
        )
    }

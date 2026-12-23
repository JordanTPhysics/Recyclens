@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.data.capture

import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.GalleryPicker
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.platform.currentUtcIso
import app.recyclens.shared.platform.iosRootViewController
import app.recyclens.shared.platform.toByteArray
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSItemProvider
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

class IosGalleryPicker : GalleryPicker {
    override suspend fun pickImage(): CapturedPhoto? =
        suspendCancellableCoroutine { continuation ->
            val host = iosRootViewController()
            if (host == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            val configuration = PHPickerConfiguration()
            configuration.filter = PHPickerFilter.imagesFilter
            configuration.selectionLimit = 1
            val picker = PHPickerViewController(configuration)
            val delegate =
                object : NSObject(), PHPickerViewControllerDelegateProtocol {
                    override fun picker(
                        picker: PHPickerViewController,
                        didFinishPicking: List<*>,
                    ) {
                        picker.dismissViewControllerAnimated(true, null)
                        val result = didFinishPicking.firstOrNull() as? PHPickerResult
                        val provider = result?.itemProvider
                        if (provider == null) {
                            continuation.resume(null)
                            return
                        }
                        loadImage(provider) { bytes ->
                            continuation.resume(
                                bytes?.let {
                                    CapturedPhoto(
                                        bytes = it,
                                        capturedAtIso = currentUtcIso(),
                                        source = ImageSource.Gallery,
                                    )
                                },
                            )
                        }
                    }
                }
            picker.delegate = delegate
            host.presentViewController(picker, true, null)
            continuation.invokeOnCancellation {
                picker.dismissViewControllerAnimated(true, null)
            }
        }

    private fun loadImage(
        provider: NSItemProvider,
        onLoaded: (ByteArray?) -> Unit,
    ) {
        provider.loadDataRepresentationForTypeIdentifier(UTTypeImage.identifier) { data, _ ->
            dispatch_async(dispatch_get_main_queue()) {
                onLoaded(data?.toByteArray())
            }
        }
    }
}

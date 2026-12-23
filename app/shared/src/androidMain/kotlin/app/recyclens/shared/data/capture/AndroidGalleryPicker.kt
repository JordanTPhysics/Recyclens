package app.recyclens.shared.data.capture

import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.GalleryPicker
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.platform.AndroidRuntime
import app.recyclens.shared.platform.currentUtcIso

class AndroidGalleryPicker : GalleryPicker {
    override suspend fun pickImage(): CapturedPhoto? {
        val uri = AndroidRuntime.pickImage()
        val bytes =
            uri?.let { picked ->
                AndroidRuntime.requireActivity().contentResolver.openInputStream(picked)?.use { input ->
                    input.readBytes()
                }
            }
        return bytes?.let { imageBytes ->
            CapturedPhoto(
                bytes = imageBytes,
                capturedAtIso = currentUtcIso(),
                source = ImageSource.Gallery,
            )
        }
    }
}

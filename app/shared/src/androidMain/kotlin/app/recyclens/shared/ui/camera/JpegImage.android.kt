package app.recyclens.shared.ui.camera

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

actual fun decodeJpeg(bytes: ByteArray): ImageBitmap {
    val bitmap =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("Could not decode JPEG.")
    return bitmap.asImageBitmap()
}

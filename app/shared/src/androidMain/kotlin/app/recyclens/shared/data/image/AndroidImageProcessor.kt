package app.recyclens.shared.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.JPEG_MIN_QUALITY
import app.recyclens.shared.domain.capture.JPEG_QUALITY_STEP
import app.recyclens.shared.domain.capture.JPEG_START_QUALITY
import app.recyclens.shared.domain.capture.MAX_JPEG_BYTES
import app.recyclens.shared.domain.capture.PreparedJpeg
import app.recyclens.shared.domain.capture.TARGET_LONG_EDGE_PX
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

class AndroidImageProcessor : ImageProcessor {
    override fun prepareJpeg(source: ByteArray): PreparedJpeg {
        val decoded =
            BitmapFactory.decodeByteArray(source, 0, source.size)
                ?: error("Could not decode the photo.")
        val rotated = rotateIfNeeded(decoded, source)
        val scaled = scaleToLongEdge(rotated, TARGET_LONG_EDGE_PX)
        val bytes = compressUnderLimit(scaled)
        val prepared = PreparedJpeg(bytes = bytes, width = scaled.width, height = scaled.height)
        if (scaled !== rotated) {
            scaled.recycle()
        }
        if (rotated !== decoded) {
            rotated.recycle()
        }
        decoded.recycle()
        return prepared
    }

    private fun rotateIfNeeded(
        bitmap: Bitmap,
        source: ByteArray,
    ): Bitmap {
        val orientation =
            runCatching {
                ExifInterface(ByteArrayInputStream(source)).rotationDegrees
            }.getOrDefault(0)
        if (orientation == 0) {
            return bitmap
        }
        val matrix = Matrix().apply { postRotate(orientation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToLongEdge(
        bitmap: Bitmap,
        maxLongEdge: Int,
    ): Bitmap {
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= maxLongEdge) {
            return bitmap
        }
        val scale = maxLongEdge.toFloat() / longEdge.toFloat()
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun compressUnderLimit(bitmap: Bitmap): ByteArray {
        var quality = JPEG_START_QUALITY
        var bytes = compress(bitmap, quality)
        while (bytes.size > MAX_JPEG_BYTES && quality > JPEG_MIN_QUALITY) {
            quality -= JPEG_QUALITY_STEP
            bytes = compress(bitmap, quality)
        }
        return bytes
    }

    private fun compress(
        bitmap: Bitmap,
        quality: Int,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        return output.toByteArray()
    }
}

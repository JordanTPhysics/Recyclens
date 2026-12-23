@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.data.image

import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.JPEG_MIN_QUALITY
import app.recyclens.shared.domain.capture.JPEG_QUALITY_SCALE
import app.recyclens.shared.domain.capture.JPEG_QUALITY_STEP
import app.recyclens.shared.domain.capture.JPEG_START_QUALITY
import app.recyclens.shared.domain.capture.MAX_JPEG_BYTES
import app.recyclens.shared.domain.capture.PreparedJpeg
import app.recyclens.shared.domain.capture.TARGET_LONG_EDGE_PX
import app.recyclens.shared.platform.toByteArray
import app.recyclens.shared.platform.toNSData
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import kotlin.math.max
import kotlin.math.roundToInt

class IosImageProcessor : ImageProcessor {
    @OptIn(ExperimentalForeignApi::class)
    override fun prepareJpeg(source: ByteArray): PreparedJpeg {
        val image = UIImage.imageWithData(source.toNSData()) ?: error("Could not decode the photo.")
        val scaled = scaleToLongEdge(image, TARGET_LONG_EDGE_PX)
        var quality = JPEG_START_QUALITY / JPEG_QUALITY_SCALE
        var data = UIImageJPEGRepresentation(scaled, quality) ?: error("Could not encode JPEG.")
        while (data.length.toInt() > MAX_JPEG_BYTES && quality > JPEG_MIN_QUALITY / JPEG_QUALITY_SCALE) {
            quality -= JPEG_QUALITY_STEP / JPEG_QUALITY_SCALE
            data = UIImageJPEGRepresentation(scaled, quality) ?: error("Could not encode JPEG.")
        }
        val size = scaled.size.useContents { width.roundToInt() to height.roundToInt() }
        return PreparedJpeg(
            bytes = data.toByteArray(),
            width = size.first,
            height = size.second,
        )
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun scaleToLongEdge(
        image: UIImage,
        maxLongEdge: Int,
    ): UIImage {
        val (width, height) = image.size.useContents { width to height }
        val longEdge = max(width, height)
        if (longEdge <= maxLongEdge) {
            return image
        }
        val scale = maxLongEdge / longEdge
        val targetWidth = width * scale
        val targetHeight = height * scale
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(targetWidth, targetHeight), true, 1.0)
        image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight))
        val scaled = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        return scaled ?: image
    }
}

package app.recyclens.shared.domain.capture

enum class CaptureMode {
    Scan,
    Report,
}

enum class ImageSource {
    Camera,
    Gallery,
}

class CapturedPhoto(
    val bytes: ByteArray,
    val capturedAtIso: String,
    val source: ImageSource,
)

data class PreparedJpeg(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PreparedJpeg) return false
        return width == other.width && height == other.height && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        return result
    }
}

data class GeoFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val capturedAtIso: String,
)

const val MAX_JPEG_BYTES = 5 * 1024 * 1024
const val TARGET_LONG_EDGE_PX = 1600
const val MAX_REPORT_ACCURACY_METERS = 50.0
const val LOCATION_TIMEOUT_MS = 15_000L
const val JPEG_START_QUALITY = 85
const val JPEG_MIN_QUALITY = 55
const val JPEG_QUALITY_STEP = 10
const val JPEG_QUALITY_SCALE = 100.0
const val JPEG_MARKER = 0xFF
const val JPEG_SOI = 0xD8
const val JPEG_HEADER_SIZE = 3

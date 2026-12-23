package app.recyclens.shared.domain.capture

fun interface UtcClock {
    fun nowIso(): String
}

fun interface IdGenerator {
    fun nextId(): String
}

fun interface ImageProcessor {
    fun prepareJpeg(source: ByteArray): PreparedJpeg
}

interface CameraSession {
    val isAvailable: Boolean

    suspend fun capture(): CapturedPhoto

    fun setTorchEnabled(enabled: Boolean)

    fun close()
}

fun interface CameraSessionFactory {
    fun create(): CameraSession
}

interface GalleryPicker {
    suspend fun pickImage(): CapturedPhoto?
}

interface LocationProvider {
    suspend fun currentFix(timeoutMillis: Long = LOCATION_TIMEOUT_MS): GeoFix?
}

fun ByteArray.looksLikeJpeg(): Boolean =
    size >= JPEG_HEADER_SIZE &&
        this[0] == JPEG_MARKER.toByte() &&
        this[1] == JPEG_SOI.toByte() &&
        this[2] == JPEG_MARKER.toByte()

fun GeoFix.isAccurateEnoughForReport(): Boolean = accuracyMeters in 0.0..MAX_REPORT_ACCURACY_METERS

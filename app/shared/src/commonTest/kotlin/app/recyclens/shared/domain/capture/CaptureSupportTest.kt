package app.recyclens.shared.domain.capture

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaptureSupportTest {
    @Test
    fun jpegMagicBytesAreDetected() {
        assertTrue(
            byteArrayOf(JPEG_MARKER.toByte(), JPEG_SOI.toByte(), JPEG_MARKER.toByte(), 0x00).looksLikeJpeg(),
        )
        assertFalse(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).looksLikeJpeg())
    }

    @Test
    fun reportAccuracyGateUsesFiftyMetres() {
        val good =
            GeoFix(
                latitude = 51.5,
                longitude = -0.1,
                accuracyMeters = 50.0,
                capturedAtIso = "2026-12-22T19:00:00Z",
            )
        val poor = good.copy(accuracyMeters = 50.1)
        assertTrue(good.isAccurateEnoughForReport())
        assertFalse(poor.isAccurateEnoughForReport())
    }
}

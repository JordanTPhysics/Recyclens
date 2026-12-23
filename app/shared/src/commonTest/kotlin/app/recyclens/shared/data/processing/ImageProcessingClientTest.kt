package app.recyclens.shared.data.processing

import app.recyclens.shared.data.api.RecyclensApi
import app.recyclens.shared.data.api.Scan
import app.recyclens.shared.data.api.createRecyclensHttpClient
import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.IdGenerator
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.ImageSource
import app.recyclens.shared.domain.capture.JPEG_MARKER
import app.recyclens.shared.domain.capture.JPEG_SOI
import app.recyclens.shared.domain.capture.PreparedJpeg
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ImageProcessingClientTest {
    private val jpeg = byteArrayOf(JPEG_MARKER.toByte(), JPEG_SOI.toByte(), JPEG_MARKER.toByte(), 0x11)
    private val photo =
        CapturedPhoto(
            bytes = jpeg,
            capturedAtIso = "2026-12-22T19:00:00Z",
            source = ImageSource.Camera,
        )
    private val processor =
        ImageProcessor { source ->
            PreparedJpeg(bytes = source, width = 100, height = 80)
        }

    @Test
    fun submitScanQueuesWhenApiAcceptsUpload() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content =
                            """
                            {"id":"scan-1","status":"complete","saved":false,
                            "created_at":"2026-12-22T19:00:00Z","updated_at":"2026-12-22T19:00:00Z",
                            "insight":{"schema_version":1,
                            "object":{"name":"Wooden dining chair","category":"furniture",
                            "confidence":0.86,"alternatives":[]},
                            "condition":{"grade":"good","summary":"Solid.","visible_defects":[]},
                            "current_purpose":"Seating.","materials":[],
                            "value":{"currency":"GBP","resale_low":15,"resale_high":40,
                            "scrap_value":0,"basis":"Used chairs.","confidence":"low"},
                            "options":[],"safety_flags":[],
                            "disclaimers":["Value is an estimate, not a valuation."]}}
                            """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = processingClient(engine)

            val result = client.submitScan(photo)

            val queued = assertIs<ProcessingSubmitResult.Queued<*>>(result)
            assertEquals("scan-1", (queued.value as Scan).id)
        }

    @Test
    fun submitScanTreatsMissingApiAsUnavailable() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content = "not found",
                        status = HttpStatusCode.NotFound,
                        headers = headersOf(HttpHeaders.ContentType, "text/plain"),
                    )
                }
            val client = processingClient(engine)

            val result = client.submitScan(photo)

            assertIs<ProcessingSubmitResult.ApiUnavailable>(result)
        }

    @Test
    fun submitReportRejectsPoorGpsWithoutCallingApi() =
        runTest {
            var called = false
            val engine =
                MockEngine {
                    called = true
                    respond(content = "{}", status = HttpStatusCode.Accepted)
                }
            val client = processingClient(engine)

            val result =
                client.submitReport(
                    photo = photo,
                    fix =
                        GeoFix(
                            latitude = 51.5,
                            longitude = -0.12,
                            accuracyMeters = 80.0,
                            capturedAtIso = "2026-12-22T19:00:00Z",
                        ),
                )

            val rejected = assertIs<ProcessingSubmitResult.Rejected>(result)
            assertEquals("report_location_inaccurate", rejected.code)
            assertEquals(false, called)
        }

    private fun processingClient(engine: MockEngine): ImageProcessingClient =
        ImageProcessingClient(
            api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine))),
            imageProcessor = processor,
            idGenerator = IdGenerator { "test-idempotency-key" },
        )
}

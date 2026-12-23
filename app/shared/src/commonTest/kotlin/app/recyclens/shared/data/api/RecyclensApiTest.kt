package app.recyclens.shared.data.api

import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.JPEG_MARKER
import app.recyclens.shared.domain.capture.JPEG_SOI
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RecyclensApiTest {
    @Test
    fun healthReadsStatusFromActuator() =
        runTest {
            val engine =
                MockEngine { request ->
                    assertEquals("/actuator/health", request.url.encodedPath)
                    assertEquals(APP_VERSION, request.headers["X-App-Version"])
                    respond(
                        content = """{"status":"UP"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine)))

            val health = api.health()

            assertEquals("UP", health.status)
        }

    @Test
    fun createScanSendsMultipartJpegAndIdempotencyKey() =
        runTest {
            val jpeg = jpegFixture()
            val engine =
                MockEngine { request ->
                    assertEquals(HttpMethod.Post, request.method)
                    assertEquals("/v1/scans", request.url.encodedPath)
                    assertEquals(APP_VERSION, request.headers["X-App-Version"])
                    assertEquals("scan-key-1", request.headers["Idempotency-Key"])
                    assertEquals("en-GB", request.headers[HttpHeaders.AcceptLanguage])
                    assertTrue(
                        request.body.contentType
                            .toString()
                            .startsWith("multipart/form-data"),
                    )
                    respond(
                        content = completeScanJson,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine)))

            val scan = api.createScan(imageJpeg = jpeg, hint = "bike pump", idempotencyKey = "scan-key-1")

            assertEquals("complete", scan.status)
            assertEquals("0193a6f4-3b7e-7c2a-9d41-5f0e2b8c1a77", scan.id)
            assertEquals("Wooden dining chair", scan.insight?.detectedObject?.name)
        }

    @Test
    fun getScanReadsCompleteInsight() =
        runTest {
            val engine =
                MockEngine { request ->
                    assertEquals("/v1/scans/0193a6f4-3b7e-7c2a-9d41-5f0e2b8c1a77", request.url.encodedPath)
                    respond(
                        content = completeScanJson,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine)))

            val scan = api.getScan("0193a6f4-3b7e-7c2a-9d41-5f0e2b8c1a77")

            assertEquals("complete", scan.status)
            assertEquals("Wooden dining chair", scan.insight?.detectedObject?.name)
        }

    @Test
    fun createReportSendsLocationFields() =
        runTest {
            val jpeg = jpegFixture()
            val engine =
                MockEngine { request ->
                    assertEquals("/v1/reports", request.url.encodedPath)
                    assertEquals("report-key-1", request.headers["Idempotency-Key"])
                    assertTrue(
                        request.body.contentType
                            .toString()
                            .startsWith("multipart/form-data"),
                    )
                    respond(
                        content = pendingReportJson,
                        status = HttpStatusCode.Accepted,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine)))

            val report =
                api.createReport(
                    imageJpeg = jpeg,
                    fix =
                        GeoFix(
                            latitude = 51.5074,
                            longitude = -0.1278,
                            accuracyMeters = 12.0,
                            capturedAtIso = "2026-12-22T19:00:00Z",
                        ),
                    capturedAtIso = "2026-12-22T19:00:00Z",
                    note = "bags by the alley",
                    idempotencyKey = "report-key-1",
                )

            assertEquals("pending_moderation", report.status)
            assertEquals(51.5074, report.location.lat)
        }

    @Test
    fun createScanMapsProblemDetails() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content =
                            """
                            {"type":"/problems/unauthenticated","title":"Authentication required",
                            "status":401,"code":"unauthenticated"}
                            """.trimIndent(),
                        status = HttpStatusCode.Unauthorized,
                        headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                    )
                }
            val api = RecyclensApi(createRecyclensHttpClient(HttpClient(engine)))

            val error =
                assertFailsWith<ApiException> {
                    api.createScan(
                        imageJpeg = jpegFixture(),
                        idempotencyKey = "scan-key-2",
                    )
                }

            assertEquals(401, error.status)
            assertEquals("unauthenticated", error.problem?.code)
        }
}

private fun jpegFixture(): ByteArray = byteArrayOf(JPEG_MARKER.toByte(), JPEG_SOI.toByte(), JPEG_MARKER.toByte(), 0x01)

private val completeScanJson =
    """
    {
      "id": "0193a6f4-3b7e-7c2a-9d41-5f0e2b8c1a77",
      "status": "complete",
      "saved": true,
      "created_at": "2026-12-06T16:25:00.000Z",
      "updated_at": "2026-12-06T16:25:06.480Z",
      "insight": {
        "schema_version": 1,
        "object": {
          "name": "Wooden dining chair",
          "category": "furniture",
          "confidence": 0.86,
          "alternatives": ["Kitchen chair"]
        },
        "condition": {
          "grade": "repairable",
          "summary": "Loose rear leg joint, surface scratches.",
          "visible_defects": ["loose joint"]
        },
        "current_purpose": "Seating at a dining table.",
        "materials": [],
        "value": {
          "currency": "GBP",
          "resale_low": 15,
          "resale_high": 40,
          "scrap_value": 0,
          "basis": "Comparable used chairs.",
          "confidence": "low"
        },
        "options": [],
        "safety_flags": [],
        "disclaimers": ["Value is an estimate, not a valuation."]
      }
    }
    """.trimIndent()

private val pendingReportJson =
    """
    {
      "id": "0193a700-1c2d-7e3f-8a4b-6c5d7e8f9a0b",
      "status": "pending_moderation",
      "location": { "lat": 51.5074, "lng": -0.1278 },
      "first_seen_at": "2026-12-06T09:12:00.000Z",
      "last_confirmed_at": "2026-12-06T09:12:00.000Z",
      "confirmations": { "still_there": 0, "cleared": 0 },
      "own": true
    }
    """.trimIndent()

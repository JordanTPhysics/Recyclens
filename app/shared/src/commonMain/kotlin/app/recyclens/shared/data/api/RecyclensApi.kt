package app.recyclens.shared.data.api

import app.recyclens.shared.domain.capture.GeoFix
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.timeout
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val APP_VERSION = "0.1.0"
const val DEFAULT_API_BASE_URL = "http://localhost:8080"
private const val REQUEST_TIMEOUT_MS = 15_000L
private const val UPLOAD_TIMEOUT_MS = 30_000L
private const val SCAN_TIMEOUT_MS = 45_000L
private const val CONNECT_TIMEOUT_MS = 10_000L

@Serializable
data class Health(
    val status: String,
)

class RecyclensApi(
    private val client: HttpClient,
    private val baseUrl: String = DEFAULT_API_BASE_URL,
    private val accessTokenProvider: AccessTokenProvider = AccessTokenProvider { null },
    private val json: Json = defaultApiJson(),
) {
    suspend fun health(): Health {
        val response = client.get("$baseUrl/actuator/health")
        return response.requireBody()
    }

    suspend fun createScan(
        imageJpeg: ByteArray,
        hint: String? = null,
        idempotencyKey: String,
        acceptLanguage: String = "en-GB",
    ): Scan {
        val response =
            client.submitFormWithBinaryData(
                url = "$baseUrl/v1/scans",
                formData =
                    formData {
                        append(
                            key = "image",
                            value = imageJpeg,
                            headers =
                                Headers.build {
                                    append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
                                    append(HttpHeaders.ContentDisposition, "filename=\"scan.jpg\"")
                                },
                        )
                        if (!hint.isNullOrBlank()) {
                            append("hint", hint)
                        }
                    },
            ) {
                applyUploadHeaders(idempotencyKey)
                header(HttpHeaders.AcceptLanguage, acceptLanguage)
                timeout {
                    requestTimeoutMillis = SCAN_TIMEOUT_MS
                }
            }
        return response.requireBody()
    }

    suspend fun getScan(scanId: String): Scan {
        val response = client.get("$baseUrl/v1/scans/$scanId") { applyAuthHeaders() }
        return response.requireBody()
    }

    suspend fun createReport(
        imageJpeg: ByteArray,
        fix: GeoFix,
        capturedAtIso: String,
        note: String? = null,
        idempotencyKey: String,
    ): Report {
        val response =
            client.submitFormWithBinaryData(
                url = "$baseUrl/v1/reports",
                formData =
                    formData {
                        append(
                            key = "image",
                            value = imageJpeg,
                            headers =
                                Headers.build {
                                    append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
                                    append(HttpHeaders.ContentDisposition, "filename=\"report.jpg\"")
                                },
                        )
                        append("lat", fix.latitude.toString())
                        append("lng", fix.longitude.toString())
                        append("accuracy_m", fix.accuracyMeters.toString())
                        append("captured_at", capturedAtIso)
                        if (!note.isNullOrBlank()) {
                            append("note", note)
                        }
                    },
            ) {
                applyUploadHeaders(idempotencyKey)
                timeoutForUpload()
            }
        return response.requireBody()
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyAuthHeaders() {
        accessTokenProvider.accessToken()?.let { token ->
            header(HttpHeaders.Authorization, "Bearer $token")
        }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyUploadHeaders(idempotencyKey: String) {
        applyAuthHeaders()
        header("Idempotency-Key", idempotencyKey)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.timeoutForUpload() {
        timeout {
            requestTimeoutMillis = UPLOAD_TIMEOUT_MS
        }
    }

    private suspend inline fun <reified T> HttpResponse.requireBody(): T {
        if (status.isSuccess()) {
            return body()
        }
        val problem = parseProblem(json, bodyAsText())
        throw ApiException(
            status = status.value,
            problem = problem,
            message = problem?.detail ?: problem?.title ?: "Request failed with HTTP ${status.value}",
        )
    }
}

fun defaultApiJson(): Json =
    Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

fun parseProblem(
    json: Json,
    body: String,
): Problem? = runCatching { json.decodeFromString(Problem.serializer(), body) }.getOrNull()

fun createRecyclensHttpClient(client: HttpClient = HttpClient()): HttpClient {
    val json = defaultApiJson()
    return client.config {
        expectSuccess = false
        install(ContentNegotiation) {
            json(json)
            json(json, ContentType("application", "problem+json"))
        }
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT_MS
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
        }
        install(Logging) {
            level = LogLevel.INFO
            sanitizeHeader { header -> header == HttpHeaders.Authorization }
        }
        defaultRequest {
            header("X-App-Version", APP_VERSION)
        }
    }
}

package app.recyclens.shared.data.processing

import app.recyclens.shared.data.api.ApiException
import app.recyclens.shared.data.api.RecyclensApi
import app.recyclens.shared.data.api.Report
import app.recyclens.shared.data.api.Scan
import app.recyclens.shared.domain.capture.CapturedPhoto
import app.recyclens.shared.domain.capture.GeoFix
import app.recyclens.shared.domain.capture.IdGenerator
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.MAX_JPEG_BYTES
import app.recyclens.shared.domain.capture.isAccurateEnoughForReport
import app.recyclens.shared.domain.capture.looksLikeJpeg
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.delay

sealed class ProcessingSubmitResult<out T> {
    data class Queued<T>(
        val value: T,
    ) : ProcessingSubmitResult<T>()

    data class ApiUnavailable(
        val reason: String,
    ) : ProcessingSubmitResult<Nothing>()

    data class Rejected(
        val reason: String,
        val code: String? = null,
    ) : ProcessingSubmitResult<Nothing>()
}

class ImageProcessingClient(
    private val api: RecyclensApi,
    private val imageProcessor: ImageProcessor,
    private val idGenerator: IdGenerator,
) {
    suspend fun submitScan(
        photo: CapturedPhoto,
        hint: String? = null,
    ): ProcessingSubmitResult<Scan> {
        val jpeg =
            prepareUpload(photo.bytes)
                ?: return ProcessingSubmitResult.Rejected("The photo could not be prepared as a JPEG.")
        return runUpload {
            api.createScan(
                imageJpeg = jpeg,
                hint = hint,
                idempotencyKey = idGenerator.nextId(),
            )
        }
    }

    suspend fun pollScan(
        scanId: String,
        maxAttempts: Int = 20,
    ): Scan {
        var delayMs = POLL_START_DELAY_MS
        repeat(maxAttempts) { attempt ->
            val scan = api.getScan(scanId)
            if (scan.status == "complete" || scan.status == "failed") {
                return scan
            }
            if (attempt < maxAttempts - 1) {
                delay(delayMs)
                delayMs = (delayMs + POLL_BACKOFF_STEP_MS).coerceAtMost(POLL_MAX_DELAY_MS)
            }
        }
        return api.getScan(scanId)
    }

    suspend fun submitReport(
        photo: CapturedPhoto,
        fix: GeoFix,
        note: String? = null,
    ): ProcessingSubmitResult<Report> {
        val jpeg = prepareUpload(photo.bytes)
        return when {
            !fix.isAccurateEnoughForReport() ->
                ProcessingSubmitResult.Rejected(
                    reason = "GPS accuracy is ${fix.accuracyMeters.toInt()} m. Reports need 50 m or better.",
                    code = "report_location_inaccurate",
                )
            jpeg == null -> ProcessingSubmitResult.Rejected("The photo could not be prepared as a JPEG.")
            else ->
                runUpload {
                    api.createReport(
                        imageJpeg = jpeg,
                        fix = fix,
                        capturedAtIso = photo.capturedAtIso,
                        note = note,
                        idempotencyKey = idGenerator.nextId(),
                    )
                }
        }
    }

    private fun prepareUpload(source: ByteArray): ByteArray? {
        val prepared = imageProcessor.prepareJpeg(source)
        if (!prepared.bytes.looksLikeJpeg() || prepared.bytes.size > MAX_JPEG_BYTES) {
            return null
        }
        return prepared.bytes
    }

    private suspend fun <T> runUpload(block: suspend () -> T): ProcessingSubmitResult<T> =
        try {
            ProcessingSubmitResult.Queued(block())
        } catch (error: ApiException) {
            if (error.status.isApiUnavailable()) {
                ProcessingSubmitResult.ApiUnavailable(
                    error.problem?.detail ?: "The processing API is not available yet.",
                )
            } else {
                ProcessingSubmitResult.Rejected(
                    reason = error.problem?.detail ?: error.message,
                    code = error.problem?.code,
                )
            }
        } catch (_: HttpRequestTimeoutException) {
            ProcessingSubmitResult.ApiUnavailable("The processing API timed out.")
        } catch (_: ConnectTimeoutException) {
            ProcessingSubmitResult.ApiUnavailable("The processing API could not be reached.")
        } catch (_: SocketTimeoutException) {
            ProcessingSubmitResult.ApiUnavailable("The processing API could not be reached.")
        } catch (_: Exception) {
            ProcessingSubmitResult.ApiUnavailable("The processing API is not available yet.")
        }
}

private const val POLL_START_DELAY_MS = 1_000L
private const val POLL_BACKOFF_STEP_MS = 1_000L
private const val POLL_MAX_DELAY_MS = 5_000L
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_NOT_FOUND = 404
private const val HTTP_NOT_IMPLEMENTED = 501
private const val HTTP_SERVER_ERROR_MIN = 500

private fun Int.isApiUnavailable(): Boolean =
    this == HTTP_UNAUTHORIZED ||
        this == HTTP_NOT_FOUND ||
        this == HTTP_NOT_IMPLEMENTED ||
        this >= HTTP_SERVER_ERROR_MIN

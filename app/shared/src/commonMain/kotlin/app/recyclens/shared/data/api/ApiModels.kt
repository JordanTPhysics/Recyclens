package app.recyclens.shared.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Problem(
    val type: String,
    val title: String,
    val status: Int,
    val code: String,
    val detail: String? = null,
    @SerialName("request_id") val requestId: String? = null,
    @SerialName("min_version") val minVersion: String? = null,
)

@Serializable
data class ScanError(
    val code: String,
    val message: String,
)

@Serializable
data class Scan(
    val id: String,
    val status: String,
    val saved: Boolean,
    val hint: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_url_expires_at") val imageUrlExpiresAt: String? = null,
    val insight: Insight? = null,
    val error: ScanError? = null,
)

@Serializable
data class Insight(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("object") val detectedObject: InsightObject,
    val condition: InsightCondition,
    @SerialName("current_purpose") val currentPurpose: String,
    val materials: List<InsightMaterial> = emptyList(),
    val value: InsightValue,
    val options: List<InsightOption> = emptyList(),
    @SerialName("safety_flags") val safetyFlags: List<String> = emptyList(),
    val disclaimers: List<String> = emptyList(),
)

@Serializable
data class InsightObject(
    val name: String,
    val category: String,
    val confidence: Double,
    val alternatives: List<String> = emptyList(),
)

@Serializable
data class InsightCondition(
    val grade: String,
    val summary: String,
    @SerialName("visible_defects") val visibleDefects: List<String> = emptyList(),
)

@Serializable
data class InsightMaterial(
    val name: String,
    @SerialName("share_estimate") val shareEstimate: String,
    val recyclable: Boolean,
)

@Serializable
data class InsightValue(
    val currency: String,
    @SerialName("resale_low") val resaleLow: Double,
    @SerialName("resale_high") val resaleHigh: Double,
    @SerialName("scrap_value") val scrapValue: Double,
    val basis: String,
    val confidence: String,
)

@Serializable
data class InsightOption(
    val type: String,
    val title: String,
    val effort: String? = null,
    @SerialName("time_minutes") val timeMinutes: Int? = null,
    val tools: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    @SerialName("cost_estimate") val costEstimate: Double? = null,
    val where: List<String> = emptyList(),
    val note: String? = null,
)

@Serializable
data class LatLng(
    val lat: Double,
    val lng: Double,
)

@Serializable
data class ConfirmationCounts(
    @SerialName("still_there") val stillThere: Int,
    val cleared: Int,
)

@Serializable
data class Report(
    val id: String,
    val status: String,
    val location: LatLng,
    @SerialName("waste_category") val wasteCategory: String? = null,
    @SerialName("size_class") val sizeClass: String? = null,
    @SerialName("first_seen_at") val firstSeenAt: String,
    @SerialName("last_confirmed_at") val lastConfirmedAt: String,
    val confirmations: ConfirmationCounts,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_url_expires_at") val imageUrlExpiresAt: String? = null,
    val own: Boolean,
    val note: String? = null,
)

class ApiException(
    val status: Int,
    val problem: Problem?,
    override val message: String,
) : Exception(message)

fun interface AccessTokenProvider {
    fun accessToken(): String?
}

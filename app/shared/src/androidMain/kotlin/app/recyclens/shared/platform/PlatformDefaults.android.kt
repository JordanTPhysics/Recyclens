package app.recyclens.shared.platform

import java.time.Instant
import java.util.UUID

actual fun defaultApiBaseUrl(): String = "http://10.0.2.2:8080"

actual fun currentUtcIso(): String = Instant.now().toString()

actual fun randomId(): String = UUID.randomUUID().toString()

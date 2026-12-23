@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.recyclens.shared.platform

import platform.Foundation.NSDate
import platform.Foundation.NSISO8601DateFormatter
import platform.Foundation.NSUUID

actual fun defaultApiBaseUrl(): String = "http://localhost:8080"

actual fun currentUtcIso(): String = NSISO8601DateFormatter().stringFromDate(NSDate())

actual fun randomId(): String = NSUUID().UUIDString()

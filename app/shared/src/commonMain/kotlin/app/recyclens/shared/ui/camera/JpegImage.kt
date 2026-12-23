package app.recyclens.shared.ui.camera

import androidx.compose.ui.graphics.ImageBitmap

expect fun decodeJpeg(bytes: ByteArray): ImageBitmap

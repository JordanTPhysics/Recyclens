package app.recyclens.shared.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import app.recyclens.shared.data.capture.IosCameraSession
import app.recyclens.shared.domain.capture.CameraSession
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIView

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun CameraPreview(
    session: CameraSession,
    modifier: Modifier,
) {
    val iosSession = session as IosCameraSession
    UIKitView(
        modifier = modifier,
        factory = {
            UIView().also { view ->
                iosSession.attachPreview(view)
            }
        },
        update = { view ->
            iosSession.layoutPreview(view)
        },
    )
    DisposableEffect(session) {
        onDispose { session.close() }
    }
}

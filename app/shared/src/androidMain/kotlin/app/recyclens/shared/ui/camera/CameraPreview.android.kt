package app.recyclens.shared.ui.camera

import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.recyclens.shared.data.capture.AndroidCameraSession
import app.recyclens.shared.domain.capture.CameraSession

@Composable
actual fun CameraPreview(
    session: CameraSession,
    modifier: Modifier,
) {
    val androidSession = session as AndroidCameraSession
    val lifecycleOwner = LocalLifecycleOwner.current
    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            PreviewView(context)
                .apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }.also { previewView = it }
        },
    )

    LaunchedEffect(previewView, lifecycleOwner, session) {
        val view = previewView ?: return@LaunchedEffect
        androidSession.bind(lifecycleOwner, view)
    }

    DisposableEffect(session) {
        onDispose { session.close() }
    }
}

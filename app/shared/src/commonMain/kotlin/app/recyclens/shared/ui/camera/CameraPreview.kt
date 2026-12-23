package app.recyclens.shared.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.recyclens.shared.domain.capture.CameraSession

@Composable
expect fun CameraPreview(
    session: CameraSession,
    modifier: Modifier = Modifier,
)

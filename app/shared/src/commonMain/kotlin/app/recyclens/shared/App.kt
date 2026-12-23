package app.recyclens.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.recyclens.shared.domain.capture.CaptureMode
import app.recyclens.shared.ui.camera.CameraScreen
import app.recyclens.shared.ui.home.HomeScreen
import app.recyclens.shared.ui.theme.RecyclensTheme

private sealed interface AppScreen {
    data object Home : AppScreen

    data class Camera(
        val mode: CaptureMode,
    ) : AppScreen
}

@Composable
fun App() {
    RecyclensTheme {
        var screen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
        when (val current = screen) {
            AppScreen.Home ->
                HomeScreen(
                    onOpenScan = { screen = AppScreen.Camera(CaptureMode.Scan) },
                    onOpenReport = { screen = AppScreen.Camera(CaptureMode.Report) },
                )
            is AppScreen.Camera ->
                CameraScreen(
                    mode = current.mode,
                    onBack = { screen = AppScreen.Home },
                )
        }
    }
}

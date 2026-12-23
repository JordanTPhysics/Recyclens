package app.recyclens.shared

import androidx.compose.ui.window.ComposeUIViewController
import app.recyclens.shared.di.initKoin
import platform.UIKit.UIViewController

fun mainViewController(): UIViewController {
    initKoin()
    return ComposeUIViewController { App() }
}

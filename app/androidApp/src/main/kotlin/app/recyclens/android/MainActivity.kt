package app.recyclens.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.recyclens.shared.App
import app.recyclens.shared.platform.AndroidRuntime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidRuntime.attach(this)
        enableEdgeToEdge()
        setContent {
            App()
        }
    }

    override fun onDestroy() {
        AndroidRuntime.detach(this)
        super.onDestroy()
    }
}

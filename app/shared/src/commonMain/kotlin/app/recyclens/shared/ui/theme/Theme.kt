package app.recyclens.shared.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors =
    lightColorScheme(
        primary = GreenPrimary,
        onPrimary = Color.White,
        primaryContainer = GreenMint,
        onPrimaryContainer = GreenInk,
        secondary = GreenDeep,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCFF90),
        onSecondaryContainer = GreenInk,
        tertiary = GreenLime,
        onTertiary = GreenInk,
        background = GreenMist,
        onBackground = GreenInk,
        surface = Color.White,
        onSurface = GreenInk,
        surfaceVariant = Color(0xFFE3F8EA),
        onSurfaceVariant = GreenForest,
        outline = GreenDeep,
    )

private val DarkColors =
    darkColorScheme(
        primary = GreenVibrant,
        onPrimary = GreenInk,
        primaryContainer = GreenForest,
        onPrimaryContainer = GreenMint,
        secondary = GreenMint,
        onSecondary = GreenInk,
        secondaryContainer = GreenNightCard,
        onSecondaryContainer = GreenMint,
        tertiary = GreenLime,
        onTertiary = GreenInk,
        background = GreenNight,
        onBackground = GreenMist,
        surface = GreenNightSurface,
        onSurface = GreenMist,
        surfaceVariant = GreenNightCard,
        onSurfaceVariant = GreenMint,
        outline = GreenVibrant,
    )

@Composable
fun RecyclensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = recyclensTypography(),
        content = content,
    )
}

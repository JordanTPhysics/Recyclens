package app.recyclens.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.recyclens.shared.generated.resources.Res
import app.recyclens.shared.generated.resources.fredoka
import app.recyclens.shared.generated.resources.nunito
import org.jetbrains.compose.resources.Font

private const val FREDOKA_DEFAULT_WIDTH = 100f

@Composable
private fun displayFamily(): FontFamily =
    FontFamily(
        fredokaFont(FontWeight.Medium, weightAxis = 500),
        fredokaFont(FontWeight.SemiBold, weightAxis = 600),
        fredokaFont(FontWeight.Bold, weightAxis = 700),
    )

@Composable
private fun bodyFamily(): FontFamily =
    FontFamily(
        nunitoFont(FontWeight.Normal, weightAxis = 400),
        nunitoFont(FontWeight.Medium, weightAxis = 500),
        nunitoFont(FontWeight.SemiBold, weightAxis = 600),
        nunitoFont(FontWeight.Bold, weightAxis = 700),
    )

@Composable
private fun fredokaFont(
    weight: FontWeight,
    weightAxis: Int,
) = Font(
    resource = Res.font.fredoka,
    weight = weight,
    variationSettings =
        FontVariation.Settings(
            FontVariation.weight(weightAxis),
            FontVariation.width(FREDOKA_DEFAULT_WIDTH),
        ),
)

@Composable
private fun nunitoFont(
    weight: FontWeight,
    weightAxis: Int,
) = Font(
    resource = Res.font.nunito,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weightAxis)),
)

private fun textStyle(
    family: FontFamily,
    weight: FontWeight,
    size: TextUnit,
    lineHeight: TextUnit,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
)

@Composable
fun recyclensTypography(): Typography {
    val display = displayFamily()
    val body = bodyFamily()
    return Typography(
        displayLarge = textStyle(display, FontWeight.Bold, 44.sp, 50.sp),
        headlineLarge = textStyle(display, FontWeight.Bold, 34.sp, 40.sp),
        headlineMedium = textStyle(display, FontWeight.SemiBold, 26.sp, 32.sp),
        titleLarge = textStyle(display, FontWeight.SemiBold, 22.sp, 28.sp),
        titleMedium = textStyle(display, FontWeight.Medium, 18.sp, 24.sp),
        bodyLarge = textStyle(body, FontWeight.Normal, 16.sp, 24.sp),
        bodyMedium = textStyle(body, FontWeight.Normal, 14.sp, 20.sp),
        labelLarge = textStyle(body, FontWeight.Bold, 14.sp, 20.sp),
    )
}

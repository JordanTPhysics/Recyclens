package app.recyclens.shared.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.recyclens.shared.generated.resources.Res
import app.recyclens.shared.generated.resources.logo_attribution
import app.recyclens.shared.generated.resources.logo_attribution_open
import app.recyclens.shared.generated.resources.logo_content_description
import app.recyclens.shared.generated.resources.recyclens_logo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

const val LENS_ICON_ATTRIBUTION_URL = "https://www.flaticon.com/free-icons/lens"

@Composable
fun RecyclensLogo(
    modifier: Modifier = Modifier,
    size: Dp = 168.dp,
) {
    Image(
        painter = painterResource(Res.drawable.recyclens_logo),
        contentDescription = stringResource(Res.string.logo_content_description),
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun RecyclensLogoAttribution(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val openLabel = stringResource(Res.string.logo_attribution_open)
    Text(
        text = stringResource(Res.string.logo_attribution),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        textDecoration = TextDecoration.Underline,
        modifier =
            modifier
                .clickable(
                    role = Role.Button,
                    onClickLabel = openLabel,
                ) {
                    uriHandler.openUri(LENS_ICON_ATTRIBUTION_URL)
                }.padding(vertical = 4.dp),
    )
}

@Composable
fun RecyclensLogoOverlay(
    modifier: Modifier = Modifier,
    logoSize: Dp = 148.dp,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        RecyclensLogo(size = logoSize)
    }
}

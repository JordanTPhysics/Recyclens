package app.recyclens.shared.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.recyclens.shared.generated.resources.Res
import app.recyclens.shared.generated.resources.home_open_report
import app.recyclens.shared.generated.resources.home_open_scan
import app.recyclens.shared.generated.resources.home_report_body
import app.recyclens.shared.generated.resources.home_report_title
import app.recyclens.shared.generated.resources.home_scan_body
import app.recyclens.shared.generated.resources.home_scan_title
import app.recyclens.shared.generated.resources.home_subtitle
import app.recyclens.shared.generated.resources.home_title
import app.recyclens.shared.ui.components.RecyclensCard
import app.recyclens.shared.ui.components.RecyclensLogo
import app.recyclens.shared.ui.components.RecyclensLogoAttribution
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeScreen(
    onOpenScan: () -> Unit,
    onOpenReport: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeContentPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        RecyclensLogo()
        Spacer(Modifier.height(8.dp))
        RecyclensLogoAttribution()
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(Res.string.home_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        RecyclensCard {
            Text(
                text = stringResource(Res.string.home_scan_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.home_scan_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onOpenScan) {
                Text(stringResource(Res.string.home_open_scan))
            }
        }
        Spacer(Modifier.height(12.dp))
        RecyclensCard {
            Text(
                text = stringResource(Res.string.home_report_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.home_report_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onOpenReport) {
                Text(stringResource(Res.string.home_open_report))
            }
        }
    }
}

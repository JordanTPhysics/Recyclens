package app.recyclens.shared.ui.camera

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.recyclens.shared.domain.capture.CaptureMode
import app.recyclens.shared.domain.permission.isGranted
import app.recyclens.shared.generated.resources.Res
import app.recyclens.shared.generated.resources.camera_back
import app.recyclens.shared.generated.resources.camera_flash_off
import app.recyclens.shared.generated.resources.camera_flash_on
import app.recyclens.shared.generated.resources.camera_gallery
import app.recyclens.shared.generated.resources.camera_mode_report
import app.recyclens.shared.generated.resources.camera_mode_scan
import app.recyclens.shared.generated.resources.camera_permission_denied
import app.recyclens.shared.generated.resources.camera_preview
import app.recyclens.shared.generated.resources.camera_retake
import app.recyclens.shared.generated.resources.camera_shutter
import app.recyclens.shared.generated.resources.camera_submit_report
import app.recyclens.shared.generated.resources.camera_submit_scan
import app.recyclens.shared.generated.resources.camera_unavailable
import app.recyclens.shared.generated.resources.permission_allow
import app.recyclens.shared.generated.resources.permission_camera_body
import app.recyclens.shared.generated.resources.permission_camera_title
import app.recyclens.shared.generated.resources.permission_location_body
import app.recyclens.shared.generated.resources.permission_location_title
import app.recyclens.shared.generated.resources.permission_notifications_body
import app.recyclens.shared.generated.resources.permission_notifications_title
import app.recyclens.shared.generated.resources.permission_skip
import app.recyclens.shared.ui.components.RecyclensCard
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CameraScreen(
    mode: CaptureMode,
    onBack: () -> Unit,
    viewModel: CameraViewModel = koinViewModel { parametersOf(mode) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.onEvent(CameraEvent.Appear)
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        if (state.previewJpeg != null) {
            CapturedPhotoPane(
                state = state,
                onBack = onBack,
                onRetake = { viewModel.onEvent(CameraEvent.Retake) },
                onSubmit = { viewModel.onEvent(CameraEvent.Submit) },
            )
        } else {
            LiveCameraPane(
                state = state,
                sessionPreview = {
                    if (state.cameraPermission.isGranted() && state.cameraAvailable) {
                        CameraPreview(session = viewModel.session, modifier = Modifier.fillMaxSize())
                    }
                },
                onBack = onBack,
                onEvent = viewModel::onEvent,
            )
        }

        state.prompt?.let { prompt ->
            PermissionPromptCard(
                prompt = prompt,
                cameraDenied = !state.cameraPermission.isGranted() && prompt == PermissionPrompt.Camera,
                onAllow = { viewModel.onEvent(CameraEvent.AllowPrompt) },
                onSkip = { viewModel.onEvent(CameraEvent.SkipPrompt) },
            )
        }
    }
}

@Composable
private fun LiveCameraPane(
    state: CameraUiState,
    sessionPreview: @Composable () -> Unit,
    onBack: () -> Unit,
    onEvent: (CameraEvent) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        sessionPreview()
        if (!state.cameraAvailable) {
            Text(
                text = stringResource(Res.string.camera_unavailable),
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeContentPadding()
                    .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) {
                    Text(stringResource(Res.string.camera_back))
                }
                TextButton(onClick = { onEvent(CameraEvent.ToggleTorch) }) {
                    Text(
                        stringResource(
                            if (state.torchEnabled) Res.string.camera_flash_on else Res.string.camera_flash_off,
                        ),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            ModeSwitch(mode = state.mode, onEvent = onEvent)
            Spacer(Modifier.height(12.dp))
            state.errorMessage?.let { message ->
                Text(text = message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.mode == CaptureMode.Scan) {
                    OutlinedButton(onClick = { onEvent(CameraEvent.PickGallery) }) {
                        Text(stringResource(Res.string.camera_gallery))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                val shutterLabel = stringResource(Res.string.camera_shutter)
                Button(
                    onClick = { onEvent(CameraEvent.Shutter) },
                    enabled = !state.capturing,
                    modifier = Modifier.semantics { contentDescription = shutterLabel },
                ) {
                    Text(shutterLabel)
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ModeSwitch(
    mode: CaptureMode,
    onEvent: (CameraEvent) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        ModeButton(
            label = stringResource(Res.string.camera_mode_scan),
            selected = mode == CaptureMode.Scan,
            onClick = { onEvent(CameraEvent.SwitchMode(CaptureMode.Scan)) },
        )
        ModeButton(
            label = stringResource(Res.string.camera_mode_report),
            selected = mode == CaptureMode.Report,
            onClick = { onEvent(CameraEvent.SwitchMode(CaptureMode.Report)) },
        )
    }
}

@Composable
private fun ModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

@Composable
private fun CapturedPhotoPane(
    state: CameraUiState,
    onBack: () -> Unit,
    onRetake: () -> Unit,
    onSubmit: () -> Unit,
) {
    val preview = state.previewJpeg ?: return
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .safeContentPadding()
                .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) {
            Text(stringResource(Res.string.camera_back))
        }
        Image(
            bitmap = decodeJpeg(preview),
            contentDescription = stringResource(Res.string.camera_preview),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentScale = ContentScale.Fit,
        )
        state.locationFix?.let { fix ->
            Text(
                text = "GPS ${fix.accuracyMeters.toInt()} m",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        state.uploadMessage?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(text = message, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onRetake) {
                Text(stringResource(Res.string.camera_retake))
            }
            Button(onClick = onSubmit) {
                Text(
                    stringResource(
                        if (state.mode == CaptureMode.Scan) {
                            Res.string.camera_submit_scan
                        } else {
                            Res.string.camera_submit_report
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun PermissionPromptCard(
    prompt: PermissionPrompt,
    cameraDenied: Boolean,
    onAllow: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                .safeContentPadding()
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        RecyclensCard {
            Text(
                text =
                    stringResource(
                        when (prompt) {
                            PermissionPrompt.Camera -> Res.string.permission_camera_title
                            PermissionPrompt.Location -> Res.string.permission_location_title
                            PermissionPrompt.Notifications -> Res.string.permission_notifications_title
                        },
                    ),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text =
                    stringResource(
                        when (prompt) {
                            PermissionPrompt.Camera -> Res.string.permission_camera_body
                            PermissionPrompt.Location -> Res.string.permission_location_body
                            PermissionPrompt.Notifications -> Res.string.permission_notifications_body
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (cameraDenied) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.camera_permission_denied),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onAllow) {
                    Text(stringResource(Res.string.permission_allow))
                }
                if (prompt != PermissionPrompt.Camera) {
                    TextButton(onClick = onSkip) {
                        Text(stringResource(Res.string.permission_skip))
                    }
                }
            }
        }
    }
}

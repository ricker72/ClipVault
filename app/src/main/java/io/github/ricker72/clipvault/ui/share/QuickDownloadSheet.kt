package io.github.ricker72.clipvault.ui.share

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.FallbackConsentDialog
import io.github.ricker72.clipvault.ui.components.preview.DownloadOptionRow
import io.github.ricker72.clipvault.ui.components.preview.SlideshowImageSelector
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Hoja inferior rápida para descarga desde el Share Sheet.
 * Reutiliza DownloadOptionRow y FallbackConsentDialog sin duplicar UI.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickDownloadSheet(
    viewModel: ShareDownloadViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var requestInFlight by remember { mutableStateOf(false) }
    var showFallbackDialog by remember { mutableStateOf(false) }
    val readyImages = (uiState as? ShareSheetUiState.Ready)?.media?.let {
        it.imageUrls
    }.orEmpty()
    var selectedImageIndexes by remember(readyImages) {
        mutableStateOf(readyImages.indices.toSet())
    }

    when (uiState) {
        is ShareSheetUiState.NeedsExternalConsent -> showFallbackDialog = true
        else -> {}
    }

    if (showFallbackDialog) {
        FallbackConsentDialog(
            onAllow = { _ ->
                showFallbackDialog = false
                viewModel.onExternalConsent(true)
            },
            onDeny = { _ ->
                showFallbackDialog = false
                viewModel.onExternalConsent(false)
            },
            onDismiss = {
                showFallbackDialog = false
                viewModel.onExternalConsent(false)
            }
        )
        return
    }

    val dismissSheet = {
        if (!requestInFlight) onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissSheet,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            when (val state = uiState) {
                is ShareSheetUiState.NeedsExternalConsent -> {}
                is ShareSheetUiState.Validating, is ShareSheetUiState.Resolving -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        )
                        Text(
                            text = stringResource(R.string.share_resolving),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is ShareSheetUiState.Ready -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.platform.displayName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = state.media.title ?: stringResource(R.string.share_untitled),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        if (requestInFlight) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            )
                        }

                        state.media.videoQualities.forEach { quality ->
                            DownloadOptionRow(
                                icon = null,
                                title = stringResource(R.string.options_video_row, quality.label),
                                subtitle = if (quality.sizeBytes > 0L) {
                                    "${(quality.sizeBytes / 1024 / 1024)} MB"
                                } else {
                                    stringResource(R.string.options_size_variable)
                                },
                                badge = null,
                                accent = colors.primary,
                                onClick = {
                                    if (requestInFlight) return@DownloadOptionRow
                                    requestInFlight = true
                                    viewModel.onQuickDownload("best_video")
                                },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            )
                        }

                        if (readyImages.isNotEmpty() && state.platform == io.github.ricker72.clipvault.data.Platform.TIKTOK) {
                            SlideshowImageSelector(
                                imageUrls = readyImages,
                                selectedIndexes = selectedImageIndexes,
                                onSelectionChanged = { selectedImageIndexes = it },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Button(
                                onClick = {
                                    if (requestInFlight) return@Button
                                    requestInFlight = true
                                    viewModel.onQuickDownloadImages(
                                        readyImages.filterIndexed { index, _ ->
                                            index in selectedImageIndexes
                                        }
                                    )
                                },
                                enabled = !requestInFlight && selectedImageIndexes.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.slideshow_download_selected,
                                        selectedImageIndexes.size
                                    )
                                )
                            }
                        }

                        if (state.media.hasAudio) {
                            Button(
                                onClick = {
                                    if (requestInFlight) return@Button
                                    requestInFlight = true
                                    viewModel.onQuickDownload("best_audio")
                                },
                                enabled = !requestInFlight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(text = stringResource(R.string.options_audio_row, "MP3"))
                            }
                        }

                        TextButton(onClick = dismissSheet, enabled = !requestInFlight) {
                            Text(text = stringResource(R.string.action_cancel))
                        }
                    }
                }

                is ShareSheetUiState.Enqueued -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.message,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = onDismiss) {
                            Text(text = stringResource(R.string.action_close))
                        }
                    }
                }

                is ShareSheetUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.message,
                            color = colors.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = onDismiss) {
                            Text(text = stringResource(R.string.action_close))
                        }
                    }
                }
            }
        }
    }
}

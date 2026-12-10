package io.github.ricker72.clipvault.ui.compress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.CompressionPreset
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import java.io.File

/** Hoja inferior para comprimir videos usando FFmpeg con CRF y copia de audio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompressVideoSheet(
    viewModel: VideoCompressionViewModel,
    inputFile: File,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedPreset by remember { mutableStateOf(CompressionPreset.BALANCED_CRF_23) }
    var replaceOriginal by remember { mutableStateOf(false) }

    val state = uiState

    when (state) {
        CompressionUiState.Idle -> {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                containerColor = colors.surface,
                contentColor = colors.textPrimary,
                modifier = modifier.fillMaxWidth()
            ) {
                CompressSheetContent(
                    selectedPreset = selectedPreset,
                    onPresetSelected = { selectedPreset = it },
                    replaceOriginal = replaceOriginal,
                    onReplaceChanged = { replaceOriginal = it },
                    onCompressClick = {
                        viewModel.compress(inputFile, selectedPreset, replaceOriginal)
                    }
                )
            }
        }

        is CompressionUiState.Compressing -> {
            ModalBottomSheet(
                onDismissRequest = {
                    viewModel.cancelCompression()
                    onDismiss()
                },
                containerColor = colors.surface,
                contentColor = colors.textPrimary,
                modifier = modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.compress_title),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.compress_compressing, state.fileName),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val progress = state.progress
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${state.progress.toInt()}%",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                        TextButton(
                            onClick = {
                                viewModel.cancelCompression()
                                onDismiss()
                            }
                        ) {
                            Text(text = stringResource(R.string.action_cancel))
                        }
                    }
                }
            }
        }

        is CompressionUiState.Success -> {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                containerColor = colors.surface,
                contentColor = colors.textPrimary,
                modifier = modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.compress_success_title),
                        color = colors.success,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(
                            R.string.compress_success_subtitle,
                            "%.1f".format(state.originalSizeMb),
                            "%.1f".format(state.newSizeMb),
                            state.savedPercent
                        ),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                viewModel.reset()
                                onDismiss()
                            }
                        ) {
                            Text(text = stringResource(R.string.action_close))
                        }
                        Row {
                            TextButton(
                                onClick = {
                                    openCompressed(context, state.outputPath)
                                }
                            ) {
                                Text(text = stringResource(R.string.action_open))
                            }
                            TextButton(
                                onClick = {
                                    shareCompressed(
                                        context = context,
                                        path = state.outputPath,
                                        chooserTitle = context.getString(R.string.compress_action_share)
                                    )
                                }
                            ) {
                                Text(text = stringResource(R.string.compress_action_share))
                            }
                        }
                    }
                }
            }
        }

        is CompressionUiState.Error -> {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                containerColor = colors.surface,
                contentColor = colors.textPrimary,
                modifier = modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.compress_error_title),
                        color = colors.error,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.message,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    TextButton(
                        onClick = {
                            viewModel.reset()
                            onDismiss()
                        }
                    ) {
                        Text(text = stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompressSheetContent(
    selectedPreset: CompressionPreset,
    onPresetSelected: (CompressionPreset) -> Unit,
    replaceOriginal: Boolean,
    onReplaceChanged: (Boolean) -> Unit,
    onCompressClick: () -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.compress_title),
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.compress_subtitle),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.compress_quality_label),
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.height(8.dp))

            CompressionPreset.values().forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPresetSelected(preset) }
                        .background(
                            if (selectedPreset == preset) colors.surfaceElevated else Color.Transparent,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                        )
                        .padding(vertical = 10.dp, horizontal = 12.dp)
                ) {
                    RadioButton(
                        selected = selectedPreset == preset,
                        onClick = { onPresetSelected(preset) }
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            text = when (preset) {
                                CompressionPreset.HIGH_FIDELITY_CRF_20 -> stringResource(R.string.compress_preset_high_fidelity)
                                CompressionPreset.BALANCED_CRF_23 -> stringResource(R.string.compress_preset_balanced)
                                CompressionPreset.MAXIMUM_SAVING_CRF_26 -> stringResource(R.string.compress_preset_max_saving)
                            },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = when (preset) {
                                CompressionPreset.HIGH_FIDELITY_CRF_20 -> stringResource(R.string.compress_preset_high_fidelity_desc)
                                CompressionPreset.BALANCED_CRF_23 -> stringResource(R.string.compress_preset_balanced_desc)
                                CompressionPreset.MAXIMUM_SAVING_CRF_26 -> stringResource(R.string.compress_preset_max_saving_desc)
                            },
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Switch(
                checked = replaceOriginal,
                onCheckedChange = onReplaceChanged
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = stringResource(R.string.compress_replace_original),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.compress_replace_original_desc),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onCompressClick,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = colors.primary
            )
        ) {
            Text(
                text = stringResource(R.string.compress_button_compress),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

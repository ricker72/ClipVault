package io.github.ricker72.clipvault.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.R
import java.io.File

@Composable
internal fun ClipVaultDownloadSection(
    viewModel: ClipVaultDownloadViewModel,
    outputDir: File,
    url: String = "",
    onUrlChange: (String) -> Unit = {},
    onCompleted: (List<File>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.downloadState.collectAsStateWithLifecycle()
    var urlInput by remember { mutableStateOf(url) }

    val completed = uiState as? DownloadUiState.Completed
    LaunchedEffect(completed?.outputDirPath, completed?.files?.size) {
        val state = completed ?: return@LaunchedEffect
        if (state.files.isNotEmpty()) {
            onCompleted(state.files)
        }
        viewModel.resetState()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OutlinedTextField(
            value = urlInput,
            onValueChange = { text ->
                urlInput = text
                onUrlChange(text)
            },
            label = { Text(text = stringResource(R.string.direct_download_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )

        when (val state = uiState) {
            is DownloadUiState.Idle -> {
                Button(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            viewModel.startDownload(urlInput, outputDir)
                        }
                    },
                    enabled = urlInput.isNotBlank(),
                    modifier = Modifier.width(200.dp)
                ) {
                    Text(text = stringResource(R.string.direct_download_button))
                }
            }

            is DownloadUiState.Downloading -> {
                val progress = state.progress
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.statusLine,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.progress.toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.cancelDownload() },
                    modifier = Modifier.width(200.dp)
                ) {
                    Text(text = stringResource(R.string.direct_download_cancel))
                }
            }

            is DownloadUiState.Completed -> {
                Text(
                    text = stringResource(R.string.direct_download_saved, state.outputDirPath),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            is DownloadUiState.Error -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { viewModel.resetState() }) {
                        Text(text = stringResource(R.string.direct_download_retry))
                    }
                    TextButton(onClick = { viewModel.resetState() }) {
                        Text(text = stringResource(R.string.direct_download_discard))
                    }
                }
            }
        }
    }
}

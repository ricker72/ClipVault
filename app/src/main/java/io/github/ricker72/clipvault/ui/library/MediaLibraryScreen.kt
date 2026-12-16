package io.github.ricker72.clipvault.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.AppTab
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.Screen
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.MediaFile
import io.github.ricker72.clipvault.data.MediaLibraryCategory
import io.github.ricker72.clipvault.data.MediaScanner
import io.github.ricker72.clipvault.data.storage.VaultStorage
import io.github.ricker72.clipvault.ui.downloads.openDownloadedFile
import io.github.ricker72.clipvault.ui.library.shareLibraryRecord
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import android.content.Context

/**
 * Biblioteca multimedia: filtra las descargas registradas por categoría y
 * búsqueda, y permite abrirlas o quitarlas del historial.
 *
 * Quitar un registro **no** borra el archivo del dispositivo; el motor de
 * descargas sigue siendo el dueño del archivo.
 */
@Composable
internal fun MediaLibraryScreen(
    viewModel: MediaLibraryViewModel,
    onOpenVideoPlayer: (io.github.ricker72.clipvault.data.MediaFile, io.github.ricker72.clipvault.Screen) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val records = remember(uiState) { viewModel.filteredList() }

    LaunchedEffect(Unit) { DownloadRegistry.ensureLoaded(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .testTag("library_screen")
    ) {
        Text(
            text = stringResource(R.string.library_title),
            color = colors.textPrimary,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.library_subtitle),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::updateSearchQuery,
            label = { Text(stringResource(R.string.library_search_hint)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("library_search")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp)
        ) {
            MediaLibraryCategory.entries.forEach { category ->
                FilterChip(
                    selected = uiState.selectedCategory == category,
                    onClick = { viewModel.selectCategory(category) },
                    label = { Text(stringResource(category.labelRes())) },
                    modifier = Modifier.testTag("library_category_${category.name}")
                )
            }
        }

        if (records.isEmpty()) {
            Text(
                text = stringResource(
                    if (uiState.searchQuery.isBlank()) R.string.library_empty
                    else R.string.library_empty_search
                ),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(top = 24.dp)
                    .testTag("library_empty")
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("library_list")
            ) {
                items(records, key = { it.id }) { record ->
                    MediaLibraryRow(
                        record = record,
                        onOpen = {
                            val mediaFile = findMediaFileForRecord(context, record)
                            if (mediaFile != null) {
                                onOpenVideoPlayer(mediaFile, Screen.Root(tab = AppTab.LIBRARY))
                            } else {
                                openDownloadedFile(
                                    context = context,
                                    source = record.source,
                                    localUri = record.lastSnapshot?.localUri,
                                    fileName = record.lastSnapshot?.fileName ?: record.label
                                )
                            }
                        },
                        onShare = {
                            shareLibraryRecord(
                                context = context,
                                record = record,
                                title = context.getString(R.string.library_action_share)
                            )
                        },
                        onDelete = { viewModel.deleteRecord(record) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaLibraryRow(
    record: DownloadRecord,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAppColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_item"),
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = record.preview.title ?: record.label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(record.label, record.lastSnapshot?.fileName)
                    .distinct()
                    .joinToString(" · "),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onOpen) {
                    Text(stringResource(R.string.library_action_open))
                }
                TextButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("library_share")
                ) {
                    Text(stringResource(R.string.library_action_share))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.library_action_delete))
                }
            }
        }
    }
}

private fun MediaLibraryCategory.labelRes(): Int = when (this) {
    MediaLibraryCategory.VIDEOS -> R.string.library_category_videos
    MediaLibraryCategory.IMAGES -> R.string.library_category_images
    MediaLibraryCategory.AUDIO -> R.string.library_category_audio
}

private fun findMediaFileForRecord(context: Context, record: DownloadRecord): MediaFile? {
    if (record.source !is DownloadSource.Private) return null
    val vaultStorage = VaultStorage(context)
    val mediaFiles = MediaScanner.scanVault(vaultStorage.getRoot())
    return mediaFiles.firstOrNull { it.itemId == record.source.itemId }
}

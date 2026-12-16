package io.github.ricker72.clipvault.ui.downloads

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.AppTab
import io.github.ricker72.clipvault.Screen
import io.github.ricker72.clipvault.data.DOWNLOAD_NOT_FOUND
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadPhase
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.HdDownloadRepository
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.aggregateOutcome
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.data.mergeSnapshots
import io.github.ricker72.clipvault.data.toSnapshot
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.compress.CompressVideoSheet
import io.github.ricker72.clipvault.ui.compress.VideoCompressionViewModel
import io.github.ricker72.clipvault.ui.downloads.localVideoFile
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.data.MediaFile
import io.github.ricker72.clipvault.data.MediaScanner
import io.github.ricker72.clipvault.data.storage.VaultStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val POLL_INTERVAL_MILLIS = 700L
private const val ORPHAN_GRACE_MILLIS = 15_000L

/** Pestana Descargas: conecta el registro persistente con la lista y el sondeo. */
@Composable
internal fun DownloadsScreen(
    onGoHome: () -> Unit,
    onOpenVideoPlayer: (io.github.ricker72.clipvault.data.MediaFile, io.github.ricker72.clipvault.Screen) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { DownloadRegistry.ensureLoaded(context) }

    val records by DownloadRegistry.records.collectAsStateWithLifecycle()
    val states = rememberDownloadStates(context, records)
    var compressRecord by remember { mutableStateOf<DownloadRecord?>(null) }
    val compressionViewModel = remember { VideoCompressionViewModel(context) }

    var directUrl by remember { mutableStateOf("") }
    var directExpanded by rememberSaveable { mutableStateOf(false) }
    val directViewModel = remember { ClipVaultDownloadViewModel(context) }
    val registeredDirectFiles = remember { mutableStateOf(setOf<String>()) }
    val outputDir = remember {
        File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "direct")
            .apply { mkdirs() }
    }

    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = directExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ClipVaultDownloadSection(
                viewModel = directViewModel,
                outputDir = outputDir,
                url = directUrl,
                onUrlChange = { directUrl = it },
                onCompleted = { files ->
                    for (file in files) {
                        val pathKey = file.absolutePath
                        if (pathKey in registeredDirectFiles.value) continue

                        // Sanitize filename: replace problematic chars that break FileProvider/FS
                        val sanitizedName = file.name
                            .replace(Regex("[\\p{Cc}&/\\\\:*?\"<>|]"), "_")  // control chars, path separators, shell metachars
                            .replace(Regex("\\s+"), " ")                    // collapse whitespace
                            .trim()
                            .take(200)                                      // safety cap

                        // If name changed, rename the file before registering
                        val finalFile = if (sanitizedName != file.name) {
                            val renamed = File(file.parentFile, sanitizedName)
                            if (file.renameTo(renamed)) renamed else file
                        } else file

                        val id = "direct:${finalFile.absolutePath}"
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            finalFile
                        )
                        val platform = detectPlatform(directUrl) ?: Platform.TIKTOK
                        val preview = DownloadPreview(
                            format = if (
                                finalFile.extension.lowercase() in
                                setOf("mp3", "m4a", "opus", "ogg", "wav")
                            ) DownloadFormat.AUDIO else DownloadFormat.VIDEO,
                            title = finalFile.nameWithoutExtension
                        )
                        DownloadRegistry.add(
                            context,
                            downloadRecord(
                                platform = platform,
                                source = DownloadSource.Hd(id),
                                label = finalFile.name,
                                preview = preview,
                                labelSpec = DownloadLabelSpec.Legacy(finalFile.name)
                            ).copy(
                                lastSnapshot = DownloadSnapshot(
                                    status = DownloadManager.STATUS_SUCCESSFUL,
                                    progress = 100,
                                    bytes = finalFile.length(),
                                    total = finalFile.length(),
                                    fileName = finalFile.name,
                                    localUri = uri.toString(),
                                    phase = DownloadPhase.DONE
                                )
                            )
                        )
                        registeredDirectFiles.value = registeredDirectFiles.value + pathKey
                    }
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { directExpanded = !directExpanded },
                modifier = Modifier.testTag("direct_download_toggle")
            ) {
                Text(
                    text = stringResource(
                        if (directExpanded) R.string.direct_download_new else R.string.direct_download_button
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        DownloadsContent(
            records = records,
            states = states,
            onOpen = { record, snapshot ->
                val mediaFile = findMediaFileForRecord(context, record)
                if (mediaFile != null) {
                    onOpenVideoPlayer(mediaFile, Screen.Root(tab = AppTab.DOWNLOADS))
                } else {
                    openDownloadedFile(
                        context = context,
                        source = record.source,
                        localUri = snapshot.localUri,
                        fileName = snapshot.fileName ?: record.label
                    )
                }
            },
            onCancel = { record ->
                cancelDownload(context, record.source)
                DownloadRegistry.markCancelled(context, record.id)
            },
            onRemove = { record -> DownloadRegistry.remove(context, listOf(record.id)) },
            onCompress = { record -> compressRecord = record },
            onClearHistory = { ids -> DownloadRegistry.remove(context, ids) },
            onGoHome = onGoHome,
            modifier = Modifier
        )
    }

    compressRecord?.let { record ->
        val input = remember(record) { localVideoFile(context, record) }
        if (input == null) {
            LaunchedEffect(record) { compressRecord = null }
        } else {
            CompressVideoSheet(
                viewModel = compressionViewModel,
                inputFile = input,
                onDismiss = {
                    compressionViewModel.reset()
                    compressRecord = null
                }
            )
        }
    }
}

/** Composicion pura, sin registro ni sondeo, para poder probarla con datos fijos. */
@Composable
internal fun DownloadsContent(
    records: List<DownloadRecord>,
    states: Map<String, DownloadItemState>,
    onOpen: (DownloadRecord, DownloadSnapshot) -> Unit,
    onCancel: (DownloadRecord) -> Unit,
    onRemove: (DownloadRecord) -> Unit,
    onCompress: (DownloadRecord) -> Unit = {},
    onClearHistory: (List<String>) -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val sections = remember(records, states) { partitionDownloads(records, states) }
    val finishedIds = remember(sections) { sections.history.map { it.id } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("downloads_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = stringResource(R.string.downloads_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = if (records.isEmpty()) {
                    stringResource(R.string.downloads_empty_subtitle)
                } else {
                    stringResource(R.string.downloads_total, records.size)
                },
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (records.isEmpty()) {
            DownloadsEmptyState(onGoHome = onGoHome)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sections.active.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.downloads_in_progress),
                            subtitle = pluralStringResource(
                                R.plurals.downloads_active,
                                sections.active.size,
                                sections.active.size
                            )
                        )
                    }
                    items(sections.active, key = { it.id }) { record ->
                        DownloadCard(
                            record = record,
                            state = record.effectiveState(states[record.id]),
                            onOpen = onOpen,
                            onCancel = onCancel,
                            onRemove = onRemove,
                            onCompress = onCompress
                        )
                    }
                }

                if (sections.history.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader(
                                title = stringResource(R.string.downloads_recent),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onClearHistory(finishedIds) },
                                modifier = Modifier.testTag("downloads_clear_history")
                            ) {
                                Text(
                                    text = stringResource(R.string.downloads_clear_history),
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    items(sections.history, key = { it.id }) { record ->
                        DownloadCard(
                            record = record,
                            state = record.effectiveState(states[record.id]),
                            onOpen = onOpen,
                            onCancel = onCancel,
                            onRemove = onRemove,
                            onCompress = onCompress
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCard(
    record: DownloadRecord,
    state: DownloadItemState,
    onOpen: (DownloadRecord, DownloadSnapshot) -> Unit,
    onCancel: (DownloadRecord) -> Unit,
    onRemove: (DownloadRecord) -> Unit,
    onCompress: (DownloadRecord) -> Unit
) {
    DownloadItemCard(
        record = record,
        state = state,
        onOpen = { onOpen(record, state.snapshot) },
        onCancel = { onCancel(record) },
        onRemove = { onRemove(record) },
        onCompress = { onCompress(record) }
    )
}

@Composable
private fun DownloadsEmptyState(onGoHome: () -> Unit) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("downloads_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            val icon: Painter = painterResource(id = IconPack.download)
            Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.downloads_empty_title),
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.downloads_empty_message),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onGoHome,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primaryAction,
                contentColor = colors.onPrimaryAction
            )
        ) {
            Text(
                text = stringResource(R.string.downloads_go_home),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun rememberDownloadStates(
    context: Context,
    records: List<DownloadRecord>
): Map<String, DownloadItemState> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestRecords = rememberUpdatedState(records)
    var states by remember { mutableStateOf<Map<String, DownloadItemState>>(emptyMap()) }
    val idsKey = remember(records) { records.joinToString("|") { it.id } }

    LaunchedEffect(idsKey, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val current = latestRecords.value
                if (current.isEmpty()) {
                    states = emptyMap()
                    break
                }
                val next = readDownloadStates(context, current)
                if (next != states) states = next
                persistFinished(context, current, next)
                val anyActive = current.any { record ->
                    val state = record.effectiveState(next[record.id])
                    !state.cancelled && isActiveOutcome(state.outcome)
                }
                if (!anyActive) break
                delay(POLL_INTERVAL_MILLIS)
            }
        }
    }
    return states
}

private suspend fun readDownloadStates(
    context: Context,
    records: List<DownloadRecord>
): Map<String, DownloadItemState> {
    val systemStates = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val systemRecords = records.mapNotNull { record ->
            (record.source as? DownloadSource.System)?.let { record to it }
        }
        val perSource = systemSnapshots(manager, systemRecords.map { it.second })
        systemRecords.mapIndexed { index, (record, _) ->
            val perRecord = perSource[index]
            record.id to DownloadItemState(
                snapshot = mergeSnapshots(perRecord),
                outcome = aggregateOutcome(perRecord)
            )
        }.toMap()
    }

    return buildMap {
        putAll(systemStates)
        records.forEach { record ->
            val source = record.source
            when (source) {
                is DownloadSource.System -> Unit // Already handled in systemStates
                is DownloadSource.Hd -> put(record.id, readHdState(record, source))
                is DownloadSource.Private -> put(record.id, readPrivateState(record, source))
            }
        }
    }
}

private suspend fun readHdState(
    record: DownloadRecord,
    source: DownloadSource.Hd
): DownloadItemState {
    val live = HdDownloadRepository.state(source.jobId)?.toSnapshot()
    val fresh = System.currentTimeMillis() - record.createdAt < ORPHAN_GRACE_MILLIS
    val awaited = if (live == null && record.lastSnapshot == null && fresh) {
        HdDownloadRepository.awaitState(source.jobId, timeoutMillis = 1_500L)?.toSnapshot()
    } else {
        null
    }
    val snapshot = live ?: awaited ?: record.lastSnapshot
    return when {
        snapshot != null -> DownloadItemState(snapshot, aggregateOutcome(listOf(snapshot)))
        fresh -> DownloadItemState(DownloadSnapshot(), DownloadOutcome.PENDING)
        else -> DownloadItemState(
            snapshot = DownloadSnapshot(status = DOWNLOAD_NOT_FOUND),
            outcome = DownloadOutcome.NOT_FOUND
        )
    }
}

private suspend fun readPrivateState(
    record: DownloadRecord,
    source: DownloadSource.Private
): DownloadItemState {
    // Private downloads complete synchronously in PrivateDownloadCoordinator
    // Check if we have a lastSnapshot from the registry
    val snapshot = record.lastSnapshot ?: DownloadSnapshot(
        status = DownloadManager.STATUS_SUCCESSFUL,
        progress = 100,
        fileName = source.filePath,
        localUri = source.filePath,
        phase = DownloadPhase.DONE
    )
    return DownloadItemState(snapshot, aggregateOutcome(listOf(snapshot)))
}

private fun persistFinished(
    context: Context,
    records: List<DownloadRecord>,
    states: Map<String, DownloadItemState>
) {
    val finished = finishedSnapshots(records, states)
    if (finished.isNotEmpty()) DownloadRegistry.saveSnapshots(context, finished)
}

private fun findMediaFileForRecord(context: Context, record: DownloadRecord): MediaFile? {
    if (record.source !is DownloadSource.Private) return null
    val vaultStorage = VaultStorage(context)
    val mediaFiles = MediaScanner.scanVault(vaultStorage.getRoot())
    return mediaFiles.firstOrNull { it.itemId == record.source.itemId }
}

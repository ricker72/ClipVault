package io.github.ricker72.clipvault.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.MediaLibraryCategory
import io.github.ricker72.clipvault.data.classifyMediaRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Estado de la UI de la biblioteca multimedia. */
data class MediaLibraryUiState(
    val selectedCategory: MediaLibraryCategory = MediaLibraryCategory.VIDEOS,
    val searchQuery: String = "",
    val videos: List<DownloadRecord> = emptyList(),
    val images: List<DownloadRecord> = emptyList(),
    val audio: List<DownloadRecord> = emptyList()
)

/** ViewModel de la biblioteca multimedia. */
class MediaLibraryViewModel(private val context: Context) : ViewModel() {

    private val _uiState = MutableStateFlow(MediaLibraryUiState())
    val uiState: StateFlow<MediaLibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            DownloadRegistry.records.collect { records ->
                val grouped = groupRecords(records)
                _uiState.update { current ->
                    current.copy(
                        videos = grouped.videos,
                        images = grouped.images,
                        audio = grouped.audio
                    )
                }
            }
        }
    }

    /** Cambia la categoría seleccionada. */
    fun selectCategory(category: MediaLibraryCategory) {
        _uiState.update { current ->
            current.copy(selectedCategory = category)
        }
    }

    /** Actualiza el texto de búsqueda y filtra la lista actual. */
    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            current.copy(searchQuery = query)
        }
    }

    /** Elimina un registro de descarga. */
    fun deleteRecord(record: DownloadRecord) {
        DownloadRegistry.remove(context, listOf(record.id))
    }

    /** Devuelve la ruta del archivo para compartir. */
    fun shareRecord(record: DownloadRecord): String? {
        return record.preview.videoUrl
    }

    /** Devuelve la lista filtrada por categoría y búsqueda. */
    fun filteredList(): List<DownloadRecord> {
        val uiState = _uiState.value
        val list = when (uiState.selectedCategory) {
            MediaLibraryCategory.VIDEOS -> uiState.videos
            MediaLibraryCategory.IMAGES -> uiState.images
            MediaLibraryCategory.AUDIO -> uiState.audio
        }
        val query = uiState.searchQuery.lowercase()
        if (query.isEmpty()) return list
        return list.filter { record ->
            record.label.lowercase().contains(query) ||
                record.preview.title?.lowercase()?.contains(query) == true
        }
    }

    /** Agrupa los registros descargados por categoría usando el clasificador. */
    private fun groupRecords(records: List<DownloadRecord>): GroupedMedia {
        val videos = mutableListOf<DownloadRecord>()
        val images = mutableListOf<DownloadRecord>()
        val audio = mutableListOf<DownloadRecord>()

        for (record in records) {
            val category = classifyMediaRecord(
                mimeType = null,
                filePath = record.preview.videoUrl,
                mediaTypeHint = record.preview.format
            )
            when (category) {
                MediaLibraryCategory.VIDEOS -> videos.add(record)
                MediaLibraryCategory.IMAGES -> images.add(record)
                MediaLibraryCategory.AUDIO -> audio.add(record)
            }
        }

        return GroupedMedia(
            videos = videos.sortedByDescending { it.createdAt },
            images = images.sortedByDescending { it.createdAt },
            audio = audio.sortedByDescending { it.createdAt }
        )
    }

    /** Resultado agrupado de la clasificación. */
    private data class GroupedMedia(
        val videos: List<DownloadRecord>,
        val images: List<DownloadRecord>,
        val audio: List<DownloadRecord>
    )
}

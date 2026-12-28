package com.jigsawworld.app.feature.gallery

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class GalleryFilter { ALL, CLASSIC, CUSTOM, DAILY }

data class GalleryUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val filter: GalleryFilter = GalleryFilter.ALL,
    val all: List<CompletionRecord> = emptyList(),
    val items: List<CompletionRecord> = emptyList(),
    val selected: CompletionRecord? = null,
) {
    val total: Int get() = all.size
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(GalleryUiState())
    val state: StateFlow<GalleryUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val records = withContext(Dispatchers.IO) { container.completionStore.list() }
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        all = records,
                        items = filterFor(records, it.filter),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "The gallery could not be loaded.")
                }
            }
        }
    }

    fun onFilterSelected(filter: GalleryFilter) {
        _state.update {
            it.copy(filter = filter, items = filterFor(it.all, filter))
        }
    }

    fun onOpen(record: CompletionRecord) {
        _state.update { it.copy(selected = record) }
    }

    fun onCloseDetail() {
        _state.update { it.copy(selected = null) }
    }

    private fun filterFor(
        records: List<CompletionRecord>,
        filter: GalleryFilter,
    ): List<CompletionRecord> = when (filter) {
        GalleryFilter.ALL -> records
        GalleryFilter.CLASSIC -> records.filter { it.source == CompletionSource.CLASSIC }
        GalleryFilter.CUSTOM -> records.filter { it.source == CompletionSource.CUSTOM }
        GalleryFilter.DAILY -> records.filter { it.source == CompletionSource.DAILY }
    }
}

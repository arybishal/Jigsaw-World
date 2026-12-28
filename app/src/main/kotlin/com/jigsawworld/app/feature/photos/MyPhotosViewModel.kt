package com.jigsawworld.app.feature.photos

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.R
import com.jigsawworld.app.data.photo.CustomPuzzle
import com.jigsawworld.app.data.photo.PhotoImportError
import com.jigsawworld.app.data.photo.PhotoImportResult
import com.jigsawworld.gameengine.grid.GridFactory
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MyPhotosUiState(
    val loading: Boolean = true,
    val items: List<CustomPuzzle> = emptyList(),
    val error: String? = null,
    val pieceCounts: List<Int> = emptyList(),
    val maxPieceCount: Int = 144,
    val creating: Boolean = false,
    val preview: ImageBitmap? = null,
    val selectedPieceCount: Int = 36,
    val importing: Boolean = false,
    val createError: String? = null,
    val createdPuzzleId: String? = null,
    val deleteTarget: CustomPuzzle? = null,
)

class MyPhotosViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(
        MyPhotosUiState(
            pieceCounts = container.customPieceCounts,
            maxPieceCount = container.maxPieceCount,
            selectedPieceCount = container.customPieceCounts.firstOrNull { it >= 36 }
                ?: container.customPieceCounts.lastOrNull()
                ?: 36,
        ),
    )
    val state: StateFlow<MyPhotosUiState> = _state.asStateFlow()

    private var pendingUri: Uri? = null

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { container.customPuzzleStore.list() }
            _state.update { it.copy(loading = false, items = items) }
        }
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val preview = withContext(Dispatchers.IO) { decodePreview(uri) }
            if (preview == null) {
                _state.update { it.copy(error = "This photo could not be opened. Try a different photo.") }
                return@launch
            }
            pendingUri = uri
            _state.update {
                it.copy(
                    creating = true,
                    preview = preview,
                    createError = null,
                    error = null,
                )
            }
        }
    }

    fun onPieceCountSelected(count: Int) {
        if (count > _state.value.maxPieceCount) return
        _state.update { it.copy(selectedPieceCount = count) }
    }

    fun onDismissCreate() {
        pendingUri = null
        _state.update { it.copy(creating = false, preview = null, createError = null, importing = false) }
    }

    fun onCreatePuzzle() {
        val uri = pendingUri ?: return
        if (_state.value.importing) return
        val count = _state.value.selectedPieceCount
        viewModelScope.launch {
            _state.update { it.copy(importing = true, createError = null) }
            val outcome: ImportOutcome = withContext(Dispatchers.IO) {
                val id = UUID.randomUUID().toString()
                when (val result = container.photoImporter.import(getApplication(), uri, id)) {
                    is PhotoImportResult.Failure -> ImportOutcome.Failed(result.error)
                    is PhotoImportResult.Success -> {
                        val grid = GridFactory.forPieceCount(count, 4.0 / 3.0)
                        val name = getApplication<Application>().getString(
                            R.string.photos_default_name,
                            container.customPuzzleStore.list().size + 1,
                        )
                        val puzzle = CustomPuzzle(
                            id = id,
                            displayName = name,
                            imageFileName = result.imageFileName,
                            thumbnailFileName = result.thumbnailFileName,
                            rows = grid.rows,
                            columns = grid.columns,
                            createdAtEpochMillis = System.currentTimeMillis(),
                            lastPlayedAtEpochMillis = null,
                        )
                        if (container.customPuzzleStore.add(puzzle)) {
                            ImportOutcome.Created(id)
                        } else {
                            container.customPuzzleStore.imageFile(puzzle).delete()
                            container.customPuzzleStore.thumbnailFile(puzzle).delete()
                            ImportOutcome.Failed(PhotoImportError.STORAGE_FAILED)
                        }
                    }
                }
            }
            when (outcome) {
                is ImportOutcome.Created -> {
                    pendingUri = null
                    val items = withContext(Dispatchers.IO) { container.customPuzzleStore.list() }
                    _state.update {
                        it.copy(
                            importing = false,
                            creating = false,
                            preview = null,
                            items = items,
                            createdPuzzleId = outcome.id,
                        )
                    }
                }
                is ImportOutcome.Failed -> _state.update {
                    it.copy(importing = false, createError = messageFor(outcome.error))
                }
            }
        }
    }

    fun consumeCreatedPuzzle() {
        _state.update { it.copy(createdPuzzleId = null) }
    }

    fun onRequestDelete(puzzle: CustomPuzzle) {
        _state.update { it.copy(deleteTarget = puzzle) }
    }

    fun onCancelDelete() {
        _state.update { it.copy(deleteTarget = null) }
    }

    fun onConfirmDelete() {
        val puzzle = _state.value.deleteTarget ?: return
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                val saved = container.progressStore.loadSession()
                if (saved?.puzzleId == "custom-${puzzle.id}") {
                    container.progressStore.clearSession()
                }
                container.customPuzzleStore.delete(puzzle.id)
            }
            val items = withContext(Dispatchers.IO) { container.customPuzzleStore.list() }
            _state.update {
                it.copy(
                    deleteTarget = null,
                    items = items,
                    error = if (removed) null else "That puzzle could not be deleted.",
                )
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun decodePreview(uri: Uri): ImageBitmap? {
        return try {
            val resolver = getApplication<Application>().contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 900) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
            }
        } catch (error: Exception) {
            null
        }
    }

    private fun messageFor(error: PhotoImportError): String = when (error) {
        PhotoImportError.TOO_SMALL -> "This photo is too small. Pick a photo at least 320 pixels wide and tall."
        PhotoImportError.UNSUPPORTED -> "This file is not a photo the app can read."
        PhotoImportError.DECODE_FAILED -> "This photo could not be read. Try a different photo."
        PhotoImportError.STORAGE_FAILED -> "The photo could not be saved. Check free space and try again."
    }

    private sealed interface ImportOutcome {
        data class Created(val id: String) : ImportOutcome
        data class Failed(val error: PhotoImportError) : ImportOutcome
    }
}

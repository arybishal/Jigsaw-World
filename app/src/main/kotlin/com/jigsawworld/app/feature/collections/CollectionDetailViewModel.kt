package com.jigsawworld.app.feature.collections

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.LevelUnlockRules
import com.jigsawworld.gameengine.session.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LevelTileState { LOCKED, AVAILABLE, IN_PROGRESS, COMPLETED }

data class LevelTile(
    val id: String,
    val number: Int,
    val title: String,
    val imagePath: String,
    val pieceCount: Int,
    val state: LevelTileState,
    val stars: Int,
)

data class CollectionDetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val title: String = "",
    val completed: Int = 0,
    val total: Int = 0,
    val tiles: List<LevelTile> = emptyList(),
)

class CollectionDetailViewModel(
    application: Application,
    private val collectionId: String,
) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(CollectionDetailUiState())
    val state: StateFlow<CollectionDetailUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val catalog = container.catalogRepository.load()
                val collection = catalog.collection(collectionId)
                if (collection == null) {
                    _state.update { it.copy(loading = false, error = "This collection was not found.") }
                    return@launch
                }
                val progress = withContext(Dispatchers.IO) { container.progressStore.loadLevelProgress() }
                val session = withContext(Dispatchers.IO) { container.progressStore.loadSession() }
                val completedIds = progress.keys
                val tiles = collection.levels.map { level ->
                    val saved = progress[level.id]
                    val inProgress = session != null &&
                        session.puzzleId == level.id &&
                        session.status != SessionStatus.COMPLETED &&
                        session.status != SessionStatus.ABANDONED
                    val state = when {
                        saved != null -> LevelTileState.COMPLETED
                        inProgress -> LevelTileState.IN_PROGRESS
                        LevelUnlockRules.isLevelUnlocked(catalog, level, completedIds) -> LevelTileState.AVAILABLE
                        else -> LevelTileState.LOCKED
                    }
                    LevelTile(
                        id = level.id,
                        number = level.number,
                        title = level.title,
                        imagePath = level.imagePath,
                        pieceCount = level.pieceCount,
                        state = state,
                        stars = saved?.stars ?: 0,
                    )
                }
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        title = collection.title,
                        completed = LevelUnlockRules.completedCount(collection, completedIds),
                        total = collection.levels.size,
                        tiles = tiles,
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = "The levels could not be read.") }
            }
        }
    }
}

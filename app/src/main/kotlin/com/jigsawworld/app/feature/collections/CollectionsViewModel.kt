package com.jigsawworld.app.feature.collections

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.data.catalog.Catalog
import com.jigsawworld.app.data.catalog.PuzzleCollection
import com.jigsawworld.app.data.progress.LevelProgress
import com.jigsawworld.app.domain.LevelUnlockRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CollectionCard(
    val id: String,
    val title: String,
    val description: String,
    val coverPath: String,
    val completed: Int,
    val total: Int,
    val unlocked: Boolean,
    val neededToUnlock: Int,
    val stars: Int = 0,
    val maxStars: Int = 30,
    val previousShortTitle: String = "",
    val index: Int = 0,
    val unlockDone: Int = 0,
    val unlockRequired: Int = LevelUnlockRules.LEVELS_TO_OPEN_NEXT_COLLECTION,
)

data class CollectionsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val collections: List<CollectionCard> = emptyList(),
    val completedLevels: Int = 0,
    val totalLevels: Int = 0,
)

class CollectionsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(CollectionsUiState())
    val state: StateFlow<CollectionsUiState> = _state.asStateFlow()

    private var catalog: Catalog? = null
    private var progress: Map<String, LevelProgress> = emptyMap()

    fun refresh() {
        viewModelScope.launch {
            try {
                val loaded = container.catalogRepository.load()
                catalog = loaded
                progress = withContext(Dispatchers.IO) { container.progressStore.loadLevelProgress() }
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        collections = loaded.collections.mapIndexed { index, collection -> card(loaded, collection, index) },
                        completedLevels = loaded.levels.count { level -> level.id in progress },
                        totalLevels = loaded.levels.size,
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = "The puzzle list could not be read.") }
            }
        }
    }

    private fun card(catalog: Catalog, collection: PuzzleCollection, index: Int): CollectionCard {
        val completedIds = progress.keys
        val unlocked = LevelUnlockRules.isCollectionUnlocked(catalog, collection, completedIds)
        val previous = catalog.collections.getOrNull(index - 1)
        val unlockDone = previous?.levels?.count { it.id in completedIds } ?: 0
        val needed = if (unlocked) 0 else {
            (LevelUnlockRules.LEVELS_TO_OPEN_NEXT_COLLECTION - unlockDone).coerceAtLeast(0)
        }
        return CollectionCard(
            id = collection.id,
            title = collection.title,
            description = collection.description,
            coverPath = collection.coverPath,
            completed = LevelUnlockRules.completedCount(collection, completedIds),
            total = collection.levels.size,
            unlocked = unlocked,
            neededToUnlock = needed,
            stars = collection.levels.sumOf { level -> progress[level.id]?.stars ?: 0 },
            maxStars = collection.levels.size * 3,
            previousShortTitle = previous?.title?.substringBefore(" &") ?: "",
            index = index,
            unlockDone = unlockDone.coerceAtMost(LevelUnlockRules.LEVELS_TO_OPEN_NEXT_COLLECTION),
        )
    }
}

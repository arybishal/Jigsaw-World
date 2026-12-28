package com.jigsawworld.app.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.MonthlyDaily
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.domain.LevelUnlockRules
import com.jigsawworld.gameengine.session.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeCollection(
    val id: String,
    val shortTitle: String,
    val coverPath: String,
    val completed: Int,
    val total: Int,
    val unlocked: Boolean,
    val index: Int,
)

data class HomeUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val continueLevelId: String? = null,
    val continueTitle: String = "",
    val continuePieces: Int = 0,
    val completedLevels: Int = 0,
    val totalLevels: Int = 100,
    val totalStars: Int = 0,
    val playLevelId: String? = null,
    val playImagePath: String? = null,
    val playLabel: String = "",
    val playPieces: Int = 0,
    val playIsResume: Boolean = false,
    val collections: List<HomeCollection> = emptyList(),
    val todayIso: String = "",
    val dailyCollection: String = "",
    val dailyPieces: Int = 0,
    val dailyDone: Boolean = false,
    val dailyElapsedMillis: Long = 0L,
    val dailyStreak: Int = 0,
    val dailyMonthProgress: String = "",
    val coinBalance: Int = 0,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val catalog = container.catalogRepository.load()
                val session = withContext(Dispatchers.IO) { container.progressStore.loadSession() }
                val progress = withContext(Dispatchers.IO) { container.progressStore.loadLevelProgress() }
                val today = DailyDates.todayEpochDay()
                val todayIso = DailyDates.isoDate(today)
                val dailySpec = MonthlyDaily.specFor(today)
                val dailyKey = dailySpec.challengeKey
                val dailyResult = withContext(Dispatchers.IO) { container.dailyStore.find(dailyKey) }
                val coins = withContext(Dispatchers.IO) { container.coinStore.balance() }
                val dailyDays = withContext(Dispatchers.IO) {
                    container.dailyStore.list().mapNotNull { DailyDates.fromIso(it.isoDate) }.toSet()
                }
                val resumable = session != null &&
                    session.status != SessionStatus.COMPLETED &&
                    session.status != SessionStatus.ABANDONED
                val resumeLevel = if (resumable) catalog.level(session!!.puzzleId) else null
                val completedIds = progress.keys
                // PLAY! target: resume the saved puzzle, else the next unlocked
                // incomplete level in catalog order, else replay the first level.
                val nextLevel = catalog.levels.firstOrNull { level ->
                    level.id !in completedIds &&
                        LevelUnlockRules.isLevelUnlocked(catalog, level, completedIds)
                }
                val playLevel = resumeLevel ?: nextLevel ?: catalog.levels.firstOrNull()
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        continueLevelId = resumeLevel?.id,
                        continueTitle = if (resumeLevel != null) {
                            "${resumeLevel.collectionTitle} - ${resumeLevel.title}"
                        } else {
                            ""
                        },
                        continuePieces = resumeLevel?.pieceCount ?: 0,
                        completedLevels = progress.size,
                        totalLevels = catalog.levels.size,
                        totalStars = progress.values.sumOf { entry -> entry.stars },
                        playLevelId = playLevel?.id,
                        playImagePath = playLevel?.imagePath,
                        playLabel = if (playLevel != null) {
                            "${playLevel.collectionTitle.substringBefore(" &")} • " +
                                "Level ${playLevel.indexInCollection + 1}"
                        } else {
                            ""
                        },
                        playPieces = playLevel?.pieceCount ?: 0,
                        playIsResume = resumeLevel != null,
                        collections = catalog.collections.mapIndexed { index, collection ->
                            HomeCollection(
                                id = collection.id,
                                shortTitle = collection.title.substringBefore(" &"),
                                coverPath = collection.coverPath,
                                completed = LevelUnlockRules.completedCount(collection, completedIds),
                                total = collection.levels.size,
                                unlocked = LevelUnlockRules.isCollectionUnlocked(
                                    catalog, collection, completedIds,
                                ),
                                index = index,
                            )
                        },
                        todayIso = todayIso,
                        dailyCollection = "${MonthlyDaily.monthName(dailySpec.month)} ${dailySpec.day} \u2022 ${dailySpec.theme.title}",
                        dailyPieces = dailySpec.pieceCount,
                        dailyMonthProgress = "${MonthlyDaily.monthName(dailySpec.month)}: " +
                            "${MonthlyDaily.completedInMonth(dailyDays, dailySpec.year, dailySpec.month)} of " +
                            "${com.jigsawworld.app.domain.DailyDates.daysInMonth(dailySpec.year, dailySpec.month)} days done",
                        dailyDone = dailyResult != null,
                        dailyElapsedMillis = dailyResult?.elapsedMillis ?: 0L,
                        dailyStreak = DailyDates.streakDays(dailyDays, today),
                        coinBalance = coins,
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = "The app data could not be read.") }
            }
        }
    }
}

package com.jigsawworld.app.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.DailyChallenge
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.gameengine.session.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val continueLevelId: String? = null,
    val continueTitle: String = "",
    val continuePieces: Int = 0,
    val completedLevels: Int = 0,
    val todayIso: String = "",
    val dailyCollection: String = "",
    val dailyPieces: Int = 0,
    val dailyDone: Boolean = false,
    val dailyElapsedMillis: Long = 0L,
    val dailyStreak: Int = 0,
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
                val dailyLevel = DailyChallenge.levelFor(catalog, today)
                val dailyKey = DailyChallenge.challengeKey(catalog, today)
                val dailyResult = withContext(Dispatchers.IO) { container.dailyStore.find(dailyKey) }
                val dailyDays = withContext(Dispatchers.IO) {
                    container.dailyStore.list().mapNotNull { DailyDates.fromIso(it.isoDate) }.toSet()
                }
                val resumable = session != null &&
                    session.status != SessionStatus.COMPLETED &&
                    session.status != SessionStatus.ABANDONED
                val level = if (resumable) catalog.level(session!!.puzzleId) else null
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        continueLevelId = level?.id,
                        continueTitle = if (level != null) "${level.collectionTitle} - ${level.title}" else "",
                        continuePieces = if (level != null) level.pieceCount else 0,
                        completedLevels = progress.size,
                        todayIso = todayIso,
                        dailyCollection = dailyLevel.collectionTitle,
                        dailyPieces = dailyLevel.pieceCount,
                        dailyDone = dailyResult != null,
                        dailyElapsedMillis = dailyResult?.elapsedMillis ?: 0L,
                        dailyStreak = DailyDates.streakDays(dailyDays, today),
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = "The app data could not be read.") }
            }
        }
    }
}

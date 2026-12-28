package com.jigsawworld.app.feature.daily

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.DailyChallenge
import com.jigsawworld.app.domain.DailyDates
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DailyDay(
    val isoDate: String,
    val letter: String,
    val completed: Boolean,
    val isToday: Boolean,
)

data class DailyUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val isoDate: String = "",
    val dateLabel: String = "",
    val collectionTitle: String = "",
    val levelLabel: String = "",
    val pieceCount: Int = 0,
    val imagePath: String = "",
    val done: Boolean = false,
    val elapsedMillis: Long = 0L,
    val stars: Int = 0,
    val streak: Int = 0,
    val week: List<DailyDay> = emptyList(),
)

class DailyChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(DailyUiState())
    val state: StateFlow<DailyUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val catalog = container.catalogRepository.load()
                val today = DailyDates.todayEpochDay()
                val todayIso = DailyDates.isoDate(today)
                val level = DailyChallenge.levelFor(catalog, today)
                val key = DailyChallenge.challengeKey(catalog, today)
                val result = withContext(Dispatchers.IO) { container.dailyStore.find(key) }
                val completedDays = withContext(Dispatchers.IO) {
                    container.dailyStore.list().mapNotNull { DailyDates.fromIso(it.isoDate) }.toSet()
                }
                val week = DailyDates.weekEpochDays(today).map { day ->
                    DailyDay(
                        isoDate = DailyDates.isoDate(day),
                        letter = weekdayLetter(day),
                        completed = day in completedDays,
                        isToday = day == today,
                    )
                }
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        isoDate = todayIso,
                        dateLabel = longDate(todayIso),
                        collectionTitle = level.collectionTitle,
                        levelLabel = "L${level.number} - ${level.title}",
                        pieceCount = level.pieceCount,
                        imagePath = level.imagePath,
                        done = result != null,
                        elapsedMillis = result?.elapsedMillis ?: 0L,
                        stars = result?.stars ?: 0,
                        streak = DailyDates.streakDays(completedDays, today),
                        week = week,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "The daily challenge could not be loaded.")
                }
            }
        }
    }

    private fun parse(iso: String): Date? = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(iso)
    }.getOrNull()

    private fun longDate(iso: String): String {
        val date = parse(iso) ?: return iso
        return DateFormat.getDateInstance(DateFormat.FULL).format(date)
    }

    private fun weekdayLetter(epochDay: Long): String {
        val date = parse(DailyDates.isoDate(epochDay)) ?: return ""
        return SimpleDateFormat("EEEEE", Locale.getDefault()).format(date)
    }
}

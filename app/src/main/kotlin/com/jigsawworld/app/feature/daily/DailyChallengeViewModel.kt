package com.jigsawworld.app.feature.daily

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.domain.DailyDayState
import com.jigsawworld.app.domain.DailyPuzzleSpec
import com.jigsawworld.app.domain.MonthlyDaily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One calendar cell in the monthly daily grid. */
data class DailyCalendarDay(
    val spec: DailyPuzzleSpec,
    val state: DailyDayState,
    val stars: Int = 0,
    val elapsedMillis: Long = 0L,
)

data class DailyUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val year: Int = 0,
    val month: Int = 0,
    val monthName: String = "",
    val today: DailyPuzzleSpec? = null,
    val todayState: DailyDayState = DailyDayState.TODAY,
    val days: List<DailyCalendarDay> = emptyList(),
    val completedCount: Int = 0,
    val totalDays: Int = 0,
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val coinBalance: Int = 0,
    val monthlyRewardCoins: Int = 0,
)

/**
 * Monthly Daily Challenge calendar: only the current month's generated set
 * (28-31 hard puzzles) is shown; on the 1st the old month is gone. Only
 * today's puzzle is unlocked — missed past days and future days stay
 * locked, completed days show their check/stars. Streak counts consecutive
 * completed dates across month boundaries. Completing every date of the
 * month awards +1000 coins once (claimed in MonthlyRewardStore).
 */
class DailyChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(DailyUiState())
    val state: StateFlow<DailyUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val todayEpoch = DailyDates.todayEpochDay()
                val todayCivil = DailyDates.civil(todayEpoch)
                val specs = MonthlyDaily.specsForMonth(todayCivil.year, todayCivil.month)
                val todaySpec = MonthlyDaily.specFor(todayEpoch)

                val result = withContext(Dispatchers.IO) {
                    val records = container.dailyStore.list()
                    val completedDays = records
                        .mapNotNull { DailyDates.fromIso(it.isoDate) }
                        .toSet()
                    val byIso = records.associateBy { it.isoDate }
                    // Reconcile the monthly reward: if every date is
                    // complete but the +1000 was never claimed (e.g. the
                    // app closed during the final completion), claim and
                    // award it here — still exactly once per month.
                    var monthlyReward = 0
                    var balance = container.coinStore.balance()
                    if (MonthlyDaily.isMonthComplete(completedDays, todayCivil.year, todayCivil.month) &&
                        container.monthlyRewardStore.claim(
                            MonthlyDaily.monthKey(todayCivil.year, todayCivil.month),
                            System.currentTimeMillis(),
                        )
                    ) {
                        monthlyReward = MonthlyDaily.MONTHLY_REWARD_COINS
                        balance = container.coinStore.awardCoins(monthlyReward)
                    }
                    Triple(completedDays, byIso, monthlyReward to balance)
                }
                val (completedDays, byIso, rewardAndBalance) = result
                val (monthlyReward, balance) = rewardAndBalance

                val days = specs.map { spec ->
                    val epoch = DailyDates.toEpochDay(spec.year, spec.month, spec.day)
                    val record = byIso[spec.isoDate]
                    DailyCalendarDay(
                        spec = spec,
                        state = MonthlyDaily.stateFor(epoch, todayEpoch, completedDays),
                        stars = record?.stars ?: 0,
                        elapsedMillis = record?.elapsedMillis ?: 0L,
                    )
                }
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        year = todayCivil.year,
                        month = todayCivil.month,
                        monthName = MonthlyDaily.monthName(todayCivil.month),
                        today = todaySpec,
                        todayState = MonthlyDaily.stateFor(todayEpoch, todayEpoch, completedDays),
                        days = days,
                        completedCount = MonthlyDaily.completedInMonth(
                            completedDays, todayCivil.year, todayCivil.month,
                        ),
                        totalDays = specs.size,
                        streak = DailyDates.streakDays(completedDays, todayEpoch),
                        longestStreak = DailyDates.longestStreakDays(completedDays),
                        coinBalance = balance,
                        monthlyRewardCoins = monthlyReward,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "The daily challenge could not be loaded.")
                }
            }
        }
    }
}

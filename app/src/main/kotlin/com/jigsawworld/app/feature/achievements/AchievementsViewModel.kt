package com.jigsawworld.app.feature.achievements

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jigsawworld.app.JigsawApplication
import com.jigsawworld.app.domain.AchievementState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AchievementsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val achievements: List<AchievementState> = emptyList(),
) {
    val unlocked: Int get() = achievements.count { it.isUnlocked }
    val total: Int get() = achievements.size
}

class AchievementsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as JigsawApplication).container
    private val _state = MutableStateFlow(AchievementsUiState())
    val state: StateFlow<AchievementsUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                val achievements = withContext(Dispatchers.IO) {
                    container.achievementRepository.refresh()
                }
                _state.update {
                    it.copy(loading = false, error = null, achievements = achievements)
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, error = "Achievements could not be loaded.")
                }
            }
        }
    }
}

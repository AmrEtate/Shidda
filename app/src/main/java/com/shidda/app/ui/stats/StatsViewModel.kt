package com.shidda.app.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.repository.ExerciseStats
import com.shidda.app.data.repository.ShiddaRepository
import com.shidda.app.data.repository.WeeklyMuscleSummary
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.ReminderScheduling
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatsUiState(
    val activeExercises: List<Exercise> = emptyList(),
    val selectedExerciseId: Long? = null,
    val exerciseStats: ExerciseStats? = null,
    val weeklySummary: List<WeeklyMuscleSummary> = emptyList(),
    val isLoading: Boolean = true,
)

/** Phase 6 — stats: PRs, 1RM, progress charts, weekly muscle volume. */
class StatsViewModel(
    application: Application,
    private val repository: ShiddaRepository,
) : AndroidViewModel(application) {

    private val settings = SettingsRepository(application.applicationContext)

    private val _state = MutableStateFlow(StatsUiState())
    val state: StateFlow<StatsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val exercises = repository.activeExercises()
            val weekly = repository.weeklyMuscleSummary(weekStartMillis())
            _state.update {
                it.copy(
                    activeExercises = exercises,
                    weeklySummary = weekly,
                    isLoading = false,
                )
            }
            // Auto-select the first exercise that has any progress.
            exercises.firstOrNull()?.let { selectExercise(it.id) }
        }
    }

    fun selectExercise(exerciseId: Long) {
        viewModelScope.launch {
            val stats = repository.exerciseStats(exerciseId)
            _state.update { it.copy(selectedExerciseId = exerciseId, exerciseStats = stats) }
        }
    }

    fun refreshWeekly() {
        viewModelScope.launch {
            _state.update { it.copy(weeklySummary = repository.weeklyMuscleSummary(weekStartMillis())) }
        }
    }

    /** Start of the current week, at 00:00 on the user's chosen
     * start day (Phase 7, point 1 — default Saturday). */
    private suspend fun weekStartMillis(): Long =
        ReminderScheduling.weekStartMillis(System.currentTimeMillis(), settings.weekStartNow())

    class Factory(
        private val application: Application,
        private val repository: ShiddaRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatsViewModel(application, repository) as T
    }
}

package com.shidda.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.WorkoutSession
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val activeSession: WorkoutSession? = null,
    val lastSession: WorkoutSession? = null,
    val lastSessionExerciseCount: Int = 0,
    val isLoading: Boolean = true,
)

/**
 * Phase 9 — Home screen state. The tab was a placeholder since Phase 0;
 * it now shows the unfinished session (resume), the last completed
 * workout, and the two one-tap actions to start training.
 */
class HomeViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val active = repository.getActiveSession()
            val last = repository.recentSessions(20).firstOrNull { it.isCompleted }
            val exerciseCount = last?.let { repository.sessionExercises(it.id).size } ?: 0
            _state.update {
                HomeUiState(
                    activeSession = active,
                    lastSession = last,
                    lastSessionExerciseCount = exerciseCount,
                    isLoading = false,
                )
            }
        }
    }

    /** Start a free workout and return its session id. */
    suspend fun startFreeSession(): Long = repository.startFreeSession("")

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(repository) as T
    }
}

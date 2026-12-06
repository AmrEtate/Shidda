package com.shidda.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Routine
import com.shidda.app.data.db.WorkoutSession
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoutinesUiState(
    val routines: List<Routine> = emptyList(),
    val activeSession: WorkoutSession? = null,
    val isLoading: Boolean = true,
    val message: String? = null,
)

/** Phase 3 — saved routines list. */
class RoutinesViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(RoutinesUiState())
    val state: StateFlow<RoutinesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.routinesFlow().collect { routines ->
                _state.update { it.copy(routines = routines, isLoading = false) }
            }
        }
        refreshActiveSession()
    }

    fun refreshActiveSession() {
        viewModelScope.launch {
            _state.update { it.copy(activeSession = repository.getActiveSession()) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun createRoutine(name: String) {
        if (name.isBlank()) {
            _state.update { it.copy(message = "اكتب اسم الجدول أولًا") }
            return
        }
        viewModelScope.launch {
            repository.createRoutine(name)
            _state.update { it.copy(message = "تم إنشاء الجدول «${name.trim()}»") }
        }
    }

    fun deleteRoutine(id: Long, name: String) {
        viewModelScope.launch {
            repository.deleteRoutine(id)
            _state.update { it.copy(message = "تم حذف الجدول «$name» — الجلسات السابقة منه محفوظة") }
        }
    }

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RoutinesViewModel(repository) as T
    }
}

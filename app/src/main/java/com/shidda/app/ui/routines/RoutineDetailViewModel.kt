package com.shidda.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.RoutineDayExercise
import com.shidda.app.data.repository.RoutineDetail
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoutineDetailUiState(
    val detail: RoutineDetail? = null,
    val exerciseNames: Map<Long, String> = emptyMap(),
    val activeExercises: List<Exercise> = emptyList(),
    val isLoading: Boolean = true,
    val message: String? = null,
)

/**
 * Phase 3 — routine detail / day editor.
 * Editing days and their exercises here edits the SAVED template.
 * Editing inside a live session never touches this (see SessionViewModel).
 */
class RoutineDetailViewModel(
    private val repository: ShiddaRepository,
    private val routineId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(RoutineDetailUiState())
    val state: StateFlow<RoutineDetailUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val detail = repository.routineDetail(routineId)
            val names = mutableMapOf<Long, String>()
            detail?.days?.flatMap { it.exercises }?.forEach { item ->
                names[item.exerciseId] = repository.getExercise(item.exerciseId)?.nameAr ?: "تمرين"
            }
            _state.update {
                it.copy(
                    detail = detail,
                    exerciseNames = names,
                    activeExercises = repository.activeExercises(),
                    isLoading = false,
                )
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addDay(name: String) {
        if (name.isBlank()) {
            _state.update { it.copy(message = "اكتب اسم اليوم أولًا") }
            return
        }
        viewModelScope.launch {
            repository.addDay(routineId, name)
            refresh()
        }
    }

    fun renameDay(dayId: Long, name: String) {
        viewModelScope.launch {
            repository.renameDay(dayId, name)
            refresh()
        }
    }

    fun deleteDay(dayId: Long) {
        viewModelScope.launch {
            repository.deleteDay(dayId)
            refresh()
        }
    }

    fun addExerciseToDay(dayId: Long, exerciseId: Long, targetSets: Int, targetReps: Int) {
        viewModelScope.launch {
            repository.addExerciseToDay(dayId, exerciseId, targetSets, targetReps, targetReps)
            refresh()
        }
    }

    fun removeExerciseFromDay(id: Long) {
        viewModelScope.launch {
            repository.removeExerciseFromDay(id)
            refresh()
        }
    }

    fun moveDayExercise(dayId: Long, item: RoutineDayExercise, up: Boolean) {
        viewModelScope.launch {
            val items = repository.dayExercises(dayId)
            val index = items.indexOfFirst { it.id == item.id }
            val swapWith = if (up) index - 1 else index + 1
            if (index < 0 || swapWith < 0 || swapWith >= items.size) return@launch
            val reordered = items.toMutableList().apply {
                val tmp = this[index]
                this[index] = this[swapWith]
                this[swapWith] = tmp
            }
            repository.reorderDayExercises(dayId, reordered.map { it.id })
            refresh()
        }
    }

    fun updateDayExercise(item: RoutineDayExercise) {
        viewModelScope.launch {
            repository.updateDayExercise(item)
            refresh()
        }
    }

    class Factory(
        private val repository: ShiddaRepository,
        private val routineId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RoutineDetailViewModel(repository, routineId) as T
    }
}

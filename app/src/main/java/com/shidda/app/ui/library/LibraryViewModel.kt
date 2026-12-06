package com.shidda.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Equipment
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.ExerciseStatus
import com.shidda.app.data.db.MuscleSubgroup
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab { ACTIVE, ARCHIVED, ALL }

data class LibraryUiState(
    val tab: LibraryTab = LibraryTab.ACTIVE,
    val query: String = "",
    val exercises: List<Exercise> = emptyList(),
    val archivedCount: Int = 0,
    val activeCount: Int = 0,
    val subgroups: List<MuscleSubgroup> = emptyList(),
    val equipment: List<Equipment> = emptyList(),
    val selectedSubgroupId: Long? = null,
    val selectedEquipmentId: Long? = null,
    val primaryNames: Map<Long, List<String>> = emptyMap(),
    val isLoading: Boolean = true,
    val message: String? = null,
)

/**
 * Phase 2 — Library ViewModel.
 * The list is a Flow from Room, so archive / restore reflect instantly.
 * Search + muscle filter + equipment filter combine in [refresh].
 * Archived exercises live in their own tab and are restored with one tap.
 */
class LibraryViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.activeExercisesFlow(),
                repository.archivedExercisesFlow(),
            ) { active, archived -> active to archived }
                .collect { (active, archived) ->
                    _state.update {
                        it.copy(activeCount = active.size, archivedCount = archived.size)
                    }
                    refresh()
                }
        }
        viewModelScope.launch {
            val tree = repository.activeMuscleTree()
            _state.update { it.copy(subgroups = tree.subgroups) }
        }
        viewModelScope.launch {
            _state.update { it.copy(equipment = repository.allEquipment()) }
        }
    }

    fun setTab(tab: LibraryTab) {
        _state.update { it.copy(tab = tab, isLoading = true) }
        refresh()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
        refresh()
    }

    fun setSubgroupFilter(id: Long?) {
        _state.update { it.copy(selectedSubgroupId = id, isLoading = true) }
        refresh()
    }

    fun setEquipmentFilter(id: Long?) {
        _state.update { it.copy(selectedEquipmentId = id, isLoading = true) }
        refresh()
    }

    fun clearFilters() {
        _state.update { it.copy(selectedSubgroupId = null, selectedEquipmentId = null, query = "") }
        refresh()
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun refresh() {
        val current = _state.value
        viewModelScope.launch {
            val base: List<Exercise> = when {
                current.query.isNotBlank() -> repository.searchExercises(
                    current.query.trim(),
                    includeArchived = current.tab != LibraryTab.ACTIVE,
                ).filter { exercise ->
                    when (current.tab) {
                        LibraryTab.ACTIVE -> exercise.status == ExerciseStatus.ACTIVE
                        LibraryTab.ARCHIVED -> exercise.status == ExerciseStatus.ARCHIVED
                        LibraryTab.ALL -> true
                    }
                }
                current.selectedSubgroupId != null -> repository
                    .exercisesBySubgroup(current.selectedSubgroupId)
                    .filter { exercise ->
                        when (current.tab) {
                            LibraryTab.ACTIVE -> exercise.status == ExerciseStatus.ACTIVE
                            LibraryTab.ARCHIVED -> exercise.status == ExerciseStatus.ARCHIVED
                            LibraryTab.ALL -> true
                        }
                    }
                current.selectedEquipmentId != null -> repository
                    .exercisesByEquipment(current.selectedEquipmentId)
                    .filter { exercise ->
                        when (current.tab) {
                            LibraryTab.ACTIVE -> exercise.status == ExerciseStatus.ACTIVE
                            LibraryTab.ARCHIVED -> exercise.status == ExerciseStatus.ARCHIVED
                            LibraryTab.ALL -> true
                        }
                    }
                current.tab == LibraryTab.ACTIVE -> repository.activeExercises()
                current.tab == LibraryTab.ARCHIVED -> repository.archivedExercises()
                else -> repository.allExercises()
            }
            // When both a muscle and an equipment filter are set, intersect.
            val filtered = base.filter { exercise ->
                val byEquipment = current.selectedEquipmentId?.let { equipmentId ->
                    repository.exercisesByEquipment(equipmentId).any { it.id == exercise.id }
                } ?: true
                val bySubgroup = current.selectedSubgroupId?.let { subgroupId ->
                    repository.exercisesBySubgroup(subgroupId).any { it.id == exercise.id }
                } ?: true
                byEquipment && bySubgroup
            }
            val primaryNames = filtered.associate { exercise ->
                exercise.id to repository
                    .getExerciseDetail(exercise.id)
                    ?.primaryMuscles?.map { it.nameAr }.orEmpty()
            }
            _state.update { it.copy(exercises = filtered, primaryNames = primaryNames, isLoading = false) }
        }
    }

    /** Archive: hides from future selection, keeps all history. */
    fun archive(id: Long, name: String) {
        viewModelScope.launch {
            repository.archiveExercise(id)
            _state.update { it.copy(message = "تمت أرشفة «$name» — سجله محفوظ") }
        }
    }

    /** Restore: one tap back to ACTIVE, from the Archived tab. */
    fun restore(id: Long, name: String) {
        viewModelScope.launch {
            repository.restoreExercise(id)
            _state.update { it.copy(message = "تم استرجاع «$name» للمكتبة النشطة") }
        }
    }

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(repository) as T
    }
}

package com.shidda.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Equipment
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.ExerciseStatus
import com.shidda.app.data.repository.MuscleTree
import com.shidda.app.data.repository.ShiddaRepository
import com.shidda.app.domain.ExerciseValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val exerciseId: Long = 0L,
    val nameAr: String = "",
    val notes: String = "",
    val imagePath: String? = null,
    val primaryIds: Set<Long> = emptySet(),
    val secondaryIds: Set<Long> = emptySet(),
    val equipmentIds: Set<Long> = emptySet(),
    val tree: MuscleTree? = null,
    val equipment: List<Equipment> = emptyList(),
    val customEquipmentName: String = "",
    val error: String? = null,
    val isSaving: Boolean = false,
    val savedId: Long? = null,
    val isLoading: Boolean = true,
)

/**
 * Phase 2 — Add / edit exercise.
 * A muscle cannot be primary and secondary at the same time: tapping it
 * in one list removes it from the other. Saving is blocked until the
 * name is non-blank and at least one primary muscle is chosen.
 */
class ExerciseEditorViewModel(
    private val repository: ShiddaRepository,
    private val exerciseId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState(exerciseId = exerciseId))
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val tree = repository.activeMuscleTree()
            val equipment = repository.allEquipment()
            if (exerciseId == 0L) {
                _state.update { it.copy(tree = tree, equipment = equipment, isLoading = false) }
            } else {
                val data = repository.editorData(exerciseId)
                if (data == null) {
                    _state.update { it.copy(tree = tree, equipment = equipment, isLoading = false, error = "التمرين غير موجود") }
                } else {
                    _state.update {
                        it.copy(
                            tree = tree,
                            equipment = equipment,
                            nameAr = data.exercise.nameAr,
                            notes = data.exercise.notes,
                            imagePath = data.exercise.imagePath,
                            primaryIds = data.primaryIds,
                            secondaryIds = data.secondaryIds,
                            equipmentIds = data.equipmentIds,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun setName(v: String) = _state.update { it.copy(nameAr = v, error = null) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun setImagePath(v: String?) = _state.update { it.copy(imagePath = v) }
    fun setCustomEquipmentName(v: String) = _state.update { it.copy(customEquipmentName = v) }

    fun togglePrimary(id: Long) = _state.update {
        val primary = if (id in it.primaryIds) it.primaryIds - id else it.primaryIds + id
        it.copy(primaryIds = primary, secondaryIds = it.secondaryIds - id, error = null)
    }

    fun toggleSecondary(id: Long) = _state.update {
        val secondary = if (id in it.secondaryIds) it.secondaryIds - id else it.secondaryIds + id
        it.copy(secondaryIds = secondary, primaryIds = it.primaryIds - id, error = null)
    }

    fun toggleEquipment(id: Long) = _state.update {
        it.copy(equipmentIds = if (id in it.equipmentIds) it.equipmentIds - id else it.equipmentIds + id)
    }

    /** "أخرى": save a custom equipment item, then select it immediately. */
    fun addCustomEquipment() {
        val name = _state.value.customEquipmentName.trim()
        if (name.isEmpty()) {
            _state.update { it.copy(error = "اكتب اسم المعدة المخصصة أولًا") }
            return
        }
        viewModelScope.launch {
            val id = repository.addCustomEquipment(name, null)
            _state.update {
                it.copy(
                    equipment = repository.allEquipment(),
                    equipmentIds = it.equipmentIds + id,
                    customEquipmentName = "",
                    error = null,
                )
            }
        }
    }

    fun save() {
        val current = _state.value
        when (val result = ExerciseValidation.validateFull(current.nameAr.trim(), current.primaryIds, current.secondaryIds)) {
            is ExerciseValidation.Result.Invalid -> {
                _state.update { it.copy(error = result.reason) }
                return
            }
            ExerciseValidation.Result.Valid -> Unit
        }
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val existing = if (current.exerciseId != 0L) repository.getExercise(current.exerciseId) else null
            val exercise = Exercise(
                id = current.exerciseId,
                nameAr = current.nameAr.trim(),
                imagePath = current.imagePath,
                notes = current.notes.trim(),
                status = existing?.status ?: ExerciseStatus.ACTIVE,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
            val id = repository.saveExercise(exercise, current.primaryIds, current.secondaryIds, current.equipmentIds)
            _state.update { it.copy(isSaving = false, savedId = id) }
        }
    }

    class Factory(
        private val repository: ShiddaRepository,
        private val exerciseId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExerciseEditorViewModel(repository, exerciseId) as T
    }
}

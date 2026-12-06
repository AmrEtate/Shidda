package com.shidda.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.MuscleGroup
import com.shidda.app.data.db.MuscleRegion
import com.shidda.app.data.db.MuscleSubgroup
import com.shidda.app.data.repository.MuscleTree
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MuscleTreeUiState(
    val tree: MuscleTree? = null,
    val isLoading: Boolean = true,
    val message: String? = null,
)

/**
 * Phase 2 — Muscle tree management.
 * Add / rename at any of the 3 levels. "Delete" is always a safe
 * deactivation (isActive = 0): linked exercises keep working, and the
 * node can be restored from this same screen.
 */
class MuscleTreeViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(MuscleTreeUiState())
    val state: StateFlow<MuscleTreeUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(tree = repository.muscleTree(), isLoading = false) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addRegion(nameAr: String) = runGuarded(nameAr) {
        repository.addRegion(nameAr, null)
        "تمت إضافة المنطقة «${nameAr.trim()}»"
    }

    fun addGroup(regionId: Long, nameAr: String) = runGuarded(nameAr) {
        repository.addGroup(regionId, nameAr, null)
        "تمت إضافة المجموعة «${nameAr.trim()}»"
    }

    fun addSubgroup(groupId: Long, nameAr: String, synonymsAr: String?) = runGuarded(nameAr) {
        repository.addSubgroup(groupId, nameAr, null, synonymsAr, null)
        "تمت إضافة الجزء «${nameAr.trim()}»"
    }

    private fun runGuarded(nameAr: String, block: suspend () -> String) {
        if (nameAr.isBlank()) {
            _state.update { it.copy(message = "اكتب الاسم أولًا") }
            return
        }
        viewModelScope.launch {
            val message = block()
            _state.update { it.copy(tree = repository.muscleTree(), message = message) }
        }
    }

    fun renameRegion(region: MuscleRegion, nameAr: String) = renameGuarded(nameAr) {
        repository.renameRegion(region.id, nameAr, region.nameEn)
    }

    fun renameGroup(group: MuscleGroup, nameAr: String) = renameGuarded(nameAr) {
        repository.renameGroup(group.id, nameAr, group.nameEn)
    }

    fun renameSubgroup(subgroup: MuscleSubgroup, nameAr: String, synonymsAr: String?) =
        renameGuarded(nameAr) {
            repository.renameSubgroup(subgroup.id, nameAr, subgroup.nameEn, synonymsAr, subgroup.synonymsEn)
        }

    private fun renameGuarded(nameAr: String, block: suspend () -> Unit) {
        if (nameAr.isBlank()) {
            _state.update { it.copy(message = "اكتب الاسم أولًا") }
            return
        }
        viewModelScope.launch {
            block()
            _state.update { it.copy(tree = repository.muscleTree(), message = "تم حفظ الاسم الجديد") }
        }
    }

    fun deactivateRegion(id: Long, name: String) = deactivate("المنطقة", name) {
        repository.deactivateRegion(id)
    }

    fun deactivateGroup(id: Long, name: String) = deactivate("المجموعة", name) {
        repository.deactivateGroup(id)
    }

    fun deactivateSubgroup(id: Long, name: String) = deactivate("الجزء", name) {
        repository.deactivateSubgroup(id)
    }

    private fun deactivate(kind: String, name: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            _state.update {
                it.copy(
                    tree = repository.muscleTree(),
                    message = "تم إخفاء $kind «$name» — التمارين المرتبطة بها ما زالت سليمة",
                )
            }
        }
    }

    fun reactivateRegion(id: Long) = reactivate { repository.reactivateRegion(id) }
    fun reactivateGroup(id: Long) = reactivate { repository.reactivateGroup(id) }
    fun reactivateSubgroup(id: Long) = reactivate { repository.reactivateSubgroup(id) }

    private fun reactivate(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            _state.update { it.copy(tree = repository.muscleTree(), message = "تمت الاستعادة") }
        }
    }

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MuscleTreeViewModel(repository) as T
    }
}

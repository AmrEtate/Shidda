package com.shidda.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Equipment
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EquipmentUiState(
    val equipment: List<Equipment> = emptyList(),
    val isLoading: Boolean = true,
    val message: String? = null,
)

/**
 * Phase 2 — Custom equipment management.
 * Built-in equipment can be renamed but never deleted. Custom equipment
 * can be renamed, and deleted only when no exercise uses it — otherwise
 * the user gets a clear message instead of a broken link.
 */
class EquipmentViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(EquipmentUiState())
    val state: StateFlow<EquipmentUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(equipment = repository.allEquipment(), isLoading = false) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addCustom(nameAr: String) {
        if (nameAr.isBlank()) {
            _state.update { it.copy(message = "اكتب اسم المعدة أولًا") }
            return
        }
        viewModelScope.launch {
            repository.addCustomEquipment(nameAr, null)
            _state.update { it.copy(equipment = repository.allEquipment(), message = "تمت إضافة «${nameAr.trim()}»") }
        }
    }

    fun rename(item: Equipment, nameAr: String) {
        if (nameAr.isBlank()) {
            _state.update { it.copy(message = "اكتب الاسم أولًا") }
            return
        }
        viewModelScope.launch {
            repository.renameEquipment(item.id, nameAr, item.nameEn)
            _state.update { it.copy(equipment = repository.allEquipment(), message = "تم حفظ الاسم الجديد") }
        }
    }

    fun delete(item: Equipment) {
        viewModelScope.launch {
            val deleted = repository.deleteEquipmentIfUnused(item.id)
            _state.update {
                it.copy(
                    equipment = repository.allEquipment(),
                    message = if (deleted) "تم حذف «${item.nameAr}»"
                    else "«${item.nameAr}» مستخدمة في تمارين — لا يمكن حذفها قبل إزالتها منها",
                )
            }
        }
    }

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EquipmentViewModel(repository) as T
    }
}

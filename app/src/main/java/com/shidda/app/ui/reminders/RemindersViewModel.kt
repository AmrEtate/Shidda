package com.shidda.app.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.PhraseCategory
import com.shidda.app.data.db.ReminderPhrase
import com.shidda.app.data.repository.ShiddaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RemindersUiState(
    val phrases: List<ReminderPhrase> = emptyList(),
    val isLoading: Boolean = true,
    val message: String? = null,
)

/** Phase 7 — manage reminder phrases: add / edit / delete custom ones. */
class RemindersViewModel(private val repository: ShiddaRepository) : ViewModel() {

    private val _state = MutableStateFlow(RemindersUiState())
    val state: StateFlow<RemindersUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.allPhrasesFlow().collect { phrases ->
                _state.update { it.copy(phrases = phrases, isLoading = false) }
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addPhrase(text: String, category: PhraseCategory) {
        if (text.isBlank()) {
            _state.update { it.copy(message = "اكتب نص العبارة أولًا") }
            return
        }
        viewModelScope.launch {
            repository.addCustomPhrase(text, category)
            _state.update { it.copy(message = "تمت إضافة العبارة") }
        }
    }

    fun updatePhraseText(phrase: ReminderPhrase, newText: String) {
        if (newText.isBlank()) {
            _state.update { it.copy(message = "نص العبارة لا يكون فارغًا") }
            return
        }
        viewModelScope.launch {
            repository.updatePhrase(phrase.copy(textAr = newText.trim()))
        }
    }

    fun toggleEnabled(phrase: ReminderPhrase) {
        viewModelScope.launch {
            repository.togglePhraseEnabled(phrase.id, !phrase.isEnabled)
        }
    }

    fun deletePhrase(phrase: ReminderPhrase) {
        if (phrase.isBuiltin) {
            _state.update { it.copy(message = "العبارة المدمجة لا تُحذف — يمكن إيقافها فقط") }
            return
        }
        viewModelScope.launch {
            repository.deleteCustomPhrase(phrase.id)
            _state.update { it.copy(message = "تم حذف العبارة") }
        }
    }

    class Factory(private val repository: ShiddaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RemindersViewModel(repository) as T
    }
}

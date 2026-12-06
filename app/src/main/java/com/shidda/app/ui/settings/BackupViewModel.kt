package com.shidda.app.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.backup.BackupManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val isBusy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /** True after a successful restore — the UI offers a restart. */
    val needsRestart: Boolean = false,
)

/** Phase 8 — backup / restore screen state. */
class BackupViewModel(application: Application) : AndroidViewModel(application) {

    private val backupManager = BackupManager(application.applicationContext)

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun defaultFileName(): String = backupManager.defaultFileName()

    fun consumeMessage() = _state.update { it.copy(message = null, isError = false) }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, message = null) }
            when (val result = backupManager.exportBackup(uri)) {
                is BackupManager.Result.Success -> _state.update {
                    it.copy(isBusy = false, message = result.messageAr, isError = false)
                }
                is BackupManager.Result.Failure -> _state.update {
                    it.copy(isBusy = false, message = result.messageAr, isError = true)
                }
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, message = null, needsRestart = false) }
            when (val result = backupManager.restoreBackup(uri)) {
                is BackupManager.Result.Success -> _state.update {
                    it.copy(isBusy = false, message = result.messageAr, isError = false, needsRestart = true)
                }
                is BackupManager.Result.Failure -> _state.update {
                    it.copy(isBusy = false, message = result.messageAr, isError = true)
                }
            }
        }
    }

    fun restartApp() = backupManager.restartApp()

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BackupViewModel(application) as T
    }
}

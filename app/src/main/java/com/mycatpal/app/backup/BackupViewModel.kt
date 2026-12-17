package com.mycatpal.app.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.BackupStore
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a valid file contains, shown before the user confirms replacing all data. */
data class ImportPreview(val exportedAt: Long, val foodCount: Int, val entryCount: Int, val hasProfile: Boolean)

/** The outcome of the last action, shown on the screen. */
sealed interface BackupStatus {
    data class Exported(val foodCount: Int, val entryCount: Int) : BackupStatus

    data class Imported(val foodCount: Int, val entryCount: Int) : BackupStatus

    data object ReadFailed : BackupStatus

    data object WriteFailed : BackupStatus

    /** The file was refused; nothing was changed. */
    data class Invalid(val issue: BackupIssue) : BackupStatus
}

data class BackupUiState(
    /** File name offered when exporting. */
    val suggestedFileName: String,
    val isWorking: Boolean = false,
    /** Non-null while the replace-all confirmation is shown. */
    val pendingImport: ImportPreview? = null,
    val status: BackupStatus? = null
)

/**
 * Exports every row to a JSON file and imports one after full validation and explicit
 * confirmation (SPEC §3). An invalid file never changes any data.
 */
class BackupViewModel(
    private val store: BackupStore,
    private val documents: TextDocuments,
    private val clock: () -> Long,
    private val today: () -> LocalDate,
    /** Runs after a successful import; removes image files of the replaced foods (backups carry none). */
    private val afterImport: suspend () -> Unit = {}
) : ViewModel() {
    private val _uiState = MutableStateFlow(BackupUiState(suggestedFileName = "mycatpal-backup-${today()}.json"))
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    /** The validated file waiting for confirmation; kept out of the UI state. */
    private var pendingBackup: BackupFileDto? = null

    /** [uri] is the document the user created in the system file picker. */
    fun onExport(uri: String) = runWork {
        val backup = snapshotToBackup(store.snapshot(), exportedAt = clock())
        val status = try {
            documents.write(uri, encodeBackup(backup))
            BackupStatus.Exported(backup.foods.size, backup.entries.size)
        } catch (e: IOException) {
            BackupStatus.WriteFailed
        } catch (e: SecurityException) {
            BackupStatus.WriteFailed
        }
        _uiState.update { it.copy(status = status) }
    }

    /** [uri] is the document the user opened in the system file picker. */
    fun onImportFile(uri: String) = runWork {
        val text = try {
            documents.read(uri)
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
        if (text == null) {
            _uiState.update { it.copy(status = BackupStatus.ReadFailed) }
            return@runWork
        }
        when (val result = decodeBackup(text, today())) {
            is BackupDecodeResult.Invalid -> _uiState.update { it.copy(status = BackupStatus.Invalid(result.issue)) }

            is BackupDecodeResult.Valid -> {
                val backup = result.backup
                pendingBackup = backup
                val preview = ImportPreview(
                    backup.exportedAt,
                    backup.foods.size,
                    backup.entries.size,
                    backup.profile != null
                )
                _uiState.update { it.copy(pendingImport = preview, status = null) }
            }
        }
    }

    fun onConfirmImport() {
        val backup = pendingBackup ?: return
        pendingBackup = null
        _uiState.update { it.copy(pendingImport = null) }
        runWork {
            store.replaceAll(backupToSnapshot(backup))
            afterImport()
            _uiState.update { it.copy(status = BackupStatus.Imported(backup.foods.size, backup.entries.size)) }
        }
    }

    fun onDismissImport() {
        pendingBackup = null
        _uiState.update { it.copy(pendingImport = null) }
    }

    private fun runWork(action: suspend () -> Unit) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, status = null) }
        viewModelScope.launch {
            try {
                action()
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                BackupViewModel(
                    store = container.backupStore,
                    documents = container.documents,
                    clock = System::currentTimeMillis,
                    today = container.today,
                    afterImport = { container.foodRepository.deleteUnusedImages() }
                )
            }
        }
    }
}

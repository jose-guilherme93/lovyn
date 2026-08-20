package com.example.lovyn.ui.screens

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.util.BackupManager
import com.example.lovyn.util.GoogleDriveManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

class BackupViewModel(application: Application) : AndroidViewModel(application) {
    private val _isBackupLoading = MutableStateFlow(false)
    val isBackupLoading: StateFlow<Boolean> = _isBackupLoading

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus

    private val _lastBackupUri = MutableStateFlow<Uri?>(null)
    val lastBackupUri: StateFlow<Uri?> = _lastBackupUri

    private val _isGoogleSignedIn = MutableStateFlow(
        GoogleSignIn.getLastSignedInAccount(application) != null
    )
    val isGoogleSignedIn: StateFlow<Boolean> = _isGoogleSignedIn

    fun updateGoogleSignInStatus() {
        _isGoogleSignedIn.value = GoogleSignIn.getLastSignedInAccount(getApplication()) != null
    }

    fun createLocalBackup() {
        viewModelScope.launch {
            _isBackupLoading.value = true
            val backupFile = BackupManager.createBackup(getApplication())
            if (backupFile != null) {
                _backupStatus.value = "Backup local criado!"
                try {
                    val uri = FileProvider.getUriForFile(
                        getApplication(),
                        "com.example.lovyn.fileprovider",
                        backupFile
                    )
                    _lastBackupUri.value = uri
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else {
                _backupStatus.value = "Erro ao criar backup local."
            }
            _isBackupLoading.value = false
        }
    }

    fun getShareIntent(uri: Uri): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun restoreFromFile(uri: Uri) {
        viewModelScope.launch {
            _isBackupLoading.value = true
            val success = BackupManager.restoreBackup(getApplication(), uri)
            if (success) {
                _backupStatus.value = "Restauração concluída! Reinicie o app."
            } else {
                _backupStatus.value = "Erro ao restaurar backup."
            }
            _isBackupLoading.value = false
        }
    }

    fun syncWithGoogleDrive() {
        viewModelScope.launch {
            _isBackupLoading.value = true
            val backupFile = BackupManager.createBackup(getApplication())
            if (backupFile != null) {
                val success = GoogleDriveManager.uploadBackup(getApplication(), backupFile)
                if (success) {
                    _backupStatus.value = "Backup sincronizado com o Google Drive!"
                } else {
                    _backupStatus.value = "Erro ao enviar para o Google Drive."
                }
            } else {
                _backupStatus.value = "Erro ao preparar arquivo de backup."
            }
            _isBackupLoading.value = false
        }
    }

    fun restoreFromGoogleDrive() {
        viewModelScope.launch {
            _isBackupLoading.value = true
            val tempFile = File(getApplication<Application>().cacheDir, "temp_restore.lovynbak")
            val downloadSuccess = GoogleDriveManager.downloadLatestBackup(getApplication(), tempFile)
            if (downloadSuccess) {
                val restoreSuccess = BackupManager.restoreBackup(getApplication(), Uri.fromFile(tempFile))
                if (restoreSuccess) {
                    _backupStatus.value = "Restauração do Drive concluída! Reinicie o app."
                } else {
                    _backupStatus.value = "Erro ao processar arquivo do Drive."
                }
            } else {
                _backupStatus.value = "Nenhum backup encontrado no Google Drive."
            }
            _isBackupLoading.value = false
        }
    }

    fun clearStatus() {
        _backupStatus.value = null
    }
}

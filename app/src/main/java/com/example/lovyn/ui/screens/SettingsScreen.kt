package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    
    var myName by mutableStateOf("")
    var partnerName by mutableStateOf("")
    var partnerIp by mutableStateOf("")
    var anniversaryDate by mutableStateOf("")
    
    var showSavedMessage by mutableStateOf(false)

    init {
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull() ?: SettingsEntity()
            myName = settings.myName
            partnerName = settings.partnerName
            partnerIp = settings.partnerIp
            anniversaryDate = settings.anniversaryDate.toString()
        }
    }

    fun save() {
        viewModelScope.launch {
            settingsDao.updateSettings(
                SettingsEntity(
                    myName = myName,
                    partnerName = partnerName,
                    partnerIp = partnerIp,
                    anniversaryDate = anniversaryDate.toLongOrNull() ?: 0L,
                    isPaired = true
                )
            )
            showSavedMessage = true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel.showSavedMessage) {
        if (viewModel.showSavedMessage) {
            snackbarHostState.showSnackbar("Alterações salvas com sucesso!")
            viewModel.showSavedMessage = false
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text("Configurações") }) }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(
                value = viewModel.myName,
                onValueChange = { viewModel.myName = it },
                label = { Text("Meu Nome") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.partnerName,
                onValueChange = { viewModel.partnerName = it },
                label = { Text("Nome do Parceiro") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.partnerIp,
                onValueChange = { viewModel.partnerIp = it },
                label = { Text("IP Tailscale do Parceiro") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.anniversaryDate,
                onValueChange = { viewModel.anniversaryDate = it },
                label = { Text("Data de Namoro (Timestamp)") },
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(onClick = { viewModel.save() }, modifier = Modifier.fillMaxWidth()) {
                Text("Salvar Alterações")
            }
        }
    }
}

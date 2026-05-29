package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

import java.text.SimpleDateFormat
import java.util.*

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    private val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    
    var myName by mutableStateOf("")
    var partnerName by mutableStateOf("")
    var partnerIp by mutableStateOf("")
    var partnerAddress by mutableStateOf("")
    var anniversaryDate by mutableStateOf("")
    var meetingDate by mutableStateOf("")
    
    var showSavedMessage by mutableStateOf(false)

    init {
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull() ?: SettingsEntity()
            myName = settings.myName
            partnerName = settings.partnerName
            partnerIp = settings.partnerIp
            partnerAddress = settings.partnerAddress
            anniversaryDate = if (settings.anniversaryDate > 0) dateFormatter.format(Date(settings.anniversaryDate)) else ""
            meetingDate = if (settings.meetingDate > 0) dateFormatter.format(Date(settings.meetingDate)) else ""
        }
    }

    private fun parseDate(dateStr: String): Long {
        return try {
            dateFormatter.parse(dateStr)?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    fun save() {
        viewModelScope.launch {
            settingsDao.updateSettings(
                SettingsEntity(
                    myName = myName,
                    partnerName = partnerName,
                    partnerIp = partnerIp,
                    partnerAddress = partnerAddress,
                    anniversaryDate = parseDate(anniversaryDate),
                    meetingDate = parseDate(meetingDate),
                    isPaired = true
                )
            )
            showSavedMessage = true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onNavigateToLogs: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current

    Scaffold(
        topBar = { 
            CenterAlignedTopAppBar(
                title = { Text("Configurações", fontWeight = FontWeight.Black) },
                actions = {
                    if (viewModel.showSavedMessage) {
                        IconButton(onClick = { }) {
                            Icon(Icons.Default.Check, contentDescription = "Salvo", tint = MaterialTheme.colorScheme.primary)
                        }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(2000)
                            viewModel.showSavedMessage = false
                        }
                    }
                }
            ) 
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsSection("Perfil") {
                SettingsTextField(viewModel.myName, { viewModel.myName = it }, "Meu Nome", Icons.Default.Person)
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(viewModel.partnerName, { viewModel.partnerName = it }, "Nome do Parceiro", Icons.Default.Favorite)
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection("Conectividade (Tailscale)") {
                SettingsTextField(viewModel.partnerIp, { viewModel.partnerIp = it }, "IP Local", Icons.Default.SettingsEthernet)
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(viewModel.partnerAddress, { viewModel.partnerAddress = it }, "Endereço Remoto", Icons.Default.SettingsEthernet)
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsSection("Relacionamento") {
                SettingsTextField(viewModel.meetingDate, { viewModel.meetingDate = it }, "Data que nos conhecemos (dd/mm/aaaa)", Icons.Default.Favorite)
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(viewModel.anniversaryDate, { viewModel.anniversaryDate = it }, "Data de Namoro (dd/mm/aaaa)", Icons.Default.Favorite)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = { 
                    viewModel.save()
                    focusManager.clearFocus() 
                }, 
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Salvar Alterações", fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedButton(
                onClick = onNavigateToLogs,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Ver Logs do Sistema")
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
fun SettingsTextField(value: String, onValueChange: (String) -> Unit, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent
        )
    )
}

package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.StatusLogEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

class LogsViewModel(application: Application) : AndroidViewModel(application) {
    private val logDao = DatabaseProvider.getDatabase(application).statusLogDao()
    
    val logs = logDao.getAllLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearLogs() {
        viewModelScope.launch {
            logDao.deleteAllLogs()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(viewModel: LogsViewModel = viewModel()) {
    val logs by viewModel.logs.collectAsState()
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Logs da Aplicação") },
                actions = {
                    TextButton(onClick = { viewModel.clearLogs() }) {
                        Text("Limpar")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            items(logs) { log ->
                ListItem(
                    headlineContent = { 
                        Text(
                            text = "Dispositivo: ${log.userId}",
                            fontWeight = FontWeight.Bold
                        ) 
                    },
                    supportingContent = { 
                        Column {
                            Text("Bateria: ${log.batteryLevel}% | ${if(log.isCharging) "Carregando" else "Descarregando"}")
                            Text("Local: ${log.latitude}, ${log.longitude}")
                            Text("Humor: ${log.mood ?: "N/A"} | Estado: ${log.movementState ?: "N/A"}")
                            Text(
                                text = formatter.format(Date(log.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    leadingContent = {
                        Text(if (log.userId == "partner") "❤️" else "📱", fontSize = 24.sp)
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

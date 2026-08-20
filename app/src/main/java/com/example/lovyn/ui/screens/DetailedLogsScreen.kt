package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.ripple.rememberRipple
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.util.Logger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalCoroutinesApi::class)
class DetailedLogsViewModel(application: Application) : AndroidViewModel(application) {
    private val _selectedLevel = MutableStateFlow<com.example.lovyn.data.local.entity.LogLevel?>(null)
    val selectedLevel = _selectedLevel.asStateFlow()

    val logs = _selectedLevel
        .flatMapLatest { level ->
            if (level == null) Logger.getAllLogs(application)
            else Logger.getLogsByLevel(application, level)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val systemInfo = mutableStateOf(Logger.getSystemInfo(application))

    fun setLevel(level: com.example.lovyn.data.local.entity.LogLevel?) {
        _selectedLevel.value = level
    }

    fun clearLogs() {
        Logger.clearLogs(getApplication())
    }

    fun refreshSystemInfo() {
        systemInfo.value = Logger.getSystemInfo(getApplication())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailedLogsScreen(
    viewModel: DetailedLogsViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val logs by viewModel.logs.collectAsState()
    val selectedLevel by viewModel.selectedLevel.collectAsState()
    val systemInfo by viewModel.systemInfo
    val listState = rememberLazyListState()
    val formatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("Central de Logs", style = MaterialTheme.typography.titleMedium)
                        Text("${logs.size} entradas registradas", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshSystemInfo() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Atualizar Info")
                    }
                    IconButton(onClick = { viewModel.clearLogs() }) {
                        Icon(Icons.Default.Delete, contentDescription = "Limpar")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Filters
            ScrollableTabRow(
                selectedTabIndex = if (selectedLevel == null) 0 else com.example.lovyn.data.local.entity.LogLevel.entries.indexOf(selectedLevel) + 1,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                divider = {}
            ) {
                FilterTab(
                    text = "Tudo",
                    selected = selectedLevel == null,
                    onClick = { viewModel.setLevel(null) }
                )
                com.example.lovyn.data.local.entity.LogLevel.entries.forEach { level ->
                    FilterTab(
                        text = level.name,
                        selected = selectedLevel == level,
                        onClick = { viewModel.setLevel(level) }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0D0D0D)), // Deep terminal black
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    SystemInfoSection(systemInfo)
                }

                items(logs, key = { it.id }) { log ->
                    LogEntryRow(log, formatter)
                }
            }
        }
    }
}

@Composable
fun FilterTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Tab(
        selected = selected,
        onClick = onClick,
        text = { 
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            ) 
        }
    )
}

@Composable
fun SystemInfoSection(info: String) {
    Surface(
        color = Color(0xFF1A1A1A),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.padding(bottom = 12.dp).fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                "--- STATUS DO SISTEMA ---",
                color = Color(0xFF4CAF50),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                info,
                color = Color.LightGray,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 12.sp
            )
        }
    }
}

@Composable
fun LogEntryRow(log: com.example.lovyn.data.local.entity.AppLogEntity, formatter: SimpleDateFormat) {
    val context = LocalContext.current
    val levelColor = when (log.level) {
        com.example.lovyn.data.local.entity.LogLevel.ERROR -> Color(0xFFFF5252)
        com.example.lovyn.data.local.entity.LogLevel.WARN -> Color(0xFFFFD740)
        com.example.lovyn.data.local.entity.LogLevel.CHAT -> Color(0xFF40C4FF)
        com.example.lovyn.data.local.entity.LogLevel.MAP -> Color(0xFFB2FF59)
        com.example.lovyn.data.local.entity.LogLevel.LOCATION -> Color(0xFFE040FB)
        com.example.lovyn.data.local.entity.LogLevel.SYSTEM -> Color(0xFFFFAB40)
        com.example.lovyn.data.local.entity.LogLevel.NETWORK -> Color(0xFF00E676)
        else -> Color.White
    }

    val backgroundColor = when (log.level) {
        com.example.lovyn.data.local.entity.LogLevel.ERROR -> Color(0x33FF5252)
        com.example.lovyn.data.local.entity.LogLevel.WARN -> Color(0x22FFD740)
        else -> Color.Transparent
    }

    Surface(
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Lovyn Log", "[${log.level}] ${log.message}")
                clipboard.setPrimaryClip(clip)
                Toast.makeText(context, "Log copiado!", Toast.LENGTH_SHORT).show()
            }
    ) {
        Row(
            modifier = Modifier
                .padding(vertical = 4.dp, horizontal = 8.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = formatter.format(Date(log.timestamp)),
                color = Color(0xFF888888),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(75.dp)
            )
            Text(
                text = log.level.name.take(4),
                color = levelColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(40.dp)
            )
            Text(
                text = log.message,
                color = if (log.level == com.example.lovyn.data.local.entity.LogLevel.ERROR) levelColor else Color(0xFFECEFF1),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

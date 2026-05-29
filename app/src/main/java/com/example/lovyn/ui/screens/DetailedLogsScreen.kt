package com.example.lovyn.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.lovyn.util.Logger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailedLogsScreen() {
    val context = LocalContext.current
    var logs by remember { mutableStateOf("Carregando...") }

    LaunchedEffect(Unit) {
        logs = Logger.getLogs(context)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Logs Detalhados") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(logs, style = MaterialTheme.typography.bodySmall)
        }
    }
}

package com.example.lovyn.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.util.PairingLinkBuilder

@Composable
fun PairingLinkHandler(
    pairingInfo: PairingLinkBuilder.PairingInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit = {},
    homeViewModel: HomeViewModel = viewModel()
) {
    val connectionStatus by homeViewModel.connectionStatus.collectAsState()
    val lastError by homeViewModel.connectionError.collectAsState()

    androidx.compose.runtime.LaunchedEffect(connectionStatus) {
        if (connectionStatus == "CONNECTED") {
            onSuccess()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conectar ao Lovyn") },
        text = {
            Column {
                Text("Deseja se conectar com ${pairingInfo.name}?")
                
                if (connectionStatus == "CONNECTING") {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Pareando...")
                    }
                }
                
                if (connectionStatus == "CONNECTED") {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Conectado com sucesso!", color = androidx.compose.ui.graphics.Color(0xFF2E7D32))
                }
                
                if (connectionStatus == "ERROR") {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(lastError ?: "Erro desconhecido", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (connectionStatus != "CONNECTING" && connectionStatus != "CONNECTED") {
                Button(onClick = onConfirm) {
                    Text(if (connectionStatus == "ERROR") "Tentar Novamente" else "Conectar")
                }
            } else if (connectionStatus == "CONNECTED") {
                Button(onClick = onSuccess) {
                    Text("Continuar")
                }
            }
        },
        dismissButton = {
            if (connectionStatus != "CONNECTED") {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        }
    )
}

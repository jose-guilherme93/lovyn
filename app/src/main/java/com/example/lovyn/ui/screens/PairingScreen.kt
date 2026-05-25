package com.example.lovyn.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PairingScreen(onPair: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    val myCode = "wrt4-jut7" // Mock do código gerado para este dispositivo

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Conectar com o Amor", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(32.dp))
        
        Text("Seu código de pareamento:")
        Text(myCode, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        
        Spacer(modifier = Modifier.height(48.dp))
        
        Text("Digite o código do seu parceiro:")
        OutlinedTextField(
            value = code,
            onValueChange = { if (it.length <= 9) code = it },
            placeholder = { Text("ex: aaa0-aaa0") },
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = { onPair(code) },
            modifier = Modifier.fillMaxWidth(),
            enabled = code.length >= 9
        ) {
            Text("Conectar Agora")
        }
    }
}

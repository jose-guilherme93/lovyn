package com.example.lovyn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BdsmSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    calendarViewModel: CalendarViewModel = viewModel(),
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    val roles = listOf("NONE", "DOM", "SUB", "SWITCH")
    
    val suggestedTasks = listOf(
        "Relatório Diário de Obediência",
        "Beber 2L de Água (enviar foto)",
        "Escrever 'Eu pertenço a você' 10x",
        "Punição: Sem doces por 24h",
        "Tarefa: Organizar o quarto para o Dom",
        "Momento de meditação de submissão"
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Dinâmica D/s", fontWeight = FontWeight.ExtraBold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Black
                )
            )
        },
        containerColor = Color.Black
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                "Espaço reservado para a dinâmica de poder do casal. Use com respeito e consentimento.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.LightGray
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Seu Papel", color = Color.Red, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        roles.forEach { role ->
                            val isSelected = viewModel.bdsmRole == role
                            FilterChip(
                                selected = isSelected,
                                onClick = { 
                                    viewModel.bdsmRole = role
                                    viewModel.save()
                                },
                                label = { Text(role) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.Red,
                                    selectedLabelColor = Color.White,
                                    labelColor = Color.Gray,
                                    containerColor = Color(0xFF333333)
                                )
                            )
                        }
                    }
                }
            }

            Text("Sugestões de Tarefas", color = Color.White, fontWeight = FontWeight.Bold)

            suggestedTasks.forEach { taskTitle ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(taskTitle, color = Color.White, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            val cal = java.util.Calendar.getInstance()
                            // Atribui ao parceiro por padrão em tarefas D/s se eu for Dom, ou a mim se for Sub
                            val assigned = if (viewModel.bdsmRole == "DOM") viewModel.partnerName else viewModel.myName
                            calendarViewModel.addTask(
                                title = "[D/s] $taskTitle",
                                description = "Tarefa gerada via menu BDSM.",
                                date = cal,
                                assignedTo = assigned
                            )
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar ao Calendário", tint = Color.Red)
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(
                "Lembre-se: SSC (Safe, Sane, Consensual) sempre em primeiro lugar.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.DarkGray,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
